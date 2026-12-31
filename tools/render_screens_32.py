#!/usr/bin/env python3
"""Aperçus 32 assemblés depuis les assets réels, pas des captures Samsung."""
import os, glob
from PIL import Image, ImageDraw, ImageFont
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)));A=os.path.join(ROOT,'app/src/main/assets/raid25')
OUT=os.path.abspath(os.path.join(ROOT,'..','captures32'));os.makedirs(OUT,exist_ok=True)
W,H=1600,900;HON='Aperçu assemblé depuis les assets réels — pas une capture Samsung'
def font(s,b=False): return ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans'+('-Bold' if b else '')+'.ttf',s)
def cover(p,w,h):
 im=Image.open(p).convert('RGBA');sc=max(w/im.width,h/im.height);im=im.resize((max(w,int(im.width*sc)),max(h,int(im.height*sc))),Image.LANCZOS)
 return im.crop(((im.width-w)//2,(im.height-h)//2,(im.width+w)//2,(im.height+h)//2))
def paste(im,p,x,y,w,h):
 s=Image.open(p).convert('RGBA');sc=min(w/s.width,h/s.height);s=s.resize((max(1,int(s.width*sc)),max(1,int(s.height*sc))),Image.LANCZOS)
 im.alpha_composite(s,(x+(w-s.width)//2,y+(h-s.height)//2))
def txt(d,s,x,y,size=30,color=(255,255,255),anchor='la',bold=False):
 d.text((x,y),s,font=font(size,bold),fill=color,anchor=anchor,stroke_width=3,stroke_fill=(0,0,0))
def panel(d,box): d.rectangle(box,fill=(10,6,24,225),outline=(255,213,79),width=3)
def save(im,name):
 d=ImageDraw.Draw(im);txt(d,HON,800,862,24,(255,213,79),'ma',True);im.convert('RGB').save(os.path.join(OUT,name),quality=90)
b=sorted(glob.glob(A+'/buildings/*.webp'));p=sorted(glob.glob(A+'/pets_hd/*.webp'));c=sorted(glob.glob(A+'/cards/*.webp'))
# hub jeux 32
im=cover(A+'/biomes/biome_celestial.webp',W,H);d=ImageDraw.Draw(im);panel(d,(30,30,1570,830))
txt(d,'JEUX 32 — 30 jeux jouables au doigt, zéro bouton de probabilité',60,55,40,bold=True)
items=['Tower Defense : place tes tours, vagues visibles','Arène cartes : trophées, coffres, ligues reliés','Campagne idle + Boss en vagues : compétences','Capture, village social/vivant, MMO simulé','Cuisine, mine, labyrinthe, expédition, roguelike','Pêche, quiz, alchimie merge, agriculture','Clicker, mémoire, portes, rythme, géo-quiz, course','Deck duel, auto-battler, survie, construction, tycoon']
for i,t in enumerate(items):
 y=140+i*78;paste(im,p[(i*4)%32],70,y,64,64);txt(d,t,160,y+14,34)
save(im,'01-jeux-32.jpg')
# tower defense
im=Image.new('RGBA',(W,H),(27,67,50,255));d=ImageDraw.Draw(im)
pts=[(0,480),(450,480),(450,270),(960,270),(960,660),(1600,660)]
d.line(pts,fill=(215,185,138),width=52,joint='curve')
for i,(x,y) in enumerate([(300,330),(620,420),(820,150),(1100,470),(1250,760),(520,640)]):
 paste(im,b[(i*2)%len(b)],x,y,170,170)
for i,(x,y) in enumerate([(120,430),(520,330),(900,220),(1030,560),(1350,610)]):
 paste(im,p[(i*7+3)%32],x,y,150,150)
panel(d,(20,20,900,110));txt(d,'TOWER DEFENSE 32 — place tes tours sur le chemin',40,35,34,bold=True)
txt(d,'Archère / Canon zone / Gel • vagues • vies • record',40,72,26,(125,211,252))
save(im,'02-tower-defense.jpg')
# arène progression
im=cover(A+'/biomes/biome_celestial.webp',W,H);d=ImageDraw.Draw(im);panel(d,(30,30,1570,830))
txt(d,'ARÈNE CARTES 32 — progression persistante',60,55,42,bold=True)
items=['Victoire : +trophées selon tes couronnes','Ligues Bronze → Argent → Or → Cristal → Maître → Champion → Titan Leaf','Coffre de couronnes tous les 10 couronnes','Série de victoires, V/D, promotion annoncée','Guerre de clan comptée dans la même progression','Anti-double-claim : un coffre par bataille']
for i,t in enumerate(items):
 y=150+i*92;paste(im,c[i%len(c)],70,y,76,76);txt(d,t,175,y+18,33)
save(im,'03-arene-progression.jpg')
# checklist
im=Image.new('RGBA',(W,H),(18,10,38,255));d=ImageDraw.Draw(im)
txt(d,'Checklist 32.0 — par famille de jeux envoyés',800,60,48,anchor='ma',bold=True)
lines=['Élevage/collection : capture jouable + agriculture','Gacha/idle/cartes : campagne, deck duel, auto-battler','Base/raid/TD : tower defense réel + arène reliée','Tycoon/clicker/survie : boutique, prestige, jour/nuit','Aventure/MMO/texte : MMO déplaçable, roguelike draft','Construction/merge : plateau alchimie + déco grille','Social/quiz/musique/portes : rythme, géo, portes','Limite honnête : simulé hors ligne, pas de vrai multi']
for i,t in enumerate(lines): txt(d,t,800,190+i*74,34,anchor='ma')
save(im,'04-checklist.jpg')
ims=[Image.open(os.path.join(OUT,f)) for f in ['01-jeux-32.jpg','02-tower-defense.jpg','03-arene-progression.jpg','04-checklist.jpg']]
sheet=Image.new('RGB',(1600,1350),(10,6,24))
for i,im in enumerate(ims): sheet.paste(im.resize((800,450)),((i%2)*800,(i//2)*450))
sheet.paste(ims[0].resize((800,450)),(800,900));sheet.save(os.path.join(OUT,'00-apercu-32.jpg'),quality=90)
print(OUT)
