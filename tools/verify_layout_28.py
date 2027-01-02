#!/usr/bin/env python3
"""Porte layout 28.0 clarté anime Castle Clash."""
import os,sys
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
def read(p):
 q=os.path.join(ROOT,p); return open(q,encoding='utf-8').read() if os.path.exists(q) else ''
main=read('app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java')
arena=read('app/src/main/java/com/leafvibe/leaf1game2d/Arena27.java')
raid3d=read('app/src/main/java/com/leafvibe/leaf1game2d/Raid3DView.java')
gradle=read('app/build.gradle'); build=read('tools/build_apk_manual.sh')
checks=[]
def check(n,ok,d=''): checks.append((n,bool(ok),d))
check('navigation basse exacte','NAV = {"☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"}' in main)
check('package inchangé','com.leafvibe.leaf1game2d' in gradle)
check('sauvegarde schéma 17','schema = 17' in read('engine/src/dragons.cpp'))
check('version 28.0.0/code280','versionCode 280' in gradle and '28.0.0' in gradle and '--version-code 280 --version-name 28.0.0' in build)
check('menu épuré','menu épuré' in main and 'MON ROYAUME' in main and 'VISITER LES ROYAUMES' in main and 'RAID ENNEMI' in main)
check('menu sans tuiles modes','drawModeTile26(c,x,y' not in main)
check('pets sans effets permanents','aucun effet permanent autour des pets' in main and 'if (true) return;' in main)
check('pas holo/parallaxe','Balayage holographique' not in main and 'Couche parallaxe' not in main)
check('pas accessoires géométriques pet','Accessoires de stade' not in main and 'ADN visuel conservé' not in main)
check('fond calme','fond peint calme' in main and 'Engrenages et chaînes orbitaux' not in main)
check('assets détourés sans cadre','aucun cadre doré autour des pets' in main)
check('écran royaumes','SCR_KINGDOMS28 = 37' in main and 'drawKingdoms28' in main)
check('mon royaume + autres','Mon royaume' in main and 'Royaumes des autres dresseurs' in main and 'Scout :' in main)
check('raid sprites détourés','drawRaidSprites28' in main and 'background eraser' in main)
check('raid3d sans formes bâtiments/unités','drawBuilding(b, t)' not in raid3d and 'drawUnit(u, t)' not in raid3d)
check('raid sol sans damier','pas de damier' in raid3d)
check('arène sprites','petSprites' in arena and 'buildingSprites' in arena and 'cardSprites' in arena)
check('arène sprites branchés','ensureArenaSprites28' in main)
check('mode épuré','pas de bannière chargée' in main)
assets=os.path.join(ROOT,'app/src/main/assets')
def count(*p):
 q=os.path.join(assets,*p); return len(os.listdir(q)) if os.path.isdir(q) else 0
counts={g:count('raid25',g) for g in ['biomes','cards','buildings','pets_hd']}
counts['pets24']=count('art','pets24')
check('assets détourés présents',counts['buildings']>=12 and counts['pets_hd']>=32 and counts['cards']>=16 and counts['pets24']>=32,str(counts))
# transparence réelle des pets/bâtiments
try:
 from PIL import Image
 ok=True
 for rel in ['art/pets24/pet00.webp','raid25/pets_hd/pet00.webp','raid25/buildings/building_01_void_castle.webp']:
  im=Image.open(os.path.join(assets,rel)); ok=ok and 'A' in im.getbands() and im.getextrema()[-1][0]==0
 check('transparence background eraser',ok)
except Exception as e: check('transparence background eraser',False,str(e))
fails=[c for c in checks if not c[1]]
for n,ok,d in checks: print(('OK  ' if ok else 'FAIL'),n,d)
print(f"{len(checks)-len(fails)}/{len(checks)}")
sys.exit(1 if fails else 0)
