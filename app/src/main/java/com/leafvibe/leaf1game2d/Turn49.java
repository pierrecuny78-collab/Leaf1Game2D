package com.leafvibe.leaf1game2d;

/**
 * Leaf of Legend 49.0 — pets IA de toutes les facettes.
 *
 * Le pet du Menu / de la fiche / de l'Index est l'artwork IA choisi par
 * (visual_index, bande de stade) : bébé anime45/baby(visual%16) stade<=2,
 * moyen anime34/pets/pet(visual%16) stade 3..5, titan anime35/pets/pet(visual)
 * stade>=6. La 49 génère pour chacun de ces 96 artworks une planche
 * turnaround de 8 vues (assets/turn49/{baby,mid,titan}/petXX.webp, bande
 * 2048x320, 8 cellules 256x320, pieds sur y=308) et le royaume / raid /
 * fiche choisissent la vue selon l'angle entre la direction du pet et la
 * caméra : Pierre reconnaît SON pet et peut le regarder de tous les côtés.
 *
 * Ordre des vues (colonnes de l'atlas) :
 * 0 face, 1 trois-quarts avant droit, 2 profil droit, 3 trois-quarts
 * arrière droit, 4 dos, 5 trois-quarts arrière gauche, 6 profil gauche,
 * 7 trois-quarts avant gauche. « Droit » = côté droit du pet.
 *
 * Convention d'angle : la direction du pet est (sin h, cos h) dans le plan
 * (x,z) — même convention que Models47 (face locale +z tournée de rot).
 * L'angle relatif rel = atan2(eyeX-petX, eyeZ-petZ) - h vaut 0 quand la
 * caméra est devant le pet (vue face), +PI/2 quand elle est sur son côté
 * droit (profil droit), PI derrière (dos), -PI/2 côté gauche.
 *
 * Honnête : vues IA détourées placées dans la scène 3D, choisies selon
 * l'angle de caméra — pas encore un vrai modèle 3D articulé généré par IA.
 */
public final class Turn49 {
    private Turn49() {}

    public static final int VIEWS = 8;
    public static final int CELL_W = 256, CELL_H = 320, FEET_Y = 308;
    public static final String[] VIEW_NAMES = {
        "Face", "Trois-quarts droit", "Profil droit", "Arrière droit",
        "Dos", "Arrière gauche", "Profil gauche", "Trois-quarts gauche"};
    public static final String[] BAND_NAMES = {"baby", "mid", "titan"};

    /** Bande d'artwork IA selon le stade (même règle que artCellBitmap 39/45). */
    public static int band(int stage) {
        return stage <= 2 ? 0 : stage <= 5 ? 1 : 2;
    }

    /** Index d'artwork dans sa bande, depuis le visual_index canonique 0..63. */
    public static int art(int visualIndex, int stage) {
        int v = Math.floorMod(visualIndex, 64);
        return band(stage) == 2 ? v : v % 16;
    }

    /** Chemin asset de l'atlas 8 vues du pet (visual_index, stade). */
    public static String path(int visualIndex, int stage) {
        return "turn49/" + BAND_NAMES[band(stage)] + "/pet"
                + String.format("%02d", art(visualIndex, stage)) + ".webp";
    }

    /** Clé stable d'un atlas : bande*100 + art (0..15, 100..115, 200..263). */
    public static int key(int visualIndex, int stage) {
        return band(stage) * 100 + art(visualIndex, stage);
    }

    /** Nombre d'atlas couverts : 16 bébés + 16 moyens + 64 titans. */
    public static int atlasCount() { return 16 + 16 + 64; }

    /**
     * Vue à afficher pour un angle relatif caméra/pet (radians, voir
     * convention ci-dessus), avec hystérésis : on garde la vue précédente
     * tant que l'angle reste à moins de 22,5°+6° de son centre, pour éviter
     * le clignotement aux frontières de secteurs quand la caméra tourne.
     * prevView < 0 = pas d'hystérésis.
     */
    public static int viewFor(double relAngle, int prevView) {
        double sector = Math.PI / 4.0;
        double a = wrap(relAngle);
        if (prevView >= 0 && prevView < VIEWS) {
            double center = wrap(prevView * sector);
            if (Math.abs(wrap(a - center)) < sector / 2.0 + Math.toRadians(6.0))
                return prevView;
        }
        int v = (int) Math.round(a / sector);
        return Math.floorMod(v, VIEWS);
    }

    /** Angle relatif depuis les positions monde et la direction du pet. */
    public static double relAngle(float eyeX, float eyeZ,
                                  float petX, float petZ, float heading) {
        return Math.atan2(eyeX - petX, eyeZ - petZ) - heading;
    }

    public static double wrap(double a) {
        double twoPi = Math.PI * 2.0;
        a = a % twoPi;
        if (a > Math.PI) a -= twoPi;
        if (a < -Math.PI) a += twoPi;
        return a;
    }
}
