# Leaf1Game2D — vision de conception

## Positionnement

Un RPG 2D pixel-art d'aventure et de collection de créatures, jouable hors ligne, pensé d'abord pour mobile et conçu comme premier projet de référence de LeafMoteur2D. Ce n'est ni un jeu de tapotement ni un clone d'un jeu existant. Les inspirations servent à identifier des boucles éprouvées, qui seront recombinées dans un univers Leaf original.

## Piliers de qualité

1. **Exploration récompensée** : cartes connectées, biomes distincts, raccourcis, secrets, météo, cycles jour/nuit, personnages, lieux cachés et points d'intérêt.
2. **Compagnons attachants** : créatures originales avec silhouettes, personnalités, animations, besoins, affinités, compétences, progression et réactions.
3. **Progression à plusieurs voies** : personnage, équipe, collection, artisanat, exploration, réputation, maison/base et défis.
4. **Combat tactique** : types/éléments, rôles d'équipe, compétences, états, synergies, préparation, boss à phases et contre-stratégies.
5. **Monde vivant** : PNJ avec routines simples, quêtes à embranchements, événements locaux, rencontres et réactions à la progression.
6. **Expression du joueur** : personnalisation avatar/compagnons, maison ou refuge, décoration, collection exposée et choix esthétiques.
7. **Respect du joueur** : hors ligne en priorité, sauvegardes fiables, probabilités lisibles, progression sans pay-to-win ni grind artificiel.

## Synthèse des inspirations — principes à réinterpréter

| Référence | Leçon de design | Adaptation originale Leaf |
|---|---|---|
| Adopt Me! | lien affectif, soins, collection, maison et expression sociale | compagnons qui réagissent, refuge personnalisable, activités de soin utiles |
| Pet Simulator 99 | collection lisible, hatching, raretés, objectifs courts, zones à débloquer | index, collection exposée, œufs à tables transparentes, zones à maîtriser |
| Bee Swarm Simulator | collecte liée aux compagnons, outils, quêtes et zones | créatures spécialisées qui modifient récolte/exploration sans automatiser tout le jeu |
| Blox Fruits | exploration par zones, capacités, boss et progression de puissance | biomes, compétences de déplacement, boss à mécaniques et équipement |
| Pokémon / EvoCreo 2 | équipe complémentaire, types, exploration, quêtes, combats tactiques, évolution | synergies entre créatures, faiblesses élémentaires, évolution à choix et secrets |
| Chronomon | rythme ferme/exploration, collecte et combats | refuge cultivable et ateliers reliés aux matériaux des biomes |
| Shattered Pixel Dungeon / OneBit Adventure | donjons rejouables, objets à choix, risques et décisions | expéditions optionnelles à salles modulaires, récompenses et modificateurs |

Ces références ne donnent pas l'autorisation de reprendre leurs personnages, noms, graphismes, cartes, sons, textes ou marques. Tout le contenu Leaf doit être original.

## Boucles de jeu interconnectées

### Boucle courte (1–5 minutes)
Explorer un écran → repérer un point d'intérêt → combattre, récolter, aider un PNJ ou résoudre un mini-défi → obtenir une ressource/indice → voir immédiatement l'effet dans l'inventaire, la quête ou le monde.

### Boucle moyenne (15–30 minutes)
Accomplir une chaîne de quêtes → préparer une équipe → explorer une nouvelle sous-zone → découvrir un œuf/créature/recette → revenir au refuge → fabriquer, soigner, entraîner ou décorer → débloquer une nouvelle piste.

### Boucle longue
Compléter le codex → découvrir les variantes rares → maîtriser les donjons et boss → faire évoluer les compagnons → débloquer les régions et secrets → compléter les arcs narratifs et défis de maîtrise.

Aucune boucle ne doit se résumer à maintenir un bouton. Chaque activité doit avoir un choix, une observation, une stratégie ou une récompense qui modifie une autre partie du jeu.

## Systèmes majeurs

### Monde et exploration
- Monde composé de régions reliées, chacune avec identité visuelle, palette, ambiance sonore, ressources, créatures et danger.
- Cartes multi-couches : sol, décor, premier plan, collision, objets interactifs, zones de déclenchement.
- Passages secrets, objets à pousser, interrupteurs, ponts, clés, outils et capacités nécessaires à certains accès.
- Jour/nuit et météo influencent certaines apparitions, récoltes et rencontres.
- Carte du monde, mini-carte, journal de découvertes et points de voyage débloqués.

### Créatures et relation
- Fiche complète : portrait, sprite monde, rareté, éléments, statistiques, tempérament, habitat, compétences, histoire courte.
- États de compagnon : forme, énergie/confort et confiance ; système léger, sans punition de connexion manquée.
- Compagnon suiveur avec navigation simple et animations contextuelles.
- Créatures spécialisées : éclaireur, récolteur, protecteur, nageur, grimpeur, etc. Les capacités ouvrent des options plutôt que de rendre le joueur passif.
- Évolution par plusieurs voies : niveau, objet, lieu, amitié, choix ou quête ; conditions visibles.
- Variantes visuelles rares et codex avec silhouette inconnue.

### Œufs et découverte
- Œufs associés à un biome ou une activité, visuel et animation dédiés.
- Probabilités exactes consultables, poids validés, protection contre tables invalides.
- Éclosion scénarisée avec anticipation, révélation, portrait et ajout atomique à l'inventaire/codex.
- Possibilité de découvrir des créatures par exploration, quête et rencontre, pas uniquement par tirage aléatoire.
- Aucun doublon ne doit disparaître : conversion éventuelle clairement expliquée et configurable.

### Combat
- Combat tactique au tour par tour en équipe, lisible sur mobile.
- Initiative, portée, éléments, rôles, coûts/temps de recharge, altérations, protections et synergies.
- Boss avec phases et télégraphie des attaques ; le joueur peut apprendre et contrer les motifs.
- Équipement, consommables et préparation ont un impact réel.
- Récompenses contextualisées, journal de combat et aperçu des effets.

### Collecte, artisanat et refuge
- Ressources réparties par biome, outils et compétences adaptés.
- Mini-interactions variées : timing, observation, choix d'outil ou petit puzzle ; pas de tap spam.
- Recettes pour équipement, appâts, décorations, soins et améliorations.
- Refuge personnalisable : pièces, mobilier, enclos, jardin, exposition de créatures et ateliers.
- Les productions du refuge facilitent le jeu sans devenir une obligation de connexion.

### Quêtes et narration
- PNJ identifiables, dialogue à choix, quêtes principales, secondaires, contrats et histoires de compagnons.
- Objectifs composés : découvrir, fabriquer, combattre, aider, photographier, livrer ou résoudre.
- Suivi de quête et journal avec indices clairs.
- Les choix peuvent modifier récompenses, relations, accès ou dialogues sans bloquer la progression essentielle.

### Donjons, boss et événements
- Donjons à salles configurables : combat, piège, énigme, repos, coffre, mini-boss, boss.
- Modificateurs et chemins alternatifs pour renouveler les runs.
- Événements locaux hors ligne, déclenchés par calendrier local ou progression ; pas de faux événements serveur.
- Tours/défis de maîtrise en endgame, avec paliers et récompenses cosmétiques.

## Direction artistique professionnelle

- Pixel art haute lisibilité, cohérent à l'échelle 16x16 / 24x24 / 32x32 selon rôle.
- Silhouettes distinctes avant le détail ; animation anticipée et retour visuel à chaque interaction.
- Palette maîtrisée par biome, lumière et atmosphère ; effets de particules sobres.
- Décors avec profondeur par parallaxe, avant-plans, éléments animés et points focaux.
- UI mobile tactile : zones généreuses, hiérarchie claire, icônes cohérentes, fenêtres contextualisées, pas de rangées de boutons permanents.
- Animations nécessaires : idle, marche 4/8 directions, course, interaction, collecte, attaque, dégâts, victoire, sommeil, soin, éclosion, évolution.
- Assets originaux et remplaçables ; les chemins et métadonnées sont référencés dans le paquet.

## Architecture technique et édition

Le moteur expose des systèmes génériques : scène, entités/composants, rendu, caméra, tilemap, animation, input, collision, audio, dialogue, inventaire, quêtes, combat, créatures, crafting, météo, temps, sauvegarde et événements.

Le contenu de chaque jeu reste dans les fichiers du paquet :
- JSON pour données équilibrage et tables ;
- fichiers de scène pour cartes et placement ;
- spritesheets/atlas pour graphismes ;
- scripts LeafScript uniquement lorsque leur runtime existe et est testé ;
- ressources audio et polices avec références relatives.

LeafStudio2D doit proposer des inspecteurs adaptés (créatures, œufs, objets, cartes, compétences, quêtes, donjons) et un éditeur de valeurs avec validation et aperçu. Une modification dans l'inspecteur doit changer le jeu réellement lancé.

## Priorités de production

### Vertical slice indispensable
Village de départ + forêt attenante, personnage animé, joystick analogique, caméra, collisions, PNJ/dialogue, récolte à mini-interaction, inventaire, créatures visibles, œuf avec éclosion, équipe, combat tactique contre un ennemi, mini-donjon, sauvegarde multi-profils.

### Extension suivante
Refuge personnalisable, artisanat, météo, jour/nuit, quêtes à choix, boss multi-phases, seconde région et évolution.

### Contenu avancé
Plusieurs biomes, codex étendu, variantes, donjons à modificateurs, tour de défis, événements et fonctionnalités sociales après architecture serveur.

## Critères de qualité
- Le joueur sait toujours quoi faire, mais peut explorer librement.
- Chaque système nourrit au moins deux autres systèmes.
- Les menus ne remplacent jamais le monde jouable.
- Les actions ont animation, son, feedback et résultat persistant.
- Aucun bouton décoratif ou écran vide.
- Performances stables sur appareil Android modeste : chargement par zone, atlas, pooling, limites d'effets, sauvegarde non bloquante.
- Tout contenu éditable est validé avant lancement et les erreurs sont expliquées clairement.
