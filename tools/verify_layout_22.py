import pathlib,sys
root=pathlib.Path(__file__).resolve().parent.parent
main=(root/'app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java').read_text()
gradle=(root/'app/build.gradle').read_text(); script=(root/'tools/build_apk_manual.sh').read_text()
checks=[]
def chk(n,c):checks.append((n,bool(c)))
chk('version22','versionCode 220' in gradle and "versionName '22.0.0'" in gradle and '--version-code 220' in script)
chk('assets peints',all((root/f'app/src/main/assets/art/{x}').exists() for x in ['kingdom.jpg','battle.jpg','buildings.webp','habitats.webp']))
chk('royaume anime scene',all(x in main for x in ['drawAnimeKingdomScene','drawSpriteCell','Royaume anime','plus aucun royaume low-poly visible']))
chk('lowpoly masque','world3DView.setVisibility(View.GONE)' in main and 'world3dActive ? View.VISIBLE' not in main)
chk('bataille peinte','drawArtCover(c, "battle"' in main and 'Arène 5.0 : murs' not in main)
chk('habitats batiments sprites',main.count('drawSpriteCell(c, "habitats"')>=2 and main.count('drawSpriteCell(c, "buildings"')>=2)
chk('manipulation',all(x in main for x in ['move_structure','avatarTargetX','camZoom = Math.max(0.62f','selectedPlacementUid = uid']))
chk('pets grands royaume','drawDragonEx(c, px, py, 10.5f' in main and 'openPetDetailDragon(did, null)' in main)
chk('index grand conserve','SCR_PET_DETAIL' in main and 'drawPetDetail' in main)
chk('navigation4',all(x in main for x in ['Menu','Royaume','Œufs (Index)','Combat']))
chk('sauvegarde17','ng.schema=17' in (root/'engine/src/dragons.cpp').read_text())
chk('package',"applicationId 'com.leafvibe.leaf1game2d'" in gradle)
chk('cinematiques oeuf portail trade',all(x in main for x in ['drawCinematicOverlay',"OUVERTURE D'ŒUF",'PORTAIL D\'INVOCATION','TRADE ACCOMPLI','cine_auto','Passer']))
chk('cinematiques resultats',all(x in main for x in ['CAPTURE !','ÉVOLUTION !','FUSION !','RÉCOMPENSE !','VICTOIRE !','AMÉLIORATION !','FORGE !','BOSS !']))
chk('fiche pet complete',all(x in main for x in ['Valeur trade','Généalogie','⚔️ Équipe','🔁 Trade']))
fails=[n for n,ok in checks if not ok]
for n,ok in checks:print(('OK  ' if ok else 'FAIL')+' '+n)
print(f'verify_layout_22: {len(checks)-len(fails)}/{len(checks)}');sys.exit(1 if fails else 0)
