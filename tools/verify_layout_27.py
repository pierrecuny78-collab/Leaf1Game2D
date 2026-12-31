#!/usr/bin/env python3
"""Vérificateur layout Leaf of Legend 27.0 — royaume / arène cartes / victoire / fiche.

Adapté de verify_layout_26.py. Ne compile rien : lit MainActivity.java,
Arena27.java (si présent), app/build.gradle, tools/build_apk_manual.sh et
l'inventaire réel des assets. Échoue tant que le Java 27 n'est pas complet
(c'est le but de la porte) ; --assets-only ne contrôle que les assets et
les invariants déjà vrais, pour valider l'outillage avant la fin du Java.

Usage :
  python3 tools/verify_layout_27.py              # porte complète 27.0
  python3 tools/verify_layout_27.py --assets-only
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS_ONLY = "--assets-only" in sys.argv[1:]


def read(p):
    path = os.path.join(ROOT, p)
    return open(path, encoding="utf-8").read() if os.path.exists(path) else ""


main = read("app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java")
arena = read("app/src/main/java/com/leafvibe/leaf1game2d/Arena27.java")
gradle = read("app/build.gradle")
build = read("tools/build_apk_manual.sh")
java_all = main + "\n" + arena

checks = []


def check(name, ok, detail=""):
    checks.append((name, bool(ok), detail))


def any_of(text, needles):
    return any(n in text for n in needles)


# --- Invariants (vrais dès la 26, ne doivent jamais régresser) ---
check("navigation basse exacte",
      'NAV = {"☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"}' in main)
check("package inchangé", "com.leafvibe.leaf1game2d" in gradle)
check("sauvegarde schéma 17 (engine non touché)",
      "schema = 17" in read("engine/src/dragons.cpp"))

# --- Assets réels utilisés par render_screens_27.py ---
assets = os.path.join(ROOT, "app/src/main/assets")
raid = os.path.join(assets, "raid25")


def count(*parts):
    p = os.path.join(assets, *parts)
    return len(os.listdir(p)) if os.path.isdir(p) else 0


counts = {g: count("raid25", g)
          for g in ["biomes", "cards", "buildings", "effects", "pets_hd", "audio", "sfx"]}
counts["pets24"] = count("art", "pets24")
counts["models_glb"] = sum(1 for _, _, files in os.walk(os.path.join(assets, "models"))
                           for f in files if f.endswith(".glb"))
check("pack assets25 présent (royaume/arène/victoire/fiche)",
      counts["biomes"] >= 4 and counts["cards"] >= 16 and counts["buildings"] >= 12
      and counts["effects"] >= 16 and counts["pets_hd"] >= 32, str(counts))
check("pets24 + GLB présents", counts["pets24"] >= 32 and counts["models_glb"] >= 80,
      str({k: counts[k] for k in ("pets24", "models_glb")}))
for rel in ["raid25/biomes/biome_celestial.webp",
            "raid25/buildings/building_08_arena_altar.webp",
            "raid25/effects/effect_12_crown_glory.webp",
            "raid25/effects/effect_09_treasure_burst.webp",
            "art/kingdom.jpg", "art/battle.jpg", "art/hero.jpg"]:
    check("asset capture " + rel, os.path.isfile(os.path.join(assets, rel)))

if not ASSETS_ONLY:
    # --- Version 27 ---
    check("version 27.0.0/code270",
          "versionCode 270" in gradle and "27.0.0" in gradle
          and "--version-code 270 --version-name 27.0.0" in build)
    check("build manuel compile Arena27.java", "Arena27.java" in build)
    check("Menu 27.0 visible", "LEAF OF LEGEND 27.0" in main)
    check("Combat 27.0 visible", "COMBAT 27.0" in main)

    # --- Royaume ---
    check("royaume 27 libellé HUD",
          any_of(main, ["Royaume Leaf 3D anime", "ROYAUME 3D ANIME", "Royaume anime"]))
    for label in ["ATTACK", "SHOP"]:
        check("royaume HUD " + label, label in main)
    check("royaume accès arène + clan depuis HUD",
          "Arène cartes" in main and "Guerre clan" in main)

    # --- Écrans 27 dispatch ---
    for scr in ["SCR_ARENA27 = 34", "SCR_CLAN27 = 35", "SCR_SHEET27 = 36"]:
        check("écran " + scr, scr in main)
    check("dispatch arène/clan/fiche",
          all(x in main for x in ["arena27.drawArena", "arena27.drawClan",
                                  "arena27.drawDefenseSheet"]))
    check("touch arène/clan/fiche routé",
          "arena27.touch(" in main and "arena27.consumeAction()" in main)
    check("fiche ouverte depuis royaume (bouton Fiche)",
          "SCR_SHEET27" in main and "Fiche" in main)

    # --- Arena27.java ---
    check("Arena27.java présent", bool(arena),
          "absent : Java 27 pas encore livré" if not arena else f"{len(arena)} caractères")
    for meth in ["drawArena", "drawClan", "drawDefenseSheet", "tick", "touch",
                 "consumeAction", "reset", "openClan"]:
        check("Arena27." + meth, meth in arena)
    # Contenu arène : voies/ponts/tours/élixir/cartes (synonymes acceptés)
    for label, needles in [
            ("voies", ["voie", "Voie", "lane"]),
            ("ponts", ["pont", "Pont"]),
            ("tours", ["tour", "Tour"]),
            ("élixir", ["élixir", "Élixir", "elixir"]),
            ("couronnes", ["couronne", "Couronne"]),
            ("victoire", ["VICTOIRE", "Victoire"]),
            ("fiche défense", ["Fiche", "fiche"]),
            ("clan étoiles/scout/replay", ["étoile", "scout", "Scout", "replay", "Replay"])]:
        check("arène/clan/fiche contenu " + label, any_of(java_all, needles))
    # Actions réelles branchées (pas de boutons morts)
    for act in ["claim", "replay", "scout", "attack", "upgrade", "close"]:
        check("action 27 " + act, f'"{act}"' in main)
    check("assets25 affichés (drawRaidAsset25)",
          main.count('drawRaidAsset25(c,"biomes"') >= 3
          and main.count('drawRaidAsset25(c,"cards"') >= 4
          and main.count('drawRaidAsset25(c,"buildings"') >= 5,
          str({g: main.count(f'drawRaidAsset25(c,"{g}"')
               for g in ["biomes", "cards", "buildings", "effects", "pets_hd"]}))

failed = [c for c in checks if not c[1]]
for name, ok, detail in checks:
    print(("OK  " if ok else "FAIL") + " " + name + ((" — " + detail) if detail else ""))
mode = "assets/invariants" if ASSETS_ONLY else "27.0"
print(f"\n{len(checks) - len(failed)}/{len(checks)} vérifications {mode}")
sys.exit(1 if failed else 0)
