# Leaf of Legend 36.0.0 — checklist corrections + Guerre 36

Pierre a testé la 35.0 : soucis à corriger, manque vs Clash of Lords /
Castle Clash / tous les autres jeux, avec priorité boucle Castle Clash
originale (base dense manipulable, héros/pets déployés depuis cartes, raid
territoire ennemi, bâtiments/murs/tours/ressources, compétences, butin,
étoiles, guildes, boss, donjons, arène). Aucun asset/nom copié, adversaires
simulés hors ligne.

## Soucis 35 corrigés
- [x] Hubs Jeux 32 / Légende 33 / Atelier 34 / Titans 35 : pleine largeur et
      pleine hauteur au-dessus de la navigation (avant ~50 % de l'écran).
- [x] Cibles tactiles Titans/Légende ≥ 5u (avant 2,6u ≈ 31 px).
- [x] Arène cartes / clan / fiche défense : cartes entièrement visibles et
      touchables au-dessus de la navigation (avant moitié cachée dessous).
- [x] Cinématique tap-to-skip modale, tutoriel modal, toast bloquant :
      plus aucun bouton fantôme sous un overlay.
- [x] Boutons défilants clippés sous l'en-tête non enregistrés ; chips menu
      clippées à leur fenêtre visible.
- [x] Navigation : voile 160/250 ms max, écran changé immédiatement
      (avant 1,1 s à chaque navigation), retour pendant transition OK.
- [x] Scroll : onglet/filtre/recherche → haut ; flèches préservent la
      position ; re-tap nav → haut ; clamp stable sans saut.
- [x] Menu dédoublonné : rails uniques, rangées tous modes, Quêtes ouvre
      vraiment les quêtes, aucun mode retiré, nav basse inchangée
      Menu / Royaume / Œufs (Index) / Combat.
- [x] Texte boutons ajusté à la largeur avec plancher, en-tête 3 colonnes
      bornées, toast ajusté.
- [x] Sauvegarde : échec de lecture ne peut plus écraser la partie
      (backup + copie corrompue + recovery), commit en pause.
- [x] Perf : invalidate selon écran (33 ms temps réel seulement),
      décodage images échantillonné, caches bornés.
- [x] Raid : déploiement sur tout le périmètre, destruction % murs
      pondérés 0,1, butin lié aux bâtiments de butin détruits.

## Systèmes 35 branchés pour de vrai
- [x] Runes/confort/recherche/garnison/production comptent dans puissance
      du royaume, défense, puissance pet et combat.
- [x] Anti-farm : quotas/coûts, refus avant paiement (saison, production,
      runes, meubles, action, duo).
- [x] Bannière 8 % moteur + pitié 10 + spark 30 : pet vedette réel ajouté.
- [x] Génome : vrai dragon créé, IV[6] + nature stockés sur l'individu.
- [x] Condition d'évolution : évolution réelle ou refus sans récompense.
- [x] Presets validés (IDs existants, chargement atomique).
- [x] Combat 3v3 : chaque pet vivant agit (ordre vitesse), cible choisie,
      switch, cooldowns par compétence.

## Guerre 36 — 48 systèmes jouables (Menu → Guerre 36, Combat → Guerre 36)
- [x] Guerre (8) : raid territoire ennemi butin/étoiles, éclaireur,
      défense base dense, artillerie, pièges, déploiement de cartes,
      jauge compétence héros, revanche ciblée.
- [x] Héros (8) : entraînement, talent, artefact, monture, serment, duel,
      forge héros, aura.
- [x] Base (8) : murs/tours/portes, ferme, mine, entrepôts, ouvriers,
      habitats, marché, énergie.
- [x] Guilde (8) : quête, don, boss de guilde, guerre de guildes,
      entraide, conseil, banquet, bannière.
- [x] Campagne (8) : chapitre, donjons en étages, tour, expédition, boss,
      trésor, escorte, arène des héros.
- [x] Collection (8) : index, fragments, chromatique, œuf mystère, arbre
      d'évolutions, trade, album, génétique.
- [x] Choix éclairé + timing, quota 3/jour, refus avant paiement, effets
      réels (puissance guerre branchée royaume/défense/raid, XP/lien,
      ressources, guilde, boss, fragments), journal, Légende alimentée.

## Vérifications
- [x] Tests moteur complets : 73 287 assertions / 43 cas (dont 4 cas 36).
- [x] Tests 36 ciblés relancés : 779 assertions / 4 cas.
- [x] verify_layout_36 géométrique + ops Java↔C++ : 23/23.
- [x] Debug compilée, porte dex 0 classe manquante / 0 R manquante.
- [x] Release compilée (47 514 582 octets, SHA-256 39cb1a22…8230d2), porte dex 0/0.
- [x] Package com.leafvibe.leaf1game2d, versionCode 360 / 36.0.0,
      label Leaf of Legend, icône présente, seule permission VIBRATE,
      ABIs arm64 + armeabi-v7a, zipalign OK.
- [x] Certificat identique 35.0 : d7788b6b…d01af3c (installer par-dessus).
- [x] Sauvegarde schéma 17, champs additifs v36 tolérants absent/corrompu.
- [x] LeafStudio2D et games/ identiques à la 35.0 (diff vide).
- [ ] Test Samsung de Pierre : ouverture, Menu, Guerre 36, raid, arène,
      fluidité — compilée/testée/inspectée ne le prouve pas.
