package com.leafvibe.leaf1game2d;

import android.content.Context;
import android.graphics.PixelFormat;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * LeafDragons 10.1 — créatures et œufs OpenGL ES 2.0 en maillage TRIANGULÉ.
 *
 * <p>Remplace définitivement le sprite SDF plein cadre des versions
 * 8.0–10.0. Ce sprite dessinait un quad couvrant toute la carte et
 * calculait la silhouette dans le fragment shader avec des smoothstep à
 * bords inversés (edge0 &gt; edge1), dont le résultat est indéfini en
 * GLSL ES : sur le pilote du Samsung, le masque alpha devenait plein
 * cadre selon la graine et le plan corporel, d'où les grands carrés de
 * couleur sur l'index, le combat et le royaume.</p>
 *
 * <p>Ici, aucun quad de sprite : {@link CreatureMesh} construit la forme
 * réelle (corps, tête, museau, cornes, ailes, pattes, queue, ventre,
 * écailles, motifs, yeux, particules) en triangles colorés par sommet,
 * dessinés en GL_TRIANGLES. Hors de la silhouette, il n'y a aucun
 * triangle : un carré plein est géométriquement impossible.</p>
 *
 * <p>Chaque sprite porte un clip en pixels écran (carte, panneau d'île,
 * colonne de combat). Le renderer intersecte bornes, clip et surface,
 * ignore les sprites hors écran (culling au scroll) et applique
 * glScissor par sprite : rien ne déborde sur en-tête, navigation ou
 * boutons. Une seule source visible ; repli Canvas si GL indisponible,
 * jamais les deux. Aucune exception ne sort d'ici.</p>
 *
 * <p>Coordonnées : pixels écran, x/y = centre, size = largeur totale.</p>
 */
public final class LeafGLView extends GLSurfaceView {

    private static final String TAG = "LeafGLView";

    /** Sprite maillé. kind : 0 créature, 1 œuf, 2 aura, 3 portail. */
    public static final class Sprite {
        public float x, y, size, alpha;
        public int kind, seed, element, rarity, plan, stage;
        public boolean shiny, giant, silhouette, flip;
        public float clipL, clipT, clipR, clipB;
        public float hatch;

        public Sprite(float x, float y, float size, int kind, int seed, int element,
                      int rarity, int plan, int stage,
                      boolean shiny, boolean giant, boolean silhouette) {
            this.x = x; this.y = y; this.size = size;
            this.kind = kind; this.seed = seed;
            this.element = element; this.rarity = rarity;
            this.plan = plan; this.stage = stage;
            this.shiny = shiny; this.giant = giant; this.silhouette = silhouette;
            this.alpha = 1f; this.flip = false; this.hatch = -1f;
            this.clipL = -1e6f; this.clipT = -1e6f;
            this.clipR = 1e6f; this.clipB = 1e6f;
        }

        public Sprite clip(float l, float t, float r, float b) {
            clipL = l; clipT = t; clipR = r; clipB = b;
            return this;
        }

        public Sprite flip(boolean f) { flip = f; return this; }
    }

    // Vertex : position locale + couleur + partie du corps. Animation
    // bornée (respiration, aile, queue, particules), clamp final [-1,1].
    public static final String VERTEX_SHADER =
            "attribute vec2 aPos;\n"
            + "attribute vec4 aColor;\n"
            + "attribute float aPart;\n"
            + "uniform vec2 uCenter;\n"
            + "uniform vec2 uHalfSize;\n"
            + "uniform float uTime;\n"
            + "uniform float uPhase;\n"
            + "uniform float uFlip;\n"
            + "uniform float uAlpha;\n"
            + "uniform float uCalm;\n"
            + "varying vec4 vColor;\n"
            + "void main(){\n"
            + "  vec2 p = aPos;\n"
            + "  float amp = uCalm > 0.5 ? 0.0 : 1.0;\n"
            + "  float t = uTime * 2.1 + uPhase;\n"
            + "  p *= 1.0 + 0.012 * sin(t * 1.35) * amp;\n"
            + "  p.y += sin(t) * 0.014 * amp;\n"
            + "  if (aPart > 0.5 && aPart < 1.5) {\n"
            + "    float ang = sin(t * 2.7) * 0.10 * amp;\n"
            + "    vec2 piv = vec2(-0.05, 0.14);\n"
            + "    vec2 q = p - piv;\n"
            + "    float cs = cos(ang); float sn = sin(ang);\n"
            + "    p = piv + vec2(q.x * cs - q.y * sn, q.x * sn + q.y * cs);\n"
            + "  } else if (aPart > 1.5 && aPart < 2.5) {\n"
            + "    p.y += sin(t * 1.8 + p.x * 3.2) * 0.020 * amp;\n"
            + "  } else if (aPart > 2.5 && aPart < 3.5) {\n"
            + "    p.y += sin(t * 1.6 + (p.x + p.y) * 9.0) * 0.022 * amp;\n"
            + "    p.x += cos(t * 1.3 + (p.x - p.y) * 7.0) * 0.012 * amp;\n"
            + "  } else if (aPart > 3.5) {\n"
            + "    float ang = sin(t * 2.4) * 0.018 * amp;\n"
            + "    float cs = cos(ang); float sn = sin(ang);\n"
            + "    p = vec2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);\n"
            + "  }\n"
            + "  p = clamp(p, vec2(-0.995), vec2(0.995));\n"
            + "  p.x *= uFlip;\n"
            + "  gl_Position = vec4(uCenter + p * uHalfSize, 0.0, 1.0);\n"
            + "  vColor = vec4(aColor.rgb, aColor.a * uAlpha);\n"
            + "}\n";

    // Fragment : couleur interpolée des sommets, rien d'autre. Aucun SDF,
    // aucun masque calculé : la forme EST la géométrie.
    public static final String FRAGMENT_SHADER =
            "precision mediump float;\n"
            + "varying vec4 vColor;\n"
            + "void main(){\n"
            + "  if (vColor.a < 0.004) discard;\n"
            + "  gl_FragColor = vec4(vColor.rgb * vColor.a, vColor.a);\n"
            + "}\n";

    private final MeshRenderer renderer;
    private volatile boolean ready = false;
    private volatile List<Sprite> scene = new ArrayList<>();
    private volatile int quality = 1;
    private volatile boolean calm = false;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean frameScheduled = false;

    public LeafGLView(Context context) {
        super(context);
        setEGLContextClientVersion(2);
        setEGLConfigChooser(8, 8, 8, 8, 0, 0);
        getHolder().setFormat(PixelFormat.TRANSLUCENT);
        setZOrderOnTop(true);
        renderer = new MeshRenderer();
        setRenderer(renderer);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
        setPreserveEGLContextOnPause(true);
    }

    public boolean isReady() { return ready; }

    /** mode conservé pour compatibilité ; plus aucun fond plein écran. */
    public void setScene(List<Sprite> sprites, int mode, int quality, boolean calm) {
        this.scene = sprites == null ? new ArrayList<>() : sprites;
        this.quality = Math.max(0, Math.min(2, quality));
        this.calm = calm;
        try { requestRender(); } catch (Throwable ignored) {}
    }

    /** Compatibilité 10.0 : l'éclosion voyage dans Sprite.hatch. */
    public void setHatch(float progress, Sprite egg, Sprite baby) {}

    private void scheduleNextFrame() {
        if (frameScheduled || scene.isEmpty()) return;
        frameScheduled = true;
        long delay = calm || quality == 0 ? 100 : quality == 2 ? 16 : 33;
        mainHandler.postDelayed(() -> {
            frameScheduled = false;
            if (!scene.isEmpty()) {
                try { requestRender(); } catch (Throwable ignored) {}
            }
        }, delay);
    }

    private final class MeshRenderer implements Renderer {
        private int program = 0;
        private int aPos, aColor, aPart;
        private int uCenter, uHalfSize, uTime, uPhase, uFlip, uAlpha, uCalm;
        private int surfaceW = 1, surfaceH = 1;
        private long startMs = SystemClock.uptimeMillis();
        private final LinkedHashMap<Long, int[]> vboCache =
                new LinkedHashMap<Long, int[]>(64, 0.75f, true);
        private static final int MAX_VBO = 128;

        @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            try {
                ready = false;
                program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER);
                if (program == 0) return;
                aPos = GLES20.glGetAttribLocation(program, "aPos");
                aColor = GLES20.glGetAttribLocation(program, "aColor");
                aPart = GLES20.glGetAttribLocation(program, "aPart");
                uCenter = GLES20.glGetUniformLocation(program, "uCenter");
                uHalfSize = GLES20.glGetUniformLocation(program, "uHalfSize");
                uTime = GLES20.glGetUniformLocation(program, "uTime");
                uPhase = GLES20.glGetUniformLocation(program, "uPhase");
                uFlip = GLES20.glGetUniformLocation(program, "uFlip");
                uAlpha = GLES20.glGetUniformLocation(program, "uAlpha");
                uCalm = GLES20.glGetUniformLocation(program, "uCalm");
                vboCache.clear(); // nouveau contexte : anciens VBO invalides
                GLES20.glDisable(GLES20.GL_DEPTH_TEST);
                GLES20.glDisable(GLES20.GL_CULL_FACE);
                GLES20.glEnable(GLES20.GL_BLEND);
                GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
                ready = true;
            } catch (Throwable t) {
                Log.w(TAG, "GL init failed, Canvas fallback", t);
                ready = false; program = 0;
            }
        }

        @Override public void onSurfaceChanged(GL10 gl, int width, int height) {
            surfaceW = Math.max(1, width);
            surfaceH = Math.max(1, height);
            try { GLES20.glViewport(0, 0, surfaceW, surfaceH); } catch (Throwable ignored) {}
        }

        @Override public void onDrawFrame(GL10 gl) {
            try {
                GLES20.glClearColor(0f, 0f, 0f, 0f);
                GLES20.glDisable(GLES20.GL_SCISSOR_TEST);
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
                if (program == 0) { ready = false; return; }
                List<Sprite> sprites = scene;
                if (sprites.isEmpty()) return;
                GLES20.glUseProgram(program);
                float time = calm ? 0.35f : (SystemClock.uptimeMillis() - startMs) / 1000f;
                GLES20.glUniform1f(uTime, time);
                GLES20.glUniform1f(uCalm, calm ? 1f : 0f);
                int q = quality;
                for (Sprite s : sprites) drawSprite(s, q);
                GLES20.glDisable(GLES20.GL_SCISSOR_TEST);
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
                scheduleNextFrame();
            } catch (Throwable t) {
                Log.w(TAG, "GL draw failed, Canvas fallback", t);
                ready = false;
                try {
                    GLES20.glDisable(GLES20.GL_SCISSOR_TEST);
                    GLES20.glClearColor(0f, 0f, 0f, 0f);
                    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
                } catch (Throwable ignored) {}
            }
        }

        private void drawSprite(Sprite s, int q) {
            if (s == null || s.size <= 0 || s.alpha <= 0.003f) return;
            float half = s.size / 2f;
            float l = Math.max(Math.max(s.x - half, s.clipL), 0f);
            float t = Math.max(Math.max(s.y - half, s.clipT), 0f);
            float r = Math.min(Math.min(s.x + half, s.clipR), surfaceW);
            float b = Math.min(Math.min(s.y + half, s.clipB), surfaceH);
            if (r - l < 1f || b - t < 1f) return; // culling hors écran/carte
            int[] vbo = meshVbo(s, q);
            if (vbo == null || vbo[1] <= 0) return;
            GLES20.glEnable(GLES20.GL_SCISSOR_TEST);
            GLES20.glScissor(Math.round(l), Math.round(surfaceH - b),
                    Math.round(r - l), Math.round(b - t));
            GLES20.glUniform2f(uCenter, (s.x / surfaceW) * 2f - 1f,
                    1f - (s.y / surfaceH) * 2f);
            GLES20.glUniform2f(uHalfSize, half / surfaceW * 2f, half / surfaceH * 2f);
            GLES20.glUniform1f(uPhase, (s.seed % 628) / 100f);
            GLES20.glUniform1f(uFlip, s.flip ? -1f : 1f);
            GLES20.glUniform1f(uAlpha, Math.max(0f, Math.min(1f, s.alpha)));
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo[0]);
            int stride = CreatureMesh.STRIDE * 4;
            GLES20.glEnableVertexAttribArray(aPos);
            GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, stride, 0);
            GLES20.glEnableVertexAttribArray(aColor);
            GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, stride, 8);
            GLES20.glEnableVertexAttribArray(aPart);
            GLES20.glVertexAttribPointer(aPart, 1, GLES20.GL_FLOAT, false, stride, 24);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vbo[1]);
            GLES20.glDisableVertexAttribArray(aPos);
            GLES20.glDisableVertexAttribArray(aColor);
            GLES20.glDisableVertexAttribArray(aPart);
        }

        private long meshKey(Sprite s, int q) {
            long key = s.kind & 0x3L;
            key = key * 1000003L + (s.seed & 0xFFFFFFL);
            key = key * 31 + (s.element & 0xFL);
            key = key * 31 + (s.rarity & 0x7L);
            key = key * 31 + (s.plan & 0x1FL);
            key = key * 31 + (s.stage & 0x7L);
            key = key * 2 + (s.shiny ? 1 : 0);
            key = key * 2 + (s.giant ? 1 : 0);
            key = key * 2 + (s.silhouette ? 1 : 0);
            key = key * 4 + q;
            int hatchBucket = s.hatch < 0 ? 0 : 1 + Math.round(s.hatch * 8f);
            key = key * 16 + hatchBucket;
            return key;
        }

        private int[] meshVbo(Sprite s, int q) {
            long key = meshKey(s, q);
            int[] cached = vboCache.get(key);
            if (cached != null) return cached;
            float[] mesh = CreatureMesh.build(s.kind, s.seed, s.element, s.rarity,
                    s.plan, s.stage, s.shiny, s.giant, s.silhouette, q, s.hatch);
            if (mesh.length == 0) return null;
            FloatBuffer buf = ByteBuffer.allocateDirect(mesh.length * 4)
                    .order(ByteOrder.nativeOrder()).asFloatBuffer();
            buf.put(mesh).position(0);
            int[] ids = new int[1];
            GLES20.glGenBuffers(1, ids, 0);
            if (ids[0] == 0) return null;
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0]);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, mesh.length * 4, buf,
                    GLES20.GL_STATIC_DRAW);
            int[] entry = {ids[0], mesh.length / CreatureMesh.STRIDE};
            vboCache.put(key, entry);
            while (vboCache.size() > MAX_VBO) {
                Map.Entry<Long, int[]> eldest = vboCache.entrySet().iterator().next();
                int[] del = {eldest.getValue()[0]};
                GLES20.glDeleteBuffers(1, del, 0);
                vboCache.remove(eldest.getKey());
            }
            return entry;
        }

        private int buildProgram(String vertex, String fragment) {
            int vs = compile(GLES20.GL_VERTEX_SHADER, vertex);
            int fs = compile(GLES20.GL_FRAGMENT_SHADER, fragment);
            if (vs == 0 || fs == 0) return 0;
            int prog = GLES20.glCreateProgram();
            if (prog == 0) return 0;
            GLES20.glAttachShader(prog, vs);
            GLES20.glAttachShader(prog, fs);
            GLES20.glLinkProgram(prog);
            int[] status = new int[1];
            GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0);
            GLES20.glDeleteShader(vs);
            GLES20.glDeleteShader(fs);
            if (status[0] == 0) {
                Log.w(TAG, "program link: " + GLES20.glGetProgramInfoLog(prog));
                GLES20.glDeleteProgram(prog);
                return 0;
            }
            return prog;
        }

        private int compile(int type, String source) {
            int shader = GLES20.glCreateShader(type);
            if (shader == 0) return 0;
            GLES20.glShaderSource(shader, source);
            GLES20.glCompileShader(shader);
            int[] status = new int[1];
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0);
            if (status[0] == 0) {
                Log.w(TAG, "shader compile: " + GLES20.glGetShaderInfoLog(shader));
                GLES20.glDeleteShader(shader);
                return 0;
            }
            return shader;
        }
    }
}
