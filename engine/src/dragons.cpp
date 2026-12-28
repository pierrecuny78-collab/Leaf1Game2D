// LeafDragons core — original game, mechanics inspired by dragon-collecting
// games in general. No names, art or assets copied from any existing game.
#include "leaf/dragons.hpp"

#include <algorithm>
#include <array>
#include <cmath>
#include <map>
#include <sstream>
#include <vector>

#include "nlohmann/json.hpp"
#include "spdlog/fmt/fmt.h"
#include "spdlog/sinks/ostream_sink.h"
#include "spdlog/spdlog.h"

namespace leaf::dragons {
namespace {

using nlohmann::json;

// ---------------------------------------------------------------- catalog
struct ElementInfo { const char* id; const char* name; const char* color; const char* color2; };
constexpr std::array<ElementInfo, 10> kElements = {{
    {"feu", "Feu", "#FF7043", "#FFCA28"},
    {"eau", "Eau", "#42A5F5", "#80DEEA"},
    {"nature", "Nature", "#66BB6A", "#DCE775"},
    {"terre", "Terre", "#A1887F", "#FFCC80"},
    {"foudre", "Foudre", "#FFEE58", "#FFA726"},
    {"glace", "Glace", "#B3E5FC", "#FFFFFF"},
    {"lumiere", "Lumière", "#FFF59D", "#FFD54F"},
    {"ombre", "Ombre", "#7E57C2", "#4527A0"},
    {"metal", "Métal", "#B0BEC5", "#ECEFF1"},
    {"esprit", "Esprit", "#F48FB1", "#CE93D8"},
}};
// Element advantage cycle: each beats the next two in this ring.
int element_index(const std::string& id) {
  for (int i = 0; i < 10; ++i) if (id == kElements[i].id) return i;
  return 0;
}
double element_multiplier(int atk, int def) {
  int d = (def - atk + 10) % 10;
  if (d == 1 || d == 2) return 1.5;   // strong
  if (d == 8 || d == 9) return 0.67;  // weak
  return 1.0;
}

struct Species {
  std::string id, name;
  int element, element2;  // element2 = -1 when pure
  int rarity;             // 0 commun .. 4 légendaire
  int hp, atk, def, spd;
  int seed;               // procedural drawing seed
};

std::vector<Species> build_catalog() {
  // 6 original species per element = 60. Names are invented Leaf names.
  static const char* kRoots[10][6] = {
      {"Braiselet", "Flammard", "Cendral", "Pyrolynx", "Vulcania", "Solefyr"},
      {"Gouttelin", "Vaguelune", "Coralys", "Abyssal", "Maréon", "Ondinexx"},
      {"Poussil", "Feuillan", "Sylvaris", "Racinal", "Floréon", "Yggdralis"},
      {"Caillotin", "Terramole", "Rocavel", "Sismor", "Montagnax", "Gaiarth"},
      {"Étincelin", "Voltaris", "Tonnerix", "Foudralys", "Zéphyrion", "Orageon"},
      {"Floconnet", "Givralys", "Cristalune", "Banquisor", "Aurorix", "Zérokelvin"},
      {"Lumignon", "Aurélis", "Soleillon", "Radiance", "Héliodor", "Éclipsia"},
      {"Ombrelin", "Noctalis", "Brumeux", "Éclipson", "Vesperal", "Nébulor"},
      {"Boulonin", "Ferraille", "Acierix", "Titanal", "Chromys", "Orichalque"},
      {"Rêvelin", "Psychalis", "Mirageon", "Astralys", "Éthérion", "Cosmolune"},
  };
  std::vector<Species> out;
  for (int e = 0; e < 10; ++e) {
    for (int i = 0; i < 6; ++i) {
      Species s;
      s.id = fmt::format("{}_{}", kElements[e].id, i);
      s.name = kRoots[e][i];
      s.element = e;
      // The 4th and 6th of each element are hybrids with a neighbour element.
      s.element2 = (i == 3) ? (e + 3) % 10 : (i == 5 ? (e + 7) % 10 : -1);
      s.rarity = (i < 2) ? 0 : (i == 2 ? 1 : (i == 3 ? 2 : (i == 4 ? 3 : 4)));
      int base = 40 + s.rarity * 35 + i * 6;
      s.hp = base * 3;
      s.atk = 12 + s.rarity * 9 + (i % 3) * 3;
      s.def = 8 + s.rarity * 7 + ((i + 1) % 3) * 2;
      s.spd = 10 + ((e * 7 + i * 5) % 18) + s.rarity * 2;
      s.seed = e * 100 + i * 17 + 3;
      out.push_back(s);
    }
  }
  return out;
}
const std::vector<Species>& catalog() {
  static const std::vector<Species> c = build_catalog();
  return c;
}
const Species* find_species(const std::string& id) {
  for (auto& s : catalog()) if (s.id == id) return &s;
  return nullptr;
}
const char* rarity_name(int r) {
  static const char* n[] = {"Commun", "Rare", "Épique", "Mythique", "Légendaire"};
  return n[std::clamp(r, 0, 4)];
}

struct Skill { const char* name; double power; int kind; };  // 0 dmg 1 heal 2 shield 3 poison/burn 4 stun
const std::array<std::array<Skill, 4>, 10>& skills() {
  static const std::array<std::array<Skill, 4>, 10> k = {{
      {{{"Souffle de braise", 1.0, 0}, {"Griffes ardentes", 1.35, 0}, {"Brûlure lente", 0.7, 3}, {"Éruption royale", 2.1, 0}}},
      {{{"Jet d'écume", 1.0, 0}, {"Vague claire", 1.3, 0}, {"Soin de source", 0.9, 1}, {"Tsunami doux", 2.0, 0}}},
      {{{"Lianes vives", 1.0, 0}, {"Épines de ronce", 1.3, 0}, {"Sève régénérante", 0.95, 1}, {"Forêt furieuse", 2.0, 0}}},
      {{{"Jet de cailloux", 1.05, 0}, {"Poing de roc", 1.4, 0}, {"Carapace de pierre", 0.9, 2}, {"Séisme miniature", 2.05, 0}}},
      {{{"Décharge vive", 1.05, 0}, {"Arc voltaïque", 1.4, 0}, {"Paralysie éclair", 0.6, 4}, {"Tempête de foudre", 2.1, 0}}},
      {{{"Souffle givré", 1.0, 0}, {"Éclats de glace", 1.35, 0}, {"Gel profond", 0.6, 4}, {"Blizzard royal", 2.05, 0}}},
      {{{"Rayon doré", 1.05, 0}, {"Aube éclatante", 1.35, 0}, {"Lumière soignante", 1.0, 1}, {"Soleil levant", 2.1, 0}}},
      {{{"Griffe d'ombre", 1.05, 0}, {"Brume noire", 1.35, 0}, {"Poison de nuit", 0.75, 3}, {"Éclipse totale", 2.1, 0}}},
      {{{"Aile d'acier", 1.05, 0}, {"Charge chromée", 1.4, 0}, {"Armure miroir", 0.95, 2}, {"Pluie de lames", 2.05, 0}}},
      {{{"Onde de rêve", 1.05, 0}, {"Mirage frappant", 1.35, 0}, {"Hypnose douce", 0.6, 4}, {"Nova astrale", 2.15, 0}}},
  }};
  return k;
}

struct Building { const char* id; const char* name; const char* desc; int base_cost; };
constexpr std::array<Building, 6> kBuildings = {{
    {"ferme", "Ferme de nourriture", "Produit de la nourriture chaque minute.", 300},
    {"nurserie", "Nurserie", "Les œufs éclosent plus vite.", 500},
    {"temple", "Temple d'évolution", "Évolutions moins chères, dragons plus forts.", 800},
    {"tour", "Tour de combat", "Bonus d'attaque en bataille.", 800},
    {"portail", "Portail d'expéditions", "Expéditions plus longues et rentables.", 1000},
    {"boutique", "Boutique du royaume", "Prix de la boutique réduits.", 600},
}};

// ---------------------------------------------------------------- state
struct Dragon {
  int id; std::string species, name;
  int level = 1, xp = 0, stage = 0;  // 0 bébé 1 jeune 2 adulte
  bool fav = false;
  int habitat = -1;                   // element index housed in, -1 = réserve
};
struct Egg { int id; std::string species; int64_t ready_at = 0, total = 60; };
struct Expedition { int dragon_id = -1; int64_t ends_at = 0; int kind = 0; };

struct Game {
  int schema = 3;
  std::string profile = "Royaume";
  int64_t gold = 1500, food = 300, gems = 25;
  int player_level = 1, player_xp = 0;
  std::vector<Dragon> dragons;
  std::vector<Egg> eggs;
  int breed_a = -1, breed_b = -1;
  int64_t breed_ready_at = 0;
  std::array<int, 10> habitats{};      // level, 0 = locked
  std::map<std::string, int> buildings;
  std::array<int, 48> stars{};         // adventure 6 islands x 8
  int arena_points = 0, arena_wins = 0;
  std::vector<Expedition> expeditions;
  int64_t last_seen = 0, chest_ready_at = 0, wheel_ready_at = 0;
  std::string quest_day;
  std::map<std::string, int> quest_progress;
  std::vector<std::string> quest_claimed;
  int64_t hatched = 0, bred = 0, battles_won = 0, battles_played = 0;
  bool tutorial_done = false, migrated_old = false;
  uint64_t rng_state = 88172645463325252ULL;
  int next_id = 1;
};

Game g;
bool g_started = false;

std::ostringstream g_log_stream;
std::shared_ptr<spdlog::logger> logger() {
  static auto lg = [] {
    auto sink = std::make_shared<spdlog::sinks::ostream_sink_mt>(g_log_stream);
    auto l = std::make_shared<spdlog::logger>("leafdragons", sink);
    l->set_pattern("[%H:%M:%S] %v");
    return l;
  }();
  return lg;
}

uint64_t rng_next() {  // xorshift64*
  uint64_t x = g.rng_state;
  x ^= x >> 12; x ^= x << 25; x ^= x >> 27;
  g.rng_state = x;
  return x * 2685821657736338717ULL;
}
int rng_int(int n) { return n <= 1 ? 0 : int(rng_next() % uint64_t(n)); }
bool rng_chance(int percent) { return rng_int(100) < percent; }

Dragon* find_dragon(int id) {
  for (auto& d : g.dragons) if (d.id == id) return &d;
  return nullptr;
}
int building_level(const char* id) {
  auto it = g.buildings.find(id);
  return it == g.buildings.end() ? 0 : it->second;
}
int habitat_capacity(int level) { return level <= 0 ? 0 : 2 + level; }
int housed_count(int element) {
  int n = 0;
  for (auto& d : g.dragons) if (d.habitat == element) ++n;
  return n;
}
int dragon_power(const Dragon& d) {
  const Species* s = find_species(d.species);
  if (!s) return 0;
  return int((s->hp / 3 + s->atk * 2 + s->def + s->spd) * (1.0 + (d.level - 1) * 0.12) *
             (1.0 + d.stage * 0.35));
}
int xp_for_level(int level) { return 40 + level * 35; }
void gain_player_xp(int xp) {
  g.player_xp += xp;
  while (g.player_xp >= xp_for_level(g.player_level)) {
    g.player_xp -= xp_for_level(g.player_level);
    ++g.player_level;
    g.gems += 3;
    logger()->info("Niveau du royaume {} ! +3 gemmes", g.player_level);
  }
}
void quest_bump(const char* id, int n = 1) { g.quest_progress[id] += n; }

void new_game(int64_t now) {
  g = Game{};
  g.habitats[0] = 1;  // feu
  g.habitats[2] = 1;  // nature
  g.buildings["ferme"] = 1;
  g.last_seen = now;
  g.chest_ready_at = now;
  auto add = [&](const char* sp, const char* name, int habitat) {
    Dragon d; d.id = g.next_id++; d.species = sp; d.name = name; d.habitat = habitat;
    g.dragons.push_back(d);
  };
  add("feu_0", "Braiselet", 0);
  add("nature_0", "Poussil", 2);
  add("eau_0", "Gouttelin", -1);
  g_started = true;
}

// Offline / elapsed production, capped at 8 hours.
void tick(int64_t now) {
  if (!g_started) new_game(now);
  if (g.last_seen == 0) g.last_seen = now;
  int64_t elapsed = std::clamp<int64_t>(now - g.last_seen, 0, 8 * 3600);
  if (elapsed >= 60) {
    int64_t minutes = elapsed / 60;
    int64_t gold_gain = 0;
    for (auto& d : g.dragons) {
      if (d.habitat >= 0) gold_gain += minutes * (2 + d.level + d.stage * 3);
    }
    int64_t food_gain = minutes * (2 + building_level("ferme") * 3);
    g.gold += gold_gain;
    g.food += food_gain;
    if (gold_gain || food_gain)
      logger()->info("Production : +{} or, +{} nourriture", gold_gain, food_gain);
    g.last_seen = now - (elapsed % 60);
  }
}

// ---------------------------------------------------------------- save
json save_json() {
  json j;
  j["schema"] = g.schema;
  j["profile"] = g.profile;
  j["gold"] = g.gold; j["food"] = g.food; j["gems"] = g.gems;
  j["player_level"] = g.player_level; j["player_xp"] = g.player_xp;
  j["dragons"] = json::array();
  for (auto& d : g.dragons)
    j["dragons"].push_back({{"id", d.id}, {"species", d.species}, {"name", d.name},
                            {"level", d.level}, {"xp", d.xp}, {"stage", d.stage},
                            {"fav", d.fav}, {"habitat", d.habitat}});
  j["eggs"] = json::array();
  for (auto& e : g.eggs)
    j["eggs"].push_back({{"id", e.id}, {"species", e.species},
                         {"ready_at", e.ready_at}, {"total", e.total}});
  j["breed"] = {{"a", g.breed_a}, {"b", g.breed_b}, {"ready_at", g.breed_ready_at}};
  j["habitats"] = g.habitats;
  j["buildings"] = g.buildings;
  j["stars"] = g.stars;
  j["arena_points"] = g.arena_points; j["arena_wins"] = g.arena_wins;
  j["expeditions"] = json::array();
  for (auto& e : g.expeditions)
    j["expeditions"].push_back({{"dragon_id", e.dragon_id}, {"ends_at", e.ends_at}, {"kind", e.kind}});
  j["last_seen"] = g.last_seen;
  j["chest_ready_at"] = g.chest_ready_at;
  j["wheel_ready_at"] = g.wheel_ready_at;
  j["quest_day"] = g.quest_day;
  j["quest_progress"] = g.quest_progress;
  j["quest_claimed"] = g.quest_claimed;
  j["hatched"] = g.hatched; j["bred"] = g.bred;
  j["battles_won"] = g.battles_won; j["battles_played"] = g.battles_played;
  j["tutorial_done"] = g.tutorial_done;
  j["migrated_old"] = g.migrated_old;
  j["rng_state"] = g.rng_state;
  j["next_id"] = g.next_id;
  return j;
}

bool load_json(const json& j) {
  try {
    Game ng;
    ng.schema = j.value("schema", 3);
    ng.profile = j.value("profile", std::string("Royaume"));
    ng.gold = j.value("gold", int64_t(1500));
    ng.food = j.value("food", int64_t(300));
    ng.gems = j.value("gems", int64_t(25));
    ng.player_level = j.value("player_level", 1);
    ng.player_xp = j.value("player_xp", 0);
    for (auto& dj : j.value("dragons", json::array())) {
      Dragon d;
      d.id = dj.value("id", 0);
      d.species = dj.value("species", std::string("feu_0"));
      if (!find_species(d.species)) continue;
      d.name = dj.value("name", std::string("Dragon"));
      d.level = std::clamp(dj.value("level", 1), 1, 50);
      d.xp = dj.value("xp", 0);
      d.stage = std::clamp(dj.value("stage", 0), 0, 2);
      d.fav = dj.value("fav", false);
      d.habitat = dj.value("habitat", -1);
      ng.dragons.push_back(d);
    }
    for (auto& ej : j.value("eggs", json::array())) {
      Egg e; e.id = ej.value("id", 0);
      e.species = ej.value("species", std::string("feu_0"));
      if (!find_species(e.species)) continue;
      e.ready_at = ej.value("ready_at", int64_t(0));
      e.total = ej.value("total", int64_t(60));
      ng.eggs.push_back(e);
    }
    auto breed = j.value("breed", json::object());
    ng.breed_a = breed.value("a", -1);
    ng.breed_b = breed.value("b", -1);
    ng.breed_ready_at = breed.value("ready_at", int64_t(0));
    auto hab = j.value("habitats", json::array());
    for (size_t i = 0; i < std::min<size_t>(hab.size(), 10); ++i)
      ng.habitats[i] = hab[i].get<int>();
    ng.buildings = j.value("buildings", std::map<std::string, int>{});
    auto stars = j.value("stars", json::array());
    for (size_t i = 0; i < std::min<size_t>(stars.size(), 48); ++i)
      ng.stars[i] = stars[i].get<int>();
    ng.arena_points = j.value("arena_points", 0);
    ng.arena_wins = j.value("arena_wins", 0);
    for (auto& ej : j.value("expeditions", json::array())) {
      Expedition e;
      e.dragon_id = ej.value("dragon_id", -1);
      e.ends_at = ej.value("ends_at", int64_t(0));
      e.kind = ej.value("kind", 0);
      ng.expeditions.push_back(e);
    }
    ng.last_seen = j.value("last_seen", int64_t(0));
    ng.chest_ready_at = j.value("chest_ready_at", int64_t(0));
    ng.wheel_ready_at = j.value("wheel_ready_at", int64_t(0));
    ng.quest_day = j.value("quest_day", std::string(""));
    ng.quest_progress = j.value("quest_progress", std::map<std::string, int>{});
    ng.quest_claimed = j.value("quest_claimed", std::vector<std::string>{});
    ng.hatched = j.value("hatched", int64_t(0));
    ng.bred = j.value("bred", int64_t(0));
    ng.battles_won = j.value("battles_won", int64_t(0));
    ng.battles_played = j.value("battles_played", int64_t(0));
    ng.tutorial_done = j.value("tutorial_done", false);
    ng.migrated_old = j.value("migrated_old", false);
    ng.rng_state = j.value("rng_state", uint64_t(88172645463325252ULL));
    if (ng.rng_state == 0) ng.rng_state = 88172645463325252ULL;
    ng.next_id = j.value("next_id", 1);
    for (auto& d : ng.dragons) ng.next_id = std::max(ng.next_id, d.id + 1);
    for (auto& e : ng.eggs) ng.next_id = std::max(ng.next_id, e.id + 1);
    if (ng.dragons.empty() && ng.eggs.empty()) return false;
    g = ng;
    g_started = true;
    return true;
  } catch (...) {
    return false;
  }
}

// ---------------------------------------------------------------- battle
struct Fighter {
  std::string name, species;
  int element = 0, level = 1, stage = 0, dragon_id = -1;
  int hp = 1, max_hp = 1, atk = 1, def = 1, spd = 1;
  int shield = 0, poison_turns = 0, stun_turns = 0;
  bool alive() const { return hp > 0; }
};
struct Battle {
  bool active = false;
  std::string mode;       // aventure / arene / boss
  int level_index = 0;    // adventure level or arena tier
  std::vector<Fighter> player, enemy;
  std::vector<std::string> log;
  int turn = 0;
  bool finished = false, won = false;
};
Battle g_battle;

Fighter make_fighter(const Dragon& d) {
  const Species* s = find_species(d.species);
  Fighter f;
  f.name = d.name; f.species = d.species; f.element = s->element;
  f.level = d.level; f.stage = d.stage; f.dragon_id = d.id;
  double scale = (1.0 + (d.level - 1) * 0.14) * (1.0 + d.stage * 0.4);
  f.max_hp = f.hp = int(s->hp * scale);
  f.atk = int(s->atk * scale) + building_level("tour") * 2;
  f.def = int(s->def * scale);
  f.spd = s->spd + d.level / 3;
  return f;
}
Fighter make_enemy(int power_level, int element_hint) {
  // Pick a species whose rarity grows with the requested power level.
  int rarity_cap = std::clamp(power_level / 6, 0, 4);
  std::vector<const Species*> pool;
  for (auto& s : catalog())
    if (s.rarity <= rarity_cap && (element_hint < 0 || s.element == element_hint)) pool.push_back(&s);
  const Species* s = pool[rng_int(int(pool.size()))];
  Dragon d; d.id = -1; d.species = s->id; d.name = s->name;
  d.level = std::clamp(power_level, 1, 50);
  d.stage = power_level >= 12 ? 2 : (power_level >= 5 ? 1 : 0);
  Fighter f = make_fighter(d);
  f.dragon_id = -1;
  return f;
}
bool team_alive(const std::vector<Fighter>& t) {
  for (auto& f : t) if (f.alive()) return true;
  return false;
}
Fighter* first_alive(std::vector<Fighter>& t) {
  for (auto& f : t) if (f.alive()) return &f;
  return nullptr;
}
void battle_log(const std::string& s) {
  g_battle.log.push_back(s);
  if (g_battle.log.size() > 14) g_battle.log.erase(g_battle.log.begin());
}
void apply_hit(Fighter& atk, Fighter& def, const Skill& skill) {
  if (skill.kind == 1) {  // heal weakest ally handled by caller target=self team
    int heal = int(atk.max_hp * 0.22 * skill.power);
    def.hp = std::min(def.max_hp, def.hp + heal);
    battle_log(fmt::format("{} soigne {} (+{} PV)", atk.name, def.name, heal));
    return;
  }
  if (skill.kind == 2) {
    int sh = int(atk.max_hp * 0.25 * skill.power);
    def.shield += sh;
    battle_log(fmt::format("{} protège {} (bouclier {})", atk.name, def.name, sh));
    return;
  }
  double mult = element_multiplier(atk.element, def.element);
  double raw = atk.atk * 2.2 * skill.power * mult * (0.9 + rng_int(21) / 100.0);
  int dmg = std::max(1, int(raw - def.def * 0.55));
  int absorbed = std::min(def.shield, dmg);
  def.shield -= absorbed;
  dmg -= absorbed;
  def.hp = std::max(0, def.hp - dmg);
  std::string note = mult > 1.2 ? " Super efficace !" : (mult < 0.8 ? " Peu efficace…" : "");
  battle_log(fmt::format("{} utilise {} sur {} : -{} PV{}", atk.name, skill.name, def.name, dmg, note));
  if (skill.kind == 3 && def.alive()) { def.poison_turns = 3; battle_log(fmt::format("{} est empoisonné/brûlé !", def.name)); }
  if (skill.kind == 4 && def.alive() && rng_chance(65)) { def.stun_turns = 1; battle_log(fmt::format("{} est étourdi !", def.name)); }
  if (!def.alive()) battle_log(fmt::format("{} est K.O. !", def.name));
}
void fighter_upkeep(Fighter& f) {
  if (f.alive() && f.poison_turns > 0) {
    int dmg = std::max(1, f.max_hp / 12);
    f.hp = std::max(0, f.hp - dmg);
    --f.poison_turns;
    battle_log(fmt::format("{} souffre du poison : -{} PV", f.name, dmg));
  }
}

// ---------------------------------------------------------------- quests
struct Quest { const char* id; const char* name; int goal; int gold; int gems; };
constexpr std::array<Quest, 6> kQuests = {{
    {"feed", "Nourrir tes dragons 5 fois", 5, 200, 0},
    {"battle", "Gagner 2 combats", 2, 300, 1},
    {"hatch", "Faire éclore 1 œuf", 1, 250, 1},
    {"breed", "Lancer 1 reproduction", 1, 200, 0},
    {"collect", "Récolter la production 3 fois", 3, 150, 0},
    {"expedition", "Terminer 1 expédition", 1, 350, 2},
}};
std::string day_string(int64_t now) {
  // UTC day bucket, enough for daily quests.
  return fmt::format("{}", now / 86400);
}
void ensure_quest_day(int64_t now) {
  std::string day = day_string(now);
  if (g.quest_day != day) {
    g.quest_day = day;
    g.quest_progress.clear();
    g.quest_claimed.clear();
  }
}

// ---------------------------------------------------------------- snapshot
json fighter_json(const Fighter& f) {
  return {{"name", f.name}, {"species", f.species}, {"element", f.element},
          {"level", f.level}, {"stage", f.stage}, {"hp", f.hp}, {"max_hp", f.max_hp},
          {"shield", f.shield}, {"dragon_id", f.dragon_id}};
}
json snapshot(int64_t now) {
  ensure_quest_day(now);
  json s;
  s["profile"] = g.profile;
  s["gold"] = g.gold; s["food"] = g.food; s["gems"] = g.gems;
  s["player_level"] = g.player_level; s["player_xp"] = g.player_xp;
  s["player_xp_next"] = xp_for_level(g.player_level);
  s["tutorial_done"] = g.tutorial_done;
  s["now"] = now;
  s["elements"] = json::array();
  for (auto& e : kElements)
    s["elements"].push_back({{"id", e.id}, {"name", e.name}, {"color", e.color}, {"color2", e.color2}});
  s["catalog"] = json::array();
  for (auto& sp : catalog())
    s["catalog"].push_back({{"id", sp.id}, {"name", sp.name}, {"element", sp.element},
                            {"element2", sp.element2}, {"rarity", sp.rarity},
                            {"rarity_name", rarity_name(sp.rarity)}, {"hp", sp.hp},
                            {"atk", sp.atk}, {"def", sp.def}, {"spd", sp.spd}, {"seed", sp.seed}});
  s["skills"] = json::array();
  for (int e = 0; e < 10; ++e) {
    json arr = json::array();
    for (auto& sk : skills()[e]) arr.push_back({{"name", sk.name}, {"power", sk.power}, {"kind", sk.kind}});
    s["skills"].push_back(arr);
  }
  s["dragons"] = json::array();
  for (auto& d : g.dragons) {
    const Species* sp = find_species(d.species);
    s["dragons"].push_back({{"id", d.id}, {"species", d.species}, {"name", d.name},
                            {"level", d.level}, {"xp", d.xp}, {"xp_next", xp_for_level(d.level)},
                            {"stage", d.stage}, {"fav", d.fav}, {"habitat", d.habitat},
                            {"element", sp ? sp->element : 0}, {"rarity", sp ? sp->rarity : 0},
                            {"power", dragon_power(d)},
                            {"feed_cost", 10 + d.level * 8},
                            {"evolve_cost", d.stage >= 2 ? 0 : (d.stage == 0 ? 500 : 1500) - building_level("temple") * 60}});
  }
  s["eggs"] = json::array();
  for (auto& e : g.eggs) {
    const Species* sp = find_species(e.species);
    s["eggs"].push_back({{"id", e.id}, {"species", e.species},
                         {"element", sp ? sp->element : 0}, {"rarity", sp ? sp->rarity : 0},
                         {"ready_in", std::max<int64_t>(0, e.ready_at - now)}, {"total", e.total}});
  }
  s["breed"] = {{"a", g.breed_a}, {"b", g.breed_b},
                {"ready_in", g.breed_a < 0 ? 0 : std::max<int64_t>(0, g.breed_ready_at - now)}};
  s["habitats"] = json::array();
  for (int e = 0; e < 10; ++e) {
    int lvl = g.habitats[e];
    s["habitats"].push_back({{"element", e}, {"level", lvl},
                             {"capacity", habitat_capacity(lvl)}, {"housed", housed_count(e)},
                             {"buy_cost", 400 + e * 150}, {"upgrade_cost", lvl <= 0 ? 0 : 350 * lvl}});
  }
  s["buildings"] = json::array();
  for (auto& b : kBuildings) {
    int lvl = building_level(b.id);
    s["buildings"].push_back({{"id", b.id}, {"name", b.name}, {"desc", b.desc},
                              {"level", lvl}, {"cost", lvl >= 5 ? 0 : b.base_cost * (lvl + 1)}});
  }
  s["stars"] = g.stars;
  int total_stars = 0; for (int v : g.stars) total_stars += v;
  s["total_stars"] = total_stars;
  s["arena_points"] = g.arena_points; s["arena_wins"] = g.arena_wins;
  s["arena_league"] = g.arena_points >= 900 ? "Légende" : g.arena_points >= 600 ? "Diamant" :
                      g.arena_points >= 350 ? "Or" : g.arena_points >= 150 ? "Argent" : "Bronze";
  s["expeditions"] = json::array();
  for (auto& e : g.expeditions)
    s["expeditions"].push_back({{"dragon_id", e.dragon_id}, {"kind", e.kind},
                                {"ready_in", std::max<int64_t>(0, e.ends_at - now)}});
  s["chest_ready_in"] = std::max<int64_t>(0, g.chest_ready_at - now);
  s["wheel_ready_in"] = std::max<int64_t>(0, g.wheel_ready_at - now);
  s["quests"] = json::array();
  for (auto& q : kQuests) {
    int prog = 0;
    auto it = g.quest_progress.find(q.id);
    if (it != g.quest_progress.end()) prog = it->second;
    bool claimed = std::find(g.quest_claimed.begin(), g.quest_claimed.end(), q.id) != g.quest_claimed.end();
    s["quests"].push_back({{"id", q.id}, {"name", q.name}, {"goal", q.goal},
                           {"progress", std::min(prog, q.goal)}, {"gold", q.gold},
                           {"gems", q.gems}, {"claimed", claimed}});
  }
  s["stats"] = {{"hatched", g.hatched}, {"bred", g.bred},
                {"battles_won", g.battles_won}, {"battles_played", g.battles_played},
                {"species_owned", 0}};
  {
    std::vector<std::string> owned;
    for (auto& d : g.dragons)
      if (std::find(owned.begin(), owned.end(), d.species) == owned.end()) owned.push_back(d.species);
    s["stats"]["species_owned"] = int(owned.size());
  }
  s["counters"] = {{"species", int(catalog().size())}, {"elements", 10},
                   {"rarities", 5}, {"skills", 40}, {"habitats", 10},
                   {"buildings", 6}, {"adventure_levels", 48}};
  if (g_battle.active) {
    json b;
    b["mode"] = g_battle.mode;
    b["level_index"] = g_battle.level_index;
    b["turn"] = g_battle.turn;
    b["finished"] = g_battle.finished;
    b["won"] = g_battle.won;
    b["player"] = json::array();
    for (auto& f : g_battle.player) b["player"].push_back(fighter_json(f));
    b["enemy"] = json::array();
    for (auto& f : g_battle.enemy) b["enemy"].push_back(fighter_json(f));
    b["log"] = g_battle.log;
    s["battle"] = b;
  }
  // Last journal lines for the in-game journal screen.
  std::string log_text = g_log_stream.str();
  if (log_text.size() > 4000) log_text = log_text.substr(log_text.size() - 4000);
  s["journal"] = log_text;
  s["save"] = save_json().dump();
  return s;
}

json respond(bool ok, const std::string& msg, int64_t now) {
  return {{"ok", ok}, {"msg", msg}, {"state", snapshot(now)}};
}

// Breeding outcome: species matching either parent element; hybrids of the
// two elements are favoured, rarity is a weighted roll boosted by parents.
std::string breed_outcome(const Dragon& a, const Dragon& b) {
  const Species* sa = find_species(a.species);
  const Species* sb = find_species(b.species);
  int ea = sa->element, eb = sb->element;
  int roll = rng_int(100);
  int parent_bonus = (sa->rarity + sb->rarity) * 2;
  int want_rarity = roll < 45 - parent_bonus ? 0 : roll < 72 - parent_bonus ? 1 :
                    roll < 88 - parent_bonus ? 2 : roll < 97 - parent_bonus ? 3 : 4;
  std::vector<const Species*> pool;
  for (auto& s : catalog()) {
    bool match = s.element == ea || s.element == eb || s.element2 == ea || s.element2 == eb;
    if (match && s.rarity == want_rarity) pool.push_back(&s);
  }
  if (pool.empty())
    for (auto& s : catalog())
      if (s.element == ea || s.element == eb) pool.push_back(&s);
  return pool[rng_int(int(pool.size()))]->id;
}
int egg_seconds(const Species* s) {
  int base = 45 + s->rarity * 90;
  int nursery = building_level("nurserie");
  return std::max(15, base - nursery * 10);
}

// ---------------------------------------------------------------- commands
void start_battle(const std::string& mode, int level_index, const std::vector<int>& team_ids) {
  g_battle = Battle{};
  g_battle.active = true;
  g_battle.mode = mode;
  g_battle.level_index = level_index;
  std::vector<Dragon*> team;
  for (int id : team_ids) if (auto* d = find_dragon(id)) team.push_back(d);
  if (team.empty()) {
    std::vector<Dragon*> sorted;
    for (auto& d : g.dragons) sorted.push_back(&d);
    std::sort(sorted.begin(), sorted.end(),
              [](Dragon* a, Dragon* b) { return dragon_power(*a) > dragon_power(*b); });
    for (size_t i = 0; i < std::min<size_t>(sorted.size(), 3); ++i) team.push_back(sorted[i]);
  }
  for (auto* d : team) g_battle.player.push_back(make_fighter(*d));
  int enemy_level = mode == "aventure" ? 1 + level_index / 2
                    : mode == "boss" ? 8 + g.player_level
                                     : 2 + g.arena_points / 60 + rng_int(3);
  int enemy_count = mode == "boss" ? 1 : 3;
  for (int i = 0; i < enemy_count; ++i) {
    Fighter e = make_enemy(enemy_level + rng_int(2), -1);
    if (mode == "boss") { e.max_hp = e.hp = e.max_hp * 3; e.name = "Gardien " + e.name; }
    g_battle.enemy.push_back(e);
  }
  ++g.battles_played;
  battle_log(fmt::format("Combat {} : à toi de jouer !", mode));
}

void finish_battle_if_done(int64_t now) {
  if (!g_battle.active || g_battle.finished) return;
  bool p = team_alive(g_battle.player), e = team_alive(g_battle.enemy);
  if (p && e) return;
  g_battle.finished = true;
  g_battle.won = p && !e;
  if (g_battle.won) {
    ++g.battles_won;
    quest_bump("battle");
    int gold = 120, food = 40, xp = 30;
    if (g_battle.mode == "aventure") {
      int idx = std::clamp(g_battle.level_index, 0, 47);
      int alive = 0;
      for (auto& f : g_battle.player) if (f.alive()) ++alive;
      int stars = std::clamp(alive, 1, 3);
      if (stars > g.stars[idx]) g.stars[idx] = stars;
      gold += idx * 15; xp += idx * 3;
    } else if (g_battle.mode == "arene") {
      g.arena_points += 30; ++g.arena_wins; gold += 150;
      if (rng_chance(30)) g.gems += 1;
    } else if (g_battle.mode == "boss") {
      gold += 600; g.gems += 3; xp += 80;
    }
    g.gold += gold; g.food += food;
    gain_player_xp(xp);
    for (auto& f : g_battle.player)
      if (auto* d = find_dragon(f.dragon_id)) {
        d->xp += 25;
        while (d->xp >= xp_for_level(d->level) && d->level < 50) {
          d->xp -= xp_for_level(d->level); ++d->level;
        }
      }
    battle_log(fmt::format("Victoire ! +{} or, +{} nourriture, +{} XP", gold, food, xp));
    logger()->info("Combat gagné ({}) +{} or", g_battle.mode, gold);
  } else {
    g.gold += 20;
    battle_log("Défaite… +20 or de consolation. Nourris tes dragons et réessaie !");
  }
  (void)now;
}

}  // namespace

void reset_game() {
  g = Game{};
  g_battle = Battle{};
  g_started = false;
}
std::string export_save() { return save_json().dump(); }
bool import_save(const std::string& save_json_text) {
  try { return load_json(json::parse(save_json_text)); } catch (...) { return false; }
}

std::string handle_command(const std::string& command_json) {
  json cmd;
  try { cmd = json::parse(command_json); } catch (...) { cmd = json::object(); }
  std::string op = cmd.value("op", std::string("state"));
  int64_t now = cmd.value("now", int64_t(0));
  try {
    if (op == "load") {
      std::string save = cmd.value("save", std::string(""));
      if (!save.empty() && import_save(save)) {
        tick(now);
        return respond(true, "Partie chargée", now).dump();
      }
      new_game(now);
      return respond(true, "Nouveau royaume créé", now).dump();
    }
    if (op == "new_game") {
      new_game(now);
      g.profile = cmd.value("profile", std::string("Royaume"));
      return respond(true, "Nouveau royaume créé", now).dump();
    }
    if (!g_started) new_game(now);
    tick(now);
    ensure_quest_day(now);

    if (op == "state" || op == "tick") return respond(true, "", now).dump();

    if (op == "migrate_old") {
      if (g.migrated_old) return respond(false, "Ancienne progression déjà migrée", now).dump();
      int coins = cmd.value("coins", 0), xp = cmd.value("xp", 0);
      int level = cmd.value("level", 1), eggs = cmd.value("eggs", 0), hatched = cmd.value("hatched", 0);
      g.gold += coins;
      g.player_level = std::max(g.player_level, level);
      gain_player_xp(xp);
      for (int i = 0; i < std::min(eggs, 5); ++i) {
        Egg e; e.id = g.next_id++;
        e.species = catalog()[rng_int(int(catalog().size()))].id;
        e.total = 60; e.ready_at = now + 60;
        g.eggs.push_back(e);
      }
      g.hatched += hatched;
      g.migrated_old = true;
      logger()->info("Migration ancienne partie : +{} or, niveau {}", coins, level);
      return respond(true, fmt::format("Ancienne progression récupérée : +{} or, niveau {}", coins, g.player_level), now).dump();
    }
    if (op == "tutorial_done") { g.tutorial_done = true; return respond(true, "", now).dump(); }
    if (op == "set_profile") { g.profile = cmd.value("profile", g.profile); return respond(true, "Profil renommé", now).dump(); }

    if (op == "collect") {
      // Production already accrued by tick(); collect gives a small bonus
      // and counts for the daily quest.
      int64_t bonus = 10 + g.player_level * 2;
      g.gold += bonus;
      quest_bump("collect");
      return respond(true, fmt::format("Production récoltée : +{} or bonus", bonus), now).dump();
    }
    if (op == "buy_habitat") {
      int e = std::clamp(cmd.value("element", 0), 0, 9);
      if (g.habitats[e] > 0) return respond(false, "Habitat déjà construit", now).dump();
      int cost = 400 + e * 150;
      if (g.gold < cost) return respond(false, fmt::format("Il faut {} or", cost), now).dump();
      g.gold -= cost; g.habitats[e] = 1;
      gain_player_xp(20);
      return respond(true, fmt::format("Habitat {} construit !", kElements[e].name), now).dump();
    }
    if (op == "upgrade_habitat") {
      int e = std::clamp(cmd.value("element", 0), 0, 9);
      if (g.habitats[e] <= 0) return respond(false, "Habitat non construit", now).dump();
      if (g.habitats[e] >= 5) return respond(false, "Habitat au maximum", now).dump();
      int cost = 350 * g.habitats[e];
      if (g.gold < cost) return respond(false, fmt::format("Il faut {} or", cost), now).dump();
      g.gold -= cost; ++g.habitats[e];
      return respond(true, fmt::format("Habitat {} niveau {}", kElements[e].name, g.habitats[e]), now).dump();
    }
    if (op == "house") {
      Dragon* d = find_dragon(cmd.value("dragon_id", -1));
      int e = cmd.value("element", -1);
      if (!d) return respond(false, "Dragon introuvable", now).dump();
      if (e < 0) { d->habitat = -1; return respond(true, d->name + " retourne à la réserve", now).dump(); }
      e = std::clamp(e, 0, 9);
      if (g.habitats[e] <= 0) return respond(false, "Habitat non construit", now).dump();
      if (housed_count(e) >= habitat_capacity(g.habitats[e]) && d->habitat != e)
        return respond(false, "Habitat plein : améliore-le", now).dump();
      d->habitat = e;
      return respond(true, fmt::format("{} vit maintenant dans l'habitat {}", d->name, kElements[e].name), now).dump();
    }
    if (op == "feed") {
      Dragon* d = find_dragon(cmd.value("dragon_id", -1));
      if (!d) return respond(false, "Dragon introuvable", now).dump();
      int cost = 10 + d->level * 8;
      if (g.food < cost) return respond(false, fmt::format("Il faut {} nourriture (ferme !)", cost), now).dump();
      g.food -= cost;
      d->xp += 30;
      bool leveled = false;
      while (d->xp >= xp_for_level(d->level) && d->level < 50) {
        d->xp -= xp_for_level(d->level); ++d->level; leveled = true;
      }
      quest_bump("feed");
      gain_player_xp(4);
      return respond(true, leveled ? fmt::format("{} passe niveau {} !", d->name, d->level)
                                   : fmt::format("{} mange avec appétit (+30 XP)", d->name), now).dump();
    }
    if (op == "evolve") {
      Dragon* d = find_dragon(cmd.value("dragon_id", -1));
      if (!d) return respond(false, "Dragon introuvable", now).dump();
      if (d->stage >= 2) return respond(false, "Déjà adulte", now).dump();
      int need_level = d->stage == 0 ? 4 : 10;
      if (d->level < need_level)
        return respond(false, fmt::format("Il faut le niveau {} pour évoluer", need_level), now).dump();
      int cost = (d->stage == 0 ? 500 : 1500) - building_level("temple") * 60;
      if (g.gold < cost) return respond(false, fmt::format("Il faut {} or", cost), now).dump();
      g.gold -= cost; ++d->stage;
      gain_player_xp(25);
      logger()->info("{} évolue (stade {})", d->name, d->stage);
      return respond(true, fmt::format("{} évolue ! Stade {}", d->name, d->stage == 1 ? "jeune" : "adulte"), now).dump();
    }
    if (op == "rename") {
      Dragon* d = find_dragon(cmd.value("dragon_id", -1));
      std::string name = cmd.value("name", std::string(""));
      if (!d || name.empty() || name.size() > 24) return respond(false, "Nom invalide", now).dump();
      d->name = name;
      return respond(true, "Dragon renommé : " + name, now).dump();
    }
    if (op == "favorite") {
      Dragon* d = find_dragon(cmd.value("dragon_id", -1));
      if (!d) return respond(false, "Dragon introuvable", now).dump();
      d->fav = !d->fav;
      return respond(true, d->fav ? d->name + " est favori" : d->name + " n'est plus favori", now).dump();
    }
    if (op == "release") {
      int id = cmd.value("dragon_id", -1);
      Dragon* d = find_dragon(id);
      if (!d) return respond(false, "Dragon introuvable", now).dump();
      if (g.dragons.size() <= 3) return respond(false, "Garde au moins 3 dragons", now).dump();
      int gain = 50 + dragon_power(*d);
      std::string name = d->name;
      g.dragons.erase(std::remove_if(g.dragons.begin(), g.dragons.end(),
                                     [&](const Dragon& x) { return x.id == id; }), g.dragons.end());
      g.gold += gain;
      return respond(true, fmt::format("{} repart en liberté : +{} or", name, gain), now).dump();
    }
    if (op == "breed_start") {
      if (g.breed_a >= 0) return respond(false, "Une reproduction est déjà en cours", now).dump();
      Dragon* a = find_dragon(cmd.value("a", -1));
      Dragon* b = find_dragon(cmd.value("b", -1));
      if (!a || !b || a->id == b->id) return respond(false, "Choisis deux dragons différents", now).dump();
      if (a->stage < 1 || b->stage < 1)
        return respond(false, "Les deux dragons doivent être au moins jeunes (évolution niveau 4)", now).dump();
      int cost = 100;
      if (g.gold < cost) return respond(false, "Il faut 100 or", now).dump();
      g.gold -= cost;
      g.breed_a = a->id; g.breed_b = b->id;
      g.breed_ready_at = now + 90;
      ++g.bred;
      quest_bump("breed");
      return respond(true, fmt::format("{} et {} se reproduisent… œuf dans 90 s", a->name, b->name), now).dump();
    }
    if (op == "breed_claim") {
      if (g.breed_a < 0) return respond(false, "Aucune reproduction en cours", now).dump();
      if (now < g.breed_ready_at) {
        int gems_needed = int((g.breed_ready_at - now + 29) / 30);
        if (!cmd.value("speedup", false))
          return respond(false, fmt::format("Pas encore prêt ({} s) — accélérer : {} gemmes",
                                            g.breed_ready_at - now, gems_needed), now).dump();
        if (g.gems < gems_needed) return respond(false, "Pas assez de gemmes", now).dump();
        g.gems -= gems_needed;
      }
      Dragon* a = find_dragon(g.breed_a);
      Dragon* b = find_dragon(g.breed_b);
      std::string species = (a && b) ? breed_outcome(*a, *b) : "feu_0";
      const Species* sp = find_species(species);
      Egg e; e.id = g.next_id++; e.species = species;
      e.total = egg_seconds(sp); e.ready_at = now + e.total;
      g.eggs.push_back(e);
      g.breed_a = g.breed_b = -1;
      gain_player_xp(15);
      return respond(true, fmt::format("Un œuf {} ({}) arrive à la nurserie !", kElements[sp->element].name, rarity_name(sp->rarity)), now).dump();
    }
    if (op == "egg_hatch") {
      int id = cmd.value("egg_id", -1);
      auto it = std::find_if(g.eggs.begin(), g.eggs.end(), [&](const Egg& e) { return e.id == id; });
      if (it == g.eggs.end()) return respond(false, "Œuf introuvable", now).dump();
      if (now < it->ready_at) {
        int gems_needed = int((it->ready_at - now + 29) / 30);
        if (!cmd.value("speedup", false))
          return respond(false, fmt::format("L'œuf éclot dans {} s — accélérer : {} gemmes",
                                            it->ready_at - now, gems_needed), now).dump();
        if (g.gems < gems_needed) return respond(false, "Pas assez de gemmes", now).dump();
        g.gems -= gems_needed;
      }
      const Species* sp = find_species(it->species);
      Dragon d; d.id = g.next_id++; d.species = it->species; d.name = sp->name;
      // Auto-house in its element habitat when built and not full.
      if (g.habitats[sp->element] > 0 && housed_count(sp->element) < habitat_capacity(g.habitats[sp->element]))
        d.habitat = sp->element;
      g.eggs.erase(it);
      g.dragons.push_back(d);
      ++g.hatched;
      quest_bump("hatch");
      gain_player_xp(20);
      logger()->info("Éclosion : {} ({})", sp->name, rarity_name(sp->rarity));
      return respond(true, fmt::format("Éclosion ! {} ({}) rejoint ton royaume", sp->name, rarity_name(sp->rarity)), now).dump();
    }
    if (op == "buy_egg") {
      int e = std::clamp(cmd.value("element", 0), 0, 9);
      int discount = building_level("boutique") * 5;
      int cost = std::max(50, 300 - discount * 3);
      if (g.gold < cost) return respond(false, fmt::format("Il faut {} or", cost), now).dump();
      std::vector<const Species*> pool;
      for (auto& s : catalog()) if (s.element == e && s.rarity <= 2) pool.push_back(&s);
      const Species* sp = pool[rng_int(int(pool.size()))];
      g.gold -= cost;
      Egg egg; egg.id = g.next_id++; egg.species = sp->id;
      egg.total = egg_seconds(sp); egg.ready_at = now + egg.total;
      g.eggs.push_back(egg);
      return respond(true, fmt::format("Œuf {} acheté, éclosion dans {} s", kElements[e].name, egg.total), now).dump();
    }
    if (op == "buy_food") {
      int cost = std::max(40, 200 - building_level("boutique") * 15);
      if (g.gold < cost) return respond(false, fmt::format("Il faut {} or", cost), now).dump();
      g.gold -= cost; g.food += 250;
      return respond(true, "+250 nourriture", now).dump();
    }
    if (op == "exchange_gems") {
      if (g.gold < 1000) return respond(false, "Il faut 1000 or pour 1 gemme", now).dump();
      g.gold -= 1000; g.gems += 1;
      return respond(true, "+1 gemme (sans argent réel !)", now).dump();
    }
    if (op == "building_upgrade") {
      std::string id = cmd.value("id", std::string(""));
      const Building* found = nullptr;
      for (auto& b : kBuildings) if (id == b.id) found = &b;
      if (!found) return respond(false, "Bâtiment inconnu", now).dump();
      int lvl = building_level(found->id);
      if (lvl >= 5) return respond(false, "Bâtiment au maximum", now).dump();
      int cost = found->base_cost * (lvl + 1);
      if (g.gold < cost) return respond(false, fmt::format("Il faut {} or", cost), now).dump();
      g.gold -= cost;
      g.buildings[found->id] = lvl + 1;
      gain_player_xp(20);
      return respond(true, fmt::format("{} niveau {}", found->name, lvl + 1), now).dump();
    }
    if (op == "quest_claim") {
      std::string id = cmd.value("id", std::string(""));
      for (auto& q : kQuests) {
        if (id != q.id) continue;
        if (std::find(g.quest_claimed.begin(), g.quest_claimed.end(), id) != g.quest_claimed.end())
          return respond(false, "Récompense déjà récupérée aujourd'hui", now).dump();
        int prog = g.quest_progress.count(id) ? g.quest_progress[id] : 0;
        if (prog < q.goal) return respond(false, "Quête pas encore terminée", now).dump();
        g.quest_claimed.push_back(id);
        g.gold += q.gold; g.gems += q.gems;
        return respond(true, fmt::format("Quête terminée : +{} or{}", q.gold,
                                         q.gems ? fmt::format(", +{} gemmes", q.gems) : ""), now).dump();
      }
      return respond(false, "Quête inconnue", now).dump();
    }
    if (op == "wheel_spin") {
      if (now < g.wheel_ready_at)
        return respond(false, fmt::format("Roue disponible dans {} min", (g.wheel_ready_at - now + 59) / 60), now).dump();
      g.wheel_ready_at = now + 3600;
      int roll = rng_int(100);
      std::string msg;
      if (roll < 35) { int v = 100 + rng_int(300); g.gold += v; msg = fmt::format("Roue : +{} or", v); }
      else if (roll < 60) { int v = 80 + rng_int(200); g.food += v; msg = fmt::format("Roue : +{} nourriture", v); }
      else if (roll < 80) { int v = 1 + rng_int(3); g.gems += v; msg = fmt::format("Roue : +{} gemmes", v); }
      else if (roll < 95) {
        Egg e; e.id = g.next_id++;
        e.species = catalog()[rng_int(int(catalog().size()))].id;
        e.total = 60; e.ready_at = now + 60;
        g.eggs.push_back(e);
        msg = "Roue : un œuf mystère arrive à la nurserie !";
      } else { g.gems += 10; msg = "Roue : JACKPOT +10 gemmes !"; }
      logger()->info("{}", msg);
      return respond(true, msg, now).dump();
    }
    if (op == "chest_open") {
      if (now < g.chest_ready_at)
        return respond(false, fmt::format("Coffre disponible dans {} min", (g.chest_ready_at - now + 59) / 60), now).dump();
      g.chest_ready_at = now + 4 * 3600;
      int gold = 200 + rng_int(400) + g.player_level * 20;
      int food = 100 + rng_int(200);
      int gems = rng_chance(50) ? 1 + rng_int(2) : 0;
      g.gold += gold; g.food += food; g.gems += gems;
      return respond(true, fmt::format("Coffre : +{} or, +{} nourriture{}", gold, food,
                                       gems ? fmt::format(", +{} gemmes", gems) : ""), now).dump();
    }
    if (op == "expedition_start") {
      Dragon* d = find_dragon(cmd.value("dragon_id", -1));
      int kind = std::clamp(cmd.value("kind", 0), 0, 2);
      if (!d) return respond(false, "Dragon introuvable", now).dump();
      for (auto& e : g.expeditions)
        if (e.dragon_id == d->id) return respond(false, d->name + " est déjà en expédition", now).dump();
      if (int(g.expeditions.size()) >= 1 + building_level("portail"))
        return respond(false, "Portail plein : améliore le portail d'expéditions", now).dump();
      int64_t durations[] = {300, 1800, 7200};
      Expedition e; e.dragon_id = d->id; e.kind = kind; e.ends_at = now + durations[kind];
      g.expeditions.push_back(e);
      return respond(true, fmt::format("{} part en expédition ({} min)", d->name, durations[kind] / 60), now).dump();
    }
    if (op == "expedition_claim") {
      int dragon_id = cmd.value("dragon_id", -1);
      auto it = std::find_if(g.expeditions.begin(), g.expeditions.end(),
                             [&](const Expedition& e) { return e.dragon_id == dragon_id; });
      if (it == g.expeditions.end()) return respond(false, "Expédition introuvable", now).dump();
      if (now < it->ends_at)
        return respond(false, fmt::format("Retour dans {} min", (it->ends_at - now + 59) / 60), now).dump();
      Dragon* d = find_dragon(dragon_id);
      int mult = it->kind + 1;
      int gold = (150 + rng_int(250)) * mult;
      int food = (60 + rng_int(120)) * mult;
      int gems = rng_chance(25 * mult) ? mult : 0;
      g.gold += gold; g.food += food; g.gems += gems;
      if (d) d->xp += 20 * mult;
      g.expeditions.erase(it);
      quest_bump("expedition");
      gain_player_xp(15 * mult);
      return respond(true, fmt::format("Expédition terminée : +{} or, +{} nourriture{}", gold, food,
                                       gems ? fmt::format(", +{} gemmes", gems) : ""), now).dump();
    }
    if (op == "battle_start") {
      std::string mode = cmd.value("mode", std::string("aventure"));
      int level_index = cmd.value("level", 0);
      std::vector<int> team;
      for (auto& v : cmd.value("team", json::array())) team.push_back(v.get<int>());
      if (mode == "aventure") {
        level_index = std::clamp(level_index, 0, 47);
        if (level_index > 0 && g.stars[level_index - 1] == 0)
          return respond(false, "Termine d'abord le niveau précédent", now).dump();
      }
      if (g.dragons.empty()) return respond(false, "Aucun dragon pour combattre", now).dump();
      start_battle(mode, level_index, team);
      return respond(true, "Combat commencé !", now).dump();
    }
    if (op == "battle_action") {
      if (!g_battle.active || g_battle.finished) return respond(false, "Aucun combat en cours", now).dump();
      int skill_idx = std::clamp(cmd.value("skill", 0), 0, 3);
      Fighter* hero = first_alive(g_battle.player);
      Fighter* foe = first_alive(g_battle.enemy);
      if (!hero || !foe) { finish_battle_if_done(now); return respond(true, "", now).dump(); }
      ++g_battle.turn;
      fighter_upkeep(*hero);
      if (hero->alive() && hero->stun_turns > 0) {
        --hero->stun_turns;
        battle_log(hero->name + " est étourdi et perd son tour !");
      } else if (hero->alive()) {
        const Skill& skill = skills()[hero->element][skill_idx];
        if (skill.kind == 1 || skill.kind == 2) {
          // Heal/shield the weakest living ally.
          Fighter* target = hero;
          for (auto& f : g_battle.player)
            if (f.alive() && f.hp * 1.0 / f.max_hp < target->hp * 1.0 / target->max_hp) target = &f;
          apply_hit(*hero, *target, skill);
        } else {
          apply_hit(*hero, *foe, skill);
        }
      }
      finish_battle_if_done(now);
      if (!g_battle.finished) {
        Fighter* enemy = first_alive(g_battle.enemy);
        Fighter* target = first_alive(g_battle.player);
        if (enemy && target) {
          fighter_upkeep(*enemy);
          if (enemy->alive() && enemy->stun_turns > 0) {
            --enemy->stun_turns;
            battle_log(enemy->name + " est étourdi !");
          } else if (enemy->alive()) {
            int idx = rng_chance(55) ? 0 : rng_chance(60) ? 1 : rng_chance(50) ? 2 : 3;
            const Skill& skill = skills()[enemy->element][idx];
            if (skill.kind == 1 || skill.kind == 2) apply_hit(*enemy, *enemy, skill);
            else apply_hit(*enemy, *target, skill);
          }
        }
        finish_battle_if_done(now);
      }
      return respond(true, g_battle.finished ? (g_battle.won ? "Victoire !" : "Défaite") : "", now).dump();
    }
    if (op == "battle_flee") {
      g_battle.active = false;
      return respond(true, "Tu fuis le combat", now).dump();
    }
    if (op == "import_save") {
      std::string save = cmd.value("save", std::string(""));
      if (save.empty() || !import_save(save))
        return respond(false, "Sauvegarde illisible : rien n'a été écrasé", now).dump();
      tick(now);
      return respond(true, "Sauvegarde importée", now).dump();
    }
    if (op == "reset") {
      if (!cmd.value("confirm", false)) return respond(false, "Confirmation requise", now).dump();
      new_game(now);
      return respond(true, "Nouveau royaume créé", now).dump();
    }
    return respond(false, "Commande inconnue : " + op, now).dump();
  } catch (const std::exception& e) {
    logger()->error("Erreur commande {} : {}", op, e.what());
    return json{{"ok", false}, {"msg", std::string("Erreur interne : ") + e.what()}}.dump();
  }
}

}  // namespace leaf::dragons
