#!/usr/bin/env python3
"""Aperçus 29.0 assemblés depuis les assets réels détourés du projet.
Ce n'est pas une capture Samsung : chaque image porte la mention
« Aperçu assemblé depuis les assets réels — pas une capture Samsung ».
Écrans : 01 menu Summon Showcase épuré, 02 mon royaume 3D/sprites,
03 raid royaume ennemi cartes déployées, 04 évolution 10 stades mystère
(stades 7-10 en silhouette, non révélés).
Usage : python3 tools/render_screens_29.py [dossier_sortie]
Défaut : ../captures29 (à côté de project/, comme captures28)."""
import glob, os, sys
from PIL import Image, ImageDraw, ImageFont
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = os.path.join(ROOT, 'app/src/main/assets/raid25')
ART = os.path.join(ROOT, 'app/src/main/assets/art')
OUT = os.path.abspath(sys.argv[1]) if len(sys.argv) > 1 else \
    os.path.abspath(os.path.join(ROOT, '..', 'captures29'))
os.makedirs(OUT, exist_ok=True)
W, H = 1600, 900
HONEST = 'Aperçu assemblé depuis les assets réels — pas une capture Samsung'
def font(s, b=False):
    return ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans'
                              + ('-Bold' if b else '') + '.ttf', s)
def cover(p, w, h):
    im = Image.open(p).convert('RGBA'); sc = max(w / im.width, h / im.height)
    im = im.resize((max(w, int(im.width * sc)), max(h, int(im.height * sc))), Image.LANCZOS)
    return im.crop(((im.width - w) // 2, (im.height - h) // 2,
                    (im.width + w) // 2, (im.height + h) // 2))
def contain(p, w, h):
    im = Image.open(p).convert('RGBA'); sc = min(w / im.width, h / im.height)
    return im.resize((max(1, int(im.width * sc)), max(1, int(im.height * sc))), Image.LANCZOS)
def paste(im, p, x, y, w, h):
    s = contain(p, w, h)
    im.alpha_composite(s, (x + (w - s.width) // 2, y + (h - s.height) // 2))
def silhouette(im, p, x, y, w, h):
    """Silhouette mystère : forme réelle du sprite (alpha), intérieur noir."""
    s = contain(p, w, h)
    black = Image.new('RGBA', s.size, (8, 6, 18, 255))
    black.putalpha(s.getchannel('A'))
    im.alpha_composite(black, (x + (w - s.width) // 2, y + (h - s.height) // 2))
def txt(d, s, x, y, size=28, color=(255, 255, 255), anchor='la', bold=False):
    s = ''.join(ch for ch in s if ord(ch) < 0x1F000).strip(); s = ' '.join(s.split())
    d.text((x, y), s, font=font(size, bold), fill=color, anchor=anchor,
           stroke_width=3, stroke_fill=(0, 0, 0))
def panel(d, box, fill=(10, 6, 24, 220)):
    d.rectangle(box, fill=fill, outline=(255, 213, 79), width=3)
def nav(d, active):
    for i, label in enumerate(['Menu', 'Royaume', 'Œufs (Index)', 'Combat']):
        x = i * 400
        panel(d, (x + 8, 815, x + 392, 892),
              (88, 28, 135, 245) if i == active else (10, 6, 24, 235))
        txt(d, label, x + 200, 854, 29, anchor='mm', bold=True)
def honest(d):
    txt(d, HONEST, W - 18, 800, 19, (255, 255, 255), 'ra')
def ground(d, base=(46,94,58), alt=(53,112,74), plaza=(62,42,99)):
    d.rectangle((0,0,W,H), fill=base+(255,))
    for gx in range(0,W,160):
        for gy in range(0,H,120):
            if (gx//160+gy//120)%2==0: d.rectangle((gx,gy,gx+160,gy+120), fill=alt+(255,))
    d.ellipse((420,90,1180,560), fill=plaza+(150,))
    d.rectangle((760,300,840,760), fill=(201,177,138,150))
    d.rectangle((180,430,1420,490), fill=(201,177,138,110))
biomes = sorted(glob.glob(A + '/biomes/*.webp')); cards = sorted(glob.glob(A + '/cards/*.webp'))
effects = sorted(glob.glob(A + '/effects/*.webp'))
buildings = sorted(glob.glob(A + '/buildings/*.webp')); pets = sorted(glob.glob(A + '/pets_hd/*.webp'))
assert len(biomes) >= 4 and len(cards) >= 16 and len(buildings) >= 12 and len(pets) >= 32, \
    'assets raid25 incomplets'

# 01 menu Summon Showcase épuré : duo central, rails, tous les modes
im = cover(os.path.join(ART, 'kingdom.jpg'), W, H)
im.alpha_composite(Image.new('RGBA', (W, H), (5, 3, 20, 60))); d = ImageDraw.Draw(im, 'RGBA')
txt(d, 'LEAF OF LEGEND', 40, 38, 46, bold=True)
panel(d, (1080, 18, 1570, 96))
txt(d, 'Royaume Niv.25  Or 12,4K  Gemmes 980', 1325, 57, 24, anchor='mm', bold=True)
panel(d, (430, 112, 1170, 585), (59, 42, 107, 235))
im.alpha_composite(cover(os.path.join(ART, 'sunmoon.jpg'), 724, 457), (438, 120))
d = ImageDraw.Draw(im, 'RGBA')
panel(d, (452, 132, 792, 178), (173, 20, 87, 245)); txt(d, '★ Soleil × Lune', 622, 155, 25, anchor='mm', bold=True)
panel(d, (808, 132, 1148, 178), (23, 8, 46, 220)); txt(d, 'Épée × Bouclier', 978, 155, 25, anchor='mm', bold=True)
txt(d, 'ÉVÉNEMENT DE LA SEMAINE', 800, 212, 29, (255, 229, 138), 'mm', True)
paste(im, pets[8], 520, 235, 250, 215); paste(im, pets[12], 835, 235, 250, 215)
d = ImageDraw.Draw(im, 'RGBA')
panel(d, (452, 455, 1148, 512), (5, 3, 13, 220))
txt(d, 'Commun 34% • Peu commun 28% • Rare 20% • Épique 12% • Légendaire 6%', 800, 475, 20, anchor='mm', bold=True)
txt(d, '×10 : Épique ou mieux garanti', 800, 500, 22, (255, 229, 138), 'mm', True)
panel(d, (452, 522, 792, 575), (109, 40, 217, 245)); txt(d, 'INVOCATION ×1 • 12', 622, 549, 24, anchor='mm', bold=True)
panel(d, (808, 522, 1148, 575), (173, 20, 87, 245)); txt(d, 'INVOCATION ×10 • 100', 978, 549, 24, anchor='mm', bold=True)
for i, (label, fill) in enumerate([('MON ROYAUME', (46,125,50,245)), ('VISITER / SCOUT', (21,101,192,245)),
        ('RAID ENNEMI', (185,28,28,245)), ('PLACEMENT', (109,40,217,245))]):
    y = 112 + i * 122; panel(d, (35, y, 405, y + 108), fill); txt(d, label, 220, y + 54, 29, anchor='mm', bold=True)
for i, (label, fill) in enumerate([('INVENTAIRE', (23,8,46,235)), ('INDEX / ŒUFS', (142,36,170,245)),
        ('ÉLEVAGE', (173,20,87,245)), ('BOUTIQUE', (239,108,0,245))]):
    y = 112 + i * 122; panel(d, (1195, y, 1565, y + 108), fill); txt(d, label, 1380, y + 54, 29, anchor='mm', bold=True)
rows = [['Village','Ville','Arène 3v3','Boss vagues','Campagne idle','Monde MMO','Raid','Ligues/clan','Combat','Aventure'],
        ['Inventaire','Élevage','Boutique','Index/œufs','Forge','Quêtes','Trade','Équipe','Évolutions','Plus']]
for r, row in enumerate(rows):
    for i, label in enumerate(row):
        x = 35 + i * 155; y = 600 + r * 105
        panel(d, (x, y, x + 145, y + 92), (23,8,46,225) if i % 2 == 0 else (36,27,77,225))
        txt(d, label, x + 72, y + 46, 21, (255,229,138), 'mm', True)
honest(d); nav(d, 0); im.convert('RGB').save(OUT + '/01-menu-summon-showcase.jpg', quality=92)

# 02 mon royaume 3D/sprites : bâtiments et pets détourés posés au sol
im = Image.new('RGBA', (W, H), (46, 94, 58, 255)); d = ImageDraw.Draw(im, 'RGBA')
ground(d)
txt(d, 'Mon royaume — 3D, sprites détourés, aucun cube', 45, 35, 36, bold=True)
spots = [(650, 130, 300), (300, 210, 220), (1030, 210, 220), (470, 360, 230),
         (880, 360, 230), (150, 470, 210), (1240, 470, 210), (650, 500, 260)]
for i, (x, y, s) in enumerate(spots):
    paste(im, buildings[0 if i == 0 else (i * 2) % 12], x, y, s, s)
for i in range(4):
    paste(im, pets[(i * 7 + 4) % 32], 220 + i * 330, 620, 200, 175)
panel(d, (1180, 35, 1555, 105), (46, 125, 50, 245))
txt(d, 'Manipuler / Placer', 1367, 70, 27, anchor='mm', bold=True)
honest(d); nav(d, 1); im.convert('RGB').save(OUT + '/02-mon-royaume.jpg', quality=92)

# 03 raid royaume ennemi : cartes du bas déployées, pets qui attaquent
im = Image.new('RGBA', (W, H), (107, 58, 30, 255)); d = ImageDraw.Draw(im, 'RGBA')
ground(d, (107,58,30), (122,69,38), (122,59,30))
for x in range(180, 1420, 155):
    paste(im, buildings[1], x, 150, 130, 120); paste(im, buildings[1], x, 560, 130, 120)
d = ImageDraw.Draw(im, 'RGBA')
panel(d, (20, 15, 1580, 118))
txt(d, 'Raid : royaume de Milo — déploie tes cartes, tes pets attaquent les bâtiments', 45, 38, 33, bold=True)
txt(d, 'Destruction 37%  ★☆☆   2:14   Butin 18 000 or', 45, 82, 30, (255, 229, 138), bold=True)
spots = [(650, 120, 300), (300, 180, 210), (1080, 180, 210), (470, 330, 220),
         (900, 330, 220), (150, 420, 200), (1250, 420, 200), (650, 440, 250)]
for i, (x, y, s) in enumerate(spots):
    paste(im, buildings[0 if i == 0 else (i * 2 + 1) % 12], x, y, s, s)
    d.rectangle((x + 40, y + 8, x + s - 40, y + 20), fill=(20, 20, 20))
    d.rectangle((x + 42, y + 10, x + 42 + int((s - 84) * (0.45 + 0.07 * i)), y + 18),
                fill=(34, 197, 94))
for i in range(5):  # pets déjà déployés depuis les cartes
    paste(im, pets[(i * 5 + 2) % 32], 180 + i * 290, 520, 210, 190)
for i in range(8):  # main de cartes, mana affiché
    x = 25 + i * 178; panel(d, (x, 710, x + 165, 805))
    paste(im, cards[i * 2], x + 8, 715, 149, 72)
    txt(d, f'Mana {2 + i % 5}', x + 82, 790, 22, (103, 232, 249), 'mm', True)
honest(d); nav(d, 3); im.convert('RGB').save(OUT + '/03-raid-royaume-ennemi.jpg', quality=92)

# 04 évolution 10 stades mystère : 1-6 révélés en grandissant, 7-10 silhouettes
im = cover(biomes[1], W, H)
im.alpha_composite(Image.new('RGBA', (W, H), (5, 3, 20, 120))); d = ImageDraw.Draw(im, 'RGBA')
txt(d, 'Évolution — 10 stades', 45, 35, 46, bold=True)
txt(d, 'Nourriture + niveaux pour révéler — fragments = races secrètes seulement', 45, 92, 27, (255, 229, 138), bold=True)
stage_names = ['Œuf', 'Bébé', 'Enfant', 'Jeune', 'Adolescent', 'Adulte',
               'Alpha', 'Ancien', 'Légendaire', 'Transcendant']
for i, name in enumerate(stage_names):
    x = 35 + (i % 5) * 310; y = 150 + (i // 5) * 320
    panel(d, (x, y, x + 290, y + 300), (10, 6, 24, 215))
    size = 95 + i * 19  # le pet grandit stade après stade
    if i == 0 and len(effects) > 10:
        paste(im, effects[10], x + (290 - size) // 2, y + 25, size, 205)
        txt(d, f'{i + 1}. {name}', x + 145, y + 262, 27, anchor='mm', bold=True)
    elif i < 6:
        paste(im, pets[8], x + (290 - size) // 2, y + 15, size, 215)
        txt(d, f'{i + 1}. {name}', x + 145, y + 262, 27, anchor='mm', bold=True)
    else:
        silhouette(im, pets[8], x + (290 - size) // 2, y + 15, size, 215)
        txt(d, '?', x + 145, y + 110, 64, (255, 213, 79), 'mm', True)
        txt(d, f'{i + 1}. ??? mystère', x + 145, y + 262, 26, (216, 180, 254), 'mm', True)
    if i % 5 < 4:
        txt(d, '›', x + 300, y + 150, 44, (255, 213, 79), 'mm', True)
honest(d); nav(d, 2)
im.convert('RGB').save(OUT + '/04-evolution-10-stades-mystere.jpg', quality=92)

# aperçu 2x2
sheet = Image.new('RGB', (1600, 900))
for i, n in enumerate(['01-menu-summon-showcase.jpg', '02-mon-royaume.jpg',
                       '03-raid-royaume-ennemi.jpg', '04-evolution-10-stades-mystere.jpg']):
    sheet.paste(Image.open(OUT + '/' + n).resize((800, 450)), ((i % 2) * 800, (i // 2) * 450))
sheet.save(OUT + '/Leaf-of-Legend-29-apercu.jpg', quality=92)
print('captures29 ->', OUT, sorted(os.listdir(OUT)))
print(HONEST)
