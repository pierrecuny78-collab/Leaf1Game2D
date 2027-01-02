import com.leafvibe.leaf1game2d.World3DGeometry;

import java.util.ArrayList;
import java.util.List;

/** Tests géométrie 3D 14.0 : budgets perf, statique/dynamique, chunks,
 *  pets bulle, districts, paliers, collision. */
public final class World3DTest {
    private static void check(boolean ok, String name) {
        System.out.println((ok ? "OK  " : "FAIL ") + name);
        if (!ok) System.exit(1);
    }
    public static void main(String[] args) {
        check(World3DGeometry.tier(0) == 0 && World3DGeometry.tier(1) == 1
                && World3DGeometry.tier(3) == 2 && World3DGeometry.tier(6) == 3
                && World3DGeometry.tier(10) == 4 && World3DGeometry.tier(15) == 5,
                "paliers bâtiments 0..5");
        check(World3DGeometry.tierScale(15) > World3DGeometry.tierScale(1)
                && World3DGeometry.tierHeight(15) > World3DGeometry.tierHeight(1),
                "bâtiment plus grand et plus haut par palier");
        List<World3DGeometry.Entity> entities = new ArrayList<>();
        String[] crown = {"hotel_ville","murs","portes","tours_defense","caserne",
                "autel_heros","entrepot_or","entrepot_nourriture","laboratoire","musee"};
        for (int i = 0; i < crown.length; i++) {
            double a = i * Math.PI * 2 / crown.length + 0.31;
            entities.add(new World3DGeometry.Entity(90000 + i,
                    crown[i].contains("tours") ? "tower" : "building", crown[i], crown[i],
                    (float) Math.cos(a) * 21f, (float) Math.sin(a) * 18f, 6 + i, i % 10, i % 4));
        }
        entities.add(new World3DGeometry.Entity(3, "habitat", "habitat_1", "Habitat", -10, 5, 3, 1, 0));
        List<World3DGeometry.Pet> pets = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            World3DGeometry.Pet pet = new World3DGeometry.Pet(500 + i * 91, i % 10, i % 5, i, 0, 0);
            pet.bubble = true;
            pet.variant = i % 5;
            pet.shiny = i == 1;
            pet.bubbleSize = 0.6f + i * 0.18f;
            pets.add(pet);
        }
        for (int q = 0; q < 3; q++) {
            World3DGeometry.Mesh st = World3DGeometry.buildStatic(entities, 90000, 2, q, 1, 6, 6);
            World3DGeometry.Mesh dyn = World3DGeometry.buildDynamic(pets, 2, q);
            int total = st.triangles() + dyn.triangles();
            check(World3DGeometry.finite(st.data) && World3DGeometry.finite(dyn.data),
                    "meshes finis qualité " + q);
            check(total <= World3DGeometry.TRIANGLE_BUDGET[q],
                    "budget triangles qualité " + q + " = " + total
                            + " <= " + World3DGeometry.TRIANGLE_BUDGET[q]);
            check(st.ranges.length >= 16, "chunks cullables qualité " + q
                    + " ranges=" + (st.ranges.length / 4));
            int rangeVerts = 0;
            for (int i = 0; i + 3 < st.ranges.length; i += 4) rangeVerts += st.ranges[i + 1];
            check(rangeVerts == st.data.length / World3DGeometry.STRIDE,
                    "ranges couvrent tout le statique qualité " + q);
            boolean hasBubble = false, hasGlow = false, hasDepth = false;
            float minY = 1e9f, maxY = -1e9f;
            for (int i = 0; i < dyn.data.length; i += World3DGeometry.STRIDE)
                if (dyn.data[i + 10] > 7.5f) hasBubble = true;
            for (int i = 0; i < st.data.length; i += World3DGeometry.STRIDE) {
                minY = Math.min(minY, st.data[i + 1]); maxY = Math.max(maxY, st.data[i + 1]);
                if (Math.abs(st.data[i + 2]) > 26) hasDepth = true;
                if (st.data[i + 10] > 4.5f && st.data[i + 10] < 5.5f) hasGlow = true;
            }
            check(hasBubble, "bulle chewing-gum part=8 qualité " + q);
            check(hasDepth && maxY - minY > 8, "grand royaume profondeur/hauteur qualité " + q);
            check(hasGlow, "effets glow qualité " + q);
            float maxR = 0;
            for (int i = 0; i < dyn.data.length; i += World3DGeometry.STRIDE)
                maxR = Math.max(maxR, (float) Math.hypot(dyn.data[i], dyn.data[i + 2]));
            check(maxR < 16f, "dynamique local borné qualité " + q + " r=" + maxR);
        }
        int d0 = World3DGeometry.buildStatic(entities, -1, 2, 1, 0, 0).triangles();
        int d6 = World3DGeometry.buildStatic(entities, -1, 2, 1, 0, 6).triangles();
        check(d6 > d0 + 1000, "districts agrandissent le royaume " + d0 + " -> " + d6);
        World3DGeometry.Entity e0 = entities.get(0);
        float[] pushed = World3DGeometry.collide(e0.x, e0.z, entities);
        check(Math.hypot(pushed[0] - e0.x, pushed[1] - e0.z) > 0.5, "collision douce hors bâtiment");
        float[] free = World3DGeometry.collide(25, 25, entities);
        check(free[0] == 25 && free[1] == 25, "zone libre inchangée");
        check(World3DGeometry.terrainHeight(0, 0, 2) > World3DGeometry.terrainHeight(38, 0, 2),
                "terrain île en relief");
        // 14.0 : île agrandissable, anneaux visibles, budgets tenus au pire cas.
        check(World3DGeometry.islandRadius(6) > World3DGeometry.islandRadius(0) + 20,
                "rayon île anneau 6 >> anneau 0");
        int r0 = World3DGeometry.buildStatic(entities, -1, 2, 1, 0, 6, 0).triangles();
        int r6 = World3DGeometry.buildStatic(entities, -1, 2, 1, 0, 6, 6).triangles();
        check(r6 > r0 + 500, "anneaux agrandissent visiblement l'île " + r0 + " -> " + r6);
        float maxX = 0;
        World3DGeometry.Mesh big = World3DGeometry.buildStatic(entities, -1, 2, 1, 0, 6, 6);
        for (int i = 0; i < big.data.length; i += World3DGeometry.STRIDE)
            maxX = Math.max(maxX, Math.abs(big.data[i]));
        check(maxX > 55, "terrain anneau 6 dépasse 55 unités, maxX=" + maxX);
        float[] far = World3DGeometry.collide(58, 0, entities, 6);
        check(far[0] == 58, "déplacement autorisé dans le nouvel anneau");
        float[] clamped = World3DGeometry.collide(58, 0, entities, 0);
        check(clamped[0] == 36, "sans anneau, limite historique conservée");
        System.out.println("World3DTest OK");
    }
}
