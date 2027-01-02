#!/usr/bin/env python3
"""Aperçus 25.0 assemblés depuis les assets réels du pack raid25."""
import glob
import os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app/src/main/assets/raid25")
OUT = os.path.join(os.path.dirname(ROOT), "captures25")
os.makedirs(OUT, exist_ok=True)

def font(size, bold=False):
    paths = [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf" if bold else "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf" if bold else "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
    ]
    for p in paths:
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()

def cover(path, w, h):
    im = Image.open(path).convert("RGBA")
    scale = max(w / im.width, h / im.height)
    im = im.resize((int(im.width * scale), int(im.height * scale)), Image.LANCZOS)
    x = (im.width - w) // 2
    y = (im.height - h) // 2
    return im.crop((x, y, x + w, y + h))

def panel(draw, box, fill=(23, 8, 46, 235)):
    draw.rectangle(box, fill=fill if fill[3] else None, outline=(255, 213, 79), width=3)
    x0, y0, x1, y1 = box
    for x, y in [(x0, y0), (x1, y0), (x0, y1), (x1, y1)]:
        draw.polygon([(x, y - 9), (x + 9, y), (x, y + 9), (x - 9, y)], fill=(255, 213, 79))

biomes = [os.path.join(ASSETS, "biomes", n) for n in
          ["biome_void.webp", "biome_magma.webp", "biome_abyss.webp", "biome_celestial.webp"]]
cards = sorted(glob.glob(os.path.join(ASSETS, "cards/*.webp")))
buildings = sorted(glob.glob(os.path.join(ASSETS, "buildings/*.webp")))
effects = sorted(glob.glob(os.path.join(ASSETS, "effects/*.webp")))
pets = sorted(glob.glob(os.path.join(ASSETS, "pets_hd/*.webp")))

# 1) Cibles + deck
im = Image.new("RGBA", (1600, 900), (5, 3, 13, 255))
d = ImageDraw.Draw(im, "RGBA")
d.text((35, 25), "LEAF OF LEGEND 25.0 — RAID ROYAUME ENNEMI", font=font(42, True), fill=(255, 255, 255))
d.text((35, 78), "Choisis une cible, reconnais la base, déploie tes cartes en 3D et gagne le butin",
       font=font(27), fill=(216, 180, 254))
names = ["Citadelle Obsidienne", "Forteresse Magma", "Sanctuaire Abyssal", "Royaume Engrenages"]
for i, path in enumerate(biomes):
    x = 35 + i * 390
    im.alpha_composite(cover(path, 360, 300), (x, 130))
    panel(d, (x, 130, x + 360, 430), (0, 0, 0, 0))
    d.rectangle((x, 360, x + 360, 430), fill=(10, 4, 28, 220))
    d.text((x + 16, 372), names[i], font=font(27, True), fill=(255, 229, 138))
    d.text((x + 16, 404), f"Murs {18+i*3}  Tours {5+i%3}  Héros {1+i%3}  Butin {1800+i*700} or",
           font=font(21), fill=(255, 255, 255))
d.text((35, 465), "DECK DE RAID — héros, pets, troupes, sorts, siège", font=font(34, True), fill=(255, 255, 255))
for i, path in enumerate(cards[:8]):
    x = 35 + i * 192
    im.alpha_composite(cover(path, 172, 250), (x, 525))
    panel(d, (x, 525, x + 172, 775), (0, 0, 0, 0))
    d.ellipse((x + 8, 535, x + 58, 585), fill=(8, 145, 178), outline=(255, 213, 79), width=3)
    d.text((x + 24, 545), str(2 + i % 5), font=font(30, True), fill=(255, 255, 255))
d.text((35, 815), "Aperçu assemblé depuis les assets réels 25.0 — pas une capture Samsung",
       font=font(24), fill=(103, 232, 249))
im.convert("RGB").save(os.path.join(OUT, "Leaf-of-Legend-25-cibles-deck.jpg"), quality=92)

# 2) Bataille raid 3D (projection isométrique des assets bâtiments/pets)
im = cover(biomes[0], 1600, 900)
overlay = Image.new("RGBA", im.size, (5, 3, 20, 95))
im.alpha_composite(overlay)
d = ImageDraw.Draw(im, "RGBA")
# sol + zone déploiement
d.polygon([(180, 760), (800, 360), (1420, 760), (800, 880)], fill=(24, 10, 58, 205), outline=(255, 213, 79))
d.polygon([(300, 790), (800, 620), (1300, 790), (800, 875)], fill=(34, 211, 238, 105), outline=(34, 211, 238))
positions = [(800, 350), (520, 430), (1080, 430), (390, 560), (1210, 560), (650, 520), (950, 520),
             (800, 560), (520, 650), (1080, 650), (650, 650), (950, 650)]
for i, (x, y) in enumerate(positions):
    size = 230 if i == 0 else 165
    sprite = cover(buildings[i], size, size)
    im.alpha_composite(sprite, (x - size // 2, y - size // 2))
    d.rectangle((x - 55, y - size // 2 - 18, x + 55, y - size // 2 - 6), fill=(5, 3, 13))
    d.rectangle((x - 55, y - size // 2 - 18, x + 25, y - size // 2 - 6), fill=(34, 197, 94))
for i, (x, y) in enumerate([(430, 760), (650, 800), (850, 770), (1080, 810), (760, 690)]):
    sprite = cover(pets[(i * 5) % len(pets)], 190, 190)
    im.alpha_composite(sprite, (x - 95, y - 120))
    d.ellipse((x - 70, y + 45, x + 70, y + 70), fill=(0, 0, 0, 110))
im.alpha_composite(cover(effects[0], 260, 260), (900, 330))
im.alpha_composite(cover(effects[1], 220, 220), (430, 380))
panel(d, (25, 20, 1575, 118))
d.text((45, 35), "RAID EN COURS — Royaume de Lina • Citadelle Obsidienne", font=font(36, True), fill=(255, 255, 255))
d.text((45, 80), "Destruction 46%  ★☆☆  Temps 01:37  Citadelle debout  Butin max 2 700 or • 8 gemmes",
       font=font(27, True), fill=(255, 229, 138))
panel(d, (25, 735, 1575, 880))
for i, path in enumerate(cards[:8]):
    x = 45 + i * 178
    im.alpha_composite(cover(path, 155, 105), (x, 750))
    panel(d, (x, 750, x + 155, 855), (0, 0, 0, 0))
    d.ellipse((x + 6, 756, x + 48, 798), fill=(8, 145, 178), outline=(255, 213, 79), width=3)
    d.text((x + 19, 763), str(2 + i % 5), font=font(25, True), fill=(255, 255, 255))
d.text((45, 700), "Zone cyan : touche pour déployer la carte sélectionnée", font=font(27, True), fill=(103, 232, 249))
im.convert("RGB").save(os.path.join(OUT, "Leaf-of-Legend-25-raid-3d.jpg"), quality=92)

# 3) Victoire / butin / replay
im = cover(biomes[3], 1600, 900)
im.alpha_composite(Image.new("RGBA", im.size, (5, 3, 20, 80)))
d = ImageDraw.Draw(im, "RGBA")
panel(d, (300, 90, 1300, 810))
im.alpha_composite(cover(effects[11], 340, 300), (630, 125))
d.text((800, 455), "VICTOIRE !", font=font(72, True), fill=(255, 229, 138), anchor="mm")
d.text((800, 525), "100% détruit • 3 étoiles • 9 cartes déployées", font=font(34, True), fill=(255, 255, 255), anchor="mm")
loot = [(effects[8], "+2 700 or"), (effects[9], "+8 gemmes"), (effects[10], "+32 fragments / œuf")]
for i, (path, label) in enumerate(loot):
    x = 390 + i * 300
    im.alpha_composite(cover(path, 220, 180), (x, 570))
    d.text((x + 110, 775), label, font=font(27, True), fill=(255, 255, 255), anchor="mm")
im.convert("RGB").save(os.path.join(OUT, "Leaf-of-Legend-25-victoire-butin.jpg"), quality=92)

# Planche contact
sheet = Image.new("RGB", (1600, 900), (5, 3, 13))
for i, name in enumerate(["Leaf-of-Legend-25-cibles-deck.jpg", "Leaf-of-Legend-25-raid-3d.jpg"]):
    pic = Image.open(os.path.join(OUT, name)).resize((800, 450), Image.LANCZOS)
    sheet.paste(pic, (i * 800, 0))
sheet.paste(Image.open(os.path.join(OUT, "Leaf-of-Legend-25-victoire-butin.jpg")).resize((800, 450), Image.LANCZOS), (400, 450))
sheet.save(os.path.join(OUT, "Leaf-of-Legend-25-apercu.jpg"), quality=92)
print("captures25:", sorted(os.listdir(OUT)))
