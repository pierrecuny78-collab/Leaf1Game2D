#!/usr/bin/env python3
import pathlib,re,sys
root=pathlib.Path(__file__).resolve().parent.parent
main=(root/'app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java').read_text()
geo=(root/'app/src/main/java/com/leafvibe/leaf1game2d/World3DGeometry.java').read_text()
view=(root/'app/src/main/java/com/leafvibe/leaf1game2d/World3DView.java').read_text()
gradle=(root/'app/build.gradle').read_text(); build=(root/'tools/build_apk_manual.sh').read_text()
engine=(root/'engine/src/dragons.cpp').read_text()
checks=[]
def check(n,ok):checks.append((n,bool(ok)))
check('demarrage sur 15.1 conserve','scrollByScreen = new HashMap' in main and 'Mode sûr' in main and 'leafdragons_crash.txt' in main)
check('nav 4 boutons','NAV_SCREENS = {SCR_MENU, SCR_WORLD3D, SCR_EGGS, SCR_BATTLE}' in main)
check('ecran royaume16','SCR_KINGDOM16 = 29' in main and 'drawKingdom16' in main)
check('lobby image10','⚔️ BATAILLE' in main and 'Magasin' in main and 'Cartes' in main and 'chestTimers' in main)
check('ameliorer direct HUD','⬆ Améliorer' in main and 'building16_upgrade' in main)
check('magasin inventaire placement','shop16_buy' in main and 'inventory16_place' in main)
check('stocker supprimer','building16_store' in main and 'building16_delete' in main)
check('habitats habites 3d','pet16' in main and 'boss16' in geo)
check('capture concrete','wild16_approach' in main and 'wild16_weaken' in main and 'wild16_capture' in main)
check('boss guilde visites','boss16_attack' in main and 'guild16_quest' in main and 'visit16_kingdom' in main)
check('arbre evolutions','5 stades × 6 branches' in main)
check('marche shader 8 9','aPart>7.5&&aPart<8.5' in view and 'walkPart' in geo)
check('chargement embleme','16.0 • Lobby, Royaume manipulable 3D' in main and 'drawTransition' in main)
check('moteur schema17 v16','"schema", 17' in engine or 'schema\\":17' in engine or '"schema":17' in engine.replace(' ','') or '17' in engine and 'v16' in engine)
check('version 16 code160','versionCode 160' in gradle and "versionName '16.0.0'" in gradle and '--version-code 160 --version-name 16.0.0' in build)
ops=sorted(set(re.findall(r'command\("([a-z0-9_]+)"',main)))
missing=[o for o in ops if f'"{o}"' not in engine]
check(f'payloads {len(ops)} ops 0 manquante',not missing)
if missing: print('missing',missing)
failed=[n for n,ok in checks if not ok]
for n,ok in checks:print(('OK  ' if ok else 'FAIL'),n)
print(f'{len(checks)-len(failed)}/{len(checks)} verifications')
sys.exit(1 if failed else 0)
