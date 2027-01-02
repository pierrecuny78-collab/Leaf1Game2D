# Leaf of Legend 20.0 — Summon Showcase, artworks IA, 2000x10

## Correction radicale demandée
- Ancien affichage pets géométriques retiré partout : drawDragonEx affiche désormais des artworks IA originaux style gacha anime fantasy JRPG (cartes/sprites détourés par cellule, aura, étoiles rareté, balancement), aucun cube/forme géométrique comme pet, repli placeholder élégant ✨ si asset absent.
- Monde 3D dynamique : plus aucun pet géométrique, aura dorée/élémentaire + étincelles; pets réels = artworks + galerie GLB Filament 16 lignées.
- Menu refait Summon Showcase : grande bannière événement hebdomadaire (rotation automatique chaque semaine), pet très fort Leafwyvern Ancestrale, duo Soleil/Lune, duo Épée/Bouclier, taux affichés (Légendaire 6%, Épique 12%, Rare 20%, Peu commun 28%, Commun 34%), invocation x1 12 gemmes / x10 100 gemmes, garantie Épique ou mieux en x10 (moteur C++), navigation pleine largeur sans superposition.
- Icône app originale : dragon noir enroulé autour d'un œuf magique cyan/or à feuille émeraude, générée par nous, densités mdpi→xxxhdpi, vérifiée dans l'APK finale.
- Environnement aligné gacha anime fantasy : nuit royale violette/émeraude, étoiles, bordures dorées, bannières painterly/cel-shading, royaume Filament 19 conservé.
- Aucun asset/nom/logo copié (pas de Dragon Egg etc.), designs originaux.

## 2000 pets jusqu'à 10 évolutions
Architecture : 2000 lignées × 10 stades = 20 000 formes.
Stades : œuf, bébé, enfant, jeune, adolescent, adulte, alpha, ancien, légendaire, transcendant; échelle, stats multiplier et compétence par stade dans le manifeste.
- Manifeste complet : packs/manifest-2000x10.jsonl + .csv (20 000 lignes), plan 40 packs familles de 50 lignées/500 formes.
- Packs téléchargeables/importables par familles, APK base + packs, cache LRU, suppression pack par pack, validation manifeste/hash, fallback artwork/placeholder.
- Taille totale estimée honnête : artworks seuls ~3,6 Go, GLB seuls ~7,0 Go, combiné ~10,6 Go; dépasser 1 Go accepté par Pierre, jamais tout dans l'APK.
- Sous-ensemble réel visualisable livré : 16 lignées artworks gacha + 3 bannières + 80 GLB (16×5 stades) + icône. Les 20 000 formes ne sont PAS toutes générées; pipeline TRELLIS.2/artwork prêt, statut par forme dans le manifeste.
- Index/arbre : 10 stades un pet à la fois dans l'écran Évolution, artwork qui grandit, noms de stades, compétence/stats par stade annoncés.

## Vérifications
- Tests moteur : 31 cas / 72 190 assertions.
- World3DTest budgets : Q0 18 702/24 000, Q1 26 138/34 000, Q2 36 764/48 000 (pets géométriques retirés = plus fluide).
- verify_layout_20 : 18/18.
- Sauvegarde schéma 17 inchangée, package inchangé, même certificat, LeafStudio2D intact.
- Compilée/inspectée ne prouve ni ouverture ni fluidité Samsung; installer par-dessus sans désinstaller.
