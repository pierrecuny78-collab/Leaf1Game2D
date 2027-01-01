# Leaf of Legend 44.0.0 — visibilité, choix, adversaires

Réponse aux trois manques signalés par Pierre après la 43.0.0.

## 1. Sélectionner le pet voulu, sans aléatoire
- Sélecteur plein écran unique (écran 47) : recherche par nom, filtres
  Tous / Favoris / Équipe / Shiny, tris Puissance / Niveau / Nom / Lien,
  grille des pets possédés, badge ✓ sur le choix actuel.
- Contextes : menu 2D, combat (duel 1 VS 1), raid (équipé), élevage
  parent A et B, équipe (équipé), développement, style.
- Le bouton « Changer de pet » en cycle est supprimé ; aucun remplacement
  aléatoire. Moteur : opération `pick44` validée (pet possédé, contexte
  connu), choix persisté dans le bloc additif `v44` (schéma 17 inchangé).

## 2. Voir la 4D et la 5D
- Menu 2D : deux portails ÉNORMES côte à côte (moitié de largeur chacun)
  « MONDE MMO 4D » et « MONDE SAUVAGE 5D » avec les fonds IA, au-dessus
  d'une petite rangée Royaume 3D / Raid / Adversaires / Combat / Œufs.
- Écrans distincts plein écran (onglets séparés MMO 4D, Sauvage 5D,
  Combat & jeux, Élevage & équipes, Style) avec retour Menu 2D visible.
  Ce ne sont pas le royaume 3D.

## 3. Progression des adversaires + royaume 3D
- Écran Adversaires (48) : liste triée par niveau, barre de progression %,
  ligue et points, puissance, défense, bâtiments, murs, tours, pets,
  tendance, historique visites/scouts, revanche et bouclier.
- Visiter 3D / Scout : ouvre le royaume adverse en 3D caméra libre
  (orbite 360°, zoom, pan) en pause, boutons « Attaquer ce royaume » et
  « Retour adversaires ». Raid / Revanche lance directement.
- Moteur : cibles enrichies (league, league_points, power, buildings,
  progression, trend, history), opération `opponent44` persistée.
  Adversaires simulés hors ligne, jamais de vrais humains.

## Vérifications
- Test moteur ciblé 44 : 17 assertions réussies (choix, refus pet inconnu
  et contexte inconnu, adversaires, sauvegarde v44 présente/absente/
  corrompue sans perte).
- verify_layout_44 : 9/9.
- Debug et Release compilées ; porte dex sur les deux fichiers finaux :
  1149 classes définies, 0 manquante hors framework, 0 R manquante.
- Package com.leafvibe.leaf1game2d, versionCode 440, versionName 44.0.0,
  même certificat que la 43 (d7788b6b…d01af3c) : installation par-dessus
  sans désinstaller, sauvegarde conservée. LeafStudio2D inchangé.
- Release 54 148 127 octets, SHA-256
  14cc26ab2319c6f4b967009182ef6099029b0c7d541ca22cdd48ae794ef8449e.
- Compilée/inspectée ne prouve pas l'ouverture sur le Samsung de Pierre :
  son test reste le juge. Aperçus assemblés depuis les assets réels.
