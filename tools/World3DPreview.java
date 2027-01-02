import com.leafvibe.leaf1game2d.World3DGeometry;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Aperçu géométrie Leaf of Legend 17.0 (rendu téléphone : Filament PBR) : rastérise hors ligne la VRAIE géométrie
 * World3DGeometry (terrain, bâtiments par palier, pets volumiques).
 */
public final class World3DPreview {
    private static double[] project(float x, float y, float z, int w, int h) {
        double yaw = 0.65, pitch = 0.66, dist = 64;
        double eyeX = Math.sin(yaw) * Math.cos(pitch) * dist;
        double eyeY = 2 + Math.sin(pitch) * dist;
        double eyeZ = Math.cos(yaw) * Math.cos(pitch) * dist;
        double[] fwd = norm(-eyeX, 1.2 - eyeY, -eyeZ);
        double[] right = norm(-fwd[2], 0, fwd[0]);
        double[] up = cross(right, fwd);
        double dx = x - eyeX, dy = y - eyeY, dz = z - eyeZ;
        double cx = dx * right[0] + dy * right[1] + dz * right[2];
        double cy = dx * up[0] + dy * up[1] + dz * up[2];
        double cz = dx * fwd[0] + dy * fwd[1] + dz * fwd[2];
        if (cz < 0.5) return null;
        double f = h * 0.88;
        return new double[]{w / 2.0 + cx / cz * f, h / 2.0 - cy / cz * f, cz};
    }
    private static double[] norm(double x, double y, double z) {
        double l = Math.sqrt(x*x+y*y+z*z); return new double[]{x/l,y/l,z/l};
    }
    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]};
    }

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "LeafOfLegend-3d-apercu.png";
        int W = 1600, H = 900;
        List<World3DGeometry.Entity> entities = new ArrayList<>();
        int[] levels = {1, 3, 6, 10, 15};
        String[] names = {"Bois Niv.1", "Pierre Niv.3", "Marbre Niv.6", "Cristal Niv.10", "Légende Niv.15"};
        for (int i = 0; i < 5; i++)
            entities.add(new World3DGeometry.Entity(100 + i, "building", "hotel_ville",
                    names[i], -20 + i * 10, -10, levels[i], i * 2, 0));
        entities.add(new World3DGeometry.Entity(200, "tower", "tower_0", "Tour feu", -14, 2, 10, 0, 0));
        entities.add(new World3DGeometry.Entity(201, "tower", "tower_4", "Tour foudre", 15, 1, 6, 4, 0));
        entities.add(new World3DGeometry.Entity(202, "habitat", "habitat_2", "Abri nature", -7, 9, 6, 2, 0));
        entities.add(new World3DGeometry.Entity(203, "habitat", "habitat_1", "Abri eau", 8, 10, 3, 1, 0));
        entities.add(new World3DGeometry.Entity(204, "decor", "fontaine", "Fontaine", 0, 4, 1, 1, 0));
        entities.add(new World3DGeometry.Entity(205, "decor", "portail_decor", "Portail", 20, 10, 1, 4, 0));
        List<World3DGeometry.Pet> pets = new ArrayList<>();
        int[] plans17 = {1, 2, 4, 0, 11, 3, 7, 14, 8, 5}; // wyverne, crocs, carapacéon...
        for (int i = 0; i < 10; i++) {
            World3DGeometry.Pet pet = new World3DGeometry.Pet(1000 + i * 137, i % 10,
                    4, plans17[i], -16 + i * 3.6f, 13 - (i % 3) * 2.5f);
            pet.shiny = i == 4; pet.bubble = false; pet.variant = i % 5; pet.bubbleSize = 0f;
            pets.add(pet);
        }
        for (int i = 0; i < 6; i++)
            entities.add(new World3DGeometry.Entity(300 + i, "pet16", "pet",
                    "Pet", -15 + i * 6, 17, 5, i % 10, plans17[i]));
        for (int i = 0; i < 10; i++) {
            double a = 2.35 + i * 0.30;
            entities.add(new World3DGeometry.Entity(96000 + i, "building",
                    "village_maison", "Village", (float) Math.cos(a) * 44f,
                    (float) Math.sin(a) * 40f, 2 + i % 4, (i + 2) % 10, i % 4));
        }
        float[] mesh = World3DGeometry.buildScene(entities, pets, 0, 14, 6, 10, 103, 2, 2, 0, 6, 6);
        System.out.println("triangles=" + World3DGeometry.triangleCount(mesh)
                + " finite=" + World3DGeometry.finite(mesh));
        if (!World3DGeometry.finite(mesh)) throw new IllegalStateException("mesh non fini");

        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (int y = 0; y < H; y++) {
            float t = y / (float) H;
            g.setColor(new Color((int)(90+40*t), (int)(170-30*t), (int)(235-70*t)));
            g.fillRect(0, y, W, 1);
        }
        int tris = World3DGeometry.triangleCount(mesh);
        Integer[] order = new Integer[tris];
        double[] depth = new double[tris];
        for (int t = 0; t < tris; t++) {
            order[t] = t;
            double d = 0;
            for (int v = 0; v < 3; v++) {
                int o = (t * 3 + v) * World3DGeometry.STRIDE;
                double[] pr = project(mesh[o], mesh[o+1], mesh[o+2], W, H);
                d += pr == null ? 999 : pr[2];
            }
            depth[t] = d / 3;
        }
        Arrays.sort(order, (a, b) -> Double.compare(depth[b], depth[a]));
        for (int t : order) {
            int[] xs = new int[3], ys = new int[3];
            float r = 0, gg = 0, b = 0, a = 0, nx = 0, ny = 0, nz = 0;
            boolean ok = true;
            for (int v = 0; v < 3; v++) {
                int o = (t * 3 + v) * World3DGeometry.STRIDE;
                double[] pr = project(mesh[o], mesh[o+1], mesh[o+2], W, H);
                if (pr == null) { ok = false; break; }
                xs[v] = (int) Math.round(pr[0]); ys[v] = (int) Math.round(pr[1]);
                nx += mesh[o+3]; ny += mesh[o+4]; nz += mesh[o+5];
                r += mesh[o+6]; gg += mesh[o+7]; b += mesh[o+8]; a += mesh[o+9];
            }
            if (!ok) continue;
            double nl = Math.sqrt(nx*nx+ny*ny+nz*nz) + 1e-9;
            double shade = 0.52 + Math.max(0, (-0.45*nx + 0.85*ny + 0.35*nz) / nl) * 0.72;
            g.setColor(new Color(
                    clamp((float)(r/3*shade)), clamp((float)(gg/3*shade)),
                    clamp((float)(b/3*shade)), clamp(a/3)));
            g.fillPolygon(xs, ys, 3);
        }
        g.setColor(new Color(10, 36, 26, 215));
        g.fillRoundRect(24, 20, 1050, 92, 18, 18);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 34));
        g.drawString("Leaf of Legend 17.0 — Filament PBR sans Godot", 44, 62);
        g.setFont(new Font("SansSerif", Font.PLAIN, 20));
        g.setColor(new Color(255, 229, 138));
        g.drawString("Wyvernes • quadrupèdes à crocs • carapacéons • soleil/ombres • repli OpenGL", 44, 92);
        g.setFont(new Font("SansSerif", Font.BOLD, 19));
        for (int i = 0; i < 5; i++) {
            double[] pr = project(-20 + i * 10, 8.5f, -10, W, H);
            if (pr == null) continue;
            String label = names[i];
            int tw = g.getFontMetrics().stringWidth(label);
            g.setColor(new Color(10, 36, 26, 200));
            g.fillRoundRect((int)pr[0]-tw/2-8, (int)pr[1]-24, tw+16, 30, 10, 10);
            g.setColor(Color.WHITE);
            g.drawString(label, (int)pr[0]-tw/2, (int)pr[1]-3);
        }
        String[] nav = {"Menu", "Royaume", "Œufs (Index)", "Combat"};
        for (int i = 0; i < 4; i++) {
            int bx = 24 + i * ((W - 48) / 4), bw = (W - 48) / 4 - 12;
            g.setColor(new Color(27, 77, 62, 235));
            g.fillRoundRect(bx, H - 84, bw, 60, 16, 16);
            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.BOLD, 28));
            int tw = g.getFontMetrics().stringWidth(nav[i]);
            g.drawString(nav[i], bx + (bw - tw) / 2, H - 44);
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("written " + out);
    }
    private static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }
}
