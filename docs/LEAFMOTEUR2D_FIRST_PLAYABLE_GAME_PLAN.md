# Premier jeu jouable et éditable — LeafMoteur2D

## Intention

Le premier projet de test du moteur est Leaf1Game2D : un RPG pixel art d'aventure et de collection de créatures. Il sert simultanément de jeu de démonstration et de banc d'essai de LeafStudio2D. Le code du moteur reste générique ; le thème, les règles, les images et les données du jeu sont modifiables dans le paquet.

## Inspirations de design étudiées (sans copier les contenus)

- Adopt Me : attachement aux compagnons, soins, croissance, collection, échange social et personnalisation d'un espace.
- Pokémon : index de créatures, découverte, raretés, types/éléments, évolution et combats lisibles.
- Pet Simulator : boucle de collecte courte, récompenses visibles, amélioration de collection et déblocage progressif de zones.
- Bee Swarm Simulator : récolte de ressources, outils/compagnons et quêtes guidant la progression.
- Blox Fruits / RPG d'aventure : exploration de zones, capacités, boss et progression de personnage.
- Donjons et événements Roblox : activités instanciées, objectifs clairs, récompenses et rotations de contenu.

La conception doit garder une identité Leaf originale : univers nature/biomes, créatures originales, pixel art cohérent, progression généreuse, pas de pay-to-win ni de mécanismes de perte punitive.

## Boucle de jeu

1. Explorer le monde avec joystick tactile.
2. Récolter des ressources visibles avec retour d'animation et de son.
3. Accomplir des quêtes courtes et gagner XP/monnaie.
4. Trouver ou acheter des œufs, lancer l'incubation et voir une vraie animation d'éclosion.
5. Ajouter la créature obtenue à l'inventaire et à l'index, avec portrait et statistiques.
6. Faire progresser les créatures par XP/soins/conditions ; afficher les évolutions possibles.
7. Préparer une équipe et combattre des ennemis, mini-boss et boss.
8. Débloquer des cartes, donjons, événements et nouvelles ressources.
9. Sauvegarder sur l'un des trois profils.

## Vertical slice (ordre obligatoire)

### P0 — jouable sur téléphone
- Vue top-down pixel art 480x270 logique, rendu nearest-neighbor.
- Joystick tactile analogique, zones tactiles sans conflit avec les boutons HUD.
- Déplacement fluide, limites et collisions de carte.
- Caméra qui suit le joueur ; transitions entre au moins deux zones.
- Récolte de ressources avec proximité, cooldown, quantité et feedback visuel.
- HUD compact : santé, monnaie, XP, inventaire et boutons Donjon/Quêtes/Créatures.
- Sauvegarde/chargement avec trois profils séparés.

### P1 — collection et progression visibles
- Œufs avec visuel distinct et table de rareté configurable.
- Éclosion avec animation et résultat garanti ajouté à l'inventaire.
- Index de créatures avec portraits, rareté, éléments, niveau et état possédé/non possédé.
- Équipe active, XP de compagnon, évolution déclenchée par conditions configurables.
- Inventaire des ressources et objets réellement connecté aux actions de jeu.

### P2 — RPG
- Combat au tour par tour ou action simple cohérente, compétences, statuts et récompenses.
- Donjon accessible depuis un bouton, plusieurs salles, vagues, coffre et boss final.
- Quêtes avec suivi d'objectif, progression et récompenses.
- Événement local hors ligne avec durée/conditions configurables ; événements réseau ultérieurs.

### P3 — social/multijoueur (plus tard)
- Mode local d'abord, données prêtes pour synchronisation.
- Multijoueur réel seulement après backend, comptes, validation serveur et tests réseau.
- Aucun faux bouton « en ligne » dans le prototype.

## Direction artistique

Pixel art original, lisible sur écran mobile :
- palette par biome et contraste suffisant ;
- personnages 16x16 ou 24x24, tuiles 16x16 ;
- animations idle/walk/collect/attack/hurt/hatch ;
- créatures avec silhouette et palette distinctes ;
- portraits d'inventaire cohérents avec les sprites du monde ;
- UI Leaf compacte, icônes signifiantes et zones tactiles confortables.

Les assets doivent être fournis dans le projet et remplacables depuis l'explorateur de LeafStudio2D. Aucun résultat de gameplay ne doit dépendre d'une image absente.

## Paramètres de gameplay exposés

Vitesse joueur, accélération, friction, portée d'interaction, temps de récolte, quantités, santé, dégâts, XP, courbe de niveau, coûts, tables de loot, rareté, taux d'œuf, durée d'incubation, probabilité d'évolution, statistiques créatures, dégâts ennemis, récompenses de donjon et fréquence d'événement.

Les probabilités doivent être transparentes et testables. Pas de paiement ou de monnaie premium pour augmenter les chances.

## Définition « testable »

Un build de test n'est annoncé comme jouable que si :
- compilation réussie ;
- installation et lancement sur Android ;
- joystick réellement fonctionnel ;
- collecte, inventaire, œuf, éclosion et index reliés ;
- sauvegarde conservée après fermeture/réouverture ;
- aucun bouton principal ne mène à une page vide ;
- les fonctions non terminées sont masquées ou signalées.

## Problèmes remontés à ne pas régresser

- Joystick au lieu de boutons directionnels imprécis.
- Collecte de ressources fiable, avec portée et cooldown.
- Bouton dédié Donjons, cartes et événements.
- Images des œufs et créatures visibles ; résultat de l'éclosion réellement ajouté à l'inventaire.
- Système d'évolution visible et fonctionnel.
- Carte pixel art conservée, enrichie sans sacrifier la lisibilité mobile.
