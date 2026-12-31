# Leaf of Legend 22.0.0 — refonte direction artistique anime + cinématiques

Date : 31 décembre 2026. VersionCode 220, versionName 22.0.0, package `com.leafvibe.leaf1game2d`, sauvegarde schéma 17 inchangée, même certificat `d7788b6b…af3c`, LeafStudio2D intact, navigation basse exacte Menu / Royaume / Œufs (Index) / Combat.

## Pourquoi
Retour de Pierre sur la 21.0 : le Royaume restait une île low-poly en damier vert, bâtiments en cubes à toits plats et dragons orange géométriques, loin des images gacha anime envoyées. Recherche web publique du style DragonEgg / jeux japonais gacha dragon (codes visuels seulement, aucun asset, logo ou personnage copié ou téléchargé) : contours encre sombres, cel-shading 2–3 couches, peinture numérique saturée, dragons armurés détaillés, aura/portail, effets élémentaires, fonds JRPG peints, UI or/émeraude ornementée.

## Assets originaux générés (IA, originaux)
- `assets/art/kingdom.jpg` : fond Royaume anime, île flottante JRPG peinte, château turquoise/or, cascades, rivière, pont, cerisiers, cristaux.
- `assets/art/battle.jpg` : fond bataille anime, arène circulaire pierre/runes or/emblème feuille, ciel violet/cyan, îles flottantes.
- `assets/art/buildings.webp` : planche 3×2 détourée — château dragon, forge, guilde, magasin magie, tour cristal, nid/œuf.
- `assets/art/habitats.webp` : planche 3×2 détourée — feu, eau, forêt, foudre, glace, céleste.

## Royaume anime 2.5D
- Plus aucun affichage low-poly visible : la vue Filament/OpenGL du Royaume est masquée (`View.GONE`, inactive) et reste un secours interne ; plus de damier, cubes ni dragons géométriques à l'écran.
- Scène peinte en couches parallaxe : fond royaume, placements réels du joueur triés par profondeur en sprites bâtiments/habitats détourés, repères peints si peu de placements, 3 pets d'équipe grands et animés directement dans la scène (clic = fiche plein écran), avatar dresseur anime, pétales/lucioles.
- Manipulation conservée : glisser = caméra parallaxe, pincer ou boutons +/− = zoom, toucher le sol = destination avatar, joystick = marche, toucher bâtiment = sélection, mode déplacer = `move_structure`.
- Habitats et bâtiments des anciens écrans isométriques remplacés par les sprites peints ; bataille sur fond `battle.jpg` plein cadre, pets grands animés, ancienne arène plate supprimée ; fonds peints royaume/bataille selon l'écran, voile allégé pour que la peinture soit visible.

## Cinématiques plein écran des résultats importants
Aucun résultat important ne se résume à un petit texte/toast :
- Ouverture d'œufs x1/x3/x10 : œuf anime dans le décor, secousses, fissures, lumière, faisceaux/particules, explosion de coquille, pet grand animé révélé avec nom, rareté, titre, valeur, nouveau/shiny/géant ; séquence œuf par œuf puis résumé en grille ; chances exactes et pitié déjà visibles dans la boutique ; boutons Passer/Continuer et Auto OUI/NON réglable (préférence `cine_auto`).
- Invocation : portail plein écran, anneaux, pet énorme, nom/niveau/puissance/titre.
- Trade : deux dresseurs et leurs pets face à face, échange visuel croisé, double acceptation ✓ ⇄ ✓, coffre d'échange.
- Capture, évolution (morphose + stade), fusion, niveau/progression, coffre/quête/récompense, victoire/défaite, amélioration de bâtiment (sprite château), forge, boss : cinématiques plein écran dédiées avec fond peint, faisceaux, particules et message complet.
- Fiche pet plein écran (clic carte Index/inventaire/équipe/élevage/trade/royaume) enrichie : pet énorme animé, stats complètes, titres, compétences, arbre 10 évolutions, valeur trade, généalogie (parents, génération), équipe (slot), habitat, shiny/géant, revenus, actions Équipe/Habitat/Élevage/Trade, retour à la position exacte de la liste.
- Mécaniques des jeux envoyés par Pierre intégrées en versions originales (pas de copies) : ouverture d'œufs type Bubble Gum Simulator/Orbo, portail d'invocation gacha, trade sécurisé double acceptation, capture, évolution/fusion, coffres, quêtes, ligues/tournois/boss/guilde simulés hors ligne, deck/cartes, habitats/reproduction/index 2000×10 — déjà présents et conservés, désormais présentés en cinématiques.

## Vérifications réelles
- Vérificateur `tools/verify_layout_22.py` : 15/15.
- Tests moteur C++ ctest : 3/3 passés (leaf_scene_tests, leaf_game_tests, leaf_dragons_tests).
- Debug et Release compilées ; porte dex sur les deux APK finales : 754 classes définies, 909 référencées, 0 classe manquante hors framework, 0 classe R manquante.
- Package `com.leafvibe.leaf1game2d`, versionCode 220 / 22.0.0, label Leaf of Legend, seule permission VIBRATE, ABIs arm64-v8a + armeabi-v7a, zipalign OK, certificat SHA-256 `d7788b6b02450a2e9bedae11406573b87b3e907001987e50e19f4b649d01af3c` identique aux versions précédentes, icône dragon/œuf extraite et vérifiée visuellement depuis l'APK finale, assets kingdom/battle/buildings/habitats présents dans l'APK, LeafStudio2D identique à la 21.0.
- Release : 18 156 954 octets, SHA-256 `ec3cf0f17ba44854ddbbe25cbb54e04c84b5649a1b8f63be8ea820b708a01cca`.
- Debug : 23 096 730 octets, SHA-256 `e89207eb404d240a7c069ecdd8ed105b43b173fe74e320de73fd1fe8d770cacd`.

## Limites honnêtes
- Compilée, testée et inspectée ici ne prouve ni l'ouverture, ni le rendu, ni la fluidité sur le Samsung de Pierre : son téléphone reste le juge, capture d'écran si Android refuse ou si un écran est bizarre.
- L'aperçu comparatif royaume/bataille est assemblé depuis les assets peints, pas une capture réelle de l'APK ; dans le jeu les pets sont animés par le moteur existant.
- Dresseurs, guilde, boss, ligues et trade restent simulés hors ligne, jamais de vrais humains ni du vrai multijoueur.
- Installer par-dessus la 21.0 sans désinstaller, pour garder sauvegarde, dragons, titres, deck et généalogie.
