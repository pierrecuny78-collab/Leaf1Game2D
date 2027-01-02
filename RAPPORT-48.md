# Leaf of Legend 48.0.0 — pets au niveau, récolte clignotante, boutique unique, ses pets partout

Demande de Pierre (2 janvier 2027, 02 h 47) : « tu a mis du niveau,
il reste les pets aussi à faire », bouton qui clignote sur le
bâtiment quand il faut récolter au maximum de la capacité, pas
« je ne sais pas combien de boutique », utiliser les pets de son
inventaire pour tous les jeux, intégrer le plus de fonctionnalités,
gameplay et graphismes. Mécaniques seulement : aucun asset, nom ou
musique copié. Adversaires/guilde/marché simulés hors ligne, aucun
achat réel.

## Ce qui change visiblement

### Pets au même niveau que les bâtiments 47
- 16 plans 3D détaillés au sol partout : œil anime complet (blanc,
  iris élément, pupille, reflet, paupière), bouche, joues, ventre,
  marques déterministes par seed (4 familles × 4 couleurs = 16
  combinaisons), emblème d'élément au front (10 formes), griffes,
  queue articulée en segments, ailes membraneuses festonnées à
  doigts-nervures, shards fourrure/plumes/écailles, shiny conservé.
- Accessoires par stade : 0 rien (bébé simple, pas trop Pokémon),
  collier+clochette, gemme, accessoire de tête, cristaux du dos,
  armure/couverture, épaulières, orbes orbitaux, couronne+cape+halo,
  chaîne+pendentif+étincelles au stade 9 gacha maximal.
- Animations : marche/idle (swing, bob, respiration, oreilles),
  sommeil (yeux fermés, Z flottants), joie (sauts, cœurs), vol avec
  ombre au sol. Budgets mesurés exhaustifs : q0 max 474 tris,
  q1 max 936, q2 max 1 204 ; zéro sommet sous le sol.
- Honnête : procédural original sans rig articulé, animation
  racine/géométrie ; aucun vrai modèle IA 3D des 20 000 formes.

### Bouton de récolte clignotant au maximum
- Badge « 🪙 Récolter +montant » projeté sur l'habitat/bâtiment
  producteur uniquement quand banque >= capacité, pulsation ~1 Hz
  (mode calme : pulsation lente et douce), suit la caméra, priorité
  tactile, récolte directe au toucher sans ouvrir la fiche, effet
  « +X 🪙 » qui monte, badge qui disparaît.
- Jauges de remplissage banque/capacité, production/min et /heure,
  « plein dans ~X min » exacts (formule moteur complète : île, tour,
  météo, deck). Compteur global « X récolte(s) pleine(s) — Tout
  récolter » dès 1 pleine ; même signal PLEIN pulsant dans liste et
  fiche ; classement top 4 production des habitats.
- Moteur : récolte transactionnelle (double toucher = gain 0 la
  2e fois), tout récolter ne prend que les pleins, plafond hors
  ligne exact à la capacité, amélioration d'un habitat plein sans
  perte, re-remplissage au temps annoncé (testé).

### Une seule boutique
- Avant : 20 portes/sections (boutique royaume, boutique d'œufs,
  magasin royaume, guilde, cartes, marché/échange, HUD…). Après :
  1 seule boutique, 7 onglets Œufs / Nourriture / Objets /
  Bâtiments / Décor / Cosmétiques / Échange (simulé). Les 25
  raccourcis mènent à la même boutique au bon onglet ; aucune
  fonction d'achat perdue, aucun achat réel. Menu borné inchangé
  (14 boutons + nav), recherche indexe boutique et onglets.

### Ses pets d'inventaire pour tous les jeux
- Équipes par jeu (raid 8, arène/combat/mini-jeux 6, expédition 4)
  choisies dans le sélecteur de ses pets possédés, validées par le
  moteur (id non possédé refusé et nommé), jamais de pet générique,
  de boutique ou aléatoire imposé ; emplacements libres explicites
  si inventaire insuffisant.
- Play32 : ses vrais pets (nom, sprite exact, niveau/stade) dans
  campagne, boss, capture, mémoire, course, deck, auto-battler et
  compagnon nommé dans les 16 jeux sans pet joueur visible.
  Arena27 : 6 cartes = son équipe arène exacte, fini le modulo.
  Raid/combat branchés sur les équipes choisies. Inventaire : tris
  puissance/production, « Utilisé dans : … » sur la fiche.

### Encore plus
- Expéditions : envoyer 1-4 de ses pets 1/4/8 h, récompense or +
  nourriture calculée sur leur puissance réelle, minuteur, récolte
  pulsant au retour ; les pets restent jouables partout, une seule
  expédition à la fois.
- Météo du jour à bonus réel : +10 % production pour 2 éléments,
  rotation soleil/pluie/neige/brume/nuit étoilée, affichée dans le
  royaume. Défis/difficultés/modificateurs/records 47 conservés.
  Routes UI 51 → 52, recherche et barre rapide conservées.

## Vérifications
- Modèles : 39 350 contrôles, 0 échec (ancrage, budgets, hash
  distincts, déterminisme seed, sommeil/joie).
- Moteur [v48] : 173 assertions, 6 cas verts ; [v47] 174 vertes ;
  économie/habitats anciens 72 vertes. Suite complète non lancée
  (61 cas, > 15 min sur ce VM) : non gonflé.
- Layout 48 : 24/24 ; compilation Java exit 0.
- Sauvegarde schéma 17 + bloc additif v48 tolérant par champ :
  migration 47 sans perte, v48 corrompu = défauts sans perte,
  round-trip testés.
- Debug (62 197 304 octets) et Release (56 430 136 octets)
  compilées réellement ; porte dex fichiers finaux : 1 240 classes
  définies, 1 417 référencées, 0 manquante hors framework,
  0 R manquante, les deux variantes.
- Package com.leafvibe.leaf1game2d, versionCode 480, label et icône
  vérifiés dans l'APK, même certificat que la 47
  (d7788b6b…d01af3c) : installation par-dessus sans désinstaller.
- studio/ (LeafStudio2D) et games/ : diff vide prouvé vs 47.
- Aperçus : rendus logiciels des modèles, pas captures Samsung.

## Limites honnêtes
- Procédural sans rig ; yeux/motifs en disques plats lisibles de
  face, fins de profil ; q0 silhouette sans micro-détail.
- Badge récolte projeté, boutique unique et compagnon Play32 à
  valider visuellement sur le Samsung de Pierre.
- Onglet Cosmétiques : personnalisation réelle seulement, pas de
  catalogue d'articles inventé.
- Constat conservé de la 47 : la production crédite aussi l'or en
  continu en plus de la bulle à récolter ; enlever ce double crédit
  rendrait le jeu plus pauvre, à décider avec Pierre.
- Simulés hors ligne : adversaires, guilde, marché, MMO 4D.
- Compilée/inspectée ne prouve pas l'ouverture sur son Samsung :
  son téléphone reste le juge. Installer par-dessus, ne pas
  désinstaller, capture d'écran si Android refuse ou écran bizarre.
