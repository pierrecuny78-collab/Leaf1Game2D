# Leaf1Game2D

**LeafStudio2D — atelier de création 2D (version de travail 0.4.0-alpha)**

Ce dépôt héberge l'application Android LeafStudio2D et le prototype Leaf1Game2D utilisé comme projet/jeu de démonstration. Le moteur natif C++17 LeafEngine2D est encore un moteur en cours d'évolution. LeafStudio2D n'est pas encore un éditeur universel/runtime complet : consulter le cahier maître pour distinguer les fonctions présentes, partielles et à construire.

## État du dépôt — Leaf1Game2D 0.5.3 / LeafStudio2D 0.6.1 (travail en cours)

- Native C++17 engine, Android NDK and CMake.
- 480x270 pixel-art scene with crisp nearest-neighbor scaling.
- Original 16x16 pixel-art sprites for the player, Sproutling creature and golden egg.
- Touch movement and bounds checking.
- Egg reward: +100 coins, +35 XP and one collected egg. Eggs can then be hatched separately.
- Battle reward: +150 coins, +120 XP; the first creature gains XP and levels up.
- Local progression persistence for coins, XP, player level, egg inventory and hatched-creature count.
- Animated pixel-art idle motion, egg wobble and hatch sparkle effects.
- Four hatch rarities (common, rare, epic, legendary), with an epic-or-better guarantee every ten hatches.
- Offline prototype; no account or network permission.

Le moteur natif est validé par les tests C++ du workflow avant la compilation des APK.\n\n## Build and downloads

GitHub Actions runs native C++ tests, builds the Android game APK and the LeafStudio2D editor APK, then packages both APKs with the complete source tree.

Les artefacts sont publiés par GitHub Actions sous **Actions → Build LeafVibe 2D apps → Artifacts** lorsque le workflow réussit :
- `Leaf1Game2D-Alpha-0.5.3-APK`
- `LeafStudio2D-Alpha-0.6.1-APK`
- `Leaf1Game2D-Complet-0.5.3` (ZIP source + deux APK)

Les artefacts sont des APK debug de test. Leur présence ne certifie pas le fonctionnement sur appareil. Ne pas annoncer LeafStudio2D comme terminé tant que les critères du cahier maître ne sont pas passés.

The APKs are debug builds intended for testing, not Play Store release-signed packages. GitHub Actions artifacts are retained for 30 days.

## Engine architecture

See `docs/LEAFENGINE2D_ARCHITECTURE.md` and `engine/README.md`. SDL2 is not currently used: Android's Activity/Canvas is the mobile shell, while LeafEngine2D owns game logic and pixel rendering.

## Documentation LeafStudio2D

- `docs/LEAFSTUDIO2D_MASTER_FEATURE_BACKLOG.md` : cahier maître consolidé, toutes les demandes, priorités, limites et critères de validation.
- `docs/LEAFSTUDIO2D_VISION_UNIVERSELLE_V2.md` : vision produit.
- `docs/LEAFSTUDIO2D_IMPLEMENTATION_PLAN.md` : plan d'intégration et état technique.
- `docs/LEAF1GAME2D_0.5.3_EGGS_ANIMATIONS.md` : système d'éclosion, raretés, animations et tests.

## Roadmap

Next: proximity-based collection, full creature roster UI, animated battle actions, world collisions and the first boss. Later: larger explorable maps, crafting, building, kingdom progression, optional multiplayer and a separate live-wallpaper service.


## Leaf2Games2D — nouveau projet Flutter RPG

Le sous-projet `games/Leaf2Games2D` contient une première tranche Flutter/Dart pour Android et desktop, avec une scène pixel-art, trois profils locaux, collecte, éclosion, combat de démonstration et sauvegarde hors ligne.

- Code : [games/Leaf2Games2D](games/Leaf2Games2D/)
- Manifeste LeafGame : [project.leaf](games/Leaf2Games2D/project.leaf)
- Architecture et compatibilité Studio : [INTEGRATION_LEAFSTUDIO2D.md](games/Leaf2Games2D/docs/INTEGRATION_LEAFSTUDIO2D.md)
- Roadmap : [ROADMAP.md](games/Leaf2Games2D/docs/ROADMAP.md)
- Workflow CI : [Leaf2Games2D Flutter CI](.github/workflows/leaf2games2d.yml)

Le workflow doit valider flutter analyze, flutter test et construire un APK debug. Les APK et ZIP seront disponibles comme artefacts GitHub Actions uniquement après une exécution réussie. Le multijoueur et l'exécution directe par LeafStudio2D restent des étapes à développer.
