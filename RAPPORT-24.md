# Leaf of Legend 24.0.0 — 31 décembre 2026

Correction après retours Pierre : 23.0 encore pas assez anime / trop fantaisie Orbo ; bâtiments pas 3D mais 2D, certains ouvrent la même chose, trop médiéval pas Castle Clash ; pets trop ressemblants, évolutions différentes mais avec parenté.

## Fait
- Royaume : vraie 3D manipulable restaurée (Filament, repli OpenGL), caméra orbite 1 doigt, pince zoom, 2 doigts pan caméra, tap bâtiment/pet/sol, joystick joueur, placement/déplacement au sol. Scène Canvas 2D seulement en repli si 3D indisponible/mode sûr.
- Base Castle Clash toujours visible : hôtel de ville, murs, portes, tours de défense, caserne, autel des héros, entrepôt d'or, grenier, laboratoire, musée, habitat Leaf, portail de guilde, sanctuaire cristal, cœur de cristal, forge, boutique, nurserie + 6 habitats élémentaires habités + village + pets/boss.
- Rendu 3D anime cel-shading : obsidienne/violet/cyan/or/rouge, contours encre, liserés or, bannières, silhouettes/accessoires distincts par bâtiment (canon cristal, portail, dôme trésor, silo, réacteur, télescope, étals, œufs…), suppression murs crème/toits verts médiévaux doux.
- Bâtiments : audit complet. 47 IDs explicites avec pièce unique + fonction unique + action unique ; catalogues moteur couverts (bâtiments, décors, royaume, village, bâtiments 16) ; habitats élémentaires et village différenciés ; aucun `enter_place` générique dans l'UI ; Entrer ouvre l'intérieur propre du bâtiment.
- 5 boutons au clic bâtiment : Améliorer, Entrer, Déplacer, Stocker, Supprimer (placements réels et base synthétique, masquage/position locale persistés).
- Pets : 32 artworks individuels originaux détourés style gacha japonais (encre noire épaisse, cel-shading dur, armures or/noir/violet, écailles, ailes/griffes immenses, auras éclairs/cosmos/flammes/chaînes/engrenages/orbites), plans corporels très différents (phénix, renard 9 queues, tortue forteresse, serpent céleste, scarabée chevalier, golem magma, méduse oracle, lion-griffin, loup mécanique, gardien champignon, papillon de nuit, requin léviathan, centaure squelette, pangolin titan, grue céleste, hydre plante…).
- Évolutions 10 stades : artwork stable par espèce/plan/élément (parenté), transformation nette taille/aspect/teinte de lignée/saturation/cornes encre-or/anneau or/cristal ADN/anneaux ADN/étoiles ; pets 3D stades 0..9 avec armure/ailes/anneaux/cornes/particules croissants.
- UI/fonds : noir/violet/cyan/or/rouge, cadres anguleux japonais, aucun drawRoundRect, Menu Summon Showcase pet énorme, Bataille/Index/Fiche/Œuf/Invocation dominés par pets détourés.

## Vérifications
- Vérificateur layout 24 : 23/23.
- Captures harness fidèles code/layout/assets : Menu, Royaume (géométrie World3DGeometry réelle rendue par RenderWorld24.java + HUD), Bataille, Index, Fiche, Œuf, Invocation, diversité 32, évolutions 1→10. Pas des captures Samsung.
- Tests moteur C++ : ctest 3/3 (avant edits Java finaux ; moteur inchangé en 24.0).
- Debug + Release compilées après tous les edits.
- Porte dex Debug et Release : 754 classes définies / 911 types référencés / 0 classe manquante hors framework / 0 classe R manquante.
- Package com.leafvibe.leaf1game2d, versionCode 240, versionName 24.0.0, label Leaf of Legend, seule permission VIBRATE, ABIs arm64-v8a + armeabi-v7a, zipalign OK, 32 assets pets24 présents, icône 192x192 extraite de l'APK, même certificat d7788b6b…af3c, sauvegarde schéma 17, LeafStudio2D diff vide.
- Release : 25 209 306 octets, SHA-256 23849824ea150dc303327e19cbbd62b183c5ba20e071d09687e672beca276784.
- Debug : 30 149 082 octets, SHA-256 049cece7f57011dc2aafa219211f706ca1435d833138527f60c8a317944554a5.

## Limites honnêtes
- Compilée/testée/inspectée ne prouve ni ouverture, ni rendu, ni fluidité sur le Samsung de Pierre ; son téléphone reste le juge.
- Installer par-dessus la 23.0, sans désinstaller. Capture si Android refuse ou si un écran paraît bizarre.
- Push GitHub PR brouillon #4 non fusionnée : fichiers texte seulement via connecteur ; assets binaires pets24 dans APK/sources/archive.
