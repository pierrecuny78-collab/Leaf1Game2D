# Leaf of Legend 27.0.0 — royaume 3D anime joyeux, arène cartes, clan

## Pourquoi
Pierre : royaume en 3D, reprendre les informations des vidéos, intégrer le maximum de choses variées, pas d'images trop claires/plates, jeu pas assez anime et trop sérieux. La 27.0 densifie la première vue du royaume, ajoute une arène à cartes jouable, une guerre de clan et une fiche défense détaillée.

## Sources d'inspiration (codes seulement, aucun asset copié)
Images de Pierre : base dense murs/défenses/ressources/héros/décorations Attack/Shop ; arène cartes voies/ponts/tours/élixir/prochaine carte/minuteur ; victoire couronnes/coffre/or/bonus/rejouer ; guerre clan carte/étoiles/scout/replay ; fiches amélioration défense PV/DPS/zone/cibles/vitesse/portée/coût/temps/marteau ; pets gacha engrenages/éclairs/cosmos/armures.
Vidéos YouTube transmises, citées par leur seul code : `Szoqnl0h4S0`, `FPp2fE1JbYs`, `nuwub1iVNcI`, `_QKR7uap4z8`, `76Pv37e02dc`, `6oOT6s0ec7k`, `89JzEFlh9OY`, `DvLqjeTnaCw`, `oR00OruG8tQ`, `5JxUnuRanIo`, `olm7MsCWbaQ`. Accès public : premières tentatives de lecture reçues en **429** (trop de requêtes), non contourné ; aucun titre/image/son/asset repris, seules des mécaniques génériques inspirent le code Leaf original.

## Nouveautés
- **Royaume 3D première vue dense coloré anime joyeux cel** : murs à compartiments créneaux/bannières/tourelles/portes-portails, défenses variées, ressources, héros/habitants/gardes/marchands/enfants, mini-pets/oiseaux, fontaines arc-en-ciel, portails, statues, habitats, décorations, arbres, fleurs, lanternes, guirlandes, expressions/animations. Caméra orbite/zoom/pan, placement, bâtiments uniques et fiche détaillée conservés. HUD : ATTACK ! / SHOP / Arène cartes / Guerre clan / Raid ennemi / Manipuler. Triangles statiques mesurés en baisse malgré la densité (LOD) : 19 835 / 25 758 / 33 391 selon qualité.
- **Arène cartes jouable** (`Arena27`, écran 34) : voies, ponts, rivière, tours princesses + roi, élixir (double en fin), main de 4 cartes + prochaine, minuteur 3 min, mort subite, déploiement au toucher, unités pets/héros/sorts, IA simulée hors ligne, couronnes, victoire/défaite avec coffre/or/bonus/trophées, récupérer une fois, rejouer.
- **Guerre de clan** (écran 35) : carte, nœuds, étoiles, attaques restantes, scout (modale), attaquer (arène contre le nœud), replay (modale).
- **Fiche défense** (écran 36, bouton Fiche au clic bâtiment 3D) : niveau, PV, DPS, dégâts de zone, cibles sol/air, vitesse, portée, coût, temps, Améliorer et Marteau Leaf reliés à l'amélioration réelle du bâtiment.
- Menu 27.0 et Combat 27.0 annoncent royaume anime + arène cartes + clan ; accès directs depuis Menu, Combat et Royaume, aucun mode caché.

## Conservation
- Même package `com.leafvibe.leaf1game2d`, même certificat `d7788b6b…af3c`, sauvegarde schéma 17 inchangée (engine identique à la 26.0), installation par-dessus sans désinstaller.
- Navigation basse exacte : Menu / Royaume / Œufs (Index) / Combat.
- Bots, IA, clan, scout et replay simulés hors ligne ; aucun vrai multijoueur. LeafStudio2D et Leaf2Games2D intacts (diff vide vs 26.0).

## Vérifications réelles
- Vérificateur layout 27 : **50/50**.
- Tests moteur C++ : **ctest 3/3 réussis** (scene, game, dragons).
- Debug compilée : **103 916 021 octets**, SHA-256 `8242a11fd6edd02c2d6480e955d6525f64ac420070cc1e49f1483e5839c3e011`.
- Release compilée : **98 963 957 octets** (environ 98,9 Mo), SHA-256 `b827ae0d10e2eb666b2bd516ee5205c83d114a10bb774d2902f57584fa4bd75f`.
- Porte dex Debug et Release : **832 classes définies / 1002 types référencés / 0 classe manquante hors framework / 0 classe R manquante**.
- Package `com.leafvibe.leaf1game2d`, versionCode 270, versionName 27.0.0, label Leaf of Legend, seule permission VIBRATE, ABIs arm64-v8a + armeabi-v7a, zipalign OK.
- APK : fichiers raid25, 32 pets24, 80 GLB, librairies Filament/gltfio.
- Icône 192×192 extraite de l'APK finale et vérifiée : dragon noir autour de l'œuf magique.
- Aperçus assemblés depuis les assets réels et la géométrie 3D réelle rastérisée hors ligne ; ce ne sont pas des captures Samsung. Compilée/testée/inspectée ne prouve ni ouverture, ni rendu, ni fluidité sur le Samsung de Pierre ; son test reste le juge.
