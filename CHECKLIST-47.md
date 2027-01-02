# Leaf of Legend 47.0.0 — checklist

Demande Pierre (2 janvier 2027, 01 h 36) : recherche facile validée ;
intégrer encore plus, améliorer les jeux (fonctionnalités, graphismes,
gameplay) ; bâtiments (fermes comprises) et pets beaucoup plus en 3D,
touchant vraiment le sol du royaume, représentatifs, inspirés au plus
des jeux envoyés (mécaniques/codes visuels, aucun asset copié).

## Audit 46 (code réel)
- Royaume : World3DView OpenGL, sol World3DGeometry + sprites billboard
  bâtiments/pets ; FilamentWorldView délègue (SPRITE_MODE_29).
- Visite/scout adverse = raid en pause ; raid principal
  RaidFilamentView (pets GLB, bâtiments sprites Canvas), repli
  Raid3DView OpenGL sol + sprites.
- Arène/Combat/Menu/jeux : Canvas (Arena27, Play32, MainActivity).
- 38 bâtiments : 18 nommés + 10 habitats + 10 tours (moteur 45).
- Recherche/hubs/favoris/récents/barre rapide 46 conservés.

## 47
- [ ] Models47 : 38 bâtiments 3D au sol, ferme/habitats/tours détaillés,
      pets 3D plans/stades, décors, décombres ; budgets triangles.
- [ ] Royaume : modèles statiques + pets animés bornés, habitat pets
      visibles, récolte prête, portée tour sélectionnée, 0 sprite
      bâtiment/pet, royaume vide de Pierre conservé.
- [ ] Raid/visite : bâtiments 3D Filament + repli OpenGL, dégâts par
      paliers, décombres, ferme/grenier/laboratoire, pets équipés
      exacts, compétences après délai, difficulté/modificateurs.
- [ ] Arène : tours pseudo-3D au sol, pause/vitesse, modificateurs,
      combos élémentaires, records.
- [ ] Jeux Play32 : difficulté, records, défis du jour, pause,
      tutoriels, historique session.
- [ ] Moteur v47 : défis jour/semaine, difficulté, modificateurs,
      synergies, records, historique, tutoriels ; sauvegarde schéma 17
      + bloc v47 tolérant, migration 46 sans perte.
- [ ] Écran Défis & records (hub Jeux + recherche), Menu inchangé
      (14 boutons visibles + nav 4), barre rapide conservée.
- [ ] Tests : Models47, moteur v47 + non-régression 45/46, layout 47,
      scène/jeu ; suite complète ou limites exactes.
- [ ] Debug + Release compilées, porte dex 0/0 sur fichiers finaux,
      package/versionCode 470/label/icône/certificat = 46.
- [ ] Aperçus honnêtes (rendu modèles, pas captures Samsung).
- [ ] Archive coffre 47 + index, rapport, APK your_files.
- [ ] Push texte feature/leafdragons-cpp PR brouillon #4 sans fusion,
      ou blocage exact + manifeste prêt.
- [ ] studio/ (LeafStudio2D) et games/ : diff vide prouvé.
