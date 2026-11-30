# Leaf2Games2D — paquet Android + LeafGame

Ce dossier est un projet LeafGame portable. Les fichiers `project.leaf` et `leafgame.json` sont directement à la racine de l'archive ZIP.

## Application Android
- Application autonome : `com.leafvibe.leaf2games2d`
- APK à installer : `exports/Leaf2Games2D.apk`
- Architecture : interface Android Java + moteur C++17 via JNI, outils Python.
- Démonstration jouable hors ligne.

## Import dans LeafStudio2D
Importer `Leaf2Games2D.zip` comme **projet / archive LeafGame**, et non comme APK.
L'archive contient les deux manifestes à sa racine. Si LeafStudio2D ne reconnaît toujours pas ce format, son importateur doit être mis à jour pour lire LeafGame v1 et le runtime natif JNI ; le ZIP seul ne peut pas ajouter cette capacité à une ancienne version de LeafStudio2D.

## Contenu
`android/`, `engine/`, `scenes/`, `scripts/`, `assets/`, `data/`, `saves/`, `exports/`.

La version actuelle est une base native jouable (déplacement, collecte, XP et niveau), pas encore le RPG complet.
