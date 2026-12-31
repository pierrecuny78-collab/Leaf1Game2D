#!/usr/bin/env python3
"""Porte layout 30.0: raid Filament GLB, modes30, taille audit, invariants."""
import os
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
check('version300','versionCode 300' in gradle and '30.0.0' in gradle and '--version-code 300 --version-name 30.0.0' in build)
check('noCompress ogg',"noCompress += ['ogg']" in gradle and "zip -q -0" in build)
check('raid filament glb','AssetLoader' in raid and 'models/lineages/' in raid)
check('raid fallback','FailureListener' in raid and 'drawRaidSprites28' in main)
check('renderer hud','Rendu: Filament 3D GLB' in main)
for op in ['daily_dungeon30','endless_tower30','season_pass_claim30','achievement_claim30','element_collection_claim30','fishing_cast30','companion_care30']:
 check('op '+op, op in eng and op in main)
check('modes30 ui','drawModes30Section' in main and 'Nouveautés 30.0' in main)
check('evolutions mystere','Transcendant' in main)
assets=sum(os.path.getsize(os.path.join(d,f)) for d,_,fs in os.walk(os.path.join(ROOT,'app/src/main/assets')) for f in fs)
check('assets <50Mo',assets<50_000_000)
check('pas wav',not any(f.endswith('.wav') for d,_,fs in os.walk(os.path.join(ROOT,'app/src/main/assets')) for f in fs))
for n,ok in checks: print(('OK ' if ok else 'KO ')+n)
print(f"{sum(ok for _,ok in checks)}/{len(checks)} assets={assets}")
raise SystemExit(0 if all(ok for _,ok in checks) else 1)
