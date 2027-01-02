# Leaf of Legend 31.0.0 — intégration exhaustive des manquants

Pierre : « Encore il manque des choses à intégrer. »
Audit complet code/modes/écrans/commandes vs références (Castle Clash,
Clash of Lords/Clans/Royale, Monster Legends, Dragon City, Pokémon,
Yo-kai, Bubble Gum, Orbo, Adopt Me, Idle Heroes, Summoners) :
231 ops moteur, 207 commandes UI, 0 bouton UI sans moteur.
Checklist présent/partiel/manquant : CHECKLIST-31.md.

## Intégré en 31.0 : 38 fonctionnalités, entrée visible
Onglet Modes → « Nouveautés 31.0 » en tête, catégories Défense /
Recherche / Pets / Royaume / Quotidien / Modes, carte par fonction
(description, statut réel, coût, bouton, op moteur `feature31`).
- Défense : pièges bombe/ressort/mine aérienne, murs renforcés,
  coffre-fort (protège le butin), château de clan + troupes données,
  bouclier royal 12 h cumulable 72 h, attaque subie simulée avec
  journal de défense, revanche contre le dernier attaquant.
- Recherche : Attaque/Défense/Production/Butin, bonus permanents
  branchés sur puissance de formation, défense, collectes, butins.
- Pets : runes, équipement héros +, fabrique de sorts, livres de
  compétences, éveil légendaire, nurserie +, antre d'élevage +.
- Royaume : entraîner des troupes, accélérer les chantiers (-30 min),
  boost de production 4 h x2, mine de gemmes et ferme royale
  (collecte toutes les 4 h), autel de résurrection.
- Quotidien : courrier de guilde, calendrier de connexion avec série,
  marchand du jour rotatif, amis simulés et cadeaux, tickets de
  balayage de donjon, bonus d'étoiles de raid.
- Modes : labyrinthe du trésor, cuisine royale, mine de cristal,
  carte d'expédition, donjon roguelike, boss mondial simulé.
Effets réels : défense du royaume (pièges/murs/coffre-fort/château/
troupes/recherche Défense dans kingdom_power), puissance de formation
(recherche Attaque/runes/équipement/livres/éveil/sorts), butin et
production bonifiés, passe de saison alimentée. Aucun doublon, menu
bas inchangé, aucun effet décoratif ajouté.
Sauvegarde schéma 17, champs additifs `v31` tolérants (ancienne
sauvegarde sans v31 et champs corrompus testés).

## Vérifications réelles
- ctest 3/3 (nouveau cas 31.0 : 38 entrées, défense, bouclier,
  attaque subie/revanche, troupes, quotidien une fois/jour, série de
  connexion, balayage, cooldowns collecte, sauvegarde v31).
- Vérificateur layout 31 : 40/40.
- Debug 42 509 571 octets + Release 37 438 723 octets (~37,4 Mo,
  taille optimisée 30 conservée) compilées.
- Porte dex Debug et Release : 913 classes définies / 1085 types
  référencés / 0 manquante hors framework / 0 classe R manquante.
- Package com.leafvibe.leaf1game2d, versionCode 310 / 31.0.0, label
  Leaf of Legend, seule permission VIBRATE, arm64+armv7, zipalign OK,
  80 GLB dans l'APK, icône 192x192 extraite et vue (dragon noir + œuf).
- Même certificat que 30.0 (d7788b6b…af3c) : installation par-dessus
  sans désinstaller, sauvegarde schéma 17 inchangée.
- LeafStudio2D et games identiques à la 30.0 (diff vide).
- Release SHA-256 8f76f125db0b8f2cede217f3e42b6c8ef0b71d37eaa05be3a3e1fce8a39a25af
- Debug SHA-256 fe280b6546f9b37ca300e1404618e6118262452e54e1c7bc359b3d03e08eee79

Audit : drawModesTab/drawIslandTab n'étaient jamais appelés (30.0
inatteignable) ; corrigé par chip Menu « Modes 31 », onglets Stratégie
Modes 31/Île, boutons Bubble Gum et boutique de guilde branchés.

## Limites honnêtes
Aperçus assemblés depuis les assets réels, pas captures Samsung.
Dresseurs/guilde/boss/attaques subies simulés hors ligne, aucun vrai
multijoueur. Bâtiments raid sprites détourés, pets GLB animation
racine sans rig. À valider sur Samsung : ouverture, onglet Modes
section 31.0, bouclier/revanche, collectes, sauvegarde conservée.
Installation par-dessus la 30.0, sans désinstaller.
