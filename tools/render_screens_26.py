#!/usr/bin/env python3
import os,glob
from PIL import Image,ImageDraw,ImageFont
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__))); A=os.path.join(ROOT,'app/src/main/assets/raid25')
OUT=os.path.abspath(os.path.join(ROOT,'..','captures26')); os.makedirs(OUT,exist_ok=True)
W,H=1600,900
def font(s,b=False):
 p='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf' if b else '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
 return ImageFont.truetype(p,s)
def cover(path,w,h):
 im=Image.open(path).convert('RGBA'); sc=max(w/im.width,h/im.height); im=im.resize((int(im.width*sc),int(im.height*sc)),Image.LANCZOS)
 return im.crop(((im.width-w)//2,(im.height-h)//2,(im.width+w)//2,(im.height+h)//2))
def panel(d,box,fill=(10,6,24,225)):
 d.rectangle(box,fill=fill if fill[3] else None,outline=(255,213,79),width=3)
def txt(d,s,x,y,size=28,color=(255,255,255),anchor='la',bold=False):
 d.text((x,y),s,font=font(size,bold),fill=color,anchor=anchor,stroke_width=3,stroke_fill=(0,0,0))
biomes=[os.path.join(A,'biomes',n) for n in ['biome_void.webp','biome_magma.webp','biome_abyss.webp','biome_celestial.webp']]
cards=sorted(glob.glob(os.path.join(A,'cards/*.webp'))); buildings=sorted(glob.glob(os.path.join(A,'buildings/*.webp')))
effects=sorted(glob.glob(os.path.join(A,'effects/*.webp'))); pets=sorted(glob.glob(os.path.join(A,'pets_hd/*.webp')))
def base(b=3):
 im=cover(biomes[b],W,H); im.alpha_composite(Image.new('RGBA',(W,H),(5,3,20,80))); return im
def nav(d,active=0):
 labels=['☰ Menu','🏰 Royaume','🥚 Œufs (Index)','⚔ Combat']
 for i,l in enumerate(labels):
  x=i*400; panel(d,(x+8,815,x+392,892),(88,28,135,245) if i==active else (10,6,24,235)); txt(d,l,x+200,854,29,anchor='mm',bold=True)
# Menu hub
im=base(3); d=ImageDraw.Draw(im,'RGBA'); txt(d,'LEAF OF LEGEND 26.0',35,28,42,(255,213,79),bold=True); txt(d,'TOUS LES MODES VISIBLES • TOUCHE UNE CARTE',35,82,25,(103,232,249),bold=True)
im.alpha_composite(cover(pets[8],430,500),(35,125)); panel(d,(35,125,465,625),(0,0,0,0)); panel(d,(45,545,455,615)); txt(d,'★ SHOWCASE ★',250,580,30,(255,213,79),'mm',True)
modes=[('🏡 VILLAGE SOCIAL','saisons • visites • likes',biomes[3]),('🏙 VILLE VIVANTE','héros • NPC • quêtes',buildings[10]),('⚔ ARÈNE 3v3','pets • compétences',cards[1]),('👹 BOSS VAGUES','énorme • dégâts',effects[7]),('⭐ CAMPAGNE IDLE','héros • stages • coffre',cards[15]),('🌍 MONDE MMO','minimap • portail • monture',biomes[2]),('🏰 RAID ENNEMI','scout • cartes • butin',buildings[0]),('🏆 LIGUES / CLAN','divisions • guerre • replay',effects[11])]
for i,(t,s,p) in enumerate(modes):
 x=490+(i%4)*272; y=125+(i//4)*255; im.alpha_composite(cover(p,255,190),(x,y)); panel(d,(x,y,x+255,y+240),(0,0,0,0)); panel(d,(x+8,y+178,x+247,y+232)); txt(d,t,x+127,y+198,22,(255,229,138),'mm',True); txt(d,s,x+127,y+222,17,anchor='mm')
for i,l in enumerate(['✦ INVOCATION ×1','★ INVOCATION ×10','🎒 Inventaire • Élevage • Boutique']):
 x=490+i*365; panel(d,(x,650,x+350,730),(173,20,87,245) if i==0 else (239,108,0,245) if i==1 else (49,46,129,245)); txt(d,l,x+175,690,27,anchor='mm',bold=True)
nav(d,0); im.convert('RGB').save(os.path.join(OUT,'01-menu-modes.jpg'),quality=92)
# Combat hub
im=base(0); d=ImageDraw.Draw(im,'RGBA'); txt(d,'⚔ COMBAT 26.0 — choisis ton mode',35,30,42,bold=True)
im.alpha_composite(cover(biomes[0],1530,300),(35,100)); im.alpha_composite(cover(buildings[0],300,270),(60,115)); im.alpha_composite(cover(cards[4],300,270),(1240,115)); panel(d,(430,140,1170,360)); txt(d,'🏰 RAID ROYAUME ENNEMI',800,205,44,(255,229,138),'mm',True); txt(d,'Scout • déploie tes cartes en 3D • butin • étoiles • replay',800,285,27,anchor='mm')
for i,(l,p) in enumerate([('⚔ ARÈNE 3v3',cards[1]),('👹 BOSS VAGUES',effects[7]),('⭐ CAMPAGNE IDLE',cards[15]),('🏆 LIGUES / CLAN',effects[11])]):
 x=35+i*390; im.alpha_composite(cover(p,360,220),(x,450)); panel(d,(x,450,x+360,735),(0,0,0,0)); panel(d,(x+10,665,x+350,725)); txt(d,l,x+180,695,28,anchor='mm',bold=True)
nav(d,3); im.convert('RGB').save(os.path.join(OUT,'02-combat-modes.jpg'),quality=92)
# Modes detail sheet
im=base(2); d=ImageDraw.Draw(im,'RGBA'); txt(d,'MODES 26.0 — VILLAGE • VILLE • BOSS • MMO • LIGUES',35,28,38,(255,213,79),bold=True)
items=[('Village social\nsaisons • likes • livre d’or',biomes[3]),('Ville vivante\nNPC • quêtes • événements',buildings[10]),('Boss vagues\nPV énorme • classement dégâts',pets[19]),('Monde MMO\nminimap • portail • monture • chat',biomes[2]),('Ligues\ndivisions • bonus • promotion',effects[11]),('Guerre de clan\ncarte • étoiles • scout • replay',buildings[0])]
for i,(t,p) in enumerate(items):
 x=35+(i%3)*520; y=105+(i//3)*350; im.alpha_composite(cover(p,490,250),(x,y)); panel(d,(x,y,x+490,y+320),(0,0,0,0)); panel(d,(x+10,y+245,x+480,y+310));
 for j,line in enumerate(t.split('\n')): txt(d,line,x+245,y+267+j*30,25,(255,229,138) if j==0 else (255,255,255),'mm',j==0)
nav(d,0); im.convert('RGB').save(os.path.join(OUT,'03-modes-detail.jpg'),quality=92)
# Avant / après: captures25 contact if available + menu26
before=os.path.join(ROOT,'..','captures25','Leaf-of-Legend-25-apercu.jpg')
sheet=Image.new('RGB',(1600,900),(5,3,13)); d=ImageDraw.Draw(sheet)
if os.path.exists(before): sheet.paste(Image.open(before).resize((790,760)),(5,70))
sheet.paste(Image.open(os.path.join(OUT,'01-menu-modes.jpg')).resize((790,760)),(805,70))
txt(d,'AVANT 25.0 — modes/assets peu visibles',400,35,30,(255,171,145),'mm',True); txt(d,'APRÈS 26.0 — 8 modes dès le Menu',1200,35,30,(134,239,172),'mm',True)
sheet.save(os.path.join(OUT,'00-avant-apres.jpg'),quality=92)
# contact
files=['00-avant-apres.jpg','01-menu-modes.jpg','02-combat-modes.jpg','03-modes-detail.jpg']
contact=Image.new('RGB',(1600,900),(5,3,13))
for i,f in enumerate(files): contact.paste(Image.open(os.path.join(OUT,f)).resize((800,450)),((i%2)*800,(i//2)*450))
contact.save(os.path.join(OUT,'Leaf-of-Legend-26-apercu.jpg'),quality=92)
print('captures26',files)
