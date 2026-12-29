# LeafDragons 2.0.0 — royaume de dragons mastoc (C++ natif, sans Godot)

Jeu original inspiré des mécaniques générales des jeux de dragons
(collection, reproduction, habitats, îles, combats). Aucun nom, dessin,
asset ou musique copié de Dragon City, Monster Legends, Pokémon ou d'un
autre jeu.

## Contenu réel 2.0.0
- **1 000 espèces originales** (les 60 de la 1.0.0 conservées à
  l'identique pour la sauvegarde + 940 nouvelles déterministes) :
  morphologies (corps, cornes, ailes, queue), motifs, matériaux,
  couleurs, statistiques complètes (PV, ATQ, DÉF, VIT, ATQ spé, DÉF spé,
  précision, esquive, critique), taille, poids, origine, talent,
  faiblesse, évolution, coût en fragments. Espèces exclusives avec
  symbole **X, Y ou Z**, shiny possibles.
- **Index** paginé (12 cartes/page) : recherche, filtres élément/rareté/
  possédé, cartes bordées par rareté, fiche complète, invocation par
  fragments. Chaque dragon : **étoiles de fusion (0–5), rang, grade,
  shiny, forme X/Y/Z, compagnon, personnalisation** (couleurs, matériau,
  aura).
- **Îles procédurales** : acheter, agrandir, renommer, décorer
  (10 décors : arbre, rocher, fontaine, château, tour, nid, portail,
  cristal, ruine, phare), placer/déplacer/ranger sur grille 8×6.
  De nouvelles îles sont générées au-delà des îles possédées
  (procédural, pas un monde infini déjà stocké).
- **Exploration au joystick** : avatar, jusqu'à 3 compagnons qui suivent,
  coffres, dragons sauvages selon le thème de l'île, **capture** par
  orbes (nourrir, attaquer doucement, taux de capture, shiny, monstres).
- 10 éléments, 5 raretés, 40 compétences, 10 habitats, 6 bâtiments,
  production hors ligne plafonnée 8 h, reproduction, œufs, éclosion,
  évolutions bébé → jeune → adulte.
- Combats 3 contre 3 : aventure 6 îles × 8 niveaux, arène, boss,
  **8 donjons** à étages avec espèces exclusives, **tournoi** 5 manches,
  **boss de guilde**, monstre sauvage.
- **Événement quotidien** rotatif (7 types), quêtes, roue, coffre,
  expéditions, boutique locale, packs, **conversion or → gemmes**
  (1 000 or = 1 gemme, 25/jour max) et gemmes → or/nourriture,
  fragments universels/élément/espèce, orbes de capture.
- **Bots, classement et guilde simulés hors ligne** : aucun vrai
  multijoueur en ligne, aucun achat réel, aucune publicité.
  Seule permission : vibration.
- 3 profils, sauvegarde JSON versionnée (schéma 4), export/import,
  **migration 1.0.0 (schéma 3) sans perte** : dragons, noms, niveaux,
  œufs, habitats, ressources et progression conservés. Un import
  invalide n'écrase rien.
- Tutoriel, sons synthétiques, vibrations, mode calme, taille de texte,
  journal du royaume et journal de plantage local.

## Architecture
- Règles complètes en C++17 : `engine/src/dragons.cpp`
  (commandes JSON via JNI, déterministe et testable ; catalogue complet
  seulement sur les réponses complètes, réponses légères ensuite)
- Interface Android Canvas : `app/.../MainActivity.java`
  (8 écrans Royaume/Dragons/Index/Îles/Explorer/Combat/Aventure/Plus,
  dragons dessinés en procédural selon morphologie et personnalisation)
- Dépendances libres épinglées : voir `engine/THIRD_PARTY.md`
  (nlohmann/json, spdlog/fmt, Catch2 pour les tests, NDK/CMake)
- **LeafStudio2D (`studio/`) n'est ni supprimé ni modifié.**

## Compiler
- Gradle : `:app:assembleDebug` / `:app:assembleRelease`
  (NDK 27.2.12479018, CMake 3.22.1)
- Sans démon Gradle : `tools/build_apk_manual.sh debug|release sortie.apk`
  avec `ANDROID_SDK`, `JAVA_HOME`, `KEYSTORE` dans l'environnement.
- Tests C++ hôte : CMake `-DLEAF_BUILD_TESTS=ON` puis `ctest`
  (scene, game, dragons/Catch2 : unicité des 1 000 espèces, migration
  1.0.0, îles, placement, exploration, capture, donjons, tournoi,
  guilde, événement, conversion, fusion…).

## Installer
Installer l'APK **par-dessus** la 1.0.0, sans désinstaller, pour garder
la progression et la sauvegarde exportée. Si Android refuse pour la
signature, s'arrêter et envoyer une capture.
