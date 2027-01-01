#!/usr/bin/env python3
"""Leaf of Legend 45: découpe les planches IA originales anime45, détoure le
fond magenta, produit des WebP RGBA bornés + village 5D + musiques OGG
originales synthétisées localement. Aucun asset copié des images de Pierre.
"""
import math, os, subprocess, wave
import numpy as np
from PIL import Image, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
GEN = os.path.abspath(os.path.join(ROOT, "..", "generated"))
OUT = os.path.join(ROOT, "app/src/main/assets/anime45")
AUDIO = os.path.join(ROOT, "app/src/main/assets/raid25/audio")
os.makedirs(OUT, exist_ok=True)
os.makedirs(AUDIO, exist_ok=True)

SHEETS = {
    "buildings": ("media-generation-original-mobile-game-asset-spr-0-bb5d2a96-fe17-4c3a-bf9a-27ce66890a3a.webp", 6, 3),
    "eggs": ("media-generation-original-mobile-game-asset-spr-0-8e818bec-510d-40b8-b247-68b85d883ba5.webp", 5, 2),
    "babies": ("media-generation-original-mobile-game-asset-spr-0-512dff8f-ef88-407b-9628-24335f74277d.webp", 4, 4),
}

def key_magenta(cell):
    a = np.asarray(cell.convert("RGB")).astype(np.float32)
    r, g, b = a[..., 0], a[..., 1], a[..., 2]
    # distance au magenta pur; alpha progressif sur les bords anti-aliasés
    d = np.sqrt((255 - r) ** 2 + g ** 2 + (255 - b) ** 2)
    alpha = np.clip((d - 42) * 255 / 130, 0, 255).astype(np.uint8)
    # despill: retire la dominante magenta des pixels semi-transparents
    out = a.astype(np.float32)
    spill = np.maximum(0, np.minimum(r, b) - g)
    k = (1 - alpha.astype(np.float32) / 255) * 0.85
    out[..., 0] -= spill * k
    out[..., 2] -= spill * k
    rgba = np.dstack([np.clip(out, 0, 255).astype(np.uint8), alpha])
    im = Image.fromarray(rgba, "RGBA")
    bbox = im.getchannel("A").point(lambda v: 255 if v > 18 else 0).getbbox()
    if bbox:
        pad = 6
        bbox = (max(0, bbox[0]-pad), max(0, bbox[1]-pad),
                min(im.width, bbox[2]+pad), min(im.height, bbox[3]+pad))
        im = im.crop(bbox)
    return im

def save_sprite(im, name, max_dim=384):
    if max(im.size) > max_dim:
        im.thumbnail((max_dim, max_dim), Image.LANCZOS)
    im.save(os.path.join(OUT, name), "WEBP", quality=88, method=6)

for kind, (fn, cols, rows) in SHEETS.items():
    sheet = Image.open(os.path.join(GEN, fn)).convert("RGB")
    cw, ch = sheet.width // cols, sheet.height // rows
    for row in range(rows):
        for col in range(cols):
            cell = sheet.crop((col*cw, row*ch, (col+1)*cw, (row+1)*ch))
            im = key_magenta(cell)
            if kind == "buildings":
                save_sprite(im, f"building{col}_t{row}.webp", 384)
            elif kind == "eggs":
                save_sprite(im, f"egg{row*cols+col:02d}.webp", 320)
            else:
                save_sprite(im, f"baby{row*cols+col:02d}.webp", 320)

village = Image.open(os.path.join(
    GEN, "media-generation-original-top-down-2d-village-e-0-a3c9b199-910a-453f-ba84-6dbf75555470.webp")).convert("RGB")
village.thumbnail((1280, 720), Image.LANCZOS)
village.save(os.path.join(OUT, "village5d.webp"), "WEBP", quality=86, method=6)

# ---- Musiques originales 45 (synthèse locale, boucles sans couture) ----
SR = 44100
NOTE = {"C":0,"C#":1,"D":2,"D#":3,"E":4,"F":5,"F#":6,"G":7,"G#":8,"A":9,"A#":10,"B":11}
def freq(name):
    midi = 12 * (int(name[-1]) + 1) + NOTE[name[:-1]]
    return 440.0 * 2 ** ((midi - 69) / 12)

def tone(buf, start, dur, f, amp, kind="pluck", pan=0.0):
    n0 = int(start * SR); n = int(dur * SR)
    if n0 >= len(buf): return
    n = min(n, len(buf) - n0)
    t = np.arange(n) / SR
    if kind == "pluck":
        sig = (np.sin(2*np.pi*f*t) + 0.45*np.sin(4*np.pi*f*t) + 0.18*np.sin(6*np.pi*f*t))
        env = np.minimum(1, t*90) * np.exp(-t*2.6)
    elif kind == "pad":
        sig = (np.sin(2*np.pi*f*t) + 0.35*np.sin(2*np.pi*f*1.005*t)
               + 0.22*np.sin(4*np.pi*f*t))
        env = np.minimum(1, t*2.2) * np.minimum(1, (dur-t)*2.2)
    elif kind == "bass":
        sig = np.sin(2*np.pi*f*t) + 0.25*np.sin(4*np.pi*f*t)
        env = np.minimum(1, t*60) * np.exp(-t*1.8)
    elif kind == "bell":
        sig = (np.sin(2*np.pi*f*t) + 0.5*np.sin(2*np.pi*f*2.76*t)
               + 0.25*np.sin(2*np.pi*f*5.4*t))
        env = np.minimum(1, t*160) * np.exp(-t*3.4)
    else:  # lead doux
        sig = np.sin(2*np.pi*f*t) + 0.28*np.sin(4*np.pi*f*t)
        env = np.minimum(1, t*24) * np.minimum(1, (dur-t)*10)
    sig = sig * env * amp
    buf[n0:n0+n, 0] += sig * (1 - max(0, pan)*0.55)
    buf[n0:n0+n, 1] += sig * (1 - max(0, -pan)*0.55)

def drums(buf, bpm, bars, energy=1.0):
    beat = 60 / bpm
    rng = np.random.default_rng(45)
    for i in range(bars * 4):
        t0 = i * beat
        if i % 4 in (0, 2):  # grosse caisse douce
            n0, n = int(t0*SR), int(0.16*SR)
            t = np.arange(n)/SR
            sig = np.sin(2*np.pi*(95-45*t)*t) * np.exp(-t*22) * 0.34*energy
            buf[n0:n0+n] += sig[:, None]
        if i % 4 in (1, 3):  # caisse claire feutrée
            n0, n = int(t0*SR), int(0.11*SR)
            t = np.arange(n)/SR
            sig = rng.standard_normal(n) * np.exp(-t*34) * 0.11*energy
            buf[n0:n0+n] += sig[:, None]
        for h in range(2):  # charleston
            n0, n = int((t0+h*beat/2)*SR), int(0.035*SR)
            t = np.arange(n)/SR
            sig = rng.standard_normal(n) * np.exp(-t*110) * 0.035*energy
            buf[n0:n0+n] += sig[:, None]

def render(name, bpm, chords, melody, bassline, energy=1.0, lead="pluck"):
    bars = len(chords)
    beat = 60 / bpm
    total = bars * 4 * beat
    buf = np.zeros((int(total*SR), 2), dtype=np.float64)
    for bar, chord in enumerate(chords):
        t0 = bar * 4 * beat
        for j, n in enumerate(chord):
            tone(buf, t0, 4*beat, freq(n), 0.075, "pad", pan=(j-1)*0.35)
            for step in range(8):  # arpège
                tone(buf, t0 + step*beat/2, beat*0.62,
                     freq(chord[(step + bar) % len(chord)]) * 2,
                     0.055, "pluck", pan=((step % 3)-1)*0.45)
        tone(buf, t0, 2*beat, freq(bassline[bar]), 0.20, "bass")
        tone(buf, t0 + 2*beat, 2*beat, freq(bassline[bar]), 0.16, "bass")
    for start_beat, note, length in melody:
        tone(buf, start_beat*beat, length*beat, freq(note), 0.16, lead,
             pan=0.12)
    drums(buf, bpm, bars, energy)
    # fondu de boucle très court + normalisation douce
    fade = int(0.012*SR)
    buf[:fade] *= np.linspace(0, 1, fade)[:, None]
    buf[-fade:] *= np.linspace(1, 0, fade)[:, None]
    peak = np.max(np.abs(buf)) or 1
    buf = np.tanh(buf / peak * 1.15) * 0.82
    wav = f"/tmp/{name}.wav"
    with wave.open(wav, "wb") as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((buf*32767).astype(np.int16).tobytes())
    out = os.path.join(AUDIO, name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", wav,
                    "-c:a", "libvorbis", "-q:a", "4", out], check=True)
    print(out, os.path.getsize(out))

# Menu 45 : nouvelle mélodie originale lumineuse en ré majeur, 112 BPM.
render("music_menu45", 112,
       [["D4","F#4","A4"],["B3","D4","F#4"],["G3","B3","D4"],["A3","C#4","E4"],
        ["D4","F#4","A4"],["F#3","A3","C#4"],["G3","B3","D4"],["A3","C#4","E4"]],
       [(0,"F#5",1),(1,"A5",1),(2,"D6",1.5),(3.5,"C#6",0.5),
        (4,"B5",1),(5,"A5",1),(6,"F#5",2),(8,"G5",1),(9,"B5",1),
        (10,"D6",1.5),(11.5,"B5",0.5),(12,"A5",1),(13,"C#6",1),
        (14,"E6",2),(16,"D6",1),(17,"F#6",1),(18,"A5",1),(19,"F#5",1),
        (20,"E5",1),(21,"F#5",1),(22,"C#6",2),(24,"B5",1),(25,"D6",1),
        (26,"G5",2),(28,"A5",1),(29,"C#6",1),(30,"D6",2)],
       ["D2","B1","G2","A2","D2","F#2","G2","A2"], energy=0.75, lead="bell")
# Raid 45 : nouvelle mélodie originale tendue en ré mineur, 132 BPM.
render("music_raid45", 132,
       [["D4","F4","A4"],["D4","F4","A4"],["A#3","D4","F4"],["C4","E4","G4"],
        ["D4","F4","A4"],["G3","A#3","D4"],["A3","C#4","E4"],["A3","C#4","E4"]],
       [(0,"D5",0.5),(0.5,"F5",0.5),(1,"A5",1),(2,"G5",0.5),(2.5,"F5",0.5),
        (3,"E5",1),(4,"D5",0.5),(4.5,"C5",0.5),(5,"D5",1),(6,"F5",1),
        (7,"E5",1),(8,"A#4",1),(9,"D5",1),(10,"F5",1),(11,"E5",1),
        (12,"C5",0.5),(12.5,"E5",0.5),(13,"G5",1),(14,"F5",1),(15,"E5",1),
        (16,"D5",0.5),(16.5,"F5",0.5),(17,"A5",1),(18,"D6",1),(19,"C6",1),
        (20,"A#5",1),(21,"A5",1),(22,"G5",1),(23,"F5",1),
        (24,"E5",0.5),(24.5,"C#5",0.5),(25,"E5",1),(26,"A5",2),
        (28,"G5",1),(29,"F5",1),(30,"E5",1),(31,"C#5",1)],
       ["D2","D2","A#1","C2","D2","G2","A1","A1"], energy=1.15, lead="lead")

total = 0
for fn in sorted(os.listdir(OUT)):
    size = os.path.getsize(os.path.join(OUT, fn)); total += size
    print(fn, size)
print("anime45 total", total)
