# Leaf2Games2D — architecture

## Architecture de livraison

- Flutter/Dart : interface adaptative Android et desktop, écrans, entrées tactiles/clavier et gestion des profils.
- Format LeafGame : manifeste project.leaf, scène world.leafscene, scripts, assets, GUI, data, saves, plugins et exports.
- Persistance alpha : SharedPreferences, clé namespacée par jeu et sérialisation JSON des trois profils.
- CI : Flutter stable, analyse statique, tests Dart/Flutter, APK Android debug et archive LeafGame.

## Frontières techniques

La première tranche Flutter est un runtime de jeu autonome. Elle ne prétend pas charger les fichiers LeafScript ni être un moteur LeafEngine2D natif. Le projet expose explicitement runtime_adapter=flutter-leafgame-bridge afin que LeafStudio2D puisse refuser une exécution qu'il ne sait pas assurer.

Pour l'intégration complète, LeafStudio2D doit soit embarquer un runtime Flutter compatible, soit ouvrir l'APK exportée, et conserver les projets sources dans un ZIP .leafgame. L'adaptateur doit valider le manifeste, les chemins ZIP, les versions et les permissions.

## Multijoueur

Le mode solo est autonome et hors ligne. Le futur mode coopératif sera client-serveur avec autorité serveur pour inventaire, économie, combats, échanges, progression et événements. Le client ne doit jamais pouvoir s'attribuer des récompenses compétitives hors validation serveur.

## Tests et critères

- JSON des manifestes, scènes et données valide.
- Tests unitaires de progression et sérialisation des profils.
- flutter analyze et flutter test sans erreur.
- APK Android debug construite par CI.
- Tests manuels Android : installation, reprise, rotation verrouillée en paysage, sauvegarde après fermeture.
- Tests PC : navigation clavier et compilation sur les cibles activées.
