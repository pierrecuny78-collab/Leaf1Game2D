#!/usr/bin/env python3
"""Vérifications statiques LeafDragons 9.0 : couches, alpha, échelles, navigation.
Échoue (exit 1) si un invariant d'affichage régresse. Aucune donnée personnelle."""
import pathlib, re, sys
root = pathlib.Path(__file__).resolve().parent.parent
main = (root/"app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java").read_text()
gl = (root/"app/src/main/java/com/leafvibe/leaf1game2d/LeafGLView.java").read_text()
checks = []
def check(name, ok): checks.append((name, bool(ok)))
# Couches : GL ajouté avant Canvas, jamais au-dessus, opaque
check("GL ajoute avant Canvas", main.index("root.addView(glView") < main.index("root.addView(view"))
check("pas de ZOrderOnTop", "setZOrderOnTop(true)" not in gl and "setZOrderOnTop(false)" in gl)
check("surface GL opaque", "PixelFormat.OPAQUE" in gl and "TRANSLUCENT" not in gl)
check("fond GL alpha=1", "alpha = 1.0" in gl)
check("discard alpha faible", "if (finalA < 0.01) discard" in gl)
check("quad sprite = taille demandee", "* 0.5f; // quad" in gl)
check("aucun sprite GL enregistre", "registerGLCreature(float cx, float cy, float size, JSONObject species, int stage, JSONObject dragon) { }" in main)
check("flush fond seulement", "glView.setScene(new ArrayList<>(), mode" in main)
check("pas de HUD superpose scene", "drawSideHud(c);" not in main)
# Navigation
check("main menu ecran initial", "private int screen = SCR_MENU" in main and "drawMainMenu" in main)
check("historique revenir/repasser", "navHistory" in main and "navForward" in main and "navigateBack" in main and "navigateForward" in main)
check("breadcrumb", "crumb" in main)
# Royaume iso
check("royaume iso", "drawIsoKingdom" in main and "drawIsoTile" in main and "drawIsoBuilding" in main)
check("deplacement grille iso", '"move_structure"' in main)
# Échelles paysage : designH 76-88, u plus petit qu'en 8.0 (58-72)
def u(w,h):
    safeW=max(320,w-max(24,w*0.035)); safeH=max(220,h-max(14,h*0.025)); r=w/h
    dh=88 if r>2.15 else 84 if r>1.95 else 80 if r>1.7 else 76 if r<1.55 else 78
    return min(safeW/104, safeH/dh), dh
for name,w,h in [("16:9",1920,1080),("19.5:9",2340,1080),("21:9",2520,1080),("tablette",2560,1600)]:
    uu,dh=u(w,h); view_h=h/uu; text_px=3.5*uu; btn_px=7*uu
    check(f"echelle {name} hauteur design {dh} vue {view_h:.0f}u texte {text_px:.0f}px bouton {btn_px:.0f}px",
          76<=dh<=88 and view_h>=76 and text_px>=28 and btn_px>=56)
    print(f"{name}: u={uu:.2f}px designH={dh} vueH={view_h:.1f}u texte3.5={text_px:.0f}px bouton7={btn_px:.0f}px")
failed=[n for n,ok in checks if not ok]
for n,ok in checks: print(("OK  " if ok else "FAIL"),n)
print(f"{len(checks)-len(failed)}/{len(checks)} verifications")
sys.exit(1 if failed else 0)
