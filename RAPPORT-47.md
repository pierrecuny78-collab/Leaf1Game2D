# Leaf of Legend 47.0.0 — bâtiments et pets 3D au sol, jeux améliorés

Demande de Pierre (2 janvier 2027, 01 h 36) : recherche facile validée,
intégrer encore plus, améliorer les jeux (fonctionnalités, graphismes,
gameplay), bâtiments (fermes comprises) et pets beaucoup plus en 3D,
touchant vraiment le sol du royaume, représentatifs, inspirés au plus
des jeux envoyés. Mécaniques et codes visuels seulement : aucun asset,
nom ou musique copié. Adversaires simulés hors ligne.

## Ce qui change visiblement

### Bâtiments 3D posés au sol (royaume, visite adverse, raid, fiche)
- Nouveau générateur `Models47` : les **38 bâtiments** (18 nommés +
  10 habitats élémentaires + 10 tours) en modèles 3D procéduraux
  détaillés, **16 familles** comptées séparément, géométries deux à
  deux distinctes prouvées par hash. Base exactement au sol,
  fondation/socle, empreinte, ombre de contact, chemin d'accès, murs,
  toit, porte, fenêtres lumineuses, cheminée/drapeau/enseigne selon
  le rôle, couleurs cel saturées, contours lisibles.
- **Ferme** : grange rouge à porte en X, silo, moulin à vent animé,
  clôtures, rangées de cultures en 3 stades de pousse, abreuvoir,
  meules/caisses, épouvantail ; récolte dorée + anneau quand la
  production est prête. En raid adverse : ferme, grenier et
  laboratoire runique ajoutés à la base ennemie, butin lié.
- **Habitats** : décor élémentaire propre (caldeira feu, bassin +
  cascade eau, grand arbre nature, terrasses terre, paratonnerres
  foudre, grotte glace, terrasse solaire lumière, bois de lune
  ombre, engrenages métal, observatoire esprit) ; pets assignés
  visibles autour de l'habitat dans le royaume, anneau doré quand la
  banque est pleine à moitié ou plus.
- **Tours** : hauteur, créneaux, arme selon élément (cristal, canon,
  arbalète, catapulte, dôme) ; anneau de portée au sol quand une tour
  est sélectionnée dans le royaume ; en arène, portée + ligne de
  visée quand une tour cible, projectiles avec traînée.
- **Amélioration visible** : 4 paliers graphiques (petit → grand →
  royal), hauteur/matériaux/toit/accessoires/bannières changent, en
  plus des stats et compétences propres de la 45, inchangées.
- **Dégâts visibles** en raid/visite : fissures, suie, débris selon
  les PV restants, décombres 3D au sol quand le bâtiment tombe.
  Même système partout : royaume OpenGL, raid Filament, repli raid
  OpenGL, fiche bâtiment (aperçu projeté du vrai modèle).
- Animations bornées : moulin, drapeaux, fumée, cascade, braises,
  orbes ; reconstruction dynamique au plus toutes les 90 ms (500 ms
  en mode calme), jamais le monde statique sous le geste.
- Budgets mesurés : bâtiments q0 max 647 tris, q1 max 1 072, q2 max
  1 595 ; partie animée max 362 tris.

### Pets 3D au sol
- **16 plans** distincts (quadrupède, serpent, oiseau, crabe, renard,
  dragon, lanterne, tortue, félin, loup, poisson volant, golem,
  papillon, cheval, grenouille, hibou), pattes posées au sol, ombre
  de contact, yeux/marques/accessoires d'évolution, shiny doré,
  marche animée en géométrie (pattes/ailes/queue/bob), vol avec ombre
  au sol. q1 stade 5 : 448–690 tris ; stade 9 shiny vol : max 832 q1.
- Dans le royaume : suiveurs et pets d'habitats en 3D au sol autour
  de l'avatar et des bâtiments, au lieu des sprites. En raid : pets
  GLB équipés exacts ancrés au sol (jamais sous le sol), repli OpenGL
  en pets 3D. Même pet reconnaissable partout, aucun aléatoire.
- Honnête : modèles procéduraux **sans rig articulé**, animation
  racine ; aucun vrai modèle IA 3D des 20 000 formes n'existe encore.

### Jeux améliorés
- **Raid Castle Clash** : bâtiments 3D détruisibles visiblement,
  ferme/grenier/laboratoire dans la base adverse (butin), difficulté
  réelle (PV/DPS adverses), modificateurs branchés (tours fortes,
  pets rapides, élixir double, nuit, butin double), synergies
  d'équipe appliquées aux cartes (+20 % max), record de destruction
  et historique après chaque raid. Compétences après délai et
  recharge 12 s inchangées, deck = pets possédés choisis.
- **Arène Élixir** : tours pseudo-3D isométriques posées au sol
  (fondation, créneaux, porte, fenêtres, bannière, cristal roi,
  dégâts par paliers, ruines), voies/ponts/rivière lisibles, ombres
  au sol, cartes ratio fixe ; pause/reprendre, vitesse x1/x2,
  tutoriel repliable, historique de partie, **combos élémentaires**
  nommés (+15 % PV, +12 % dégâts), modificateurs et difficulté
  branchés, meilleur moment et résumé de fin enregistré en record.
- **30 mini-jeux Play32** : difficulté Facile/Normal/Héroïque réelle
  (vitesse, minuteurs, score x0,8/x1/x1,5), records personnels en
  avant, 3 défis du jour, pause, tutoriels par catégorie, historique
  de session, ombres de contact, fonds cohérents. Aucun jeu retiré.
- **Combat** : vue fixe conservée, bandeau difficulté + synergies,
  accès direct Défis & records, aucun bouton doublon ajouté.
- **Nouvel écran Défis, difficultés & records** (hub Jeux +
  recherche/favoris/récents) : 3 difficultés, 6 modificateurs
  activables, 3 défis quotidiens + 3 hebdomadaires depuis les vrais
  compteurs, synergies d'équipe nommées, records personnels,
  historique, tutoriels courts. Menu inchangé : 14 boutons visibles
  + navigation Menu/Royaume/Œufs (Index)/Combat. Routes UI 50 → 51,
  hub Jeux 6 → 7, recherche universelle et barre rapide conservées.

## Vérifications
- Modèles : 2 480 contrôles, 0 échec (ancrage au sol, budgets, hash
  distincts 38 bâtiments et 16 plans, pieds au sol).
- Moteur `[v47]` : 174 assertions, 3 cas verts ; non-régression 46 :
  141 assertions vertes ; scène + jeu exit 0 ; layout 47 : 24/24.
- Suite dragons complète : coupée à 900 s, 19/55 cas atteints,
  17 verts, 5 429/5 431 assertions ; 1 échec ancien placements d'île
  (déjà présent en 45, aucun code de placement touché), 1 cas coupé
  par le timeout. Non gonflé.
- Sauvegarde schéma 17 + bloc additif v47 tolérant par champ :
  migration 46 sans perte, round-trip, v47 corrompu = défauts sans
  perte, le reste intact (testé).
- Debug et Release compilées réellement ; porte dex sur fichiers
  finaux : 0 classe manquante hors framework, 0 R manquante.
- Package `com.leafvibe.leaf1game2d`, versionCode 470, label et
  icône vérifiés dans l'APK, même certificat que la 46
  (`d7788b6b…d01af3c`) : installation par-dessus sans désinstaller.
- `studio/` (LeafStudio2D) et `games/` : diff vide prouvé vs 46.
- Aperçus : rendus logiciels des vrais modèles, pas captures Samsung.

## Limites honnêtes
- Procédural sans rig ; arène en pseudo-3D Canvas détaillée, pas de
  vrai modèle 3D ; secours raid Canvas complet garde des sprites.
- Simulés hors ligne : adversaires, guilde, marché, MMO 4D.
- Baseline de défi prise à la première ouverture de la période ;
  semaine en blocs de 7 jours UTC.
- Compilée/inspectée ne prouve pas l'ouverture sur le Samsung de
  Pierre : son téléphone reste le juge. Installer par-dessus, ne pas
  désinstaller, capture d'écran si Android refuse ou écran bizarre.
