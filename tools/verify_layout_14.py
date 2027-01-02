#!/usr/bin/env python3
"""Vérifications statiques LeafDragons 14.0 : fluidité (statique/dynamique,
LOD auto, culling, zéro rebuild par frame), pets bulle, grand royaume
districts, attaques guilde/mondial, schéma 15. Échoue si un invariant régresse."""
import pathlib, re, sys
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
check("version 14.0.0 code 140", "versionCode 140" in gradle
      and "versionName '14.0.0'" in gradle and '"14.0.0"' in engine)
check("schema 15", 'j["schema"]=15' in engine and "ng.schema=15" in engine)
check("build manuel 140", "--version-code 140 --version-name 14.0.0" in build)
check("chargement affiche 14.0", '"14.0 • Île agrandissable' in main)

# 14.0 île agrandissable
check("anneaux geometrie", "expansionRings" in geo and "islandRadius" in geo
      and "islandRing" in view3d)
check("camera limites anneau", "88f + islandRing" in view3d and "collide" in geo)
for cmd in ["island_expand", "terraform"]:
    check(f"commande {cmd} moteur+UI", cmd in engine and f'"{cmd}"' in main)
check("anneaux moteur", "kIslandRings" in engine and "Île Géante Capitale" in engine
      and "kTerraform" in engine)
check("onglet ile", "drawIslandTab" in main and "🏝️ Île" in main)
# 14.0 idle XP Hero
for cmd in ["idle_fight", "idle_auto", "gear_forge", "talent14_up",
            "offline_claim", "prestige", "daily14_claim"]:
    check(f"commande {cmd} moteur+UI", cmd in engine and f'"{cmd}"' in main)
check("idle moteur", "kGear" in engine and "kTalents" in engine
      and "offline_pending_gold" in engine and "idle_enemy_power" in engine)
check("onglet xp heros", "drawIdleTab" in main and "⭐ XP Héros" in main)
# 14.0 village vivant
for cmd in ["village_build", "village_job", "village_collect"]:
    check(f"commande {cmd} moteur+UI", cmd in engine and f'"{cmd}"' in main)
check("village moteur", "kVillage" in engine and "village_happiness" in engine
      and "village_capacity" in engine)
check("onglet village + 3d", "drawVillageTab" in main and "🏡 Village" in main
      and "village_" in main)
# 14.0 modes captures
for cmd in ["mode_play", "quiz_answer"]:
    check(f"commande {cmd} moteur+UI", cmd in engine and f'"{cmd}"' in main)
check("modes moteur 23", "kModes14" in engine and "Capture monde ouvert" in engine
      and "Lane battle pets" in engine and "quiz_question" in engine)
check("onglet modes", "drawModesTab" in main and "🎮 Modes" in main)
check("onglets strategie 10", "🌍 Simulations" in main and "strategyTab == 8" in main)
check("robustesse champs 14", "champs 14.0 corrompus" in engine)
# Payloads UI -> moteur : toutes les ops command("...") existent cote moteur
ops = sorted(set(re.findall(r'command\("([a-z0-9_]+)"', main)))
missing = [op for op in ops if f'"{op}"' not in engine]
check(f"payloads UI {len(ops)} ops, 0 manquante", not missing)
if missing: print("OPS MANQUANTES", missing)

failed = [n for n, ok in checks if not ok]
for n, ok in checks:
    print(("OK  " if ok else "FAIL"), n)
print(f"{len(checks)-len(failed)}/{len(checks)} verifications")
sys.exit(1 if failed else 0)
