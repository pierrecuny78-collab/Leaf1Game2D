# Leaf of Legend 49.0.0 — pets IA de toutes les facettes

Correction de Pierre (2 janvier 2027, 03 h 42) : les pets du royaume 3D ne correspondaient
pas aux pets générés par IA. Sa solution appliquée : générer chaque pet sous toutes ses
facettes, toutes les vues, pour le regarder de tous les côtés.

## Ce qui change

- **96 planches turnaround IA, 768 vues** : pour chacun des 96 artworks IA du jeu
  (16 bébés stade 0-2, 16 moyens stade 3-5, 64 titans stade 6+), 8 vues du même pet :
  face, trois-quarts droit, profil droit, arrière droit, dos, arrière gauche,
  profil gauche, trois-quarts gauche. Même design, couleurs, marques et accessoires
  que l'artwork du Menu, de la fiche et de l'Index.
- **Royaume 3D** : les pets (suiveurs du deck, habitats, errants) sont dessinés avec la
  vue IA correspondant à l'angle de caméra, pieds au sol, ombre de contact, profondeur
  correcte devant/derrière les bâtiments 3D. En tournant la caméra, on voit face,
  profil, dos, autre profil du même pet. Hystérésis anti-clignotement aux frontières.
- **Fiche pet** : toucher fait tourner le pet par pas de 45° sur ses 8 vues (remplace
  l'ancien écrasement horizontal), libellé de la vue affiché.
- **Raid** : ses pets d'inventaire en vues IA selon l'angle caméra/direction, ombre au
  sol ; repli artwork si un atlas manquait.
- **Réglage** (Plus & réglages) : « Pets du royaume : IA toutes les vues (8 facettes) »
  par défaut, ou « 3D procédural 48 » en repli. Sauvegardé (bloc v49 additif, schéma 17).
- Rien de la 48 cassé : récolte clignotante au maximum, boutique unique, pets
  d'inventaire pour tous les jeux, expéditions, météo, recherche, hubs, barre rapide,
  navigation Menu/Royaume/Œufs (Index)/Combat.

## Couverture honnête (compteurs séparés)

- Atlas intégrés : 96/96 (16 bébés + 16 moyens + 64 titans), 768 vues, 12,5 Mo d'atlas.
- Contrôle visuel de chaque planche : bébés 11 validées / 5 douteuses / 0 rejetée ;
  moyens 6 / 9 / 1 partielle (pet07 face/dos faibles) ; titans 00-15 : 7 / 6 / 3 ordre ;
  titans 16-31 : 8 / 8 / 0 ; titans 32-47 : 8 / 6 / 2 rejetées puis **régénérées**
  (pet37, pet43, plus pet42 et pet35 refaits) ; titans 48-63 : 6 / 8 / 2 ordre.
- Défauts restants nommés : quelques serpents/requins sans vraie face ni vrai dos
  (titans pet01, pet09, pet15, pet53, pet63 ; moyen pet07), ordre des trois-quarts
  parfois approximatif, dérives mineures (tortue-île titan pet06 château turquoise,
  ailes orange du moyen pet14). Le pet reste reconnaissable partout.
- Ce ne sont pas les 2 000 pets × 10 stades : ce sont les 96 artworks IA existants,
  qui couvrent tous les pets affichés par la règle visual_index + bande de stade.
- Honnêteté technique : vues IA détourées placées dans la scène 3D, choisies selon
  l'angle de caméra — on regarde le pet de tous les côtés, mais ce n'est pas encore un
  vrai modèle 3D articulé généré par IA (voie TRELLIS.2 = étape suivante).
- Shiny : teinte dorée sur fiche et raid ; dans le royaume, pas de teinte shiny séparée.
- Sommeil/joie IA royaume : bob léger seulement ; les poses sommeil/joie restent dans
  le mode procédural 48.

## Vérifications réellement lancées

- Turn49Test : 47 contrôles, 0 échec (secteurs, hystérésis, tour complet, mapping,
  couverture des 96 atlas).
- Moteur C++ : tests [v49] 31 assertions OK, non-régression [v48] 173 assertions OK
  (défaut IA, bascule, mode invalide refusé, migration 48 sans v49, v49 corrompu sans
  perte). Suite complète non relancée.
- verify_layout_49 : 27/27. Atlas : 96 fichiers 2048×320, 768 cellules non vides,
  bas alpha à y=308 pour les 768 vues.
- Debug et Release compilées ; porte dex sur fichiers finaux : 0 classe manquante hors
  framework, 0 classe R manquante, les deux variantes.
- Package com.leafvibe.leaf1game2d, versionName 49.0.0, versionCode 490, label
  « Leaf of Legend », même certificat que la 48 (d7788b6b…d01af3c).
- Release : 69 387 144 octets (≈66 Mio, +12,5 Mo d'atlas vs 48), SHA-256
  6b0a613f75024a972039dc9f266da41cc6606a4dc65a5fbea707f0f79f0ffe02.
- studio/ et games/ : diff vide prouvé vs 48.
- Aperçus assemblés depuis les atlas réels, pas des captures Samsung.

## Test pour Pierre

1. Royaume : tourne la caméra autour d'un pet → face, profil, dos, autre profil.
2. Fiche d'un pet : touche le pet → il tourne vue par vue.
3. Raid : tes pets possédés en vues IA dans le territoire ennemi.
4. Plus & réglages : bascule « Pets du royaume » IA / procédural 48 pour comparer.

Installation par-dessus l'ancienne, sans désinstaller. Compilée et inspectée ne prouve
pas l'ouverture sur le Samsung : capture d'écran si Android refuse ou écran bizarre.
