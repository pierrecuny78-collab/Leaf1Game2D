import com.leafvibe.leaf1game2d.Facet50;
import com.leafvibe.leaf1game2d.World3DGeometry;

import java.util.ArrayList;
import java.util.List;

/** 50 tests purs : vues bâtiments, mapping, poses, sprites royaume IA. */
public class Facet50Test {
    static int checks = 0, fails = 0;
    static void ck(String name, boolean ok) {
        checks++;
        if (!ok) { fails++; System.out.println("FAIL " + name); }
    }
    public static void main(String[] args) {
        double deg = Math.PI / 180.0;
        // 4 vues bâtiment : avant, droite, arrière, gauche.
        for (int v = 0; v < 4; v++)
            ck("vue batiment " + v, Facet50.buildingViewFor(v * 90 * deg, -1) == v);
        ck("frontiere 44", Facet50.buildingViewFor(44 * deg, -1) == 0);
        ck("frontiere 46", Facet50.buildingViewFor(46 * deg, -1) == 1);
        ck("frontiere -46", Facet50.buildingViewFor(-46 * deg, -1) == 3);
        ck("hysteresis garde 50", Facet50.buildingViewFor(50 * deg, 0) == 0);
        ck("hysteresis lache 55", Facet50.buildingViewFor(55 * deg, 0) == 1);
        ck("hysteresis invalide", Facet50.buildingViewFor(90 * deg, 99) == 1);
        int prev = -1; String seq = "";
        for (int a = 0; a < 360; a += 5) {
            int v = Facet50.buildingViewFor(a * deg, prev);
            if (v != prev) { seq += v; prev = v; }
        }
        ck("tour complet 01230 (" + seq + ")", seq.equals("01230"));
        // Mapping 38 bâtiments exacts + alias placements réels.
        ck("38 batiments", Facet50.BUILDING_IDS.length == 38);
        for (int i = 0; i < 38; i++)
            ck("index " + Facet50.BUILDING_IDS[i],
                    Facet50.buildingIndex(Facet50.BUILDING_IDS[i]) == i);
        ck("alias habitat3", Facet50.buildingIndex("habitat3") == 21);
        ck("alias tower9", Facet50.buildingIndex("tower9") == 37);
        ck("alias ferme", Facet50.buildingIndex("ferme") == 12);
        ck("inconnu -1", Facet50.buildingIndex("zzz_inconnu") == -1);
        ck("path ferme", Facet50.buildingPath(12).equals("facet50/buildings/ferme.webp"));
        // Poses : chemins par bande, même identité que Turn49.
        ck("pose baby", Facet50.posePath(37, 1).equals("facet50/poses/baby/pet05.webp"));
        ck("pose mid", Facet50.posePath(37, 4).equals("facet50/poses/mid/pet05.webp"));
        ck("pose titan", Facet50.posePath(37, 8).equals("facet50/poses/titan/pet37.webp"));
        ck("4 poses", Facet50.POSE_NAMES.length == 4);
        ck("decor 16", Facet50.DECOR_NAMES.length == 16);
        ck("egg path", Facet50.eggPath(3).equals("facet50/decor/egg_3.webp"));
        // Pose royaume : sommeil nuit repos, joie périodique, sinon -1.
        ck("sommeil nuit", Facet50.kingdomPose(true, false, 0, 0, false)
                == Facet50.POSE_SLEEP);
        ck("suiveur nuit pas sommeil", Facet50.kingdomPose(true, true, 0, 0, false)
                != Facet50.POSE_SLEEP);
        boolean joySeen = false;
        for (double t = 0; t < 40; t += 0.1)
            if (Facet50.kingdomPose(false, true, t, 0, false) == Facet50.POSE_JOY)
                joySeen = true;
        ck("joie periodique", joySeen);
        ck("calme pas joie", Facet50.kingdomPose(false, true, 3.8, 0, true) == -1);
        // Teintes shiny / palettes bornées.
        ck("shiny dore", Facet50.shinyTint()[0] > 1f && Facet50.shinyTint()[2] < 1f);
        ck("palette naturelle", Facet50.paletteTint(0)[0] == 1f);
        ck("palette bornée", Facet50.paletteTint(99) != null);
        // Décor mapping.
        ck("decor arbre", World3DGeometry.decorIndex50("arbre") == 0);
        ck("decor fontaine", World3DGeometry.decorIndex50("fontaine") == 10);
        ck("decor cristal", World3DGeometry.decorIndex50("cristal") == 5);
        ck("decor inconnu", World3DGeometry.decorIndex50("zzz") == -1);
        // Sprites royaume IA : bâtiment groupe 5, décor groupe 6, pet pose.
        World3DGeometry.buildingIA50 = true;
        World3DGeometry.decorDensity50 = 2;
        World3DGeometry.night50 = true;
        List<World3DGeometry.Entity> entities = new ArrayList<>();
        World3DGeometry.Entity farm = new World3DGeometry.Entity(
                1, "building", "ferme", "Ferme", 5, 5, 3, 2, 1);
        entities.add(farm);
        World3DGeometry.Entity tree = new World3DGeometry.Entity(
                2, "decor", "arbre", "Arbre", -6, 4, 1, 2, 0);
        entities.add(tree);
        World3DGeometry.Entity pet = new World3DGeometry.Entity(
                3, "pet47", "species", "Pet", 2, 8, 5, 2, 0);
        pet.visual = 7; pet.stage = 4; pet.shiny = true;
        entities.add(pet);
        List<World3DGeometry.Sprite> sprites = new ArrayList<>();
        World3DGeometry.fillSprites(sprites, entities, new ArrayList<>(),
                0, 8, 2, 2, 1, 0, 10f, false, true);
        boolean hasBuilding = false, hasDecor = false, hasSleepPose = false;
        boolean shinyTint = false, nature = false;
        for (World3DGeometry.Sprite sp : sprites) {
            if (sp.group == 5 && sp.art == 12) hasBuilding = true;
            if (sp.group == 6 && sp.art == 0) hasDecor = true;
            if (sp.group == 6 && sp.key >= 9000) nature = true;
            if (sp.group == 7 && sp.pose == Facet50.POSE_SLEEP) hasSleepPose = true;
            if ((sp.group == 4 || sp.group == 7) && sp.tintR > 1f) shinyTint = true;
            ck("sprite fini g" + sp.group,
                    Float.isFinite(sp.x) && Float.isFinite(sp.y) && sp.h > 0);
        }
        ck("sprite batiment IA ferme", hasBuilding);
        ck("sprite decor IA arbre", hasDecor);
        ck("sprite nature IA", nature);
        ck("pose sommeil nuit royaume", hasSleepPose);
        ck("shiny dore royaume", shinyTint);
        // Repli procédural : aucun sprite bâtiment/décor IA.
        World3DGeometry.buildingIA50 = false;
        World3DGeometry.fillSprites(sprites, entities, new ArrayList<>(),
                0, 8, 2, 2, 1, 0, 10f, false, true);
        boolean anyIA = false;
        for (World3DGeometry.Sprite sp : sprites)
            if (sp.group == 5 || sp.group == 6) anyIA = true;
        ck("repli procedural sans sprite IA", !anyIA);
        World3DGeometry.buildingIA50 = true;
        World3DGeometry.night50 = false;
        System.out.println("Facet50Test: " + checks + " checks, " + fails + " fails");
        if (fails > 0) System.exit(1);
    }
}
