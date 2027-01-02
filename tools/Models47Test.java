import com.leafvibe.leaf1game2d.Models47;
import java.util.*;

/**
 * Tests hors-ligne des modèles procéduraux 47/48.0.0 (aucun Android).
 * Bâtiments : budgets 47 inchangés. Pets 48 : q0<=500, q1<=950, q2<=1500.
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

        // Pets 48 : 16 plans distincts, pieds au sol, budgets par qualité
        String[] planNames = {"quadrupede","serpent","oiseau","crabe","renard","dragon",
            "lanterne","tortue","felin","loup","poisson","golem","papillon","cheval",
            "grenouille","hibou"};
        int[] petBudget = {500, 950, 1500};
        Set<Long> petHashes = new HashSet<>();
        for (int plan = 0; plan < 16; plan++) {
            float[] m = Models47.pet(plan, plan % 10, 5, 1234 + plan, false,
                                     0, 0, 0, 0, 1f, 0f, false, 1);
            int t = tris(m);
            ok(t > 80 && t <= petBudget[1], "pet " + planNames[plan] + " q1 budget 48: " + t);
            checkMesh(m, 0, "pet " + planNames[plan], 3.4f);
            // pieds au sol : des sommets opaques près de y (pas que l'ombre)
            boolean foot = false;
            for (int i = 0; i < m.length; i += 11)
                if (m[i + 1] < 0.06f && m[i + 9] > 0.9f) foot = true;
            ok(foot, "pet " + planNames[plan] + " pieds au sol");
            long h = hashGeom(m);
            ok(petHashes.add(h), "pet plan distinct " + planNames[plan]);
        }
        ok(petHashes.size() == 16, "16 plans hash distincts");

        // Budgets 48 exhaustifs : plans x qualités x stades 0/5/9 x éléments
        // 0/8 (métal = engrenages, pire cas) x seeds (4 familles de marques)
        // x vol x humeurs (marche/sommeil/joie). Ancrage vérifié partout.
        float[] phases = {0f, 1.1f, Models47.PET_WALK_SLEEP - 1.1f,
                          Models47.PET_WALK_JOY - 1.1f};
        for (int q = 0; q < 3; q++) {
            int mx = 0; String mxDesc = "";
            for (int plan = 0; plan < 16; plan++)
            for (int stage : new int[]{0, 5, 9})
            for (int el : new int[]{0, 8})
            for (int seed = 0; seed < 8; seed++)
            for (boolean fly : new boolean[]{false, true})
            for (float wp : phases) {
                float[] m = Models47.pet(plan, el, stage, seed * 37 + plan,
                                         stage == 9, 0, 0, 0, 0.4f, 1f, wp, fly, q);
                int t = tris(m);
                ok(t <= petBudget[q], "pet48 " + planNames[plan] + " q" + q
                   + " st" + stage + " el" + el + " seed" + seed + " fly" + fly
                   + " wp" + wp + " budget " + petBudget[q] + ": " + t);
                float minY = 1e9f;
                for (int i = 0; i < m.length; i += 11) minY = Math.min(minY, m[i + 1]);
                ok(minY >= -0.001f, "pet48 " + planNames[plan] + " q" + q
                   + " st" + stage + " rien sous le sol minY=" + minY);
                if (t > mx) { mx = t; mxDesc = planNames[plan] + " st" + stage
                              + " el" + el + " fly" + fly + " wp" + wp; }
            }
            System.out.println("Pets48 q" + q + " max=" + mx + " tris ("
                               + mxDesc + ") budget<=" + petBudget[q]);
        }
        // Max par qualité/stade (marche, élément du plan) pour le rapport
        for (int q = 0; q < 3; q++) for (int stage : new int[]{0, 5, 9}) {
            int mx = 0, sum = 0; String mxName = "";
            for (int plan = 0; plan < 16; plan++) {
                int t = tris(Models47.pet(plan, plan % 10, stage, 1234 + plan,
                                          stage == 9, 0, 0, 0, 0, 1f, 1.1f, false, q));
                sum += t;
                if (t > mx) { mx = t; mxName = planNames[plan]; }
            }
            System.out.printf("Pets48 q%d stade%d: moy=%d max=%d (%s)%n",
                              q, stage, sum / 16, mx, mxName);
        }

        // Stades 0/5/9 distincts, shiny distinct, déterminisme seed
        for (int plan : new int[]{0, 4, 5, 11}) {
            long h0 = hashGeom(Models47.pet(plan, 2, 0, 42, false, 0, 0, 0, 0, 1, 0.7f, false, 1));
            long h5 = hashGeom(Models47.pet(plan, 2, 5, 42, false, 0, 0, 0, 0, 1, 0.7f, false, 1));
            long h9 = hashGeom(Models47.pet(plan, 2, 9, 42, false, 0, 0, 0, 0, 1, 0.7f, false, 1));
            ok(h0 != h5 && h5 != h9 && h0 != h9,
               "stades 0/5/9 distincts " + planNames[plan]);
            long hShiny = hashGeom(Models47.pet(plan, 2, 5, 42, true, 0, 0, 0, 0, 1, 0.7f, false, 1));
            ok(hShiny != h5, "shiny distinct " + planNames[plan]);
        }
        float[] a1 = Models47.pet(4, 7, 5, 12345, false, 1, 2, 3, 0.5f, 1.2f, 0.7f, false, 2);
        float[] a2 = Models47.pet(4, 7, 5, 12345, false, 1, 2, 3, 0.5f, 1.2f, 0.7f, false, 2);
        ok(Arrays.equals(a1, a2), "déterminisme seed : même seed = même pet, bit à bit");
        Set<Long> seedHashes = new HashSet<>();
        for (int seed = 0; seed < 16; seed++)
            seedHashes.add(hashGeom(Models47.pet(4, 7, 5, seed, false, 0, 0, 0, 0, 1, 0.7f, false, 1)));
        System.out.println("Variantes seed renard (16 seeds): " + seedHashes.size() + " hash distincts");
        ok(seedHashes.size() >= 12, "variantes seed visiblement distinctes: " + seedHashes.size());

        // Vol : ombre au sol présente, corps surélevé, rien sous le sol
        for (int plan : new int[]{2, 5, 10, 12}) {
            float[] fly = Models47.pet(plan, 1, 5, 9, false, 0, 0, 0, 0, 1, 0.5f, true, 1);
            float minY = 1e9f, minOpaqueY = 1e9f; boolean shadow = false;
            for (int i = 0; i < fly.length; i += 11) {
                minY = Math.min(minY, fly[i + 1]);
                if (fly[i + 1] < 0.05f && fly[i + 9] < 0.6f) shadow = true;
                if (fly[i + 9] > 0.9f) minOpaqueY = Math.min(minOpaqueY, fly[i + 1]);
            }
            ok(minY >= -0.001f && shadow, "pet volant " + planNames[plan]
               + ": ombre au sol, minY=" + minY);
            ok(minOpaqueY > 0.25f, "pet volant " + planNames[plan]
               + ": corps surélevé minOpaqueY=" + minOpaqueY);
        }

        // Sommeil / joie : distincts de la marche, pieds au sol à phase 0,
        // ombre présente, rien sous le sol
        for (int plan = 0; plan < 16; plan++) {
            long hWalk = hashGeom(Models47.pet(plan, 3, 5, 7, false, 0, 0, 0, 0, 1, 0.7f, false, 1));
            long hSleep = hashGeom(Models47.pet(plan, 3, 5, 7, false, 0, 0, 0, 0, 1,
                                                Models47.PET_WALK_SLEEP - 0.7f, false, 1));
            long hJoy = hashGeom(Models47.pet(plan, 3, 5, 7, false, 0, 0, 0, 0, 1,
                                              Models47.PET_WALK_JOY - 0.7f, false, 1));
            ok(hSleep != hWalk && hJoy != hWalk && hSleep != hJoy,
               "sommeil/joie distincts " + planNames[plan]);
            for (float wp : new float[]{Models47.PET_WALK_SLEEP, Models47.PET_WALK_JOY}) {
                float[] m = Models47.pet(plan, 3, 5, 7, false, 0, 0, 0, 0, 1, wp, false, 1);
                boolean foot = false, shadow = false; float minY = 1e9f;
                for (int i = 0; i < m.length; i += 11) {
                    minY = Math.min(minY, m[i + 1]);
                    if (m[i + 1] < 0.06f && m[i + 9] > 0.9f) foot = true;
                    if (m[i + 1] < 0.05f && m[i + 9] < 0.6f) shadow = true;
                }
                ok(foot && shadow && minY >= -0.001f,
                   "humeur phase0 pieds+ombre au sol " + planNames[plan] + " wp" + wp);
            }
        }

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
