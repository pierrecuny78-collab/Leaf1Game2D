import com.leafvibe.leaf1game2d.Models47;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Aperçus logiciels des modèles 47.0.0 : projection isométrique,
 * tri par profondeur (painter), éclairage de face léger, contours.
 * Écrit les PNG dans ~/workspace/leaf-of-legend-47/previews/.
 * Compiler : javac -encoding UTF-8 -d /tmp/m47 \
 *   app/src/main/java/com/leafvibe/leaf1game2d/Models47.java tools/render_models47.java
 * Lancer   : java -Djava.awt.headless=true -cp /tmp/m47 render_models47
 */
public class render_models47 {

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
        File dir = new File(home, "workspace/leaf-of-legend-47/previews");
        float[] grassA = {0.45f, 0.86f, 0.42f}, grassB = {0.38f, 0.80f, 0.38f};

        // 1) Ferme + 10 habitats + 4 tours
        {
            Scene sc = new Scene();
            String[] items = {"ferme", "habitat_0", "habitat_1", "habitat_2", "habitat_3",
                              "habitat_4", "habitat_5", "habitat_6", "habitat_7", "habitat_8",
                              "habitat_9", "tower_0", "tower_2", "tower_5", "tower_9"};
            String[] names = {"FERME (prête)", "habitat feu", "habitat eau", "habitat nature",
                              "habitat terre", "habitat foudre", "habitat glace",
                              "habitat lumière", "habitat ombre", "habitat métal",
                              "habitat esprit", "tour feu", "tour nature", "tour glace",
                              "tour esprit"};
            for (int i = 0; i < items.length; i++) {
                int col = i % 5, row = i / 5;
                float cx = (col - 2) * 10.5f, cz = (row - 1) * 10.5f;
                sc.add(groundTile(cx, cz, 5.0f, (col + row) % 2 == 0 ? grassA : grassB));
                sc.add(Models47.building(items[i], "building", 2, 12, cx, 0, cz, 0.35f, 1f, 2, true, 1f));
                sc.add(Models47.buildingAnimated(items[i], "building", 2, 12, cx, 0, cz, 0.35f, 1f, 2, 0.9f));
                sc.label(names[i], cx + 2.7f, cz + 2.7f);
            }
            render(sc, 1750, 1250, new File(dir, "ferme-habitats-tours.png"),
                   "Leaf of Legend 47 — ferme, habitats élémentaires, tours", false);
        }

        // 2) Grille des 38 bâtiments
        {
            Scene sc = new Scene();
            String[] ids = Models47.buildingIds47();
            for (int i = 0; i < ids.length; i++) {
                int col = i % 7, row = i / 7;
                float cx = (col - 3) * 9.6f, cz = (row - 2.5f) * 9.6f;
                sc.add(groundTile(cx, cz, 4.55f, (col + row) % 2 == 0 ? grassA : grassB));
                float hp = (i % 11 == 5) ? 0.45f : 1f; // quelques dégâts visibles
                sc.add(Models47.building(ids[i], "building", 2, 12, cx, 0, cz, 0.35f, 1f, 1,
                                         i % 9 == 4, hp));
                sc.label(ids[i], cx + 1.7f, cz + 1.7f);
            }
            render(sc, 1850, 1550, new File(dir, "grille-38-batiments.png"),
                   "Leaf of Legend 47 — les 38 bâtiments (niveau 12, q1)", false);
        }

        // 3) Pets : 16 plans + stades + shiny + vol
        {
            Scene sc = new Scene();
            String[] names = {"quadrupède", "serpent", "oiseau", "crabe", "renard", "dragon",
                              "lanterne", "tortue", "félin", "loup", "poisson volant", "golem",
                              "papillon", "cheval", "grenouille", "hibou"};
            for (int i = 0; i < 25; i++) {
                int col = i % 5, row = i / 5;
                float cx = (col - 2) * 5.9f, cz = (row - 2) * 5.9f;
                sc.add(groundTile(cx, cz, 2.65f, (col + row) % 2 == 0 ? grassA : grassB));
                if (i < 16) {
                    sc.add(Models47.pet(i, i % 10, 5, 1234 + i, false, cx, 0, cz, 0.5f, 1.38f,
                                        1.1f, false, 2));
                    sc.label(names[i], cx + 1.05f, cz + 1.05f);
                } else if (i < 20) {
                    int stage = new int[]{0, 3, 6, 9}[i - 16];
                    sc.add(Models47.pet(5, 0, stage, 42, false, cx, 0, cz, 0.5f,
                                        0.72f + stage * 0.11f, 1.1f, stage >= 6, 2));
                    sc.label("dragon stade " + stage, cx + 1.05f, cz + 1.05f);
                } else if (i == 20) {
                    sc.add(Models47.pet(4, 7, 7, 99, true, cx, 0, cz, 0.5f, 1.38f, 1.1f, false, 2));
                    sc.label("renard SHINY", cx + 1.05f, cz + 1.05f);
                } else if (i == 21) {
                    sc.add(Models47.pet(2, 1, 6, 7, false, cx, 0, cz, 0.5f, 1.38f, 2.2f, true, 2));
                    sc.label("oiseau en vol", cx + 1.05f, cz + 1.05f);
                } else if (i == 22) {
                    sc.add(Models47.pet(12, 9, 8, 7, false, cx, 0, cz, 0.5f, 1.38f, 2.2f, true, 2));
                    sc.label("papillon stade 8", cx + 1.05f, cz + 1.05f);
                } else if (i == 23) {
                    sc.add(Models47.pet(11, 3, 9, 7, false, cx, 0, cz, 0.5f, 1.38f, 1.1f, false, 2));
                    sc.label("golem stade 9", cx + 1.05f, cz + 1.05f);
                } else {
                    sc.add(Models47.pet(14, 2, 4, 7, false, cx, 0, cz, 0.5f, 1.38f, 1.1f, false, 2));
                    sc.label("grenouille nature", cx + 1.05f, cz + 1.05f);
                }
            }
            render(sc, 1650, 1450, new File(dir, "pets-plans-stades.png"),
                   "Leaf of Legend 47 — pets : 16 plans, stades, shiny, vol", false);
        }

        // 4) Royaume composé
        {
            Scene sc = new Scene();
            // sol herbe en damier + chemins
            Models47.B gnd = new Models47.B();
            for (int gx = -3; gx < 3; gx++)
                for (int gz = -3; gz < 3; gz++) {
                    float[] c = (gx + gz) % 2 == 0 ? grassA : grassB;
                    float x0 = gx * 6f, z0 = gz * 6f;
                    gnd.quad(new float[]{x0, 0, z0 + 6}, new float[]{x0 + 6, 0, z0 + 6},
                             new float[]{x0 + 6, 0, z0}, new float[]{x0, 0, z0}, c, 0);
                }
            float[] path = {0.93f, 0.82f, 0.62f};
            gnd.quad(new float[]{-1.1f, 0.02f, 18}, new float[]{1.1f, 0.02f, 18},
                     new float[]{1.1f, 0.02f, -18}, new float[]{-1.1f, 0.02f, -18}, path, 0);
            gnd.quad(new float[]{-18, 0.02f, 1.1f}, new float[]{18, 0.02f, 1.1f},
                     new float[]{18, 0.02f, -1.1f}, new float[]{-18, 0.02f, -1.1f}, path, 0);
            sc.add(gnd.build());
            // bâtiments
            Object[][] builds = {
                {"hotel_ville", -8.5f, -8.5f, 0.3f, 18, false},
                {"ferme", 8.0f, -8.0f, -0.25f, 12, true},
                {"habitat_1", -9.0f, 3.5f, 0.5f, 12, false},
                {"tower_0", 9.5f, 4.0f, 0.2f, 15, false},
                {"boutique", -4.5f, 10.5f, 0.15f, 8, true},
                {"portail", 5.5f, 11.0f, -0.2f, 10, false},
                {"murs", 0f, -14.5f, 0f, 10, false},
            };
            for (Object[] b : builds) {
                String id = (String) b[0];
                float bx = (Float) b[1], bz = (Float) b[2], rot = (Float) b[3];
                int lvl = (Integer) b[4]; boolean ready = (Boolean) b[5];
                sc.add(Models47.building(id, "building", 1, lvl, bx, 0, bz, rot, 1.15f, 2, ready, 1f));
                sc.add(Models47.buildingAnimated(id, "building", 1, lvl, bx, 0, bz, rot, 1.15f, 2, 1.3f));
            }
            // décor
            sc.add(Models47.decor("arbre", 2, -14f, 0, -2f, 0.4f, 1.2f, 2));
            sc.add(Models47.decor("arbre", 2, 14f, 0, -12f, 1.2f, 1.35f, 2));
            sc.add(Models47.decor("sapin", 2, -14.5f, 0, 10f, 0f, 1.1f, 2));
            sc.add(Models47.decor("fontaine", 1, 0f, 0, 0f, 0f, 1.25f, 2));
            sc.add(Models47.decor("lampadaire", 6, 2.2f, 0, 5.5f, 0f, 1f, 2));
            sc.add(Models47.decor("lampadaire", 6, -2.2f, 0, -5.5f, 0f, 1f, 2));
            sc.add(Models47.decor("fleur", 9, 3.4f, 0, -3.2f, 0f, 1.2f, 2));
            sc.add(Models47.decor("champignon", 7, -4.2f, 0, -3.6f, 0f, 1.1f, 2));
            sc.add(Models47.decor("panneau", 2, 1.9f, 0, 8.6f, 0.5f, 1f, 2));
            sc.add(Models47.rubble(13.5f, 0, 11.5f, 1.5f, 2));
            // pets qui vivent dans le royaume
            sc.add(Models47.pet(5, 0, 7, 42, false, 3.2f, 0, 3.4f, 0.7f, 1.25f, 1.4f, false, 2));
            sc.add(Models47.pet(4, 2, 5, 7, false, -3.4f, 0, 6.8f, -0.6f, 1.05f, 2.4f, false, 2));
            sc.add(Models47.pet(14, 1, 4, 7, false, -6.2f, 0, 6.2f, 0.9f, 1.0f, 1.1f, false, 2));
            sc.add(Models47.pet(2, 4, 6, 7, false, 6.5f, 0, -3.0f, -0.8f, 1.05f, 2.8f, true, 2));
            sc.add(Models47.pet(0, 6, 3, 7, true, -6.8f, 0, -4.2f, 0.4f, 0.95f, 0.8f, false, 2));
            sc.add(Models47.pet(12, 9, 5, 7, false, 4.6f, 0, 8.2f, 0.2f, 1.0f, 3.1f, true, 2));
            render(sc, 1800, 1350, new File(dir, "royaume-compose.png"),
                   "Leaf of Legend 47 — royaume composé (aperçu logiciel)", true);
        }
        System.out.println("OK");
    }
}
