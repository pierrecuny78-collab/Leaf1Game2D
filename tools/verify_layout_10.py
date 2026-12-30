#!/usr/bin/env python3
"""Vérifications statiques LeafDragons 10.0 : OpenGL transparent, village-menu,
25 îles finies, placement libre sans quadrillage, échelles paysage.
Échoue (exit 1) si un invariant régresse. Aucune donnée personnelle."""
import pathlib, sys
root = pathlib.Path(__file__).resolve().parent.parent
main = (root/"app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java").read_text()
gl = (root/"app/src/main/java/com/leafvibe/leaf1game2d/LeafGLView.java").read_text()
engine = (root/"engine/src/dragons.cpp").read_text()
checks = []
def check(name, ok): checks.append((name, bool(ok)))
# OpenGL créatures/œufs : overlay transparent, une seule source, repli Canvas
check("GL overlay on top", "setZOrderOnTop(true)" in gl)
check("surface GL translucide alpha", "PixelFormat.TRANSLUCENT" in gl
      and "setEGLConfigChooser(8, 8, 8, 8, 0, 0)" in gl)
check("clear transparent", "glClearColor(0f, 0f, 0f, 0f)" in gl)
check("aucun fond GL plein ecran", "drawBackground" not in gl and "bgProgram = null" in gl)
check("discard alpha faible", "discard" in gl)
check("decision unique par image", "glActiveThisFrame = glReady()" in main)
check("creature GL sans doublon Canvas",
      "if (glActiveThisFrame)" in main and "registerGLCreature(cx, cy, size" in main)
check("oeuf GL sans doublon Canvas", "registerGLEgg(cx, cy, size" in main)
check("flush sprites GL", "glView.setScene(new ArrayList<>(glSprites)" in main)
check("photo PNG repli Canvas", "suppressGL = true" in main)
# Village-menu bâtiments cliquables
check("village-menu batiments", "village-menu" in main and "Boutique" in main
      and "Portail œufs" in main and "Marché trade" in main)
check("pas de panneau boutons menu", "Panneau de navigation à droite" not in main)
# 25 îles finies + placement libre
check("25 iles moteur", "kIslandCount = 25" in engine and "exactement 25 îles" in engine)
check("placement libre fx/fy", '"fx"' in main and '"fy"' in main
      and "placement libre" in main.lower())
check("pas de quadrillage royaume", "Grille isométrique 12x8" not in main
      and "grille 12×8" not in main and "case libre" not in main)
check("trade actualiser/rechercher", '"trade_refresh"' in main and '"trade_search"' in main)
check("arbre evolution 2000", "evolution_tree" in main and "species_evolution_tree_json" in engine)
check("oeufs categories fonds", "background_name" in main and "Exclusifs" in engine)
check("schema 11", 'j["schema"]=11' in engine)
check("version 10", '"10.0.0"' in engine)
# Échelles paysage 16:9 / 19.5:9 / 21:9 / tablette
def u(w,h):
    safeW=max(320,w-max(24,w*0.035)); safeH=max(220,h-max(14,h*0.025)); r=w/h
    dh=88 if r>2.15 else 84 if r>1.95 else 80 if r>1.7 else 76 if r<1.55 else 78
    return min(safeW/104, safeH/dh), dh
for name,w,h in [("16:9",1920,1080),("19.5:9",2340,1080),("21:9",2520,1080),("tablette",2560,1600)]:
    uu,dh=u(w,h); view_h=h/uu
    check(f"echelle {name} designH {dh} vue {view_h:.0f}u",
          76<=dh<=88 and view_h>=76 and 3.5*uu>=28 and 7*uu>=56)
    print(f"{name}: u={uu:.2f}px designH={dh} vueH={view_h:.1f}u")
failed=[n for n,ok in checks if not ok]
for n,ok in checks: print(("OK  " if ok else "FAIL"),n)
print(f"{len(checks)-len(failed)}/{len(checks)} verifications")
sys.exit(1 if failed else 0)
