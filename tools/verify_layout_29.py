#!/usr/bin/env python3
"""Porte layout 29.0 (préparation) — invariants 28 + cibles 29 vérifiables
sans modifier Java/engine : menu Summon Showcase épuré, mon royaume
3D/sprites, raid royaume ennemi cartes déployées, évolution 10 stades
mystère. La version peut encore être 28.0.0/280 (avant bump) ou déjà
29.0.0/290, mais gradle et build manuel doivent concorder.
Aperçus assemblés depuis assets réels, pas des captures Samsung."""
import os, sys
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
def read(p):
    q = os.path.join(ROOT, p)
    return open(q, encoding='utf-8').read() if os.path.exists(q) else ''
main = read('app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java')
arena = read('app/src/main/java/com/leafvibe/leaf1game2d/Arena27.java')
raid3d = read('app/src/main/java/com/leafvibe/leaf1game2d/Raid3DView.java')
gradle = read('app/build.gradle'); build = read('tools/build_apk_manual.sh')
render29 = read('tools/render_screens_29.py')
checks = []
def check(n, ok, d=''): checks.append((n, bool(ok), d))

# --- invariants à ne jamais casser ---
check('navigation basse exacte', 'NAV = {"☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"}' in main)
check('package inchangé', 'com.leafvibe.leaf1game2d' in gradle)
check('sauvegarde schéma 17', 'schema = 17' in read('engine/src/dragons.cpp'))
v28 = 'versionCode 280' in gradle and '28.0.0' in gradle and '--version-code 280 --version-name 28.0.0' in build
v29 = 'versionCode 290' in gradle and '29.0.0' in gradle and '--version-code 290 --version-name 29.0.0' in build
check('version 29.0.0/code290 gradle+build', v29 and not v28)
check('LeafStudio2D non référencé en suppression', 'LeafStudio2D' not in build)

# --- 1. menu Summon Showcase épuré (héritage 28, cible 29) ---
check('menu Summon Showcase épuré', 'Summon Showcase central' in main and 'MON ROYAUME' in main
      and 'VISITER / SCOUT' in main and 'RAID ENNEMI' in main)
check('showcase duo pets + invocation x10', 'duoPets' in main and 'INVOCATION ×10' in main)
check('menu sans tuiles modes', 'drawModeTile26(c,x,y' not in main)
check('pets sans effets permanents', 'aucun effet permanent autour des pets' in main and 'if (true) return;' in main)
check('pas holo/parallaxe/accessoires géométriques',
      'Balayage holographique' not in main and 'Couche parallaxe' not in main
      and 'Accessoires de stade' not in main)
check('fond calme', 'fond peint calme' in main and 'Engrenages et chaînes orbitaux' not in main)
check('assets détourés sans cadre', 'aucun cadre doré autour des pets' in main)

# --- 2. mon royaume 3D/sprites + royaumes des autres ---
check('écran royaumes', 'SCR_KINGDOMS28 = 37' in main and 'drawKingdoms28' in main)
check('mon royaume + autres + scout', 'Mon royaume' in main
      and 'Royaumes des autres dresseurs' in main and 'Scout :' in main)
check('vue 3D royaume présente', os.path.exists(os.path.join(
      ROOT, 'app/src/main/java/com/leafvibe/leaf1game2d/FilamentWorldView.java')))

# --- 3. raid royaume ennemi, cartes déployées en sprites ---
check('raid sprites détourés', 'drawRaidSprites28' in main and 'background eraser' in main)
check('raid3d sans formes bâtiments/unités',
      'drawBuilding(b, t)' not in raid3d and 'drawUnit(u, t)' not in raid3d)
check('raid sol compartimenté défenseur', 'Plateforme de la base ennemie' in raid3d and 'Compartiments au sol' in raid3d)
check('arène sprites branchés', 'petSprites' in arena and 'cardSprites' in arena
      and 'ensureArenaSprites28' in main)

# --- 4. évolution 10 stades (mystère = silhouettes des stades non révélés) ---
stages = ['Œuf', 'Bébé', 'Enfant', 'Jeune', 'Adolescent', 'Adulte',
          'Alpha', 'Ancien', 'Légendaire', 'Transcendant']
check('10 noms de stades', all(s in main for s in stages))
check('arbre 10 stades un pet à la fois', '10 évolutions' in main and 'SCR_EVOLUTION' in main)

# --- assets réels + transparence (background eraser) ---
assets = os.path.join(ROOT, 'app/src/main/assets')
def count(*p):
    q = os.path.join(assets, *p)
    return len(os.listdir(q)) if os.path.isdir(q) else 0
counts = {g: count('raid25', g) for g in ['biomes', 'cards', 'buildings', 'pets_hd']}
counts['pets24'] = count('art', 'pets24')
counts['glb'] = count('models', 'lineages')
check('assets détourés présents', counts['buildings'] >= 12 and counts['pets_hd'] >= 32
      and counts['cards'] >= 16 and counts['pets24'] >= 32 and counts['biomes'] >= 4, str(counts))
check('modèles GLB lignées présents', counts['glb'] >= 80, str(counts['glb']))
try:
    from PIL import Image
    ok = True
    for rel in ['art/pets24/pet00.webp', 'raid25/pets_hd/pet00.webp',
                'raid25/buildings/building_01_void_castle.webp',
                'raid25/cards/card_01_demon_knight.webp']:
        im = Image.open(os.path.join(assets, rel))
        ok = ok and 'A' in im.getbands() and im.getextrema()[-1][0] == 0
    check('transparence background eraser (silhouettes mystère possibles)', ok)
except Exception as e:
    check('transparence background eraser', False, str(e))

# --- script de captures 29 : 4 écrans, honnête, assets réels ---
check('render_screens_29 présent', bool(render29))
for name in ['01-menu-summon-showcase.jpg', '02-mon-royaume.jpg',
             '03-raid-royaume-ennemi.jpg', '04-evolution-10-stades-mystere.jpg',
             'Leaf-of-Legend-29-apercu.jpg']:
    check('capture 29 ' + name, name in render29)
check('captures honnêtes (pas Samsung)', 'pas une capture Samsung' in render29)
check('captures depuis assets réels', 'raid25' in render29 and 'pets_hd' in render29)

# --- 29 cibles Pierre ---
check('showcase duo+taux+garantie', 'Soleil × Lune' in main and 'Épée × Bouclier' in main
      and 'Légendaire 6%' in main and 'Épique ou mieux garanti' in main
      and 'INVOCATION ×1' in main and 'INVOCATION ×10' in main)
check('tous modes menu visibles', all(x in main for x in
      ['"Village"','"Ville"','"Arène 3v3"','"Boss vagues"','"Campagne idle"',
       '"Monde MMO"','"Ligues/clan"','"Forge"','"Quêtes"','"Trade"','"Évolutions"']))
check('raid sans fond générique', 'aucun fond générique/biome' in main)
check('évolution mystère UI', 'silhouette mystère' in main and 'STAGE10_LEVEL' in main)
engine = read('engine/src/dragons.cpp')
check('moteur 10 stades', '"stage_count",10' in engine and 'stage >= 8' in engine
      and 'Mystère révélé' in engine)
check('fragments races secrètes moteur', 'races secrètes ou peu connues' in engine
      and 'jamais de fragments' in engine)
check('royaume sprites sans volumes', 'AUCUN volume géométrique visible' in
      read('app/src/main/java/com/leafvibe/leaf1game2d/World3DGeometry.java')
      and 'fillSprites' in read('app/src/main/java/com/leafvibe/leaf1game2d/World3DView.java'))
check('raid sol royaume ennemi', 'royaume ennemi réel plein écran' in raid3d
      and 'drawBuilding(b, t)' not in raid3d and 'drawUnit(u, t)' not in raid3d)

fails = [c for c in checks if not c[1]]
for n, ok, d in checks: print(('OK  ' if ok else 'FAIL'), n, d)
print(f"{len(checks)-len(fails)}/{len(checks)}")
sys.exit(1 if fails else 0)
