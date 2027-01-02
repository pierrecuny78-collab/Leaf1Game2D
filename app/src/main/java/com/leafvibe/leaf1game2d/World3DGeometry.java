package com.leafvibe.leaf1game2d;

import java.util.ArrayList;
import java.util.List;

/**
 * Leaf of Legend — sol 3D du royaume + modèles 47, sans Android.
 * 47.0 : bâtiments, habitats, tours, décors et arbres sont de vrais
 * modèles 3D détaillés Models47 posés au sol (fondation y=terrain,
 * empreinte, ombre de contact, chemin), intégrés au mesh statique ;
 * pets 3D animés dans le mesh dynamique de World3DView. Plus aucun
 * sprite billboard bâtiment/pet dans le royaume. Mesh statique en
 * chunks quadrants cullables ; aucun rebuild sur geste.
 * Sommets : x,y,z, nx,ny,nz, r,g,b,a, part.
 */
public final class World3DGeometry {
    public static final int STRIDE = 11;
    private World3DGeometry() {}

    public static final class Entity {
        public int uid, level = 1, element = 2, seed = 1, rot = 0;
        // 47 pets 3D / récolte prête / dégâts (additif, défauts sûrs).
        public int plan = 0, stage = 0; public boolean shiny = false, ready = false;
        public int visual = -1; // 49 visual_index canonique (artwork IA)
        public float hpFrac = 1f;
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
        public int visual = -1; // 49 visual_index canonique (artwork IA)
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

    /** 29.0 sprite détouré à dessiner en billboard (voir World3DView).
     *  group : 0 = raid25/buildings, 1 = raid25/pets_hd, 2 = raid25/cards.
     *  (x,y,z) = base au sol, w/h en unités monde, phase = rebond pets. */
    public static final class Sprite {
        public int group, art;
        public float x, y, z, w, h, phase, bob;
        public boolean flip;
        // 49 pet IA turnaround : group=4, art=Turn49.key, heading = direction
        // du pet (sin,cos), key = identité stable pour l'hystérésis de vue.
        public float heading = 0f;
        public int key = -1;
        public boolean shiny = false, flying = false;
        // 50 facettes IA : group=5 bâtiments 4 vues, 6 décor, 7 poses pets.
        public int pose = -1; // groupe 7 : 0 attaque 1 joie 2 sommeil 3 repas
        public float tintR = 1f, tintG = 1f, tintB = 1f; // shiny/variante
    }

    // 50 réglages facettes (posés par MainActivity depuis v50/prefs).
    public static volatile boolean buildingIA50 = true;
    public static volatile int decorDensity50 = 2; // 0 aucune 1 moitié 2 plein
    public static volatile boolean night50 = false;
    public static volatile int variantVisual50 = -1, variantPalette50 = 0;
    public static volatile boolean shadows50 = true;

    /** 50 décor IA selon l'item placé (index Facet50.DECOR_NAMES). */
    public static int decorIndex50(String item) {
        String it = item == null ? "" : item.toLowerCase(java.util.Locale.ROOT);
        if (it.contains("sakura") || it.contains("cerisier")) return 2;
        if (it.contains("palm") || it.contains("cocotier")) return 3;
        if (it.contains("pin") || it.contains("sapin")) return 1;
        if (it.contains("arbre") || it.contains("tree")) return 0;
        if (it.contains("cristal") && (it.contains("or") || it.contains("gold"))) return 6;
        if (it.contains("cristal") || it.contains("crystal")) return 5;
        if (it.contains("rocher") || it.contains("rock") || it.contains("pierre")
                || it.contains("ruine")) return 4;
        if (it.contains("fleur") || it.contains("flower")) return 7;
        if (it.contains("cloture") || it.contains("fence") || it.contains("barriere")) return 8;
        if (it.contains("lampe") || it.contains("lamp") || it.contains("lanterne")) return 9;
        if (it.contains("fontaine") || it.contains("fountain")) return 10;
        if (it.contains("pont") || it.contains("bridge")) return 11;
        if (it.contains("champignon") || it.contains("mushroom")) return 12;
        if (it.contains("statue")) return 13;
        if (it.contains("arche") || it.contains("arch") || it.contains("portail")) return 14;
        if (it.contains("puits") || it.contains("well")) return 15;
        if (it.contains("nid") || it.contains("phare")) return 9;
        return -1;
    }

    /** 49 placement d'un pet du royaume (suiveur, habitat, errant, boss) :
     *  source unique partagée par le modèle procédural 48 (buildDyn47) et
     *  le sprite IA turnaround 49 (fillSprites) — même position, même
     *  direction, même échelle, seul le dessin change. */
    public static final class PetPlace {
        public float x, z, heading, scale, phase;
        public int visual, stage, plan, element, seed, key;
        public boolean shiny, flying, follower;
    }

    public static java.util.List<PetPlace> petPlacements(
            List<Entity> entities, List<Pet> followers,
            float avatarX, float avatarZ, float time, boolean calm, int quality) {
        java.util.List<PetPlace> out = new ArrayList<>();
        int maxPets = quality == 0 ? 4 : quality == 1 ? 6 : 8;
        int n = Math.min(maxPets, followers == null ? 0 : followers.size());
        for (int i = 0; i < n; i++) {
            Pet pet = followers.get(i);
            double a = i * 2.399963 + 2.6 + Math.sin(time * 0.35f + i * 1.7f) * 0.35f;
            PetPlace pl = new PetPlace();
            pl.x = avatarX + (float) Math.cos(a) * (3.0f + (i % 3) * 1.3f);
            pl.z = avatarZ + (float) Math.sin(a) * (2.6f + (i % 2) * 1.2f);
            pl.heading = (float) (a + Math.PI / 2);
            pl.scale = (1.05f + pet.stage * 0.11f) * (pet.shiny ? 1.08f : 1f);
            pl.phase = i * 1.3f;
            pl.visual = pet.visual >= 0 ? pet.visual : pet.seed;
            pl.stage = pet.stage; pl.plan = pet.plan; pl.element = pet.element;
            pl.seed = pet.seed; pl.shiny = pet.shiny; pl.flying = pet.flying;
            pl.follower = true; pl.key = 1000 + i;
            out.add(pl);
        }
        if (entities != null) for (Entity e : entities) {
            if (!"pet16".equals(e.kind) && !"pet47".equals(e.kind)
                    && !"boss16".equals(e.kind)) continue;
            float ph = e.seed * 0.37f;
            PetPlace pl = new PetPlace();
            pl.x = calm ? e.x : e.x + (float) Math.sin(time * 0.45f + ph) * 1.1f;
            pl.z = calm ? e.z : e.z + (float) Math.cos(time * 0.38f + ph) * 0.9f;
            pl.heading = (float) Math.atan2(Math.cos(time * 0.45f + ph),
                    -Math.sin(time * 0.38f + ph));
            pl.scale = "boss16".equals(e.kind) ? 2.7f
                    : 0.95f + Math.max(0, e.stage) * 0.09f;
            pl.phase = ph;
            pl.visual = e.visual >= 0 ? e.visual : e.seed;
            pl.stage = Math.max(0, e.stage); pl.plan = e.plan;
            pl.element = e.element; pl.seed = e.seed; pl.shiny = e.shiny;
            pl.flying = false; pl.follower = false; pl.key = 2000 + e.uid;
            out.add(pl);
        }
        return out;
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

    /** 47 concatène un modèle Models47 (même stride 11) au builder. */
    static void append47(Builder b, float[] model) {
        if (model == null) return;
        for (float f : model) b.push(f);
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
            // 29.0 parcelles : socle + ombre plats ; le bâtiment est un sprite
            // détouré ajouté par fillSprites aux mêmes coordonnées.
            int parcels = quality == 0 ? 2 : 3;
            for (int i = 0; i < parcels; i++) {
                double pa = i * 2.4 + d;
                float px = cx + (float) Math.cos(pa) * 4.2f, pz = cz + (float) Math.sin(pa) * 3.4f;
                shadow(b, px, pz, 2.6f, theme);
                disc(b, px, terrainHeight(px, pz, theme) + 0.09f, pz, 2.9f, 2.2f,
                        cola(accent[0], accent[1], accent[2], 0.30f), 0, 16);
            }
            for (int i = 0; i < 4; i++) {
                double pa = i * Math.PI / 2 + 0.4;
                float px = cx + (float) Math.cos(pa) * 6.6f, pz = cz + (float) Math.sin(pa) * 5.4f;
                disc(b, px, terrainHeight(px, pz, theme) + 0.07f, pz, 0.55f, 0.42f,
                        cola(CANDY[(d+i)%6][0], CANDY[(d+i)%6][1], CANDY[(d+i)%6][2], 0.85f), 5f, 10);
            }
            if (quality > 0) particles(b, cx, y + 2.2f, cz, accent, 8, 4.5f, 7000 + d * 131);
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
                // 29.0 : pont/maison/arbre deviennent allée plate + socle ;
                // maison et nid sont des sprites (fillSprites, mêmes coords).
                if (i % 3 == 0) {
                    float ix = (float) Math.cos(a) * (radius - 5f), iz = (float) Math.sin(a) * (radius - 5f) * 0.92f;
                    for (int k = 0; k <= 4; k++) {
                        float t = k / 4f, bx = ix + (x - ix) * t, bz = iz + (z - iz) * t;
                        disc(b, bx, terrainHeight(bx, bz, theme) + 0.09f, bz, 1.15f, 0.8f,
                                mix(WOOD, CREAM, 0.35f), 0, 9);
                    }
                } else {
                    shadow(b, x, z, 2.0f, theme);
                    disc(b, x, y + 0.10f, z, 2.3f, 1.8f,
                            cola(CANDY[(theme + r + i) % 6][0], CANDY[(theme + r + i) % 6][1],
                                 CANDY[(theme + r + i) % 6][2], 0.35f), 0, 14);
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
            float n=0.5f+0.5f*(float)Math.sin((x0+z0)*0.16+theme)*0.5f
                    +0.25f*(float)Math.cos((x0-z0)*0.11-theme);
            // 41 prairie continue simple, aucun damier.
            float[] grass = mix(col(0.43f,0.82f,0.42f), col(0.56f,0.89f,0.47f), Math.max(0f,Math.min(1f,n)));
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
        for(int i=0;i<12;i++){double a=i*Math.PI/6;
            disc(b,(float)Math.cos(a)*5.85f,cy+0.20f,(float)Math.sin(a)*4.9f,0.42f,0.42f,i%2==0?GOLD:ELEMENT[(theme+i)%10],5f,10);}
        // 29.0 : ni nuages-sphères, ni soleil-boule, ni îles-cônes.
        particles(b,0,cy+1.6f,0,GOLD,q==0?10:28,9f,4242);
        particles(b,0,cy+2.2f,0,col(0.55f,1f,0.72f),q==0?8:22,12f,777);
        // 15.1 fleurs, touffes et pierres de chemin bornées par qualité.
        // 41 aucun disque décoratif préplacé : seuls tes placements comptent.
        // Nature + entités en chunks quadrants (culling distance).
        int nature = (q == 0 ? 5 : q == 1 ? 11 : 12)
                * (decorDensity50 <= 0 ? 0 : decorDensity50 == 1 ? 1 : 2) / 2;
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
                // 50 nature IA détourée (fillSprites mêmes coords) ; repli
                // 47 arbre/rocher 3D si bâtiments procéduraux choisis.
                if (!buildingIA50) {
                    float y = terrainHeight(x, z, theme);
                    append47(b, Models47.decor(i % 4 == 3 ? "rocher" : "arbre", theme,
                            x, y, z, hash(i * 91 + theme) * 6.28f, 0.9f + hash(i * 57) * 0.5f, q));
                } else if (shadows50) {
                    shadow(b, x, z, 1.1f, theme);
                }
            }
            for (Entity e : entities) {
                if ((e.x < 0) != (qx < 0) || (e.z < 0) != (qz < 0)) continue;
                entityGround(b, e, theme, e.uid == selectedUid);
            }
            // 41 aucun quartier géométrique.
            // Dresseurs simulés : ombre au sol, sprite héros via fillSprites.
            for (int i = 0; i < 5; i++) {
                float a=i*1.27f+theme;
                float x=(float)Math.cos(a)*10.5f, z=(float)Math.sin(a)*9f;
                if ((x < 0) == (qx < 0) && (z < 0) == (qz < 0)) shadow(b, x, z, 0.85f, theme);
            }
        }
        // 47 modèles 3D bâtiments/habitats/tours/décors, base au terrain.
        for (Entity e : entities) {
            if ("pet16".equals(e.kind) || "boss16".equals(e.kind)
                    || "pet47".equals(e.kind)) continue; // pets = dynamique animé
            // 50 bâtiment IA facettes (sprite 4 vues fillSprites) : le
            // modèle procédural 47 ne reste que si l'asset IA est inconnu
            // ou si Pierre a choisi le repli procédural.
            boolean ia50 = buildingIA50 && (Facet50.buildingIndex(e.item) >= 0
                    || decorIndex50(e.item) >= 0);
            if (ia50) continue;
            b.mark(e.x, e.z);
            float y = terrainHeight(e.x, e.z, theme);
            float sc = "habitat".equals(e.kind) ? 1.25f
                    : "tower".equals(e.kind) ? 1.05f
                    : "decor".equals(e.kind) ? 0.8f : 1.12f;
            append47(b, Models47.building(e.item, e.kind, e.element,
                    Math.max(0, e.level), e.x, y, e.z,
                    e.rot * (float) (Math.PI / 2), sc, q, e.ready, e.hpFrac));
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


    /** 29.0 sol sous une entité : ombre de contact + socle teinté élément +
     *  anneau de sélection. Le bâtiment/pet lui-même est un sprite détouré. */
    private static void entityGround(Builder b, Entity e, int theme, boolean selected) {
        float y = terrainHeight(e.x, e.z, theme);
        float r = e.radius();
        if ("pet16".equals(e.kind) || "boss16".equals(e.kind)) {
            float pr = "boss16".equals(e.kind) ? 3.6f : 1.5f;
            disc(b, e.x + 0.25f, y + 0.06f, e.z + 0.2f, pr * 1.15f, pr * 0.72f, cola(0, 0, 0, 0.30f), 0, 16);
            float[] ac = ELEMENT[e.element % 10];
            disc(b, e.x, y + 0.09f, e.z, pr, pr * 0.66f, cola(ac[0], ac[1], ac[2], 0.30f), 5f, 16);
            if ("boss16".equals(e.kind))
                disc(b, e.x, y + 0.12f, e.z, pr * 1.25f, pr * 0.82f, cola(0.9f, 0.2f, 0.25f, 0.20f), 5f, 20);
            return;
        }
        shadow(b, e.x, e.z, r * 1.12f, theme);
        float[] ac = ELEMENT[e.element % 10];
        disc(b, e.x, y + 0.08f, e.z, r * 1.18f, r * 0.88f,
                cola(ac[0], ac[1], ac[2], "habitat".equals(e.kind) ? 0.34f : 0.24f), 0, 20);
        disc(b, e.x, y + 0.11f, e.z, r * 0.92f, r * 0.68f,
                mix(CREAM, ac, 0.30f), 0, 18);
        if (selected) {
            disc(b, e.x, y + 0.14f, e.z, r * 1.45f, r * 1.08f, cola(1f, 0.85f, 0.2f, 0.34f), 5f, 24);
            // 47 portée de la tour sélectionnée, lisible au sol.
            if ("tower".equals(e.kind) || e.item.contains("tour")) {
                float range = 6f + Math.min(6f, Math.max(0, e.level) / 2f);
                disc(b, e.x, y + 0.10f, e.z, range, range * 0.78f,
                        cola(1f, 0.45f, 0.25f, 0.13f), 5f, 28);
            }
        }
    }

    /** 29.0 place centrale au sol : parterres et pastilles, aucun volume. */
    private static void plazaGround(Builder b, int theme, int q) {
        float cy = terrainHeight(0, 0, theme);
        disc(b, 0, cy + 0.24f, 0, 1.7f, 1.4f, cola(0.25f, 0.85f, 1f, 0.75f), 6f, 18);
        int posts = q == 0 ? 4 : 8;
        for (int i = 0; i < posts; i++) {
            double a = i * Math.PI * 2 / posts + 0.39;
            float x = (float) Math.cos(a) * 8.6f, z = (float) Math.sin(a) * 7.3f;
            float y = terrainHeight(x, z, theme);
            disc(b, x, y + 0.07f, z, 0.55f, 0.44f,
                    cola(CANDY[i % 6][0], CANDY[i % 6][1], CANDY[i % 6][2], 0.9f), 5f, 10);
        }
        float[][] beds = {{-4.6f, 6.9f}, {4.6f, 6.9f}, {-4.6f, -6.9f}, {4.6f, -6.9f}};
        for (int i = 0; i < beds.length; i++) {
            float x = beds[i][0], z = beds[i][1], y = terrainHeight(x, z, theme);
            disc(b, x, y + 0.07f, z, 1.5f, 1.05f, mix(LEAF, CANDY[(theme + i) % 6], 0.30f), 0, 12);
            disc(b, x, y + 0.10f, z, 0.85f, 0.6f, mix(CREAM, CANDY[(theme + i + 3) % 6], 0.5f), 0, 10);
        }
        if (q > 0) particles(b, 0, cy + 1.8f, 0, col(0.45f, 0.85f, 1f), 14, 2.2f, 31337);
    }

    /** 29.0 compartiments au sol par quadrant : arcs de pastilles et
     *  parterres plats qui lisent les quartiers sans mur géométrique. */
    private static void quadrantGround(Builder b, int theme, int q, float qx, float qz) {
        int segN = q == 0 ? 7 : 10;
        for (int i = 0; i <= segN; i++) {
            double a = Math.atan2(qz, qx) - 0.72 + i * 1.44 / segN;
            float x = (float) Math.cos(a) * 21.5f, z = (float) Math.sin(a) * 18.5f;
            float y = terrainHeight(x, z, theme);
            disc(b, x, y + 0.06f, z, 0.85f, 0.62f,
                    cola(CANDY[(theme + i) % 6][0], CANDY[(theme + i) % 6][1],
                         CANDY[(theme + i) % 6][2], 0.55f), 0, 9);
        }
        for (int i = 0; i < 4; i++) {
            float x = qx * (0.55f + 0.28f * hash(theme * 13 + i * 7 + (qx > 0 ? 3 : 0)));
            float z = qz * (0.55f + 0.28f * hash(theme * 29 + i * 11 + (qz > 0 ? 5 : 0)));
            float y = terrainHeight(x, z, theme);
            disc(b, x, y + 0.06f, z, 1.6f, 1.15f, mix(LEAF, CANDY[(theme + i + 1) % 6], 0.25f), 0, 11);
        }
    }

    // ---------- 29.0 sprites détourés (buildings / pets_hd / cards) ----------
    private static Sprite nextSprite(List<Sprite> out, int idx) {
        while (out.size() <= idx) out.add(new Sprite());
        return out.get(idx);
    }
    private static int put(List<Sprite> out, int idx, int group, int art,
                           float x, float y, float z, float w, float h,
                           float phase, float bob, boolean flip) {
        Sprite sp = nextSprite(out, idx);
        sp.group = group; sp.art = art; sp.x = x; sp.y = y; sp.z = z;
        sp.w = w; sp.h = h; sp.phase = phase; sp.bob = bob; sp.flip = flip;
        return idx + 1;
    }
    /** Art raid25/buildings (0..11) selon le rôle réel du bâtiment. */
    private static int buildingArt(Entity e) {
        String it = e.item == null ? "" : e.item;
        if ("tower".equals(e.kind) || it.contains("tour")) return 1;
        if ("habitat".equals(e.kind) || it.contains("habitat") || it.contains("nid")) return 5;
        if (it.contains("chateau") || it.contains("hotel")) return 0;
        if (it.contains("mine") || it.contains("cristal")) return 3;
        if (it.contains("caserne")) return 4;
        if (it.contains("forge")) return 6;
        if (it.contains("magasin") || it.contains("boutique") || it.contains("entrepot")) return 7;
        if (it.contains("mur") || it.contains("porte")) return 8;
        if (it.contains("ferme")) return 10;
        if (it.contains("biblio") || it.contains("musee") || it.contains("laboratoire")) return 11;
        if (it.contains("arene") || it.contains("autel")) return 12;
        if (it.contains("guilde")) return 13;
        if (it.contains("fontaine")) return 14;
        if (it.contains("portail")) return 15;
        if (it.contains("arbre") || "decor".equals(e.kind)) return 14;
        return Math.floorMod(e.seed, 16);
    }
    // 39 art pet = visual_index + 64*palier (simple/détaillé/titan).
    private static int petArt(int visualIndex, int stage) {
        int tier = stage <= 2 ? 0 : stage <= 5 ? 1 : 2;
        return Math.floorMod(visualIndex, 64) + tier * 64;
    }

    /**
     * Remplit (en réutilisant les objets) la liste des sprites détourés du
     * royaume aux emplacements exacts : entités placées, districts, anneaux
     * d'expansion, dresseurs, avatar et pets suiveurs. Appelé chaque frame
     * par la vue (positions avatar/suiveurs), tri profondeur côté vue.
     */
    public static void fillSprites(List<Sprite> out, List<Entity> entities,
                                   List<Pet> followers, float avatarX, float avatarZ,
                                   int theme, int quality, int districtsUnlocked,
                                   int islandRing) {
        fillSprites(out, entities, followers, avatarX, avatarZ, theme, quality,
                districtsUnlocked, islandRing, 0f, false, false);
    }

    /** 49 : marqueur joueur + (mode IA) pets turnaround détourés posés au
     *  sol, vue choisie côté vue selon l'angle caméra/direction du pet. */
    public static void fillSprites(List<Sprite> out, List<Entity> entities,
                                   List<Pet> followers, float avatarX, float avatarZ,
                                   int theme, int quality, int districtsUnlocked,
                                   int islandRing, float time, boolean calm,
                                   boolean petModeIA) {
        int idx = 0;
        // 47 bâtiments/décors = modèles 3D (statique + dynamique).
        // Seul le marqueur joueur reste un effet détouré au sol.
        idx = put(out, idx, 3, 15, avatarX, terrainHeight(avatarX, avatarZ, theme), avatarZ,
                3.7f, 3.7f, 0f, 0.12f, false);
        if (petModeIA) {
            for (PetPlace pl : petPlacements(entities, followers, avatarX, avatarZ,
                    time, calm, quality)) {
                float y = terrainHeight(pl.x, pl.z, theme);
                float h = 2.05f * pl.scale;
                float w = h * (Turn49.CELL_W / (float) Turn49.CELL_H);
                Sprite sp = nextSprite(out, idx);
                // 50 poses IA : sommeil la nuit au repos, joie périodique,
                // sinon turnaround 8 vues. Même design, pieds alignés.
                int pose = Facet50.kingdomPose(night50, pl.follower, time,
                        pl.phase, calm);
                sp.group = pose >= 0 ? 7 : 4; sp.pose = pose;
                sp.art = Turn49.key(pl.visual, pl.stage);
                sp.x = pl.x; sp.y = y; sp.z = pl.z; sp.w = w; sp.h = h;
                sp.phase = pl.phase; sp.bob = pl.flying ? 0.30f : 0.05f;
                sp.flip = false; sp.heading = pl.heading; sp.key = pl.key;
                sp.shiny = pl.shiny; sp.flying = pl.flying;
                // 50 shiny doré visible + variante créée (palette) au royaume.
                float[] tint = pl.shiny ? Facet50.shinyTint()
                        : (variantVisual50 >= 0
                            && Math.floorMod(pl.visual, 64) == Math.floorMod(variantVisual50, 64)
                            ? Facet50.paletteTint(variantPalette50)
                            : new float[]{1f, 1f, 1f, 1f});
                sp.tintR = tint[0]; sp.tintG = tint[1]; sp.tintB = tint[2];
                idx++;
            }
        }
        if (buildingIA50) {
            // 50 bâtiments/habitats/tours IA 4 vues, base au sol, vue selon
            // caméra (groupe 5) ; décor placé IA (groupe 6).
            if (entities != null) for (Entity e : entities) {
                if ("pet16".equals(e.kind) || "pet47".equals(e.kind)
                        || "boss16".equals(e.kind)) continue;
                int bi = Facet50.buildingIndex(e.item);
                int di = bi < 0 ? decorIndex50(e.item) : -1;
                if (bi < 0 && di < 0) continue; // repli procédural statique
                float y = terrainHeight(e.x, e.z, theme);
                float h = "habitat".equals(e.kind) ? 5.4f
                        : "tower".equals(e.kind) ? 6.2f
                        : "decor".equals(e.kind) ? 2.9f
                        : 4.4f + tier(Math.max(0, e.level)) * 0.55f;
                Sprite sp = nextSprite(out, idx);
                sp.group = bi >= 0 ? 5 : 6; sp.art = bi >= 0 ? bi : di;
                sp.pose = -1;
                sp.x = e.x; sp.y = y; sp.z = e.z;
                sp.h = h; sp.w = h * (Facet50.CELL_W / (float) Facet50.CELL_H);
                sp.phase = e.seed * 0.01f; sp.bob = 0f; sp.flip = false;
                sp.heading = e.rot * (float) (Math.PI / 2);
                sp.key = 5000 + e.uid; sp.shiny = false; sp.flying = false;
                // Dégâts visibles : assombrissement proportionnel aux PV.
                float dmg = 0.45f + 0.55f * Math.max(0f, Math.min(1f, e.hpFrac));
                sp.tintR = dmg; sp.tintG = dmg; sp.tintB = dmg;
                idx++;
            }
            // 50 nature IA aux mêmes positions déterministes que buildStatic.
            int q = Math.max(0, Math.min(2, quality));
            int nature = (q == 0 ? 5 : q == 1 ? 11 : 12)
                    * (decorDensity50 <= 0 ? 0 : decorDensity50 == 1 ? 1 : 2) / 2;
            int[] natureArt = {0, 1, 2, 4, 0, 7, 3, 5, 0, 12, 2, 4};
            for (int quad = 0; quad < 4; quad++) {
              float qx = (quad % 2 == 0) ? -16 : 16, qz = (quad < 2) ? -14 : 14;
              for (int i = 0; i < nature; i++) {
                float a = hash(theme * 977 + i * 37) * 6.283f;
                float r = 13f + hash(theme * 571 + i * 53) * 21f;
                float x = (float) Math.cos(a) * r, z = (float) Math.sin(a) * r;
                if ((x < 0) != (qx < 0) || (z < 0) != (qz < 0)) continue;
                boolean blocked = false;
                if (entities != null) for (Entity e : entities)
                    if (Math.hypot(e.x - x, e.z - z) < e.radius() + 1.6f) {
                        blocked = true; break; }
                if (blocked) continue;
                float h = 2.6f + hash(i * 57) * 1.3f;
                Sprite sp = nextSprite(out, idx);
                sp.group = 6; sp.art = natureArt[i % natureArt.length];
                sp.pose = -1; sp.x = x; sp.y = terrainHeight(x, z, theme);
                sp.z = z; sp.h = h;
                sp.w = h * (Facet50.CELL_W / (float) Facet50.CELL_H);
                sp.phase = i; sp.bob = 0f; sp.flip = hash(i * 91 + theme) > 0.5f;
                sp.heading = 0f; sp.key = 9000 + i;
                sp.shiny = false; sp.flying = false;
                sp.tintR = 1f; sp.tintG = 1f; sp.tintB = 1f;
                idx++;
              }
            }
        }
        while (out.size() > idx) out.remove(out.size() - 1);
    }

    /** Mesh DYNAMIQUE local (origine = joueur) : héros + pets bulle suiveurs
     *  en formation flottante. Déplacé par uniform uOffset, jamais reconstruit
     *  pendant le déplacement/zoom. */
    public static Mesh buildDynamic(List<Pet> followers, int theme, int quality) {
        Builder b = newBuilder(quality);
        int q = Math.max(0, Math.min(2, quality));
        int maxPets = q == 0 ? 4 : q == 1 ? 6 : 8;
        // 29.0 : avatar et suiveurs sont des sprites détourés (fillSprites) ;
        // ici seulement leurs ombres de contact et auras au sol, déplacées
        // par uniform uOffset comme avant (aucun rebuild au déplacement).
        disc(b, 0.2f, 0.07f, 0.18f, 1.15f, 0.75f, cola(0, 0, 0, 0.32f), 0, 14);
        disc(b, 0, 0.10f, 0, 1.35f, 0.95f, cola(0.25f, 0.85f, 0.45f, 0.30f), 5f, 16);
        int n = Math.min(maxPets, followers == null ? 0 : followers.size());
        for (int i = 0; i < n; i++) {
            Pet pet = followers.get(i);
            double a = i * 2.399963 + 2.6; // derrière/côtés du joueur
            float ox = (float) Math.cos(a) * (3.0f + (i % 3) * 1.3f);
            float oz = (float) Math.sin(a) * (2.6f + (i % 2) * 1.2f);
            float[] aura = ELEMENT[Math.abs(pet.element) % 10];
            float sh = pet.flying ? 0.6f : 1f;
            disc(b, ox + 0.2f, 0.07f, oz + 0.18f, 1.25f * sh, 0.82f * sh,
                    cola(0, 0, 0, pet.flying ? 0.20f : 0.32f), 0, 14);
            disc(b, ox, 0.10f, oz, 1.45f, 1.05f, cola(aura[0], aura[1], aura[2], 0.30f), 5f, 16);
            disc(b, ox, 0.13f, oz, 0.95f, 0.70f, cola(1f, 0.84f, 0.35f, 0.26f), 5f, 14);
        }
        return b.mesh();
    }

    /** Petit marqueur de destination, dessiné avec offset. */
    public static Mesh buildMarker(int theme) {
        // 29.0 marqueur plat : anneaux au sol, aucun cône dressé.
        Builder b = newBuilder(1);
        disc(b, 0, 0.14f, 0, 1.05f, 1.05f, cola(1f,0.85f,0.2f,0.45f), 5f, 18);
        disc(b, 0, 0.18f, 0, 0.55f, 0.55f, cola(1f,0.75f,0.15f,0.85f), 5f, 14);
        disc(b, 0, 0.22f, 0, 0.22f, 0.22f, cola(1f,0.95f,0.6f,0.95f), 5f, 10);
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
