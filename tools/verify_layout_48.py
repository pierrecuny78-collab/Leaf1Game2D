#!/usr/bin/env python3
"""48 récolte clignotante + boutique unique + pets d'inventaire partout.

Vérifications statiques par lecture du code (MainActivity/Play32/Arena27).
Partie moteur v48 : SKIP propre tant que l'ouvrier moteur n'a pas livré,
puis vérifiée automatiquement dès que les marqueurs v48 apparaissent.
"""
import pathlib, re, sys
root = pathlib.Path(__file__).resolve().parents[1]
J = root / 'app/src/main/java/com/leafvibe/leaf1game2d'
checks, skips = [], []
def ck(n, ok): checks.append((n, bool(ok)))
def skip(n, why): skips.append((n, why))
def read(p):
    f = root / p
    return f.read_text() if f.exists() else ''

main = read('app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java')
play = read('app/src/main/java/com/leafvibe/leaf1game2d/Play32.java')
arena = read('app/src/main/java/com/leafvibe/leaf1game2d/Arena27.java')
eng = read('engine/src/dragons.cpp')

# --- 1. Récolte clignotante au maximum ---
ck('recolte hud royaume', 'drawHarvest48' in main and 'projectHabitat48' in main
   and 'drawHarvestFx48' in main)
ck('recolte seulement plein', 'bank >= cap' in main and 'PLEIN' in main
   and 'Récolter' in main)
ck('recolte pulsation mode calme', 'pulse48()' in main and 'calmMode()' in main)
ck('recolte ops v48 + repli', all(x in main for x in [
   'v48_harvest_one', 'v48_harvest_all_full', 'collect_habitat',
   'harvest48Items', 'arr("habitats")', 'bank_cap']))
ck('recolte compteur tout recolter', 'récolte pleine' in main
   and 'Tout récolter' in main and 'harvest48FullCount' in main)
ck('recolte jauge production', 'income_per_min' in main
   and 'minutes_to_full' in main and 'drawHarvestRank48' in main
   and 'drawHabitatBadge48' in main)

# --- 2. Boutique unique : 1 porte, 7 onglets ---
ck('boutique 7 onglets', all(x in main for x in [
   'SHOP48_TABS', '🥚 Œufs', '🍖 Nourriture', '🎒 Objets', '🏠 Bâtiments',
   '🌳 Décor', '✨ Cosmétiques', '🔁 Échange', 'openBoutique48']))
ck('boutique reutilise catalogues', all(x in main for x in [
   'drawEggShop', 'drawTrade', 'shop16_buy', 'guild_shop_buy',
   'guild16_shop', 'card_shop_buy15', 'drawShopCatalog48',
   'drawShopObjects48']))
# Aucune ancienne porte/libellé de boutique séparée ne doit subsister.
old_doors = re.findall(
    r'"[^"]*(Magasin|Boutique d\'œufs|Boutique guilde|Boutique de guilde'
    r'|Shop \(magasin\)|🛍️ Store|Marché flottant)[^"]*"', main)
ck(f'anciennes portes boutique {len(old_doors)}', len(old_doors) == 0)
# Une seule ouverture directe de SCR_SHOP : celle d'openBoutique48.
ck('une seule porte SCR_SHOP', main.count('goScreen(SCR_SHOP') == 1
   and main.count('goScreen(SCR_TRADE') == 0)
ck('boutique aucun achat reel', 'aucun achat réel' in main
   and 'simulés hors ligne' in main)
ck('recherche boutique onglets', 'shopKeys48' in main
   and 'Boutique › Œufs' in main and 'Boutique › Échange' in main)

# --- 3. Ses pets d'inventaire pour tous les jeux ---
ck('play32 pets possedes api', all(x in play for x in [
   'class OwnedPet48', 'setOwnedPets48', 'myPet48', 'myAvatar48',
   'drawCompanion48', 'Emplacement libre']))
ck('play32 aucun pet invente', 'Aucun pet possédé' in play)
ck('main alimente play32', 'setupPlay48' in main and 'ownedForPlay48' in main
   and 'team48Ids("minigames")' in main)
ck('arena deck ses pets', all(x in arena for x in [
   'ownedCount48', 'freeSlot48', 'ownedElement48', 'ownedIds48',
   'Emplacement libre']) and 'setupArena45' in main
   and 'teamPets48("arena"' in main)
ck('equipes par jeu', all(x in main for x in [
   'TEAM48_GAMES', '"raid"', '"arena"', '"combat"', '"minigames"',
   '"expedition"', 'v48_team_set', 'openTeamPick48', 'team48Usage',
   'Équipes par jeu']))
ck('pet_ids tableau json', 'idsJson48' in main and 'JSONArray' in main
   and '"pet_ids"' in main)
ck('inventaire tris usage', 'Production/h' in main and 'Utilisé dans' in main
   and 'petIncome48' in main)

# --- 4. Expéditions + météo ---
ck('expeditions ecran', all(x in main for x in [
   'SCR_EXPED48', 'drawExpeditions48', 'expeditions48',
   'v48_expedition_start', 'v48_expedition_collect']))
ck('meteo royaume', 'weather48()' in main and 'Météo du jour' in main)

# --- Menu borné + routes ---
ck('menu 14 boutons nav', '14 boutons + nav' in main and all(x in main for x in
   ['"Menu"', '"Royaume"', '"Œufs (Index)"', '"Combat"']))
ui_routes = re.findall(r'\{"([a-z0-9_]+)","(\d)","[^\"]*","[^\"]*"\}', main)
ck(f'routes ui {len(ui_routes)}', len(ui_routes) == 52
   and len({r[0] for r in ui_routes}) == 52
   and 'expeditions48' in {r[0] for r in ui_routes}
   and all(0 <= int(r[1]) <= 4 for r in ui_routes))

# --- Moteur v48 : SKIP tant que non livré par l'ouvrier moteur ---
if '"v48"' not in eng and 'v48_harvest_one' not in eng:
    skip('moteur v48', 'dragons.cpp sans marqueur v48 : UI en repli tolérant')
else:
    ck('moteur v48 ops', all(x in eng for x in [
       'v48_harvest_one', 'v48_harvest_all_full', 'v48_team_set',
       'v48_expedition_start', 'v48_expedition_collect']))

bad = [n for n, ok in checks if not ok]
for n, why in skips:
    print(f'SKIP {n} : {why}')
print(f'verify_layout_48 {len(checks)-len(bad)}/{len(checks)}',
      bad or 'OK', f'({len(skips)} SKIP)' if skips else '')
sys.exit(1 if bad else 0)
