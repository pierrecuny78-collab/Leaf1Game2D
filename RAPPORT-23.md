# Leaf of Legend 23.0.0 — direction artistique japonaise gacha stricte

Date : 31 décembre 2026. VersionCode 230, versionName 23.0.0, package `com.leafvibe.leaf1game2d`, sauvegarde schéma 17 inchangée, même certificat `d7788b6b…af3c`, LeafStudio2D identique à la 22.0, navigation basse exacte Menu / Royaume / Œufs (Index) / Combat.

## Pourquoi
Retour de Pierre sur la 22.0 : pas assez anime, trop fantaisie douce type Orbo. Direction 23 : davantage les pets envoyés et les jeux japonais type DragonEgg — contours encre noirs épais et nets, cel-shading dur à ombres franches, couleurs saturées contrastées, dragons armurés (écailles, griffes, ailes immenses), aura élémentaire, éclairs, flammes, cosmos, chaînes, engrenages, orbites, cristaux, poses dynamiques, fonds dramatiques sombres/élémentaires, UI gacha japonaise à cadres or anguleux et losanges. Aucun asset, logo ou personnage copié : assets originaux générés.

## Assets originaux régénérés
- `assets/art/kingdom.jpg` : citadelle dragon-sanctuaire obsidienne/or, tours de cristal violet, portails élémentaires feu/eau, dragons noirs géants, engrenages/orbites/lune, chaînes, bannières feuille, place d'invocation — plus un village fantasy doux.
- `assets/art/battle.jpg` : arène cosmique sombre, portails feu/glace/foudre, planètes, engrenages, chaînes, emblème feuille or/émeraude.
- `assets/art/sheet.jpg` : 16 pets armurés cel-shading dur (dragon cramoisi, scorpion bronze, serpent d'eau, tortue-montagne, aigle foudre, phalène lanterne or, crabe-château, renard lunaire, singe magma, koi cosmique, araignée cristal, cerf émeraude, requin désert, dragon lunaire blanc, golem obsidienne, wyverne feuille).
- `assets/art/buildings.webp` / `habitats.webp` : sprites détourés anguleux — citadelle dragon, forge volcan, guilde, portail-magasin, tour cristal, nid d'œufs ; habitats feu, eau, forêt, foudre, glace, céleste.
- `hero.jpg`, `sunmoon.jpg`, `swordshield.jpg` : bannières recomposées depuis la nouvelle planche pets.

## Code
- Cartes/boutons : coins quasi droits, contour encre noire épaisse, liseré or, losanges or aux quatre coins (cadres gacha anguleux).
- Cadres pets : contour noir épais + liseré or intérieur, coins droits.
- Fonds d'écran : artwork plein contraste, voile sombre, nuages/montagnes doux supprimés de l'affichage.
- Royaume : pets d'équipe agrandis (taille 13,5) et dominants dans la citadelle, clic = fiche plein écran.
- Mécaniques 22 conservées : ouverture d'œufs cinématique x1/x3/x10, portail d'invocation, trade face à face, capture/évolution/fusion/coffre/quête/victoire/forge/boss en cinématiques, fiche pet plein écran, index 2000×10, manipulation du royaume.

## Vérifications réelles
- Vérificateur `tools/verify_layout_23.py` : 16/16.
- Tests moteur C++ ctest : 3/3 passés.
- Debug et Release compilées ; porte dex sur les deux APK finales : 754 classes définies, 908 référencées, 0 classe manquante hors framework, 0 classe R manquante.
- Package `com.leafvibe.leaf1game2d`, versionCode 230 / 23.0.0, label Leaf of Legend, seule permission VIBRATE, ABIs arm64-v8a + armeabi-v7a, zipalign OK, certificat SHA-256 `d7788b6b02450a2e9bedae11406573b87b3e907001987e50e19f4b649d01af3c` identique, assets 23 présents dans l'APK, LeafStudio2D identique.
- Release : 18 271 642 octets, SHA-256 `399d6141634ead021caa17fb473c92a9889771cbe01ab9558830d202d32b4bf4`.
- Debug : 23 211 418 octets, SHA-256 `687a5aaa7d4bbed6a76c09d3b0c85936a9799d324718bc19b1b47161e3dd24e9`.

## Limites honnêtes
- Compilée, testée et inspectée ici ne prouve ni l'ouverture, ni le rendu, ni la fluidité sur le Samsung de Pierre : son téléphone reste le juge, capture d'écran si Android refuse ou si un écran est bizarre.
- L'aperçu est assemblé depuis les assets, pas une capture réelle de l'APK ; dans le jeu les pets sont animés.
- Dresseurs, guilde, boss, ligues et trade restent simulés hors ligne.
- Installer par-dessus la 22.0 sans désinstaller, pour garder sauvegarde, dragons, titres, deck et généalogie.
