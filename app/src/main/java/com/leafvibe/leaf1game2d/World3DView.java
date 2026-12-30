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
 * LeafDragons 12.0 — vraie 3D OpenGL ES 2.0 : caméra perspective,
 * profondeur, lumière directionnelle, brouillard, eau/particules animées.
 * Géométrie low-poly originale de World3DGeometry. Repli : l'écran
 * Royaume 2.5D reste disponible si ce contexte GL échoue.
 */
public final class World3DView extends GLSurfaceView {
    private static final String TAG = "World3DView";
    public static final String VERTEX_SHADER =
            "attribute vec3 aPos;\nattribute vec3 aNormal;\nattribute vec4 aColor;\nattribute float aPart;\n"
            + "uniform mat4 uMvp;\nuniform float uTime;\nuniform float uCalm;\n"
            + "varying vec4 vColor;\nvarying vec3 vNormal;\nvarying float vDepth;\nvarying float vGlow;\n"
            + "void main(){\n vec3 p=aPos; float amp=uCalm>0.5?0.0:1.0; float t=uTime;\n"
            + " if(aPart>0.5&&aPart<1.5){p.y+=sin(t*2.2+p.x*0.7+p.z)*0.055*amp;}\n"
            + " else if(aPart>1.5&&aPart<2.5){p.y+=sin(t*7.0+p.x*1.7)*0.16*amp;}\n"
            + " else if(aPart>2.5&&aPart<3.5){p.x+=sin(t*2.6+p.y*1.8)*0.045*amp;}\n"
            + " else if(aPart>3.5&&aPart<4.5){p.y+=fract(t*0.16+aPos.x*0.037+aPos.z*0.021)*1.15*amp;"
            + "p.x+=sin(t*1.8+aPos.z)*0.08*amp;}\n"
            + " else if(aPart>5.5&&aPart<6.5){p.y+=sin(t*1.7+p.x*0.45+p.z*0.35)*0.055*amp;}\n"
            + " else if(aPart>6.5){p.y-=fract(t*0.35+aPos.x*0.013+aPos.z*0.017)*7.0*amp;"
            + "p.x+=sin(t*2.0+aPos.z)*0.12*amp;}\n"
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
            + " float fog=clamp((vDepth-38.0)/58.0,0.0,0.72);\n"
            + " col=mix(col,uFogColor,fog);\n"
            + " gl_FragColor=vec4(col*vColor.a,vColor.a);\n}\n";

    private final Renderer3D renderer = new Renderer3D();
    private volatile boolean ready = false;
    private volatile List<World3DGeometry.Entity> entities = new ArrayList<>();
    private volatile List<World3DGeometry.Pet> pets = new ArrayList<>();
    private volatile int selectedUid = -1, theme = 2, quality = 1, weather = 0;
    private volatile boolean calm = false, night = false;
    private volatile float avatarX = 0, avatarZ = 8, targetX = -999, targetZ = -999;
    private volatile float yaw = 0.65f, pitch = 0.82f, distance = 46f;
    private volatile float centerX = 0, centerZ = 0;
    private volatile long sceneVersion = 0;
    private volatile float joyX = 0, joyZ = 0;

    public World3DView(Context context) {
        super(context);
        setEGLContextClientVersion(2);
        setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        setRenderer(renderer);
        setRenderMode(RENDERMODE_CONTINUOUSLY);
        setPreserveEGLContextOnPause(true);
    }
    public boolean isReady() { return ready; }
    public void setScene(List<World3DGeometry.Entity> e, List<World3DGeometry.Pet> p,
                         int selected, int theme, int quality, boolean calm) {
        entities = e == null ? new ArrayList<>() : e;
        pets = p == null ? new ArrayList<>() : p;
        selectedUid = selected; this.theme = Math.max(0, Math.min(9, theme));
        this.quality = Math.max(0, Math.min(2, quality)); this.calm = calm;
        sceneVersion++;
    }
    public void setAvatar(float x, float z) { avatarX = x; avatarZ = z; sceneVersion++; }
    public float avatarX() { return avatarX; }
    public float avatarZ() { return avatarZ; }
    public void setDestination(float x, float z) { targetX = x; targetZ = z; sceneVersion++; }
    public boolean hasDestination() { return targetX > -900; }
    public void setJoystick(float x, float z) { joyX = x; joyZ = z; if (x != 0 || z != 0) { targetX = -999; targetZ = -999; } }
    public void orbit(float dx, float dy) {
        yaw -= dx * 0.006f;
        pitch = Math.max(0.28f, Math.min(1.32f, pitch + dy * 0.004f));
    }
    public void pan(float dx, float dy) {
        float s = distance * 0.0016f;
        float sin = (float) Math.sin(yaw), cos = (float) Math.cos(yaw);
        centerX = clamp(centerX + (-dx * cos + dy * sin) * s, -24, 24);
        centerZ = clamp(centerZ + (dx * sin + dy * cos) * s, -24, 24);
    }
    public void zoom(float factor) { distance = clamp(distance / Math.max(0.2f, factor), 20f, 72f); }
    public void recenter() { centerX = avatarX; centerZ = avatarZ; yaw = 0.65f; pitch = 0.82f; distance = 46f; }
    public void cycleWeather() { weather = (weather + 1) % 4; sceneVersion++; }
    public int weather() { return weather; }
    public void toggleNight() { night = !night; }
    public boolean night() { return night; }
    private static float clamp(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }

    /** Projection écran d'un point monde, pour sélection au toucher. */
    public float[] project(float x, float y, float z) {
        float[] mvp = renderer.mvpSnapshot();
        if (mvp == null || getWidth() == 0) return null;
        float[] in = {x, y, z, 1f}, out = new float[4];
        Matrix.multiplyMV(out, 0, mvp, 0, in, 0);
        if (out[3] <= 0.01f) return null;
        return new float[]{(out[0] / out[3] * 0.5f + 0.5f) * getWidth(),
                (0.5f - out[1] / out[3] * 0.5f) * getHeight(), out[3]};
    }
    /** Rayon écran -> sol y≈0, pour destination du joueur. */
    public float[] groundPoint(float sx, float sy) {
        float[] inv = renderer.inverseSnapshot();
        if (inv == null || getWidth() == 0 || getHeight() == 0) return null;
        float nx = sx / getWidth() * 2f - 1f, ny = 1f - sy / getHeight() * 2f;
        float[] near = unproject(inv, nx, ny, -1f), far = unproject(inv, nx, ny, 1f);
        if (near == null || far == null || Math.abs(far[1] - near[1]) < 1e-5f) return null;
        float t = -near[1] / (far[1] - near[1]);
        if (t < 0 || t > 2) return null;
        return new float[]{clamp(near[0] + (far[0] - near[0]) * t, -30, 30),
                clamp(near[2] + (far[2] - near[2]) * t, -30, 30)};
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

    private void stepAvatar(float dt) {
        float dx = joyX, dz = joyZ;
        if (dx == 0 && dz == 0 && targetX > -900) {
            dx = targetX - avatarX; dz = targetZ - avatarZ;
            float len = (float) Math.hypot(dx, dz);
            if (len < 0.45f) { targetX = -999; targetZ = -999; sceneVersion++; return; }
            dx /= len; dz /= len;
        }
        if (dx == 0 && dz == 0) return;
        float speed = 7.5f;
        float[] next = World3DGeometry.collide(avatarX + dx * speed * dt,
                avatarZ + dz * speed * dt, entities);
        if (Math.abs(next[0] - avatarX) > 0.001f || Math.abs(next[1] - avatarZ) > 0.001f) {
            avatarX = next[0]; avatarZ = next[1]; sceneVersion++;
        }
    }

    private final class Renderer3D implements Renderer {
        private int program, aPos, aNormal, aColor, aPart, uMvp, uTime, uCalm, uLight, uFog, uAmbient;
        private int vbo = 0, vertexCount = 0, surfaceW = 1, surfaceH = 1;
        private long builtVersion = -1, lastFrame = SystemClock.uptimeMillis(), start = lastFrame;
        private volatile float[] lastMvp, lastInverse;

        float[] mvpSnapshot() { return lastMvp == null ? null : lastMvp.clone(); }
        float[] inverseSnapshot() { return lastInverse == null ? null : lastInverse.clone(); }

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
                vbo = 0; builtVersion = -1;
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
        @Override public void onDrawFrame(GL10 gl) {
            try {
                long now = SystemClock.uptimeMillis();
                float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrame) / 1000f));
                lastFrame = now;
                stepAvatar(dt);
                if (night) GLES20.glClearColor(0.04f, 0.07f, 0.18f, 1f);
                else GLES20.glClearColor(0.42f, 0.72f, 0.92f, 1f);
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
                if (program == 0) { ready = false; return; }
                if (builtVersion != sceneVersion) rebuild();
                if (vbo == 0 || vertexCount == 0) return;
                float[] proj = new float[16], view = new float[16], mvp = new float[16];
                Matrix.perspectiveM(proj, 0, 52f, surfaceW / (float) surfaceH, 0.1f, 180f);
                float eyeX = centerX + (float) (Math.sin(yaw) * Math.cos(pitch)) * distance;
                float eyeY = 2f + (float) Math.sin(pitch) * distance;
                float eyeZ = centerZ + (float) (Math.cos(yaw) * Math.cos(pitch)) * distance;
                Matrix.setLookAtM(view, 0, eyeX, eyeY, eyeZ, centerX, 1.2f, centerZ, 0, 1, 0);
                Matrix.multiplyMM(mvp, 0, proj, 0, view, 0);
                lastMvp = mvp.clone();
                float[] inv = new float[16];
                if (Matrix.invertM(inv, 0, mvp, 0)) lastInverse = inv;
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
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount);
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
        private void rebuild() {
            float[] mesh = World3DGeometry.buildScene(entities, pets, avatarX, avatarZ,
                    targetX, targetZ, selectedUid, theme, quality, weather);
            if (!World3DGeometry.finite(mesh) || mesh.length == 0) return;
            FloatBuffer buf = ByteBuffer.allocateDirect(mesh.length * 4)
                    .order(ByteOrder.nativeOrder()).asFloatBuffer();
            buf.put(mesh).position(0);
            if (vbo == 0) {
                int[] ids = new int[1];
                GLES20.glGenBuffers(1, ids, 0);
                vbo = ids[0];
            }
            if (vbo == 0) return;
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, mesh.length * 4, buf,
                    GLES20.GL_DYNAMIC_DRAW);
            vertexCount = mesh.length / World3DGeometry.STRIDE;
            builtVersion = sceneVersion;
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
