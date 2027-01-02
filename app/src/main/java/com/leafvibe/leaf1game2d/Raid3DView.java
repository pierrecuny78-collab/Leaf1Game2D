package com.leafvibe.leaf1game2d;

import android.content.Context;
import android.graphics.Color;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * 30.0 — repli du raid si Filament échoue (RaidFilamentView = rendu
 * principal pets GLB 3D) ; sinon inchangé depuis 29.0.
 * 29.0 — sol 3D du raid (OpenGL ES 2.0) : royaume ennemi plein écran sans
 * fond générique ni volume géométrique. Bâtiments/murs/héros/pets sont les
 * sprites détourés de MainActivity.drawRaidSprites28 projetés au sol ; ici
 * tablier du biome, plateforme compartimentée du défenseur, allées, socles,
 * ombres de contact, décombres plats et impacts. Caméra orbite/zoom/pan
 * par matrices, maillage dynamique borné et réutilisé, aucun rebuild au geste.
 */
public final class Raid3DView extends GLSurfaceView implements GLSurfaceView.Renderer {
    private Raid25.Battle battle;
    private boolean active = false, ready = false, failed = false;
    private int program, posLoc, colorLoc, mvpLoc;
    private final float[] proj = new float[16], view = new float[16], mvp = new float[16], tmp = new float[16];
    private float yaw = -0.62f, pitch = 0.84f, distance = 46f, panX = 0f, panZ = -2f;
    private float tYaw = yaw, tPitch = pitch, tDistance = distance, tPanX = panX, tPanZ = panZ;
    private static float wrapYaw(float a) {
        while (a > Math.PI) a -= (float) (2 * Math.PI);
        while (a < -Math.PI) a += (float) (2 * Math.PI);
        return a;
    }
    private static float clamp38(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
    private int width = 1, height = 1;
    private long lastFrame = 0;
    private final Mesh mesh = new Mesh(240000); // 47 modèles 3D bâtiments+pets
    private float[] buildingCache47; private long buildingSig47 = Long.MIN_VALUE;

    public Raid3DView(Context context) {
        super(context);
        setEGLContextClientVersion(2);
        setRenderer(this);
        setRenderMode(RENDERMODE_CONTINUOUSLY);
        setPreserveEGLContextOnPause(true);
    }

    public void setBattle(Raid25.Battle battle) { this.battle = battle; }
    private volatile boolean petModeIA49 = true;
    /** 49 : mode IA = ombre au sol ici, pet turnaround par l'overlay Canvas. */
    public void setPetMode49(boolean ia) { petModeIA49 = ia; }
    public void setActive(boolean active) {
        this.active = active;
        setVisibility(active ? VISIBLE : GONE);
        if (active) { lastFrame = System.currentTimeMillis(); onResume(); }
        else onPause();
    }
    public boolean isReady() { return ready && !failed; }
    // 38 même caméra Castle Clash que RaidFilamentView : orbite 360°, zoom
    // 20..74, pan relatif à l'angle, lissage par frame, aucun rebuild au geste.
    public synchronized void orbit(float dx, float dy) {
        tYaw = wrapYaw(tYaw + dx * 0.0052f);
        tPitch = clamp38(tPitch + dy * 0.0032f, 0.34f, 1.30f);
    }
    public synchronized void orbitStep(float degrees) { tYaw = wrapYaw(tYaw + (float) Math.toRadians(degrees)); }
    public synchronized void zoom(float factor) { tDistance = clamp38(tDistance / clamp38(factor, 0.5f, 2f), 20f, 74f); }
    public synchronized void zoomStep(float factor) { zoom(factor); }
    public synchronized void pan(float dx, float dy) {
        float scale = tDistance / 1100f;
        float rx = (float) Math.cos(tYaw), rz = (float) -Math.sin(tYaw);
        float fx = (float) -Math.sin(tYaw), fz = (float) -Math.cos(tYaw);
        tPanX = clamp38(tPanX - rx * dx * scale + fx * dy * scale, -16f, 16f);
        tPanZ = clamp38(tPanZ - rz * dx * scale + fz * dy * scale, -18f, 12f);
    }
    public synchronized void recenter() { setCamera38(-0.62f, 0.84f, 46f, 0f, -2f, false); }
    public synchronized void setCamera38(float yaw, float pitch, float distance, float panX, float panZ, boolean snap) {
        tYaw = wrapYaw(yaw); tPitch = clamp38(pitch, 0.34f, 1.30f);
        tDistance = clamp38(distance, 20f, 74f);
        tPanX = clamp38(panX, -16f, 16f); tPanZ = clamp38(panZ, -18f, 12f);
        if (snap) { this.yaw = tYaw; this.pitch = tPitch; this.distance = tDistance;
            this.panX = tPanX; this.panZ = tPanZ; }
    }
    /** Reprend la caméra du rendu Filament quand il bascule en repli. */
    public void setCamera(float yaw, float pitch, float distance, float panX, float panZ) {
        setCamera38(yaw, pitch, distance, panX, panZ, true);
    }
    public synchronized float[] cameraState() { return new float[]{tYaw, tPitch, tDistance, tPanX, tPanZ}; }
    private synchronized void smoothCamera38(float dt) {
        float k = 1f - (float) Math.exp(-Math.max(0.001f, dt) * 11f);
        yaw = wrapYaw(yaw + wrapYaw(tYaw - yaw) * k);
        pitch += (tPitch - pitch) * k; distance += (tDistance - distance) * k;
        panX += (tPanX - panX) * k; panZ += (tPanZ - panZ) * k;
    }

    /** Rayon écran -> sol y=0, pour déployer exactement où Pierre touche. */
    public float[] groundPoint(float sx, float sy) {
        float[] inv = new float[16];
        if (!Matrix.invertM(inv, 0, mvp, 0)) return null;
        float nx = sx / Math.max(1, width) * 2f - 1f;
        float ny = 1f - sy / Math.max(1, height) * 2f;
        float[] near = mul(inv, nx, ny, -1f), far = mul(inv, nx, ny, 1f);
        float dy = far[1] - near[1];
        if (Math.abs(dy) < 0.0001f) return null;
        float t = -near[1] / dy;
        if (t < 0 || t > 2) return null;
        return new float[]{near[0] + (far[0] - near[0]) * t, near[2] + (far[2] - near[2]) * t};
    }
    public float[] project(float x, float y, float z) {
        float[] p = mul(mvp, x, y, z);
        return new float[]{(p[0] * 0.5f + 0.5f) * width, (0.5f - p[1] * 0.5f) * height, p[2]};
    }
    private float[] mul(float[] m, float x, float y, float z) {
        float[] in = {x, y, z, 1f}, out = new float[4];
        Matrix.multiplyMV(out, 0, m, 0, in, 0);
        if (Math.abs(out[3]) > 0.0001f) { out[0] /= out[3]; out[1] /= out[3]; out[2] /= out[3]; }
        return out;
    }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        try {
            String vs = "attribute vec3 aPos; attribute vec4 aColor; uniform mat4 uMvp; varying vec4 vColor;" +
                    "void main(){vColor=aColor; gl_Position=uMvp*vec4(aPos,1.0);}";
            String fs = "precision mediump float; varying vec4 vColor;" +
                    "void main(){gl_FragColor=vColor;}";
            int v = shader(GLES20.GL_VERTEX_SHADER, vs), f = shader(GLES20.GL_FRAGMENT_SHADER, fs);
            program = GLES20.glCreateProgram();
            GLES20.glAttachShader(program, v); GLES20.glAttachShader(program, f);
            GLES20.glLinkProgram(program);
            int[] ok = new int[1]; GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, ok, 0);
            if (ok[0] == 0) throw new IllegalStateException("shader raid");
            posLoc = GLES20.glGetAttribLocation(program, "aPos");
            colorLoc = GLES20.glGetAttribLocation(program, "aColor");
            mvpLoc = GLES20.glGetUniformLocation(program, "uMvp");
            ready = true; failed = false;
        } catch (Throwable t) { ready = false; failed = true; }
    }
    private int shader(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src); GLES20.glCompileShader(s);
        int[] ok = new int[1]; GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException(GLES20.glGetShaderInfoLog(s));
        return s;
    }
    @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
        width = Math.max(1, w); height = Math.max(1, h);
        GLES20.glViewport(0, 0, width, height);
        Matrix.perspectiveM(proj, 0, 46f, width / (float)height, 0.5f, 190f);
    }
    @Override public void onDrawFrame(GL10 gl) {
        int biome = battle == null ? 0 : battle.biome;
        int[] skies = {0xFF120826, 0xFF2A0705, 0xFF03182B, 0xFF101A3A};
        int sky = skies[Math.floorMod(biome, 4)];
        GLES20.glClearColor(Color.red(sky) / 255f, Color.green(sky) / 255f, Color.blue(sky) / 255f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        if (!ready || failed || !active || battle == null) return;
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 0.016f : (now - lastFrame) / 1000f;
        lastFrame = now;
        battle.update(dt);
        smoothCamera38(Math.min(0.05f, dt)); // 38 orbite/zoom fluides
        float ex = panX + (float)(Math.sin(yaw) * Math.cos(pitch) * distance);
        float ey = (float)Math.sin(pitch) * distance;
        float ez = panZ + (float)(Math.cos(yaw) * Math.cos(pitch) * distance);
        Matrix.setLookAtM(view, 0, ex, ey, ez, panX, 0, panZ, 0, 1, 0);
        Matrix.multiplyMM(mvp, 0, proj, 0, view, 0);
        mesh.clear();
        buildScene(now / 1000f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glUseProgram(program);
        GLES20.glUniformMatrix4fv(mvpLoc, 1, false, mvp, 0);
        mesh.draw(posLoc, colorLoc);
        GLES20.glDisable(GLES20.GL_BLEND);
    }

    /**
     * 47 royaume ennemi réel plein écran : bâtiments/ferme/tours/habitats
     * et pets en modèles 3D Models47 posés au sol (cache bâtiments par
     * palier HP, pets animés chaque frame), overlay Canvas = barres/noms.
     * Sol propre au défenseur :
     * tablier du biome jusqu'aux bords (pas de fond générique), plateforme
     * compartimentée selon battle.layout, allées, socles et ombres de
     * contact sous chaque sprite (profondeur lisible), zone de déploiement,
     * décombres plats, anneaux d'impact. Caméra orbite/zoom/pan inchangée.
     */
    private void buildScene(float t) {
        int biome = Math.floorMod(battle.biome, 4);
        int groundA = new int[]{0xFF2E5E3A,0xFF6B3A1E,0xFF14586B,0xFF3A4A7A}[biome];
        int groundB = new int[]{0xFF35704A,0xFF7A4526,0xFF1A6B82,0xFF46598F}[biome];
        int apron   = new int[]{0xFF1C3A26,0xFF452412,0xFF0C3A4A,0xFF26325A}[biome];
        int apronB  = new int[]{0xFF22452E,0xFF502B16,0xFF10465A,0xFF2E3D6B}[biome];
        int accent  = new int[]{0xFF8B5CF6,0xFFFF7043,0xFF22D3EE,0xFFFFD54F}[biome];
        int plaza   = new int[]{0xFF3E2A63,0xFF7A3B1E,0xFF175E75,0xFF4A3A7A}[biome];
        int path    = new int[]{0xFFC9B18A,0xFFD9A05B,0xFF9AD6E8,0xFFC9B8E8}[biome];
        int seed = battle.seed;
        // Tablier du biome jusqu'aux bords de l'écran (aucun vide générique).
        for (int x = -36; x < 36; x += 6) for (int z = -30; z < 24; z += 6)
            mesh.quad(x, -0.06f, z, x + 6, -0.06f, z, x + 6, -0.06f, z + 6, x, -0.06f, z + 6,
                    apron);
        // Détails de sol du biome, déterministes par graine du défenseur :
        // mares/lave/éclats plats, jamais de formes dressées.
        for (int i = 0; i < 30; i++) {
            float hx = hash(seed * 31 + i * 17), hz = hash(seed * 57 + i * 29);
            float x = -34 + hx * 68, z = -28 + hz * 50;
            if (x > -23 && x < 23 && z > -19 && z < 17) continue; // hors plateforme
            float r = 0.8f + hash(seed + i * 7) * 1.7f;
            mesh.disc(x, -0.03f, z, r, r * 0.62f, withAlpha(accent, 0x30), 10);
        }
        // 43 plateforme en losange (carré tourné, Castle Clash).
        mesh.quad(0, 0, -20, 22, 0, -5, 0, 0, 10, -22, 0, -5, groundA);
        mesh.quad(0, 0.01f, -16.5f, 17.5f, 0.01f, -5, 0, 0.01f, 6.5f, -17.5f, 0.01f, -5, groundB);
        // Socles, portées de tours, ombres de contact, décombres plats.
        for (Raid25.Building b : battle.buildings) {
            if (!b.alive) {
                mesh.disc(b.x, 0.05f, b.z, b.radius * 1.45f, b.radius * 0.95f, 0xB81A1026, 16);
                mesh.disc(b.x, 0.07f, b.z, b.radius * 0.8f, b.radius * 0.52f, 0x8C2A1A33, 12);
                mesh.ring(b.x, 0.08f, b.z, b.radius * 1.15f, 0x59FF7043, t * 0.6f);
                continue;
            }
            mesh.disc(b.x + 0.35f, 0.055f, b.z + 0.30f, b.radius * 1.38f, b.radius * 0.82f, 0x66000000, 18);
            mesh.disc(b.x, 0.065f, b.z, b.radius * 1.22f, b.radius * 0.78f,
                    withAlpha(b.kind == 0 ? 0xFFFFD54F : accent, b.kind == 7 ? 0x40 : 0x30), 18);
            if (b.kind == 1 && b.range > 0)
                mesh.ring(b.x, 0.05f, b.z, b.range, 0x14FF7043, 0f); // portée, très discrète
        }
        // Ombres de contact + anneau d'allégeance sous héros/pets (sprites).
        for (Raid25.Unit u : battle.units) {
            if (!u.alive) continue;
            float s = u.hero ? 1.5f : u.siege ? 1.35f : 1f;
            float sh = u.flying ? 0.62f : 1f;
            mesh.disc(u.x + (u.flying ? 0.8f : 0.22f), 0.06f, u.z + 0.2f,
                    0.95f * s * sh, 0.58f * s * sh, u.flying ? 0x40000000 : 0x66000000, 14);
            mesh.ring(u.x, 0.075f, u.z, 0.85f * s,
                    u.friendly ? 0x9922D3EE : 0x99EF4444, 0f);
            if (u.hero && u.friendly && u.ultimate >= 100f)
                mesh.ring(u.x, 0.09f, u.z, 1.8f + (float) Math.sin(t * 6) * 0.18f, 0xCCFFD54F, t);
        }
        // 43 périmètre exact deployZoneOk : losange |x|/19+|z+5|/13=1.
        float[][] dia = {{0,-18},{19,-5},{0,8},{-19,-5},{0,-18}};
        for (int e = 0; e < 4; e++) {
            mesh.ribbon(dia[e][0], dia[e][1], dia[e+1][0], dia[e+1][1], 0.55f, 0.08f, 0xCC22D3EE);
            for (int i = 0; i <= 8; i++) {
                float f = i / 8f;
                mesh.disc(dia[e][0] + (dia[e+1][0]-dia[e][0]) * f, 0.09f,
                        dia[e][1] + (dia[e+1][1]-dia[e][1]) * f, 0.34f, 0.22f, 0xCC22D3EE, 10);
            }
        }
        // Projectiles : ombre au sol seulement (le point lumineux est dessiné
        // par l'overlay sprites) ; impacts en anneaux plats.
        for (Raid25.Projectile p : battle.projectiles)
            mesh.disc(p.x + 0.3f, 0.07f, p.z + 0.25f, 0.42f, 0.28f, 0x4D000000, 10);
        for (Raid25.Effect e : battle.effects) {
            float a = Math.max(0f, Math.min(1f, e.ttl / Math.max(0.01f, e.maxTtl)));
            int col = (e.color & 0x00FFFFFF) | ((int) (a * 150) << 24);
            mesh.ring(e.x, 0.10f, e.z, e.radius * (1.25f - a * 0.25f), col, t);
            mesh.disc(e.x, 0.09f, e.z, e.radius * 0.55f, e.radius * 0.38f,
                    (e.color & 0x00FFFFFF) | ((int) (a * 70) << 24), 14);
        }
        // 47 bâtiments 3D (cache par palier HP) + animés + pets 3D au sol.
        long sig47 = battle.buildings.size() * 1000003L + battle.biome;
        for (Raid25.Building b : battle.buildings) {
            int bucket = !b.alive ? 0
                    : (int) Math.ceil(4f * Math.max(0f, b.hp) / Math.max(1f, b.maxHp));
            sig47 = sig47 * 31 + bucket + b.kind * 7L;
        }
        if (sig47 != buildingSig47 || buildingCache47 == null) {
            buildingSig47 = sig47;
            java.util.List<float[]> parts = new java.util.ArrayList<>();
            int towerIdx = 0;
            for (Raid25.Building b : battle.buildings) {
                if (!b.alive) { parts.add(Models47.rubble(b.x, 0f, b.z, b.radius, 0)); continue; }
                String id47; int el47 = Math.floorMod(battle.biome * 2 + towerIdx, 10);
                switch (b.kind) {
                    case 0: id47 = "hotel_ville"; break;
                    case 1: id47 = "tower_" + el47; towerIdx++; break;
                    case 3: id47 = "habitat_" + Math.floorMod(battle.biome + 2, 10); break;
                    case 4: id47 = "autel_heros"; break;
                    case 6: id47 = "portail_guilde"; break;
                    case 7: id47 = "murs"; break;
                    case 8: id47 = "ferme"; break;
                    case 9: id47 = "entrepot_nourriture"; break;
                    case 10: id47 = "laboratoire"; break;
                    default: id47 = "entrepot_or"; break;
                }
                float sc47 = b.kind == 0 ? 1.55f : b.kind == 7 ? 0.72f
                        : b.kind == 8 ? 1.2f : 0.95f + b.tier * 0.07f;
                if (World3DGeometry.buildingIA50) continue; // 50 sprite IA overlay
                parts.add(Models47.building(id47,
                        b.kind == 1 ? "tower" : b.kind == 3 ? "habitat" : "building",
                        el47, Math.max(1, b.tier * 3), b.x, 0f, b.z,
                        b.kind == 7 ? (float) Math.atan2(b.z + 5f, b.x) : 0f, sc47, 0,
                        b.kind == 8 || b.kind == 3,
                        Math.max(0f, Math.min(1f, b.hp / Math.max(1f, b.maxHp)))));
            }
            int total = 0; for (float[] m : parts) if (m != null) total += m.length;
            buildingCache47 = new float[total]; int o = 0;
            for (float[] m : parts) if (m != null) {
                System.arraycopy(m, 0, buildingCache47, o, m.length); o += m.length;
            }
        }
        mesh.append47(buildingCache47);
        for (Raid25.Unit u : battle.units) {
            if (!u.alive) continue;
            float sc = u.hero ? 1.45f : u.siege ? 1.25f : 1.0f;
            if (petModeIA49) { // 49 ombre au sol, pet IA dessiné par l'overlay
                mesh.append47(Models47.groundShadow49(u.x, 0f, u.z, 0.85f * sc, u.flying));
                continue;
            }
            mesh.append47(Models47.pet(Math.floorMod(u.cardArt, 16), u.element,
                    Math.max(0, u.petStage), u.petId * 131 + u.cardArt, false,
                    u.x, 0f, u.z, u.friendly ? (float) Math.PI : 0f, sc,
                    t * 6f + u.phase, u.flying, 0));
        }
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }
    private static float hash(int n) {
        int x = n * 1103515245 + 12345; x ^= x >>> 13; x *= 1274126177;
        return ((x >>> 8) & 0xffff) / 65535f;
    }

    private static final class Mesh {
        private final float[] data;
        private int count = 0;
        private final FloatBuffer buffer;
        Mesh(int maxVertices) {
            data = new float[maxVertices * 7];
            buffer = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        }
        void clear() { count = 0; }
        /** 47 modèle Models47 stride 11 -> stride 7, cel-shading par normale. */
        void append47(float[] model) {
            if (model == null) return;
            for (int i = 0; i + 10 < model.length; i += 11) {
                if (count >= data.length / 7) return;
                float shade = 0.62f + 0.38f * Math.max(0f,
                        -model[i + 3] * 0.45f + model[i + 4] * 0.85f + model[i + 5] * 0.35f);
                int o = count++ * 7;
                data[o] = model[i]; data[o + 1] = model[i + 1]; data[o + 2] = model[i + 2];
                data[o + 3] = Math.min(1f, model[i + 6] * shade);
                data[o + 4] = Math.min(1f, model[i + 7] * shade);
                data[o + 5] = Math.min(1f, model[i + 8] * shade);
                data[o + 6] = model[i + 9];
            }
        }
        private void v(float x, float y, float z, int color) {
            if (count >= data.length / 7) return;
            int i = count++ * 7;
            data[i] = x; data[i + 1] = y; data[i + 2] = z;
            data[i + 3] = Color.red(color) / 255f; data[i + 4] = Color.green(color) / 255f;
            data[i + 5] = Color.blue(color) / 255f; data[i + 6] = Color.alpha(color) / 255f;
        }
        private void tri(float[] a, float[] b, float[] c, int color) {
            v(a[0], a[1], a[2], color); v(b[0], b[1], b[2], color); v(c[0], c[1], c[2], color);
        }
        void quad(float ax,float ay,float az,float bx,float by,float bz,float cx,float cy,float cz,float dx,float dy,float dz,int color) {
            v(ax,ay,az,color); v(bx,by,bz,color); v(cx,cy,cz,color);
            v(ax,ay,az,color); v(cx,cy,cz,color); v(dx,dy,dz,color);
        }
        void disc(float cx, float cy, float cz, float rx, float rz, int color, int seg) {
            for (int i = 0; i < seg; i++) {
                double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
                tri(new float[]{cx, cy, cz},
                    new float[]{cx + (float) Math.cos(a0) * rx, cy, cz + (float) Math.sin(a0) * rz},
                    new float[]{cx + (float) Math.cos(a1) * rx, cy, cz + (float) Math.sin(a1) * rz}, color);
            }
        }
        /** Ruban plat au sol entre deux points (allées, lignes de compartiment). */
        void ribbon(float x0, float z0, float x1, float z1, float w, float y, int color) {
            float dx = x1 - x0, dz = z1 - z0;
            float len = (float) Math.hypot(dx, dz);
            if (len < 0.01f) return;
            float px = -dz / len * w / 2, pz = dx / len * w / 2;
            quad(x0 - px, y, z0 - pz, x0 + px, y, z0 + pz,
                 x1 + px, y, z1 + pz, x1 - px, y, z1 - pz, color);
        }
        void ring(float cx,float cy,float cz,float r,int color,float rot) {
            for(int i=0;i<28;i++){double a=rot+i*Math.PI*2/28,a2=rot+(i+1)*Math.PI*2/28;
                float r0=r*0.88f;
                quad(cx+(float)Math.cos(a)*r0,cy,cz+(float)Math.sin(a)*r0,
                     cx+(float)Math.cos(a)*r,cy,cz+(float)Math.sin(a)*r,
                     cx+(float)Math.cos(a2)*r,cy,cz+(float)Math.sin(a2)*r,
                     cx+(float)Math.cos(a2)*r0,cy,cz+(float)Math.sin(a2)*r0,color);}
        }
        void draw(int posLoc,int colorLoc){
            buffer.clear(); buffer.put(data,0,count*7); buffer.position(0);
            GLES20.glEnableVertexAttribArray(posLoc);
            GLES20.glVertexAttribPointer(posLoc,3,GLES20.GL_FLOAT,false,28,buffer);
            buffer.position(3);
            GLES20.glEnableVertexAttribArray(colorLoc);
            GLES20.glVertexAttribPointer(colorLoc,4,GLES20.GL_FLOAT,false,28,buffer);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,count);
            GLES20.glDisableVertexAttribArray(posLoc);
            GLES20.glDisableVertexAttribArray(colorLoc);
        }
    }
}
