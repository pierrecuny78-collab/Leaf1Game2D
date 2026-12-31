# Leaf of Legend 28.0.0 — clarté anime Castle Clash

Retour Pierre sur la 27.0 : « on commence a avoir quelque chose mais c'est
toujours pas anime », effets inutiles autour des pets, voir son royaume et
ceux des autres, utiliser ses cartes pour voir les pets attaquer
(background eraser au déploiement), même jeu que Castle Clash, enlever les
formes, Menu trop chargé d'effets, duel royaume ennemi comme dans ses liens.

## Changements

- **Menu épuré** : fond peint lisible, un seul grand pet événement détouré
  sans effet autour, profil/ressources en haut, quatre grands accès espacés
  (Mon royaume, Visiter les royaumes, Raid ennemi, Invocation ×10) et une
  petite rangée secondaire Arène/Boss/Inventaire. Tuiles de modes retirées.
- **Pets propres** : `drawPetFx` neutralisé (plus d'aura, particules,
  orbites, engrenages, chaînes), parallaxe et balayage holographique
  retirés, cornes/anneaux géométriques de stade retirés, cristal/anneaux
  ADN retirés. Animations du corps seulement (respiration, ailes, tête,
  queue, attaque, ombre de contact). Assets vérifiés transparents
  (RGBA, alpha 0) : pets24, pets_hd, buildings, cards ; affichage contain
  sans cadre doré autour des sprites détourés.
- **Fonds calmes** : plus de lignes de vitesse, éclats, engrenages ni
  chaînes orbitaux ; image peinte fixe. Écrans modes sans bannière chargée.
- **Mon royaume / Visiter les royaumes** : nouvel écran Royaumes, carte de
  son royaume avec entrée 3D, liste de 8 bases d'autres dresseurs
  (bâtiment + pet gardien détourés, niveau, guilde, murs, tours, héros,
  pets, butin), bouton Visiter, scout de la base (biome, 8 bâtiments
  détourés au sol, 3 pets gardiens), Attaquer ce royaume.
- **Raid Castle Clash en sprites détourés** : bâtiments et pets ne sont
  plus des volumes OpenGL géométriques ; sol en grandes zones lisibles
  (plus de damier), bâtiments détourés posés au sol triés par profondeur
  avec barres de vie et noms, pets détourés déployés depuis les cartes du
  bas qui avancent et attaquent les bâtiments, projectiles, anneaux
  d'impact, destruction, butin, étoiles. Repli Canvas identique en sprites.
- **Arène cartes en sprites** : tours, unités et cartes dessinées avec les
  assets détourés (repli géométrique seulement si sprite absent).
- Boss/campagne/combat épurés (titres simples, pas d'effet superposé).

## Invariants

- Package `com.leafvibe.leaf1game2d`, sauvegarde schéma 17 inchangée,
  même certificat, navigation basse Menu / Royaume / Œufs (Index) / Combat,
  LeafStudio2D intact, bots/royaumes simulés hors ligne.
- Installer par-dessus la 27.0, sans désinstaller.

## Vérifications

- Vérificateur layout 28 : 21/21.
- Tests moteur C++ : ctest 3/3.
- Debug et Release compilées par la route manuelle prouvée.
- Porte dex Debug et Release : 0 classe manquante hors framework,
  0 classe R manquante (voir chiffres dans l'archive du coffre).
- Aperçus assemblés depuis les assets réels détourés, pas des captures
  Samsung : compilée/testée/inspectée ne prouve pas l'ouverture ni la
  fluidité sur le téléphone de Pierre.
