#!/usr/bin/env python3
"""Aperçus 33 assemblés depuis les assets réels, pas des captures Samsung."""
import os, glob, math
from PIL import Image, ImageDraw, ImageFont
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)));A=os.path.join(ROOT,'app/src/main/assets/raid25')
OUT=os.path.abspath(os.path.join(ROOT,'..','captures33'));os.makedirs(OUT,exist_ok=True)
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
# arbre
im=cover(A+'/biomes/biome_celestial.webp',W,H);d=ImageDraw.Draw(im)
d.polygon([(735,900),(780,430),(820,430),(865,900)],fill=(93,64,55,255))
ends=[(260,300),(430,210),(610,180),(990,180),(1170,210),(1340,300),(360,430),(1240,430)]
for i,(x,y) in enumerate(ends):
 d.line([(800,500),(x,y)],fill=(46,125,50,255),width=16)
 d.ellipse([x-70,y-70,x+70,y+70],fill=(20,83,45,210),outline=(255,213,79),width=3)
 paste(im,p[(i*4+2)%32],x-45,y-45,90,90)
cols=[(125,211,252),(125,211,252),(74,222,128),(74,222,128),(249,168,212),(253,230,138),(56,189,248),(245,158,11),(251,146,60),(167,139,250),(217,119,6),(147,197,253)]
for i in range(12):
 a=math.pi*(0.08+0.84*i/11);x=800+math.cos(a)*610;y=390-math.sin(a)*215
 d.ellipse([x-42,y-42,x+42,y+42],fill=cols[i]+(255,),outline=(255,255,255),width=3)
 txt(d,str(i+1),x,y,34,anchor='mm',bold=True)
paste(im,p[8],500,650,260,260);paste(im,b[9],930,680,240,240)
panel(d,(30,25,1120,125));txt(d,'LA LÉGENDE VIVANTE — arbre géant 2027',55,42,42,bold=True)
txt(d,'12 fruits • 8 branches • tes vraies actions font grandir la sève',55,88,28,(255,229,138))
save(im,'01-arbre-2027.jpg')
# gardien/choix
im=cover(A+'/biomes/biome_void.webp',W,H);d=ImageDraw.Draw(im);panel(d,(30,30,1570,830))
paste(im,p[8],80,150,520,520);txt(d,'SYLVARIS, GARDIEN DE TA LÉGENDE',70,55,42,bold=True)
items=['Son style suit ta branche dominante','6 stades : graine → légende vivante','Nourrir / jouer / entraîner au doigt','4 choix permanents gravés dans l’écorce','Bonus réels : puissance, défense, butin, sève','Journal de souvenirs + titres gagnés']
for i,t in enumerate(items): txt(d,'• '+t,680,180+i*92,36)
save(im,'02-gardien-choix.jpg')
# faille/quetes
im=cover(A+'/biomes/biome_abyss.webp',W,H);d=ImageDraw.Draw(im);panel(d,(30,30,1570,830))
txt(d,'FAILLE HEBDOMADAIRE + QUÊTES PERSONNALISÉES',60,55,42,bold=True)
steps=['Raid','Capture','Jeux 32','Guilde','Élevage']
for i,t in enumerate(steps):
 x=90+i*300;paste(im,c[(i*3+4)%len(c)],x,180,220,220);txt(d,t,x+110,440,36,anchor='ma',bold=True)
 if i<4: txt(d,'➜',x+260,270,54,(255,213,79),'ma',True)
txt(d,'Quêtes selon ta branche fragile, ta signature, ta variété de modes',800,560,36,anchor='ma')
txt(d,'Chaque étape lance le vrai mode qui nourrit l’arbre',800,640,36,(125,211,252),'ma')
save(im,'03-faille-quetes.jpg')
# boss
im=cover(A+'/biomes/biome_magma.webp',W,H);d=ImageDraw.Draw(im);panel(d,(30,30,1570,830))
paste(im,p[4],90,140,620,620);paste(im,p[8],900,430,360,360)
txt(d,'CŒUR D’OMBRE 2027 — BOSS FINAL ANNUEL',60,55,42,bold=True)
txt(d,'12 sceaux • timing • zone dorée',850,180,34)
txt(d,'Raids et aventures le blessent',850,260,34,(255,229,138))
txt(d,'Aucun pet perdu, toute l’année',850,340,34)
d.rectangle([850,650,1450,710],fill=(30,41,59,255));d.rectangle([1102,650,1198,710],fill=(255,213,79,255))
txt(d,'ATTAQUER AU TIMING',1150,725,34,anchor='ma',bold=True)
save(im,'04-boss-2027.jpg')
ims=[Image.open(os.path.join(OUT,f)) for f in ['01-arbre-2027.jpg','02-gardien-choix.jpg','03-faille-quetes.jpg','04-boss-2027.jpg']]
sheet=Image.new('RGB',(1600,900),(10,6,24))
for i,im in enumerate(ims): sheet.paste(im.resize((800,450)),((i%2)*800,(i//2)*450))
sheet.save(os.path.join(OUT,'00-apercu-33.jpg'),quality=90)
print(OUT)
