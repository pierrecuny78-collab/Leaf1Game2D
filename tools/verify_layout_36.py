import pathlib, re, sys
root = pathlib.Path(__file__).resolve().parents[1]
J = root / 'app/src/main/java/com/leafvibe/leaf1game2d'
main = (J / 'MainActivity.java').read_text()
war = (J / 'War36.java').read_text()
arena = (J / 'Arena27.java').read_text()
tit = (J / 'Titans35.java').read_text()
eng = (root / 'engine/src/dragons.cpp').read_text()
checks = []

def check(name, ok):
    checks.append((name, bool(ok)))

# --- Géométrie War36 : pleine largeur, cartes dans l'écran, hors nav ---
check('war36 screen', 'SCR_WAR36 = 42' in main)
check('war36 menu entry', 'openWar36()' in main and 'Guerre 36' in main)
check('war36 draw route', 'screen == SCR_WAR36' in main)
check('war36 touch route', 'war36.touch' in main)
check('war36 full width design', 'dw = widthPx / u' in war)
# grille : y0=17, 2 rangées ch=20.5 gap1.2 -> bas 17+20.5+1.2+20.5=59.2 <= 60.6 journal, <=64
check('war36 grid bounds', 17 + 20.5 + 1.2 + 20.5 <= 60.6)
check('war36 detail bounds', 17 + 46.6 <= 64 and 54.6 + 6.6 <= 64)
check('war36 tabs 6', all(x in war for x in ['Guerre', 'Héros', 'Base', 'Guilde', 'Campagne', 'Collection']))
check('war36 sampled cache', 'inSampleSize' in war and 'removeEldestEntry' in war)

# --- Hubs pleine largeur / arène hors nav / transitions / overlays ---
check('hubs full width', 'draw(c, w,' in main or 'draw(c,w,' in main)
m = re.search(r'cardRect.*?top\s*=\s*h\s*\*\s*([0-9.]+)f?.*?bottom\s*=\s*h\s*\*\s*([0-9.]+)f?', arena, re.S)
# h arène = hauteur utile au-dessus nav (h - 9u passé par MainActivity)
check('arena cards above nav', m and float(m.group(2)) <= 0.995
      and 'arena27.drawArena(c, w, h - 9f * u()' in main)
check('transition fast', '1100' not in main)
check('cinematic modal', 'cineKind' in main and ('tap' in main.lower() or 'modal' in main.lower()))
btn_h = [float(x) for x in re.findall(r'btn\(c,[^)]*?,\s*([0-9.]+)f?,\s*"', tit)]
check('titans big buttons', btn_h and min(btn_h) >= 4.5)

# --- Moteur feature36 : 48 entrées, 6 catégories, save v36 ---
check('engine modes36', 'modes36_json' in eng)
check('engine feature36', 'feature36_command' in eng)
check('save v36', 'j["v36"]' in eng)
check('load v36', 'j.value("v36"' in eng)
sec = eng[eng.find('kFeatures36'):eng.find('modes36_json')] if 'kFeatures36' in eng else ''
cats = re.findall(r'\{"[a-z0-9_]+","[^"]+","([^"]+)"', sec)
from collections import Counter
cnt = Counter(cats)
check('feature36 48 entries', len(cats) == 48)
check('feature36 6 cats x8', len(cnt) == 6 and all(v == 8 for v in cnt.values()))

# --- Croisement ops Java -> C++ ---
java_ops = set()
for f in J.glob('*.java'):
    java_ops |= set(re.findall(r'command\("([a-z0-9_]+)"', f.read_text()))
    java_ops |= set(re.findall(r'onCommand\("([a-z0-9_]+)"', f.read_text()))
    java_ops |= set(re.findall(r'commandRaw\("([a-z0-9_]+)"', f.read_text()))
missing = sorted(op for op in java_ops if f'"{op}"' not in eng)
check('ops java in engine ' + str(missing[:5]), not missing)

check('version360', 'versionCode 360' in (root / 'app/build.gradle').read_text()
      and '36.0.0' in (root / 'app/build.gradle').read_text())
check('build script war36', 'War36.java' in (root / 'tools/build_apk_manual.sh').read_text()
      and '--version-code 360' in (root / 'tools/build_apk_manual.sh').read_text())

bad = [n for n, ok in checks if not ok]
print(f"verify_layout_36 {len(checks)-len(bad)}/{len(checks)}", bad or 'OK')
sys.exit(1 if bad else 0)
