#!/usr/bin/env python3
"""49 pets IA de toutes les facettes : vérifications statiques du code.

Royaume/raid/fiche montrent le même artwork IA que Menu/Index, vue selon
l'angle caméra ; réglage IA/procédural ; non-régression 48 (récolte
clignotante, boutique unique, inventaire partout) et navigation 46.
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
turn = read(J + 'Turn49.java')
raidf = read(J + 'RaidFilamentView.java')
raid3 = read(J + 'Raid3DView.java')
eng = read('engine/src/dragons.cpp')
gradle = read('app/build.gradle')
build = read('tools/build_apk_manual.sh')

# --- Turn49 : mapping identité + secteurs ---
ck('turn49 bandes baby mid titan', all(x in turn for x in [
    'BAND_NAMES = {"baby", "mid", "titan"}', 'stage <= 2 ? 0 : stage <= 5 ? 1 : 2',
    'turn49/', 'atlasCount() { return 16 + 16 + 64; }']))
ck('turn49 8 vues noms', all(x in turn for x in [
    '"Face"', '"Profil droit"', '"Dos"', '"Profil gauche"', 'VIEWS = 8']))
ck('turn49 hysteresis', 'prevView' in turn and 'toRadians(6.0)' in turn)

# --- Royaume : sprite IA au sol, vue selon caméra, ombre, repli 48 ---
ck('royaume mode ia defaut', 'petModeIA49 = true' in world
   and 'setPetMode49' in world)
ck('royaume placements partages', 'petPlacements' in geom
   and 'petPlacements' in world)
ck('royaume sprite groupe4 atlas', 'sp.group = 4' in world.replace(' ', ' ').replace('sp.group=4', 'sp.group = 4')
   or 'group = 4' in geom)
ck('royaume vue angle camera', 'Turn49.viewFor(Turn49.relAngle(' in world
   and 'prevView49' in world)
ck('royaume pieds au sol', '12f / 320f' in world and 'groundShadow49' in world)
ck('royaume repli procedural', 'Models47.pet(pl.plan' in world)
ck('royaume identite visual', 'pet.visual = petArt48(d)' in main
   and 'pe.visual = pe.seed' in main and 'we.visual = we.seed' in main)

# --- Fiche rotation réelle 8 vues ---
ck('fiche rotation 8 vues', 'drawTurn49' in main
   and 'Turn49.VIEW_NAMES' in main and 'Math.PI / 4' in main)
ck('fiche plus ecrasement', 'c.scale((float) Math.cos(petYaw37)' not in main)

# --- Raid : IA overlay, GLB/procedural seulement en mode procedural ---
ck('raid overlay ia', 'petModeIA49()' in main and 'drawTurn49(c, u.cardArt' in main)
ck('raid filament skip glb ia', 'setPetMode49' in raidf
   and 'if (petModeIA49)' in raidf)
ck('raid opengl ombre ia', 'setPetMode49' in raid3
   and 'groundShadow49' in raid3)

# --- Réglage + moteur v49 ---
ck('reglage bouton ia procedural', 'Pets du royaume : IA toutes les vues' in main
   and 'v49_pet_mode' in main and 'pet_mode49_ia' in main)
ck('moteur v49 etat save load op', all(x in eng for x in [
    'pet_mode49', 'v49_json', 'j["v49"]', '"v49_pet_mode"',
    's["v49"]=v49_json(now)']))

# --- Non-régression 48/46 ---
ck('recolte clignotante conservee', 'drawHarvest48' in main and 'Tout récolter' in main)
ck('boutique unique conservee', main.count('goScreen(SCR_SHOP') == 1
   and 'openBoutique48' in main)
ck('equipes inventaire conservees', 'teamPets48' in main and 'v48_team_set' in eng)
ck('recherche hubs barres conservees', 'SCR_SEARCH46' in main
   and 'anchor46' in main and 'ROUTES37' in main)
ck('nav bas exacte', all(x in main for x in ['"Menu"', '"Royaume"'])
   and 'Œufs' in main and 'Combat' in main)

# --- Version + build ---
ck('version 49', 'versionCode 490' in gradle and "versionName '49.0.0'" in gradle
   and '--version-code 490 --version-name 49.0.0' in build)
ck('build inclut Turn49', 'Turn49.java' in build)

# --- Assets atlas présents (si génération terminée) ---
assets = root / 'app/src/main/assets/turn49'
counts = {}
for band, want in [('baby', 16), ('mid', 16), ('titan', 64)]:
    d = assets / band
    counts[band] = len(list(d.glob('pet*.webp'))) if d.exists() else 0
    ck(f'atlas {band} {counts[band]}/{want}', counts[band] == want)

fails = [n for n, ok in checks if not ok]
for n, ok in checks:
    print(('OK  ' if ok else 'FAIL') + ' ' + n)
print(f'verify_layout_49: {len(checks) - len(fails)}/{len(checks)}')
sys.exit(1 if fails else 0)
