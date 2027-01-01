import pathlib, re, sys
from collections import Counter
root = pathlib.Path(__file__).resolve().parents[1]
J = root / 'app/src/main/java/com/leafvibe/leaf1game2d'
main = (J / 'MainActivity.java').read_text()
raid = (J / 'Raid25.java').read_text()
fil = (J / 'RaidFilamentView.java').read_text()
r3d = (J / 'Raid3DView.java').read_text()
geo = (J / 'World3DGeometry.java').read_text()
eng = (root / 'engine/src/dragons.cpp').read_text()
checks = []
def check(name, ok): checks.append((name, bool(ok)))

# Registre unique : 5 catégories, routes uniques, compteurs
routes = re.findall(r'\{"([a-z0-9]+)","([0-4])","[^"]+","[^"]+"\}', main)
ids = [r[0] for r in routes]
check('routes uniques', len(ids) == len(set(ids)) and len(ids) >= 35)
cnt = Counter(r[1] for r in routes)
check('5 categories non vides', len(cnt) == 5 and all(cnt[str(i)] >= 5 for i in range(5)))
check('hubs labels', all(x in main for x in ['Royaume', 'Guerre', 'Pets', 'Jeux', 'Légende']))
check('openRoute37', 'openRoute37' in main)
# Menu : plus de rails/rangées défilantes, budget hors chips <= 12
menu = main[main.find('private void drawMainMenu'):main.find('private void drawMenuRow29')]
check('menu sans rails', 'leftLabels' not in menu and 'drawMenuRow29(c' not in menu)
check('menu categories', 'HUB37[ci]' in menu and 'ROUTES37' in menu)
check('menu budget', menu.count('button(c') <= 12)
# En-tête 1 bouton, nav masquée raid
header = main[main.find('private void drawHeader'):main.find('private void drawNav')]
check('header 1 bouton', header.count('button(c') == 1)
check('nav masquee raid', 'nav masquée pendant le raid' in main)
check('hubs sans numero', not any(x in main for x in ['"🎮 Jeux 32"','"Atelier Anime 34"','"Titans 35"','"Guerre 36"','"Légende 2027"','Jeux 32",']))
# Évolution unique par nourriture
check('feed_batch java', 'feed_batch' in main and 'until_stage' in main)
check('feed_batch engine', 'op=="feed_batch"' in eng or 'op == "feed_batch"' in eng)
check('evo auto engine', 'apply_feed_evolution37' in eng)
check('pet rotation', 'petYaw37' in main and 'drawArmor37' in main)
check('forme 9', 'Forme " + (stage + 1) + "/9' in main)
# Raid GLB réel, périmètre exact, préchargement, base simple
check('raid pet reel', 'glbLineage' in raid and 'glb_stage' in eng)
check('keyFor reel', 'u.glbLineage' in fil)
check('eviction glb', 'if (slotByUnit.size() >= MAX_GLB_UNITS) return;' not in fil)
check('preload scout', 'preloadKeys37' in fil and 'preloadRaidDeck37' in main)
for name, src in [('filament', fil), ('raid3d', r3d)]:
    check('perimetre ' + name, '17f' in src and '11.5f' in src and '8.2f' not in src)
check('deployZoneOk', 'ex * ex + ez * ez >= 1f' in raid)
check('base simple', 'i < 16' in raid and 'Laboratoire de siège' not in raid)
# Bâtiments liste unique + paliers rendus
check('batiments liste unique', 'drawBuildingsUnique37' in main and 'drawBuildingTier37' in main)
check('palier monde non plafonne', 'Math.min(8.6f, 6.8f * sc)' not in geo and 'tierHeight' in geo)
# Îles écran unique direct + errants
check('iles directes', 'openworld_buy_island' in main and 'island_wanderers' in main)
check('iles engine direct', 'buyable_direct' in eng and 'islands_direct37' in eng)
# Sauvegarde schéma 17 additive v37
check('save v37', 'j["v37"]' in eng)
check('schema17', 'schema' in eng and '17' in eng)
# Ops Java -> C++
java_ops = set()
for f in J.glob('*.java'):
    t = f.read_text()
    java_ops |= set(re.findall(r'command\("([a-z0-9_]+)"', t))
    java_ops |= set(re.findall(r'onCommand\("([a-z0-9_]+)"', t))
    java_ops |= set(re.findall(r'commandRaw\("([a-z0-9_]+)"', t))
missing = sorted(op for op in java_ops if f'"{op}"' not in eng)
check('ops java in engine ' + str(missing[:5]), not missing)
check('version370', 'versionCode 370' in (root / 'app/build.gradle').read_text()
      and '37.0.0' in (root / 'app/build.gradle').read_text())
check('build script 370', '--version-code 370' in (root / 'tools/build_apk_manual.sh').read_text())
bad = [n for n, ok in checks if not ok]
print(f"verify_layout_37 {len(checks)-len(bad)}/{len(checks)}", bad or 'OK')
sys.exit(1 if bad else 0)
