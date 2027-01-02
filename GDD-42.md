# Leaf of Legend — Game Design Document hybride 42.0

## 1. Concept central

**Nom : Leaf of Legend — Sanctuaire des Tribus.**

Le joueur est le Gardien d'un sanctuaire flottant où les esprits des forêts, les
dieux anciens et les chevaliers des royaumes brisés coexistent. Une ancienne
Fracture a séparé les **Tribus** des créatures : chacune garde un fragment du
cœur du monde. Le joueur ne les « possède » pas par la force : il les rencontre,
gagne leur amitié, les invite dans son sanctuaire, puis les guide en escouade
contre les bastions corrompus qui veulent refermer les portails.

**Artefact du joueur : le Grimoire-Radar Leaf.** C'est à la fois un deck de
cartes tactiques, un grimoire d'évolution et un radar d'esprits cachés. Il
révèle les rencontres, conserve les liens de tribu, déclenche les ultimes et
pose les cartes Magie/Piège en combat.

Le jeu fusionne des mécaniques générales de collection, capture, invocation,
stratégie de base et cartes tactiques, sans copier les licences, noms,
personnages, musiques ou assets des jeux de référence.

## 2. Les cinq piliers

### Pilier 1 — Collection, capture-amitié et invocation

- **Capture-amitié sur le terrain** : le radar révèle un esprit caché. Le
  joueur l'approche, lui offre de la nourriture ou réussit un mini-jeu simple,
  puis remplit sa jauge d'amitié. La chance est affichée avant l'action et un
  échec ne fait jamais perdre un pet.
- **Invocation par portail** : réservée surtout aux entités légendaires et aux
  vedettes de saison. Taux affichés, pitié visible, garantie après un nombre
  fixe d'essais et fragments de consolation.
- **Évolution spectaculaire** : le GDD de référence décrit trois grandes phases
  (Bébé/Esprit → Guerrier/Bête → Divinité/Dragon cosmique). Dans Leaf of Legend,
  ces phases sont découpées en paliers plus fins déjà présents : simple au début,
  de plus en plus détaillé, jusqu'au gacha anime maximal. L'évolution ordinaire
  reste nourrir → niveau → évolution immédiate, sans fragments.
- **Éveil** : étoiles, auras, équipements runiques et titres attrayants donnent
  des effets réels et une valeur d'échange, sans effacer l'identité du pet.

### Pilier 2 — Tribus, éléments et synergies

Chaque créature appartient à une **Tribu** (Mystique, Guerrier, Ancien, Ombre,
Céleste, Sauvage…) et à un **Élément** (Feu, Eau, Nature, Terre, Foudre, Glace,
Lumière, Ombre, Métal, Esprit ; le Cosmos est l'élément signature des formes
transcendantes).

- **Lien de Tribu** : deux pets de la même tribu côte à côte dans l'escouade de
  6 activent un bonus passif visible avant le combat.
- **Réaction élémentaire** : deux éléments compatibles déclenchent une fusion
  temporaire (ex. Glace + Nature = Ronces de givre ; Feu + Ombre = Braise
  maudite ; Lumière + Feu = Aube solaire).
- Les synergies sont calculées par le moteur, affichées en clair et ne dépendent
  jamais d'un achat.

### Pilier 3 — Combat hybride escouade + cartes

- Escouade de **6 pets possédés**, choisis par le joueur. Attaque de base et
  déplacement automatiques, contrôle tactique au joueur.
- **Jauge d'énergie partagée** : elle se remplit par les actions de l'escouade.
  Le joueur déclenche manuellement l'ultime du pet de front.
- **Main de 3 cartes** en bas de l'écran, toujours visible avec l'action :
  cartes **Magie** (soin, énergie, bannière, fusion, renfort) et cartes
  **Piège** posées à l'avance (bouclier miroir, ronces, silence, contre-spirale,
  gardien de pierre) pour contrer l'ultime ennemi.
- **Une seule vue fixe** : action, escouade, énergie, ultimes et cartes visibles
  ensemble, sans basculer haut/bas. C'est la correction demandée après la 41.

### Pilier 4 — Sanctuaire / bastion vivant

Le sanctuaire flottant se développe, mais **seuls les bâtiments placés par le
joueur** apparaissent dans son royaume. Les pets capturés travaillent :

- forge runique : équipements et runes ;
- mine d'énergie spirituelle : orbes et fragments ;
- tours de défense : défense réelle du royaume ;
- habitats : production et pets visibles qui se baladent ;
- portail : invocation et expéditions.

Assigner un pet à un bâtiment donne le bonus passif de son archétype et renforce
la défense contre les raids simulés hors ligne.

### Pilier 5 — Expédition radar et rencontres cachées

Le Grimoire-Radar scanne les zones : esprits invisibles, sceaux anciens à
résoudre, boss géants en coopération simulée hors ligne (dresseurs visibles mais
jamais présentés comme de vrais humains). Chaque scan coûte peu, affiche la
chance de rencontre et nourrit la boucle de capture gratuite.

## 3. Boucle de gameplay complète

1. **Sanctuaire** : récolter, assigner les pets aux bâtiments, placer/améliorer.
2. **Radar** : scanner, découvrir un esprit caché, résoudre un sceau.
3. **Amitié** : approcher, offrir, mini-jeu, capture sans perte en cas d'échec.
4. **Portail** : invocation optionnelle des légendaires, taux et pitié affichés.
5. **Équipe** : choisir 6 pets possédés, vérifier tribus, éléments et synergies.
6. **Combat / raid** : escouade automatique, ultimes manuels, 3 cartes tactiques.
7. **Récompenses** : nourriture, or, gemmes gagnables, fragments, titres.
8. **Évolution** : nourrir les pets, monter leur niveau, cinématique plein écran.
9. Retour au sanctuaire : nouveaux bâtiments, défense plus forte, nouvelles zones.

## 4. Roster emblématique — 6 archétypes originaux

### 1. Tonacatl, le Golem des Runes d'Or — Tank / Terre
- Tribu : Ancien.
- Stades : Galet éveillé → Gardien aztèque de pierre → Titan solaire runique.
- Ultime : **Jugement du Calendrier** — mur de pierre dorée, étourdit la ligne
  avant et donne un bouclier à toute l'escouade.
- Bâtiment : mine d'énergie spirituelle, +production et +défense des murs.

### 2. Rosegivre, la Dragonne des Ronces — Contrôle / Glace-Plante
- Tribu : Mystique.
- Stades : Bourgeon de givre → Serpent de roses glacées → Reine des ronces
  écarlates.
- Ultime : **Jardin de Givre Écarlate** — ronces gelées qui immobilisent et
  drainent les ennemis.
- Bâtiment : serre/habitat Nature, +nourriture et soin des pets blessés.

### 3. Vesperion, le Chevalier de la Braise Maudite — DPS mêlée / Ombre-Feu
- Tribu : Guerrier.
- Stades : Écuyer cendreux → Chevalier sombre → Seigneur de la lame flamboyante.
- Ultime : **Sentence de Vesper** — charge en ligne, brûlure maudite et exécution
  des ennemis affaiblis.
- Bâtiment : forge runique, +équipements et dégâts des défenseurs.

### 4. Nebulith, le Dragon des Planètes — Mage / Cosmos
- Tribu : Céleste.
- Stades : Poussière d'étoile → Dragon de nébuleuse → Souverain des orbites.
- Ultime : **Alignement des Mondes** — pluie de planètes miniatures et recharge
  d'énergie partagée.
- Bâtiment : observatoire/portail, +chance de rencontre rare au radar.

### 5. Sylvarok, la Bête Colossale — Combattant / Nature
- Tribu : Sauvage.
- Stades : Petit fauve moussu → Bête des bois anciens → Colosse de la forêt-mère.
- Ultime : **Colère de la Forêt-Mère** — griffes sismiques et régénération de
  l'escouade.
- Bâtiment : habitat Nature, +production, bonheur et pets errants visibles.

### 6. Hikari & Yami, les Renards Jumeaux — Soutien / Lumière-Feu
- Tribu : Mystique.
- Stades : Deux renardeaux → Duo yin-yang → Gardiens de l'aube et du crépuscule.
- Ultime : **Équilibre des Deux Soleils** — soin, purification et bouclier
  alterné lumière/ombre.
- Bâtiment : sanctuaire, +lien des pets, soin et défense spirituelle.

## 5. Cartes tactiques

### Cartes Magie
1. **Orbe de Sève** — soigne l'escouade et purifie une brûlure.
2. **Cristal d'Énergie** — +énergie partagée immédiate.
3. **Bannière de Tribu** — renforce le Lien de Tribu pendant le combat.
4. **Fusion Élémentaire** — déclenche la réaction des deux éléments du front.
5. **Porte de Renfort** — invoque un esprit temporaire qui attire les attaques.

### Cartes Piège
1. **Bouclier Miroir** — renvoie une partie du prochain ultime ennemi.
2. **Ronces Dormantes** — immobilise le premier ennemi qui charge.
3. **Cloche du Silence** — retarde l'ultime ennemi.
4. **Contre-Spirale** — annule un effet de contrôle et rend de l'énergie.
5. **Gardien de Pierre** — une statue encaisse le prochain coup fatal.

## 6. Direction artistique (séparée des mécaniques)

**Formule exacte : « 2D Stylized Gacha RPG Art, blending vibrant Japanese
Anime Creature Design with bold Western Mobile Strategy outlines. »**

Cette section ne décrit que le rendu visuel. Les règles de jeu (capture,
synergies, cartes, sanctuaire, radar) vivent dans les sections 2, 3 et 7 :
changer un style ne change aucune mécanique, et inversement.

- Illustration 2D haute définition, **cel-shading nerveux**, contours noirs
  marqués façon stratégie mobile occidentale, couleurs saturées.
- **Combat / carte** : sprites semi-chibi dynamiques et expressifs, armes et
  armures surdimensionnées, lisibles en petit.
- **Menus / invocation** : artworks épiques ultra-détaillés gacha anime.
- **Début d'évolution simple** : formes rondes et lisibles ; chaque palier ajoute
  ornements, armure, aura et détails jusqu'au maximum gacha anime.
- **Interface** : cadres dorés et pierre taillée, glyphes lumineux, grimoire
  ancien + radar mystique + plateau de duel, mais boutons rassemblés au maximum.
- Aucun asset, nom, musique ou personnage copié. Décors et pets générés en IA
  originale ; aucun modèle géométrique visible nouveau.

## 7. Rétention et gacha sain — sans achat réel

Leaf of Legend est un jeu personnel hors ligne : **aucun achat réel**.

- La capture-amitié gratuite donne accès à l'essentiel de la collection.
- L'invocation utilise uniquement des gemmes gagnables en jouant.
- Taux affichés avant chaque invocation, pitié visible et garantie fixe.
- Doublons convertis en fragments utiles, jamais perdus.
- Énergie de combat généreuse, pas de mur d'attente payant.
- Récompenses quotidiennes et hebdomadaires gagnables, sans punition d'absence.
- Les collectionneurs visent titres, formes X/Y/Z, shiny et archétypes ; les
  joueurs gratuits progressent par capture, élevage, synergies et sanctuaire.
- Adversaires, guildes et coopération sont simulés hors ligne et annoncés comme
  tels ; aucun faux multijoueur.

## 8. Intégration 42.0 dans l'APK

Écran unique **Sanctuaire 42** rassemblant les cinq piliers en cinq grandes
entrées, sans multiplier les boutons :

1. **Amitié & Portail** — radar, offrande, capture-amitié, invocation.
2. **Tribus** — escouade de 6 pets possédés, liens et réactions affichés.
3. **Combat cartes** — vue fixe, énergie partagée, ultime manuel, main de 3 cartes.
4. **Sanctuaire** — assigner les pets aux bâtiments, défense et production.
5. **Radar** — esprits cachés, sceaux anciens, boss coopératif simulé.

Sauvegarde schéma 17 conservée, bloc v42 additif tolérant. Package, certificat,
deck de pets possédés, simplification des boutons de la 41 et LeafStudio2D
inchangés.
