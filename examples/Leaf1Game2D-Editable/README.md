# Leaf1Game2D — projet exemple éditable LeafMoteur2D

Ce dossier est un **starter de données** destiné à définir les paramètres et le contenu du premier jeu modifiable dans LeafStudio2D.

Il ne constitue pas encore un runtime complet ni un ZIP installable. Les chemins d'assets cités dans les JSON sont des emplacements attendus : les images finales doivent être ajoutées avant de les considérer comme présentes. Les scripts ne sont pas déclarés exécutables tant que l'interpréteur LeafScript correspondant n'est pas intégré et testé.

## À modifier

- `project.leaf.json` : nom, version, scène de départ, capacités, résolution.
- `data/game_settings.json` : vitesse, collecte, progression et commandes.
- `data/creatures.json` : index, portraits, statistiques et évolution.
- `data/eggs.json` : coût, durée et chances d'éclosion.
- `data/resources.json` : ressources récoltables, quantités et réapparition.
- `data/dungeons.json` : salles, boss et récompenses.
- `data/events.json` : événements hors ligne.
- `data/evolution.json` : conditions d'évolution.

Le runtime devra charger ces fichiers depuis le paquet, les valider et les utiliser réellement. Modifier une donnée ne doit pas nécessiter de modifier le moteur C++.

## Prochaine étape technique

1. Charger et valider le manifeste et les JSON.
2. Afficher les données dans les inspecteurs LeafStudio2D.
3. Relier les valeurs au runtime.
4. Ajouter les spritesheets originaux et la scène jouable.
5. Tester le joystick, collisions, collecte, inventaire, œufs, index, évolution et sauvegardes.
6. Exporter un ZIP réimportable, puis une APK autonome après build Android.
