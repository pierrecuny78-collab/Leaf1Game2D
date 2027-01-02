import com.leafvibe.leaf1game2d.Turn49;

/** 49 tests purs : secteurs de vue, hystérésis, mapping identité IA. */
public class Turn49Test {
    static int checks = 0, fails = 0;
    static void ck(String name, boolean ok) {
        checks++;
        if (!ok) { fails++; System.out.println("FAIL " + name); }
    }
    public static void main(String[] args) {
        double deg = Math.PI / 180.0;
        // Centres des 8 secteurs : face, 3/4 droit, profil droit, arrière
        // droit, dos, arrière gauche, profil gauche, 3/4 gauche.
        for (int v = 0; v < 8; v++)
            ck("centre vue " + v, Turn49.viewFor(v * 45 * deg, -1) == v);
        for (int v = 0; v < 8; v++)
            ck("centre vue neg " + v, Turn49.viewFor(v * 45 * deg - 360 * deg, -1) == v);
        // Frontières sans hystérésis : bascule à 22,5°.
        ck("frontiere 22", Turn49.viewFor(22 * deg, -1) == 0);
        ck("frontiere 23", Turn49.viewFor(23 * deg, -1) == 1);
        ck("frontiere -22", Turn49.viewFor(-22 * deg, -1) == 0);
        ck("frontiere -23", Turn49.viewFor(-23 * deg, -1) == 7);
        ck("dos 179", Turn49.viewFor(179 * deg, -1) == 4);
        ck("dos -179", Turn49.viewFor(-179 * deg, -1) == 4);
        ck("profil droit 90", Turn49.viewFor(90 * deg, -1) == 2);
        ck("profil gauche -90", Turn49.viewFor(-90 * deg, -1) == 6);
        // Hystérésis : garde la vue précédente jusqu'à 28,5° de son centre.
        ck("hysteresis garde 27", Turn49.viewFor(27 * deg, 0) == 0);
        ck("hysteresis lache 30", Turn49.viewFor(30 * deg, 0) == 1);
        ck("hysteresis dos garde", Turn49.viewFor(180 * deg - 27 * deg, 4) == 4);
        ck("hysteresis dos lache", Turn49.viewFor(180 * deg - 30 * deg, 4) == 3);
        ck("hysteresis invalide ignoree", Turn49.viewFor(90 * deg, 99) == 2);
        // Tour complet caméra : les 8 vues défilent dans l'ordre.
        int prev = -1; String seq = "";
        for (int a = 0; a < 360; a += 5) {
            int v = Turn49.viewFor(a * deg, prev);
            if (v != prev) { seq += v; prev = v; }
        }
        ck("tour complet 01234567 (" + seq + ")", seq.equals("012345670"));
        // relAngle : caméra devant / droite / derrière / gauche du pet.
        ck("rel face", Turn49.viewFor(Turn49.relAngle(0, 10, 0, 0, 0), -1) == 0);
        ck("rel droite", Turn49.viewFor(Turn49.relAngle(10, 0, 0, 0, 0), -1) == 2);
        ck("rel dos", Turn49.viewFor(Turn49.relAngle(0, -10, 0, 0, 0), -1) == 4);
        ck("rel gauche", Turn49.viewFor(Turn49.relAngle(-10, 0, 0, 0, 0), -1) == 6);
        ck("rel heading pi face", Turn49.viewFor(
                Turn49.relAngle(0, -10, 0, 0, (float) Math.PI), -1) == 0);
        // Mapping identité : bandes et index comme artCellBitmap (39/45).
        ck("band baby", Turn49.band(0) == 0 && Turn49.band(2) == 0);
        ck("band mid", Turn49.band(3) == 1 && Turn49.band(5) == 1);
        ck("band titan", Turn49.band(6) == 2 && Turn49.band(9) == 2);
        ck("art baby mod16", Turn49.art(37, 1) == 5);
        ck("art mid mod16", Turn49.art(37, 4) == 5);
        ck("art titan 64", Turn49.art(37, 8) == 37);
        ck("path baby", Turn49.path(37, 1).equals("turn49/baby/pet05.webp"));
        ck("path mid", Turn49.path(37, 4).equals("turn49/mid/pet05.webp"));
        ck("path titan", Turn49.path(37, 8).equals("turn49/titan/pet37.webp"));
        ck("key distinct", Turn49.key(37, 1) != Turn49.key(37, 4)
                && Turn49.key(37, 4) != Turn49.key(37, 8));
        ck("atlas count 96", Turn49.atlasCount() == 96);
        // Chaque visual_index 0..63 x stade 0..9 a un atlas couvert.
        java.util.Set<Integer> keys = new java.util.HashSet<>();
        for (int visual = 0; visual < 64; visual++)
            for (int stage = 0; stage <= 9; stage++)
                keys.add(Turn49.key(visual, stage));
        ck("couverture 96 atlas (" + keys.size() + ")", keys.size() == 96);
        System.out.println("Turn49Test: " + checks + " controles, " + fails + " echecs");
        if (fails > 0) System.exit(1);
    }
}
