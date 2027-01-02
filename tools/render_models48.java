import com.leafvibe.leaf1game2d.Models47;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Aperçus logiciels des pets 48.0.0 : projection isométrique,
 * rasterizer logiciel z-buffer (repris de render_models47.java).
 * Rendu logiciel hors-ligne, PAS une capture Samsung : les couleurs et
 * contours approchent le cel-shading du jeu sans le prouver sur téléphone.
 * Écrit les PNG dans ~/workspace/leaf-of-legend-48/previews/.
 * Compiler : javac -encoding UTF-8 -d /tmp/m48 \
 *   app/src/main/java/com/leafvibe/leaf1game2d/Models47.java tools/render_models48.java
 * Lancer   : java -Djava.awt.headless=true -cp /tmp/m48 render_models48
 */
public class render_models48 {

    static final class Tri { float[] m; int i; double depth; }

    static final class Label {
        final String text; final float x, z;
        Label(String t, float x, float z) { text = t; this.x = x; this.z = z; }
    }

    static final class Scene {
        final List<float[]> meshes = new ArrayList<>();
        final List<Label> labels = new ArrayList<>();
        void add(float[] m) { if (m.length > 0) meshes.add(m); }
        void label(String t, float x, float z) { labels.add(new Label(t, x, z)); }
    }

    // Projection iso : +x vers bas-droite, +z (avant) vers bas-gauche, +y haut.
    static double[] proj(float x, float y, float z) {
        double sx = (x - z) * 0.866;
        double sy = (x + z) * 0.5 - y;
        return new double[]{sx, sy, x + z};
    }

    static void render(Scene sc, int w, int h, File out, String title,
                       boolean kingdom) throws Exception {
        // bornes projetées
        double minX = 1e9, maxX = -1e9, minY = 1e9, maxY = -1e9;
        for (float[] m : sc.meshes)
            for (int i = 0; i < m.length; i += 11) {
                double[] p = proj(m[i], m[i + 1], m[i + 2]);
                minX = Math.min(minX, p[0]); maxX = Math.max(maxX, p[0]);
                minY = Math.min(minY, p[1]); maxY = Math.max(maxY, p[1]);
            }
        double margin = 46, topPad = 64, botPad = 70;
        double scale = Math.min((w - 2 * margin) / (maxX - minX),
                                (h - topPad - botPad) / (maxY - minY));
        double ox = margin + (w - 2 * margin - (maxX - minX) * scale) / 2 - minX * scale;
        double oy = topPad + (h - topPad - botPad - (maxY - minY) * scale) / 2 - minY * scale;

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // ciel
        GradientPaint sky = new GradientPaint(0, 0, new Color(0x8ED8FF),
                                              0, h, new Color(0xE8FBFF));
        g.setPaint(sky); g.fillRect(0, 0, w, h);
        if (kingdom) { // collines + nuages de fond
            g.setColor(new Color(0x9FE08A));
            g.fillOval(-200, h / 3, 900, 420);
            g.setColor(new Color(0x7ED47A));
            g.fillOval(w - 650, h / 3 - 40, 950, 460);
            g.setColor(new Color(255, 255, 255, 220));
            for (int[] cl : new int[][]{{180, 90}, {620, 60}, {1150, 110}, {1450, 70}}) {
                g.fillOval(cl[0], cl[1], 190, 56);
                g.fillOval(cl[0] + 45, cl[1] - 26, 120, 56);
            }
        } else { // sol herbe bas de page
            g.setColor(new Color(0xB9ED9E));
            g.fillRect(0, h - 90, w, 90);
        }
        g.setColor(new Color(0x2B1B4A));
        g.setFont(new Font("SansSerif", Font.BOLD, 34));
        g.drawString(title, 36, 48);

        // Rasterizer logiciel avec z-buffer par pixel (painter insuffisant
        // pour les grandes tuiles de sol). Passe opaque puis transparente.
        List<Tri> tris = new ArrayList<>();
        for (float[] m : sc.meshes)
            for (int i = 0; i < m.length; i += 33) {
                Tri t = new Tri(); t.m = m; t.i = i;
                t.depth = (m[i] + m[i + 2] + m[i + 11] + m[i + 13] + m[i + 22] + m[i + 24]) / 3.0;
                tris.add(t);
            }
        BufferedImage raster = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        double[] zbuf = new double[w * h];
        Arrays.fill(zbuf, -1e18);
        int[] px = new int[w * h];
        for (int pass = 0; pass < 2; pass++) {
            List<Tri> list = new ArrayList<>();
            for (Tri t : tris) {
                boolean opaque = t.m[t.i + 9] > 0.95f;
                if ((pass == 0) == opaque) list.add(t);
            }
            if (pass == 1) list.sort(Comparator.comparingDouble(t -> t.depth));
            for (Tri t : list) {
                float[] m = t.m; int i = t.i;
                double[] sx = new double[3], sy = new double[3], dep = new double[3];
                for (int v = 0; v < 3; v++) {
                    double[] p = proj(m[i + v * 11], m[i + v * 11 + 1], m[i + v * 11 + 2]);
                    sx[v] = ox + p[0] * scale; sy[v] = oy + p[1] * scale; dep[v] = p[2];
                }
                float ny = m[i + 4];
                float light = 0.94f + 0.10f * Math.max(0f, ny);
                int r = clamp255(m[i + 6] * light), gg = clamp255(m[i + 7] * light),
                    b = clamp255(m[i + 8] * light);
                float a = Math.max(0.05f, Math.min(1f, m[i + 9]));
                double area = (sx[1] - sx[0]) * (sy[2] - sy[0])
                            - (sx[2] - sx[0]) * (sy[1] - sy[0]);
                if (Math.abs(area) < 1e-9) continue;
                int x0 = Math.max(0, (int) Math.floor(Math.min(sx[0], Math.min(sx[1], sx[2]))));
                int x1 = Math.min(w - 1, (int) Math.ceil(Math.max(sx[0], Math.max(sx[1], sx[2]))));
                int y0 = Math.max(0, (int) Math.floor(Math.min(sy[0], Math.min(sy[1], sy[2]))));
                int y1 = Math.min(h - 1, (int) Math.ceil(Math.max(sy[0], Math.max(sy[1], sy[2]))));
                for (int yy = y0; yy <= y1; yy++) {
                    for (int xx = x0; xx <= x1; xx++) {
                        double w0 = ((sx[1] - xx) * (sy[2] - yy) - (sx[2] - xx) * (sy[1] - yy)) / area;
                        double w1 = ((sx[2] - xx) * (sy[0] - yy) - (sx[0] - xx) * (sy[2] - yy)) / area;
                        double w2 = 1 - w0 - w1;
                        if (w0 < -0.001 || w1 < -0.001 || w2 < -0.001) continue;
                        double d = w0 * dep[0] + w1 * dep[1] + w2 * dep[2];
                        int idx = yy * w + xx;
                        if (d <= zbuf[idx]) continue;
                        // contour : pixels proches d'une arête assombris
                        double edge = Math.min(w0, Math.min(w1, w2));
                        float shade = (pass == 0 && edge < 0.035) ? 0.82f : 1f;
                        int sr = (int) (r * shade), sg = (int) (gg * shade), sb = (int) (b * shade);
                        if (pass == 0) {
                            zbuf[idx] = d;
                            px[idx] = 0xFF000000 | (sr << 16) | (sg << 8) | sb;
                        } else {
                            int dst = px[idx];
                            if ((dst >>> 24) == 0) {
                                px[idx] = ((int) (a * 255) << 24) | (sr << 16) | (sg << 8) | sb;
                            } else {
                                int dr = (dst >> 16) & 255, dg = (dst >> 8) & 255, db = dst & 255;
                                int nr = (int) (sr * a + dr * (1 - a));
                                int ng = (int) (sg * a + dg * (1 - a));
                                int nb = (int) (sb * a + db * (1 - a));
                                px[idx] = 0xFF000000 | (nr << 16) | (ng << 8) | nb;
                            }
                        }
                    }
                }
            }
        }
        raster.setRGB(0, 0, w, h, px, 0, w);
        g.drawImage(raster, 0, 0, null);
        g.setComposite(AlphaComposite.SrcOver);
        g.setFont(new Font("SansSerif", Font.BOLD, 21));
        for (Label lb : sc.labels) {
            double[] p = proj(lb.x, 0, lb.z);
            int lx = (int) (ox + p[0] * scale), ly = (int) (oy + p[1] * scale) + 30;
            int tw = g.getFontMetrics().stringWidth(lb.text);
            g.setColor(new Color(255, 255, 255, 205));
            g.fillRoundRect(lx - tw / 2 - 8, ly - 21, tw + 16, 28, 12, 12);
            g.setColor(new Color(0x2B1B4A));
            g.drawString(lb.text, lx - tw / 2, ly);
        }
        g.dispose();
        out.getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
        System.out.println(out.getPath() + " (" + tris.size() + " tris)");
    }

    static int clamp255(float v) { return Math.max(0, Math.min(255, Math.round(v * 255))); }

    static float[] groundTile(float cx, float cz, float half, float[] col) {
        Models47.B b = new Models47.B();
        b.quad(new float[]{cx - half, 0, cz + half}, new float[]{cx + half, 0, cz + half},
               new float[]{cx + half, 0, cz - half}, new float[]{cx - half, 0, cz - half},
               col, 0);
        return b.build();
    }

    public static void main(String[] args) throws Exception {
        String home = System.getenv("HOME");
        if (home == null) home = System.getProperty("user.home");
        File dir = new File(home, "workspace/leaf-of-legend-48/previews");
        float[] grassA = {0.45f, 0.86f, 0.42f}, grassB = {0.38f, 0.80f, 0.38f};

        // 1) Les 16 plans, stade 5, qualité 2
        {
            Scene sc = new Scene();
            String[] names = {"quadrupède", "serpent", "oiseau", "crabe", "renard", "dragon",
                              "lanterne", "tortue", "félin", "loup", "poisson volant", "golem",
                              "papillon", "cheval", "grenouille", "hibou"};
            for (int i = 0; i < 16; i++) {
                int col = i % 4, row = i / 4;
                float cx = (col - 1.5f) * 6.2f, cz = (row - 1.5f) * 6.2f;
                sc.add(groundTile(cx, cz, 2.30f, (col + row) % 2 == 0 ? grassA : grassB));
                sc.add(Models47.pet(i, i % 10, 5, 1234 + i, false, cx, 0, cz, 0.5f, 1.80f,
                                    1.1f, false, 2));
                sc.label(names[i], cx + 1.15f, cz + 1.15f);
            }
            render(sc, 1650, 1450, new File(dir, "pets48-16-plans.png"),
                   "Leaf of Legend 48 — pets : 16 plans stade 5 (aperçu logiciel)", false);
        }

        // 2) Stades 0 / 3 / 6 / 9 de 4 plans (bébé -> gacha)
        {
            Scene sc = new Scene();
            int[] plans = {5, 4, 11, 13};
            String[] names = {"dragon", "renard", "golem", "cheval"};
            int[] stages = {0, 3, 6, 9};
            for (int r = 0; r < 4; r++) {
                for (int col = 0; col < 4; col++) {
                    float cx = (col - 1.5f) * 6.2f, cz = (r - 1.5f) * 6.2f;
                    sc.add(groundTile(cx, cz, 2.30f, (col + r) % 2 == 0 ? grassA : grassB));
                    int st = stages[col];
                    sc.add(Models47.pet(plans[r], plans[r] % 10, st, 42, st == 9,
                                        cx, 0, cz, 0.5f, 0.95f + st * 0.11f, 1.1f,
                                        st >= 6 && plans[r] == 5, 2));
                    sc.label(names[r] + " stade " + st, cx + 1.15f, cz + 1.15f);
                }
            }
            render(sc, 1650, 1450, new File(dir, "pets48-stades.png"),
                   "Leaf of Legend 48 — stades 0/3/6/9 (aperçu logiciel)", false);
        }

        // 3) Variantes seed, shiny, sommeil, joie, vol
        {
            Scene sc = new Scene();
            Object[][] cells = {
                // plan, élément, stade, seed, shiny, walkPhase, vol, étiquette
                {4, 7, 5, 1, false, 1.1f, false, "renard seed 1"},
                {4, 7, 5, 2, false, 1.1f, false, "renard seed 2"},
                {4, 7, 5, 3, false, 1.1f, false, "renard seed 3"},
                {4, 7, 5, 4, false, 1.1f, false, "renard seed 4"},
                {5, 0, 7, 42, true, 1.1f, false, "dragon SHINY"},
                {8, 9, 7, 99, true, 1.1f, false, "félin SHINY"},
                {5, 0, 5, 42, false, Models47.PET_WALK_SLEEP - 1.1f, false, "dragon SOMMEIL"},
                {4, 2, 5, 7, false, Models47.PET_WALK_JOY - 0.8f, false, "renard JOIE"},
                {2, 1, 6, 7, false, 2.2f, true, "oiseau en vol"},
                {12, 9, 8, 7, false, 2.2f, true, "papillon en vol"},
                {3, 8, 9, 7, false, 1.1f, false, "crabe métal stade 9"},
                {0, 6, 0, 7, false, 0.6f, false, "bébé quadrupède"},
            };
            for (int i = 0; i < cells.length; i++) {
                int col = i % 4, row = i / 4;
                float cx = (col - 1.5f) * 6.2f, cz = (row - 1f) * 6.2f;
                sc.add(groundTile(cx, cz, 2.30f, (col + row) % 2 == 0 ? grassA : grassB));
                Object[] c = cells[i];
                sc.add(Models47.pet((Integer) c[0], (Integer) c[1], (Integer) c[2],
                                    (Integer) c[3], (Boolean) c[4], cx, 0, cz, 0.5f, 1.80f,
                                    (Float) c[5], (Boolean) c[6], 2));
                sc.label((String) c[7], cx + 1.15f, cz + 1.15f);
            }
            render(sc, 1650, 1200, new File(dir, "pets48-variantes-humeurs.png"),
                   "Leaf of Legend 48 — variantes, shiny, sommeil, joie, vol (aperçu logiciel)",
                   false);
        }
        System.out.println("OK");
    }
}
