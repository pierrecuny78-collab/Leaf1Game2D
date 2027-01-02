#!/usr/bin/env python3
"""Aperçus 47 : rendus logiciels des vrais modèles Models47 (pas captures Samsung)."""
import pathlib
from PIL import Image, ImageDraw, ImageFont
src = pathlib.Path.home()/"workspace/leaf-of-legend-47/previews"
out = pathlib.Path.home()/"workspace/your_files"; out.mkdir(exist_ok=True)
def font(sz):
    for p in ["/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"]:
        try: return ImageFont.truetype(p, sz)
        except Exception: pass
    return ImageFont.load_default()
jobs = [
 ("royaume-compose.png","47-royaume-3d.jpg","Royaume 3D : bâtiments et pets posés au sol"),
 ("ferme-habitats-tours.png","47-ferme-habitats-tours.jpg","Ferme, habitats élémentaires, tours"),
 ("grille-38-batiments.png","47-38-batiments.jpg","Les 38 bâtiments, chacun reconnaissable"),
 ("pets-plans-stades.png","47-pets-3d.jpg","Pets 3D : 16 plans, évolutions, shiny, vol"),
]
for name, dest, title in jobs:
    im = Image.open(src/name).convert("RGB")
    im.thumbnail((1600,1600))
    bar = Image.new("RGB",(im.width,64),(38,32,72))
    d = ImageDraw.Draw(bar); d.text((18,16),title,fill=(255,255,255),font=font(30))
    canvas = Image.new("RGB",(im.width,im.height+64),(255,255,255))
    canvas.paste(bar,(0,0)); canvas.paste(im,(0,64))
    canvas.save(out/dest,quality=88)
    print(dest, canvas.size)
