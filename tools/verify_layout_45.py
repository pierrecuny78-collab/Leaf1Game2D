import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[1]
J = root / 'app/src/main/java/com/leafvibe/leaf1game2d'
main = (J / 'MainActivity.java').read_text()
raid = (J / 'Raid25.java').read_text()
arena = (J / 'Arena27.java').read_text()
eng = (root / 'engine/src/dragons.cpp').read_text()
assets = root / 'app/src/main/assets'
checks = []
def ck(n, ok): checks.append((n, bool(ok)))
ck('version450', 'versionCode 450' in (root / 'app/build.gradle').read_text()
   and "versionName '45.0.0'" in (root / 'app/build.gradle').read_text()
   and '--version-code 450' in (root / 'tools/build_apk_manual.sh').read_text())
ck('ecrans45', 'SCR_BUILD45 = 49' in main and 'SCR_WILD45 = 50' in main
   and 'drawBuildings45' in main and 'drawWild45' in main)
ck('formes niveaux', all(x in main for x in ['120 royaumes, toutes les formes',
   '12 formes', 'opp45Tier', 'opp45Shape', 'layout_name'])
   and 'tier<5' in eng and 'idx%12' in eng and 'Raid formes' in main
   and 'Raid losange' not in main)
ck('raid formes competences', all(x in raid for x in ['shapeName45', 'deployDelay45',
   'useSkill45', 'skillCooldown45', 'layout = Math.floorMod(target.optInt("layout", 0), 12)'])
   and 'boutons compétence par pet' in main)
ck('batiments habitats', all(x in main for x in ['38 entrées uniques', 'Entrer',
   'Meilleurs producteurs', 'Récolter cet habitat', 'pets_inside',
   'candidates_best_first', 'income_per_min', 'v45_habitat_best'])
   and 'building45_catalog' in eng)
ck('oeufs differents', 'anime45' in main and 'egg%02d' in main
   and all((assets / f'anime45/egg{i:02d}.webp').exists() for i in range(10)))
ck('bebes originaux', 'anime45/baby%02d' in main
   and all((assets / f'anime45/baby{i:02d}.webp').exists() for i in range(16)))
ck('batiments paliers', all((assets / f'anime45/building{a}_t{t}.webp').exists()
   for a in range(6) for t in range(3)))
ck('menu theme', all(x in main for x in ['menu_element', 'Décor : ton œuf',
   'Décor : ton pet']) and 'menu45_element' in eng)
ck('musique45', 'music_menu45' in main or 'menu45' in main
   and (assets / 'raid25/audio/music_menu45.ogg').exists()
   and (assets / 'raid25/audio/music_raid45.ogg').exists())
ck('arene elixir', 'Arène Élixir Leaf' in main and 'ownedNames45' in arena
   and 'setupArena45' in main)
ck('village5d', (assets / 'anime45/village5d.webp').exists()
   and 'village aux rivières' in main and 'v45_wild_capture' in eng)
ck('moteur45', all(x in eng for x in ['modes45', '"v45"', 'v45_building_assign',
   'exact_pet45', 'skill45']))
ck('nav exacte', '"☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"' in main)
ck('package', 'com.leafvibe.leaf1game2d' in (root / 'app/build.gradle').read_text()
   or 'com.leafvibe.leaf1game2d' in main)
bad = [n for n, ok in checks if not ok]
print(f'verify_layout_45 {len(checks)-len(bad)}/{len(checks)}', bad or 'OK')
sys.exit(1 if bad else 0)
