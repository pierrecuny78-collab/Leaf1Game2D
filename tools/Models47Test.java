import com.leafvibe.leaf1game2d.Models47;
import java.util.*;

/**
 * Tests hors-ligne des modèles procéduraux 47.0.0 (aucun Android).
 * Compiler : javac -encoding UTF-8 -d /tmp/m47 \
 *   app/src/main/java/com/leafvibe/leaf1game2d/Models47.java tools/Models47Test.java
 * Lancer   : java -cp /tmp/m47 Models47Test
 * Code de sortie != 0 si un assert échoue.
 */
public class Models47Test {
    static int failures = 0, checks = 0;

    static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) { failures++; System.out.println("FAIL: " + msg); }
    }

    static int tris(float[] m) { return m.length / 33; }

    static void checkMesh(float[] m, float y, String label, float maxH) {
        ok(m.length % 33 == 0, label + " stride multiple de 33: " + m.length);
        float minY = 1e9f, maxY = -1e9f;
        boolean finite = true;
        for (int i = 0; i < m.length; i += 11) {
            for (int k = 0; k < 11; k++) if (!Float.isFinite(m[i + k])) finite = false;
            minY = Math.min(minY, m[i + 1]);
            maxY = Math.max(maxY, m[i + 1]);
        }
        ok(finite, label + " sommets finis");
        ok(minY >= y - 0.001f, label + " rien sous le sol minY=" + minY + " y=" + y);
        ok(maxY - y <= maxH, label + " hauteur raisonnable maxY-y=" + (maxY - y));
        ok(maxY - y > 0.5f, label + " hauteur non nulle " + (maxY - y));
    }

    static long hashGeom(float[] m) {
        long h = 1469598103934665603L;
        for (float v : m) {
            h ^= Float.floatToIntBits(Math.round(v * 1000f) / 1000f);
            h *= 1099511628211L;
        }
        return h;
    }

    public static void main(String[] args) {
        String[] ids = Models47.buildingIds47();
        ok(ids.length == 38, "38 ids, obtenu " + ids.length);
        Set<String> uniq = new HashSet<>(Arrays.asList(ids));
        ok(uniq.size() == 38, "38 ids uniques");
        String[] expected = {"hotel_ville","murs","portes","tours_defense","caserne",
            "autel_heros","entrepot_or","entrepot_nourriture","laboratoire","musee",
            "habitat_leaf","portail_guilde","ferme","nurserie","temple","tour",
            "portail","boutique"};
        for (String e : expected) ok(uniq.contains(e), "id présent: " + e);
        for (int i = 0; i < 10; i++) {
            ok(uniq.contains("habitat_" + i), "habitat_" + i);
            ok(uniq.contains("tower_" + i), "tower_" + i);
        }
        int fam = Models47.buildingFamilyCount47();
        System.out.println("Familles distinctes (38 ids): " + fam);
        Set<String> fams = new TreeSet<>();
        for (String id : ids) fams.add(Models47.buildingFamily47(id));
        System.out.println("  " + fams);
        ok(fam == fams.size(), "familyCount cohérent");

        // Budgets + ancrage, chaque bâtiment q0/q1/q2, niveau 12 (palier 2), prêt
        int[] budget = {650, 1200, 2200};
        for (int q = 0; q < 3; q++) {
            int mn = Integer.MAX_VALUE, mx = 0; long sum = 0;
            String mxId = "";
            for (String id : ids) {
                float[] m = Models47.building(id, "building", 2, 12, 3f, 1.5f, -2f,
                                               0.7f, 1f, q, true, 1f);
                int t = tris(m);
                ok(t > 50, id + " q" + q + " triangles>50: " + t);
                ok(t < budget[q], id + " q" + q + " budget " + budget[q] + ": " + t);
                checkMesh(m, 1.5f, id + " q" + q, 12f);
                mn = Math.min(mn, t); sum += t;
                if (t > mx) { mx = t; mxId = id; }
            }
            System.out.printf("Bâtiments q%d: min=%d moy=%.0f max=%d (%s) budget<%d%n",
                              q, mn, sum / 38.0, mx, mxId, budget[q]);
        }

        // Niveaux extrêmes + dégâts + null + ids raid génériques : jamais d'exception
        for (String id : ids) {
            checkMesh(Models47.building(id, null, 0, 0, 0, 0, 0, 0, 1, 1, false, 1f),
                      0, id + " niveau0", 12f);
            checkMesh(Models47.building(id, null, 9, 99, 0, 0, 0, 0, 1, 1, false, 0.25f),
                      0, id + " niveau99 dégâts", 13f);
            checkMesh(Models47.building(id, null, -5, -10, 0, 0, 0, 0, 1, 0, false, 2f),
                      0, id + " clamp", 12f);
        }
        String[] generic = {null, "", "citadelle", "coffre", "mine", "autel", "portail_raid",
                            "forge", "grenier", "inconnu_xyz"};
        for (String g : generic) {
            float[] m = Models47.building(g, "building", 3, 5, 0, 0, 0, 0, 1, 1, false, 0.6f);
            ok(tris(m) > 50, "générique " + g + " triangles " + tris(m));
            checkMesh(m, 0, "générique " + g, 12f);
        }
        for (String k : new String[]{"habitat", "tower", "wall", "decor", null}) {
            float[] m = Models47.building("xyz", k, 1, 5, 0, 0, 0, 0, 1, 1, false, 1f);
            ok(tris(m) > 30, "kind " + k + " triangles " + tris(m));
        }

        // Les 38 géométries q1 deux à deux distinctes
        Map<Long, String> seen = new HashMap<>();
        for (String id : ids) {
            long h = hashGeom(Models47.building(id, "building", 2, 12, 0, 0, 0, 0, 1, 1, true, 1f));
            ok(!seen.containsKey(h), "géométrie distincte " + id + " vs " + seen.get(h));
            seen.put(h, id);
        }

        // Animé borné + fini + au sol (les particules restent >= y)
        int animMax = 0; String animId = "";
        for (String id : ids) {
            for (float t : new float[]{0f, 0.7f, 2.3f}) {
                float[] m = Models47.buildingAnimated(id, "building", 2, 12, 0, 0, 0, 0, 1, 1, t);
                ok(tris(m) > 0 && tris(m) < 400, id + " animé borné t=" + t + ": " + tris(m));
                checkMesh(m, 0, id + " animé", 13f);
                if (tris(m) > animMax) { animMax = tris(m); animId = id; }
            }
        }
        System.out.println("Animé max: " + animMax + " tris (" + animId + ")");

        // Pets : 16 plans distincts, pieds au sol, budget q1 < 700
        String[] planNames = {"quadrupede","serpent","oiseau","crabe","renard","dragon",
            "lanterne","tortue","felin","loup","poisson","golem","papillon","cheval",
            "grenouille","hibou"};
        Set<Long> petHashes = new HashSet<>();
        int pMn = Integer.MAX_VALUE, pMx = 0; long pSum = 0; String pMxName = "";
        for (int plan = 0; plan < 16; plan++) {
            float[] m = Models47.pet(plan, plan % 10, 5, 1234 + plan, false,
                                     0, 0, 0, 0, 1f, 0f, false, 1);
            int t = tris(m);
            ok(t > 80 && t < 700, "pet " + planNames[plan] + " q1 budget: " + t);
            checkMesh(m, 0, "pet " + planNames[plan], 3.2f);
            // pieds au sol : des sommets opaques près de y (pas que l'ombre)
            boolean foot = false;
            for (int i = 0; i < m.length; i += 11)
                if (m[i + 1] < 0.06f && m[i + 9] > 0.9f) foot = true;
            ok(foot, "pet " + planNames[plan] + " pieds au sol");
            long h = hashGeom(m);
            ok(petHashes.add(h), "pet plan distinct " + planNames[plan]);
            pMn = Math.min(pMn, t); pSum += t;
            if (t > pMx) { pMx = t; pMxName = planNames[plan]; }
            System.out.printf("  pet %-11s q1=%d tris%n", planNames[plan], t);
        }
        System.out.printf("Pets q1 (stage5): min=%d moy=%.0f max=%d (%s)%n",
                          pMn, pSum / 16.0, pMx, pMxName);

        // Pets stages 0..9, shiny, vol, phases, qualités
        for (int stage = 0; stage <= 9; stage++) {
            float[] m = Models47.pet(5, 0, stage, 42, stage == 9, 0, 2f, 0, 1.1f,
                                     0.55f + stage * 0.2f, 1.3f, stage >= 6, 1);
            checkMesh(m, 2f, "dragon stage" + stage, 3.4f * (0.55f + stage * 0.2f));
            ok(tris(m) < 900, "dragon stage" + stage + " tris " + tris(m));
        }
        for (int q = 0; q < 3; q++) {
            int mx = 0;
            for (int plan = 0; plan < 16; plan++)
                mx = Math.max(mx, tris(Models47.pet(plan, 4, 9, 7, true, 0, 0, 0, 0, 1, 0.9f, true, q)));
            System.out.println("Pets q" + q + " stage9 shiny vol: max=" + mx + " tris");
        }
        // vol : ombre au sol présente, corps surélevé
        float[] fly = Models47.pet(5, 1, 5, 9, false, 0, 0, 0, 0, 1, 0.5f, true, 1);
        float minY = 1e9f; boolean shadow = false;
        for (int i = 0; i < fly.length; i += 11) {
            minY = Math.min(minY, fly[i + 1]);
            if (fly[i + 1] < 0.05f && fly[i + 9] < 0.6f) shadow = true;
        }
        ok(minY >= -0.001f && shadow, "pet volant: ombre au sol, minY=" + minY);

        // Décor + rubble au sol
        String[] decors = {"arbre", "sapin", "palmier", "rocher", "cristal", "lampadaire",
                           "fontaine", "fleur", "champignon", "pont", "panneau", "buisson", null};
        for (String d : decors) {
            float[] m = Models47.decor(d, 2, 0, 0.5f, 0, 0.4f, 1f, 1);
            ok(tris(m) > 20, "décor " + d + " tris " + tris(m));
            checkMesh(m, 0.5f, "décor " + d, 4.5f);
        }
        float[] rub = Models47.rubble(0, 0.3f, 0, 2.2f, 1);
        ok(tris(rub) > 50, "rubble tris " + tris(rub));
        checkMesh(rub, 0.3f, "rubble", 3.5f);
        System.out.println("Rubble q1: " + tris(rub) + " tris");

        // Couleurs élémentaires distinctes
        Set<String> cols = new HashSet<>();
        for (int e = 0; e < 10; e++) {
            float[] c = Models47.elementColor47(e);
            ok(c.length == 4, "elementColor47 longueur");
            cols.add(c[0] + "," + c[1] + "," + c[2]);
        }
        ok(cols.size() == 10, "10 couleurs élémentaires distinctes");

        System.out.println("Checks: " + checks + ", échecs: " + failures);
        if (failures > 0) { System.out.println("RESULTAT: ECHEC"); System.exit(1); }
        System.out.println("RESULTAT: OK");
    }
}
