# Leaf of Legend 48.0.0 — checklist

Demande Pierre (2 janvier 2027, 02 h 47) : niveau 47 salué, pets à
faire au même niveau, bouton qui clignote sur le bâtiment quand il
faut récolter au maximum de la capacité, pas « je ne sais pas
combien de boutique », utiliser les pets de son inventaire pour
tous les jeux, intégrer le plus de fonctionnalités/gameplay/
graphismes. Mécaniques seulement, aucun asset copié, simulé hors
ligne, aucun achat réel.

## Audit 47 (code réel)
- Pets : 16 plans Models47, q1 stade 5 448-690 tris, animation
  racine, ombre de contact, pieds au sol.
- Récolte : habitats bank/bank_cap, anneau doré dès bank>=cap/2,
  ops collect/collect_habitat, aucun bouton clignotant au maximum.
- Boutiques : 20 portes/sections (SCR_SHOP, SCR_EGGS, magasin
  royaume shop16, guilde, cartes, marché/échange, HUD).
- Jeux : Play32 pets génériques par indices de sprites, Arena27
  owned45 partiel avec modulo, raid/combat déjà pets possédés.

## 48
- [x] Pets détaillés 16 plans, marques seed, accessoires par stade,
      sommeil/joie, budgets q0/q1/q2 mesurés, ancrage au sol.
- [x] Moteur v48 : harvest full/ready, récolte transactionnelle,
      tout récolter les pleins, équipes par jeu validées inventaire,
      expéditions 1/4/8 h, météo à bonus réel, shop48 onglets/comptes,
      sauvegarde additive v48 tolérante.
- [x] UI : badge Récolter clignotant au maximum projeté sur le
      bâtiment, compteur global + Tout récolter, jauges, boutique
      unique 7 onglets, anciennes portes reroutées, Play32/Arena
      pets d'inventaire, sélecteur équipes par jeu, expéditions,
      météo HUD, Menu 14 boutons + nav inchangés, routes 52.
- [x] Tests : modèles 39 350 contrôles, moteur [v48] 173 assertions,
      [v47] 174, layout 48 24/24, compilation Java exit 0.
- [ ] Debug + Release compilées, porte dex 0/0 fichiers finaux,
      package/versionCode 480/label/icône/certificat = 47.
- [ ] Aperçus honnêtes (rendus logiciels, pas captures Samsung).
- [ ] Archive coffre 48 + index, rapport, APK your_files.
- [ ] Push texte feature/leafdragons-cpp PR brouillon #4 sans fusion,
      ou blocage exact + manifeste prêt.
- [x] studio/ (LeafStudio2D) et games/ : diff vide prouvé vs 47.
