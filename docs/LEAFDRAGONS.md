# Leaf of Legend 17.0.0 — Filament PBR sans Godot (C++ natif, repli OpenGL)

## Nouveautés 17.0.0 (versionCode 170, sauvegarde schéma 17 inchangée)
- **Filament 1.71.2 de Google** (Apache-2.0, Maven Central) intégré dans
  l'APK actuelle, sans Godot : matériaux PBR précompilés (matc, pas de
  filamat embarqué), soleil avec ombres, lumière indirecte, ciel, bloom,
  brouillard, occlusion ambiante, FXAA, clear coat et émissif des cristaux.
- Même contrat caméra/avatar/picking que la 16.0 ; gameplay et sauvegarde
  schéma 17 inchangés, installation par-dessus sans désinstaller.
- Fluidité : base statique envoyée une fois, parties animées + dynamique
  déformées CPU à 20 Hz bornés, aucun rebuild du monde au geste/zoom.
- **Repli automatique** : si Filament échoue sur l'appareil, retour au rendu
  OpenGL ES 16.0 ; démarrage Canvas d'abord et mode sûr 15.1 conservés.
- Silhouettes monsties originales renforcées : wyvernes à membrane segmentée,
  quadrupèdes à crocs/crinière/mâchoire, carapacéons pinces/carapace/dard,
  serpents à nageoires ; aucun asset/nom copié des images de référence.
- Limites honnêtes : créatures toujours procédurales (pas de modèles sculptés
  texturés ni squelette), Filament non testé sur le Samsung de Pierre avant
  livraison, APK plus lourde (~10 Mo) à cause du moteur Filament ARM.

## Nouveautés 16.0.0 (versionCode 160, sauvegarde schéma 17, migration sans perte)
- **Menu lobby** (image 10 de Pierre, version originale) : profil et
  ressources en haut, coffres et minuteurs à gauche, emblème
  château/bouclier/dragons au centre, gros bouton Bataille, Magasin et
  Cartes à droite. Navigation du bas inchangée : Menu, Royaume,
  Œufs (Index), Combat.
- **Royaume manipulable** : catalogue unique de 12 bâtiments sans doublon,
  statistiques actuelles et suivantes (PV, DPS, portée, cibles, palier),
  Améliorer directement au clic sur un bâtiment en 3D, Entrer (intérieur
  propre à chaque bâtiment), Stocker, Supprimer (remboursement partiel),
  personnalisation thème/sol/bannière. Hôtel de ville protégé.
- **Magasin et inventaire de placement** : œuf compagnon, habitat, tour de
  défense, fontaine, arbre fruitier, carte ; les achats et bâtiments
  stockés se placent en 3D depuis l'inventaire.
- **Animations de marche** : bras/jambes du héros et des dresseurs, pattes
  des pets en opposition dans le shader (parties 8/9), sans reconstruire
  le mesh pendant les gestes.
- **Habitats habités** : les pets placés marchent dans leurs habitats,
  visibles en 3D ; pet sauvage concret à approcher, affaiblir puis
  capturer, placé ensuite dans son habitat.
- **Boss de guilde 3D** : Titan Leaf visible avec couronne et arène,
  participants dresseurs/pets autour, rejoindre/attaquer, quêtes, dons,
  coffres et boutique de guilde. Hors ligne : personnages du jeu, pas de
  vrais humains ni de vrai multijoueur.
- **Visites de royaumes** d'autres dresseurs et **arbre d'évolutions**
  complet d'un pet à la fois : 5 stades × 6 branches = 30 combinaisons,
  pour chacun des 2 000 pets.
- Démarrage sûr 15.1.0 conservé (Canvas avant OpenGL, mode sûr, journal).

## Nouveautés 15.1.0 (versionCode 151, sauvegarde schéma 16, migration sans perte)
- **Crash d'ouverture 15.0 corrigé** : cause exacte prouvée dans le code,
  `scroll = scrollFor(screen)` était initialisé avant `scrollByScreen`,
  donc NullPointerException pendant la construction de l'Activity, avant
  `onCreate`. Ordre corrigé, accès null-safe, Canvas affiché avant OpenGL,
  GL différé, marqueur de démarrage incomplet -> mode sûr Canvas au
  lancement suivant, erreurs de démarrage/dessin isolées avec écran lisible
  et journal, sauvegarde jamais effacée par le mode sûr.
- **Graphisme/gameplay 15.1** : cartes/boutons en relief dégradé, éclat de
  récompense, créatures écailles/fourrure/joues/sourcil/collier-gemme,
  bâtiments assises/tuiles/volets/enseigne, arbres fruitiers, rochers
  mousse/cristal, fleurs/herbes, terrain plus vert, pets 3D collier/écailles.
  Détails bornés par qualité pour tenir les budgets triangles.
- **Navigation du bas exactement 4 boutons** : Menu, Royaume, Œufs (Index),
  Combat. L'Index vit avec les Œufs et l'Élevage (onglets), retiré de
  l'inventaire ; l'inventaire (pets, équipes, trade façon Adopt Me) reste
  accessible depuis le Menu et le Combat.
- **Supprimés** : taps à bulles (Adopt Me = trade + inventaire), bouton Îles,
  ports des 25 îles, bouton Habitats, vues 2D. Les îles s'achètent
  directement dans le monde ouvert 3D. Anciennes données conservées en
  sauvegarde pour migration, plus aucune entrée visible.
- **Menu tour complète** : actualités, échanges, inventaire, trade, quêtes,
  magasin, campagne, monde ouvert, forge, stratégie par étages.
- **Royaume** : boutons Paramètres, Profils, Magasin (pets, bâtiments,
  décorations), Campagne (donjons, arènes, guilde), monde ouvert, forge.
- **Scroll préservé** : mémoire de défilement par écran ; les flèches de
  listes (œufs, équipe, index, titres…) ne reviennent plus en haut.
- **Monde ouvert** : pets sauvages animés (apparition, attaque, capture,
  fuite), chance de capture affichée, compagnons, achat d'île sur place.
- **Élevage refondu** : parents visibles dès l'entrée, boutons Résultats
  possibles, Relancer, Index des combinaisons, Événements & chances
  (commun + rare = 100 %, parents requis affichés).
- **Aventure méthodique** : grille chapitres × 12 nœuds, boss tous les
  4 nœuds, étoiles quasi sans plafond, sans long balayage vertical.
- **Combat complet** : attaques de royaumes guilde/mondial, tournois,
  guerres de boss, visites de royaumes et replays — simulés hors ligne,
  jamais de vrais joueurs.
- **Forge & personnage** : forge pet/arme/armure/amulette/monture/familier,
  style/couleur/titre du personnage personnalisables.
- **Cartes** : tower defense à cartes et arène à cartes (déploiement
  simulé hors ligne).
- **Complément images** : équipe 6 grandes créatures médailles/rangs,
  calendrier hebdo (raids, ombre, méga, heure de raid, spotlight,
  découvertes), arène cartes lanes coût/prochaine/poubelle, victoire
  couronnes/coffre/rejouer, fiche héros, autel x1/x3 chances affichées,
  guerre de clan carte/étoiles/scout/replay, magasin de cartes rotation
  quotidienne, ligues/divisions/bonus, ouverture de coffre quantités.
- **Schéma 16** : champs v15 persistants, migration depuis schéma 15 sans
  perte, champs corrompus tolérés. Installation par-dessus, sans désinstaller.
- **Preuves** : tests C++ dont cas 15.0, `tools/verify_layout_151.py`,
  porte Debug/Release 0 classe manquante, LeafStudio2D intact. Ouverture,
  fluidité et rendu restent à valider sur le Samsung de Pierre.

# LeafDragons 11.0.0 — variété, menu podium, index décoré, guilde vivante (C++ natif, sans Godot)

## Nouveautés 11.0.0 (versionCode 110, sauvegarde schéma 12, migration sans perte)
- **Variété pets** : couche maillée supplémentaire par graine — 6 matériaux
  (écaille, cristal, fourrure, plume, métal doré, brume), 9 accessoires
  (nœud bébé, collier gemme, écharpe, épaulière, fleur, halo, médaille,
  brassard runique, cape), 8 mutations (aile supplémentaire, gemme frontale,
  cristaux dorsaux, nageoires de joue, double corne, orbe compagnon, anneaux
  d'aura, barbilles), 6 visages (sourcil, cils, pupille étoile, langue,
  croc, joue), teinte de palette propre à la graine et rareté ressentie.
  Toujours uniquement des triangles GL_TRIANGLES clippés : aucun carré.
  2 000 signatures distinctes prouvées, aperçu comparatif régénérable avec
  `tools/CreaturePreview.java`.
- **Menu façon idle-RPG original** : héros et pets sur podium central,
  ressources en haut, cartes latérales événement/quêtes avec notifications
  (quêtes prêtes, œufs prêts), village de bâtiments cliquables autour,
  barre de navigation claire (Menu, Royaume, Inventaire, Index, Œufs,
  Équipe, Îles, Combat, Guilde). Aucun asset copié.
- **Index de dingue décoré** : livre de collection, anneaux de progression
  (vues / possédées / types), étoiles de rareté, indices pour silhouettes
  (ère, élément, source), tri catalogue/rareté/nom/puissance/ère, filtres
  et recherche conservés, récompenses de complétion, cartes premium.
- **Arbre de vie / reproduction** : généalogie persistante (parents,
  grands-parents, descendants, génération), compatibilité %, traits hérités
  avec chances, lignée affichée, suggestions de couples, historique des
  œufs de lignée. Chances des bébés : total exactement 100 %, aperçu =
  tirage réel.
- **Archipel supprimé** : remplacé par la **route structurée des 25 îles
  finies** (chemin serpentant, île actuelle/prochaine/verrouillée, voyage
  par la route). Déplacement joueur : joystick + toucher destination
  (marqueur, marche automatique), chemins de pierres, mini-carte (toi,
  dresseurs simulés, destination), retour menu, bâtiments/NPC interactifs.
- **Dresseurs simulés vivants** : style, objectif, préférence, deck visible,
  collection, humeur, présence en ligne, progression % vers le niveau
  suivant, gains récents, contribution, dialogues, aide/cadeau/défi/trade/
  enchères, journal d'activité. Toujours annoncés simulés hors ligne.
- **Guilde visible** : hall dédié, bannière personnalisable (12), membres
  avec avatar/rôle/niveau/contribution/présence/aide, chat simulé avec
  réponses, boss, guerre simulée, quêtes coopératives, boutique de guilde,
  classement des guildes.
- **Schéma 12** : généalogie, guilde vivante, journal, historique de lignée,
  destination avatar ; migration depuis schéma 11 et anciennes sauvegardes
  sans perte, installation par-dessus sans désinstaller.
- **Preuves** : tests C++ (dont cas 11.0 généalogie/guilde/dresseurs/route/
  destination/migration), `tools/CreatureMeshTest.java` (2 000 signatures),
  `tools/verify_layout_11.py`, porte Debug/Release 0 classe manquante,
  LeafStudio2D intact. Le rendu final reste à valider sur le Samsung de
  Pierre.

# LeafDragons 10.1.0 — créatures maillées OpenGL, correction graphique définitive (C++ natif, sans Godot)

## Nouveautés 10.1.0 (versionCode 101, sauvegarde schéma 11 inchangée)
- **Cause des carrés 8.0–10.0 identifiée et supprimée** : le sprite SDF plein
  cadre calculait la silhouette dans le fragment shader avec des smoothstep à
  bords inversés (résultat indéfini en GLSL ES) ; sur le pilote Samsung, le
  masque alpha devenait plein cadre selon la graine/le plan corporel. Aucun
  réglage n'aurait été fiable : le SDF est abandonné.
- **Maillage triangulé** (`CreatureMesh.java`, Java pur testable hors ligne) :
  corps, tête, museau/bec, cornes, oreilles, antennes, ailes festonnées,
  pattes/griffes, queue, ventre en plaques, écailles, motifs, yeux, aura en
  anneaux et particules — uniquement des triangles colorés par sommet
  (dégradés, lumière, contour, ombre elliptique), dessinés en GL_TRIANGLES.
  Hors de la silhouette, aucun triangle : un carré plein est impossible.
  16 plans corporels, 2 000 graines distinctes prouvées par signature,
  stades bébé → transcendant en taille et détails croissants, œufs à
  12 familles de motifs + fissures d'éclosion, silhouette des non-découvertes.
- **Clip exact partout** : chaque sprite porte le rectangle de sa carte, de
  son panneau d'île ou de sa colonne de combat ; intersection bornes/clip/
  surface, culling au scroll, glScissor par sprite. Jamais de GL sur
  l'en-tête, la navigation, les boutons, les bandeaux ni les fiches
  (zones d'exclusion), transition/tutoriel sans overlay. Une seule source
  visible, repli Canvas complet si GL indisponible.
- **Graphisme renforcé** : fonds de cartes élémentaires (dégradé, halo,
  rayons, points), arène avec foule/piliers/torches/sable/lumière, île avec
  îles lointaines, oiseaux, pierres du chemin, écume, arbres, menu village
  avec profondeur. OpenGL 2.5D procédural triangulé, pas de modèles 3D.
- **Layout** : noms de combat/index/inventaire bornés à leur colonne
  (rétrécissement auto, aucun chevauchement), ressources compactes visibles
  en entier, arbre d'évolution avec les 5 vrais stades et textes complets.
- **Preuves** : `tools/CreatureMeshTest.java` (2 000 graines distinctes,
  triangles non dégénérés, bornes, 16 plans x 5 stades, œufs/aura/portail),
  `tools/verify_layout_101.py` (43 vérifications), tests C++ inchangés
  schéma 11, LeafStudio2D intact. Le rendu GL final reste à valider sur le
  Samsung de Pierre (installation par-dessus, sans désinstaller).

# LeafDragons 10.0.0 — village-menu, 25 îles libres, créatures OpenGL (C++ natif, sans Godot)

## Nouveautés 10.0.0 (versionCode 100, sauvegarde schéma 11, migration sans perte)
- **25 îles finies** : catalogue fixe 0-24, progression séquentielle, niveau
  requis, coût en gemmes gagnables, thème/dimensions/bonus propres, archipel
  borné à 25 nœuds. Anciennes îles au-delà de 25 : placements conservés sur la
  dernière île, rien perdu.
- **Placement libre sans quadrillage** : habitats/bâtiments/décors en
  coordonnées libres fx/fy 0..1000, collision douce par distance, rotation,
  ranger/vendre protégés. Migration grille x/y -> fx/fy automatique, anciens
  payloads x/y toujours acceptés.
- **Créatures et œufs OpenGL ES** : overlay transparent (RGBA, clear alpha 0,
  discard alpha faible, aucun fond plein écran), une seule source visible par
  créature/œuf, Canvas garde décors/cartes/texte. Si OpenGL n'est pas prêt ou
  échoue : repli Canvas complet et jouable, jamais les deux à la fois.
- **2 000 créatures, arbre visible pour chacune** : 5 stades petit -> jeune ->
  adulte -> ancien majestueux -> transcendant (échelle, style, classe, rareté,
  % de chance), 6 branches avec cible/style/classe/rareté et résultats
  succès/partiel/instable/reste somme 100 %, pitié et garantie après 5 échecs,
  créature jamais perdue. Graine visuelle unique par espèce.
- **40 œufs** : ères, îles, éléments, décors, événements (jour/semaine/saison/
  festival/nuit), exclusifs (donjon/guilde/tournoi), secret du Cœur Leaf.
  Chacun avec catégorie et fond de décor propre, chances exactes somme 100 %,
  pitié épique+ 30e / légendaire-secret 100e, shiny/géant, x1/x3/x10.
- **Trade actualisable et recherchable** : bouton Actualiser (nouveaux
  dresseurs simulés), recherche par mot/élément/rareté, tri par valeur/niveau,
  offres cohérentes avec le niveau du joueur, double acceptation + compte à
  rebours + confirmation, favoris/compagnons/verrouillés/équipés protégés.
  Bots, marché, guilde et classements restent simulés hors ligne.
- **Main menu village** : bâtiments cliquables étiquetés (boutique équipements,
  arène, tour de défense, forge, ferme, portail d'œufs, bibliothèque, marché
  d'échanges, guilde, donjon, habitats, élevage, port des 25 îles, atelier
  deck), HUD minimal, Retour/Menu/Repasser conservés.
- **Mécaniques inspirées des jeux de Pierre (269 h), originales, aucun asset
  ni nom copié** : héros idle/campagne (Heroes Wars, Idle Heroes, Tap Heroes),
  deck de cartes (Black Deck, Phobies), city builder libre (Elvenar, Monster
  Legends), ferme/merge (Idle PokePet Farm, DragonSky), arène en lignes
  (Clash Royale, Summoners War), invocation/portail (Summoners Era, Magic
  Rush), tower defense (Castle Clash, Arcane Arena, The Tower), survie/post-apo
  et pixel RPG (Days After, Rune Sands, Soul Knight), collection/évolutions
  (Coromon, Mutants, Dragon Village), trade/guilde simulés (Adopt Me),
  œufs événement/exclusifs (Bubble Gum Simulator). Tout est accessible depuis
  les bâtiments du village, sans écran inutile.
- Aucun achat réel, aucune publicité, aucune lootbox payante : monnaies
  gagnables en jeu. LeafStudio2D intact. Installation par-dessus sans
  désinstaller (même certificat) pour garder la sauvegarde.


## Nouveautés 9.0.0 (versionCode 90, sauvegarde schéma 10 inchangée)
- **Correction affichage (retour Samsung 30 déc.)** : cause des superpositions
  et carrés de couleur = fond OpenGL plein écran semi-transparent (alpha
  0,34-0,92) posé AU-DESSUS de l'interface Canvas + chaque créature dessinée
  deux fois (Canvas + sprite GL géant ~3,1x la taille demandée). Correction :
  couches strictes fond GL opaque DERRIÈRE < île < structures < créatures
  Canvas (une seule source visible) < effets < UI ; aucun sprite GL, aucun
  voile sur l'interface, `discard` alpha faible, surface opaque, pas de
  Z-order on top, HUD superposé sur la scène supprimé. Repli Canvas complet
  si OpenGL échoue. Vérifié par `tools/verify_layout_9.py` (18/18).
- **Échelle paysage** : hauteur de design 76-88 unités (avant 58-72), tout
  ~20-34 % plus petit selon le ratio (16:9, 19.5:9, 21:9, tablette vérifiés),
  texte/boutons plafonnés, en-tête et navigation pleine largeur.
- **Vrai main menu** : titre, île isométrique et créatures animées, profil,
  ressources, cadeau du jour, Continuer + accès direct Royaume / Inventaire /
  Index / Œufs / Équipe / Monde / Combat / Îles / Élevage / Explorer / Trade /
  Évolutions / Construire / Boutique / Âges / Réglages. Chemin clair partout :
  boutons Retour / Menu / Repasser + fil d'Ariane, historique de navigation
  (bouton retour Android = écran précédent, puis menu, puis quitter).
- **Royaume presque 3D en 2D** : vue isométrique 2.5D, tuiles losange 12x8
  (même grille que la sauvegarde), bâtiments en volume (faces, toit, ombre,
  fenêtre), falaise, chemins, rivière et pont en bois, tri de profondeur,
  pan/zoom, sélection d'un bâtiment avec fiche (Entrer / Tourner), déplacement
  en touchant une case libre, habitats vivants, nurserie, créatures et
  habitants qui marchent sur les chemins, parallaxe nuages/eau, météo
  (pluie/neige/brume) et jour/crépuscule/nuit selon l'heure.
- Mécaniques des jeux de collection conservées et accessibles depuis le menu
  (habitats/reproduction, arène/donjons, routes/capture, médaillons/compagnons,
  cartes deck, arbre d'évolutions, royaume/raids, trade sécurisé, œufs à
  chances exactes, monde/pouvoirs) ; aucun asset/nom copié, aucun achat réel.
- Sauvegarde schéma 10 inchangée : migration 1.0-8.0 sans perte, test
  déplacement grille iso ajouté. LeafStudio2D intact. Test Samsung = juge final
  (shaders non compilés sur vrai contexte GL dans la VM).

## Nouveautés 8.0.0 (versionCode 80, sauvegarde schéma 10)
- **Vrai rendu OpenGL ES 2.0** intégré à l'APK actuelle : `LeafGLView`
  (`GLSurfaceView`, EGL RGBA8888 translucide, `RENDERMODE_WHEN_DIRTY`),
  shaders GLSL ES 1.00 procéduraux sans texture ni asset. Créatures SDF
  2.5D (16 plans corporels, lumière, contour, ombre, aura, particules
  élémentaires, holo rareté/shiny, silhouette d'index), œufs, portails,
  fond île parallaxe ciel/eau/nuages, fond boutique d'œufs et animation
  d'éclosion (tremblement, fissures lumineuses, burst, révélation).
  Qualités Calme/Équilibré/Élevé bornées (~10/30/60 fps, sprites plafonnés),
  repli Canvas automatique si OpenGL ou un shader échoue, contexte GL
  recréé sans crash. Ce n'est pas de la vraie 3D à modèles 3D.
- **Paysage décompacté** : navigation permanente Royaume / Inventaire /
  Index / Œufs / Équipe / Îles / Combat / Monde, rail latéral sur les
  écrans clés, gros boutons tactiles et panneaux larges.
- **Grand inventaire deck plein écran** : cartes pets animées OpenGL,
  bordure de rareté, niveau, shiny/géant, type/archétype, élément, ère,
  multiplicateur, valeur de trade, doublons, équipé/favori/verrouillé ;
  recherche, filtres, tris, sélection multiple, fiche détail à droite,
  équiper/déséquiper 6 slots, meilleur deck automatique, fusion des
  doublons protégée, accès échanges.
- **Index visible séparé** : bouton permanent, 2 000 espèces et
  1 000 archétypes, découvert/silhouette, progression par ère (et moteur :
  élément/type/rareté), récompenses de complétion récupérables, fiche avec
  source œuf/habitat/évolution.
- **Boutique d'œufs** (mécanique générique de collection, aucun nom/asset
  copié) : 17 œufs (8 ères, 8 îles thématiques, 1 événement limité
  hebdomadaire), prix en or/gemmes gagnables, pets possibles en cartes,
  chances exactes en pour-mille sommant à 100 % (commun → secret),
  shiny/géant/méga-géant/variantes limitées, charges de chance gagnables,
  pitié épique+ au 30e et légendaire/secret au 100e, achats x1/x3/x10
  remisés, auto-éclosion ou nurserie, animation d'éclosion OpenGL,
  historique, index mis à jour, mondes verrouillés par puissance de deck,
  confirmation des gros achats, solde jamais négatif. Aucun argent réel,
  aucune publicité, aucune loot box payante.
- **Multiplicateurs de deck réels** : les 6 pets équipés augmentent
  l'or (habitats et combats), les gemmes, l'XP joueur et la puissance de
  combat, bornés ; rareté, niveau, étoiles, rang, grade, shiny, taille,
  forme et lien comptent.
- **Sauvegarde schéma 10** : migration 9 -> 10 sans perte testée ; les
  anciens dragons deviennent les pets de l'inventaire, un deck initial est
  équipé automatiquement si aucun deck n'existait. LeafStudio2D intact.
  Installer par-dessus la 7.0.0, sans désinstaller ; le Samsung de Pierre
  reste le juge final, notamment pour la compilation des shaders GL.

# LeafDragons 7.0.0 — âges, royaumes, 1 000 archétypes (C++ natif, sans Godot)

## Nouveautés 7.0.0 (versionCode 70, sauvegarde schéma 9)
- **Paysage dimensionné** : zone sûre, échelle selon ratio téléphone/tablette,
  textes ajustés à la largeur, HUD compact, mode calme et chargements
  rapides/normaux/réduits réglables (Monde → Réglages).
- **Chargements thématiques** : démarrage, donjons, bâtiments/habitats,
  zones, îles, ères, raids/défense et écrans principaux, avec île originale,
  dragons de la collection, barre et astuce ; transitions courtes, jamais
  bloquantes en mode réduit/calme.
- **Toutes les îles visibles** : panorama de l'archipel (îles possédées,
  prochaines îles en gemmes et 8 îles thématiques), ponts/nuages, animaux
  visibles sur chaque île possédée, zoom/pan, voyage au toucher.
- **1 000 archétypes distincts** : 50 types (dragon, licorne, insecte,
  phénix, griffon, kraken, cerbère, sphinx, pégase, hydre, chimère,
  tortue-monde, renard esprit, loup lunaire, ours cristal, serpent, crabe,
  scorpion, araignée, chauve-souris, hippocampe, golem, fée, lutin, robot,
  dinosaure, mammouth, requin volant…) x 20 lignées. Chaque archétype a
  nom, talent, signature, rôle, habitat, accessoire, silhouette, ère,
  élément et plat préféré uniques ; 2 espèces existantes par archétype,
  aucun identifiant d'espèce changé. Index filtrable par type.
- **8 ères d'histoire** : Préhistoire, Antiquité, Médiéval, Renaissance,
  Industriel, Moderne, Futur, Cosmique. Frise, déblocage séquentiel,
  style visuel affiché sur l'île, musée et artefacts d'ère.
- **Royaume défensif** (mécanique générique) : hôtel de ville, murs, portes,
  tours, caserne, autel des héros, entrepôts, laboratoire, musée ;
  amélioration sans plafond pratique à coûts bornés, héros
  niveau/talent/équipement/rune, vagues de défense, 24 royaumes rivaux
  simulés à reconnaître/visiter/raider, boucliers de paix, trophées,
  historique. Aucun vrai joueur attaqué, aucun achat réel.
- **16 donjons des ères** (2 par ère) : routes Trésors/Fragments/Artefacts,
  verrou d'ère explicite, balayage après première victoire, artefacts de
  musée. Correction : chaque bouton donjon ouvre bien son donjon.
- **Sauvegarde schéma 9** : migration depuis les schémas précédents testée
  sans perte (dragons, gemmes, ères, royaume, héros, musée, historique).
  LeafStudio2D intact. Canvas 2D procédural original, monde simulé hors
  ligne : pas de 3D ni de multijoueur réel. Installer par-dessus, sans
  désinstaller ; le Samsung de Pierre reste le juge final.

# LeafDragons 6.0.0 — paysage, monde immersif, maîtres des dragons (C++ natif, sans Godot)

## Nouveautés 6.0.0 (versionCode 60, sauvegarde schéma 8)
- **Paysage forcé partout** : arrivée directe sur l'île plein écran,
  ressources/niveau/XP en haut, HUD latéral Jour vivant et Ligue,
  navigation basse compacte, balayer/zoomer. Écran de chargement original
  avec île flottante, dragons de la collection en vol, progression,
  astuces et version ; aucun logo ni composition copiés.
- **2000 espèces distinctes** : 500 familles x 4 variantes, 16 plans
  corporels (anciens 1000 identifiants/noms/stats conservés ; nouveaux
  Hippocampe céleste, Araignée cristal, Chauve-souris astrale, Renard
  esprit), accessoires et types de pets compagnons, œufs assortis.
  Index/bestiaire et index d'évolutions filtrables par plan.
- **Structures plaçables** : catalogue de 52 types (10 habitats,
  6 bâtiments, 10 tours, 26 décors). Acheter, sélectionner, placer sur
  grille 12x8 de l'île choisie, déplacer, tourner, ranger, vendre avec
  confirmation ; collisions refusées, habitat occupé et tour gardée
  protégés. Les placements sont dessinés sur l'île selon leur type.
- **Îles en gemmes gagnables** : îles thématiques 0/8/12/18/25/35/50/75
  gemmes, îles génériques à partir de 10 gemmes, confirmation obligatoire,
  solde jamais négatif, aucun achat réel ni paywall (conversion or-gemmes,
  quêtes, événements et surprise quotidienne).
- **Trade de pets sécurisé** : fenêtre deux côtés avec dresseur simulé,
  valeurs selon rareté/niveau/stade/shiny/forme/titres, verdict d'équité,
  contre-offre, favoris/compagnons/gardiens protégés, tout changement
  annule les deux acceptations, double acceptation, compte à rebours
  anti-arnaque de 5 secondes, confirmation, historique. Aucun échange réel.
- **Monde immersif** : 12 zones (Capitale Leaf, Port des Marées, forêt,
  désert, cimes de givre, volcan, plaine, lac, cité cristal, brumes,
  arène, guilde), voyage, zones visitées, pouvoirs du héros déblocables
  (Dash, Bouclier, Vol, Aura) en gemmes gagnables.
- **Jour vivant sans punition** : météo, visiteur, collection du jour,
  surprise, marché changeant, récompense quotidienne unique, série douce
  jamais remise à zéro par une absence, message explicite de retour libre.
  Aucune offre flash, aucune fausse exclusivité, probabilités transparentes.
- **Index des évolutions** : 500 familles, 4 variantes visibles avec
  dragons et œufs, possédé/découvert, stades, branches, pitié et garantie
  après 5 échecs sans jamais perdre le dragon.
- **Graphismes enrichis** : île texturée (herbe, fleurs, rochers, arbres,
  ombres de nuages), structures dessinées, nouveaux plans/accessoires.
  Canvas 2D procédural original : pas de 3D, pas de multijoueur réel,
  personnages/marché/ligue simulés hors ligne.
- **Sauvegarde schéma 8** : migration 1.0 à 5.0 testée sans perte ;
  inventaire de structures, zone/pouvoirs, jour vivant et trade persistés.
  Un trade restauré exige toujours une nouvelle double acceptation.
- Doublons retirés de l'interface : bouton d'achat d'île direct sans prix
  remplacé par l'écran Îles en gemmes avec confirmation ; compteurs
  « Index 1000 » remplacés par 2000. Aucune fonction ni donnée supprimée.
- Inspirations mécaniques génériques seulement (boucle île/habitats,
  rôles/cooldowns, fenêtre d'échange sécurisée, évolution branchée,
  cartes/écussons originaux, villes reliées, alertes de héros) : aucun
  nom, dessin, asset, texte ou gabarit copié. Recherche sourcée dans
  `docs/RECHERCHE_LEAFDRAGONS_6.md`. Le test sur le Samsung de Pierre
  reste le juge final ; installer par-dessus, sans désinstaller.

# LeafDragons 5.0.0 — plans corporels, familles, îles thématiques, tours gardiennes (C++ natif, sans Godot)

## Nouveautés 5.0.0 (versionCode 50, sauvegarde schéma 7)
- **12 plans corporels** dans le catalogue (`body_plan`, `body_plan_name`) :
  Dragon classique, Wyverne bipède, Quadrupède à crocs, Carapacé crabe,
  Scorpion, Serpent, Tortue, Oiseau, Insecte, Léviathan, Golem, Félin ailé.
  Le plan reprend la morphologie `body` existante : aucun id, nom ni stat
  d'espèce ne change, les sauvegardes restent compatibles.
- **250 familles x 4 variantes** (`family_id`, `family_name`, `variant`,
  `variant_name` : Base, Élémentaire, Rare, Secrète), déterministes selon
  l'index du catalogue (famille = index/4, variante = index%4). Chaque
  espèce a aussi un **motif d'œuf** (`egg_pattern` 0–11, `egg_motif` :
  Taches, Rayures, Écailles, Flammes, Vagues, Feuilles, Étoiles, Cristaux,
  Spirales, Lunaires, Runes, Arc-en-ciel). Compteurs honnêtes :
  `body_plans=12`, `families=250`, `variants=4`.
- **8 îles thématiques flottantes** (`themed_islands`) : Prairie
  arc-en-ciel (débloquée), Glace, Lave, Désert, Ombre, Cristal, Forêt
  rivière, Centrale. Commandes `island_unlock`, `island_travel`,
  `island_upgrade` (niveau max 10, fonds insuffisants refusés sans perte).
  Bonus réel de l'île courante : +5 % à +25 % de revenus des habitats et
  0 % à +20 % d'XP joueur selon le thème, +2 % revenus / +1 % XP par
  niveau d'île. `cost` = prix de déblocage si verrouillée, sinon prix
  d'amélioration (`unlock_cost`/`upgrade_cost` aussi fournis).
- **10 tours gardiennes** (`guardian_towers`, une par élément) :
  `tower_assign` (dragon compatible élément principal ou secondaire, un
  dragon = une seule tour, l'ancien occupant est libéré), `tower_unassign`,
  `tower_upgrade` (niveau max 10). Bonus réels avec un gardien assigné :
  +5 % à +23 % de revenus de l'habitat de l'élément, +5 à +32 de défense
  du gardien en bataille (et puissance), +1 % à +10 % de récompenses
  d'événements par tour (plafond total 50 %).
- **Reproduction transparente** : `breed_preview {a,b}` ne consomme rien et
  ne lance rien ; `state.breed_preview` liste les résultats possibles
  (espèces des parents, hybride des éléments, variante de famille, variante
  rare, variante secrète) avec rareté, éléments, plan corporel, variante,
  motif d'œuf, incubation et **pourcentages sommant exactement à 100**,
  plus incubation et XP moyennes pondérées. `breed_start` tire l'espèce
  selon ces mêmes pourcentages ; l'œuf (`egg_pattern`, `variant_name`,
  `xp_reward`) donne à l'éclosion 20 XP + `xp_reward` XP joueur, affichés
  dans le message d'éclosion. `breed_claim`/`egg_hatch`/`hatch_place`
  inchangés dans leur usage.
- Sauvegarde **schéma 7** : migration 1.0 (schéma 3) à 4.0 (schéma 6)
  testée sans perte ; champs absents = prairie débloquée, tours vides
  niveau 1, assignations invalides ignorées sans rien perdre d'autre.
  Déblocages/niveaux/île courante et tours/gardiens persistés.
- Inspirations mécaniques seulement (plans corporels, îles thématiques,
  tours, aperçu de reproduction) : aucun nom, dessin ou asset copié.
  Hors ligne, aucun achat réel, aucun faux multijoueur. Le test sur le
  Samsung de Pierre reste le juge final.

# LeafDragons 4.0.0 — dragons esthétiques, île-habitats, personnages vivants (C++ natif, sans Godot)

## Nouveautés 4.0.0 (versionCode 40, sauvegarde schéma 6)
- **Dragons organiques** : silhouettes en courbes de Bézier (corps fuselé,
  cou, tête/museau/mâchoire, cornes/oreilles/crête, yeux expressifs avec
  paupières et clignement, ailes membraneuses avec doigts, pattes/griffes,
  queue/nageoire, ventre en plaques, écailles, motifs), dégradés, reflets,
  contour doux, ombre au sol. Variations par espèce/élément/rareté/titres/
  âge bébé-jeune-adulte/morphologie. Animations repos/respiration, marche,
  course, souffle élémentaire, pose, sommeil, heureux, attaque, blessé.
- **Personnalisation visible** : couleurs primaire/secondaire/tertiaire,
  12 matériaux par zone (Naturel, Cristal, Métal, Lave, Glace, Ombre, Or,
  Pierre, Verre, Esprit, Néon, Bois vivant), aura, aperçu des 7 animations,
  favori, photo PNG. Réglages persistés (schéma 6).
- **Île principale style Dragon City / Monster Legends** (mécaniques et
  lisibilité seulement, aucun asset copié) : vue 2.5D plein écran dès le
  Royaume, ciel/mer/nuages/vagues, île flottante à falaise en couches,
  rivière/cascade, 10 habitats-parcelles par élément avec dragons visibles
  dedans qui bougent/dorment, nurserie avec œufs et minuteurs, bulles d'or
  collectables par habitat, décors placés, personnages simulés qui se
  déplacent avec bulles de dialogue. Balayer/pincer/zoomer, toucher
  habitat/dragon/bâtiment/décor/personnage.
- **Éclosion → placement** : œuf prêt, choisir un habitat compatible
  (élément principal ou secondaire) avec capacité, bébé placé et visible
  dedans, animation d'éclosion sur l'île. Placement incompatible ou plein
  refusé sans perdre l'œuf. Revenus par habitat/dragon en bulles
  collectables (plafond par niveau d'habitat).
- **Boutique visuelle** : Dragons, Habitats, Bâtiments, Décor, Agrandir,
  Packs ; cartes illustrées procédurales, verrou de niveau requis, prix
  or/gemmes du jeu, filtres élément et offres. Aucun achat réel.
- **Fiche dragon** : portrait animé, revenus/min et /heure, habitats
  compatibles, chances de reproduction, incubation, traits, stats,
  nourrir, déplacer d'habitat, vendre avec confirmation (favori/compagnon
  protégés), liste de souhaits, arbre d'évolutions, personnalisation.
- **Combat/tournoi/événement visuels** : plateformes d'arène, dragons face
  à face, PV/tour, attaques déverrouillées/verrouillées (niveau requis),
  tournoi avec récompense et manches, île événement avec 5 boss verrouillés
  et tâches collecter/nourrir/quêtes/ligue/éclore.
- **Personnages d'échange vivants** (honnêtement simulés hors ligne) :
  avatar procédural distinct, nom, niveau, guilde, personnalité, humeur,
  présence/activité, collection, liste de souhaits, réputation, historique,
  dialogues contextuels, visites/cadeaux/défis, progression dans le temps.
  Négociation multi-tours avec contre-offres motivées et patience, enchères
  vivantes avec surenchères de rivaux pour les titres rares, valeur comparée
  anti-arnaque, favori/compagnon protégés, anti-duplication.
- Sauvegarde **schéma 6**, migration 1.0/2.0/3.0 testée sans perte
  (dragons, placements, personnalisation, titres, pitié, échanges,
  personnages), export/import. **LeafStudio2D intact, diff vide.**
- Limite honnête : rendu Canvas 2D procédural, pas de 3D ni de dessins
  main séparés par espèce ; aucun vrai multijoueur, aucun achat réel,
  aucune publicité. Le test sur le Samsung de Pierre reste le juge final.

# LeafDragons 3.0.0 — monde vivant stratégique (C++ natif, sans Godot)

Jeu original inspiré des mécaniques générales des jeux de dragons
(collection, reproduction, habitats, îles, combats). Aucun nom, dessin,
asset ou musique copié de Dragon City, Monster Legends, Pokémon ou d'un
autre jeu.

## Contenu réel 2.0.0
- **1 000 espèces originales** (les 60 de la 1.0.0 conservées à
  l'identique pour la sauvegarde + 940 nouvelles déterministes) :
  morphologies (corps, cornes, ailes, queue), motifs, matériaux,
  couleurs, statistiques complètes (PV, ATQ, DÉF, VIT, ATQ spé, DÉF spé,
  précision, esquive, critique), taille, poids, origine, talent,
  faiblesse, évolution, coût en fragments. Espèces exclusives avec
  symbole **X, Y ou Z**, shiny possibles.
- **Index** paginé (12 cartes/page) : recherche, filtres élément/rareté/
  possédé, cartes bordées par rareté, fiche complète, invocation par
  fragments. Chaque dragon : **étoiles de fusion (0–5), rang, grade,
  shiny, forme X/Y/Z, compagnon, personnalisation** (couleurs, matériau,
  aura).
- **Îles procédurales** : acheter, agrandir, renommer, décorer
  (10 décors : arbre, rocher, fontaine, château, tour, nid, portail,
  cristal, ruine, phare), placer/déplacer/ranger sur grille 8×6.
  De nouvelles îles sont générées au-delà des îles possédées
  (procédural, pas un monde infini déjà stocké).
- **Exploration au joystick** : avatar, jusqu'à 3 compagnons qui suivent,
  coffres, dragons sauvages selon le thème de l'île, **capture** par
  orbes (nourrir, attaquer doucement, taux de capture, shiny, monstres).
- 10 éléments, 5 raretés, 40 compétences, 10 habitats, 6 bâtiments,
  production hors ligne plafonnée 8 h, reproduction, œufs, éclosion,
  évolutions bébé → jeune → adulte.
- Combats 3 contre 3 : aventure 6 îles × 8 niveaux, arène, boss,
  **8 donjons** à étages avec espèces exclusives, **tournoi** 5 manches,
  **boss de guilde**, monstre sauvage.
- **Événement quotidien** rotatif (7 types), quêtes, roue, coffre,
  expéditions, boutique locale, packs, **conversion or → gemmes**
  (1 000 or = 1 gemme, 25/jour max) et gemmes → or/nourriture,
  fragments universels/élément/espèce, orbes de capture.
- **Bots, classement et guilde simulés hors ligne** : aucun vrai
  multijoueur en ligne, aucun achat réel, aucune publicité.
  Seule permission : vibration.
- 3 profils, sauvegarde JSON versionnée (schéma 4), export/import,
  **migration 1.0.0 (schéma 3) sans perte** : dragons, noms, niveaux,
  œufs, habitats, ressources et progression conservés. Un import
  invalide n'écrase rien.
- Tutoriel, sons synthétiques, vibrations, mode calme, taille de texte,
  journal du royaume et journal de plantage local.

## Architecture
- Règles complètes en C++17 : `engine/src/dragons.cpp`
  (commandes JSON via JNI, déterministe et testable ; catalogue complet
  seulement sur les réponses complètes, réponses légères ensuite)
- Interface Android Canvas : `app/.../MainActivity.java`
  (8 écrans Royaume/Dragons/Index/Îles/Explorer/Combat/Aventure/Plus,
  dragons dessinés en procédural selon morphologie et personnalisation)
- Dépendances libres épinglées : voir `engine/THIRD_PARTY.md`
  (nlohmann/json, spdlog/fmt, Catch2 pour les tests, NDK/CMake)
- **LeafStudio2D (`studio/`) n'est ni supprimé ni modifié.**

## Compiler
- Gradle : `:app:assembleDebug` / `:app:assembleRelease`
  (NDK 27.2.12479018, CMake 3.22.1)
- Sans démon Gradle : `tools/build_apk_manual.sh debug|release sortie.apk`
  avec `ANDROID_SDK`, `JAVA_HOME`, `KEYSTORE` dans l'environnement.
- Tests C++ hôte : CMake `-DLEAF_BUILD_TESTS=ON` puis `ctest`
  (scene, game, dragons/Catch2 : unicité des 1 000 espèces, migration
  1.0.0, îles, placement, exploration, capture, donjons, tournoi,
  guilde, événement, conversion, fusion…).

## Installer
Installer l'APK **par-dessus** la 1.0.0, sans désinstaller, pour garder
la progression et la sauvegarde exportée. Si Android refuse pour la
signature, s'arrêter et envoyer une capture.

## LeafDragons 3.0.0 — monde vivant stratégique

- **Donjon corrigé** : la 2.0 envoyait `dungeon_id` en nombre alors que le
  moteur exigeait un texte ; les deux formes sont acceptées, alias
  `dungeon_enter`, entrée visible Royaume/Combat/Îles/Monde, 8 donjons,
  étage suivant après victoire, aucun verrou opaque.
- **Vue archipel/île** : balayage au doigt, pincement/zoom, mini-carte,
  recentrer, grille de placement, retour joystick. Archipel procédural par
  coordonnées sans fin pratique : voyage, découverte, îles sauvages,
  dresseurs simulés, donjons, événements, marchés, guildes, ressources.
- **Intérieurs partout** : 26 décors/bâtiments fonctionnels enterables,
  pièces, PNJ simulé, hasard seedé, coffres, mini-jeux/ateliers, secrets.
- **Événements** : 16 types, toujours 3 actifs (quotidien, hebdomadaire,
  saison), étapes, récompenses et œufs à titres, prochain événement affiché,
  rappels dans le jeu optionnels, aucun contenu définitivement perdu.
- **Dresseurs simulés honnêtes** : 24 bots + toi au classement, personnalités,
  niveaux/progression, îles, équipes, collections, guildes, visibles sur les
  îles, discussion, visite, cadeau, défi, rivalités.
- **Marché/échanges** : 12 offres fluctuantes, achat, contre-offre, enchères,
  vente d'inventaire, échange de dragons titrés protégé (favori/compagnon
  refusés, valeur déséquilibrée refusée), historique, anti-duplication.
- **Titres attrayants** : catalogue cumulable en 5 familles (Prestige, Source,
  Forme, Rôle, Personnalité), guide 👑, filtres index, badges cartes/fiche/
  combat/échanges/îles, source/disponibilité/effet chiffré, valeur d'échange
  et désir des bots. « Exclusif » n'est qu'un titre parmi les autres.
- **Stratégie/stats** : niveau/XP, force, endurance, défense, vitesse, spécial,
  précision, esquive, critique, chance, charme, élément, terrain, météo,
  rôles, formation/positions, cartes tactiques, énergie, combos, statuts,
  analyse d'équipe, entraînement, équipements, runes, talents, évolution,
  fusion, rang, grade, shiny, formes X/Y/Z.
- **Graphismes** : ombres, contours, dégradés, écailles, ailes, respiration,
  particules, météo/jour-nuit/saison, biomes, eau, végétation, bâtiments et
  monstres distincts, mode qualité/calme.
- **Sauvegarde schéma 5** : migration 1.0 (schéma 3) et 2.0 (schéma 4)
  testée sans perte, export/import, profils, import invalide sans écrasement.
- Recherche sourcée : `docs/RECHERCHE_LEAFDRAGONS_3.md`.
- Limites honnêtes : bots/marché/guilde simulés hors ligne (aucun vrai
  multijoueur), archipel procédural régénéré par coordonnées (pas un monde
  infini stocké), espèces/titres générés déterministes.

- **Arbre d'évolutions à chances** : bouton 🌿 sur la fiche dragon, 6 branches
  visibles (sûre/élémentaire/rare/épique/mutation/secrète), cible, rareté,
  rôle, stats, titres, conditions, calcul base + bonus = chance plafonnée,
  résultats sommant à 100 %, shiny/forme X/Y/Z, sécuriser/muter avec objets,
  pitié et garantie après 5 échecs, échec sans perte, historique.

## LeafDragons 12.0.0 — vraie 3D, stratégie, simulations énormes

- **Vraie 3D OpenGL ES** (`World3DGeometry` + `World3DView`) : île en relief,
  eau animée, murs/portes, bâtiments/habitats/tours/arbres/rochers, pets et
  héros en volumes low-poly originaux, caméra perspective orbite/inclinaison/
  zoom, déplacement joueur joystick + destination avec collision douce,
  sélection et déplacement d'éléments au sol, lumière directionnelle, brouillard,
  ombres simples, particules, météo, jour/nuit, qualité réglable et repli
  Royaume 2.5D si le contexte 3D échoue.
- **Bâtiments type stratégie** : 6 paliers visuels (Terrain, Bois, Pierre,
  Marbre coloré, Cristal royal, Légende dorée) — taille, hauteur, couleurs,
  toit, bannière, extension, tour et cristaux changent avec le niveau ;
  chantiers temporisés, 2 à 5 ouvriers selon l'Hôtel de ville, accélération en
  gemmes gagnables, production/défense/portée/dégâts/stockage, layouts
  Défense/Attaque/Beauté, test de défense en vagues avec replay.
- **Stratégie** : formation 6 positions, rôles Tank/Dégâts/Soin/Contrôle/
  Invocation/Vitesse, synergies, IA de combat réglable, 12 compétences
  (actives, passives, talents, runes, crêtes, artefacts, familier, monture,
  transcendance), recommandations sans jouer à la place du joueur.
- **Simulations énormes hors ligne** : saisons, météo, migrations, marché
  6 biens, royaumes simulés qui progressent, journal du monde, priorité de
  saison, avance 1/7 jours. Dresseurs, guildes, royaumes, marché et enchères
  sont simulés hors ligne : aucun faux multijoueur.
- **Sauvegarde schéma 13** : migration 12 → 13 sans perte (dragons, titres,
  deck, généalogie, guilde conservés), aller-retour export/import testé.
- Limites honnêtes : low-poly procédural original, aucun asset/nom/musique des
  jeux d'inspiration ; shaders non compilés sur un vrai contexte graphique
  dans la VM, le téléphone reste le juge du rendu final.

## LeafDragons 13.0.0 — pets bulle, grand royaume, attaques, fluidité

- **Fluidité d'abord (cause des saccades corrigée)** : en 12.0, chaque pas du
  joueur reconstruisait tout le mesh du monde. En 13.0, mesh **statique**
  (terrain, bâtiments, districts) en VBO reconstruit seulement si la scène ou
  la qualité change, mesh **dynamique** local (héros + pets suiveurs) déplacé
  par simple offset uniforme, marqueur séparé, buffers réutilisés
  (`glBufferSubData`), builder en tableau primitif sans boxing, chunks avec
  culling par distance, caméra et joueur interpolés en delta-time, pinch zoom
  lissé avec seuil anti-micro-variations, rendu en pause hors écran, redraw
  Canvas adaptatif (600 ms au repos), qualité **Auto LOD adaptatif FPS** par
  défaut (hystérésis) + Calme/Équilibré/Élevé, HUD fps/triangles/draw calls,
  budgets triangles testés au pire cas (6 districts).
- **Pets bulle originaux** : animaux chibi ronds flottants qui suivent le
  joueur (équipe deck visible), grosse bulle de chewing-gum rose qui pulse,
  variantes shiny/doré/arc-en-ciel/géant, auras et traînées bornées.
  Onglet Stratégie → 🫧 Pets bulle : souffler des bulles (taille, record,
  chewing-gum, multiplicateurs), 8 zones (Prairie Bonbon → Lune Chewing-Gum)
  avec œufs secrets rares, 6 enchantements, potions boost/chance,
  classement de collection simulé.
- **Grand royaume + attaques** : terrain agrandi, 7 districts déblocables en
  séquence (Cœur Leaf → Capitale Céleste) visibles en 3D avec routes,
  parcelles, tours et bannières ; armée entraînable, 6 sorts de royaume,
  puissance d'attaque, ligues (Bronze → Champion du Monde Leaf), étoiles,
  butin, bouclier, revanches, guerre de guilde et attaques mondiales avec
  reconnaissance et replay. Onglet Stratégie → ⚔️ Attaques.
- **Robustesse** : sauvegarde de secours automatique avec repli si la
  principale est corrompue, champs 13.0 corrompus tolérés sans perdre les
  dragons, commandes inconnues journalisées, journal diagnostic exportable
  (onglet Simulations), payloads UI audités contre le moteur.
- **Sauvegarde schéma 14** : migration 13 → 14 sans perte, aller-retour
  export/import testé, LeafStudio2D inchangé.
- Limites honnêtes : adversaires, guildes, ligues et classement **simulés
  hors ligne** (aucun vrai joueur attaqué, aucun vrai multijoueur) ;
  low-poly procédural original, aucun asset/nom copié ; le téléphone reste
  le juge de la fluidité et du rendu réels.

## LeafDragons 14.0.0 — île agrandissable, XP Héros, village vivant, modes

- **Île agrandissable** (onglet Stratégie → 🏝️ Île) : 7 anneaux en séquence
  (Cœur Leaf → Plage Dorée → Baie des Ponts → Falaises Leaf → Rivière
  Cristal → Parcelles Royales → Île Géante Capitale, taille 100 % → 220 %),
  coût or/bois/pierre + niveau requis, taille visible en 3D (terrain, eau,
  caméra et collisions adaptés à l'anneau), parcelles/ponts/maisons/arbres
  des nouveaux anneaux, bâtiments déplaçables dans les nouvelles zones.
  Terraformage : plage, falaise, pont, rivière, parcelle, forêt, bonus île.
- **Idle XP Hero** (⭐ XP Héros) : stages/vagues/boss (vague 5), chances de
  victoire affichées, mode auto, XP héros et pets, forge d'équipements
  6 emplacements avec rareté tous les 5 niveaux (Commun → Transcendant),
  6 talents, coffre hors ligne plafonné 12 h, quête du jour, prestige dès
  le stage 30 (réputation permanente, dragons/titres/équipements conservés).
- **Village vivant** (🏡 Village, esprit Little Village) : villageois,
  capacité des maisons, bonheur, visiteurs, 5 métiers assignables
  (fermiers, bûcherons, mineurs, artisans, marchands), 8 bâtiments
  (maison, ferme, atelier, marché, route, décoration, puits, école),
  chaînes de production bois/pierre/nourriture/outils/or, collecte
  plafonnée 8 h, maisons du village visibles en 3D.
- **Modes des captures** (🎮 Modes) : 23 modes originaux — capture monde
  ouvert, œufs du village, construction libre, survie de base, clans idle,
  chemin du roi, défense en lignes, alchimie merge (recettes), cartes de
  deck, mini-jeux salon, histoire à choix, quiz du monde (question +
  réponses), pêche collection (records), donjon roguelike, défense
  magique, héros pixel, zones MMO, cache-cache, clicker monstres, donjon
  idle, tour conquête, factions héros, lane battle pets. Chances et coûts
  affichés avant de jouer, aucun dragon perdu en cas d'échec.
- **Fluidité 13.0 conservée** : mesh statique VBO + dynamique par offset,
  zéro rebuild au déplacement/zoom/geste, LOD Auto adaptatif FPS, budgets
  triangles testés au pire cas (6 districts + anneau 6).
- **Sauvegarde schéma 15** : migration 14 → 15 sans perte (champs 14.0
  absents ou corrompus tolérés), aller-retour export/import testé,
  LeafStudio2D inchangé.
- Limites honnêtes : adversaires, guildes, clans, zones MMO et classements
  **simulés hors ligne** ; low-poly procédural original, aucun asset/nom
  copié des jeux d'inspiration ; le téléphone reste le juge du rendu et de
  la fluidité réels.
