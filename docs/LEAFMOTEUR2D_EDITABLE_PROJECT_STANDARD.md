# LeafMoteur2D — standard des projets éditables

Version cible : 0.1.0-alpha  
Branche : `feature/leafmoteur2d-editable-first-game`

## Décision d'architecture

LeafStudio2D est l'atelier Android. LeafMoteur2D est un moteur C++17 intégré et versionné, pas une deuxième application obligatoire. Chaque jeu est un paquet de contenu autonome. Le moteur fournit les systèmes communs ; le projet ne contient que ses données, ses ressources et ses scripts compatibles. Le même paquet source doit pouvoir être ouvert, modifié, testé, exporté en ZIP et construit en APK autonome.

Ne pas confondre :
- source projet : dossier/ZIP modifiable ;
- runtime : moteur qui interprète les ressources et les scripts supportés ;
- APK : application compilée, exécutable mais pas automatiquement rééditable ;
- APK importée sans sources : métadonnées et ressources accessibles seulement, aucune promesse de reconstruction fidèle.

## Règles non négociables

1. Tous les jeux LeafMoteur2D partagent la même arborescence et la même API versionnée.
2. Le gameplay et le graphisme sont des données de projet ou des scripts pris en charge, jamais des modifications cachées du moteur.
3. Les fichiers inconnus sont conservés sans réécriture.
4. Une initialisation ne crée que les fichiers absents et ne remplace jamais le travail existant.
5. Les fonctions non implémentées restent désactivées et identifiées comme non disponibles.
6. L'exécution du code est limitée à une API de jeu déclarée ; pas d'accès arbitraire au système.
7. Le mode solo hors ligne fonctionne sans serveur. Le multijoueur est une capacité optionnelle nécessitant un backend autoritaire.
8. Une exportation ZIP est réimportable à l'identique. La génération APK est annoncée seulement si une chaîne de build réelle a réussi.

## Structure commune obligatoire

```text
<Jeu>/
  project.leaf.json
  README.md
  scenes/
    boot.leafscene
    world/
    interiors/
    dungeons/
  scripts/
    gameplay/
    characters/
    creatures/
    combat/
    quests/
    ui/
    events/
  assets/
    icons/
    characters/
    creatures/
    enemies/
    bosses/
    environments/
    tilesets/
    items/
    ui/
    spritesheets/
    effects/
    audio/
    fonts/
  data/
    game_settings.json
    world.json
    characters.json
    creatures.json
    eggs.json
    items.json
    resources.json
    inventory.json
    quests.json
    dungeons.json
    events.json
    evolution.json
    economy.json
    profiles/
      profile_1.json
      profile_2.json
      profile_3.json
  animations/
  prefabs/
  gui/
  saves/
    profile_1/
    profile_2/
    profile_3/
  mods/
  docs/
  backups/
```

Un projet minimal peut omettre les dossiers vides, mais les noms et conventions sont stables. Les trois profils sont indépendants.

## Manifeste

`project.leaf.json` décrit au minimum :
- `format_version`, `engine_id`, `engine_api_min`, `engine_api_max`
- `project_id`, `name`, `version`, `genre`, `description`
- `entry_scene`, `logical_resolution`, `pixel_scale`
- `capabilities` (combat, œufs, évolution, donjons, événements, crafting, multiplayer)
- `assets` et références aux fichiers de données.

Chaque ressource utilise un chemin relatif au projet. Refuser les chemins absolus et les traversées `..`.

## Ce qui doit être éditable dans LeafStudio2D

- Graphisme : remplacer PNG/JPG, spritesheets, tuiles, fonds, portraits, icônes et effets.
- Animations : frames, vitesse, boucle, points d'ancrage et transitions.
- Monde : dimensions de carte, couches, collisions, points d'apparition, transitions et ambiance.
- Gameplay : vitesse, portée, dégâts, délais, XP, niveaux, loot, coûts, raretés, taux d'éclosion, recettes, objectifs, récompenses et conditions d'évolution.
- Contenu : personnages, créatures, ennemis, boss, objets, ressources, quêtes, donjons et événements.
- Code : scripts LeafScript uniquement selon la grammaire et l'API effectivement implémentées ; l'éditeur de texte seul ne signifie pas que le runtime sait exécuter un langage arbitraire.
- UI : libellés, icônes, dispositions et paramètres d'affichage pris en charge.

Un changement de valeurs ou d'assets ne doit pas nécessiter de modifier le code C++ du moteur.

## API moteur à stabiliser

Core/ProjectLoader, SceneManager, Renderer, Camera, Sprite/Tilemap, Animation, Input (joystick tactile multi-touch, clavier, manette), Collision/Physics, Audio, Entity/Component, Inventory, SaveManager, EventBus, ResourceDatabase, ScriptRuntime, Diagnostics.

Les modules métier (pet care, œufs, collection, évolution, donjons, boss, événements, économie) sont des systèmes réutilisables du moteur ou des extensions, configurés par le projet. Ne pas coupler l'UI à la logique métier.

## Export

- ZIP : inclure le manifeste, scènes, scripts, assets, données, docs et profils/sauvegardes selon choix explicite. Vérifier l'intégrité et le réimport.
- APK : embarquer runtime + contenu sélectionné + icône + nom/version. APK autonome et hors ligne par défaut. L'export doit afficher le résultat de compilation et les limites.
- L'APK produite ne devient pas la source : le ZIP reste la source de vérité.

## Sécurité et stockage Android

Utiliser Storage Access Framework (SAF) pour choisir le dossier, notamment la carte SD. Conserver les permissions URI. Import ZIP protégé contre Zip Slip, chemins absolus, doublons, trop d'entrées, taille décompressée excessive et taux de compression abusif. Écrire dans un nouvel export temporaire, vérifier puis remplacer de manière sûre. Sauvegarder avant toute opération destructive.

## Critères d'acceptation

- Créer un jeu vierge depuis le modèle et obtenir la structure ci-dessus.
- Importer un ZIP, changer un sprite et un paramètre de gameplay, enregistrer, fermer, réouvrir : les changements persistent.
- Tester la scène d'entrée dans le runtime avec joystick tactile.
- Modifier le taux d'éclosion et vérifier le comportement réel.
- Modifier une carte, une collision et une animation et voir le résultat.
- Trois profils restent isolés.
- Export ZIP puis réimport sans perte.
- Export APK seulement après build Android réussi et test d'installation.
