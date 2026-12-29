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
  int sp_atk=10, sp_def=10, acc=90, eva=5, crit=5;
  int body=0, horn=0, wing=0, tail=0, pattern=0, material=0, color_shift=0;
  int height_cm=100, weight_kg=30, fragment_cost=20;
  std::string origin, talent, weakness, evolution, form_symbol;
  bool exclusive=false;
  int total() const { return hp/3 + atk + def + spd + sp_atk + sp_def; }
};
uint64_t hash64(uint64_t x){ x^=x>>33; x*=0xff51afd7ed558ccdULL; x^=x>>33; x*=0xc4ceb9fe1a85ec53ULL; x^=x>>33; return x; }
void enrich_species(Species& s,int idx){
  uint64_t h=hash64(uint64_t(idx+1)*0x9e3779b97f4a7c15ULL ^ uint64_t(s.element+3));
  s.sp_atk=8+s.rarity*8+int(h%17); s.sp_def=7+s.rarity*7+int((h>>8)%15);
  s.acc=82+int((h>>16)%18); s.eva=3+int((h>>24)%22)+s.rarity; s.crit=3+int((h>>32)%24)+s.rarity*2;
  s.body=idx%12; s.horn=(idx/12)%10; s.wing=(idx/120)%10; s.tail=(idx/7)%10;
  s.pattern=(idx/11)%12; s.material=(idx/13)%8; s.color_shift=(idx/17)%12;
  s.height_cm=45+int((h>>40)%420)+s.rarity*35; s.weight_kg=4+int((h>>48)%900)+s.rarity*45;
  static const char* origins[]={"Île des Braises","Archipel des Marées","Forêt de Sylvaris","Plateau de Rocavel","Cimes des Tempêtes","Banquise d'Aurore","Jardins du Soleil","Vallée des Brumes","Forges de Chromys","Sanctuaire Astral","Ruines Fossiles","Île Cristal","Donjon des Échos","Ciel des Ancêtres"};
  static const char* talents[]={"Regard perçant","Écailles régénérantes","Souffle concentré","Pas silencieux","Aura protectrice","Instinct de chasse","Cœur de tempête","Mémoire ancienne","Vol acrobatique","Carapace vivante","Flamme intérieure","Lien mystique"};
  s.origin=origins[idx%14]; s.talent=talents[(idx/3)%12];
  s.weakness=kElements[(s.element+8)%10].name;
  s.fragment_cost=10+s.rarity*15+(s.exclusive?40:0);
  s.evolution=s.rarity>=4?"Forme ancestrale X/Y/Z":"Évolution par niveau, fusion et fragments";
}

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
      enrich_species(s,int(out.size()));
      out.push_back(s);
    }
  }
  // 940 additional original species. Mixed-radix invented names and
  // morphology tuples make every catalog entry distinct, not a recolor.
  static const char* pre[]={"Astra","Nébu","Obsi","Crya","Pyra","Hydro","Sylva","Terra","Volta","Glacia","Lumia","Umbra","Chroma","Éthé","Draco","Vanta","Solé","Luna","Aéro","Magma","Coral","Runa","Zéph","Onyx","Prisma","Ferro","Aqua","Flora","Sismo","Éclat","Vesper","Auror","Titan","Mira","Cosmo","Ignis","Brume","Cristal","Fossil","Tempête"};
  static const char* mid[]={"lynx","gor","vane","dral","mire","thorn","scale","wing","horn","fang","crest","tail","storm","flame","tide","leaf","rock","spark","frost","light","shade","steel","dream","star","moon","sun","sky","sea","root","peak","void","rune","gem","mist","blaze","wave","grove","forge","echo","nova"};
  static const char* suf[]={"ion","ax","or","is","ia","os","ek","une","aris","orix","alis","eron","ys","ath","um","iel","ora","ex","yx","on","ara","ius","ena","ok","ir","una","esh","orath","ilys","anax","orion","esia","uvan","ekar","omir","alys","orun","ixia","ador","umis"};
  for(int idx=60; idx<1000; ++idx){
    int n=idx-60;
    Species s;
    s.element=idx%10;
    s.element2=(idx%3==0)?(s.element+1+(idx/10)%9)%10:-1;
    int roll=int(hash64(uint64_t(idx)*2654435761ULL)%100);
    s.rarity=roll<34?0:roll<62?1:roll<82?2:roll<94?3:4;
    s.exclusive=(idx%37==0)||(s.rarity==4&&idx%5==0);
    std::string name=std::string(pre[n%40])+mid[(n/40)%40]+suf[(n/1600+n*7)%40];
    if(s.exclusive){
      s.form_symbol=(idx%3==0?"X":idx%3==1?"Y":"Z");
      name += " " + s.form_symbol;
    }
    s.name=name;
    s.id=fmt::format("sp{:04d}",idx);
    int base=38+s.rarity*36+int(hash64(idx+99)%28);
    s.hp=base*3; s.atk=11+s.rarity*9+int(hash64(idx+7)%14);
    s.def=7+s.rarity*7+int(hash64(idx+13)%12); s.spd=8+int(hash64(idx+21)%30)+s.rarity*2;
    s.seed=idx*37+11;
    enrich_species(s,idx);
    if(s.exclusive) s.fragment_cost+=60;
    out.push_back(s);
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
  int stars=0, rank=0, grade=0, form=0; // form 0 none 1 X 2 Y 3 Z
  bool shiny=false, companion=false;
  int custom1=-1, custom2=-1, custom_material=-1, aura=0, island=0;
};
struct Egg { int id; std::string species; int64_t ready_at = 0, total = 60; bool shiny=false; int form=0; };
struct Placement { int uid=0; std::string kind,item,label; int x=0,y=0,rot=0; };
struct Island { int id=0, theme=2, level=1; std::string name; std::vector<Placement> placements; };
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
  int schema_v2 = 4;
  int64_t orbs = 5;
  int universal_fragments = 0;
  std::array<int,10> element_fragments{};
  std::map<std::string,int> species_fragments;
  std::map<std::string,int> decor_inventory;
  std::vector<Island> islands;
  int current_island = 0;
  double avatar_x=50, avatar_y=55; int64_t explore_steps=0;
  bool encounter_active=false; std::string encounter_species; int encounter_level=1, encounter_hp=1, encounter_max_hp=1;
  bool encounter_shiny=false, encounter_monster=false; int encounter_catch=30;
  std::map<std::string,int> dungeon_best;
  int tournament_round=0, tournament_wins=0; bool tournament_active=false;
  int guild_level=1, guild_xp=0, guild_donations=0, guild_boss_hp=5000;
  std::string event_day; int event_progress=0; bool event_claimed=false;
  std::string conversion_day; int conversion_count=0;
  int64_t captures=0, dungeons_won=0;
  std::vector<std::string> discovered;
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
std::string day_string(int64_t now);
int dragon_power(const Dragon& d) {
  const Species* s = find_species(d.species);
  if (!s) return 0;
  return int(s->total() * (1.0 + (d.level - 1) * 0.12) * (1.0 + d.stage * 0.35) *
             (1.0 + d.stars*0.18 + d.rank*0.10 + d.grade*0.07 + (d.shiny?0.12:0) + d.form*0.16));
}
void discover_species(const std::string& id){
  if(std::find(g.discovered.begin(),g.discovered.end(),id)==g.discovered.end()) g.discovered.push_back(id);
}
Island* find_island(int id){ for(auto& i:g.islands) if(i.id==id) return &i; return nullptr; }
int island_cost(int id){ return id<=0?0:int(1200*std::pow(1.65,id-1))+id*700; }
std::string island_name_for(int id){
  static const char* a[]={"Braise","Marée","Sylve","Roc","Tempête","Givre","Soleil","Brume","Chromys","Astrale","Cristal","Fossile","Écho","Ancêtre","Nova","Rune"};
  static const char* b[]={"flottante","perdue","royale","sauvage","secrète","lumineuse","ancienne","mystique","dorée","profonde"};
  return fmt::format("Île {} {}",a[id%16],b[(id/16)%10]);
}
void ensure_islands(){
  if(g.islands.empty()){
    Island i; i.id=0;i.theme=2;i.level=1;i.name="Île du Royaume";
    i.placements.push_back({g.next_id++,"batiment","chateau","Château Leaf",3,0,0});
    i.placements.push_back({g.next_id++,"habitat","feu","Habitat Feu",1,2,0});
    i.placements.push_back({g.next_id++,"habitat","nature","Habitat Nature",5,2,0});
    i.placements.push_back({g.next_id++,"batiment","ferme","Ferme",2,4,0});
    i.placements.push_back({g.next_id++,"decor","arbre","Arbre ancien",6,4,0});
    g.islands.push_back(i);
  }
}
void add_fragments(const Species* s,int n){
  if(!s||n<=0)return;
  g.species_fragments[s->id]+=n;
  g.element_fragments[s->element]+=std::max(1,n/2);
  if(n>=5) g.universal_fragments+=n/5;
}
int event_type_for_day(int64_t now){ return int((now/86400)%7); }
void event_bump(const std::string& kind,int64_t now,int n=1){
  std::string day=day_string(now);
  if(g.event_day!=day){g.event_day=day;g.event_progress=0;g.event_claimed=false;}
  int t=event_type_for_day(now);
  bool match=(t==0&&kind=="battle")||(t==1&&kind=="capture")||(t==2&&kind=="dungeon")||(t==3&&kind=="hatch")||(t==4&&kind=="explore")||(t==5&&kind=="breed")||(t==6&&kind=="collect");
  if(match) g.event_progress+=n;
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
  g.dragons[0].companion=true;
  for(auto& d:g.dragons) discover_species(d.species);
  ensure_islands();
  g.decor_inventory["arbre"]=2; g.decor_inventory["rocher"]=2; g.decor_inventory["fontaine"]=1;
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
                            {"fav", d.fav}, {"habitat", d.habitat},{"stars",d.stars},{"rank",d.rank},
                            {"grade",d.grade},{"form",d.form},{"shiny",d.shiny},{"companion",d.companion},
                            {"custom1",d.custom1},{"custom2",d.custom2},{"custom_material",d.custom_material},
                            {"aura",d.aura},{"island",d.island}});
  j["eggs"] = json::array();
  for (auto& e : g.eggs)
    j["eggs"].push_back({{"id", e.id}, {"species", e.species},
                         {"ready_at", e.ready_at}, {"total", e.total},{"shiny",e.shiny},{"form",e.form}});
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
  j["schema"]=4; j["orbs"]=g.orbs; j["universal_fragments"]=g.universal_fragments;
  j["element_fragments"]=g.element_fragments; j["species_fragments"]=g.species_fragments;
  j["decor_inventory"]=g.decor_inventory; j["current_island"]=g.current_island;
  j["avatar"]={{"x",g.avatar_x},{"y",g.avatar_y},{"steps",g.explore_steps}};
  j["islands"]=json::array();
  for(auto& isl:g.islands){ json ij={{"id",isl.id},{"name",isl.name},{"theme",isl.theme},{"level",isl.level},{"placements",json::array()}};
    for(auto& pl:isl.placements) ij["placements"].push_back({{"uid",pl.uid},{"kind",pl.kind},{"item",pl.item},{"label",pl.label},{"x",pl.x},{"y",pl.y},{"rot",pl.rot}});
    j["islands"].push_back(ij); }
  j["encounter"]={{"active",g.encounter_active},{"species",g.encounter_species},{"level",g.encounter_level},{"hp",g.encounter_hp},{"max_hp",g.encounter_max_hp},{"shiny",g.encounter_shiny},{"monster",g.encounter_monster},{"catch",g.encounter_catch}};
  j["dungeon_best"]=g.dungeon_best; j["tournament"]={{"round",g.tournament_round},{"wins",g.tournament_wins},{"active",g.tournament_active}};
  j["guild"]={{"level",g.guild_level},{"xp",g.guild_xp},{"donations",g.guild_donations},{"boss_hp",g.guild_boss_hp}};
  j["event"]={{"day",g.event_day},{"progress",g.event_progress},{"claimed",g.event_claimed}};
  j["conversion"]={{"day",g.conversion_day},{"count",g.conversion_count}};
  j["captures"]=g.captures; j["dungeons_won"]=g.dungeons_won; j["discovered"]=g.discovered;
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
      d.stars=std::clamp(dj.value("stars",0),0,5); d.rank=std::clamp(dj.value("rank",0),0,10);
      d.grade=std::clamp(dj.value("grade",0),0,10); d.form=std::clamp(dj.value("form",0),0,3);
      d.shiny=dj.value("shiny",false); d.companion=dj.value("companion",false);
      d.custom1=dj.value("custom1",-1); d.custom2=dj.value("custom2",-1);
      d.custom_material=dj.value("custom_material",-1); d.aura=dj.value("aura",0); d.island=dj.value("island",0);
      ng.dragons.push_back(d);
    }
    for (auto& ej : j.value("eggs", json::array())) {
      Egg e; e.id = ej.value("id", 0);
      e.species = ej.value("species", std::string("feu_0"));
      if (!find_species(e.species)) continue;
      e.ready_at = ej.value("ready_at", int64_t(0));
      e.total = ej.value("total", int64_t(60));
      e.shiny=ej.value("shiny",false); e.form=std::clamp(ej.value("form",0),0,3);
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
    ng.schema=4; ng.orbs=j.value("orbs",int64_t(5)); ng.universal_fragments=j.value("universal_fragments",0);
    auto ef=j.value("element_fragments",json::array()); for(size_t i=0;i<std::min<size_t>(ef.size(),10);++i) ng.element_fragments[i]=ef[i].get<int>();
    ng.species_fragments=j.value("species_fragments",std::map<std::string,int>{});
    ng.decor_inventory=j.value("decor_inventory",std::map<std::string,int>{});
    ng.current_island=j.value("current_island",0);
    auto av=j.value("avatar",json::object()); ng.avatar_x=av.value("x",50.0); ng.avatar_y=av.value("y",55.0); ng.explore_steps=av.value("steps",int64_t(0));
    for(auto& ij:j.value("islands",json::array())){ Island isl; isl.id=ij.value("id",0); isl.name=ij.value("name",island_name_for(isl.id)); isl.theme=ij.value("theme",isl.id%10); isl.level=ij.value("level",1);
      for(auto& pj:ij.value("placements",json::array())) isl.placements.push_back({pj.value("uid",0),pj.value("kind",std::string("decor")),pj.value("item",std::string("arbre")),pj.value("label",std::string("Décor")),pj.value("x",0),pj.value("y",0),pj.value("rot",0)});
      ng.islands.push_back(isl); }
    auto enc=j.value("encounter",json::object()); ng.encounter_active=enc.value("active",false); ng.encounter_species=enc.value("species",std::string("")); ng.encounter_level=enc.value("level",1); ng.encounter_hp=enc.value("hp",1); ng.encounter_max_hp=enc.value("max_hp",1); ng.encounter_shiny=enc.value("shiny",false); ng.encounter_monster=enc.value("monster",false); ng.encounter_catch=enc.value("catch",30);
    ng.dungeon_best=j.value("dungeon_best",std::map<std::string,int>{});
    auto tor=j.value("tournament",json::object()); ng.tournament_round=tor.value("round",0); ng.tournament_wins=tor.value("wins",0); ng.tournament_active=tor.value("active",false);
    auto gu=j.value("guild",json::object()); ng.guild_level=gu.value("level",1); ng.guild_xp=gu.value("xp",0); ng.guild_donations=gu.value("donations",0); ng.guild_boss_hp=gu.value("boss_hp",5000);
    auto ev=j.value("event",json::object()); ng.event_day=ev.value("day",std::string("")); ng.event_progress=ev.value("progress",0); ng.event_claimed=ev.value("claimed",false);
    auto cv=j.value("conversion",json::object()); ng.conversion_day=cv.value("day",std::string("")); ng.conversion_count=cv.value("count",0);
    ng.captures=j.value("captures",int64_t(0)); ng.dungeons_won=j.value("dungeons_won",int64_t(0));
    ng.discovered=j.value("discovered",std::vector<std::string>{});
    for (auto& d : ng.dragons) ng.next_id = std::max(ng.next_id, d.id + 1);
    for (auto& e : ng.eggs) ng.next_id = std::max(ng.next_id, e.id + 1);
    if (ng.dragons.empty() && ng.eggs.empty()) return false;
    g = ng;
    ensure_islands();
    for(auto& d:g.dragons) discover_species(d.species);
    if(!find_island(g.current_island)) g.current_island=0;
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
  bool shiny=false, monster=false; int form=0, stars=0;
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
  double bonus=1.0+d.stars*0.18+d.rank*0.10+d.grade*0.07+(d.shiny?0.12:0)+d.form*0.16;
  f.max_hp = f.hp = int(s->hp * scale * bonus);
  f.atk = int((s->atk+s->sp_atk/2) * scale * bonus) + building_level("tour") * 2;
  f.def = int((s->def+s->sp_def/2) * scale * bonus);
  f.spd = s->spd + d.level / 3;
  f.shiny=d.shiny; f.form=d.form; f.stars=d.stars;
  return f;
}
Fighter make_enemy(int power_level, int element_hint) {
  // Pick a species whose rarity grows with the requested power level.
  int rarity_cap = std::clamp(power_level / 5, 0, 4);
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
          {"shield", f.shield}, {"dragon_id", f.dragon_id},{"shiny",f.shiny},{"form",f.form},{"stars",f.stars},{"monster",f.monster}};
}
json snapshot(int64_t now, bool full=false) {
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
  if(full){
  s["catalog"] = json::array();
  for (auto& sp : catalog())
    s["catalog"].push_back({{"id", sp.id}, {"name", sp.name}, {"element", sp.element},
                            {"element2", sp.element2}, {"rarity", sp.rarity},
                            {"rarity_name", rarity_name(sp.rarity)}, {"hp", sp.hp},
                            {"atk", sp.atk}, {"def", sp.def}, {"spd", sp.spd}, {"seed", sp.seed},
                            {"sp_atk",sp.sp_atk},{"sp_def",sp.sp_def},{"acc",sp.acc},{"eva",sp.eva},{"crit",sp.crit},
                            {"total",sp.total()},{"body",sp.body},{"horn",sp.horn},{"wing",sp.wing},{"tail",sp.tail},
                            {"pattern",sp.pattern},{"material",sp.material},{"color_shift",sp.color_shift},
                            {"height",sp.height_cm},{"weight",sp.weight_kg},{"origin",sp.origin},{"talent",sp.talent},
                            {"weakness",sp.weakness},{"evolution",sp.evolution},{"fragment_cost",sp.fragment_cost},
                            {"form_symbol",sp.form_symbol},{"exclusive",sp.exclusive},
                            {"owned", std::any_of(g.dragons.begin(),g.dragons.end(),[&](const Dragon& d){return d.species==sp.id;})},
                            {"discovered", std::find(g.discovered.begin(),g.discovered.end(),sp.id)!=g.discovered.end()},
                            {"fragments", g.species_fragments.count(sp.id)?g.species_fragments.at(sp.id):0}});
  }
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
                            {"power", dragon_power(d)},{"stars",d.stars},{"rank",d.rank},{"grade",d.grade},
                            {"shiny",d.shiny},{"form",d.form},{"companion",d.companion},
                            {"custom1",d.custom1},{"custom2",d.custom2},{"custom_material",d.custom_material},
                            {"aura",d.aura},{"island",d.island},
                            {"fragments_species", g.species_fragments.count(d.species)?g.species_fragments.at(d.species):0},
                            {"feed_cost", 10 + d.level * 8},
                            {"evolve_cost", d.stage >= 2 ? 0 : (d.stage == 0 ? 500 : 1500) - building_level("temple") * 60}});
  }
  s["eggs"] = json::array();
  for (auto& e : g.eggs) {
    const Species* sp = find_species(e.species);
    s["eggs"].push_back({{"id", e.id}, {"species", e.species},
                         {"element", sp ? sp->element : 0}, {"rarity", sp ? sp->rarity : 0},
                         {"ready_in", std::max<int64_t>(0, e.ready_at - now)}, {"total", e.total},
                         {"shiny",e.shiny},{"form",e.form}});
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
                {"species_owned", 0},{"captures",g.captures},{"dungeons_won",g.dungeons_won},
                {"tournament_wins",g.tournament_wins},{"guild_donations",g.guild_donations},
                {"discovered_species",int(g.discovered.size())},
                {"shiny_owned",int(std::count_if(g.dragons.begin(),g.dragons.end(),[](const Dragon& d){return d.shiny;}))}};
  {
    std::vector<std::string> owned;
    for (auto& d : g.dragons)
      if (std::find(owned.begin(), owned.end(), d.species) == owned.end()) owned.push_back(d.species);
    s["stats"]["species_owned"] = int(owned.size());
  }
  s["counters"] = {{"species", int(catalog().size())}, {"elements", 10},
                   {"rarities", 5}, {"skills", 40}, {"habitats", 10},
                   {"buildings", 6}, {"adventure_levels", 48},{"islands_owned",int(g.islands.size())},
                   {"dungeons",8},{"decor_types",10}};
  s["orbs"]=g.orbs;
  s["fragments"]={{"universal",g.universal_fragments},{"elements",g.element_fragments},{"species",g.species_fragments}};
  s["decor_inventory"]=g.decor_inventory;
  s["current_island"]=g.current_island;
  s["avatar"]={{"x",g.avatar_x},{"y",g.avatar_y},{"steps",g.explore_steps}};
  s["islands"]=json::array();
  {
    std::map<int,bool> owned; for(auto& isl:g.islands) owned[isl.id]=true;
    int max_id=0; for(auto& isl:g.islands) max_id=std::max(max_id,isl.id);
    for(auto& isl:g.islands){ json ij={{"id",isl.id},{"name",isl.name},{"theme",isl.theme},{"owned",true},{"level",isl.level},{"size",8},{"cost",0},{"seed",isl.id*7919+13},{"placements",json::array()}};
      for(auto& pl:isl.placements) ij["placements"].push_back({{"uid",pl.uid},{"kind",pl.kind},{"item",pl.item},{"label",pl.label},{"x",pl.x},{"y",pl.y},{"rot",pl.rot}});
      s["islands"].push_back(ij); }
    for(int id=max_id+1;id<=max_id+6;++id) s["islands"].push_back({{"id",id},{"name",island_name_for(id)},{"theme",id%10},{"owned",false},{"level",0},{"size",8},{"cost",island_cost(id)},{"seed",id*7919+13},{"placements",json::array()}});
  }
  if(g.encounter_active){ const Species* sp=find_species(g.encounter_species);
    s["encounter"]={{"species",g.encounter_species},{"name",sp?sp->name:"Dragon sauvage"},{"level",g.encounter_level},{"shiny",g.encounter_shiny},{"hp",g.encounter_hp},{"max_hp",g.encounter_max_hp},{"monster",g.encounter_monster},{"catch_rate",g.encounter_catch},{"element",sp?sp->element:0},{"rarity",sp?sp->rarity:0}};
  } else s["encounter"]=nullptr;
  {
    static const char* ev_names[]={"Festival des Combats","Chasse aux dragons sauvages","Semaine des Donjons","Fête des Éclosions","Grande Exploration","Printemps des Dragons","Récolte du Royaume"};
    static const char* ev_desc[]={"Gagne des combats pour des fragments exclusifs.","Capture des dragons sauvages, shiny plus fréquents.","Termine des donjons et récupère des fragments.","Fais éclore des œufs pour un œuf mystère.","Explore les îles au joystick et trouve des coffres.","Lance des reproductions, chances shiny augmentées.","Récolte la production et convertis ton or."};
    int t=event_type_for_day(now); int goal=t==4?12:t==0?5:3;
    s["event"]={{"id",t},{"name",ev_names[t]},{"desc",ev_desc[t]},{"element",int((now/86400)%10)},{"goal",goal},
      {"progress",std::min(g.event_progress,goal)},{"claimed",g.event_claimed},{"reward_gold",600+g.player_level*80},
      {"reward_gems",5},{"reward_fragments",12},{"ends_in",86400-(now%86400)}};
  }
  s["dungeons"]=json::array();
  {
    static const char* dn[]={"Ruines Fossiles","Volcan Ancestral","Grotte de Glace","Donjon des Ombres","Caverne Cristal","Temple du Ciel","Forge Obsidienne","Sanctuaire Astral"};
    for(int i=0;i<8;++i){ std::string id=fmt::format("donjon{}",i); int best=g.dungeon_best.count(id)?g.dungeon_best.at(id):0;
      const Species& ex=catalog()[(i*127+311)%1000];
      s["dungeons"].push_back({{"id",id},{"name",dn[i]},{"element",i%10},{"floor",best+1},{"best",best},
        {"desc",fmt::format("Étage {} • fragments et dragon exclusif possibles",best+1)},{"exclusive_species",ex.id}}); }
  }
  s["tournament"]={{"wins",g.tournament_wins},{"round",g.tournament_round},{"active",g.tournament_active},
                   {"reward_species",catalog()[(int(now/604800)*97+701)%1000].id}};
  s["bots"]=json::array();
  {
    static const char* bn[]={"Lina la Brave","Kael des Cimes","Mira Cristal","Noa Tempête","Sacha Brume","Élio Soleil","Nina Fossile","Rayan Nova","Iris Astrale","Tom Obsidienne"};
    int day=int(now/86400);
    for(int i=0;i<10;++i){ int pts=120+((day*37+i*173)%1400); s["bots"].push_back({{"name",bn[i]},{"points",pts},{"league",pts>=900?"Légende":pts>=600?"Diamant":pts>=350?"Or":pts>=150?"Argent":"Bronze"},{"guild",i%3==0?"Ailes de Jade":i%3==1?"Gardiens du Ciel":"Ordre Cristal"}}); }
    s["bots"].push_back({{"name",g.profile+" (toi)"},{"points",g.arena_points},{"league",s["arena_league"]},{"guild","Guilde Leaf"}});
    std::sort(s["bots"].begin(),s["bots"].end(),[](const json& a,const json& b){return a.value("points",0)>b.value("points",0);});
  }
  s["guild"]={{"name","Guilde Leaf"},{"level",g.guild_level},{"xp",g.guild_xp},{"donations",g.guild_donations},{"boss_hp",g.guild_boss_hp},{"boss_max",5000+g.guild_level*1000}};
  s["conversion"]={{"day",g.conversion_day},{"count",g.conversion_count},{"rate",1000}};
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

json respond(bool ok, const std::string& msg, int64_t now, bool full=false) {
  return {{"ok", ok}, {"msg", msg}, {"state", snapshot(now,full)}};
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
                    : mode == "boss" || mode=="guilde" ? 8 + g.player_level
                    : mode == "donjon" ? 3 + (level_index%100) * 2 + (level_index/100)
                    : mode == "tournoi" ? 3 + g.tournament_round * 2
                    : mode == "monstre" ? 2 + g.player_level
                                     : 2 + g.arena_points / 60 + rng_int(3);
  int enemy_count = (mode == "boss" || mode=="guilde" || mode=="monstre") ? 1 : 3;
  for (int i = 0; i < enemy_count; ++i) {
    Fighter e = make_enemy(enemy_level + rng_int(2), -1);
    if (mode == "boss" || mode=="guilde") { e.max_hp = e.hp = e.max_hp * 3; e.name = "Gardien " + e.name; }
    if (mode == "monstre") { e.monster=true; e.max_hp=e.hp=e.max_hp*2; e.name="Monstre "+e.name; }
    if (rng_chance(2)) e.shiny=true;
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
    } else if (g_battle.mode == "donjon") {
      int dungeon_idx=std::clamp(g_battle.level_index/100,0,7); int floor=(g_battle.level_index%100)+1; gold += 250+floor*90; xp += 45+floor*8;
      std::string did=fmt::format("donjon{}",dungeon_idx); g.dungeon_best[did]=std::max(g.dungeon_best[did],floor);
      g.dungeons_won++; event_bump("dungeon",now);
      const Species& ex=catalog()[(dungeon_idx*127+311)%1000];
      add_fragments(&ex,6+floor); g.universal_fragments+=2;
      if(rng_chance(18)){ Egg e;e.id=g.next_id++;e.species=ex.id;e.shiny=rng_chance(5);e.total=egg_seconds(&ex);e.ready_at=now+e.total;g.eggs.push_back(e); battle_log("Œuf exclusif de donjon récupéré !"); }
    } else if (g_battle.mode == "tournoi") {
      gold += 300+g.tournament_round*120; xp += 50; g.tournament_round++; g.tournament_wins++;
      if(g.tournament_round>=5){ g.tournament_active=false; g.tournament_round=0; g.gems+=15; const Species& ex=catalog()[(int(now/604800)*97+701)%1000]; add_fragments(&ex,25); battle_log("Tournoi gagné ! Fragments du dragon récompense reçus."); }
    } else if (g_battle.mode == "guilde") {
      gold += 500; xp += 70; g.guild_xp+=80; g.guild_boss_hp=std::max(0,g.guild_boss_hp-1200);
      if(g.guild_boss_hp==0){ g.guild_level++; g.guild_boss_hp=5000+g.guild_level*1000; g.gems+=10; battle_log("Boss de guilde vaincu, guilde niveau supérieur !"); }
    } else if (g_battle.mode == "monstre") {
      gold += 350; xp += 55; g.universal_fragments+=3;
    }
    event_bump("battle",now);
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
        return respond(true, "Partie chargée", now, true).dump();
      }
      new_game(now);
      return respond(true, "Nouveau royaume créé", now, true).dump();
    }
    if (op == "new_game") {
      new_game(now);
      g.profile = cmd.value("profile", std::string("Royaume"));
      return respond(true, "Nouveau royaume créé", now, true).dump();
    }
    if (!g_started) new_game(now);
    tick(now);
    ensure_quest_day(now);

    if (op == "state") return respond(true, "", now, true).dump();
    if (op == "tick") return respond(true, "", now).dump();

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
      quest_bump("collect"); event_bump("collect",now);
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
      quest_bump("breed"); event_bump("breed",now);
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
      e.shiny=rng_chance(event_type_for_day(now)==5?8:2); e.form=sp->exclusive&&rng_chance(25)?1+rng_int(3):0;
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
      Dragon d; d.id = g.next_id++; d.species = it->species; d.name = sp->name; d.shiny=it->shiny; d.form=it->form; discover_species(d.species); event_bump("hatch",now);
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
      for (auto& s : catalog()) if (s.element == e && s.rarity <= 3) pool.push_back(&s);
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

    if(op=="buy_island"){
      int id=cmd.value("island_id",-1); if(id<=0||find_island(id)) return respond(false,"Île déjà possédée ou invalide",now).dump();
      int cost=island_cost(id); if(g.gold<cost) return respond(false,fmt::format("Il faut {} or pour cette île",cost),now).dump();
      g.gold-=cost; Island isl; isl.id=id; isl.theme=id%10; isl.level=1; isl.name=island_name_for(id);
      isl.placements.push_back({g.next_id++,"decor","portail_decor","Portail ancien",3,2,0});
      isl.placements.push_back({g.next_id++,"decor",id%2?"cristal":"arbre",id%2?"Cristal mystique":"Arbre ancien",5,3,0});
      g.islands.push_back(isl); g.current_island=id; gain_player_xp(60);
      return respond(true,fmt::format("{} achetée ! Tu peux la décorer et l'explorer",isl.name),now).dump();
    }
    if(op=="select_island"){ int id=cmd.value("island_id",0); if(!find_island(id)) return respond(false,"Achète d'abord cette île",now).dump(); g.current_island=id; g.avatar_x=50;g.avatar_y=55; return respond(true,"Île sélectionnée",now).dump(); }
    if(op=="expand_island"){ Island* isl=find_island(cmd.value("island_id",g.current_island)); if(!isl) return respond(false,"Île introuvable",now).dump(); if(isl->level>=10) return respond(false,"Île au maximum",now).dump(); int cost=800*isl->level+isl->id*250; if(g.gold<cost) return respond(false,fmt::format("Il faut {} or",cost),now).dump(); g.gold-=cost; isl->level++; gain_player_xp(35); return respond(true,fmt::format("{} agrandie niveau {}",isl->name,isl->level),now).dump(); }
    if(op=="rename_island"){ Island* isl=find_island(cmd.value("island_id",g.current_island)); std::string name=cmd.value("name",std::string("")); if(!isl||name.empty()||name.size()>32) return respond(false,"Nom invalide",now).dump(); isl->name=name; return respond(true,"Île renommée : "+name,now).dump(); }
    if(op=="buy_decor"){
      std::string decor=cmd.value("decor",std::string("arbre"));
      static const std::map<std::string,int> costs={{"arbre",120},{"rocher",100},{"fontaine",450},{"chateau",2500},{"tour",1200},{"nid",600},{"portail_decor",900},{"cristal",800},{"ruine",700},{"phare",1500}};
      auto it=costs.find(decor); if(it==costs.end()) return respond(false,"Décor inconnu",now).dump();
      if(g.gold<it->second) return respond(false,fmt::format("Il faut {} or",it->second),now).dump();
      g.gold-=it->second; g.decor_inventory[decor]++;
      Island* isl=find_island(g.current_island);
      if(isl){ for(int y=0;y<6;++y) for(int x=0;x<8;++x){ bool occ=false; for(auto& pl:isl->placements) if(pl.x==x&&pl.y==y) occ=true;
        if(!occ){ isl->placements.push_back({g.next_id++,"decor",decor,decor,x,y,0}); g.decor_inventory[decor]--; return respond(true,"Décor acheté et placé sur l'île",now).dump(); } } }
      return respond(true,"Décor acheté, rangé dans ton inventaire",now).dump();
    }
    if(op=="place_item"||op=="move_item"){
      Island* isl=find_island(cmd.value("island_id",g.current_island)); if(!isl) return respond(false,"Île introuvable",now).dump();
      int x=std::clamp(cmd.value("x",0),0,7), y=std::clamp(cmd.value("y",0),0,5);
      for(auto& pl:isl->placements) if(pl.x==x&&pl.y==y&&pl.uid!=cmd.value("uid",-1)) return respond(false,"Case occupée",now).dump();
      if(op=="move_item"){ int uid=cmd.value("uid",-1); for(auto& pl:isl->placements) if(pl.uid==uid){pl.x=x;pl.y=y;return respond(true,"Élément déplacé",now).dump();} return respond(false,"Élément introuvable",now).dump(); }
      std::string kind=cmd.value("kind",std::string("decor")), item=cmd.value("item",std::string("arbre"));
      if(kind=="decor"){ if(g.decor_inventory[item]<=0) return respond(false,"Aucun décor de ce type en inventaire",now).dump(); g.decor_inventory[item]--; }
      isl->placements.push_back({g.next_id++,kind,item,item,x,y,0});
      return respond(true,"Élément placé",now).dump();
    }
    if(op=="store_item"){
      Island* isl=find_island(cmd.value("island_id",g.current_island)); int uid=cmd.value("uid",-1); if(!isl) return respond(false,"Île introuvable",now).dump();
      for(size_t i=0;i<isl->placements.size();++i) if(isl->placements[i].uid==uid){ if(isl->placements[i].kind=="decor") g.decor_inventory[isl->placements[i].item]++; isl->placements.erase(isl->placements.begin()+i); return respond(true,"Élément rangé",now).dump(); }
      return respond(false,"Élément introuvable",now).dump();
    }
    if(op=="explore_move"){
      double nx=std::clamp(cmd.value("x",g.avatar_x),2.0,98.0), ny=std::clamp(cmd.value("y",g.avatar_y),8.0,92.0);
      double dist=std::hypot(nx-g.avatar_x,ny-g.avatar_y); g.avatar_x=nx;g.avatar_y=ny; g.explore_steps+=int(dist);
      event_bump("explore",now,int(dist/8));
      if(!g.encounter_active && dist>4 && rng_chance(event_type_for_day(now)==1?38:24)){
        Island* isl=find_island(g.current_island); int theme=isl?isl->theme:2;
        std::vector<const Species*> pool; for(auto& sp:catalog()) if(sp.element==theme||sp.element2==theme) pool.push_back(&sp);
        const Species* sp=pool[rng_int(int(pool.size()))];
        g.encounter_active=true; g.encounter_species=sp->id; g.encounter_level=std::clamp(1+g.player_level+rng_int(8)+(isl?isl->id:0),1,50);
        g.encounter_max_hp=g.encounter_hp=int(sp->hp*(1+g.encounter_level*0.12)); g.encounter_shiny=rng_chance(event_type_for_day(now)==1?8:2);
        g.encounter_monster=rng_chance(18); g.encounter_catch=std::clamp(58-sp->rarity*8,12,60);
        discover_species(sp->id);
        return respond(true,fmt::format("Un {} sauvage{} apparaît !",sp->name,g.encounter_shiny?" ✨ SHINY":""),now).dump();
      }
      return respond(true,"",now).dump();
    }
    if(op=="explore_interact"){
      if(rng_chance(45)){ int gold=80+rng_int(260)+g.player_level*10; g.gold+=gold; if(rng_chance(35)) g.universal_fragments+=2; return respond(true,fmt::format("Coffre d'exploration : +{} or",gold),now).dump(); }
      int food=40+rng_int(120); g.food+=food; return respond(true,fmt::format("Baies mystiques : +{} nourriture",food),now).dump();
    }
    if(op=="encounter_action"){
      if(!g.encounter_active) return respond(false,"Aucune rencontre en cours",now).dump();
      std::string action=cmd.value("action",std::string("attack")); const Species* sp=find_species(g.encounter_species);
      if(action=="flee"){ g.encounter_active=false; return respond(true,"Tu t'éloignes doucement",now).dump(); }
      if(action=="feed"){ if(g.food<30) return respond(false,"Il faut 30 nourriture",now).dump(); g.food-=30; g.encounter_catch=std::min(92,g.encounter_catch+18); return respond(true,"Le dragon sauvage se calme (+capture)",now).dump(); }
      if(action=="attack"){
        Dragon* best=nullptr; for(auto& d:g.dragons) if(!best||dragon_power(d)>dragon_power(*best)) best=&d;
        int dmg=best?std::max(8,dragon_power(*best)/4):20; g.encounter_hp=std::max(1,g.encounter_hp-dmg);
        g.encounter_catch=std::min(92,g.encounter_catch+16);
        return respond(true,fmt::format("Attaque douce : -{} PV, capture plus facile",dmg),now).dump();
      }
      if(action=="orb"){
        if(g.orbs<=0) return respond(false,"Aucune orbe de capture : achète-en dans Plus",now).dump();
        g.orbs--; int chance=std::min(95,g.encounter_catch+(g.encounter_hp*40/std::max(1,g.encounter_max_hp)>20?0:18));
        if(rng_chance(chance)){
          Dragon d; d.id=g.next_id++; d.species=sp->id; d.name=sp->name; d.level=g.encounter_level; d.stage=g.encounter_level>=10?2:g.encounter_level>=4?1:0;
          d.shiny=g.encounter_shiny; d.form=sp->exclusive?1+rng_int(3):0; d.island=g.current_island;
          if(g.habitats[sp->element]>0&&housed_count(sp->element)<habitat_capacity(g.habitats[sp->element])) d.habitat=sp->element;
          g.dragons.push_back(d); g.encounter_active=false; g.captures++; discover_species(sp->id); event_bump("capture",now); gain_player_xp(35);
          return respond(true,fmt::format("Capturé ! {} niveau {}{} rejoint ton royaume",sp->name,d.level,d.shiny?" ✨ SHINY":""),now).dump();
        }
        if(rng_chance(10)){ g.encounter_active=false; return respond(false,"Il s'échappe de l'orbe et s'envole…",now).dump(); }
        return respond(false,"L'orbe tremble… il résiste, réessaie !",now).dump();
      }
      return respond(false,"Action inconnue",now).dump();
    }
    if(op=="dungeon_start"){
      std::string did=cmd.value("dungeon_id",std::string("donjon0")); int idx=0; try{idx=std::stoi(did.substr(6));}catch(...){}
      idx=std::clamp(idx,0,7); int floor=g.dungeon_best.count(did)?g.dungeon_best.at(did):0;
      start_battle("donjon",idx*100+floor,{});
      return respond(true,fmt::format("Donjon étage {} : à toi de jouer !",floor+1),now).dump();
    }
    if(op=="tournament_start"){ if(!g.tournament_active){g.tournament_active=true;g.tournament_round=0;} start_battle("tournoi",g.tournament_round,{}); return respond(true,fmt::format("Tournoi manche {}/5",g.tournament_round+1),now).dump(); }
    if(op=="guild_donate"){ if(g.gold<250) return respond(false,"Il faut 250 or",now).dump(); g.gold-=250; g.guild_donations++; g.guild_xp+=35; if(g.guild_xp>=g.guild_level*200){g.guild_xp-=g.guild_level*200;g.guild_level++;} return respond(true,"Don à la Guilde Leaf : +35 XP de guilde",now).dump(); }
    if(op=="guild_boss"){ start_battle("guilde",g.guild_level,{}); return respond(true,"Boss de guilde simulé : les bots t'encouragent !",now).dump(); }
    if(op=="event_claim"){
      std::string day=day_string(now); if(g.event_day!=day){g.event_day=day;g.event_progress=0;g.event_claimed=false;}
      int goal=event_type_for_day(now)==4?12:event_type_for_day(now)==0?5:3;
      if(g.event_claimed) return respond(false,"Événement déjà récupéré aujourd'hui",now).dump();
      if(g.event_progress<goal) return respond(false,fmt::format("Événement : {}/{}",g.event_progress,goal),now).dump();
      g.event_claimed=true; int gold=600+g.player_level*80; g.gold+=gold; g.gems+=5; g.universal_fragments+=12;
      Egg e;e.id=g.next_id++;e.species=catalog()[rng_int(1000)].id;e.shiny=rng_chance(10);e.total=90;e.ready_at=now+90;g.eggs.push_back(e);
      return respond(true,fmt::format("Événement terminé : +{} or, +5 gemmes, +12 fragments, œuf mystère !",gold),now).dump();
    }
    if(op=="convert_gold"){
      int64_t amount=std::clamp<int64_t>(cmd.value("amount",int64_t(1000)),1000,100000);
      std::string day=day_string(now); if(g.conversion_day!=day){g.conversion_day=day;g.conversion_count=0;}
      int gems=int(amount/1000); if(g.conversion_count+gems>25) return respond(false,"Limite du jour : 25 gemmes converties",now).dump();
      if(g.gold<amount) return respond(false,fmt::format("Il faut {} or",amount),now).dump();
      g.gold-=amount; g.gems+=gems; g.conversion_count+=gems;
      return respond(true,fmt::format("Conversion : {} or → {} gemmes",amount,gems),now).dump();
    }
    if(op=="convert_gems"){ int gems=std::clamp(cmd.value("amount",1),1,100); if(g.gems<gems) return respond(false,"Pas assez de gemmes",now).dump(); g.gems-=gems; g.gold+=gems*700; g.food+=gems*80; return respond(true,fmt::format("{} gemmes → {} or + {} nourriture",gems,gems*700,gems*80),now).dump(); }
    if(op=="buy_orbs"){ if(g.gold<300) return respond(false,"Il faut 300 or",now).dump(); g.gold-=300; g.orbs+=5; return respond(true,"+5 orbes de capture",now).dump(); }
    if(op=="buy_pack"){
      std::string pack=cmd.value("pack",std::string("decouverte"));
      if(pack=="petit") pack="decouverte"; else if(pack=="moyen") pack="explorateur"; else if(pack=="grand") pack="fragments";
      if(pack=="fragments"){ if(g.gems<8) return respond(false,"Il faut 8 gemmes",now).dump(); g.gems-=8; g.universal_fragments+=25; return respond(true,"Pack fragments : +25 fragments universels",now).dump(); }
      if(pack=="explorateur"){ if(g.gold<900) return respond(false,"Il faut 900 or",now).dump(); g.gold-=900; g.orbs+=8; g.food+=300; return respond(true,"Pack explorateur : +8 orbes, +300 nourriture",now).dump(); }
      if(g.gold<600) return respond(false,"Il faut 600 or",now).dump();
      g.gold-=600; g.food+=250; g.orbs+=3; g.universal_fragments+=5;
      return respond(true,"Pack découverte : nourriture, orbes et fragments",now).dump();
    }
    if(op=="summon_species"){
      const Species* sp=find_species(cmd.value("species",std::string(""))); if(!sp) return respond(false,"Espèce inconnue",now).dump();
      int have=g.species_fragments.count(sp->id)?g.species_fragments[sp->id]:0;
      int use_species=std::min(have,sp->fragment_cost); int missing=sp->fragment_cost-use_species;
      if(missing>g.universal_fragments) return respond(false,fmt::format("Il faut {} fragments de {} (tu en as {} + {} universels)",sp->fragment_cost,sp->name,have,g.universal_fragments),now).dump();
      g.species_fragments[sp->id]-=use_species; g.universal_fragments-=missing;
      Egg e;e.id=g.next_id++;e.species=sp->id;e.shiny=rng_chance(3);e.form=sp->exclusive?1+rng_int(3):0;e.total=egg_seconds(sp);e.ready_at=now+e.total;g.eggs.push_back(e); discover_species(sp->id);
      return respond(true,fmt::format("Invocation par fragments : œuf {} à la nurserie !",sp->name),now).dump();
    }
    if(op=="fusion"){
      Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Dragon introuvable",now).dump(); if(d->stars>=5) return respond(false,"Déjà 5 étoiles",now).dump();
      int need=8+d->stars*8; int have=g.species_fragments.count(d->species)?g.species_fragments[d->species]:0;
      Dragon* dup=nullptr; for(auto& x:g.dragons) if(x.id!=d->id&&x.species==d->species&&!x.fav&&!x.companion) dup=&x;
      if(dup){ int dup_id=dup->id; g.dragons.erase(std::remove_if(g.dragons.begin(),g.dragons.end(),[&](const Dragon& x){return x.id==dup_id;}),g.dragons.end()); }
      else if(have+g.universal_fragments>=need){ int use=std::min(have,need); g.species_fragments[d->species]-=use; g.universal_fragments-=need-use; }
      else return respond(false,fmt::format("Fusion : il faut un doublon ou {} fragments",need),now).dump();
      d->stars++; gain_player_xp(30);
      return respond(true,fmt::format("Fusion réussie : {} passe {} étoile(s) !",d->name,d->stars),now).dump();
    }
    if(op=="rank_up"||op=="grade_up"){
      Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Dragon introuvable",now).dump();
      bool rank=op=="rank_up"; int& v=rank?d->rank:d->grade; if(v>=10) return respond(false,"Maximum atteint",now).dump();
      int cost=rank?500+v*450:350+v*300; if(g.gold<cost) return respond(false,fmt::format("Il faut {} or",cost),now).dump();
      g.gold-=cost; v++; return respond(true,fmt::format("{} : {} {}",d->name,rank?"rang":"grade",v),now).dump();
    }
    if(op=="form_awaken"){
      Dragon* d=find_dragon(cmd.value("dragon_id",-1)); int form=std::clamp(cmd.value("form",1),1,3); if(!d) return respond(false,"Dragon introuvable",now).dump();
      if(d->stage<2||d->level<15) return respond(false,"Forme X/Y/Z : dragon adulte niveau 15 minimum",now).dump();
      if(g.universal_fragments<30||g.gems<10) return respond(false,"Il faut 30 fragments universels et 10 gemmes",now).dump();
      g.universal_fragments-=30; g.gems-=10; d->form=form;
      return respond(true,fmt::format("{} éveille sa forme {} !",d->name,form==1?"X":form==2?"Y":"Z"),now).dump();
    }
    if(op=="customize"){
      Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Dragon introuvable",now).dump();
      d->custom1=(d->custom1+1)%10; d->custom2=(d->custom2+3)%10; d->custom_material=(d->custom_material+1)%8; d->aura=(d->aura+1)%6;
      return respond(true,fmt::format("{} change de couleurs, matériau et aura",d->name),now).dump();
    }
    if(op=="companion"){
      Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Dragon introuvable",now).dump();
      d->companion=!d->companion;
      return respond(true,d->companion?d->name+" te suit en exploration":d->name+" reste au royaume",now).dump();
    }
    if (op == "import_save") {
      std::string save = cmd.value("save", std::string(""));
      if (save.empty() || !import_save(save))
        return respond(false, "Sauvegarde illisible : rien n'a été écrasé", now).dump();
      tick(now);
      return respond(true, "Sauvegarde importée", now, true).dump();
    }
    if (op == "reset") {
      if (!cmd.value("confirm", false)) return respond(false, "Confirmation requise", now).dump();
      new_game(now);
      return respond(true, "Nouveau royaume créé", now, true).dump();
    }
    return respond(false, "Commande inconnue : " + op, now).dump();
  } catch (const std::exception& e) {
    logger()->error("Erreur commande {} : {}", op, e.what());
    return json{{"ok", false}, {"msg", std::string("Erreur interne : ") + e.what()}}.dump();
  }
}

}  // namespace leaf::dragons
