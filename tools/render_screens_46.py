#!/usr/bin/env python3
"""Aperçus 46 assemblés depuis les assets réels (pas des captures Samsung)."""
import pathlib
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parents[1]
A = ROOT / 'app/src/main/assets'
OUT = ROOT.parent / 'previews'; OUT.mkdir(exist_ok=True)
def font(size):
    for p in ['/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',
              '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf']:
        try: return ImageFont.truetype(p, size)
        except Exception: pass
    return ImageFont.load_default()
def cover(img,w,h):
    sc=max(w/img.width,h/img.height); img=img.resize((int(img.width*sc),int(img.height*sc)))
    x=(img.width-w)//2; y=(img.height-h)//2; return img.crop((x,y,x+w,y+h))
def paste(base,path,cx,cy,w,h=None):
    img=Image.open(path).convert('RGBA'); img.thumbnail((w,h or w))
    base.alpha_composite(img,(int(cx-img.width/2),int(cy-img.height/2)))
def panel(d,xy,fill=(23,8,46,235)): d.rounded_rectangle(xy,22,fill=fill)
def btn(d,x,y,w,h,label,fill=(49,46,129,235),size=30):
    panel(d,(x,y,x+w,y+h),fill); d.text((x+w/2,y+h/2),label,font=font(size),fill='white',anchor='mm')

# 1 Menu rassemblé
img=cover(Image.open(A/'anime43/menu2d.webp').convert('RGBA'),1600,900); d=ImageDraw.Draw(img)
d.text((40,28),'LEAF OF LEGEND 46 — tout rassemblé, rien ne déborde',font=font(42),fill='white')
btn(d,980,18,240,64,'Chercher',(109,40,217,235),32)
panel(d,(1260,18,1560,82),(10,6,24,220)); d.text((1410,50),'or 34k8  gemmes 21',font=font(28),fill='#FFD54F',anchor='mm')
paste(img,A/'anime43/mmo4d.webp',400,235,720,260); paste(img,A/'anime43/wild5d.webp',1200,235,720,260)
panel(d,(60,330,740,405)); panel(d,(860,330,1540,405))
d.text((400,367),'MONDE MMO 4D',font=font(40),fill='#FFE58A',anchor='mm')
d.text((1200,367),'MONDE SAUVAGE 5D',font=font(40),fill='#A7F3D0',anchor='mm')
hubs=[('Royaume','9 entrées',(46,125,50)),('Guerre','14 entrées',(185,28,28)),
      ('Pets','13 entrées',(142,36,170)),('Jeux','6 entrées',(21,101,192)),
      ('Légende','8 entrées',(173,20,87))]
for i,(name,sub,col) in enumerate(hubs):
    x=40+i*308; panel(d,(x,435,x+288,540),col+(235,))
    d.text((x+144,478),name,font=font(38),fill='white',anchor='mm')
    d.text((x+144,518),sub,font=font(26),fill='#FFE58A',anchor='mm')
paste(img,A/'anime45/baby02.webp',700,680,240)
panel(d,(520,770,880,825),(10,6,24,220)); d.text((700,797),'ton pet choisi, lien 80/100',font=font(28),fill='#FFE58A',anchor='mm')
for i,label in enumerate(['Marcher','Marcher','Choisir mon pet','Jouer','Nourrir','1 VS 1']):
    x=40+i*258; btn(d,x,845,240,52,label,(8,145,178,235) if i<2 else (57,73,171,235),28)
img.convert('RGB').save(OUT/'46-menu-rassemble.jpg',quality=90)

# 2 Recherche universelle
img=Image.new('RGBA',(1600,900),(18,10,40,255)); d=ImageDraw.Draw(img)
d.text((40,30),'Recherche universelle — modes, tes pets, bâtiments',font=font(42),fill='white')
btn(d,40,100,980,72,'Chercher : raid, oeuf, habitat, pet…',(49,46,129,235),32)
btn(d,1050,100,220,72,'Effacer',(55,71,79,235),30); btn(d,1300,100,260,72,'Menu',(109,40,217,235),30)
for i,label in enumerate(['Tout','Favoris','Récents']):
    btn(d,40+i*505,195,480,62,label,(245,158,11,235) if i==0 else (49,46,129,235),30)
for i,label in enumerate(['Tous hubs','Royaume','Guerre','Pets','Jeux','Légende']):
    btn(d,40+i*258,275,240,58,label,(245,158,11,235) if i==0 else (36,27,77,235),26)
d.text((40,365),'Modes et entrées — étoile pour épingler en favori',font=font(32),fill='#FFE58A')
res=['Raid ennemi','Arène Élixir','Adversaires','Bâtiments','Œufs & Index','Élevage',
     'Choisir mon pet','Invocation','Guilde','Jeux','Légende Vivante','Quêtes']
for i,label in enumerate(res):
    x=40+(i%3)*520; y=415+(i//3)*105
    panel(d,(x,y,x+490,y+88),(23,8,46,235))
    d.text((x+30,y+44),label,font=font(32),fill='white',anchor='lm')
    btn(d,x+400,y+12,72,64,'★' if i<2 else '☆',(245,158,11,235) if i<2 else (55,71,79,235),34)
img.convert('RGB').save(OUT/'46-recherche.jpg',quality=90)

# 3 Barre rapide collante + ancres
img=cover(Image.open(A/'anime43/menu2d.webp').convert('RGBA'),1600,900); d=ImageDraw.Draw(img)
panel(d,(0,0,1600,86),(10,6,24,240)); d.text((40,43),'Retour   Leaf of Legend   Bâtiments & habitats',font=font(34),fill='white',anchor='lm')
panel(d,(0,92,1600,178),(5,3,13,240))
for i,label in enumerate(['Tous','Royaume','Habitats','Tours','Haut','Chercher']):
    btn(d,25+i*262,104,245,62,label,(245,158,11,235) if i==0 else (49,46,129,235),30)
d.rectangle((25,172,900,178),fill=(34,211,238,255))
d.text((40,225),'Barre rapide toujours visible : plus besoin de descendre tout en bas',font=font(36),fill='white')
for a in range(6):
    paste(img,A/f'anime45/building{a}_t2.webp',160+a*255,470,220)
    d.text((160+a*255,620),['Hôtel ville','Tour','Habitat','Coffre','Nurserie','Portail'][a],font=font(28),fill='#FFE58A',anchor='mm')
panel(d,(0,700,1600,790),(5,3,13,240))
for i,label in enumerate(['Sections','Pets dedans','Meilleurs producteurs','Haut','Chercher']):
    btn(d,25+i*315,716,295,60,label,(36,27,77,235),26)
d.text((40,835),'Ancres de sections + retour haut + recherche, dans chaque interface',font=font(32),fill='white')
img.convert('RGB').save(OUT/'46-barre-rapide.jpg',quality=90)

# 4 Panneau hub Pets
img=cover(Image.open(A/'anime43/menu2d.webp').convert('RGBA'),1600,900); d=ImageDraw.Draw(img)
d.text((40,28),'Hub Pets — favoris et récents en tête',font=font(42),fill='white')
for i,(name,sub,col) in enumerate(hubs):
    x=40+i*308; panel(d,(x,95,x+288,185),((245,158,11) if i==2 else col)+(235,))
    d.text((x+144,132),name,font=font(36),fill='white',anchor='mm')
    d.text((x+144,168),sub,font=font(24),fill='#FFE58A',anchor='mm')
panel(d,(40,210,1560,800),(23,8,46,242))
btn(d,70,235,300,62,'Favoris (3)',(173,20,87,235),30)
btn(d,395,235,300,62,'Récents (5)',(49,46,129,235),30)
btn(d,720,235,300,62,'Chercher',(109,40,217,235),30)
pets=['Œufs & Index','Mes pets','Élevage','Équipe','Trade','Inventaire','Titres',
      'Évolutions','Titans','Invocation','Choisir mon pet','Style du pet','Élevage & équipes']
for i,label in enumerate(pets):
    x=70+(i%4)*375; y=325+(i//4)*115
    btn(d,x,y,350,92,('★ '+label) if i<2 else label,(36,27,77,235),28)
paste(img,A/'anime45/baby05.webp',1450,745,170)
img.convert('RGB').save(OUT/'46-hub-pets.jpg',quality=90)
print('previews 46 ok')
