#!/usr/bin/env python3
"""Aperçus 45 assemblés depuis les assets réels (pas des captures Samsung)."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parents[1]
A = ROOT / 'app/src/main/assets'
OUT = ROOT.parent / 'previews'
OUT.mkdir(exist_ok=True)

def font(size):
    for p in ['/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',
              '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf']:
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            pass
    return ImageFont.load_default()

def cover(img, w, h):
    scale = max(w / img.width, h / img.height)
    img = img.resize((int(img.width * scale), int(img.height * scale)))
    x = (img.width - w) // 2; y = (img.height - h) // 2
    return img.crop((x, y, x + w, y + h))

def paste(base, path, cx, cy, w, h=None):
    img = Image.open(path).convert('RGBA')
    h = h or w
    img.thumbnail((w, h))
    base.alpha_composite(img, (int(cx - img.width / 2), int(cy - img.height / 2)))

def panel(draw, xy, fill=(23, 8, 46, 235)):
    draw.rounded_rectangle(xy, 24, fill=fill)

# 1 Menu thème œuf/pet + portails
img = cover(Image.open(A / 'anime43/menu2d.webp').convert('RGBA'), 1600, 900)
tint = Image.new('RGBA', img.size, (255, 90, 40, 55)); img.alpha_composite(tint)
d = ImageDraw.Draw(img)
d.text((40, 30), 'LEAF OF LEGEND 45 — Menu selon ton œuf / ton pet', font=font(44), fill='white')
paste(img, A / 'anime43/mmo4d.webp', 400, 300, 720, 300)
paste(img, A / 'anime45/village5d.webp', 1200, 300, 720, 300)
panel(d, (60, 430, 740, 500)); panel(d, (860, 430, 1540, 500))
d.text((400, 465), 'MONDE MMO 4D', font=font(42), fill='#FFE58A', anchor='mm')
d.text((1200, 465), 'VILLAGE SAUVAGE 5D', font=font(42), fill='#A7F3D0', anchor='mm')
for i, label in enumerate(['Royaume 3D', 'Raid formes', 'Adversaires', 'Arène Élixir', 'Bâtiments', 'Œufs']):
    x = 40 + i * 260
    panel(d, (x, 530, x + 240, 600), (124, 58, 237, 235))
    d.text((x + 120, 565), label, font=font(30), fill='white', anchor='mm')
paste(img, A / 'anime45/baby02.webp', 700, 760, 260)
paste(img, A / 'anime45/egg00.webp', 1450, 720, 180)
d.text((1450, 840), 'Décor : ton œuf feu', font=font(28), fill='white', anchor='mm')
img.convert('RGB').save(OUT / '45-menu-theme.jpg', quality=90)

# 2 Bâtiments paliers + œufs + bébés
img = Image.new('RGBA', (1600, 900), (18, 10, 40, 255)); d = ImageDraw.Draw(img)
d.text((40, 30), 'Bâtiments qui grandissent vraiment : petit → grand → royal', font=font(42), fill='white')
names = ['Hôtel de ville', 'Tour cristal', 'Habitat nid', 'Coffre or', 'Nurserie', 'Portail guilde']
for a in range(6):
    for t in range(3):
        paste(img, A / f'anime45/building{a}_t{t}.webp', 105 + a * 255 + t * 78, 330, 105 + t * 28)
    d.text((180 + a * 255, 500), names[a], font=font(26), fill='#FFE58A', anchor='mm')
d.text((40, 545), '10 œufs différents par élément', font=font(36), fill='white')
for i in range(10):
    paste(img, A / f'anime45/egg{i:02d}.webp', 110 + i * 155, 670, 130)
d.text((40, 760), 'Bébés originaux (moins Pokémon)', font=font(36), fill='white')
for i in range(8):
    paste(img, A / f'anime45/baby{i:02d}.webp', 110 + i * 190, 850, 110)
img.convert('RGB').save(OUT / '45-batiments-oeufs-bebes.jpg', quality=90)

# 3 Village 5D
img = cover(Image.open(A / 'anime45/village5d.webp').convert('RGBA'), 1600, 900)
d = ImageDraw.Draw(img)
panel(d, (30, 25, 900, 115))
d.text((55, 45), 'Monde sauvage 5D — village, rivières, ponts', font=font(40), fill='white')
spots = [(288, 270), (544, 558), (768, 216), (928, 630), (1152, 342), (1344, 576)]
for i, (x, y) in enumerate(spots):
    paste(img, A / f'anime45/baby{i:02d}.webp', x, y, 150)
    panel(d, (x - 110, y + 70, x + 110, y + 125), (10, 6, 24, 220))
    d.text((x, y + 97), f'Pet sauvage • {70 - i * 5}%', font=font(24), fill='#A7F3D0', anchor='mm')
img.convert('RGB').save(OUT / '45-village-5d.jpg', quality=90)

# 4 Formes adversaires + raid compétences + arène
img = Image.new('RGBA', (1600, 900), (12, 18, 38, 255)); d = ImageDraw.Draw(img)
d.text((40, 30), '120 adversaires • 12 formes • niveaux 2 à 98', font=font(44), fill='white')
shapes = ['Losange', 'Carré', 'Rectangle', 'Croix', 'Anneau', 'Spirale',
          'Îlots', 'Couloirs', 'Étoile', 'Triangle', 'Fer à cheval', 'Labyrinthe']
for i, name in enumerate(shapes):
    x = 40 + (i % 4) * 390; y = 120 + (i // 4) * 190
    panel(d, (x, y, x + 360, y + 165), (30, 27, 75, 235))
    paste(img, A / f'anime45/building{i % 6}_t{i % 3}.webp', x + 85, y + 82, 140)
    d.text((x + 175, y + 45), name, font=font(34), fill='#FFE58A')
    d.text((x + 175, y + 95), f'Niv.{3 + i * 8} • ligue', font=font(28), fill='white')
panel(d, (40, 715, 1560, 870), (80, 20, 60, 235))
d.text((800, 755), 'Raid : ton pet exact arrive après son délai, puis touche sa compétence ✦', font=font(34), fill='white', anchor='mm')
d.text((800, 820), 'Arène Élixir Leaf : tes pets, élixir, tours, couronnes 👑', font=font(34), fill='#FFE58A', anchor='mm')
img.convert('RGB').save(OUT / '45-formes-raid-arene.jpg', quality=90)
print('previews', sorted(p.name for p in OUT.glob('45-*.jpg')))
