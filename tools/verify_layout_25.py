#!/usr/bin/env python3
"""Vérificateur Leaf of Legend 25.0 — raid cartes royaume ennemi ~100 Mo."""
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
checks = []

def check(name, ok, detail=""):
    checks.append((name, bool(ok), detail))

def read(path):
    with open(os.path.join(ROOT, path), encoding="utf-8") as f:
        return f.read()

main = read("app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java")
raid = read("app/src/main/java/com/leafvibe/leaf1game2d/Raid25.java")
raid3d = read("app/src/main/java/com/leafvibe/leaf1game2d/Raid3DView.java")
engine = read("engine/src/dragons.cpp")
gradle = read("app/build.gradle")
build = read("tools/build_apk_manual.sh")

check("version 25.0.0 / code 250", "versionCode 250" in gradle and "25.0.0" in gradle
      and "--version-code 250 --version-name 25.0.0" in build)
check("navigation basse exacte 4 boutons",
      'NAV = {"☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"}' in main)
check("écrans raid cible + bataille", "SCR_RAID25 = 31" in main and "SCR_RAID_BATTLE25 = 32" in main)
check("entrée Combat raid 25", "RAID 25 — Cartes dans un royaume ennemi 3D" in main)
check("reconnaissance cibles", "Cibles ennemies — reconnaissance" in main and "walls" in engine and "towers" in engine)
check("deck 16 cartes héros/pets/troupes/sorts/siège",
      all(x in engine for x in ["hero_dragon", "hero_phoenix", "golem_cristal", "canon_dragon", "meteore", "resurrection"]))
check("déploiement toucher zone cyan", "deploySelected" in raid and "zone cyan" in raid and "groundPoint" in raid3d)
check("mana/élixir + rotation deck", "mana" in raid and "queue.add(card)" in raid)
check("unités avancent ciblent attaquent", "nearestBuilding" in raid and "moveToward" in raid and "damageBuilding" in raid)
check("tours tirent projectiles", "Projectile" in raid and "b.dps" in raid and "onRaidSound(\"tower\")" in raid)
check("héros ultimes + sorts zone", "useUltimate" in raid and "castSpell" in raid)
check("destruction étoiles minuteur", "destruction()" in raid and "stars()" in raid and "secondsLeft()" in raid)
check("butin or gemmes fragments cartes œufs", all(x in engine for x in ["loot_gold", "loot_gems", "loot_fragments", "cards_won", "eggs_won"]))
check("replay journal revanche bouclier ligue",
      all(x in engine for x in ["raid25_replays", "raid25_journal", "revenge_targets", "shield_until", "league_points"]))
check("simulation monde guilde évolutive", "raid25_simulate" in engine and "world_ranking" in engine)
check("vraie 3D raid OpenGL", "GLSurfaceView" in raid3d and "drawBuilding" in raid3d and "drawUnit" in raid3d)
check("caméra orbite zoom pan raid", all(x in raid3d for x in ["orbit", "zoom", "pan", "recenter"]))
check("repli Canvas raid jouable", "drawRaidFallback25" in main)
check("sauvegarde v25 schéma 17", '"v25"' in engine and "ng.schema=17" in engine)
check("build manuel inclut Raid25 + Raid3DView", "Raid25.java" in build and "Raid3DView.java" in build)
check("audio original branché", "raidAudio.playMusic(\"raid\")" in main and "SoundPool" in raid)
check("assets progressifs cache borné", "preload" in raid and "removeEldestEntry" in raid and "decodeSampled" in raid)

assets = os.path.join(ROOT, "app/src/main/assets/raid25")
counts = {}
total = 0
if os.path.isdir(assets):
    for group in ["biomes", "cards", "buildings", "effects", "pets_hd", "audio", "sfx"]:
        folder = os.path.join(assets, group)
        files = []
        if os.path.isdir(folder):
            files = [f for f in os.listdir(folder) if os.path.isfile(os.path.join(folder, f))]
            total += sum(os.path.getsize(os.path.join(folder, f)) for f in files)
        counts[group] = len(files)
check("assets raid25 biomes/cards/buildings/effects/pets_hd",
      counts.get("biomes", 0) >= 4 and counts.get("cards", 0) >= 16
      and counts.get("buildings", 0) >= 12 and counts.get("effects", 0) >= 16
      and counts.get("pets_hd", 0) >= 32, str(counts))
check("assets raid25 audio + sfx", counts.get("audio", 0) >= 4 and counts.get("sfx", 0) >= 8, str(counts))
check("pack raid25 conséquent (>55 Mo)", total > 55_000_000, f"{total} octets")
manifest = os.path.join(assets, "manifest.json")
if os.path.isfile(manifest):
    try:
        data = json.load(open(manifest, encoding="utf-8"))
        check("manifest assets lisible", bool(data))
    except Exception as e:
        check("manifest assets lisible", False, str(e))
else:
    check("manifest assets lisible", False, "manifest.json absent")

failed = [c for c in checks if not c[1]]
for name, ok, detail in checks:
    print(("OK  " if ok else "FAIL") + " " + name + ((" — " + detail) if detail else ""))
print(f"\n{len(checks)-len(failed)}/{len(checks)} vérifications 25.0")
sys.exit(1 if failed else 0)
