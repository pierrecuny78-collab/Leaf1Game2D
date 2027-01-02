import pathlib,sys
root=pathlib.Path(__file__).resolve().parents[1];J=root/'app/src/main/java/com/leafvibe/leaf1game2d'
main=(J/'MainActivity.java').read_text();eng=(root/'engine/src/dragons.cpp').read_text();checks=[]
def ck(n,ok):checks.append((n,bool(ok)))
ck('version400','versionCode 400' in (root/'app/build.gradle').read_text() and '40.0.0' in (root/'app/build.gradle').read_text())
ck('menu interactions',all(x in main for x in ['Caresser','Nourrir','Jouer','Appeler','Danser','1 VS 1','pet_interact40']))
ck('touch rotate zoom','menuPet40Yaw' in main and 'menuPet40Zoom' in main and 'glisse pour tourner' in main)
ck('duel engine','mode=="duel40"' in eng and 'vrai 1 VS 1' in eng and 'duel40_wins' in eng)
ck('duel ui huge','DUEL 1 VS 1 plein écran' in main and '? 21f' in main and 'anime40' in main)
ck('evolution max','évolution maximale plein écran' in main and '27f' in main and 'drawAnime40Cover(c, "evo"' in main)
ck('assets40',len(list((root/'app/src/main/assets/anime40').glob('*.webp')))==19)
ck('animated decor40','drawAnimatedDecor40' in main and 'calmMode()' in main)
ck('save v40','j["v40"]' in eng and 'modes40' in eng)
ck('direction','Castle Clash + Yo-kai Watch + Pokemon' in eng)
bad=[n for n,ok in checks if not ok];print(f'verify_layout_40 {len(checks)-len(bad)}/{len(checks)}',bad or 'OK');sys.exit(1 if bad else 0)
