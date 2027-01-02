package com.leafvibe.leaf1game2d;

import java.util.ArrayList;
import java.util.List;

/**
 * Leaf of Legend 47.0.0 — modèles 3D procéduraux bâtiments / pets / décor.
 * Java pur, aucun Android : compilable avec javac seul, testable hors-ligne.
 *
 * Sommets : x,y,z, nx,ny,nz, r,g,b,a, part (stride 11, comme World3DView).
 * Codes part repris du shader existant : 1=bob y, 3=sway x, 4=particules
 * montantes, 5=glow, 6=eau, 8/9=balancement jambes z. La géométrie de
 * buildingAnimated()/pet() est déjà animée par le temps/phase côté CPU,
 * donc part=0 pour ces pièces (pas de double animation), sauf glow/eau.
 *
 * Ancrage au sol : la base de chaque modèle est exactement à y (fondation
 * depuis y), empreinte au sol à y+0.01, ombre de contact alpha à y+0.02
 * décalée, chemin d'accès devant la porte. Rien ne passe sous y.
 *
 * Style : cel-shading anime saturé, faces ombrées différemment selon leur
 * orientation, contours encre prune sur les arêtes, silhouettes lisibles
 * inspirées des codes visuels des jeux de royaume (Castle Clash, Dragon
 * City, Clash of Lords) mais 100% originales : aucun asset copié, aucune
 * forme géométrique nue (chaque volume a toit/porte/fenêtres/enseigne/
 * accessoires de rôle), pas d'Elvenar.
 *
 * Éléments (ordre réel de engine/src/dragons.cpp kElements) :
 * 0 feu, 1 eau, 2 nature, 3 terre, 4 foudre, 5 glace, 6 lumière,
 * 7 ombre, 8 métal, 9 esprit.
 *
 * Budgets visés (mesurés par tools/Models47Test.java) :
 * bâtiment q0 < 650, q1 < 1200, q2 < 2200 triangles ; pet q1 < 700.
 * Animation des pets : racine seulement (pattes/ailes/queue/bob recalculés
 * dans la géométrie selon walkPhase), pas de rig/squelette.
 */
public final class Models47 {
    private Models47() {}

    public static final int STRIDE = 11;

    // ------------------------------------------------------------------ B
    /** Constructeur de mesh stride 11. col = {r,g,b} ou {r,g,b,a}. */
    public static final class B {
        private float[] data = new float[11 * 3 * 256];
        private int n = 0; // floats utilisés

        public B() {}

        private void push(float v) {
            if (n == data.length) {
                float[] nd = new float[data.length * 2];
                System.arraycopy(data, 0, nd, 0, n);
                data = nd;
            }
            data[n++] = v;
        }

        public void tri(float[] a, float[] b, float[] c, float[] col, float part) {
            float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
            float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len < 1e-9f) { nx = 0; ny = 1; nz = 0; } else { nx /= len; ny /= len; nz /= len; }
            float alpha = col.length > 3 ? col[3] : 1f;
            float[][] pts = {a, b, c};
            for (float[] p : pts) {
                push(p[0]); push(p[1]); push(p[2]);
                push(nx); push(ny); push(nz);
                push(col[0]); push(col[1]); push(col[2]); push(alpha);
                push(part);
            }
        }

        public void quad(float[] a, float[] b, float[] c, float[] d, float[] col, float part) {
            tri(a, b, c, col, part);
            tri(a, c, d, col, part);
        }

        public float[] build() {
            float[] out = new float[n];
            System.arraycopy(data, 0, out, 0, n);
            return out;
        }

        public int triangles() { return n / (STRIDE * 3); }
    }

    // ------------------------------------------------------------ palette
    // Couleurs élémentaires : hex de dragons.cpp, légèrement approfondies
    // pour le cel saturé (glace/lumière/terre sinon trop pâles à l'écran).
    private static final float[][] ELEM = {
        {1.00f, 0.38f, 0.16f}, // 0 feu     #FF7043
        {0.16f, 0.55f, 0.98f}, // 1 eau     #42A5F5
        {0.28f, 0.78f, 0.34f}, // 2 nature  #66BB6A
        {0.72f, 0.46f, 0.26f}, // 3 terre   #A1887F approfondi
        {1.00f, 0.85f, 0.10f}, // 4 foudre  #FFEE58 approfondi
        {0.45f, 0.82f, 1.00f}, // 5 glace   #B3E5FC approfondi
        {1.00f, 0.80f, 0.22f}, // 6 lumière #FFF59D approfondi
        {0.52f, 0.30f, 0.92f}, // 7 ombre   #7E57C2
        {0.62f, 0.72f, 0.80f}, // 8 métal   #B0BEC5
        {0.98f, 0.50f, 0.78f}, // 9 esprit  #F48FB1
    };
    private static final float[][] ELEM2 = {
        {1.00f, 0.79f, 0.16f}, {0.50f, 0.92f, 0.93f}, {0.86f, 0.91f, 0.46f},
        {1.00f, 0.80f, 0.50f}, {1.00f, 0.65f, 0.15f}, {1.00f, 1.00f, 1.00f},
        {1.00f, 0.85f, 0.30f}, {0.27f, 0.16f, 0.63f}, {0.93f, 0.96f, 0.97f},
        {0.81f, 0.58f, 0.85f},
    };

    public static float[] elementColor47(int element) {
        float[] c = ELEM[clamp(element, 0, 9)];
        return new float[]{c[0], c[1], c[2], 1f};
    }

    private static final float[] INK    = {0.16f, 0.10f, 0.28f};
    private static final float[] CREAM  = {1.00f, 0.94f, 0.82f};
    private static final float[] WHITE  = {0.99f, 0.99f, 1.00f};
    private static final float[] WOOD   = {0.62f, 0.40f, 0.22f};
    private static final float[] WOOD_D = {0.42f, 0.26f, 0.14f};
    private static final float[] STONE  = {0.78f, 0.76f, 0.86f};
    private static final float[] STONE_D= {0.55f, 0.52f, 0.68f};
    private static final float[] GOLD   = {1.00f, 0.76f, 0.20f};
    private static final float[] GRASS  = {0.36f, 0.80f, 0.36f};
    private static final float[] GRASS_D= {0.24f, 0.64f, 0.30f};
    private static final float[] DIRT   = {0.85f, 0.66f, 0.42f};
    private static final float[] PATH   = {0.93f, 0.82f, 0.62f};
    private static final float[] LEAF   = {0.22f, 0.72f, 0.32f};
    private static final float[] LEAF_D = {0.13f, 0.54f, 0.26f};
    private static final float[] WATER  = {0.20f, 0.70f, 1.00f};
    private static final float[] GLOW   = {1.00f, 0.86f, 0.42f};
    private static final float[] RED    = {0.92f, 0.22f, 0.20f};
    private static final float[] SHADOW = {0.10f, 0.08f, 0.22f, 0.30f};

    private static int clamp(int v, int lo, int hi) { return v < lo ? lo : (v > hi ? hi : v); }
    private static float clampf(float v, float lo, float hi) { return v < lo ? lo : (v > hi ? hi : v); }

    private static float[] mul(float[] c, float f) {
        float a = c.length > 3 ? c[3] : 1f;
        return new float[]{clampf(c[0] * f, 0, 1), clampf(c[1] * f, 0, 1), clampf(c[2] * f, 0, 1), a};
    }
    private static float[] mix(float[] a, float[] b, float t) {
        float aa = a.length > 3 ? a[3] : 1f, ba = b.length > 3 ? b[3] : 1f;
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t,
                           a[2] + (b[2] - a[2]) * t, aa + (ba - aa) * t};
    }
    private static float[] alpha(float[] c, float a) { return new float[]{c[0], c[1], c[2], a}; }
    private static float hash(int n) {
        int x = n * 1103515245 + 12345; x ^= x >>> 13; x *= 1274126177;
        return ((x >>> 8) & 0xffff) / 65535f;
    }

    // ---------------------------------------------------------------- Pen
    /**
     * Plume en espace local : x droite, y haut depuis le sol (0), z avant
     * (porte/visage vers +z). Transforme vers le monde (rot Y, scale, pos).
     * Ombrage cel intégré : chaque face reçoit un facteur selon son
     * orientation (dessus clair, avant moyen, côtés sombres, arrière foncé).
     */
    private static final class Pen {
        final B b = new B();
        final float ox, oy, oz, cos, sin, s;
        final int q; // qualité 0/1/2

        Pen(float x, float y, float z, float rot, float scale, int quality) {
            ox = x; oy = y; oz = z;
            cos = (float) Math.cos(rot); sin = (float) Math.sin(rot);
            s = scale <= 0 ? 1f : scale;
            q = clamp(quality, 0, 2);
        }

        float[] t(float x, float y, float z) {
            float rx = x * cos + z * sin;
            float rz = -x * sin + z * cos;
            return new float[]{ox + rx * s, oy + y * s, oz + rz * s};
        }
        void tri(float[] a, float[] c, float[] d, float[] col, float part) {
            b.tri(t(a[0], a[1], a[2]), t(c[0], c[1], c[2]), t(d[0], d[1], d[2]), col, part);
        }
        void quad(float[] a, float[] c, float[] d, float[] e, float[] col, float part) {
            b.quad(t(a[0], a[1], a[2]), t(c[0], c[1], c[2]),
                   t(d[0], d[1], d[2]), t(e[0], e[1], e[2]), col, part);
        }
        /** Quad double-face (ailes, drapeaux, feuilles). */
        void quad2(float[] a, float[] c, float[] d, float[] e, float[] col, float part) {
            quad(a, c, d, e, col, part);
            quad(e, d, c, a, mul(col, 0.8f), part);
        }
        void tri2(float[] a, float[] c, float[] d, float[] col, float part) {
            tri(a, c, d, col, part);
            tri(d, c, a, mul(col, 0.8f), part);
        }

        int seg(int base) { return q == 0 ? Math.max(5, base - 3) : (q == 2 ? base + 3 : Math.max(5, base - 1)); }

        /** Boîte cel : dessus clair, avant 1.0, droite .82, gauche .68, arrière .55. */
        void box(float cx, float cy, float cz, float w, float h, float d, float[] col) {
            box(cx, cy, cz, w, h, d, col, false);
        }
        void box(float cx, float cy, float cz, float w, float h, float d, float[] col, boolean bottom) {
            float x0 = cx - w / 2, x1 = cx + w / 2, y0 = cy - h / 2, y1 = cy + h / 2;
            float z0 = cz - d / 2, z1 = cz + d / 2;
            quad(p(x0,y0,z1), p(x1,y0,z1), p(x1,y1,z1), p(x0,y1,z1), col, 0);              // avant
            quad(p(x1,y0,z0), p(x0,y0,z0), p(x0,y1,z0), p(x1,y1,z0), mul(col, 0.55f), 0); // arrière
            quad(p(x1,y0,z1), p(x1,y0,z0), p(x1,y1,z0), p(x1,y1,z1), mul(col, 0.82f), 0); // droite
            quad(p(x0,y0,z0), p(x0,y0,z1), p(x0,y1,z1), p(x0,y1,z0), mul(col, 0.68f), 0); // gauche
            quad(p(x0,y1,z1), p(x1,y1,z1), p(x1,y1,z0), p(x0,y1,z0), mul(col, 1.10f), 0); // dessus
            if (bottom) quad(p(x0,y0,z0), p(x1,y0,z0), p(x1,y0,z1), p(x0,y0,z1), mul(col, 0.45f), 0);
        }

        /** Boîte orientée (yaw/pitch/roll en radians) : poutres, pales, jambes. */
        void boxT(float cx, float cy, float cz, float w, float h, float d,
                  float yaw, float pitch, float roll, float[] col) {
            float[][] c = new float[8][];
            int i = 0;
            for (int sy = -1; sy <= 1; sy += 2)
                for (int sz = -1; sz <= 1; sz += 2)
                    for (int sx = -1; sx <= 1; sx += 2) {
                        float x = sx * w / 2, y = sy * h / 2, z = sz * d / 2;
                        float[] r = rot3(x, y, z, yaw, pitch, roll);
                        c[i++] = p(cx + r[0], cy + r[1], cz + r[2]);
                    }
            // index: sy,sz,sx -> 0:--- 1:--+ 2:-+- 3:-++ 4:+-- 5:+-+ 6:++- 7:+++
            quad(c[2], c[3], c[7], c[6], col, 0);              // avant z+
            quad(c[1], c[0], c[4], c[5], mul(col, 0.55f), 0);  // arrière
            quad(c[3], c[1], c[5], c[7], mul(col, 0.82f), 0);  // droite
            quad(c[0], c[2], c[6], c[4], mul(col, 0.68f), 0);  // gauche
            quad(c[6], c[7], c[5], c[4], mul(col, 1.10f), 0);  // dessus
            quad(c[0], c[1], c[3], c[2], mul(col, 0.45f), 0);  // dessous
        }

        /** Cylindre vertical (r bas / r haut), capuchon haut optionnel. */
        void cyl(float cx, float cy, float cz, float r0, float r1, float h,
                 int seg, float[] col, boolean cap) {
            float y0 = cy - h / 2, y1 = cy + h / 2;
            for (int i = 0; i < seg; i++) {
                double a0 = i * 2 * Math.PI / seg, a1 = (i + 1) * 2 * Math.PI / seg;
                float shade = 0.62f + 0.38f * (float) Math.max(0, Math.cos((a0 + a1) / 2 - 0.6));
                float[] c = mul(col, shade);
                quad(p(cx + (float) Math.cos(a0) * r0, y0, cz + (float) Math.sin(a0) * r0),
                     p(cx + (float) Math.cos(a1) * r0, y0, cz + (float) Math.sin(a1) * r0),
                     p(cx + (float) Math.cos(a1) * r1, y1, cz + (float) Math.sin(a1) * r1),
                     p(cx + (float) Math.cos(a0) * r1, y1, cz + (float) Math.sin(a0) * r1), c, 0);
                if (cap && r1 > 0.01f)
                    tri(p(cx, y1, cz),
                        p(cx + (float) Math.cos(a1) * r1, y1, cz + (float) Math.sin(a1) * r1),
                        p(cx + (float) Math.cos(a0) * r1, y1, cz + (float) Math.sin(a0) * r1),
                        mul(col, 1.10f), 0);
            }
        }

        void cone(float cx, float cy, float cz, float r, float h, int seg, float[] col) {
            float y0 = cy - h / 2, y1 = cy + h / 2;
            for (int i = 0; i < seg; i++) {
                double a0 = i * 2 * Math.PI / seg, a1 = (i + 1) * 2 * Math.PI / seg;
                float shade = 0.62f + 0.38f * (float) Math.max(0, Math.cos((a0 + a1) / 2 - 0.6));
                tri(p(cx + (float) Math.cos(a0) * r, y0, cz + (float) Math.sin(a0) * r),
                    p(cx + (float) Math.cos(a1) * r, y0, cz + (float) Math.sin(a1) * r),
                    p(cx, y1, cz), mul(col, shade), 0);
            }
        }

        /** Sphéroïde facetté bas-poly, ombrage par direction de face. */
        void sphere(float cx, float cy, float cz, float rx, float ry, float rz, float[] col) {
            float r = Math.max(rx, Math.max(ry, rz));
            int lon, lat;
            if (q == 0)      { lon = r < 0.34f ? 5 : 7;  lat = r < 0.34f ? 3 : 4; }
            else if (q == 2) { lon = r < 0.16f ? 6 : (r < 0.34f ? 8 : (r < 0.60f ? 10 : 12));
                               lat = r < 0.34f ? 3 : (r < 0.60f ? 5 : 6); }
            else             { lon = r < 0.16f ? 5 : (r < 0.34f ? 6 : (r < 0.60f ? 7 : 8));
                               lat = r < 0.34f ? 3 : 4; }
            sphere(cx, cy, cz, rx, ry, rz, col, lon, lat, 1f);
        }
        /** latFrac < 1 : dôme (1 = sphère entière, 0.5 = hémisphère haut). */
        void sphere(float cx, float cy, float cz, float rx, float ry, float rz,
                    float[] col, int lon, int lat, float latFrac) {
            for (int j = 0; j < lat; j++) {
                double ph0 = Math.PI * latFrac * j / lat;
                double ph1 = Math.PI * latFrac * (j + 1) / lat;
                for (int i = 0; i < lon; i++) {
                    double th0 = i * 2 * Math.PI / lon, th1 = (i + 1) * 2 * Math.PI / lon;
                    float[] a = sph(cx, cy, cz, rx, ry, rz, th0, ph0);
                    float[] c = sph(cx, cy, cz, rx, ry, rz, th1, ph0);
                    float[] d = sph(cx, cy, cz, rx, ry, rz, th1, ph1);
                    float[] e = sph(cx, cy, cz, rx, ry, rz, th0, ph1);
                    double thm = (th0 + th1) / 2, phm = (ph0 + ph1) / 2;
                    float shade = 0.58f + 0.42f * (float) Math.max(0,
                        Math.sin(phm) * Math.cos(thm - 0.6) * 0.7 + Math.cos(phm) * 0.7);
                    if (j == 0) tri(a, d, e, mul(col, shade), 0);
                    else if (latFrac >= 1f && j == lat - 1) tri(a, c, d, mul(col, shade), 0);
                    else quad(a, c, d, e, mul(col, shade), 0);
                }
            }
        }
        private float[] sph(float cx, float cy, float cz, float rx, float ry, float rz,
                            double th, double ph) {
            return p(cx + (float) (Math.sin(ph) * Math.cos(th)) * rx,
                     cy + (float) Math.cos(ph) * ry,
                     cz + (float) (Math.sin(ph) * Math.sin(th)) * rz);
        }
        void dome(float cx, float cy, float cz, float r, float h, float[] col) {
            sphere(cx, cy, cz, r, h, r, col, seg(11), q == 2 ? 4 : 3, 0.5f);
        }

        /** Disque plat au sol (empreinte, ombre, eau, aura). */
        void disc(float cx, float cy, float cz, float rx, float rz, float[] col, float part) {
            int seg = seg(11);
            for (int i = 0; i < seg; i++) {
                double a0 = i * 2 * Math.PI / seg, a1 = (i + 1) * 2 * Math.PI / seg;
                tri(p(cx, cy, cz),
                    p(cx + (float) Math.cos(a1) * rx, cy, cz + (float) Math.sin(a1) * rz),
                    p(cx + (float) Math.cos(a0) * rx, cy, cz + (float) Math.sin(a0) * rz),
                    col, part);
            }
        }
        void ring(float cx, float cy, float cz, float r0, float r1, float[] col, float part) {
            int seg = seg(13);
            for (int i = 0; i < seg; i++) {
                double a0 = i * 2 * Math.PI / seg, a1 = (i + 1) * 2 * Math.PI / seg;
                quad(p(cx + (float) Math.cos(a0) * r0, cy, cz + (float) Math.sin(a0) * r0),
                     p(cx + (float) Math.cos(a1) * r0, cy, cz + (float) Math.sin(a1) * r0),
                     p(cx + (float) Math.cos(a1) * r1, cy, cz + (float) Math.sin(a1) * r1),
                     p(cx + (float) Math.cos(a0) * r1, cy, cz + (float) Math.sin(a0) * r1),
                     col, part);
            }
        }

        /** Toit en prisme (pignon), faîte le long de z si ridgeZ, sinon x. */
        void roof(float cx, float cy, float cz, float w, float d, float h,
                  float[] roofCol, float[] gableCol, boolean ridgeZ) {
            float x0 = cx - w / 2, x1 = cx + w / 2, z0 = cz - d / 2, z1 = cz + d / 2;
            float yt = cy + h;
            if (ridgeZ) {
                quad(p(x0, cy, z1), p(cx, yt, z1), p(cx, yt, z0), p(x0, cy, z0), mul(roofCol, 0.78f), 0);
                quad(p(cx, yt, z1), p(x1, cy, z1), p(x1, cy, z0), p(cx, yt, z0), roofCol, 0);
                tri(p(x0, cy, z1), p(x1, cy, z1), p(cx, yt, z1), gableCol, 0);
                tri(p(x1, cy, z0), p(x0, cy, z0), p(cx, yt, z0), mul(gableCol, 0.6f), 0);
            } else {
                quad(p(x0, cy, z1), p(x1, cy, z1), p(x1, yt, cz), p(x0, yt, cz), roofCol, 0);
                quad(p(x1, cy, z0), p(x0, cy, z0), p(x0, yt, cz), p(x1, yt, cz), mul(roofCol, 0.6f), 0);
                tri(p(x1, cy, z1), p(x1, cy, z0), p(x1, yt, cz), mul(gableCol, 0.85f), 0);
                tri(p(x0, cy, z0), p(x0, cy, z1), p(x0, yt, cz), mul(gableCol, 0.7f), 0);
            }
            // faîtière encre + gouttières
            if (q > 0) {
                if (ridgeZ) box(cx, yt + 0.03f, cz, 0.14f, 0.10f, d, INK);
                else box(cx, yt + 0.03f, cz, w, 0.10f, 0.14f, INK);
            }
        }

        /** Octaèdre (cristal, gemme). */
        void octa(float cx, float cy, float cz, float r, float h, float[] col, float part) {
            int seg = 6;
            for (int i = 0; i < seg; i++) {
                double a0 = i * 2 * Math.PI / seg, a1 = (i + 1) * 2 * Math.PI / seg;
                float[] p0 = p(cx + (float) Math.cos(a0) * r, cy, cz + (float) Math.sin(a0) * r);
                float[] p1 = p(cx + (float) Math.cos(a1) * r, cy, cz + (float) Math.sin(a1) * r);
                float shade = 0.7f + 0.3f * (float) Math.max(0, Math.cos((a0 + a1) / 2 - 0.6));
                tri(p0, p1, p(cx, cy + h, cz), mul(col, shade), part);
                tri(p1, p0, p(cx, cy - h, cz), mul(col, shade * 0.75f), part);
            }
        }

        /** Anneau vertical face +z (portail), tube carré. */
        void torusZ(float cx, float cy, float cz, float r, float tube, float[] col, float part) {
            int seg = seg(13);
            for (int i = 0; i < seg; i++) {
                double a0 = i * 2 * Math.PI / seg, a1 = (i + 1) * 2 * Math.PI / seg;
                float shade = 0.65f + 0.35f * (float) Math.max(0, Math.sin((a0 + a1) / 2));
                float[] c = mul(col, shade);
                float[] o0 = p(cx + (float) Math.cos(a0) * (r + tube), cy + (float) Math.sin(a0) * (r + tube), cz);
                float[] o1 = p(cx + (float) Math.cos(a1) * (r + tube), cy + (float) Math.sin(a1) * (r + tube), cz);
                float[] i0 = p(cx + (float) Math.cos(a0) * (r - tube), cy + (float) Math.sin(a0) * (r - tube), cz);
                float[] i1 = p(cx + (float) Math.cos(a1) * (r - tube), cy + (float) Math.sin(a1) * (r - tube), cz);
                quad(o0, o1, i1, i0, c, part);
                float[] o0b = p(o0[0], o0[1], cz - tube * 1.6f), o1b = p(o1[0], o1[1], cz - tube * 1.6f);
                quad(o1, o0, o0b, o1b, mul(c, 0.8f), part);
            }
        }

        /** Contours encre : bande diagonale fine sur chaque coin vertical. */
        void inkBox(float cx, float cy, float cz, float w, float h, float d) {
            if (q == 0) return;
            float t = 0.075f, x0 = cx - w / 2, x1 = cx + w / 2;
            float y0 = cy - h / 2, y1 = cy + h / 2, z0 = cz - d / 2, z1 = cz + d / 2;
            float[][] corners = {{x0, z1}, {x1, z1}, {x1, z0}, {x0, z0}};
            for (float[] c : corners) {
                float sx = c[0] < cx ? -1 : 1, sz = c[1] < cz ? -1 : 1;
                quad(p(c[0] - sx * t, y0, c[1] + sz * 0.015f),
                     p(c[0] + sx * 0.015f, y0, c[1] - sz * t),
                     p(c[0] + sx * 0.015f, y1, c[1] - sz * t),
                     p(c[0] - sx * t, y1, c[1] + sz * 0.015f), INK, 0);
            }
        }

        /** Fenêtre lumineuse sur face avant (+z) ou côté (dir 1=droite,2=gauche). */
        void window(float cx, float cy, float cz, float w, float h, int dir, float[] glow) {
            float f = 0.07f;
            if (dir == 0) {
                quad(p(cx - w/2 - f, cy - h/2 - f, cz), p(cx + w/2 + f, cy - h/2 - f, cz),
                     p(cx + w/2 + f, cy + h/2 + f, cz), p(cx - w/2 - f, cy + h/2 + f, cz), WOOD_D, 0);
                quad(p(cx - w/2, cy - h/2, cz + 0.015f), p(cx + w/2, cy - h/2, cz + 0.015f),
                     p(cx + w/2, cy + h/2, cz + 0.015f), p(cx - w/2, cy + h/2, cz + 0.015f), glow, 5);
                if (q > 0) {
                    quad(p(cx - 0.03f, cy - h/2, cz + 0.03f), p(cx + 0.03f, cy - h/2, cz + 0.03f),
                         p(cx + 0.03f, cy + h/2, cz + 0.03f), p(cx - 0.03f, cy + h/2, cz + 0.03f), WOOD_D, 0);
                    quad(p(cx - w/2, cy - 0.03f, cz + 0.03f), p(cx + w/2, cy - 0.03f, cz + 0.03f),
                         p(cx + w/2, cy + 0.03f, cz + 0.03f), p(cx - w/2, cy + 0.03f, cz + 0.03f), WOOD_D, 0);
                }
            } else {
                float sx = dir == 1 ? 1 : -1;
                quad(p(cx, cy - h/2 - f, cz - sx * (w/2 + f)), p(cx, cy - h/2 - f, cz + sx * (w/2 + f)),
                     p(cx, cy + h/2 + f, cz + sx * (w/2 + f)), p(cx, cy + h/2 + f, cz - sx * (w/2 + f)),
                     dir == 1 ? WOOD_D : mul(WOOD_D, 0.8f), 0);
                float gx = cx + sx * 0.015f;
                quad(p(gx, cy - h/2, cz - sx * w/2), p(gx, cy - h/2, cz + sx * w/2),
                     p(gx, cy + h/2, cz + sx * w/2), p(gx, cy + h/2, cz - sx * w/2), glow, 5);
            }
        }

        /** Porte cintrée face avant, marches incluses si steps. */
        void door(float cx, float baseY, float cz, float w, float h, float[] col, boolean steps) {
            float r = w / 2, yTop = baseY + h - r;
            quad(p(cx - r - 0.09f, baseY, cz), p(cx + r + 0.09f, baseY, cz),
                 p(cx + r + 0.09f, yTop + r * 0.4f, cz), p(cx - r - 0.09f, yTop + r * 0.4f, cz), STONE_D, 0);
            quad(p(cx - r, baseY, cz + 0.02f), p(cx + r, baseY, cz + 0.02f),
                 p(cx + r, yTop, cz + 0.02f), p(cx - r, yTop, cz + 0.02f), col, 0);
            int seg = q == 0 ? 5 : 7;
            for (int i = 0; i < seg; i++) {
                double a0 = Math.PI * i / seg, a1 = Math.PI * (i + 1) / seg;
                tri(p(cx, yTop, cz + 0.02f),
                    p(cx + (float) Math.cos(a1) * r, yTop + (float) Math.sin(a1) * r, cz + 0.02f),
                    p(cx + (float) Math.cos(a0) * r, yTop + (float) Math.sin(a0) * r, cz + 0.02f), col, 0);
            }
            if (q > 0) { // planches + poignée dorée
                quad(p(cx - 0.03f, baseY, cz + 0.035f), p(cx + 0.03f, baseY, cz + 0.035f),
                     p(cx + 0.03f, yTop, cz + 0.035f), p(cx - 0.03f, yTop, cz + 0.035f), WOOD_D, 0);
                box(cx + r * 0.55f, baseY + h * 0.45f, cz + 0.06f, 0.11f, 0.11f, 0.08f, GOLD);
            }
            if (steps) {
                box(cx, baseY + 0.09f, cz + 0.30f, w + 0.5f, 0.18f, 0.6f, STONE);
                if (q > 0) box(cx, baseY + 0.045f, cz + 0.62f, w + 0.8f, 0.09f, 0.5f, STONE_D);
            }
        }

        /** Mât + drapeau statique (l'animé est dans buildingAnimated). */
        void flag(float cx, float baseY, float cz, float h, float[] col) {
            cyl(cx, baseY + h / 2, cz, 0.045f, 0.035f, h, 5, WOOD_D, false);
            octa(cx, baseY + h + 0.08f, cz, 0.09f, 0.11f, GOLD, 0);
            float fw = 0.85f, fh = 0.5f, fy = baseY + h - 0.12f;
            tri2(p(cx, fy, cz), p(cx + fw, fy - fh * 0.28f, cz), p(cx, fy - fh, cz), col, 3);
            if (q > 0) tri2(p(cx, fy - fh * 0.30f, cz + 0.012f),
                            p(cx + fw * 0.55f, fy - fh * 0.42f, cz + 0.012f),
                            p(cx, fy - fh * 0.62f, cz + 0.012f), WHITE, 3);
        }

        /** Bannière verticale suspendue (niveau >= 1). */
        void banner(float cx, float topY, float cz, float w, float h, float[] col) {
            quad2(p(cx - w/2, topY, cz), p(cx + w/2, topY, cz),
                  p(cx + w/2, topY - h * 0.82f, cz), p(cx - w/2, topY - h * 0.82f, cz), col, 3);
            tri2(p(cx - w/2, topY - h * 0.82f, cz), p(cx + w/2, topY - h * 0.82f, cz),
                 p(cx, topY - h, cz), col, 3);
            octa(cx, topY - h * 0.38f, cz + 0.03f, w * 0.22f, w * 0.30f, WHITE, 3);
        }

        void chimney(float cx, float baseY, float cz, float h) {
            box(cx, baseY + h / 2, cz, 0.42f, h, 0.42f, mix(RED, STONE, 0.35f));
            box(cx, baseY + h + 0.07f, cz, 0.56f, 0.14f, 0.56f, STONE_D);
            inkBox(cx, baseY + h / 2, cz, 0.42f, h, 0.42f);
        }

        /** Lanterne suspendue / sur poteau, glow part 5. */
        void lantern(float cx, float cy, float cz, float[] glow) {
            box(cx, cy, cz, 0.26f, 0.34f, 0.26f, glow, true);
            cone(cx, cy + 0.26f, cz, 0.26f, 0.2f, 4, INK);
            box(cx, cy - 0.20f, cz, 0.30f, 0.07f, 0.30f, INK);
        }

        float[] p(float x, float y, float z) { return new float[]{x, y, z}; }
    }

    private static float[] rot3(float x, float y, float z, float yaw, float pitch, float roll) {
        float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw);
        float x1 = x * cy + z * sy, z1 = -x * sy + z * cy, y1 = y;
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float y2 = y1 * cp - z1 * sp, z2 = y1 * sp + z1 * cp, x2 = x1;
        float cr = (float) Math.cos(roll), sr = (float) Math.sin(roll);
        return new float[]{x2 * cr - y2 * sr, x2 * sr + y2 * cr, z2};
    }

    // ------------------------------------------------------------- ids 47
    private static final String[] NAMED = {
        "hotel_ville", "murs", "portes", "tours_defense", "caserne",
        "autel_heros", "entrepot_or", "entrepot_nourriture", "laboratoire",
        "musee", "habitat_leaf", "portail_guilde", "ferme", "nurserie",
        "temple", "tour", "portail", "boutique"
    };

    /** Les 38 ids exacts : 18 nommés + habitat_0..9 + tower_0..9. */
    public static String[] buildingIds47() {
        String[] out = new String[38];
        System.arraycopy(NAMED, 0, out, 0, NAMED.length);
        for (int i = 0; i < 10; i++) out[18 + i] = "habitat_" + i;
        for (int i = 0; i < 10; i++) out[28 + i] = "tower_" + i;
        return out;
    }

    /**
     * Famille visuelle d'un id (mapping robuste par contains, jamais
     * d'exception, id null toléré). Les ids raid génériques (citadelle,
     * coffre, mine, autel...) retombent sur la famille la plus proche.
     */
    public static String buildingFamily47(String id) {
        return familyOf(id, null);
    }

    /** Nombre de familles distinctes parmi les 38 ids officiels. */
    public static int buildingFamilyCount47() {
        List<String> seen = new ArrayList<>();
        for (String id : buildingIds47()) {
            String f = buildingFamily47(id);
            if (!seen.contains(f)) seen.add(f);
        }
        return seen.size();
    }

    private static String norm(String s) {
        if (s == null) return "";
        return s.toLowerCase(java.util.Locale.ROOT)
                .replace('é', 'e').replace('è', 'e').replace('ê', 'e')
                .replace('à', 'a').replace('î', 'i').replace('ô', 'o');
    }

    private static String familyOf(String id, String kind) {
        String s = norm(id), k = norm(kind);
        if (s.contains("ferme") || s.contains("farm")) return "farm";
        if (s.contains("habitat")) return "habitat";
        if (s.contains("tower") || s.contains("tour")) return "tower";
        if (s.contains("mur") || s.contains("wall") || s.contains("rempart")) return "wall";
        if (s.contains("porte") || s.contains("gate")) return "gate";
        if (s.contains("hotel") || s.contains("citadelle") || s.contains("mairie")
                || s.contains("chateau") || s.contains("castle")) return "civic";
        if (s.contains("caserne") || s.contains("barrack") || s.contains("forge")
                || s.contains("armurerie")) return "barracks";
        if (s.contains("autel") || s.contains("altar")) return "altar";
        if (s.contains("mine")) return "mine";
        if (s.contains("entrepot_or") || s.contains("coffre") || s.contains("vault")
                || s.contains("tresor") || s.contains("banque")) return "vault";
        if (s.contains("entrepot") || s.contains("grenier") || s.contains("nourriture")
                || s.contains("food") || s.contains("silo")) return "granary";
        if (s.contains("laboratoire") || s.contains("labo") || s.contains("lab")) return "lab";
        if (s.contains("musee") || s.contains("museum")) return "museum";
        if (s.contains("nurserie") || s.contains("nursery") || s.contains("oeuf")
                || s.contains("egg")) return "nursery";
        if (s.contains("temple") || s.contains("eglise") || s.contains("sanctuaire")) return "temple";
        if (s.contains("portail") || s.contains("portal")) return "portal";
        if (s.contains("boutique") || s.contains("shop") || s.contains("marche")
                || s.contains("magasin")) return "shop";
        if (k.contains("habitat")) return "habitat";
        if (k.contains("tower") || k.contains("tour")) return "tower";
        if (k.contains("wall") || k.contains("mur")) return "wall";
        if (k.contains("decor")) return "decor";
        return "civic"; // repli sûr : maison de ville générique reconnaissable
    }

    /** Élément porté par le suffixe habitat_N / tower_N, sinon -1. */
    private static int suffixElement(String id) {
        String s = norm(id);
        for (String pre : new String[]{"habitat_", "tower_"}) {
            if (s.startsWith(pre) && s.length() == pre.length() + 1) {
                char c = s.charAt(pre.length());
                if (c >= '0' && c <= '9') return c - '0';
            }
        }
        return -1;
    }

    /** Palier graphique 0..3 depuis le niveau 0..99 clampé. */
    private static int tierOf(int level) {
        int lv = clamp(level, 0, 99);
        return lv < 3 ? 0 : (lv < 8 ? 1 : (lv < 20 ? 2 : 3));
    }

    // ------------------------------------------------- socle commun sol
    /**
     * Ancrage au sol partagé : empreinte, ombre de contact décalée à
     * y+0.02, fondation depuis y exactement, chemin d'accès + dalles.
     * w/d = emprise du bâtiment ; pathZ = z du bord avant du chemin.
     */
    private static void ground(Pen p, float w, float d, float[] footprint,
                               boolean path, float pathW) {
        p.disc(0, 0.010f, 0, w * 0.66f, d * 0.66f, footprint, 0);
        p.disc(0.38f, 0.020f, 0.30f, w * 0.60f, d * 0.58f, SHADOW, 0);
        if (path) {
            float z0 = d * 0.30f, z1 = d * 0.66f + 1.15f;
            p.quad(p.p(-pathW / 2, 0.015f, z0), p.p(pathW / 2, 0.015f, z0),
                   p.p(pathW / 2, 0.015f, z1), p.p(-pathW / 2, 0.015f, z1), PATH, 0);
            if (p.q > 0) {
                for (int i = 0; i < 3; i++) {
                    float zz = z0 + (z1 - z0) * (0.25f + i * 0.3f);
                    p.box((i % 2 == 0 ? -0.16f : 0.16f) * pathW, 0.035f, zz,
                          pathW * 0.42f, 0.05f, 0.34f, STONE);
                }
            }
        }
    }

    /** Fondation/socle depuis y=0, bordure de palier. Retourne le haut. */
    private static float foundation(Pen p, float w, float d, int tier, float[] trim) {
        p.box(0, 0.18f, 0, w, 0.36f, d, STONE);
        p.box(0, 0.40f, 0, w + 0.16f, 0.10f, d + 0.16f, tier >= 2 ? trim : STONE_D);
        p.inkBox(0, 0.18f, 0, w, 0.36f, d);
        return 0.45f;
    }

    /** Dégâts statiques hpFrac<1 : fissures, poutre tombée, débris, suie. */
    private static void damage(Pen p, float w, float d, float wallTop, float hpFrac, int seed) {
        if (hpFrac >= 0.99f) return;
        float sev = 1f - clampf(hpFrac, 0f, 1f);
        float zf = d / 2 + 0.02f;
        int cracks = 1 + (int) (sev * 3);
        for (int i = 0; i < cracks; i++) {
            float cx = (hash(seed + i * 17) - 0.5f) * w * 0.7f;
            float cy = wallTop * (0.45f + hash(seed + i * 31) * 0.4f);
            float len = Math.min(0.7f + sev * 0.9f, Math.max(0.15f, cy - 0.08f));
            p.quad(p.p(cx - 0.05f, cy, zf), p.p(cx + 0.05f, cy, zf),
                   p.p(cx + 0.28f, cy - len, zf), p.p(cx + 0.18f, cy - len, zf), INK, 0);
            p.quad(p.p(cx + 0.02f, cy - len * 0.5f, zf), p.p(cx + 0.10f, cy - len * 0.5f, zf),
                   p.p(cx - 0.22f, cy - len * 0.85f, zf), p.p(cx - 0.30f, cy - len * 0.85f, zf), INK, 0);
        }
        // suie sous le toit
        p.quad(p.p(-w * 0.3f, wallTop - 0.55f, zf), p.p(w * 0.3f, wallTop - 0.55f, zf),
               p.p(w * 0.22f, wallTop, zf), p.p(-w * 0.22f, wallTop, zf),
               alpha(new float[]{0.12f, 0.10f, 0.14f}, 0.45f + sev * 0.3f), 0);
        // poutre tombée + débris au sol
        p.boxT(w * 0.28f, 0.24f, d / 2 + 0.75f, 1.7f, 0.16f, 0.16f, 0.5f, 0, 0.10f, WOOD_D);
        int debris = 2 + (int) (sev * 4);
        for (int i = 0; i < debris; i++) {
            float dx = (hash(seed + 100 + i * 13) - 0.5f) * w * 1.15f;
            float dz = d / 2 + 0.4f + hash(seed + 200 + i * 7) * 0.9f;
            float r = 0.14f + hash(seed + i) * 0.16f;
            p.sphere(dx, r * 0.64f, dz, r, r * 0.6f, r, i % 2 == 0 ? STONE_D : WOOD_D);
        }
    }

    /** Prêt à récolter/collecter : anneau doré au sol + étincelles glow. */
    private static void readyGlow(Pen p, float w, float d) {
        p.ring(0, 0.030f, 0, Math.max(w, d) * 0.58f, Math.max(w, d) * 0.66f,
               alpha(GOLD, 0.85f), 5);
        for (int i = 0; i < (p.q == 0 ? 3 : 6); i++) {
            double a = i * Math.PI / 4 + 0.4;
            float sx = (float) Math.cos(a) * w * 0.55f, sz = (float) Math.sin(a) * d * 0.55f;
            p.octa(sx, 0.7f + (i % 3) * 0.45f, sz, 0.10f, 0.16f, GLOW, 5);
        }
    }

    // ------------------------------------------------------------ building
    /**
     * Modèle statique complet d'un bâtiment, base exactement à y.
     * id/kind robustes (contains, null toléré), level 0..99 clampé
     * (4 paliers graphiques), hpFrac<1 = dégâts visibles, ready = récolte
     * dorée / anneau de collecte.
     */
    public static float[] building(String id, String kind, int element, int level,
                                   float x, float y, float z, float rot, float scale,
                                   int quality, boolean ready, float hpFrac) {
        Pen p = new Pen(x, y, z, rot, scale, quality);
        String fam = familyOf(id, kind);
        int se = suffixElement(id);
        int el = se >= 0 ? se : clamp(element, 0, 9);
        int tier = tierOf(level);
        int seed = id == null ? 7 : id.hashCode();
        float hp = clampf(hpFrac, 0f, 1f);
        switch (fam) {
            case "farm":     farm(p, tier, ready, hp); break;
            case "habitat":  habitat(p, el, tier, ready, hp, "habitat_leaf".equals(norm(id))); break;
            case "tower":    tower(p, el, tier, ready, hp, seed); break;
            case "wall":     wallSeg(p, tier, hp); break;
            case "gate":     gate(p, tier, hp); break;
            case "barracks": barracks(p, tier, hp, seed); break;
            case "altar":    altar(p, el, tier, ready, hp); break;
            case "vault":    vault(p, tier, ready, hp); break;
            case "granary":  granary(p, tier, ready, hp); break;
            case "lab":      lab(p, tier, hp, seed); break;
            case "museum":   museum(p, tier, hp); break;
            case "nursery":  nursery(p, tier, ready, hp); break;
            case "temple":   temple(p, el, tier, hp); break;
            case "portal":   portal(p, el, tier, ready, hp, norm(id).contains("guilde")); break;
            case "shop":     shop(p, tier, ready, hp, seed); break;
            case "mine":     mine(p, tier, ready, hp); break;
            case "decor":    decorInto(p, id, el); break;
            default:         civic(p, tier, hp, seed); break;
        }
        return p.b.build();
    }

    /** Maison commune / citadelle : beffroi, horloge, drapeau, auvent. */
    private static void civic(Pen p, int tier, float hp, int seed) {
        float w = 4.6f, d = 4.0f, hs = 1f + tier * 0.13f;
        ground(p, w, d, GRASS_D, true, 1.5f);
        float base = foundation(p, w, d, tier, GOLD);
        float wallH = 2.3f * hs;
        float[] wall = mix(CREAM, new float[]{1f, 0.88f, 0.70f}, hash(seed) * 0.5f);
        p.box(0, base + wallH / 2, 0, w - 0.5f, wallH, d - 0.5f, wall);
        p.inkBox(0, base + wallH / 2, 0, w - 0.5f, wallH, d - 0.5f);
        // colombages
        for (float sx : new float[]{-1.85f, -0.95f, 0.95f, 1.85f})
            p.box(sx, base + wallH / 2, (d - 0.5f) / 2 + 0.03f, 0.14f, wallH, 0.06f, WOOD_D);
        p.box(0, base + wallH - 0.10f, (d - 0.5f) / 2 + 0.03f, w - 0.5f, 0.16f, 0.06f, WOOD_D);
        float[] roofCol = hp < 0.99f ? mix(RED, STONE_D, 0.45f) : RED;
        p.roof(0, base + wallH, 0, w - 0.1f, d - 0.1f, 1.35f * hs, roofCol, wall, true);
        // beffroi central
        float tw = 1.25f, th = 2.0f * hs, ty = base + wallH + 0.55f;
        p.box(0, ty + th / 2, 0, tw, th, tw, wall);
        p.inkBox(0, ty + th / 2, 0, tw, th, tw);
        // horloge dorée face avant
        p.sphere(0, ty + th * 0.68f, tw / 2 + 0.02f, 0.36f, 0.36f, 0.07f, GOLD);
        p.box(0, ty + th * 0.68f + 0.10f, tw / 2 + 0.07f, 0.06f, 0.24f, 0.03f, INK);
        p.box(0.09f, ty + th * 0.68f, tw / 2 + 0.07f, 0.20f, 0.06f, 0.03f, INK);
        p.window(0, ty + th * 0.28f, tw / 2 + 0.01f, 0.4f, 0.55f, 0, GLOW);
        float roofY = ty + th;
        p.cone(0, roofY + 0.65f * hs, 0, 1.05f, 1.3f * hs, p.seg(8), mix(RED, GOLD, 0.15f));
        p.flag(0, roofY + 1.25f * hs, 0, 0.95f, new float[]{0.15f, 0.65f, 0.95f});
        p.door(0, base, (d - 0.5f) / 2, 1.05f, 1.7f, WOOD_D, true);
        p.window(-1.45f, base + 1.45f, (d - 0.5f) / 2 + 0.01f, 0.55f, 0.7f, 0, GLOW);
        p.window(1.45f, base + 1.45f, (d - 0.5f) / 2 + 0.01f, 0.55f, 0.7f, 0, GLOW);
        p.window((w - 0.5f) / 2 + 0.01f, base + 1.45f, 0, 0.55f, 0.7f, 1, GLOW);
        p.window(-(w - 0.5f) / 2 - 0.01f, base + 1.45f, 0, 0.55f, 0.7f, 2, GLOW);
        if (tier >= 1) {
            p.banner(-1.45f, base + wallH - 0.15f, (d - 0.5f) / 2 + 0.10f, 0.55f, 1.15f,
                     new float[]{0.15f, 0.65f, 0.95f});
            p.banner(1.45f, base + wallH - 0.15f, (d - 0.5f) / 2 + 0.10f, 0.55f, 1.15f,
                     new float[]{0.15f, 0.65f, 0.95f});
        }
        if (tier >= 2) { // lanternes d'entrée + jardinières
            p.lantern(-0.85f, base + 1.95f, (d - 0.5f) / 2 + 0.28f, GLOW);
            p.lantern(0.85f, base + 1.95f, (d - 0.5f) / 2 + 0.28f, GLOW);
            for (float sx : new float[]{-1.45f, 1.45f}) {
                p.box(sx, base + 0.98f, (d - 0.5f) / 2 + 0.16f, 0.75f, 0.22f, 0.3f, WOOD);
                p.sphere(sx, base + 1.16f, (d - 0.5f) / 2 + 0.16f, 0.36f, 0.20f, 0.20f, LEAF);
            }
        }
        if (tier >= 3) { // girouette dorée + cheminée
            p.chimney(-1.55f, base + wallH + 0.55f, -0.7f, 0.85f);
            p.octa(0, roofY + 1.55f * hs, 0, 0.16f, 0.24f, GOLD, 5);
        }
        damage(p, w - 0.5f, d - 0.5f, base + wallH, hp, seed);
    }

    /**
     * Ferme : grange rouge à toit gambrel, silo, moulin à vent (pales
     * animées dans buildingAnimated), clôtures, rangées de cultures en
     * 3 stades de pousse, abreuvoir, meules/caisses. ready = récolte dorée.
     */
    private static void farm(Pen p, int tier, boolean ready, float hp) {
        float w = 6.6f, d = 5.6f, hs = 1f + tier * 0.10f;
        ground(p, w, d, mix(GRASS, DIRT, 0.35f), true, 1.4f);
        // champ labouré à droite, terre sombre + sillons
        p.box(1.85f, 0.06f, 0.55f, 3.3f, 0.12f, 3.9f, mix(DIRT, WOOD_D, 0.45f));
        int rows = p.q == 0 ? 3 : (p.q == 2 ? 5 : 4);
        int per = p.q == 0 ? 4 : (p.q == 2 ? 6 : 5);
        for (int r = 0; r < rows; r++) {
            float rx = 0.55f + r * (2.6f / Math.max(1, rows - 1));
            p.box(rx, 0.15f, 0.55f, 0.30f, 0.07f, 3.7f, mix(DIRT, WOOD_D, 0.25f));
            for (int i = 0; i < per; i++) {
                float cz = -1.05f + i * (3.2f / Math.max(1, per - 1));
                int stage = (r + i) % 3; // 3 stades de pousse visibles
                float ch = stage == 0 ? 0.22f : (stage == 1 ? 0.48f : 0.78f);
                float[] cc = ready ? mix(GOLD, new float[]{1f, 0.62f, 0.1f}, stage * 0.3f)
                             : stage == 0 ? LEAF_D : (stage == 1 ? LEAF : mix(LEAF, GOLD, 0.45f));
                int cones = p.q == 0 ? 1 : 2;
                for (int k = 0; k < cones; k++) {
                    float ox = (k - (cones - 1) / 2f) * 0.16f;
                    p.cone(rx + ox, 0.18f + ch / 2, cz + (k % 2) * 0.10f - 0.05f,
                           0.17f - stage * 0.02f, ch, p.q == 0 ? 4 : 5, cc);
                }
                if (ready && stage == 2 && p.q == 2)
                    p.octa(rx, 0.30f + ch, cz, 0.09f, 0.14f, GLOW, 5);
            }
        }
        // grange rouge à gauche
        float bx = -1.85f, bw = 2.9f, bd = 3.4f;
        float base = 0.12f;
        p.box(bx, 0.06f, -0.35f, bw + 0.3f, 0.12f, bd + 0.3f, STONE);
        float wallH = 1.9f * hs;
        float[] barn = hp < 0.99f ? mix(RED, STONE_D, 0.4f) : RED;
        p.box(bx, base + wallH / 2, -0.35f, bw, wallH, bd, barn);
        p.inkBox(bx, base + wallH / 2, -0.35f, bw, wallH, bd);
        // toit gambrel : deux pentes par côté (faîte le long de z)
        float ry = base + wallH, rw = bw + 0.45f, rd = bd + 0.45f;
        float[] roofC = mix(WOOD_D, RED, 0.25f);
        float mx = rw * 0.30f, my = ry + 0.62f * hs, ty = ry + 1.05f * hs;
        p.quad(p.p(bx - rw/2, ry, -0.35f + rd/2), p.p(bx - mx, my, -0.35f + rd/2),
               p.p(bx - mx, my, -0.35f - rd/2), p.p(bx - rw/2, ry, -0.35f - rd/2), mul(roofC, 0.78f), 0);
        p.quad(p.p(bx - mx, my, -0.35f + rd/2), p.p(bx, ty, -0.35f + rd/2),
               p.p(bx, ty, -0.35f - rd/2), p.p(bx - mx, my, -0.35f - rd/2), mul(roofC, 0.9f), 0);
        p.quad(p.p(bx, ty, -0.35f + rd/2), p.p(bx + mx, my, -0.35f + rd/2),
               p.p(bx + mx, my, -0.35f - rd/2), p.p(bx, ty, -0.35f - rd/2), roofC, 0);
        p.quad(p.p(bx + mx, my, -0.35f + rd/2), p.p(bx + rw/2, ry, -0.35f + rd/2),
               p.p(bx + rw/2, ry, -0.35f - rd/2), p.p(bx + mx, my, -0.35f - rd/2), mul(roofC, 1.05f), 0);
        // pignon avant + grande porte en X blanche
        p.tri(p.p(bx - bw/2, ry, -0.35f + bd/2), p.p(bx + bw/2, ry, -0.35f + bd/2),
              p.p(bx, ty - 0.12f, -0.35f + bd/2), barn, 0);
        float dz = -0.35f + bd / 2;
        p.box(bx, base + 0.85f, dz + 0.03f, 1.5f, 1.7f, 0.07f, WOOD_D);
        p.boxT(bx, base + 0.85f, dz + 0.09f, 1.85f, 0.13f, 0.04f, 0, 0, 0.72f, WHITE);
        p.boxT(bx, base + 0.85f, dz + 0.09f, 1.85f, 0.13f, 0.04f, 0, 0, -0.72f, WHITE);
        p.box(bx, base + 1.72f, dz + 0.09f, 1.5f, 0.13f, 0.04f, WHITE);
        p.box(bx, base + 0.85f, dz + 0.09f, 0.13f, 1.7f, 0.04f, WHITE);
        p.window(bx, ry + 0.28f, dz + 0.02f, 0.45f, 0.45f, 0, GLOW); // lucarne foin
        p.window(bx - bw/2 - 0.01f, base + 1.25f, -0.35f, 0.5f, 0.6f, 2, GLOW);
        // silo derrière la grange
        float sx = -3.05f, sz = -1.95f, sh = 3.1f * hs;
        p.cyl(sx, sh / 2, sz, 0.62f, 0.62f, sh, p.seg(9), mix(STONE, GOLD, 0.25f), false);
        p.dome(sx, sh, sz, 0.66f, 0.55f, RED);
        for (int i = 1; i <= (p.q == 0 ? 2 : 3); i++)
            p.cyl(sx, sh * i / 4f, sz, 0.65f, 0.65f, 0.07f, p.seg(9), STONE_D, false);
        // moulin à vent (tour + moyeu ; pales dans buildingAnimated)
        float wx = 2.95f, wz = -2.05f, wh = 3.4f * hs;
        p.cyl(wx, wh / 2, wz, 0.55f, 0.38f, wh, p.seg(8), CREAM, false);
        p.cone(wx, wh + 0.35f, wz, 0.62f, 0.7f, p.seg(8), RED);
        p.door(wx, 0.05f, wz + 0.52f, 0.55f, 0.95f, WOOD_D, false);
        p.window(wx, wh * 0.62f, wz + 0.44f, 0.34f, 0.42f, 0, GLOW);
        p.octa(wx, wh - 0.15f, wz + 0.55f, 0.13f, 0.13f, GOLD, 0); // moyeu
        // clôtures autour du champ + portillon
        fence(p, 0.25f, 2.62f, 3.55f, 2.62f);
        fence(p, 3.55f, 2.62f, 3.55f, -1.55f);
        fence(p, -3.45f, 1.85f, -0.55f, 1.85f);
        // abreuvoir, meules, caisses, tonneau
        p.box(-0.55f, 0.22f, 2.15f, 1.15f, 0.44f, 0.55f, WOOD);
        p.box(-0.55f, 0.42f, 2.15f, 1.02f, 0.06f, 0.42f, WATER);
        for (float[] m : new float[][]{{-3.0f, 1.15f}, {-2.35f, 1.45f}}) {
            p.cyl(m[0], 0.30f, m[1], 0.42f, 0.42f, 0.60f, p.seg(8), mix(GOLD, DIRT, 0.3f), true);
            if (p.q == 2) p.cyl(m[0], 0.30f, m[1], 0.45f, 0.45f, 0.08f, p.seg(8), WOOD_D, false);
        }
        p.box(-0.75f, 0.28f, -2.25f, 0.56f, 0.56f, 0.56f, WOOD);
        p.box(-0.72f, 0.80f, -2.28f, 0.46f, 0.46f, 0.46f, mix(WOOD, CREAM, 0.3f));
        p.cyl(0.05f, 0.34f, -2.3f, 0.30f, 0.26f, 0.68f, p.seg(8), WOOD_D, true);
        if (tier >= 1) p.banner(bx + 1.05f, ry - 0.05f, dz + 0.12f, 0.5f, 1.0f, LEAF);
        if (tier >= 2) { // épouvantail + lanternes de clôture
            float ex = 1.85f, ez = 0.55f;
            p.cyl(ex, 0.85f, ez, 0.06f, 0.06f, 1.7f, 5, WOOD_D, false);
            p.box(ex, 1.28f, ez, 1.05f, 0.09f, 0.09f, WOOD_D);
            p.sphere(ex, 1.82f, ez, 0.24f, 0.26f, 0.24f, mix(CREAM, GOLD, 0.4f));
            p.cone(ex, 2.08f, ez, 0.34f, 0.30f, p.seg(7), mix(GOLD, DIRT, 0.35f));
            p.box(ex, 1.05f, ez, 0.52f, 0.62f, 0.30f, new float[]{0.20f, 0.55f, 0.95f});
            if (p.q > 0) {
                p.lantern(0.25f, 0.95f, 2.62f, GLOW);
                p.lantern(3.55f, 0.95f, 2.62f, GLOW);
            }
        }
        if (tier >= 3) p.flag(bx, ty, -0.35f, 0.85f, GOLD);
        if (ready) readyGlow(p, w, d);
        damage(p, bw, bd, ry, hp, 4242);
    }

    private static void fence(Pen p, float x0, float z0, float x1, float z1) {
        float len = (float) Math.hypot(x1 - x0, z1 - z0);
        float mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
        boolean alongX = Math.abs(x1 - x0) >= Math.abs(z1 - z0);
        for (float ry : new float[]{0.52f, 0.28f}) {
            if (alongX) p.box(mx, ry, mz, len, 0.09f, 0.07f, WOOD);
            else p.box(mx, ry, mz, 0.07f, 0.09f, len, WOOD);
        }
        int posts = p.q == 0 ? 2 : Math.max(2, (int) (len / 1.15f) + 1);
        for (int i = 0; i < posts; i++) {
            float t = posts == 1 ? 0 : i / (float) (posts - 1);
            float px = x0 + (x1 - x0) * t, pz = z0 + (z1 - z0) * t;
            p.box(px, 0.36f, pz, 0.13f, 0.72f, 0.13f, WOOD_D);
            if (p.q == 2) p.cone(px, 0.78f, pz, 0.11f, 0.14f, 4, WOOD_D);
        }
    }

    /**
     * Habitat élémentaire : socle-terrasse + abri + décor propre à
     * l'élément (bassin/cascade, caldeira, grand arbre, terrasses,
     * paratonnerres, grotte de glace, terrasse solaire, bois de lune,
     * engrenages, observatoire à orbes). habitat_leaf = grand arbre Leaf.
     */
    private static void habitat(Pen p, int el, int tier, boolean ready, float hp, boolean leaf) {
        float w = 5.8f, d = 5.2f, hs = 1f + tier * 0.10f;
        float[] ec = ELEM[el], ec2 = ELEM2[el];
        float[] groundCol = el == 1 ? mix(GRASS, WATER, 0.3f)
                : el == 0 ? mix(STONE_D, RED, 0.25f)
                : el == 5 ? mix(WHITE, ELEM[5], 0.35f)
                : el == 7 ? mix(GRASS_D, ELEM[7], 0.35f)
                : el == 3 ? mix(DIRT, GRASS, 0.4f)
                : GRASS_D;
        ground(p, w, d, groundCol, true, 1.3f);
        float base = foundation(p, w - 0.9f, d - 0.9f, tier, ec);
        // abri arrière-gauche : hutte à toit élémentaire
        float hx = -1.55f, hz = -1.15f, hw = 2.3f, hd = 2.1f, hh = 1.75f * hs;
        float[] hutWall = el == 5 ? mix(WHITE, ELEM[5], 0.3f)
                : el == 8 ? mix(STONE, ELEM[8], 0.4f) : CREAM;
        p.box(hx, base + hh / 2, hz, hw, hh, hd, hutWall);
        p.inkBox(hx, base + hh / 2, hz, hw, hh, hd);
        float[] roofC = hp < 0.99f ? mix(ec, STONE_D, 0.45f) : ec;
        if (el == 5 || el == 9 || el == 6) p.dome(hx, base + hh, hz, hw * 0.62f, 1.0f * hs, roofC);
        else p.roof(hx, base + hh, hz, hw + 0.45f, hd + 0.45f, 0.95f * hs, roofC, hutWall, true);
        p.door(hx, base, hz + hd / 2, 0.8f, 1.35f, WOOD_D, true);
        p.window(hx - 0.72f, base + 1.15f, hz + hd / 2 + 0.01f, 0.42f, 0.5f, 0, GLOW);
        p.window(hx + hw / 2 + 0.01f, base + 1.15f, hz, 0.42f, 0.5f, 1, GLOW);
        // mangeoire / nid au centre avant
        p.cyl(0.35f, base + 0.22f, 1.35f, 0.55f, 0.42f, 0.44f, p.seg(8), WOOD, false);
        p.disc(0.35f, base + 0.45f, 1.35f, 0.46f, 0.46f, mix(GOLD, DIRT, 0.3f), 0);
        // décor élémentaire à droite / arrière
        float dx = 1.65f, dz = -0.75f;
        switch (el) {
            case 0: { // feu : caldeira + braises + rochers noirs
                p.cyl(dx, 0.55f, dz, 1.25f, 0.95f, 1.1f, p.seg(9), mix(STONE_D, INK, 0.35f), false);
                p.disc(dx, 1.12f, dz, 0.92f, 0.92f, new float[]{1f, 0.45f, 0.08f}, 5);
                p.disc(dx, 1.14f, dz, 0.55f, 0.55f, GLOW, 5);
                for (int i = 0; i < 4; i++) {
                    double a = i * 1.7 + 0.5;
                    p.cone(dx + (float) Math.cos(a) * 1.35f, 0.45f, dz + (float) Math.sin(a) * 1.35f,
                           0.34f, 0.9f, 5, mix(STONE_D, INK, 0.5f));
                }
                p.octa(dx, 1.55f, dz, 0.22f, 0.34f, ec2, 5);
                break;
            }
            case 1: { // eau : bassin + cascade depuis rocher
                p.cyl(dx, 0.30f, dz + 0.55f, 1.30f, 1.18f, 0.6f, p.seg(10), STONE, false);
                p.disc(dx, 0.62f, dz + 0.55f, 1.14f, 1.14f, WATER, 6);
                p.sphere(dx, 0.95f, dz - 0.95f, 0.85f, 0.95f, 0.65f, STONE_D);
                p.sphere(dx - 0.55f, 0.55f, dz - 0.75f, 0.5f, 0.55f, 0.45f, STONE);
                p.quad(p.p(dx - 0.34f, 1.55f, dz - 0.55f), p.p(dx + 0.34f, 1.55f, dz - 0.55f),
                       p.p(dx + 0.42f, 0.62f, dz - 0.05f), p.p(dx - 0.42f, 0.62f, dz - 0.05f),
                       alpha(mix(WATER, WHITE, 0.35f), 0.85f), 6);
                p.ring(dx, 0.65f, dz + 0.35f, 0.30f, 0.42f, alpha(WHITE, 0.7f), 6);
                for (int i = 0; i < 3; i++) // nénuphars
                    p.disc(dx - 0.6f + i * 0.55f, 0.64f, dz + 0.95f - (i % 2) * 0.5f,
                           0.20f, 0.20f, LEAF, 6);
                break;
            }
            case 2: { // nature : grand arbre à cabane
                bigTree(p, dx, dz, 1.15f * hs, LEAF, LEAF_D);
                p.box(dx, 2.05f * hs, dz + 0.55f, 0.95f, 0.75f, 0.8f, WOOD);
                p.roof(dx, 2.42f * hs, dz + 0.55f, 1.15f, 1.0f, 0.45f, LEAF_D, WOOD, true);
                p.window(dx, 2.05f * hs, dz + 0.96f, 0.34f, 0.4f, 0, GLOW);
                break;
            }
            case 3: { // terre : terrasses + menhirs
                for (int i = 0; i < 3; i++)
                    p.box(dx, 0.25f + i * 0.42f, dz - i * 0.28f, 2.5f - i * 0.65f, 0.5f,
                          2.2f - i * 0.5f, i % 2 == 0 ? mix(DIRT, GRASS, 0.35f) : mix(DIRT, GOLD, 0.3f));
                p.boxT(dx - 0.85f, 1.75f, dz - 0.55f, 0.42f, 1.15f, 0.42f, 0.3f, 0, 0.06f, STONE_D);
                p.boxT(dx + 0.8f, 1.55f, dz - 0.4f, 0.36f, 0.85f, 0.36f, -0.2f, 0, -0.08f, STONE);
                p.octa(dx, 1.85f, dz - 0.5f, 0.20f, 0.30f, ec2, 5);
                break;
            }
            case 4: { // foudre : paratonnerres + bobines
                for (float[] t : new float[][]{{dx - 0.85f, dz + 0.5f, 2.6f}, {dx + 0.85f, dz + 0.5f, 2.2f},
                                               {dx, dz - 0.95f, 3.1f}}) {
                    p.cyl(t[0], t[2] / 2, t[1], 0.10f, 0.05f, t[2], 6, STONE_D, false);
                    p.octa(t[0], t[2] + 0.22f, t[1], 0.17f, 0.30f, ec, 5);
                    p.cyl(t[0], 0.35f, t[1], 0.34f, 0.34f, 0.7f, p.seg(8), mix(WOOD, ec2, 0.4f), true);
                }
                p.box(dx, 0.45f, dz + 0.15f, 1.1f, 0.9f, 0.8f, mix(STONE, ec, 0.25f));
                p.window(dx, 0.55f, dz + 0.56f, 0.5f, 0.45f, 0, ec2);
                break;
            }
            case 5: { // glace : grotte + stalactites + lac gelé
                p.sphere(dx, 0.05f, dz - 0.35f, 1.45f, 1.75f * hs, 1.25f, mix(WHITE, ec, 0.30f),
                         p.seg(10), p.q == 0 ? 3 : 4, 0.5f);
                p.door(dx, 0.10f, dz + 0.78f, 0.95f, 1.5f, mix(ec, INK, 0.45f), false);
                for (int i = 0; i < 4; i++) {
                    float cx = dx - 0.95f + i * 0.62f;
                    p.cone(cx, 1.95f * hs, dz + 0.55f, 0.14f, 0.75f, 5, WHITE);
                    p.cyl(cx + 0.2f, 0.35f, dz + 1.15f, 0.16f, 0.02f, 0.7f, 5, mix(WHITE, ec, 0.4f), false);
                }
                p.disc(dx - 0.2f, 0.06f, dz + 1.75f, 1.15f, 0.7f, mix(ec, WHITE, 0.45f), 6);
                break;
            }
            case 6: { // lumière : terrasse solaire + obélisque doré
                p.cyl(dx, 0.28f, dz, 1.35f, 1.20f, 0.56f, p.seg(10), mix(CREAM, GOLD, 0.35f), true);
                p.ring(dx, 0.58f, dz, 0.75f, 0.95f, GOLD, 5);
                p.box(dx, 1.35f, dz, 0.42f, 1.6f, 0.42f, mix(WHITE, GOLD, 0.3f));
                p.cone(dx, 2.45f, dz, 0.36f, 0.65f, 4, GOLD);
                p.sphere(dx, 3.05f * hs, dz, 0.34f, 0.34f, 0.34f, GLOW);
                for (int i = 0; i < 4; i++) {
                    double a = i * Math.PI / 2 + 0.4;
                    p.lantern(dx + (float) Math.cos(a) * 1.25f, 0.85f,
                              dz + (float) Math.sin(a) * 1.25f, GLOW);
                }
                break;
            }
            case 7: { // ombre : bois de lune, champignons lumineux
                bigTree(p, dx, dz - 0.3f, 1.05f * hs, mix(ec, LEAF_D, 0.35f), mix(ec2, INK, 0.3f));
                p.sphere(dx + 0.75f, 2.95f * hs, dz - 0.3f, 0.34f, 0.34f, 0.12f,
                         mix(WHITE, ec2, 0.35f));
                for (int i = 0; i < (p.q == 0 ? 3 : 5); i++) {
                    float mx = dx - 1.0f + i * 0.5f, mz = dz + 1.05f + (i % 2) * 0.4f;
                    p.cyl(mx, 0.22f, mz, 0.10f, 0.13f, 0.44f, 6, CREAM, false);
                    p.dome(mx, 0.44f, mz, 0.26f, 0.20f, mix(ec, new float[]{0.3f, 0.95f, 0.9f}, 0.35f));
                }
                break;
            }
            case 8: { // métal : engrenages + cheminée d'atelier
                gear(p, dx - 0.55f, 1.15f, dz - 0.55f, 0.72f, mix(ec, GOLD, 0.35f));
                gear(p, dx + 0.62f, 0.80f, dz - 0.35f, 0.50f, mix(ec, STONE_D, 0.3f));
                p.cyl(dx + 0.85f, 1.15f * hs, dz + 0.75f, 0.30f, 0.24f, 2.3f * hs, p.seg(8),
                      mix(STONE_D, ec, 0.3f), false);
                p.cyl(dx + 0.85f, 2.35f * hs, dz + 0.75f, 0.36f, 0.36f, 0.18f, p.seg(8), INK, false);
                p.box(dx - 0.6f, 0.40f, dz + 0.85f, 1.0f, 0.8f, 0.7f, mix(ec, WOOD, 0.3f));
                p.window(dx - 0.6f, 0.48f, dz + 1.21f, 0.45f, 0.4f, 0, ec2);
                break;
            }
            default: { // 9 esprit : observatoire + orbes flottantes
                p.cyl(dx, 0.85f * hs, dz, 0.95f, 0.80f, 1.7f * hs, p.seg(9), mix(CREAM, ec, 0.30f), false);
                p.dome(dx, 1.7f * hs, dz, 0.92f, 0.75f, mix(ec, ec2, 0.4f));
                p.boxT(dx + 0.35f, 2.15f * hs, dz + 0.25f, 0.24f, 1.05f, 0.24f, 0, 0.7f, -0.5f, GOLD);
                p.window(dx, 1.05f, dz + 0.88f, 0.45f, 0.6f, 0, GLOW);
                for (int i = 0; i < 3; i++) {
                    double a = i * 2.1 + 0.6;
                    p.sphere(dx + (float) Math.cos(a) * 1.25f, 1.5f + i * 0.5f,
                             dz + (float) Math.sin(a) * 1.25f, 0.20f, 0.20f, 0.20f,
                             i % 2 == 0 ? ec : ec2);
                }
                p.ring(dx, 0.07f, dz, 1.15f, 1.32f, alpha(ec2, 0.8f), 5);
                break;
            }
        }
        if (leaf) { // habitat_leaf : grande feuille-enseigne + arbre bonus
            bigTree(p, -2.35f, 1.55f, 0.8f, LEAF, LEAF_D);
            p.sphere(0.35f, 2.6f * hs, -1.9f, 0.55f, 0.85f, 0.14f, LEAF);
            p.cyl(0.35f, 1.55f, -1.9f, 0.07f, 0.05f, 1.3f, 5, WOOD_D, false);
        }
        if (tier >= 1) p.banner(hx + 0.85f, base + hh - 0.1f, hz + hd / 2 + 0.10f, 0.5f, 1.0f, ec);
        if (tier >= 2) {
            p.lantern(-0.35f, 0.95f, 2.05f, mix(GLOW, ec2, 0.4f));
            p.cyl(-0.35f, 0.45f, 2.05f, 0.06f, 0.06f, 0.90f, 5, WOOD_D, false);
            p.octa(0.35f, base + 1.15f, 1.35f, 0.16f, 0.24f, ec, 5);
        }
        if (tier >= 3) p.flag(hx, base + hh + 0.85f * hs, hz, 0.8f, ec);
        if (ready) readyGlow(p, w, d);
        damage(p, hw, hd, base + hh, hp, 1000 + el);
    }

    private static void bigTree(Pen p, float cx, float cz, float s, float[] leaf, float[] leafD) {
        p.cyl(cx, 0.95f * s, cz, 0.30f * s, 0.20f * s, 1.9f * s, p.seg(7), WOOD_D, false);
        p.boxT(cx - 0.45f * s, 1.75f * s, cz, 0.16f * s, 1.0f * s, 0.16f * s, 0, 0, 0.7f, WOOD_D);
        p.boxT(cx + 0.45f * s, 1.85f * s, cz + 0.15f * s, 0.16f * s, 1.0f * s, 0.16f * s, 0, -0.3f, -0.7f, WOOD_D);
        p.sphere(cx, 2.75f * s, cz, 1.25f * s, 1.05f * s, 1.25f * s, leaf);
        p.sphere(cx - 0.85f * s, 2.25f * s, cz + 0.35f * s, 0.75f * s, 0.62f * s, 0.75f * s, leafD);
        p.sphere(cx + 0.85f * s, 2.35f * s, cz - 0.25f * s, 0.80f * s, 0.66f * s, 0.80f * s,
                 mix(leaf, GOLD, 0.18f));
        if (p.q > 0) for (int i = 0; i < (p.q == 2 ? 5 : 4); i++) { // fruits lumineux
            double a = i * 1.35 + 0.4;
            p.sphere(cx + (float) Math.cos(a) * 1.05f * s, (2.35f + (i % 2) * 0.55f) * s,
                     cz + (float) Math.sin(a) * 1.05f * s, 0.11f, 0.11f, 0.11f,
                     i % 2 == 0 ? RED : GOLD);
        }
    }

    /** Engrenage vertical face +z (dents = petites boîtes). */
    private static void gear(Pen p, float cx, float cy, float cz, float r, float[] col) {
        p.sphere(cx, cy, cz, r, r, r * 0.28f, col);
        int teeth = p.q == 2 ? 8 : 6;
        for (int i = 0; i < teeth; i++) {
            double a = i * 2 * Math.PI / teeth;
            p.boxT(cx + (float) Math.cos(a) * r * 1.02f, cy + (float) Math.sin(a) * r * 1.02f, cz,
                   r * 0.34f, r * 0.34f, r * 0.30f, 0, 0, (float) a, col);
        }
        p.sphere(cx, cy, cz + r * 0.30f, r * 0.30f, r * 0.30f, r * 0.14f, INK);
    }

    /**
     * Tour élémentaire : fût effilé, créneaux, plateforme, arme selon
     * élément (cristal, canon, arbalète, catapulte...), bannière, porte.
     */
    private static void tower(Pen p, int el, int tier, boolean ready, float hp, int seed) {
        float w = 3.4f, d = 3.4f, hs = 1f + tier * 0.14f;
        float[] ec = ELEM[el], ec2 = ELEM2[el];
        ground(p, w, d, GRASS_D, true, 1.1f);
        float base = foundation(p, 2.7f, 2.7f, tier, ec);
        float shaftH = 3.6f * hs;
        float[] stone = mix(STONE, ec, 0.10f + hash(seed) * 0.18f);
        p.cyl(0, base + shaftH / 2, 0, 1.12f, 0.92f, shaftH, p.seg(10), stone, false);
        // anneaux de pierre
        for (int i = 1; i <= 2; i++)
            p.cyl(0, base + shaftH * i / 3f, 0, 1.10f - i * 0.07f, 1.10f - i * 0.07f,
                  0.16f, p.seg(10), STONE_D, false);
        float topY = base + shaftH;
        // plateforme + créneaux
        p.cyl(0, topY + 0.14f, 0, 1.38f, 1.30f, 0.28f, p.seg(10), STONE_D, true);
        int merlons = p.q == 0 ? 8 : 10;
        for (int i = 0; i < merlons; i++) {
            double a = i * 2 * Math.PI / merlons;
            float mx = (float) Math.cos(a) * 1.24f, mz = (float) Math.sin(a) * 1.24f;
            p.boxT(mx, topY + 0.55f, mz, 0.42f, 0.55f, 0.24f, (float) -a, 0, 0,
                   i % 2 == 0 ? stone : mix(stone, ec, 0.3f));
        }
        // arme de sommet selon élément
        float wy = topY + 0.28f;
        switch (el % 5) {
            case 0: // cristal flottant sur socle
                p.cyl(0, wy + 0.25f, 0, 0.42f, 0.30f, 0.5f, p.seg(8), STONE_D, true);
                p.octa(0, wy + 1.05f, 0, 0.42f, 0.68f, ec, 5);
                p.ring(0, wy + 0.55f, 0, 0.55f, 0.68f, alpha(ec2, 0.85f), 5);
                break;
            case 1: // canon
                p.box(0, wy + 0.30f, -0.15f, 0.85f, 0.6f, 0.95f, WOOD_D);
                p.boxT(0, wy + 0.72f, 0.35f, 0.34f, 0.34f, 1.35f, 0, -0.18f, 0, INK);
                p.boxT(0, wy + 0.84f, 0.95f, 0.44f, 0.44f, 0.22f, 0, -0.18f, 0, mix(INK, ec, 0.4f));
                for (float sx : new float[]{-0.48f, 0.48f})
                    p.sphere(sx, wy + 0.28f, -0.15f, 0.10f, 0.30f, 0.30f, WOOD);
                p.sphere(0.62f, wy + 0.20f, 0.55f, 0.20f, 0.20f, 0.20f, INK);
                p.sphere(0.62f, wy + 0.20f, 0.12f, 0.20f, 0.20f, 0.20f, INK);
                break;
            case 2: // arbalète géante
                p.cyl(0, wy + 0.35f, 0, 0.16f, 0.16f, 0.7f, 6, WOOD_D, false);
                p.box(0, wy + 0.78f, 0.05f, 0.22f, 0.20f, 1.25f, WOOD);
                p.boxT(-0.62f, wy + 0.78f, 0.42f, 1.05f, 0.11f, 0.11f, 0.5f, 0, 0, WOOD_D);
                p.boxT(0.62f, wy + 0.78f, 0.42f, 1.05f, 0.11f, 0.11f, -0.5f, 0, 0, WOOD_D);
                p.cone(0, wy + 0.90f, 0.75f, 0.09f, 0.35f, 5, ec);
                p.box(0, wy + 0.90f, 0.30f, 0.07f, 0.07f, 0.85f, STONE_D);
                break;
            case 3: // catapulte / bras lanceur
                p.box(0, wy + 0.22f, 0, 0.95f, 0.44f, 1.05f, WOOD_D);
                p.boxT(0, wy + 0.95f, -0.05f, 0.16f, 1.55f, 0.16f, 0, 0.65f, 0, WOOD);
                p.sphere(0, wy + 1.55f, 0.42f, 0.30f, 0.26f, 0.30f, mix(STONE_D, ec, 0.3f));
                p.sphere(-0.65f, wy + 0.20f, 0.45f, 0.22f, 0.20f, 0.22f, STONE_D);
                break;
            default: // 4 : dôme-cristal + antennes
                p.dome(0, wy + 0.05f, 0, 0.78f, 0.72f, mix(ec, WHITE, 0.25f));
                p.octa(0, wy + 1.05f, 0, 0.26f, 0.42f, ec2, 5);
                for (float sx : new float[]{-0.85f, 0.85f}) {
                    p.cyl(sx, wy + 0.55f, -0.4f, 0.05f, 0.03f, 1.1f, 5, STONE_D, false);
                    p.octa(sx, wy + 1.22f, -0.4f, 0.11f, 0.18f, ec, 5);
                }
                break;
        }
        p.door(0, base, 1.06f, 0.85f, 1.45f, WOOD_D, true);
        p.window(0, base + shaftH * 0.58f, 1.00f, 0.42f, 0.62f, 0, GLOW);
        p.window(0, base + shaftH * 0.82f, 0.94f, 0.36f, 0.5f, 0, mix(GLOW, ec2, 0.4f));
        if (p.q > 0) p.window(1.00f, base + shaftH * 0.42f, 0, 0.38f, 0.52f, 1, GLOW);
        p.banner(0.78f, topY - 0.05f, 0.92f, 0.52f, 1.25f, mix(ec, GOLD, hash(seed * 3) * 0.35f));
        if (tier >= 2) {
            p.lantern(-0.75f, base + 1.85f, 1.05f, GLOW);
            p.flag(-1.05f, topY + 0.28f, -0.75f, 1.0f, ec);
        }
        if (tier >= 3) { // tourelles latérales dorées
            for (float sx : new float[]{-1.25f, 1.25f}) {
                p.cyl(sx, base + shaftH * 0.32f, 0.55f, 0.42f, 0.36f, shaftH * 0.64f,
                      p.seg(8), stone, false);
                p.cone(sx, base + shaftH * 0.64f + 0.42f, 0.55f, 0.52f, 0.85f, p.seg(8), ec);
            }
        }
        if (ready) readyGlow(p, w, d);
        damage(p, 2.2f, 2.2f, topY, hp, seed);
    }

    /** Segment de mur : chemin de ronde, créneaux, torches, contreforts. */
    private static void wallSeg(Pen p, int tier, float hp) {
        float w = 6.2f, d = 2.2f, hs = 1f + tier * 0.12f;
        ground(p, w, d + 1.2f, GRASS_D, false, 1f);
        p.box(0, 0.16f, 0, w, 0.32f, d + 0.3f, STONE_D);
        float wallH = 2.5f * hs, base = 0.32f;
        float[] stone = hp < 0.99f ? mix(STONE, STONE_D, 0.4f) : STONE;
        p.box(0, base + wallH / 2, 0, w, wallH, d - 0.55f, stone);
        p.inkBox(0, base + wallH / 2, 0, w, wallH, d - 0.55f);
        // assises de pierre (lignes horizontales)
        for (int i = 1; i <= 3; i++)
            p.box(0, base + wallH * i / 4f, (d - 0.55f) / 2 + 0.02f, w, 0.09f, 0.05f, STONE_D);
        // chemin de ronde + créneaux avant/arrière
        float topY = base + wallH;
        p.box(0, topY + 0.09f, 0, w + 0.15f, 0.18f, d - 0.25f, STONE_D);
        int merlons = p.q == 0 ? 7 : 9;
        for (int i = 0; i < merlons; i++) {
            float mx = -w / 2 + 0.45f + i * (w - 0.9f) / (merlons - 1);
            p.box(mx, topY + 0.42f, (d - 0.55f) / 2 - 0.02f, 0.5f, 0.5f, 0.30f, stone);
            if (p.q > 0) p.box(mx, topY + 0.42f, -(d - 0.55f) / 2 + 0.02f, 0.5f, 0.5f, 0.30f,
                               mul(stone, 0.8f));
        }
        // contreforts + torches
        for (float sx : new float[]{-2.4f, 0f, 2.4f}) {
            p.boxT(sx, base + wallH * 0.32f, (d - 0.55f) / 2 + 0.28f, 0.55f, wallH * 0.72f, 0.5f,
                   0, 0.22f, 0, STONE_D);
            p.cyl(sx, topY + 0.55f, 0, 0.05f, 0.05f, 0.75f, 5, WOOD_D, false);
            p.cone(sx, topY + 1.08f, 0, 0.16f, 0.38f, 6, new float[]{1f, 0.55f, 0.12f});
            p.octa(sx, topY + 1.02f, 0, 0.09f, 0.14f, GLOW, 5);
        }
        if (tier >= 1) for (float sx : new float[]{-1.55f, 1.55f})
            p.banner(sx, topY - 0.05f, (d - 0.55f) / 2 + 0.10f, 0.55f, 1.2f,
                     new float[]{0.15f, 0.65f, 0.95f});
        if (tier >= 2) for (float sx : new float[]{-2.95f, 2.95f}) {
            p.cyl(sx, base + wallH * 0.55f, 0, 0.48f, 0.42f, wallH * 1.1f, p.seg(8), stone, false);
            p.cone(sx, base + wallH * 1.1f + 0.45f, 0, 0.60f, 0.9f, p.seg(8), RED);
        }
        damage(p, w, d - 0.55f, topY, hp, 777);
    }

    /** Porte fortifiée : deux tours, arche, herse, pont-levis, blason. */
    private static void gate(Pen p, int tier, float hp) {
        float w = 5.6f, d = 3.0f, hs = 1f + tier * 0.12f;
        ground(p, w, d + 1.4f, GRASS_D, true, 1.9f);
        p.box(0, 0.16f, 0, w, 0.32f, d, STONE_D);
        float th = 3.5f * hs;
        for (float sx : new float[]{-1.95f, 1.95f}) {
            p.cyl(sx, 0.32f + th / 2, 0, 0.95f, 0.82f, th, p.seg(10), STONE, false);
            p.cyl(sx, 0.32f + th + 0.12f, 0, 1.12f, 1.05f, 0.24f, p.seg(10), STONE_D, true);
            p.cone(sx, 0.32f + th + 0.85f, 0, 1.08f, 1.25f * hs, p.seg(9),
                   hp < 0.99f ? mix(RED, STONE_D, 0.45f) : RED);
            p.flag(sx, 0.32f + th + 1.42f * hs, 0, 0.8f, new float[]{0.15f, 0.65f, 0.95f});
            p.window(sx, 0.32f + th * 0.62f, 0.90f, 0.38f, 0.55f, 0, GLOW);
        }
        // linteau / chemin de ronde entre tours
        float ly = 0.32f + th * 0.78f;
        p.box(0, ly + 0.35f, 0, 3.1f, 0.7f, 1.55f, STONE);
        p.inkBox(0, ly + 0.35f, 0, 3.1f, 0.7f, 1.55f);
        for (int i = 0; i < 5; i++)
            p.box(-1.25f + i * 0.62f, ly + 0.92f, 0.62f, 0.42f, 0.45f, 0.26f, STONE);
        // arche sombre + herse
        p.box(0, 0.32f + ly / 2 - 0.1f, 0.30f, 1.9f, ly - 0.2f, 0.9f, mix(INK, STONE_D, 0.25f));
        int bars = p.q == 0 ? 5 : 7;
        for (int i = 0; i < bars; i++) {
            float bx = -0.78f + i * 1.56f / (bars - 1);
            p.box(bx, 0.32f + (ly - 0.35f) / 2, 0.80f, 0.09f, ly - 0.35f, 0.09f, INK);
            p.cone(bx, 0.30f, 0.80f, 0.09f, 0.22f, 4, INK);
        }
        p.box(0, ly - 0.55f, 0.80f, 1.75f, 0.12f, 0.09f, INK);
        p.box(0, 0.32f + (ly - 0.35f) * 0.45f, 0.80f, 1.75f, 0.12f, 0.09f, INK);
        // blason doré + lanternes + pont-levis
        p.sphere(0, ly + 0.38f, 0.82f, 0.34f, 0.42f, 0.08f, GOLD);
        p.octa(0, ly + 0.38f, 0.92f, 0.14f, 0.20f, RED, 0);
        p.lantern(-1.25f, ly - 0.15f, 0.95f, GLOW);
        p.lantern(1.25f, ly - 0.15f, 0.95f, GLOW);
        p.boxT(0, 0.14f, 1.85f, 1.9f, 0.12f, 1.7f, 0, 0.05f, 0, WOOD);
        for (float sx : new float[]{-0.62f, 0f, 0.62f})
            p.box(sx, 0.17f, 1.85f, 0.10f, 0.05f, 1.7f, WOOD_D);
        if (tier >= 1) {
            p.banner(-1.95f, 0.32f + th * 0.92f, 0.92f, 0.52f, 1.15f,
                     new float[]{0.15f, 0.65f, 0.95f});
            p.banner(1.95f, 0.32f + th * 0.92f, 0.92f, 0.52f, 1.15f,
                     new float[]{0.15f, 0.65f, 0.95f});
        }
        damage(p, 3.1f, 1.55f, ly + 0.7f, hp, 888);
    }

    /** Caserne + forge : boucliers, râtelier d'armes, enclume, cheminée. */
    private static void barracks(Pen p, int tier, float hp, int seed) {
        float w = 4.8f, d = 4.0f, hs = 1f + tier * 0.11f;
        ground(p, w, d, mix(GRASS_D, DIRT, 0.3f), true, 1.4f);
        float base = foundation(p, w, d, tier, RED);
        float wallH = 2.1f * hs;
        float[] wall = mix(CREAM, STONE, 0.35f);
        p.box(-0.35f, base + wallH / 2, -0.2f, w - 1.2f, wallH, d - 0.7f, wall);
        p.inkBox(-0.35f, base + wallH / 2, -0.2f, w - 1.2f, wallH, d - 0.7f);
        p.roof(-0.35f, base + wallH, -0.2f, w - 0.8f, d - 0.3f, 1.05f * hs,
               hp < 0.99f ? mix(STONE_D, RED, 0.3f) : mix(RED, WOOD_D, 0.35f), wall, false);
        p.door(-0.95f, base, -0.2f + (d - 0.7f) / 2, 0.95f, 1.55f, WOOD_D, true);
        p.window(0.55f, base + 1.35f, -0.2f + (d - 0.7f) / 2 + 0.01f, 0.5f, 0.62f, 0, GLOW);
        p.window(-0.35f + (w - 1.2f) / 2 + 0.01f, base + 1.35f, -0.2f, 0.5f, 0.62f, 1, GLOW);
        // boucliers sur la façade
        for (float sx : new float[]{-1.85f, 0.05f}) {
            p.sphere(sx, base + 1.55f, -0.2f + (d - 0.7f) / 2 + 0.08f, 0.30f, 0.38f, 0.07f,
                     sx < -1 ? RED : new float[]{0.15f, 0.65f, 0.95f});
            p.octa(sx, base + 1.55f, -0.2f + (d - 0.7f) / 2 + 0.16f, 0.11f, 0.15f, GOLD, 0);
        }
        // forge latérale : auvent, enclume, foyer, cheminée fumante (animée)
        float fx = 1.85f, fz = 0.75f;
        for (float[] post : new float[][]{{fx - 0.75f, fz + 0.75f}, {fx + 0.75f, fz + 0.75f}})
            p.cyl(post[0], base + 0.85f, post[1], 0.07f, 0.07f, 1.7f, 5, WOOD_D, false);
        p.boxT(fx, base + 1.85f, fz + 0.1f, 1.9f, 0.10f, 1.9f, 0, 0.16f, 0, mix(RED, WOOD_D, 0.4f));
        p.box(fx - 0.45f, base + 0.30f, fz + 0.35f, 0.55f, 0.6f, 0.55f, STONE_D); // foyer
        p.octa(fx - 0.45f, base + 0.72f, fz + 0.35f, 0.18f, 0.30f,
               new float[]{1f, 0.55f, 0.12f}, 5);
        p.box(fx + 0.45f, base + 0.32f, fz + 0.45f, 0.62f, 0.22f, 0.30f, INK);   // enclume
        p.box(fx + 0.45f, base + 0.12f, fz + 0.45f, 0.34f, 0.24f, 0.34f, WOOD_D);
        p.chimney(fx - 0.45f, base + 0.6f, fz - 0.25f, 1.5f * hs);
        // râtelier d'armes + cible d'entraînement
        p.box(-2.05f, base + 0.55f, 1.35f, 0.95f, 0.10f, 0.30f, WOOD_D);
        for (int i = 0; i < 3; i++) {
            float ax = -2.35f + i * 0.30f;
            p.boxT(ax, base + 0.85f, 1.35f, 0.05f, 1.15f, 0.05f, 0, 0, 0.18f, WOOD);
            p.cone(ax + 0.11f, base + 1.52f, 1.35f, 0.07f, 0.26f, 4, STONE);
        }
        p.cyl(1.15f, base + 0.55f, 1.95f, 0.07f, 0.07f, 1.1f, 5, WOOD_D, false);
        p.sphere(1.15f, base + 1.25f, 1.95f, 0.42f, 0.42f, 0.09f, CREAM);
        p.sphere(1.15f, base + 1.25f, 2.03f, 0.28f, 0.28f, 0.05f, RED);
        p.sphere(1.15f, base + 1.25f, 2.07f, 0.13f, 0.13f, 0.04f, GOLD);
        if (tier >= 1) p.banner(-0.35f, base + wallH - 0.05f, -0.2f + (d - 0.7f) / 2 + 0.10f,
                                0.55f, 1.1f, RED);
        if (tier >= 2) p.flag(-0.35f, base + wallH + 1.0f * hs, -0.2f, 0.9f, RED);
        if (tier >= 3) { // tonneaux + bouclier géant sur toit
            p.cyl(-2.15f, 0.34f, -1.55f, 0.30f, 0.26f, 0.68f, p.seg(8), WOOD_D, true);
            p.sphere(-0.35f, base + wallH + 0.75f * hs, -0.2f + (d - 0.3f) / 2 - 0.25f,
                     0.42f, 0.52f, 0.09f, GOLD);
        }
        damage(p, w - 1.2f, d - 0.7f, base + wallH, hp, seed);
    }

    /** Autel des héros : estrade, statue ailée, vasques de feu, obélisques. */
    private static void altar(Pen p, int el, int tier, boolean ready, float hp) {
        float w = 4.6f, d = 4.2f, hs = 1f + tier * 0.10f;
        float[] ec = ELEM[el];
        ground(p, w, d, mix(GRASS_D, STONE, 0.3f), true, 1.5f);
        for (int i = 0; i < 3; i++)
            p.box(0, 0.14f + i * 0.24f, -0.15f, w - 0.5f - i * 0.65f, 0.28f,
                  d - 0.5f - i * 0.65f, i % 2 == 0 ? STONE : STONE_D);
        float topY = 0.14f + 2 * 0.24f + 0.14f;
        // statue héroïque stylisée : socle, cape, épée levée, ailes
        float sy = topY;
        p.cyl(0, sy + 0.22f, -0.55f, 0.55f, 0.42f, 0.44f, p.seg(8), STONE_D, true);
        float[] statue = mix(GOLD, CREAM, 0.35f);
        p.cone(0, sy + 1.05f, -0.55f, 0.52f, 1.25f * hs, p.seg(8), statue);       // cape/robe
        p.sphere(0, sy + 1.85f * hs, -0.55f, 0.30f, 0.34f, 0.30f, statue);        // torse
        p.sphere(0, sy + 2.32f * hs, -0.55f, 0.24f, 0.26f, 0.24f, CREAM);         // tête
        p.cone(0, sy + 2.62f * hs, -0.55f, 0.20f, 0.34f, 6, GOLD);                // casque
        p.boxT(0.42f, sy + 2.25f * hs, -0.55f, 0.13f, 0.85f, 0.13f, 0, 0, -0.5f, statue); // bras
        p.boxT(0.72f, sy + 2.95f * hs, -0.55f, 0.09f, 1.05f, 0.04f, 0, 0, -0.25f,
               mix(WHITE, ec, 0.3f));                                              // épée
        p.octa(0.60f, sy + 2.48f * hs, -0.55f, 0.10f, 0.14f, ec, 5);
        for (float sx : new float[]{-1f, 1f}) { // ailes déployées
            p.quad2(p.p(sx * 0.25f, sy + 2.05f * hs, -0.75f),
                    p.p(sx * 1.35f, sy + 2.75f * hs, -0.95f),
                    p.p(sx * 1.15f, sy + 1.85f * hs, -0.95f),
                    p.p(sx * 0.30f, sy + 1.55f * hs, -0.75f), mix(WHITE, ec, 0.25f), 0);
            p.quad2(p.p(sx * 0.30f, sy + 1.80f * hs, -0.78f),
                    p.p(sx * 1.05f, sy + 2.15f * hs, -0.95f),
                    p.p(sx * 0.85f, sy + 1.45f * hs, -0.95f),
                    p.p(sx * 0.32f, sy + 1.35f * hs, -0.78f), mix(ec, WHITE, 0.4f), 0);
        }
        // table d'offrandes + vasques
        p.box(0, topY + 0.32f, 0.85f, 1.7f, 0.64f, 0.7f, STONE);
        p.box(0, topY + 0.70f, 0.85f, 1.9f, 0.12f, 0.85f, GOLD);
        p.octa(0, topY + 1.0f, 0.85f, 0.18f, 0.28f, ec, 5);
        for (float sx : new float[]{-1.55f, 1.55f}) {
            p.cyl(sx, topY + 0.35f, 0.85f, 0.16f, 0.30f, 0.7f, p.seg(7), STONE_D, false);
            p.cone(sx, topY + 0.95f, 0.85f, 0.20f, 0.5f, 6, new float[]{1f, 0.55f, 0.12f});
            p.octa(sx, topY + 0.88f, 0.85f, 0.10f, 0.16f, GLOW, 5);
            p.boxT(sx, topY + 0.85f, -1.35f, 0.34f, 1.7f * hs, 0.34f, 0.4f, 0, 0, STONE);
            p.octa(sx, topY + 1.85f * hs, -1.35f, 0.16f, 0.26f, ec, 5);
        }
        if (tier >= 2) p.ring(0, topY + 0.03f, -0.15f, 1.55f, 1.72f, alpha(GOLD, 0.9f), 5);
        if (ready) readyGlow(p, w, d);
        damage(p, w - 1.8f, d - 1.8f, topY + 0.6f, hp, 555);
    }

    /** Entrepôt d'or : coffre-fort, porte ronde, pièces, lingots, balance. */
    private static void vault(Pen p, int tier, boolean ready, float hp) {
        float w = 4.4f, d = 3.9f, hs = 1f + tier * 0.10f;
        ground(p, w, d, mix(GRASS_D, GOLD, 0.18f), true, 1.4f);
        float base = foundation(p, w, d, tier, GOLD);
        float wallH = 2.2f * hs;
        float[] wall = mix(STONE, GOLD, 0.22f);
        p.box(0, base + wallH / 2, -0.15f, w - 0.6f, wallH, d - 0.7f, wall);
        p.inkBox(0, base + wallH / 2, -0.15f, w - 0.6f, wallH, d - 0.7f);
        p.dome(0, base + wallH, -0.15f, (w - 0.6f) * 0.54f, 1.05f * hs,
               hp < 0.99f ? mix(GOLD, STONE_D, 0.5f) : GOLD);
        p.octa(0, base + wallH + 1.25f * hs, -0.15f, 0.20f, 0.30f, GOLD, 5);
        // porte ronde de coffre-fort
        float dz = -0.15f + (d - 0.7f) / 2;
        p.sphere(0, base + 1.05f, dz + 0.04f, 0.78f, 0.85f, 0.14f, mix(STONE_D, GOLD, 0.35f));
        p.sphere(0, base + 1.05f, dz + 0.12f, 0.60f, 0.66f, 0.10f, mix(GOLD, CREAM, 0.25f));
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            p.octa((float) Math.cos(a) * 0.42f, base + 1.05f + (float) Math.sin(a) * 0.48f,
                   dz + 0.22f, 0.08f, 0.08f, INK, 0);
        }
        p.sphere(0, base + 1.05f, dz + 0.24f, 0.17f, 0.17f, 0.09f, INK);
        p.window(-1.35f, base + 1.55f, dz + 0.01f, 0.42f, 0.52f, 0, GLOW);
        p.window(1.35f, base + 1.55f, dz + 0.01f, 0.42f, 0.52f, 0, GLOW);
        // piles de pièces + coffres ouverts + lingots
        for (float[] m : new float[][]{{-1.75f, 1.55f}, {1.75f, 1.55f}, {1.35f, 2.05f}}) {
            p.cone(m[0], 0.28f, m[1], 0.52f, 0.56f, p.seg(8), GOLD);
            p.octa(m[0], 0.62f, m[1], 0.11f, 0.08f, mix(GOLD, WHITE, 0.4f), 5);
        }
        p.box(-1.55f, 0.26f, 2.15f, 0.85f, 0.52f, 0.58f, WOOD_D);
        p.boxT(-1.55f, 0.72f, 1.95f, 0.85f, 0.14f, 0.58f, 0, -0.85f, 0, WOOD);
        p.box(-1.55f, 0.55f, 2.15f, 0.72f, 0.12f, 0.46f, GOLD);
        for (int i = 0; i < 3; i++)
            p.boxT(-0.55f + i * 0.05f, 0.12f + i * 0.17f, 2.25f, 0.62f, 0.16f, 0.30f,
                   i * 0.22f, 0, 0, mix(GOLD, CREAM, 0.15f));
        if (tier >= 1) p.banner(0, base + wallH - 0.05f, dz + 0.12f, 0.55f, 1.0f, GOLD);
        if (tier >= 2) { // balance dorée sur le dôme
            p.cyl(0, base + wallH + 1.55f * hs, -0.15f, 0.05f, 0.05f, 0.7f, 5, GOLD, false);
            p.box(0, base + wallH + 1.88f * hs, -0.15f, 1.15f, 0.07f, 0.07f, GOLD);
            for (float sx : new float[]{-0.52f, 0.52f})
                p.dome(sx, base + wallH + 1.62f * hs, -0.15f, 0.24f, -0.16f, GOLD);
        }
        if (ready) readyGlow(p, w, d);
        damage(p, w - 0.6f, d - 0.7f, base + wallH, hp, 666);
    }

    /** Entrepôt de nourriture : grenier sur pilotis, sacs, tonneaux, poulie. */
    private static void granary(Pen p, int tier, boolean ready, float hp) {
        float w = 4.5f, d = 4.0f, hs = 1f + tier * 0.10f;
        ground(p, w, d, mix(GRASS_D, DIRT, 0.35f), true, 1.4f);
        float base = foundation(p, w, d, tier, WOOD);
        // pilotis + plancher surélevé
        for (float[] post : new float[][]{{-1.7f, -1.35f}, {1.7f, -1.35f},
                                          {-1.7f, 1.35f}, {1.7f, 1.35f}, {0f, 1.35f}, {0f, -1.35f}})
            p.cyl(post[0], base + 0.30f, post[1], 0.11f, 0.11f, 0.6f, 6, WOOD_D, false);
        p.box(0, base + 0.66f, 0, w - 0.4f, 0.14f, d - 0.4f, WOOD);
        float wallH = 1.85f * hs, wy = base + 0.73f;
        float[] wall = mix(WOOD, CREAM, 0.45f);
        p.box(0, wy + wallH / 2, -0.15f, w - 0.9f, wallH, d - 1.0f, wall);
        p.inkBox(0, wy + wallH / 2, -0.15f, w - 0.9f, wallH, d - 1.0f);
        for (int i = 0; i < 4; i++) // planches horizontales
            p.box(0, wy + wallH * (0.2f + i * 0.2f), -0.15f + (d - 1.0f) / 2 + 0.02f,
                  w - 0.9f, 0.07f, 0.04f, WOOD_D);
        p.roof(0, wy + wallH, -0.15f, w - 0.3f, d - 0.4f, 1.15f * hs,
               hp < 0.99f ? mix(DIRT, STONE_D, 0.45f) : mix(GOLD, DIRT, 0.45f), wall, true);
        p.door(-0.75f, wy, -0.15f + (d - 1.0f) / 2, 0.9f, 1.45f, WOOD_D, false);
        // échelle d'accès
        for (float sx : new float[]{-1.02f, -0.48f})
            p.boxT(sx, wy / 2 + 0.15f, (d - 1.0f) / 2 + 0.28f, 0.07f, wy + 0.3f, 0.07f, 0, 0.30f, 0, WOOD_D);
        for (int i = 0; i < 4; i++)
            p.box(-0.75f, 0.35f + i * 0.32f, (d - 1.0f) / 2 + 0.42f - i * 0.10f, 0.62f, 0.06f, 0.10f, WOOD);
        p.window(0.95f, wy + 1.25f, -0.15f + (d - 1.0f) / 2 + 0.01f, 0.5f, 0.55f, 0, GLOW);
        // poulie + sac suspendu
        p.boxT(1.55f, wy + wallH + 0.35f, 0.9f, 0.09f, 0.09f, 1.15f, 0, 0, 0, WOOD_D);
        p.cyl(1.55f, wy + wallH + 0.05f, 1.42f, 0.03f, 0.03f, 0.6f, 4, INK, false);
        p.sphere(1.55f, wy + wallH - 0.45f, 1.42f, 0.30f, 0.36f, 0.30f, mix(DIRT, CREAM, 0.3f));
        // sacs de grain + tonneaux + meule au sol
        for (float[] m : new float[][]{{-1.85f, 1.75f}, {-1.25f, 1.95f}, {2.0f, 1.65f}}) {
            p.sphere(m[0], 0.41f, m[1], 0.36f, 0.40f, 0.36f, mix(DIRT, CREAM, 0.35f));
            p.cone(m[0], 0.78f, m[1], 0.13f, 0.22f, 6, WOOD_D);
        }
        p.cyl(1.45f, 0.36f, 2.05f, 0.32f, 0.28f, 0.72f, p.seg(8), WOOD_D, true);
        p.cyl(-2.0f, 0.30f, 0.9f, 0.44f, 0.44f, 0.6f, p.seg(8), mix(GOLD, DIRT, 0.3f), true);
        if (tier >= 1) p.banner(0.15f, wy + wallH - 0.05f, -0.15f + (d - 1.0f) / 2 + 0.10f,
                                0.52f, 1.0f, mix(GOLD, DIRT, 0.3f));
        if (tier >= 2) p.flag(0, wy + wallH + 1.05f * hs, -0.15f, 0.8f, GOLD);
        if (ready) readyGlow(p, w, d);
        damage(p, w - 0.9f, d - 1.0f, wy + wallH, hp, 999);
    }

    /** Laboratoire : dôme de verre, fioles géantes, tuyaux, cheminée. */
    private static void lab(Pen p, int tier, float hp, int seed) {
        float w = 4.6f, d = 4.1f, hs = 1f + tier * 0.10f;
        float[] potion = new float[]{0.25f, 0.92f, 0.55f};
        float[] potion2 = new float[]{0.95f, 0.40f, 0.85f};
        ground(p, w, d, mix(GRASS_D, potion, 0.15f), true, 1.3f);
        float base = foundation(p, w, d, tier, potion);
        float wallH = 1.95f * hs;
        float[] wall = mix(WHITE, potion, 0.18f);
        p.cyl(-0.55f, base + wallH / 2, -0.25f, 1.55f, 1.45f, wallH, p.seg(11), wall, false);
        p.cyl(-0.55f, base + wallH * 0.55f, -0.25f, 1.58f, 1.58f, 0.14f, p.seg(11), potion, false);
        // dôme de verre (alpha) + liquide lumineux dedans
        p.dome(-0.55f, base + wallH, -0.25f, 1.52f, 1.15f * hs,
               alpha(mix(WATER, WHITE, 0.45f), 0.55f));
        p.sphere(-0.55f, base + wallH + 0.42f, -0.25f, 0.55f, 0.62f, 0.55f, potion);
        p.octa(-0.55f, base + wallH + 1.30f * hs, -0.25f, 0.16f, 0.24f, potion2, 5);
        p.door(-0.55f, base, 1.28f, 0.85f, 1.45f, mix(WOOD_D, potion, 0.25f), true);
        p.window(-1.55f, base + 1.30f, 0.95f, 0.45f, 0.55f, 0, mix(GLOW, potion, 0.4f));
        p.window(0.45f, base + 1.30f, 0.95f, 0.45f, 0.55f, 0, mix(GLOW, potion2, 0.4f));
        // fioles géantes latérales + tuyaux
        float[][] flasks = {{1.75f, 0.55f, 1.35f}, {1.95f, -0.85f, 1.05f}};
        float[][] fcols = {potion2, new float[]{0.20f, 0.75f, 1f}};
        for (int i = 0; i < flasks.length; i++) {
            float fx = flasks[i][0], fz = flasks[i][1], fh = flasks[i][2] * hs;
            p.sphere(fx, base + fh * 0.38f, fz, 0.52f, 0.55f, 0.52f,
                     alpha(mix(WHITE, fcols[i], 0.35f), 0.75f));
            p.sphere(fx, base + fh * 0.30f, fz, 0.44f, 0.40f, 0.44f, fcols[i]);
            p.cyl(fx, base + fh * 0.82f, fz, 0.17f, 0.20f, fh * 0.5f, p.seg(8),
                  alpha(mix(WHITE, fcols[i], 0.3f), 0.75f), true);
            p.octa(fx, base + fh * 0.45f, fz + 0.42f, 0.09f, 0.13f, WHITE, 5); // bulle
            p.boxT(fx - 0.55f, base + fh * 0.95f, fz, 1.0f, 0.13f, 0.13f, 0, 0, 0.25f, STONE_D);
        }
        p.chimney(-1.85f, base + 0.9f, -1.35f, 1.7f * hs);
        // caisse de fioles devant
        p.box(1.15f, 0.24f, 1.95f, 0.95f, 0.48f, 0.55f, WOOD);
        for (int i = 0; i < 3; i++) {
            float fx = 0.85f + i * 0.30f;
            p.cyl(fx, 0.62f, 1.95f, 0.10f, 0.07f, 0.34f, 6,
                  i == 1 ? potion2 : potion, true);
        }
        if (tier >= 1) p.banner(-0.55f, base + wallH - 0.12f, 1.32f, 0.52f, 0.95f, potion);
        if (tier >= 2) { // antenne + orbe
            p.cyl(-0.55f, base + wallH + 1.45f * hs, -0.25f, 0.04f, 0.03f, 0.8f, 5, STONE_D, false);
            p.sphere(-0.55f, base + wallH + 1.95f * hs, -0.25f, 0.17f, 0.17f, 0.17f, potion2);
        }
        damage(p, 3.0f, 3.0f, base + wallH, hp, seed);
    }

    /** Musée : fronton triangulaire, colonnes, frise, statue, escalier. */
    private static void museum(Pen p, int tier, float hp) {
        float w = 5.2f, d = 4.2f, hs = 1f + tier * 0.09f;
        ground(p, w, d, mix(GRASS_D, STONE, 0.35f), true, 2.0f);
        float base = foundation(p, w, d, tier, GOLD);
        float wallH = 2.0f * hs;
        float[] wall = mix(CREAM, STONE, 0.25f);
        p.box(0, base + wallH / 2, -0.55f, w - 0.8f, wallH, d - 1.6f, wall);
        p.inkBox(0, base + wallH / 2, -0.55f, w - 0.8f, wallH, d - 1.6f);
        // portique : 4 colonnes + entablement + fronton
        float cz = 1.45f, colH = 2.35f * hs;
        for (float sx : new float[]{-2.05f, -0.70f, 0.70f, 2.05f}) {
            p.cyl(sx, base + colH / 2, cz, 0.21f, 0.19f, colH, p.seg(8), WHITE, false);
            p.box(sx, base + colH + 0.09f, cz, 0.52f, 0.18f, 0.52f, GOLD);
            p.box(sx, base + 0.09f, cz, 0.52f, 0.18f, 0.52f, STONE_D);
        }
        float ey = base + colH + 0.18f;
        p.box(0, ey + 0.16f, cz - 0.55f, w - 0.3f, 0.32f, 1.9f, wall); // entablement/frise
        for (int i = 0; i < (p.q == 0 ? 4 : 7); i++) { // frise : médaillons
            float mx = -1.95f + i * (3.9f / Math.max(1, (p.q == 0 ? 3 : 6)));
            p.sphere(mx, ey + 0.16f, cz + 0.42f, 0.15f, 0.15f, 0.05f,
                     i % 2 == 0 ? GOLD : new float[]{0.15f, 0.65f, 0.95f});
        }
        // fronton triangulaire
        float fy = ey + 0.32f;
        p.tri(p.p(-(w - 0.3f) / 2, fy, cz + 0.40f), p.p((w - 0.3f) / 2, fy, cz + 0.40f),
              p.p(0, fy + 0.95f * hs, cz + 0.40f), mix(CREAM, GOLD, 0.2f), 0);
        p.quad(p.p(-(w - 0.3f) / 2, fy, cz + 0.40f), p.p(0, fy + 0.95f * hs, cz + 0.40f),
               p.p(0, fy + 0.95f * hs, cz - 1.5f), p.p(-(w - 0.3f) / 2, fy, cz - 1.5f),
               hp < 0.99f ? mix(RED, STONE_D, 0.45f) : mix(new float[]{0.15f, 0.65f, 0.95f}, GOLD, 0.2f), 0);
        p.quad(p.p(0, fy + 0.95f * hs, cz + 0.40f), p.p((w - 0.3f) / 2, fy, cz + 0.40f),
               p.p((w - 0.3f) / 2, fy, cz - 1.5f), p.p(0, fy + 0.95f * hs, cz - 1.5f),
               hp < 0.99f ? mix(RED, STONE_D, 0.35f) : new float[]{0.15f, 0.65f, 0.95f}, 0);
        p.sphere(0, fy + 0.38f, cz + 0.44f, 0.26f, 0.26f, 0.06f, GOLD); // soleil du fronton
        p.door(0, base, -0.55f + (d - 1.6f) / 2, 1.15f, 1.75f, WOOD_D, false);
        p.window(-1.55f, base + 1.35f, -0.55f + (d - 1.6f) / 2 + 0.01f, 0.55f, 0.8f, 0, GLOW);
        p.window(1.55f, base + 1.35f, -0.55f + (d - 1.6f) / 2 + 0.01f, 0.55f, 0.8f, 0, GLOW);
        // statues gardiennes + escalier large
        for (float sx : new float[]{-2.35f, 2.35f}) {
            p.box(sx, 0.35f, 2.15f, 0.55f, 0.7f, 0.55f, STONE_D);
            p.cone(sx, 1.15f, 2.15f, 0.30f, 0.95f, p.seg(7), mix(STONE, GOLD, 0.3f));
            p.sphere(sx, 1.82f, 2.15f, 0.20f, 0.22f, 0.20f, CREAM);
            p.octa(sx, 1.35f, 2.42f, 0.10f, 0.16f, GOLD, 5);
        }
        p.box(0, 0.10f, 2.05f, 2.6f, 0.20f, 0.7f, STONE);
        p.box(0, 0.05f, 2.55f, 3.0f, 0.10f, 0.6f, STONE_D);
        if (tier >= 2) p.flag(0, fy + 0.95f * hs, cz - 0.55f, 0.85f, GOLD);
        damage(p, w - 0.8f, d - 1.6f, base + wallH, hp, 321);
    }

    /** Nurserie : dôme d'œufs, nids, œufs colorés, mobile étoiles. */
    private static void nursery(Pen p, int tier, boolean ready, float hp) {
        float w = 4.7f, d = 4.3f, hs = 1f + tier * 0.09f;
        float[] pink = new float[]{1f, 0.62f, 0.78f};
        float[] mint = new float[]{0.45f, 0.92f, 0.75f};
        ground(p, w, d, mix(GRASS, pink, 0.18f), true, 1.3f);
        float base = foundation(p, w, d, tier, pink);
        float wallH = 1.55f * hs;
        p.cyl(0, base + wallH / 2, -0.3f, 1.75f, 1.62f, wallH, p.seg(11), CREAM, false);
        p.cyl(0, base + wallH * 0.5f, -0.3f, 1.78f, 1.78f, 0.16f, p.seg(11), pink, false);
        // grand dôme-œuf
        p.dome(0, base + wallH, -0.3f, 1.78f, 1.55f * hs,
               hp < 0.99f ? mix(pink, STONE_D, 0.45f) : mix(pink, WHITE, 0.25f));
        // taches de l'œuf
        for (int i = 0; i < (p.q == 0 ? 3 : 6); i++) {
            double a = i * 1.15 + 0.5;
            float sy = base + wallH + (0.45f + (i % 3) * 0.38f) * hs;
            float rr = 1.78f * (1f - (i % 3) * 0.18f);
            p.sphere((float) Math.cos(a) * rr * 0.92f, sy, -0.3f + (float) Math.sin(a) * rr * 0.92f,
                     0.20f, 0.15f, 0.20f, i % 2 == 0 ? mint : GOLD);
        }
        p.door(0, base, 1.42f, 0.9f, 1.4f, mix(WOOD_D, pink, 0.3f), true);
        p.window(-1.15f, base + 1.0f, 1.05f, 0.45f, 0.55f, 0, GLOW);
        p.window(1.15f, base + 1.0f, 1.05f, 0.45f, 0.55f, 0, GLOW);
        // nids avec œufs devant
        float[][] nests = {{-1.85f, 1.65f}, {1.85f, 1.65f}, {0f, 2.25f}};
        float[][] eggCols = {{0.45f, 0.85f, 1f}, {1f, 0.75f, 0.35f}, {0.65f, 0.95f, 0.55f}};
        for (int n = 0; n < (p.q == 0 ? 2 : nests.length); n++) {
            float nx = nests[n][0], nz = nests[n][1];
            p.cyl(nx, 0.20f, nz, 0.55f, 0.42f, 0.40f, p.seg(8), mix(DIRT, GOLD, 0.35f), false);
            for (int i = 0; i < 3; i++) {
                double a = i * 2.1 + n;
                float ex = nx + (float) Math.cos(a) * 0.22f, ez = nz + (float) Math.sin(a) * 0.22f;
                p.sphere(ex, 0.52f, ez, 0.20f, 0.27f, 0.20f, eggCols[(n + i) % 3]);
                p.octa(ex + 0.08f, 0.62f, ez + 0.14f, 0.06f, 0.08f, WHITE, 5);
            }
        }
        // mobile étoiles au sommet
        p.cyl(0, base + wallH + 1.62f * hs, -0.3f, 0.04f, 0.03f, 0.55f, 5, WOOD_D, false);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + 0.4;
            p.octa((float) Math.cos(a) * 0.42f, base + wallH + 1.78f * hs,
                   -0.3f + (float) Math.sin(a) * 0.42f, 0.11f, 0.16f, GOLD, 5);
        }
        if (tier >= 1) p.banner(-1.55f, base + wallH - 0.05f, 0.95f, 0.5f, 0.9f, pink);
        if (tier >= 2) { // berceau + lanternes
            p.box(2.05f, 0.35f, 0.4f, 0.9f, 0.5f, 0.6f, WOOD);
            p.sphere(2.05f, 0.68f, 0.4f, 0.32f, 0.20f, 0.24f, mix(pink, WHITE, 0.4f));
            p.lantern(-1.95f, 0.95f, 0.6f, GLOW);
            p.cyl(-1.95f, 0.45f, 0.6f, 0.06f, 0.06f, 0.90f, 5, WOOD_D, false);
        }
        if (ready) readyGlow(p, w, d);
        damage(p, 3.4f, 3.4f, base + wallH, hp, 654);
    }

    /** Temple : colonnes, toit pagode à étages, cloche, lanternes de pierre. */
    private static void temple(Pen p, int el, int tier, float hp) {
        float w = 5.0f, d = 4.4f, hs = 1f + tier * 0.09f;
        float[] ec = ELEM[el];
        ground(p, w, d, mix(GRASS_D, STONE, 0.3f), true, 1.7f);
        float base = foundation(p, w, d, tier, ec);
        float wallH = 1.8f * hs;
        p.box(0, base + wallH / 2, -0.45f, w - 1.3f, wallH, d - 1.7f,
              mix(CREAM, ec, 0.12f));
        p.inkBox(0, base + wallH / 2, -0.45f, w - 1.3f, wallH, d - 1.7f);
        for (float sx : new float[]{-2.05f, -0.72f, 0.72f, 2.05f}) {
            p.cyl(sx, base + wallH / 2 + 0.12f, 1.35f, 0.19f, 0.17f, wallH + 0.24f,
                  p.seg(8), mix(RED, ec, 0.2f), false);
            p.box(sx, base + wallH + 0.30f, 1.35f, 0.46f, 0.16f, 0.46f, GOLD);
        }
        p.door(0, base, -0.45f + (d - 1.7f) / 2, 1.1f, 1.6f, mix(WOOD_D, ec, 0.2f), true);
        p.window(-1.35f, base + 1.25f, -0.45f + (d - 1.7f) / 2 + 0.01f, 0.5f, 0.7f, 0, GLOW);
        p.window(1.35f, base + 1.25f, -0.45f + (d - 1.7f) / 2 + 0.01f, 0.5f, 0.7f, 0, GLOW);
        // toit pagode deux étages, coins relevés
        float ry = base + wallH + 0.38f;
        pagodaRoof(p, 0, ry, -0.1f, w - 0.2f, d - 0.5f, 0.75f * hs,
                   hp < 0.99f ? mix(ec, STONE_D, 0.45f) : ec);
        p.box(0, ry + 0.85f * hs, -0.1f, 2.5f, 0.55f * hs, 2.0f, mix(CREAM, ec, 0.15f));
        pagodaRoof(p, 0, ry + 1.12f * hs, -0.1f, 3.3f, 2.7f, 0.65f * hs,
                   hp < 0.99f ? mix(ec, STONE_D, 0.35f) : mix(ec, GOLD, 0.18f));
        p.octa(0, ry + 2.05f * hs, -0.1f, 0.18f, 0.30f, GOLD, 5);
        // cloche + lanternes de pierre
        p.boxT(2.15f, 1.05f, 1.75f, 0.09f, 1.5f, 0.09f, 0, 0, 0.12f, WOOD_D);
        p.boxT(2.45f, 1.05f, 1.75f, 0.09f, 1.5f, 0.09f, 0, 0, -0.12f, WOOD_D);
        p.box(2.30f, 1.78f, 1.75f, 0.75f, 0.10f, 0.12f, WOOD_D);
        p.dome(2.30f, 1.05f, 1.75f, 0.30f, 0.42f, GOLD);
        p.cyl(2.30f, 0.98f, 1.75f, 0.32f, 0.34f, 0.16f, p.seg(8), mix(GOLD, WOOD_D, 0.3f), false);
        for (float sx : new float[]{-2.25f, -1.55f}) {
            p.cyl(sx, 0.45f, 1.95f, 0.13f, 0.16f, 0.9f, 6, STONE_D, false);
            p.box(sx, 1.05f, 1.95f, 0.42f, 0.36f, 0.42f, GLOW);
            p.cone(sx, 1.38f, 1.95f, 0.40f, 0.30f, 4, STONE_D);
        }
        if (tier >= 1) p.banner(0, ry - 0.02f, 1.42f, 0.6f, 1.1f, ec);
        damage(p, w - 1.3f, d - 1.7f, base + wallH, hp, 432);
    }

    private static void pagodaRoof(Pen p, float cx, float cy, float cz,
                                   float w, float d, float h, float[] col) {
        float x0 = cx - w / 2, x1 = cx + w / 2, z0 = cz - d / 2, z1 = cz + d / 2;
        float tx0 = cx - w * 0.22f, tx1 = cx + w * 0.22f;
        float tz0 = cz - d * 0.22f, tz1 = cz + d * 0.22f, yt = cy + h;
        p.quad(p.p(x0, cy, z1), p.p(x1, cy, z1), p.p(tx1, yt, tz1), p.p(tx0, yt, tz1), col, 0);
        p.quad(p.p(x1, cy, z0), p.p(x0, cy, z0), p.p(tx0, yt, tz0), p.p(tx1, yt, tz0),
               mul(col, 0.6f), 0);
        p.quad(p.p(x1, cy, z1), p.p(x1, cy, z0), p.p(tx1, yt, tz0), p.p(tx1, yt, tz1),
               mul(col, 0.82f), 0);
        p.quad(p.p(x0, cy, z0), p.p(x0, cy, z1), p.p(tx0, yt, tz1), p.p(tx0, yt, tz0),
               mul(col, 0.7f), 0);
        p.quad(p.p(tx0, yt, tz1), p.p(tx1, yt, tz1), p.p(tx1, yt, tz0), p.p(tx0, yt, tz0),
               mul(col, 1.08f), 0);
        // coins relevés dorés
        for (float[] c : new float[][]{{x0, z1}, {x1, z1}, {x1, z0}, {x0, z0}})
            p.cone(c[0], cy + 0.16f, c[1], 0.13f, 0.34f, 4, GOLD);
    }

    /** Portail : anneau runique, orbes, piliers, voile d'énergie alpha. */
    private static void portal(Pen p, int el, int tier, boolean ready, float hp, boolean guild) {
        float w = 4.4f, d = 3.6f, hs = 1f + tier * 0.08f;
        float[] ec = guild ? GOLD : ELEM[el];
        float[] ec2 = guild ? new float[]{0.15f, 0.65f, 0.95f} : ELEM2[el];
        ground(p, w, d, mix(GRASS_D, ec, 0.20f), true, 1.6f);
        float base = foundation(p, w - 0.6f, d - 0.6f, tier, ec);
        // marches + piliers
        p.box(0, base + 0.10f, 0.55f, 2.6f, 0.2f, 1.1f, STONE);
        for (float sx : new float[]{-1.55f, 1.55f}) {
            p.box(sx, base + 1.15f * hs, -0.25f, 0.62f, 2.3f * hs, 0.85f, STONE);
            p.inkBox(sx, base + 1.15f * hs, -0.25f, 0.62f, 2.3f * hs, 0.85f);
            p.box(sx, base + 2.38f * hs, -0.25f, 0.85f, 0.22f, 1.05f, STONE_D);
            p.octa(sx, base + 2.75f * hs, -0.25f, 0.20f, 0.32f, ec, 5);
            p.window(sx, base + 1.35f * hs, 0.19f, 0.34f, 0.6f, 0, mix(GLOW, ec2, 0.5f));
        }
        // anneau + voile
        float cy = base + 1.95f * hs, r = 1.42f * hs;
        p.torusZ(0, cy, -0.25f, r, 0.17f, mix(STONE, ec, 0.35f), 0);
        p.torusZ(0, cy, -0.18f, r - 0.22f, 0.07f, ec, 5);
        int seg = p.seg(14);
        for (int i = 0; i < seg; i++) { // voile d'énergie
            double a0 = i * 2 * Math.PI / seg, a1 = (i + 1) * 2 * Math.PI / seg;
            float rr = r - 0.28f;
            p.tri(p.p(0, cy, -0.30f),
                  p.p((float) Math.cos(a1) * rr, cy + (float) Math.sin(a1) * rr, -0.30f),
                  p.p((float) Math.cos(a0) * rr, cy + (float) Math.sin(a0) * rr, -0.30f),
                  alpha(mix(ec, ec2, 0.45f), 0.55f), 5);
        }
        for (int i = 0; i < 6; i++) { // runes/orbes sur l'anneau
            double a = i * Math.PI / 3 + 0.3;
            p.octa((float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, -0.05f,
                   0.13f, 0.20f, i % 2 == 0 ? ec : ec2, 5);
        }
        if (guild) { // écusson de guilde au sommet
            p.sphere(0, cy + r + 0.42f, -0.15f, 0.42f, 0.52f, 0.10f, GOLD);
            p.octa(0, cy + r + 0.42f, -0.02f, 0.18f, 0.26f, ec2, 5);
            p.banner(-1.55f, base + 2.25f * hs, 0.30f, 0.52f, 1.1f, ec2);
            p.banner(1.55f, base + 2.25f * hs, 0.30f, 0.52f, 1.1f, ec2);
        }
        if (tier >= 2) for (float sx : new float[]{-2.0f, 2.0f}) {
            p.cyl(sx, 0.5f, 1.35f, 0.07f, 0.07f, 1.0f, 5, WOOD_D, false);
            p.lantern(sx, 1.15f, 1.35f, mix(GLOW, ec2, 0.4f));
        }
        if (ready) readyGlow(p, w, d);
        damage(p, 3.4f, 1.2f, base + 2.3f * hs, hp, 111);
    }

    /** Boutique : auvent rayé, enseigne, étal, caisses, vitrine. */
    private static void shop(Pen p, int tier, boolean ready, float hp, int seed) {
        float w = 4.6f, d = 4.0f, hs = 1f + tier * 0.10f;
        float[] stripe = new float[]{0.98f, 0.45f, 0.65f};
        ground(p, w, d, mix(GRASS_D, PATH, 0.3f), true, 1.8f);
        float base = foundation(p, w, d, tier, stripe);
        float wallH = 2.05f * hs;
        float[] wall = mix(CREAM, stripe, 0.16f);
        p.box(0, base + wallH / 2, -0.35f, w - 0.7f, wallH, d - 1.1f, wall);
        p.inkBox(0, base + wallH / 2, -0.35f, w - 0.7f, wallH, d - 1.1f);
        p.roof(0, base + wallH, -0.35f, w - 0.3f, d - 0.7f, 1.0f * hs,
               hp < 0.99f ? mix(stripe, STONE_D, 0.45f) : mix(stripe, RED, 0.25f), wall, false);
        float dz = -0.35f + (d - 1.1f) / 2;
        p.door(1.15f, base, dz, 0.9f, 1.55f, WOOD_D, true);
        // vitrine lumineuse avec produits
        p.window(-0.85f, base + 1.15f, dz + 0.01f, 1.35f, 1.05f, 0, mix(GLOW, WHITE, 0.35f));
        for (int i = 0; i < 3; i++)
            p.octa(-1.30f + i * 0.45f, base + 0.95f, dz + 0.10f, 0.13f, 0.20f,
                   new float[][]{RED, GOLD, LEAF}[i], 5);
        // auvent rayé incliné
        int stripes = p.q == 0 ? 5 : 7;
        for (int i = 0; i < stripes; i++) {
            float ax = -1.75f + i * (3.5f / stripes) + 3.5f / stripes / 2;
            p.boxT(ax, base + 2.02f, dz + 0.62f, 3.5f / stripes + 0.02f, 0.07f, 1.35f,
                   0, 0.42f, 0, i % 2 == 0 ? stripe : WHITE);
        }
        for (float sx : new float[]{-1.75f, 1.75f})
            p.cyl(sx, base + 0.85f, dz + 1.12f, 0.06f, 0.06f, 1.7f, 5, WOOD_D, false);
        // enseigne pendante : pièce dorée
        p.boxT(-2.05f, base + 2.15f, dz + 0.55f, 0.08f, 0.08f, 0.85f, 0, 0, 0, WOOD_D);
        p.sphere(-2.05f, base + 1.72f, dz + 0.90f, 0.34f, 0.34f, 0.07f, GOLD);
        p.octa(-2.05f, base + 1.72f, dz + 0.99f, 0.13f, 0.18f, stripe, 0);
        // étal : comptoir, fruits, caisses, tonneau
        p.box(-0.85f, 0.42f, dz + 0.95f, 1.9f, 0.84f, 0.65f, WOOD);
        p.box(-0.85f, 0.88f, dz + 0.95f, 2.05f, 0.09f, 0.78f, WOOD_D);
        for (int i = 0; i < (p.q == 0 ? 4 : 7); i++) {
            float fx = -1.65f + i * 0.27f;
            p.sphere(fx, 1.05f, dz + 0.85f + (i % 2) * 0.22f, 0.13f, 0.13f, 0.13f,
                     new float[][]{RED, GOLD, LEAF, new float[]{0.65f, 0.35f, 0.95f}}[i % 4]);
        }
        p.box(1.95f, 0.28f, dz + 0.85f, 0.56f, 0.56f, 0.56f, WOOD);
        p.cyl(1.95f, 0.86f, dz + 0.85f, 0.26f, 0.22f, 0.58f, p.seg(8), WOOD_D, true);
        p.chimney(-1.55f, base + wallH + 0.35f, -1.15f, 0.8f);
        if (tier >= 1) p.banner(1.85f, base + wallH - 0.05f, dz + 0.10f, 0.5f, 0.95f, stripe);
        if (tier >= 2) p.flag(0, base + wallH + 0.95f * hs, -0.35f, 0.85f, stripe);
        if (ready) readyGlow(p, w, d);
        damage(p, w - 0.7f, d - 1.1f, base + wallH, hp, seed);
    }

    /** Mine (id raid générique) : entrée de tunnel, rails, wagonnet, cristaux. */
    private static void mine(Pen p, int tier, boolean ready, float hp) {
        float w = 4.8f, d = 4.2f, hs = 1f + tier * 0.09f;
        ground(p, w, d, mix(DIRT, STONE_D, 0.35f), true, 1.5f);
        // colline rocheuse + bouche de tunnel
        p.sphere(0, 0.02f, -1.15f, 2.35f, 2.15f * hs, 1.55f, mix(STONE_D, DIRT, 0.35f),
                 p.seg(11), p.q == 0 ? 3 : 4, 0.5f);
        p.door(0, 0.08f, 0.28f, 1.35f, 1.95f, mix(INK, STONE_D, 0.2f), false);
        for (float sx : new float[]{-0.85f, 0.85f})
            p.box(sx, 0.95f, 0.42f, 0.24f, 1.9f, 0.24f, WOOD_D);
        p.box(0, 1.98f, 0.42f, 2.0f, 0.26f, 0.26f, WOOD_D);
        p.lantern(-1.15f, 1.55f, 0.55f, GLOW);
        p.lantern(1.15f, 1.55f, 0.55f, GLOW);
        // rails + wagonnet de minerai
        for (float sx : new float[]{-0.32f, 0.32f})
            p.box(sx, 0.07f, 1.55f, 0.09f, 0.07f, 2.5f, INK);
        for (int i = 0; i < 4; i++)
            p.box(0, 0.04f, 0.65f + i * 0.62f, 0.95f, 0.06f, 0.24f, WOOD_D);
        p.box(0, 0.48f, 1.85f, 0.95f, 0.55f, 1.15f, mix(WOOD_D, STONE_D, 0.3f));
        p.sphere(0, 0.82f, 1.85f, 0.42f, 0.24f, 0.52f, GOLD);
        for (float[] wh : new float[][]{{-0.42f, 1.45f}, {0.42f, 1.45f}, {-0.42f, 2.25f}, {0.42f, 2.25f}})
            p.sphere(wh[0], 0.17f, wh[1], 0.07f, 0.17f, 0.17f, INK);
        // cristaux + tas de minerai
        for (float[] c : new float[][]{{-1.95f, 0.9f}, {1.95f, 0.7f}, {-1.65f, -0.2f}}) {
            p.octa(c[0], 0.66f, c[1], 0.26f, 0.62f, new float[]{0.45f, 0.85f, 1f}, 5);
            p.octa(c[0] + 0.32f, 0.46f, c[1] + 0.15f, 0.17f, 0.42f,
                   new float[]{0.75f, 0.55f, 1f}, 5);
        }
        p.cone(1.85f, 0.30f, 1.95f, 0.55f, 0.6f, p.seg(8), mix(STONE_D, GOLD, 0.3f));
        if (tier >= 1) p.flag(0, 2.05f * hs, -1.15f, 0.8f, GOLD);
        if (ready) readyGlow(p, w, d);
        damage(p, 3.6f, 2.0f, 1.9f, hp, 222);
    }

    // --------------------------------------------------- buildingAnimated
    /**
     * Géométrie animée seulement (bornée, ~< 350 triangles), recalculée
     * avec time en secondes : pales du moulin de la ferme, drapeaux qui
     * ondulent, fumée de cheminée, cascade/braises/feuilles selon habitat,
     * cristal de tour qui flotte, orbes de portail en orbite, étincelles
     * de récolte. part=0 (déjà animé CPU), sauf glow/eau.
     */
    public static float[] buildingAnimated(String id, String kind, int element, int level,
                                           float x, float y, float z, float rot, float scale,
                                           int quality, float time) {
        Pen p = new Pen(x, y, z, rot, scale, quality);
        String fam = familyOf(id, kind);
        int se = suffixElement(id);
        int el = se >= 0 ? se : clamp(element, 0, 9);
        int tier = tierOf(level);
        float hs = 1f + tier * 0.10f;
        float t = time;
        switch (fam) {
            case "farm": {
                // pales du moulin (moyeu à 2.95, 3.4*hs-0.15, -1.50)
                float wx = 2.95f, wy = 3.4f * hs - 0.15f, wz = -1.50f;
                float ang = t * 1.6f;
                for (int i = 0; i < 4; i++) {
                    double a = ang + i * Math.PI / 2;
                    float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
                    float bx = wx + dx * 0.95f, by = wy + dy * 0.95f;
                    p.boxT(bx, by, wz, 0.16f, 1.75f, 0.06f, 0, 0, (float) a - 1.5708f, WOOD_D);
                    p.boxT(bx + dx * 0.1f, by + dy * 0.1f, wz + 0.02f, 0.52f, 1.45f, 0.04f,
                           0, 0, (float) a - 1.5708f, i % 2 == 0 ? CREAM : RED);
                }
                p.octa(wx, wy, wz + 0.08f, 0.15f, 0.15f, GOLD, 0);
                smoke(p, -3.05f, 3.1f * hs + 0.6f, -1.95f, t, 0.8f); // silo: poussière de grain
                sparkles(p, 1.85f, 0.55f, 3.3f, 3.9f, t, GOLD);       // récolte qui scintille
                break;
            }
            case "habitat": {
                float dx = 1.65f, dz = -0.75f;
                switch (el) {
                    case 0: // braises montantes
                        particles(p, dx, 1.25f, dz, 1.5f, t, new float[]{1f, 0.55f, 0.15f}, 10, 0.55f);
                        break;
                    case 1: // cascade qui coule + anneaux bassin
                        for (int i = 0; i < 3; i++) {
                            float off = ((t * 0.9f + i * 0.33f) % 1f);
                            float yy = 1.55f - off * 0.95f;
                            p.quad(p.p(dx - 0.36f, yy, -0.55f + dz + 0.75f + off * 0.45f),
                                   p.p(dx + 0.36f, yy, -0.55f + dz + 0.75f + off * 0.45f),
                                   p.p(dx + 0.40f, yy - 0.22f, -0.55f + dz + 0.82f + off * 0.45f),
                                   p.p(dx - 0.40f, yy - 0.22f, -0.55f + dz + 0.82f + off * 0.45f),
                                   alpha(mix(WATER, WHITE, 0.5f), 0.8f), 6);
                        }
                        float rr = 0.25f + ((t * 0.5f) % 1f) * 0.75f;
                        p.ring(dx, 0.66f, dz + 0.55f, rr, rr + 0.09f, alpha(WHITE, 0.55f), 6);
                        break;
                    case 2: // feuilles qui tombent en tournoyant
                        particles(p, dx, 3.4f * hs, dz, -2.6f, t, LEAF, 9, 1.1f);
                        break;
                    case 3: // poussière dorée des terrasses
                        particles(p, dx, 1.9f, dz - 0.5f, 0.9f, t, GOLD, 7, 0.8f);
                        break;
                    case 4: // étincelles entre paratonnerres
                        for (int i = 0; i < 5; i++) {
                            float ph = hash(i * 31 + (int) (t * 3));
                            float sx = dx - 0.85f + ph * 1.7f;
                            float sy = 2.3f + hash(i * 17 + (int) (t * 3)) * 0.9f;
                            p.octa(sx, sy, dz + 0.2f, 0.07f, 0.14f, ELEM[4], 5);
                        }
                        break;
                    case 5: // neige douce
                        particles(p, dx, 3.0f, dz, -1.8f, t, WHITE, 10, 1.2f);
                        break;
                    case 6: // rayons tournants du soleil
                        for (int i = 0; i < 6; i++) {
                            double a = t * 0.7 + i * Math.PI / 3;
                            p.boxT(dx + (float) Math.cos(a) * 0.62f, 3.05f * hs + (float) Math.sin(a) * 0.62f,
                                   dz, 0.10f, 0.42f, 0.05f, 0, 0, (float) a - 1.5708f, GOLD);
                        }
                        break;
                    case 7: // lucioles de lune
                        particles(p, dx, 1.6f, dz, 0.7f, t, new float[]{0.55f, 0.98f, 0.9f}, 9, 1.0f);
                        break;
                    case 8: // engrenages qui tournent + fumée cheminée
                        gearSpin(p, dx - 0.55f, 1.15f, dz - 0.45f, 0.72f, t * 1.2f,
                                 mix(ELEM[8], GOLD, 0.35f));
                        gearSpin(p, dx + 0.62f, 0.80f, dz - 0.25f, 0.50f, -t * 1.7f,
                                 mix(ELEM[8], STONE_D, 0.3f));
                        smoke(p, dx + 0.85f, 2.45f * hs, dz + 0.75f, t, 1f);
                        break;
                    default: // esprit : orbes en orbite
                        for (int i = 0; i < 3; i++) {
                            double a = t * 0.9 + i * 2.1;
                            p.sphere(dx + (float) Math.cos(a) * 1.25f,
                                     1.9f + (float) Math.sin(t * 1.7 + i * 2.1) * 0.35f,
                                     dz + (float) Math.sin(a) * 1.25f, 0.17f, 0.17f, 0.17f,
                                     i % 2 == 0 ? ELEM[9] : ELEM2[9]);
                        }
                        break;
                }
                wavingFlag(p, -1.55f, 0.45f + 1.75f * hs + 0.85f * hs, -1.15f, t, ELEM[el]);
                break;
            }
            case "tower": {
                float topY = 0.45f + 3.6f * (1f + tier * 0.14f);
                float bob = (float) Math.sin(t * 2.2f) * 0.12f;
                if (el % 5 == 0) {
                    p.octa(0, topY + 1.33f + bob, 0, 0.40f, 0.66f, ELEM[el], 5);
                    double a = t * 1.8;
                    p.octa((float) Math.cos(a) * 0.75f, topY + 1.1f + bob,
                           (float) Math.sin(a) * 0.75f, 0.11f, 0.17f, ELEM2[el], 5);
                } else {
                    sparkles(p, 0, topY + 0.9f, 1.6f, 1.6f, t, ELEM[el]);
                }
                wavingFlag(p, 0.78f, topY + 0.1f, 0.95f, t, ELEM[el]);
                break;
            }
            case "portal": {
                float cy = 0.45f + 1.95f * hs, r = 1.42f * hs;
                for (int i = 0; i < 4; i++) {
                    double a = t * 1.4 + i * Math.PI / 2;
                    p.octa((float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, -0.02f,
                           0.14f, 0.22f, i % 2 == 0 ? ELEM[el] : ELEM2[el], 5);
                }
                float pulse = 0.45f + 0.18f * (float) Math.sin(t * 3f);
                p.disc(0, cy, -0.28f, r - 0.35f, r - 0.35f, alpha(ELEM2[el], pulse * 0.5f), 5);
                break;
            }
            case "barracks":
                smoke(p, 1.40f, 0.45f + 0.6f + 1.5f * hs + 0.15f, 0.50f, t, 1f);
                sparkles(p, 1.40f, 1.2f, 0.9f, 0.9f, t, new float[]{1f, 0.6f, 0.15f});
                break;
            case "lab":
                smoke(p, -1.85f, 0.45f + 0.9f + 1.7f * hs + 0.15f, -1.35f, t, 0.9f);
                particles(p, -0.55f, 0.45f + 1.95f * hs + 0.6f, -0.25f, 1.1f, t,
                          new float[]{0.25f, 0.92f, 0.55f}, 7, 0.6f);
                break;
            case "civic":
                wavingFlag(p, 0, 0.45f + 2.3f * hs + 0.55f + 2.0f * hs + 1.25f * hs, 0, t,
                           new float[]{0.15f, 0.65f, 0.95f});
                if (tier >= 3) smoke(p, -1.55f, 0.45f + 2.3f * hs + 1.5f, -0.7f, t, 0.8f);
                break;
            case "altar":
                particles(p, 0, 1.6f, 0.85f, 1.3f, t, GOLD, 8, 1.3f);
                break;
            case "nursery":
                sparkles(p, 0, 1.3f, 3.6f, 3.6f, t, new float[]{1f, 0.62f, 0.78f});
                break;
            case "vault": case "granary": case "shop": case "museum":
            case "temple": case "mine":
                sparkles(p, 0, 1.1f, 3.4f, 3.4f, t, GOLD);
                if (fam.equals("shop")) smoke(p, -1.55f, 0.45f + 2.05f * hs + 1.25f, -1.15f, t, 0.7f);
                break;
            case "wall": case "gate": {
                // flammes de torche qui dansent
                float[] xs = fam.equals("wall") ? new float[]{-2.4f, 0f, 2.4f}
                                                : new float[]{-1.25f, 1.25f};
                float fy = fam.equals("wall") ? 0.32f + 2.5f * hs + 1.1f : 2.2f;
                for (int i = 0; i < xs.length; i++) {
                    float fl = 1f + 0.25f * (float) Math.sin(t * 9 + i * 2.3);
                    p.cone(xs[i], fy, fam.equals("wall") ? 0f : 0.95f, 0.15f, 0.42f * fl, 6,
                           new float[]{1f, 0.55f, 0.12f});
                    p.octa(xs[i], fy - 0.05f, fam.equals("wall") ? 0f : 0.95f, 0.08f, 0.13f, GLOW, 5);
                }
                break;
            }
            default:
                sparkles(p, 0, 1.2f, 3f, 3f, t, GOLD);
                break;
        }
        return p.b.build();
    }

    private static void smoke(Pen p, float cx, float cy, float cz, float t, float s) {
        int n = p.q == 0 ? 4 : 6;
        for (int i = 0; i < n; i++) {
            float ph = (t * 0.35f + i / (float) n) % 1f;
            float r = (0.16f + ph * 0.34f) * s;
            float drift = ph * 0.55f * s;
            p.octa(cx + drift + (float) Math.sin(t * 1.3 + i * 2.1) * 0.08f,
                   cy + ph * 1.5f * s, cz + drift * 0.4f, r, r * 0.85f,
                   alpha(new float[]{0.92f, 0.90f, 0.96f}, 0.55f * (1f - ph)), 4);
        }
    }

    private static void particles(Pen p, float cx, float cy, float cz, float rise,
                                  float t, float[] col, int n, float spread) {
        int count = p.q == 0 ? n / 2 : n;
        for (int i = 0; i < count; i++) {
            float ph = (t * 0.45f + hash(i * 41)) % 1f;
            double a = hash(i * 13) * 6.28 + t * 0.8;
            float rr = spread * (0.3f + hash(i * 7) * 0.7f);
            float px = cx + (float) Math.cos(a) * rr;
            float pz = cz + (float) Math.sin(a) * rr;
            float py = cy + rise * ph;
            if (py < 0.12f) py = 0.12f;
            float r = 0.055f + hash(i * 3) * 0.05f;
            p.octa(px, py, pz, r, r * 1.5f, alpha(col, 0.9f), 4);
        }
    }

    private static void sparkles(Pen p, float cx, float cy, float w, float d,
                                 float t, float[] col) {
        int n = p.q == 0 ? 5 : 8;
        for (int i = 0; i < n; i++) {
            float ph = (t * 0.8f + hash(i * 53)) % 1f;
            float px = cx + (hash(i * 29) - 0.5f) * w;
            float pz = (hash(i * 37) - 0.5f) * d;
            float py = cy + Math.abs((float) Math.sin(t * 2.4 + i * 1.7)) * 0.8f;
            float r = 0.07f * (1f - ph * 0.5f);
            p.octa(px, py, pz, r, r * 1.8f, alpha(col, 0.95f), 5);
        }
    }

    private static void wavingFlag(Pen p, float cx, float topY, float cz, float t, float[] col) {
        // drapeau en 3 segments ondulants (remplace visuellement le statique)
        float fw = 0.95f, fh = 0.52f;
        int segN = 3;
        for (int i = 0; i < segN; i++) {
            float x0 = cx + fw * i / segN, x1 = cx + fw * (i + 1) / segN;
            float w0 = (float) Math.sin(t * 6 - i * 1.2) * 0.07f * i;
            float w1 = (float) Math.sin(t * 6 - (i + 1) * 1.2) * 0.07f * (i + 1);
            float taper = 1f - i * 0.22f;
            p.quad2(p.p(x0, topY, cz + w0), p.p(x1, topY - fh * 0.16f * (i + 1) / segN, cz + w1),
                    p.p(x1, topY - fh * taper, cz + w1), p.p(x0, topY - fh * (1f - (i - 1) * 0.0f), cz + w0),
                    i == 1 ? mix(col, WHITE, 0.25f) : col, 0);
        }
    }

    private static void gearSpin(Pen p, float cx, float cy, float cz, float r,
                                 float ang, float[] col) {
        p.sphere(cx, cy, cz, r, r, r * 0.28f, col);
        int teeth = p.q == 2 ? 8 : 6;
        for (int i = 0; i < teeth; i++) {
            double a = ang + i * 2 * Math.PI / teeth;
            p.boxT(cx + (float) Math.cos(a) * r * 1.02f, cy + (float) Math.sin(a) * r * 1.02f, cz,
                   r * 0.34f, r * 0.34f, r * 0.30f, 0, 0, (float) a, col);
        }
        p.sphere(cx, cy, cz + r * 0.30f, r * 0.30f, r * 0.30f, r * 0.14f, INK);
    }

    // ---------------------------------------------------------------- decor
    /** Décor posé au sol selon item (contains) : arbre, rocher, lampadaire,
     *  fontaine, fleur, champignon, pont, panneau ; défaut buisson fleuri. */
    public static float[] decor(String item, int element, float x, float y, float z,
                                float rot, float scale, int quality) {
        Pen p = new Pen(x, y, z, rot, scale, quality);
        decorInto(p, item, clamp(element, 0, 9));
        return p.b.build();
    }

    private static void decorInto(Pen p, String item, int el) {
        String s = norm(item);
        float[] ec = ELEM[el];
        if (s.contains("arbre") || s.contains("tree") || s.contains("sapin")
                || s.contains("palmier")) {
            p.disc(0.22f, 0.02f, 0.18f, 1.05f, 0.95f, SHADOW, 0);
            p.disc(0, 0.01f, 0, 0.85f, 0.85f, GRASS_D, 0);
            if (s.contains("sapin")) {
                p.cyl(0, 0.45f, 0, 0.16f, 0.13f, 0.9f, 6, WOOD_D, false);
                p.cone(0, 1.45f, 0, 1.0f, 1.5f, p.seg(8), LEAF_D);
                p.cone(0, 2.35f, 0, 0.75f, 1.3f, p.seg(8), LEAF);
                p.cone(0, 3.15f, 0, 0.48f, 1.05f, p.seg(8), mix(LEAF, GOLD, 0.15f));
                p.octa(0, 3.85f, 0, 0.12f, 0.18f, GOLD, 5);
            } else if (s.contains("palmier")) {
                p.boxT(0.18f, 1.40f, 0, 0.20f, 2.7f, 0.20f, 0, 0, -0.13f, WOOD);
                for (int i = 0; i < 6; i++) {
                    double a = i * Math.PI / 3 + 0.3;
                    float ex = 0.36f + (float) Math.cos(a) * 1.25f;
                    float ez = (float) Math.sin(a) * 1.25f;
                    p.quad2(p.p(0.36f, 2.78f, 0), p.p(ex, 2.45f, ez),
                            p.p(ex * 1.06f, 2.05f, ez * 1.06f), p.p(0.36f, 2.55f, 0), LEAF, 3);
                }
                p.sphere(0.36f, 2.62f, 0, 0.22f, 0.20f, 0.22f, WOOD_D);
            } else {
                bigTree(p, 0, 0, 1.0f, el == 7 ? mix(ec, LEAF_D, 0.4f) : LEAF, LEAF_D);
            }
        } else if (s.contains("rocher") || s.contains("pierre") || s.contains("rock")
                || s.contains("cristal")) {
            p.disc(0.2f, 0.02f, 0.16f, 0.95f, 0.8f, SHADOW, 0);
            p.sphere(0, 0.63f, 0, 0.78f, 0.62f, 0.68f, STONE_D);
            p.sphere(0.55f, 0.39f, 0.35f, 0.45f, 0.38f, 0.42f, STONE);
            p.sphere(-0.55f, 0.31f, 0.30f, 0.36f, 0.30f, 0.34f, mix(STONE, STONE_D, 0.5f));
            p.sphere(0.1f, 0.92f, -0.1f, 0.42f, 0.34f, 0.40f, mix(STONE, WHITE, 0.2f));
            if (s.contains("cristal") || el == 9 || el == 5) {
                p.octa(0.45f, 0.85f, -0.25f, 0.20f, 0.48f, ec, 5);
                p.octa(-0.35f, 0.65f, -0.35f, 0.14f, 0.34f, ELEM2[el], 5);
            }
            if (p.q > 0) p.sphere(-0.15f, 1.05f, 0.28f, 0.30f, 0.16f, 0.28f, LEAF); // mousse
        } else if (s.contains("lamp") || s.contains("lanterne") || s.contains("reverbere")) {
            p.disc(0.15f, 0.02f, 0.12f, 0.55f, 0.5f, SHADOW, 0);
            p.cyl(0, 0.14f, 0, 0.30f, 0.22f, 0.28f, p.seg(8), STONE_D, true);
            p.cyl(0, 1.25f, 0, 0.07f, 0.055f, 2.2f, 6, INK, false);
            p.cyl(0, 1.55f, 0, 0.13f, 0.13f, 0.10f, 6, GOLD, false);
            p.lantern(0, 2.62f, 0, mix(GLOW, ELEM2[el], 0.25f));
            p.disc(0, 0.03f, 0, 0.85f, 0.85f, alpha(GLOW, 0.28f), 5); // halo au sol
        } else if (s.contains("fontaine") || s.contains("fountain")) {
            p.disc(0.25f, 0.02f, 0.2f, 1.5f, 1.35f, SHADOW, 0);
            p.cyl(0, 0.32f, 0, 1.30f, 1.18f, 0.64f, p.seg(11), STONE, false);
            p.cyl(0, 0.68f, 0, 1.34f, 1.34f, 0.14f, p.seg(11), STONE_D, false);
            p.disc(0, 0.62f, 0, 1.14f, 1.14f, WATER, 6);
            p.cyl(0, 0.95f, 0, 0.20f, 0.14f, 0.7f, p.seg(8), STONE_D, false);
            p.cyl(0, 1.38f, 0, 0.55f, 0.38f, 0.22f, p.seg(9), STONE, true);
            p.disc(0, 1.50f, 0, 0.46f, 0.46f, WATER, 6);
            p.octa(0, 1.85f, 0, 0.15f, 0.26f, mix(WATER, WHITE, 0.4f), 6);
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + 0.4;
                float sx = (float) Math.cos(a) * 0.62f, sz = (float) Math.sin(a) * 0.62f;
                p.quad2(p.p(sx * 0.7f, 1.45f, sz * 0.7f), p.p(sx, 1.45f, sz),
                        p.p(sx * 1.25f, 0.62f, sz * 1.25f), p.p(sx * 0.95f, 0.62f, sz * 0.95f),
                        alpha(mix(WATER, WHITE, 0.4f), 0.8f), 6);
            }
        } else if (s.contains("fleur") || s.contains("flower")) {
            p.disc(0.1f, 0.02f, 0.08f, 0.6f, 0.55f, SHADOW, 0);
            p.disc(0, 0.01f, 0, 0.62f, 0.62f, GRASS_D, 0);
            int n = p.q == 0 ? 4 : 7;
            for (int i = 0; i < n; i++) {
                double a = i * 2.4;
                float fx = (float) Math.cos(a) * 0.38f, fz = (float) Math.sin(a) * 0.38f;
                float fh = 0.42f + hash(i * 7) * 0.3f;
                p.cyl(fx, fh / 2, fz, 0.035f, 0.03f, fh, 4, LEAF_D, false);
                float[] pc = new float[][]{new float[]{1f, 0.5f, 0.7f}, GOLD,
                        new float[]{0.7f, 0.5f, 1f}, WHITE}[i % 4];
                for (int k = 0; k < 5; k++) {
                    double pa = k * 2 * Math.PI / 5;
                    p.sphere(fx + (float) Math.cos(pa) * 0.13f, fh + 0.05f,
                             fz + (float) Math.sin(pa) * 0.13f, 0.10f, 0.05f, 0.10f, pc);
                }
                p.sphere(fx, fh + 0.09f, fz, 0.08f, 0.07f, 0.08f, GOLD);
            }
        } else if (s.contains("champignon") || s.contains("mushroom")) {
            p.disc(0.15f, 0.02f, 0.12f, 0.8f, 0.7f, SHADOW, 0);
            float[][] shrooms = {{0f, 0f, 1f}, {0.55f, 0.35f, 0.62f}, {-0.5f, 0.4f, 0.5f}};
            for (float[] m : shrooms) {
                float ms = m[2];
                p.cyl(m[0], 0.38f * ms, m[1], 0.20f * ms, 0.26f * ms, 0.76f * ms, p.seg(8), CREAM, false);
                p.dome(m[0], 0.72f * ms, m[1], 0.62f * ms, 0.45f * ms,
                       el == 7 ? mix(ec, RED, 0.3f) : RED);
                for (int i = 0; i < 4; i++) {
                    double a = i * 1.7 + ms;
                    p.sphere(m[0] + (float) Math.cos(a) * 0.38f * ms,
                             (0.72f + 0.30f) * ms, m[1] + (float) Math.sin(a) * 0.38f * ms,
                             0.09f * ms, 0.05f * ms, 0.09f * ms, WHITE);
                }
            }
        } else if (s.contains("pont") || s.contains("bridge")) {
            p.disc(0, 0.01f, 0, 2.2f, 1.1f, mix(WATER, GRASS_D, 0.35f), 6);
            int planks = p.q == 0 ? 6 : 9;
            for (int i = 0; i < planks; i++) {
                float t = i / (float) (planks - 1);
                float px = -1.9f + t * 3.8f;
                float py = 0.28f + (float) Math.sin(t * Math.PI) * 0.55f;
                float pitch = (float) Math.cos(t * Math.PI) * 0.42f;
                p.boxT(px, py, 0, 0.44f, 0.09f, 1.5f, 0, 0, pitch, i % 2 == 0 ? WOOD : mix(WOOD, CREAM, 0.25f));
            }
            for (float sz : new float[]{-0.68f, 0.68f}) {
                for (int i = 0; i < 4; i++) {
                    float t = i / 3f;
                    float px = -1.9f + t * 3.8f;
                    float py = 0.28f + (float) Math.sin(t * Math.PI) * 0.55f;
                    p.cyl(px, py + 0.32f, sz, 0.06f, 0.06f, 0.65f, 5, WOOD_D, false);
                }
                p.boxT(-0.95f, 1.02f, sz, 2.1f, 0.08f, 0.08f, 0, 0, 0.30f, WOOD_D);
                p.boxT(0.95f, 1.02f, sz, 2.1f, 0.08f, 0.08f, 0, 0, -0.30f, WOOD_D);
            }
            p.lantern(-1.9f, 1.05f, 0.68f, GLOW);
            p.lantern(1.9f, 1.05f, -0.68f, GLOW);
        } else if (s.contains("panneau") || s.contains("sign")) {
            p.disc(0.12f, 0.02f, 0.1f, 0.55f, 0.5f, SHADOW, 0);
            p.cyl(0, 0.85f, 0, 0.08f, 0.07f, 1.7f, 6, WOOD_D, false);
            p.box(0.28f, 1.55f, 0, 1.15f, 0.42f, 0.09f, WOOD);
            p.tri2(p.p(0.85f, 1.34f, 0), p.p(0.85f, 1.76f, 0), p.p(1.22f, 1.55f, 0), WOOD, 0);
            p.box(-0.22f, 1.08f, 0, 0.95f, 0.36f, 0.09f, mix(WOOD, CREAM, 0.3f));
            p.tri2(p.p(-0.70f, 0.90f, 0), p.p(-0.70f, 1.26f, 0), p.p(-1.02f, 1.08f, 0),
                   mix(WOOD, CREAM, 0.3f), 0);
            p.octa(0.28f, 1.55f, 0.07f, 0.11f, 0.15f, ec, 5);
            p.cone(0, 1.82f, 0, 0.20f, 0.24f, 4, RED);
            p.sphere(0.35f, 0.20f, 0.35f, 0.28f, 0.20f, 0.28f, LEAF);
        } else { // buisson fleuri par défaut
            p.disc(0.18f, 0.02f, 0.14f, 0.85f, 0.75f, SHADOW, 0);
            p.sphere(0, 0.56f, 0, 0.72f, 0.55f, 0.72f, LEAF);
            p.sphere(-0.5f, 0.38f, 0.3f, 0.45f, 0.36f, 0.45f, LEAF_D);
            p.sphere(0.5f, 0.40f, -0.25f, 0.48f, 0.38f, 0.48f, mix(LEAF, GOLD, 0.15f));
            for (int i = 0; i < (p.q == 0 ? 4 : 8); i++) {
                double a = i * 1.35;
                p.sphere((float) Math.cos(a) * 0.62f, 0.62f + (i % 3) * 0.22f,
                         (float) Math.sin(a) * 0.62f, 0.09f, 0.09f, 0.09f,
                         i % 2 == 0 ? new float[]{1f, 0.55f, 0.75f} : GOLD);
            }
        }
    }

    /** Ruines au sol : murs brisés, poutres, pierres, braises. */
    public static float[] rubble(float x, float y, float z, float radius, int quality) {
        Pen p = new Pen(x, y, z, 0f, Math.max(0.2f, radius), quality);
        p.disc(0, 0.01f, 0, 1.25f, 1.15f, mix(DIRT, STONE_D, 0.45f), 0);
        p.disc(0.25f, 0.02f, 0.2f, 1.1f, 0.95f, SHADOW, 0);
        // pan de mur brisé (hauteur en dents de scie)
        float[] heights = {1.15f, 0.85f, 0.55f, 0.95f, 0.65f};
        for (int i = 0; i < heights.length; i++) {
            float wx = -0.95f + i * 0.48f;
            p.box(wx, heights[i] / 2, -0.55f, 0.46f, heights[i], 0.42f,
                  i % 2 == 0 ? STONE_D : mix(STONE, STONE_D, 0.5f));
        }
        p.boxT(0.75f, 0.42f, 0.15f, 0.9f, 0.55f, 0.42f, 0.6f, 0, 0.18f, STONE_D);
        p.boxT(-0.35f, 0.20f, 0.55f, 1.7f, 0.15f, 0.15f, 0.45f, 0, 0.06f, WOOD_D);
        p.boxT(0.25f, 0.18f, 0.85f, 1.3f, 0.13f, 0.13f, -0.7f, 0, -0.05f, mix(WOOD_D, INK, 0.3f));
        int stones = p.q == 0 ? 6 : 11;
        for (int i = 0; i < stones; i++) {
            double a = hash(i * 19) * 6.28;
            float rr = 0.35f + hash(i * 23) * 0.85f;
            float r = 0.10f + hash(i * 29) * 0.17f;
            p.sphere((float) Math.cos(a) * rr, r * 0.64f, (float) Math.sin(a) * rr * 0.85f,
                     r, r * 0.62f, r, i % 3 == 0 ? WOOD_D : STONE_D);
        }
        // braises + fumée figée en particules glow
        for (int i = 0; i < 4; i++)
            p.octa(-0.5f + i * 0.32f, 0.16f, 0.25f + (i % 2) * 0.3f, 0.07f, 0.10f,
                   new float[]{1f, 0.5f, 0.12f}, 5);
        p.cone(0.55f, 0.22f, -0.15f, 0.34f, 0.44f, p.seg(7), mix(DIRT, INK, 0.35f));
        return p.b.build();
    }

    // ----------------------------------------------------------------- pets
    /**
     * Pet procédural, pieds exactement à y (ombre au sol même en vol).
     * Plans 0..15 : 0 quadrupède, 1 serpent, 2 oiseau, 3 crabe, 4 renard,
     * 5 dragon ailé, 6 lanterne, 7 tortue, 8 félin, 9 loup,
     * 10 poisson volant, 11 golem, 12 papillon, 13 cheval, 14 grenouille,
     * 15 hibou. Stage 0..9 : bébé (grosse tête) -> collier, cristaux,
     * armure, couronne + aura. shiny = palette dorée/irisée.
     * Animation racine seulement : walkPhase fait swinguer pattes/ailes/
     * queue et bob le corps dans la géométrie, pas de rig/squelette.
     * Budget visé q1 < 700 triangles.
     */
    public static float[] pet(int plan, int element, int stage, int seed, boolean shiny,
                              float x, float y, float z, float rot, float scale,
                              float walkPhase, boolean flying, int quality) {
        Pen p = new Pen(x, y, z, rot, scale, quality);
        PetCtx c = new PetCtx(p, clamp(element, 0, 9), clamp(stage, 0, 9), seed,
                              shiny, walkPhase, flying);
        int pl = ((plan % 16) + 16) % 16;
        // ombre de contact au sol (même en vol : plus petite et pâle)
        float shR = flying ? 0.52f : 0.72f;
        p.disc(0.10f, 0.02f, 0.08f, shR, shR * 0.82f,
               alpha(SHADOW, flying ? 0.20f : 0.32f), 0);
        if (c.stage >= 8) p.ring(0, 0.03f, 0, 0.78f, 0.90f, alpha(GOLD, 0.85f), 5);
        switch (pl) {
            case 0: petQuadruped(c, 1.0f, 0.34f, false); break;
            case 1: petSerpent(c); break;
            case 2: petBird(c); break;
            case 3: petCrab(c); break;
            case 4: petFox(c); break;
            case 5: petDragon(c); break;
            case 6: petLantern(c); break;
            case 7: petTurtle(c); break;
            case 8: petFeline(c); break;
            case 9: petWolf(c); break;
            case 10: petFish(c); break;
            case 11: petGolem(c); break;
            case 12: petButterfly(c); break;
            case 13: petHorse(c); break;
            case 14: petFrog(c); break;
            default: petOwl(c); break;
        }
        return p.b.build();
    }

    private static final class PetCtx {
        final Pen p;
        final float[] prim, sec, belly, dark, accent;
        final int stage, seed, el;
        final float phase, lift, bob, headScale, wingScale;
        final boolean flying, shiny;

        PetCtx(Pen p, int el, int stage, int seed, boolean shiny, float phase, boolean flying) {
            this.p = p; this.el = el; this.stage = stage; this.seed = seed;
            this.shiny = shiny; this.phase = phase; this.flying = flying;
            float v = hash(seed * 31 + 7);
            if (shiny) {
                float[][] iri = {{1f, 0.80f, 0.25f}, {1f, 0.62f, 0.85f}, {0.55f, 0.92f, 1f}};
                prim = mix(iri[Math.abs(seed) % 3], GOLD, 0.45f);
                sec = mix(WHITE, GOLD, 0.35f);
                accent = iri[(Math.abs(seed) + 1) % 3];
            } else {
                prim = mix(ELEM[el], ELEM2[el], v * 0.28f);
                sec = ELEM2[el];
                accent = ELEM2[el];
            }
            belly = mix(CREAM, sec, 0.22f);
            dark = mix(prim, INK, 0.38f);
            lift = flying ? 0.85f : 0f;
            bob = Math.abs((float) Math.sin(phase)) * (flying ? 0.10f : 0.045f);
            headScale = stage == 0 ? 1.28f : (stage == 1 ? 1.14f : 1f);
            wingScale = 0.8f + stage * 0.055f;
        }

        /** Patte : hanche -> pied au sol (swing walkPhase), patte + coussinet. */
        void leg(float hx, float hipY, float hz, float r, float phaseOff, float[] col) {
            float sw = (float) Math.sin(phase + phaseOff);
            float footZ = hz + (flying ? -0.22f : sw * 0.20f);
            float footY = flying ? lift + 0.18f
                                 : Math.max(0f, (float) Math.cos(phase + phaseOff)) * 0.13f;
            float len = Math.max(0.15f, hipY - footY);
            float pitch = -(float) Math.asin(clampf((footZ - hz) / len, -0.8f, 0.8f));
            p.boxT(hx, (hipY + footY) / 2 + 0.04f, (hz + footZ) / 2,
                   r * 2, len, r * 2.1f, 0, pitch, 0, col);
            p.box(hx, footY + 0.05f, footZ + 0.05f, r * 2.2f, 0.10f, r * 3.0f, belly);
        }

        void legs4(float hipY, float spreadX, float spreadZ, float r, float[] col) {
            leg(-spreadX, hipY, spreadZ, r, 0f, col);
            leg(spreadX, hipY, spreadZ, r, (float) Math.PI, col);
            leg(-spreadX, hipY, -spreadZ, r, (float) Math.PI, col);
            leg(spreadX, hipY, -spreadZ, r, 0f, col);
        }

        /** Œil anime : ovale sombre + reflet. dirZ = avant du visage. */
        void eye(float ex, float ey, float ez, float r) {
            p.sphere(ex, ey, ez, r * 0.82f, r * 1.15f, r * 0.55f, INK);
            p.sphere(ex + r * 0.28f, ey + r * 0.42f, ez + r * 0.42f,
                     r * 0.30f, r * 0.30f, r * 0.22f, WHITE);
        }
        void eyes(float hx, float hy, float hz, float spread, float r) {
            eye(hx - spread, hy, hz, r);
            eye(hx + spread, hy, hz, r);
            // joues rosées anime
            float[] cheek = alpha(new float[]{1f, 0.55f, 0.65f}, 0.85f);
            p.sphere(hx - spread * 1.55f, hy - r * 1.15f, hz - r * 0.25f,
                     r * 0.75f, r * 0.45f, r * 0.4f, cheek);
            p.sphere(hx + spread * 1.55f, hy - r * 1.15f, hz - r * 0.25f,
                     r * 0.75f, r * 0.45f, r * 0.4f, cheek);
        }

        /** Aile membraneuse (dragon/oiseau/papillon), battement walkPhase. */
        void wing(float sx, float wy, float wz, float size, float[] col, float[] col2) {
            float flap = flying ? (float) Math.sin(phase * 2.2f) * 0.55f
                                : (float) Math.sin(phase) * 0.14f;
            float tipY = wy + size * (0.42f + flap);
            float tipX = sx + Math.signum(sx) * size * 1.25f;
            float[] root = p.p(sx, wy, wz);
            float[] tip = p.p(tipX, tipY, wz - size * 0.35f);
            float[] mid = p.p(sx + Math.signum(sx) * size * 0.72f,
                              wy - size * 0.18f + flap * size * 0.5f, wz - size * 0.85f);
            float[] low = p.p(sx, wy - size * 0.42f, wz - size * 0.55f);
            p.tri2(root, tip, mid, col, 0);
            p.tri2(root, mid, low, col2, 0);
            // bras d'aile + griffe
            p.boxT((sx + tipX) / 2, (wy + tipY) / 2, wz - size * 0.17f,
                   size * 1.3f, 0.09f, 0.09f, 0, 0,
                   (float) Math.atan2(tipY - wy, Math.abs(tipX - sx)) * Math.signum(sx), dark);
            p.cone(tipX, tipY + 0.08f, wz - size * 0.35f, 0.06f, 0.18f, 4, belly);
        }

        /** Queue en segments coniques, ondulation walkPhase. */
        void tail(float tx, float ty, float tz, float len, float r, float[] col,
                  float[] tipCol, boolean up) {
            int segN = 3;
            float px = tx, py = ty, pz = tz;
            for (int i = 0; i < segN; i++) {
                float t = (i + 1) / (float) segN;
                float wag = (float) Math.sin(phase * 1.6f - i * 0.9f) * 0.10f * t;
                float nx = tx + wag;
                float ny = ty + (up ? len * 0.55f * t : -len * 0.18f * t + t * t * len * 0.30f);
                float nz = tz - len * t;
                float rr = r * (1f - t * 0.45f);
                p.sphere((px + nx) / 2, (py + ny) / 2, (pz + nz) / 2,
                         rr, rr, len / segN * 0.62f, i == segN - 1 ? tipCol : col);
                px = nx; py = ny; pz = nz;
            }
        }

        void crest(float cx, float cy, float cz0, float cz1, int n, float size, float[] col) {
            for (int i = 0; i < n; i++) {
                float t = n == 1 ? 0 : i / (float) (n - 1);
                float cz = cz0 + (cz1 - cz0) * t;
                float s = size * (1f - Math.abs(t - 0.4f) * 0.7f);
                p.cone(cx, cy + s * 0.4f - t * 0.10f, cz, s * 0.42f, s, 4, col);
            }
        }

        void spots(float cy, float cz, float rx, float rz, int n) {
            for (int i = 0; i < n; i++) {
                double a = hash(seed + i * 43) * 6.28;
                float sx = (float) Math.cos(a) * rx;
                float sz = cz + (float) Math.sin(a) * rz;
                float sy = cy + (hash(seed + i * 17) - 0.25f) * 0.35f;
                p.sphere(sx, sy, sz, 0.10f, 0.08f, 0.10f,
                         i % 2 == 0 ? accent : belly);
            }
        }

        /** Accessoires d'évolution communs (collier/cristaux/armure/couronne). */
        void stageGear(float headX, float headY, float headZ, float headR,
                       float backY, float backZ) {
            if (stage >= 2) { // collier doré + gemme élémentaire
                p.cyl(headX, headY - headR * 0.95f, headZ - headR * 0.55f,
                      headR * 0.92f, headR * 0.92f, 0.13f, p.seg(8), GOLD, false);
                p.octa(headX, headY - headR * 1.05f, headZ + headR * 0.35f,
                       0.10f, 0.15f, accent, 5);
            }
            if (stage >= 4) { // cristaux du dos
                for (int i = 0; i < 3; i++) {
                    float cz = backZ + (i - 1) * 0.30f;
                    float s = 0.16f + (i == 1 ? 0.10f : 0f) + stage * 0.012f;
                    p.octa(0, backY + s * 0.7f, cz, s * 0.55f, s, accent, 5);
                }
            }
            if (stage >= 6) { // épaulières d'armure
                for (float sx : new float[]{-0.42f, 0.42f}) {
                    p.sphere(sx, backY - 0.18f, backZ + 0.38f, 0.24f, 0.20f, 0.28f,
                             mix(ELEM[8], GOLD, 0.4f));
                    p.octa(sx, backY + 0.02f, backZ + 0.38f, 0.08f, 0.13f, GOLD, 5);
                }
            }
            if (stage >= 8) { // couronne
                float cy = headY + headR * 0.92f;
                p.cyl(headX, cy, headZ - headR * 0.1f, headR * 0.62f, headR * 0.68f,
                      0.16f, p.seg(8), GOLD, false);
                for (int i = 0; i < 5; i++) {
                    double a = i * 2 * Math.PI / 5;
                    p.cone(headX + (float) Math.cos(a) * headR * 0.62f, cy + 0.16f,
                           headZ - headR * 0.1f + (float) Math.sin(a) * headR * 0.62f,
                           0.06f, 0.20f, 4, GOLD);
                }
                p.octa(headX, cy + 0.02f, headZ + headR * 0.55f, 0.08f, 0.12f, accent, 5);
            }
        }
    }

    private static void petQuadruped(PetCtx c, float size, float earR, boolean mane) {
        Pen p = c.p;
        float by = 0.62f * size + c.lift + c.bob;
        c.legs4(by - 0.08f, 0.30f * size, 0.42f * size, 0.11f * size, c.dark);
        p.sphere(0, by, -0.05f, 0.46f * size, 0.42f * size, 0.62f * size, c.prim);
        p.sphere(0, by - 0.16f * size, 0.12f, 0.36f * size, 0.32f * size, 0.48f * size, c.belly);
        float hr = 0.36f * size * c.headScale;
        float hy = by + 0.38f * size, hz = 0.62f * size;
        if (mane) p.sphere(0, hy - 0.05f, hz - 0.22f, hr * 1.35f, hr * 1.35f, hr * 0.8f, c.dark);
        p.sphere(0, hy, hz, hr, hr * 0.92f, hr, c.prim);
        p.sphere(0, hy - hr * 0.38f, hz + hr * 0.72f, hr * 0.55f, hr * 0.42f, hr * 0.5f, c.belly);
        p.sphere(0, hy - hr * 0.22f, hz + hr * 1.12f, 0.07f, 0.06f, 0.06f, INK); // truffe
        for (float sx : new float[]{-1f, 1f}) {
            p.cone(sx * hr * 0.62f, hy + hr * 0.95f, hz - hr * 0.15f,
                   earR * size, earR * 2.4f * size, 5, c.dark);
            p.cone(sx * hr * 0.62f, hy + hr * 0.88f, hz - hr * 0.05f,
                   earR * 0.55f * size, earR * 1.5f * size, 5, c.accent);
        }
        c.eyes(0, hy + hr * 0.12f, hz + hr * 0.82f, hr * 0.42f, 0.085f * size);
        c.crest(0, by + 0.40f * size, 0.30f * size, -0.55f * size, 4, 0.20f * size, c.accent);
        c.tail(0, by + 0.15f, -0.62f * size, 0.65f * size, 0.13f * size, c.prim, c.accent, true);
        c.spots(by + 0.1f, -0.1f, 0.44f * size, 0.5f * size, p.q == 2 ? 4 : 3);
        p.octa(0, by - 0.05f, 0.55f * size, 0.10f, 0.15f, c.accent, 5); // gemme poitrail
        c.stageGear(0, hy, hz, hr, by + 0.42f * size, -0.05f);
    }

    private static void petWolf(PetCtx c) { petQuadruped(c, 1.12f, 0.15f, true); }

    private static void petFox(PetCtx c) {
        Pen p = c.p;
        float by = 0.58f + c.lift + c.bob;
        c.legs4(by - 0.06f, 0.26f, 0.38f, 0.09f, c.dark);
        p.sphere(0, by, -0.05f, 0.40f, 0.37f, 0.56f, c.prim);
        p.sphere(0, by - 0.15f, 0.10f, 0.31f, 0.28f, 0.44f, c.belly);
        float hr = 0.33f * c.headScale, hy = by + 0.36f, hz = 0.56f;
        p.sphere(0, hy, hz, hr, hr * 0.9f, hr, c.prim);
        // museau pointu + joues touffues
        p.cone(0, hy - hr * 0.30f, hz + hr * 0.95f, hr * 0.42f, hr * 0.95f, 6, c.belly);
        p.sphere(0, hy - hr * 0.30f, hz + hr * 1.38f, 0.06f, 0.05f, 0.06f, INK);
        for (float sx : new float[]{-1f, 1f}) {
            p.cone(sx * hr * 0.95f, hy - hr * 0.35f, hz, hr * 0.4f, hr * 0.8f, 5, c.belly);
            p.cone(sx * hr * 0.58f, hy + hr * 1.05f, hz - hr * 0.1f, 0.15f, 0.42f, 5, c.dark);
            p.cone(sx * hr * 0.58f, hy + hr * 0.98f, hz, 0.08f, 0.28f, 5,
                   new float[]{1f, 0.6f, 0.7f});
        }
        c.eyes(0, hy + hr * 0.10f, hz + hr * 0.80f, hr * 0.40f, 0.08f);
        // énorme queue touffue à bout blanc
        float wag = (float) Math.sin(c.phase * 1.6f) * 0.12f;
        p.sphere(wag, by + 0.02f, -0.78f, 0.30f, 0.34f, 0.42f, c.prim);
        p.sphere(wag * 1.6f, by + 0.18f, -1.12f, 0.24f, 0.28f, 0.30f, c.belly);
        c.crest(0, by + 0.36f, 0.25f, -0.45f, 3, 0.16f, c.accent);
        c.stageGear(0, hy, hz, hr, by + 0.38f, -0.05f);
    }

    private static void petFeline(PetCtx c) {
        Pen p = c.p;
        float by = 0.56f + c.lift + c.bob;
        c.legs4(by - 0.05f, 0.25f, 0.38f, 0.085f, c.prim);
        p.sphere(0, by, -0.05f, 0.38f, 0.35f, 0.56f, c.prim);
        p.sphere(0, by - 0.14f, 0.10f, 0.29f, 0.26f, 0.44f, c.belly);
        // rayures du dos
        for (int i = 0; i < 3; i++)
            p.box(0, by + 0.30f - i * 0.03f, 0.22f - i * 0.30f, 0.55f, 0.14f, 0.13f, c.dark);
        float hr = 0.32f * c.headScale, hy = by + 0.34f, hz = 0.55f;
        p.sphere(0, hy, hz, hr, hr * 0.9f, hr * 0.95f, c.prim);
        p.sphere(0, hy - hr * 0.42f, hz + hr * 0.65f, hr * 0.5f, hr * 0.36f, hr * 0.42f, c.belly);
        p.sphere(0, hy - hr * 0.28f, hz + hr * 1.0f, 0.055f, 0.045f, 0.05f,
                 new float[]{1f, 0.5f, 0.6f});
        for (float sx : new float[]{-1f, 1f}) {
            p.cone(sx * hr * 0.60f, hy + hr * 0.92f, hz - hr * 0.1f, 0.14f, 0.30f, 4, c.prim);
            p.cone(sx * hr * 0.60f, hy + hr * 0.86f, hz, 0.07f, 0.19f, 4,
                   new float[]{1f, 0.6f, 0.7f});
        }
        c.eyes(0, hy + hr * 0.12f, hz + hr * 0.80f, hr * 0.42f, 0.085f);
        // longue queue recourbée
        float wag = (float) Math.sin(c.phase * 1.8f) * 0.14f;
        p.sphere(wag * 0.5f, by + 0.10f, -0.72f, 0.11f, 0.11f, 0.30f, c.prim);
        p.sphere(wag, by + 0.38f, -0.92f, 0.10f, 0.26f, 0.11f, c.prim);
        p.sphere(wag * 1.3f, by + 0.66f, -0.88f, 0.11f, 0.13f, 0.11f, c.accent);
        c.stageGear(0, hy, hz, hr, by + 0.36f, -0.05f);
    }

    private static void petDragon(PetCtx c) {
        Pen p = c.p;
        float by = 0.68f + c.lift + c.bob;
        c.legs4(by - 0.10f, 0.32f, 0.40f, 0.12f, c.dark);
        p.sphere(0, by, -0.08f, 0.48f, 0.46f, 0.64f, c.prim);
        // plaques ventrales
        for (int i = 0; i < (p.q == 2 ? 3 : 2); i++)
            p.sphere(0, by - 0.22f + i * 0.05f, 0.42f - i * 0.34f, 0.30f, 0.30f, 0.20f, c.belly);
        // cou + tête à cornes
        p.sphere(0, by + 0.38f, 0.52f, 0.26f, 0.34f, 0.30f, c.prim);
        float hr = 0.34f * c.headScale, hy = by + 0.72f, hz = 0.72f;
        p.sphere(0, hy, hz, hr, hr * 0.9f, hr * 1.05f, c.prim);
        p.box(0, hy - hr * 0.38f, hz + hr * 0.85f, hr * 1.05f, hr * 0.62f, hr * 0.85f, c.belly);
        for (float sx : new float[]{-1f, 1f}) {
            p.sphere(sx * hr * 0.28f, hy - hr * 0.18f, hz + hr * 1.22f, 0.045f, 0.04f, 0.04f, INK);
            p.boxT(sx * hr * 0.55f, hy + hr * 0.85f, hz - hr * 0.45f, 0.09f, 0.48f, 0.09f,
                   0, 0.65f, sx * 0.35f, c.belly); // corne recourbée
            p.cone(sx * hr * 0.85f, hy + hr * 0.25f, hz - hr * 0.3f, 0.13f, 0.34f, 4, c.accent);
            if (p.q > 0) p.cone(sx * hr * 0.35f, hy - hr * 0.72f, hz + hr * 0.95f,
                                0.04f, 0.13f, 4, WHITE); // croc
        }
        c.eyes(0, hy + hr * 0.15f, hz + hr * 0.85f, hr * 0.45f, 0.085f);
        c.wing(-0.38f, by + 0.42f, 0.05f, 0.85f * c.wingScale, c.dark, c.accent);
        c.wing(0.38f, by + 0.42f, 0.05f, 0.85f * c.wingScale, c.dark, c.accent);
        c.crest(0, by + 0.46f, 0.35f, -0.60f, p.q == 2 ? 5 : 4, 0.24f, c.accent);
        c.tail(0, by + 0.05f, -0.68f, 0.95f, 0.16f, c.prim, c.accent, false);
        p.octa(0, by + 0.02f, 0.58f, 0.11f, 0.17f, c.accent, 5);
        c.stageGear(0, hy, hz, hr, by + 0.48f, -0.08f);
    }

    private static void petSerpent(PetCtx c) {
        Pen p = c.p;
        float lift = c.lift + c.bob * 0.5f;
        // corps en S au sol, segments qui ondulent
        int segN = p.q == 0 ? 6 : (p.q == 2 ? 8 : 7);
        for (int i = 0; i < segN; i++) {
            float t = i / (float) (segN - 1);
            float cz = 0.55f - t * 1.65f;
            float cx = (float) Math.sin(c.phase * 2.2f - t * 4.5f) * 0.22f * (0.4f + t);
            float r = 0.30f * (1f - t * 0.55f) + 0.05f;
            float cy = r * 0.88f + lift + (i == 0 ? 0.28f : 0f);
            p.sphere(cx, cy, cz, r, r * 0.85f, r * 1.25f, i % 2 == 0 ? c.prim : c.dark);
            if (i % 3 == 0 && p.q > 0)
                p.sphere(cx, cy - r * 0.45f, cz + r * 0.5f, r * 0.7f, r * 0.4f, r * 0.7f, c.belly);
        }
        // tête levée, capuchon, langue fourchue
        float hx = (float) Math.sin(c.phase * 2.2f) * 0.09f;
        float hr = 0.30f * c.headScale, hy = 0.78f + lift, hz = 0.78f;
        p.sphere(hx, hy - 0.30f, hz - 0.28f, 0.20f, 0.34f, 0.22f, c.prim); // cou
        for (float sx : new float[]{-1f, 1f})
            p.sphere(hx + sx * hr * 1.05f, hy - hr * 0.25f, hz - hr * 0.55f,
                     hr * 0.55f, hr * 0.95f, hr * 0.30f, c.accent);        // capuchon
        p.sphere(hx, hy, hz, hr, hr * 0.88f, hr * 1.1f, c.prim);
        p.sphere(hx, hy - hr * 0.40f, hz + hr * 0.75f, hr * 0.6f, hr * 0.4f, hr * 0.55f, c.belly);
        c.eyes(hx, hy + hr * 0.18f, hz + hr * 0.82f, hr * 0.44f, 0.085f);
        float tongue = 0.16f + 0.08f * (float) Math.sin(c.phase * 3f);
        for (float sx : new float[]{-1f, 1f})
            p.boxT(hx + sx * 0.045f, hy - hr * 0.42f, hz + hr * 1.25f + tongue / 2,
                   0.035f, 0.035f, tongue, sx * 0.35f, 0, 0, RED);
        c.crest(hx, hy + hr * 0.85f, hz - 0.05f, hz - 0.35f, 3, 0.16f, c.accent);
        // grelot-gemme au bout de la queue
        float tx = (float) Math.sin(c.phase * 2.2f - 4.5f) * 0.22f * 1.4f;
        p.octa(tx, 0.22f + lift, -1.28f, 0.13f, 0.20f, c.accent, 5);
        c.stageGear(hx, hy, hz, hr, 0.55f + lift, -0.3f);
    }

    private static void petBird(PetCtx c) {
        Pen p = c.p;
        float by = 0.72f + c.lift + c.bob;
        // pattes fines, pieds au sol
        for (float sx : new float[]{-0.16f, 0.16f}) {
            float sw = (float) Math.sin(c.phase + (sx < 0 ? 0 : Math.PI));
            float footY = c.flying ? c.lift + 0.15f : Math.max(0f, (float) Math.cos(
                    c.phase + (sx < 0 ? 0 : Math.PI))) * 0.10f;
            p.cyl(sx, (by - 0.30f + footY) / 2, sw * 0.10f, 0.045f, 0.04f,
                  Math.max(0.15f, by - 0.30f - footY), 5, GOLD, false);
            for (int tI = -1; tI <= 1; tI++)
                p.boxT(sx + tI * 0.07f, footY + 0.03f, sw * 0.10f + 0.10f,
                       0.05f, 0.05f, 0.24f, tI * 0.45f, 0, 0, GOLD);
        }
        p.sphere(0, by, -0.02f, 0.44f, 0.50f, 0.52f, c.prim);
        p.sphere(0, by - 0.18f, 0.22f, 0.33f, 0.36f, 0.34f, c.belly);
        float hr = 0.34f * c.headScale, hy = by + 0.55f, hz = 0.30f;
        p.sphere(0, hy, hz, hr, hr * 0.95f, hr, c.prim);
        // bec
        p.cone(0, hy - hr * 0.22f, hz + hr * 1.05f, hr * 0.42f, hr * 0.85f, 6, GOLD);
        p.box(0, hy - hr * 0.22f, hz + hr * 0.72f, hr * 0.7f, hr * 0.5f, hr * 0.5f, GOLD);
        c.eyes(0, hy + hr * 0.18f, hz + hr * 0.80f, hr * 0.44f, 0.09f);
        // crête de plumes
        for (int i = -1; i <= 1; i++)
            p.boxT(i * 0.13f, hy + hr * 1.05f, hz - 0.08f, 0.10f, 0.42f, 0.05f,
                   0, 0.45f, i * 0.4f, i == 0 ? c.accent : c.dark);
        c.wing(-0.36f, by + 0.18f, 0.02f, 0.62f * c.wingScale, c.dark, c.accent);
        c.wing(0.36f, by + 0.18f, 0.02f, 0.62f * c.wingScale, c.dark, c.accent);
        // queue en éventail
        for (int i = -2; i <= 2; i++)
            p.boxT(i * 0.13f, by + 0.05f, -0.72f, 0.13f, 0.05f, 0.62f,
                   i * 0.28f, -0.35f, 0, i % 2 == 0 ? c.accent : c.dark);
        c.stageGear(0, hy, hz, hr, by + 0.50f, -0.02f);
    }

    private static void petOwl(PetCtx c) {
        Pen p = c.p;
        float by = 0.68f + c.lift + c.bob;
        for (float sx : new float[]{-0.18f, 0.18f}) {
            float footY = c.flying ? c.lift + 0.12f : 0f;
            p.cyl(sx, (by - 0.42f + footY) / 2 + 0.05f, 0.05f, 0.06f, 0.055f,
                  Math.max(0.12f, by - 0.42f - footY), 5, GOLD, false);
            for (int tI = -1; tI <= 1; tI++)
                p.cone(sx + tI * 0.08f, footY + 0.09f, 0.16f, 0.045f, 0.16f, 4, GOLD);
        }
        p.sphere(0, by, 0, 0.50f, 0.58f, 0.46f, c.prim);
        p.sphere(0, by - 0.20f, 0.24f, 0.36f, 0.40f, 0.26f, c.belly);
        // disque facial + grands yeux
        float hy = by + 0.42f;
        p.sphere(0, hy, 0.30f, 0.40f * c.headScale, 0.38f * c.headScale, 0.24f, c.belly);
        for (float sx : new float[]{-1f, 1f}) {
            p.sphere(sx * 0.19f, hy + 0.06f, 0.50f, 0.15f, 0.16f, 0.08f, WHITE);
            p.sphere(sx * 0.19f, hy + 0.06f, 0.56f, 0.085f, 0.10f, 0.05f, INK);
            p.sphere(sx * 0.22f, hy + 0.12f, 0.60f, 0.035f, 0.035f, 0.03f, WHITE);
            p.cone(sx * 0.34f, hy + 0.48f, 0.05f, 0.13f, 0.36f, 4, c.dark); // aigrettes
        }
        p.cone(0, hy - 0.14f, 0.55f, 0.09f, 0.20f, 4, GOLD); // bec
        // ailes plaquées qui battent
        float flap = c.flying ? (float) Math.sin(c.phase * 2.2f) * 0.5f : 0.06f;
        for (float sx : new float[]{-1f, 1f}) {
            p.sphere(sx * (0.52f + flap * 0.25f), by + 0.05f + flap * 0.3f, -0.05f,
                     0.16f, 0.44f, 0.34f, c.dark);
            p.sphere(sx * (0.55f + flap * 0.25f), by - 0.18f + flap * 0.3f, -0.08f,
                     0.13f, 0.30f, 0.28f, c.accent);
        }
        p.box(0, by - 0.42f, -0.48f, 0.42f, 0.08f, 0.34f, c.dark);
        c.stageGear(0, hy + 0.1f, 0.15f, 0.36f, by + 0.58f, 0f);
    }

    private static void petCrab(PetCtx c) {
        Pen p = c.p;
        float by = 0.48f + c.lift + c.bob * 0.6f;
        // 6 pattes latérales articulées, pointes au sol
        for (float sx : new float[]{-1f, 1f}) {
            for (int i = 0; i < 3; i++) {
                float lz = 0.35f - i * 0.38f;
                float sw = (float) Math.sin(c.phase * 2f + i * 1.4f + (sx < 0 ? 0 : Math.PI)) * 0.08f;
                float footY = c.flying ? c.lift + 0.10f : Math.max(0f, sw) * 0.6f;
                p.boxT(sx * 0.62f, by + 0.02f, lz, 0.55f, 0.11f, 0.11f, 0, 0, sx * -0.55f, c.dark);
                p.boxT(sx * 0.92f, (by + footY) / 2 + 0.07f, lz + sw, 0.10f, by - footY + 0.02f, 0.10f,
                       0, 0, sx * 0.35f, c.dark);
                p.box(sx * 1.02f, footY + 0.04f, lz + sw, 0.16f, 0.08f, 0.16f, c.belly, true);
            }
        }
        // carapace large + motifs
        p.sphere(0, by, 0, 0.72f, 0.42f, 0.58f, c.prim);
        p.sphere(0, by + 0.16f, -0.05f, 0.55f, 0.30f, 0.44f, c.dark);
        p.sphere(0, by - 0.18f, 0.28f, 0.48f, 0.26f, 0.34f, c.belly);
        c.spots(by + 0.28f, -0.05f, 0.5f, 0.38f, p.q == 2 ? 4 : 2);
        c.crest(0, by + 0.42f, 0.25f, -0.40f, 4, 0.18f, c.accent);
        // yeux sur tiges
        for (float sx : new float[]{-1f, 1f}) {
            p.cyl(sx * 0.20f, by + 0.42f, 0.48f, 0.045f, 0.04f, 0.34f, 5, c.dark, false);
            p.sphere(sx * 0.20f, by + 0.66f, 0.50f, 0.13f, 0.14f, 0.13f, WHITE);
            p.sphere(sx * 0.20f, by + 0.68f, 0.60f, 0.07f, 0.08f, 0.05f, INK);
        }
        // grosses pinces qui claquent
        float snap = 0.18f + 0.14f * (float) Math.sin(c.phase * 2.6f);
        for (float sx : new float[]{-1f, 1f}) {
            p.boxT(sx * 0.62f, by + 0.02f, 0.52f, 0.42f, 0.14f, 0.14f, sx * -0.5f, 0, 0, c.dark);
            float cx = sx * 0.88f, cy = by + 0.22f, cz = 0.78f;
            p.sphere(cx, cy, cz, 0.28f, 0.31f, 0.31f, c.prim);
            p.cone(cx + sx * 0.10f, cy + 0.30f, cz + 0.18f, 0.15f, 0.42f, 5, c.accent);
            p.boxT(cx - sx * 0.05f, cy + 0.28f, cz + 0.30f, 0.13f, 0.40f, 0.13f,
                   0, -0.5f - snap, sx * 0.3f, c.belly);
        }
        c.stageGear(0, by + 0.55f, 0.35f, 0.30f, by + 0.45f, -0.05f);
    }

    private static void petTurtle(PetCtx c) {
        Pen p = c.p;
        float by = 0.50f + c.lift + c.bob * 0.6f;
        c.legs4(by - 0.12f, 0.42f, 0.42f, 0.13f, c.dark);
        // carapace dôme à motifs hexagonaux suggérés
        p.sphere(0, by - 0.05f, -0.05f, 0.62f, 0.42f, 0.70f, c.belly);
        p.dome(0, by + 0.02f, -0.05f, 0.66f, 0.55f, c.prim);
        p.sphere(0, by + 0.50f, -0.05f, 0.30f, 0.14f, 0.36f, c.accent);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + 0.6;
            p.sphere((float) Math.cos(a) * 0.42f, by + 0.34f, -0.05f + (float) Math.sin(a) * 0.46f,
                     0.17f, 0.10f, 0.19f, i % 2 == 0 ? c.dark : c.accent);
        }
        p.cyl(0, by + 0.02f, -0.05f, 0.68f, 0.68f, 0.13f, p.seg(11), c.dark, false);
        // tête + cou
        float hr = 0.27f * c.headScale, hy = by + 0.28f, hz = 0.78f;
        p.sphere(0, hy - 0.14f, hz - 0.22f, 0.16f, 0.18f, 0.24f, c.prim);
        p.sphere(0, hy, hz, hr, hr * 0.9f, hr, mix(c.prim, c.belly, 0.35f));
        p.sphere(0, hy - hr * 0.45f, hz + hr * 0.6f, hr * 0.55f, hr * 0.35f, hr * 0.45f, c.belly);
        c.eyes(0, hy + hr * 0.15f, hz + hr * 0.78f, hr * 0.44f, 0.075f);
        p.cone(0, by - 0.02f, -0.85f, 0.11f, 0.34f, 5, c.dark);
        c.stageGear(0, hy, hz, hr, by + 0.58f, -0.05f);
    }

    private static void petFish(PetCtx c) {
        Pen p = c.p;
        float by = 0.62f + c.lift + c.bob;
        float sway = (float) Math.sin(c.phase * 2.4f) * 0.10f;
        // corps poisson horizontal, museau rond
        p.sphere(0, by, 0.05f, 0.40f, 0.46f, 0.66f, c.prim);
        p.sphere(0, by - 0.20f, 0.22f, 0.30f, 0.30f, 0.44f, c.belly);
        // écailles suggérées : bandes
        for (int i = 0; i < 2; i++)
            p.cyl(0, by, 0.28f - i * 0.42f, 0.42f - i * 0.05f, 0.42f - i * 0.05f,
                  0.10f, p.seg(9), c.accent, false);
        float hr = 0.30f * c.headScale, hy = by + 0.10f, hz = 0.58f;
        p.sphere(0, hy - 0.16f, hz + 0.16f, 0.16f, 0.13f, 0.14f, c.accent); // bouche
        c.eyes(0, hy + 0.14f, hz + 0.10f, 0.24f, 0.095f);
        // nageoire dorsale + queue en éventail qui ondule
        p.tri2(p.p(0, by + 0.40f, 0.25f), p.p(0, by + 0.78f, -0.10f),
               p.p(0, by + 0.38f, -0.42f), c.accent, 0);
        p.tri2(p.p(sway * 0.4f, by, -0.58f), p.p(sway, by + 0.52f, -1.12f),
               p.p(sway, by - 0.05f, -0.98f), c.dark, 0);
        p.tri2(p.p(sway * 0.4f, by, -0.58f), p.p(sway, by - 0.05f, -0.98f),
               p.p(sway, by - 0.52f, -1.12f), c.accent, 0);
        // nageoires-ailes latérales (vol)
        c.wing(-0.34f, by + 0.05f, 0.18f, 0.58f * c.wingScale, c.accent, c.dark);
        c.wing(0.34f, by + 0.05f, 0.18f, 0.58f * c.wingScale, c.accent, c.dark);
        // petites nageoires ventrales touchant le sol si pas en vol
        for (float sx : new float[]{-1f, 1f}) {
            float fy = c.flying ? c.lift + 0.18f : 0.03f;
            p.tri2(p.p(sx * 0.22f, by - 0.38f, 0.30f), p.p(sx * 0.48f, fy, 0.42f),
                   p.p(sx * 0.30f, fy, 0.05f), c.accent, 0);
        }
        // bulles
        if (p.q > 0) for (int i = 0; i < 3; i++) {
            float bb = ((c.phase * 0.4f + i * 0.33f) % 1f);
            p.sphere(0.28f + i * 0.14f, by + 0.25f + bb * 0.7f, hz + 0.25f,
                     0.07f, 0.07f, 0.07f, alpha(mix(WATER, WHITE, 0.5f), 0.7f));
        }
        c.stageGear(0, hy + 0.25f, hz - 0.1f, hr, by + 0.48f, 0f);
    }

    private static void petGolem(PetCtx c) {
        Pen p = c.p;
        float by = 0.78f + c.lift + c.bob * 0.5f;
        float[] rock = mix(c.prim, STONE_D, 0.45f);
        float[] rockD = mix(c.dark, STONE_D, 0.4f);
        c.legs4(by - 0.35f, 0.34f, 0.30f, 0.16f, rockD);
        // torse massif facetté
        p.sphere(0, by, 0, 0.58f, 0.55f, 0.50f, rock);
        p.sphere(0, by + 0.28f, 0.18f, 0.46f, 0.36f, 0.36f, mix(rock, c.belly, 0.2f));
        p.octa(0, by + 0.05f, 0.52f, 0.16f, 0.24f, c.accent, 5); // cœur cristal
        // fissures lumineuses
        p.boxT(-0.30f, by + 0.28f, 0.44f, 0.06f, 0.42f, 0.04f, 0, 0, 0.5f, c.accent);
        p.boxT(0.34f, by - 0.05f, 0.42f, 0.06f, 0.36f, 0.04f, 0, 0, -0.6f, c.accent);
        // bras énormes, poings au sol
        for (float sx : new float[]{-1f, 1f}) {
            float sw = (float) Math.sin(c.phase + (sx < 0 ? Math.PI : 0)) * 0.10f;
            float fistY = c.flying ? c.lift + 0.30f : 0.25f + Math.max(0f, sw) * 0.5f;
            p.sphere(sx * 0.62f, by + 0.30f, 0.05f, 0.30f, 0.30f, 0.30f, rockD); // épaule
            p.boxT(sx * 0.74f, (by + fistY) / 2 + 0.05f, 0.10f + sw, 0.34f,
                   by - fistY + 0.25f, 0.34f, 0, -sw * 0.8f, sx * 0.10f, rock);
            p.sphere(sx * 0.78f, fistY, 0.14f + sw * 1.6f, 0.30f, 0.24f, 0.32f, rockD); // poing
            for (int fI = 0; fI < 3; fI++)
                p.sphere(sx * 0.78f + (fI - 1) * 0.17f, fistY - 0.10f, 0.40f + sw * 1.6f,
                         0.09f, 0.09f, 0.10f, rock);
        }
        // petite tête enfoncée, yeux lumineux
        float hr = 0.27f * c.headScale, hy = by + 0.62f, hz = 0.22f;
        p.sphere(0, hy, hz, hr, hr * 0.9f, hr, rock);
        p.box(0, hy + hr * 0.55f, hz + hr * 0.55f, hr * 1.5f, hr * 0.4f, hr * 0.6f, rockD);
        for (float sx : new float[]{-1f, 1f}) {
            p.sphere(sx * hr * 0.42f, hy + hr * 0.05f, hz + hr * 0.82f,
                     0.065f, 0.075f, 0.05f, c.accent);
            p.cone(sx * hr * 0.85f, hy + hr * 0.75f, hz - hr * 0.2f, 0.11f, 0.34f, 5, c.accent);
        }
        p.box(0, hy - hr * 0.55f, hz + hr * 0.72f, hr * 0.9f, hr * 0.35f, hr * 0.4f, rockD);
        // cristaux du dos toujours (signature golem)
        for (int i = 0; i < 3; i++)
            p.octa((i - 1) * 0.28f, by + 0.62f + (i == 1 ? 0.16f : 0f), -0.38f,
                   0.14f, 0.34f + (i == 1 ? 0.14f : 0f), c.accent, 5);
        if (p.q > 0) p.sphere(-0.45f, by + 0.52f, -0.2f, 0.22f, 0.14f, 0.22f, LEAF); // mousse
        c.stageGear(0, hy, hz, hr, by + 0.72f, -0.1f);
    }

    private static void petButterfly(PetCtx c) {
        Pen p = c.p;
        float by = 0.66f + c.lift + c.bob;
        // pattes fines au sol
        for (float sx : new float[]{-1f, 1f}) {
            for (int i = 0; i < 2; i++) {
                float lz = 0.18f - i * 0.30f;
                float footY = c.flying ? c.lift + 0.12f : 0.03f;
                p.boxT(sx * 0.22f, (by - 0.25f + footY) / 2, lz, 0.05f,
                       by - 0.25f - footY, 0.05f, 0, 0, sx * 0.35f, c.dark);
                p.box(sx * 0.34f, footY, lz + 0.05f, 0.14f, 0.05f, 0.20f, c.dark, true);
            }
        }
        // corps capsule verticale + abdomen
        p.sphere(0, by, 0.05f, 0.24f, 0.38f, 0.26f, c.dark);
        p.sphere(0, by - 0.28f, -0.28f, 0.20f, 0.26f, 0.36f, c.prim);
        p.sphere(0, by - 0.05f, 0.26f, 0.17f, 0.26f, 0.14f, c.belly);
        float hr = 0.27f * c.headScale, hy = by + 0.52f, hz = 0.12f;
        p.sphere(0, hy, hz, hr, hr * 0.95f, hr, mix(c.prim, c.belly, 0.3f));
        c.eyes(0, hy + hr * 0.10f, hz + hr * 0.80f, hr * 0.42f, 0.085f);
        // antennes à boules
        for (float sx : new float[]{-1f, 1f}) {
            float sway = (float) Math.sin(c.phase * 2f + sx) * 0.05f;
            p.boxT(sx * 0.16f, hy + hr * 0.95f, hz, 0.04f, 0.44f, 0.04f, 0, 0, sx * -0.45f, c.dark);
            p.sphere(sx * 0.30f + sway, hy + hr * 1.45f, hz, 0.09f, 0.09f, 0.09f, c.accent);
        }
        // 4 grandes ailes à pois, battement ample
        float flap = c.flying ? (float) Math.sin(c.phase * 3.2f) * 0.65f
                              : 0.25f + (float) Math.sin(c.phase * 1.6f) * 0.18f;
        float ws = c.wingScale;
        for (float sx : new float[]{-1f, 1f}) {
            float tipX = sx * 1.05f * ws, tipY = by + 0.55f + flap * 0.75f;
            p.tri2(p.p(sx * 0.14f, by + 0.28f, 0.02f), p.p(tipX, tipY, -0.18f),
                   p.p(sx * 0.78f * ws, by - 0.05f + flap * 0.45f, -0.42f), c.prim, 0);
            p.tri2(p.p(sx * 0.14f, by + 0.05f, -0.05f),
                   p.p(sx * 0.78f * ws, by - 0.05f + flap * 0.45f, -0.42f),
                   p.p(sx * 0.62f * ws, by - 0.62f + flap * 0.35f, -0.62f), c.accent, 0);
            // pois des ailes
            p.sphere(sx * 0.68f * ws, by + 0.30f + flap * 0.55f, -0.22f,
                     0.15f, 0.13f, 0.05f, c.belly);
            p.sphere(sx * 0.48f * ws, by - 0.28f + flap * 0.38f, -0.48f,
                     0.11f, 0.10f, 0.05f, GOLD);
            p.sphere(sx * 0.88f * ws, by + 0.42f + flap * 0.65f, -0.16f,
                     0.09f, 0.08f, 0.05f, c.dark);
        }
        c.stageGear(0, hy, hz, hr, by + 0.40f, -0.05f);
    }

    private static void petHorse(PetCtx c) {
        Pen p = c.p;
        float by = 0.78f + c.lift + c.bob;
        // jambes longues, sabots dorés
        float[][] hips = {{-0.26f, 0.40f, 0f}, {0.26f, 0.40f, 3.14f},
                          {-0.26f, -0.42f, 3.14f}, {0.26f, -0.42f, 0f}};
        for (float[] h : hips) {
            float sw = (float) Math.sin(c.phase + h[2]);
            float footZ = h[1] + (c.flying ? -0.18f : sw * 0.22f);
            float footY = c.flying ? c.lift + 0.16f
                                   : Math.max(0f, (float) Math.cos(c.phase + h[2])) * 0.14f;
            float len = Math.max(0.2f, by - 0.12f - footY);
            float pitch = -(float) Math.asin(clampf((footZ - h[1]) / len, -0.8f, 0.8f));
            p.boxT(h[0], (by - 0.12f + footY) / 2, (h[1] + footZ) / 2,
                   0.17f, len, 0.19f, 0, pitch, 0, c.prim);
            p.box(h[0], footY + 0.06f, footZ + 0.03f, 0.20f, 0.12f, 0.24f, GOLD, true);
        }
        p.sphere(0, by, -0.02f, 0.42f, 0.42f, 0.66f, c.prim);
        p.sphere(0, by - 0.18f, 0.08f, 0.33f, 0.30f, 0.52f, c.belly);
        // encolure inclinée + tête longue
        p.boxT(0, by + 0.42f, 0.58f, 0.34f, 0.85f, 0.40f, 0, 0.55f, 0, c.prim);
        float hr = 0.27f * c.headScale, hy = by + 0.82f, hz = 0.92f;
        p.sphere(0, hy, hz, hr * 0.9f, hr, hr * 1.15f, c.prim);
        p.box(0, hy - hr * 0.55f, hz + hr * 1.05f, hr * 0.85f, hr * 0.7f, hr * 0.95f, c.belly);
        for (float sx : new float[]{-1f, 1f}) {
            p.sphere(sx * hr * 0.22f, hy - hr * 0.45f, hz + hr * 1.48f, 0.04f, 0.035f, 0.04f, INK);
            p.cone(sx * hr * 0.55f, hy + hr * 1.05f, hz - hr * 0.35f, 0.09f, 0.28f, 4, c.dark);
        }
        c.eyes(0, hy + hr * 0.22f, hz + hr * 0.72f, hr * 0.52f, 0.075f);
        // crinière en mèches + toupet
        for (int i = 0; i < 4; i++) {
            float t = i / 3f;
            p.boxT(0.10f, by + 0.78f - t * 0.55f, 0.78f - t * 0.42f, 0.14f, 0.52f, 0.30f,
                   0, 0.55f, 0.15f, i % 2 == 0 ? c.accent : c.dark);
        }
        p.boxT(0, hy + hr * 0.85f, hz + hr * 0.25f, 0.16f, 0.40f, 0.26f, 0, 0.5f, 0, c.accent);
        if (c.stage >= 3) p.cone(0, hy + hr * 1.35f, hz + hr * 0.45f, 0.07f, 0.42f, 6, GOLD);
        // queue crinière
        float wag = (float) Math.sin(c.phase * 1.7f) * 0.10f;
        p.sphere(wag * 0.5f, by + 0.12f, -0.78f, 0.16f, 0.34f, 0.20f, c.dark);
        p.sphere(wag, by - 0.28f, -0.88f, 0.18f, 0.36f, 0.20f, c.accent);
        c.spots(by + 0.08f, -0.15f, 0.40f, 0.45f, p.q == 0 ? 2 : 3);
        c.stageGear(0, hy, hz, hr, by + 0.44f, -0.02f);
    }

    private static void petFrog(PetCtx c) {
        Pen p = c.p;
        float hop = c.flying ? 0f : Math.abs((float) Math.sin(c.phase)) * 0.16f;
        float by = 0.46f + c.lift + hop;
        // cuisses arrière repliées, pieds palmés au sol
        for (float sx : new float[]{-1f, 1f}) {
            p.sphere(sx * 0.52f, by - 0.08f, -0.28f, 0.30f, 0.34f, 0.42f, c.prim);
            float footY = c.flying ? c.lift + 0.10f : 0.05f;
            p.box(sx * 0.58f, footY, 0.28f, 0.30f, 0.09f, 0.52f, c.accent, true);
            for (int tI = -1; tI <= 1; tI += (p.q == 2 ? 1 : 2))
                p.sphere(sx * 0.58f + tI * 0.11f, footY + 0.02f, 0.58f, 0.06f, 0.05f, 0.08f, c.accent);
            // pattes avant fines
            float sw = (float) Math.sin(c.phase + (sx < 0 ? 0 : Math.PI)) * 0.08f;
            p.boxT(sx * 0.34f, (by - 0.15f + footY) / 2 + 0.05f, 0.42f + sw,
                   0.11f, by - 0.15f - footY + 0.1f, 0.11f, 0, -sw, 0, c.prim);
            p.box(sx * 0.34f, footY, 0.55f + sw, 0.20f, 0.07f, 0.30f, c.accent, true);
        }
        // corps large et bas, ventre clair
        p.sphere(0, by, 0, 0.58f, 0.44f, 0.56f, c.prim);
        p.sphere(0, by - 0.13f, 0.24f, 0.42f, 0.30f, 0.36f, c.belly);
        c.spots(by + 0.22f, -0.15f, 0.48f, 0.4f, p.q == 2 ? 4 : 3);
        // grands yeux sur le dessus + bouche large
        float hy = by + 0.40f;
        for (float sx : new float[]{-1f, 1f}) {
            p.sphere(sx * 0.27f, hy + 0.02f, 0.36f, 0.155f, 0.165f, 0.15f, WHITE);
            p.sphere(sx * 0.27f, hy + 0.06f, 0.50f, 0.07f, 0.085f, 0.05f, INK);
            p.sphere(sx * 0.30f, hy + 0.11f, 0.54f, 0.03f, 0.03f, 0.025f, WHITE);
            p.sphere(sx * 0.48f, by + 0.02f, 0.42f, 0.11f, 0.07f, 0.07f,
                     alpha(new float[]{1f, 0.55f, 0.65f}, 0.85f));
        }
        p.box(0, by + 0.10f, 0.54f, 0.55f, 0.05f, 0.05f, c.dark); // sourire
        p.boxT(-0.30f, by + 0.14f, 0.50f, 0.16f, 0.05f, 0.05f, 0, 0, 0.5f, c.dark);
        p.boxT(0.30f, by + 0.14f, 0.50f, 0.16f, 0.05f, 0.05f, 0, 0, -0.5f, c.dark);
        // feuille-chapeau si nature, sinon gemme
        if (c.el == 2) {
            p.sphere(0.12f, hy + 0.22f, 0.18f, 0.30f, 0.08f, 0.38f, LEAF);
            p.cyl(0.12f, hy + 0.30f, 0.05f, 0.035f, 0.03f, 0.22f, 4, LEAF_D, false);
        } else {
            p.octa(0, hy + 0.24f, 0.22f, 0.11f, 0.17f, c.accent, 5);
        }
        c.stageGear(0, hy + 0.05f, 0.25f, 0.30f, by + 0.46f, -0.05f);
    }

    private static void petLantern(PetCtx c) {
        Pen p = c.p;
        float by = 0.94f + c.lift + c.bob;
        // petites jambes + chaussures
        for (float sx : new float[]{-0.17f, 0.17f}) {
            float sw = (float) Math.sin(c.phase + (sx < 0 ? 0 : Math.PI));
            float footY = c.flying ? c.lift + 0.14f
                                   : Math.max(0f, (float) Math.cos(c.phase + (sx < 0 ? 0 : Math.PI))) * 0.11f;
            p.boxT(sx, (by - 0.48f + footY) / 2, sw * 0.09f, 0.13f,
                   Math.max(0.15f, by - 0.48f - footY), 0.13f, 0, -sw * 0.3f, 0, c.dark);
            p.box(sx, footY + 0.05f, sw * 0.09f + 0.06f, 0.20f, 0.10f, 0.30f, RED, true);
        }
        // corps lanterne côtelée, flamme glow au centre
        p.sphere(0, by, 0, 0.52f, 0.56f, 0.52f, mix(c.prim, GLOW, 0.30f));
        for (int i = 0; i < (p.q == 0 ? 4 : 6); i++) {
            double a = i * Math.PI / (p.q == 0 ? 2 : 3) + 0.4;
            float rx = (float) Math.cos(a) * 0.53f, rz = (float) Math.sin(a) * 0.53f;
            p.boxT(rx, by, rz, 0.07f, 1.02f, 0.07f, 0, 0, (float) Math.cos(a) * 0.12f, c.dark);
        }
        p.sphere(0, by - 0.05f, 0.30f, 0.26f, 0.34f, 0.24f, GLOW);
        p.cone(0, by + 0.08f, 0.34f, 0.13f, 0.34f, 6, new float[]{1f, 0.60f, 0.15f});
        // chapeau + anneau + gland
        p.cyl(0, by + 0.60f, 0, 0.34f, 0.28f, 0.16f, p.seg(9), c.dark, true);
        p.cone(0, by + 0.82f, 0, 0.30f, 0.30f, p.seg(8), RED);
        p.torusZ(0, by + 1.08f, 0, 0.16f, 0.035f, GOLD, 0);
        p.cyl(0, by - 0.62f, 0, 0.26f, 0.30f, 0.14f, p.seg(9), c.dark, false);
        float sway = (float) Math.sin(c.phase * 1.8f) * 0.08f;
        p.cyl(sway * 0.5f, by - 0.76f, 0, 0.035f, 0.035f, 0.16f, 4, GOLD, false);
        p.cyl(sway, by - 0.82f, 0, 0.02f, 0.11f, 0.22f, 6, RED, false);
        // visage sur la lanterne
        float hy = by + 0.22f;
        c.eyes(0, hy, 0.48f, 0.20f, 0.085f);
        p.sphere(0, hy - 0.20f, 0.50f, 0.07f, 0.05f, 0.04f, INK);
        // bras fins qui balancent
        for (float sx : new float[]{-1f, 1f}) {
            float sw = (float) Math.sin(c.phase + (sx < 0 ? Math.PI : 0)) * 0.16f;
            p.boxT(sx * 0.58f, by + 0.02f, sw, 0.10f, 0.55f, 0.10f, 0, -sw, sx * 0.45f, c.dark);
            p.sphere(sx * 0.72f, by - 0.24f, sw * 1.5f, 0.10f, 0.10f, 0.10f, c.belly);
        }
        c.stageGear(0, hy + 0.35f, 0.1f, 0.34f, by + 0.58f, 0f);
    }
}
