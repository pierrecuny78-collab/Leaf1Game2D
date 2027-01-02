# Leaf of Legend 36.0.0 — corrections + Guerre 36 (boucle Castle Clash originale)

Pierre a testé la 35.0 le 1er janvier 2027 : soucis à corriger et manque
par rapport à Clash of Lords, Castle Clash et tous les autres jeux, avec
précision de s'inspirer au plus proche de Castle Clash pour comprendre.
Audit réel des 42 écrans, 223 commandes, hubs, raid, arène, moteur et
sauvegarde : le problème n'était pas un manque de modes mais l'empilement
et des systèmes déconnectés. La 36 corrige les causes et branche tout.

## Corrections visibles
Hubs 32–35 pleine largeur/hauteur au-dessus de la navigation (avant ~50 %
de l'écran), cibles ≥ 5u, cartes d'arène entièrement touchables, overlays
modaux sans boutons fantômes, boutons clippés intouchables, navigation
160/250 ms (avant 1,1 s), scroll stable et préservé, Menu dédoublonné sans
retirer aucun mode, textes ajustés, en-tête sans superposition, sauvegarde
protégée contre l'écrasement, invalidate et décodage images optimisés,
raid déploiement périmètre + destruction hors murs + butin lié.

## Systèmes branchés
Runes/confort/recherche/garnison/production comptent dans royaume, défense,
pet et combat. Anti-farm quotas/coûts refus avant paiement. Bannière pet
vedette réel, génome vrai dragon IV/nature stockés, évolution réelle ou
refus honnête, presets validés. Combat 3v3 : tous les pets vivants
agissent, cible, switch, cooldowns.

## Guerre 36
Menu → Guerre 36 et Combat → Guerre 36 : 48 systèmes jouables en 6
onglets (Guerre, Héros, Base, Guilde, Campagne, Collection), pondérés
boucle Castle Clash originale : base dense, déploiement de cartes, raid
territoire ennemi, murs/tours, jauge compétence héros, butin, étoiles,
guilde/boss, donjons, arène. Choix éclairé + timing, effets moteur réels,
puissance de guerre branchée défense/raid. Style IA anime titans 35,
aucun asset/nom copié, dresseurs simulés hors ligne.

## Vérifications réelles
- Tests moteur complets : 73 287 assertions / 43 cas, tous réussis.
- Tests 36 ciblés relancés : 779 assertions / 4 cas, tous réussis.
- verify_layout_36 géométrique + ops Java↔C++ : 23/23.
- Debug 52 786 134 octets et Release 47 514 582 octets compilées ;
  porte dex sur les deux fichiers finaux : 0 classe référencée manquante
  hors framework, 0 classe R manquante.
- Release SHA-256 39cb1a22b05fb54e80105c8c4732ebf50da79772fcb4e1d2ad7632c8ec8230d2.
- Package com.leafvibe.leaf1game2d, versionCode 360 / 36.0.0, label
  Leaf of Legend, icône présente, seule permission VIBRATE, arm64 +
  armeabi-v7a, zipalign OK, certificat identique 35.0
  (d7788b6b…d01af3c) : installer par-dessus, sans désinstaller.
- Sauvegarde schéma 17, v36 additive tolérante ; LeafStudio2D et games/
  identiques à la 35.0.

## Limites honnêtes
Compilée/testée/inspectée ne prouve ni ouverture, ni rendu, ni fluidité
sur le Samsung de Pierre : son test décide (Menu, Guerre 36, raid, arène,
combat 3v3, retour/scroll). Combats 3v3 plus rapides qu'en 35. Zone de
déploiement dessinée 3D encore surtout sud alors que le périmètre est
accepté. Aperçus assemblés depuis les assets réels, pas des captures
Samsung. Aucun vrai multijoueur, aucun modèle IA 3D nouveau.
