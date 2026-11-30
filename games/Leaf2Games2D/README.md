# Leaf2Games2D

RPG 2D pixel-art multiplateforme — base native Python + Java + C++ (migration depuis Flutter).

## Architecture
- **C++17** : cœur déterministe du jeu, état du monde, déplacement, collecte, XP et règles indépendantes de la plateforme.
- **Java Android** : application Android, affichage Canvas pixelisé, tactile, cycle de vie et sauvegardes locales.
- **JNI** : pont strict entre Java et le moteur C++.
- **Python 3** : outils de validation/génération des données, équilibrage et packaging des ressources. Python n'est pas requis à l'exécution du jeu Android.
- **CMake** : compilation du moteur natif et cible bureau de diagnostic.

## Démarrage
- Android : ouvrir le dossier `android/` dans Android Studio avec Android SDK + NDK + CMake.
- C++ bureau : `cmake -S engine -B build && cmake --build build`.
- Outils : `python3 tools/validate_project.py`.

## État réel
Cette branche contient la nouvelle base native et remplace progressivement le prototype Flutter. Le moteur initial est un socle jouable minimal (déplacement, collecte, XP); les combats complets, créatures, boss, multijoueur et éditeur LeafStudio2D restent à développer et tester. Aucun APK n'est déclaré prêt tant qu'une compilation Android réelle n'a pas réussi.

## Format LeafStudio2D
Conserver `project.leaf` à la racine ainsi que `scenes/`, `scripts/`, `assets/`, `data/`, `gui/`, `saves/`. Le manifeste annonce maintenant le runtime natif LeafGame C++.
