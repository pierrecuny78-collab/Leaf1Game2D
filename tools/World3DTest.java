import com.leafvibe.leaf1game2d.World3DGeometry;

import java.util.ArrayList;
import java.util.List;

/** Tests géométrie 3D, paliers visuels, collision (12.0). */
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
        entities.add(new World3DGeometry.Entity(1, "building", "hotel_ville", "HDV", 0, 0, 15, 2, 0));
        entities.add(new World3DGeometry.Entity(2, "tower", "tower_0", "Tour", 10, 0, 6, 0, 0));
        entities.add(new World3DGeometry.Entity(3, "habitat", "habitat_1", "Habitat", -10, 5, 3, 1, 0));
        List<World3DGeometry.Pet> pets = new ArrayList<>();
        for (int i = 0; i < 16; i++)
            pets.add(new World3DGeometry.Pet(500 + i * 91, i % 10, i % 5, i, -15 + i * 2, 12));
        for (int q = 0; q < 3; q++) {
            float[] mesh = World3DGeometry.buildScene(entities, pets, 0, 16, 5, 10, 1, 2, q, q);
            check(World3DGeometry.finite(mesh), "mesh fini qualité " + q);
            check(World3DGeometry.triangleCount(mesh) > 3000,
                    "triangles qualité " + q + " = " + World3DGeometry.triangleCount(mesh));
            boolean hasDepth = false, hasGlow = false;
            float minY = 1e9f, maxY = -1e9f;
            for (int i = 0; i < mesh.length; i += World3DGeometry.STRIDE) {
                minY = Math.min(minY, mesh[i+1]); maxY = Math.max(maxY, mesh[i+1]);
                if (Math.abs(mesh[i+2]) > 20) hasDepth = true;
                if (mesh[i+10] > 4.5f && mesh[i+10] < 5.5f) hasGlow = true;
            }
            check(hasDepth && maxY - minY > 8, "vraie profondeur/hauteur qualité " + q);
            check(hasGlow, "effets glow qualité " + q);
        }
        float[] pushed = World3DGeometry.collide(0, 0, entities);
        check(Math.hypot(pushed[0], pushed[1]) > 2.5, "collision douce hors bâtiment");
        float[] free = World3DGeometry.collide(25, 25, entities);
        check(free[0] == 25 && free[1] == 25, "zone libre inchangée");
        check(World3DGeometry.terrainHeight(0, 0, 2) > World3DGeometry.terrainHeight(34, 0, 2),
                "terrain île en relief");
        System.out.println("World3DTest OK");
    }
}
