# Leaf2Games2D — architecture et état v0.3.0

## Import LeafStudio2D
Le ZIP de projet doit conserver project.leaf et leafgame.json à sa racine. Les répertoires scenes/, scripts/, assets/, audio/, data/, saves/, gui/, prefabs/, animations/, effects/, plugins/, engine/, android/ et exports/ sont conservés dans le même projet. L'entrée déclarée est project.leaf; la scène de démarrage est scenes/world.leafscene; l'APK exporté est exports/Leaf2Games2D.apk.

## Sauvegardes
L'application Android sépare les trois profils (profile_1, profile_2, profile_3) dans ses données privées Android. Chaque profil possède son propre instantané du monde, de l'inventaire, de la progression et des compagnons. Les sauvegardes de jeu ne doivent pas être confondues avec les fichiers sources du projet LeafStudio2D.

## Version 0.3.0 — corrections incluses
- Joystick analogique tactile avec répétition du déplacement pendant le maintien.
- Collision simplifiée sur les arbres et la rivière.
- Collecte limitée à des points de ressources adjacents; plus de pièces gratuites en appuyant n'importe où.
- Compteurs d'herbes, bois, pierre et œufs exposés dans l'inventaire.
- Compagnon visible après éclosion et progression de niveau du compagnon.
- Trois profils indépendants, choix au lancement et introduction pour un profil vierge.
- Boutons d'accès Donjon, Carte, Événement, Sac et Éclosion.

## Limites explicites
Les écrans Donjon, Carte et Événement sont des points d'entrée visuels, pas encore des systèmes de jeu complets. Les sprites d'œufs et de créatures affichés dans cette version sont des sprites provisoires dessinés par le moteur; les anciens fichiers de sprites de Claude doivent être réintégrés dans assets/ si leurs fichiers sources sont présents dans le dépôt. L'évolution est représentée par le niveau du compagnon; les formes évoluées et leurs animations dédiées restent à créer.

Le multijoueur en ligne n'est pas activé dans cette version. Un vrai système de code de session exige un serveur WebSocket autoritaire (création de session, code aléatoire, expiration, authentification légère, synchronisation d'état et reconnexion). Une simple boîte de saisie locale ne serait pas un multijoueur réel; ne pas afficher de fausse confirmation de connexion.

## Prochaines étapes techniques
1. Réintégrer les vrais sprites 64×64 et les animations d'éclosion depuis les ressources originales.
2. Construire les écrans et scènes de donjons, carte multi-biomes et événements temporaires.
3. Ajouter les formes évoluées et les arbres d'évolution des compagnons.
4. Déployer le serveur de sessions privées et connecter l'interface Android.
5. Valider l'import et l'exécution dans la version installée de LeafStudio2D.
