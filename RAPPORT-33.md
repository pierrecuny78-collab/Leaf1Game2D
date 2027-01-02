# Leaf of Legend 33.0.0 — La Légende Vivante (cadeau 2027)

Date : 1er janvier 2027. Demande de Pierre : « Pour cette année donne moi
quelque chose d'incroyable de toi même que tu peux mettre dans le jeu. »

## Le cadeau

- **Arbre géant interactif** visible depuis le Menu (rangée des modes,
  « 🌳 Légende 2027 ») et le Royaume (bouton « 🌳 LÉGENDE VIVANTE 2027 »).
  Navigation basse inchangée : Menu / Royaume / Œufs (Index) / Combat.
- **12 mois / 4 saisons 2027** : chaque mois a son fruit, sa description et
  son objectif de sève. Toucher un fruit montre son détail ; le cueillir
  quand il est mûr donne or, nourriture, gemmes, fragments, orbes et un titre.
- **8 branches nourries par les vraies actions réussies** : raid & défense,
  capture, élevage & liens, Jeux 32, guilde, royaume, collection, aventure.
  Le moteur intercepte chaque commande réussie (raid, arène, capture,
  élevage, Jeux 32, guilde, bâtiments, invocation/trade, campagne/donjons…)
  et crédite sève, branche, mois, série de jours et faille. Une action
  refusée ne donne rien ; le farm répété d'une même commande ralentit.
  Toucher une branche lance le vrai mode qui la nourrit.
- **Constellation mémoire** : 8 branches × 5 étoiles (5/15/30/60/100 actions),
  toucher une étoile prête donne sa récompense, une seule fois.
- **Sylvaris, gardien original** : son style suit la branche dominante du
  joueur, 6 stades de la graine à la légende vivante, lien nourri par les
  soins au doigt (nourrir/jouer/entraîner) et par capture/élevage.
- **Quêtes personnalisées hebdomadaires** : branche fragile, signature de
  style, variété de modes, faille, lien du gardien, fruit du mois ; chaque
  quête lance le vrai mode et se réclame une fois par semaine.
- **Faille hebdomadaire** : 5 étapes combinant les modes (rotation par
  semaine), chaque étape se fait dans le vrai jeu, récompense à la traversée.
- **4 choix permanents** (couronne, saison du cœur, serment du gardien,
  constellation personnelle) : cosmétiques + bonus réels (puissance de
  formation, défense du royaume, butin, sève, soins, dégâts boss), gravés
  après confirmation, impossibles à changer.
- **Journal de souvenirs et titres** : premières feuilles, fruits, étoiles,
  failles, choix, sceaux et titres gagnés, conservés dans la sauvegarde.
- **Boss final annuel « Cœur d'Ombre 2027 »** : 1 000 000 PV, 12 sceaux
  brisés par la sève, dégâts des raids/aventures + 3 attaques au timing par
  jour (zone dorée), aucun pet perdu, titre et récompense à la victoire.

## Sauvegarde, package, certificat

- Package inchangé `com.leafvibe.leaf1game2d`, versionCode 330 / 33.0.0.
- Sauvegarde schéma 17, champs additifs `v33` ; ancienne sauvegarde sans
  `v33` et champs corrompus tolérés (testés). Installer par-dessus, sans
  désinstaller.
- Même keystore/certificat que les versions précédentes, seule permission
  VIBRATE, ABIs arm64-v8a + armeabi-v7a. LeafStudio2D et `games/` intacts.
  Assets identiques à la 32.0 (sprites détourés existants réutilisés).

## Limites honnêtes

- Dresseurs, guilde, classements : simulés hors ligne, aucun vrai multijoueur.
- Les fruits des mois futurs ne se cueillent qu'à leur mois ; la sève du
  mois courant vient des vraies actions de ce mois.
- Aperçus assemblés depuis les assets réels, pas des captures Samsung.
  Compilée/inspectée ne prouve pas l'ouverture sur le téléphone.
