#!/usr/bin/env python3
"""Vérifications statiques LeafDragons 15.0 : navigation exacte 4 boutons,
bulles/îles/habitats/2D supprimés, scroll préservé, élevage parents d'abord,
monde ouvert, aventure grille, forge, cartes, schéma 16, fluidité."""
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

# Navigation exacte
m = re.search(r'String\[\] NAV = \{([^}]*)\}', main)
labels = re.findall(r'"([^"]+)"', m.group(1)) if m else []
check("NAV exactement Menu Royaume Œufs(Index) Combat",
      labels == ["☰ Menu", "🏰 Royaume", "🥚 Œufs (Index)", "⚔️ Combat"])
check("NAV ecrans menu monde3d oeufs combat",
      "NAV_SCREENS = {SCR_MENU, SCR_WORLD3D, SCR_EGGS, SCR_BATTLE}" in main)
for absent in ["bubble_blow", "bubble_world", "bubble_enchant", "bubble_potion",
               "drawBubbleTab", "🫧 Pets bulle", "Port 25 îles", "Royaume 2.5D",
               '"🏝️ Îles"', '"🏝️ Habitats"', "pet.bubble = true"]:
    check(f"absent {absent}", absent not in main)
check("index avec oeufs onglets", "drawEggsTabs15" in main
      and '"🥚 Œufs", "📖 Index", "💞 Élevage"' in main)
check("inventaire sans index rail trade", '"🎒 Inventaire", "🥚 Œufs (Index)", "🃏 Équipe", "🔁 Trade"' in main
      and "SCR_INVENTORY, SCR_EGGS, SCR_TEAM, SCR_TRADE" in main)
check("royaume boutons parametres profils magasin campagne",
      all(x in main for x in ["⚙️ Paramètres", "👤 Profils", "🛍️ Magasin", "⚔️ Campagne"])
      and "drawKingdomPanel15" in main)
check("menu tour actualites echanges quetes", "📰 Actualités" in main
      and "Tour Menu : actualités • échanges • inventaire • trade • quêtes" in main)
check("magasin pets batiments decorations", "Pets, bâtiments et décorations" in main)

# Scroll préservé : aucune remise à zéro, mémoire par écran
check("aucun scroll = 0", "scroll = 0" not in main and "scroll=0" not in main)
check("memoire scroll par ecran", "scrollByScreen" in main and "scrollFor(screen)" in main
      and "saveScroll()" in main)
check("fleches pages sans reset", main.count("scroll = scrollFor(screen)") >= 10)

# Élevage parents d'abord
breed = main[main.find("private float drawBreed("):main.find("private float drawBattle(")]
check("elevage parents avant nurserie",
      breed.find("les deux parents d'abord") < breed.find("Nurserie — œufs"))
for x in ["👶 Résultats possibles", "↻ Relancer", "📖 Index des combinaisons",
          "🎉 Événements & chances", "breed_relaunch15", "breed_catalog15"]:
    check(f"elevage {x}", x in main)
check("catalogue moteur chances", "breed_catalog15" in engine and "common_pct" in engine
      and "required" in engine)

# Monde ouvert / aventure / combat / forge / cartes
for cmd in ["openworld_buy_island", "wild_encounter15", "wild_action15",
            "adventure15_play", "kingdom_attack15", "tournament15", "boss_war15",
            "visit_kingdom15", "forge15", "character15", "td_card15", "arena_card15"]:
    check(f"commande {cmd} moteur+UI", cmd in engine and f'"{cmd}"' in main)
check("monde ouvert achat ile sur place", "Acheter une île ici, dans le monde ouvert" in main
      and "capture_chance_pct" in main and "wild_animation" in main)
check("aventure grille chapitres", "Aventure méthodique — grille de chapitres" in main
      and "adventure15" in engine and "total_stars" in engine)
check("combat acces complet", all(x in main for x in
      ["Attaque guilde", "Attaque mondial", "Guerre de boss", "Visiter un royaume",
       "Cartes TD / arène", "Monde ouvert sauvage"]))
check("forge personnage ui", "drawForge15Tab" in main and "drawCards15Tab" in main)
check("nav15 moteur honnete", "nav15" in engine and "bubble_taps_removed" in engine)
check("simule hors ligne", "simulés hors ligne" in engine)

# Fluidité conservée
check("mesh statique dynamique", "buildStatic" in geo and "buildDynamic" in geo)
check("budgets triangles", "TRIANGLE_BUDGET" in geo and "PARTICLE_BUDGET" in geo)
check("zero rebuild geste", "sceneVersion" not in view3d and "stepAvatar" in view3d)
check("lod adaptatif", "adaptQuality" in view3d and "frameMsEma" in view3d)
check("pas de smoothstep", "smoothstep" not in view3d)
check("rendu pause hors ecran", "RENDERMODE_WHEN_DIRTY" in view3d)

# Version / schéma / build
check("version 15.0.0 code 150", "versionCode 150" in gradle
      and "versionName '15.0.0'" in gradle and '"15.0.0"' in engine)
check("schema 16", 'j["schema"]=16' in engine)
check("build manuel 150", "--version-code 150 --version-name 15.0.0" in build)
check("chargement 15.0", "15.0 • Menu tour" in main)
check("robustesse champs 15", "champs 15.0 corrompus" in engine)

for cmd in ["summon15", "chest_open15", "clan_war15", "card_shop_buy15",
            "league_claim15", "hero_skill15", "siege_upgrade15",
            "reward_choice15", "emblem15", "relic_claim15"]:
    check(f"commande {cmd} moteur+UI", cmd in engine and f'"{cmd}"' in main)
check("extras calendrier lanes autel guerre magasin ligues coffre",
      "extras15" in engine and "Calendrier hebdo" in main and "Arène lanes" in main
      and "Autel d'invocation" in main and "Guerre de clan" in main
      and "Magasin de cartes" in main and "Ouvrir le coffre" in main
      and "Défense élite" in main and "Index des reliques" in main
      and "Lobby cartes" in main and "Village dense" in main)
ops = sorted(set(re.findall(r'command\("([a-z0-9_]+)"', main)))
missing = [op for op in ops if f'"{op}"' not in engine]
check(f"payloads UI {len(ops)} ops, 0 manquante", not missing)
if missing: print("OPS MANQUANTES", missing)

failed = [n for n, ok in checks if not ok]
for n, ok in checks:
    print(("OK  " if ok else "FAIL"), n)
print(f"{len(checks)-len(failed)}/{len(checks)} verifications")
sys.exit(1 if failed else 0)
