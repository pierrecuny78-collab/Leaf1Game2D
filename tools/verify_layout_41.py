import pathlib,sys
root=pathlib.Path(__file__).resolve().parents[1];J=root/'app/src/main/java/com/leafvibe/leaf1game2d'
main=(J/'MainActivity.java').read_text();eng=(root/'engine/src/dragons.cpp').read_text()
world=(J/'World3DGeometry.java').read_text();raid=(J/'Raid3DView.java').read_text();checks=[]
def ck(n,ok):checks.append((n,bool(ok)))
ck('version410','versionCode 410' in (root/'app/build.gradle').read_text())
ck('deck choix pets','Choisis tes pets de raid' in main and 'Deck 1' not in main)
ck('deck seuls choisis','seuls ceux-ci partent' in eng)
ck('combat vue fixe','combat UNE vue fixe' in main and '41 vue fixe' in main)
ck('baby simple','anime41/baby' in main)
ck('decor IA','drawAnime41Cover' in main)
ck('aucun damier','aucun damier' in world and 'aucun damier/compartiment' in raid)
ck('assets41',len(list((root/'app/src/main/assets/anime41').glob('*.webp')))==19)
ck('boutons rassembles',all(x in main for x in ['kingdomMenu41','raidMore41','battleMore41','menuAll41']))
ck('modes41','modes41' in eng)
bad=[n for n,ok in checks if not ok];print(f'verify_layout_41 {len(checks)-len(bad)}/{len(checks)}',bad or 'OK');sys.exit(1 if bad else 0)
