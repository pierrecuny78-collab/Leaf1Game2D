import com.leafvibe.leaf1game2d.CreatureMesh;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Aperçu comparatif LeafDragons 11.0 : rend le vrai maillage triangulé
 * (CreatureMesh) en PNG hors ligne — 16 plans, 5 stades, variété
 * accessoires/mutations/matériaux, œufs, shiny/géant/silhouette.
 * Lancer : javac -encoding UTF-8 -d /tmp/mesh \
 *   app/src/main/java/com/leafvibe/leaf1game2d/CreatureMesh.java \
 *   tools/CreaturePreview.java && \
 *   java -Djava.awt.headless=true -cp /tmp/mesh CreaturePreview sortie.png
 */
public final class CreaturePreview {
    private static void drawMesh(Graphics2D g, float[] m, double cx, double cy, double scale) {
        for (int t = 0; t + CreatureMesh.STRIDE * 3 <= m.length; t += CreatureMesh.STRIDE * 3) {
            int[] xs = new int[3], ys = new int[3];
            float r = 0, gg = 0, b = 0, a = 0;
            for (int v = 0; v < 3; v++) {
                int o = t + v * CreatureMesh.STRIDE;
                xs[v] = (int) Math.round(cx + m[o] * scale);
                ys[v] = (int) Math.round(cy - m[o + 1] * scale);
                r += m[o + 2]; gg += m[o + 3]; b += m[o + 4]; a += m[o + 5];
            }
            g.setColor(new Color(
                    Math.max(0f, Math.min(1f, r / 3f)),
                    Math.max(0f, Math.min(1f, gg / 3f)),
                    Math.max(0f, Math.min(1f, b / 3f)),
                    Math.max(0f, Math.min(1f, a / 3f))));
            g.fillPolygon(xs, ys, 3);
        }
    }

    private static void cell(Graphics2D g, int x, int y, int w, int h, String label,
                             int kind, int seed, int element, int rarity, int plan,
                             int stage, boolean shiny, boolean giant, boolean silhouette) {
        g.setColor(new Color(23, 63, 44));
        g.fillRoundRect(x, y, w, h, 18, 18);
        g.setColor(new Color(255, 213, 79));
        g.drawRoundRect(x, y, w, h, 18, 18);
        float[] m = CreatureMesh.build(kind, seed, element, rarity, plan, stage,
                shiny, giant, silhouette, 2, kind == 1 ? 0.55f : -1);
        drawMesh(g, m, x + w / 2.0, y + h / 2.0 - 8, Math.min(w, h) * 0.42);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 15));
        int tw = g.getFontMetrics().stringWidth(label);
        g.drawString(label, x + (w - tw) / 2, y + h - 10);
    }

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "LeafDragons-creatures-apercu.png";
        int W = 1600, H = 900;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(11, 61, 92));
        g.fillRect(0, 0, W, H);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 34));
        g.drawString("LeafDragons 11.0 — variété des pets (maillage réel, aucun carré)", 36, 48);
        g.setFont(new Font("SansSerif", Font.PLAIN, 19));
        g.setColor(new Color(255, 229, 138));
        g.drawString("16 plans • bébés → transcendants • accessoires / mutations / matériaux par graine • 2 000 signatures distinctes", 36, 78);

        String[] plans = {"Dragon", "Pégase", "Licorne", "Crabe", "Scorpion", "Serpent",
                "Tortue", "Phénix", "Insecte", "Kraken", "Golem", "Griffon",
                "Hippocampe", "Araignée", "Wyverne", "Renard esprit"};
        int cw = 186, ch = 172, gap = 10, x0 = 36, y0 = 96;
        for (int plan = 0; plan < 16; plan++) {
            int x = x0 + (plan % 8) * (cw + gap);
            int y = y0 + (plan / 8) * (ch + gap);
            cell(g, x, y, cw, ch, plans[plan], 0, 1000 + plan * 137, plan % 10,
                    plan % 6, plan, 2 + plan % 3, plan % 5 == 0, false, false);
        }
        int y1 = y0 + 2 * (ch + gap) + 14;
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 22));
        g.drawString("Évolution : bébé → jeune → adulte → rare → transcendant", x0, y1);
        String[] stages = {"Bébé", "Jeune", "Adulte", "Rare", "Transcendant"};
        for (int stage = 0; stage < 5; stage++) {
            cell(g, x0 + stage * (cw + gap), y1 + 12, cw, ch, stages[stage],
                    0, 4242, 9, stage, 0, stage, stage == 4, stage == 4, false);
        }
        cell(g, x0 + 5 * (cw + gap), y1 + 12, cw, ch, "Œuf éclosion",
                1, 777, 0, 4, 0, 0, true, false, false);
        cell(g, x0 + 6 * (cw + gap), y1 + 12, cw, ch, "Shiny",
                0, 31337, 6, 5, 11, 3, true, false, false);
        cell(g, x0 + 7 * (cw + gap), y1 + 12, cw, ch, "Silhouette index",
                0, 999, 7, 3, 14, 2, false, false, true);
        int y2 = y1 + 12 + ch + 34;
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 22));
        g.drawString("Même plan, graines différentes : accessoires, mutations, matériaux, visages", x0, y2);
        for (int i = 0; i < 8; i++) {
            cell(g, x0 + i * (cw + gap), y2 + 12, cw, ch, "Graine " + (i + 1),
                    0, 500 + i * 911, i % 10, i % 6, i % 4, 1 + i % 4, i == 3, i == 6, false);
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("Aperçu écrit : " + out + " " + W + "x" + H);
    }
}
