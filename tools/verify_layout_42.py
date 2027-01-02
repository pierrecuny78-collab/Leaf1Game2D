import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[1]
J = root / 'app/src/main/java/com/leafvibe/leaf1game2d'
main = (J / 'MainActivity.java').read_text()
hyb = (J / 'Hybrid42.java').read_text()
eng = (root / 'engine/src/dragons.cpp').read_text()
checks = []
def ck(n, ok): checks.append((n, bool(ok)))
ck('version420', 'versionCode 420' in (root / 'app/build.gradle').read_text()
   and "versionName '42.0.0'" in (root / 'app/build.gradle').read_text())
ck('ecran45', 'SCR_HYBRID42 = 45' in main and 'openHybrid42' in main)
ck('entree menu', 'sanctuaire42' in main and 'Sanctuaire 42' in main)
ck('5 piliers', all(x in hyb for x in ['Amitié', 'Tribus', 'Combat', 'Sanctuaire', 'Radar']))
ck('vue fixe combat', 'Vue fixe' in hyb and 'hand' in hyb)
ck('semi-chibi', 'chibi' in hyb and 'heroArt' in hyb)
ck('assets42', len(list((root / 'app/src/main/assets/anime42').glob('*.webp'))) == 23)
ck('moteur42', all(x in eng for x in ['hybrid42_radar', 'hybrid42_friend',
   'hybrid42_summon', 'hybrid42_assign', 'hybrid42_squad_auto',
   'hybrid42_battle_start', 'hybrid42_battle', 'modes42', '"v42"']))
ck('gacha sain', 'Aucun achat' in eng)
ck('deck41 conserve', 'Choisis tes pets de raid' in main)
ck('build script', 'Hybrid42.java' in (root / 'tools/build_apk_manual.sh').read_text()
   and '--version-code 420' in (root / 'tools/build_apk_manual.sh').read_text())
bad = [n for n, ok in checks if not ok]
print(f'verify_layout_42 {len(checks)-len(bad)}/{len(checks)}', bad or 'OK')
sys.exit(1 if bad else 0)
