# Leaf of Legend 43.0.0 « Dimensions et corrections » — rapport

Demande de Pierre (1er janvier 2027, 20 h 17) : menu 2D déplaçable ou pet choisi gauche/droite, Royaume 3D, raid Castle Clash en carré/losange, monde MMO 4D, monde sauvage 5D, garder les jeux en améliorant les graphismes et en ajouter, œuf/élevage/index/inventaire/équipes par styles, Combat au style différent avec les jeux dedans, Royaume UI Castle Clash (personnalisation, améliorations, boutique, esprit Clash of Lords), plus de jeux nommés 1 VS 1, 3 VS 3…, pets pas trop Pokémon avec personnalisation différente, bug d'amélioration des pets, cartes de pets étendues.

## Ce qui a été fait
- **Menu 2D jouable** (premier écran) : village latéral IA original, ton pet choisi marche sur le chemin — boutons ◀ ▶, toucher le chemin, glisser horizontal ; retournement selon le sens, rebond de marche, changer de pet, Jouer/Nourrir/1 VS 1. Entrées en une rangée : Royaume 3D, Raid losange, MMO 4D, Sauvage 5D, Combat & jeux, Œufs (Index). Summon Showcase (taux réels, garantie ×10) gardé en panneau Invocation ; « Tout le reste » ouvre les 5 catégories, aucun mode perdu.
- **Royaume 3D** inchangé (Filament + repli OpenGL), HUD rassemblé : Raid losange, Boutique, Améliorer, Personnaliser, Placer, Îles, Visiter. Aucun bâtiment préplacé.
- **Raid losange** : la base ennemie est maintenant un carré tourné — plateforme en losange, murs en losange, périmètre cyan en losange exactement égal à la zone de déploiement acceptée (|x|/19 + |z+5|/13 ≥ 1). Caméra orbite 360°, zoom pincement, pan 2 doigts ; cartes du bas = uniquement tes pets possédés choisis.
- **Monde MMO 4D** : 4 couches de temps, échos récoltables, portails temporels ; dresseurs, guilde et boss visibles mais **simulés hors ligne** (aucun vrai multijoueur).
- **Monde sauvage 5D** : 5 dimensions (Forêt de cristal, Désert flottant, Récif sous bulle, Îles volcaniques, Aurore cosmique), radar d'esprits, capture-amitié.
- **Combat refait** : style arène-fête différent, tous les jeux dedans avec noms clairs 1 VS 1 … 6 VS 6, Arène cartes, Raid losange, Tower Defense, Boss géant, Course de pets, Capture ; les 30 jeux jouables et l'Atelier Anime restent accessibles.
- **Élevage & équipes** rassemblés par style : Œufs & Index, Élevage & amitié, Nourrir & évoluer, Inventaire, Équipes, Trade & titres.
- **Personnalisation des pets originale** : aura, accessoire, palette, traînée, sauvegardée par pet — pas une copie de Pokémon.
- **Bug d'amélioration corrigé** : cause trouvée — le calcul « nourrir jusqu'à l'évolution » plafonnait à 500 repas (moteur) / 200 (aperçu), alors qu'aux hauts niveaux il en faut plus de 1 000 : tu payais sans évoluer. Calcul exact maintenant, bouton honnête « Nourrir jusqu'à l'évolution • N repas • coût → Niv. », refus avant paiement si la nourriture ne suffit pas. Testé : pet niveau 58 → évolution niveau 75, transcendant refusé sans paiement, nourriture insuffisante refusée sans paiement.
- **Bug cartes étirées corrigé** : les artworks étaient forcés dans des carrés ; tout est maintenant en « contain » (ratio natif préservé, centré, jamais déformé) — cartes, pets, effets, arène, bande d'évolutions.
- 4 fonds IA originaux anime43 ; aucun asset, nom ou musique copié ; aucun achat réel.

## Vérifications
- Version 43.0.0, versionCode 430, package `com.leafvibe.leaf1game2d`, label Leaf of Legend, icône vérifiée dans l'APK.
- Release 54 127 647 octets, SHA-256 `0c4cc4a4a9a109a858eaa7b271dfcd6bb80f20a54904f93c139dc5c97304ecd9` ; Debug 59 546 655 octets.
- Même certificat que la 42.0 (`d7788b6b…d01af3c`) : installation par-dessus, sauvegarde conservée (schéma 17, bloc v43 additif tolérant).
- Porte dex Debug + Release : 1 126 classes définies, 1 298 types référencés, **0 manquante hors framework, 0 R manquante**. Zipalign vérifié, assets anime43 présents.
- verify_layout_43 17/17 ; tests scène + jeu OK ; test ciblé 43 : 29 assertions OK (déplacement borné, couches/portail, biome/radar, style, sauvegarde v43 absente/corrompue, nourrissage haut niveau).
- Aperçus assemblés depuis les assets réels, **pas des captures Samsung**. Compilée/testée/inspectée ne prouve ni l'ouverture, ni le rendu, ni la fluidité sur le téléphone : le test Samsung reste le juge. Installer **par-dessus** l'ancienne, sans désinstaller ; capture d'écran si un écran paraît bizarre.
