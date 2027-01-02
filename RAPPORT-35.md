# Leaf of Legend 35.0.0 — Titans anime + mécanismes complétés

Demande Pierre : gameplay et graphismes près des 10 images envoyées,
intégrer ce qui manque par rapport aux autres jeux. Références analysées
en codes visuels seulement, aucun asset/logo/personnage copié.

## Graphisme
- 64 titans IA originaux massifs détourés (4 planches 4x4 générées) :
  armures, écailles, ailes, griffes, engrenages, chaînes, planètes,
  orbes élémentaires, cosmique/abyssal, duo yin-yang Soleil×Lune.
- Prioritaires dans artCell (index/inventaire/élevage/combat), sprites
  arène/raid/Jeux 32, hub Titans 35 très grand + cinématique d'attaque
  (élan, projectile, compétence nommée).
- Fonds IA : arène cosmique sombre, citadelle royaume joyeuse dense.

## Mécanismes complétés (partiels checklist 32)
Hub Menu -> Titans 35, 5 onglets : Titans, Action, Génome,
Runes/Bannière, Royaume+.
IV/nature hérités avant élevage + verrou + œuf génétique ; meubles
grille 6x4 + confort ; conditions d'évolution ; sets de runes 2/4 +
reroll ; bannière ciblée spark 30 + pitié 10 ; presets d'équipe 3 ;
arbre de recherche à prérequis ; garnison ; saison de ligue 28 jours ;
production miner->fondre->forger->équiper ; combat d'action temps réel
(déplacement, esquive des orbes, attaque, ultime).

## Vérifications
- Tests moteur : 39 cas / 72 508 assertions, tous passés (nouveau cas 35).
- Vérificateur layout 35 : 25/25.
- Debug + Release compilées ; porte dex les deux : 1074 définies /
  1246 référencées / 0 manquante hors framework / 0 classe R manquante.
- Package com.leafvibe.leaf1game2d, versionCode 350 / 35.0.0, label
  Leaf of Legend, seule permission VIBRATE, zipalign OK, même certificat
  d7788b6b…d01af3c, 64 assets anime35 + 2 fonds dans l'APK.
- Sauvegarde schéma 17, champs additifs v35 tolérants (ancienne sans v35
  et v35 corrompu testés). LeafStudio2D et games/ identiques à la 34.
- Release 47 403 990 octets (~47,4 Mo) : +64 titans et 2 fonds visibles.

## Limites honnêtes
Aperçus assemblés depuis les assets réels, pas captures Samsung.
Compilée/testée/inspectée ne prouve ni ouverture ni fluidité Samsung.
Dresseurs/guilde simulés hors ligne. Pets GLB raid sans rig.
