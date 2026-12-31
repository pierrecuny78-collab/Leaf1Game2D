# Leaf of Legend 26.0.0 — transformation visible

## Pourquoi
Pierre a testé la 25.0.0 (98 914 805 octets) et n'a vu aucun changement par rapport aux APK d'environ 25 Mo : les assets et modes semblaient cachés ou inaccessibles. La 26.0 ne se contente donc pas d'ajouter du contenu : elle refait les premiers écrans pour que tout soit visible et touchable dès l'entrée.

## Sources d'inspiration analysées (codes seulement, aucun asset copié)
- Images envoyées par Pierre le 31 décembre 2026 : village social saisonnier, ville vivante, arène pets 3v3, boss en vagues, campagne idle, monde MMO, raid de base, ligues, promotion, guerre de clan.
- YouTube `r9gCvlIjctQ` : Guild Clash comme mode central visible.
- YouTube `Z8Po03PVGUw` : héros, ville défendue, conquête de bases, modes PvE/PvP nombreux.
- YouTube `uylM1L9h8Sk` : royaume, héros uniques, synergies, arènes de guilde, campagnes, événements, défis quotidiens, guilde collaborative.
- Pinterest `pin.it/30RZNzXIl` : lecture publique refusée (403), non contournée ; aucun contenu repris de ce lien.

## Transformation visible
- **Menu (premier écran)** : Showcase hebdomadaire conservé à gauche, et 8 grandes tuiles imagées touchables à droite : Village social, Ville vivante, Arène 3v3, Boss vagues, Campagne idle, Monde MMO, Raid ennemi, Ligues/Clan. Invocation ×1/×10 et Inventaire/Élevage/Boutique visibles en bas.
- **Combat (premier écran)** : énorme carte Raid royaume ennemi avec biome, bâtiment et carte 25 affichés ; dessous Arène 3v3, Boss vagues, Campagne idle, Ligues/Clan ; puis équipe et anciens modes.
- **Royaume 3D HUD** : boutons Village social, Ville vivante, Magasin, Raid ennemi, Monde MMO, Manipuler.
- **Écran modes 26** : 8 onglets toujours visibles en haut de chaque mode, bannière avec biome + pet HD + carte du pack 25, puis contenu et actions propres au mode.
- Village social : saison du jour, likes aujourd'hui/total persistants, livre d'or, amis simulés, populaires, aléatoire, visites, mon village 3D.
- Ville vivante : ressources, quête du jour, événement, 6 bâtiments et NPC avec pets, collecter/quête/événement/ville 3D.
- Arène 3v3 : pets, cartes, PV, lancement combat, cartes d'arène, équipe.
- Boss vagues : boss énorme, barre PV géante, vague 1-20, classement dégâts, attaquer/rejoindre guilde/vague suivante.
- Campagne idle : héros/cartes, stage/vague, combattre/auto/coffre hors ligne/aventure.
- Monde MMO : minimap, portail, monture persistante, chat simulé hors ligne, quête, exploration/capture.
- Ligues & clan : Bronze → Titan Leaf, bonus de butin, promotion cinématique, carte guerre de clan, étoiles, scout, attaquer, replay.
- Raid : accès direct depuis Menu, Combat et Royaume vers cibles/scout/deck/déploiement 3D/butin/replay de la 25.0.

## Audit des chemins de clic
| Depuis | Touche | Arrive à |
|---|---|---|
| Menu | Village social / Ville vivante / Arène / Boss / Idle / MMO / Ligues | Écran mode 26 correspondant, onglets visibles |
| Menu | Raid ennemi | Cibles raid 25 (scout, deck, butin) |
| Combat | Grande carte Raid | Cibles raid 25 |
| Combat | Arène / Boss / Idle / Ligues | Écran mode 26 correspondant |
| Royaume 3D | Village / Ville / Raid / MMO | Mode 26 ou raid direct |
| Mode 26 | Onglet supérieur | Autre mode sans repasser par le Menu |
| Village | Mon village 3D | Royaume 3D |
| Ville | Entrer ville 3D | Royaume 3D |
| MMO | Portail | Monde ouvert exploration/capture |
| Ligues/Clan | Scout / Replay | Raid guilde, journal et replays |

## Conservation
- Même package `com.leafvibe.leaf1game2d`, même certificat, sauvegarde schéma 17 inchangée, installation par-dessus sans désinstaller.
- Navigation basse exacte : Menu / Royaume / Œufs (Index) / Combat.
- Style gacha anime fantasy japonais, pets IA originaux, aucun asset copié des jeux cités.
- Bots, amis, chat, guildes, ligues et guerres simulés hors ligne ; aucun vrai multijoueur.
- LeafStudio2D intact.

## Vérifications
- Vérificateur layout 26 : **47/47**.
- Tests moteur C++ : **ctest 3/3 réussis** (scene, game, dragons).
- Debug compilée : **103 879 157 octets**, SHA-256 `c27675c1a5c46c12f0d6de552f91274570a6d43d37bafae2138833c94807014d`.
- Release compilée : **98 927 093 octets** (environ 98,9 Mo), SHA-256 `78eb343f5f9a88d02f1d8ab455670d4e946f84396887fa28dd8e5e6075fd0ccb`.
- Porte dex Debug et Release : **822 classes définies / 990 types référencés / 0 classe manquante hors framework / 0 classe R manquante**.
- APK finale : package `com.leafvibe.leaf1game2d`, versionCode 260, versionName 26.0.0, label Leaf of Legend, seule permission VIBRATE, ABIs arm64-v8a + armeabi-v7a, zipalign OK.
- Assets dans l'APK : 93 fichiers raid25, 32 pets24, 80 GLB.
- Icône 192×192 extraite de l'APK et vérifiée visuellement : dragon noir autour de l'œuf magique.
- Même certificat que la 25.0 : `d7788b6b…af3c`.
- Aperçus avant/après assemblés depuis les assets réels et le layout 26 ; ce ne sont pas des captures Samsung. Compilée/testée/inspectée ne prouve ni ouverture, ni rendu, ni fluidité sur le Samsung de Pierre.
