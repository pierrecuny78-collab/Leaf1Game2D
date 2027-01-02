#!/usr/bin/env python3
"""Vérifications statiques LeafDragons 11.0 : variété maillée sans quad SDF, menu podium,
index décoré, guilde vivante, route des 25 îles sans archipel, schéma 12.
Échoue (exit 1) si un invariant régresse. Aucune donnée personnelle."""
import pathlib, re, sys
root = pathlib.Path(__file__).resolve().parent.parent
main = (root/"app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java").read_text(encoding="utf-8")
gl = (root/"app/src/main/java/com/leafvibe/leaf1game2d/LeafGLView.java").read_text(encoding="utf-8")
mesh = (root/"app/src/main/java/com/leafvibe/leaf1game2d/CreatureMesh.java").read_text(encoding="utf-8")
engine = (root/"engine/src/dragons.cpp").read_text(encoding="utf-8")
gradle = (root/"app/build.gradle").read_text(encoding="utf-8")
build = (root/"tools/build_apk_manual.sh").read_text(encoding="utf-8")
checks = []
def check(name, ok): checks.append((name, bool(ok)))

# --- Architecture sans carrés : aucun quad SDF, triangles seulement ---
shader_code = "\n".join(l for l in gl.splitlines()
                        if not l.strip().startswith(("*", "//", "/*")))
check("aucun smoothstep dans le code shader", "smoothstep" not in shader_code)
check("aucun quad/strip/fan sprite",
      "GL_TRIANGLE_STRIP" not in gl and "GL_TRIANGLE_FAN" not in gl)
check("dessin GL_TRIANGLES maillage", "GL_TRIANGLES" in gl and "CreatureMesh.build" in gl)
check("fragment sans SDF (couleur sommets)",
      "vColor.rgb * vColor.a" in gl and "sdE" not in gl and "uSeed" not in gl)
check("aucun fond GL plein ecran", "drawBackground" not in gl and "BACKGROUND" not in gl)
check("overlay transparent alpha", "setZOrderOnTop(true)" in gl
      and "PixelFormat.TRANSLUCENT" in gl and "glClearColor(0f, 0f, 0f, 0f)" in gl)
check("cache VBO borne", "MAX_VBO = 128" in gl and "glDeleteBuffers" in gl)
check("animation bornee clamp", "clamp(p, vec2(-0.995), vec2(0.995))" in gl)

# --- Clip / scissor / culling ---
check("scissor par sprite", "glScissor" in gl and "GL_SCISSOR_TEST" in gl)
check("culling hors clip/ecran", "r - l < 1f || b - t < 1f" in gl)
check("clip intersecte bornes+surface",
      "Math.max(s.x - half, s.clipL)" in gl and "Math.min(s.x + half, s.clipR)" in gl)
check("clip contenu en-tete/nav", "setGLClipScreen(leftU, top, rightU, bottom)" in main)
check("push/pop clip carte-panneau", main.count("pushGLClip(") >= 10
      and main.count("popGLClip()") >= 10)
check("excludes boutons/fiches", "addGLExclude(" in main and "glExcludes" in main)
check("royaume clip panneau ile", "pushGLClip(left, y, right - left, sceneH)" in main)
check("index clip carte", "pushGLClip(x + 0.7f, y + 0.7f, 21.6f, 19.4f)" in main)
check("combat clip colonne", main.count("pushGLClip(cx - 15, y + 0.5f, 30, 23.5f)") == 2)
check("silhouette non-decouvertes", "nextSilhouette = !sp.optBoolean(\"discovered\")" in main)
check("flip transmis", "registerGLCreature(cx, cy, size, species, stage, dragon, flip)" in main)
check("une seule source + repli Canvas",
      "glActiveThisFrame = glReady()" in main and "suppressGL = true" in main)
check("transition/tutoriel sans GL", "suppressGLFrame" in main)

# --- Layout textes ---
check("textCenterFit colonnes", "textCenterFit" in main
      and main.count("textCenterFit(c,") >= 12)
check("combat noms fit 28.5", main.count("28.5f);") >= 4)
check("ressources compactes pas ...", "compactNum(state.optLong(\"gold\"))" in main)
check("text() bord droit reel", "rightEdge - 1f - x" in main)
check("arbre stades reels 0..4", "drawDragonEx(c, sx, y + 74.5f" in main
      and "sp, si, false, owned" in main)
check("fonds elementaires cartes", main.count("elementalBackdrop(c,") >= 8)
check("arene foule/torches", "Foule, piliers, torches" in main)
check("ile profondeur", "Îles lointaines + oiseaux : profondeur de la scène" in main)

# --- Maillage : plans, stades, bornes, motifs ---
check("16 plans corporels", "case 15:" in mesh and "plan" in mesh)
check("normalisation bornes 0.97", "max > 0.97f" in mesh)
check("triangles degeneres rejetes", "Math.abs(area) < 4e-7" in mesh)
check("signature graines", "static long signature" in mesh)
check("oeuf motifs 12 familles", "% 12" in mesh)
check("croissance stades", "0.64f + stageF * 0.38f" in mesh)

# --- Version / schéma / build ---
check("version 11.0.0 code 110", "versionCode 110" in gradle
      and "versionName '11.0.0'" in gradle and '"11.0.0"' in engine)
check("schema 12", 'j["schema"]=12' in engine and "ng.schema=12" in engine)
check("build manuel CreatureMesh+110", "CreatureMesh.java" in build
      and "--version-code 110 --version-name 11.0.0" in build)
check("menu affiche 11.0 podium", '"11.0 • Ton héros' in main and "podium central" in main)
# --- 11.0 variété / index / guilde / route / dresseurs ---
check("variete mesh materiaux accessoires mutations",
      "varietyLayer" in mesh and "Math.floorMod(seed, 6)" in mesh
      and "Math.floorMod(seed / 7, 9)" in mesh and "Math.floorMod(seed / 13, 8)" in mesh)
check("index anneaux tri indices", "Anneaux de progression" in main
      and "indexSort" in main and "Indice : " in main)
check("genealogie moteur", "parent_a" in engine and "breed_compatibility" in engine
      and "inherited_trait_chances" in engine and "breed_suggestions" in engine)
check("guilde vivante moteur+UI", "guild_live_json" in engine
      and "drawGuild" in main and "guild_chat" in engine and "guild_quest_claim" in engine)
check("route 25 sans archipel UI", "drawRoute" in main and "route_25" in engine
      and "drawArchipel" not in main and "SCR_ARCHIPEL" not in main
      and "travel_node" not in main and "travel_node" not in engine)
check("deplacement destination minimap", "explore_destination" in engine
      and "avatarTargetX" in main and "mini-carte" in main)
check("dresseurs enrichis", '"progress_pct"' in engine and '"deck_species"' in engine
      and "trainer_journal" in engine and "bot_help" in engine)
check("nav guilde", "SCR_GUILD" in main and '"🛡️ Guilde"' in main)

# Échelles paysage
def u(w, h):
    safeW = max(320, w - max(24, w * 0.035)); safeH = max(220, h - max(14, h * 0.025))
    r = w / h
    dh = 88 if r > 2.15 else 84 if r > 1.95 else 80 if r > 1.7 else 76 if r < 1.55 else 78
    return min(safeW / 104, safeH / dh), dh
for name, w, h in [("16:9", 1920, 1080), ("19.5:9", 2340, 1080),
                   ("21:9", 2520, 1080), ("tablette", 2560, 1600)]:
    uu, dh = u(w, h)
    check(f"echelle {name} designH {dh}", 76 <= dh <= 88 and h / uu >= 76)
    print(f"{name}: u={uu:.2f}px designH={dh} vueH={h/uu:.1f}u")

failed = [n for n, ok in checks if not ok]
for n, ok in checks:
    print(("OK  " if ok else "FAIL"), n)
print(f"{len(checks)-len(failed)}/{len(checks)} verifications")
sys.exit(1 if failed else 0)
