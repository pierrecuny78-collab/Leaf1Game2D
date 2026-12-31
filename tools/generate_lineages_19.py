#!/usr/bin/env python3
"""Leaf of Legend 19: 16 lignées x5, concepts crops + GLB procéduraux sculptés/texturés.
NON-IA pour les GLB (ai_generated=false): secours durable en attendant TRELLIS.2.
"""
import json, math, struct, hashlib, os
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

ROOT=Path(__file__).resolve().parent
CONCEPTS=ROOT/'concepts'; CROPS=CONCEPTS/'crops'; MODELS=ROOT/'models'
CROPS.mkdir(exist_ok=True); MODELS.mkdir(exist_ok=True)

# name, plan, sheet, row, body RGB, accent, belly, glow, pattern
LIN=[
 ("Pyrofang","fang","sheet-01-fang-scorpion-serpent-tortoise.webp",0,(92,28,34),(205,45,38),(245,220,190),(255,120,40),"fur"),
 ("Umbrastinger","scorpion","sheet-01-fang-scorpion-serpent-tortoise.webp",1,(72,62,92),(150,70,220),(215,205,235),(190,90,255),"shell"),
 ("Hydroserpent","serpent","sheet-01-fang-scorpion-serpent-tortoise.webp",2,(35,105,190),(120,205,255),(235,248,255),(90,220,255),"scales"),
 ("Terratortoise","tortoise","sheet-01-fang-scorpion-serpent-tortoise.webp",3,(150,105,55),(235,165,55),(240,225,190),(255,190,70),"shell"),
 ("Voltwing","bird","sheet-02-bird-insect-crab-fox.webp",0,(95,165,225),(245,250,255),(255,255,255),(120,220,255),"feather"),
 ("Luxlantern","insect","sheet-02-bird-insect-crab-fox.webp",1,(125,190,55),(245,215,80),(245,245,190),(255,230,90),"shell"),
 ("Kryscrab","crab","sheet-02-bird-insect-crab-fox.webp",2,(55,165,165),(255,150,130),(235,250,245),(90,235,220),"shell"),
 ("Lunafox","fox","sheet-02-bird-insect-crab-fox.webp",3,(155,120,220),(235,120,255),(250,240,255),(220,120,255),"fur"),
 ("Pyroape","ape","sheet-03-ape-fish-spider-stag.webp",0,(190,95,35),(70,55,60),(250,220,185),(255,110,35),"fur"),
 ("Solfin","fish","sheet-03-ape-fish-spider-stag.webp",1,(150,225,220),(245,250,240),(255,255,250),(150,255,235),"scales"),
 ("Rubyspider","spider","sheet-03-ape-fish-spider-stag.webp",2,(105,35,55),(225,45,70),(240,210,205),(255,70,90),"crystal"),
 ("Sylstag","stag","sheet-03-ape-fish-spider-stag.webp",3,(225,235,205),(95,180,95),(255,255,245),(150,255,150),"fur"),
 ("Umbrashark","shark","sheet-04-shark-dragon-golem-wyvern.webp",0,(35,55,70),(35,210,225),(220,245,250),(50,235,255),"scales"),
 ("Lunadragon","dragonserpent","sheet-04-shark-dragon-golem-wyvern.webp",1,(240,225,205),(155,55,75),(255,250,240),(255,170,190),"scales"),
 ("Terragolem","golem","sheet-04-shark-dragon-golem-wyvern.webp",2,(105,115,95),(95,160,80),(225,220,195),(255,205,80),"rock"),
 ("Leafwyvern","wyvern","sheet-04-shark-dragon-golem-wyvern.webp",3,(25,150,90),(245,205,90),(240,250,220),(90,255,180),"scales"),
]
STAGE_NAMES=["Bebe","Jeune","Adulte","Alpha","Legendaire"]
SCALES=[0.45,0.70,1.0,1.35,1.8]
SKILLS=[["Morsure douce","Appel du dresseur"],["Charge vive","Griffe elementaire","Esquive"],
["Souffle elementaire","Combo de griffes","Garde du territoire","Rugissement"],
["Tempete elementaire","Frappe alpha","Armure vivante","Aura de meute","Regeneration"],
["Jugement legendaire","Nova elementaire","Appendices divins","Coeur transcendant","Ultime: Legende Leaf"]]

# crops concepts 5x4
for name,plan,sheet,row,*_ in LIN:
    im=Image.open(CONCEPTS/sheet).convert('RGB'); W,H=im.size
    for s in range(5):
        crop=im.crop((round(W*s/5),round(H*row/4),round(W*(s+1)/5),round(H*(row+1)/4)))
        crop.save(CROPS/f"{name.lower()}-stage{s+1}-concept.jpg",quality=92)

def texture(body,accent,pattern,stage):
    S=512; im=Image.new('RGB',(S,S),body); d=ImageDraw.Draw(im,'RGBA')
    dark=tuple(max(0,int(c*0.62)) for c in body); light=tuple(min(255,int(c*1.25+25)) for c in body)
    if pattern=='scales':
        for y in range(-32,S+32,34):
            for x in range(-32,S+32,34):
                off=17 if (y//34)%2 else 0
                d.arc([x+off-22,y-10,x+off+22,y+36],0,180,fill=dark+(210,),width=5)
                d.arc([x+off-15,y-4,x+off+15,y+28],0,180,fill=light+(120,),width=2)
    elif pattern=='fur':
        for i in range(900):
            x=(i*73)%S; y=(i*131)%S; l=18+(i%23)
            d.line([x,y,x+((i%9)-4),y+l],fill=(dark if i%3 else light)+(150,),width=2)
    elif pattern=='shell':
        for y in range(0,S,64):
            for x in range(0,S,64):
                d.rounded_rectangle([x+4,y+4,x+60,y+60],14,outline=dark+(220,),width=5)
                d.ellipse([x+22,y+22,x+42,y+42],fill=accent+(90 if stage<3 else 150,))
    elif pattern=='feather':
        for y in range(-20,S+20,42):
            for x in range(-20,S+20,42):
                d.pieslice([x,y,x+58,y+72],0,180,outline=dark+(180,),width=4)
                d.line([x+29,y+8,x+29,y+58],fill=light+(130,),width=2)
    elif pattern=='crystal':
        for i in range(90):
            x=(i*97)%S; y=(i*61)%S; r=18+(i%35)
            d.polygon([(x,y-r),(x+r,y),(x,y+r),(x-r,y)],outline=accent+(190,),fill=light+(45,))
    else: # rock
        for i in range(160):
            x=(i*83)%S; y=(i*47)%S; r=12+(i%42)
            d.polygon([(x-r,y),(x-r//2,y-r),(x+r//2,y-r//2),(x+r,y+r//3),(x,y+r)],outline=dark+(200,),fill=light+(35,))
    if stage>=3:
        for i in range(70):
            x=(i*113)%S; y=(i*71)%S; d.ellipse([x-3,y-3,x+3,y+3],fill=accent+(230,))
    im=im.filter(ImageFilter.GaussianBlur(0.6)).resize((256,256),Image.LANCZOS)
    import io; b=io.BytesIO(); im.save(b,format='JPEG',quality=82,optimize=True); return b.getvalue()

class Mesh:
    def __init__(self): self.pos=[];self.nor=[];self.uv=[];self.idx=[]
    def tri(self,a,b,c):
        i=len(self.pos); ux,uy,uz=[b[k]-a[k] for k in range(3)]; vx,vy,vz=[c[k]-a[k] for k in range(3)]
        n=(uy*vz-uz*vy,uz*vx-ux*vz,ux*vy-uy*vx); l=math.sqrt(sum(x*x for x in n)) or 1; n=tuple(x/l for x in n)
        for p in (a,b,c):
            self.pos.append(p);self.nor.append(n);self.uv.append(((p[0]*0.35+p[2]*0.2)%1,(p[1]*0.35)%1))
        self.idx += [i,i+1,i+2]
    def quad(self,a,b,c,d): self.tri(a,b,c);self.tri(a,c,d)
    def ellipsoid(self,c,r,seg=18,rings=12):
        pts=[]
        for j in range(rings+1):
            ph=math.pi*j/rings; row=[]
            for i in range(seg):
                th=2*math.pi*i/seg
                row.append((c[0]+r[0]*math.sin(ph)*math.cos(th),c[1]+r[1]*math.cos(ph),c[2]+r[2]*math.sin(ph)*math.sin(th)))
            pts.append(row)
        for j in range(rings):
            for i in range(seg):
                a,b=pts[j][i],pts[j][(i+1)%seg]; cc,dd=pts[j+1][(i+1)%seg],pts[j+1][i]
                self.tri(a,dd,b);self.tri(b,dd,cc)
    def cone(self,base,tip,r,seg=10):
        axis=[tip[k]-base[k] for k in range(3)]; l=math.sqrt(sum(x*x for x in axis)) or 1; axis=[x/l for x in axis]
        ref=(0,1,0) if abs(axis[1])<0.9 else (1,0,0)
        u=(axis[1]*ref[2]-axis[2]*ref[1],axis[2]*ref[0]-axis[0]*ref[2],axis[0]*ref[1]-axis[1]*ref[0])
        ul=math.sqrt(sum(x*x for x in u)) or 1; u=tuple(x/ul for x in u)
        v=(axis[1]*u[2]-axis[2]*u[1],axis[2]*u[0]-axis[0]*u[2],axis[0]*u[1]-axis[1]*u[0])
        ring=[tuple(base[k]+r*(math.cos(2*math.pi*i/seg)*u[k]+math.sin(2*math.pi*i/seg)*v[k]) for k in range(3)) for i in range(seg)]
        for i in range(seg): self.tri(ring[i],ring[(i+1)%seg],tip)
    def tube(self,points,radii,seg=12):
        for p,r in zip(points,radii): self.ellipsoid(p,(r,r*0.9,r),seg,8)

def build(plan,si):
    s=SCALES[si]; body,accent,glow,dark=Mesh(),Mesh(),Mesh(),Mesh()
    grow=1+si*0.12
    # helpers scaled
    def E(m,c,r,seg=18): m.ellipsoid(tuple(x*s for x in c),tuple(x*s for x in r),seg,12)
    def C(m,a,b,r,seg=9): m.cone(tuple(x*s for x in a),tuple(x*s for x in b),r*s,seg)
    def legs(n=4,spread=0.42,front=-0.45,back=0.55,h=0.75,r=0.17,claw=True):
        xs=[front,back] if n==4 else [front+(back-front)*i/(n//2-1) for i in range(n//2)]
        for x in xs:
            for side in (-1,1):
                C(body,(x,h,side*spread),(x,0.06,side*(spread+0.08)),r,9)
                if claw:
                    for dz in (-0.13,0,0.13): C(accent,(x-0.10,0.10,side*spread+dz),(x-0.38,0.03,side*spread+dz*1.5),0.05,6)
    def head(x=-1.05,y=1.28,r=0.46,snout=0.42):
        E(body,(x,y,0),(r,r*0.9,r*0.88),20); E(body,(x-snout,y-0.16,0),(snout,snout*0.55,snout*0.68),16)
        for side in (-1,1):
            E(dark,(x-r*0.72,y+0.13,side*r*0.62),(0.075,0.095,0.075),10)
            E(glow,(x-r*0.78,y+0.18,side*r*0.66),(0.028,0.035,0.028),7)
            C(accent,(x+r*0.25,y+r*0.75,side*r*0.48),(x+r*0.75,y+r*(1.35+0.22*si),side*r*0.72),0.10,8)
        for i in range(3+si):
            tx=x-snout*1.55+i*0.16; C(accent,(tx,y-0.34,0.17),(tx,y-0.55,0.17),0.035,6)
    def spikes(n=5,y=1.42):
        for i in range(n+si*2):
            x=-0.65+i*0.34; C(accent,(x,y,0),(x+0.10,y+0.38+0.09*si,0),0.10,7)
    def tail(n=6,x0=0.85,y0=0.9,rise=0.08,fin=True):
        prev=None
        for i in range(1,n+1):
            p=((x0+0.30*i)*s,(y0+rise*i+0.08*math.sin(i))*s,0); body.ellipsoid(p,((0.34-0.032*i)*s,)*3,12,8); prev=p
        if fin: body.quad(prev,(prev[0]+0.55*s,prev[1]+0.48*s,0),(prev[0]+0.78*s,prev[1]-0.04*s,0),(prev[0]+0.35*s,prev[1]-0.48*s,0))
    def wings(membrane=True,big=1.0):
        ws=(0.55+0.27*si)*big
        for side in (-1,1):
            root=(0.05*s,1.25*s,0.35*side*s)
            tips=[(-0.80*ws*s,2.15*ws*s,1.55*side*ws*s),(0.55*ws*s,2.38*ws*s,1.80*side*ws*s),(1.18*ws*s,1.55*ws*s,1.45*side*ws*s)]
            if membrane:
                for a,b in zip(tips,tips[1:]): body.tri(root,a,b)
                body.tri(root,tips[0],(-0.25*ws*s,1.12*ws*s,1.05*side*ws*s)); body.tri(root,(-0.25*ws*s,1.12*ws*s,1.05*side*ws*s),tips[-1])
            else:
                for i in range(6):
                    a=( (-0.5+i*0.28)*ws*s,(1.35+0.16*i)*ws*s,side*(0.7+0.16*i)*ws*s)
                    b=((0.15+i*0.25)*ws*s,(2.05+0.08*i)*ws*s,side*(1.35+0.10*i)*ws*s)
                    body.tri(root,a,b)
            for t in tips: accent.cone(root,t,0.045*s,6)
    def core(x=-0.55,y=0.95,z=0.52):
        E(glow if si>=2 else accent,(x,y,z),(0.16,0.28,0.10),12)
    if plan=='fang':
        E(body,(0,0.88,0),(1.02,0.66,0.60),22); head(-1.08,1.25,0.50,0.48); legs(); tail(5,0.9,0.9,0.05)
        for i in range(7+si*2): # mane
            a=-0.9+i*0.28; C(accent,(-0.72,1.45,0.35*math.sin(a)),(-0.35+0.18*math.cos(a),2.05+0.12*si,0.72*math.sin(a)),0.13,7)
        spikes(5,1.48); core()
    elif plan=='scorpion':
        E(body,(0,0.72,0),(1.15,0.55,0.78),22); head(-1.12,0.95,0.42,0.34); legs(8,0.68,-0.65,0.75,0.55,0.13)
        for side in (-1,1):
            E(body,(-1.35,0.78,side*0.85),(0.55,0.38,0.42),16)
            C(accent,(-1.75,0.85,side*0.95),(-2.25,1.05,side*1.15),0.20,9); C(accent,(-1.70,0.62,side*0.80),(-2.15,0.42,side*0.95),0.16,9)
        pts=[(0.9,0.9,0),(1.45,1.25,0),(1.75,1.85,0),(1.45,2.35,0),(0.95,2.45,0)]
        for p in pts: E(body,p,(0.30,0.28,0.30),13)
        C(glow,(0.95,2.45,0),(0.45,2.15,0),0.18,10); spikes(4,1.22); core(-0.4,0.85,0.72)
    elif plan=='serpent':
        pts=[(-1.25,1.25,0),(-0.55,0.72,0.25),(0.25,0.62,-0.25),(0.95,0.95,0.2),(1.55,1.45,0),(2.05,1.15,0)]
        for i,p in enumerate(pts): E(body,p,(0.52-0.035*i,0.46-0.03*i,0.46-0.03*i),18)
        head(-1.45,1.42,0.42,0.38)
        for i in range(6+si): C(accent,(-0.8+i*0.42,1.15+0.12*math.sin(i),0),(-0.55+i*0.42,1.75+0.13*si,0),0.11,7)
        for side in (-1,1): body.tri((0.1*s,0.85*s,side*0.4*s),(-0.35*s,1.45*s,side*1.25*s),(0.75*s,1.25*s,side*1.15*s))
        core(-0.9,1.05,0.42)
    elif plan=='tortoise':
        E(body,(0,0.88,0),(1.25,0.72,0.95),24); E(accent,(0,1.28,0),(1.02,0.48,0.78),20); head(-1.32,0.92,0.40,0.34); legs(4,0.62,-0.62,0.68,0.62,0.24,False)
        for i in range(5+si):
            x=-0.75+i*0.36; C(glow if i%2 else accent,(x,1.62,0.25*((i%3)-1)),(x+0.08,2.15+0.14*si,0.25*((i%3)-1)),0.17,8)
        tail(3,1.15,0.72,0.02,False); core(-0.75,0.92,0.82)
    elif plan=='bird':
        E(body,(0,1.02,0),(0.82,0.72,0.58),22); head(-0.88,1.58,0.42,0.40); wings(False,1.05); legs(4,0.30,-0.25,0.35,0.72,0.11)
        for i in range(5+si): C(accent,(0.72,1.05,0.22*(i-2)),(1.75+0.12*si,1.35+0.10*abs(i-2),0.38*(i-2)),0.10,7)
        core(-0.45,1.05,0.55)
    elif plan=='insect':
        E(body,(0.15,0.92,0),(1.02,0.62,0.62),22); E(glow,(0.95,0.92,0),(0.62,0.55,0.55),18); head(-0.95,1.12,0.42,0.30); legs(6,0.62,-0.55,0.65,0.72,0.11)
        wings(True,0.82)
        for side in (-1,1): C(accent,(-1.15,1.45,side*0.25),(-1.75,2.05+0.12*si,side*0.72),0.045,6)
        spikes(4,1.48)
    elif plan=='crab':
        E(body,(0,0.78,0),(1.22,0.62,0.95),24); head(-1.18,0.98,0.40,0.32); legs(8,0.78,-0.70,0.80,0.58,0.14)
        for side,sc in ((-1,1.25),(1,0.82)):
            E(body,(-1.45,0.82,side*0.92),(0.62*sc,0.42*sc,0.46*sc),16)
            C(accent,(-1.90,0.92,side*1.02),(-2.42,1.12,side*1.18),0.22*sc,9)
        for i in range(3+si//2):
            x=-0.45+i*0.48; E(body,(x,1.55+0.18*i,0),(0.34,0.55,0.34),12); C(accent,(x,2.05+0.18*i,0),(x,2.55+0.20*si,0),0.30,8)
        core(-0.55,0.95,0.88)
    elif plan=='fox':
        E(body,(0,0.88,0),(0.98,0.58,0.52),22); head(-1.02,1.28,0.44,0.46); legs()
        for i in range(3+si*2):
            z=(i-(2+si))*0.20; C(body,(0.82,0.92,z),(1.95+0.16*si,1.45+0.18*abs(i-(2+si)),z*2.3),0.20,9)
            C(accent,(1.72+0.14*si,1.38+0.16*abs(i-(2+si)),z*2.1),(2.05+0.18*si,1.55+0.18*abs(i-(2+si)),z*2.4),0.13,8)
        spikes(3,1.42); core()
    elif plan=='ape':
        E(body,(0,1.05,0),(0.92,0.88,0.68),22); head(-0.72,1.82,0.46,0.36); legs(4,0.55,-0.55,0.62,0.82,0.24)
        for side in (-1,1):
            C(body,(-0.55,1.45,side*0.72),(-0.95,0.25,side*1.02),0.30,11); E(dark,(-0.98,0.22,side*1.05),(0.34,0.24,0.34),12)
        for i in range(5+si): C(dark,(-0.35+i*0.30,1.72,0.25*((i%3)-1)),(-0.18+i*0.30,2.28+0.13*si,0.25*((i%3)-1)),0.18,8)
        core(-0.62,1.18,0.62)
    elif plan=='fish':
        E(body,(0,1.05,0),(1.18,0.62,0.48),24); head(-1.15,1.18,0.42,0.38)
        for side in (-1,1):
            body.tri((0.05*s,1.05*s,side*0.42*s),(-0.45*s,1.75*s,side*1.30*s),(0.72*s,1.55*s,side*1.18*s))
            C(accent,(-1.55,0.92,side*0.28),(-2.05,0.72,side*0.72),0.035,6)
        body.tri((1.05*s,1.05*s,0),(1.95*s,1.85*s,0),(1.72*s,1.05*s,0)); body.tri((1.05*s,1.05*s,0),(1.72*s,1.05*s,0),(1.95*s,0.30*s,0))
        spikes(5,1.58); core(-0.55,1.05,0.48)
    elif plan=='spider':
        E(body,(0.25,0.92,0),(1.02,0.72,0.82),22); head(-0.92,1.05,0.42,0.30); legs(8,0.82,-0.62,0.82,0.92,0.12)
        for i in range(6+si*2):
            x=-0.35+(i%4)*0.42; z=0.38*((i//4)-0.5); C(glow if i%3==0 else accent,(x,1.48,z),(x+0.12,2.12+0.16*si,z),0.17,8)
        core(-0.35,0.98,0.76)
    elif plan=='stag':
        E(body,(0,0.95,0),(1.02,0.60,0.52),22); head(-1.08,1.42,0.42,0.46); legs(4,0.40,-0.52,0.58,0.95,0.15)
        for side in (-1,1):
            C(accent,(-0.92,1.78,side*0.28),(-0.45,2.55+0.18*si,side*0.72),0.09,8)
            for i in range(3+si): C(accent,(-0.78+i*0.16,2.02+i*0.18,side*(0.42+i*0.10)),(-0.95+i*0.20,2.42+i*0.20+0.08*si,side*(0.72+i*0.10)),0.055,7)
            E(glow,(-0.35,2.35+0.15*si,side*0.78),(0.13,0.16,0.13),9)
        tail(3,0.92,0.98,0.08); core()
    elif plan=='shark':
        E(body,(0,0.92,0),(1.22,0.62,0.58),24); head(-1.18,1.05,0.48,0.52); legs(4,0.50,-0.58,0.68,0.68,0.19)
        body.tri((0.05*s,1.42*s,0),(0.72*s,2.35*s,0),(0.92*s,1.42*s,0))
        for side in (-1,1): body.tri((-0.15*s,0.85*s,side*0.52*s),(-0.72*s,1.35*s,side*1.28*s),(0.55*s,1.18*s,side*1.10*s))
        tail(4,1.05,0.95,0.05); spikes(4,1.48); core(-0.62,0.98,0.58)
    elif plan=='dragonserpent':
        pts=[(-1.15,1.32,0),(-0.45,0.86,0.28),(0.30,0.78,-0.28),(1.0,1.05,0.22),(1.62,1.52,0)]
        for i,p in enumerate(pts): E(body,p,(0.52-0.03*i,0.46-0.025*i,0.46-0.025*i),18)
        head(-1.38,1.52,0.44,0.42); legs(4,0.46,-0.55,0.72,0.72,0.14)
        for side in (-1,1): C(accent,(-1.72,1.28,side*0.30),(-2.28,1.05,side*0.82),0.035,6)
        spikes(7,1.35); tail(4,1.55,1.42,0.10); core(-0.82,1.12,0.46)
    elif plan=='golem':
        E(body,(0,1.12,0),(0.98,0.95,0.72),18); head(-0.78,1.92,0.44,0.32); legs(4,0.58,-0.55,0.65,0.92,0.27,False)
        for side in (-1,1):
            C(body,(-0.48,1.55,side*0.78),(-0.92,0.28,side*1.08),0.34,10); E(dark,(-0.95,0.24,side*1.10),(0.38,0.26,0.38),11)
        for i in range(6+si*2):
            x=-0.55+(i%4)*0.38; z=0.34*((i//4)-0.5); C(accent if i%3 else dark,(x,1.88,z),(x+0.10,2.48+0.15*si,z),0.19,8)
        E(glow,(-0.72,1.22,0.58),(0.24,0.34,0.13),12)
    else: # wyvern
        E(body,(0,0.92,0),(1.0,0.64,0.56),22); head(-1.06,1.34,0.48,0.44); legs(); wings(True,1.0); tail(6,0.9,0.92,0.09); spikes(5,1.50); core()
    # aura ring + contact shadow disc geometry (transparent glow material)
    if si>=2:
        for i in range(24):
            a0=i*math.pi/12; a1=(i+1)*math.pi/12; r=(1.55+0.12*si)*s
            glow.tri((0,0.05*s,0),(math.cos(a0)*r,0.05*s,math.sin(a0)*r*0.72),(math.cos(a1)*r,0.05*s,math.sin(a1)*r*0.72))
    return [(body,0),(accent,1),(glow,2),(dark,3)]

def write_glb(path,meshes,tex,meta):
    bin_parts=[];views=[];accessors=[];offset=0
    def add(data,target=None):
        nonlocal offset; pad=(4-len(data)%4)%4; data=data+b'\0'*pad
        views.append({"buffer":0,"byteOffset":offset,"byteLength":len(data),**({"target":target} if target else {})})
        bin_parts.append(data);offset+=len(data);return len(views)-1
    prims=[]
    for mesh,mat in meshes:
        if not mesh.idx: continue
        weld={}; wpos=[];wnor=[];wuv=[];widx=[]
        for i in mesh.idx:
            key=(mesh.pos[i],mesh.nor[i],mesh.uv[i])
            j=weld.get(key)
            if j is None:
                j=len(wpos);weld[key]=j;wpos.append(mesh.pos[i]);wnor.append(mesh.nor[i]);wuv.append(mesh.uv[i])
            widx.append(j)
        pos=b''.join(struct.pack('<3f',*p) for p in wpos); nor=b''.join(struct.pack('<3f',*p) for p in wnor)
        uv=b''.join(struct.pack('<2f',*p) for p in wuv); idx=b''.join(struct.pack('<I',i) for i in widx)
        mins=[min(p[k] for p in mesh.pos) for k in range(3)];maxs=[max(p[k] for p in mesh.pos) for k in range(3)]
        accessors.append({"bufferView":add(pos,34962),"componentType":5126,"count":len(wpos),"type":"VEC3","min":mins,"max":maxs});pa=len(accessors)-1
        accessors.append({"bufferView":add(nor,34962),"componentType":5126,"count":len(wnor),"type":"VEC3"});na=len(accessors)-1
        accessors.append({"bufferView":add(uv,34962),"componentType":5126,"count":len(wuv),"type":"VEC2"});ua=len(accessors)-1
        accessors.append({"bufferView":add(idx,34963),"componentType":5125,"count":len(widx),"type":"SCALAR"});ia=len(accessors)-1
        prims.append({"attributes":{"POSITION":pa,"NORMAL":na,"TEXCOORD_0":ua},"indices":ia,"material":mat,"mode":4})
    img=add(tex); body,accent,belly,glowc=[meta[k] for k in ('body','accent','belly','glow')]
    def rgba(c,a=1): return [c[0]/255,c[1]/255,c[2]/255,a]
    gltf={"asset":{"version":"2.0","generator":"Leaf of Legend 19 NON-AI procedural sculpted fallback; TRELLIS.2-ready"},
      "scene":0,"scenes":[{"nodes":[0]}],"nodes":[{"mesh":0,"name":meta['name']+"Stage"+str(meta['stage'])}],
      "meshes":[{"name":meta['id'],"primitives":prims}],
      "materials":[
        {"name":"body_painted_texture","pbrMetallicRoughness":{"baseColorTexture":{"index":0},"metallicFactor":0.06,"roughnessFactor":0.58},"doubleSided":True},
        {"name":"accent_horn_shell","pbrMetallicRoughness":{"baseColorFactor":rgba(accent),"metallicFactor":0.38,"roughnessFactor":0.36},"doubleSided":True},
        {"name":"element_glow","pbrMetallicRoughness":{"baseColorFactor":rgba(glowc,0.92),"metallicFactor":0.08,"roughnessFactor":0.20},"emissiveFactor":[glowc[0]/255*0.55,glowc[1]/255*0.55,glowc[2]/255*0.55],"alphaMode":"BLEND","doubleSided":True},
        {"name":"dark_eyes_claws","pbrMetallicRoughness":{"baseColorFactor":[0.05,0.05,0.08,1],"metallicFactor":0.15,"roughnessFactor":0.28},"doubleSided":True}],
      "textures":[{"source":0,"sampler":0}],"images":[{"bufferView":img,"mimeType":"image/jpeg","name":"painted_"+meta['pattern']}],
      "samplers":[{"magFilter":9729,"minFilter":9987,"wrapS":10497,"wrapT":10497}],
      "buffers":[{"byteLength":offset}],"bufferViews":views,"accessors":accessors,
      "extras":{"ai_generated":False,"trellis_ready":True,"lineage":meta['name'],"stage":meta['stage'],
                "concept":meta['concept'],"skills":meta['skills'],"purpose":"durable procedural fallback until TRELLIS.2 GLB replaces it"}}
    js=json.dumps(gltf,separators=(',',':')).encode();js+=b' '*((4-len(js)%4)%4);binary=b''.join(bin_parts)
    total=12+8+len(js)+8+len(binary)
    path.write_bytes(struct.pack('<III',0x46546C67,2,total)+struct.pack('<II',len(js),0x4E4F534A)+js+struct.pack('<II',len(binary),0x004E4942)+binary)
    return {"id":meta['id'],"lineage":meta['name'],"plan":meta['plan'],"stage":meta['stage'],"stage_name":STAGE_NAMES[meta['stage']-1],
            "file":path.name,"bytes":path.stat().st_size,"triangles":sum(len(m.idx)//3 for m,_ in meshes),
            "sha256":hashlib.sha256(path.read_bytes()).hexdigest(),"ai_generated":False,"concept":meta['concept'],"skills":meta['skills']}

manifest=[]
for name,plan,sheet,row,body,accent,belly,glowc,pattern in LIN:
    for si in range(5):
        meta={"id":f"{name.lower()}-s{si+1}","name":name,"plan":plan,"stage":si+1,"body":body,"accent":accent,
              "belly":belly,"glow":glowc,"pattern":pattern,"concept":f"concepts/crops/{name.lower()}-stage{si+1}-concept.jpg","skills":SKILLS[si]}
        manifest.append(write_glb(MODELS/f"{name.lower()}-stage{si+1}.glb",build(plan,si),texture(body,accent,pattern,si),meta))
(MODELS/'lineages-16-manifest.json').write_text(json.dumps({"schema":19,"lineages":16,"stages":5,"models":80,
 "ai_generated_models":0,"procedural_fallback_models":80,"trellis2":"ready, free demo retry recorded separately","entries":manifest},indent=1))
print(f"lineages=16 models={len(manifest)} bytes={sum(m['bytes'] for m in manifest)} tris={sum(m['triangles'] for m in manifest)}")
for m in manifest[::5]: print(m['lineage'],m['bytes'],m['triangles'])
