package com.leafvibe.leaf1game2d;

import java.util.ArrayList;
import java.util.List;

/**
 * Leaf of Legend — géométrie 3D stylisée originale, sans Android.
 * Royaume première vue dense, coloré, joyeux, cel-shading : murs à
 * compartiments + muraille à tourelles, défenses variées (baliste, canon,
 * mortier cristal, tour givre, catapulte), ressources, héros/habitants/
 * gardes/enfants, mini-pets et oiseaux, fontaines, portails, statues,
 * habitats fleuris, arbres (dont sakura/pin), fleurs, lanternes, guirlandes
 * de fanions et bannières, contours encre prune + liserés or.
 * Fluidité : mesh statique (chunks quadrants cullables) séparé du mesh
 * dynamique (joueur + pets suiveurs, déplacé par uniform) ; aucun rebuild
 * sur geste (orbite/pan/zoom/déplacement = caméra/uniform seulement).
 * Segments des primitives réduits par qualité (LOD) pour tenir les budgets
 * triangles mesurés ci-dessous malgré la densité. Animations = parts
 * existantes du shader (1 rebond, 2 ailes, 3 balancement, 4 particules,
 * 5 glow, 6 eau, 7 météo, 8/9 marche). Aucun asset de jeu tiers.
 * Sommets : x,y,z, nx,ny,nz, r,g,b,a, part.
 */
public final class World3DGeometry {
    public static final int STRIDE = 11;
    private World3DGeometry() {}

    public static final class Entity {
        public int uid, level = 1, element = 2, seed = 1, rot = 0;
        public String kind = "decor", item = "arbre", label = "";
        public float x, z; // monde -30..30
        public Entity() {}
        public Entity(int uid, String kind, String item, String label,
                      float x, float z, int level, int element, int rot) {
            this.uid = uid; this.kind = kind; this.item = item; this.label = label;
            this.x = x; this.z = z; this.level = Math.max(0, level);
            this.element = Math.max(0, Math.min(9, element)); this.rot = rot;
            this.seed = uid * 131 + item.hashCode();
        }
        public float radius() {
            if ("tower".equals(kind)) return 2.1f;
            if ("habitat".equals(kind)) return 3.4f;
            if ("building".equals(kind)) return 2.8f + tier(level) * 0.22f;
            return item.contains("arbre") ? 1.1f : 1.5f;
        }
    }

    public static final class Pet {
        public int seed, element, stage, plan;
        public float x, z, scale = 1f;
        public boolean shiny, flying;
        public boolean bubble; public int variant; public float bubbleSize = 1f;
        public Pet(int seed, int element, int stage, int plan, float x, float z) {
            this.seed = seed; this.element = Math.max(0, Math.min(9, element));
            this.stage = Math.max(0, Math.min(9, stage)); this.plan = Math.abs(plan) % 16;
            this.x = x; this.z = z; this.scale = 0.55f + this.stage * 0.20f;
            this.flying = plan == 1 || plan == 7 || plan == 13 || plan == 0;
        }
    }

    public static int tier(int level) {
        if (level <= 0) return 0;
        if (level < 3) return 1;
        if (level < 6) return 2;
        if (level < 10) return 3;
        if (level < 15) return 4;
        return 5;
    }
    public static float tierScale(int level) { return 0.82f + tier(level) * 0.17f; }
    public static float tierHeight(int level) { return 0.8f + tier(level) * 0.34f; }

    private static final float[][] ELEMENT = {
        {0.96f,0.32f,0.18f},{0.15f,0.55f,0.95f},{0.25f,0.78f,0.35f},
        {0.98f,0.78f,0.20f},{0.55f,0.35f,0.95f},{0.65f,0.90f,1.00f},
        {0.45f,0.30f,0.18f},{0.95f,0.45f,0.75f},{0.20f,0.85f,0.80f},
        {1.00f,0.62f,0.25f}};
    // Palette joyeuse anime/cel : murs crème pastel, toits bonbon saturés,
    // pierre lavande claire, contours encre prune (lisibles, pas trou noir).
    private static final float[][] WALL = {
        {0.99f,0.91f,0.76f},{1.00f,0.86f,0.72f},{0.90f,0.96f,0.82f},
        {0.93f,0.87f,1.00f},{1.00f,0.93f,0.80f},{1.00f,0.89f,0.64f}};
    private static final float[][] ROOF = {
        {0.98f,0.30f,0.42f},{0.08f,0.78f,0.82f},{1.00f,0.72f,0.12f},
        {0.62f,0.32f,0.98f},{1.00f,0.45f,0.72f},{1.00f,0.52f,0.14f}};
    private static final float[] GOLD = {0.98f,0.76f,0.28f,1f};
    private static final float[] EMERALD = {0.14f,0.85f,0.62f,1f};
    private static final float[] INK = {0.17f,0.11f,0.30f,1f};
    private static final float[] OBSIDIAN = {0.52f,0.45f,0.72f,1f}; // pierre lavande
    private static final float[] CREAM = {1.00f,0.96f,0.86f,1f};
    private static final float[] CORAL = {1.00f,0.45f,0.38f,1f};
    private static final float[] SAKURA = {1.00f,0.68f,0.82f,1f};
    private static final float[] LEAF = {0.24f,0.78f,0.34f,1f};
    private static final float[] WOOD = {0.58f,0.38f,0.22f,1f};
    private static final float[][] CANDY = {
        {1.00f,0.38f,0.45f},{1.00f,0.72f,0.15f},{0.25f,0.85f,0.55f},
        {0.15f,0.72f,0.98f},{0.65f,0.40f,1.00f},{1.00f,0.50f,0.78f}};

    /** Mesh + plages dessinables par chunk (culling distance dans la vue). */
    public static final class Mesh {
        public final float[] data; public final int[] ranges; // start,count,cx10,cz10
        Mesh(float[] d, int[] r) { data = d; ranges = r; }
        public int triangles() { return data.length / (STRIDE * 3); }
    }
    // Budgets mesurés (scène réelle première vue : base 19 + 6 habitats +
    // village 14 + 19 pets/boss + 8 suiveurs, districts=1, anneau=0) :
    // 41 563 / 55 044 / 79 863 triangles, en baisse vs avant dressing dense
    // (50 034 / 64 283 / 82 362) grâce au LOD de segments. Le pire cas
    // fin de partie (6 districts + anneau 6 + scène pleine) dépasse :
    // 47 957 / 64 067 / 93 231 — le LOD auto FPS des vues baisse alors la
    // qualité. Triangles animés (ré-upload CPU Filament 20 Hz) aussi en
    // baisse : 19 835 / 25 758 / 33 391 vs 27 720 / 33 136 / 36 764 avant.
    public static final int[] TRIANGLE_BUDGET = {44000, 58000, 84000};
    public static final int[] PARTICLE_BUDGET = {220, 520, 1000};

    static final class Builder {
        float[] v = new float[1 << 15]; int n = 0;
        int quality = 1; int particleScalePct = 100; int particlesUsed = 0; int particleBudget = 100000;
        float segScale = 0.68f; // LOD segments sphères/prismes/disques par qualité
        int seg(int s, int min) { return Math.max(min, Math.round(s * segScale)); }
        final java.util.ArrayList<Integer> ranges = new java.util.ArrayList<>();
        private int rangeStart = 0; private float rangeCx = 0, rangeCz = 0;
        void mark(float cx, float cz) {
            int verts = n / STRIDE;
            if (verts > rangeStart) {
                ranges.add(rangeStart); ranges.add(verts - rangeStart);
                ranges.add(Math.round(rangeCx * 10)); ranges.add(Math.round(rangeCz * 10));
            }
            rangeStart = verts; rangeCx = cx; rangeCz = cz;
        }
        Mesh mesh() {
            mark(rangeCx, rangeCz);
            float[] d = new float[n]; System.arraycopy(v, 0, d, 0, n);
            int[] r = new int[ranges.size()];
            for (int i = 0; i < r.length; i++) r[i] = ranges.get(i);
            return new Mesh(d, r);
        }
        private void push(float f) {
            if (n == v.length) { float[] nv = new float[v.length * 2]; System.arraycopy(v, 0, nv, 0, n); v = nv; }
            v[n++] = f;
        }
        void tri(float[] a, float[] b, float[] c, float[] col, float part) {
            float ux=b[0]-a[0], uy=b[1]-a[1], uz=b[2]-a[2];
            float vx=c[0]-a[0], vy=c[1]-a[1], vz=c[2]-a[2];
            float nx=uy*vz-uz*vy, ny=uz*vx-ux*vz, nz=ux*vy-uy*vx;
            float len=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
            if (len < 1e-7f) return;
            nx/=len; ny/=len; nz/=len;
            float alpha = col.length > 3 ? col[3] : 1f;
            push(a[0]);push(a[1]);push(a[2]);push(nx);push(ny);push(nz);push(col[0]);push(col[1]);push(col[2]);push(alpha);push(part);
            push(b[0]);push(b[1]);push(b[2]);push(nx);push(ny);push(nz);push(col[0]);push(col[1]);push(col[2]);push(alpha);push(part);
            push(c[0]);push(c[1]);push(c[2]);push(nx);push(ny);push(nz);push(col[0]);push(col[1]);push(col[2]);push(alpha);push(part);
        }
        void quad(float[] a,float[] b,float[] c,float[] d,float[] col,float part){
            tri(a,b,c,col,part); tri(a,c,d,col,part);
        }
        float[] build(){ float[] o=new float[n]; System.arraycopy(v,0,o,0,n); return o; }
    }

    private static float[] p(float x,float y,float z){return new float[]{x,y,z};}
    private static float[] col(float r,float g,float b){return new float[]{r,g,b,1f};}
    private static float[] cola(float r,float g,float b,float a){return new float[]{r,g,b,a};}
    private static float[] mix(float[] a,float[] b,float t){
        return cola(a[0]+(b[0]-a[0])*t,a[1]+(b[1]-a[1])*t,a[2]+(b[2]-a[2])*t,
                (a.length>3?a[3]:1f)+((b.length>3?b[3]:1f)-(a.length>3?a[3]:1f))*t);
    }
    private static float hash(int n){ int x=n*1103515245+12345; x^=x>>>13; x*=1274126177; return ((x>>>8)&0xffff)/65535f; }

    public static float terrainHeight(float x,float z,int theme){
        float d=(float)Math.sqrt(x*x+z*z);
        float island=Math.max(0f,1f-d/54f); // 14.0 : relief large, herbe jusqu'aux anneaux
        float relief=(float)(Math.sin(x*0.22+theme)*0.55+Math.cos(z*0.19-theme*0.7)*0.5
                +Math.sin((x+z)*0.11)*0.35);
        return -1.05f+island*2.45f+relief*island;
    }

    private static void disc(Builder b,float cx,float cy,float cz,float rx,float rz,float[] c,float part,int seg){
        seg = b.seg(seg, 6);
        for(int i=0;i<seg;i++){
            double a0=i*Math.PI*2/seg,a1=(i+1)*Math.PI*2/seg;
            b.tri(p(cx,cy,cz),p(cx+(float)Math.cos(a0)*rx,cy,cz+(float)Math.sin(a0)*rz),
                    p(cx+(float)Math.cos(a1)*rx,cy,cz+(float)Math.sin(a1)*rz),c,part);
        }
    }
    private static void shadow(Builder b,float x,float z,float r,int theme){
        disc(b,x,terrainHeight(x,z,theme)+0.06f,z,r*1.25f,r*0.72f,cola(0,0,0,0.28f),0,14);
    }
    private static void box(Builder b,float cx,float cy,float cz,float sx,float sy,float sz,
                            float[] c,float part,float rot){
        float hx=sx/2,hy=sy/2,hz=sz/2,cs=(float)Math.cos(rot),sn=(float)Math.sin(rot);
        float[][] q=new float[8][];
        int i=0;
        for(int yy=-1;yy<=1;yy+=2)for(int zz=-1;zz<=1;zz+=2)for(int xx=-1;xx<=1;xx+=2){
            float lx=xx*hx,lz=zz*hz;
            q[i++]=p(cx+lx*cs-lz*sn,cy+yy*hy,cz+lx*sn+lz*cs);
        }
        // q: y- z- x-,x+ ; y- z+ x-,x+ ; y+ ...
        b.quad(q[4],q[5],q[7],q[6],c,part); b.quad(q[1],q[0],q[2],q[3],mix(c,col(0,0,0),0.25f),part);
        b.quad(q[0],q[4],q[6],q[2],mix(c,col(0,0,0),0.12f),part);
        b.quad(q[5],q[1],q[3],q[7],mix(c,col(1,1,1),0.08f),part);
        b.quad(q[2],q[6],q[7],q[3],mix(c,col(0,0,0),0.18f),part);
        b.quad(q[1],q[5],q[4],q[0],mix(c,col(1,1,1),0.14f),part);
    }
    private static void pyramid(Builder b,float cx,float cy,float cz,float sx,float sy,float sz,
                                float[] c,float part,float rot){
        float hx=sx/2,hz=sz/2,cs=(float)Math.cos(rot),sn=(float)Math.sin(rot);
        float[][] q=new float[4][];
        float[][] l={{-hx,-hz},{hx,-hz},{hx,hz},{-hx,hz}};
        for(int i=0;i<4;i++)q[i]=p(cx+l[i][0]*cs-l[i][1]*sn,cy,cz+l[i][0]*sn+l[i][1]*cs);
        float[] top=p(cx,cy+sy,cz);
        for(int i=0;i<4;i++)b.tri(q[i],q[(i+1)%4],top,i%2==0?c:mix(c,col(1,1,1),0.12f),part);
        b.quad(q[3],q[2],q[1],q[0],mix(c,col(0,0,0),0.3f),part);
    }
    private static void prism(Builder b,float cx,float cy,float cz,float r,float h,int seg,
                              float[] c,float part,float topScale){
        seg = b.seg(seg, 5);
        for(int i=0;i<seg;i++){
            double a0=i*Math.PI*2/seg,a1=(i+1)*Math.PI*2/seg;
            float x0=cx+(float)Math.cos(a0)*r,z0=cz+(float)Math.sin(a0)*r;
            float x1=cx+(float)Math.cos(a1)*r,z1=cz+(float)Math.sin(a1)*r;
            float tx0=cx+(float)Math.cos(a0)*r*topScale,tz0=cz+(float)Math.sin(a0)*r*topScale;
            float tx1=cx+(float)Math.cos(a1)*r*topScale,tz1=cz+(float)Math.sin(a1)*r*topScale;
            b.quad(p(x0,cy,z0),p(x1,cy,z1),p(tx1,cy+h,tz1),p(tx0,cy+h,tz0),
                    i%2==0?c:mix(c,col(1,1,1),0.10f),part);
            b.tri(p(cx,cy+h,cz),p(tx0,cy+h,tz0),p(tx1,cy+h,tz1),mix(c,col(1,1,1),0.16f),part);
        }
    }
    private static void cone(Builder b,float cx,float cy,float cz,float r,float h,int seg,float[] c,float part){
        prism(b,cx,cy,cz,r,h,seg,c,part,0.02f);
    }
    private static void sphere(Builder b,float cx,float cy,float cz,float rx,float ry,float rz,
                               float[] c,float part,int seg){
        seg = b.seg(seg, 5);
        int rings=Math.max(3,seg/2);
        for(int j=0;j<rings;j++){
            double v0=j*Math.PI/rings,v1=(j+1)*Math.PI/rings;
            for(int i=0;i<seg;i++){
                double a0=i*Math.PI*2/seg,a1=(i+1)*Math.PI*2/seg;
                float[] q00=p(cx+(float)(Math.cos(a0)*Math.sin(v0))*rx,cy+(float)Math.cos(v0)*ry,cz+(float)(Math.sin(a0)*Math.sin(v0))*rz);
                float[] q10=p(cx+(float)(Math.cos(a1)*Math.sin(v0))*rx,cy+(float)Math.cos(v0)*ry,cz+(float)(Math.sin(a1)*Math.sin(v0))*rz);
                float[] q11=p(cx+(float)(Math.cos(a1)*Math.sin(v1))*rx,cy+(float)Math.cos(v1)*ry,cz+(float)(Math.sin(a1)*Math.sin(v1))*rz);
                float[] q01=p(cx+(float)(Math.cos(a0)*Math.sin(v1))*rx,cy+(float)Math.cos(v1)*ry,cz+(float)(Math.sin(a0)*Math.sin(v1))*rz);
                b.quad(q00,q10,q11,q01,(i+j)%2==0?c:mix(c,col(1,1,1),0.07f),part);
            }
        }
    }
    private static void particles(Builder b,float x,float y,float z,float[] c,int n,float spread,int seed){
        n = Math.min(n * b.particleScalePct / 100, Math.max(0, b.particleBudget - b.particlesUsed));
        b.particlesUsed += n;
        for(int i=0;i<n;i++){
            float a=hash(seed+i*17)*6.283f,r=spread*(0.35f+hash(seed+i*31)*0.65f);
            float px=x+(float)Math.cos(a)*r,pz=z+(float)Math.sin(a)*r;
            float py=y+hash(seed+i*43)*2.2f,s=0.09f+hash(seed+i*7)*0.10f;
            float[] cc=cola(c[0],c[1],c[2],0.75f);
            b.tri(p(px-s,py,pz),p(px+s,py,pz),p(px,py+s*1.8f,pz),cc,4f);
            b.tri(p(px,py,pz-s),p(px,py,pz+s),p(px,py+s*1.8f,pz),cc,4f);
        }
    }

    private static void tree(Builder b,float x,float z,float s,int theme,int seed){
        float y=terrainHeight(x,z,theme);
        shadow(b,x,z,1.25f*s,theme);
        prism(b,x,y,z,0.26f*s,1.75f*s,7,WOOD,0,0.62f);
        int variant = Math.abs(seed) % 5;
        if (variant == 3) { // pin étagé joyeux
            for (int i = 0; i < 3; i++)
                cone(b,x,y+(1.15f+i*0.85f)*s,z,(1.25f-i*0.32f)*s,1.25f*s,8,
                        mix(LEAF,col(0.10f,0.55f,0.45f),i*0.22f),3f);
            sphere(b,x,y+3.95f*s,z,0.20f*s,0.24f*s,0.20f*s,GOLD,5f,6);
            if (hash(seed) > 0.5f) particles(b,x,y+2.6f*s,z,col(1f,0.9f,0.45f),4,1.1f*s,seed);
            return;
        }
        for(int i=0;i<(b.quality==2?2:0);i++){double a=seed+i*2.1;
            cone(b,x,y+1.15f*s,z,0.13f*s,1.15f*s,6,col(0.46f,0.30f,0.17f),3f);
            sphere(b,x+(float)Math.cos(a)*0.72f*s,y+(2.05f+(i%2)*0.45f)*s,z+(float)Math.sin(a)*0.72f*s,
                    0.78f*s,0.68f*s,0.78f*s,mix(col(0.22f,0.08f,0.55f),ELEMENT[(theme+i)%10],0.35f),3f,6);}
        float[] leaf = variant == 0 ? SAKURA
                : variant == 1 ? mix(LEAF,CANDY[Math.abs(seed)%6],0.30f)
                : mix(LEAF,ELEMENT[theme%10],0.14f);
        sphere(b,x,y+2.85f*s,z,1.18f*s,1.02f*s,1.18f*s,leaf,3f,7);
        sphere(b,x-0.55f*s,y+2.35f*s,z+0.28f*s,0.78f*s,0.66f*s,0.78f*s,mix(leaf,col(1,1,1),0.14f),3f,6);
        sphere(b,x+0.58f*s,y+2.50f*s,z-0.20f*s,0.72f*s,0.62f*s,0.72f*s,mix(leaf,GOLD,0.14f),3f,6);
        for(int i=0;i<(b.quality<1?1:b.quality==1?2:3);i++){double a=seed+i*1.35;
            cone(b,x+(float)Math.cos(a)*0.95f*s,y+(2.15f+(i%3)*0.42f)*s,z+(float)Math.sin(a)*0.95f*s,
                    0.13f*s,0.24f*s,5,CANDY[(Math.abs(seed)+i)%6],5f);}
        if(hash(seed)>0.45f)particles(b,x,y+2.5f*s,z,col(1f,0.9f,0.45f),5,1.25f*s,seed);
    }
    private static void rock(Builder b,float x,float z,float s,int theme,int seed){
        float y=terrainHeight(x,z,theme); shadow(b,x,z,1.15f*s,theme);
        sphere(b,x,y+0.42f*s,z,1.12f*s,0.80f*s,0.88f*s,mix(OBSIDIAN,CREAM,0.30f),0,8);
        cone(b,x+0.58f*s,y+0.18f*s,z-0.20f*s,0.44f*s,1.45f*s,6,cola(0.25f,0.80f,1.00f,0.92f),5f);
        cone(b,x-0.55f*s,y+0.15f*s,z+0.35f*s,0.34f*s,1.02f*s,6,cola(0.78f,0.40f,1.00f,0.92f),5f);
        sphere(b,x-0.30f*s,y+1.02f*s,z+0.25f*s,0.58f*s,0.20f*s,0.46f*s,mix(LEAF,CREAM,0.25f),3f,7);
        for(int i=0;i<(b.quality<1?1:3);i++)
            cone(b,x+(-0.65f+i*0.55f)*s,y+0.22f*s,z+(-0.38f+i*0.22f)*s,(0.20f-i*0.03f)*s,(0.95f-i*0.16f)*s,6,
                    cola(ELEMENT[(theme+i)%10][0],ELEMENT[(theme+i)%10][1],ELEMENT[(theme+i)%10][2],0.90f),5f);
        if(b.quality>0)particles(b,x,y+1.25f*s,z,ELEMENT[theme%10],4,1.0f*s,seed);
    }

    private static void building(Builder b,Entity e,int theme,boolean selected){
        float y=terrainHeight(e.x,e.z,theme);
        int t=tier(e.level); float sc=tierScale(e.level), ht=tierHeight(e.level);
        float rot=e.rot*(float)Math.PI/2f;
        shadow(b,e.x,e.z,2.7f*sc,theme);
        float[] wall=WALL[(t+e.element)%6], roof=ROOF[(t*2+e.element)%6], accent=ELEMENT[e.element];
        // Socle qui s'élargit, corps plus haut, toit/bannière/cristaux par palier.
        box(b,e.x,y+0.22f,e.z,5.2f*sc,0.44f,4.6f*sc,mix(OBSIDIAN,CREAM,0.35f),0,rot);
        box(b,e.x,y+0.44f+1.25f*ht,e.z,4.1f*sc,2.5f*ht,3.6f*sc,wall,0,rot);
        if(t>=2)box(b,e.x+1.65f*sc,y+0.44f+0.95f*ht,e.z+0.5f*sc,1.7f*sc,1.9f*ht,2.2f*sc,mix(wall,accent,0.18f),0,rot);
        if(t>=3)prism(b,e.x-1.85f*sc,y+0.4f,e.z-0.8f*sc,0.85f*sc,3.7f*ht,9,mix(wall,col(1,1,1),0.12f),0,0.82f);
        pyramid(b,e.x,y+0.44f+2.5f*ht,e.z,4.9f*sc,1.55f*ht,4.3f*sc,roof,0,rot);
        box(b,e.x,y+0.44f+2.52f*ht,e.z,5.05f*sc,0.16f,4.45f*sc,INK,0,rot); // contour toit cel
        sphere(b,e.x,y+0.62f+4.10f*ht,e.z,0.20f*sc,0.26f*sc,0.20f*sc,GOLD,5f,6);
        if(t>=3)cone(b,e.x-1.85f*sc,y+0.4f+3.7f*ht,e.z-0.8f*sc,1.05f*sc,1.35f*ht,9,roof,0);
        // Porte/fenêtres lumineuses, bannière élémentaire.
        box(b,e.x,y+1.05f*ht,e.z+1.83f*sc,1.12f*sc,1.86f*ht,0.09f,INK,0,rot);
        box(b,e.x,y+1.05f*ht,e.z+1.87f*sc,0.95f*sc,1.7f*ht,0.10f,WOOD,0,rot);
        cone(b,e.x+0.32f*sc,y+0.95f*ht,e.z+1.95f*sc,0.10f,0.22f,5,GOLD,5f);
        for(int i=-1;i<=1;i+=2)box(b,e.x+i*1.25f*sc,y+1.75f*ht,e.z+1.84f*sc,0.62f*sc,0.72f*ht,0.08f,
                cola(1f,0.86f,0.38f,0.92f),5f,rot);
        box(b,e.x+1.95f*sc,y+2.25f*ht,e.z+1.72f*sc,0.12f,1.55f*ht,0.75f*sc,accent,3f,rot);
        if(t>=4){
            sphere(b,e.x,y+0.7f+4.15f*ht,e.z,0.42f*sc,0.62f*sc,0.42f*sc,cola(accent[0],accent[1],accent[2],0.9f),5f,10);
            particles(b,e.x,y+3.4f*ht,e.z,accent,10+t*2,2.5f*sc,e.seed);
        }
        if(t>=5)for(int i=0;i<4;i++){
            double a=i*Math.PI/2+0.4;
            cone(b,e.x+(float)Math.cos(a)*2.45f*sc,y+0.4f,e.z+(float)Math.sin(a)*2.1f*sc,
                    0.38f*sc,2.4f*ht,6,cola(accent[0],accent[1],accent[2],0.88f),5f);
        }
        // 15.1 texture: assises de pierre, tuiles, cadres/volets, enseigne.
        for(int i=0;i<(b.quality<2?0:3);i++)box(b,e.x,y+(0.85f+i*0.62f)*ht,e.z+1.82f*sc,4.14f*sc,0.09f,0.06f,mix(wall,col(0,0,0),0.18f),0,rot);
        for(int i=(b.quality<2?3:-1);i<=(b.quality<2?2:1);i++)box(b,e.x+i*0.82f*sc,y+0.44f+3.28f*ht,e.z+1.55f*sc,0.62f*sc,0.10f,0.72f*sc,mix(roof,col(1,1,1),0.10f),0,rot);
        for(int i=-1;i<=1;i+=2){ if(b.quality<2) break;
            box(b,e.x+i*1.25f*sc-0.42f*sc,y+1.75f*ht,e.z+1.87f*sc,0.18f*sc,0.82f*ht,0.07f,accent,0,rot);
            box(b,e.x+i*1.25f*sc+0.42f*sc,y+1.75f*ht,e.z+1.87f*sc,0.18f*sc,0.82f*ht,0.07f,accent,0,rot);
        }
        if(b.quality>0)box(b,e.x,y+2.35f*ht,e.z+1.88f*sc,1.25f*sc,0.42f*ht,0.08f,col(0.98f,0.76f,0.28f),5f,rot);
        if(b.quality>0)cone(b,e.x,y+2.22f*ht,e.z+1.95f*sc,0.20f*sc,0.34f*sc,6,accent,5f);
        // 19.0 alignement concept: colombages, tuiles dorées, cheminée, lanternes, fleurs.
        if(b.quality>1){
            for(int i=-1;i<=1;i++)box(b,e.x+i*1.55f*sc,y+1.55f*ht,e.z+1.86f*sc,0.16f*sc,2.15f*ht,0.07f,INK,0,rot);
            box(b,e.x,y+2.55f*ht,e.z+1.86f*sc,4.16f*sc,0.16f*ht,0.07f,INK,0,rot);
            for(int i=0;i<4;i++)box(b,e.x+(-1.65f+i*1.10f)*sc,y+(3.02f+i*0.16f)*ht,e.z+(1.72f-i*0.30f)*sc,0.92f*sc,0.10f,0.58f*sc,i%2==0?GOLD:mix(roof,col(1,1,1),0.16f),5f,rot);
            box(b,e.x+1.35f*sc,y+3.75f*ht,e.z-0.75f*sc,0.52f*sc,1.05f*ht,0.52f*sc,OBSIDIAN,0,rot);
            particles(b,e.x+1.35f*sc,y+4.45f*ht,e.z-0.75f*sc,col(0.92f,0.95f,1f),6,0.55f*sc,e.seed+91);
            for(int i=-1;i<=1;i+=2){
                cone(b,e.x+i*2.18f*sc,y+1.88f*ht,e.z+1.95f*sc,0.22f*sc,0.48f*sc,6,cola(1f,0.82f,0.35f,0.95f),5f);
                box(b,e.x+i*1.25f*sc,y+1.28f*ht,e.z+1.92f*sc,0.78f*sc,0.20f*ht,0.18f*sc,EMERALD,3f,rot);
                cone(b,e.x+i*1.25f*sc,y+1.38f*ht,e.z+1.98f*sc,0.19f*sc,0.36f*sc,5,accent,5f);
            }
        }
        inkTrim(b,e,y,sc,ht,rot); buildingProps(b,e,y,sc,ht,rot,accent);
        if (b.quality > 0) { // pas de porte + fanions; pots fleuris en qualité élevée
            disc(b,e.x,y+0.10f,e.z+2.45f*sc,1.15f*sc,0.62f*sc,mix(CREAM,CORAL,0.25f),0,9);
            bunting(b,e.x-2.0f*sc,e.z+2.05f*sc,e.x+2.0f*sc,e.z+2.05f*sc,y+2.95f*ht,theme,e.seed);
            if (b.quality > 1) for (int i=-1;i<=1;i+=2) {
                prism(b,e.x+i*0.85f*sc,y+0.05f,e.z+2.15f*sc,0.26f*sc,0.42f,5,CORAL,0,0.75f);
                cone(b,e.x+i*0.85f*sc,y+0.45f,e.z+2.15f*sc,0.32f*sc,0.55f*sc,6,
                        CANDY[Math.abs(e.seed+i)%6],3f);
            }
        }
        if(selected)disc(b,e.x,y+0.10f,e.z,3.5f*sc,3.0f*sc,cola(1f,0.85f,0.2f,0.34f),5f,24);
    }

    private static boolean has(Entity e,String... ids){for(String id:ids)if(id.equals(e.item))return true;return false;}
    private static void inkTrim(Builder b,Entity e,float y,float sc,float ht,float rot){
        // Contours encre + liserés or/cyan : lecture cel-shading même en PBR.
        box(b,e.x,y+0.48f,e.z,5.45f*sc,0.16f,4.85f*sc,INK,0,rot);
        box(b,e.x,y+0.44f+2.52f*ht,e.z,4.35f*sc,0.18f,3.85f*sc,GOLD,5f,rot);
        for(int i=-1;i<=1;i+=2){
            box(b,e.x+i*2.08f*sc,y+1.55f*ht,e.z+1.84f*sc,0.16f,2.5f*ht,0.10f,INK,0,rot);
            box(b,e.x+i*1.55f*sc,y+2.28f*ht,e.z+1.90f*sc,0.72f*sc,1.05f*ht,0.08f,i<0?col(0.72f,0.10f,0.95f):col(0.05f,0.80f,0.95f),3f,rot);
        }
    }
    private static void buildingProps(Builder b,Entity e,float y,float sc,float ht,float rot,float[] accent){
        String it=e.item==null?"":e.item;
        if(has(e,"hotel_ville","chateau")){
            prism(b,e.x,y+3.4f*ht,e.z,0.85f*sc,3.6f*ht,8,OBSIDIAN,0,0.55f);
            cone(b,e.x,y+6.8f*ht,e.z,0.95f*sc,1.8f*ht,8,GOLD,5f);
            sphere(b,e.x,y+8.15f*ht,e.z,0.42f*sc,0.62f*sc,0.42f*sc,cola(0.2f,0.9f,1f,0.95f),5f,10);
            for(int i=-1;i<=1;i+=2){prism(b,e.x+i*2.55f*sc,y,e.z-0.4f,0.72f*sc,4.4f*ht,8,OBSIDIAN,0,0.75f);cone(b,e.x+i*2.55f*sc,y+4.4f*ht,e.z-0.4f,0.92f*sc,1.25f*ht,8,col(0.85f,0.10f,0.30f),0);}
        }else if(has(e,"murs")){
            box(b,e.x,y+1.15f*ht,e.z,6.8f*sc,2.3f*ht,0.85f*sc,OBSIDIAN,0,rot);
            for(int i=-3;i<=3;i++)box(b,e.x+i*0.92f*sc,y+2.55f*ht,e.z,0.62f*sc,0.55f*ht,1.0f*sc,GOLD,5f,rot);
            for(int i=-1;i<=1;i+=2){prism(b,e.x+i*3.35f*sc,y,e.z,0.72f*sc,3.8f*ht,8,OBSIDIAN,0,0.8f);cone(b,e.x+i*3.35f*sc,y+3.8f*ht,e.z,0.9f*sc,1.1f*ht,8,col(0.55f,0.10f,0.95f),0);}
        }else if(has(e,"portes")){
            for(int i=-1;i<=1;i+=2){prism(b,e.x+i*2.25f*sc,y,e.z,0.85f*sc,4.8f*ht,8,OBSIDIAN,0,0.78f);cone(b,e.x+i*2.25f*sc,y+4.8f*ht,e.z,1.05f*sc,1.35f*ht,8,GOLD,5f);}
            box(b,e.x,y+4.15f*ht,e.z,5.4f*sc,0.75f*ht,1.05f*sc,col(0.35f,0.08f,0.65f),0,rot);
            box(b,e.x,y+1.65f*ht,e.z+0.25f,2.7f*sc,3.3f*ht,0.22f,cola(0.1f,0.85f,1f,0.55f),5f,rot);
            for(int i=0;i<5;i++)sphere(b,e.x-1.2f*sc+i*0.6f*sc,y+3.55f*ht-Math.abs(i-2)*0.18f,e.z+0.72f,0.16f,0.16f,0.16f,GOLD,5f,7);
        }else if(has(e,"tours_defense","tour")){
            prism(b,e.x,y,e.z,1.55f*sc,5.6f*ht,10,OBSIDIAN,0,0.72f);
            box(b,e.x,y+5.75f*ht,e.z+0.75f*sc,0.55f*sc,0.55f*ht,2.6f*sc,GOLD,5f,rot);
            cone(b,e.x,y+5.45f*ht,e.z+2.0f*sc,0.42f*sc,1.15f*ht,7,cola(accent[0],accent[1],accent[2],0.95f),5f);
            sphere(b,e.x,y+6.55f*ht,e.z,0.62f*sc,0.78f*sc,0.62f*sc,cola(0.95f,0.15f,0.35f,0.95f),5f,10);
        }else if(has(e,"caserne")){
            disc(b,e.x,y+0.55f,e.z+2.65f*sc,2.45f*sc,1.55f*sc,col(0.25f,0.08f,0.48f),0,20);
            for(int i=-1;i<=1;i++){box(b,e.x+i*1.25f*sc,y+1.15f*ht,e.z+2.65f*sc,0.18f,1.7f*ht,0.18f,GOLD,5f,rot);cone(b,e.x+i*1.25f*sc,y+1.95f*ht,e.z+2.65f*sc,0.30f*sc,0.75f*ht,6,col(0.9f,0.15f,0.3f),5f);}
            for(int i=-1;i<=1;i+=2)box(b,e.x+i*2.45f*sc,y+2.7f*ht,e.z+1.9f*sc,0.85f*sc,1.7f*ht,0.10f,col(0.85f,0.12f,0.30f),3f,rot);
        }else if(has(e,"autel_heros","temple","sanctuaire")){
            for(int i=0;i<6;i++){double a=i*Math.PI/3;prism(b,e.x+(float)Math.cos(a)*2.35f*sc,y,e.z+(float)Math.sin(a)*1.9f*sc,0.28f*sc,3.4f*ht,7,GOLD,5f,0.8f);}
            cone(b,e.x,y+2.7f*ht,e.z,0.85f*sc,2.6f*ht,7,cola(0.65f,0.25f,1f,0.92f),5f);
            disc(b,e.x,y+4.35f*ht,e.z,1.65f*sc,1.65f*sc,cola(0.2f,0.9f,1f,0.38f),5f,24);
            particles(b,e.x,y+3.8f*ht,e.z,accent,16,2.2f*sc,e.seed);
        }else if(has(e,"entrepot_or")){
            sphere(b,e.x,y+2.85f*ht,e.z,2.05f*sc,1.25f*ht,1.75f*sc,GOLD,5f,12);
            for(int i=0;i<7;i++){double a=i*0.9;sphere(b,e.x+(float)Math.cos(a)*2.15f*sc,y+0.75f,e.z+1.85f*sc+(float)Math.sin(a)*0.35f,0.34f*sc,0.20f,0.34f*sc,GOLD,5f,8);}
            box(b,e.x,y+1.25f*ht,e.z+1.92f*sc,1.25f*sc,1.55f*ht,0.14f,INK,0,rot);
        }else if(has(e,"entrepot_nourriture","ferme","serre","jardin")){
            prism(b,e.x+2.35f*sc,y,e.z-0.5f,0.85f*sc,4.6f*ht,10,col(0.08f,0.55f,0.85f),0,0.85f);
            cone(b,e.x+2.35f*sc,y+4.6f*ht,e.z-0.5f,1.0f*sc,1.0f*ht,10,GOLD,5f);
            for(int r=0;r<3;r++)for(int i=0;i<5;i++)cone(b,e.x-2.0f*sc+i*0.85f*sc,y+0.45f,e.z+2.25f*sc+r*0.48f,0.22f*sc,0.85f*ht,6,i%2==0?col(0.1f,0.9f,0.75f):col(1f,0.35f,0.75f),3f);
            sphere(b,e.x-0.7f*sc,y+2.75f*ht,e.z,1.65f*sc,1.05f*ht,1.35f*sc,cola(0.25f,0.95f,0.85f,0.32f),5f,12);
        }else if(has(e,"laboratoire","atelier","forge","volcan")){
            prism(b,e.x+2.25f*sc,y,e.z-0.8f,0.62f*sc,5.2f*ht,9,OBSIDIAN,0,0.72f);
            particles(b,e.x+2.25f*sc,y+5.45f*ht,e.z-0.8f,col(0.2f,0.9f,1f),14,0.8f*sc,e.seed+7);
            sphere(b,e.x-1.25f*sc,y+2.55f*ht,e.z+1.55f*sc,0.95f*sc,0.95f*ht,0.55f*sc,cola(1f,0.28f,0.08f,0.92f),5f,12);
            for(int i=0;i<8;i++){double a=i*Math.PI/4;box(b,e.x+1.25f*sc+(float)Math.cos(a)*0.95f*sc,y+2.65f*ht+(float)Math.sin(a)*0.95f*ht,e.z+1.92f*sc,0.28f,0.28f,0.12f,GOLD,5f,(float)a);}
        }else if(has(e,"musee","bibliotheque","observatoire","ecole")){
            sphere(b,e.x,y+3.15f*ht,e.z,2.15f*sc,1.25f*ht,1.8f*sc,col(0.18f,0.10f,0.52f),0,14);
            box(b,e.x+1.45f*sc,y+4.35f*ht,e.z+0.55f,0.42f*sc,0.42f*ht,2.7f*sc,GOLD,5f,0.55f);
            for(int i=-2;i<=2;i++)box(b,e.x+i*0.72f*sc,y+1.55f*ht,e.z+1.92f*sc,0.48f*sc,1.55f*ht,0.10f,ELEMENT[Math.abs(i+e.element)%10],5f,rot);
        }else if(has(e,"portail_guilde","portail","portail_decor")){
            for(int i=-1;i<=1;i+=2){prism(b,e.x+i*2.15f*sc,y,e.z,0.62f*sc,5.2f*ht,8,OBSIDIAN,0,0.75f);cone(b,e.x+i*2.15f*sc,y+5.2f*ht,e.z,0.82f*sc,1.15f*ht,8,GOLD,5f);}
            disc(b,e.x,y+2.65f*ht,e.z,1.72f*sc,0.18f,cola(0.55f,0.2f,1f,0.58f),5f,28);
            disc(b,e.x,y+2.65f*ht,e.z+0.16f,1.15f*sc,0.14f,cola(0.1f,0.9f,1f,0.52f),5f,24);
            particles(b,e.x,y+2.65f*ht,e.z,accent,20,2.0f*sc,e.seed);
        }else if(has(e,"boutique","marche")){
            for(int i=-1;i<=1;i++){box(b,e.x+i*1.45f*sc,y+2.85f*ht,e.z+2.25f*sc,1.35f*sc,0.22f,1.35f*sc,i==0?GOLD:i<0?col(0.9f,0.15f,0.35f):col(0.1f,0.8f,0.95f),3f,rot);box(b,e.x+i*1.45f*sc,y+0.85f,e.z+2.35f*sc,1.05f*sc,1.05f,0.9f*sc,OBSIDIAN,0,rot);}
            sphere(b,e.x,y+3.65f*ht,e.z,0.55f*sc,0.55f*ht,0.55f*sc,cola(1f,0.75f,0.15f,0.95f),5f,10);
        }else if(has(e,"nurserie","nid")){
            sphere(b,e.x,y+2.35f*ht,e.z,1.85f*sc,1.55f*ht,1.55f*sc,cola(0.75f,0.35f,1f,0.34f),5f,14);
            for(int i=-1;i<=1;i++)sphere(b,e.x+i*1.05f*sc,y+0.95f,e.z+1.75f*sc,0.52f*sc,0.72f*ht,0.52f*sc,mix(accent,col(1,1,1),0.28f),3f,10);
        }else if(it.startsWith("village_")){
            String v=it.substring(8);
            if("maison".equals(v)){for(int i=-1;i<=1;i+=2)box(b,e.x+i*1.35f*sc,y+1.65f*ht,e.z+1.92f*sc,0.75f*sc,0.9f*ht,0.1f,cola(0.2f,0.9f,1f,0.9f),5f,rot);}
            else if("route".equals(v)){disc(b,e.x,y+0.52f,e.z+2.2f*sc,3.2f*sc,0.85f*sc,col(0.16f,0.12f,0.38f),0,18);for(int i=-2;i<=2;i++)box(b,e.x+i*1.05f*sc,y+0.62f,e.z+2.2f*sc,0.55f*sc,0.08f,0.18f,GOLD,5f,rot);}
            else if("puits".equals(v)||"deco".equals(v)){prism(b,e.x,y+0.4f,e.z+2.25f*sc,1.15f*sc,0.75f*ht,14,OBSIDIAN,0,1f);disc(b,e.x,y+1.22f*ht,e.z+2.25f*sc,0.92f*sc,0.92f*sc,cola(0.1f,0.8f,1f,0.82f),6f,18);particles(b,e.x,y+1.7f*ht,e.z+2.25f*sc,col(0.3f,0.9f,1f),12,0.9f*sc,e.seed);}
            else if("ecole".equals(v)){box(b,e.x,y+3.15f*ht,e.z+1.92f*sc,2.2f*sc,0.95f*ht,0.1f,col(0.1f,0.8f,0.95f),5f,rot);}
        }
    }
    private static void tower(Builder b,Entity e,int theme,boolean selected){
        float y=terrainHeight(e.x,e.z,theme); int t=tier(Math.max(1,e.level));
        float sc=tierScale(Math.max(1,e.level)),ht=tierHeight(Math.max(1,e.level));
        shadow(b,e.x,e.z,2.0f*sc,theme);
        float[] accent=ELEMENT[e.element];
        prism(b,e.x,y,z(e),1.65f*sc,4.6f*ht,10,mix(WALL[t],accent,0.16f),0,0.78f);
        prism(b,e.x,y+4.55f*ht,e.z,1.95f*sc,0.55f*ht,10,ROOF[t],0,1f);
        prism(b,e.x,y+4.42f*ht,e.z,2.02f*sc,0.16f*ht,10,INK,0,1f);
        box(b,e.x,y+3.15f*ht,e.z+1.62f*sc,0.72f*sc,1.55f*ht,0.09f,accent,3f,0);
        sphere(b,e.x,y+3.95f*ht,e.z+1.66f*sc,0.17f,0.17f,0.17f,GOLD,5f,5);
        cone(b,e.x,y+5.05f*ht,e.z,1.75f*sc,1.7f*ht,10,ROOF[t],0);
        sphere(b,e.x,y+7.0f*ht,e.z,0.48f*sc,0.68f*sc,0.48f*sc,cola(accent[0],accent[1],accent[2],0.92f),5f,8);
        box(b,e.x+0.55f*sc,y+7.55f*ht,e.z,1.15f*sc,0.55f*ht,0.08f,CANDY[e.element%6],3f,0);
        for(int i=0;i<4;i++){double a=i*Math.PI/2;
            box(b,e.x+(float)Math.cos(a)*1.48f*sc,y+3.1f*ht,e.z+(float)Math.sin(a)*1.48f*sc,
                    0.42f,0.75f*ht,0.42f,cola(1f,0.87f,0.4f,0.92f),5f,(float)a);}
        if(t>=3)particles(b,e.x,y+5.8f*ht,e.z,accent,8+t*2,1.8f*sc,e.seed);
        if(selected)disc(b,e.x,y+0.10f,e.z,2.7f*sc,2.7f*sc,cola(1f,0.85f,0.2f,0.34f),5f,24);
    }
    private static float z(Entity e){return e.z;}
    private static void habitat(Builder b,Entity e,int theme,boolean selected){
        float y=terrainHeight(e.x,e.z,theme); int t=tier(Math.max(1,e.level));
        float sc=tierScale(Math.max(1,e.level)); float[] accent=ELEMENT[e.element];
        shadow(b,e.x,e.z,3.3f*sc,theme);
        disc(b,e.x,y+0.12f,e.z,3.55f*sc,3.0f*sc,mix(accent,col(0.25f,0.55f,0.30f),0.45f),0,22);
        disc(b,e.x,y+0.20f,e.z,2.55f*sc,2.1f*sc,mix(accent,col(1,1,1),0.25f),6f,22);
        // Dôme translucide + nids/œufs + piliers selon palier.
        sphere(b,e.x,y+0.25f,e.z,3.15f*sc,2.25f*sc,2.65f*sc,cola(accent[0],accent[1],accent[2],0.20f),5f,11);
        for(int i=0;i<3+t;i++){
            double a=i*2.2+e.seed%7;
            float nx=e.x+(float)Math.cos(a)*1.55f*sc,nz=e.z+(float)Math.sin(a)*1.25f*sc;
            disc(b,nx,y+0.34f,nz,0.72f*sc,0.58f*sc,col(0.48f,0.32f,0.17f),0,12);
            sphere(b,nx,y+0.78f*sc,nz,0.42f*sc,0.58f*sc,0.42f*sc,mix(accent,col(1,1,1),0.35f),3f,7);
        }
        for(int i=0;i<4;i++){double a=i*Math.PI/2+0.4;
            prism(b,e.x+(float)Math.cos(a)*3.15f*sc,y,e.z+(float)Math.sin(a)*2.65f*sc,
                    0.20f*sc,(1.7f+t*0.35f)*sc,7,mix(WALL[t],accent,0.25f),0,0.8f);}
        particles(b,e.x,y+1.5f,e.z,accent,6+t*3,2.7f*sc,e.seed);
        // Habitat habité et fleuri : clôture, panneau, gamelle, ballon, lanterne.
        for (int i = 0; i < 8; i++) {
            if (i == 2) continue; // entrée
            double a = i * Math.PI / 4 + 0.39;
            float fx = e.x + (float)Math.cos(a)*3.55f*sc, fz = e.z + (float)Math.sin(a)*3.0f*sc;
            box(b,fx,terrainHeight(fx,fz,theme)+0.42f,fz,0.16f,0.85f,0.16f,WOOD,0,(float)a);
            if (i % 2 == 0) cone(b,fx,terrainHeight(fx,fz,theme)+0.85f,fz,0.16f,0.32f,5,
                    CANDY[(e.element+i)%6],5f);
        }
        box(b,e.x+2.9f*sc,y+0.85f,e.z+2.35f*sc,0.14f,1.7f,0.14f,WOOD,0,0);
        box(b,e.x+2.9f*sc,y+1.62f,e.z+2.35f*sc,0.95f*sc,0.55f,0.10f,accent,3f,0.3f);
        disc(b,e.x-2.2f*sc,y+0.30f,e.z+2.2f*sc,0.52f*sc,0.42f*sc,CORAL,0,9);
        cone(b,e.x-2.2f*sc,y+0.30f,e.z+2.2f*sc,0.36f*sc,0.45f*sc,6,GOLD,0);
        sphere(b,e.x+1.9f*sc,y+0.48f,e.z+2.5f*sc,0.42f*sc,0.42f*sc,0.42f*sc,
                CANDY[e.element%6],1f,6);
        flowerBed(b,e.x-3.1f*sc,e.z+0.6f*sc,theme,e.seed+5,0.85f*sc);
        if(b.quality>1)for(int i=0;i<4;i++){double a=i*1.57+e.seed%5;
            float px=e.x+(float)Math.cos(a)*3.15f*sc,pz=e.z+(float)Math.sin(a)*2.65f*sc;
            cone(b,px,y+0.18f,pz,0.30f*sc,0.85f*sc,5,EMERALD,3f);
            sphere(b,px,y+1.02f*sc,pz,0.16f*sc,0.16f*sc,0.16f*sc,i%2==0?GOLD:accent,5f,6);}
        // Habitat élémentaire reconnaissable : lave, bassin, arbre-cristal, glace, foudre...
        if(e.element==0){for(int i=0;i<5;i++)cone(b,e.x-2.2f*sc+i*1.1f*sc,y+0.35f,e.z+2.15f*sc,0.42f*sc,1.35f*sc,6,cola(1f,0.32f,0.06f,0.92f),5f);}
        else if(e.element==1){disc(b,e.x,y+0.34f,e.z+2.0f*sc,2.5f*sc,1.15f*sc,cola(0.08f,0.65f,1f,0.78f),6f,20);particles(b,e.x,y+1.2f,e.z+2.0f*sc,col(0.3f,0.9f,1f),12,1.8f*sc,e.seed);}
        else if(e.element==2){tree(b,e.x-2.45f*sc,e.z-1.4f*sc,1.05f*sc,theme,e.seed+31);tree(b,e.x+2.45f*sc,e.z-1.2f*sc,0.85f*sc,theme,e.seed+47);}
        else if(e.element==5){for(int i=0;i<6;i++)cone(b,e.x-2.5f*sc+i*1.0f*sc,y+0.25f,e.z+2.1f*sc,0.38f*sc,(1.2f+(i%3)*0.45f)*sc,6,cola(0.65f,0.95f,1f,0.9f),5f);}
        else {for(int i=0;i<4;i++){double a=i*1.57+0.4;cone(b,e.x+(float)Math.cos(a)*2.85f*sc,y+0.2f,e.z+(float)Math.sin(a)*2.35f*sc,0.42f*sc,1.65f*sc,6,cola(accent[0],accent[1],accent[2],0.9f),5f);}}
        if(selected)disc(b,e.x,y+0.09f,e.z,4.0f*sc,3.4f*sc,cola(1f,0.85f,0.2f,0.32f),5f,24);
    }
    private static void decor(Builder b,Entity e,int theme,boolean selected){
        float y=terrainHeight(e.x,e.z,theme); String it=e.item==null?"":e.item;
        shadow(b,e.x,e.z,1.5f,theme);
        if(it.contains("arbre")||it.contains("tree"))tree(b,e.x,e.z,1.15f,theme,e.seed);
        else if(it.contains("rocher")||it.contains("cristal")||it.contains("ruine")){
            rock(b,e.x,e.z,1.2f,theme,e.seed);
            cone(b,e.x,y+0.2f,e.z,0.55f,2.7f,7,cola(ELEMENT[e.element][0],ELEMENT[e.element][1],ELEMENT[e.element][2],0.88f),5f);
            particles(b,e.x,y+1.8f,e.z,ELEMENT[e.element],7,1.2f,e.seed);
        } else if(it.contains("fontaine")){
            prism(b,e.x,y,e.z,1.8f,0.65f,14,mix(OBSIDIAN,CREAM,0.45f),0,1f);
            disc(b,e.x,y+0.70f,e.z,1.55f,1.55f,cola(0.25f,0.85f,1f,0.80f),6f,16);
            prism(b,e.x,y+0.6f,e.z,0.28f,1.8f,8,CREAM,0,0.75f);
            disc(b,e.x,y+1.85f,e.z,0.85f,0.85f,cola(0.35f,0.90f,1f,0.75f),6f,12);
            sphere(b,e.x,y+2.65f,e.z,0.30f,0.42f,0.30f,cola(0.45f,0.90f,1f,0.95f),5f,7);
            particles(b,e.x,y+2.2f,e.z,col(0.45f,0.8f,1f),14,1.15f,e.seed);
        } else if(it.contains("portail")){
            for(int i=-1;i<=1;i+=2){box(b,e.x+i*1.35f,y+1.7f,e.z,0.55f,3.4f,0.65f,OBSIDIAN,0,0);cone(b,e.x+i*1.35f,y+3.4f,e.z,0.48f,0.85f,6,GOLD,5f);}
            box(b,e.x,y+3.55f,e.z,3.4f,0.55f,0.7f,CANDY[e.element%6],0,0);
            disc(b,e.x,y+1.75f,e.z,1.05f,0.12f,cola(ELEMENT[e.element][0],ELEMENT[e.element][1],ELEMENT[e.element][2],0.42f),5f,20);
            particles(b,e.x,y+1.7f,e.z,ELEMENT[e.element],16,1.25f,e.seed);
        } else if(it.contains("tour")||it.contains("phare")||it.contains("chateau")){
            Entity t=new Entity(e.uid,"tower",e.item,e.label,e.x,e.z,Math.max(1,e.level),e.element,e.rot);
            tower(b,t,theme,false);
        } else if(it.contains("nid")){
            disc(b,e.x,y+0.25f,e.z,1.65f,1.35f,col(0.48f,0.32f,0.17f),0,16);
            sphere(b,e.x,y+0.95f,e.z,0.72f,0.95f,0.72f,mix(ELEMENT[e.element],col(1,1,1),0.3f),3f,11);
        } else {
            box(b,e.x,y+0.8f,e.z,1.8f,1.6f,1.8f,mix(WALL[tier(e.level)],ELEMENT[e.element],0.25f),0,e.rot*1.57f);
            pyramid(b,e.x,y+1.6f,e.z,2.2f,1.1f,2.2f,ROOF[tier(e.level)],0,e.rot*1.57f);
        }
        if(selected)disc(b,e.x,y+0.10f,e.z,2.4f,2.4f,cola(1f,0.85f,0.2f,0.34f),5f,22);
    }

    private static void pet(Builder b,Pet pet,int theme){
        float ground=terrainHeight(pet.x,pet.z,theme);
        float s=pet.scale*(pet.shiny?1.08f:1f);
        float y=ground+0.72f*s+(pet.flying?1.55f*s:0f);
        float[] body=ELEMENT[pet.element];
        float[] belly=mix(body,col(1,1,1),0.55f);
        float[] dark=mix(body,col(0,0,0),0.28f);
        if(pet.shiny)body=mix(body,col(1f,0.88f,0.35f),0.38f);
        // 17.0 silhouettes monsties originales : wyverne volante, quadrupède
        // à crocs, carapacéon pinces/dard, autres plans très différents.
        boolean carapace = pet.plan==3||pet.plan==4||pet.plan==8||pet.plan==13;
        boolean fanged = pet.plan==2||pet.plan==11||pet.plan==14||pet.plan==15;
        boolean serpent = pet.plan==5||pet.plan==6||pet.plan==9||pet.plan==12;
        if(carapace) y=ground+0.58f*s;
        shadow(b,pet.x,pet.z,1.15f*s,theme);
        // Corps/tête volumiques, museau, cornes, pattes, queue, ailes.
        sphere(b,pet.x,y,pet.z,1.05f*s,0.72f*s,0.62f*s,body,1f,9);
        sphere(b,pet.x+0.08f*s,y-0.28f*s,pet.z,0.78f*s,0.48f*s,0.50f*s,belly,1f,7);
        sphere(b,pet.x+1.02f*s,y+0.42f*s,pet.z,0.58f*s,0.52f*s,0.52f*s,body,1f,8);
        cone(b,pet.x+1.48f*s,y+0.28f*s,pet.z,0.30f*s,0.62f*s,7,belly,1f);
        // rotation du museau approximée par cône vertical + nez
        sphere(b,pet.x+1.72f*s,y+0.34f*s,pet.z,0.16f*s,0.14f*s,0.16f*s,dark,1f,7);
        for(int side=-1;side<=1;side+=2){
            cone(b,pet.x+0.82f*s,y+0.82f*s,pet.z+side*0.34f*s,0.16f*s,0.72f*s,6,
                    pet.stage>=3?col(1f,0.84f,0.30f):belly,1f);
            sphere(b,pet.x+1.42f*s,y+0.58f*s,pet.z+side*0.34f*s,0.10f*s,0.12f*s,0.10f*s,col(0.05f,0.05f,0.08f),1f,7);
            // Aile triangulée volumique (part=2 : battement shader)
            float[] root=p(pet.x-0.15f*s,y+0.48f*s,pet.z+side*0.42f*s);
            float[] tip=p(pet.x-1.25f*s,y+1.35f*s,pet.z+side*1.75f*s);
            float[] back=p(pet.x-1.55f*s,y+0.25f*s,pet.z+side*0.72f*s);
            float[] mid=p(pet.x-0.75f*s,y+0.72f*s,pet.z+side*1.25f*s);
            float[] wing=cola(body[0],body[1],body[2],0.82f);
            if(pet.flying && !carapace){
                // Membrane segmentée + doigts d'aile (wyverne), pas un triangle plat.
                b.tri(root,tip,mid,wing,2f); b.tri(root,mid,back,mix(wing,col(1,1,1),0.18f),2f);
                b.tri(root,mid,tip,mix(wing,col(0,0,0),0.12f),2f);
                sphere(b,tip[0],tip[1],tip[2],0.13f*s,0.13f*s,0.13f*s,dark,2f,6);
                cone(b,mid[0],mid[1],mid[2],0.10f*s,0.42f*s,5,belly,2f);
            } else if(carapace){
                // Pince massive articulée devant, carapace latérale.
                sphere(b,pet.x+1.25f*s,y+0.05f*s,pet.z+side*1.05f*s,0.52f*s,0.42f*s,0.42f*s,dark,8f,9);
                cone(b,pet.x+1.72f*s,y+0.28f*s,pet.z+side*1.12f*s,0.28f*s,0.72f*s,6,belly,8f);
                cone(b,pet.x+1.62f*s,y-0.22f*s,pet.z+side*0.92f*s,0.22f*s,0.55f*s,6,body,9f);
            } else if(fanged){
                // Épaule musclée + crinière latérale du quadrupède à crocs.
                sphere(b,pet.x+0.55f*s,y+0.28f*s,pet.z+side*0.62f*s,0.48f*s,0.55f*s,0.30f*s,dark,1f,8);
                cone(b,pet.x+0.78f*s,y+0.55f*s,pet.z+side*0.72f*s,0.24f*s,0.72f*s,6,mix(body,col(1,1,1),0.25f),3f);
            }
            // Pattes/griffes
            for(int leg=0;leg<2;leg++){
                float lx=pet.x+(leg==0?0.55f:-0.55f)*s;
                prism(b,lx,ground+0.08f,pet.z+side*0.42f*s,0.17f*s,0.72f*s,6,dark,leg==0?8f:9f,0.8f); // 16.0 marche
                cone(b,lx+0.18f*s,ground+0.05f,pet.z+side*0.42f*s,0.15f*s,0.28f*s,5,belly,leg==0?8f:9f);
            }
        }
        // Queue segmentée (part=3 : ondulation)
        for(int i=0;i<4;i++){
            float tx=pet.x-(1.0f+i*0.48f)*s, ty=y+(0.12f+i*0.20f)*s;
            sphere(b,tx,ty,pet.z,(0.34f-i*0.045f)*s,(0.28f-i*0.035f)*s,(0.28f-i*0.035f)*s,
                    i%2==0?body:dark,3f,6);
        }
        cone(b,pet.x-2.85f*s,y+0.95f*s,pet.z,0.34f*s,0.75f*s,7,belly,3f);
        // Crête/écailles/accessoire selon graine et stade.
        for(int i=0;i<Math.min(6,3+pet.stage);i++)
            cone(b,pet.x+(0.55f-i*0.42f)*s,y+0.68f*s,pet.z,0.18f*s,(0.42f+pet.stage*0.08f)*s,5,
                    pet.stage>=4?col(1f,0.84f,0.3f):dark,1f);
        if(pet.stage>=2)disc(b,pet.x,y-0.62f*s,pet.z,1.35f*s,1.05f*s,cola(body[0],body[1],body[2],0.30f),5f,16);
        // 15.1 visage/collier/écailles lisibles même en petit.
        for(int side=-1;side<=1;side+=2){
            cone(b,pet.x+1.48f*s,y+0.62f*s,pet.z+side*0.38f*s,0.05f*s,0.10f*s,5,col(1,1,1),5f);
            if(b.quality>1)cone(b,pet.x+1.28f*s,y+0.24f*s,pet.z+side*0.52f*s,0.15f*s,0.22f*s,5,cola(1f,0.50f,0.60f,0.72f),1f);
            if(b.quality>0)cone(b,pet.x+0.72f*s,y+0.72f*s,pet.z+side*0.48f*s,0.10f*s,0.42f*s,6,belly,1f);
        }
        disc(b,pet.x+0.72f*s,y+0.02f*s,pet.z,0.18f*s,0.52f*s,col(0.98f,0.76f,0.28f),1f,12);
        if(b.quality>0)sphere(b,pet.x+0.78f*s,y-0.42f*s,pet.z,0.16f*s,0.20f*s,0.16f*s,cola(body[0],body[1],body[2],0.95f),5f,8);
        for(int i=0;i<(b.quality==0?0:b.quality==1?2:3);i++)sphere(b,pet.x+(0.35f-i*0.28f)*s,y+(0.62f-Math.abs(i-1.5f)*0.08f)*s,pet.z,0.16f*s,0.10f*s,0.30f*s,mix(body,col(1,1,1),0.22f),1f,6);
        if(carapace){
            for(int i=0;i<3;i++) sphere(b,pet.x+(0.55f-i*0.55f)*s,y+(0.58f-i*0.05f)*s,pet.z,
                    (0.72f-i*0.08f)*s,0.30f*s,0.78f*s,i%2==0?dark:body,1f,8);
            for(int side=-1;side<=1;side+=2) for(int leg=0;leg<3;leg++)
                prism(b,pet.x+(0.65f-leg*0.62f)*s,ground+0.05f,pet.z+side*(0.78f+leg*0.10f)*s,
                        0.13f*s,0.62f*s,5,dark,leg%2==0?8f:9f,0.65f);
            cone(b,pet.x-2.95f*s,y+1.55f*s,pet.z,0.30f*s,0.85f*s,7,
                    cola(0.85f,0.25f,0.95f,0.92f),5f); // dard lumineux
        }
        if(fanged){
            box(b,pet.x+1.55f*s,y+0.10f*s,pet.z,0.72f*s,0.30f*s,0.62f*s,dark,1f,0f);
            for(int side=-1;side<=1;side+=2){
                cone(b,pet.x+1.82f*s,y-0.18f*s,pet.z+side*0.30f*s,0.13f*s,0.62f*s,6,col(1,0.96f,0.86f),1f);
                cone(b,pet.x+1.45f*s,y-0.12f*s,pet.z+side*0.42f*s,0.10f*s,0.45f*s,6,col(1,0.96f,0.86f),1f);
            }
            for(int i=0;i<5;i++) cone(b,pet.x+(0.95f-i*0.28f)*s,y+0.82f*s,pet.z,
                    0.20f*s,0.58f*s,5,mix(dark,col(1,1,1),0.18f),3f);
        }
        if(serpent){
            for(int i=0;i<4;i++) for(int side=-1;side<=1;side+=2){
                float[] a=p(pet.x+(0.45f-i*0.55f)*s,y+0.35f*s,pet.z+side*0.45f*s);
                float[] bb=p(pet.x+(0.05f-i*0.55f)*s,y+0.95f*s,pet.z+side*1.05f*s);
                float[] c=p(pet.x-(0.35f-i*0.55f)*s,y+0.30f*s,pet.z+side*0.50f*s);
                b.tri(a,bb,c,cola(body[0],body[1],body[2],0.78f),3f);
            }
        }
        // Évolution 0..9 : armure, ailes, cornes, anneaux et cristal ADN stable.
        float[] dna=ELEMENT[Math.abs(pet.seed)%10];
        sphere(b,pet.x+0.72f*s,y+0.02f*s,pet.z,0.20f*s,0.30f*s,0.20f*s,cola(dna[0],dna[1],dna[2],0.96f),5f,7);
        if(pet.stage>=2)for(int side=-1;side<=1;side+=2)box(b,pet.x+0.15f*s,y+0.52f*s,pet.z+side*0.62f*s,0.95f*s,0.34f*s,0.16f*s,GOLD,5f,0);
        if(pet.stage>=4)for(int side=-1;side<=1;side+=2){
            float[] a=p(pet.x-0.25f*s,y+0.72f*s,pet.z+side*0.48f*s);
            float[] bb=p(pet.x-1.75f*s,y+(1.55f+pet.stage*0.08f)*s,pet.z+side*(1.85f+pet.stage*0.10f)*s);
            float[] cc=p(pet.x-1.95f*s,y+0.28f*s,pet.z+side*0.82f*s);
            b.tri(a,bb,cc,mix(body,INK,0.35f),1f);
        }
        if(pet.stage>=6)for(int i=0;i<3;i++)disc(b,pet.x,y+(0.15f+i*0.42f)*s,pet.z,(1.45f+i*0.22f)*s,(1.15f+i*0.18f)*s,cola(dna[0],dna[1],dna[2],0.30f),5f,16);
        if(pet.stage>=8)for(int side=-1;side<=1;side+=2)cone(b,pet.x+0.72f*s,y+0.95f*s,pet.z+side*0.42f*s,0.20f*s,1.05f*s,6,GOLD,5f);
        particles(b,pet.x,y+0.5f*s,pet.z,body,pet.shiny?10:4+pet.stage,1.35f*s,pet.seed);
    }


    /** 13.0 pet bulle original : animal chibi rond flottant qui souffle une
     *  bulle de chewing-gum (part=8), traînée d'étincelles (part=4),
     *  variantes shiny/doré/arc-en-ciel/géant. Aucun asset tiers. */
    private static void bubblePet(Builder b, Pet pet, int theme) {
        float s = pet.scale * (pet.variant == 4 ? 1.55f : 1f);
        float y = 1.55f * s; // flotte au-dessus du sol (mesh dynamique local)
        float[] body = ELEMENT[pet.element];
        if (pet.variant == 1 || pet.shiny) body = mix(body, col(1f, 0.88f, 0.35f), 0.38f);
        if (pet.variant == 2) body = col(1f, 0.78f, 0.22f);
        if (pet.variant == 3) body = ELEMENT[Math.abs(pet.seed) % 10];
        float[] belly = mix(body, col(1, 1, 1), 0.62f);
        float[] dark = mix(body, col(0, 0, 0), 0.30f);
        float[] pink = col(1f, 0.55f, 0.72f);
        // Corps rond + ventre + grande tête chibi + museau + joues.
        sphere(b, 0, y, 0, 0.95f*s, 0.88f*s, 0.88f*s, body, 1f, 14);
        sphere(b, 0.42f*s, y-0.30f*s, 0, 0.62f*s, 0.58f*s, 0.62f*s, belly, 1f, 11);
        sphere(b, 0.78f*s, y+0.62f*s, 0, 0.72f*s, 0.68f*s, 0.68f*s, body, 1f, 14);
        sphere(b, 1.38f*s, y+0.42f*s, 0, 0.34f*s, 0.28f*s, 0.36f*s, belly, 1f, 9);
        sphere(b, 1.68f*s, y+0.50f*s, 0, 0.13f*s, 0.11f*s, 0.13f*s, pink, 1f, 7);
        for (int side = -1; side <= 1; side += 2) {
            // Grands yeux brillants + joues roses.
            sphere(b, 1.30f*s, y+0.78f*s, side*0.34f*s, 0.15f*s, 0.19f*s, 0.15f*s, col(0.06f,0.06f,0.10f), 1f, 8);
            sphere(b, 1.42f*s, y+0.88f*s, side*0.38f*s, 0.05f*s, 0.06f*s, 0.05f*s, col(1,1,1), 5f, 6);
            sphere(b, 1.22f*s, y+0.48f*s, side*0.58f*s, 0.16f*s, 0.11f*s, 0.16f*s, cola(1f,0.55f,0.65f,0.75f), 1f, 8);
            // Oreilles/cornes selon plan, petites ailes, bras/pattes ronds.
            if (pet.plan % 3 == 0) cone(b, 0.55f*s, y+1.22f*s, side*0.42f*s, 0.20f*s, 0.62f*s, 7, belly, 1f);
            else sphere(b, 0.55f*s, y+1.24f*s, side*0.44f*s, 0.24f*s, 0.30f*s, 0.16f*s, dark, 1f, 8);
            float[] root = p(-0.25f*s, y+0.45f*s, side*0.72f*s);
            float[] tip = p(-1.15f*s, y+1.15f*s, side*1.55f*s);
            float[] back = p(-1.35f*s, y+0.10f*s, side*0.70f*s);
            float[] mid = p(-0.70f*s, y+0.55f*s, side*1.15f*s);
            float[] wing = cola(body[0], body[1], body[2], 0.80f);
            b.tri(root, tip, mid, wing, 2f); b.tri(root, mid, back, mix(wing, col(1,1,1), 0.20f), 2f);
            sphere(b, 0.55f*s, y-0.55f*s, side*0.85f*s, 0.26f*s, 0.26f*s, 0.26f*s, body, 3f, 8);
            sphere(b, -0.35f*s, y-0.92f*s, side*0.45f*s, 0.32f*s, 0.24f*s, 0.30f*s, dark, 3f, 8);
        }
        // Queue bouclée + crête bonbon.
        for (int i = 0; i < 3; i++)
            sphere(b, -(0.95f+i*0.38f)*s, y+(0.05f+i*0.30f)*s, 0, 0.30f*s, 0.27f*s, 0.27f*s, i%2==0?body:pink, 3f, 8);
        for (int i = 0; i < 3; i++)
            sphere(b, (0.95f-i*0.38f)*s, y+1.30f*s, 0, 0.17f*s, 0.22f*s, 0.17f*s, i%2==0?pink:belly, 1f, 7);
        // LA bulle de chewing-gum soufflée devant le museau (part=8 : pulse shader).
        float bs = Math.max(0.35f, Math.min(2.2f, pet.bubbleSize)) * s;
        sphere(b, 1.72f*s + bs*0.82f, y+0.42f*s, 0, bs, bs*0.96f, bs, cola(1f, 0.45f, 0.68f, 0.42f), 8f, 14);
        sphere(b, 1.72f*s + bs*0.55f, y+0.42f*s+bs*0.45f, bs*0.35f, bs*0.28f, bs*0.18f, bs*0.28f, cola(1,1,1,0.55f), 8f, 8);
        // Aura + traînée d'étincelles bornées.
        disc(b, 0, 0.10f, 0, 1.45f*s, 1.15f*s, cola(body[0], body[1], body[2], 0.30f), 5f, 18);
        particles(b, -0.6f*s, y, 0, pet.variant == 3 ? pink : body, pet.variant >= 2 ? 14 : 7, 1.5f*s, pet.seed);
    }

    /** Districts du grand royaume (13.0) : quartiers débloqués au-delà des
     *  murs, routes, tours, bannières, parcelles thématiques. */
    private static void districts(Builder b, int unlocked, int theme, int quality) {
        int n = Math.max(0, Math.min(6, unlocked));
        for (int d = 0; d < n; d++) {
            double a = d * Math.PI * 2 / 6 + 0.52;
            float cx = (float) Math.cos(a) * 27f, cz = (float) Math.sin(a) * 24f;
            b.mark(cx, cz);
            float y = terrainHeight(cx, cz, theme);
            float[] accent = ELEMENT[(theme + d * 2) % 10];
            disc(b, cx, y + 0.10f, cz, 7.5f, 6.2f, mix(accent, col(0.55f,0.88f,0.45f), 0.55f), 0, 18);
            // Route du cœur vers le district.
            for (int i = 1; i <= 5; i++) {
                float t = i / 6f, rx = cx * t, rz = cz * t;
                disc(b, rx, terrainHeight(rx, rz, theme) + 0.08f, rz, 1.25f, 1.0f, i%2==0?CREAM:mix(CREAM,CANDY[d%6],0.30f), 0, 9);
            }
            // Parcelles : maisons/tours/habitats mini + bannières + lampes.
            int parcels = quality == 0 ? 2 : 3;
            for (int i = 0; i < parcels; i++) {
                double pa = i * 2.4 + d;
                float px = cx + (float) Math.cos(pa) * 4.2f, pz = cz + (float) Math.sin(pa) * 3.4f;
                Entity e = new Entity(95000 + d * 10 + i, i == 0 ? "tower" : i == 1 ? "habitat" : "building",
                        "district_" + d, "District", px, pz, 3 + d * 2 + i, (theme + d * 2) % 10, i % 4);
                if (i == 0) tower(b, e, theme, false);
                else if (i == 1) habitat(b, e, theme, false);
                else building(b, e, theme, false);
            }
            for (int i = 0; i < 4; i++) {
                double pa = i * Math.PI / 2 + 0.4;
                float px = cx + (float) Math.cos(pa) * 6.6f, pz = cz + (float) Math.sin(pa) * 5.4f;
                float py = terrainHeight(px, pz, theme);
                prism(b, px, py, pz, 0.14f, 3.0f, 6, WOOD, 0, 0.8f);
                box(b, px, py + 2.55f, pz, 0.10f, 0.95f, 0.72f, CANDY[(d+i)%6], 3f, (float) pa);
                cone(b, px, py + 3.02f, pz, 0.25f, 0.52f, 6, cola(1f,0.86f,0.4f,0.95f), 5f);
            }
            if (quality > 0) particles(b, cx, y + 2.2f, cz, accent, 8, 4.5f, 7000 + d * 131);
        }
    }

    // ---------- Royaume joyeux : dressing dense bon marché (boîtes/cônes) ----------
    private static boolean inQ(float x, float z, float qx, float qz) {
        return (x < 0) == (qx < 0) && (z < 0) == (qz < 0);
    }
    private static boolean nearEntity(List<Entity> entities, float x, float z, float r) {
        for (Entity e : entities) if (Math.hypot(e.x - x, e.z - z) < r) return true;
        return false;
    }
    private static void lanternPost(Builder b, float x, float z, int theme, int ci) {
        float y = terrainHeight(x, z, theme);
        disc(b, x, y + 0.06f, z, 0.42f, 0.42f, INK, 0, 8);
        prism(b, x, y, z, 0.13f, 2.9f, 6, WOOD, 0, 0.8f);
        box(b, x, y + 2.95f, z, 0.85f, 0.14f, 0.14f, WOOD, 0, ci * 0.7f);
        sphere(b, x + 0.34f, y + 2.55f, z, 0.30f, 0.36f, 0.30f,
                cola(1f, 0.82f, 0.38f, 0.96f), 5f, 6);
        cone(b, x + 0.34f, y + 2.88f, z, 0.42f, 0.34f, 6, CANDY[ci % 6], 0);
        cone(b, x - 0.34f, y + 2.42f, z, 0.21f, 0.42f, 6,
                cola(CANDY[(ci + 2) % 6][0], CANDY[(ci + 2) % 6][1], CANDY[(ci + 2) % 6][2], 0.95f), 5f);
    }
    private static void bannerPole(Builder b, float x, float z, int theme, int ci, float h) {
        float y = terrainHeight(x, z, theme);
        prism(b, x, y, z, 0.12f, h, 6, WOOD, 0, 0.8f);
        cone(b, x, y + h - 0.02f, z, 0.20f, 0.44f, 6, GOLD, 5f);
        box(b, x + 0.42f, y + h - 0.75f, z, 0.78f, 1.45f, 0.09f, CANDY[ci % 6], 3f, 0);
        box(b, x + 0.42f, y + h - 1.52f, z, 0.78f, 0.16f, 0.10f, GOLD, 5f, 0);
        box(b, x + 0.42f, y + h - 0.75f, z + 0.08f, 0.36f, 0.44f, 0.08f, CREAM, 3f, 0);
    }
    /** Guirlande de fanions triangulaires (part=3 balancement), ~1 tri/fanion. */
    private static void bunting(Builder b, float x0, float z0, float x1, float z1,
                                float y, int theme, int seed) {
        int n = b.quality == 0 ? 5 : 7;
        float dx = x1 - x0, dz = z1 - z0;
        float len = Math.max(0.01f, (float) Math.hypot(dx, dz));
        float ux = dx / len, uz = dz / len;
        for (int i = 0; i < n; i++) {
            float t = (i + 0.5f) / n;
            float sag = (float) Math.sin(t * Math.PI) * 0.55f;
            float cx = x0 + dx * t, cz = z0 + dz * t, cy = y - sag;
            float w = len / n * 0.42f;
            b.tri(p(cx - ux * w, cy, cz - uz * w), p(cx + ux * w, cy, cz + uz * w),
                    p(cx, cy - 0.62f, cz), CANDY[Math.abs(seed + i) % 6], 3f);
        }
    }
    private static void flowerBed(Builder b, float x, float z, int theme, int seed, float s) {
        float y = terrainHeight(x, z, theme);
        disc(b, x, y + 0.07f, z, 1.25f * s, 0.92f * s, mix(WOOD, CREAM, 0.25f), 0, 10);
        sphere(b, x - 0.55f * s, y + 0.34f * s, z, 0.62f * s, 0.40f * s, 0.52f * s, LEAF, 3f, 5);
        sphere(b, x + 0.55f * s, y + 0.34f * s, z + 0.18f * s, 0.58f * s, 0.38f * s, 0.50f * s,
                mix(LEAF, CREAM, 0.22f), 3f, 5);
        int n = b.quality == 0 ? 3 : b.quality == 1 ? 4 : 5;
        for (int i = 0; i < n; i++) {
            float fx = x + (hash(seed + i * 13) - 0.5f) * 1.9f * s;
            float fz = z + (hash(seed + i * 29) - 0.5f) * 1.3f * s;
            cone(b, fx, y + 0.10f, fz, 0.07f * s, 0.42f * s, 5, LEAF, 3f);
            cone(b, fx, y + 0.44f * s, fz, 0.18f * s, 0.34f * s, 5,
                    CANDY[Math.abs(seed + i) % 6], 5f);
        }
    }
    private static void hedge(Builder b, float x, float z, int theme, float rot, float s) {
        float y = terrainHeight(x, z, theme);
        box(b, x, y + 0.42f * s, z, 2.6f * s, 0.85f * s, 0.85f * s, LEAF, 3f, rot);
        sphere(b, x, y + 0.92f * s, z, 1.25f * s, 0.42f * s, 0.48f * s,
                mix(LEAF, CREAM, 0.20f), 3f, 5);
        for (int i = -1; i <= 1; i++)
            cone(b, x + i * 0.8f * s, y + 0.95f * s, z + 0.30f * s, 0.15f, 0.30f, 5,
                    CANDY[(i + 4) % 6], 5f);
    }
    private static void crate(Builder b, float x, float z, int theme, float s, float rot) {
        float y = terrainHeight(x, z, theme);
        box(b, x, y + 0.45f * s, z, 0.95f * s, 0.9f * s, 0.95f * s, WOOD, 0, rot);
        box(b, x, y + 0.92f * s, z, 1.02f * s, 0.14f * s, 1.02f * s, INK, 0, rot);
        box(b, x, y + 0.45f * s, z + 0.50f * s, 0.70f * s, 0.55f * s, 0.08f, GOLD, 5f, rot);
    }
    private static void barrel(Builder b, float x, float z, int theme, int ci) {
        float y = terrainHeight(x, z, theme);
        prism(b, x, y, z, 0.48f, 1.05f, 8, WOOD, 0, 0.88f);
        disc(b, x, y + 1.06f, z, 0.44f, 0.44f, CANDY[ci % 6], 0, 8);
        prism(b, x, y + 0.45f, z, 0.51f, 0.14f, 8, INK, 0, 1f);
    }
    /** Ressources lisibles : 0 or, 1 cristal, 2 bois, 3 nourriture, 4 élixir. */
    private static void resourceCluster(Builder b, float x, float z, int theme, int type, int seed) {
        float y = terrainHeight(x, z, theme);
        shadow(b, x, z, 1.35f, theme);
        disc(b, x, y + 0.06f, z, 1.55f, 1.25f, mix(CREAM, CANDY[type % 6], 0.30f), 0, 10);
        if (type == 0) {
            cone(b, x, y + 0.10f, z, 1.05f, 1.15f, 8, GOLD, 5f);
            for (int i = 0; i < 3; i++) {
                double a = i * 2.1 + seed;
                cone(b, x + (float) Math.cos(a) * 1.05f, y + 0.08f, z + (float) Math.sin(a) * 0.85f,
                        0.38f, 0.55f, 6, GOLD, 5f);
            }
            crate(b, x + 1.55f, z + 0.7f, theme, 0.9f, 0.4f);
        } else if (type == 1) {
            for (int i = 0; i < 4; i++)
                cone(b, x - 0.9f + i * 0.6f, y + 0.10f, z + (i % 2) * 0.55f - 0.25f,
                        0.34f, 1.35f + (i % 3) * 0.45f, 6,
                        cola(CANDY[(seed + i) % 6][0], CANDY[(seed + i) % 6][1],
                                CANDY[(seed + i) % 6][2], 0.92f), 5f);
            particles(b, x, y + 1.7f, z, CANDY[seed % 6], 6, 1.2f, seed);
        } else if (type == 2) {
            for (int i = 0; i < 3; i++)
                box(b, x, y + 0.32f + i * 0.55f, z - 0.4f + i * 0.38f, 2.3f, 0.5f, 0.52f, WOOD, 0, 0.15f * i);
            cone(b, x + 1.35f, y + 0.1f, z + 0.6f, 0.55f, 1.5f, 7, LEAF, 3f);
        } else if (type == 3) {
            crate(b, x - 0.8f, z, theme, 1.1f, 0.2f);
            crate(b, x + 0.75f, z + 0.45f, theme, 0.9f, -0.3f);
            for (int i = 0; i < 3; i++)
                sphere(b, x - 0.7f + i * 0.65f, y + 1.18f, z - 0.15f, 0.34f, 0.30f, 0.34f,
                        i % 2 == 0 ? col(1f, 0.55f, 0.15f) : col(0.95f, 0.25f, 0.30f), 0, 5);
            barrel(b, x + 1.5f, z - 0.6f, theme, seed);
        } else {
            prism(b, x, y + 0.1f, z, 0.85f, 1.5f, 8, OBSIDIAN, 0, 0.9f);
            disc(b, x, y + 1.62f, z, 0.72f, 0.72f, cola(0.75f, 0.35f, 1f, 0.85f), 6f, 10);
            sphere(b, x, y + 2.15f, z, 0.42f, 0.55f, 0.42f, cola(0.85f, 0.45f, 1f, 0.92f), 5f, 6);
            barrel(b, x - 1.35f, z + 0.55f, theme, 4);
            barrel(b, x + 1.35f, z + 0.55f, theme, 3);
            particles(b, x, y + 2.1f, z, col(0.85f, 0.5f, 1f), 7, 1.1f, seed);
        }
    }
    /** Défenses variées : 0 baliste, 1 canon, 2 mortier cristal, 3 tour givre, 4 catapulte. */
    private static void defense(Builder b, float x, float z, int theme, int type, float rot) {
        float y = terrainHeight(x, z, theme);
        float cs = (float) Math.cos(rot), sn = (float) Math.sin(rot);
        shadow(b, x, z, 1.5f, theme);
        disc(b, x, y + 0.07f, z, 1.65f, 1.65f, mix(OBSIDIAN, CREAM, 0.35f), 0, 12);
        disc(b, x, y + 0.11f, z, 1.35f, 1.35f, CANDY[type % 6], 0, 12);
        // Bouclier frontal contour encre, orienté vers l'extérieur.
        float sx = x + cs * 1.15f, sz = z + sn * 1.15f;
        box(b, sx, y + 0.85f, sz, 0.18f, 1.55f, 1.55f, INK, 0, -rot);
        box(b, sx + cs * 0.12f, y + 0.85f, sz + sn * 0.12f, 0.16f, 1.30f, 1.30f,
                CANDY[type % 6], 0, -rot);
        cone(b, sx + cs * 0.24f, y + 0.68f, sz + sn * 0.24f, 0.25f, 0.55f, 6, GOLD, 5f);
        if (type == 0) { // baliste
            box(b, x, y + 0.75f, z, 1.7f, 0.45f, 0.9f, WOOD, 0, -rot);
            box(b, x + cs * 0.55f - sn * 0.85f, y + 1.25f, z + sn * 0.55f + cs * 0.85f,
                    0.18f, 0.18f, 1.7f, WOOD, 3f, -rot + 0.6f);
            box(b, x + cs * 0.55f + sn * 0.85f, y + 1.25f, z + sn * 0.55f - cs * 0.85f,
                    0.18f, 0.18f, 1.7f, WOOD, 3f, -rot - 0.6f);
            cone(b, x + cs * 1.15f, y + 1.05f, z + sn * 1.15f, 0.20f, 1.15f, 6, GOLD, 5f);
            sphere(b, x - cs * 0.7f, y + 1.15f, z - sn * 0.7f, 0.34f, 0.34f, 0.34f, CORAL, 1f, 5);
        } else if (type == 1) { // canon bonbon
            prism(b, x, y + 0.15f, z, 0.95f, 0.85f, 8, OBSIDIAN, 0, 0.85f);
            box(b, x + cs * 0.75f, y + 1.35f, z + sn * 0.75f, 2.1f, 0.62f, 0.62f, INK, 0, -rot);
            sphere(b, x + cs * 1.75f, y + 1.35f, z + sn * 1.75f, 0.40f, 0.40f, 0.40f, GOLD, 5f, 6);
            for (int i = -1; i <= 1; i += 2)
                sphere(b, x - sn * i * 0.85f, y + 0.42f, z + cs * i * 0.85f, 0.42f, 0.42f, 0.20f, WOOD, 0, 6);
            sphere(b, x - cs * 1.05f, y + 0.45f, z - sn * 1.05f, 0.40f, 0.40f, 0.40f, INK, 0, 5);
        } else if (type == 2) { // mortier cristal
            prism(b, x, y + 0.15f, z, 1.05f, 1.05f, 8, mix(OBSIDIAN, CREAM, 0.30f), 0, 1.12f);
            disc(b, x, y + 1.24f, z, 0.88f, 0.88f, cola(0.80f, 0.40f, 1f, 0.85f), 6f, 12);
            sphere(b, x, y + 1.95f, z, 0.55f, 0.72f, 0.55f, cola(0.88f, 0.48f, 1f, 0.94f), 5f, 7);
            cone(b, x, y + 2.55f, z, 0.30f, 0.85f, 6, GOLD, 5f);
            particles(b, x, y + 2.0f, z, col(0.88f, 0.5f, 1f), 7, 1.25f, 31 + type);
        } else if (type == 3) { // tour givre/fleur
            prism(b, x, y + 0.1f, z, 0.85f, 2.7f, 8, CREAM, 0, 0.78f);
            cone(b, x, y + 2.75f, z, 1.10f, 1.25f, 8, col(0.30f, 0.82f, 1f), 0);
            sphere(b, x, y + 4.25f, z, 0.40f, 0.52f, 0.40f, cola(0.55f, 0.92f, 1f, 0.95f), 5f, 6);
            box(b, x + cs * 0.80f, y + 1.75f, z + sn * 0.80f, 0.14f, 0.75f, 0.55f,
                    cola(1f, 0.88f, 0.42f, 0.94f), 5f, -rot);
            particles(b, x, y + 3.6f, z, col(0.6f, 0.92f, 1f), 6, 1.15f, 47);
        } else { // catapulte à citrouilles
            box(b, x, y + 0.55f, z, 1.9f, 0.45f, 1.35f, WOOD, 0, -rot);
            for (int i = -1; i <= 1; i += 2)
                box(b, x - sn * i * 0.62f, y + 1.15f, z + cs * i * 0.62f, 0.20f, 1.7f, 0.20f, WOOD, 0, -rot);
            box(b, x + cs * 0.35f, y + 1.85f, z + sn * 0.35f, 2.2f, 0.22f, 0.30f, WOOD, 3f, -rot);
            sphere(b, x + cs * 1.35f, y + 2.25f, z + sn * 1.35f, 0.48f, 0.44f, 0.48f,
                    col(1f, 0.55f, 0.15f), 1f, 6);
            sphere(b, x - cs * 1.15f, y + 0.48f, z - sn * 1.15f, 0.44f, 0.40f, 0.44f,
                    col(1f, 0.62f, 0.20f), 0, 5);
        }
        if (b.quality > 1) bannerPole(b, x - cs * 1.35f - sn * 1.1f, z - sn * 1.35f + cs * 1.1f, theme, type, 3.4f);
    }
    private static void statue(Builder b, float x, float z, int theme, int seed, boolean petStatue) {
        float y = terrainHeight(x, z, theme);
        shadow(b, x, z, 1.25f, theme);
        box(b, x, y + 0.30f, z, 1.9f, 0.60f, 1.9f, mix(OBSIDIAN, CREAM, 0.35f), 0, 0.4f);
        box(b, x, y + 0.68f, z, 1.55f, 0.18f, 1.55f, GOLD, 5f, 0.4f);
        box(b, x, y + 1.05f, z, 1.15f, 0.60f, 1.15f, CREAM, 0, 0.4f);
        float[] stone = mix(CREAM, CANDY[Math.abs(seed) % 6], 0.28f);
        if (petStatue) {
            sphere(b, x, y + 2.05f, z, 0.85f, 0.62f, 0.55f, stone, 0, 7);
            sphere(b, x + 0.82f, y + 2.45f, z, 0.48f, 0.44f, 0.44f, stone, 0, 6);
            for (int i = -1; i <= 1; i += 2) {
                cone(b, x + 0.62f, y + 2.82f, z + i * 0.30f, 0.15f, 0.62f, 5, GOLD, 5f);
                float[] root = p(x - 0.15f, y + 2.45f, z + i * 0.40f);
                float[] tip = p(x - 1.05f, y + 3.25f, z + i * 1.45f);
                float[] back = p(x - 1.25f, y + 2.05f, z + i * 0.60f);
                b.tri(root, tip, back, mix(stone, CANDY[Math.abs(seed) % 6], 0.35f), 0);
            }
            cone(b, x - 1.05f, y + 2.15f, z, 0.28f, 0.80f, 6, stone, 0);
            sphere(b, x + 0.35f, y + 1.95f, z, 0.24f, 0.30f, 0.24f,
                    cola(CANDY[Math.abs(seed) % 6][0], CANDY[Math.abs(seed) % 6][1],
                            CANDY[Math.abs(seed) % 6][2], 0.95f), 5f, 6);
        } else {
            prism(b, x, y + 1.35f, z, 0.48f, 1.45f, 8, stone, 0, 0.72f);
            sphere(b, x, y + 3.15f, z, 0.42f, 0.48f, 0.42f, stone, 0, 7);
            cone(b, x, y + 3.52f, z, 0.50f, 0.72f, 7, GOLD, 5f);
            box(b, x - 0.48f, y + 2.35f, z, 0.16f, 1.85f, 0.85f,
                    CANDY[Math.abs(seed) % 6], 0, 0);
            box(b, x + 0.78f, y + 2.75f, z, 0.12f, 2.15f, 0.12f,
                    col(0.90f, 0.93f, 0.98f), 5f, 0.25f);
            sphere(b, x + 0.95f, y + 3.85f, z, 0.22f, 0.30f, 0.22f,
                    cola(0.40f, 0.90f, 1f, 0.95f), 5f, 6);
            for (int i = -1; i <= 1; i += 2)
                prism(b, x + i * 0.58f, y + 1.95f, z, 0.15f, 1.05f, 6, stone, 0, 0.8f);
        }
    }
    private static void fountainBig(Builder b, float x, float z, int theme, float s) {
        float y = terrainHeight(x, z, theme);
        shadow(b, x, z, 2.3f * s, theme);
        prism(b, x, y + 0.05f, z, 2.25f * s, 0.75f * s, 14, mix(OBSIDIAN, CREAM, 0.45f), 0, 1f);
        prism(b, x, y + 0.72f * s, z, 2.38f * s, 0.20f * s, 14, GOLD, 5f, 1f);
        disc(b, x, y + 0.82f * s, z, 2.0f * s, 2.0f * s, cola(0.25f, 0.85f, 1f, 0.82f), 6f, 16);
        prism(b, x, y + 0.7f * s, z, 0.42f * s, 1.9f * s, 8, CREAM, 0, 0.72f);
        disc(b, x, y + 2.55f * s, z, 1.25f * s, 1.25f * s, mix(OBSIDIAN, CREAM, 0.40f), 0, 12);
        disc(b, x, y + 2.66f * s, z, 1.05f * s, 1.05f * s, cola(0.35f, 0.90f, 1f, 0.80f), 6f, 12);
        sphere(b, x, y + 3.55f * s, z, 0.48f * s, 0.68f * s, 0.48f * s,
                cola(0.45f, 0.90f, 1f, 0.95f), 5f, 7);
        cone(b, x, y + 4.12f * s, z, 0.34f * s, 0.75f * s, 6, GOLD, 5f);
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            float px = x + (float) Math.cos(a) * 2.25f * s, pz = z + (float) Math.sin(a) * 2.25f * s;
            cone(b, px, y + 0.92f * s, pz, 0.23f * s, 0.50f * s, 6,
                    cola(1f, 0.84f, 0.40f, 0.95f), 5f);
            if (b.quality > 0)
                particles(b, x + (float) Math.cos(a) * 1.25f * s, y + 2.4f * s,
                        z + (float) Math.sin(a) * 1.25f * s, col(0.55f, 0.92f, 1f), 4, 0.55f * s, 60 + i);
        }
        particles(b, x, y + 3.3f * s, z, col(0.60f, 0.94f, 1f), 12, 1.5f * s, 99);
    }
    private static void portalMini(Builder b, float x, float z, int theme, int ci, float rot) {
        float y = terrainHeight(x, z, theme);
        float cs = (float) Math.cos(rot), sn = (float) Math.sin(rot);
        for (int i = -1; i <= 1; i += 2) {
            float px = x - sn * i * 1.55f, pz = z + cs * i * 1.55f;
            prism(b, px, y, pz, 0.48f, 4.3f, 8, OBSIDIAN, 0, 0.80f);
            cone(b, px, y + 4.3f, pz, 0.66f, 0.95f, 7, CANDY[(ci + i + 6) % 6], 0);
            cone(b, px, y + 5.22f, pz, 0.25f, 0.52f, 6, GOLD, 5f);
            box(b, px + cs * 0.52f, y + 2.5f, pz + sn * 0.52f, 0.12f, 1.9f, 0.72f,
                    CANDY[(ci + i + 6) % 6], 3f, -rot);
        }
        box(b, x, y + 4.45f, z, 0.65f, 0.60f, 3.9f, CANDY[ci % 6], 0, -rot);
        sphere(b, x, y + 2.25f, z, 0.22f, 1.85f, 1.30f,
                cola(CANDY[ci % 6][0], CANDY[ci % 6][1], CANDY[ci % 6][2], 0.45f), 5f, 8);
        sphere(b, x, y + 2.25f, z, 0.16f, 1.30f, 0.85f, cola(0.55f, 0.94f, 1f, 0.50f), 5f, 7);
        disc(b, x, y + 0.10f, z, 1.9f, 1.9f, cola(CANDY[ci % 6][0], CANDY[ci % 6][1],
                CANDY[ci % 6][2], 0.35f), 5f, 14);
        particles(b, x, y + 2.2f, z, CANDY[ci % 6], 12, 1.6f, 200 + ci * 17);
    }
    /** Mini-pet chibi bon marché pour peupler place/habitats. */
    private static void miniPet(Builder b, float x, float z, int theme, int seed, int element, float s) {
        float y = terrainHeight(x, z, theme);
        float[] body = ELEMENT[Math.abs(element) % 10];
        shadow(b, x, z, 0.85f * s, theme);
        sphere(b, x, y + 0.72f * s, z, 0.72f * s, 0.60f * s, 0.58f * s, body, 1f, 7);
        sphere(b, x + 0.62f * s, y + 1.12f * s, z, 0.50f * s, 0.46f * s, 0.46f * s, body, 1f, 7);
        sphere(b, x + 0.95f * s, y + 0.98f * s, z, 0.28f * s, 0.22f * s, 0.28f * s,
                mix(body, CREAM, 0.60f), 1f, 5);
        for (int i = -1; i <= 1; i += 2) {
            cone(b, x + 0.42f * s, y + 1.50f * s, z + i * 0.30f * s, 0.16f * s, 0.48f * s, 5,
                    mix(body, GOLD, 0.35f), 1f);
            box(b, x + 1.04f * s, y + 1.22f * s, z + i * 0.26f * s, 0.10f * s, 0.16f * s, 0.14f * s,
                    INK, 1f, 0);
            cone(b, x + 0.88f * s, y + 0.94f * s, z + i * 0.44f * s, 0.13f * s, 0.20f * s, 5,
                    cola(1f, 0.55f, 0.65f, 0.80f), 1f);
            prism(b, x + 0.38f * s, y, z + i * 0.34f * s, 0.14f * s, 0.48f * s, 5,
                    mix(body, INK, 0.25f), i < 0 ? 8f : 9f, 0.85f);
            prism(b, x - 0.42f * s, y, z + i * 0.34f * s, 0.14f * s, 0.48f * s, 5,
                    mix(body, INK, 0.25f), i < 0 ? 9f : 8f, 0.85f);
            float[] root = p(x - 0.10f * s, y + 1.05f * s, z + i * 0.45f * s);
            float[] tip = p(x - 0.85f * s, y + 1.65f * s, z + i * 1.15f * s);
            float[] back = p(x - 0.95f * s, y + 0.80f * s, z + i * 0.55f * s);
            b.tri(root, tip, back, cola(body[0], body[1], body[2], 0.82f), 2f);
        }
        for (int i = 0; i < 2; i++)
            sphere(b, x - (0.72f + i * 0.38f) * s, y + (0.85f + i * 0.28f) * s, z,
                    0.24f * s, 0.20f * s, 0.20f * s, i % 2 == 0 ? body : GOLD, 3f, 5);
        disc(b, x, y + 0.08f, z, 1.05f * s, 0.85f * s,
                cola(body[0], body[1], body[2], 0.30f), 5f, 12);
        if (b.quality > 0) particles(b, x, y + 1.1f * s, z, body, 5, 1.0f * s, seed);
    }
    private static void bird(Builder b, float x, float y, float z, int seed) {
        float[] body = CANDY[Math.abs(seed) % 6];
        sphere(b, x, y, z, 0.55f, 0.42f, 0.42f, body, 1f, 6);
        sphere(b, x + 0.48f, y + 0.28f, z, 0.34f, 0.32f, 0.32f, mix(body, CREAM, 0.35f), 1f, 5);
        cone(b, x + 0.78f, y + 0.20f, z, 0.16f, 0.38f, 5, GOLD, 1f);
        for (int i = -1; i <= 1; i += 2) {
            float[] root = p(x - 0.05f, y + 0.25f, z + i * 0.32f);
            float[] tip = p(x - 0.55f, y + 0.85f, z + i * 1.25f);
            float[] back = p(x - 0.85f, y + 0.05f, z + i * 0.45f);
            b.tri(root, tip, back, cola(body[0], body[1], body[2], 0.88f), 2f);
            box(b, x + 0.72f, y + 0.38f, z + i * 0.20f, 0.09f, 0.12f, 0.10f, INK, 1f, 0);
        }
        cone(b, x - 0.72f, y + 0.18f, z, 0.24f, 0.55f, 5, mix(body, CREAM, 0.30f), 3f);
    }
    /** Habitant avec rôle : 0 habitant, 1 garde, 2 marchand, 3 enfant ballon, 4 ancien. */
    private static void inhabitant(Builder b, float x, float z, int theme, int seed, int role) {
        float y = terrainHeight(x, z, theme);
        if (role == 3) { // enfant plus petit via sous-builder mis à l'échelle
            Builder sub = newBuilder(b.quality);
            sub.particleBudget = 0;
            person(sub, 0, 0, theme, seed, false);
            float gy = terrainHeight(0, 0, theme);
            float[] d = sub.build();
            for (int k = 0; k < d.length; k += STRIDE) {
                d[k] = x + d[k] * 0.62f;
                d[k + 1] = y + (d[k + 1] - gy) * 0.62f;
                d[k + 2] = z + d[k + 2] * 0.62f;
            }
            for (float f : d) b.push(f);
            box(b, x + 0.55f, y + 2.15f, z, 0.05f, 1.35f, 0.05f, INK, 1f, 0);
            sphere(b, x + 0.62f, y + 3.25f, z, 0.48f, 0.58f, 0.48f,
                    cola(CANDY[Math.abs(seed) % 6][0], CANDY[Math.abs(seed) % 6][1],
                            CANDY[Math.abs(seed) % 6][2], 0.92f), 1f, 7);
            sphere(b, x + 0.45f, y + 3.48f, z + 0.18f, 0.16f, 0.20f, 0.16f,
                    cola(1, 1, 1, 0.65f), 1f, 6);
            return;
        }
        person(b, x, z, theme, seed, false);
        if (role == 1) { // garde : lance + bouclier + plume
            box(b, x + 0.68f, y + 1.65f, z, 0.09f, 3.1f, 0.09f, WOOD, 8f, 0);
            cone(b, x + 0.68f, y + 3.15f, z, 0.17f, 0.62f, 6, GOLD, 5f);
            box(b, x + 0.30f, y + 1.25f, z - 0.62f, 0.72f, 1.35f, 0.14f, INK, 9f, 0);
            box(b, x + 0.30f, y + 1.25f, z - 0.72f, 0.58f, 1.18f, 0.12f, CANDY[Math.abs(seed) % 6], 9f, 0);
            cone(b, x, y + 2.78f, z, 0.18f, 0.62f, 5, CORAL, 3f);
        } else if (role == 2) { // marchand : panier + caisse
            sphere(b, x + 0.72f, y + 1.05f, z + 0.25f, 0.42f, 0.34f, 0.42f, WOOD, 8f, 6);
            for (int i = 0; i < 3; i++)
                cone(b, x + 0.55f + i * 0.22f, y + 1.28f, z + 0.18f + (i % 2) * 0.20f,
                        0.17f, 0.32f, 5, CANDY[(Math.abs(seed) + i) % 6], 8f);
            crate(b, x - 0.95f, z + 0.55f, theme, 0.85f, 0.3f);
        } else if (role == 4) { // ancien : bâton cristal + barbe
            box(b, x + 0.62f, y + 1.45f, z, 0.09f, 2.9f, 0.09f, WOOD, 8f, 0);
            sphere(b, x + 0.62f, y + 3.05f, z, 0.24f, 0.34f, 0.24f,
                    cola(0.55f, 0.92f, 1f, 0.95f), 5f, 6);
            cone(b, x + 0.28f, y + 1.45f, z, 0.26f, 0.85f, 6, CREAM, 3f);
            particles(b, x, y + 2.2f, z, col(0.6f, 0.94f, 1f), 5, 0.9f, seed);
        } else if (Math.abs(seed) % 2 == 0) { // habitant : panier de fleurs
            sphere(b, x - 0.68f, y + 1.0f, z, 0.36f, 0.30f, 0.36f, WOOD, 9f, 5);
            cone(b, x - 0.68f, y + 1.18f, z, 0.32f, 0.45f, 6, SAKURA, 9f);
        }
    }
    private static void marketStall(Builder b, float x, float z, int theme, int ci, float rot) {
        float y = terrainHeight(x, z, theme);
        shadow(b, x, z, 1.9f, theme);
        box(b, x, y + 0.65f, z, 2.9f, 1.05f, 1.7f, WOOD, 0, rot);
        box(b, x, y + 1.22f, z, 3.1f, 0.16f, 1.9f, INK, 0, rot);
        for (int i = -1; i <= 1; i += 2)
            prism(b, x + i * 1.35f, y, z + 0.75f, 0.12f, 2.9f, 6, WOOD, 0, 0.85f);
        pyramid(b, x, y + 2.85f, z, 3.7f, 1.15f, 2.7f, CANDY[ci % 6], 3f, rot);
        box(b, x, y + 2.80f, z + 1.28f, 3.55f, 0.42f, 0.10f, CREAM, 3f, rot);
        for (int i = 0; i < 5; i++)
            cone(b, x - 1.15f + i * 0.58f, y + 1.34f, z + 0.35f, 0.27f, 0.50f, 6,
                    CANDY[(ci + i) % 6], 0);
        crate(b, x + 1.85f, z + 0.9f, theme, 0.9f, 0.4f);
        barrel(b, x - 1.85f, z + 0.9f, theme, ci);
        lanternPost(b, x + 2.15f, z - 0.6f, theme, ci + 1);
    }
    private static void fenceRun(Builder b, float x0, float z0, float x1, float z1, int theme, int ci) {
        int n = Math.max(2, Math.round((float) Math.hypot(x1 - x0, z1 - z0) / 1.5f));
        float rot = (float) Math.atan2(z1 - z0, x1 - x0);
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n;
            float x = x0 + (x1 - x0) * t, z = z0 + (z1 - z0) * t;
            float y = terrainHeight(x, z, theme);
            box(b, x, y + 0.48f, z, 0.17f, 0.98f, 0.17f, WOOD, 0, rot);
            if (i % 2 == 0) cone(b, x, y + 0.97f, z, 0.16f, 0.32f, 5, CANDY[(ci + i) % 6], 5f);
            if (i < n) {
                float mx = x0 + (x1 - x0) * (t + 0.5f / n), mz = z0 + (z1 - z0) * (t + 0.5f / n);
                float my = terrainHeight(mx, mz, theme);
                box(b, mx, my + 0.72f, mz, 1.55f, 0.14f, 0.12f, CREAM, 0, -rot);
                box(b, mx, my + 0.38f, mz, 1.55f, 0.14f, 0.12f, CREAM, 0, -rot);
            }
        }
    }

    /** Place centrale : fontaine, arc-en-ciel, statues, lanternes, guirlandes. */
    private static void plazaDressing(Builder b, int theme, int q) {
        float cy = terrainHeight(0, 0, theme);
        fountainBig(b, 0, 0, theme, 1.0f);
        if (q > 0) { // arc-en-ciel signature au-dessus de la fontaine
            for (int i = 0; i < 7; i++) {
                double a = Math.PI * (i + 0.5) / 7;
                float ax = (float) Math.cos(a) * 3.6f, ay = cy + 2.6f + (float) Math.sin(a) * 3.6f;
                box(b, ax, ay, -0.4f, 1.55f, 0.42f, 0.42f, CANDY[i % 6], 3f, (float) -a);
            }
            sphere(b, -3.6f, cy + 2.7f, -0.4f, 0.85f, 0.45f, 0.60f, cola(1, 1, 1, 0.92f), 3f, 6);
            sphere(b, 3.6f, cy + 2.7f, -0.4f, 0.85f, 0.45f, 0.60f, cola(1, 1, 1, 0.92f), 3f, 6);
        }
        statue(b, -6.4f, -5.3f, theme, 11, false);
        statue(b, 6.4f, -5.3f, theme, 23, true);
        if (q > 1) {
            statue(b, -6.4f, 5.3f, theme, 37, true);
            statue(b, 6.4f, 5.3f, theme, 41, false);
        }
        int posts = q == 0 ? 4 : 8;
        float[][] ring = new float[posts][2];
        for (int i = 0; i < posts; i++) {
            double a = i * Math.PI * 2 / posts + 0.39;
            ring[i][0] = (float) Math.cos(a) * 8.6f;
            ring[i][1] = (float) Math.sin(a) * 7.3f;
            lanternPost(b, ring[i][0], ring[i][1], theme, i);
        }
        if (q > 0) for (int i = 0; i < posts; i++) {
            float[] p0 = ring[i], p1 = ring[(i + 1) % posts];
            float y0 = terrainHeight(p0[0], p0[1], theme) + 3.0f;
            bunting(b, p0[0], p0[1], p1[0], p1[1], y0, theme, i * 3);
        }
        flowerBed(b, -4.6f, 6.9f, theme, 51, 1.0f);
        flowerBed(b, 4.6f, 6.9f, theme, 67, 1.0f);
        flowerBed(b, -4.6f, -6.9f, theme, 71, 1.0f);
        flowerBed(b, 4.6f, -6.9f, theme, 83, 1.0f);
        inhabitant(b, 3.4f, 3.2f, theme, 101, 0);
        inhabitant(b, -3.6f, 2.6f, theme, 103, 2);
        inhabitant(b, 2.8f, -3.8f, theme, 107, 4);
        if (q > 0) {
            inhabitant(b, -3.0f, -3.4f, theme, 109, 3);
            inhabitant(b, 5.6f, 0.8f, theme, 113, 0);
            inhabitant(b, -5.6f, -0.6f, theme, 127, 3);
        }
        miniPet(b, 4.3f, -1.8f, theme, 131, 7, 0.95f);
        if (q > 0) miniPet(b, -4.4f, 4.6f, theme, 137, 2, 0.85f);
        bird(b, -7f, cy + 11f, -6f, 3);
        if (q > 0) { bird(b, 8f, cy + 12.5f, 3f, 5); bird(b, 2f, cy + 13.5f, -10f, 8); }
        if (q > 1) { bird(b, -12f, cy + 12f, 7f, 11); bird(b, 13f, cy + 11f, -8f, 14); }
    }

    /** Dressing par quadrant (chunk cullable) : compartiments, muraille,
     *  défenses, ressources, habitants, lanternes, fleurs, arbres signature. */
    private static void quadrantDressing(Builder b, int theme, int q, float qx, float qz,
                                         List<Entity> entities) {
        // --- Murs de compartiments : arc intérieur, portes aux axes.
        int segN = 28;
        for (int i = 0; i < segN; i++) {
            double a = (i + 0.5) * Math.PI * 2 / segN;
            float x = (float) Math.cos(a) * 12.6f, z = (float) Math.sin(a) * 11.0f;
            if (!inQ(x, z, qx, qz)) continue;
            if (Math.abs(Math.sin(a)) < 0.20 || Math.abs(Math.cos(a)) < 0.20) continue; // portes
            if (nearEntity(entities, x, z, 3.3f)) continue;
            float y = terrainHeight(x, z, theme);
            box(b, x, y + 0.58f, z, 2.75f, 1.16f, 0.62f, mix(CREAM, OBSIDIAN, 0.22f), 0, (float) -a);
            box(b, x, y + 1.24f, z, 2.85f, 0.20f, 0.78f, CANDY[i % 6], 0, (float) -a);
            if (q > 0) for (int k = -1; k <= 1; k += 2) {
                float tx = x - (float) Math.sin(a) * k * 0.85f, tz = z + (float) Math.cos(a) * k * 0.85f;
                box(b, tx, y + 1.52f, tz, 0.55f, 0.42f, 0.66f, CREAM, 0, (float) -a);
            }
            if (i % 3 == 0) {
                float ox = x + (float) Math.cos(a) * 0.45f, oz = z + (float) Math.sin(a) * 0.45f;
                box(b, ox, y + 0.72f, oz, 0.72f, 1.15f, 0.10f, CANDY[(i + 2) % 6], 3f, (float) -a);
                cone(b, x, y + 1.62f, z, 0.21f, 0.46f, 6,
                        cola(1f, 0.84f, 0.42f, 0.95f), 5f);
            }
        }
        // Tourelles de porte des compartiments (aux axes).
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + 0.30;
            float x = (float) Math.cos(a) * 12.6f, z = (float) Math.sin(a) * 11.0f;
            if (!inQ(x, z, qx, qz) || nearEntity(entities, x, z, 3.0f)) continue;
            float y = terrainHeight(x, z, theme);
            prism(b, x, y, z, 0.85f, 2.6f, 8, mix(CREAM, OBSIDIAN, 0.25f), 0, 0.85f);
            cone(b, x, y + 2.6f, z, 1.05f, 1.05f, 8, CANDY[i % 6], 0);
            cone(b, x, y + 3.62f, z, 0.25f, 0.54f, 6, GOLD, 5f);
            box(b, x + 0.55f, y + 3.45f, z, 1.05f, 0.48f, 0.08f, CANDY[(i + 3) % 6], 3f, 0);
        }
        // --- Muraille extérieure : créneaux, bannières, tourelles, portes-portails.
        for (int i = 0; i < 18; i++) {
            double a = i * Math.PI * 2 / 18;
            float x = (float) Math.cos(a) * 17.5f, z = (float) Math.sin(a) * 15.5f;
            if (!inQ(x, z, qx, qz)) continue;
            float y = terrainHeight(x, z, theme);
            if (i == 4 || i == 13) { // porte = portail gardé
                portalMini(b, x, z, theme, i, (float) a);
                inhabitant(b, x + (float) Math.cos(a) * 2.6f - 1.4f,
                        z + (float) Math.sin(a) * 2.6f, theme, 300 + i, 1);
                if (q > 0) inhabitant(b, x + (float) Math.cos(a) * 2.6f + 1.4f,
                        z + (float) Math.sin(a) * 2.6f, theme, 310 + i, 1);
                continue;
            }
            box(b, x, y + 0.95f, z, 3.4f, 1.9f, 0.78f, mix(CREAM, OBSIDIAN, 0.30f), 0, (float) -a);
            box(b, x, y + 1.98f, z, 3.5f, 0.24f, 0.95f, INK, 0, (float) -a);
            box(b, x, y + 2.18f, z, 3.5f, 0.20f, 0.90f, GOLD, 5f, (float) -a);
            int cren = q == 2 ? 3 : 2;
            for (int k = 0; k < cren; k++) {
                float off = (k - (cren - 1) / 2f) * 1.15f;
                float tx = x - (float) Math.sin(a) * off, tz = z + (float) Math.cos(a) * off;
                box(b, tx, y + 2.52f, tz, 0.68f, 0.52f, 0.82f, CREAM, 0, (float) -a);
            }
            float ox = x + (float) Math.cos(a) * 0.48f, oz = z + (float) Math.sin(a) * 0.48f;
            box(b, ox, y + 1.15f, oz, 0.85f, 1.55f, 0.10f, CANDY[i % 6], 3f, (float) -a);
            if (i % 3 == 0) { // tourelle de muraille
                prism(b, x, y, z, 1.05f, 3.6f, 8, mix(CREAM, OBSIDIAN, 0.28f), 0, 0.85f);
                cone(b, x, y + 3.6f, z, 1.30f, 1.35f, 8, CANDY[(i + 1) % 6], 0);
                cone(b, x, y + 4.90f, z, 0.27f, 0.58f, 6, GOLD, 5f);
                box(b, x + 0.62f, y + 4.72f, z, 1.20f, 0.52f, 0.08f, CANDY[(i + 4) % 6], 3f, 0);
                cone(b, x + (float) Math.cos(a) * 1.05f, y + 2.60f,
                        z + (float) Math.sin(a) * 1.05f, 0.25f, 0.54f, 6,
                        cola(1f, 0.84f, 0.42f, 0.95f), 5f);
            }
        }
        // --- Défenses variées face à l'extérieur, entre compartiments et muraille.
        int defN = q == 0 ? 4 : 8;
        for (int i = 0; i < 8; i++) {
            if (q == 0 && i % 2 == 1) continue;
            double a = i * Math.PI / 4 + 0.39;
            float x = (float) Math.cos(a) * 14.9f, z = (float) Math.sin(a) * 13.1f;
            if (!inQ(x, z, qx, qz) || nearEntity(entities, x, z, 3.7f)) continue;
            defense(b, x, z, theme, i % 5, (float) a);
        }
        // --- Ressources, fontaines latérales, étals, clôtures (positions fixes).
        float[][] res = {{-6.5f, -13.5f, 0}, {6.5f, -13.5f, 3}, {-18.5f, 8.5f, 2},
                {18.5f, 8.5f, 1}, {-13.5f, -9.5f, 4}, {13.5f, -9.5f, 0},
                {-7.5f, 13.5f, 3}, {7.5f, 13.5f, 4}};
        int resLim = q == 0 ? 4 : q == 1 ? 6 : 8;
        for (int i = 0; i < res.length && i < resLim; i++)
            if (inQ(res[i][0], res[i][1], qx, qz) && !nearEntity(entities, res[i][0], res[i][1], 3.2f))
                resourceCluster(b, res[i][0], res[i][1], theme, (int) res[i][2], 400 + i * 13);
        if (inQ(-13f, -4f, qx, qz)) fountainBig(b, -13f, -4f, theme, 0.62f);
        if (inQ(13f, -4f, qx, qz)) fountainBig(b, 13f, -4f, theme, 0.62f);
        if (q > 0 && inQ(-18f, -5.5f, qx, qz)) marketStall(b, -18f, -5.5f, theme, 0, 0.25f);
        if (q > 1 && inQ(18.5f, 7f, qx, qz)) marketStall(b, 18.5f, 7f, theme, 3, -0.25f);
        if (inQ(-10f, 14.5f, qx, qz)) fenceRun(b, -14f, 14.5f, -6f, 14.5f, theme, 1);
        if (inQ(10f, 14.5f, qx, qz)) fenceRun(b, 6f, 14.5f, 14f, 14.5f, theme, 4);
        if (q > 0 && inQ(-14.5f, -13f, qx, qz)) fenceRun(b, -14.5f, -16f, -14.5f, -10f, theme, 2);
        if (q > 0 && inQ(14.5f, -13f, qx, qz)) fenceRun(b, 14.5f, -16f, 14.5f, -10f, theme, 5);
        // --- Habitants/héros de quartier (rôles variés), limite par qualité.
        float[][] folks = {{9.5f, 6.5f, 0}, {-9.5f, 6.5f, 2}, {9.5f, -6.5f, 3},
                {-9.5f, -6.5f, 0}, {0.8f, 11.5f, 1}, {-0.8f, -11.5f, 4},
                {15.5f, 10.5f, 0}, {-15.5f, 10.5f, 3}, {15.5f, -11.5f, 2},
                {-15.5f, -11.5f, 0}, {5.5f, 15.5f, 2}, {-5.5f, 15.5f, 0},
                {20.5f, 4.5f, 0}, {-20.5f, 4.5f, 2}, {4.5f, -17.5f, 3},
                {-4.5f, -17.5f, 0}, {11.5f, 11.5f, 4}, {-11.5f, 11.5f, 1}};
        int folkLim = q == 0 ? 6 : q == 1 ? 9 : 11;
        for (int i = 0; i < folks.length && i < folkLim; i++)
            if (inQ(folks[i][0], folks[i][1], qx, qz)
                    && !nearEntity(entities, folks[i][0], folks[i][1], 2.6f))
                inhabitant(b, folks[i][0], folks[i][1], theme, 500 + i * 17, (int) folks[i][2]);
        // --- Lanternes de chemins, bannières, haies, parterres, arbres signature.
        float[][] lamps = {{6f, 9f}, {-6f, 9f}, {6f, -9f}, {-6f, -9f}, {11f, 2f},
                {-11f, 2f}, {2f, 14f}, {-2f, 14f}, {2f, -14f}, {-2f, -14f},
                {16f, 13f}, {-16f, 13f}, {16f, -13f}, {-16f, -13f}};
        int lampLim = q == 0 ? 4 : q == 1 ? 7 : 9;
        for (int i = 0; i < lamps.length && i < lampLim; i++)
            if (inQ(lamps[i][0], lamps[i][1], qx, qz)
                    && !nearEntity(entities, lamps[i][0], lamps[i][1], 2.4f))
                lanternPost(b, lamps[i][0], lamps[i][1], theme, i);
        float[][] poles = {{8.5f, 12.5f}, {-8.5f, 12.5f}, {8.5f, -12.5f}, {-8.5f, -12.5f},
                {19.5f, -6.5f}, {-19.5f, -6.5f}};
        int poleLim = q == 0 ? 2 : 6;
        for (int i = 0; i < poles.length && i < poleLim; i++)
            if (inQ(poles[i][0], poles[i][1], qx, qz)
                    && !nearEntity(entities, poles[i][0], poles[i][1], 2.6f))
                bannerPole(b, poles[i][0], poles[i][1], theme, i + 1, 4.2f);
        if (q > 0) {
            if (inQ(0f, 12.5f, qx, qz)) bunting(b, -8.5f, 12.5f, 8.5f, 12.5f,
                    terrainHeight(0, 12.5f, theme) + 4.3f, theme, 7);
            if (inQ(0f, -12.5f, qx, qz)) bunting(b, -8.5f, -12.5f, 8.5f, -12.5f,
                    terrainHeight(0, -12.5f, theme) + 4.3f, theme, 13);
        }
        float[][] beds = {{10.5f, 8.5f}, {-10.5f, 8.5f}, {10.5f, -8.5f}, {-10.5f, -8.5f},
                {3.5f, 17.5f}, {-3.5f, 17.5f}, {18f, 11f}, {-18f, 11f},
                {12f, -16.5f}, {-12f, -16.5f}};
        int bedLim = q == 0 ? 3 : q == 1 ? 5 : 7;
        for (int i = 0; i < beds.length && i < bedLim; i++)
            if (inQ(beds[i][0], beds[i][1], qx, qz)
                    && !nearEntity(entities, beds[i][0], beds[i][1], 2.8f))
                flowerBed(b, beds[i][0], beds[i][1], theme, 600 + i * 19, 1.05f);
        if (q > 0) {
            if (inQ(7f, 10.5f, qx, qz)) hedge(b, 7f, 10.5f, theme, 0.5f, 1f);
            if (inQ(-7f, 10.5f, qx, qz)) hedge(b, -7f, 10.5f, theme, -0.5f, 1f);
            if (inQ(7f, -10.5f, qx, qz)) hedge(b, 7f, -10.5f, theme, -0.5f, 1f);
            if (inQ(-7f, -10.5f, qx, qz)) hedge(b, -7f, -10.5f, theme, 0.5f, 1f);
        }
        // Arbres signature : sakura (seed%5==0) et pins près des portes/place.
        float[][] trees = {{9f, 9.5f, 10}, {-9f, 9.5f, 15}, {9f, -9.5f, 20},
                {-9f, -9.5f, 25}, {14f, 16.5f, 8}, {-14f, 16.5f, 13},
                {21f, -10f, 18}, {-21f, -10f, 23}};
        int treeLim = q == 0 ? 2 : q == 1 ? 4 : 6;
        for (int i = 0; i < trees.length && i < treeLim; i++)
            if (inQ(trees[i][0], trees[i][1], qx, qz)
                    && !nearEntity(entities, trees[i][0], trees[i][1], 3.0f))
                tree(b, trees[i][0], trees[i][1], 1.12f, theme, (int) trees[i][2]);
        // Mini-pets de quartier + oiseaux.
        float[][] minis = {{11f, 5.5f, 1}, {-11f, 5.5f, 7}, {11f, -5.5f, 3},
                {-11f, -5.5f, 8}, {17f, 14f, 5}, {-17f, 14f, 9}};
        int miniLim = q == 0 ? 2 : q == 1 ? 3 : 4;
        for (int i = 0; i < minis.length && i < miniLim; i++)
            if (inQ(minis[i][0], minis[i][1], qx, qz)
                    && !nearEntity(entities, minis[i][0], minis[i][1], 2.6f))
                miniPet(b, minis[i][0], minis[i][1], theme, 700 + i * 23, (int) minis[i][2], 0.9f);
        if (q > 0) {
            if (inQ(15f, 9f, qx, qz)) bird(b, 15f, terrainHeight(15, 9, theme) + 10f, 9f, 21);
            if (inQ(-15f, -9f, qx, qz)) bird(b, -15f, terrainHeight(-15, -9, theme) + 11f, -9f, 26);
        }
        if (q > 1) {
            if (inQ(-15f, 9f, qx, qz)) bird(b, -15f, terrainHeight(-15, 9, theme) + 10.5f, 9f, 31);
            if (inQ(15f, -9f, qx, qz)) bird(b, 15f, terrainHeight(15, -9, theme) + 10f, -9f, 36);
        }
    }

    private static void person(Builder b,float x,float z,int theme,int seed,boolean hero){
        float y=terrainHeight(x,z,theme);
        shadow(b,x,z,0.75f,theme);
        float[] cloth=hero?col(0.16f,0.72f,0.40f):CANDY[Math.abs(seed)%6];
        float[] cloth2=CANDY[(Math.abs(seed)+3)%6];
        if (!hero && Math.abs(seed) % 3 == 0) // robe évasée
            prism(b,x,y+0.55f,z,0.62f,1.30f,7,cloth,3f,0.45f);
        else prism(b,x,y+0.75f,z,0.42f,1.05f,7,cloth,3f,0.78f);
        disc(b,x,y+1.82f,z,0.34f,0.34f,cloth2,3f,7); // écharpe/col
        sphere(b,x,y+2.05f,z,0.38f,0.42f,0.38f,col(0.98f,0.80f,0.62f),3f,8);
        box(b,x+0.34f,y+2.04f,z,0.10f,0.13f,0.42f,INK,3f,0); // yeux lisibles
        if (hero) cone(b,x,y+2.38f,z,0.46f,0.60f,7,col(1f,0.82f,0.25f),3f);
        else if (Math.abs(seed) % 3 == 1) { // chapeau rond + fleur
            disc(b,x,y+2.42f,z,0.52f,0.52f,cloth2,3f,8);
            sphere(b,x,y+2.58f,z,0.30f,0.20f,0.30f,cloth2,3f,6);
            cone(b,x+0.34f,y+2.46f,z+0.20f,0.13f,0.24f,5,CANDY[(Math.abs(seed)+1)%6],5f);
        } else cone(b,x,y+2.38f,z,0.46f,0.55f,7,cloth2,3f);
        for(int side=-1;side<=1;side+=2){
            float walkPart = side<0?8f:9f; // 16.0 bras/jambes en opposition
            prism(b,x+side*0.48f,y+0.85f,z,0.13f,0.85f,5,cloth,walkPart,0.8f);
            prism(b,x+side*0.20f,y,z,0.16f,0.82f,5,col(0.24f,0.20f,0.30f),side<0?9f:8f,0.85f);
        }
        if(hero){
            box(b,x-0.42f,y+1.35f,z,0.14f,1.75f,0.78f,CORAL,3f,0f); // cape balancée
            box(b,x+0.72f,y+1.55f,z,0.10f,1.55f,0.10f,col(0.90f,0.93f,0.98f),5f,0.35f);
            sphere(b,x+0.72f,y+2.38f,z,0.17f,0.22f,0.17f,cola(0.35f,0.90f,1f,0.95f),5f,6);
            particles(b,x,y+1.6f,z,col(1f,0.86f,0.35f),9,0.95f,seed);
        }
    }

    private static Builder newBuilder(int quality) {
        Builder b = new Builder();
        int q = Math.max(0, Math.min(2, quality)); b.quality=q;
        b.particleScalePct = q == 0 ? 35 : q == 1 ? 70 : 100;
        b.particleBudget = PARTICLE_BUDGET[q];
        b.segScale = q == 0 ? 0.48f : q == 1 ? 0.62f : 0.80f;
        return b;
    }

    /** Mesh STATIQUE : terrain, eau, chemins, murs, districts, entités,
     *  nature, météo. Reconstruit seulement quand la scène change. */
    public static Mesh buildStatic(List<Entity> entities, int selectedUid, int theme,
                                   int quality, int weather, int districtsUnlocked) {
        return buildStatic(entities, selectedUid, theme, quality, weather, districtsUnlocked, 0);
    }

    /** 14.0 : anneaux d'agrandissement de l'île (0..6), taille visible croissante. */
    public static float islandRadius(int ring) {
        return 41.5f + Math.max(0, Math.min(6, ring)) * 4.5f;
    }
    private static void expansionRings(Builder b, int ring, int theme, int quality) {
        int parcels = quality == 0 ? 3 : quality == 1 ? 5 : 5;
        for (int r = 1; r <= Math.min(6, ring); r++) {
            float radius = 33f + r * 4.5f;
            b.mark(0, 0);
            // Anneau de plage/parcelles + ponts + maisons/arbres du nouvel anneau.
            for (int i = 0; i < parcels; i++) {
                double a = i * Math.PI * 2 / parcels + r * 0.37;
                float x = (float) Math.cos(a) * radius, z = (float) Math.sin(a) * radius * 0.92f;
                float y = terrainHeight(x, z, theme);
                disc(b, x, y + 0.09f, z, 3.4f, 2.8f,
                        i % 3 == 0 ? col(0.98f, 0.88f, 0.62f) : col(0.50f, 0.86f, 0.44f), 0, 11);
                if (i % 3 == 0) { // pont vers l'intérieur
                    float ix = (float) Math.cos(a) * (radius - 5f), iz = (float) Math.sin(a) * (radius - 5f) * 0.92f;
                    box(b, (x + ix) / 2, y + 0.35f, (z + iz) / 2, 5.2f, 0.35f, 1.1f,
                            WOOD, 0, (float) -a);
                } else if (i % 3 == 1) { // maison de village simple
                    box(b, x, y + 0.9f, z, 2.2f, 1.8f, 2.0f, CREAM, 0, (float) a);
                    pyramid(b, x, y + 1.8f, z, 2.7f, 1.2f, 2.5f,
                            CANDY[(theme + r + i) % 6], 0, (float) a);
                } else {
                    tree(b, x, z, 0.9f + hash(r * 91 + i * 17) * 0.5f, theme, r * 131 + i * 37);
                }
                if (quality > 0 && i % 2 == 0)
                    particles(b, x, y + 2.4f, z, col(1f, 0.86f, 0.4f), 5, 2.2f, 9000 + r * 101 + i);
            }
        }
    }
    public static Mesh buildStatic(List<Entity> entities, int selectedUid, int theme,
                                   int quality, int weather, int districtsUnlocked, int islandRing) {
        Builder b = newBuilder(quality);
        int q = Math.max(0, Math.min(2, quality));
        int seg = q == 0 ? 16 : q == 1 ? 22 : 28;
        int iRing = Math.max(0, Math.min(6, islandRing));
        float size = 40f + iRing * 4.5f;
        b.mark(0, 0);
        for (int j = 0; j < seg; j++) for (int i = 0; i < seg; i++) {
            float x0=-size+2*size*i/seg, x1=-size+2*size*(i+1)/seg;
            float z0=-size+2*size*j/seg, z1=-size+2*size*(j+1)/seg;
            float h00=terrainHeight(x0,z0,theme), h10=terrainHeight(x1,z0,theme);
            float h11=terrainHeight(x1,z1,theme), h01=terrainHeight(x0,z1,theme);
            float avg=(h00+h10+h11+h01)/4f;
            if (Math.hypot((x0+x1)/2,(z0+z1)/2) > islandRadius(iRing)) continue;
            float n=hash(i*73+j*131+theme);
            // Prairie joyeuse en damier doux, plage crème, hauts menthe/neige rosée.
            float[] grass = ((i+j)%2==0) ? col(0.42f,0.83f,0.40f) : col(0.52f,0.87f,0.44f);
            float[] c = avg < -1.02f ? mix(col(0.96f,0.84f,0.58f),col(1.00f,0.92f,0.70f),n)
                    : avg < -0.35f ? mix(col(0.55f,0.90f,0.72f),col(0.98f,0.88f,0.62f),0.45f)
                    : mix(grass, ELEMENT[theme%10], 0.05f+0.07f*n);
            if (avg >= -0.35f && n > 0.90f) c = mix(c, col(1.00f,0.72f,0.82f), 0.35f); // parterre fleuri
            if (avg > 1.05f) c = mix(c, col(0.62f,0.88f,0.62f), 0.42f);
            if (avg > 1.55f) c = mix(c, col(0.96f,0.98f,1.00f), 0.45f);
            b.quad(p(x0,h00,z0),p(x1,h10,z0),p(x1,h11,z1),p(x0,h01,z1),c,0);
        }
        int waterSeg = q == 0 ? 20 : q == 1 ? 28 : 32;
        for (int ring = 0; ring < 5; ring++) {
            float r0 = 38f + islandRing * 4.5f + ring * 3.4f, r1 = r0 + 3.4f;
            for (int i = 0; i < waterSeg; i++) {
                double a0=i*Math.PI*2/waterSeg, a1=(i+1)*Math.PI*2/waterSeg;
                float[] wc = ring%2==0 ? cola(0.12f,0.72f,0.92f,0.82f) : cola(0.25f,0.88f,0.85f,0.76f);
                b.quad(p((float)Math.cos(a0)*r0,-0.72f,(float)Math.sin(a0)*r0),
                       p((float)Math.cos(a1)*r0,-0.72f,(float)Math.sin(a1)*r0),
                       p((float)Math.cos(a1)*r1,-0.72f,(float)Math.sin(a1)*r1),
                       p((float)Math.cos(a0)*r1,-0.72f,(float)Math.sin(a0)*r1),wc,6f);
            }
        }
        // 19.0 écume, reflets, place centrale émeraude/or, nuages et îles flottantes.
        int foam=q==0?24:40;
        for(int i=0;i<foam;i++){double a=i*Math.PI*2/foam;float r=islandRadius(iRing)-1.2f;
            disc(b,(float)Math.cos(a)*r,-0.58f,(float)Math.sin(a)*r,1.35f,0.62f,cola(1f,1f,1f,0.62f),6f,8);}
        for(int i=0;i<(q==0?10:26);i++){double a=hash(i*41+theme)*6.283f;float r=islandRadius(iRing)+4f+hash(i*67)*15f;
            disc(b,(float)Math.cos(a)*r,-0.60f,(float)Math.sin(a)*r,1.5f,0.42f,cola(0.85f,0.96f,1f,0.58f),6f,8);}
        float cy=terrainHeight(0,0,theme);
        disc(b,0,cy+0.10f,0,7.6f,6.4f,INK,0,28);
        disc(b,0,cy+0.14f,0,7.25f,6.10f,CORAL,0,28);
        disc(b,0,cy+0.17f,0,6.5f,5.45f,CREAM,0,28);
        disc(b,0,cy+0.20f,0,5.2f,4.35f,mix(EMERALD,CREAM,0.35f),0,28);
        disc(b,0,cy+0.22f,0,2.15f,1.80f,GOLD,5f,24);
        for(int i=0;i<12;i++){double a=i*Math.PI/6;
            disc(b,(float)Math.cos(a)*5.85f,cy+0.20f,(float)Math.sin(a)*4.9f,0.42f,0.42f,i%2==0?GOLD:ELEMENT[(theme+i)%10],5f,10);}
        int clouds=q==0?3:q==1?4:5;
        for(int i=0;i<clouds;i++){float x=-48+hash(i*37+theme)*96,z=-46+hash(i*53+theme)*92,y=27+hash(i*71)*10;
            sphere(b,x,y,z,5.5f,1.25f,2.6f,cola(1.00f,0.98f,0.96f,0.88f),3f,7);
            sphere(b,x+3.4f,y+0.55f,z+0.5f,3.8f,1.05f,2.1f,cola(0.82f,0.94f,1.00f,0.82f),3f,6);
            sphere(b,x-3.2f,y+0.35f,z-0.4f,3.2f,0.9f,1.9f,cola(1.00f,0.85f,0.92f,0.82f),3f,6);}
        sphere(b,-42,34,-38,3.2f,3.2f,3.2f,cola(1f,0.86f,0.42f,0.95f),5f,14);
        if(q>0)for(int i=0;i<3;i++){double a=i*1.27+0.5;float x=(float)Math.cos(a)*(52+i*3),z=(float)Math.sin(a)*(46+i*3),y=10+i*2.2f;
            cone(b,x,y-3.2f,z,4.6f,3.4f,8,col(0.72f,0.58f,0.45f),0);
            disc(b,x,y+0.25f,z,4.8f,4.0f,EMERALD,0,14); tree(b,x,z,0.85f,theme,900+i*37);
            cone(b,x+2.2f,y+0.3f,z+1.2f,0.45f,1.8f,7,cola(ELEMENT[(theme+i)%10][0],ELEMENT[(theme+i)%10][1],ELEMENT[(theme+i)%10][2],0.9f),5f);}
        particles(b,0,cy+1.6f,0,GOLD,q==0?10:28,9f,4242);
        particles(b,0,cy+2.2f,0,col(0.55f,1f,0.72f),q==0?8:22,12f,777);
        for (int i = 0; i < 22; i++) {
            float t=i/21f, x=-24+48*t, z=(float)Math.sin(t*6.28)*4.5f;
            disc(b,x,terrainHeight(x,z,theme)+0.07f,z,1.15f,0.82f,i%2==0?CREAM:mix(CREAM,CORAL,0.22f),0,9);
            float z2=-22+44*t, x2=(float)Math.cos(t*5.5)*5f;
            disc(b,x2,terrainHeight(x2,z2,theme)+0.07f,z2,0.95f,1.1f,i%2==0?mix(CREAM,GOLD,0.25f):CREAM,0,9);
        }
        // 15.1 fleurs, touffes et pierres de chemin bornées par qualité.
        int flora=q==0?10:q==1?22:28;
        for(int i=0;i<flora;i++){
            float a=hash(i*41+theme)*6.283f,r=7f+hash(i*67+theme)*27f;
            float x=(float)Math.cos(a)*r,z=(float)Math.sin(a)*r*0.92f,y=terrainHeight(x,z,theme);
            if(i%3==0){cone(b,x,y+0.30f,z,0.20f,0.34f,5,CANDY[(theme+i)%6],5f);cone(b,x,y,z,0.08f,0.38f,5,LEAF,3f);}
            else if(i%3==1)cone(b,x,y,z,0.30f,0.66f,5,mix(LEAF,CANDY[(theme+i)%6],0.25f),3f);
            else disc(b,x,y+0.06f,z,0.55f,0.42f,mix(CREAM,CANDY[(theme+i)%6],0.30f),0,7);
        }
        plazaDressing(b, theme, q);
        districts(b, districtsUnlocked, theme, q);
        expansionRings(b, iRing, theme, q);
        // Nature + entités en chunks quadrants (culling distance).
        int nature = q == 0 ? 5 : q == 1 ? 11 : 12;
        for (int quad = 0; quad < 4; quad++) {
            float qx = (quad % 2 == 0) ? -16 : 16, qz = (quad < 2) ? -14 : 14;
            b.mark(qx, qz);
            for (int i = 0; i < nature; i++) {
                float a=hash(theme*977+i*37)*6.283f, r=13f+hash(theme*571+i*53)*21f;
                float x=(float)Math.cos(a)*r, z=(float)Math.sin(a)*r;
                if ((x < 0) != (qx < 0) || (z < 0) != (qz < 0)) continue;
                boolean blocked=false;
                for (Entity e:entities) if (Math.hypot(e.x-x,e.z-z)<e.radius()+1.6f){blocked=true;break;}
                if (blocked) continue;
                if (i%4==3) rock(b,x,z,0.75f+hash(i*19)*0.7f,theme,i*31+theme);
                else tree(b,x,z,0.8f+hash(i*23)*0.65f,theme,i*41+theme);
            }
            for (Entity e : entities) {
                if ((e.x < 0) != (qx < 0) || (e.z < 0) != (qz < 0)) continue;
                boolean sel = e.uid == selectedUid;
                if ("building".equals(e.kind)) building(b,e,theme,sel);
                else if ("tower".equals(e.kind)) tower(b,e,theme,sel);
                else if ("habitat".equals(e.kind)) habitat(b,e,theme,sel);
                else if ("pet16".equals(e.kind) || "boss16".equals(e.kind)) {
                    // 16.0 pets d'habitats, pet sauvage et boss de guilde visibles en 3D
                    Pet pp = new Pet(e.seed, e.element, Math.min(9, Math.max(0, e.level - 1)), e.rot, e.x, e.z);
                    pp.scale = "boss16".equals(e.kind) ? 3.4f : 1.45f + pp.stage * 0.16f; // 21 pets habitats grands, pas miniatures
                    pet(b, pp, theme);
                    if ("boss16".equals(e.kind)) {
                        float by = terrainHeight(e.x, e.z, theme);
                        cone(b,e.x+2.2f,by+3.4f,e.z,0.7f,1.1f,8,col(1f,0.82f,0.25f),5f);
                        disc(b,e.x,by+0.12f,e.z,4.2f,4.2f,cola(0.9f,0.2f,0.25f,0.35f),5f,24);
                    }
                }
                else decor(b,e,theme,sel);
            }
            quadrantDressing(b, theme, q, qx, qz, entities);
            // Dresseurs simulés présents (statiques, animés par shader).
            for (int i = 0; i < 5; i++) {
                float a=i*1.27f+theme;
                float x=(float)Math.cos(a)*10.5f, z=(float)Math.sin(a)*9f;
                if ((x < 0) == (qx < 0) && (z < 0) == (qz < 0)) person(b,x,z,theme,100+i*37,false);
            }
        }
        if (weather > 0) {
            b.mark(0, 0);
            float[] wc = weather==1?col(0.55f,0.78f,1f):weather==2?col(1f,1f,1f):col(1f,0.78f,0.35f);
            int n = q==0?24:q==1?52:90;
            for (int i = 0; i < n; i++) {
                float x=-34+hash(i*37+weather)*68, z=-34+hash(i*53+weather)*68;
                float y=4+hash(i*71)*9, sz=weather==1?0.16f:0.11f;
                b.tri(p(x-sz,y,z),p(x+sz,y,z),p(x,y+sz*2.4f,z),cola(wc[0],wc[1],wc[2],0.72f),7f);
            }
        }
        return b.mesh();
    }

    /** Mesh DYNAMIQUE local (origine = joueur) : héros + pets bulle suiveurs
     *  en formation flottante. Déplacé par uniform uOffset, jamais reconstruit
     *  pendant le déplacement/zoom. */
    public static Mesh buildDynamic(List<Pet> followers, int theme, int quality) {
        Builder b = newBuilder(quality);
        int q = Math.max(0, Math.min(2, quality));
        int maxPets = q == 0 ? 4 : q == 1 ? 6 : 8;
        person(b, 0, 0, theme, 777, true);
        int n = Math.min(maxPets, followers == null ? 0 : followers.size());
        for (int i = 0; i < n; i++) {
            Pet pet = followers.get(i);
            double a = i * 2.399963 + 2.6; // derrière/côtés du joueur
            float ox = (float) Math.cos(a) * (3.0f + (i % 3) * 1.3f);
            float oz = (float) Math.sin(a) * (2.6f + (i % 2) * 1.2f);
            // Géométrie locale du pet puis translation dans le builder.
            Builder sub = newBuilder(quality);
            sub.particleBudget = Math.min(b.particleBudget, 90);
            // 24.0 : pets 3D cel-shading dans le royaume, plan/stade/ADN distincts.
            Pet local = new Pet(pet.seed, pet.element, pet.stage, pet.plan, 0, 0);
            local.shiny = pet.shiny; local.variant = pet.variant; local.flying = pet.flying;
            local.scale = 0.85f + pet.stage * 0.13f;
            pet(sub, local, theme);
            float[] aura = ELEMENT[Math.abs(pet.element) % 10];
            disc(sub, 0, 0.12f, 0, 1.55f, 1.25f, cola(aura[0], aura[1], aura[2], 0.34f), 5f, 16);
            disc(sub, 0, 0.16f, 0, 1.05f, 0.85f, cola(1f, 0.84f, 0.35f, 0.30f), 5f, 14);
            if (pet.bubble) sphere(sub, 0, 1.15f, 0, 0.72f, 0.70f, 0.72f, cola(1f,0.45f,0.68f,0.42f), 8f, 12);
            particles(sub, 0, 1.0f, 0, aura, 7, 1.45f, pet.seed);
            float[] d = sub.build();
            for (int k = 0; k < d.length; k += STRIDE) { d[k] += ox; d[k+2] += oz; }
            for (float f : d) b.push(f);
            b.particlesUsed += sub.particlesUsed;
        }
        return b.mesh();
    }

    /** Petit marqueur de destination, dessiné avec offset. */
    public static Mesh buildMarker(int theme) {
        Builder b = newBuilder(1);
        disc(b, 0, 0.14f, 0, 1.05f, 1.05f, cola(1f,0.85f,0.2f,0.55f), 5f, 18);
        cone(b, 0, 0.25f, 0, 0.42f, 1.5f, 8, cola(1f,0.75f,0.15f,0.9f), 5f);
        return b.mesh();
    }

    /** Compatibilité aperçu/tests : scène complète concaténée. */
    public static float[] buildScene(List<Entity> entities, List<Pet> pets,
                                     float avatarX, float avatarZ, float targetX, float targetZ,
                                     int selectedUid, int theme, int quality, int weather) {
        return buildScene(entities, pets, avatarX, avatarZ, targetX, targetZ,
                selectedUid, theme, quality, weather, 3, 0);
    }
    public static float[] buildScene(List<Entity> entities, List<Pet> pets,
                                     float avatarX, float avatarZ, float targetX, float targetZ,
                                     int selectedUid, int theme, int quality, int weather,
                                     int districts, int islandRing) {
        Mesh st = buildStatic(entities, selectedUid, theme, quality, weather, districts, islandRing);
        Mesh dyn = buildDynamic(pets, theme, quality);
        float[] out = new float[st.data.length + dyn.data.length];
        System.arraycopy(st.data, 0, out, 0, st.data.length);
        System.arraycopy(dyn.data, 0, out, st.data.length, dyn.data.length);
        float ay = terrainHeight(avatarX, avatarZ, theme);
        for (int k = st.data.length; k < out.length; k += STRIDE) {
            out[k] += avatarX; out[k+1] += ay; out[k+2] += avatarZ;
        }
        return out;
    }

    /** Collision douce : repousse hors des cercles bâtiments/habitats/tours. */
    public static float[] collide(float x,float z,List<Entity> entities){
        return collide(x, z, entities, 0);
    }
    public static float[] collide(float x,float z,List<Entity> entities,int islandRing){
        float lim = 36f + Math.max(0, Math.min(6, islandRing)) * 4.5f;
        x=Math.max(-lim,Math.min(lim,x)); z=Math.max(-(lim-2),Math.min(lim-2,z));
        for(int pass=0;pass<3;pass++)for(Entity e:entities){
            if("decor".equals(e.kind)&&!e.item.contains("arbre"))continue;
            double dx=x-e.x,dz=z-e.z,d=Math.hypot(dx,dz),min=e.radius()*0.82+0.55;
            if(d<min){
                if(d<0.001){dx=1;dz=0;d=1;}
                x=e.x+(float)(dx/d*min); z=e.z+(float)(dz/d*min);
            }
        }
        return new float[]{Math.max(-lim,Math.min(lim,x)),Math.max(-(lim-2),Math.min(lim-2,z))};
    }

    public static int triangleCount(float[] mesh){return mesh.length/(STRIDE*3);}
    public static boolean finite(float[] mesh){
        for(float f:mesh)if(Float.isNaN(f)||Float.isInfinite(f))return false;
        return mesh.length%(STRIDE*3)==0;
    }
}
