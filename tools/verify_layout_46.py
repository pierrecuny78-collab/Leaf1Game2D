#!/usr/bin/env python3
"""46 rassemblement : menu borné, hubs, recherche, barre rapide, routes."""
import pathlib, re, sys
root = pathlib.Path(__file__).resolve().parents[1]
J = root / 'app/src/main/java/com/leafvibe/leaf1game2d'
main = (J / 'MainActivity.java').read_text()
eng = (root / 'engine/src/dragons.cpp').read_text()
checks = []
def ck(n, ok): checks.append((n, bool(ok)))
ck('version460', 'versionCode 460' in (root/'app/build.gradle').read_text()
   and "versionName '46.0.0'" in (root/'app/build.gradle').read_text()
   and '--version-code 460' in (root/'tools/build_apk_manual.sh').read_text())
menu = main[main.find('private void drawMainMenu'):main.find('private void drawMenuRow29')]
ck('menu rassemble', 'hub46Open' in menu and 'HUB37[ci]' in menu
   and 'worlds43' not in menu and 'Tout le reste' not in menu
   and 'MONDE MMO 4D' in menu and 'MONDE SAUVAGE 5D' in menu
   and 'Choisir mon pet' in menu and 'openSearch46(0)' in menu)
ck('menu favoris recents', 'strList46("favorites")' in menu
   and 'strList46("recents")' in menu)
ck('recherche universelle', 'SCR_SEARCH46 = 51' in main
   and 'private float drawSearch46' in main and 'Tes pets' in main
   and 'Bâtiments, habitats & tours' in main and 'toggleFav46' in main
   and 'norm46' in main)
ck('barre rapide collante', 'drawQuickBar46(c, leftU, rightU)' in main
   and 'float top = 18.2f' in main and '⬆ Haut' in main
   and 'anchor46' in main and main.count('anchor46("') >= 40)
ck('onglets contextuels', all(x in main for x in
   ['SCR_EGGS || screen == SCR_INDEX', 'SCR_BUILD45', 'SCR_OPP44',
    'SCR_STRATEGY', 'SCR_DRAGONS', 'SCR_BATTLE']))
ck('doublons retires', '46 onglets Œufs/Index/Élevage dans la barre rapide' in main
   and '46 onglets Tous/Royaume/Habitats/Tours' in main
   and '46 tranches de niveau dans la barre rapide' in main)
# Toutes les routes atteignables : un case par id dans openRoute37
routes = re.findall(r'\{"([a-z0-9_]+)","(\d)","[^"]*","([^"]*)"\}',
                    main[main.find('ROUTES37'):main.find('private void openRoute37')])
route_fn = main[main.find('private void openRoute37'):main.find('private void openMode26')]
missing = [r[0] for r in routes if f'case "{r[0]}"' not in route_fn]
ck(f'routes atteignables {len(routes)}', len(routes) >= 50 and not missing)
ck('hubs comptes', [sum(1 for r in routes if r[1]==str(i)) for i in range(5)]
   == [9, 14, 13, 6, 8])
ck('nav exacte', '"☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"' in main)
ck('moteur v46', all(x in eng for x in ['"v46"', 'modes46', 'v46_nav',
   'v46_search', 'v46_quick']))
# Bornes menu simulées : ratios portrait -> très large, aucune boîte dehors.
def boxes(ratio):
    # u() : designH selon ratio, W et navTop en unités
    designH = 88 if ratio > 2.15 else 84 if ratio > 1.95 else 80 if ratio > 1.7 else 76 if ratio < 1.55 else 78
    # écran 1600px de large de référence, hauteur = 1600/ratio
    wpx, hpx = 1600.0, 1600.0 / ratio
    safeW = max(320, wpx - max(24, wpx * 0.035)); safeH = max(220, hpx - max(14, hpx * 0.025))
    u = min(safeW / 104, safeH / designH)
    W = wpx / u; navTop = hpx / u - 9
    portalY, portalH = 11.6, max(12.5, min(16.5, navTop * 0.23))
    hubY = portalY + portalH + 1.4; hubH = max(8.5, min(11, navTop * 0.14))
    by = navTop - 8.2 - 0.8; pathY = by - 6.5
    panelY = hubY + hubH + 1.6; panelH = max(14, by - panelY - 1.6)
    return W, navTop, portalY + portalH, hubY + hubH, pathY, by + 8.2, panelY + panelH
ok = True
for ratio in [0.5, 0.75, 1.0, 1.33, 1.55, 1.78, 2.0, 2.2, 2.4]:
    W, navTop, portalB, hubB, pathY, barB, panelB = boxes(ratio)
    ok &= barB <= navTop + 0.01 and portalB < hubB < navTop and W >= 100
    print(f'ratio {ratio}: W={W:.0f} navTop={navTop:.0f} portails<{portalB:.0f} hubs<{hubB:.0f} chemin={pathY:.0f} barre<{barB:.0f}')
ck('bornes menu ratios', ok)
bad = [n for n, okk in checks if not okk]
print(f'verify_layout_46 {len(checks)-len(bad)}/{len(checks)}', bad or 'OK',
      ('routes manquantes: ' + str(missing)) if missing else '')
sys.exit(1 if bad else 0)
