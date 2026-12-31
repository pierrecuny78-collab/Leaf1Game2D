package com.leafvibe.leaf1game2d;

import android.content.Context;
import android.graphics.Color;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * 25.0 — vraie scène 3D du raid (OpenGL ES 2.0) : base ennemie, murs,
 * tours, unités animées, projectiles et effets. Aucun rebuild de monde
 * au geste : caméra par matrices, maillage dynamique borné et réutilisé.
 */
public final class Raid3DView extends GLSurfaceView implements GLSurfaceView.Renderer {
    private Raid25.Battle battle;
    private boolean active = false, ready = false, failed = false;
    private int program, posLoc, colorLoc, mvpLoc;
    private final float[] proj = new float[16], view = new float[16], mvp = new float[16], tmp = new float[16];
    private float yaw = 0f, pitch = 0.86f, distance = 43f, panX = 0f, panZ = -2f;
    private int width = 1, height = 1;
    private long lastFrame = 0;
    private final Mesh mesh = new Mesh(90000);

    public Raid3DView(Context context) {
        super(context);
        setEGLContextClientVersion(2);
        setRenderer(this);
        setRenderMode(RENDERMODE_CONTINUOUSLY);
        setPreserveEGLContextOnPause(true);
    }

    public void setBattle(Raid25.Battle battle) { this.battle = battle; }
    public void setActive(boolean active) {
        this.active = active;
        setVisibility(active ? VISIBLE : GONE);
        if (active) { lastFrame = System.currentTimeMillis(); onResume(); }
        else onPause();
    }
    public boolean isReady() { return ready && !failed; }
    public void orbit(float dx, float dy) {
        yaw = Math.max(-0.85f, Math.min(0.85f, yaw + dx * 0.004f));
        pitch = Math.max(0.48f, Math.min(1.18f, pitch + dy * 0.003f));
    }
    public void zoom(float factor) { distance = Math.max(28f, Math.min(58f, distance / Math.max(0.5f, Math.min(2f, factor)))); }
    public void pan(float dx, float dy) {
        panX = Math.max(-12f, Math.min(12f, panX - dx * 0.025f));
        panZ = Math.max(-13f, Math.min(8f, panZ - dy * 0.025f));
    }
    public void recenter() { yaw = 0; pitch = 0.86f; distance = 43f; panX = 0; panZ = -2f; }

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
        Matrix.perspectiveM(proj, 0, 46f, width / (float)height, 0.5f, 140f);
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

    private void buildScene(float t) {
        int biome = battle.biome;
        int groundA = new int[]{0xFF24104A,0xFF3A1208,0xFF07304A,0xFF1B2450}[biome];
        int groundB = new int[]{0xFF32145F,0xFF571B0A,0xFF0A4560,0xFF27336B}[biome];
        // Terrain damier sombre + zone de déploiement cyan.
        for (int x = -11; x < 11; x++) for (int z = -9; z < 9; z++)
            mesh.quad(x * 2f, 0, z * 2f, x * 2f + 2, 0, z * 2f, x * 2f + 2, 0, z * 2f + 2, x * 2f, 0, z * 2f + 2,
                    ((x + z) & 1) == 0 ? groundA : groundB);
        mesh.quad(-21, 0.04f, 8.2f, 21, 0.04f, 8.2f, 21, 0.04f, 16, -21, 0.04f, 16, 0x5522D3EE);
        for (int i = -10; i <= 10; i++) mesh.box(i * 2f, 0.10f, 8.2f, 0.16f, 0.12f, 0.35f, 0xFF22D3EE);
        // Portails / cristaux de fond.
        for (int i = 0; i < 9; i++) {
            float x = -20 + i * 5f, h = 4 + (i % 3) * 1.7f;
            mesh.crystal(x, h / 2, -19.5f, 0.8f, h, i % 2 == 0 ? 0xFF7C3AED : 0xFF22D3EE, t + i);
            mesh.crystal(x + 2.2f, 1.4f, 17.5f, 0.55f, 2.8f, 0xFFFFD54F, -t + i);
        }
        for (Raid25.Building b : battle.buildings) drawBuilding(b, t);
        for (Raid25.Unit u : battle.units) if (u.alive) drawUnit(u, t);
        for (Raid25.Projectile p : battle.projectiles)
            mesh.crystal(p.x, p.y, p.z, 0.28f, 0.85f, p.color, t * 8f);
        for (Raid25.Effect e : battle.effects) {
            float a = Math.max(0f, Math.min(1f, e.ttl / Math.max(0.01f, e.maxTtl)));
            int col = (e.color & 0x00FFFFFF) | ((int)(a * 150) << 24);
            mesh.ring(e.x, 0.18f, e.z, e.radius * (1.25f - a * 0.25f), col, t);
            mesh.crystal(e.x, 1.6f + (1 - a) * 1.5f, e.z, e.radius * 0.28f, e.radius * 0.9f, col, t * 3f);
        }
    }

    private void drawBuilding(Raid25.Building b, float t) {
        float hpRatio = b.maxHp <= 0 ? 0 : b.hp / b.maxHp;
        if (!b.alive) {
            mesh.box(b.x, 0.35f, b.z, b.radius * 1.5f, 0.7f, b.radius * 1.2f, 0xFF1A1026);
            mesh.crystal(b.x + b.radius * 0.4f, 0.8f, b.z, 0.35f, 1.4f, 0xFF57406E, t);
            return;
        }
        int base = b.kind == 0 ? 0xFF2A1450 : b.kind == 1 ? 0xFF35165E : b.kind == 7 ? 0xFF1D1233 : 0xFF251544;
        int accent = new int[]{0xFFFFD54F,0xFFFF7043,0xFFFFD54F,0xFF22C55E,0xFFAB47BC,0xFF22D3EE,0xFF7C3AED,0xFF8B5CF6,0xFFEC4899}[b.kind];
        float h = b.kind == 0 ? 5.6f : b.kind == 1 ? 5.0f : b.kind == 7 ? 2.0f : 3.0f;
        mesh.box(b.x, h / 2, b.z, b.radius * 1.55f, h, b.radius * 1.55f, base);
        mesh.box(b.x, h + 0.22f, b.z, b.radius * 1.78f, 0.44f, b.radius * 1.78f, 0xFF0B0618);
        mesh.prism(b.x, h + 0.45f, b.z, b.radius * 1.45f, b.kind == 0 ? 2.0f : 1.15f, b.radius * 1.45f, accent);
        if (b.kind == 0) {
            mesh.crystal(b.x, h + 3.1f + (float)Math.sin(t * 2) * 0.18f, b.z, 0.85f, 2.6f, 0xFFFFD54F, t);
            mesh.wing(b.x - 2.8f, h + 1.2f, b.z, -1, 3.2f, 0xFF7C3AED, t);
            mesh.wing(b.x + 2.8f, h + 1.2f, b.z, 1, 3.2f, 0xFF7C3AED, t);
        } else if (b.kind == 1) {
            mesh.crystal(b.x, h + 1.65f, b.z, 0.62f, 1.9f, accent, -t * 1.6f);
            mesh.ring(b.x, h + 1.2f, b.z, 1.25f, 0xAAFFD54F, t);
        } else if (b.kind == 2 || b.kind == 8) {
            mesh.crystal(b.x, h + 1.25f, b.z, 0.75f, 1.7f, accent, t * 1.3f);
            mesh.box(b.x, 0.55f, b.z + b.radius * 0.85f, b.radius, 1.1f, 0.45f, 0xFFFFD54F);
        } else if (b.kind == 3) {
            mesh.ring(b.x, 0.45f, b.z, b.radius * 1.15f, 0xFF8B5A2B, 0);
            mesh.crystal(b.x - 1, 2.1f, b.z, 0.45f, 2.5f, 0xFF22C55E, t);
            mesh.crystal(b.x + 1, 2.0f, b.z + 0.4f, 0.4f, 2.2f, 0xFF22D3EE, -t);
        } else if (b.kind == 6) {
            mesh.ring(b.x, 2.7f, b.z, 1.9f, 0xCC7C3AED, t);
            mesh.crystal(b.x, 2.7f, b.z, 0.7f, 2.4f, 0xFF22D3EE, -t * 2);
        } else if (b.kind != 7) {
            mesh.crystal(b.x, h + 1.25f, b.z, 0.55f, 1.8f, accent, t);
        }
        // Barre de vie 3D au-dessus du bâtiment.
        float y = h + 2.45f, w = Math.max(1.6f, b.radius * 1.7f);
        mesh.box(b.x, y, b.z, w, 0.18f, 0.12f, 0xFF05030D);
        mesh.box(b.x - w / 2 + w * hpRatio / 2, y + 0.02f, b.z, Math.max(0.05f, w * hpRatio), 0.20f, 0.14f,
                hpRatio > 0.45f ? 0xFF22C55E : 0xFFFF7043);
    }

    private void drawUnit(Raid25.Unit u, float t) {
        int body = u.friendly ? (u.hero ? 0xFF0E7490 : 0xFF155E75) : (u.hero ? 0xFF7F1D1D : 0xFF581C87);
        int accent = u.friendly ? 0xFFFFD54F : 0xFFFF7043;
        float bob = u.flying ? 2.35f + (float)Math.sin(u.phase) * 0.28f : 0.95f + Math.abs((float)Math.sin(u.phase)) * 0.16f;
        float s = u.hero ? 1.45f : u.siege ? 1.35f : 1f;
        mesh.ellipsoid(u.x, bob, u.z, 0.72f * s, 0.58f * s, 0.95f * s, body);
        mesh.ellipsoid(u.x, bob + 0.48f * s, u.z - 0.72f * s, 0.48f * s, 0.44f * s, 0.48f * s, body);
        mesh.cone(u.x - 0.34f * s, bob + 1.05f * s, u.z - 0.72f * s, 0.16f * s, 0.75f * s, accent);
        mesh.cone(u.x + 0.34f * s, bob + 1.05f * s, u.z - 0.72f * s, 0.16f * s, 0.75f * s, accent);
        float flap = (float)Math.sin(u.phase * 1.7f) * 0.55f;
        mesh.wing(u.x - 0.65f * s, bob + 0.45f + flap, u.z, -1, 1.55f * s, u.friendly ? 0xFF164E63 : 0xFF4C1D95, t);
        mesh.wing(u.x + 0.65f * s, bob + 0.45f + flap, u.z, 1, 1.55f * s, u.friendly ? 0xFF164E63 : 0xFF4C1D95, t);
        for (int i = 0; i < 4; i++) {
            float lx = u.x + (i % 2 == 0 ? -0.42f : 0.42f) * s;
            float lz = u.z + (i < 2 ? -0.45f : 0.45f) * s;
            float lift = u.flying ? 0.25f : Math.max(0, (float)Math.sin(u.phase + i * Math.PI)) * 0.28f;
            mesh.box(lx, 0.42f * s + lift, lz, 0.24f * s, 0.85f * s, 0.24f * s, body);
        }
        // Queue segmentée + cristal dorsal.
        for (int i = 0; i < 4; i++)
            mesh.ellipsoid(u.x + (float)Math.sin(u.phase + i) * 0.18f, bob + i * 0.16f,
                    u.z + (0.95f + i * 0.38f) * s, (0.34f - i * 0.05f) * s, 0.28f * s, 0.34f * s, body);
        mesh.crystal(u.x, bob + 0.95f * s, u.z + 0.1f, 0.30f * s, 0.95f * s, accent, t * 2 + u.phase);
        if (u.siege) {
            mesh.box(u.x, bob + 0.75f, u.z - 0.4f, 0.55f, 0.55f, 2.0f, 0xFF292524);
            mesh.crystal(u.x, bob + 0.75f, u.z - 1.55f, 0.38f, 0.9f, 0xFFFF7043, t * 4);
        }
        float ratio = u.maxHp <= 0 ? 0 : Math.max(0, u.hp / u.maxHp);
        float y = bob + 1.75f * s, w = 1.55f * s;
        mesh.box(u.x, y, u.z, w, 0.15f, 0.10f, 0xFF05030D);
        mesh.box(u.x - w / 2 + w * ratio / 2, y + 0.02f, u.z, Math.max(0.04f, w * ratio), 0.17f, 0.12f,
                u.friendly ? 0xFF22D3EE : 0xFFFF7043);
        if (u.hero && u.friendly && u.ultimate >= 100f)
            mesh.ring(u.x, 0.22f, u.z, 1.8f + (float)Math.sin(t * 6) * 0.18f, 0xCCFFD54F, t);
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
        void box(float cx,float cy,float cz,float w,float h,float d,int color) {
            float x0=cx-w/2,x1=cx+w/2,y0=cy-h/2,y1=cy+h/2,z0=cz-d/2,z1=cz+d/2;
            int dark=shade(color,0.62f), mid=shade(color,0.82f), light=shade(color,1.12f);
            quad(x0,y1,z0,x1,y1,z0,x1,y1,z1,x0,y1,z1,light);
            quad(x0,y0,z1,x1,y0,z1,x1,y1,z1,x0,y1,z1,mid);
            quad(x1,y0,z0,x0,y0,z0,x0,y1,z0,x1,y1,z0,dark);
            quad(x0,y0,z0,x0,y0,z1,x0,y1,z1,x0,y1,z0,dark);
            quad(x1,y0,z1,x1,y0,z0,x1,y1,z0,x1,y1,z1,mid);
        }
        void prism(float cx,float cy,float cz,float w,float h,float d,int color) {
            float x0=cx-w/2,x1=cx+w/2,z0=cz-d/2,z1=cz+d/2;
            float[] a={x0,cy,z0},b={x1,cy,z0},c={x1,cy,z1},e={x0,cy,z1},top={cx,cy+h,cz};
            tri(a,b,top,shade(color,0.8f)); tri(b,c,top,color); tri(c,e,top,shade(color,1.1f)); tri(e,a,top,shade(color,0.65f));
        }
        void cone(float cx,float cy,float cz,float r,float h,int color) {
            float[] top={cx,cy+h/2,cz};
            for(int i=0;i<8;i++){double a=i*Math.PI/4,a2=(i+1)*Math.PI/4;
                tri(new float[]{cx+(float)Math.cos(a)*r,cy-h/2,cz+(float)Math.sin(a)*r},
                    new float[]{cx+(float)Math.cos(a2)*r,cy-h/2,cz+(float)Math.sin(a2)*r},top,i%2==0?color:shade(color,0.72f));}
        }
        void crystal(float cx,float cy,float cz,float r,float h,int color,float rot) {
            float[] top={cx,cy+h/2,cz}, bot={cx,cy-h/2,cz};
            for(int i=0;i<6;i++){double a=rot+i*Math.PI/3,a2=rot+(i+1)*Math.PI/3;
                float[] p={cx+(float)Math.cos(a)*r,cy,cz+(float)Math.sin(a)*r};
                float[] q={cx+(float)Math.cos(a2)*r,cy,cz+(float)Math.sin(a2)*r};
                tri(p,q,top,i%2==0?color:shade(color,1.18f));
                tri(q,p,bot,i%2==0?shade(color,0.62f):shade(color,0.82f));}
        }
        void ellipsoid(float cx,float cy,float cz,float rx,float ry,float rz,int color) {
            int lat=7, lon=10;
            for(int i=0;i<lat;i++){double p0=Math.PI*i/lat,p1=Math.PI*(i+1)/lat;
                for(int j=0;j<lon;j++){double a0=j*Math.PI*2/lon,a1=(j+1)*Math.PI*2/lon;
                    float[] a=sph(cx,cy,cz,rx,ry,rz,p0,a0),b=sph(cx,cy,cz,rx,ry,rz,p0,a1);
                    float[] c=sph(cx,cy,cz,rx,ry,rz,p1,a1),d=sph(cx,cy,cz,rx,ry,rz,p1,a0);
                    int col=(i+j)%2==0?color:shade(color,0.78f);
                    tri(a,b,c,col); tri(a,c,d,col);}}
        }
        private float[] sph(float cx,float cy,float cz,float rx,float ry,float rz,double p,double a){
            return new float[]{cx+(float)(Math.sin(p)*Math.cos(a))*rx,cy+(float)Math.cos(p)*ry,cz+(float)(Math.sin(p)*Math.sin(a))*rz};
        }
        void wing(float cx,float cy,float cz,int side,float size,int color,float t) {
            float flap=(float)Math.sin(t*7f)*0.22f;
            float[] root={cx,cy,cz}, tip={cx+side*size,cy+0.55f+flap,cz+0.35f};
            float[] mid={cx+side*size*0.55f,cy+0.15f,cz+0.95f}, low={cx+side*size*0.72f,cy-0.35f+flap,cz+1.25f};
            tri(root,tip,mid,color); tri(root,mid,low,shade(color,0.72f));
            tri(root,mid,tip,shade(color,1.15f)); tri(root,low,mid,color);
        }
        void ring(float cx,float cy,float cz,float r,int color,float rot) {
            for(int i=0;i<28;i++){double a=rot+i*Math.PI*2/28,a2=rot+(i+1)*Math.PI*2/28;
                float r0=r*0.88f;
                quad(cx+(float)Math.cos(a)*r0,cy,cz+(float)Math.sin(a)*r0,
                     cx+(float)Math.cos(a)*r,cy,cz+(float)Math.sin(a)*r,
                     cx+(float)Math.cos(a2)*r,cy,cz+(float)Math.sin(a2)*r,
                     cx+(float)Math.cos(a2)*r0,cy,cz+(float)Math.sin(a2)*r0,color);}
        }
        private int shade(int color,float f){
            return Color.argb(Color.alpha(color),
                Math.max(0,Math.min(255,(int)(Color.red(color)*f))),
                Math.max(0,Math.min(255,(int)(Color.green(color)*f))),
                Math.max(0,Math.min(255,(int)(Color.blue(color)*f))));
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
