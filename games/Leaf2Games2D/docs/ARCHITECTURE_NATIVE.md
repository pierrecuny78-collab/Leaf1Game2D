# Architecture native Leaf2Games2D
- **C++17** : logique déterministe et indépendante de l'interface.
- **Java** : interface Android, cycle de vie, saisie tactile, persistance Android.
- **JNI** : API étroite entre Java et C++.
- **Python** : pipelines de données, validation, génération d'assets et packaging.
- **CMake** : moteur natif Android et cible bureau.

Le moteur expose des opérations simples (move, collect, snapshot JSON). Le contrat sera versionné pour que LeafStudio2D puisse charger un projet sans exécuter arbitrairement du code. Les scripts LeafScript devront être interprétés dans un bac à sable dédié.

Les sauvegardes locales restent jouables hors ligne. Le futur multijoueur doit être autoritaire côté serveur : inventaire, récompenses, combats et échanges ne doivent jamais être validés par le client seul.
