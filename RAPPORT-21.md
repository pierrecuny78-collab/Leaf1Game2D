# Leaf of Legend 21.0 — pets gacha animés en temps réel

## Demande
Pets beaucoup plus animés que design IA fixe (dragons cosmique/armure/engrenages/soleil-lune/abyssal), partout dans le jeu, sans Godot, gratuit/indépendant, aucun asset copié.

## Animation artworks (Menu bannière, cartes, index, inventaire, élevage, combat, royaume, habitats, capture, évolution, invocation)
- Déformation mesh 2D temps réel (Canvas.drawBitmapMesh) avec squelette procédural par zones : ailes haut-côtés (battement), tête haut-centre (regard/balancement), crinière/fourrure en bandes ondulantes, queue bas-côtés, respiration centre, flottement, inclinaison, squash victoire, charge attaque, shake blessure.
- Couches parallaxe (copie aura décalée), ombre de contact respirante, aura élémentaire pulsante, anneau orbital, engrenages (métal/stades avancés), planètes + chaîne orbitale (esprit/cosmos/stades élevés), particules par élément (flammes, bulles, feuilles, éclairs, cristaux, orbes), balayage holographique.
- Bannière Summon Showcase animée par le même moteur (plus d'image fixe).
- Cinématiques : invocation (voile, rayons, anneaux, entrée élastique, flash), évolution (pilier de lumière morphose), capture (anneaux qui se referment), combat (projectile, traînée, impact, flash, éclats), récompense/éclosion conservées.
- Templates par élément/plan/stade dans animation-templates-2000x10.json (2000 lignées x 10 stades, intensité croissante, poses, FX, nœuds GLB nommés).

## GLB royaume
- Racine : respiration squash différentiel, flottement, yaw regard, pitch, roulis ailes.
- Si GLB riggé : Animator gltfio officiel + updateBoneMatrices.
- Sinon nœuds nommés wing/aile, tail/queue, head/tête, jaw/mâchoire, leg/patte animés procéduralement (base transform conservée).
- Limite honnête : les 80 GLB actuels sont mono-mesh sans squelette ni nœuds nommés ; leur animation est racine expressive, pas articulation interne. Les futurs GLB TRELLIS/riggés utiliseront Animator/nœuds.

## Fluidité
- Cadence selon qualité : Calme statique/1s, basse 125ms mesh 6x6, équilibrée 50ms mesh 9x9, élevée/auto 33ms mesh 12x12 ; particules bornées 5/9/14.
- Pause hors écran (onPause/activityResumed, vue invisible) ; aucun rebuild monde sous le doigt.
- Sauvegarde schéma 17 inchangée, package/certificat inchangés, LeafStudio2D intact.
- Compilée/testée/inspectée ne prouve ni ouverture ni fluidité Samsung ; installer par-dessus sans désinstaller, capture si bizarre.

## Tout le jeu en anime (précision Pierre)
- Direction gacha anime fantasy étendue à TOUS les écrans (chargement, Menu Summon, Royaume, monde ouvert, habitats, bâtiments, intérieurs, bataille, campagne, arène, boss, guilde, élevage, index, inventaire, trade, magasin, forge, quêtes, cartes, UI, transitions) : fond painterly saturé par écran, artwork IA original en parallaxe derrière l'UI, ciel/soleil-lune, nuages, étoiles/particules montantes, montagnes cel-shading à contours sombres, eau/brume ondulante, cartes/boutons à contour cel-shading + liseré or. Aucun fond plat/géométrique restant comme fond d'écran.

## Retour test 20.0 intégré
- Clic carte Index = fiche pet plein écran : artwork animé occupant la majorité de l'écran (60x36 unités), nom, titres, rareté, élément, stade, stats, compétences, arbre 10 évolutions cliquable stade par stade, Précédent/Suivant dans la liste filtrée, Retour liste à la position exacte (scroll conservé). Pareil inventaire (hors sélection multi), équipe, parents élevage, cartes trade (bouton Trader garde l'action).
- Royaume : 3 pets de l'équipe grands et animés sur la place (clic = fiche plein écran), GLB galerie agrandis (échelle 1,6), pets d'habitats 3D agrandis (échelle 2,0, boss 3,2) : plus de miniatures/aura seule.
- Menu : rangée de boutons doublons du bas supprimée (Royaume/Œufs/Combat déjà dans la barre UI) ; barre du bas exacte Menu / Royaume / Œufs(Index) / Combat ; accès uniques Inventaire/Élevage/Boutique dans la colonne de droite ; bannière agrandie.

## Vérifications 21.0 finale
- Vérificateur layout 21 : 16/16.
- Debug + Release compilées ; porte dex sur les deux APK finales : 746 définies / 901 référencées / 0 classe manquante hors framework / 0 classe R manquante.
- Release : 16 292 902 octets, versionCode 210, versionName 21.0.0, package com.leafvibe.leaf1game2d, label Leaf of Legend, icône vérifiée dans l'APK, seule permission VIBRATE, ABIs arm64-v8a + armeabi-v7a, zipalign OK.
- SHA-256 Release : ff395c29a45f56b5212fbcdc2b1e1377ae9b322a79b8d4d3915c2a90736b4848
- Certificat identique à la 20.0 : d7788b6b02450a2e9bedae11406573b87b3e907001987e50e19f4b649d01af3c (installation par-dessus, sauvegarde schéma 17 conservée).
