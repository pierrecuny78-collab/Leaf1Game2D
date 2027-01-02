import pathlib,sys
root=pathlib.Path(__file__).resolve().parents[1]
main=(root/'app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java').read_text()
tit=(root/'app/src/main/java/com/leafvibe/leaf1game2d/Titans35.java').read_text()
eng=(root/'engine/src/dragons.cpp').read_text()
checks=[
 ('screen35','SCR_TITANS35 = 41' in main),('menu entry','"Titans 35"' in main and 'openTitans35()' in main),
 ('draw route','screen == SCR_TITANS35' in main),('touch route','titans35.touch' in main),
 ('art priority','titans35.pet(idx64)' in main),('bg priority','titans35.bg(bg34)' in main),
 ('arena titans','arena27.petSprites[i] = titans35.pet(i)' in main),
 ('tabs',all(x in tit for x in ['Titans','Action','Génome','Runes/Bannière','Royaume+'])),
 ('action dodge','Esquive' in tit and 'action_result' in tit),
 ('genome iv','IV hérités' in tit),('furniture','furniture_place' in tit),
 ('rune sets','rune_set' in tit and 'rune_reroll' in tit),
 ('spark','banner_spark' in tit),('presets','preset_save' in tit),
 ('research','research' in tit),('garrison','garrison' in tit),
 ('season','season_claim' in tit),('production','production' in tit),
 ('engine modes35','modes35_json' in eng),('engine feature35','feature35_command' in eng),
 ('save v35','j["v35"]' in eng),('load v35','j.value("v35"' in eng),
 ('assets64',len(list((root/'app/src/main/assets/anime35/pets').glob('*.webp')))==64),
 ('bg2',len(list((root/'app/src/main/assets/anime35/bg').glob('*.webp')))==2),
 ('version350','versionCode 350' in (root/'app/build.gradle').read_text()),
]
bad=[n for n,ok in checks if not ok]
print(f"verify_layout_35 {len(checks)-len(bad)}/{len(checks)}",bad or 'OK')
sys.exit(1 if bad else 0)
