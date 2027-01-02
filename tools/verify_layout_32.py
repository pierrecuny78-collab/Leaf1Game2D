#!/usr/bin/env python3
"""Porte layout 32.0 : tous les jeux jouables visibles, invariants 31 conservés."""
import os, re
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
def read(p):
    q = os.path.join(ROOT, p)
    return open(q, encoding='utf-8').read() if os.path.exists(q) else ''
main = read('app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java')
play = read('app/src/main/java/com/leafvibe/leaf1game2d/Play32.java')
arena = read('app/src/main/java/com/leafvibe/leaf1game2d/Arena27.java')
raid = read('app/src/main/java/com/leafvibe/leaf1game2d/RaidFilamentView.java')
eng = read('engine/src/dragons.cpp')
gradle = read('app/build.gradle'); build = read('tools/build_apk_manual.sh')
checks = []
def check(n, ok): checks.append((n, bool(ok)))
check('navigation basse exacte', 'NAV = {"☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"}' in main)
check('package', 'com.leafvibe.leaf1game2d' in gradle)
check('schema17', 'schema = 17' in eng)
check('version320', 'versionCode 320' in gradle and '32.0.0' in gradle
      and '--version-code 320 --version-name 32.0.0' in build)
check('noCompress ogg', "noCompress += ['ogg']" in gradle and "zip -q -0" in build)
check('raid filament glb', 'AssetLoader' in raid and 'models/lineages/' in raid)
check('raid fallback', 'FailureListener' in raid and 'drawRaidSprites28' in main)
check('renderer hud', 'Rendu: Filament 3D GLB' in main)
for op in ['daily_dungeon30', 'endless_tower30', 'season_pass_claim30',
           'achievement_claim30', 'element_collection_claim30', 'fishing_cast30',
           'companion_care30']:
    check('op ' + op, op in eng and op in main)
check('modes30 ui', 'drawModes30Section' in main and 'Nouveautés 30.0' in main)
check('feature31 moteur+ui', 'op=="feature31"' in eng and 'command("feature31"' in main)
check('modes31 ui', 'drawModes31Section' in main and 'Nouveautés 31.0' in main)
check('modes31 etat', 's["modes31"]=modes31_json(now)' in eng)
check('v31 sauvegarde', 'j["v31"]' in eng and 'j.value("v31"' in eng)
ids31 = re.findall(r'\{"([a-z0-9_]+31)","', eng.split('kFeatures31')[1].split('}};')[0]) \
    if 'kFeatures31' in eng else []
check('catalogue 38 entrees', len(ids31) == 38)
check('defense effets', 'trap_' in eng and 'clan_troops31*2' in eng)
check('island tab appele', 'drawIslandTab(c, y)' in main)
check('bubble branche', 'command("bubble_blow"' in main and 'command("guild16_shop"' in main)
# 32.0
check('play32 dans build', 'Play32.java' in build)
check('ecran play32', 'SCR_PLAY32 = 38' in main and 'play32.draw(c' in main
      and 'play32.touch(' in main)
check('entree menu jeux32', '"Jeux 32"' in main and 'openPlay32(null)' in main)
check('entree combat td', 'openPlay32("td32")' in main)
check('op play32_result', 'op=="play32_result"' in eng and 'command("play32_result"' in main)
check('op arena32_result', 'op=="arena32_result"' in eng and 'command("arena32_result"' in main)
check('arena resultat unique', 'resultBattleId' in arena and 'arena32_claimed' in eng)
check('arena progression', 'arena32_league_name' in eng and 'chest_progress' in eng
      and 'drawPlay32Section' in main)
check('modes32 etat', 's["modes32"]=modes32_json(now)' in eng)
check('v32 sauvegarde', 'j["v32"]' in eng and 'j.value("v32"' in eng)
ids32 = re.findall(r'\{"([a-z0-9_]+32)","', eng.split('kPlay32')[1].split('}};')[0]) \
    if 'kPlay32' in eng else []
check('catalogue 30 jeux', len(ids32) == 30)
for need in ['td32', 'arene32', 'campagne32', 'boss32', 'capture32',
             'village_social32', 'village_vivant32', 'mmo32', 'guilde32',
             'cuisine32', 'mine32', 'labyrinthe32', 'expedition32',
             'roguelike32', 'peche32', 'quiz32', 'alchimie32', 'agriculture32',
             'clicker32', 'memoire32', 'portes32', 'rythme32', 'geo32',
             'course32', 'deck32', 'autobattler32', 'survie32',
             'construction32', 'histoire32', 'tycoon32']:
    check('jeu moteur ' + need, need in ids32)
    check('jeu ui ' + need, ('"%s"' % need) in play)
check('23 modes sans probabilite', 'play32ForMode14(mid)' in main
      and 'command("mode_play"' not in main)
check('feature31 modes jouables', 'play32ForFeature31(fid)' in main)
check('td placement reel', 'distToPath' in play and 'Vague ' in play)
check('checklist doc', os.path.exists(os.path.join(ROOT, 'CHECKLIST-32.md')))
assets = sum(os.path.getsize(os.path.join(d, f))
             for d, _, fs in os.walk(os.path.join(ROOT, 'app/src/main/assets')) for f in fs)
check('assets <50Mo', assets < 50_000_000)
check('pas wav', not any(f.endswith('.wav')
      for d, _, fs in os.walk(os.path.join(ROOT, 'app/src/main/assets')) for f in fs))
for n, ok in checks: print(('OK ' if ok else 'KO ') + n)
print(f"{sum(ok for _, ok in checks)}/{len(checks)} assets={assets}")
raise SystemExit(0 if all(ok for _, ok in checks) else 1)
