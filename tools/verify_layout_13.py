#!/usr/bin/env python3
"""Vérifications statiques LeafDragons 13.0 : fluidité (statique/dynamique,
LOD auto, culling, zéro rebuild par frame), pets bulle, grand royaume
districts, attaques guilde/mondial, schéma 14. Échoue si un invariant régresse."""
import pathlib, sys
root = pathlib.Path(__file__).resolve().parent.parent
def read(rel): return (root / rel).read_text(encoding="utf-8")
main = read("app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java")
geo = read("app/src/main/java/com/leafvibe/leaf1game2d/World3DGeometry.java")
view3d = read("app/src/main/java/com/leafvibe/leaf1game2d/World3DView.java")
engine = read("engine/src/dragons.cpp")
gradle = read("app/build.gradle")
build = read("tools/build_apk_manual.sh")
checks = []
def check(name, ok): checks.append((name, bool(ok)))

# Fluidité prouvée par construction
check("mesh statique/dynamique separes", "buildStatic" in geo and "buildDynamic" in geo
      and "buildMarker" in geo)
check("builder primitif sans boxing", "float[] v = new float" in geo and "List<Float>" not in geo)
check("budgets triangles particules", "TRIANGLE_BUDGET" in geo and "PARTICLE_BUDGET" in geo)
check("chunks cullables", "ranges" in geo and "cullR" in view3d)
check("offset uniform dynamique", "uOffset" in view3d and "vboDynamic" in view3d
      and "vboStatic" in view3d)
check("aucun rebuild au deplacement", "sceneVersion" not in view3d
      and "stepAvatar" in view3d and "staticVersion++" in view3d)
check("camera lissee delta-time", "stepCamera" in view3d and "Math.exp(-dt" in view3d)
check("pinch seuil anti-saccade", "0.996f" in view3d and "tDistance" in view3d)
check("lod adaptatif fps hysteresis", "adaptQuality" in view3d and "frameMsEma" in view3d
      and "lastLodChange" in view3d)
check("rendu pause hors ecran", "setActive" in view3d and "RENDERMODE_WHEN_DIRTY" in view3d
      and "setActive(world3dActive)" in main)
check("buffers reutilises", "uploadBuf" in view3d and "glBufferSubData" in view3d)
check("redraw canvas adaptatif", "animated ? 120 : 600" in main)
check("qualite auto defaut", '"gl_quality", 3' in main and "Auto (LOD adaptatif FPS)" in main)
check("stats perf hud", "world3DView.stats()" in main and "drawnTriangles" in view3d)
check("pas de smoothstep", "smoothstep" not in view3d)

# Pets bulle originaux
check("pet bulle chibi geometrie", "bubblePet" in geo and "part=8" in geo
      and "variantes shiny/doré/arc-en-ciel/géant" in geo)
check("suiveurs deck ui", "pet.bubble = true" in main and "deck_slot" in main)
for cmd in ["bubble_blow", "bubble_world", "bubble_enchant", "bubble_potion"]:
    check(f"commande {cmd} moteur+UI", cmd in engine and f'"{cmd}"' in main)
check("zones bulle secrets", "kBubbleWorlds" in engine and "secret_pct" in engine
      and "Prairie Bonbon" in engine)
check("onglet pets bulle", "drawBubbleTab" in main and "🫧 Pets bulle" in main)

# Grand royaume + attaques
check("districts geometrie", "districts(b, districtsUnlocked" in geo and "b.mark(cx, cz)" in geo)
for cmd in ["district_unlock", "army_train", "spell_upgrade", "raid_attack13", "diagnostic_export"]:
    check(f"commande {cmd} moteur+UI", cmd in engine and f'"{cmd}"' in main)
check("districts moteur", "kDistricts" in engine and "Capitale Céleste" in engine)
check("attaques scopes", '"world"' in engine and '"guild"' in engine and '"revenge"' in engine
      and "league_name13" in engine and "raid_stars" in engine)
check("onglet attaques", "drawAttacksTab" in main and "⚔️ Attaques" in main
      and "Guerre guilde" in main)
check("simule honnete", "aucun vrai joueur attaqué" in engine
      and "simulés hors ligne" in engine)
check("robustesse sauvegarde", "saveLooksValid" in main and "_backup" in main
      and "champs bulle corrompus" in engine and "diag_push" in engine)

# Version / schéma / build
check("version 13.0.0 code 130", "versionCode 130" in gradle
      and "versionName '13.0.0'" in gradle and '"13.0.0"' in engine)
check("schema 14", 'j["schema"]=14' in engine and "ng.schema=14" in engine)
check("build manuel 130", "--version-code 130 --version-name 13.0.0" in build)
check("chargement affiche 13.0", '"13.0 • Pets bulle' in main)

failed = [n for n, ok in checks if not ok]
for n, ok in checks:
    print(("OK  " if ok else "FAIL"), n)
print(f"{len(checks)-len(failed)}/{len(checks)} verifications")
sys.exit(1 if failed else 0)
