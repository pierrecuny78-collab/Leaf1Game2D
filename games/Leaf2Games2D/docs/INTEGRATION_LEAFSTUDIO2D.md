# Intégration LeafStudio2D

Le projet utilise le conteneur leaf-game-project, le manifeste project.leaf, les répertoires LeafGame et une scène scenes/world.leafscene. Il peut être transporté comme dossier ou ZIP.

La présence du manifeste ne suffit pas à rendre le gameplay Dart exécutable dans LeafStudio2D. Le Studio actuel utilise un runtime Android/Canvas et un moteur natif C++ en cours de développement. Une intégration complète exige un adaptateur qui détecte runtime_adapter, vérifie le format, ouvre le projet via un runtime Flutter embarqué ou lance l'application exportée, isole les sauvegardes par jeu/profil et refuse les scripts LeafScript tant qu'une VM compatible n'est pas disponible.

ZIP recommandé : Leaf2Games2D.leafgame.zip. Racine ZIP : project.leaf, README.md, scenes/, scripts/, assets/, gui/, data/, saves/, plugins/, exports/, backups/. Ne pas placer le dossier parent Leaf2Games2D dans l'archive.

Sur Android, l'import/export carte SD doit utiliser Storage Access Framework. Les sauvegardes sont isolées par jeu et par profil.
