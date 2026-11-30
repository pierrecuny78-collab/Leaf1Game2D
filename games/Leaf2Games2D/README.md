# Leaf2Games2D

RPG 2D pixel-art multiplateforme — alpha 0.1.0.

Leaf2Games2D est un jeu original développé en Flutter/Dart, destiné à Android et aux ordinateurs compatibles Flutter. Il reprend le format de projet LeafGame utilisé dans ce dépôt afin de préparer son import dans LeafStudio2D.

## Implémenté dans cette première tranche
- Interface Flutter responsive avec zone de jeu pixel-art 480×270.
- Déplacement tactile par pavé directionnel et déplacement au toucher.
- Trois profils indépendants, sauvegardés localement.
- Collecte : pièces, XP et œufs.
- Éclosion avec raretés et garantie épique ou légendaire au dixième œuf.
- Combat de démonstration, progression et sauvegarde locale.
- Mode solo hors ligne.

## Limites
- Le multijoueur en ligne n'est pas encore implémenté : il demande un serveur autoritaire, un protocole réseau et des tests de synchronisation.
- Le runtime Flutter n'est pas encore un runtime LeafEngine2D natif. Le manifeste et l'arborescence rendent le projet portable et identifiable, mais l'exécution directe par LeafStudio2D nécessite un adaptateur Flutter/LeafGame.
- Les graphismes de cette tranche sont dessinés en pixels par code ; les spritesheets 64×64 et animations complètes restent à intégrer.
- La compatibilité Windows/Linux/macOS dépend des toolchains Flutter de ces plateformes.

## Construire
Depuis ce dossier : flutter pub get, flutter analyze, flutter test, puis flutter build apk --debug.
Pour le bureau, activer la cible desktop Flutter puis utiliser flutter build windows ou flutter build linux.

Le client ne doit jamais décider seul des récompenses compétitives. Le futur serveur validera inventaire, échanges, combats et progression. Le solo local doit rester jouable sans réseau.
