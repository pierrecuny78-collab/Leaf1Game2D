# LeafDragons 1.0.0 — royaume de dragons (C++ natif, sans Godot)

Jeu original inspiré des mécaniques générales des jeux de dragons
(collection, reproduction, habitats, combats). Aucun nom, dessin ou asset
copié de Dragon City, Monster Legends ou d'un autre jeu.

## Contenu réel
- 60 espèces originales, 10 éléments, 5 raretés, 40 compétences
- 10 habitats, 6 bâtiments améliorables (ferme, nurserie, temple, tour,
  portail, boutique), production d'or/nourriture hors ligne plafonnée 8 h
- Reproduction, œufs, éclosion, alimentation, niveaux, évolutions
  bébé → jeune → adulte, renommer, favoris, recherche, tris, libération
- Combats 3 contre 3 au tour par tour : avantages d'éléments, soin,
  bouclier, poison/brûlure, étourdissement, boss gardien
- Aventure 6 îles × 8 niveaux avec étoiles, arène et ligues (équipes du jeu,
  pas de multijoueur en ligne dans cette version), expéditions
- Quêtes quotidiennes, roue, coffre, boutique locale — aucun achat réel,
  aucune publicité, seule permission : vibration
- 3 profils séparés, sauvegarde automatique JSON versionnée,
  export/import de sauvegarde, migration de l'ancienne progression
  Leaf1Game2D (pièces/XP/niveau/œufs/éclosions) une seule fois
- Tutoriel, sons synthétiques, vibrations, mode calme, taille de texte,
  journal du royaume et journal de plantage local

## Architecture
- Règles complètes en C++17 : `engine/src/dragons.cpp`
  (commandes JSON via JNI, déterministe et testable)
- Interface Android Canvas : `app/.../MainActivity.java`
  (dragons et œufs dessinés en procédural, animations, tactile)
- Dépendances libres épinglées : voir `engine/THIRD_PARTY.md`
- **LeafStudio2D (`studio/`) n'est ni supprimé ni modifié.**

## Compiler
- Gradle : `:app:assembleDebug` / `:app:assembleRelease`
  (NDK 27.2.12479018, CMake 3.22.1)
- Sans démon Gradle : `tools/build_apk_manual.sh debug|release sortie.apk`
  avec `ANDROID_SDK`, `JAVA_HOME`, `KEYSTORE` dans l'environnement.
- Tests C++ hôte : CMake `-DLEAF_BUILD_TESTS=ON` puis `ctest`
  (scene, game, dragons/Catch2).

## Installer
Installer l'APK **par-dessus** l'ancienne version, sans désinstaller,
pour garder la progression. Si Android refuse pour la signature,
s'arrêter et envoyer une capture.
