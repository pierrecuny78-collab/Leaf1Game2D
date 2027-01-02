import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[1]
J = root / 'app/src/main/java/com/leafvibe/leaf1game2d'
main = (J / 'MainActivity.java').read_text()
dim = (J / 'Dimensions43.java').read_text()
eng = (root / 'engine/src/dragons.cpp').read_text()
raid = (J / 'Raid25.java').read_text()
arena = (J / 'Arena27.java').read_text()
checks = []
def ck(n, ok): checks.append((n, bool(ok)))
ck('version430', 'versionCode 430' in (root / 'app/build.gradle').read_text()
   and "versionName '43.0.0'" in (root / 'app/build.gradle').read_text())
ck('ecran46', 'SCR_DIM43 = 46' in main and 'openDimensions43' in main)
ck('menu2d jouable', all(x in main for x in ['MENU 2D JOUABLE', 'Marcher', 'dim43_move',
   'Changer de pet', 'Touche le chemin', 'anime43']))
ck('entrees mondes', all(x in main for x in ['Royaume 3D', 'Raid losange', 'MMO 4D',
   'Sauvage 5D', 'Combat & jeux', 'Œufs (Index)']))
ck('summon conserve', 'SUMMON SHOWCASE' in main and 'summon15' in main)
ck('mmo4d sauvage5d', all(x in dim for x in ['MONDE MMO 4D', 'MONDE SAUVAGE 5D',
   'simulés hors ligne', 'Radar 5D', 'Portail temporel']))
ck('combat jeux nommes', 'Combat & jeux' in dim and '1vs1' in eng and '6vs6' in eng)
ck('elevage equipes', all(x in dim for x in ['Élevage & équipes', 'Inventaire', 'Nourrir & évoluer']))
ck('style pet', 'Style du pet' in dim and 'dim43_style' in eng)
ck('raid losange', 'Math.abs(x) / 19f + Math.abs(z + 5f) / 13f' in raid
   and 'losange' in (J / 'RaidFilamentView.java').read_text()
   and 'losange' in (J / 'Raid3DView.java').read_text())
ck('royaume hud rassemble', all(x in main for x in ['Raid losange', 'Améliorer',
   'Personnaliser', 'Boutique']))
ck('feed corrige', 'count < 5000' in eng and 'meals < 5000' in main
   and "Nourrir jusqu'à l'évolution" in main)
ck('cartes contain', 'drawContain43' in main and 'contain' in arena
   and 'size*1.72f, h = size*1.72f;\n            RectF' not in main)
ck('assets43', sorted(p.name for p in (root / 'app/src/main/assets/anime43').glob('*.webp'))
   == ['combat.webp', 'menu2d.webp', 'mmo4d.webp', 'wild5d.webp'])
ck('moteur43', all(x in eng for x in ['dim43_move', 'dim43_layer', 'dim43_biome',
   'dim43_game', 'dim43_style', 'modes43', '"v43"']))
ck('nav exacte', '"☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"' in main)
ck('build script', 'Dimensions43.java' in (root / 'tools/build_apk_manual.sh').read_text()
   and '--version-code 430' in (root / 'tools/build_apk_manual.sh').read_text())
bad = [n for n, ok in checks if not ok]
print(f'verify_layout_43 {len(checks)-len(bad)}/{len(checks)}', bad or 'OK')
sys.exit(1 if bad else 0)
