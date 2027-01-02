# Leaf of Legend 31.0 — checklist d'intégration exhaustive

Audit code/modes/écrans/commandes (231 ops moteur, 207 commandes UI,
0 bouton UI sans moteur) contre les références de Pierre : Castle Clash,
Clash of Lords 1/2, Clash of Clans, Clash Royale, Monster Legends,
Dragon City, Pokémon, Yo-kai Watch, Bubble Gum Simulator, Orbo,
Adopt Me, Idle Heroes, Summoners War et ses autres jeux.
Mécaniques originales seulement : aucun asset, nom ni musique copié.
Dresseurs/guilde/classements simulés hors ligne.

## Présent avant 31.0 (conservé, vérifié dans le code)
- Royaume : construction/placement/déplacement/stockage/suppression,
  bâtiments uniques avec intérieurs, layouts Défense/Attaque/Beauté,
  ouvriers et chantiers, accélération, personnalisation, districts,
  île agrandissable, terraformage, village vivant et métiers.
- Défense : tours gardiennes par élément, test de défense en vagues,
  armée entraînable, sorts de royaume, héros/talents/équipements.
- Raid : scout, reconnaissance, cartes déployées pets 3D GLB dans le
  royaume ennemi, compétences/ultimes, destruction %, étoiles, butin,
  replay, journal, ligues/divisions/promotion, guerre de clan
  (carte/étoiles/scout/replay), tournois, boss de guilde, visites.
- Pets : élevage 2 parents/chances/index combinaisons, habitats habités,
  nourriture/niveaux, évolutions mystère 10 stades, compétences,
  équipements/runes/reliques (catalogues), fusion, formes X/Y/Z,
  trade double acceptation anti-arnaque, marché/enchères, index
  2000×10, inventaire deck, titres attrayants, shiny/géant, familier.
- Modes : campagne/aventure méthodique, donjons, donjon quotidien,
  tour infinie, arène 3v3, arène cartes voies/ponts/élixir/couronnes,
  tower defense cartes, monde ouvert capture, village social
  (likes/livre d'or/visites), ville vivante, MMO minimap/monture/chat
  simulé, guilde complète, événements/calendrier, quêtes, passe de
  saison, succès, boutique/coffres/invocation x1/x10 garantie,
  mini-jeux (pêche timing, quiz, roue), synergies d'équipe.

## Partiel avant 31.0 → complété en 31.0
- Défense du royaume : tours présentes, mais ni pièges, ni murs
  renforcés dédiés, ni coffre-fort, ni château de clan/troupes données,
  ni bouclier achetable, ni journal d'attaques subies, ni revanche.
  → 9 entrées Défense 31.0 avec effets réels sur la défense et le butin.
- Laboratoire : bâtiments présents, pas d'arbre de recherches.
  → 4 recherches (Attaque/Défense/Production/Butin) permanentes.
- Runes/équipement/compétences : catalogues présents, progression
  limitée. → Runes, Équipement héros +, Livres de compétences,
  Éveil légendaire, Fabrique de sorts, Nurserie +, Antre d'élevage +.
- Production : collecte présente, pas de mines/fermes à cooldown,
  boost, accélération de chantiers ni autel de résurrection dédiés.
  → Mine de gemmes, Ferme royale, Boost 4 h, Accélérer chantiers,
  Autel de résurrection, Entraîner des troupes.
- Quotidien : quêtes/passe présents, pas de courrier, calendrier de
  connexion, marchand rotatif, amis/cadeaux, tickets de balayage,
  bonus d'étoiles. → 6 entrées Quotidien 31.0, une fois par jour.
- Modes manquants des références : labyrinthe du trésor, cuisine,
  mine de cristal, carte d'expédition, donjon roguelike, boss mondial.
  → 6 entrées Modes 31.0 jouables avec chances annoncées.

## Branchement corrigé en 31.0 (audit)
L'audit a trouvé `drawModesTab`/`drawIslandTab` jamais appelés : les
nouveautés 30.0, les 23 modes, le quiz, l'agrandissement d'île et le
terraformage étaient inatteignables. Corrigé : chip Menu « Modes 31 »,
onglets Stratégie « Modes 31 » et « Île », boutons Bubble Gum
(souffler/enchanter/potion) et boutique de guilde branchés.

## Manquant assumé (limites honnêtes, pas promis)
- Vrai multijoueur/serveur : tout reste simulé hors ligne.
- Modèles IA 3D des 20 000 formes : pipeline TRELLIS.2 prêt, aucun
  vrai modèle IA obtenu ; GLB actuels procéduraux mono-nœud sans rig
  (animation racine), bâtiments raid en sprites détourés.
- Rig articulé pattes/ailes, voix, cinématiques vidéo.
- Push d'assets binaires sur GitHub : connecteur texte UTF-8 seulement,
  binaires dans APK/sources/archive.

## 31.0 intégré : 38 fonctionnalités, entrée visible
Onglet Modes → « Nouveautés 31.0 » en tête, catégories Défense /
Recherche / Pets / Royaume / Quotidien / Modes, chaque carte avec
description, statut réel, coût et bouton (op moteur `feature31`).
Effets branchés : défense du royaume (pièges/murs/coffre-fort/
château/troupes/recherche Défense), puissance de formation
(recherche Attaque/runes/équipement/livres/éveil/sorts), butin
(recherche Butin), production (recherche Production + boost),
sauvegarde schéma 17 champs additifs `v31` tolérants.
