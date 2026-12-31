from PIL import Image,ImageDraw,ImageFont,ImageEnhance
import os,math
ROOT=os.path.abspath(os.path.join(os.path.dirname(__file__),'..'))
ART=os.path.join(ROOT,'app/src/main/assets/art')
OUT=os.path.abspath(os.path.join(ROOT,'..','captures24'));os.makedirs(OUT,exist_ok=True)
W,H,U,OX,YS=1600,900,11,253,1.46
F='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf';FR='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
def font(s,b=True):return ImageFont.truetype(F if b else FR,int(s*U))
def cover(name):
 im=Image.open(os.path.join(ART,name)).convert('RGB');sc=max(W/im.width,H/im.height)*1.08
 im=im.resize((int(im.width*sc),int(im.height*sc)),Image.LANCZOS);x=(W-im.width)//2;y=(H-im.height)//2
 out=Image.new('RGB',(W,H),(5,3,13));out.paste(im,(x,y));return ImageEnhance.Brightness(out).enhance(.72)
def poly(d,x,y,w,h,fill=(10,6,24,230),outline=(255,213,79),width=3):
 c=min(18,w*U*.08,h*YS*U*.18);pts=[(OX+x*U+c,y*YS*U),(OX+(x+w)*U,y*YS*U),(OX+(x+w)*U,(y+h)*YS*U-c),(OX+(x+w)*U-c,(y+h)*YS*U),(OX+x*U,(y+h)*YS*U),(OX+x*U,y*YS*U+c)]
 d.polygon(pts,fill=fill);d.line(pts+[pts[0]],fill=(0,0,0),width=7);d.line(pts+[pts[0]],fill=outline,width=width)
 for cx,cy in [(x+.55,y+.55),(x+w-.55,y+.55),(x+.55,y+h-.55),(x+w-.55,y+h-.55)]:
  r=.48*U;d.polygon([(OX+cx*U,cy*YS*U-r),(OX+cx*U+r,cy*YS*U),(OX+cx*U,cy*YS*U+r),(OX+cx*U-r,cy*YS*U)],fill=(255,213,79))
def text(d,s,x,y,size=3,color=(255,255,255),anchor='la',bold=True):
 d.text((OX+x*U,y*YS*U),s,font=font(size,bold),fill=color,anchor=anchor,stroke_width=3,stroke_fill=(0,0,0))
def pet(im,idx,cx,cy,size,flip=False):
 p=Image.open(os.path.join(ART,f'pets24/pet{idx:02d}.webp')).convert('RGBA')
 px=int(size*1.72*U);p=p.resize((px,px),Image.LANCZOS)
 if flip:p=p.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
 # aura
 aura=Image.new('RGBA',(px,px),(0,0,0,0));ad=ImageDraw.Draw(aura)
 ad.ellipse((px*.08,px*.12,px*.92,px*.88),outline=(255,213,79,170),width=5)
 ad.ellipse((px*.02,px*.30,px*.98,px*.70),outline=(34,211,238,150),width=4)
 im.alpha_composite(aura,(int(OX+cx*U-px/2),int(cy*YS*U-px/2)));im.alpha_composite(p,(int(OX+cx*U-px/2),int(cy*YS*U-px/2)))
def header(d,title='Leaf of Legend'):
 poly(d,-23,0,146,7.5,(5,3,13,235));text(d,title,3,3.8,4.2,(255,213,79),'lm');text(d,'🪙 5602   💎 71   🔮 24',97,3.8,3.2,(255,255,255),'rm')
def nav(d,active=0):
 labels=['☰ Menu','🏰 Royaume','🥚 Œufs (Index)','⚔ Combat']
 for i,l in enumerate(labels):poly(d,-22+i*36.5,49.2,35.5,6.2,(88,28,135,245) if i==active else (10,6,24,235));text(d,l,-4.2+i*36.5,52.3,3.2,(255,255,255),'mm')
def speed(d):
 for i in range(34):
  x=((i*137.5)%115-8);y=((i*61.7)%100)/100*56.25
  d.line((OX+x*U,y*YS*U,OX+(x+5.5)*U,(y-2)*YS*U),fill=(255,213,79,160) if i%4==0 else (34,211,238,130),width=2)
def save(im,name):im.convert('RGB').save(os.path.join(OUT,name),quality=92)
# Menu exact-ish layout from drawMainMenu
im=cover('battle.jpg').convert('RGBA');d=ImageDraw.Draw(im,'RGBA');speed(d)
text(d,'LEAF OF LEGEND',-20,3.4,6.2,(255,213,79),'lm');text(d,'SUMMON SHOWCASE • ROTATION CHAQUE SEMAINE',-20,8.2,3,(103,232,249),'lm')
poly(d,85,1.8,35,8.8);text(d,'👤 Royaume  Niv.17',102.5,4.2,3.1,anchor='mm');text(d,'🪙5602  💎71  🔮24',102.5,7.8,3.1,(255,213,79),'mm')
poly(d,-20,11.5,93,36.25,(5,3,13,120));pet(im,8,26.5,27.5,29.5);d=ImageDraw.Draw(im,'RGBA')
poly(d,-18,36.25,90,10.5,(5,3,13,235));text(d,'★ SHOWCASE ★ Leafwyvern Ancestrale',27,40,4.2,(255,213,79),'mm');text(d,'PET ÉVÉNEMENT TRÈS FORT DE LA SEMAINE',27,44.2,2.9,anchor='mm')
poly(d,76,11.5,44,16,(42,7,84,235));text(d,"TAUX D'APPARITION",98,15,3.5,(255,213,79),'mm');text(d,'Légendaire 6% • Épique 12%',98,19.5,3,anchor='mm');text(d,'Rare 20% • Peu commun 28% • Commun 34%',98,23.5,2.5,(103,232,249),'mm')
for i,(l,c) in enumerate([('✦ INVOCATION ×1 • 12 💎',(173,20,87,245)),('★ INVOCATION ×10 • 100 💎',(239,108,0,245))]):poly(d,76,29.5+i*12,44,10,c);text(d,l,98,34.5+i*12,3.2,anchor='mm')
nav(d,0);save(im,'01-menu.jpg')
# Kingdom: vraie geometrie World3DGeometry rendue par RenderWorld24.java + HUD code
raw=os.path.join(OUT,'world3d-raw.png')
if os.path.exists(raw):
 im=Image.open(raw).convert('RGBA')
else:
 im=cover('kingdom.jpg').convert('RGBA')
d=ImageDraw.Draw(im,'RGBA');header(d)
poly(d,-21,9,36,19);text(d,'🏰 Base Leaf 3D',-19,12.5,3.6,(255,213,79),'lm');text(d,'Glisse : orbite • pince : zoom',-19,17,2.25,(103,232,249),'lm');text(d,'2 doigts : déplacer caméra',-19,21,2.25,(255,229,138),'lm');text(d,'Touche bâtiment / pet / sol',-19,25,2.25,(103,232,249),'lm')
for i,l in enumerate(['⚙ Paramètres','👤 Profils','🛍 Magasin','⚔ Campagne','🌍 Monde ouvert','🏗 Manipuler']):poly(d,100,9+i*6.4,21,5.6);text(d,l,110.5,11.8+i*6.4,2.5,anchor='mm')
# panneau selection batiment: 5 actions exactes du HUD
poly(d,29,21.25,48,24,(10,6,24,242));text(d,'🏰 Hôtel de ville Leaf',31,26.5,3.9,anchor='lm');text(d,'Salle du trône cristal • Profils, lois',31,31,2.45,(103,232,249),'lm')
for i,l in enumerate(['⬆ Améliorer','🏠 Entrer','↔ Déplacer','📦 Stocker','🗑 Supprimer']):
 poly(d,30.5+i*9.3,33.75,8.8,8.5,[(124,58,237,245),(8,145,178,245),(239,108,0,245),(57,73,171,245),(142,36,36,245)][i]);text(d,l,34.9+i*9.3,38,1.45,anchor='mm')
nav(d,1);save(im,'02-royaume.jpg')
# Battle
im=cover('battle.jpg').convert('RGBA');d=ImageDraw.Draw(im,'RGBA');header(d,'⚔ Bataille');speed(d)
for i,idx in enumerate([12,13,15]):pet(im,idx,20+i*30,17,13.5,True)
for i,idx in enumerate([0,1,4]):pet(im,idx,20+i*30,40,16.5)
d=ImageDraw.Draw(im,'RGBA');text(d,'— VS —',50,29.5,5,(255,213,79),'mm')
for i in range(3):poly(d,7+i*30,45.5,26,3.2);d.rectangle((7.3*U,46.2*U,(7.3+18)*U,47.7*U),fill=(239,83,80))
nav(d,3);save(im,'03-bataille.jpg')
# Index
im=cover('battle.jpg').convert('RGBA');d=ImageDraw.Draw(im,'RGBA');header(d,'🥚 Œufs (Index)');speed(d)
for i in range(8):
 x=2+(i%4)*24.5;y=10+(i//4)*19;poly(d,x,y,23,17.5,(5,3,13,205));pet(im,[16,17,18,19,20,21,22,23][i],x+11.5,y+8,9.4);d=ImageDraw.Draw(im,'RGBA');text(d,'★★★★★',x+11.5,y+15.2,2.8,(255,213,79),'mm')
nav(d,2);save(im,'04-index.jpg')
# Fiche
im=cover('battle.jpg').convert('RGBA');d=ImageDraw.Draw(im,'RGBA');header(d,'Fiche pet');poly(d,2,9,64,38,(5,3,13,170));pet(im,0,34,27,24.5);d=ImageDraw.Draw(im,'RGBA')
poly(d,68,9,30,38);text(d,'Cosmivore',83,14,4.5,anchor='mm');text(d,'★★★★★',83,19,4,(255,213,79),'mm');text(d,'Légendaire • Cosmos',83,24,3,anchor='mm');text(d,'👑 Transcendant',83,29,3.2,(255,209,102),'mm');text(d,'Niv.42 • Puiss. 9812',83,35,3,(103,232,249),'mm');text(d,'Stade 10/10 • Transcendant',34,45,3.2,(255,213,79),'mm');nav(d,2);save(im,'05-fiche.jpg')
# Egg cinematic: egg drawn angular/detailed via ellipse + shards, pet reveal side
im=cover('battle.jpg').convert('RGBA');d=ImageDraw.Draw(im,'RGBA');speed(d);text(d,"OUVERTURE D'ŒUF ×10",50,7,5.5,(255,213,79),'mm')
for i in range(24):
 a=i*math.pi/12;d.line((OX+50*U,28*YS*U,OX+(50+math.cos(a)*43)*U,(28+math.sin(a)*22)*YS*U),fill=(255,213,79,120),width=3)
d.ellipse((OX+38*U,13*YS*U,OX+62*U,43*YS*U),fill=(20,5,45),outline=(255,213,79),width=8)
for pts in [[(42,20),(48,27),(44,34)],[(58,19),(52,28),(57,36)],[(46,15),(50,24),(47,31)]]:d.line([(OX+x*U,y*YS*U) for x,y in pts],fill=(103,232,249),width=6)
pet(im,1,50,28,17);d=ImageDraw.Draw(im,'RGBA');poly(d,28,46,44,7);text(d,'★ NOUVEAU ★ LÉGENDAIRE',50,49.5,4,(255,213,79),'mm');save(im,'06-oeuf.jpg')
# Invocation
im=cover('kingdom.jpg').convert('RGBA');d=ImageDraw.Draw(im,'RGBA');speed(d);text(d,"PORTAIL D'INVOCATION",50,7,5.5,(255,213,79),'mm')
for r,c in [(24,(255,213,79)),(20,(34,211,238)),(16,(217,70,239))]:d.ellipse((OX+(50-r)*U,(28-r*.62)*YS*U,OX+(50+r)*U,(28+r*.62)*YS*U),outline=c,width=7)
pet(im,0,50,28,23);d=ImageDraw.Draw(im,'RGBA');poly(d,25,46,50,7);text(d,'★ ÉPIQUE OU MIEUX GARANTI ★',50,49.5,3.8,(255,213,79),'mm');save(im,'07-invocation.jpg')
# Diversite 32 pets (planche de controle, pas un ecran)
im=Image.new('RGBA',(1600,900),(5,3,13,255));d=ImageDraw.Draw(im,'RGBA');speed(d);text(d,'32 PETS • PLANS CORPORELS DIFFÉRENTS',50,4.5,4.6,(255,213,79),'mm')
for i in range(32):
 x=-19+(i%8)*15.2;y=10+(i//8)*11.2;poly(d,x,y,14.4,10.4,(10,6,24,215));pet(im,i,x+7.2,y+5.2,6.2);d=ImageDraw.Draw(im,'RGBA')
save(im,'08-diversite-32.jpg')
# Evolution meme lignee 0->9: meme artwork ADN, taille/accessoires/aura croissants
im=cover('battle.jpg').convert('RGBA');d=ImageDraw.Draw(im,'RGBA');speed(d);text(d,'ÉVOLUTIONS 1 → 10 • MÊME ADN',50,5,4.2,(255,213,79),'mm')
for st in range(10):
 x=-19+st*14.2;size=5.2+st*.95;pet(im,2,x+6.5,32-st*.85,size);d=ImageDraw.Draw(im,'RGBA')
 if st>=2:
  cy=32-st*.85
  for side in [-1,1]:d.polygon([(OX+(x+6.5+side*size*.20)*U,(cy-size*.34)*YS*U),(OX+(x+6.5+side*size*(.36+st*.02))*U,(cy-size*(.54+st*.025))*YS*U),(OX+(x+6.5+side*size*.28)*U,(cy-size*.28)*YS*U)],fill=(10,6,24),outline=(255,213,79))
 if st>=5:d.ellipse((OX+(x+6.5-size*.62)*U,(32-st*.85-size*.62)*YS*U,OX+(x+6.5+size*.62)*U,(32-st*.85+size*.62)*YS*U),outline=(255,213,79),width=4)
 if st>=7:d.ellipse((OX+(x+6.5-size*.78)*U,(32-st*.85-size*.45)*YS*U,OX+(x+6.5+size*.78)*U,(32-st*.85+size*.45)*YS*U),outline=(34,211,238),width=4)
 poly(d,x,46,13,5);text(d,f'S{st+1}/10',x+6.5,48.5,2.6,anchor='mm')
save(im,'09-evolutions.jpg')
# contact
files=sorted(f for f in os.listdir(OUT) if f!='contact.jpg');ims=[Image.open(os.path.join(OUT,f)).resize((533,300)) for f in files if f.endswith('.jpg')]
out=Image.new('RGB',(1066,1500),(0,0,0))
for i,im in enumerate(ims):out.paste(im,((i%2)*533,(i//2)*300))
out.save(os.path.join(OUT,'contact.jpg'),quality=90);print(OUT,files)
