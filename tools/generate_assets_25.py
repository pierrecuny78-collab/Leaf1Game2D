#!/usr/bin/env python3
"""Leaf of Legend 25.0 - pack d'assets raid25 (images HD + audio original).

Genere, sans toucher au code Java/C++, sous
  project/app/src/main/assets/raid25/
    biomes/    4 fonds de raid 2048x1152 (planche artworks25 3608..., grille 2x2)
    cards/     16 cartes raid 1024x1024 detourees (planche ebb5..., grille 4x4)
    buildings/ 12 batiments 1024x1024 detoures (planche f9e7..., grille 4x3)
    effects/   16 effets 1024x1024 alpha-luminance (planche e15e..., grille 4x4)
    pets_hd/   32 pets 1024x1024 detoures (planches artworks24+24b, 2x2 chacune,
               meme numerotation pet00..pet31 que assets/art/pets24)
    audio/     4 musiques originales synthetisees, boucles parfaites, WAV stereo
    sfx/       8 bruitages originaux synthetises, WAV stereo
    manifest.json  tailles, dimensions/durees, usages, ordre de chargement

Objectif de poids : raid25 ~68-76 Mo avant zip APK (APK actuelle ~25 Mo,
cible ~100 Mo) par des contenus reellement affichables/jouables, fichiers
separes pour un chargement progressif ecran par ecran (jamais tout en RAM :
un 1024x1024 RGBA decode = 4 Mo).

Detourage : les planches sources sont sur fond noir. Pour pets/cartes/
batiments, le fond est le noir *connecte aux bords* (composantes connexes),
donc les parties sombres internes du sujet restent opaques. Pour les effets
(glows), alpha = luminance : le noir devient transparent, ideal en additif.

Musiques : compositions originales synthetisees en numpy (aucun sample
externe), reverb par convolution, queue repliee sur le debut => boucle
sans clic ni fondu. Graines fixes : sortie reproductible a l'octet pres
pour l'audio, et deterministe pour les images (memes parametres WebP).

Dependances : Pillow, numpy, scipy (ndimage.label, signal.lfilter).
Usage : python3 project/tools/generate_assets_25.py [--root CHEMIN]
  --root = dossier leaf-of-legend-25 (defaut : deduit de l'emplacement du script)
"""
import argparse
import json
import math
import wave
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter
from scipy import ndimage, signal

# ---------------------------------------------------------------- reglages
# Qualites WebP (haute qualite ; reglees pour viser raid25 ~68-76 Mo au total
# avec ~40 Mo d'audio WAV non compresse).
QUALITY = {"biomes": 95, "cards": 95, "buildings": 95, "effects": 95, "pets_hd": 95}
WEBP_METHOD = 4          # 6 = trop lent pour un gain faible
CANVAS = 1024            # cartes / batiments / effets / pets HD
MARGIN = 28              # marge de cadrage apres detourage (px sur 1024)
SR = 44100               # frequence audio

BIOME_NAMES = ["biome_void", "biome_magma", "biome_abyss", "biome_celestial"]
CARD_NAMES = [
    "card_01_demon_knight", "card_02_phoenix_warrior", "card_03_crystal_golems",
    "card_04_lightning_wolves", "card_05_void_dragon", "card_06_gear_knight",
    "card_07_magma_cannon_beast", "card_08_winged_castle", "card_09_meteor",
    "card_10_crystal_cluster", "card_11_leaf_spirit", "card_12_lightning_storm",
    "card_13_ice_aegis", "card_14_carnivorous_plant", "card_15_black_hole",
    "card_16_golden_phoenix",
]
BUILDING_NAMES = [
    "building_01_void_castle", "building_02_void_gate", "building_03_arcane_tower",
    "building_04_magma_cannon", "building_05_ice_castle", "building_06_treasure_vault",
    "building_07_crystal_mine", "building_08_arena_altar", "building_09_portal_shrine",
    "building_10_dragon_nest", "building_11_alchemy_lab", "building_12_forge_workshop",
]
EFFECT_NAMES = [
    "effect_01_fire_burst", "effect_02_lightning_strike", "effect_03_ice_crystals",
    "effect_04_nature_heal", "effect_05_shield_dome", "effect_06_poison_vortex",
    "effect_07_void_vortex", "effect_08_galaxy_vortex", "effect_09_treasure_burst",
    "effect_10_crystal_burst", "effect_11_egg_hatch", "effect_12_crown_glory",
    "effect_13_shadow_smoke", "effect_14_fire_projectile", "effect_15_energy_beam",
    "effect_16_magic_circle",
]

USAGE = {
    "biomes": "Fond plein ecran du raid (un biome par raid), a charger a l'entree du raid",
    "cards": "Art de carte raid affichee en grand (main, pioche, detail), detouree sur fond de biome",
    "buildings": "Batiment du royaume / cible de raid pose sur la carte, detoure",
    "effects": "Sprite d'effet de combat en blending additif (alpha = luminance)",
    "pets_hd": "Portrait HD du pet (detail, evolution, trade), meme numero que pets24",
    "audio": "Musique de fond en boucle parfaite (MediaPlayer/SoundPool en streaming)",
    "sfx": "Bruitage ponctuel de combat/interface (SoundPool)",
}


# ------------------------------------------------------------------- images
def find_one(folder: Path, prefix: str) -> Path:
    hits = sorted(folder.glob(f"*{prefix}*.webp"))
    if len(hits) != 1:
        raise SystemExit(f"Source *{prefix}*.webp dans {folder} : {len(hits)} trouvee(s)")
    return hits[0]


def cells(sheet: Image.Image, cols: int, rows: int):
    """Decoupe une planche en grille reguliere, ordre ligne par ligne."""
    w, h = sheet.size
    cw, ch = w // cols, h // rows
    for r in range(rows):
        for c in range(cols):
            yield sheet.crop((c * cw, r * ch, (c + 1) * cw, (r + 1) * ch))


def cutout_black(cell: Image.Image) -> Image.Image:
    """Detoure un sujet sur fond noir : transparent = noir connecte aux bords.

    Les zones sombres enfermees dans le sujet (armure noire, ombres) restent
    opaques, contrairement a un simple seuil de luminance.
    """
    rgb = np.asarray(cell.convert("RGB")).astype(np.int16)
    dark = rgb.max(axis=2) <= 26
    labels, _ = ndimage.label(dark)
    border = np.unique(np.concatenate(
        [labels[0, :], labels[-1, :], labels[:, 0], labels[:, -1]]))
    background = np.isin(labels, border[border != 0])
    alpha = np.where(background, 0, 255).astype(np.uint8)
    # Adoucit le bord d'1 px et decontamine le halo noir des pixels partiels.
    alpha_img = Image.fromarray(alpha).filter(ImageFilter.GaussianBlur(0.8))
    out = np.dstack([rgb.astype(np.uint8), np.asarray(alpha_img)])
    return Image.fromarray(out, "RGBA")


def alpha_luminance(cell: Image.Image) -> Image.Image:
    """Alpha = luminance max : pour les glows/effets sur noir (additif)."""
    rgb = np.asarray(cell.convert("RGB")).astype(np.float32)
    alpha = np.clip((rgb.max(axis=2) - 6) / 40.0, 0, 1) * 255
    return Image.fromarray(np.dstack([rgb, alpha]).astype(np.uint8), "RGBA")


def frame_square(img: Image.Image, size: int = CANVAS, margin: int = MARGIN) -> Image.Image:
    """Cadrage propre : recadre sur le sujet (alpha>40), recentre sur un
    carre `size` avec marge uniforme. Les cartes plein cadre restent pleines."""
    alpha = np.asarray(img)[:, :, 3]
    ys, xs = np.where(alpha > 40)
    if len(xs) == 0:
        return img.resize((size, size), Image.LANCZOS)
    box = (xs.min(), ys.min(), xs.max() + 1, ys.max() + 1)
    subject = img.crop(box)
    avail = size - 2 * margin
    scale = min(avail / subject.width, avail / subject.height)
    # Ne jamais reduire un sujet deja plein cadre au-dela de la marge pres :
    # si le sujet remplit la cellule, on le garde plein cadre (carte scene).
    if box[2] - box[0] >= img.width * 0.98 and box[3] - box[1] >= img.height * 0.98:
        return img.resize((size, size), Image.LANCZOS)
    new = (max(1, round(subject.width * scale)), max(1, round(subject.height * scale)))
    subject = subject.resize(new, Image.LANCZOS)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    canvas.alpha_composite(subject, ((size - new[0]) // 2, (size - new[1]) // 2))
    return canvas


def sharpen(img: Image.Image, percent: int) -> Image.Image:
    return img.filter(ImageFilter.UnsharpMask(radius=2, percent=percent, threshold=2))


def save_webp(img: Image.Image, path: Path, quality: int) -> dict:
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path, "WEBP", quality=quality, method=WEBP_METHOD)
    entry = {"path": None, "bytes": path.stat().st_size,
             "width": img.width, "height": img.height, "mode": img.mode}
    if img.mode == "RGBA":
        alpha = np.asarray(img)[:, :, 3]
        entry["alpha"] = {"min": int(alpha.min()), "max": int(alpha.max()),
                          "transparent_pct": round(float((alpha < 16).mean()) * 100, 1),
                          "opaque_pct": round(float((alpha > 240).mean()) * 100, 1)}
    return entry


def build_images(root: Path, out: Path) -> list:
    entries = []
    art25 = root / "artworks25"

    def add(category, name, img, source):
        path = out / category / f"{name}.webp"
        e = save_webp(img, path, QUALITY[category])
        e.update(path=f"{category}/{name}.webp", category=category,
                 usage=USAGE[category], source=source)
        entries.append(e)

    # Biomes 2x2 (cellule 1024x576) -> fond 2048x1152
    src = find_one(art25, "3608")
    sheet = Image.open(src).convert("RGB")
    assert sheet.size == (2048, 1152), sheet.size
    for name, cell in zip(BIOME_NAMES, cells(sheet, 2, 2)):
        add("biomes", name, sharpen(cell.resize((2048, 1152), Image.LANCZOS), 55),
            f"artworks25/{src.name} (grille 2x2)")

    # Cartes raid 4x4 (cellule 512) -> 1024 detourees/cadrees
    src = find_one(art25, "ebb5")
    sheet = Image.open(src).convert("RGB")
    assert sheet.size == (2048, 2048), sheet.size
    for name, cell in zip(CARD_NAMES, cells(sheet, 4, 4)):
        add("cards", name, sharpen(frame_square(cutout_black(cell)), 45),
            f"artworks25/{src.name} (grille 4x4)")

    # Batiments 4x3 (cellule 512) -> 1024 detoures/cadres
    src = find_one(art25, "f9e7")
    sheet = Image.open(src).convert("RGB")
    assert sheet.size == (2048, 1536), sheet.size
    for name, cell in zip(BUILDING_NAMES, cells(sheet, 4, 3)):
        add("buildings", name, sharpen(frame_square(cutout_black(cell)), 45),
            f"artworks25/{src.name} (grille 4x3)")

    # Effets 4x4 (cellule 512) -> 1024 alpha-luminance, pas de recadrage
    # (la position du glow dans la cellule fait partie de l'effet).
    src = find_one(art25, "e15e")
    sheet = Image.open(src).convert("RGB")
    assert sheet.size == (2048, 2048), sheet.size
    for name, cell in zip(EFFECT_NAMES, cells(sheet, 4, 4)):
        img = alpha_luminance(cell).resize((CANVAS, CANVAS), Image.LANCZOS)
        add("effects", name, img, f"artworks25/{src.name} (grille 4x4)")

    # Pets HD : 8 planches 2048 (artworks24 puis artworks24b, triees),
    # grille 2x2 -> cellule native 1024, meme ordre que pets24 (verifie
    # par correspondance d'image : pet00..pet31 sequentiels).
    sheets = sorted((root / "artworks24").glob("*.webp")) + \
        sorted((root / "artworks24b").glob("*.webp"))
    assert len(sheets) == 8, [s.name for s in sheets]
    idx = 0
    for sheet_path in sheets:
        sheet = Image.open(sheet_path).convert("RGB")
        assert sheet.size == (2048, 2048), sheet.size
        for cell in cells(sheet, 2, 2):
            img = sharpen(frame_square(cutout_black(cell), margin=20), 35)
            add("pets_hd", f"pet{idx:02d}", img,
                f"{sheet_path.parent.name}/{sheet_path.name} (grille 2x2)")
            idx += 1
    assert idx == 32
    return entries


# -------------------------------------------------------------------- audio
def freq(midi: float) -> float:
    return 440.0 * 2 ** ((midi - 69) / 12)


def env_adsr(n, attack, decay, sustain, release, sr=SR):
    e = np.full(n, sustain, dtype=np.float64)
    a, d, r = int(attack * sr), int(decay * sr), int(release * sr)
    if a > 0:
        e[:a] = np.linspace(0, 1, a) ** 1.5
    if d > 0 and a < n:
        seg = min(d, n - a)
        e[a:a + seg] = np.linspace(1, sustain, seg)
    if r > 0 and r < n:
        e[-r:] *= np.linspace(1, 0, r) ** 1.5
    return e


def lowpass(x, cutoff, sr=SR):
    alpha = 1 - math.exp(-2 * math.pi * cutoff / sr)
    return signal.lfilter([alpha], [1, -(1 - alpha)], x)


def highpass(x, cutoff, sr=SR):
    return x - lowpass(x, cutoff, sr)


class Mixer:
    """Buffer stereo + queue : les queues (notes, reverb) sont repliees sur
    le debut au rendu, ce qui rend la boucle musicalement parfaite."""

    def __init__(self, seconds, tail=4.0, seed=25):
        self.loop_n = int(round(seconds * SR))
        self.buf = np.zeros((self.loop_n + int(tail * SR), 2))
        self.rng = np.random.default_rng(seed)

    def add(self, mono, start_s, pan=0.0, gain=1.0):
        start = int(round(start_s * SR))
        end = min(start + len(mono), len(self.buf))
        if end <= start:
            return
        seg = mono[:end - start] * gain
        left = math.cos((pan + 1) * math.pi / 4)
        right = math.sin((pan + 1) * math.pi / 4)
        self.buf[start:end, 0] += seg * left
        self.buf[start:end, 1] += seg * right
        # Largeur stereo : micro-retard de 0,35 ms sur le canal oppose.
        delay = int(0.00035 * SR)
        if pan < -0.05 and end + delay <= len(self.buf):
            self.buf[start + delay:end + delay, 1] += seg * right * 0.6
        elif pan > 0.05 and end + delay <= len(self.buf):
            self.buf[start + delay:end + delay, 0] += seg * left * 0.6

    def reverb(self, wet=0.25, decay_s=1.9, seed=7):
        rng = np.random.default_rng(seed)
        n = int(decay_s * SR)
        t = np.arange(n) / SR
        out = np.zeros_like(self.buf)
        for ch in range(2):
            ir = rng.standard_normal(n) * np.exp(-3.2 * t / decay_s)
            ir = lowpass(ir, 4200)
            ir /= np.sqrt(np.sum(ir ** 2)) + 1e-9
            conv = signal.fftconvolve(self.buf[:, ch], ir)[:len(self.buf)]
            out[:, ch] = self.buf[:, ch] * (1 - wet * 0.5) + conv * wet
        self.buf = out

    def render_loop(self, peak=0.88):
        out = self.buf[:self.loop_n].copy()
        tail = self.buf[self.loop_n:]
        for i in range(0, len(tail), self.loop_n):   # repli modulo boucle
            seg = tail[i:i + self.loop_n]
            out[:len(seg)] += seg
        return master(out, peak)

    def render_oneshot(self, peak=0.9):
        out = self.buf[:self.loop_n].copy()
        fade = int(0.006 * SR)
        out[:fade] *= np.linspace(0, 1, fade)[:, None]
        out[-fade:] *= np.linspace(1, 0, fade)[:, None]
        return master(out, peak)


def master(x, peak):
    x = np.tanh(x * 1.15) / np.tanh(1.15)          # saturation douce
    m = np.max(np.abs(x)) + 1e-9
    return x * (peak / m)


def write_wav(path: Path, stereo: np.ndarray):
    path.parent.mkdir(parents=True, exist_ok=True)
    pcm = np.clip(stereo, -1, 1)
    pcm = (pcm * 32767).astype("<i2")
    with wave.open(str(path), "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    return len(stereo) / SR


# --- instruments (synthese additive originale, aucun sample) ---------------
def tone(midi, dur, kind="pluck", vel=1.0):
    n = max(1, int(dur * SR))
    t = np.arange(n) / SR
    f = freq(midi)
    if kind == "pluck":      # corde pincee / harpe
        y = sum(a * np.sin(2 * np.pi * f * k * t) * np.exp(-t * (2.2 + 1.6 * k))
                for k, a in [(1, 1), (2, .45), (3, .22), (4, .1), (5, .05)])
        y *= env_adsr(n, .004, .05, .85, min(.25, dur * .4))
    elif kind == "pad":      # nappe chaude, 2 voix desaccordees
        y = np.zeros(n)
        for det in (-4, 4):
            fd = f * 2 ** (det / 1200)
            vib = 1 + 0.0018 * np.sin(2 * np.pi * 4.6 * t)
            y += np.sin(2 * np.pi * fd * vib * t) + .28 * np.sin(4 * np.pi * fd * t) \
                + .1 * np.sin(6 * np.pi * fd * t)
        y = lowpass(y, 2400) * env_adsr(n, min(.7, dur * .3), .2, .8, min(.8, dur * .35))
    elif kind == "bass":
        y = np.sin(2 * np.pi * f * t) + .38 * np.sin(4 * np.pi * f * t) \
            + .12 * np.sin(6 * np.pi * f * t)
        y *= env_adsr(n, .006, .09, .72, min(.18, dur * .4))
    elif kind == "strings":  # cordes staccato (dent de scie filtree)
        y = sum(np.sin(2 * np.pi * f * k * t) / k for k in range(1, 14))
        y = lowpass(y, 3100) * env_adsr(n, .012, .08, .55, min(.16, dur * .45))
    elif kind == "brass":
        y = sum(np.sin(2 * np.pi * f * k * t) / k ** 0.85 for k in range(1, 11))
        y = lowpass(y, 2600) * env_adsr(n, min(.09, dur * .3), .1, .8, min(.22, dur * .4))
    elif kind == "flute":
        vib = 1 + 0.004 * np.sin(2 * np.pi * 5.2 * t) * np.minimum(1, t * 2)
        y = np.sin(2 * np.pi * f * vib * t) + .16 * np.sin(4 * np.pi * f * t)
        y *= env_adsr(n, .05, .08, .85, min(.2, dur * .35))
    elif kind == "bell":
        y = sum(a * np.sin(2 * np.pi * f * k * t) * np.exp(-t * d)
                for k, a, d in [(1, 1, 2.4), (2.76, .5, 3.6), (5.4, .22, 5.5), (8.9, .08, 8)])
        y *= env_adsr(n, .002, .02, 1.0, min(.3, dur * .3))
    elif kind == "choir":
        y = np.zeros(n)
        for det in (-7, 0, 7):
            fd = f * 2 ** (det / 1200)
            y += np.sin(2 * np.pi * fd * t) + .42 * np.sin(4 * np.pi * fd * t) \
                + .2 * np.sin(6 * np.pi * fd * t) + .07 * np.sin(8 * np.pi * fd * t)
        y = lowpass(y, 1800) * env_adsr(n, min(.5, dur * .3), .2, .85, min(.6, dur * .35))
    else:
        raise ValueError(kind)
    if kind in ("snare", "hat", "shaker", "crash"):
        y = lowpass(y, 15000)   # evite les transitoires trop agressifs
    return y * vel


def drum(kind, rng, vel=1.0):
    if kind == "kick":
        dur, t = .32, np.arange(int(.32 * SR)) / SR
        f = 130 * np.exp(-t * 16) + 42
        y = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 11)
    elif kind == "timpani":
        dur, t = .9, np.arange(int(.9 * SR)) / SR
        f = 96 * np.exp(-t * 3) + 58
        y = (np.sin(2 * np.pi * np.cumsum(f) / SR)
             + .3 * np.sin(4 * np.pi * np.cumsum(f) / SR)) * np.exp(-t * 4.2)
        y += lowpass(rng.standard_normal(len(t)), 700) * np.exp(-t * 22) * .5
    elif kind == "snare":
        t = np.arange(int(.22 * SR)) / SR
        y = highpass(rng.standard_normal(len(t)), 1500) * np.exp(-t * 26) * .8
        y += np.sin(2 * np.pi * 190 * t) * np.exp(-t * 34) * .5
    elif kind == "hat":
        t = np.arange(int(.07 * SR)) / SR
        y = highpass(rng.standard_normal(len(t)), 7500) * np.exp(-t * 70)
    elif kind == "shaker":
        t = np.arange(int(.16 * SR)) / SR
        y = highpass(rng.standard_normal(len(t)), 5200) * np.sin(np.pi * t / .16) ** 2
    elif kind == "crash":
        t = np.arange(int(1.6 * SR)) / SR
        y = highpass(rng.standard_normal(len(t)), 4800) * np.exp(-t * 3.4)
    else:
        raise ValueError(kind)
    if kind in ("snare", "hat", "shaker", "crash"):
        y = lowpass(y, 15000)   # evite les transitoires trop agressifs
    return y * vel


# --- compositions originales -------------------------------------------------
# Accord = (basse midi, [notes d'accord midi]). Melodies = motifs originaux
# (mesure dans le cycle, temps, midi, duree en temps), repetes sur le cycle.
def compose(bpm, bars, progression, *, pad="pad", arp_kind="pluck", arp_steps=8,
            bass_pattern="half", drums=None, melody=None, melody_kind="flute",
            stabs=False, seed=25, wet=0.24, arp_gain=.30, pad_gain=.20):
    beat = 60 / bpm
    bar_s = 4 * beat
    total = bars * bar_s
    mx = Mixer(total, seed=seed)
    rng = mx.rng
    for bar in range(bars):
        root, chord = progression[bar % len(progression)]
        t0 = bar * bar_s
        for i, note in enumerate(chord):
            mx.add(tone(note, bar_s + .4, pad, .8), t0,
                   pan=-.45 + .9 * i / max(1, len(chord) - 1), gain=pad_gain)
        if bass_pattern == "half":
            for b in (0, 2):
                mx.add(tone(root, beat * 1.9, "bass", .9), t0 + b * beat, gain=.5)
        elif bass_pattern == "pulse8":
            for s in range(8):
                mx.add(tone(root + (12 if s % 4 == 3 else 0), beat * .48, "bass", .85),
                       t0 + s * beat / 2, gain=.46)
        elif bass_pattern == "pulse16":
            for s in range(16):
                mx.add(tone(root, beat * .24, "bass", .7), t0 + s * beat / 4, gain=.34)
        # Arpege : montee/descente sur les notes d'accord + octave.
        seq = chord + [chord[-1] + 12] + list(reversed(chord[1:]))
        for s in range(arp_steps):
            note = seq[s % len(seq)] + 12
            mx.add(tone(note, beat * (4 / arp_steps) * 1.7, arp_kind, .8),
                   t0 + s * bar_s / arp_steps, pan=.55 if s % 2 else -.55, gain=arp_gain)
        if stabs:
            for s in range(8):
                for note in chord:
                    mx.add(tone(note + 12, beat * .42, "strings", .55),
                           t0 + s * beat / 2, pan=-.2, gain=.13)
        if drums == "light":
            for b in range(4):
                mx.add(drum("shaker", rng, .16), t0 + b * beat, pan=.3)
                mx.add(drum("hat", rng, .10), t0 + (b + .5) * beat, pan=-.3)
            mx.add(drum("kick", rng, .35), t0)
        elif drums in ("drive", "boss"):
            heavy = drums == "boss"
            for b in range(4):
                mx.add(drum("kick", rng, 1.0 if heavy else .9), t0 + b * beat, gain=.85)
                mx.add(drum("hat", rng, .30), t0 + (b + .5) * beat, pan=.25)
            for b in (1, 3):
                mx.add(drum("snare", rng, .8), t0 + b * beat, gain=.55)
            if heavy:
                mx.add(drum("timpani", rng, .9), t0, gain=.6)
                if bar % 4 == 3:
                    for s in range(8):
                        mx.add(drum("timpani", rng, .35 + .07 * s),
                               t0 + 2 * beat + s * beat / 4, gain=.4)
                    mx.add(drum("crash", rng, .5), t0 + 4 * beat if bar + 1 < bars else t0,
                           gain=.35)
    if melody:
        cycle = len(progression)
        for start_bar in range(0, bars, cycle):
            for (mbar, mbeat, note, dur) in melody:
                if start_bar + mbar < bars:
                    mx.add(tone(note, dur * beat * 1.15, melody_kind, .9),
                           (start_bar + mbar) * bar_s + mbeat * beat, pan=.08, gain=.42)
    mx.reverb(wet=wet, seed=seed + 1)
    return mx.render_loop(), total


def build_music(out: Path) -> list:
    specs = []
    # Menu : la mineur apaisé, harpe + nappe + flute, 16 mesures a 72 BPM.
    prog = [(45, [57, 60, 64]), (41, [53, 57, 60]), (48, [55, 60, 64]), (43, [55, 59, 62])]
    melody = [(0, 0, 76, 1.5), (0, 2, 72, 1), (0, 3, 74, 1), (1, 0, 72, 2),
              (1, 2.5, 69, 1.5), (2, 0, 76, 1), (2, 1, 79, 1.5), (2, 3, 76, 1),
              (3, 0, 74, 1), (3, 1, 71, 1), (3, 2, 72, 2)]
    specs.append(("music_menu", "Menu principal, boucle calme",
                  compose(72, 16, prog, melody=melody, seed=101, wet=.30)))
    # Royaume : do majeur lumineux, 20 mesures a 84 BPM, percussion legere.
    prog = [(48, [60, 64, 67]), (43, [59, 62, 67]), (45, [57, 60, 64]), (41, [57, 60, 65])]
    melody = [(0, 0, 72, 1), (0, 1, 76, 1), (0, 2, 79, 1.5), (0, 3.5, 76, .5),
              (1, 0, 74, 1), (1, 1, 79, 1), (1, 2, 74, 2), (2, 0, 76, 1),
              (2, 1, 72, 1), (2, 2, 69, 2), (3, 0, 72, 1), (3, 1, 77, 1.5), (3, 3, 76, 1)]
    specs.append(("music_royaume", "Royaume / carte, boucle lumineuse",
                  compose(84, 20, prog, drums="light", melody=melody, seed=202, wet=.26)))
    # Raid : re mineur moteur, 32 mesures a 128 BPM (60 s), basse pulse + cordes.
    prog = [(38, [50, 53, 57]), (38, [50, 53, 57]), (46, [58, 62, 65]), (45, [57, 61, 64])]
    melody = [(0, 0, 74, .5), (0, .5, 74, .5), (0, 1, 77, 1), (0, 2, 74, .5), (0, 3, 72, 1),
              (1, 0, 74, .5), (1, 1, 81, 1), (1, 2, 79, .5), (1, 2.5, 77, .5), (1, 3, 74, 1),
              (2, 0, 77, 1), (2, 1, 74, 1), (2, 2, 70, 1), (2, 3, 74, 1),
              (3, 0, 76, 1.5), (3, 2, 73, .5), (3, 2.5, 76, .5), (3, 3, 81, 1)]
    specs.append(("music_raid", "Raid / combat, boucle rythmee",
                  compose(128, 32, prog, arp_steps=16, bass_pattern="pulse8",
                          drums="drive", melody=melody, melody_kind="strings",
                          stabs=True, seed=303, wet=.18, arp_gain=.16, pad_gain=.13)))
    # Boss : mi phrygien, 32 mesures a 140 BPM (54,9 s), cuivres/choeur/timbales.
    prog = [(40, [52, 55, 59]), (41, [53, 57, 60]), (40, [52, 55, 59]), (47, [59, 63, 66])]
    melody = [(0, 0, 76, 1), (0, 1, 75, .5), (0, 1.5, 76, .5), (0, 2, 79, 1), (0, 3, 76, 1),
              (1, 0, 77, 1.5), (1, 2, 76, .5), (1, 2.5, 72, .5), (1, 3, 77, 1),
              (2, 0, 76, 1), (2, 1, 79, 1), (2, 2, 83, 1.5), (2, 3.5, 79, .5),
              (3, 0, 78, 1), (3, 1, 75, 1), (3, 2, 71, 2)]
    specs.append(("music_boss", "Boss de raid, boucle tendue",
                  compose(140, 32, prog, pad="choir", arp_steps=16,
                          bass_pattern="pulse16", drums="boss", melody=melody,
                          melody_kind="brass", stabs=True, seed=404, wet=.22,
                          arp_gain=.13, pad_gain=.16)))
    entries = []
    for name, label, (audio, seconds) in specs:
        path = out / "audio" / f"{name}.wav"
        dur = write_wav(path, audio)
        entries.append({"path": f"audio/{name}.wav", "category": "audio",
                        "bytes": path.stat().st_size, "duration_s": round(dur, 3),
                        "sample_rate": SR, "channels": 2, "loop": True,
                        "usage": f"{USAGE['audio']} - {label}",
                        "source": "synthese originale generate_assets_25.py"})
    return entries


# --- bruitages originaux -----------------------------------------------------
def sweep(f0, f1, dur, kind="sine"):
    t = np.arange(int(dur * SR)) / SR
    f = f0 * (f1 / f0) ** (t / dur)
    phase = 2 * np.pi * np.cumsum(f) / SR
    if kind == "saw":
        return sum(np.sin(phase * k) / k for k in range(1, 8))
    return np.sin(phase)


def noise_burst(rng, dur, cutoff, decay, high=False):
    t = np.arange(int(dur * SR)) / SR
    y = rng.standard_normal(len(t))
    y = lowpass(highpass(y, cutoff), 15000) if high else lowpass(y, cutoff)
    return y * np.exp(-t * decay) / (np.max(np.abs(y)) + 1e-9)


def build_sfx(out: Path) -> list:
    rng = np.random.default_rng(2500)
    made = {}

    mx = Mixer(1.2, tail=1.0, seed=11)                       # deploy
    mx.add(noise_burst(rng, .55, 900, 5.5), 0, pan=-.3, gain=.5)
    mx.add(sweep(700, 180, .5) * np.exp(-np.arange(int(.5 * SR)) / SR * 6), .05, gain=.35)
    mx.add(drum("kick", rng, 1.0), .42, gain=.9)
    for i, n in enumerate([88, 93, 100]):
        mx.add(tone(n, .5, "bell", .7), .5 + i * .09, pan=.35, gain=.3)
    mx.reverb(wet=.18, decay_s=1.0, seed=12)
    made["sfx_deploy"] = (mx.render_oneshot(), "Deploiement d'une unite/carte sur le terrain")

    mx = Mixer(0.7, tail=.6, seed=21)                        # projectile
    mx.add(sweep(1500, 320, .42, "saw") * np.linspace(1, .2, int(.42 * SR)), 0, gain=.32)
    mx.add(noise_burst(rng, .4, 2600, 9, high=True), 0, pan=.25, gain=.4)
    mx.add(tone(96, .3, "bell", .5), .02, pan=-.2, gain=.18)
    mx.reverb(wet=.12, decay_s=.7, seed=22)
    made["sfx_projectile"] = (mx.render_oneshot(), "Tir / projectile magique en vol")

    mx = Mixer(2.2, tail=1.2, seed=31)                       # explosion
    mx.add(noise_burst(rng, 1.9, 420, 2.6), 0, gain=1.0)
    mx.add(noise_burst(rng, .8, 1800, 7, high=True), 0, pan=.2, gain=.55)
    mx.add(sweep(150, 34, 1.4) * np.exp(-np.arange(int(1.4 * SR)) / SR * 3.2), 0, gain=.95)
    for i in range(14):                                      # crepitements
        mx.add(noise_burst(rng, .06, 3000, 40, high=True),
               .12 + rng.random() * 1.1, pan=float(rng.uniform(-.7, .7)), gain=.22)
    mx.reverb(wet=.2, decay_s=1.4, seed=32)
    made["sfx_explosion"] = (mx.render_oneshot(), "Explosion / impact de zone")

    mx = Mixer(1.6, tail=1.0, seed=41)                       # loot
    for i, n in enumerate([88, 91, 95, 100, 103, 107]):
        mx.add(tone(n, .7, "bell", .85), i * .11, pan=-.4 + .16 * i, gain=.34)
    mx.add(noise_burst(rng, .9, 8000, 4.5, high=True), .15, gain=.12)
    mx.reverb(wet=.22, decay_s=1.1, seed=42)
    made["sfx_loot"] = (mx.render_oneshot(), "Butin / coffre / recompense")

    mx = Mixer(3.5, tail=1.4, seed=51)                       # victory
    for i, (n, at) in enumerate([(72, 0), (76, .22), (79, .44), (84, .66)]):
        mx.add(tone(n, 1.1, "brass", .9), at, pan=-.15, gain=.4)
        mx.add(tone(n - 12, 1.1, "strings", .7), at, pan=.2, gain=.25)
    for n in [60, 64, 67, 72, 76]:
        mx.add(tone(n, 2.2, "brass", .8), .95, pan=-.3 + .15 * (n % 5), gain=.3)
    mx.add(drum("timpani", rng, 1.0), .95, gain=.7)
    mx.add(drum("crash", rng, .6), .95, gain=.35)
    for i, n in enumerate([84, 88, 91, 96]):
        mx.add(tone(n, 1.2, "bell", .7), 1.15 + i * .16, pan=.4, gain=.22)
    mx.reverb(wet=.26, decay_s=1.8, seed=52)
    made["sfx_victory"] = (mx.render_oneshot(), "Victoire de raid / niveau termine")

    mx = Mixer(3.0, tail=1.2, seed=61)                       # defeat
    for i, n in enumerate([69, 65, 62, 57]):
        mx.add(tone(n, 1.0, "brass", .85), i * .42, pan=.1, gain=.38)
        mx.add(tone(n - 12, 1.2, "pad", .8), i * .42, gain=.3)
    mx.add(sweep(110, 38, 1.8) * np.exp(-np.arange(int(1.8 * SR)) / SR * 2.4), 1.25, gain=.6)
    mx.add(drum("timpani", rng, .9), 1.25, gain=.65)
    mx.reverb(wet=.28, decay_s=1.8, seed=62)
    made["sfx_defeat"] = (mx.render_oneshot(), "Defaite / raid echoue")

    mx = Mixer(2.8, tail=1.2, seed=71)                       # ultimate
    t = np.arange(int(1.5 * SR)) / SR
    mx.add(sweep(160, 1400, 1.5, "saw") * (t / 1.5) ** 2, 0, gain=.22)
    mx.add(noise_burst(rng, 1.5, 5000, -1.2, high=True) * (t / 1.5) ** 2, 0, gain=.3)
    mx.add(noise_burst(rng, 1.1, 500, 3.4), 1.5, gain=.95)
    mx.add(sweep(170, 36, 1.1) * np.exp(-np.arange(int(1.1 * SR)) / SR * 3.6), 1.5, gain=.9)
    for n in [57, 64, 69, 76, 81]:
        mx.add(tone(n, 1.15, "brass", .85), 1.5, pan=-.3 + .15 * (n % 5), gain=.3)
    mx.add(drum("crash", rng, .7), 1.5, gain=.4)
    mx.reverb(wet=.24, decay_s=1.6, seed=72)
    made["sfx_ultimate"] = (mx.render_oneshot(), "Capacite ultime (montee puis impact)")

    mx = Mixer(1.0, tail=.8, seed=81)                        # tower
    mx.add(noise_burst(rng, .18, 2200, 16, high=True), 0, gain=.7)
    t = np.arange(int(.55 * SR)) / SR
    clank = sum(a * np.sin(2 * np.pi * f * t) * np.exp(-t * d)
                for f, a, d in [(620, .6, 14), (1244, .4, 18), (2077, .25, 24), (3310, .12, 30)])
    mx.add(clank, .01, pan=.2, gain=.5)
    mx.add(sweep(300, 90, .3) * np.exp(-np.arange(int(.3 * SR)) / SR * 10), .02, gain=.55)
    mx.reverb(wet=.14, decay_s=.8, seed=82)
    made["sfx_tower"] = (mx.render_oneshot(), "Tir de tour defensive")

    entries = []
    for name, (audio, label) in made.items():
        path = out / "sfx" / f"{name}.wav"
        dur = write_wav(path, audio)
        entries.append({"path": f"sfx/{name}.wav", "category": "sfx",
                        "bytes": path.stat().st_size, "duration_s": round(dur, 3),
                        "sample_rate": SR, "channels": 2, "loop": False,
                        "usage": f"{USAGE['sfx']} - {label}",
                        "source": "synthese originale generate_assets_25.py"})
    return entries


# --------------------------------------------------------------------- main
def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--root", type=Path,
                    default=Path(__file__).resolve().parents[2],
                    help="dossier leaf-of-legend-25")
    args = ap.parse_args()
    root = args.root.resolve()
    out = root / "project/app/src/main/assets/raid25"
    out.mkdir(parents=True, exist_ok=True)

    entries = build_images(root, out)
    entries += build_music(out)
    entries += build_sfx(out)

    by_cat = {}
    for e in entries:
        c = by_cat.setdefault(e["category"], {"count": 0, "bytes": 0})
        c["count"] += 1
        c["bytes"] += e["bytes"]
    total = sum(e["bytes"] for e in entries)
    manifest = {
        "pack": "raid25",
        "version": "25.0",
        "generated_by": "project/tools/generate_assets_25.py",
        "total_bytes": total,
        "total_mib": round(total / 1048576, 2),
        "file_count": len(entries),
        "categories": {k: {**v, "mib": round(v["bytes"] / 1048576, 2)}
                       for k, v in sorted(by_cat.items())},
        "loading": ("Chargement progressif : ne decoder que l'ecran courant "
                    "(1 biome + cartes en main + effets actifs ; pets_hd a la "
                    "demande dans le detail). Un 1024x1024 RGBA decode = 4 Mo "
                    "de RAM, un biome 2048x1152 = 9,4 Mo. Musiques en "
                    "streaming boucle, sfx en SoundPool."),
        "files": sorted(entries, key=lambda e: e["path"]),
    }
    (out / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=1), encoding="utf-8")
    total_with_manifest = total + (out / "manifest.json").stat().st_size
    print(f"raid25 : {len(entries)} fichiers + manifest.json")
    for k, v in sorted(by_cat.items()):
        print(f"  {k:10s} {v['count']:3d} fichiers  {v['bytes']/1048576:6.2f} Mio")
    print(f"  TOTAL      {total_with_manifest} octets "
          f"({total_with_manifest/1048576:.2f} Mio / {total_with_manifest/1e6:.2f} Mo)")


if __name__ == "__main__":
    main()
