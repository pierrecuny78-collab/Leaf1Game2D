#!/usr/bin/env python3
"""Aperçus 28.0 depuis assets réels détourés. Pas des captures Samsung."""
import glob,os
from PIL import Image,ImageDraw,ImageFont
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A=os.path.join(ROOT,'app/src/main/assets/raid25'); ART=os.path.join(ROOT,'app/src/main/assets/art')
OUT=os.path.abspath(os.path.join(ROOT,'..','captures28')); os.makedirs(OUT,exist_ok=True)
W,H=1600,900
def font(s,b=False): return ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans'+('-Bold' if b else '')+'.ttf',s)
def cover(p,w,h):
 im=Image.open(p).convert('RGBA'); sc=max(w/im.width,h/im.height)
 im=im.resize((max(w,int(im.width*sc)),max(h,int(im.height*sc))),Image.LANCZOS)
 return im.crop(((im.width-w)//2,(im.height-h)//2,(im.width+w)//2,(im.height+h)//2))
def contain(p,w,h):
 im=Image.open(p).convert('RGBA'); sc=min(w/im.width,h/im.height)
 return im.resize((max(1,int(im.width*sc)),max(1,int(im.height*sc))),Image.LANCZOS)
def paste(im,p,x,y,w,h):
 s=contain(p,w,h); im.alpha_composite(s,(x+(w-s.width)//2,y+(h-s.height)//2))
def txt(d,s,x,y,size=28,color=(255,255,255),anchor='la',bold=False):
 s=''.join(ch for ch in s if ord(ch)<0x1F000).strip(); s=' '.join(s.split())
 d.text((x,y),s,font=font(size,bold),fill=color,anchor=anchor,stroke_width=3,stroke_fill=(0,0,0))
def panel(d,box,fill=(10,6,24,220)): d.rectangle(box,fill=fill,outline=(255,213,79),width=3)
def nav(d,active):
 for i,label in enumerate(['Menu','Royaume','Œufs (Index)','Combat']):
  x=i*400; panel(d,(x+8,815,x+392,892),(88,28,135,245) if i==active else (10,6,24,235))
  txt(d,label,x+200,854,29,anchor='mm',bold=True)
biomes=sorted(glob.glob(A+'/biomes/*.webp')); cards=sorted(glob.glob(A+'/cards/*.webp'))
buildings=sorted(glob.glob(A+'/buildings/*.webp')); pets=sorted(glob.glob(A+'/pets_hd/*.webp'))
# 01 menu épuré
im=cover(os.path.join(ART,'kingdom.jpg'),W,H); im.alpha_composite(Image.new('RGBA',(W,H),(5,3,20,55))); d=ImageDraw.Draw(im,'RGBA')
txt(d,'LEAF OF LEGEND',45,45,54,bold=True); txt(d,'28.0 • clarté anime',45,108,30,(255,229,138),bold=True)
panel(d,(1120,25,1570,110)); txt(d,'Royaume  Niv.25',1345,52,28,anchor='mm',bold=True); txt(d,'Or 12,4K   Gemmes 980',1345,88,26,(255,213,79),'mm',True)
paste(im,pets[8],760,120,760,620)
txt(d,'★ Duo Soleil × Lune ★',1140,755,36,(255,229,138),'mm',True)
for i,(label,fill) in enumerate([('MON ROYAUME',(46,125,50,245)),('VISITER LES ROYAUMES',(21,101,192,245)),('RAID ENNEMI',(185,28,28,245)),('INVOCATION ×10',(173,20,87,245))]):
 y=170+i*145; panel(d,(45,y,610,y+112),fill); txt(d,label,327,y+56,34,anchor='mm',bold=True)
nav(d,0); im.convert('RGB').save(OUT+'/01-menu.jpg',quality=92)
# 02 mon royaume / autres
im=cover(biomes[3],W,H); im.alpha_composite(Image.new('RGBA',(W,H),(5,3,20,110))); d=ImageDraw.Draw(im,'RGBA')
txt(d,'Mon royaume',45,35,46,bold=True)
panel(d,(45,95,1555,300)); paste(im,buildings[0],70,105,300,185); paste(im,pets[4],390,115,240,175)
txt(d,'Ton royaume 3D',700,145,38,(255,229,138),bold=True); txt(d,'Bâtiments • habitats • pets visibles',700,205,30)
panel(d,(700,235,1120,290),(46,125,50,245)); txt(d,'Entrer',910,262,30,anchor='mm',bold=True)
txt(d,'Royaumes des autres dresseurs',45,330,42,bold=True)
names=['Citadelle de Lina','Fort Magma de Milo','Sanctuaire de Sana','Port Lune de Theo']
for i in range(4):
 x=45+(i%2)*765; y=395+(i//2)*190; panel(d,(x,y,x+740,y+165))
 paste(im,buildings[i*3%12],x+15,y+10,190,145); paste(im,pets[(i*7+3)%32],x+200,y+35,150,120)
 txt(d,names[i],x+370,y+35,32,bold=True); txt(d,'Murs • tours • héros • pets',x+370,y+82,26,(216,180,254))
 panel(d,(x+370,y+108,x+560,y+152),(21,101,192,245)); txt(d,'Visiter',x+465,y+130,27,anchor='mm',bold=True)
nav(d,1); im.convert('RGB').save(OUT+'/02-royaumes.jpg',quality=92)
# 03 scout autre royaume
im=cover(biomes[1],W,H); im.alpha_composite(Image.new('RGBA',(W,H),(5,3,20,45))); d=ImageDraw.Draw(im,'RGBA')
txt(d,'Scout : Fort Magma de Milo',45,35,44,(255,229,138),bold=True)
spots=[(650,110,300),(300,190,220),(1030,190,220),(470,330,230),(880,330,230),(150,430,210),(1240,430,210),(650,470,260)]
for i,(x,y,s) in enumerate(spots): paste(im,buildings[0 if i==0 else (i*2)%12],x,y,s,s)
for i in range(3): paste(im,pets[(i*7+5)%32],300+i*430,610,190,170)
panel(d,(45,790,1555,805),(0,0,0,0))
txt(d,'Défense • murs • tours • ressources • butin',800,770,30,anchor='mm',bold=True)
nav(d,1); im.convert('RGB').save(OUT+'/03-scout.jpg',quality=92)
# 04 raid déploiement
im=Image.new('RGBA',(W,H),(46,94,58,255)); d=ImageDraw.Draw(im,'RGBA')
for x in range(0,W,200):
 for y in range(0,700,175):
  if ((x//200)+(y//175))%2: d.rectangle((x,y,x+200,y+175),fill=(53,112,74,255))
d.rectangle((0,610,W,700),fill=(34,211,238,90)); d.line((0,610,W,610),fill=(34,211,238),width=6)
panel(d,(20,15,1580,118)); txt(d,'Raid : Fort Magma de Milo',45,38,36,bold=True)
txt(d,'Destruction 37%  ★☆☆   2:14   Butin 18 000 or',45,82,30,(255,229,138),bold=True)
spots=[(650,120,300),(300,180,210),(1080,180,210),(470,330,220),(900,330,220),(150,420,200),(1250,420,200),(650,440,250)]
for i,(x,y,s) in enumerate(spots):
 paste(im,buildings[0 if i==0 else (i*2+1)%12],x,y,s,s)
 d.rectangle((x+40,y+8,x+s-40,y+20),fill=(20,20,20)); d.rectangle((x+42,y+10,x+42+int((s-84)*(0.45+0.07*i)),y+18),fill=(34,197,94))
for i in range(5): paste(im,pets[(i*5+2)%32],180+i*290,560,210,190)
for i in range(8):
 x=25+i*178; panel(d,(x,710,x+165,805)); paste(im,cards[i*2],x+8,715,149,72)
 txt(d,f'Mana {2+i%5}',x+82,790,22,(103,232,249),'mm',True)
txt(d,'Tes pets avancent et attaquent les bâtiments',800,695,28,anchor='mm',bold=True)
nav(d,3); im.convert('RGB').save(OUT+'/04-raid.jpg',quality=92)
# aperçu 2x2
sheet=Image.new('RGB',(1600,900))
for i,n in enumerate(['01-menu.jpg','02-royaumes.jpg','03-scout.jpg','04-raid.jpg']):
 im=Image.open(OUT+'/'+n).resize((800,450)); sheet.paste(im,((i%2)*800,(i//2)*450))
sheet.save(OUT+'/Leaf-of-Legend-28-apercu.jpg',quality=92)
print('captures28',os.listdir(OUT))
