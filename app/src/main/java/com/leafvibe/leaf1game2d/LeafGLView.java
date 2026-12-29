package com.leafvibe.leaf1game2d;

import android.content.Context;
import android.graphics.PixelFormat;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.os.SystemClock;
import android.util.Log;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * LeafDragons 9.0 — fond OpenGL ES 2.0 opaque DERRIÈRE le Canvas (jamais d'overlay sur l'UI).
 *
 * <p>Aucune texture, aucun asset : fond, créatures 2.5D en relief, œufs, auras
 * et portails sont entièrement procéduraux (SDF dans les fragment shaders).
 * Le Canvas reste le maître de l'interface et de la sauvegarde ; cette vue ne
 * fait que dessiner la scène qu'on lui donne, en {@code WHEN_DIRTY}, avec un
 * plafond d'images par seconde selon la qualité (Calme ~10, Équilibré 30,
 * Élevé 60) pour borner la batterie. Aucune exception ne sort d'ici : en cas
 * d'échec EGL/shader, la vue reste transparente et le Canvas continue seul
 * (fallback Canvas).</p>
 *
 * <p>Coordonnées des sprites : pixels écran, {@code x}/{@code y} = centre.</p>
 */
public final class LeafGLView extends GLSurfaceView {

    private static final String TAG = "LeafGLView";

    /** Sprite procédural. kind : 0 créature, 1 œuf, 2 aura/glow, 3 portail. */
    public static final class Sprite {
        public float x, y, size, alpha;
        public int kind, seed, element, rarity, plan, stage;
        public boolean shiny, giant, silhouette;

        public Sprite(float x, float y, float size, int kind, int seed, int element,
                      int rarity, int plan, int stage,
                      boolean shiny, boolean giant, boolean silhouette) {
            this.x = x;
            this.y = y;
            this.size = size;
            this.kind = kind;
            this.seed = seed;
            this.element = element;
            this.rarity = rarity;
            this.plan = plan;
            this.stage = stage;
            this.shiny = shiny;
            this.giant = giant;
            this.silhouette = silhouette;
            this.alpha = 1f;
        }
    }

    // ------------------------------------------------------------------ shaders

    public static final String VERTEX_SHADER =
            "attribute vec2 aPos;\n"
            + "uniform vec2 uCenter;\n"
            + "uniform vec2 uHalfSize;\n"
            + "varying vec2 vUv;\n"
            + "void main(){\n"
            + "  vUv = aPos;\n"
            + "  gl_Position = vec4(uCenter + aPos * uHalfSize, 0.0, 1.0);\n"
            + "}\n";

    public static final String BACKGROUND_FRAGMENT_SHADER =
            "precision mediump float;\n"
            + "varying vec2 vUv;\n"
            + "uniform float uTime;\n"
            + "uniform float uMode;\n"
            + "uniform float uQuality;\n"
            + "uniform float uCalm;\n"
            + "uniform float uAspect;\n"
            + "float hash(vec2 p){ return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }\n"
            + "float noise(vec2 p){\n"
            + "  vec2 i = floor(p); vec2 f = fract(p); f = f * f * (3.0 - 2.0 * f);\n"
            + "  return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),\n"
            + "             mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);\n"
            + "}\n"
            + "float fbm(vec2 p){\n"
            + "  float v = noise(p) * 0.55;\n"
            + "  if (uQuality > 0.5) { v += noise(p * 2.13) * 0.30; }\n"
            + "  if (uQuality > 1.5) { v += noise(p * 4.41) * 0.15; }\n"
            + "  return v;\n"
            + "}\n"
            + "float sparkles(vec2 p, float scale, float t){\n"
            + "  vec2 g = p * scale; vec2 id = floor(g); vec2 f = fract(g);\n"
            + "  float h = hash(id);\n"
            + "  vec2 c = vec2(hash(id + 7.0), hash(id + 13.0));\n"
            + "  float d = length(f - c);\n"
            + "  float tw = 0.5 + 0.5 * sin(t * 2.0 + h * 40.0);\n"
            + "  float gate = step(0.82 - uQuality * 0.10, h);\n"
            + "  return smoothstep(0.10, 0.0, d) * tw * gate;\n"
            + "}\n"
            + "void main(){\n"
            + "  vec2 p = vUv;\n"
            + "  vec2 q = vec2(p.x * uAspect, p.y);\n"
            + "  float t = uTime;\n"
            + "  vec3 col = vec3(0.0);\n"
            + "  float alpha = 0.0;\n"
            + "  if (uMode < 0.5) {\n"
            + "    gl_FragColor = vec4(0.0);\n"
            + "    return;\n"
            + "  } else if (uMode < 1.5) {\n"
            // ---- mode 1 : île (ciel, soleil, nuages, collines, eau, île) ----
            + "    col = mix(vec3(1.0, 0.80, 0.58), vec3(0.22, 0.52, 0.95), smoothstep(-0.25, 1.0, p.y));\n"
            + "    alpha = 0.58;\n"
            + "    vec2 sp = vec2((p.x - 0.58) * uAspect, p.y - 0.60);\n"
            + "    float sunD = length(sp);\n"
            + "    col += vec3(1.0, 0.75, 0.35) * exp(-sunD * 3.2) * 0.55;\n"
            + "    float sun = smoothstep(0.16, 0.13, sunD);\n"
            + "    col = mix(col, vec3(1.0, 0.92, 0.65), sun);\n"
            + "    alpha = max(alpha, sun * 0.9);\n"
            + "    float cl = fbm(vec2(q.x * 1.5 + t * 0.018, p.y * 3.2 + 4.0));\n"
            + "    float cloud = smoothstep(0.52, 0.78, cl) * smoothstep(-0.05, 0.35, p.y);\n"
            + "    col = mix(col, vec3(1.0, 0.99, 0.97), cloud * 0.85);\n"
            + "    alpha = max(alpha, cloud * 0.55);\n"
            + "    float hillY = -0.16 + 0.07 * sin(q.x * 1.25 + 1.0) + 0.04 * sin(q.x * 2.9);\n"
            + "    float hill = smoothstep(hillY + 0.02, hillY - 0.02, p.y) * smoothstep(-0.46, -0.30, p.y);\n"
            + "    col = mix(col, vec3(0.16, 0.45, 0.38), hill * 0.85);\n"
            + "    alpha = max(alpha, hill * 0.72);\n"
            + "    float water = smoothstep(-0.36, -0.42, p.y);\n"
            + "    vec3 wcol = mix(vec3(0.10, 0.55, 0.72), vec3(0.05, 0.28, 0.55), smoothstep(-0.4, -1.0, p.y));\n"
            + "    float wave = noise(vec2(q.x * 6.0, p.y * 26.0 - t * 0.7));\n"
            + "    wcol += vec3(0.5, 0.8, 0.9) * smoothstep(0.78, 0.95, wave) * 0.45;\n"
            + "    col = mix(col, wcol, water);\n"
            + "    alpha = max(alpha, water * 0.74);\n"
            + "    vec2 ip = vec2(q.x, (p.y + 0.55) * 2.6);\n"
            + "    float isl = smoothstep(0.92, 0.86, length(ip));\n"
            + "    vec3 icol = mix(vec3(0.93, 0.80, 0.55), vec3(0.30, 0.72, 0.38),\n"
            + "                    smoothstep(0.85, 0.45, length(vec2(q.x, (p.y + 0.47) * 2.9))));\n"
            + "    col = mix(col, icol, isl);\n"
            + "    alpha = max(alpha, isl * 0.88);\n"
            + "    float spk = sparkles(q + vec2(0.0, t * 0.01), 9.0, t);\n"
            + "    col += vec3(1.0, 0.95, 0.75) * spk * 0.6;\n"
            + "    alpha = max(alpha, spk * 0.5);\n"
            + "  } else if (uMode < 2.5) {\n"
            // ---- mode 2 : inventaire / index (vitrine de deck) ----
            + "    float r = length(vec2(p.x * uAspect * 0.72, p.y));\n"
            + "    col = mix(vec3(0.20, 0.16, 0.38), vec3(0.05, 0.05, 0.14), smoothstep(0.0, 1.25, r));\n"
            + "    alpha = mix(0.34, 0.58, smoothstep(0.25, 1.3, r));\n"
            + "    float shelf = smoothstep(0.035, 0.0, abs(fract(p.y * 2.5 + 0.5) - 0.5) * 0.4);\n"
            + "    col += vec3(0.95, 0.78, 0.40) * shelf * 0.35;\n"
            + "    alpha = max(alpha, shelf * 0.45);\n"
            + "    float grid = smoothstep(0.02, 0.0, abs(fract(q.x * 2.2) - 0.5) * 0.45);\n"
            + "    col += vec3(0.45, 0.65, 1.0) * grid * 0.10;\n"
            + "    float glow = exp(-r * 2.4) * (0.75 + 0.25 * sin(t * 1.4));\n"
            + "    col += vec3(0.45, 0.30, 0.85) * glow * 0.45;\n"
            + "    float spk = sparkles(q + vec2(0.0, -t * 0.015), 11.0, t);\n"
            + "    col += vec3(1.0, 0.90, 0.60) * spk * 0.7;\n"
            + "    alpha = max(alpha, spk * 0.55);\n"
            + "  } else if (uMode < 3.5) {\n"
            // ---- mode 3 : œufs (nid chaud, rayons) ----
            + "    float r = length(vec2(p.x * uAspect * 0.75, p.y - 0.05));\n"
            + "    col = mix(vec3(0.98, 0.72, 0.42), vec3(0.42, 0.20, 0.38), smoothstep(0.0, 1.3, r));\n"
            + "    alpha = mix(0.40, 0.60, smoothstep(0.2, 1.3, r));\n"
            + "    float ang = atan(p.y - 0.05, p.x * uAspect);\n"
            + "    float rays = pow(0.5 + 0.5 * sin(ang * 12.0 - t * 0.25), 3.0) * exp(-r * 1.6);\n"
            + "    col += vec3(1.0, 0.82, 0.45) * rays * 0.5;\n"
            + "    vec2 np = vec2(q.x * 0.8, (p.y + 0.78) * 2.4);\n"
            + "    float nest = smoothstep(1.0, 0.92, length(np));\n"
            + "    float twig = noise(vec2(q.x * 14.0, p.y * 30.0));\n"
            + "    vec3 ncol = mix(vec3(0.38, 0.24, 0.12), vec3(0.62, 0.44, 0.22), twig);\n"
            + "    col = mix(col, ncol, nest);\n"
            + "    alpha = max(alpha, nest * 0.85);\n"
            + "    float spk = sparkles(q + vec2(0.0, -t * 0.03), 10.0, t);\n"
            + "    col += vec3(1.0, 0.85, 0.50) * spk * 0.8;\n"
            + "    alpha = max(alpha, spk * 0.6);\n"
            + "  } else {\n"
            // ---- mode 4 : chargement / éclosion (portail) ----
            + "    float r = length(vec2(p.x * uAspect * 0.78, p.y));\n"
            + "    col = mix(vec3(0.16, 0.10, 0.34), vec3(0.03, 0.02, 0.10), smoothstep(0.0, 1.35, r));\n"
            + "    alpha = mix(0.48, 0.72, smoothstep(0.2, 1.35, r));\n"
            + "    float ang = atan(p.y, p.x * uAspect);\n"
            + "    float swirl = 0.5 + 0.5 * sin(ang * 3.0 + r * 9.0 - t * 1.6);\n"
            + "    col += mix(vec3(0.35, 0.20, 0.90), vec3(0.20, 0.80, 0.95), swirl) * exp(-r * 2.0) * 0.55;\n"
            + "    float ring1 = smoothstep(0.035, 0.0, abs(r - 0.62)) * (0.55 + 0.45 * sin(ang * 9.0 + t * 2.2));\n"
            + "    float ring2 = smoothstep(0.025, 0.0, abs(r - 0.80)) * (0.55 + 0.45 * sin(ang * 13.0 - t * 1.5));\n"
            + "    col += vec3(0.65, 0.85, 1.0) * ring1 + vec3(1.0, 0.80, 0.40) * ring2;\n"
            + "    alpha = max(alpha, max(ring1, ring2) * 0.8);\n"
            + "    float rays = pow(0.5 + 0.5 * sin(ang * 16.0 + t * 0.4), 4.0) * exp(-r * 1.3);\n"
            + "    col += vec3(0.80, 0.70, 1.0) * rays * 0.35;\n"
            + "    float spk = sparkles(q + vec2(0.0, -t * 0.05), 12.0, t);\n"
            + "    col += vec3(0.85, 0.90, 1.0) * spk;\n"
            + "    alpha = max(alpha, spk * 0.7);\n"
            + "  }\n"
            + "  alpha = 1.0;\n" // fond opaque derrière le Canvas : aucun voile sur l'UI
            + "  gl_FragColor = vec4(col, 1.0);\n"
            + "}\n";

    public static final String FRAGMENT_SHADER =
            "precision mediump float;\n"
            + "varying vec2 vUv;\n"
            + "uniform float uTime;\n"
            + "uniform float uKind;\n"
            + "uniform float uSeed;\n"
            + "uniform float uElement;\n"
            + "uniform float uRarity;\n"
            + "uniform float uPlan;\n"
            + "uniform float uStage;\n"
            + "uniform float uShiny;\n"
            + "uniform float uGiant;\n"
            + "uniform float uSilhouette;\n"
            + "uniform float uAlpha;\n"
            + "uniform float uHatch;\n"
            + "uniform float uQuality;\n"
            + "uniform float uCalm;\n"
            + "float hash1(float n){ return fract(sin(n * 127.1) * 43758.5453); }\n"
            + "float hash(vec2 p){ return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }\n"
            + "float noise(vec2 p){\n"
            + "  vec2 i = floor(p); vec2 f = fract(p); f = f * f * (3.0 - 2.0 * f);\n"
            + "  return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),\n"
            + "             mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);\n"
            + "}\n"
            + "vec2 rot(vec2 p, float a){ float c = cos(a); float s = sin(a); return mat2(c, -s, s, c) * p; }\n"
            + "float sdC(vec2 p, vec2 c, float r){ return length(p - c) - r; }\n"
            + "float sdE(vec2 p, vec2 c, vec2 r){ vec2 q = (p - c) / r; return (length(q) - 1.0) * min(r.x, r.y); }\n"
            + "float sdSeg(vec2 p, vec2 a, vec2 b, float w){\n"
            + "  vec2 pa = p - a; vec2 ba = b - a;\n"
            + "  float h = clamp(dot(pa, ba) / max(dot(ba, ba), 0.0001), 0.0, 1.0);\n"
            + "  return length(pa - ba * h) - w;\n"
            + "}\n"
            + "float smin(float a, float b, float k){\n"
            + "  float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);\n"
            + "  return mix(b, a, h) - k * h * (1.0 - h);\n"
            + "}\n"
            + "vec4 over(vec4 dst, vec3 col, float a){\n"
            + "  a = clamp(a, 0.0, 1.0);\n"
            + "  return vec4(col * a + dst.rgb * (1.0 - a), a + dst.a * (1.0 - a));\n"
            + "}\n"
            // Éléments 0..9 : feu, eau, plante, foudre, glace, terre, air, ombre, lumière, arcane.
            // which : 0 primaire, 1 secondaire, 2 accent.
            + "vec3 elemCol(float e, float which){\n"
            + "  vec3 c0 = vec3(0.92, 0.36, 0.14); vec3 c1 = vec3(0.55, 0.16, 0.10); vec3 c2 = vec3(1.0, 0.72, 0.25);\n"
            + "  if (e > 0.5 && e < 1.5) { c0 = vec3(0.16, 0.48, 0.92); c1 = vec3(0.08, 0.26, 0.62); c2 = vec3(0.45, 0.90, 1.0); }\n"
            + "  else if (e > 1.5 && e < 2.5) { c0 = vec3(0.24, 0.72, 0.32); c1 = vec3(0.10, 0.44, 0.22); c2 = vec3(0.85, 1.0, 0.45); }\n"
            + "  else if (e > 2.5 && e < 3.5) { c0 = vec3(0.98, 0.80, 0.16); c1 = vec3(0.72, 0.52, 0.08); c2 = vec3(1.0, 0.98, 0.70); }\n"
            + "  else if (e > 3.5 && e < 4.5) { c0 = vec3(0.62, 0.88, 0.98); c1 = vec3(0.30, 0.60, 0.85); c2 = vec3(0.95, 1.0, 1.0); }\n"
            + "  else if (e > 4.5 && e < 5.5) { c0 = vec3(0.62, 0.45, 0.30); c1 = vec3(0.38, 0.27, 0.18); c2 = vec3(0.95, 0.75, 0.45); }\n"
            + "  else if (e > 5.5 && e < 6.5) { c0 = vec3(0.72, 0.90, 0.95); c1 = vec3(0.42, 0.68, 0.82); c2 = vec3(1.0, 1.0, 1.0); }\n"
            + "  else if (e > 6.5 && e < 7.5) { c0 = vec3(0.34, 0.24, 0.52); c1 = vec3(0.16, 0.10, 0.30); c2 = vec3(0.78, 0.45, 1.0); }\n"
            + "  else if (e > 7.5 && e < 8.5) { c0 = vec3(1.0, 0.88, 0.52); c1 = vec3(0.85, 0.62, 0.25); c2 = vec3(1.0, 1.0, 0.92); }\n"
            + "  else if (e > 8.5) { c0 = vec3(0.72, 0.34, 0.95); c1 = vec3(0.42, 0.16, 0.68); c2 = vec3(0.45, 0.95, 0.90); }\n"
            + "  if (which > 1.5) return c2;\n"
            + "  if (which > 0.5) return c1;\n"
            + "  return c0;\n"
            + "}\n"
            + "float orbitParticles(vec2 p, float t, float seed, float count, float radius){\n"
            + "  float v = 0.0;\n"
            + "  for (int i = 0; i < 16; i++) {\n"
            + "    float fi = float(i);\n"
            + "    float gate = step(fi + 0.5, count);\n" // pas de break conditionnel (ES 1.00 strict)
            + "    float a = t * (0.7 + hash1(seed + fi) * 0.8) + fi * 2.399 + seed;\n"
            + "    float rr = radius * (0.82 + 0.30 * hash1(seed + fi * 3.0));\n"
            + "    vec2 c = vec2(cos(a) * rr, sin(a) * rr * 0.82 + 0.05);\n"
            + "    float tw = 0.55 + 0.45 * sin(t * 3.0 + fi * 1.7);\n"
            + "    v += smoothstep(0.045, 0.0, length(p - c)) * tw * gate;\n"
            + "  }\n"
            + "  return clamp(v, 0.0, 1.0);\n"
            + "}\n"
            + "void main(){\n"
            + "  float t = uTime;\n"
            + "  float motion = mix(1.0, 0.30, uCalm);\n"
            + "  float phase = hash1(uSeed) * 6.2831;\n"
            + "  vec3 prim = elemCol(uElement, 0.0);\n"
            + "  vec3 seco = elemCol(uElement, 1.0);\n"
            + "  vec3 acc = elemCol(uElement, 2.0);\n"
            + "  if (uShiny > 0.5) { prim = mix(prim, acc, 0.45); seco = mix(seco, prim, 0.35); }\n"
            + "  prim = mix(prim, acc, hash1(uSeed + 3.0) * 0.16);\n"
            + "  vec4 outCol = vec4(0.0);\n"
            + "  vec2 p = vUv;\n"
            + "  if (uKind < 0.5) {\n"
            // ================= créature 2.5D =================
            + "    float bob = sin(t * 2.2 + phase) * 0.028 * motion;\n"
            + "    p.y -= bob;\n"
            + "    p = rot(p, sin(t * 1.25 + phase) * 0.022 * motion);\n"
            + "    float stageF = clamp(uStage / 4.0, 0.0, 1.0);\n"
            + "    float plan = uPlan;\n"
            // ombre au sol + aura élémentaire
            + "    float shW = mix(0.46, 0.60, uGiant);\n"
            + "    float shadow = smoothstep(0.0, -0.05, sdE(vUv, vec2(0.0, -0.70), vec2(shW, 0.10)));\n"
            + "    outCol = over(outCol, vec3(0.02, 0.03, 0.08), shadow * mix(0.26, 0.40, uGiant) * (1.0 - bob * 2.0));\n"
            + "    float auraStr = 0.16 + clamp(uRarity, 0.0, 6.0) * 0.055 + uShiny * 0.16;\n"
            + "    float aura = exp(-length(p) * 2.1) * auraStr * (0.85 + 0.15 * sin(t * 2.6 + phase));\n"
            + "    outCol = over(outCol, acc, aura);\n"
            + "    if (uRarity > 1.5 || uShiny > 0.5) {\n"
            + "      float ang = atan(p.y, p.x);\n"
            + "      float ring = smoothstep(0.022, 0.0, abs(length(p) - 0.80))\n"
            + "                 * (0.5 + 0.5 * sin(ang * 10.0 - t * 2.0 * motion));\n"
            + "      outCol = over(outCol, mix(acc, vec3(1.0, 0.85, 0.35), uShiny), ring * 0.55);\n"
            + "    }\n"
            // proportions selon plan corporel
            + "    vec2 bodyC = vec2(-0.06, -0.10); vec2 bodyR = vec2(0.42, 0.34);\n"
            + "    vec2 headC = vec2(0.34, 0.26); float headR = mix(0.31, 0.24, stageF);\n"
            + "    float wingScale = mix(0.72, 1.08, stageF);\n"
            + "    if (plan > 2.5 && plan < 3.5) { bodyR = vec2(0.54, 0.23); bodyC = vec2(-0.10, -0.22); headC = vec2(0.46, 0.06); wingScale *= 0.55; }\n"
            + "    else if (plan > 3.5 && plan < 4.5) { bodyR = vec2(0.34, 0.38); headC = vec2(0.30, 0.34); wingScale *= 1.15; }\n"
            + "    else if (plan > 0.5 && plan < 1.5) { wingScale *= 1.30; }\n"
            + "    else if (plan > 12.5 && plan < 13.5) { bodyR = vec2(0.38, 0.40); headC = vec2(0.26, 0.36); wingScale *= 0.4; }\n"
            + "    else if (plan > 13.5 && plan < 14.5) { bodyR = vec2(0.48, 0.30); headC = vec2(0.38, 0.16); wingScale *= 0.35; }\n"
            // aile lointaine (derrière, plus sombre) puis aile proche
            + "    float flap = sin(t * (3.0 + uRarity * 0.15) + phase) * 0.20 * motion;\n"
            + "    vec2 wpFar = rot(p - vec2(-0.16, 0.30), -0.55 - flap * 0.7);\n"
            + "    float dWingFar = sdE(wpFar, vec2(0.0), vec2(0.40, 0.17) * wingScale);\n"
            + "    dWingFar = max(dWingFar, -sdC(wpFar, vec2(-0.28, -0.16) * wingScale, 0.16 * wingScale));\n"
            + "    vec2 wp = rot(p - vec2(-0.24, 0.20), -0.42 - flap);\n"
            + "    float dWing = sdE(wp, vec2(0.0), vec2(0.46, 0.20) * wingScale);\n"
            + "    dWing = max(dWing, -sdC(wp, vec2(-0.30, -0.18) * wingScale, 0.18 * wingScale));\n"
            + "    dWing = max(dWing, -sdC(wp, vec2(-0.05, -0.22) * wingScale, 0.15 * wingScale));\n"
            + "    if ((plan > 5.5 && plan < 6.5) || (plan > 12.5 && plan < 13.5)) { dWing = 10.0; dWingFar = 10.0; }\n"
            // queue en deux segments + pointe
            + "    float tailLift = sin(t * 1.8 + phase) * 0.06 * motion;\n"
            + "    float dTail = sdSeg(p, vec2(-0.38, -0.18), vec2(-0.68, -0.34 + tailLift), 0.11);\n"
            + "    dTail = smin(dTail, sdSeg(p, vec2(-0.68, -0.34 + tailLift), vec2(-0.82, -0.02 + tailLift * 1.6), 0.07), 0.08);\n"
            + "    float dTailTip = sdE(rot(p - vec2(-0.82, 0.06 + tailLift * 1.6), 0.5), vec2(0.0), vec2(0.07, 0.15));\n"
            + "    if (plan > 13.5 && plan < 14.5) { dTailTip = sdC(p, vec2(-0.80, 0.14 + tailLift), 0.11); }\n"
            // pattes
            + "    float dLegs = min(sdE(p, vec2(-0.30, -0.44), vec2(0.13, 0.17)), sdE(p, vec2(0.16, -0.44), vec2(0.13, 0.17)));\n"
            + "    dLegs = min(dLegs, sdE(p, vec2(-0.30, -0.58), vec2(0.16, 0.07)));\n"
            + "    dLegs = min(dLegs, sdE(p, vec2(0.18, -0.58), vec2(0.16, 0.07)));\n"
            + "    if (plan > 4.5 && plan < 5.5) {\n"
            + "      dLegs = min(dLegs, sdSeg(p, vec2(-0.34, -0.30), vec2(-0.52, -0.58), 0.035));\n"
            + "      dLegs = min(dLegs, sdSeg(p, vec2(0.02, -0.34), vec2(-0.04, -0.62), 0.035));\n"
            + "      dLegs = min(dLegs, sdSeg(p, vec2(0.30, -0.28), vec2(0.46, -0.56), 0.035));\n"
            + "    }\n"
            + "    if ((plan > 2.5 && plan < 3.5) || (plan > 5.5 && plan < 6.5) || (plan > 12.5 && plan < 13.5)) { dLegs = 10.0; }\n"
            // corps, cou, tête, museau
            + "    float dBody = sdE(p, bodyC, bodyR);\n"
            + "    if (plan > 12.5 && plan < 13.5) {\n"
            + "      dBody = max(dBody, -sdC(p, vec2(-0.24, -0.52), 0.16));\n"
            + "      dBody = max(dBody, -sdC(p, vec2(0.08, -0.56), 0.18));\n"
            + "    }\n"
            + "    float dNeck = sdSeg(p, bodyC + vec2(0.22, 0.16), headC, headR * 0.72);\n"
            + "    float dHead = sdE(p, headC, vec2(headR * 1.05, headR));\n"
            + "    vec2 snoutC = headC + vec2(headR * 0.85, -headR * 0.28);\n"
            + "    float dSnout = sdE(p, snoutC, vec2(headR * 0.72, headR * 0.52));\n"
            + "    if (plan > 3.5 && plan < 4.5) { dSnout = sdE(rot(p - (headC + vec2(headR * 1.05, -headR * 0.1)), -0.25), vec2(0.0), vec2(headR * 0.85, headR * 0.34)); }\n"
            + "    float dCore = smin(smin(dBody, dNeck, 0.10), smin(dHead, dSnout, 0.07), 0.09);\n"
            + "    dCore = smin(dCore, dTail, 0.08);\n"
            + "    dCore = min(dCore, dLegs);\n"
            // accessoires selon plan : cornes, oreilles, antennes, couronne, etc.
            + "    float dAcc = 10.0; vec3 accCol = vec3(0.96, 0.90, 0.78); float accGlow = 0.0;\n"
            + "    float hornLen = mix(0.20, 0.34, stageF) * (0.85 + hash1(uSeed + 5.0) * 0.4);\n"
            + "    if (plan > 7.5 && plan < 8.5) {\n"
            + "      dAcc = sdSeg(p, headC + vec2(0.02, headR * 0.8), headC + vec2(0.30, headR + hornLen + 0.14), 0.045);\n"
            + "      accCol = vec3(1.0, 0.84, 0.35); accGlow = 0.5;\n"
            + "    } else if (plan > 4.5 && plan < 5.5) {\n"
            + "      float sway = sin(t * 2.4 + phase) * 0.05 * motion;\n"
            + "      dAcc = sdSeg(p, headC + vec2(-0.05, headR * 0.8), headC + vec2(-0.28 + sway, headR + 0.30), 0.025);\n"
            + "      dAcc = min(dAcc, sdSeg(p, headC + vec2(0.10, headR * 0.85), headC + vec2(0.16 + sway, headR + 0.34), 0.025));\n"
            + "      dAcc = min(dAcc, sdC(p, headC + vec2(-0.28 + sway, headR + 0.32), 0.055));\n"
            + "      dAcc = min(dAcc, sdC(p, headC + vec2(0.16 + sway, headR + 0.36), 0.055));\n"
            + "      accCol = acc; accGlow = 0.8;\n"
            + "    } else if (plan > 10.5 && plan < 11.5) {\n"
            + "      dAcc = sdSeg(p, headC + vec2(0.0, headR * 0.85), headC + vec2(0.0, headR + 0.16), 0.03);\n"
            + "      dAcc = min(dAcc, sdE(rot(p - (headC + vec2(-0.13, headR + 0.22)), 0.6), vec2(0.0), vec2(0.16, 0.07)));\n"
            + "      dAcc = min(dAcc, sdE(rot(p - (headC + vec2(0.13, headR + 0.24)), -0.6), vec2(0.0), vec2(0.16, 0.07)));\n"
            + "      accCol = vec3(0.35, 0.85, 0.40);\n"
            + "    } else if (plan > 9.5 && plan < 10.5) {\n"
            + "      dAcc = sdE(rot(p - (bodyC + vec2(-0.28, 0.30)), 0.5), vec2(0.0), vec2(0.10, 0.24));\n"
            + "      dAcc = min(dAcc, sdE(rot(p - (bodyC + vec2(-0.02, 0.40)), 0.1), vec2(0.0), vec2(0.10, 0.28)));\n"
            + "      dAcc = min(dAcc, sdE(rot(p - (bodyC + vec2(0.24, 0.32)), -0.4), vec2(0.0), vec2(0.09, 0.22)));\n"
            + "      accCol = acc; accGlow = 0.45;\n"
            + "    } else if (plan > 14.5) {\n"
            + "      vec2 crownC = headC + vec2(0.0, headR + 0.10);\n"
            + "      dAcc = sdE(p, crownC, vec2(0.20, 0.07));\n"
            + "      dAcc = min(dAcc, sdSeg(p, crownC + vec2(-0.16, 0.0), crownC + vec2(-0.18, 0.20), 0.045));\n"
            + "      dAcc = min(dAcc, sdSeg(p, crownC + vec2(0.0, 0.02), crownC + vec2(0.0, 0.26), 0.05));\n"
            + "      dAcc = min(dAcc, sdSeg(p, crownC + vec2(0.16, 0.0), crownC + vec2(0.18, 0.20), 0.045));\n"
            + "      dAcc = min(dAcc, sdC(p, crownC + vec2(0.0, 0.28), 0.05));\n"
            + "      accCol = vec3(1.0, 0.82, 0.30); accGlow = 0.35;\n"
            + "    } else if (plan > 8.5 && plan < 9.5) {\n"
            + "      dAcc = sdE(rot(p - (headC + vec2(-headR * 0.7, headR * 0.85)), 0.45), vec2(0.0), vec2(0.08, 0.20));\n"
            + "      dAcc = min(dAcc, sdE(rot(p - (headC + vec2(headR * 0.55, headR * 0.95)), -0.35), vec2(0.0), vec2(0.08, 0.20)));\n"
            + "      accCol = seco;\n"
            + "    } else if (plan > 5.5 && plan < 6.5) {\n"
            + "      dAcc = sdE(rot(p - (headC + vec2(-headR * 0.8, headR * 0.4)), 0.9), vec2(0.0), vec2(0.20, 0.08));\n"
            + "      dAcc = min(dAcc, sdE(rot(p - vec2(-0.05, 0.34), -0.3), vec2(0.0), vec2(0.30, 0.10)));\n"
            + "      accCol = acc;\n"
            + "    } else if (plan > 6.5 && plan < 7.5) {\n"
            + "      dAcc = sdE(p, bodyC + vec2(-0.04, 0.14), vec2(0.40, 0.34));\n"
            + "      accCol = seco;\n"
            + "    } else if (plan > 13.5 && plan < 14.5) {\n"
            + "      dAcc = sdC(p, vec2(0.52, -0.38), 0.17);\n"
            + "      dAcc = max(dAcc, -sdC(p, vec2(0.64, -0.30), 0.11));\n"
            + "      dAcc = min(dAcc, sdC(p, vec2(-0.55, -0.44), 0.13));\n"
            + "      accCol = prim;\n"
            + "    } else {\n"
            + "      dAcc = sdSeg(p, headC + vec2(-headR * 0.45, headR * 0.75), headC + vec2(-headR - hornLen, headR + hornLen * 0.8), 0.05);\n"
            + "      dAcc = min(dAcc, sdSeg(p, headC + vec2(headR * 0.25, headR * 0.9), headC + vec2(-headR * 0.1, headR + hornLen), 0.045));\n"
            + "      dAcc = min(dAcc, sdE(rot(p - (headC + vec2(-headR * 0.95, headR * 0.25)), 0.8), vec2(0.0), vec2(0.16, 0.07)));\n"
            + "    }\n"
            // carapace : motif sur le dôme
            + "    float dAll = min(min(dCore, dWing), min(dAcc, dTailTip));\n"
            + "    float aa = 0.014;\n"
            + "    float shape = smoothstep(aa, -aa, dAll);\n"
            + "    float shapeFar = smoothstep(aa, -aa, dWingFar);\n"
            + "    outCol = over(outCol, seco * 0.62, shapeFar * 0.9);\n"
            // couleur de base : dégradé + lumière directionnelle
            + "    vec3 col = mix(seco, prim, clamp(p.y * 0.9 + 0.55, 0.0, 1.0));\n"
            + "    col = mix(col, acc, clamp((p.x + p.y) * 0.35 + 0.18, 0.0, 0.45));\n"
            + "    if (dWing < dCore && dWing < dAcc) {\n"
            + "      col = mix(seco, acc, 0.35 + 0.30 * noise(wp * 5.0 + uSeed));\n"
            + "      float ribs = smoothstep(0.06, 0.0, abs(sin(atan(wp.y, wp.x) * 5.0)) * length(wp));\n"
            + "      col *= 1.0 - ribs * 0.25;\n"
            + "    }\n"
            + "    if (dTailTip < dCore && dTailTip < dAcc) { col = mix(acc, vec3(1.0), 0.25); }\n"
            + "    if (dAcc < dCore && dAcc < dWing) {\n"
            + "      col = accCol;\n"
            + "      if (plan > 6.5 && plan < 7.5) {\n"
            + "        float hex = noise(p * 9.0 + uSeed);\n"
            + "        col = mix(seco, acc, smoothstep(0.35, 0.75, hex) * 0.7);\n"
            + "      }\n"
            + "    }\n"
            // ventre clair + anneaux
            + "    float dBelly = sdE(p, bodyC + vec2(0.10, -0.13), bodyR * vec2(0.62, 0.68));\n"
            + "    float belly = smoothstep(0.02, -0.02, dBelly) * step(dCore, dWing);\n"
            + "    vec3 bellyCol = mix(vec3(1.0, 0.96, 0.86), acc, 0.18);\n"
            + "    bellyCol *= 0.92 + 0.08 * sin(p.y * 34.0);\n"
            + "    col = mix(col, bellyCol, belly * 0.92);\n"
            // motifs selon graine : taches / rayures / écailles
            + "    float patType = mod(uSeed, 3.0);\n"
            + "    float pat = 0.0;\n"
            + "    if (patType < 0.5) { pat = smoothstep(0.62, 0.78, noise(p * 6.5 + uSeed * 0.37)); }\n"
            + "    else if (patType < 1.5) { pat = smoothstep(0.55, 0.9, 0.5 + 0.5 * sin((p.x * 1.4 + p.y) * 15.0 + noise(p * 3.0) * 2.0)); }\n"
            + "    else { pat = smoothstep(0.7, 1.0, 0.5 + 0.5 * sin(p.x * 26.0) * sin(p.y * 26.0 + 1.3)); }\n"
            + "    col = mix(col, acc, pat * (1.0 - belly) * 0.38);\n"
            // relief : lumière haut-droite, reflet spéculaire, bord lumineux
            + "    float light = clamp(0.72 + (p.x * 0.35 + p.y * 0.55), 0.45, 1.22);\n"
            + "    col *= light;\n"
            + "    float spec = exp(-pow(length(p - (headC + vec2(-0.06, headR * 0.55))) * 4.5, 2.0));\n"
            + "    spec += exp(-pow(length(p - (bodyC + vec2(0.05, 0.20))) * 3.6, 2.0)) * 0.7;\n"
            + "    col += vec3(1.0) * spec * 0.28;\n"
            + "    float rim = smoothstep(0.09, 0.0, abs(dAll)) * clamp(p.x + p.y + 0.6, 0.0, 1.0);\n"
            + "    col += acc * rim * (0.25 + clamp(uRarity, 0.0, 6.0) * 0.07);\n"
            // holo rareté / shiny : reflet arc-en-ciel diagonal
            + "    if (uRarity > 2.5 || uShiny > 0.5) {\n"
            + "      float band = 0.5 + 0.5 * sin((p.x - p.y) * 7.0 - t * 1.8 * motion + phase);\n"
            + "      vec3 holo = 0.5 + 0.5 * cos(6.2831 * (band + vec3(0.0, 0.33, 0.67)));\n"
            + "      col = mix(col, holo, pow(band, 3.0) * (0.10 + uShiny * 0.16));\n"
            + "    }\n"
            // contour
            + "    float outlineW = mix(0.020, 0.032, uGiant);\n"
            + "    float outline = smoothstep(outlineW, outlineW * 0.4, abs(dAll + outlineW * 0.35));\n"
            + "    vec3 outlineCol = mix(seco * 0.45, vec3(1.0, 0.84, 0.35), uShiny * 0.8);\n"
            + "    col = mix(col, outlineCol, outline * 0.85);\n"
            + "    float bodyAlpha = shape;\n"
            + "    if (plan > 12.5 && plan < 13.5) { bodyAlpha *= 0.86; }\n"
            + "    if (uHatch >= 0.0) { bodyAlpha *= smoothstep(0.30, 0.80, uHatch); }\n"
            + "    if (uSilhouette > 0.5) { col = vec3(0.05, 0.06, 0.14); }\n"
            + "    outCol = over(outCol, col, bodyAlpha);\n"
            // visage : œil (clignement), narine, bouche, dent, joue
            + "    float blinkCycle = fract(t * 0.23 * motion + hash1(uSeed + 9.0));\n"
            + "    float blink = mix(1.0, 0.12, smoothstep(0.0, 0.03, blinkCycle) * smoothstep(0.09, 0.05, blinkCycle));\n"
            + "    vec2 eyeC = headC + vec2(headR * 0.38, headR * 0.18);\n"
            + "    float eyeR = headR * mix(0.34, 0.26, stageF);\n"
            + "    if (uSilhouette > 0.5) {\n"
            + "      float glowEye = smoothstep(eyeR * 0.5, 0.0, length(p - eyeC));\n"
            + "      outCol = over(outCol, acc * 1.4, glowEye * bodyAlpha);\n"
            + "    } else {\n"
            + "      float dEyeW = sdE(p, eyeC, vec2(eyeR, eyeR * 1.12 * blink));\n"
            + "      outCol = over(outCol, vec3(1.0), smoothstep(0.012, -0.012, dEyeW) * bodyAlpha);\n"
            + "      float look = sin(t * 0.6 + phase) * eyeR * 0.22 * motion;\n"
            + "      vec2 irisC = eyeC + vec2(look + eyeR * 0.18, 0.0);\n"
            + "      float dIris = sdC(p, irisC, eyeR * 0.62 * blink + 0.001);\n"
            + "      outCol = over(outCol, mix(acc, seco, 0.35), smoothstep(0.010, -0.010, dIris) * bodyAlpha);\n"
            + "      float dPupil = sdE(p, irisC, vec2(eyeR * 0.26, eyeR * 0.44 * blink + 0.001));\n"
            + "      outCol = over(outCol, vec3(0.04, 0.03, 0.08), smoothstep(0.008, -0.008, dPupil) * bodyAlpha);\n"
            + "      float hl = smoothstep(eyeR * 0.30, 0.0, length(p - (irisC + vec2(-eyeR * 0.22, eyeR * 0.30))));\n"
            + "      outCol = over(outCol, vec3(1.0), hl * 0.95 * bodyAlpha);\n"
            + "      float nostril = smoothstep(0.022, 0.0, length(p - (snoutC + vec2(headR * 0.42, headR * 0.16))));\n"
            + "      outCol = over(outCol, seco * 0.5, nostril * bodyAlpha);\n"
            + "      float mouth = sdSeg(p, snoutC + vec2(headR * 0.55, -headR * 0.30), snoutC + vec2(-headR * 0.25, -headR * 0.42), 0.014);\n"
            + "      outCol = over(outCol, seco * 0.45, smoothstep(0.010, -0.010, mouth) * bodyAlpha * 0.8);\n"
            + "      float tooth = sdE(p, snoutC + vec2(headR * 0.30, -headR * 0.52), vec2(0.028, 0.055));\n"
            + "      outCol = over(outCol, vec3(1.0, 0.99, 0.94), smoothstep(0.008, -0.008, tooth) * bodyAlpha);\n"
            + "      float cheek = exp(-pow(length(p - (headC + vec2(headR * 0.05, -headR * 0.38))) * 6.0, 2.0));\n"
            + "      outCol = over(outCol, vec3(1.0, 0.55, 0.60), cheek * (0.30 - stageF * 0.14 + uShiny * 0.15) * bodyAlpha);\n"
            + "    }\n"
            + "    if (accGlow > 0.0) {\n"
            + "      float g = smoothstep(0.10, 0.0, dAcc) * accGlow * (0.7 + 0.3 * sin(t * 3.0 + phase));\n"
            + "      outCol = over(outCol, accCol, g * 0.5);\n"
            + "    }\n"
            // particules élémentaires en orbite (bornées par qualité)
            + "    float pCount = mix(4.0, mix(8.0, 14.0, step(1.5, uQuality)), step(0.5, uQuality));\n"
            + "    pCount += clamp(uRarity, 0.0, 6.0) * 0.8 + uShiny * 3.0;\n"
            + "    float parts = orbitParticles(p, t * motion, uSeed, min(pCount, 16.0), 0.78);\n"
            + "    outCol = over(outCol, mix(acc, vec3(1.0, 0.90, 0.45), uShiny), parts * (0.35 + clamp(uRarity, 0.0, 6.0) * 0.08));\n"
            + "  } else if (uKind < 1.5) {\n"
            // ================= œuf =================
            + "    float wobble = sin(t * 2.0 + phase) * 0.035 * motion;\n"
            + "    if (uHatch >= 0.0) { wobble += sin(t * 22.0) * 0.05 * smoothstep(0.15, 0.7, uHatch) * motion; }\n"
            + "    vec2 ep = rot(p, wobble);\n"
            + "    float shadow = smoothstep(0.0, -0.05, sdE(vUv, vec2(0.0, -0.66), vec2(0.42, 0.09)));\n"
            + "    outCol = over(outCol, vec3(0.02, 0.03, 0.08), shadow * 0.28);\n"
            + "    float glowStr = 0.14 + clamp(uRarity, 0.0, 6.0) * 0.05 + uShiny * 0.18;\n"
            + "    if (uHatch >= 0.0) { glowStr += uHatch * 0.45; }\n"
            + "    outCol = over(outCol, acc, exp(-length(p) * 2.0) * glowStr * (0.85 + 0.15 * sin(t * 2.8 + phase)));\n"
            // coquille : ovale resserré en haut, sommet qui se soulève à l'éclosion
            + "    vec2 sp = ep;\n"
            + "    float lift = 0.0;\n"
            + "    if (uHatch >= 0.0) { lift = smoothstep(0.55, 0.95, uHatch); }\n"
            + "    if (sp.y > 0.16) { sp.y -= lift * 0.20; sp.x -= lift * 0.10; }\n"
            + "    vec2 tq = vec2(sp.x * (1.0 + 0.28 * smoothstep(0.0, 0.62, sp.y)), sp.y);\n"
            + "    float dEgg = sdE(tq, vec2(0.0, -0.02), vec2(0.44, 0.60));\n"
            + "    float shape = smoothstep(0.014, -0.014, dEgg);\n"
            + "    vec3 col = mix(mix(vec3(1.0, 0.97, 0.90), prim, 0.35), prim, clamp(sp.y * 0.7 + 0.45, 0.0, 1.0));\n"
            + "    float patType = mod(uSeed, 3.0);\n"
            + "    float pat = 0.0;\n"
            + "    if (patType < 0.5) { pat = smoothstep(0.58, 0.76, noise(sp * 7.0 + uSeed * 0.41)); }\n"
            + "    else if (patType < 1.5) { pat = smoothstep(0.6, 0.95, 0.5 + 0.5 * sin(sp.y * 16.0 + sin(sp.x * 9.0) * 1.5)); }\n"
            + "    else { pat = smoothstep(0.75, 0.98, 0.5 + 0.5 * sin(atan(sp.y, sp.x) * 6.0 + uSeed) * sin(length(sp) * 12.0)); }\n"
            + "    col = mix(col, acc, pat * 0.55);\n"
            + "    col = mix(col, seco, smoothstep(0.25, -0.55, sp.y) * 0.35);\n"
            + "    float light = clamp(0.78 + sp.x * 0.30 + sp.y * 0.45, 0.5, 1.2);\n"
            + "    col *= light;\n"
            + "    float spec = exp(-pow(length(sp - vec2(-0.16, 0.30)) * 4.2, 2.0));\n"
            + "    col += vec3(1.0) * spec * 0.35;\n"
            + "    float outline = smoothstep(0.020, 0.008, abs(dEgg + 0.007));\n"
            + "    col = mix(col, mix(seco * 0.5, vec3(1.0, 0.84, 0.35), uShiny * 0.8), outline * 0.8);\n"
            + "    if (uSilhouette > 0.5) { col = vec3(0.05, 0.06, 0.14); }\n"
            + "    float eggAlpha = shape;\n"
            + "    if (uHatch >= 0.0) { eggAlpha *= 1.0 - smoothstep(0.82, 1.0, uHatch) * 0.85; }\n"
            + "    outCol = over(outCol, col, eggAlpha);\n"
            // fissures lumineuses pendant l'éclosion
            + "    if (uHatch > 0.02) {\n"
            + "      float crackW = mix(0.006, 0.030, uHatch);\n"
            + "      float dc = sdSeg(ep, vec2(-0.36, 0.20), vec2(-0.18, 0.08), crackW);\n"
            + "      dc = min(dc, sdSeg(ep, vec2(-0.18, 0.08), vec2(-0.02, 0.24), crackW));\n"
            + "      dc = min(dc, sdSeg(ep, vec2(-0.02, 0.24), vec2(0.16, 0.10), crackW));\n"
            + "      dc = min(dc, sdSeg(ep, vec2(0.16, 0.10), vec2(0.34, 0.22), crackW));\n"
            + "      dc = min(dc, sdSeg(ep, vec2(-0.02, 0.24), vec2(0.04, 0.44), crackW * 0.8));\n"
            + "      dc = min(dc, sdSeg(ep, vec2(0.16, 0.10), vec2(0.24, -0.10), crackW * 0.8));\n"
            + "      float crack = smoothstep(0.012, -0.012, dc) * shape;\n"
            + "      float crackGlow = smoothstep(0.09, 0.0, dc) * shape;\n"
            + "      outCol = over(outCol, acc, crackGlow * uHatch * 0.55);\n"
            + "      outCol = over(outCol, vec3(1.0, 0.97, 0.85), crack * (0.35 + uHatch * 0.65));\n"
            + "      float burst = exp(-length(p) * 2.6) * pow(uHatch, 2.0) * 0.8;\n"
            + "      outCol = over(outCol, vec3(1.0, 0.92, 0.65), burst);\n"
            + "    }\n"
            + "    float pCount = mix(3.0, mix(6.0, 11.0, step(1.5, uQuality)), step(0.5, uQuality));\n"
            + "    float parts = orbitParticles(p, t * motion * 0.8, uSeed + 21.0, pCount, 0.72);\n"
            + "    outCol = over(outCol, acc, parts * 0.45);\n"
            + "  } else if (uKind < 2.5) {\n"
            // ================= aura / glow seul =================
            + "    float r = length(p);\n"
            + "    float ang = atan(p.y, p.x);\n"
            + "    float pulse = 0.85 + 0.15 * sin(t * 2.6 + phase);\n"
            + "    outCol = over(outCol, acc, exp(-r * 2.3) * (0.30 + clamp(uRarity, 0.0, 6.0) * 0.06 + uShiny * 0.15) * pulse);\n"
            + "    float ring1 = smoothstep(0.030, 0.0, abs(r - 0.66)) * (0.5 + 0.5 * sin(ang * 12.0 - t * 2.4 * motion));\n"
            + "    float ring2 = smoothstep(0.020, 0.0, abs(r - 0.84)) * (0.5 + 0.5 * sin(ang * 18.0 + t * 1.7 * motion));\n"
            + "    outCol = over(outCol, mix(acc, vec3(1.0, 0.88, 0.45), uShiny), ring1 * 0.65 + ring2 * 0.45);\n"
            + "    float rays = pow(0.5 + 0.5 * sin(ang * 14.0 + t * 0.6 * motion), 3.0) * exp(-r * 1.8);\n"
            + "    outCol = over(outCol, prim, rays * 0.30);\n"
            + "    float pCount = mix(4.0, mix(9.0, 16.0, step(1.5, uQuality)), step(0.5, uQuality));\n"
            + "    float parts = orbitParticles(p, t * motion, uSeed + 7.0, pCount, 0.76);\n"
            + "    outCol = over(outCol, mix(acc, vec3(1.0), 0.35), parts * 0.7);\n"
            + "  } else {\n"
            // ================= portail =================
            + "    float r = length(p);\n"
            + "    float ang = atan(p.y, p.x);\n"
            + "    float swirl = 0.5 + 0.5 * sin(ang * 3.0 + r * 10.0 - t * 2.2 * motion);\n"
            + "    vec3 inner = mix(seco, acc, swirl);\n"
            + "    float disc = smoothstep(0.72, 0.66, r);\n"
            + "    outCol = over(outCol, inner, disc * (0.45 + swirl * 0.35));\n"
            + "    outCol = over(outCol, vec3(1.0), exp(-r * 3.4) * 0.55 * (0.85 + 0.15 * sin(t * 3.0 + phase)));\n"
            + "    float ring1 = smoothstep(0.045, 0.0, abs(r - 0.74)) * (0.55 + 0.45 * sin(ang * 10.0 + t * 2.8 * motion));\n"
            + "    float ring2 = smoothstep(0.028, 0.0, abs(r - 0.90)) * (0.55 + 0.45 * sin(ang * 16.0 - t * 2.0 * motion));\n"
            + "    outCol = over(outCol, mix(acc, vec3(1.0, 0.88, 0.45), uShiny), ring1 * 0.9 + ring2 * 0.6);\n"
            + "    outCol = over(outCol, prim, exp(-r * 1.7) * 0.28);\n"
            + "    float pCount = mix(5.0, mix(10.0, 16.0, step(1.5, uQuality)), step(0.5, uQuality));\n"
            + "    float parts = orbitParticles(p, t * motion * 1.3, uSeed + 31.0, pCount, 0.88);\n"
            + "    outCol = over(outCol, mix(acc, vec3(1.0), 0.4), parts * 0.8);\n"
            + "  }\n"
            + "  float finalA = clamp(outCol.a, 0.0, 1.0) * clamp(uAlpha, 0.0, 1.0);\n"
            + "  if (finalA < 0.01) discard;\n" // aucun carré de couleur résiduel
            + "  vec3 finalRgb = outCol.a > 0.001 ? outCol.rgb / outCol.a : vec3(0.0);\n"
            + "  gl_FragColor = vec4(finalRgb * finalA, finalA);\n" // prémultiplié
            + "}\n";

    // ------------------------------------------------------------------ état

    /** Instantané immuable lu par le thread GL. */
    private static final class State {
        final List<Sprite> sprites;
        final int mode;
        final int quality;
        final boolean calm;
        final float hatchProgress;
        final Sprite hatchEgg;
        final Sprite hatchCreature;

        State(List<Sprite> sprites, int mode, int quality, boolean calm,
              float hatchProgress, Sprite hatchEgg, Sprite hatchCreature) {
            this.sprites = sprites;
            this.mode = mode;
            this.quality = quality;
            this.calm = calm;
            this.hatchProgress = hatchProgress;
            this.hatchEgg = hatchEgg;
            this.hatchCreature = hatchCreature;
        }
    }

    private final Object lock = new Object();
    private volatile State state = new State(
            Collections.<Sprite>emptyList(), 0, 1, false, -1f, null, null);
    private volatile boolean ready;
    private long lastRenderRequestMs;
    private final LeafRenderer renderer = new LeafRenderer();

    public LeafGLView(Context context) {
        super(context);
        try {
            setEGLContextClientVersion(2);
            setEGLConfigChooser(8, 8, 8, 0, 0, 0); // RGB888 opaque, pas de depth/stencil
            getHolder().setFormat(PixelFormat.OPAQUE);
            setZOrderOnTop(false); // 9.0 : fond seulement, le Canvas dessine devant
            setClickable(false);
            setFocusable(false);
            setFocusableInTouchMode(false);
            setPreserveEGLContextOnPause(false); // contexte recréé proprement au retour
            setRenderer(renderer);
            setRenderMode(RENDERMODE_WHEN_DIRTY);
        } catch (Throwable t) {
            // Pas de GL disponible : vue transparente, le Canvas assure tout.
            Log.w(TAG, "OpenGL indisponible, fallback Canvas", t);
        }
    }

    /**
     * Remplace la scène. mode : 0 aucun fond, 1 île, 2 inventaire/index,
     * 3 œufs, 4 chargement/éclosion. quality : 0 calme, 1 équilibré, 2 élevé.
     * Le rendu n'est demandé qu'au rythme de la qualité (ou immédiatement si
     * le mode/la qualité/le nombre de sprites change) : jamais de boucle busy.
     */
    public void setScene(List<Sprite> sprites, int mode, int quality, boolean calm) {
        try {
            int q = clampInt(quality, 0, 2);
            int m = clampInt(mode, 0, 4);
            List<Sprite> clean = sanitize(sprites, maxSprites(q, calm));
            boolean important;
            synchronized (lock) {
                State prev = state;
                important = prev.mode != m || prev.quality != q || prev.calm != calm
                        || prev.sprites.size() != clean.size();
                state = new State(clean, m, q, calm,
                        prev.hatchProgress, prev.hatchEgg, prev.hatchCreature);
            }
            maybeRequestRender(q, calm, important);
        } catch (Throwable t) {
            Log.w(TAG, "setScene ignoré", t);
        }
    }

    /**
     * Overlay d'éclosion centré sur la surface (coordonnées des sprites
     * ignorées). progress &lt; 0 désactive ; sinon 0..1 : fissures, lumière,
     * particules, puis révélation de la créature.
     */
    public void setHatch(float progress, Sprite egg, Sprite creature) {
        try {
            float p = (Float.isNaN(progress) || Float.isInfinite(progress)) ? -1f
                    : (progress < 0f ? -1f : Math.min(progress, 1f));
            Sprite cleanEgg = sanitizeOne(egg);
            Sprite cleanCreature = sanitizeOne(creature);
            boolean important;
            int q;
            boolean calm;
            synchronized (lock) {
                State prev = state;
                important = (prev.hatchProgress < 0f) != (p < 0f)
                        || Math.abs(prev.hatchProgress - p) >= 0.05f
                        || p >= 1f;
                q = prev.quality;
                calm = prev.calm;
                state = new State(prev.sprites, prev.mode, prev.quality, prev.calm,
                        p, cleanEgg, cleanCreature);
            }
            maybeRequestRender(q, calm, important);
        } catch (Throwable t) {
            Log.w(TAG, "setHatch ignoré", t);
        }
    }

    /** Vrai quand la surface GL existe et que les programmes sont liés. */
    public boolean isReady() {
        return ready;
    }

    @Override
    public void onPause() {
        ready = false;
        try {
            super.onPause();
        } catch (Throwable ignored) {
            // ne jamais planter l'activité pour la couche GL
        }
    }

    @Override
    public void onResume() {
        try {
            super.onResume();
            requestRender();
        } catch (Throwable ignored) {
            // idem
        }
    }

    // ------------------------------------------------------------------ bornes

    private static int maxSprites(int quality, boolean calm) {
        if (calm || quality <= 0) return 48;
        if (quality == 1) return 96;
        return 160;
    }

    private static long frameIntervalMs(int quality, boolean calm) {
        if (calm || quality <= 0) return 100L;  // ~10 fps
        if (quality == 1) return 33L;          // ~30 fps
        return 16L;                             // ~60 fps
    }

    private void maybeRequestRender(int quality, boolean calm, boolean important) {
        long now = SystemClock.uptimeMillis();
        synchronized (lock) {
            if (!important && now - lastRenderRequestMs < frameIntervalMs(quality, calm)) {
                return;
            }
            lastRenderRequestMs = now;
        }
        try {
            requestRender();
        } catch (Throwable ignored) {
            // surface pas encore là : le prochain setScene redemandera
        }
    }

    private static int clampInt(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static float clampFloat(float v, float lo, float hi, float fallback) {
        if (Float.isNaN(v) || Float.isInfinite(v)) return fallback;
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static boolean finite(float v) {
        return !Float.isNaN(v) && !Float.isInfinite(v);
    }

    private static List<Sprite> sanitize(List<Sprite> in, int max) {
        if (in == null || in.isEmpty()) return Collections.emptyList();
        ArrayList<Sprite> out = new ArrayList<Sprite>(Math.min(in.size(), max));
        for (Sprite s : in) {
            if (out.size() >= max) break;
            Sprite c = sanitizeOne(s);
            if (c != null) out.add(c);
        }
        return Collections.unmodifiableList(out);
    }

    /** Copie bornée d'un sprite, ou null s'il est inutilisable (NaN/infini). */
    private static Sprite sanitizeOne(Sprite s) {
        if (s == null) return null;
        if (!finite(s.x) || !finite(s.y) || !finite(s.size)) return null;
        Sprite c = new Sprite(
                clampFloat(s.x, -4096f, 8192f, 0f),
                clampFloat(s.y, -4096f, 8192f, 0f),
                clampFloat(s.size, 8f, 1400f, 64f),
                clampInt(s.kind, 0, 3),
                s.seed,
                clampInt(s.element, 0, 9),
                clampInt(s.rarity, 0, 8),
                clampInt(s.plan, 0, 15),
                clampInt(s.stage, 0, 6),
                s.shiny, s.giant, s.silhouette);
        c.alpha = clampFloat(s.alpha, 0f, 1f, 1f);
        return c;
    }

    // ------------------------------------------------------------------ renderer

    private static final class GlProgram {
        int id;
        int aPos, uCenter, uHalfSize, uTime, uMode, uQuality, uCalm, uAspect;
        int uKind, uSeed, uElement, uRarity, uPlan, uStage;
        int uShiny, uGiant, uSilhouette, uAlpha, uHatch;

        boolean valid() {
            return id != 0;
        }
    }

    private final class LeafRenderer implements Renderer {
        private GlProgram bgProgram;
        private GlProgram spriteProgram;
        private FloatBuffer quad;
        private int surfaceW = 1;
        private int surfaceH = 1;
        private float animTime;
        private long lastFrameMs;

        @Override
        public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            // Contexte (re)créé : tout est reconstruit, rien n'est supposé survivre.
            ready = false;
            try {
                GLES20.glDisable(GLES20.GL_DEPTH_TEST);
                GLES20.glDisable(GLES20.GL_CULL_FACE);
                GLES20.glEnable(GLES20.GL_BLEND);
                // Sorties prémultipliées dans les shaders.
                GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
                GLES20.glClearColor(0.05f, 0.17f, 0.12f, 1f);

                float[] verts = {-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f};
                ByteBuffer bb = ByteBuffer.allocateDirect(verts.length * 4);
                bb.order(ByteOrder.nativeOrder());
                quad = bb.asFloatBuffer();
                quad.put(verts);
                quad.position(0);

                bgProgram = buildProgram(VERTEX_SHADER, BACKGROUND_FRAGMENT_SHADER);
                spriteProgram = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER);
                lastFrameMs = SystemClock.uptimeMillis();
                ready = bgProgram.valid() && spriteProgram.valid();
                if (!ready) {
                    Log.w(TAG, "Shaders non liés, fallback Canvas");
                }
            } catch (Throwable t) {
                ready = false;
                Log.w(TAG, "onSurfaceCreated en échec, fallback Canvas", t);
            }
        }

        @Override
        public void onSurfaceChanged(GL10 gl, int width, int height) {
            try {
                surfaceW = Math.max(1, width);
                surfaceH = Math.max(1, height);
                GLES20.glViewport(0, 0, surfaceW, surfaceH);
            } catch (Throwable t) {
                Log.w(TAG, "onSurfaceChanged ignoré", t);
            }
        }

        @Override
        public void onDrawFrame(GL10 gl) {
            try {
                State s = state;
                long now = SystemClock.uptimeMillis();
                float dt = Math.min(0.1f, Math.max(0f, (now - lastFrameMs) / 1000f));
                lastFrameMs = now;
                float speed = s.calm ? 0.35f : (s.quality <= 0 ? 0.55f : 1f);
                animTime = (animTime + dt * speed) % 3600f;

                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
                if (!ready || quad == null) return;

                int bgMode = s.mode;
                if (bgMode == 0 && s.hatchProgress >= 0f) bgMode = 4;
                if (bgMode != 0 && bgProgram.valid()) {
                    drawBackground(s, bgMode);
                }
                if (spriteProgram.valid()) {
                    // Auras et portails d'abord (derrière), puis créatures et œufs.
                    for (Sprite sp : s.sprites) {
                        if (sp.kind >= 2) drawSprite(s, sp, sp.x, sp.y, sp.size, sp.alpha, -1f);
                    }
                    for (Sprite sp : s.sprites) {
                        if (sp.kind < 2) drawSprite(s, sp, sp.x, sp.y, sp.size, sp.alpha, -1f);
                    }
                    if (s.hatchProgress >= 0f) drawHatch(s);
                }
            } catch (Throwable t) {
                // Jamais de crash depuis le thread GL : on efface et on continue.
                ready = false;
                try {
                    GLES20.glClearColor(0.05f, 0.17f, 0.12f, 1f);
                    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
                } catch (Throwable ignored) {
                    // contexte perdu : onSurfaceCreated reconstruira
                }
                Log.w(TAG, "onDrawFrame en échec, fallback Canvas", t);
            }
        }

        private void drawBackground(State s, int mode) {
            GlProgram p = bgProgram;
            GLES20.glUseProgram(p.id);
            GLES20.glUniform2f(p.uCenter, 0f, 0f);
            GLES20.glUniform2f(p.uHalfSize, 1f, 1f);
            GLES20.glUniform1f(p.uTime, animTime);
            GLES20.glUniform1f(p.uMode, mode);
            GLES20.glUniform1f(p.uQuality, s.quality);
            GLES20.glUniform1f(p.uCalm, s.calm ? 1f : 0f);
            GLES20.glUniform1f(p.uAspect, (float) surfaceW / (float) surfaceH);
            drawQuad(p);
        }

        private void drawHatch(State s) {
            float prog = clampFloat(s.hatchProgress, 0f, 1f, 0f);
            float cx = surfaceW * 0.5f;
            float cy = surfaceH * 0.48f;
            float base = Math.min(surfaceW, surfaceH) * 0.62f;

            Sprite egg = s.hatchEgg;
            Sprite creature = s.hatchCreature;
            if (egg == null && creature == null) {
                egg = new Sprite(cx, cy, base, 1, 1, 9, 3, 0, 0, false, false, false);
            }
            if (egg == null) {
                egg = new Sprite(cx, cy, base, 1, creature.seed, creature.element,
                        creature.rarity, 0, 0, creature.shiny, false, false);
            }
            if (creature == null) {
                creature = new Sprite(cx, cy, base, 0, egg.seed, egg.element,
                        egg.rarity, 0, 0, egg.shiny, false, false);
            }

            // Halo de révélation derrière, au plus fort vers la fin.
            Sprite aura = new Sprite(cx, cy, base * 1.8f, 2, creature.seed,
                    creature.element, creature.rarity, 0, 0, creature.shiny, false, false);
            float auraAlpha = 0.25f + 0.75f * (float) Math.sin(Math.min(1f, prog) * Math.PI * 0.5);
            drawSprite(s, aura, cx, cy, aura.size, auraAlpha, -1f);

            float creatureScale = 0.55f + 0.45f * smooth01((prog - 0.30f) / 0.55f);
            if (prog > 0.30f) {
                drawSprite(s, creature, cx, cy - base * 0.04f,
                        base * 0.98f * creatureScale, creature.alpha, prog);
            }
            float eggAlpha = egg.alpha * (1f - smooth01((prog - 0.80f) / 0.20f));
            if (eggAlpha > 0.01f) {
                drawSprite(s, egg, cx, cy, base * (1f - prog * 0.10f), eggAlpha, prog);
            }
        }

        private float smooth01(float v) {
            float c = clampFloat(v, 0f, 1f, 0f);
            return c * c * (3f - 2f * c);
        }

        private void drawSprite(State s, Sprite sp, float xPx, float yPx,
                                float sizePx, float alpha, float hatch) {
            GlProgram p = spriteProgram;
            float halfPx = clampFloat(sizePx, 8f, 1600f, 64f) * 0.5f; // quad = taille demandée, pas 1,44x
            float cx = xPx / surfaceW * 2f - 1f;
            float cy = 1f - yPx / surfaceH * 2f;
            float halfX = halfPx / surfaceW * 2f;
            float halfY = halfPx / surfaceH * 2f;
            // Hors écran loin : on ne dessine pas.
            if (cx + halfX < -1.05f || cx - halfX > 1.05f
                    || cy + halfY < -1.05f || cy - halfY > 1.05f) {
                return;
            }
            GLES20.glUseProgram(p.id);
            GLES20.glUniform2f(p.uCenter, cx, cy);
            GLES20.glUniform2f(p.uHalfSize, halfX, halfY);
            GLES20.glUniform1f(p.uTime, animTime);
            GLES20.glUniform1f(p.uKind, sp.kind);
            GLES20.glUniform1f(p.uSeed, (sp.seed & 0x7fffffff) % 9973);
            GLES20.glUniform1f(p.uElement, sp.element);
            GLES20.glUniform1f(p.uRarity, sp.rarity);
            GLES20.glUniform1f(p.uPlan, sp.plan);
            GLES20.glUniform1f(p.uStage, sp.stage);
            GLES20.glUniform1f(p.uShiny, sp.shiny ? 1f : 0f);
            GLES20.glUniform1f(p.uGiant, sp.giant ? 1f : 0f);
            GLES20.glUniform1f(p.uSilhouette, sp.silhouette ? 1f : 0f);
            GLES20.glUniform1f(p.uAlpha, clampFloat(alpha, 0f, 1f, 1f));
            GLES20.glUniform1f(p.uHatch, hatch);
            GLES20.glUniform1f(p.uQuality, s.quality);
            GLES20.glUniform1f(p.uCalm, s.calm ? 1f : 0f);
            drawQuad(p);
        }

        private void drawQuad(GlProgram p) {
            quad.position(0);
            GLES20.glEnableVertexAttribArray(p.aPos);
            GLES20.glVertexAttribPointer(p.aPos, 2, GLES20.GL_FLOAT, false, 0, quad);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
            GLES20.glDisableVertexAttribArray(p.aPos);
        }

        private GlProgram buildProgram(String vertexSrc, String fragmentSrc) {
            GlProgram p = new GlProgram();
            int vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc);
            int fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc);
            if (vs == 0 || fs == 0) {
                if (vs != 0) GLES20.glDeleteShader(vs);
                if (fs != 0) GLES20.glDeleteShader(fs);
                return p;
            }
            int id = GLES20.glCreateProgram();
            if (id == 0) {
                GLES20.glDeleteShader(vs);
                GLES20.glDeleteShader(fs);
                return p;
            }
            GLES20.glAttachShader(id, vs);
            GLES20.glAttachShader(id, fs);
            GLES20.glLinkProgram(id);
            int[] status = new int[1];
            GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, status, 0);
            GLES20.glDeleteShader(vs);
            GLES20.glDeleteShader(fs);
            if (status[0] == 0) {
                Log.w(TAG, "Lien shader échoué: " + GLES20.glGetProgramInfoLog(id));
                GLES20.glDeleteProgram(id);
                return p;
            }
            p.id = id;
            p.aPos = GLES20.glGetAttribLocation(id, "aPos");
            p.uCenter = GLES20.glGetUniformLocation(id, "uCenter");
            p.uHalfSize = GLES20.glGetUniformLocation(id, "uHalfSize");
            p.uTime = GLES20.glGetUniformLocation(id, "uTime");
            p.uMode = GLES20.glGetUniformLocation(id, "uMode");
            p.uQuality = GLES20.glGetUniformLocation(id, "uQuality");
            p.uCalm = GLES20.glGetUniformLocation(id, "uCalm");
            p.uAspect = GLES20.glGetUniformLocation(id, "uAspect");
            p.uKind = GLES20.glGetUniformLocation(id, "uKind");
            p.uSeed = GLES20.glGetUniformLocation(id, "uSeed");
            p.uElement = GLES20.glGetUniformLocation(id, "uElement");
            p.uRarity = GLES20.glGetUniformLocation(id, "uRarity");
            p.uPlan = GLES20.glGetUniformLocation(id, "uPlan");
            p.uStage = GLES20.glGetUniformLocation(id, "uStage");
            p.uShiny = GLES20.glGetUniformLocation(id, "uShiny");
            p.uGiant = GLES20.glGetUniformLocation(id, "uGiant");
            p.uSilhouette = GLES20.glGetUniformLocation(id, "uSilhouette");
            p.uAlpha = GLES20.glGetUniformLocation(id, "uAlpha");
            p.uHatch = GLES20.glGetUniformLocation(id, "uHatch");
            return p;
        }

        private int compileShader(int type, String src) {
            int id = GLES20.glCreateShader(type);
            if (id == 0) return 0;
            GLES20.glShaderSource(id, src);
            GLES20.glCompileShader(id);
            int[] status = new int[1];
            GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0);
            if (status[0] == 0) {
                Log.w(TAG, "Compilation shader échouée: " + GLES20.glGetShaderInfoLog(id));
                GLES20.glDeleteShader(id);
                return 0;
            }
            return id;
        }
    }
}
