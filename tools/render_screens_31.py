#!/usr/bin/env python3
"""Aperçus 30 assemblés assets réels, pas captures Samsung."""
import os,glob
from PIL import Image,ImageDraw,ImageFont
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)));A=os.path.join(ROOT,'app/src/main/assets/raid25')
OUT=os.path.abspath(os.path.join(ROOT,'..','captures31'));os.makedirs(OUT,exist_ok=True)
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
def panel(d,box): d.rectangle(box,fill=(10,6,24,220),outline=(255,213,79),width=3)
def save(im,name):
 d=ImageDraw.Draw(im);txt(d,HON,800,862,24,(255,213,79),'ma',True);im.convert('RGB').save(os.path.join(OUT,name),quality=90)
b=sorted(glob.glob(A+'/buildings/*.webp'));p=sorted(glob.glob(A+'/pets_hd/*.webp'));c=sorted(glob.glob(A+'/cards/*.webp'))
# raid
im=Image.new('RGBA',(W,H),(46,94,58,255));d=ImageDraw.Draw(im)
d.polygon([(0,900),(800,120),(1600,900)],fill=(62,42,99,255),outline=(255,213,79))
d.polygon([(120,900),(800,260),(1480,900)],fill=(201,177,138,255))
for i,(x,y,s) in enumerate([(650,300,260),(420,430,200),(950,430,200),(600,520,180),(850,540,180),(300,560,160),(1120,560,160)]): paste(im,b[i%len(b)],x,y,s,s)
for i,(x,y,s) in enumerate([(250,620,230),(520,650,260),(900,650,240),(1200,620,210)]): paste(im,p[(i*7)%32],x,y,s,s)
panel(d,(20,20,760,110));txt(d,'RAID 31 — pets 3D GLB attaquent le village ennemi',40,35,34,bold=True);txt(d,'Rendu: Filament 3D GLB • cartes en bas • butin',40,72,26,(125,211,252))
for i in range(6): paste(im,c[i%len(c)],330+i*160,735,150,150)
save(im,'01-raid-3d.jpg')
# modes
im=cover(A+'/biomes/biome_celestial.webp',W,H);d=ImageDraw.Draw(im);panel(d,(30,30,1570,830))
txt(d,'Nouveautés 31.0 — 38 fonctionnalités intégrées',60,55,42,bold=True)
items=['Pièges bombe/ressort/mine aérienne + murs renforcés','Bouclier royal, journal de défense, revanche','Recherches Attaque/Défense/Production/Butin','Runes, équipement, livres, éveil, sorts','Courrier, calendrier de connexion, marchand du jour','Mine de gemmes, ferme royale, boost production','Labyrinthe, cuisine, mine cristal, expédition, roguelike','Boss mondial simulé + château de clan et troupes']
for i,t in enumerate(items):
 y=140+i*78;paste(im,p[(i*4)%32],70,y,64,64);txt(d,t,160,y+14,34)
save(im,'02-modes-31.jpg')
# taille
im=Image.new('RGBA',(W,H),(18,10,38,255));d=ImageDraw.Draw(im)
txt(d,'Checklist 31.0 — présent / partiel / manquant',800,70,52,anchor='ma',bold=True)
txt(d,'Présent : raid, royaume, pets, modes',400,300,36,anchor='ma',bold=True);txt(d,'31.0 : +38 manquants intégrés',1150,300,40,(125,211,252),'ma',True)
d.rectangle((150,400,650,470),fill=(239,68,68));d.rectangle((900,400,1090,470),fill=(34,197,94))
for i,t in enumerate(['Défense: pièges, bouclier, revanche, journal','Recherche: 4 branches permanentes','Quotidien: courrier, calendrier, marchand','Limite honnête: simulé hors ligne, pas de vrai multi']):
 txt(d,t,800,540+i*62,34,anchor='ma')
save(im,'03-checklist.jpg')
# apercu combine
ims=[Image.open(os.path.join(OUT,f)) for f in ['01-raid-3d.jpg','02-modes-31.jpg','03-checklist.jpg']]
sheet=Image.new('RGB',(1600,1350),(10,6,24))
for i,im in enumerate(ims): sheet.paste(im.resize((800,450)),((i%2)*800,(i//2)*450))
sheet.paste(ims[0].resize((800,450)),(800,900));sheet.save(os.path.join(OUT,'00-apercu-31.jpg'),quality=90)
print(OUT)
