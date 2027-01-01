# Leaf of Legend 42.0.0 — Sanctuaire des Tribus (GDD hybride)

- Liens de Pierre : les 4 liens Pinterest ont renvoyé HTTP 403 (accès refusé), aucun contournement, aucun asset téléchargé ou copié. La page Google Play lue est celle du développeur Social Point (Dragon City, Monster Legends, Word Life). Le GDD repose sur la description détaillée de Pierre et ses captures précédentes.
- GDD complet original : lore, artefact Grimoire-Radar Leaf, boucle de gameplay, 5 piliers, roster de 6 archétypes (Tonacatl, Rosegivre, Vesperion, Nebulith, Sylvarok, Hikari & Yami) avec tribu, 3 stades, ultime et bonus bâtiment, 5 cartes Magie + 5 cartes Piège, rétention et gacha sain sans achat réel.
- Direction artistique séparée des mécaniques : « 2D Stylized Gacha RPG Art, blending vibrant Japanese Anime Creature Design with bold Western Mobile Strategy outlines. » Semi-chibi lisible en combat/carte, artwork épique en menus/invocation, cel-shading, contours marqués.
- Intégration APK, écran unique « Sanctuaire 42 » (entrée menu, boutons rassemblés, simplification 41 conservée, deck pets possédés conservé) :
  1. Amitié & Portail : radar, offrandes, mini-jeu de timing, capture-amitié avec chance affichée, invocation x1/x10 taux affichés, pitié, garantie Épique+ en x10, fragments, aucun achat réel.
  2. Tribus : escouade de 6 pets possédés, liens de tribu côte à côte, réactions élémentaires, synergies calculées et affichées.
  3. Combat cartes : vue fixe unique, escouade semi-chibi + ennemi + énergie partagée + ultimes manuels + main de 3 cartes Magie/Piège visibles ensemble, pièges contre l'ultime ennemi, aucun pet perdu.
  4. Sanctuaire : pets assignés forge/mine/tour/habitat/portail/sanctuaire, bonus de défense ; seuls les bâtiments placés par Pierre apparaissent dans son royaume.
  5. Radar : esprits cachés, sceaux anciens, boss coop simulé hors ligne.
- 23 assets IA originaux anime42 (6 artworks épiques, 6 sprites semi-chibi, 10 cartes, fond sanctuaire), aucun nouveau modèle géométrique visible.
- Sauvegarde schéma 17, bloc v42 additif tolérant (absent/corrompu acceptés, chargement indépendant de v38), package com.leafvibe.leaf1game2d, même certificat d7788b6b…d01af3c, studio/ et games/ inchangés vs 41.0.
- Tests : cas ciblé 42 vert (46 assertions), scène + jeu OK, suite dragons complète 44/47 — échec 11.0 confirmé préexistant sur le binaire 41, cas 36 vert seul ; suite non présentée comme entièrement verte.
- Debug + Release compilées, porte dex 0 manquante / 0 R manquante sur les deux (1096 classes définies, 1268 types référencés), verify_layout_42 11/11, icône présente dans l'APK.
- Limite honnête : compilée/testée/inspectée ne prouve ni ouverture ni rendu sur le Samsung ; aperçus assemblés depuis les assets réels, pas des captures Samsung ; coop/guilde/boss simulés hors ligne ; GLB procéduraux sans rig.
