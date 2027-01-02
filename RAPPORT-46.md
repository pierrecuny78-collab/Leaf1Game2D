# Leaf of Legend 46.0.0 — rapport

Date : 2 janvier 2027. VersionCode 460, versionName 46.0.0.
Package inchangé `com.leafvibe.leaf1game2d`, même certificat
`d7788b6b…d01af3c`, sauvegarde schéma 17 + bloc additif `v46` tolérant
(absent/corrompu = défauts, partie gardée). LeafStudio2D (`studio/`) et
`games/` inchangés par rapport à la 45.0 (diff vide).
Installer **par-dessus l'ancienne, sans désinstaller**.

## Demande de Pierre appliquée

« Intégrer le plus de choses que possible, faire à ce que le menu déborde
pas de boutons, rassemble tout au plus, puis dans des interfaces mettre des
boutons pour éviter de vouloir aller tout en bas chercher des informations. »

## Audit boutons avant → après

- Menu 45 : 2 portails 4D/5D + 6 chips (Royaume/Raid/Adversaires/Arène/
  Bâtiments/Œufs) + 4 boutons (Invocation/Élevage/Style/Tout le reste) +
  6 actions pet = **18 boutons visibles** + nav 4. Doublons : Royaume et
  Œufs déjà dans la nav du bas.
- Menu 46 : recherche + 2 portails énormes + **5 hubs** (Royaume 9,
  Guerre 14, Pets 13, Jeux 6, Légende 8 entrées) + 6 actions du pet =
  **14 boutons visibles** + nav 4. Aucun mode perdu : 50 routes UI toutes
  atteignables (vérifié par script, un `case` par route), Invocation/
  Élevage & équipes/Style/Choisir mon pet vivent dans le hub Pets et la
  recherche.
- Interfaces : les rangées d'onglets du contenu (Œufs/Index/Élevage,
  Tous/Royaume/Habitats/Tours, tranches de niveau adversaires) sont
  retirées du contenu et vivent dans la barre rapide collante.

## Nouveautés 46

- **Menu borné** : toutes les boîtes calculées depuis largeur et hauteur
  utiles (portails, hubs, chemin du pet, barre d'actions proportionnelle,
  panneau hub borné entre hubs et barre du pet). Vérifié par simulation
  ratios 0,5 → 2,4 (portrait haut → paysage très large) : rien ne déborde.
  L'orientation reste paysage comme avant (le jeu est conçu paysage).
- **Hubs** : panneau par hub, favoris du hub d'abord, puis récents, puis
  le reste ; bandeau Favoris/Récents/Chercher en tête du panneau.
- **Recherche universelle** (écran 51) : modes (50 entrées, filtre hub,
  Tout/Favoris/Récents, ☆ pour épingler), tes pets possédés (fiche
  directe), bâtiments/habitats/tours (détail direct). Insensible aux
  accents (« oeuf » trouve Œufs).
- **Favoris et récents** persistés moteur v46 : favoris max 24, récents
  max 12 dédoublonnés, chaque ouverture de route nourrit les récents.
- **Barre rapide collante** sous l'en-tête dans toutes les interfaces à
  défilement : onglets contextuels (Œufs/Index/Élevage, bâtiments,
  tranches adversaires, stratégie, actions pets, actions combat) ou
  ancres de sections de l'écran (74 titres enregistrés), + ⬆ Haut +
  🔍 Chercher toujours visibles, barre de progression de lecture.
  Plus besoin de descendre tout en bas pour les infos/actions.

## Vérifications réelles

- `tools/verify_layout_46.py` : **12/12 OK** (version, menu rassemblé,
  recherche, barre rapide, doublons retirés, 50 routes atteignables,
  comptes hubs, bornes ratios).
- Test moteur ciblé 46 : **140 assertions vertes** (registre 53 routes,
  visit/fav/unfav bornes, inconnus refusés, recherche accents, sauvegarde
  v46 présente/absente/corrompue/sale). Non-régression 45 : 147 vertes.
- Tests scène et jeu : verts (exit 0). Suite dragons complète non lancée.
- APK Debug (61 664 824 octets) et Release (56 147 512 octets, ~54 Mo)
  compilées réellement. Porte dex sur les deux fichiers finaux :
  1 188 classes définies, **0 manquante hors framework, 0 R manquante**.
- Package, label, icône, zipalign et certificat vérifiés sur l'APK finale.
- Aperçus assemblés depuis les assets réels, **pas des captures Samsung**.
- Compilée/inspectée ne prouve pas l'ouverture sur le Samsung de Pierre :
  son téléphone reste le juge.

## Limites honnêtes

- Dresseurs, guildes, adversaires et arène simulés hors ligne, aucun vrai
  multijoueur. Aucun asset, nom ou musique copié.
- Les écrans plein écran spécialisés (Jeux 32, Légende 33, Atelier 34,
  Titans 35, Guerre 36, Sanctuaire 42, Dimensions 43, arène, raid) gardent
  leur navigation propre sans barre rapide 46 ; la recherche/favoris y
  mènent depuis le Menu.
- Orientation paysage conservée ; le layout est borné pour les ratios
  portrait dans les formules, mais le jeu n'est pas basculé en portrait.
