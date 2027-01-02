#!/usr/bin/env python3
"""Porte layout 31.0: intégration exhaustive feature31, invariants 30 conservés."""
import os,re
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
def read(p):
 q=os.path.join(ROOT,p); return open(q,encoding='utf-8').read() if os.path.exists(q) else ''
main=read('app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java')
raid=read('app/src/main/java/com/leafvibe/leaf1game2d/RaidFilamentView.java')
eng=read('engine/src/dragons.cpp'); gradle=read('app/build.gradle'); build=read('tools/build_apk_manual.sh')
checks=[]
def check(n,ok): checks.append((n,bool(ok)))
check('navigation basse exacte','NAV = {"☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"}' in main)
check('package','com.leafvibe.leaf1game2d' in gradle)
check('schema17','schema = 17' in eng)
check('version310','versionCode 310' in gradle and '31.0.0' in gradle and '--version-code 310 --version-name 31.0.0' in build)
check('noCompress ogg',"noCompress += ['ogg']" in gradle and "zip -q -0" in build)
check('raid filament glb','AssetLoader' in raid and 'models/lineages/' in raid)
check('raid fallback','FailureListener' in raid and 'drawRaidSprites28' in main)
check('renderer hud','Rendu: Filament 3D GLB' in main)
for op in ['daily_dungeon30','endless_tower30','season_pass_claim30','achievement_claim30','element_collection_claim30','fishing_cast30','companion_care30']:
 check('op '+op, op in eng and op in main)
check('modes30 ui','drawModes30Section' in main and 'Nouveautés 30.0' in main)
# 31.0
check('feature31 moteur+ui','op=="feature31"' in eng and 'command("feature31"' in main)
check('modes31 ui tete','drawModes31Section' in main and 'Nouveautés 31.0' in main
      and main.index('drawModes31Section(c, y)')<main.index('drawModes30Section(c, y)'))
check('modes31 etat','s["modes31"]=modes31_json(now)' in eng)
check('v31 sauvegarde','j["v31"]' in eng and 'j.value("v31"' in eng)
ids=re.findall(r'\{"([a-z0-9_]+31)","',eng.split('kFeatures31')[1].split('}};')[0]) if 'kFeatures31' in eng else []
check('catalogue 38 entrees',len(ids)==38)
for need in ['trap_bomb31','shield31','revenge31','research_atk31','rune31','mail31','login31','merchant31','sweep31','maze31','world_boss31']:
 check('entree '+need, need in ids)
check('defense effets','trap_' in eng and 'clan_troops31*2' in eng)
check('puissance effets','research_atk31' in eng and 'awakening31' in eng)
check('modes tab appele','drawModesTab(c, y)' in main and 'Modes 31' in main)
check('island tab appele','drawIslandTab(c, y)' in main)
check('bubble branche','command("bubble_blow"' in main and 'command("guild16_shop"' in main)
check('checklist doc',os.path.exists(os.path.join(ROOT,'CHECKLIST-31.md')))
assets=sum(os.path.getsize(os.path.join(d,f)) for d,_,fs in os.walk(os.path.join(ROOT,'app/src/main/assets')) for f in fs)
check('assets <50Mo',assets<50_000_000)
check('pas wav',not any(f.endswith('.wav') for d,_,fs in os.walk(os.path.join(ROOT,'app/src/main/assets')) for f in fs))
for n,ok in checks: print(('OK ' if ok else 'KO ')+n)
print(f"{sum(ok for _,ok in checks)}/{len(checks)} assets={assets}")
raise SystemExit(0 if all(ok for _,ok in checks) else 1)
