# Leaf of Legend 37.0.0 — rapport

## But (Pierre + audit 37)
Trop de boutons/doublons, impression Elvenar : consolider sans perdre de
contenu. Pets améliorés en nourrissant, évolution dès le seuil par
nourriture. Raid GLB prioritaire sur territoire ennemi, bâtiments simples.
Îles achetables directement, pets errants partout. Bâtiments qui changent
visuellement par palier. Héros chibi armurés originaux (codes des images
99–108 seulement, aucun asset copié), rotations/vues des pets.

## Consolidation
- Registre unique de routes : 5 catégories Royaume/Guerre/Pets/Jeux/Légende,
  38 routes, chacune une seule porte dans le Menu. Showcase invocation
  conservé à gauche, 5 grandes entrées à droite avec compteurs, routes de
  la catégorie choisie en bas. Rails et rangées défilantes supprimés.
- En-tête : 1 bouton (Retour), ressources touchables vers le portefeuille.
  Nav du bas 4 boutons inchangée (instruction durable de Pierre), masquée
  pendant le raid.
- Hubs renommés sans numéro : Jeux, Légende Vivante, Atelier Anime, Titans,
  Guerre (ids internes inchangés).
- Doublons retirés : ATTACK/Raid du HUD royaume (4 boutons restants),
  zoom ＋/－/🎯 (pincement), hub et grille de modes de l'écran Combat,
  panneau royaume = catégorie Royaume du registre, liste bâtiments en
  double dans Structures, boutons Équipe/Habitat/Élevage/Trade et
  Branches/Races de la fiche pet (vivent dans Pets).
- Aucun contenu supprimé : 43 écrans conservés, ops moteur 245 → 248
  (feed_batch, hub37, wander37 ajoutées, aucune retirée).

## Pets / évolution unique
- Une seule voie : nourrir → niveau du pet → évolution immédiate aux
  seuils 4/8/14/22/32/44/58/75, aucun coût en plus, aucun hasard, jamais
  le niveau joueur/royaume. `evolve`/`evolution_attempt` restent des ops
  de compatibilité sur la même voie ; l'épreuve Titans ne fait plus de
  stage++ parallèle.
- `feed_batch` ×1/×10/jusqu'au palier, aperçu coût exact et niveau final
  avant paiement, refus avant paiement si nourriture insuffisante.
- Fiche pet : forme X/9, bandeau 9 formes (futures en silhouette ?),
  touche le pet pour tourner (Face/Profil/Dos), armure chibi originale
  dessinée (épaulières, casque à cornes, yeux lumineux, arme énorme).
- Cinématique d'évolution originale : ancienne forme, pilier de lumière,
  flash, nouvelle forme armurée (bug +1 de stade corrigé).

## Raid
- Cartes liées aux vrais pets de Pierre (deck puis puissance) : nom,
  espèce, stade, lignée GLB et stade GLB réels (stade moteur 0–8 →
  GLB 1–5). Préchargement des GLB du deck au scout (borné 8, 1/frame).
- Éviction GLB réparée (un pet ami remplace un défenseur), budget 12 GLB.
- Périmètre dessiné = zone acceptée exacte (ellipse tout le tour) en
  Filament, OpenGL et repli Canvas.
- Base ennemie simplifiée : citadelle, ≤5 tours distinctes, coffre, mine,
  habitat, autel, portail, 16 murs. Bâtiments à l'échelle du palier,
  icône butin sur coffre/mine, couronne au palier max.

## Royaume / îles / bâtiments
- Écran Îles unique : pet sauvage, 25 îles achetables directement
  (aucun ordre, aucun niveau joueur, confirmation + coût gemmes),
  pets errants déterministes (3 par île, visibles avant achat, aussi
  dans le royaume 3D de l'île courante), îles thématiques, anneau et
  terraformage intégrés.
- Bâtiments : liste unique (catalogue manipulable + bâtiments du royaume
  en chantier + bâtiments simples), un bouton d'amélioration par bâtiment
  routé vers l'op historique, aucune sauvegarde fusionnée.
- Paliers rendus : taille/hauteur non plafonnées dans le monde 3D,
  bannière palier ≥3, cristaux ≥4, couronne dorée ≥5 dans les aperçus,
  échelle par palier dans le raid.

## Sauvegarde / identité
- Schéma 17 inchangé, bloc v37 additif tolérant (absent/corrompu OK).
- Package com.leafvibe.leaf1game2d, versionCode 370 / 37.0.0,
  certificat identique à la 36 (d7788b6b…d01af3c), installation par-dessus,
  ne pas désinstaller. LeafStudio2D (studio/) et games/ identiques à la 36.

## Vérifications réellement lancées
- Tests moteur : 44 cas, ≈73 236 assertions, tous réussis (balayage cas
  par cas + relances des cas corrigés ; cas 37 ciblé 47 assertions).
- verify_layout_37 : 32/32.
- Builds Debug et Release par la route manuelle existante.
- Dex gate Debug et Release : 0 classe manquante hors framework,
  0 classe R de bibliothèque manquante.
- aapt2 badging, zipalign, apksigner : package/version/permissions
  (VIBRATE seule), arm64 + armeabi-v7a, certificat identique 36.

## Limites honnêtes
- Compilée/testée/inspectée ne prouve pas l'ouverture sur le Samsung de
  Pierre : son test décide (Menu 5 entrées, fiche pet nourrir/rotation,
  raid périmètre + GLB au bon stade, îles directes, paliers bâtiments).
- Stratégie garde ses onglets internes (contenu simulations/formation) ;
  les portes principales passent par le registre.
- Rotation du pet au toucher (Face/Profil/Dos), pas un modèle 3D du pet
  individuel dans la fiche ; GLB réels en raid et royaume.
- Adversaires simulés hors ligne, aucun vrai multijoueur.
- Aucun push GitHub, your_files non remplacé (consigne de la mission).
