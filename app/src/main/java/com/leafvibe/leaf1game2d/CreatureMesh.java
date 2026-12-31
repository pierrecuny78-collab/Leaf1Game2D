package com.leafvibe.leaf1game2d;

/**
 * LeafDragons 11.0 — géométrie OpenGL triangulée des créatures et des œufs.
 *
 * <p>Remplace définitivement le sprite SDF plein cadre des versions 8.0–10.0.
 * Il n'existe ici aucun rectangle de sprite : chaque forme visible est un
 * ensemble de triangles (corps, tête, museau, cornes, oreilles, ailes,
 * pattes, queue, ventre, écailles, motifs, yeux, particules). Les sommets
 * portent position, couleur RGBA et identifiant de partie pour l'animation
 * dans le vertex shader. Coordonnées locales bornées à [-0,99 ; 0,99].</p>
 *
 * <p>Classe pure Java, sans dépendance Android : elle est testée hors ligne
 * pour les 2 000 graines, les 16 plans corporels et les 5 stades.</p>
 */
public final class CreatureMesh {
    /** x, y, r, g, b, a, part. */
    public static final int STRIDE = 7;
    public static final int PART_BODY = 0;
    public static final int PART_WING = 1;
    public static final int PART_TAIL = 2;
    public static final int PART_PARTICLE = 3;
    public static final int PART_EGG = 4;

    private CreatureMesh() {}

    public static float[] build(int kind, int seed, int element, int rarity, int plan,
                                int stage, boolean shiny, boolean giant,
                                boolean silhouette, int quality, float hatch) {
        Builder b = new Builder(seed, element, rarity, plan, stage,
                shiny, giant, silhouette, quality);
        if (kind == 1) b.egg(hatch);
        else if (kind == 2) b.auraOnly();
        else if (kind == 3) b.portal();
        else b.creature();
        return b.finish();
    }

    /** Empreinte stable des sommets, pour prouver que les graines diffèrent. */
    public static long signature(float[] mesh) {
        long h = 0xcbf29ce484222325L;
        for (float v : mesh) {
            long q = Math.round(v * 4096f);
            h ^= q + 0x9e3779b97f4a7c15L;
            h *= 0x100000001b3L;
            h ^= h >>> 29;
        }
        return h;
    }

    // ------------------------------------------------------------------ RNG

    private static final class Rng {
        private long state;
        Rng(long seed) {
            state = seed ^ 0x9e3779b97f4a7c15L;
            nextLong();
        }
        long nextLong() {
            state += 0x9e3779b97f4a7c15L;
            long z = state;
            z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
            z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
            return z ^ (z >>> 31);
        }
        float f() { return (nextLong() >>> 40) / 16777216f; }
        float range(float lo, float hi) { return lo + f() * (hi - lo); }
        int pick(int n) { return Math.min(n - 1, (int) (f() * n)); }
    }

    // -------------------------------------------------------------- couleurs

    private static final float[][][] ELEMENTS = {
            {{0.94f,0.38f,0.15f},{0.58f,0.17f,0.10f},{1.00f,0.74f,0.27f}}, // feu
            {{0.17f,0.50f,0.94f},{0.08f,0.27f,0.64f},{0.47f,0.91f,1.00f}}, // eau
            {{0.25f,0.74f,0.33f},{0.10f,0.45f,0.23f},{0.86f,1.00f,0.46f}}, // nature
            {{0.99f,0.82f,0.17f},{0.74f,0.53f,0.08f},{1.00f,0.98f,0.72f}}, // foudre
            {{0.64f,0.89f,0.98f},{0.31f,0.61f,0.86f},{0.96f,1.00f,1.00f}}, // glace
            {{0.64f,0.47f,0.31f},{0.39f,0.28f,0.19f},{0.96f,0.77f,0.47f}}, // terre
            {{0.74f,0.91f,0.96f},{0.43f,0.69f,0.83f},{1.00f,1.00f,1.00f}}, // air
            {{0.36f,0.26f,0.55f},{0.17f,0.11f,0.32f},{0.80f,0.47f,1.00f}}, // ombre
            {{1.00f,0.89f,0.54f},{0.86f,0.63f,0.26f},{1.00f,1.00f,0.93f}}, // lumière
            {{0.74f,0.36f,0.96f},{0.44f,0.17f,0.70f},{0.47f,0.96f,0.91f}}, // arcane
    };

    private static float[] col(float r, float g, float b, float a) {
        return new float[]{clamp01(r), clamp01(g), clamp01(b), clamp01(a)};
    }
    private static float clamp01(float v) { return v < 0f ? 0f : Math.min(1f, v); }
    private static float[] mix(float[] a, float[] b, float t) {
        return col(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t,
                a[2] + (b[2] - a[2]) * t, a[3] + (b[3] - a[3]) * t);
    }
    private static float[] shade(float[] a, float mul) {
        return col(a[0] * mul, a[1] * mul, a[2] * mul, a[3]);
    }
    private static float[] alpha(float[] a, float alpha) {
        return col(a[0], a[1], a[2], alpha);
    }

    // --------------------------------------------------------------- builder

    private static final class Builder {
        private float[] data = new float[8192];
        private int count;
        private final Rng rng;
        private final int seed, element, rarity, plan, stage, quality;
        private final boolean shiny, giant, silhouette;
        private final float stageF;
        private final float[] prim, seco, acc, belly, outline, cream, dark;

        Builder(int seed, int element, int rarity, int plan, int stage,
                boolean shiny, boolean giant, boolean silhouette, int quality) {
            this.seed = seed;
            this.element = clamp(element, 0, 9);
            this.rarity = clamp(rarity, 0, 8);
            this.plan = clamp(plan, 0, 15);
            this.stage = clamp(stage, 0, 4);
            this.stageF = this.stage / 4f;
            this.shiny = shiny;
            this.giant = giant;
            this.silhouette = silhouette;
            this.quality = clamp(quality, 0, 2);
            this.rng = new Rng((seed & 0xffffffffL) * 2654435761L
                    + this.plan * 40503L + this.stage * 65599L + this.element * 257L);
            float[] p = ELEMENTS[this.element][0];
            float[] s = ELEMENTS[this.element][1];
            float[] a = ELEMENTS[this.element][2];
            float tint = rng.range(0f, 0.22f);
            prim = col(p[0], p[1], p[2], 1f);
            seco = col(s[0], s[1], s[2], 1f);
            acc = col(a[0], a[1], a[2], 1f);
            float[] pp = mix(prim, acc, tint);
            // 11.0 : teinte propre à la graine, rareté ressentie dans la palette.
            {
                Rng hr = new Rng(seed * 2654435761L + rarity * 97L + plan * 13L);
                float hm = hr.range(0f, 0.30f);
                pp = mix(pp, new float[]{pp[2], pp[0], pp[1], 1f}, hm);
                if (rarity >= 4) pp = mix(pp, new float[]{1f,0.84f,0.35f,1f}, 0.10f + rarity*0.012f);
            }
            float[] ss = mix(seco, prim, rng.range(0f, 0.18f));
            if (shiny) {
                pp = mix(pp, col(1f, 0.82f, 0.28f, 1f), 0.38f);
                ss = mix(ss, acc, 0.42f);
            }
            if (silhouette) {
                pp = col(0.05f, 0.06f, 0.15f, 1f);
                ss = col(0.03f, 0.04f, 0.10f, 1f);
            }
            // Réassignation via champs non finaux simulée par copie dans prim/seco :
            prim[0] = pp[0]; prim[1] = pp[1]; prim[2] = pp[2];
            seco[0] = ss[0]; seco[1] = ss[1]; seco[2] = ss[2];
            belly = silhouette ? col(0.08f, 0.09f, 0.18f, 1f)
                    : mix(col(1f, 0.93f, 0.80f, 1f), acc, 0.38f);
            outline = silhouette ? col(0.02f, 0.02f, 0.06f, 1f)
                    : shade(seco, shiny ? 0.72f : 0.52f);
            cream = col(0.97f, 0.91f, 0.79f, 1f);
            dark = col(0.05f, 0.04f, 0.09f, 1f);
        }

        private static int clamp(int v, int lo, int hi) {
            return v < lo ? lo : Math.min(hi, v);
        }

        float[] finish() {
            float[] out = new float[count];
            System.arraycopy(data, 0, out, 0, count);
            // Normalisation homothétique : ailes/queues des grands plans
            // restent entièrement dans le cadre, sans aplatissement au bord.
            float max = 0f;
            for (int i = 0; i < out.length; i += STRIDE) {
                max = Math.max(max, Math.abs(out[i]));
                max = Math.max(max, Math.abs(out[i + 1]));
            }
            if (max > 0.97f) {
                float scale = 0.97f / max;
                for (int i = 0; i < out.length; i += STRIDE) {
                    out[i] *= scale;
                    out[i + 1] *= scale;
                }
            }
            return out;
        }

        private void vertex(float x, float y, float[] c, int part) {
            if (count + STRIDE > data.length) {
                float[] bigger = new float[data.length * 2];
                System.arraycopy(data, 0, bigger, 0, count);
                data = bigger;
            }
            // Pas de clamp ici (il écraserait des sommets) : finish()
            // normalise l'ensemble dans [-0,97 ; 0,97].
            data[count++] = x;
            data[count++] = y;
            data[count++] = c[0]; data[count++] = c[1];
            data[count++] = c[2]; data[count++] = c[3];
            data[count++] = part;
        }

        private void tri(float x1, float y1, float x2, float y2,
                         float x3, float y3, float[] c, int part) {
            tri(x1, y1, c, x2, y2, c, x3, y3, c, part);
        }

        private void tri(float x1, float y1, float[] c1,
                         float x2, float y2, float[] c2,
                         float x3, float y3, float[] c3, int part) {
            double area = (x2 - x1) * (double) (y3 - y1)
                    - (x3 - x1) * (double) (y2 - y1);
            if (Math.abs(area) < 4e-7) return; // jamais de triangle dégénéré
            vertex(x1, y1, c1, part);
            vertex(x2, y2, c2, part);
            vertex(x3, y3, c3, part);
        }

        /** Éventail triangulé, dégradé centre clair → bord. */
        private void ellipse(float cx, float cy, float rx, float ry, float rot,
                             float[] center, float[] edge, int part) {
            int seg = quality == 0 ? 14 : quality == 1 ? 20 : 28;
            float cos = (float) Math.cos(rot), sin = (float) Math.sin(rot);
            for (int i = 0; i < seg; i++) {
                double a1 = i * Math.PI * 2 / seg;
                double a2 = (i + 1) * Math.PI * 2 / seg;
                float x1 = (float) Math.cos(a1) * rx, y1 = (float) Math.sin(a1) * ry;
                float x2 = (float) Math.cos(a2) * rx, y2 = (float) Math.sin(a2) * ry;
                // Lumière haut-droite : bord plus clair vers le haut.
                float light1 = 0.82f + 0.30f * (float) Math.sin(a1);
                float light2 = 0.82f + 0.30f * (float) Math.sin(a2);
                tri(cx, cy, center,
                        cx + x1 * cos - y1 * sin, cy + x1 * sin + y1 * cos, shade(edge, light1),
                        cx + x2 * cos - y2 * sin, cy + x2 * sin + y2 * cos, shade(edge, light2),
                        part);
            }
        }

        private void ellipse(float cx, float cy, float rx, float ry,
                             float[] center, float[] edge, int part) {
            ellipse(cx, cy, rx, ry, 0f, center, edge, part);
        }

        private void ellipse(float cx, float cy, float rx, float ry,
                             float[] color, int part) {
            ellipse(cx, cy, rx, ry, 0f, mix(color, col(1f, 1f, 1f, color[3]), 0.22f),
                    color, part);
        }

        /** Contour : ellipse sombre légèrement plus grande derrière la forme. */
        private void outlinedEllipse(float cx, float cy, float rx, float ry, float rot,
                                     float[] color, int part) {
            float grow = giant ? 0.030f : 0.022f;
            ellipse(cx, cy, rx + grow, ry + grow, rot, outline, outline, part);
            ellipse(cx, cy, rx, ry, rot,
                    mix(color, col(1f, 1f, 1f, color[3]), 0.28f), shade(color, 0.86f), part);
        }

        /** Polygone convexe ou étoilé, triangulé en éventail depuis le centre. */
        private void polygon(float cx, float cy, float[][] pts,
                             float[] center, float[] edge, int part) {
            for (int i = 0; i < pts.length; i++) {
                float[] p1 = pts[i];
                float[] p2 = pts[(i + 1) % pts.length];
                tri(cx, cy, center, p1[0], p1[1], edge, p2[0], p2[1], shade(edge, 0.9f), part);
            }
        }

        private void spike(float bx, float by, float tx, float ty, float width,
                           float[] color, int part) {
            float dx = tx - bx, dy = ty - by;
            float len = Math.max(0.001f, (float) Math.hypot(dx, dy));
            float nx = -dy / len * width, ny = dx / len * width;
            tri(bx + nx, by + ny, shade(color, 0.8f),
                    bx - nx, by - ny, shade(color, 0.8f),
                    tx, ty, mix(color, col(1f, 1f, 1f, color[3]), 0.3f), part);
        }

        /** Ruban effilé le long d'une courbe : queue, cou, pattes, cornes. */
        private void ribbon(float[][] pts, float w0, float w1,
                            float[] color, int part) {
            for (int i = 0; i + 1 < pts.length; i++) {
                float t0 = i / (float) (pts.length - 1);
                float t1 = (i + 1) / (float) (pts.length - 1);
                float wa = w0 + (w1 - w0) * t0;
                float wb = w0 + (w1 - w0) * t1;
                float[] a = pts[i], b = pts[i + 1];
                float dx = b[0] - a[0], dy = b[1] - a[1];
                float len = Math.max(0.001f, (float) Math.hypot(dx, dy));
                float nx = -dy / len, ny = dx / len;
                float[] ca = shade(color, 0.92f + t0 * 0.16f);
                float[] cb = shade(color, 0.92f + t1 * 0.16f);
                tri(a[0] + nx * wa, a[1] + ny * wa, ca,
                        a[0] - nx * wa, a[1] - ny * wa, shade(ca, 0.78f),
                        b[0] + nx * wb, b[1] + ny * wb, cb, part);
                tri(a[0] - nx * wa, a[1] - ny * wa, shade(ca, 0.78f),
                        b[0] - nx * wb, b[1] - ny * wb, shade(cb, 0.78f),
                        b[0] + nx * wb, b[1] + ny * wb, cb, part);
                ellipse(a[0], a[1], wa, wa, ca, part);
            }
            float[] last = pts[pts.length - 1];
            ellipse(last[0], last[1], w1, w1, color, part);
        }

        private void diamond(float cx, float cy, float rx, float ry,
                             float[] color, int part) {
            polygon(cx, cy, new float[][]{{cx, cy + ry}, {cx + rx, cy},
                    {cx, cy - ry}, {cx - rx, cy}},
                    mix(color, col(1f, 1f, 1f, color[3]), 0.35f), color, part);
        }

        private void star(float cx, float cy, float r, float[] color, int part) {
            float[][] pts = new float[10][2];
            for (int i = 0; i < 10; i++) {
                double a = Math.PI / 2 + i * Math.PI / 5;
                float rr = i % 2 == 0 ? r : r * 0.45f;
                pts[i][0] = cx + (float) Math.cos(a) * rr;
                pts[i][1] = cy + (float) Math.sin(a) * rr;
            }
            polygon(cx, cy, pts, mix(color, col(1f, 1f, 1f, color[3]), 0.4f), color, part);
        }

        /** Anneau fait de segments triangulés, jamais un disque plein. */
        private void ring(float cx, float cy, float rx, float ry, float width,
                          float[] color, int part, float phase) {
            int seg = quality == 0 ? 24 : 36;
            for (int i = 0; i < seg; i++) {
                if ((i + (int) (phase * 10)) % 3 == 2 && rarity < 3) continue;
                double a1 = i * Math.PI * 2 / seg;
                double a2 = (i + 1) * Math.PI * 2 / seg;
                float x1 = cx + (float) Math.cos(a1) * rx;
                float y1 = cy + (float) Math.sin(a1) * ry;
                float x2 = cx + (float) Math.cos(a2) * rx;
                float y2 = cy + (float) Math.sin(a2) * ry;
                ribbon(new float[][]{{x1, y1}, {x2, y2}}, width, width, color, part);
            }
        }

        private void particles(float cx, float cy, float radius, int n, float[] color) {
            for (int i = 0; i < n; i++) {
                double a = rng.f() * Math.PI * 2;
                float r = radius * rng.range(0.72f, 1.0f);
                float px = cx + (float) Math.cos(a) * r;
                float py = cy + (float) Math.sin(a) * r * 0.86f;
                if (Math.abs(px) > 0.94f || Math.abs(py) > 0.94f) continue;
                float s = rng.range(0.012f, 0.030f) * (1f + rarity * 0.06f);
                diamond(px, py, s, s * 1.7f,
                        alpha(mix(color, col(1f, 1f, 1f, 1f), rng.range(0f, 0.5f)),
                                rng.range(0.35f, 0.9f)), PART_PARTICLE);
            }
        }

        private void shadow(float cx, float cy, float rx) {
            ellipse(cx, cy, rx, rx * 0.20f, 0f,
                    col(0.02f, 0.03f, 0.08f, 0.30f), col(0.02f, 0.03f, 0.08f, 0.05f),
                    PART_BODY);
        }

        // ---------------------------------------------------------- créature

        void creature() {
            float grow = 0.64f + stageF * 0.38f; // bébé petit → transcendant grand
            // Proportions propres à la graine : aucune créature identique.
            float bodyW = 0.40f * rng.range(0.88f, 1.12f);
            float bodyH = 0.32f * rng.range(0.86f, 1.14f);
            float headR = (0.30f - stageF * 0.06f) * rng.range(0.90f, 1.10f);
            float headX = 0.36f, headY = 0.28f;
            float bodyX = -0.08f, bodyY = -0.12f;
            float wingScale = (0.72f + stageF * 0.42f) * rng.range(0.88f, 1.14f);
            float tailLen = rng.range(0.85f, 1.15f);
            float legLen = rng.range(0.85f, 1.15f);
            boolean wings = true, legs = true, tail = true;
            int legPairs = 2;
            switch (plan) {
                case 1: wingScale *= 1.32f; bodyW *= 0.92f; headX = 0.42f; legPairs = 1; break;
                case 2: wings = false; bodyW *= 1.08f; headY = 0.20f; break;
                case 3: wings = false; tail = false; bodyW *= 1.28f; bodyH *= 0.82f;
                        headX = 0.30f; headY = 0.16f; legPairs = 3; break;
                case 4: wings = false; bodyW *= 1.18f; bodyH *= 0.86f; legPairs = 3; break;
                case 5: wings = false; legs = false; bodyW *= 1.30f; bodyH *= 0.66f;
                        bodyY = -0.26f; headX = 0.48f; headY = 0.02f; break;
                case 6: wings = false; bodyW *= 1.16f; bodyH *= 0.94f; headX = 0.44f; headY = 0.10f; break;
                case 7: bodyW *= 0.86f; bodyH *= 1.02f; headY = 0.36f; legPairs = 1; break;
                case 8: bodyW *= 0.94f; legPairs = 3; wingScale *= 0.9f; break;
                case 9: legs = false; bodyW *= 1.24f; bodyH *= 0.78f; headX = 0.46f; headY = 0.08f; break;
                case 10: wings = false; bodyW *= 1.05f; bodyH *= 1.08f; headY = 0.34f; break;
                case 11: wingScale *= 1.05f; headY = 0.30f; break;
                case 12: legs = false; bodyW *= 0.82f; bodyH *= 1.05f; headX = 0.34f; headY = 0.38f; break;
                case 13: wings = false; bodyW *= 1.12f; bodyH *= 0.96f; legPairs = 4; break;
                case 14: wingScale *= 1.38f; bodyW *= 0.80f; bodyH *= 0.88f; legPairs = 1; break;
                case 15: bodyW *= 0.96f; headY = 0.30f; break;
                default: break;
            }
            bodyW *= grow; bodyH *= grow; headR *= grow;
            headX *= grow; headY = headY * grow + (1f - grow) * 0.10f;
            bodyX *= grow; bodyY *= grow;

            shadow(0f, -0.78f * grow - 0.06f, 0.52f * grow * (giant ? 1.12f : 1f));
            // Aura : anneaux + particules seulement, aucun voile plein cadre.
            float auraA = (0.15f + rarity * 0.05f + (shiny ? 0.14f : 0f));
            float auraR = 0.70f + stageF * 0.20f;
            if (rarity >= 1 || shiny || giant) {
                ring(0f, 0.02f, auraR, auraR * 0.95f, 0.010f + rarity * 0.002f,
                        alpha(acc, auraA), PART_PARTICLE, rng.f());
            }
            if (rarity >= 3 || shiny) {
                ring(0f, 0.02f, auraR + 0.07f, (auraR + 0.07f) * 0.95f, 0.007f,
                        alpha(mix(acc, col(1f, 0.85f, 0.35f, 1f), shiny ? 0.7f : 0.25f),
                                auraA * 0.8f), PART_PARTICLE, rng.f());
            }
            particles(0f, 0.05f, 0.88f,
                    (quality == 0 ? 4 : quality == 1 ? 8 : 13) + rarity + (shiny ? 4 : 0),
                    acc);

            if (wings) wing(-0.20f * grow, 0.30f * grow, wingScale * 0.82f, true);
            if (legs) legs(bodyX, bodyY, bodyW, bodyH, legLen * grow, legPairs, true);
            if (tail) tail(bodyX, bodyY, bodyW, tailLen * grow);
            if (plan == 4) scorpionTail(bodyX, bodyY, grow);
            if (plan == 15) extraTails(bodyX, bodyY, grow);

            // Cou puis corps.
            ribbon(new float[][]{{bodyX + bodyW * 0.45f, bodyY + bodyH * 0.35f},
                    {headX - headR * 0.55f, headY - headR * 0.55f},
                    {headX - headR * 0.25f, headY - headR * 0.25f}},
                    headR * 0.62f, headR * 0.52f, prim, PART_BODY);
            body(bodyX, bodyY, bodyW, bodyH);
            if (legs) legs(bodyX, bodyY, bodyW, bodyH, legLen * grow, legPairs, false);
            if (plan == 3 || plan == 4) claws(bodyX, bodyY, grow);
            if (wings) wing(-0.14f * grow, 0.22f * grow, wingScale, false);

            accessoryBehindHead(headX, headY, headR, grow);
            head(headX, headY, headR, grow);
            accessoryFront(headX, headY, headR, grow);
            face(headX, headY, headR, grow);
            varietyLayer(bodyX, bodyY, bodyW, bodyH, headX, headY, headR, grow);
            detail151(bodyX, bodyY, bodyW, bodyH, headX, headY, headR, grow);

            if (giant || rarity >= 5 || stage == 4) {
                star(headX - headR * 0.2f, headY + headR + 0.16f * grow,
                        0.055f * grow, col(1f, 0.84f, 0.30f, 0.95f), PART_PARTICLE);
            }
            particles(0f, 0.10f, 0.80f, quality == 2 ? 5 : 2, acc);
        }

        private void wing(float ox, float oy, float scale, boolean far) {
            float[] membrane = alpha(mix(seco, acc, far ? 0.18f : 0.38f),
                    plan == 8 ? 0.55f : far ? 0.78f : 0.96f);
            float tipX = ox - 0.62f * scale;
            float tipY = oy + 0.48f * scale;
            int scallops = 3 + rng.pick(3);
            float[][] pts = new float[scallops + 3][2];
            pts[0] = new float[]{ox, oy};
            pts[1] = new float[]{ox - 0.30f * scale, oy + 0.42f * scale};
            pts[2] = new float[]{tipX, tipY};
            for (int i = 0; i < scallops; i++) {
                float t = (i + 1) / (float) scallops;
                pts[3 + i] = new float[]{
                        tipX + (ox - tipX) * t,
                        tipY + (oy - 0.10f * scale - tipY) * t
                                - (i % 2 == 0 ? 0.10f : 0.02f) * scale};
            }
            polygon(ox - 0.22f * scale, oy + 0.14f * scale, pts,
                    mix(membrane, col(1f, 1f, 1f, membrane[3]), 0.25f), membrane, PART_WING);
            // Nervures de l'aile.
            for (int i = 0; i < 3; i++) {
                float fx = tipX + i * 0.18f * scale;
                float fy = tipY - i * 0.16f * scale;
                ribbon(new float[][]{{ox, oy},
                        {(ox + fx) / 2f, oy + 0.34f * scale}, {fx, fy}},
                        0.016f * scale, 0.008f * scale, shade(seco, far ? 0.55f : 0.72f),
                        PART_WING);
            }
            if (plan == 7 || plan == 11) { // plumes
                for (int i = 0; i < 4; i++) {
                    float px = ox - (0.18f + i * 0.11f) * scale;
                    float py = oy + (0.30f - i * 0.05f) * scale;
                    ellipse(px, py, 0.16f * scale, 0.045f * scale, -0.7f,
                            alpha(mix(acc, prim, i / 4f), far ? 0.7f : 0.92f),
                            alpha(mix(acc, prim, i / 4f), far ? 0.7f : 0.92f), PART_WING);
                }
            }
        }

        private void legs(float bodyX, float bodyY, float bodyW, float bodyH,
                          float legLen, int pairs, boolean far) {
            float[] color = far ? shade(prim, 0.68f) : prim;
            for (int i = 0; i < pairs; i++) {
                float t = pairs == 1 ? 0.65f : i / (float) (pairs - 1);
                float hipX = bodyX - bodyW * 0.62f + t * bodyW * 1.24f;
                float hipY = bodyY - bodyH * 0.55f;
                float spread = (plan == 3 || plan == 4 || plan == 8 || plan == 13)
                        ? (t - 0.5f) * 0.42f : 0.10f;
                float kneeX = hipX + spread * 0.6f + 0.05f;
                float kneeY = hipY - 0.20f * legLen;
                float footX = hipX + spread + 0.12f;
                float footY = hipY - 0.42f * legLen;
                ribbon(new float[][]{{hipX, hipY}, {kneeX, kneeY}, {footX, footY}},
                        0.055f, 0.038f, color, PART_BODY);
                ellipse(footX + 0.035f, footY - 0.012f, 0.075f, 0.032f, color, PART_BODY);
                for (int claw = 0; claw < 3; claw++) {
                    spike(footX + 0.07f, footY - 0.02f + claw * 0.018f,
                            footX + 0.15f, footY - 0.035f + claw * 0.022f,
                            0.014f, cream, PART_BODY);
                }
            }
        }

        private void tail(float bodyX, float bodyY, float bodyW, float len) {
            float curl = rng.range(-0.10f, 0.22f);
            float[][] pts = {
                    {bodyX - bodyW * 0.82f, bodyY - 0.02f},
                    {bodyX - bodyW - 0.22f * len, bodyY - 0.20f * len},
                    {bodyX - bodyW - 0.40f * len, bodyY - 0.10f * len + curl},
                    {bodyX - bodyW - 0.46f * len, bodyY + 0.14f * len + curl}};
            ribbon(pts, 0.085f, 0.035f, prim, PART_TAIL);
            float tx = pts[3][0], ty = pts[3][1];
            int tip = rng.pick(5);
            if (plan == 9 || plan == 12) tip = 3;
            if (plan == 7) tip = 4;
            if (tip == 0) spike(tx, ty, tx - 0.13f, ty + 0.16f, 0.055f, acc, PART_TAIL);
            else if (tip == 1) diamond(tx - 0.03f, ty + 0.05f, 0.07f, 0.13f, acc, PART_TAIL);
            else if (tip == 2) ellipse(tx - 0.02f, ty + 0.04f, 0.09f, 0.11f, acc, PART_TAIL);
            else if (tip == 3) { // nageoire / fluke
                polygon(tx, ty, new float[][]{{tx, ty}, {tx - 0.20f, ty + 0.16f},
                        {tx - 0.10f, ty}, {tx - 0.20f, ty - 0.16f}},
                        mix(acc, prim, 0.3f), acc, PART_TAIL);
            } else { // plumes de queue
                for (int i = -1; i <= 1; i++) {
                    ellipse(tx - 0.10f, ty + i * 0.07f, 0.16f, 0.045f, i * 0.45f,
                            mix(acc, prim, 0.35f), mix(acc, prim, 0.35f), PART_TAIL);
                }
            }
        }

        private void extraTails(float bodyX, float bodyY, float grow) {
            int n = 2 + stage + rng.pick(2); // renard esprit : queues croissantes
            for (int i = 0; i < n; i++) {
                float lift = (i - n / 2f) * 0.16f * grow;
                ribbon(new float[][]{{bodyX - 0.30f * grow, bodyY},
                        {bodyX - 0.58f * grow, bodyY - 0.12f * grow + lift},
                        {bodyX - 0.78f * grow, bodyY + 0.16f * grow + lift}},
                        0.075f * grow, 0.030f * grow,
                        alpha(mix(prim, acc, i / (float) n), 0.92f), PART_TAIL);
                ellipse(bodyX - 0.80f * grow, bodyY + 0.18f * grow + lift,
                        0.07f * grow, 0.10f * grow, belly, PART_TAIL);
            }
        }

        private void scorpionTail(float bodyX, float bodyY, float grow) {
            float[][] pts = {{bodyX - 0.42f * grow, bodyY + 0.10f * grow},
                    {bodyX - 0.72f * grow, bodyY + 0.42f * grow},
                    {bodyX - 0.62f * grow, bodyY + 0.72f * grow},
                    {bodyX - 0.34f * grow, bodyY + 0.82f * grow}};
            ribbon(pts, 0.075f * grow, 0.045f * grow, seco, PART_TAIL);
            spike(pts[3][0], pts[3][1], pts[3][0] + 0.16f * grow,
                    pts[3][1] - 0.10f * grow, 0.045f * grow, acc, PART_TAIL);
        }

        private void claws(float bodyX, float bodyY, float grow) {
            for (int side = 0; side < 2; side++) {
                float cx = bodyX + (0.48f + side * 0.22f) * grow;
                float cy = bodyY - (0.18f + side * 0.16f) * grow;
                ribbon(new float[][]{{bodyX + 0.30f * grow, bodyY - 0.10f * grow},
                        {cx - 0.10f * grow, cy + 0.08f * grow}, {cx, cy}},
                        0.055f * grow, 0.045f * grow, prim, PART_BODY);
                ellipse(cx, cy, 0.13f * grow, 0.10f * grow, 0.5f, prim, prim, PART_BODY);
                spike(cx + 0.08f * grow, cy + 0.05f * grow,
                        cx + 0.24f * grow, cy + 0.14f * grow, 0.045f * grow, prim, PART_BODY);
                spike(cx + 0.08f * grow, cy - 0.04f * grow,
                        cx + 0.22f * grow, cy - 0.12f * grow, 0.040f * grow, shade(prim, 0.85f),
                        PART_BODY);
            }
        }

        private void body(float cx, float cy, float rx, float ry) {
            if (plan == 10) { // golem angulaire
                float[][] pts = new float[9][2];
                for (int i = 0; i < 9; i++) {
                    double a = i * Math.PI * 2 / 9;
                    float rr = 0.88f + rng.range(0f, 0.18f);
                    pts[i][0] = cx + (float) Math.cos(a) * rx * rr;
                    pts[i][1] = cy + (float) Math.sin(a) * ry * rr;
                }
                polygon(cx, cy, pts, mix(prim, col(1f, 1f, 1f, 1f), 0.25f), prim, PART_BODY);
            } else {
                outlinedEllipse(cx, cy, rx, ry, plan == 5 || plan == 9 ? -0.08f : 0f,
                        prim, PART_BODY);
            }
            // Ventre clair en plaques.
            ellipse(cx + rx * 0.16f, cy - ry * 0.40f, rx * 0.50f, ry * 0.50f,
                    mix(belly, col(1f, 1f, 1f, 1f), 0.12f), belly, PART_BODY);
            for (int i = 0; i < 3; i++) {
                float yy = cy - ry * (0.62f - i * 0.30f);
                ribbon(new float[][]{{cx - rx * 0.25f, yy},
                        {cx + rx * 0.18f, yy - ry * 0.10f},
                        {cx + rx * 0.58f, yy}}, 0.012f, 0.012f,
                        alpha(shade(belly, 0.72f), 0.8f), PART_BODY);
            }
            // Motifs propres à la graine, contenus dans le corps.
            int pattern = rng.pick(5);
            int motifs = quality == 0 ? 5 : quality == 1 ? 8 : 12;
            for (int i = 0; i < motifs; i++) {
                float px = cx + rng.range(-0.72f, 0.72f) * rx;
                float py = cy + rng.range(-0.55f, 0.78f) * ry;
                float s = rng.range(0.025f, 0.065f);
                float[] mc = alpha(mix(acc, seco, rng.f() * 0.5f), 0.72f);
                if (pattern == 0) ellipse(px, py, s, s * 0.72f, mc, PART_BODY);
                else if (pattern == 1) diamond(px, py, s * 0.8f, s * 1.25f, mc, PART_BODY);
                else if (pattern == 2) star(px, py, s, mc, PART_BODY);
                else if (pattern == 3) spike(px, py - s, px + s * 0.4f, py + s * 1.6f,
                        s * 0.55f, mc, PART_BODY);
                else ellipse(px, py, s * 1.5f, s * 0.42f, rng.range(-0.7f, 0.7f), mc, mc,
                        PART_BODY);
            }
            // Écailles en arcs triangulés sur le dos.
            if (plan != 6 && plan != 10) {
                for (int row = 0; row < 3; row++) {
                    for (int i = 0; i < 5; i++) {
                        float px = cx - rx * 0.62f + i * rx * 0.30f + (row % 2) * rx * 0.13f;
                        float py = cy + ry * (0.58f - row * 0.34f);
                        ellipse(px, py, rx * 0.13f, ry * 0.16f,
                                alpha(mix(prim, acc, 0.28f), 0.55f), PART_BODY);
                    }
                }
            }
            // Carapace tortue / crabe / scorpion : dôme + segments.
            if (plan == 3 || plan == 4 || plan == 6 || plan == 13) {
                ellipse(cx, cy + ry * 0.28f, rx * 0.92f, ry * 0.78f,
                        mix(seco, acc, 0.25f), seco, PART_BODY);
                for (int i = -2; i <= 2; i++) {
                    diamond(cx + i * rx * 0.34f, cy + ry * (0.42f - Math.abs(i) * 0.10f),
                            rx * 0.15f, ry * 0.20f, alpha(mix(acc, prim, 0.4f), 0.85f),
                            PART_BODY);
                }
            }
            // Crête dorsale croissante avec le stade.
            int spikes = 3 + stage + (rarity >= 4 ? 2 : 0);
            if (plan != 3 && plan != 6 && plan != 8) {
                for (int i = 0; i < spikes; i++) {
                    float t = spikes == 1 ? 0.5f : i / (float) (spikes - 1);
                    float px = cx - rx * 0.78f + t * rx * 1.45f;
                    float py = cy + ry * (0.72f + 0.24f * (float) Math.sin(t * Math.PI));
                    float h = (0.10f + stageF * 0.10f) * (0.75f + 0.45f * (float) Math.sin(t * Math.PI));
                    spike(px, py, px + 0.05f, py + h, 0.045f,
                            mix(acc, prim, t * 0.5f), PART_BODY);
                }
            }
            // Reflet dorsal.
            ellipse(cx - rx * 0.18f, cy + ry * 0.48f, rx * 0.48f, ry * 0.20f, -0.25f,
                    col(1f, 1f, 1f, 0.20f), col(1f, 1f, 1f, 0.02f), PART_BODY);
        }

        private void accessoryBehindHead(float hx, float hy, float hr, float grow) {
            float horn = (0.22f + stageF * 0.18f) * grow * rng.range(0.85f, 1.2f);
            if (plan == 2 || plan == 11 || plan == 14 || plan == 15) { // oreilles
                for (int side = 0; side < 2; side++) {
                    float ex = hx + (side == 0 ? -0.55f : 0.35f) * hr;
                    spike(ex, hy + hr * 0.72f, ex + (side == 0 ? -0.16f : 0.10f) * grow,
                            hy + hr + horn, 0.085f * grow, prim, PART_BODY);
                    spike(ex, hy + hr * 0.78f, ex + (side == 0 ? -0.10f : 0.06f) * grow,
                            hy + hr + horn * 0.72f, 0.045f * grow,
                            col(1f, 0.62f, 0.68f, 1f), PART_BODY);
                }
            } else if (plan == 8 || plan == 13) { // antennes
                for (int side = 0; side < 2; side++) {
                    float sx = hx + (side == 0 ? -0.25f : 0.35f) * hr;
                    float tx = sx + (side == 0 ? -0.34f : 0.20f) * grow;
                    float ty = hy + hr + horn * 1.25f;
                    ribbon(new float[][]{{sx, hy + hr * 0.8f},
                            {(sx + tx) / 2f, ty - 0.08f * grow}, {tx, ty}},
                            0.020f * grow, 0.014f * grow, seco, PART_BODY);
                    ellipse(tx, ty, 0.055f * grow, 0.055f * grow,
                            mix(acc, col(1f, 1f, 1f, 1f), 0.3f), PART_PARTICLE);
                }
            } else if (plan == 3) { // yeux sur tiges du crabe
                for (int side = 0; side < 2; side++) {
                    float sx = hx + (side == 0 ? -0.15f : 0.45f) * hr;
                    ribbon(new float[][]{{sx, hy + hr * 0.6f},
                            {sx, hy + hr + horn * 0.8f}},
                            0.030f * grow, 0.026f * grow, prim, PART_BODY);
                }
            } else if (plan != 5 && plan != 6 && plan != 9 && plan != 12) { // cornes
                spike(hx - hr * 0.45f, hy + hr * 0.72f,
                        hx - hr - horn * 0.75f, hy + hr + horn * 0.72f,
                        0.065f * grow, cream, PART_BODY);
                spike(hx + hr * 0.28f, hy + hr * 0.88f,
                        hx - hr * 0.05f, hy + hr + horn,
                        0.058f * grow, cream, PART_BODY);
            }
            if (plan == 2 || plan == 11 || plan == 15) { // crinière
                for (int i = 0; i < 7; i++) {
                    double a = Math.PI * (0.55 + i * 0.16);
                    float px = hx + (float) Math.cos(a) * hr * 1.02f;
                    float py = hy + (float) Math.sin(a) * hr * 1.02f;
                    spike(px, py, px + (float) Math.cos(a) * 0.16f * grow,
                            py + (float) Math.sin(a) * 0.16f * grow,
                            0.055f * grow, mix(acc, seco, i / 7f), PART_BODY);
                }
            }
        }

        private void head(float hx, float hy, float hr, float grow) {
            if (plan == 10) {
                float[][] pts = new float[8][2];
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI * 2 / 8;
                    pts[i][0] = hx + (float) Math.cos(a) * hr * 1.05f;
                    pts[i][1] = hy + (float) Math.sin(a) * hr;
                }
                polygon(hx, hy, pts, mix(prim, col(1f, 1f, 1f, 1f), 0.25f), prim, PART_BODY);
            } else {
                outlinedEllipse(hx, hy, hr * 1.06f, hr, 0f, prim, PART_BODY);
            }
            // Museau / bec / trompe selon plan.
            if (plan == 7) { // bec
                polygon(hx + hr * 0.95f, hy - hr * 0.12f, new float[][]{
                        {hx + hr * 0.55f, hy + hr * 0.28f},
                        {hx + hr * 1.72f, hy - hr * 0.05f},
                        {hx + hr * 0.62f, hy - hr * 0.42f}},
                        col(1f, 0.72f, 0.25f, 1f), col(0.92f, 0.52f, 0.16f, 1f), PART_BODY);
            } else if (plan == 12) { // museau tubulaire d'hippocampe
                ribbon(new float[][]{{hx + hr * 0.55f, hy - hr * 0.05f},
                        {hx + hr * 1.25f, hy - hr * 0.02f},
                        {hx + hr * 1.55f, hy + hr * 0.12f}},
                        hr * 0.30f, hr * 0.20f, prim, PART_BODY);
            } else if (plan != 3 && plan != 13) {
                outlinedEllipse(hx + hr * 0.82f, hy - hr * 0.30f,
                        hr * 0.68f, hr * 0.48f, -0.08f,
                        mix(prim, belly, 0.30f), PART_BODY);
            }
            // Joue + reflet.
            ellipse(hx + hr * 0.05f, hy - hr * 0.38f, hr * 0.30f, hr * 0.20f,
                    col(1f, 0.55f, 0.60f, silhouette ? 0f : 0.30f - stageF * 0.10f),
                    PART_BODY);
            ellipse(hx - hr * 0.28f, hy + hr * 0.48f, hr * 0.42f, hr * 0.20f, -0.4f,
                    col(1f, 1f, 1f, 0.28f), col(1f, 1f, 1f, 0.03f), PART_BODY);
        }

        private void accessoryFront(float hx, float hy, float hr, float grow) {
            if (rarity >= 5 || giant || stage == 4) { // couronne des formes majeures
                float cy = hy + hr + 0.055f * grow;
                ellipse(hx, cy, hr * 0.72f, 0.045f * grow,
                        col(1f, 0.82f, 0.30f, 1f), PART_BODY);
                for (int i = -1; i <= 1; i++) {
                    spike(hx + i * hr * 0.48f, cy, hx + i * hr * 0.52f,
                            cy + (i == 0 ? 0.20f : 0.14f) * grow,
                            0.045f * grow, col(1f, 0.84f, 0.32f, 1f), PART_BODY);
                }
                diamond(hx, cy + 0.02f, 0.045f * grow, 0.065f * grow, acc, PART_BODY);
            }
            if (plan == 10 || plan == 13) { // cristaux de tête
                for (int i = 0; i < 3; i++) {
                    float px = hx - hr * 0.45f + i * hr * 0.42f;
                    diamond(px, hy + hr + 0.10f * grow, 0.055f * grow,
                            (0.11f + i * 0.025f) * grow, acc, PART_BODY);
                }
            }
            if (plan == 7) { // crête de plumes
                for (int i = 0; i < 3; i++) {
                    ellipse(hx - hr * 0.25f + i * hr * 0.28f, hy + hr + 0.08f * grow,
                            0.16f * grow, 0.045f * grow, -0.55f + i * 0.35f,
                            mix(acc, prim, i / 3f), mix(acc, prim, i / 3f), PART_BODY);
                }
            }
        }

        private void face(float hx, float hy, float hr, float grow) {
            float eyeX = hx + hr * 0.38f, eyeY = hy + hr * 0.18f;
            float eyeR = hr * (0.34f - stageF * 0.07f) * rng.range(0.92f, 1.10f);
            if (silhouette) {
                ellipse(eyeX, eyeY, eyeR * 0.55f, eyeR * 0.55f,
                        alpha(acc, 0.95f), PART_BODY);
                return;
            }
            if (plan == 8 || plan == 13) { // œil composé à facettes
                ellipse(eyeX, eyeY, eyeR * 1.05f, eyeR * 1.18f, dark, PART_BODY);
                for (int i = 0; i < 9; i++) {
                    float px = eyeX + rng.range(-0.62f, 0.62f) * eyeR;
                    float py = eyeY + rng.range(-0.68f, 0.68f) * eyeR;
                    ellipse(px, py, eyeR * 0.20f, eyeR * 0.20f,
                            alpha(mix(acc, col(1f, 1f, 1f, 1f), rng.f() * 0.6f), 0.9f),
                            PART_BODY);
                }
            } else {
                ellipse(eyeX, eyeY, eyeR, eyeR * 1.12f, col(1f, 1f, 1f, 1f), PART_BODY);
                ellipse(eyeX + eyeR * 0.18f, eyeY, eyeR * 0.62f, eyeR * 0.70f,
                        mix(acc, seco, 0.30f), PART_BODY);
                ellipse(eyeX + eyeR * 0.22f, eyeY, eyeR * 0.27f, eyeR * 0.46f,
                        dark, PART_BODY);
                ellipse(eyeX - eyeR * 0.18f, eyeY + eyeR * 0.34f,
                        eyeR * 0.20f, eyeR * 0.20f, col(1f, 1f, 1f, 0.98f), PART_BODY);
                ellipse(eyeX + eyeR * 0.38f, eyeY - eyeR * 0.30f,
                        eyeR * 0.10f, eyeR * 0.10f, col(1f, 1f, 1f, 0.85f), PART_BODY);
            }
            if (plan == 3) { // second œil sur tige
                ellipse(hx - hr * 0.15f, hy + hr + 0.20f * grow,
                        eyeR * 0.72f, eyeR * 0.72f, col(1f, 1f, 1f, 1f), PART_BODY);
                ellipse(hx - hr * 0.15f, hy + hr + 0.20f * grow,
                        eyeR * 0.34f, eyeR * 0.34f, dark, PART_BODY);
            }
            // Narine, bouche, dent / crocs.
            float snoutX = hx + hr * 1.22f, snoutY = hy - hr * 0.22f;
            ellipse(snoutX, snoutY + hr * 0.16f, 0.022f * grow, 0.022f * grow,
                    shade(seco, 0.55f), PART_BODY);
            ribbon(new float[][]{{snoutX + hr * 0.12f, snoutY - hr * 0.16f},
                    {hx + hr * 0.72f, snoutY - hr * 0.30f},
                    {hx + hr * 0.38f, snoutY - hr * 0.24f}},
                    0.014f * grow, 0.012f * grow, shade(seco, 0.5f), PART_BODY);
            spike(hx + hr * 0.92f, snoutY - hr * 0.28f,
                    hx + hr * 0.98f, snoutY - hr * 0.58f,
                    0.030f * grow, col(1f, 0.99f, 0.94f, 1f), PART_BODY);
            if (plan == 2 || plan == 14) {
                spike(hx + hr * 0.58f, snoutY - hr * 0.30f,
                        hx + hr * 0.62f, snoutY - hr * 0.62f,
                        0.026f * grow, col(1f, 0.99f, 0.94f, 1f), PART_BODY);
            }
        }


        /** 11.0 : accessoires, mutations, matériaux, visages variés.
         *  Tout est triangulé et contenu dans les bornes normalisées. */
        private void varietyLayer(float bx, float by, float bw, float bh,
                                  float hx, float hy, float hr, float grow) {
            Rng v = new Rng(seed * 1103515245L + plan * 12345L + stage * 777L);
            int material = Math.floorMod(seed, 6);
            int accessory = Math.floorMod(seed / 7, 9);
            int mutation = Math.floorMod(seed / 13, 8);
            int faceVar = Math.floorMod(seed / 29, 6);
            float[] glow = alpha(mix(acc, col(1f,1f,1f,1f), 0.35f), silhouette ? 0.9f : 0.75f);
            if (!silhouette) {
                for (int i = 0; i < (quality == 0 ? 5 : 9); i++) {
                    float px = bx + v.range(-0.68f, 0.68f) * bw;
                    float py = by + v.range(-0.45f, 0.80f) * bh;
                    float sz = v.range(0.035f, 0.075f) * grow;
                    if (material == 0) ellipse(px, py, sz, sz*0.62f, alpha(mix(prim,acc,0.45f),0.55f), PART_BODY);
                    else if (material == 1) diamond(px, py, sz*0.62f, sz*1.25f, alpha(glow,0.65f), PART_BODY);
                    else if (material == 2) spike(px, py, px + sz*0.5f, py + sz*1.7f, sz*0.42f, alpha(mix(prim,belly,0.4f),0.7f), PART_BODY);
                    else if (material == 3) ellipse(px, py, sz*1.55f, sz*0.42f, v.range(-0.8f,0.8f), alpha(mix(acc,prim,0.35f),0.72f), alpha(mix(acc,prim,0.35f),0.72f), PART_BODY);
                    else if (material == 4) ribbon(new float[][]{{px-sz,py},{px,py+sz*0.55f},{px+sz,py}}, 0.012f*grow, 0.012f*grow, alpha(col(1f,0.86f,0.42f,1f),0.8f), PART_BODY);
                    else ellipse(px, py, sz*1.5f, sz*0.72f, col(1f,1f,1f,0.20f), col(1f,1f,1f,0.02f), PART_BODY);
                }
            }
            if (mutation == 0 && stage >= 1) {
                polygon(bx - bw*0.25f, by + bh*0.65f, new float[][]{
                    {bx-bw*0.1f, by+bh*0.55f},{bx-bw*0.85f, by+bh*1.45f},
                    {bx-bw*0.72f, by+bh*0.72f},{bx-bw*0.35f, by+bh*0.95f}},
                    alpha(mix(seco,acc,0.5f),0.88f), alpha(mix(seco,acc,0.5f),0.88f), PART_WING);
            } else if (mutation == 1) {
                diamond(hx + hr*0.18f, hy + hr*0.72f, hr*0.16f, hr*0.24f, glow, PART_BODY);
                ellipse(hx + hr*0.18f, hy + hr*0.72f, hr*0.055f, hr*0.055f, col(1f,1f,1f,0.95f), PART_BODY);
            } else if (mutation == 2 && stage >= 2) {
                for (int i=0;i<4;i++) diamond(bx-bw*0.55f+i*bw*0.36f, by+bh*(1.02f-0.10f*Math.abs(i-1.5f)), 0.045f*grow, (0.10f+0.025f*i)*grow, glow, PART_BODY);
            } else if (mutation == 3) {
                for (int side=0;side<2;side++) {
                    float sx = hx - hr*(0.72f+side*0.18f), sy = hy - hr*(0.05f+side*0.28f);
                    polygon(sx, sy, new float[][]{{sx+hr*0.25f,sy+hr*0.18f},{sx-hr*0.55f,sy+hr*0.42f},{sx-hr*0.42f,sy-hr*0.22f},{sx+hr*0.18f,sy-hr*0.20f}},
                        alpha(mix(acc,prim,0.3f),0.9f), alpha(mix(acc,prim,0.3f),0.9f), PART_BODY);
                }
            } else if (mutation == 4 && stage >= 1) {
                spike(hx-hr*0.05f, hy+hr*0.86f, hx-hr*0.28f, hy+hr+0.34f*grow, 0.045f*grow, cream, PART_BODY);
            } else if (mutation == 5) {
                ellipse(bx-bw*1.18f, by+bh*0.55f, 0.075f*grow, 0.075f*grow, glow, PART_PARTICLE);
                ring(bx-bw*1.18f, by+bh*0.55f, 0.115f*grow, 0.115f*grow, 0.010f*grow, alpha(acc,0.75f), PART_PARTICLE, v.f());
            } else if (mutation == 6 && stage >= 2) {
                ring(0f, 0.02f, 0.58f+stageF*0.16f, 0.55f+stageF*0.15f, 0.008f, alpha(acc,0.55f), PART_PARTICLE, v.f());
            } else if (mutation == 7) {
                for (int side=0;side<2;side++) ribbon(new float[][]{
                    {hx+hr*0.95f, hy-hr*(0.18f+side*0.22f)},
                    {hx+hr*1.55f, hy-hr*(0.02f+side*0.30f)},
                    {hx+hr*1.85f, hy+hr*(0.18f-side*0.34f)}},
                    0.012f*grow, 0.006f*grow, alpha(mix(cream,acc,0.35f),0.9f), PART_BODY);
            }
            if (!silhouette) {
                if (stage == 0 || accessory == 0) {
                    float nx = hx - hr*0.42f, ny = hy + hr*0.88f;
                    polygon(nx, ny, new float[][]{{nx,ny},{nx-0.20f*grow,ny+0.13f*grow},{nx-0.18f*grow,ny-0.11f*grow}}, mix(acc,prim,0.25f), mix(acc,prim,0.25f), PART_BODY);
                    polygon(nx, ny, new float[][]{{nx,ny},{nx+0.18f*grow,ny+0.14f*grow},{nx+0.20f*grow,ny-0.10f*grow}}, mix(acc,prim,0.45f), mix(acc,prim,0.45f), PART_BODY);
                    ellipse(nx, ny, 0.045f*grow, 0.045f*grow, col(1f,0.86f,0.42f,1f), PART_BODY);
                } else if (accessory == 1) {
                    ring(hx-hr*0.55f, hy-hr*0.72f, hr*0.62f, hr*0.42f, 0.030f*grow, col(1f,0.82f,0.34f,1f), PART_BODY, 0.15f);
                    diamond(hx-hr*0.08f, hy-hr*1.08f, 0.055f*grow, 0.085f*grow, glow, PART_BODY);
                } else if (accessory == 2) {
                    ribbon(new float[][]{{hx-hr*0.95f,hy-hr*0.62f},{hx-hr*0.25f,hy-hr*0.92f},{hx+hr*0.35f,hy-hr*0.70f}}, 0.085f*grow, 0.075f*grow, mix(acc,seco,0.25f), PART_BODY);
                    ribbon(new float[][]{{hx-hr*0.72f,hy-hr*0.78f},{hx-hr*0.95f,hy-hr*1.35f},{hx-hr*0.62f,hy-hr*1.72f}}, 0.070f*grow, 0.045f*grow, mix(acc,seco,0.45f), PART_BODY);
                } else if (accessory == 3) {
                    ellipse(bx+bw*0.52f, by+bh*0.52f, bw*0.34f, bh*0.34f, -0.35f, mix(col(0.72f,0.76f,0.84f,1f),acc,0.25f), shade(seco,0.75f), PART_BODY);
                    diamond(bx+bw*0.52f, by+bh*0.58f, 0.045f*grow, 0.070f*grow, glow, PART_BODY);
                } else if (accessory == 4) {
                    float fx = hx+hr*0.55f, fy = hy+hr*0.82f;
                    for (int i=0;i<5;i++){ double a=i*Math.PI*2/5; ellipse(fx+(float)Math.cos(a)*0.075f*grow, fy+(float)Math.sin(a)*0.075f*grow, 0.065f*grow, 0.042f*grow, (float)a, mix(acc,col(1f,0.62f,0.72f,1f),0.45f), mix(acc,col(1f,0.62f,0.72f,1f),0.45f), PART_BODY); }
                    ellipse(fx, fy, 0.040f*grow, 0.040f*grow, col(1f,0.86f,0.35f,1f), PART_BODY);
                } else if (accessory == 5 && stage >= 2) {
                    ring(hx, hy+hr+0.24f*grow, hr*0.72f, hr*0.24f, 0.018f*grow, alpha(col(1f,0.88f,0.45f,1f),0.92f), PART_PARTICLE, 0f);
                } else if (accessory == 6) {
                    ellipse(hx-hr*0.25f, hy-hr*1.02f, 0.075f*grow, 0.075f*grow, col(1f,0.82f,0.34f,1f), PART_BODY);
                    star(hx-hr*0.25f, hy-hr*1.02f, 0.040f*grow, mix(acc,seco,0.3f), PART_BODY);
                } else if (accessory == 7) {
                    ring(bx+bw*0.62f, by-bh*0.72f, 0.085f*grow, 0.060f*grow, 0.020f*grow, glow, PART_BODY, 0.2f);
                } else {
                    polygon(bx+bw*0.35f, by+bh*0.35f, new float[][]{
                        {bx+bw*0.72f,by+bh*0.72f},{bx-bw*0.25f,by+bh*0.35f},
                        {bx-bw*0.45f,by-bh*0.85f},{bx+bw*0.55f,by-bh*0.55f}},
                        alpha(mix(seco,acc,0.35f),0.82f), alpha(mix(seco,acc,0.35f),0.82f), PART_BODY);
                }
                float eyeX = hx + hr*0.38f, eyeY = hy + hr*0.18f;
                if (faceVar == 0) ribbon(new float[][]{{eyeX-hr*0.28f,eyeY+hr*0.42f},{eyeX,eyeY+hr*0.52f},{eyeX+hr*0.30f,eyeY+hr*0.40f}}, 0.018f*grow, 0.014f*grow, shade(seco,0.55f), PART_BODY);
                else if (faceVar == 1) { for(int i=0;i<3;i++) spike(eyeX+hr*(0.18f+i*0.14f), eyeY+hr*0.34f, eyeX+hr*(0.30f+i*0.16f), eyeY+hr*0.58f, 0.012f*grow, dark, PART_BODY); }
                else if (faceVar == 2) star(eyeX+hr*0.08f, eyeY, hr*0.13f, col(1f,0.92f,0.55f,0.95f), PART_BODY);
                else if (faceVar == 3) ellipse(hx+hr*0.92f, hy-hr*0.68f, hr*0.16f, hr*0.10f, -0.25f, col(1f,0.48f,0.58f,1f), col(1f,0.48f,0.58f,1f), PART_BODY);
                else if (faceVar == 4) spike(hx+hr*0.62f, hy-hr*0.55f, hx+hr*0.66f, hy-hr*0.88f, 0.026f*grow, col(1f,0.99f,0.94f,1f), PART_BODY);
                else ellipse(hx+hr*0.72f, hy-hr*0.42f, hr*0.20f, hr*0.11f, col(1f,0.55f,0.60f,0.42f), PART_BODY);
            }
        }


        /** 15.1 finition jeu populaire: écailles/fourrure en arcs, joues,
         *  sourcil expressif, collier-gemme, orteils et reflets. Borné. */
        private void detail151(float bx,float by,float bw,float bh,float hx,float hy,float hr,float grow){
            if (silhouette) return;
            int rows = quality==0?2:3;
            for(int r=0;r<rows;r++) for(int i=0;i<5;i++){
                float px=bx-bw*0.55f+i*bw*0.27f+(r%2)*bw*0.10f;
                float py=by+bh*(0.42f-r*0.34f);
                ribbon(new float[][]{{px-bw*0.11f,py},{px,py-bh*0.16f},{px+bw*0.11f,py}},
                    0.012f*grow,0.010f*grow,alpha(mix(belly,acc,0.28f),0.62f),PART_BODY);
            }
            // Joues, sourcil, reflet museau, petite dent supplémentaire.
            ellipse(hx+hr*0.58f,hy-hr*0.48f,hr*0.20f,hr*0.11f,-0.2f,
                alpha(col(1f,0.48f,0.58f,1f),0.48f),alpha(col(1f,0.48f,0.58f,1f),0.48f),PART_BODY);
            ribbon(new float[][]{{hx+hr*0.05f,hy+hr*0.62f},{hx+hr*0.38f,hy+hr*0.72f},{hx+hr*0.72f,hy+hr*0.58f}},
                0.020f*grow,0.014f*grow,shade(seco,0.48f),PART_BODY);
            ellipse(hx+hr*1.05f,hy-hr*0.02f,hr*0.16f,hr*0.07f,-0.35f,
                alpha(col(1,1,1,1),0.42f),alpha(col(1,1,1,1),0.42f),PART_BODY);
            // Collier et gemme élémentaire au cou.
            ribbon(new float[][]{{hx-hr*0.78f,hy-hr*0.55f},{hx-hr*0.38f,hy-hr*0.88f},{hx+hr*0.08f,hy-hr*0.72f}},
                0.045f*grow,0.040f*grow,col(0.98f,0.76f,0.28f,1f),PART_BODY);
            diamond(hx-hr*0.36f,hy-hr*0.96f,0.055f*grow,0.085f*grow,acc,PART_BODY);
            ellipse(hx-hr*0.38f,hy-hr*0.92f,0.018f*grow,0.018f*grow,col(1,1,1,0.95f),PART_BODY);
            // Touffes de fourrure/crête le long du dos.
            for(int i=0;i<5;i++){
                float px=bx+bw*(0.55f-i*0.27f), py=by+bh*(0.82f-Math.abs(i-2)*0.08f);
                spike(px,py,px-bw*0.10f,py+bh*0.34f,0.035f*grow,mix(acc,prim,0.35f),PART_BODY);
            }
        }

        // -------------------------------------------------------------- œuf

        void egg(float hatch) {
            shadow(0f, -0.72f, 0.46f);
            if (rarity >= 1 || shiny) {
                ring(0f, 0f, 0.82f, 0.86f, 0.012f, alpha(acc, 0.35f + rarity * 0.05f),
                        PART_PARTICLE, rng.f());
            }
            particles(0f, 0.05f, 0.90f, (quality == 0 ? 4 : 9) + rarity, acc);
            // Coquille triangulée : ovale resserré en haut.
            int seg = quality == 0 ? 24 : 36;
            float[][] shell = new float[seg][2];
            for (int i = 0; i < seg; i++) {
                double a = i * Math.PI * 2 / seg;
                float x = (float) Math.cos(a) * 0.46f;
                float y = (float) Math.sin(a) * 0.62f - 0.02f;
                if (y > 0) x *= 1f - y * 0.34f;
                shell[i] = new float[]{x, y};
            }
            // Contour puis coquille dégradée.
            float[][] outer = new float[seg][2];
            for (int i = 0; i < seg; i++) {
                outer[i] = new float[]{shell[i][0] * 1.045f, shell[i][1] * 1.035f - 0.01f};
            }
            polygon(0f, -0.02f, outer, outline, outline, PART_EGG);
            polygon(0f, 0.10f, shell,
                    mix(prim, col(1f, 1f, 1f, 1f), 0.18f), shade(prim, 0.94f), PART_EGG);
            // Motifs contenus dans la largeur de la coquille à chaque hauteur.
            int motif = Math.abs(seed) % 12;
            int n = quality == 0 ? 7 : 12;
            for (int i = 0; i < n; i++) {
                float py = rng.range(-0.48f, 0.48f);
                float halfW = eggHalfWidth(py) * 0.82f;
                float px = rng.range(-halfW, halfW);
                float s = rng.range(0.035f, 0.085f);
                float[] mc = alpha(mix(acc, seco, rng.f() * 0.45f), 0.88f);
                switch (motif) {
                    case 0: ellipse(px, py, s, s * 0.78f, mc, PART_EGG); break;
                    case 1: ribbon(new float[][]{{-eggHalfWidth(py) * 0.92f, py},
                            {0f, py + 0.07f}, {eggHalfWidth(py) * 0.92f, py}},
                            0.028f, 0.028f, mc, PART_EGG); i += 2; break;
                    case 2: ellipse(px, py, s * 1.25f, s * 0.62f, mc, PART_EGG); break;
                    case 3: spike(px, py - s, px + s * 0.35f, py + s * 2.0f,
                            s * 0.62f, mc, PART_EGG); break;
                    case 4: ribbon(new float[][]{{px - s * 1.6f, py}, {px - s * 0.5f, py + s},
                            {px + s * 0.5f, py - s}, {px + s * 1.6f, py}},
                            0.020f, 0.020f, mc, PART_EGG); break;
                    case 5: ellipse(px, py, s * 1.55f, s * 0.55f, rng.range(-0.8f, 0.8f),
                            mc, mc, PART_EGG); break;
                    case 6: star(px, py, s * 1.15f, mc, PART_EGG); break;
                    case 7: diamond(px, py, s * 0.72f, s * 1.35f, mc, PART_EGG); break;
                    case 8: ring(px, py, s * 1.25f, s * 1.25f, 0.014f, mc, PART_EGG, rng.f()); break;
                    case 9: ellipse(px, py, s, s, mc, PART_EGG);
                            ellipse(px + s * 0.45f, py + s * 0.25f, s * 0.82f, s * 0.82f,
                                    alpha(prim, 0.9f), PART_EGG); break;
                    case 10: diamond(px, py, s, s, mc, PART_EGG);
                             diamond(px, py, s * 0.45f, s * 0.45f, alpha(belly, 0.9f), PART_EGG);
                             break;
                    default: star(px, py, s, alpha(mix(acc, col(1f, 0.85f, 0.35f, 1f), i / (float) n), 0.9f),
                            PART_EGG); break;
                }
            }
            // Reflet + base ombrée + nid triangulé.
            ellipse(-0.17f, 0.30f, 0.13f, 0.22f, -0.35f,
                    col(1f, 1f, 1f, 0.42f), col(1f, 1f, 1f, 0.03f), PART_EGG);
            ellipse(0f, -0.50f, 0.38f, 0.16f, 0f,
                    alpha(seco, 0.28f), alpha(seco, 0.05f), PART_EGG);
            for (int i = 0; i < 9; i++) {
                float x = -0.52f + i * 0.13f;
                ribbon(new float[][]{{x, -0.68f}, {x + 0.16f, -0.60f}, {x + 0.30f, -0.68f}},
                        0.026f, 0.020f, mix(col(0.42f, 0.28f, 0.14f, 1f),
                                col(0.66f, 0.47f, 0.24f, 1f), i / 9f), PART_EGG);
            }
            if (hatch > 0.02f) {
                float w = 0.008f + hatch * 0.020f;
                float[][] crack = {{-0.38f, 0.20f}, {-0.19f, 0.08f}, {-0.02f, 0.25f},
                        {0.17f, 0.10f}, {0.36f, 0.23f}};
                ribbon(crack, w * 2.2f, w * 2.2f, alpha(acc, hatch * 0.55f), PART_EGG);
                ribbon(crack, w, w, col(1f, 0.97f, 0.85f, 0.4f + hatch * 0.6f), PART_EGG);
                particles(0f, 0.25f, 0.72f, 8, col(1f, 0.92f, 0.65f, 1f));
            }
            if (silhouette) {
                // Silhouette d'œuf : coquille sombre par-dessus, motifs masqués.
                polygon(0f, -0.02f, shell, col(0.05f, 0.06f, 0.15f, 1f),
                        col(0.04f, 0.05f, 0.12f, 1f), PART_EGG);
            }
        }

        private float eggHalfWidth(float y) {
            float t = Math.max(-1f, Math.min(1f, (y + 0.02f) / 0.62f));
            float w = 0.46f * (float) Math.sqrt(Math.max(0f, 1f - t * t));
            if (y > 0) w *= 1f - y * 0.34f;
            return Math.max(0.03f, w);
        }

        void auraOnly() {
            ring(0f, 0f, 0.68f, 0.68f, 0.020f, alpha(acc, 0.75f), PART_PARTICLE, rng.f());
            ring(0f, 0f, 0.86f, 0.86f, 0.012f,
                    alpha(mix(acc, col(1f, 0.88f, 0.45f, 1f), shiny ? 0.7f : 0.25f), 0.6f),
                    PART_PARTICLE, rng.f());
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                spike((float) Math.cos(a) * 0.42f, (float) Math.sin(a) * 0.42f,
                        (float) Math.cos(a) * 0.78f, (float) Math.sin(a) * 0.78f,
                        0.030f, alpha(prim, 0.42f), PART_PARTICLE);
            }
            particles(0f, 0f, 0.92f, quality == 0 ? 6 : 14, acc);
        }

        void portal() {
            for (int arm = 0; arm < 3; arm++) {
                float[][] pts = new float[18][2];
                for (int i = 0; i < 18; i++) {
                    float t = i / 17f;
                    double a = arm * Math.PI * 2 / 3 + t * Math.PI * 2.6;
                    float r = 0.10f + t * 0.62f;
                    pts[i] = new float[]{(float) Math.cos(a) * r, (float) Math.sin(a) * r};
                }
                ribbon(pts, 0.055f, 0.018f,
                        alpha(mix(seco, acc, arm / 3f), 0.72f), PART_PARTICLE);
            }
            ring(0f, 0f, 0.78f, 0.78f, 0.026f, alpha(acc, 0.9f), PART_PARTICLE, rng.f());
            ring(0f, 0f, 0.92f, 0.92f, 0.014f,
                    alpha(mix(acc, col(1f, 0.88f, 0.45f, 1f), 0.45f), 0.7f),
                    PART_PARTICLE, rng.f());
            ellipse(0f, 0f, 0.16f, 0.16f, col(1f, 1f, 1f, 0.85f),
                    col(1f, 1f, 1f, 0.05f), PART_PARTICLE);
            particles(0f, 0f, 0.95f, quality == 0 ? 8 : 16, acc);
        }
    }
}
