# Leaf2Games2D — inspirations et conception originale

## Références de game design
- Adopt Me! : collection et attachement aux compagnons, œufs, soin, activités sociales. Leaf2Games2D ajoute une aventure RPG, une progression de compagnon et une collection orientée exploration.
- Bubble Gum Simulator / Bubble Gum Simulator INFINITY : boucles de progression courtes, récompenses, œufs à raretés et événements temporaires. Ici, les récompenses sont gagnées par exploration et activités, sans mécanisme de paiement requis.
- Pet Simulator 99 : compagnons qui contribuent à la collecte, économie de ressources et régions successives. Notre version prévoit des rôles et affinités de créatures plutôt qu'une simple puissance multiplicatrice.
- Bee Swarm Simulator : compagnons spécialisés, quêtes et collecte thématique. La direction retenue est une équipe de créatures de biomes et éléments différents.
- Dungeon Quest : donjons à étages, combats, boss et butin. Leaf2Games2D vise des expéditions courtes en solo puis en coopération lorsque le serveur sera opérationnel.
- Pokémon : collection, types, équipe, expérience et évolutions par paliers. Les créatures, noms, silhouettes, effets et univers de Leaf2Games2D doivent rester originaux.

## Boucle principale cible
Explorer une région -> repérer une ressource ou un œuf -> collecter / combattre -> gagner expérience et matériaux -> faire éclore et entraîner un compagnon -> débloquer une région ou un étage -> fabriquer / améliorer l'équipement -> participer à un événement -> sauvegarder la progression.

## Principes de conception
- Pas de copie des personnages, modèles, sons, noms, cartes ou interfaces des jeux cités.
- Les chances de rareté sont affichées clairement et les probabilités restent identiques hors événements annoncés.
- Les échanges en ligne futurs devront demander confirmation des deux joueurs et éviter les échanges externes non sécurisés.
- Les profils sont isolés localement; aucun effacement d'une sauvegarde ne doit se produire lors du changement de profil.
- Les fonctionnalités non connectées ne doivent jamais simuler une connexion multijoueur.

## État de la version 0.4.0
Le moteur C++ natif gère le déplacement en grille, les collisions simplifiées, la collecte conditionnelle, l'éclosion pondérée, l'expérience, les paliers d'évolution tous les 10 niveaux de compagnon, les récompenses de donjon et les jetons d'événement. L'interface Android présente joystick, sac, carte, donjon, événement, éclosion et sélection des trois profils.
Les cartes affichées sont encore une maquette de navigation; les biomes ne sont pas encore des régions jouables séparées. Les sprites d'origine mentionnés dans les anciennes conversations de développement Claude ne sont pas présents dans le dossier assets du dépôt consulté; les formes actuelles sont provisoires et les sprites dédiés restent à intégrer.
Le bouton Coop informe honnêtement que le serveur n'est pas encore déployé. Le mode privé par code exige encore le serveur WebSocket et son hébergement.
