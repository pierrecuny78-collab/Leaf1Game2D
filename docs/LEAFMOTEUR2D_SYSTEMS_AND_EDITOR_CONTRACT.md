# LeafMoteur2D — systèmes moteur et contrat avec LeafStudio2D

## Principe
Le moteur ne contient pas les règles spécifiques de Leaf1Game2D. Il fournit des systèmes génériques et des composants de jeu activés par configuration. Le paquet de jeu reste la source de vérité.

## Systèmes à fournir
1. ProjectSystem : manifeste, chemins sécurisés, version de format, migration.
2. SceneSystem : scènes, transitions, chargement et déchargement.
3. EntityComponentSystem : entités, composants, systèmes et événements.
4. Renderer : sprites, tilemaps, atlas, couches, parallaxe, particules.
5. AnimationSystem : états, transitions, blending simple, events de frame.
6. InputSystem : joystick analogique, multi-touch, clavier, manette, remapping.
7. PhysicsSystem : collisions AABB/capsules, résolution, triggers, raycasts simples.
8. CameraSystem : suivi, dead-zone, limites, shake réglable.
9. AudioSystem : musique, SFX, bus, volume par catégorie.
10. UI/DialogueSystem : widgets déclaratifs, dialogue, choix, localisation.
11. DataSystem : JSON typé, validation de schéma, références d'assets.
12. Inventory/ItemSystem : stacks, équipements, capacité, recettes.
13. Quest/EventSystem : conditions, objectifs, récompenses, signaux.
14. CreatureSystem : données de créature, équipe, progression, relation, évolution.
15. CombatSystem : initiative, actions, effets, éléments, états, phases de boss.
16. WorldSystem : temps, météo, zones, points d'intérêt, spawn.
17. SaveSystem : trois profils isolés, sauvegarde versionnée, migration, backup atomique.
18. Diagnostics : console, erreurs de ressources, performance, validation projet.

## Contrat d'édition
Chaque propriété modifiable possède :
- identifiant stable ;
- type (bool, int, float, string, enum, asset ref, array, object) ;
- valeur par défaut et limites ;
- description localisée ;
- groupe d'inspecteur ;
- validation ;
- signal de changement et rechargement à chaud si sûr.

Les assets ont des métadonnées de taille, type, pivot, frames, fps, boucle, filtre et tags. Remplacer un fichier conserve sa référence logique si l'identifiant reste stable.

Les fichiers inconnus sont préservés. L'éditeur travaille sur une copie de sauvegarde et permet annulation/rétablissement. Le mode aperçu utilise le même runtime que le build.

## Contrat d'exécution
- Les scripts de jeu ne peuvent appeler que les API documentées.
- Les données sont validées au chargement ; erreurs affichées avec chemin et champ.
- Le runtime ne prétend pas supporter les capacités absentes du build.
- Aucun module réseau factice : le multijoueur attend un backend réel.
- Les opérations coûteuses et sauvegardes ne bloquent pas le thread de rendu.

## Tests automatisés minimaux
- parse manifeste et JSON ;
- référence asset manquante ;
- path traversal ZIP ;
- sérialisation/désérialisation des données ;
- migration de save ;
- inventaire et ajout de récompense atomiques ;
- tirage pondéré reproductible avec seed ;
- transitions de scène et collision ;
- import/export ZIP round-trip ;
- chargement d'un projet avec propriétés inconnues.
