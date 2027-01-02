package com.leafvibe.leaf1game2d;

/**
 * Leaf of Legend 50.0 — plus de facettes, tout le géométrique en IA,
 * plus de choix et de personnalisation.
 *
 * Pierre a validé les facettes IA des pets (49) et demande la même chose
 * pour tout ce qui restait géométrique : bâtiments, habitats, tours,
 * décor, œufs, icônes, arène. Assets générés par IA, détourés, ancrés
 * au sol (bas alpha y=308 comme la 49), vue choisie selon l'angle de
 * caméra. Honnête : vues IA détourées dans la scène 3D, pas de vrai
 * modèle 3D articulé ; le procédural 47/48 reste un repli réglable.
 *
 * Atlas 50 (assets/facet50/) :
 *  - poses/{baby,mid,titan}/petXX.webp : 1024x320, 4 poses 256x320
 *    (0 attaque, 1 joie, 2 sommeil, 3 repas/caresse) pour les 96 pets IA.
 *  - buildings/<id>.webp : 1024x320, 4 vues 256x320 (0 avant, 1 droite,
 *    2 arrière, 3 gauche) pour les 38 bâtiments/habitats/tours.
 *  - decor/<nom>.webp : 256x320 décor plaçable, egg_N.webp 1024x320
 *    (4 vues d'œuf), icons50.webp 1024x256 (16 icônes 256x256),
 *    arena_king/arena_tower/arena_bridge.webp 256x320.
 */
public final class Facet50 {
    private Facet50() {}

    public static final int CELL_W = 256, CELL_H = 320, FEET_Y = 308;
    public static final String[] POSE_NAMES = {
        "Attaque", "Joie", "Sommeil", "Repas / caresse"};
    public static final int POSE_ATTACK = 0, POSE_JOY = 1,
            POSE_SLEEP = 2, POSE_EAT = 3;
    public static final String[] BUILDING_VIEW_NAMES = {
        "Avant", "Côté droit", "Arrière", "Côté gauche"};

    /** Les 38 ids bâtiments exacts (même ordre que Models47). */
    public static final String[] BUILDING_IDS = {
        "hotel_ville", "murs", "portes", "tours_defense", "caserne",
        "autel_heros", "entrepot_or", "entrepot_nourriture", "laboratoire",
        "musee", "habitat_leaf", "portail_guilde", "ferme", "nurserie",
        "temple", "tour", "portail", "boutique",
        "habitat_0", "habitat_1", "habitat_2", "habitat_3", "habitat_4",
        "habitat_5", "habitat_6", "habitat_7", "habitat_8", "habitat_9",
        "tower_0", "tower_1", "tower_2", "tower_3", "tower_4",
        "tower_5", "tower_6", "tower_7", "tower_8", "tower_9"};

    /** Décor IA plaçable/nature (assets/facet50/decor/<nom>.webp). */
    public static final String[] DECOR_NAMES = {
        "tree", "pine", "sakura", "palm", "rock", "crystal", "crystal_gold",
        "flowers", "fence", "lamp", "fountain", "bridge", "mushroom",
        "statue", "arch", "well"};

    /** Index 0..37 d'un id bâtiment, -1 si inconnu (repli procédural). */
    public static int buildingIndex(String id) {
        if (id == null) return -1;
        String s = id.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < BUILDING_IDS.length; i++)
            if (BUILDING_IDS[i].equals(s)) return i;
        // Placements réels : habitat3 / tower3 (sans underscore).
        if (s.matches("habitat[0-9]")) return 18 + (s.charAt(7) - '0');
        if (s.matches("tower[0-9]")) return 28 + (s.charAt(5) - '0');
        if (s.matches("tour[0-9]")) return 28 + (s.charAt(4) - '0');
        // Alias raid/anciens ids -> bâtiment IA le plus proche.
        if (s.contains("citadelle") || s.contains("mairie") || s.contains("chateau")
                || s.contains("castle")) return 0;
        if (s.contains("mur") || s.contains("wall") || s.contains("rempart")) return 1;
        if (s.contains("porte") || s.contains("gate")) return 2;
        if (s.contains("ferme") || s.contains("farm")) return 12;
        if (s.contains("grenier") || s.contains("silo")) return 7;
        if (s.contains("coffre") || s.contains("mine") || s.contains("tresor")
                || s.contains("banque") || s.contains("vault")) return 6;
        if (s.contains("autel") || s.contains("altar")) return 5;
        if (s.contains("labo") || s.contains("lab")) return 8;
        if (s.contains("musee") || s.contains("museum") || s.contains("biblio")) return 9;
        if (s.contains("nurserie") || s.contains("nursery") || s.contains("oeuf")
                || s.contains("egg")) return 13;
        if (s.contains("temple") || s.contains("sanctuaire")) return 14;
        if (s.contains("guilde")) return 11;
        if (s.contains("portail") || s.contains("portal")) return 16;
        if (s.contains("boutique") || s.contains("shop") || s.contains("marche")
                || s.contains("magasin")) return 17;
        if (s.contains("caserne") || s.contains("forge") || s.contains("barrack")) return 4;
        if (s.contains("habitat")) return 10;
        if (s.contains("tower") || s.contains("tour")) return 15;
        return -1;
    }

    public static String buildingPath(int index) {
        int i = Math.max(0, Math.min(BUILDING_IDS.length - 1, index));
        return "facet50/buildings/" + BUILDING_IDS[i] + ".webp";
    }

    /** Chemin atlas poses du pet (visual_index, stade), même règle que Turn49. */
    public static String posePath(int visualIndex, int stage) {
        return "facet50/poses/" + Turn49.BAND_NAMES[Turn49.band(stage)] + "/pet"
                + String.format("%02d", Turn49.art(visualIndex, stage)) + ".webp";
    }

    public static String decorPath(int decorIndex) {
        int i = Math.floorMod(decorIndex, DECOR_NAMES.length);
        return "facet50/decor/" + DECOR_NAMES[i] + ".webp";
    }

    public static String eggPath(int element) {
        return "facet50/decor/egg_" + Math.floorMod(element, 10) + ".webp";
    }

    /**
     * Vue bâtiment (0 avant, 1 droite, 2 arrière, 3 gauche) pour un angle
     * relatif caméra/bâtiment, même convention que Turn49, hystérésis 8°.
     */
    public static int buildingViewFor(double relAngle, int prevView) {
        double sector = Math.PI / 2.0;
        double a = Turn49.wrap(relAngle);
        if (prevView >= 0 && prevView < 4) {
            double center = Turn49.wrap(prevView * sector);
            if (Math.abs(Turn49.wrap(a - center)) < sector / 2.0 + Math.toRadians(8.0))
                return prevView;
        }
        return Math.floorMod((int) Math.round(a / sector), 4);
    }

    /** Pose royaume selon contexte : nuit/repos = sommeil, fête = joie. */
    public static int kingdomPose(boolean night, boolean follower, double time,
                                  float phase, boolean calm) {
        if (night && !follower) return POSE_SLEEP;
        if (!calm && Math.sin(time * 0.45 + phase) > 0.86) return POSE_JOY;
        return -1; // -1 = vue turnaround normale
    }

    /** Teinte shiny dorée contrôlée (préserve le design, réchauffe). */
    public static float[] shinyTint() { return new float[]{1.18f, 1.02f, 0.62f, 1f}; }

    /** Palettes de création de variante (teintes appliquées au sprite). */
    public static final String[] PALETTE_NAMES = {
        "Naturelle", "Dorée", "Glace", "Feu", "Forêt", "Océan",
        "Violet royal", "Rose bonbon", "Ombre", "Arc-en-ciel"};
    public static float[] paletteTint(int palette) {
        switch (Math.floorMod(palette, PALETTE_NAMES.length)) {
            case 1: return new float[]{1.18f, 1.02f, 0.62f, 1f};
            case 2: return new float[]{0.72f, 0.92f, 1.18f, 1f};
            case 3: return new float[]{1.22f, 0.72f, 0.52f, 1f};
            case 4: return new float[]{0.72f, 1.14f, 0.74f, 1f};
            case 5: return new float[]{0.62f, 0.92f, 1.22f, 1f};
            case 6: return new float[]{1.02f, 0.72f, 1.22f, 1f};
            case 7: return new float[]{1.20f, 0.80f, 1.02f, 1f};
            case 8: return new float[]{0.62f, 0.58f, 0.82f, 1f};
            case 9: return new float[]{1.10f, 1.05f, 1.10f, 1f};
            default: return new float[]{1f, 1f, 1f, 1f};
        }
    }

    public static final String[] ACCESSORY_NAMES = {
        "Aucun", "Couronne 👑", "Chapeau 🎩", "Nœud 🎀", "Lunettes 🕶️",
        "Écharpe 🧣", "Fleur 🌸", "Étoile ⭐", "Casque ⛑️", "Halo 😇"};
    public static final String[] AURA_NAMES = {
        "Aucune", "Feu 🔥", "Eau 💧", "Feuilles 🍃", "Éclairs ⚡",
        "Neige ❄️", "Soleil ☀️", "Lune 🌙", "Cristaux 💎", "Cœurs 💖"};
    public static final String[] EMBLEM_NAMES = {
        "Feuille 🍃", "Dragon 🐉", "Étoile ⭐", "Couronne 👑", "Épée ⚔️",
        "Bouclier 🛡️", "Flamme 🔥", "Vague 🌊", "Lune 🌙", "Soleil ☀️"};
    public static final String[] THEME_NAMES = {
        "Prairie Leaf", "Sakura rose", "Neige douce", "Désert doré",
        "Nuit étoilée", "Océan turquoise", "Forêt profonde", "Cristal violet"};
    /** Thème monde3d (0..9) associé à chaque thème de création. */
    public static int themeWorld(int theme50) {
        int[] map = {2, 7, 5, 3, 7, 1, 2, 9};
        return map[Math.floorMod(theme50, map.length)];
    }
}
