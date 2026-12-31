#!/usr/bin/env python3
import pathlib,re,sys
root=pathlib.Path(__file__).resolve().parent.parent
main=(root/'app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java').read_text()
creature=(root/'app/src/main/java/com/leafvibe/leaf1game2d/CreatureMesh.java').read_text()
geo=(root/'app/src/main/java/com/leafvibe/leaf1game2d/World3DGeometry.java').read_text()
gradle=(root/'app/build.gradle').read_text(); build=(root/'tools/build_apk_manual.sh').read_text()
checks=[]
def check(n,ok):checks.append((n,bool(ok)))
check('cause 15.0 init order corrige',main.index('scrollByScreen = new HashMap')<main.index('private float scroll = 0f'))
check('aucun scrollFor init champ','scroll = scrollFor(screen);' not in main.split('private int attackScope')[0])
check('scroll null-safe','scrollByScreen == null' in main)
check('native load protege','catch (Throwable t)' in main and 'NATIVE_READY' in main)
check('canvas avant GL differe',main.index('setContentView(rootLayout)')<main.index('attachGLViews()') and 'postDelayed(() ->' in main)
check('safe startup marker','startup_incomplete' in main and 'Mode sûr' in main)
check('error screen sans fermeture','showStartupError' in main and 'sauvegarde n' in main)
check('onDraw protege','onDrawInternal(c)' in main and 'Erreur d\'affichage isolée' in main)
check('journal crash','leafdragons_crash.txt' in main)
check('nav 4 boutons','NAV_SCREENS = {SCR_MENU, SCR_WORLD3D, SCR_EGGS, SCR_BATTLE}' in main)
check('cartes relief degrade','LinearGradient' in main and 'drawRewardBurst' in main)
check('creature detail151','detail151' in creature and 'Collier et gemme' in creature)
check('world texture details','assises de pierre' in geo and 'fleurs, touffes' in geo and 'visage/collier' in geo)
check('version 15.1 code151','versionCode 151' in gradle and "versionName '15.1.0'" in gradle and '--version-code 151 --version-name 15.1.0' in build)
ops=sorted(set(re.findall(r'command\("([a-z0-9_]+)"',main))); engine=(root/'engine/src/dragons.cpp').read_text()
missing=[o for o in ops if f'"{o}"' not in engine]
check(f'payloads {len(ops)} ops 0 manquante',not missing)
failed=[n for n,ok in checks if not ok]
for n,ok in checks:print(('OK  ' if ok else 'FAIL'),n)
print(f'{len(checks)-len(failed)}/{len(checks)} verifications')
sys.exit(1 if failed else 0)
