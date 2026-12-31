#!/usr/bin/env python3
import os,sys
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
def read(p): return open(os.path.join(ROOT,p),encoding='utf-8').read()
main=read('app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java')
gradle=read('app/build.gradle'); build=read('tools/build_apk_manual.sh')
checks=[]
def check(n,ok,d=''): checks.append((n,bool(ok),d))
check('version 26.0.0/code260','versionCode 260' in gradle and '26.0.0' in gradle and '--version-code 260 --version-name 26.0.0' in build)
check('navigation basse exacte','NAV = {"☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"}' in main)
check('écran modes26 dispatch','SCR_MODE26 = 33' in main and 'case SCR_MODE26: y = drawMode26(c, y)' in main)
for label in ['VILLAGE SOCIAL','VILLE VIVANTE','ARÈNE 3v3','BOSS VAGUES','CAMPAGNE IDLE','MONDE MMO','RAID ENNEMI','LIGUES / CLAN']:
 check('Menu visible '+label,label in main)
check('Combat raid visible dès entrée','COMBAT 26.0' in main and 'RAID ROYAUME ENNEMI' in main and 'Scout • déploie tes cartes en 3D' in main)
check('Royaume HUD village/ville/raid/MMO',all(x in main for x in ['🏡 Village social','🏙️ Ville vivante','🏰 Raid ennemi','🌍 Monde MMO']))
for label in ['Livre d\'or','Amis simulés','Populaires','Aléatoire','Quête du jour','Événement : Fête des Engrenages','Arène pets 3 contre 3','BOSS EN VAGUES','dégâts','Campagne idle héros','Minimap','Chat simulé hors ligne','Monture','Ligues — divisions','PROMOTION','Guerre de clan','attaques restantes','Scout','Replay']:
 check('mode contenu '+label,label in main)
for cmd in ['visit16_kingdom','bot_gift','village_collect','quest_claim','event_claim','battle_start','boss16_attack','idle_fight','offline_claim','bot_chat','clan_war15','league_claim15']:
 check('action réelle '+cmd,f'command("{cmd}"' in main)
check('assets25 affichés menu/modes/combat',main.count('drawRaidAsset25(c,"biomes"')>=3 and main.count('drawRaidAsset25(c,"cards"')>=4 and main.count('drawRaidAsset25(c,"buildings"')>=5 and main.count('drawRaidAsset25(c,"effects"')>=3 and main.count('drawRaidAsset25(c,"pets_hd"')>=5,
 str({g:main.count(f'drawRaidAsset25(c,"{g}"') for g in ['biomes','cards','buildings','effects','pets_hd']}))
check('aucun mode26 caché: 8 tuiles + 8 onglets','modes.length' in main and 'tabs.length' in main and 'openMode26(m)' in main)
assets=os.path.join(ROOT,'app/src/main/assets/raid25')
counts={g:len(os.listdir(os.path.join(assets,g))) for g in ['biomes','cards','buildings','effects','pets_hd','audio','sfx']}
check('pack assets25 présent',counts['biomes']>=4 and counts['cards']>=16 and counts['buildings']>=12 and counts['effects']>=16 and counts['pets_hd']>=32,str(counts))
failed=[c for c in checks if not c[1]]
for n,ok,d in checks: print(('OK  ' if ok else 'FAIL')+' '+n+((' — '+d) if d else ''))
print(f"\n{len(checks)-len(failed)}/{len(checks)} vérifications 26.0")
sys.exit(1 if failed else 0)
