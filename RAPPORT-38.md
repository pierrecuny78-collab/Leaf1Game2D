# Leaf of Legend 38.0.0 — raid Castle Clash caméra 3D rotative / zoomable

Demande Pierre (1er janvier 2027) : s'approcher au plus de Castle Clash,
raids en 3D, carte que l'on peut tourner gauche/droite et zoomer/dézoomer,
pas une carte plate.

## Caméra raid (Filament GLB + repli OpenGL, même modèle)
- Orbite 360° : 1 doigt tourne gauche/droite sans butée (yaw normalisé),
  inclinaison 0,34–1,30 rad. Avant : yaw bloqué à ±49°.
- Zoom pincement 20–74 (avant 28–58), pan 2 doigts relatif à l'angle
  d'orbite (intuitif sous tous les angles), borné au territoire.
- Lissage cible→courant par frame (exponentiel) : aucun rebuild de scène
  au geste, sol statique inchangé, buffers réutilisés.
- Boutons secours visibles dans le raid : ⟲ ⟳ (rotation ±30°), ＋ －
  (zoom), ◎ (recentrer), angle courant affiché.
- Angle/zoom/pan mémorisés entre raids : prefs locales + sauvegarde moteur
  v38 (schéma 17 additif, absent/corrompu tolérés), défaut isométrique -35°.
- Déploiement : groundPoint sur la caméra visible, précis sous tous les
  angles ; cartes en bas, sélection claire, périmètre cyan exact inchangé.

## Profondeur / échelle / ombres
- Tri des bâtiments/pets sprites par profondeur caméra réelle (NDC z),
  correct sous tous les angles (avant tri par z monde, faux en rotation).
- Échelle perspective réelle (1 unité monde projetée) pour bâtiments et
  pets sprites ; ombre de contact + socle sous chaque bâtiment.
- Pets GLB 3D tous côtés déployés sur le territoire ennemi (inchangé 37,
  budget 12, préchargement scout), compétences/projectiles/destruction/
  étoiles/butin inchangés.

## Identité / sauvegarde
- Package com.leafvibe.leaf1game2d, versionCode 380 / 38.0.0, même
  certificat, installation par-dessus sans désinstaller.
- Sauvegarde schéma 17, bloc v38 additif. LeafStudio2D (studio/) et
  games/ identiques à la 37.0.

## Vérifications
- verify_layout_38 : 31/31 OK.
- Tests moteur : scène + jeu OK ; cas ciblé 38 caméra/co-évolution/sauvegarde
  v38 : 23 assertions, tous réussis. Suite dragons complète lancée sur le
  binaire pré-co-évolution, interrompue après ~54 min (snapshot très lourd,
  CPU partagée) : ne pas la présenter comme terminée.
- Debug 52 929 494 octets et Release 47 584 214 octets compilées ;
  SHA-256 release bb6318749f95738c71e3c3cb2385a228891bcd48350bdd52451acc8f961e4d96.
- Porte dex Debug + Release : 1 074 classes définies, 1 246 référencées,
  0 manquante hors framework, 0 classe R manquante ; zipalign OK ;
  package/version/label/permission VIBRATE vérifiés ; certificat
  d7788b6b…d01af3c identique ; icône dragon/œuf extraite et vue.
- LeafStudio2D (studio/) et games/ identiques à la 37.0 (diff vide).

## Limites honnêtes
- Compilée/testée/inspectée ne prouve pas l'ouverture ni la fluidité sur
  le Samsung de Pierre : son test décide (tourner, zoomer, déployer sous
  plusieurs angles, sauvegarde conservée).
- Bâtiments du raid en sprites détourés posés au sol (aucun GLB bâtiment
  dans les assets) ; pets GLB mono-nœud sans rig, animation racine.
- Adversaires simulés hors ligne, aucun vrai multijoueur.
- Aperçus assemblés depuis les assets réels, pas des captures Samsung.

## Ajout images Pierre — évolutions comme les captures
- Arbre d'évolution plein écran depuis la fiche pet : 9 colonnes de stades
  (Bébé→Transcendant), 3 voies (principale/élémentaire/secrète), chemins
  lumineux, embranchements, formes futures en silhouette mystère ? avec
  niveau requis (nourrissage 37 : 1/4/8/14/22/32/44/58/75).
- Fiche forme au toucher d'un nœud : stats PHY/STR/TEN/DEX en barres,
  4 compétences (Base/Élémentaire/Spéciale/Ultime) verrouillées par stade.
- Co-évolution A + B = forme co-évoluée : choix du partenaire, moteur
  coevolve38 (2 pets niveau 8+, 120 nourriture, lien +12 chacun, historique,
  aucun pet perdu, refus avant paiement).
- Écran Développement : liste des pets à gauche, grand pet au centre,
  panneau droite onglets Niveau/Potentiel/Percée/Éveil, stats PV/ATQ/DÉF/
  VIT/Crit, compétences, boutons nourrir ×1/×10 reliés à feed_batch 37.
- Style original gacha anime Leaf : aucun personnage, nom ou asset copié
  des images (codes visuels seulement).
