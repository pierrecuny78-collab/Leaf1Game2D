# Leaf of Legend 39.0.0 — Castle Clash + Yo-kai Watch + Pokémon, aucun Elvenar

- Royaume vide au départ : base/habitats/village/districts/dresseurs préplacés retirés de la scène ; seuls les placements sauvegardés de Pierre s'affichent. Migration : seuls les 5 placements système exacts des anciennes saves (item + coordonnées d'origine, origine legacy) sont retirés ; tout placement déplacé ou marqué player est conservé. Nouvelles îles sans décor préplacé.
- Boutique/inventaire/placement existants conservés ; bâtiments IA originaux anime39 (16), paliers visuels par taille/hauteur existants.
- Raid : deck uniquement pets possédés uniques (équipe d'abord, puis plus forts, max 8), aucun fallback générique, aucune carte sort/troupe/siège. Carte du bas, unité déployée, menu, fiche, évolution : même visual_index canonique ; palier d'art selon stade (simple → détaillé → titan).
- Menu : décor terrain vide sans pet différent derrière ; pets d'équipe réels au premier plan. Décor animé IA (effets détourés flottants), mode calme respecté.
- Évolutions : lignée IA originale 9 stades simple → superbe dans l'arbre, en plus des paliers d'art par espèce.
- OpenGL/Filament = moteur caméra/rendu seulement ; aucun modèle géométrique visible ajouté ; Canvas = UI technique. GLB raid procéduraux existants conservés comme rendu 3D, sprites IA en repli.
- Sauvegarde schéma 17, bloc v39 additif ; package com.leafvibe.leaf1game2d ; même certificat ; LeafStudio2D/games inchangés.
- Limites : compilée/testée/inspectée ne prouve ni ouverture ni fluidité Samsung ; aperçus assets réels, pas captures Samsung ; adversaires simulés hors ligne ; bâtiments raid sprites détourés ; pets GLB mono-nœud sans rig.
