# Leaf of Legend 32.0.0 — Tous les jeux de Pierre complétés au maximum

Date : 31 décembre 2026. Demande de Pierre (23 h 33) : reprendre tous les jeux
envoyés depuis le 29 décembre et compléter au maximum.

## Ce qui change

- **Hub 🎮 Jeux 32** visible depuis le Menu (rangée des modes), Combat
  (Jeux 32 + Tower Defense) et Stratégie → Jeux 32. Navigation basse inchangée :
  Menu / Royaume / Œufs (Index) / Combat.
- **30 jeux jouables au doigt** (`Play32.java`, nouveau fichier, sprites
  détourés existants réutilisés, aucun asset nouveau, aucun effet permanent
  autour des pets) : tower defense à placement, arène cartes reliée,
  campagne idle, boss en vagues, capture, village social, village vivant,
  MMO simulé déplaçable, guilde & guerre, cuisine, mine, labyrinthe,
  expédition, roguelike à draft, pêche, quiz, alchimie merge, agriculture,
  clicker, mémoire, portes-énigmes, rythme, géo-quiz, course de pets,
  duel de deck, auto-battler, survie jour/nuit, construction & déco,
  histoire à choix, boutique tycoon.
- **Zéro bouton de probabilité** : les 23 modes anciens ouvrent leur vrai jeu
  (mapping `play32ForMode14`), les 6 modes 31 labyrinthe/cuisine/mine/
  expédition/roguelike/boss mondial aussi (`play32ForFeature31`). Le moteur
  garde `mode_play` pour compatibilité mais l'UI ne l'appelle plus.
- **Arène cartes reliée à la progression** : claim → `arena32_result`
  (identifiant de bataille unique, anti-double-claim), trophées selon
  couronnes, ligues Bronze→Titan Leaf avec promotion, coffre tous les
  10 couronnes, série de victoires, guerre de clan comptée. Affichée dans
  Stratégie → Jeux 32 et dans le hub.
- **Progression par jeu persistante** : parties/victoires/record/niveau par
  jeu, récompenses bornées selon score réel, anciens modes et compteurs 31
  reliés, passe de saison alimentée, record de vague TD.
- Checklist par jeu/famille : `CHECKLIST-32.md` (présent/partiel/manquant,
  limites honnêtes).

## Sauvegarde, package, certificat

- Package inchangé `com.leafvibe.leaf1game2d`, versionCode 320 / 32.0.0.
- Sauvegarde schéma 17, champs additifs `v32` ; ancienne sauvegarde sans `v32`
  et champs corrompus tolérés (testés). Installer par-dessus, sans désinstaller.
- Même keystore/certificat que les versions précédentes (route de build
  manuelle prouvée), seule permission VIBRATE, ABIs arm64-v8a + armeabi-v7a.
- LeafStudio2D et `games/` intacts (diff vide vs 31.0 vérifié). Assets et ressources identiques à la 31.0.

## Vérifications

- Vérificateur layout 32 : `tools/verify_layout_32.py` — 101/101.
- Tests moteur C++ : cas 32.0 ajouté (catalogue 30, résultats valides/
  invalides, score borné, arène trophées/coffre/anti-double-claim, sauvegarde
  v32 ancienne/corrompue). ctest 3/3, dragons 36 cas / 72 405 assertions.
- Compilation Java 17 : OK. Release 37 520 643 octets (environ 37,5 Mo),
  SHA-256 `68e88d973d9a699588ffdb6d72954f1570c375f28a11a5578d6f3a718d8d5e2e` ;
  Debug 42 611 971 octets, SHA-256
  `fcb1e5e2ee33c20cf3704922d2b2df8c5719e3e3032b7194387f287af157303b`.
- Porte dex Debug + Release : 1 004 classes définies, 1 176 types référencés,
  0 classe manquante hors framework, 0 classe R manquante (les deux APK).
- APK finale inspectée : package `com.leafvibe.leaf1game2d`, versionCode 320,
  versionName 32.0.0, label Leaf of Legend, seule permission VIBRATE,
  arm64-v8a + armeabi-v7a, zipalign OK, certificat SHA-256
  `d7788b6b…d01af3c` identique aux versions précédentes, icône 192×192
  présente dans l'APK, 80 GLB, 12 Ogg, 0 WAV.
- Aperçus `captures32` assemblés depuis les assets réels — pas des captures
  Samsung. Compilée/inspectée ne prouve pas l'ouverture sur le téléphone :
  test Samsung de Pierre attendu.

## Limites honnêtes

- Dresseurs, guilde, classements, marché, chat : simulés hors ligne, jamais
  de vrais humains ni de vrai multijoueur.
- Aucun vrai modèle IA 3D des 20 000 formes ; GLB procéduraux mono-nœud sans
  rig, animation racine ; bâtiments du raid en sprites détourés.
- Pas de mode voiture/Arduino/wallpaper littéraux (incohérents) ; course de
  pets à la place. Pas de combat d'action esquive type Soul Knight.
