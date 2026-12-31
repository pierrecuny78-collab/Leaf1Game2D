# Leaf of Legend 19.0 — plus de pets, graphisme aligné

## Demande
Encore plus de pets visualisables et graphisme du jeu au niveau de la visualisation des pets, gratuit/indépendant/durable, sans Godot/compte/paiement.

## 16 lignées x 5 stades = 80 formes
Pyrofang, Umbrastinger, Hydroserpent, Terratortoise, Voltwing, Luxlantern, Kryscrab, Lunafox, Pyroape, Solfin, Rubyspider, Sylstag, Umbrashark, Lunadragon, Terragolem, Leafwyvern.
- 4 planches concept originales générées par nous, parenté lisible bébé -> jeune -> adulte -> alpha -> légendaire, compétences par stade dans le manifeste.
- 80 GLB intégrés dans l'APK (assets/models/lineages), plans corporels différenciés, textures procédurales écailles/fourrure/carapace/plumes/cristal/roche, matériaux PBR, glow élémentaire, anneau d'aura dès le stade 3, échelles 0,45/0,70/1,00/1,35/1,80.
- 295 301 triangles au total pour les 80 modèles; galerie royaume: 16 représentants GLB chargés par Filament gltfio, animés (balancement/rotation douce, désactivé en mode calme), échec isolé par modèle, repli procédural.

## TRELLIS.2 (gratuit) — nouvelle tentative 31 décembre 2026
Schéma public microsoft/TRELLIS.2 lu, upload anonyme du concept Leafwyvern adulte réussi (200), puis coupure proxy sur /start_session et, en retentative, sur /preprocess_image. Aucun compte créé, aucun paiement, aucun contournement quota/file.
Compteurs honnêtes: modèles IA 3D obtenus = 0; GLB procéduraux sculptés/texturés NON-IA = 80, étiquetés ai_generated:false, trellis_ready:true, remplaçables 1 par 1 par les GLB TRELLIS.2 quand la démo répondra ou avec un GPU 24 Go.

## Graphisme jeu aligné sur les concepts
- Terrain relief: herbe variée, sable/plage, roche altitude, neige sommets, place centrale émeraude/or avec médaillon doré et gemmes.
- Eau: anneaux, écume au rivage, reflets clairs animés.
- Ciel: bleu plus lumineux, nuages volumiques, soleil, îles flottantes avec arbres/cristaux, lucioles dorées et vertes.
- Végétation: arbres à feuillage multi-sphères, branches, fruits dorés, fleurs, rochers mousse/cristaux.
- Bâtiments/habitats: colombages bois, tuiles dorées, cheminée et fumée, lanternes lumineuses, jardinières fleuries, plantes d'habitat.
- Rendu Filament: ACES tone mapping, exposition/contraste/vibrance/saturation, MSAA 4x, résolution dynamique, bloom renforcé, fog, AO, FXAA, IBL, soleil ombres.
- UI/cartes/boutons: double bordure dorée et gemmes d'angle, direction émeraude/or.
- Qualité réglable Auto/Calme/Équilibré/Élevé, budgets triangles tenus, zéro rebuild au geste/zoom, repli OpenGL/Canvas.

## Vérifications
- World3DTest: budgets Q0 23 770/24 000, Q1 33 788/34 000, Q2 46 962/48 000.
- verify_layout_19: 14/14.
- 80/80 GLB validés (magic, JSON, accesseurs, matériaux, images).
- Debug et Release compilées; porte dex Debug+Release: 747 définies, 899 référencées, 0 manquante hors framework, 0 R manquante.
- Package com.leafvibe.leaf1game2d, versionCode 190, versionName 19.0.0, label Leaf of Legend, icône présente, seule permission VIBRATE, ABIs arm64-v8a + armeabi-v7a, zipalign OK, même certificat que la 17.0 (d7788b6b...af3c), sauvegarde schéma 17 inchangée, LeafStudio2D identique.
- Release 14 833 824 octets, SHA-256 8814770d8a8f5c557f2d46fbac02e4c719480bac04b39c7d3a6b61915722456d.
- Compilée/inspectée ne prouve ni ouverture, ni rendu, ni fluidité sur le Samsung de Pierre: test téléphone requis, installation par-dessus sans désinstaller.

## Limites honnêtes
- Les 80 GLB sont procéduraux sculptés/texturés, pas des modèles IA photoréalistes sculptés à la main; pas de squelette/animation par os (animation par transform + parties shader du monde procédural).
- Les 2 000 pets du jeu gardent leurs formes procédurales 17.0; les 16 lignées GLB sont la vitrine/pack de référence remplaçable par TRELLIS.2.
