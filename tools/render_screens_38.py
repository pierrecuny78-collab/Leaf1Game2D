# Aperçus 38 assemblés depuis les assets réels (pas des captures Samsung) :
# projection perspective du territoire ennemi sous 3 angles d'orbite.
import math, pathlib
from PIL import Image, ImageDraw, ImageFont
root=pathlib.Path(__file__).resolve().parents[1]
A=root/'app/src/main/assets'; out=pathlib.Path.home()/'workspace/leaf-of-legend-38/captures38'
out.mkdir(parents=True,exist_ok=True)
W,H=1600,900
def font(sz,bold=True):
    for p in ['/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf' if bold else '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf']:
        try: return ImageFont.truetype(p,sz)
        except: pass
    return ImageFont.load_default()
def asset(p,size):
    im=Image.open(p).convert('RGBA'); im.thumbnail((size,size)); return im
buildings=sorted((A/'raid25/buildings').glob('*.webp'))
pets=sorted((A/'raid25/pets_hd').glob('*.webp'))
# base ennemie : (x,z,building idx,scale) + pets déployés (x,z,pet idx)
base=[(0,-7,0,1.5),(-8,-9,2,1.0),(8,-9,3,1.0),(-11,-2,1,.9),(11,-2,7,.9),(-6,-13,5,.9),(6,-13,6,.9),(0,-14,8,.9),(-13,4,9,.85),(13,4,9,.85)]
units=[(-9,7,0),( -4,10,4),(2,8,8),(7,11,12),(11,6,16),(-12,2,20)]
def render(yaw_deg,dist,label,path):
    yaw=math.radians(yaw_deg); pitch=math.radians(48)
    img=Image.new('RGB',(W,H),(18,8,38)); d=ImageDraw.Draw(img,'RGBA')
    # ciel + sol en perspective : grille tournée selon yaw
    for i in range(28): d.line([(0,i*14),(W,i*14)],fill=(42,16,80,60))
    def proj(x,z,y=0):
        # rotation orbite + perspective simple
        rx=x*math.cos(yaw)- (z+2)*math.sin(yaw); rz=x*math.sin(yaw)+(z+2)*math.cos(yaw)
        depth=dist+rz*math.cos(pitch); s=900/max(8,depth)
        return (W/2+rx*s*1.55, H*0.62 - y*s + rz*s*math.sin(pitch)*0.92, s, depth)
    # plateforme
    corners=[proj(-18,-18),proj(18,-18),proj(18,14),proj(-18,14)]
    d.polygon([(c[0],c[1]) for c in corners],fill=(46,94,58,255),outline=(34,211,238,255),width=5)
    for gx in range(-16,17,4):
        a,b=proj(gx,-18),proj(gx,14); d.line([(a[0],a[1]),(b[0],b[1])],fill=(255,255,255,36),width=2)
    for gz in range(-16,15,4):
        a,b=proj(-18,gz),proj(18,gz); d.line([(a[0],a[1]),(b[0],b[1])],fill=(255,255,255,36),width=2)
    # périmètre déploiement ellipse
    pts=[]
    for i in range(49):
        a=i*math.pi*2/48; p=proj(math.cos(a)*17,-5+math.sin(a)*11.5); pts.append((p[0],p[1]))
    d.line(pts,fill=(34,211,238,255),width=6)
    items=[]
    for x,z,bi,sc in base: items.append((proj(x,z)[3],'b',x,z,bi,sc))
    for x,z,pi in units: items.append((proj(x,z)[3],'u',x,z,pi,1.0))
    for depth,kind,x,z,idx,sc in sorted(items,key=lambda t:-t[0]):
        sx,sy,s,_=proj(x,z); size=int((190 if kind=='b' else 150)*sc*s/22)
        size=max(50,min(360,size))
        d.ellipse([sx-size*.42,sy-size*.08,sx+size*.42,sy+size*.08],fill=(0,0,0,110))
        im=asset(buildings[idx%len(buildings)] if kind=='b' else pets[idx%len(pets)],size)
        img.paste(im,(int(sx-im.width/2),int(sy-im.height*.92)),im)
        if kind=='b':
            d.rounded_rectangle([sx-size*.32,sy-size*.98,sx+size*.32,sy-size*.98+10],4,fill=(20,20,30,220))
            d.rounded_rectangle([sx-size*.32,sy-size*.98,sx+size*.05,sy-size*.98+10],4,fill=(34,197,94,255))
    d=ImageDraw.Draw(img,'RGBA')
    d.rounded_rectangle([24,20,W-24,104],18,fill=(23,8,46,235))
    d.text((44,36),'⚔️ Raid royaume ennemi — caméra 3D Castle Clash',font=font(38),fill='white')
    d.text((44,78),'Destruction 42%  ⭐☆☆  ⏱️ 137s   Butin ~1 240 or • 18 gemmes',font=font(28),fill=(255,229,138))
    for (x,y,t) in [(28,150,'⟲'),(W-108,150,'⟳'),(28,240,'＋'),(W-108,240,'－'),(W-108,330,'◎')]:
        d.rounded_rectangle([x,y,x+80,y+74],16,fill=(49,46,129,235),outline=(167,139,250),width=3)
        d.text((x+40,y+37),t,font=font(42),fill='white',anchor='mm')
    d.rounded_rectangle([W/2-430,H-118,W/2+430,H-28],18,fill=(23,8,46,235))
    d.text((W/2,H-92),label,font=font(34),fill=(167,243,208),anchor='mm')
    d.text((W/2,H-52),'1 doigt tourner • pincer zoomer • 2 doigts déplacer • carte puis périmètre cyan',font=font(25,False),fill=(255,229,138),anchor='mm')
    img.save(path,quality=90)
render(-35,46,'Angle -35° • zoom moyen • pets GLB déployés',out/'Leaf-of-Legend-38-raid-angle-gauche.jpg')
render(55,34,'Angle +55° • zoom proche • bâtiments en profondeur',out/'Leaf-of-Legend-38-raid-angle-droit.jpg')
render(150,62,'Angle 150° • dézoom • tout le territoire ennemi',out/'Leaf-of-Legend-38-raid-dezoom.jpg')
# aperçu combiné
imgs=[Image.open(out/f) for f in ['Leaf-of-Legend-38-raid-angle-gauche.jpg','Leaf-of-Legend-38-raid-angle-droit.jpg','Leaf-of-Legend-38-raid-dezoom.jpg']]
sheet=Image.new('RGB',(1600,620),(12,6,28)); d=ImageDraw.Draw(sheet)
d.text((40,28),'Leaf of Legend 38.0 — raid 3D rotatif / zoomable (aperçus assets réels, pas captures Samsung)',font=font(27),fill='white')
for i,im in enumerate(imgs):
    im.thumbnail((500,840)); sheet.paste(im,(30+i*530,90))
sheet.save(out/'Leaf-of-Legend-38-apercu.jpg',quality=90)
print('captures38 ok',list(out.iterdir()))
