# Leaf of Legend 30.0.0 — pets 3D attaquent les villages, taille justifiée

Pierre: les 100 Mo sont-ils nécessaires? Sinon améliorer qualité graphique/
gameplay tous jeux; Castle Clash: voir pets 3D attaquer villages territoire
ennemi; développer max fonctionnalités, intégrer inexistant.

## Taille: non, 100 Mo pas nécessaires
Release 29.0: 98 955 765 octets. Release 30.0: 37 385 475 octets.
Assets 117 160 729 -> 41 245 829 (-64,8%): audio WAV->Ogg q6
(42,6->5,2 Mo, durées identiques), images à taille d'affichage réelle
(28,9->15,0 Mo), GLB sommets soudés/indices 16 bits/normales-UV
quantifiées (32,0->17,0 Mo, triangles identiques), inutilisés supprimés
(art/pets24, hero.jpg, icon.jpg, grep prouvé). Détail:
RAPPORT-30-AUDIT-TAILLE.md. Ogg stockés non compressés dans l'APK
(noCompress) pour openFd/MediaPlayer.

## Raid Castle Clash pets 3D
RaidFilamentView (Filament+gltfio): territoire ennemi complet, cartes
déploient pets GLB 3D animés (marche/vol/attaque lunging/recul,
projectiles 3D, impacts, compétences), max 12 GLB simultanés poolés,
1 chargement/frame (sprite détouré en attendant). Bâtiments/murs sprites
détourés posés au sol (aucun GLB bâtiment dans assets). Fallback sprites
29 puis Canvas si 3D échoue; HUD indique renderer actif et nombre pets 3D.
Logique Raid25.Battle inchangée: destruction/étoiles/butin/revanche/replay.

## Nouveautés modes (op moteur + UI onglet Modes + sauvegarde v30 additive)
Donjon quotidien élémentaire 3 essais, tour infinie boss/10 étages,
passe saison 28j/30 paliers, 20 succès, collection par élément,
pêche interactive timing 12 poissons, familier vivant (+XP réel),
synergies équipe nommées +25% max appliquées partout, quiz 24 questions
série bonus, boutons modes colorés selon chance. Évolutions mystère
nourriture/niveaux et fragments races secrètes conservés.

## Vérifications
ctest 3/3 (cas 30.0 51 assertions), verify_layout_30 19/19,
Debug+Release compilées, porte dex 907 définies/1079 référencées/
0 manquante hors framework/0 R manquante les deux, package
com.leafvibe.leaf1game2d versionCode300/30.0.0, VIBRATE seule,
arm64+armv7, zipalign OK, même certificat d7788b6b…af3c, icône 192
extraite vue, sauvegarde schéma17, LeafStudio2D/games diff vide vs 29.
Release SHA-256 c423d285ba7aa2b5976d0a7eeb15569a00558ebc4910bc8b52c2c117ed680124
Debug 42 415 363 octets SHA-256 00a5e9e7dee5a424387fd0000a136fd2278dd5dcbfc9bbde0868f9ec893ec7bd

## Limites
Aperçus assemblés assets réels, pas captures Samsung. Bâtiments raid
sprites détourés, pets GLB animation racine (mono-nœud sans rig).
Galerie Filament + musique + raid GLB à valider sur Samsung.
Installation par-dessus sans désinstaller.
