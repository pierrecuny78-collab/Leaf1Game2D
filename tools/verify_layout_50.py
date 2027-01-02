#!/usr/bin/env python3
"""50 facettes partout + Atelier de création : vérifications statiques.

Bâtiments/décor/poses/œufs/icônes/arène IA, réglages graphisme/gameplay,
créations persistées, non-régression 49/48/46, Menu borné, routes.
"""
import pathlib, re, sys
root = pathlib.Path(__file__).resolve().parents[1]
checks = []
def ck(n, ok): checks.append((n, bool(ok)))
def read(p):
    f = root / p
    return f.read_text() if f.exists() else ''

J = 'app/src/main/java/com/leafvibe/leaf1game2d/'
main = read(J + 'MainActivity.java')
world = read(J + 'World3DView.java')
geom = read(J + 'World3DGeometry.java')
facet = read(J + 'Facet50.java')
arena = read(J + 'Arena27.java')
play = read(J + 'Play32.java')
raidf = read(J + 'RaidFilamentView.java')
raid3 = read(J + 'Raid3DView.java')
eng = read('engine/src/dragons.cpp')
gradle = read('app/build.gradle')
build = read('tools/build_apk_manual.sh')

# --- Facet50 mapping ---
ck('facet 38 batiments', facet.count('"habitat_') >= 10
   and '"hotel_ville"' in facet and '"tower_9"' in facet)
ck('facet 4 vues hysteresis', 'buildingViewFor' in facet
   and 'toRadians(8.0)' in facet)
ck('facet poses chemins', 'facet50/poses/' in facet and 'POSE_ATTACK' in facet)
ck('facet decor oeufs', 'DECOR_NAMES' in facet and 'eggPath' in facet)

# --- Royaume IA ---
ck('royaume batiments ia defaut', 'buildingIA50 = true' in world
   and 'setBuildingMode50' in world)
ck('royaume sprite groupe5 batiment', 'sp.group = bi >= 0 ? 5 : 6' in geom)
ck('royaume sprite groupe7 pose', 'sp.group = pose >= 0 ? 7 : 4' in geom)
ck('royaume vue batiment camera', 'Facet50.buildingViewFor' in world
   and 'prevView50' in world)
ck('royaume shiny variante teinte', 'shinyTint' in geom
   and 'paletteTint' in geom and 'sameTint50' in world)
ck('royaume repli procedural 47', 'Models47.building(e.item' in geom
   and 'buildingIA50 &&' in geom)
ck('royaume nature ia densite', 'decorDensity50' in geom
   and 'natureArt' in geom)

# --- Fiche / Menu / raid poses ---
ck('fiche poses boutons', 'pose50Detail' in main and 'drawPose50' in main
   and 'Facet50.POSE_NAMES' in main)
ck('menu pose joie repas', 'menuPose50' in main and 'POSE_EAT' in main)
ck('raid batiments ia overlay', 'buildingModeIA50()' in main
   and 'drawBuilding50(c, bid50' in main)
ck('raid pose attaque', 'attack50' in main and 'POSE_ATTACK' in main)
ck('raid filament skip procedural ia',
   raidf.count('World3DGeometry.buildingIA50') >= 2)
ck('raid opengl skip procedural ia', 'World3DGeometry.buildingIA50' in raid3)

# --- Œufs / icônes / arène / mini-jeux ---
ck('oeufs facettes', 'Facet50.eggPath' in main)
ck('icones boutique ia', 'drawIcon50' in main and 'tabIcons50' in main)
ck('arene tours pont ia', 'arenaKing50' in arena and 'arenaBridge50' in arena)
ck('minijeux decor ia', 'decor50' in play)

# --- Atelier + réglages + moteur v50 ---
ck('atelier ecran route', 'SCR_ATELIER50 = 54' in main
   and '"atelier50"' in main and 'drawAtelier50' in main)
ck('atelier creation variante banniere theme',
   all(x in main for x in ['v50_create_pet', 'v50_create_banner', 'v50_theme']))
ck('atelier defi defense boss photo guestbook',
   all(x in main for x in ['v50_challenge_play', 'v50_defense',
                           'v50_boss_rush', 'v50_photo', 'v50_guestbook']))
ck('reglages presets', 'v50_preset' in main and 'drawSettings50' in main)
ck('moteur v50 etat save load ops', all(x in eng for x in [
    'settings50', 'v50_json', 'j["v50"]', '"v50_setting"',
    's["v50"]=v50_json(now)', '"v50_challenge_play"']))
ck('reglages branches effets', all(x in main for x in [
    'harvest_blink', 'cam_speed', 'button_size', 'ui_theme',
    'confirm_spend', 'combat_speed', 'auto_skill']))

# --- Non-régression 49/48/46 + Menu borné ---
ck('pets ia 49 conserve', 'petModeIA49' in main and 'drawTurn49' in main)
ck('recolte clignotante conservee', 'Tout récolter' in main)
ck('boutique unique conservee', main.count('goScreen(SCR_SHOP') == 1)
ck('recherche hubs conservees', 'SCR_SEARCH46' in main and 'ROUTES37' in main)
routes = re.findall(r'\{"[a-z0-9_]+","[0-4]"', main)
ck(f'routes ui {len(routes)} (>=52)', len(routes) >= 52)
ck('nav bas exacte', 'NAV_SCREENS = {SCR_MENU, SCR_WORLD3D, SCR_EGGS, SCR_BATTLE}'
   in main)

# --- Version + build ---
ck('version 50', 'versionCode 500' in gradle and "versionName '50.0.0'" in gradle
   and '--version-code 500 --version-name 50.0.0' in build)
ck('build inclut Facet50', 'Facet50.java' in build)

# --- Assets facet50 présents ---
assets = root / 'app/src/main/assets/facet50'
def count(pat):
    return len(list(assets.glob(pat))) if assets.exists() else 0
for name, pat, want in [
        ('poses baby', 'poses/baby/pet*.webp', 16),
        ('poses mid', 'poses/mid/pet*.webp', 16),
        ('poses titan', 'poses/titan/pet*.webp', 64),
        ('batiments', 'buildings/*.webp', 38),
        ('decor', 'decor/*.webp', 30)]:
    n = count(pat)
    ck(f'assets {name} {n}/{want}', n >= want if name == 'decor' else n == want)

fails = [n for n, ok in checks if not ok]
for n, ok in checks:
    print(('OK  ' if ok else 'FAIL') + ' ' + n)
print(f'verify_layout_50: {len(checks) - len(fails)}/{len(checks)}')
sys.exit(1 if fails else 0)
