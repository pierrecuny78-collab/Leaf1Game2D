package com.leafvibe.leaf1game2d;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.SystemClock;
import android.util.Log;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * LeafDragons 13.0 — vraie 3D OpenGL ES 2.0 fluide.
 * Correctif saccades 12.0 : le monde entier n'est plus reconstruit à chaque
 * frame pendant déplacement/zoom. Mesh statique (terrain/bâtiments/districts)
 * en VBO avec chunks cullables par distance, mesh dynamique local (joueur +
 * pets bulle suiveurs) déplacé par uniform uOffset, marqueur séparé.
 * Caméra/joueur interpolés en delta-time, pinch lissé avec seuil, LOD
 * adaptatif FPS en qualité Auto, buffers/matrices réutilisés (zéro alloc/frame),
 * rendu en pause hors écran. Repli Royaume 2.5D si le contexte GL échoue.
 */
public final class World3DView extends GLSurfaceView implements World3DRenderer {
    private static final String TAG = "World3DView";
    public static final String VERTEX_SHADER =
            "attribute vec3 aPos;\nattribute vec3 aNormal;\nattribute vec4 aColor;\nattribute float aPart;\n"
            + "uniform mat4 uMvp;\nuniform float uTime;\nuniform float uCalm;\nuniform vec3 uOffset;\n"
            + "varying vec4 vColor;\nvarying vec3 vNormal;\nvarying float vDepth;\nvarying float vGlow;\n"
            + "void main(){\n vec3 p=aPos+uOffset; float amp=uCalm>0.5?0.0:1.0; float t=uTime;\n"
            + " if(aPart>0.5&&aPart<1.5){p.y+=sin(t*2.2+p.x*0.7+p.z)*0.055*amp;}\n"
            + " else if(aPart>1.5&&aPart<2.5){p.y+=sin(t*7.0+p.x*1.7)*0.16*amp;}\n"
            + " else if(aPart>2.5&&aPart<3.5){p.x+=sin(t*2.6+p.y*1.8)*0.045*amp;}\n"
            + " else if(aPart>3.5&&aPart<4.5){p.y+=fract(t*0.16+aPos.x*0.037+aPos.z*0.021)*1.15*amp;"
            + "p.x+=sin(t*1.8+aPos.z)*0.08*amp;}\n"
            + " else if(aPart>5.5&&aPart<6.5){p.y+=sin(t*1.7+p.x*0.45+p.z*0.35)*0.055*amp;}\n"
            + " else if(aPart>6.5&&aPart<7.5){p.y-=fract(t*0.35+aPos.x*0.013+aPos.z*0.017)*7.0*amp;"
            + "p.x+=sin(t*2.0+aPos.z)*0.12*amp;}\n"
            + " else if(aPart>7.5&&aPart<8.5){p.z+=sin(t*6.0)*0.22*amp;p.y+=abs(sin(t*6.0))*0.06*amp;}\n"
            + " else if(aPart>8.5){p.z-=sin(t*6.0)*0.22*amp;p.y+=abs(cos(t*6.0))*0.06*amp;}\n"
            + " vec4 clip=uMvp*vec4(p,1.0); gl_Position=clip;\n"
            + " vColor=aColor; vNormal=aNormal; vDepth=clip.w;"
            + " vGlow=(aPart>4.5&&aPart<5.5)?0.55+0.25*sin(t*3.0):0.0;\n}\n";
    public static final String FRAGMENT_SHADER =
            "precision mediump float;\nvarying vec4 vColor;\nvarying vec3 vNormal;\n"
            + "varying float vDepth;\nvarying float vGlow;\n"
            + "uniform vec3 uLightDir;\nuniform vec3 uFogColor;\nuniform float uAmbient;\n"
            + "void main(){\n if(vColor.a<0.01)discard;\n"
            + " vec3 n=normalize(vNormal);\n"
            + " float diff=max(dot(n,normalize(uLightDir)),0.0);\n"
            + " float shade=uAmbient+diff*0.72+vGlow;\n"
            + " vec3 col=vColor.rgb*shade;\n"
            + " float fog=clamp((vDepth-46.0)/70.0,0.0,0.72);\n"
            + " col=mix(col,uFogColor,fog);\n"
            + " gl_FragColor=vec4(col*vColor.a,vColor.a);\n}\n";

    private final Renderer3D renderer = new Renderer3D();
    private volatile boolean ready = false, active = false;
    private volatile List<World3DGeometry.Entity> entities = new ArrayList<>();
    private volatile List<World3DGeometry.Pet> pets = new ArrayList<>();
    private volatile int selectedUid = -1, theme = 2, quality = 3, weather = 0, districts = 1, islandRing = 0;
    private volatile boolean calm = false, night = false;
    private volatile float avatarX = 0, avatarZ = 8, targetX = -999, targetZ = -999;
    private volatile float velX = 0, velZ = 0, joyX = 0, joyZ = 0;
    // Caméra : cibles (gestes) et valeurs courantes interpolées.
    private volatile float yaw = 0.65f, pitch = 0.82f, distance = 52f, centerX = 0, centerZ = 0;
    private volatile float tYaw = 0.65f, tPitch = 0.82f, tDistance = 52f, tCenterX = 0, tCenterZ = 0;
    private volatile long staticVersion = 0, dynamicVersion = 0;
    private volatile long petsSignature = 0;
    // Compteurs perf (HUD/diagnostic).
    private volatile float fpsEma = 60f, frameMsEma = 16f;
    private volatile int drawnTriangles = 0, drawCalls = 0, staticRebuilds = 0, dynamicRebuilds = 0;
    private volatile int effectiveQuality = 1;

    public World3DView(Context context) {
        super(context);
        setEGLContextClientVersion(2);
        setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        setRenderer(renderer);
        setRenderMode(RENDERMODE_WHEN_DIRTY); // pause hors écran, activé par setActive
        setPreserveEGLContextOnPause(true);
    }
    public boolean isReady() { return ready; }
    /** Rendu continu seulement quand l'écran 3D est visible. */
    public void setActive(boolean on) {
        if (active == on) return;
        active = on;
        try { setRenderMode(on ? RENDERMODE_CONTINUOUSLY : RENDERMODE_WHEN_DIRTY); } catch (Throwable ignored) {}
        if (on) { try { requestRender(); } catch (Throwable ignored) {} }
    }
    public void setScene(List<World3DGeometry.Entity> e, List<World3DGeometry.Pet> p,
                         int selected, int theme, int quality, boolean calm, int districts) {
        setScene(e, p, selected, theme, quality, calm, districts, islandRing);
    }
    public void setScene(List<World3DGeometry.Entity> e, List<World3DGeometry.Pet> p,
                         int selected, int theme, int quality, boolean calm, int districts, int islandRing) {
        this.islandRing = Math.max(0, Math.min(6, islandRing));
        entities = e == null ? new ArrayList<>() : e;
        selectedUid = selected; this.theme = Math.max(0, Math.min(9, theme));
        this.quality = Math.max(0, Math.min(3, quality)); this.calm = calm;
        this.districts = Math.max(0, Math.min(6, districts));
        staticVersion++;
        List<World3DGeometry.Pet> np = p == null ? new ArrayList<>() : p;
        long sig = np.size() * 1000003L + this.theme * 131L + this.quality;
        for (World3DGeometry.Pet pet : np)
            sig = sig * 31 + pet.seed + pet.element * 7L + pet.stage * 13L + pet.plan * 17L
                    + pet.variant * 19L + (pet.shiny ? 23 : 0) + (int) (pet.bubbleSize * 10);
        if (sig != petsSignature) { petsSignature = sig; pets = np; dynamicVersion++; }
    }
    public void setAvatar(float x, float z) { avatarX = x; avatarZ = z; velX = 0; velZ = 0; }
    public float avatarX() { return avatarX; }
    public float avatarZ() { return avatarZ; }
    public void setDestination(float x, float z) { targetX = x; targetZ = z; } // aucun rebuild
    public boolean hasDestination() { return targetX > -900; }
    public void setJoystick(float x, float z) {
        joyX = x; joyZ = z;
        if (x != 0 || z != 0) { targetX = -999; targetZ = -999; }
    }
    public void orbit(float dx, float dy) {
        tYaw -= dx * 0.0052f;
        tPitch = clamp(tPitch + dy * 0.0036f, 0.26f, 1.32f);
    }
    public void pan(float dx, float dy) {
        float s = tDistance * 0.0014f;
        float sin = (float) Math.sin(tYaw), cos = (float) Math.cos(tYaw);
        float lim = 30 + islandRing * 4.5f;
        tCenterX = clamp(tCenterX + (-dx * cos + dy * sin) * s, -lim, lim);
        tCenterZ = clamp(tCenterZ + (dx * sin + dy * cos) * s, -(lim - 2), lim - 2);
    }
    /** Zoom lissé : micro-variations du pinch ignorées (seuil), cible interpolée. */
    public void zoom(float factor) {
        if (factor < 0.996f || factor > 1.004f)
            tDistance = clamp(tDistance / clamp(factor, 0.82f, 1.22f), 18f, 88f + islandRing * 9f);
    }
    public void recenter() {
        tCenterX = avatarX; tCenterZ = avatarZ; tYaw = 0.65f; tPitch = 0.82f; tDistance = 52f;
    }
    public void cycleWeather() { weather = (weather + 1) % 4; staticVersion++; }
    public int weather() { return weather; }
    public void toggleNight() { night = !night; }
    public boolean night() { return night; }
    public String stats() {
        return Math.round(fpsEma) + " fps • " + drawnTriangles + " tris • "
                + drawCalls + " draws • Q" + effectiveQuality
                + (quality == 3 ? " auto" : "");
    }
    private static float clamp(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }

    public float[] project(float x, float y, float z) {
        float[] mvp = renderer.mvpSnapshot();
        if (mvp == null || getWidth() == 0) return null;
        float[] in = {x, y, z, 1f}, out = new float[4];
        Matrix.multiplyMV(out, 0, mvp, 0, in, 0);
        if (out[3] <= 0.01f) return null;
        return new float[]{(out[0] / out[3] * 0.5f + 0.5f) * getWidth(),
                (0.5f - out[1] / out[3] * 0.5f) * getHeight(), out[3]};
    }
    public float[] groundPoint(float sx, float sy) {
        float[] inv = renderer.inverseSnapshot();
        if (inv == null || getWidth() == 0 || getHeight() == 0) return null;
        float nx = sx / getWidth() * 2f - 1f, ny = 1f - sy / getHeight() * 2f;
        float[] near = unproject(inv, nx, ny, -1f), far = unproject(inv, nx, ny, 1f);
        if (near == null || far == null || Math.abs(far[1] - near[1]) < 1e-5f) return null;
        float t = -near[1] / (far[1] - near[1]);
        if (t < 0 || t > 2) return null;
        float lim = 36 + islandRing * 4.5f;
        return new float[]{clamp(near[0] + (far[0] - near[0]) * t, -lim, lim),
                clamp(near[2] + (far[2] - near[2]) * t, -(lim - 2), lim - 2)};
    }
    private float[] unproject(float[] inv, float x, float y, float z) {
        float[] in = {x, y, z, 1f}, out = new float[4];
        Matrix.multiplyMV(out, 0, inv, 0, in, 0);
        if (Math.abs(out[3]) < 1e-6f) return null;
        return new float[]{out[0] / out[3], out[1] / out[3], out[2] / out[3]};
    }
    public World3DGeometry.Entity pick(float sx, float sy) {
        World3DGeometry.Entity best = null; float bestD = 90f;
        for (World3DGeometry.Entity e : entities) {
            float[] pr = project(e.x, World3DGeometry.terrainHeight(e.x, e.z, theme) + 2.2f, e.z);
            if (pr == null) continue;
            float d = (float) Math.hypot(pr[0] - sx, pr[1] - sy);
            if (d < bestD) { bestD = d; best = e; }
        }
        return best;
    }

    /** Joueur : accélération/freinage doux, delta-time, collision, aucun rebuild. */
    private void stepAvatar(float dt) {
        float dx = joyX, dz = joyZ;
        if (dx == 0 && dz == 0 && targetX > -900) {
            dx = targetX - avatarX; dz = targetZ - avatarZ;
            float len = (float) Math.hypot(dx, dz);
            if (len < 0.45f) { targetX = -999; targetZ = -999; dx = 0; dz = 0; }
            else { float sp = Math.min(1f, len / 4f); dx = dx / len * sp; dz = dz / len * sp; }
        }
        float speed = 8.0f;
        float k = 1f - (float) Math.exp(-dt * 7f); // lissage indépendant du framerate
        velX += (dx * speed - velX) * k;
        velZ += (dz * speed - velZ) * k;
        if (Math.abs(velX) < 0.02f && Math.abs(velZ) < 0.02f) { velX = 0; velZ = 0; return; }
        int sub = 2;
        for (int i = 0; i < sub; i++) {
            float[] next = World3DGeometry.collide(avatarX + velX * dt / sub,
                    avatarZ + velZ * dt / sub, entities, islandRing);
            avatarX = next[0]; avatarZ = next[1];
        }
    }
    private void stepCamera(float dt) {
        float k = 1f - (float) Math.exp(-dt * 9f);
        yaw += (tYaw - yaw) * k;
        pitch += (tPitch - pitch) * k;
        distance += (tDistance - distance) * k;
        centerX += (tCenterX - centerX) * k;
        centerZ += (tCenterZ - centerZ) * k;
    }

    private final class Renderer3D implements Renderer {
        private int program, aPos, aNormal, aColor, aPart, uMvp, uTime, uCalm, uLight, uFog, uAmbient, uOffset;
        private int vboStatic = 0, vboDynamic = 0, vboMarker = 0;
        private int capStatic = 0, capDynamic = 0, capMarker = 0;
        private World3DGeometry.Mesh staticMesh, dynamicMesh, markerMesh;
        private long builtStatic = -1, builtDynamic = -1;
        private int builtQuality = -1, surfaceW = 1, surfaceH = 1;
        private long lastFrame = SystemClock.uptimeMillis(), start = lastFrame, lastLodChange = 0;
        private final float[] proj = new float[16], view = new float[16], mvp = new float[16], inv = new float[16];
        private final float[] lastMvp = new float[16], lastInverse = new float[16];
        private volatile boolean hasMvp = false;
        private FloatBuffer uploadBuf;

        float[] mvpSnapshot() { return hasMvp ? lastMvp.clone() : null; }
        float[] inverseSnapshot() { return hasMvp ? lastInverse.clone() : null; }

        @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            try {
                ready = false;
                program = buildProgram();
                if (program == 0) return;
                aPos = GLES20.glGetAttribLocation(program, "aPos");
                aNormal = GLES20.glGetAttribLocation(program, "aNormal");
                aColor = GLES20.glGetAttribLocation(program, "aColor");
                aPart = GLES20.glGetAttribLocation(program, "aPart");
                uMvp = GLES20.glGetUniformLocation(program, "uMvp");
                uTime = GLES20.glGetUniformLocation(program, "uTime");
                uCalm = GLES20.glGetUniformLocation(program, "uCalm");
                uLight = GLES20.glGetUniformLocation(program, "uLightDir");
                uFog = GLES20.glGetUniformLocation(program, "uFogColor");
                uAmbient = GLES20.glGetUniformLocation(program, "uAmbient");
                uOffset = GLES20.glGetUniformLocation(program, "uOffset");
                vboStatic = vboDynamic = vboMarker = 0;
                capStatic = capDynamic = capMarker = 0;
                builtStatic = builtDynamic = -1; builtQuality = -1;
                GLES20.glEnable(GLES20.GL_DEPTH_TEST);
                GLES20.glDepthFunc(GLES20.GL_LEQUAL);
                GLES20.glDisable(GLES20.GL_CULL_FACE);
                GLES20.glEnable(GLES20.GL_BLEND);
                GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
                ready = true;
            } catch (Throwable t) {
                Log.w(TAG, "3D init failed, 2.5D fallback", t);
                ready = false; program = 0;
            }
        }
        @Override public void onSurfaceChanged(GL10 gl, int width, int height) {
            surfaceW = Math.max(1, width); surfaceH = Math.max(1, height);
            GLES20.glViewport(0, 0, surfaceW, surfaceH);
        }
        private int upload(int vbo, int cap, float[] data) {
            if (uploadBuf == null || uploadBuf.capacity() < data.length) {
                uploadBuf = ByteBuffer.allocateDirect(Math.max(data.length, 1 << 16) * 4)
                        .order(ByteOrder.nativeOrder()).asFloatBuffer();
            }
            uploadBuf.clear(); uploadBuf.put(data); uploadBuf.position(0);
            if (vbo == 0) {
                int[] ids = new int[1];
                GLES20.glGenBuffers(1, ids, 0);
                vbo = ids[0]; cap = 0;
            }
            if (vbo == 0) return 0;
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo);
            if (cap >= data.length)
                GLES20.glBufferSubData(GLES20.GL_ARRAY_BUFFER, 0, data.length * 4, uploadBuf);
            else
                GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.length * 4, uploadBuf,
                        GLES20.GL_STATIC_DRAW);
            return vbo;
        }
        private void adaptQuality(long now, float frameMs) {
            frameMsEma += (frameMs - frameMsEma) * 0.06f;
            fpsEma = 1000f / Math.max(1f, frameMsEma);
            if (quality != 3 || calm) { effectiveQuality = calm ? 0 : quality; return; }
            if (now - lastLodChange < 1800) return; // hystérésis anti-oscillation
            int next = effectiveQuality;
            if (frameMsEma > 26f && next > 0) next--;
            else if (frameMsEma < 13f && next < 2) next++;
            if (next != effectiveQuality) { effectiveQuality = next; lastLodChange = now; }
        }
        @Override public void onDrawFrame(GL10 gl) {
            try {
                long now = SystemClock.uptimeMillis();
                float frameMs = Math.max(1f, now - lastFrame);
                float dt = Math.min(0.05f, Math.max(0.001f, frameMs / 1000f));
                lastFrame = now;
                adaptQuality(now, frameMs);
                stepAvatar(dt);
                stepCamera(dt);
                if (night) GLES20.glClearColor(0.04f, 0.07f, 0.18f, 1f);
                else GLES20.glClearColor(0.42f, 0.72f, 0.92f, 1f);
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
                if (program == 0) { ready = false; return; }
                int q = effectiveQuality;
                if (builtStatic != staticVersion || builtQuality != q) {
                    staticMesh = World3DGeometry.buildStatic(entities, selectedUid, theme, q, weather, districts, islandRing);
                    if (World3DGeometry.finite(staticMesh.data) && staticMesh.data.length > 0) {
                        int oldCap = capStatic;
                        vboStatic = upload(vboStatic, capStatic, staticMesh.data);
                        capStatic = Math.max(oldCap, staticMesh.data.length);
                        builtStatic = staticVersion; staticRebuilds++;
                    }
                }
                if (builtDynamic != dynamicVersion || builtQuality != q) {
                    dynamicMesh = World3DGeometry.buildDynamic(pets, theme, q);
                    if (World3DGeometry.finite(dynamicMesh.data) && dynamicMesh.data.length > 0) {
                        int oldCap = capDynamic;
                        vboDynamic = upload(vboDynamic, capDynamic, dynamicMesh.data);
                        capDynamic = Math.max(oldCap, dynamicMesh.data.length);
                        builtDynamic = dynamicVersion; dynamicRebuilds++;
                    }
                    if (markerMesh == null) {
                        markerMesh = World3DGeometry.buildMarker(theme);
                        vboMarker = upload(vboMarker, capMarker, markerMesh.data);
                        capMarker = Math.max(capMarker, markerMesh.data.length);
                    }
                }
                builtQuality = q;
                Matrix.perspectiveM(proj, 0, 52f, surfaceW / (float) surfaceH, 0.1f, 220f);
                float eyeX = centerX + (float) (Math.sin(yaw) * Math.cos(pitch)) * distance;
                float eyeY = 2f + (float) Math.sin(pitch) * distance;
                float eyeZ = centerZ + (float) (Math.cos(yaw) * Math.cos(pitch)) * distance;
                Matrix.setLookAtM(view, 0, eyeX, eyeY, eyeZ, centerX, 1.2f, centerZ, 0, 1, 0);
                Matrix.multiplyMM(mvp, 0, proj, 0, view, 0);
                System.arraycopy(mvp, 0, lastMvp, 0, 16);
                if (Matrix.invertM(inv, 0, mvp, 0)) System.arraycopy(inv, 0, lastInverse, 0, 16);
                hasMvp = true;
                GLES20.glUseProgram(program);
                GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
                GLES20.glUniform1f(uTime, calm ? 0.35f : (now - start) / 1000f);
                GLES20.glUniform1f(uCalm, calm ? 1f : 0f);
                if (night) {
                    GLES20.glUniform3f(uLight, -0.35f, 0.8f, 0.45f);
                    GLES20.glUniform3f(uFog, 0.05f, 0.08f, 0.20f);
                    GLES20.glUniform1f(uAmbient, 0.34f);
                } else {
                    GLES20.glUniform3f(uLight, -0.45f, 0.85f, 0.35f);
                    GLES20.glUniform3f(uFog, 0.58f, 0.78f, 0.92f);
                    GLES20.glUniform1f(uAmbient, 0.52f);
                }
                int tris = 0, draws = 0;
                // Statique : chunks cullés par distance au centre caméra.
                if (vboStatic != 0 && staticMesh != null) {
                    bindAttribs(vboStatic);
                    GLES20.glUniform3f(uOffset, 0, 0, 0);
                    float cullR = 34f + distance * 0.85f;
                    int[] r = staticMesh.ranges;
                    if (r.length == 0) {
                        int count = staticMesh.data.length / World3DGeometry.STRIDE;
                        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count);
                        tris += count / 3; draws++;
                    } else for (int i = 0; i + 3 < r.length; i += 4) {
                        float cx = r[i + 2] / 10f, cz = r[i + 3] / 10f;
                        if (Math.hypot(cx - centerX, cz - centerZ) > cullR && (cx != 0 || cz != 0)) continue;
                        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, r[i], r[i + 1]);
                        tris += r[i + 1] / 3; draws++;
                    }
                }
                // Dynamique : joueur + pets bulle, offset uniform seulement.
                if (vboDynamic != 0 && dynamicMesh != null) {
                    bindAttribs(vboDynamic);
                    GLES20.glUniform3f(uOffset, avatarX,
                            World3DGeometry.terrainHeight(avatarX, avatarZ, theme), avatarZ);
                    int count = dynamicMesh.data.length / World3DGeometry.STRIDE;
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count);
                    tris += count / 3; draws++;
                }
                if (targetX > -900 && vboMarker != 0 && markerMesh != null) {
                    bindAttribs(vboMarker);
                    GLES20.glUniform3f(uOffset, targetX,
                            World3DGeometry.terrainHeight(targetX, targetZ, theme), targetZ);
                    int count = markerMesh.data.length / World3DGeometry.STRIDE;
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count);
                    tris += count / 3; draws++;
                }
                drawnTriangles = tris; drawCalls = draws;
                GLES20.glDisableVertexAttribArray(aPos);
                GLES20.glDisableVertexAttribArray(aNormal);
                GLES20.glDisableVertexAttribArray(aColor);
                GLES20.glDisableVertexAttribArray(aPart);
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
                ready = true;
            } catch (Throwable t) {
                Log.w(TAG, "3D draw failed, 2.5D fallback", t);
                ready = false;
            }
        }
        private void bindAttribs(int vbo) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo);
            int stride = World3DGeometry.STRIDE * 4;
            GLES20.glEnableVertexAttribArray(aPos);
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, 0);
            GLES20.glEnableVertexAttribArray(aNormal);
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, 12);
            GLES20.glEnableVertexAttribArray(aColor);
            GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, stride, 24);
            GLES20.glEnableVertexAttribArray(aPart);
            GLES20.glVertexAttribPointer(aPart, 1, GLES20.GL_FLOAT, false, stride, 40);
        }
        private int buildProgram() {
            int vs = compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER);
            int fs = compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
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
                Log.w(TAG, "3D link: " + GLES20.glGetProgramInfoLog(prog));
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
                Log.w(TAG, "3D shader: " + GLES20.glGetShaderInfoLog(shader));
                GLES20.glDeleteShader(shader);
                return 0;
            }
            return shader;
        }
    }
}
