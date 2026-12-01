# Leaf1Game2D — direction artistique et UX mobile

## Identité visuelle
Univers original de fantasy naturelle : ruines végétales, villages chaleureux, forêts bioluminescentes, cavernes de racines, marais lumineux et îles célestes. Ton aventureux, chaleureux et mystérieux, avec contrastes de danger dans les donjons.

## Grammaire visuelle
- Résolution logique 480x270, pixel perfect, nearest-neighbor.
- Tuiles de base 16x16 ; personnages 24x32 ou 32x32 selon proportions ; boss plus grands.
- Spritesheets avec nomenclature stable : `<entity>_<action>_<direction>_<frame>.png`.
- Palette commune : terre/feuillage/eau/pierre + accent lumineux par biome.
- Chaque créature possède silhouette reconnaissable à 32 px, palette secondaire et animation signature.
- Les portraits d'inventaire sont dessinés séparément ou recadrés depuis une source dédiée ; jamais de carré vide si le sprite manque.

## Caméra et mouvement
- Caméra douce avec dead-zone légère, limites de carte et transition par fondu.
- Déplacement analogique à 8 directions avec normalisation diagonale, dead-zone réglable, accélération/friction et collision par formes.
- Joystick à gauche, actions contextuelles à droite ; boutons contextuels apparaissent selon proximité et état.
- Interaction par bouton contextuel + éventuellement action automatique configurable ; aucune collecte basée sur tapotement frénétique.
- Haptique réglable et retours visuels/audio optionnels.

## HUD
- Barre supérieure discrète : santé, monnaie principale, niveau/XP.
- Joystick bas gauche.
- Bouton d'action principal bas droite qui change selon contexte (parler, récolter, ouvrir, attaquer).
- Accès compacts à sac, équipe, carte et journal via menu radial/panneau, pas dix boutons fixes.
- Bouton Donjon/activité uniquement lorsqu'un portail ou accès est disponible ; navigation claire vers carte et événements.

## Feedback
Chaque action importante possède :
- animation anticipée et de résultat ;
- son distinct, volume réglable ;
- particules légères et texte de gain ;
- mise à jour immédiate de l'inventaire/quête/codex ;
- possibilité d'annuler ou confirmer pour les actions irréversibles.

## Accessibilité et performance
- Taille des textes réglable, contraste, formes en plus des couleurs, vibrations désactivables.
- Commandes configurables et support clavier/manette en plus du tactile.
- Pas de petits textes essentiels ; safe areas Android.
- Cibles de performance adaptées aux téléphones modestes : atlas de textures, culling, pooling, effets limités, chargement des zones à la demande.
- Options de qualité et mode économie de batterie.
