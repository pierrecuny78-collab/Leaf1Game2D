#!/usr/bin/env python3
"""47 défis/difficultés/modificateurs/synergies/records : vérifications statiques.

Partie moteur : doit passer dès la 47 moteur. Partie UI (MainActivity,
version 47.0.0) : SKIP propre tant que l'intégration UI n'est pas faite,
puis vérifiée automatiquement dès que les marqueurs 47 apparaissent.
"""
import pathlib, re, sys
root = pathlib.Path(__file__).resolve().parents[1]
J = root / 'app/src/main/java/com/leafvibe/leaf1game2d'
eng = (root / 'engine/src/dragons.cpp').read_text()
tests = (root / 'engine/tests/dragons_test.cpp').read_text()
checks, skips = [], []
def ck(n, ok): checks.append((n, bool(ok)))
def skip(n, why): skips.append((n, why))

# --- Moteur v47 ---
ck('moteur bloc v47 sauvegarde', '"v47"' in eng and 'difficulty47' in eng
   and 'modifiers47' in eng and 'records47' in eng and 'history47' in eng
   and 'challenges47' in eng and 'baselines47' in eng and 'counts47' in eng
   and 'journal47' in eng)
ck('moteur modes47 expose', 'modes47_json' in eng and 's["modes47"]' in eng)
ck('moteur route defis47 hub Jeux',
   '{"defis47",3,"Défis, difficultés & records"}' in eng)
ck('moteur ops v47', all(x in eng for x in [
   'v47_difficulty', 'v47_modifier', 'v47_challenge_claim', 'v47_record',
   'v47_synergy', 'v47_tutorial', 'Opération 47 inconnue']))
ck('moteur modificateurs connus', all(x in eng for x in [
   'elixir_double', 'tours_fortes', 'pets_rapides', 'nuit_raid',
   'butin_double', 'capture_douce']))
ck('moteur effets branches', 'loot47_pct()' in eng and 'capture47_chance(' in eng
   and 'synergy47_bonus_pct(deck_pets)' in eng and 'synergy47_pct' in eng)
ck('moteur synergies nommees', all(x in eng for x in [
   'Vapeur', 'Orage vivant', 'Éclipse', 'Arc-en-ciel Leaf']))
ck('moteur defis quotidiens hebdomadaires',
   'challenges_daily' in eng and 'challenges_weekly' in eng
   and 'challenge_claimed_total' in eng)
ck('moteur records', all(x in eng for x in [
   'best_destruction', 'fastest_raid_s', 'arena_crowns_best', 'combo_best']))
ck('tests v47', '[v47]' in tests and 'defis47' in tests
   and 'v47_challenge_claim' in tests)
# Routes moteur : 54 (53 en 46 + defis47), ids uniques, hubs 0..4.
routes = re.findall(r'\{"([a-z0-9_]+)",(\d),"([^"]*)"\}',
                    eng[eng.find('routes46()'):eng.find('find_route46')])
ids = [r[0] for r in routes]
ck(f'routes moteur {len(routes)}', len(routes) == 54 and len(set(ids)) == 54
   and 'defis47' in ids and all(0 <= int(r[1]) <= 4 for r in routes))

# --- UI 47 : SKIP tant que non intégrée ---
main_path = J / 'MainActivity.java'
main = main_path.read_text() if main_path.exists() else ''
gradle = (root / 'app/build.gradle').read_text()
ui_markers = ['defis47', 'modes47', 'v47_difficulty', 'v47_challenge_claim']
if not any(x in main for x in ui_markers):
    skip('ui defis47', 'MainActivity sans marqueur 47 : intégration UI à venir')
else:
    ck('ui defis47', all(x in main for x in ui_markers))
    ck('ui label exact', 'Défis, difficultés & records' in main)
if "versionName '47.0.0'" not in gradle:
    skip('version 47.0.0', 'build.gradle pas encore en 47.0.0 (intégration)')
else:
    ck('version 47.0.0', 'versionCode 470' in gradle)

# --- Intégration 47 (modèles 3D au sol + jeux) ---
def read(n):
    f = J / n
    return f.read_text() if f.exists() else ''
models = read('Models47.java'); world = read('World3DGeometry.java')
wview = read('World3DView.java'); raidf = read('RaidFilamentView.java')
raid3d = read('Raid3DView.java'); raid25 = read('Raid25.java')
arena = read('Arena27.java'); play = read('Play32.java')
ck('models47 api', all(x in models for x in [
   'buildingIds47', 'buildingAnimated', 'elementColor47', 'rubble']))
ck('royaume modeles 3d sol', 'Models47.building(' in world
   and 'Models47.decor(' in world and 'Models47.pet(' in wview
   and 'buildDyn47' in wview)
ck('raid modeles 3d sol', 'Models47.building(' in raidf
   and 'Models47.rubble(' in raidf and 'Models47.building(' in raid3d
   and 'Models47.pet(' in raid3d)
ck('raid ferme grenier labo', all(x in raid25 for x in [
   'Ferme du royaume', 'Grenier des récoltes', 'Laboratoire runique',
   'difficulty47', 'modToursFortes47']))
ck('arene47 api', all(x in arena for x in [
   'setModifiers47', 'crowns47', 'finished47', 'resultSummary47']))
ck('play32 difficulte47', 'setDifficulty47' in play and 'difficulty47()' in play)
ck('ui ecran defis47', 'SCR_DEFIS47' in main and 'drawDefis47' in main
   and 'v47_modifier' in main and 'v47_record' in main
   and 'v47_tutorial' in main)
ck('ui apercu batiment 3d', 'drawModel47Preview' in main
   and 'Models47.building(' in main)
# Routes UI : 51 (50 en 46 + defis47), hub Jeux = 7 entrées.
ui_routes = re.findall(r'\{"([a-z0-9_]+)","(\d)","[^"]*","[^"]*"\}', main)
ck(f'routes ui {len(ui_routes)}', len(ui_routes) == 51
   and len({r[0] for r in ui_routes}) == 51
   and sum(1 for r in ui_routes if r[1] == '3') == 7)
ck('nav basse exacte', all(x in main for x in
   ['"Menu"', '"Royaume"', '"Œufs (Index)"', '"Combat"']))

bad = [n for n, ok in checks if not ok]
for n, why in skips:
    print(f'SKIP {n} : {why}')
print(f'verify_layout_47 {len(checks)-len(bad)}/{len(checks)}',
      bad or 'OK', f'({len(skips)} SKIP)' if skips else '')
sys.exit(1 if bad else 0)
