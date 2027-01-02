#!/usr/bin/env python3
"""Captures d'aperçu Leaf of Legend 27.0 — royaume / arène / victoire / fiche.

Adapté de render_screens_26.py. Assemblées UNIQUEMENT depuis les assets réels
de l'APK (app/src/main/assets/raid25 + art) : aucun asset externe copié.
Ce ne sont PAS des captures Samsung : elles montrent le layout visé 27.0
(royaume anime joyeux, arène cartes voies/ponts/tours/élixir, victoire
couronnes/coffre, fiche défense) avant le test sur le téléphone de Pierre.

Sortie : ../captures27/01-royaume.jpg, 02-arene.jpg, 03-victoire.jpg,
04-fiche.jpg, 00-avant-apres.jpg, Leaf-of-Legend-27-apercu.jpg
Usage : python3 tools/render_screens_27.py
"""
import glob
import os

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app/src/main/assets")
A = os.path.join(ASSETS, "raid25")
OUT = os.path.abspath(os.path.join(ROOT, "..", "captures27"))
os.makedirs(OUT, exist_ok=True)
W, H = 1600, 900


def font(s, b=False):
    p = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf" if b \
        else "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
    return ImageFont.truetype(p, s)


def cover(path, w, h):
    im = Image.open(path).convert("RGBA")
    sc = max(w / im.width, h / im.height)
    im = im.resize((max(w, int(im.width * sc)), max(h, int(im.height * sc))), Image.LANCZOS)
    return im.crop(((im.width - w) // 2, (im.height - h) // 2,
                    (im.width + w) // 2, (im.height + h) // 2))


def panel(d, box, fill=(10, 6, 24, 225)):
    d.rectangle(box, fill=fill if fill[3] else None, outline=(255, 213, 79), width=3)


_KEEP_SYMBOLS = set("★⚔☰♥⚡✦↩⬆")


def txt(d, s, x, y, size=28, color=(255, 255, 255), anchor="la", bold=False):
    # DejaVu n'a pas les emoji couleur : les retirer plutôt que des carrés vides
    # (les libellés Java gardent leurs emoji, ceci ne concerne que l'aperçu).
    s = "".join(ch for ch in s
                if ord(ch) < 0x1F000 and (ord(ch) < 0x2190 or ch in _KEEP_SYMBOLS
                                          or ord(ch) > 0x2BFF)).strip()
    s = " ".join(s.split())
    d.text((x, y), s, font=font(size, bold), fill=color, anchor=anchor,
           stroke_width=3, stroke_fill=(0, 0, 0))


def bar(d, x, y, w, frac, color, label):
    panel(d, (x, y, x + w, y + 34), (10, 6, 24, 235))
    d.rectangle((x + 4, y + 4, x + 4 + int((w - 8) * max(0.0, min(1.0, frac))), y + 30), fill=color)
    txt(d, label, x + w // 2, y + 17, 20, anchor="mm", bold=True)


biomes = [os.path.join(A, "biomes", n) for n in
          ["biome_void.webp", "biome_magma.webp", "biome_abyss.webp", "biome_celestial.webp"]]
cards = sorted(glob.glob(os.path.join(A, "cards/*.webp")))
buildings = sorted(glob.glob(os.path.join(A, "buildings/*.webp")))
effects = sorted(glob.glob(os.path.join(A, "effects/*.webp")))
pets = sorted(glob.glob(os.path.join(A, "pets_hd/*.webp")))
assert len(cards) >= 16 and len(buildings) >= 12 and len(effects) >= 16 and len(pets) >= 32, \
    "assets raid25 incomplets : lancer tools/verify_layout_27.py --assets-only"


def base(b=3, veil=80):
    im = cover(biomes[b], W, H)
    im.alpha_composite(Image.new("RGBA", (W, H), (5, 3, 20, veil)))
    return im


def nav(d, active=0):
    labels = ["☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔ Combat"]
    for i, label in enumerate(labels):
        x = i * 400
        panel(d, (x + 8, 815, x + 392, 892),
              (88, 28, 135, 245) if i == active else (10, 6, 24, 235))
        txt(d, label, x + 200, 854, 29, anchor="mm", bold=True)


# --- 01 Royaume anime joyeux ---
im = base(3, 40)
d = ImageDraw.Draw(im, "RGBA")
txt(d, "🌈 ROYAUME LEAF 3D ANIME 27.0", 35, 28, 42, (255, 213, 79), bold=True)
txt(d, "Habitants • héros • pets • fontaines • bâtiments vivants", 35, 82, 25, (103, 232, 249), bold=True)
for i, p in enumerate([buildings[0], buildings[7], buildings[9], buildings[11]]):
    x = 60 + i * 390
    im.alpha_composite(cover(p, 350, 330), (x, 300))
    panel(d, (x, 300, x + 350, 630), (0, 0, 0, 0))
for i, p in enumerate([pets[8], pets[19], pets[3], pets[27]]):
    im.alpha_composite(cover(p, 190, 210), (140 + i * 390, 470))
hud = [("⚔ ATTACK !", (211, 47, 47, 245)), ("🛍 SHOP", (239, 108, 0, 245)),
       ("🃏 Arène cartes", (106, 27, 154, 245)), ("🏆 Guerre clan", (21, 101, 192, 245)),
       ("🏰 Raid ennemi", (49, 46, 129, 245)), ("🏗 Manipuler", (0, 105, 92, 245))]
for i, (label, fill) in enumerate(hud):
    x = 35 + i * 258
    panel(d, (x, 665, x + 243, 745), fill)
    txt(d, label, x + 121, 705, 24, anchor="mm", bold=True)
panel(d, (35, 140, 560, 215))
txt(d, "🪙 Or • 💎 Gemmes • ⭐ Niveau royaume", 297, 177, 25, (255, 229, 138), "mm", True)
nav(d, 1)
im.convert("RGB").save(os.path.join(OUT, "01-royaume.jpg"), quality=92)

# --- 02 Arène cartes : voies, ponts, tours, élixir ---
im = base(2, 60)
d = ImageDraw.Draw(im, "RGBA")
txt(d, "🃏 ARÈNE CARTES LEAF 27.0", 35, 28, 42, (255, 213, 79), bold=True)
txt(d, "Voies • ponts • tours • élixir • couronnes", 35, 82, 25, (103, 232, 249), bold=True)
# Terrain : deux voies, rivière + ponts au centre, tours aux extrémités
d.rectangle((250, 150, 1350, 640), fill=(27, 94, 32, 200), outline=(255, 213, 79), width=3)
d.rectangle((250, 375, 1350, 420), fill=(21, 101, 192, 230))  # rivière
for x in (480, 1020):  # ponts
    d.rectangle((x, 360, x + 110, 435), fill=(141, 110, 99, 255), outline=(255, 213, 79), width=2)
for x, y, p in [(330, 165, buildings[2]), (1130, 165, buildings[2]),
                (330, 475, buildings[7]), (1130, 475, buildings[7])]:
    im.alpha_composite(cover(p, 140, 140), (x, y))
im.alpha_composite(cover(buildings[0], 170, 170), (715, 155))   # tour du roi adverse
im.alpha_composite(cover(buildings[4], 170, 170), (715, 465))   # tour du roi Leaf
for i, p in enumerate([pets[5], pets[12], pets[21], pets[30]]):
    im.alpha_composite(cover(p, 110, 120), (430 + i * 190, 250 if i % 2 else 430))
bar(d, 250, 655, 1100, 0.7, (171, 71, 188, 255), "💧 Élixir 7/10")
for i, p in enumerate(cards[:4]):  # main de cartes
    x = 330 + i * 250
    im.alpha_composite(cover(p, 220, 105), (x, 700))
    panel(d, (x, 700, x + 220, 805), (0, 0, 0, 0))
txt(d, "👑 0 — 0 👑   ⏱ 2:47", 800, 130, 30, (255, 229, 138), "mm", True)
nav(d, 3)
im.convert("RGB").save(os.path.join(OUT, "02-arene.jpg"), quality=92)

# --- 03 Victoire : couronnes, étoiles, coffre ---
im = base(3, 70)
d = ImageDraw.Draw(im, "RGBA")
im.alpha_composite(cover(effects[11], 760, 520), (420, 90))       # crown_glory
im.alpha_composite(cover(pets[8], 380, 430), (610, 300))
txt(d, "🏆 VICTOIRE !", 800, 120, 72, (255, 213, 79), "mm", True)
txt(d, "👑👑👑  3 couronnes  •  ⭐⭐⭐", 800, 195, 38, (255, 229, 138), "mm", True)
rewards = [("🎁 Coffre arène", effects[8]), ("🪙 +1 250 or", effects[9]),
           ("🏆 +28 trophées", effects[11]), ("🃏 Carte rare", cards[15])]
for i, (label, p) in enumerate(rewards):
    x = 95 + i * 375
    im.alpha_composite(cover(p, 340, 150), (x, 560))
    panel(d, (x, 560, x + 340, 760), (0, 0, 0, 0))
    panel(d, (x + 10, 700, x + 330, 750))
    txt(d, label, x + 170, 725, 25, anchor="mm", bold=True)
nav(d, 3)
im.convert("RGB").save(os.path.join(OUT, "03-victoire.jpg"), quality=92)

# --- 04 Fiche défense ---
im = base(0, 90)
d = ImageDraw.Draw(im, "RGBA")
txt(d, "📋 FICHE DÉFENSE 27.0", 35, 28, 42, (255, 213, 79), bold=True)
im.alpha_composite(cover(buildings[2], 520, 560), (60, 130))      # arcane tower
panel(d, (60, 130, 580, 690), (0, 0, 0, 0))
panel(d, (70, 615, 570, 680))
txt(d, "Tour Cristal Leaf — Niveau 9", 320, 647, 27, (255, 229, 138), "mm", True)
panel(d, (640, 130, 1540, 690))
txt(d, "Statistiques", 680, 160, 34, (103, 232, 249), bold=True)
stats = [("❤ PV", 0.82, (211, 47, 47, 255), "2 450 / 3 000"),
         ("⚔ Dégâts", 0.64, (239, 108, 0, 255), "186 / tir"),
         ("🎯 Portée", 0.55, (21, 101, 192, 255), "7,5 cases"),
         ("⚡ Vitesse", 0.45, (171, 71, 188, 255), "1,1 s / tir")]
for i, (label, frac, color, value) in enumerate(stats):
    y = 230 + i * 78
    txt(d, label, 680, y + 17, 26, anchor="lm", bold=True)
    bar(d, 880, y, 620, frac, color, value)
for i, (label, fill) in enumerate([("⬆ Améliorer", (46, 125, 50, 245)),
                                   ("🔨 Marteau Leaf", (239, 108, 0, 245)),
                                   ("↩ Retour royaume", (49, 46, 129, 245))]):
    x = 660 + i * 300
    panel(d, (x, 575, x + 280, 655), fill)
    txt(d, label, x + 140, 615, 24, anchor="mm", bold=True)
nav(d, 1)
im.convert("RGB").save(os.path.join(OUT, "04-fiche.jpg"), quality=92)

# --- Avant / après + planche contact ---
files = ["01-royaume.jpg", "02-arene.jpg", "03-victoire.jpg", "04-fiche.jpg"]
before = os.path.join(ROOT, "..", "captures26", "Leaf-of-Legend-26-apercu.jpg")
sheet = Image.new("RGB", (1600, 900), (5, 3, 13))
d = ImageDraw.Draw(sheet)
if os.path.exists(before):
    sheet.paste(Image.open(before).resize((790, 760)), (5, 70))
sheet.paste(Image.open(os.path.join(OUT, "01-royaume.jpg")).resize((790, 760)), (805, 70))
txt(d, "AVANT 26.0 — modes visibles", 400, 35, 30, (255, 171, 145), "mm", True)
txt(d, "APRÈS 27.0 — royaume anime + arène cartes", 1200, 35, 30, (134, 239, 172), "mm", True)
sheet.save(os.path.join(OUT, "00-avant-apres.jpg"), quality=92)

contact = Image.new("RGB", (1600, 900), (5, 3, 13))
for i, f in enumerate(files):
    contact.paste(Image.open(os.path.join(OUT, f)).resize((800, 450)),
                  ((i % 2) * 800, (i // 2) * 450))
contact.save(os.path.join(OUT, "Leaf-of-Legend-27-apercu.jpg"), quality=92)
print("captures27", ["00-avant-apres.jpg"] + files + ["Leaf-of-Legend-27-apercu.jpg"])
