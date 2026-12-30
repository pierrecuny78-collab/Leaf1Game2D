#!/usr/bin/env python3
"""Vérifications statiques LeafDragons 12.0 : vraie 3D OpenGL, bâtiments par
paliers, stratégie/formations/compétences, simulations hors ligne, schéma 13.
Échoue (exit 1) si un invariant régresse. Aucune donnée personnelle."""
import pathlib, sys
root = pathlib.Path(__file__).resolve().parent.parent
def read(rel): return (root / rel).read_text(encoding="utf-8")
main = read("app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java")
gl = read("app/src/main/java/com/leafvibe/leaf1game2d/LeafGLView.java")
geo = read("app/src/main/java/com/leafvibe/leaf1game2d/World3DGeometry.java")
view3d = read("app/src/main/java/com/leafvibe/leaf1game2d/World3DView.java")
mesh = read("app/src/main/java/com/leafvibe/leaf1game2d/CreatureMesh.java")
engine = read("engine/src/dragons.cpp")
gradle = read("app/build.gradle")
build = read("tools/build_apk_manual.sh")
checks = []
def check(name, ok): checks.append((name, bool(ok)))

# Vraie 3D
check("geometry pure sans Android", "import android" not in geo and "STRIDE = 11" in geo)
check("terrain relief eau murs", "terrainHeight" in geo and "Eau animée" in geo and "Murs/portes de défense" in geo)
check("batiments paliers taille hauteur", "tierScale" in geo and "tierHeight" in geo
      and "Cristal royal" in engine and "Légende dorée" in engine)
check("pets volumiques ailes queue aura", "part=2" in geo and "Queue segmentée" in geo)
check("collision douce", "static float[] collide" in geo)
check("vue perspective depth fog lumiere", "perspectiveM" in view3d and "GL_DEPTH_TEST" in view3d
      and "uFog" in view3d and "uLightDir" in view3d)
check("camera orbit zoom destination pick", "void orbit" in view3d and "void zoom" in view3d
      and "setDestination" in view3d and "Entity pick" in view3d and "groundPoint" in view3d)
check("pas de smoothstep inverse 3d", "smoothstep" not in view3d)
check("repli 2.5D", "repli 2.5D si GL absent" in main and "Royaume 2.5D" in main)
check("ecrans 3d strategie", "SCR_WORLD3D = 27" in main and "SCR_STRATEGY = 28" in main)
check("hud joystick meteo nuit qualite", "drawWorld3DHUD" in main and "cycleWeather" in main
      and "toggleNight" in main and "setJoystick" in main)
check("deplacement structure sol 3d", "world3dMoveMode" in main and '"move_structure"' in main)

# Stratégie / simulations moteur
for cmd in ["strategy_formation", "strategy_ai", "skill_upgrade", "layout_save",
            "layout_load", "defense_test", "simulation_advance", "season_choice",
            "building_speedup", "building_start_upgrade"]:
    check(f"commande {cmd} moteur+UI", cmd in engine and f'"{cmd}"' in main)
check("formation 6 roles", "formation_dragons" in engine and "Tank" in engine
      and "Invocation" in engine)
check("12 competences", "kSkills12" in engine and "Transcendance Leaf" in engine)
check("chantiers ouvriers", "construction_finish" in engine and "worker_count" in engine
      and "complete_constructions" in engine)
check("simulations honnetes", '"simulated"' in engine and "aucun faux multijoueur" in engine
      and "simulation12" in main)
check("strategy ui onglets", "drawStrategy" in main and "🏗️ Bâtiments" in main
      and "🌍 Simulations" in main)

# Héritage 11.0 sans régression
check("aucun quad SDF creatures", "smoothstep" not in "\n".join(
    l for l in gl.splitlines() if not l.strip().startswith(("*", "//", "/*"))))
check("variete mesh conservee", "varietyLayer" in mesh)
check("route 25 sans archipel", "drawRoute" in main and "drawArchipel" not in main
      and "travel_node" not in engine)
check("guilde vivante", "guild_live_json" in engine and "drawGuild" in main)

# Version / schéma / build
check("version 12.0.0 code 120", "versionCode 120" in gradle
      and "versionName '12.0.0'" in gradle and '"12.0.0"' in engine)
check("schema 13", 'j["schema"]=13' in engine and "ng.schema=13" in engine)
check("build manuel 3d+120", "World3DGeometry.java" in build and "World3DView.java" in build
      and "--version-code 120 --version-name 12.0.0" in build)
check("menu affiche 12.0", '"12.0 • Vraie 3D' in main)
check("renderer honnete", "OpenGL ES vraie 3D low-poly" in engine)

failed = [n for n, ok in checks if not ok]
for n, ok in checks:
    print(("OK  " if ok else "FAIL"), n)
print(f"{len(checks)-len(failed)}/{len(checks)} verifications")
sys.exit(1 if failed else 0)
