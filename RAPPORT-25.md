# Leaf of Legend 25.0.0 — 31 décembre 2026

Extension majeure demandée par Pierre : plus de fonctionnalités, gameplay, graphisme et simulation, environ 100 Mo utiles sans remplissage, jouer des cartes et les déployer dans des royaumes ennemis pour gagner un butin, inspiration originale Castle Clash / Clash of Lords / Clash of Lords 2 (aucun asset, nom, logo ni musique copié).

## Fait
- Raid 3D temps réel : choix de cible mondial/guilde/revanche, reconnaissance de la base ennemie (biome, disposition, murs, tours, ressources, héros, pets, défense, butin, bouclier), 4 biomes japonais gacha.
- Base ennemie en vraie 3D OpenGL ES : citadelle, murs selon 4 dispositions, tours qui tirent de vrais projectiles, coffre d'or, mine de gemmes, fragments d'œufs, habitats/nids, autel des héros, laboratoire, portail de guilde, défenseurs héros/pets qui sortent et combattent.
- Deck de 16 cartes : 2 héros avec ultimes, pets, troupes, siège, 8 sorts de zone ; 4 decks, main de 8 cartes + prochaine, rotation du deck, coût en mana/élixir, régénération accélérée en fin de raid, déploiement au toucher dans la zone cyan (sorts partout sur la base), amélioration des cartes.
- Unités qui avancent, ciblent (défenseurs puis bâtiments, siège évite les murs), attaquent, projectiles, effets, barres de vie, animations ailes/pattes/queue/cristal, caméra orbite 1 doigt, pince zoom, 2 doigts pan, pause, vitesse x1/x2, retraite.
- Destruction %, étoiles, minuteur 3 minutes, victoire/défaite, butin or/gemmes/fragments/cartes/œuf, ligue, trophées, bouclier 4 h, revanche, replay et journal persistants.
- Simulations hors ligne évolutives : royaumes, guildes, classement mondial, avance +1/+7 jours, guerre de guilde via portée guilde, boss/tournois existants reliés. Aucun vrai joueur attaqué, aucun vrai multijoueur.
- Pack d'assets utiles `raid25` : 4 biomes 2048×1152, 16 cartes, 12 bâtiments, 16 effets, 32 pets HD, 4 musiques originales synthétisées en boucles, 8 bruitages originaux, manifest avec usages et chargement progressif. Chargement échantillonné, cache borné, préchargement biome + main.
- Style japonais gacha conservé, vraie 3D Royaume conservée, bâtiments uniques conservés, navigation basse exacte Menu/Royaume/Œufs (Index)/Combat, sauvegarde schéma 17 avec champs v25, package et certificat inchangés, LeafStudio2D intact, repli Canvas du raid si OpenGL indisponible, démarrage sûr conservé.

## Vérifications
- Vérificateur layout 25 : 26/26.
- Aperçus raid assemblés depuis les assets réels : cibles/deck, raid 3D, victoire/butin. Pas des captures Samsung.
- Tests moteur C++ : ctest 3/3, 32 cas / 72 213 assertions, tous verts (nouveau cas 25.0 raid/butin/replay/simulation/sauvegarde/champs corrompus).
- Debug et Release compilées après tous les edits code/assets.
- Porte dex Debug et Release : 789 classes définies / 957 types référencés / 0 classe manquante hors framework / 0 classe R manquante.
- Package com.leafvibe.leaf1game2d, versionCode 250, versionName 25.0.0, label Leaf of Legend, seule permission VIBRATE, ABIs arm64-v8a + armeabi-v7a, zipalign OK, 93 fichiers assets raid25 + 32 pets24 + 80 GLB dans l'APK, icône 192×192 extraite et vérifiée visuellement, même certificat d7788b6b…af3c, sauvegarde schéma 17, LeafStudio2D diff vide.
- Release : 98 914 805 octets (environ 98,9 Mo), SHA-256 c7b13be99e8da61870a85123e1c71a124ee78ba60e25808c2ce3b9509a2e63a0.
- Debug : 103 870 965 octets, SHA-256 91932a5c53eace6084aad05eb82d8074c38c79ac947be6b85d162b302f19ec26.
- Pack raid25 : 74 538 625 octets, 92 assets + manifest (4 biomes, 16 cartes, 12 bâtiments, 16 effets, 32 pets HD, 4 musiques, 8 bruitages).

## Limites honnêtes
- Compilée/testée/inspectée ne prouve ni ouverture, ni rendu, ni fluidité sur le Samsung de Pierre ; son téléphone reste le juge.
- Installer par-dessus la 24.0, sans désinstaller. Capture si Android refuse ou si un écran paraît bizarre.
- Push GitHub PR brouillon #4 non fusionnée : fichiers texte seulement via connecteur ; assets binaires raid25 dans APK/sources/archive.
