import com.leafvibe.leaf1game2d.CreatureMesh;

import java.util.HashSet;
import java.util.Set;

/**
 * Test géométrie LeafDragons 10.1 (hors ligne, Java pur).
 * Prouve : 2 000 graines distinctes, triangles non dégénérés, bornes
 * locales dans [-0,97 ; 0,97], 16 plans x 5 stades, œufs/aura/portail.
 * Lancer : javac -encoding UTF-8 -d /tmp/mesh app/.../CreatureMesh.java
 *          tools/CreatureMeshTest.java && java -cp /tmp/mesh CreatureMeshTest
 */
public final class CreatureMeshTest {
    private static void checkMesh(float[] m, String label) {
        if (m.length == 0 || m.length % (CreatureMesh.STRIDE * 3) != 0)
            throw new AssertionError(label + " : longueur invalide " + m.length);
        for (int v = 0; v < m.length; v += CreatureMesh.STRIDE) {
            if (Math.abs(m[v]) > 0.971f || Math.abs(m[v + 1]) > 0.971f)
                throw new AssertionError(label + " : sommet hors bornes "
                        + m[v] + "," + m[v + 1]);
            for (int c = 2; c <= 5; c++) {
                if (m[v + c] < -0.001f || m[v + c] > 1.001f)
                    throw new AssertionError(label + " : couleur hors [0,1]");
            }
        }
        for (int t = 0; t < m.length; t += CreatureMesh.STRIDE * 3) {
            double area = (m[t + 7] - m[t]) * (double) (m[t + 15] - m[t + 1])
                    - (m[t + 14] - m[t]) * (double) (m[t + 8] - m[t + 1]);
            if (Math.abs(area) < 1e-7)
                throw new AssertionError(label + " : triangle dégénéré");
        }
    }

    public static void main(String[] args) {
        Set<Long> signatures = new HashSet<>();
        int minTris = Integer.MAX_VALUE, maxTris = 0;
        for (int i = 0; i < 2000; i++) {
            float[] m = CreatureMesh.build(0, i + 1, i % 10, i % 7, i % 16, 2,
                    i % 17 == 0, false, false, 1, -1);
            checkMesh(m, "graine " + (i + 1));
            int tris = m.length / (CreatureMesh.STRIDE * 3);
            minTris = Math.min(minTris, tris);
            maxTris = Math.max(maxTris, tris);
            signatures.add(CreatureMesh.signature(m));
        }
        if (signatures.size() != 2000)
            throw new AssertionError("graines distinctes : " + signatures.size() + "/2000");
        System.out.println("2000 graines distinctes, triangles min=" + minTris
                + " max=" + maxTris + ", bornes OK, 0 dégénéré");

        for (int plan = 0; plan < 16; plan++) {
            float prevSize = -1;
            for (int stage = 0; stage < 5; stage++) {
                float[] m = CreatureMesh.build(0, 12345, plan % 10, 3, plan, stage,
                        false, false, false, 2, -1);
                checkMesh(m, "plan " + plan + " stade " + stage);
                float maxAbs = 0;
                for (int v = 0; v < m.length; v += CreatureMesh.STRIDE)
                    maxAbs = Math.max(maxAbs, Math.max(Math.abs(m[v]), Math.abs(m[v + 1])));
                if (stage == 4 && maxAbs <= prevSize)
                    throw new AssertionError("plan " + plan + " : stade 4 pas plus grand");
                if (stage == 0) prevSize = maxAbs;
            }
        }
        System.out.println("16 plans x 5 stades OK, croissance bébé -> transcendant");

        for (int kind = 1; kind <= 3; kind++) {
            for (int seed = 0; seed < 40; seed++) {
                float[] m = CreatureMesh.build(kind, seed * 131 + 7, seed % 10,
                        seed % 7, 0, 0, seed % 5 == 0, false, seed % 9 == 0, 2,
                        kind == 1 && seed % 3 == 0 ? 0.7f : -1);
                checkMesh(m, "kind " + kind + " graine " + seed);
            }
        }
        System.out.println("œufs/aura/portail OK (motifs, éclosion, silhouette)");
        System.out.println("CreatureMeshTest : TOUT PASSE");
    }
}
