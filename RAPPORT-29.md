# Leaf of Legend 29.0.0 — Castle Clash gacha anime complet

Retour Pierre 28.0 : raid à mettre dans le royaume de la personne sans fond
générique, cartes qui attaquent au maximum Castle Clash ; mon royaume sans
géométrique, en 3D ; menu Summon Showcase retrouvé, seulement le distractif
enlevé ; jeux/modes enlevés restaurés ; voir les royaumes des autres et
attaquer ; qualité Yo-kai Watch / Pokémon / Castle Clash / gacha anime ;
évolutions du petit jusqu'à la dernière, chaque évolution un mystère, beau
mais fort, amélioration nourriture/niveaux comme Monster Legends / Dragon
City plutôt que fragments ; fragments pour les races peu connues.

## Ce qui change

- **Menu Summon Showcase attirant et épuré** : événement de la semaine,
  duos Soleil × Lune et Épée × Bouclier (onglets, duo de la semaine marqué),
  taux réels affichés (Commun 34 % / Peu commun 28 % / Rare 20 % /
  Épique 12 % / Légendaire 6 %), invocation ×1 (12 gemmes) et ×10
  (100 gemmes, Épique ou mieux garanti), rails sobres Mon royaume /
  Visiter-Scout / Raid ennemi / Placement et Inventaire / Index-Œufs /
  Élevage / Boutique, deux rangées défilantes avec **tous les modes** :
  Village, Ville, Arène 3v3, Boss vagues, Campagne idle, Monde MMO, Raid,
  Ligues/clan, Combat, Aventure, Route 25 îles, Guilde, Forge, Quêtes,
  Trade, Équipe, Évolutions, Titres, Plus. Aucun effet permanent autour
  des pets.
- **Mon royaume 3D sans aucun cube/forme** : sol 3D compartimenté
  (cours, allées, socles, ombres de contact), bâtiments, tours, habitats,
  murs, héros et pets en **sprites détourés** (background eraser) posés au
  sol et triés en profondeur, caméra orbite/zoom/pan, placement conservé.
  Le chemin Filament délègue au rendu sprites OpenGL (ses matériaux PBR
  précompilés ne portent pas de texture d'albédo) : aucun volume
  géométrique visible dans le royaume.
- **Raid plein écran dans le royaume ennemi réel** : plus de fond
  générique/biome derrière la base ; tablier et plateforme
  compartimentée du défenseur jusqu'aux bords, murs reliés selon la
  disposition, bâtiments/défenses/ressources/héros/pets détourés avec
  barres de vie, **cartes en bas**, déploiement au toucher, pets détourés
  qui avancent et attaquent les bâtiments, projectiles, impacts,
  décombres, destruction %, étoiles, butin, revanche, replay.
- **Visiter / scout / attaquer les autres royaumes** : écran Royaumes,
  mon royaume + bases des autres dresseurs, scout (défenses, ressources,
  butin estimé), visite, attaque directe qui lance le raid sur cette base.
  Dresseurs et royaumes restent simulés hors ligne, jamais de vrais
  humains ni de vrai multijoueur.
- **Évolutions 10 stades mystère** : œuf, bébé, enfant, jeune, adolescent,
  adulte, alpha, ancien, légendaire, transcendant ; taille croissante
  (24 % → 232 %), compétences par stade, futurs stades en **silhouette
  noire « ? »** jusqu'à révélation par **nourriture + niveaux**
  (niveaux 4, 8, 14, 22, 32, 44, 58, 75), jamais par fragments.
  Niveau max porté à 100. Fusion/doublon et formes X/Y/Z par
  nourriture/or/gemmes, plus par fragments.
- **Fragments = races secrètes/peu connues** : l'invocation par fragments
  refuse les races connues communes et débloque les espèces
  exclusives/rares présentées comme races secrètes.

## Vérifications réelles

- Tests moteur C++ : ctest **3/3 passés** (scene, game, dragons ; nouveau
  cas 29.0 évolutions 10 stades / nourriture / fragments races secrètes).
- Vérificateur layout 29 : **40/40**.
- Debug et Release compilées (route manuelle prouvée).
- Porte dex Debug **et** Release : 882 classes définies, 1053 types
  référencés, **0 classe manquante hors framework, 0 classe R manquante**.
- Package `com.leafvibe.leaf1game2d`, versionCode 290, versionName 29.0.0,
  label Leaf of Legend, seule permission VIBRATE, ABIs arm64-v8a +
  armeabi-v7a, zipalign OK.
- Même certificat que la 28.0 (`d7788b6b…d01af3c`) : installation par-dessus
  sans désinstaller, sauvegarde **schéma 17** inchangée.
- Icône dragon noir + œuf magique extraite de l'APK finale et vérifiée
  visuellement. LeafStudio2D (`studio/`, `games/`) identique à la 28.0.
- Release : 98 955 765 octets, SHA-256
  `c1f458ce9968c0238e2b6a61d326a333467027d6564eb47dd14e0ddef7cdd537`.
- Debug : 103 907 829 octets, SHA-256
  `b8b3c6c488b9d47219ef3c88aa1fdabf89c6a8db90840bf0b0facf66520f86e1`.

## Limites honnêtes

- Aperçus assemblés depuis les assets réels détourés, **pas des captures
  Samsung** : compilée/testée/inspectée ne prouve ni l'ouverture, ni le
  rendu, ni la fluidité sur le téléphone de Pierre. Son Samsung reste le
  juge ; capture d'écran si Android refuse ou si un écran paraît bizarre.
- Aucun asset, nom ou musique copié de Castle Clash, Pokémon, Yo-kai
  Watch, Monster Legends ou Dragon City : mécaniques inspirées, contenu
  original.
