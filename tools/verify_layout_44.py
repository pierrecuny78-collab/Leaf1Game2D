import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[1]
J = root / 'app/src/main/java/com/leafvibe/leaf1game2d'
main = (J / 'MainActivity.java').read_text()
dim = (J / 'Dimensions43.java').read_text()
eng = (root / 'engine/src/dragons.cpp').read_text()
checks = []
def ck(n, ok): checks.append((n, bool(ok)))
ck('version440', 'versionCode 440' in (root / 'app/build.gradle').read_text()
   and "versionName '44.0.0'" in (root / 'app/build.gradle').read_text()
   and '--version-code 440' in (root / 'tools/build_apk_manual.sh').read_text())
ck('ecrans47_48', 'SCR_PICK44 = 47' in main and 'SCR_OPP44 = 48' in main
   and 'drawPick44' in main and 'drawOpponents44' in main)
ck('selecteur explicite', all(x in main for x in ['Choisis ton pet pour',
   'aucun remplacement aléatoire', '♥ Favoris', 'Tri : Puissance', 'Chercher un pet',
   'openPick44("menu"', 'openPick44("combat"', 'openPick44("raid"',
   'openPick44("breed_a"', 'openPick44("breed_b"', 'openPick44("team"',
   'openPick44("dev"']) and 'pickstyle' in main and 'Changer de pet' not in main)
ck('portails enormes', all(x in main for x in ['PORTAILS ÉNORMES 4D/5D',
   'MONDE MMO 4D', 'MONDE SAUVAGE 5D', 'openDimensions43(0)', 'openDimensions43(1)',
   'Adversaires & progression' ]))
ck('mondes distincts', all(x in dim for x in ['drawMmo4d', 'drawWild5d',
   'MONDE MMO 4D — couches de temps', 'MONDE SAUVAGE 5D — dimensions',
   'Menu 2D', 'route:adversaires', 'Choisir pet']))
ck('adversaires complet', all(x in main for x in ['Adversaires — progression',
   'Visiter 3D', 'Scout', 'Revanche', 'league_points', 'progression',
   'defense_power', 'Historique', 'Attaquer ce royaume', 'Retour adversaires',
   'visitOpponent44', 'scout44']))
ck('moteur44', all(x in eng for x in ['pick44', 'opponent44', 'modes44', '"v44"',
   'league_points', 'progression']))
ck('nav exacte', '"☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"' in main)
ck('package', 'com.leafvibe.leaf1game2d' in (root / 'app/build.gradle').read_text()
   or 'com.leafvibe.leaf1game2d' in main)
bad = [n for n, ok in checks if not ok]
print(f'verify_layout_44 {len(checks)-len(bad)}/{len(checks)}', bad or 'OK')
sys.exit(1 if bad else 0)
