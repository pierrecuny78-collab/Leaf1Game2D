// LeafDragons core — original game, mechanics inspired by dragon-collecting
// games in general. No names, art or assets copied from any existing game.
#include "leaf/dragons.hpp"

#include <algorithm>
#include <array>
#include <cmath>
#include <map>
#include <sstream>
#include <unordered_set>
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
  std::string exclusivity_type="Non exclusif", exclusivity_source="Capture, reproduction ou fragments";
  std::string role="Frappe", personality="Calme"; int endurance=50, luck=10, charm=10;
  // LeafDragons 5.0 : plan corporel, famille/variante, motif d'œuf.
  int body_plan=0, family_id=0, variant=0, egg_pattern=0;
  int accessory=0, pet_kind=0, catalog_index=0, visual_seed=0;
  std::string family_name;
  // LeafDragons 7.0 : 1000 archétypes (50 types x 20 lignées), 2 espèces chacun.
  int archetype_id=0, creature_kind=0, archetype_lineage=0, era=0;
  std::string archetype_name, creature_kind_name, archetype_talent, archetype_role, archetype_habitat, archetype_accessory;
  std::string archetype_silhouette, archetype_signature, archetype_favorite;
  int total() const { return hp/3 + atk + def + spd + sp_atk + sp_def; }
};
uint64_t hash64(uint64_t x){ x^=x>>33; x*=0xff51afd7ed558ccdULL; x^=x>>33; x*=0xc4ceb9fe1a85ec53ULL; x^=x>>33; return x; }
// 12 plans corporels originaux Leaf (mécanique/silhouette seulement).
const char* body_plan_name(int plan){
  static const char* n[]={"Dragon classique","Wyverne bipède","Quadrupède à crocs","Carapacé crabe","Scorpion","Serpent",
                          "Tortue","Oiseau","Insecte","Léviathan","Golem","Félin ailé",
                          "Hippocampe céleste","Araignée cristal","Chauve-souris astrale","Renard esprit"};
  return n[std::clamp(plan,0,15)];
}
const char* variant_name(int variant){
  static const char* n[]={"Base","Élémentaire","Rare","Secrète"};
  return n[std::clamp(variant,0,3)];
}
const char* egg_motif_name(int pattern){
  static const char* n[]={"Taches","Rayures","Écailles","Flammes","Vagues","Feuilles",
                          "Étoiles","Cristaux","Spirales","Lunaires","Runes","Arc-en-ciel"};
  return n[std::clamp(pattern,0,11)];
}
// 250 familles déterministes (25 racines x 10 terminaisons), noms inventés.
std::string family_name_for(int family_id){
  static const char* roots[]={"Astra","Nébu","Obsi","Crya","Pyra","Sylva","Terra","Volta","Glacia","Lumia",
                              "Umbra","Chroma","Draco","Vanta","Solé","Luna","Magma","Coral","Runa","Onyx",
                              "Prisma","Ferro","Flora","Vesper","Auror"};
  static const char* ends[]={"lins","gors","vanes","drals","mires","scales","wings","horns","crests","novas",
                             "pattes","plumes","carapaces","flammes","vagues","feuilles","étoiles","runes","brumes","aurores"};
  int f=std::clamp(family_id,0,499);
  return std::string("Famille ")+roots[f%25]+ends[f/25];
}
const std::array<const char*,50>& creature_kinds(){
  static const std::array<const char*,50> k={"Dragon","Licorne","Insecte","Phénix","Griffon","Kraken","Cerbère","Sphinx","Pégase","Hydre",
  "Chimère","Tortue-monde","Renard esprit","Loup lunaire","Ours cristal","Serpent","Crabe","Scorpion","Araignée","Chauve-souris",
  "Hippocampe","Golem","Fée","Lutin","Robot","Dinosaure","Mammouth","Requin volant","Basilic","Manticore",
  "Kelpie","Selkie","Vouivre","Qilin","Baku","Tanuki","Kitsune","Roc","Garuda","Naga",
  "Fenrir","Jörmungandr miniature","Valkyrie animale","Djinn","Génie des sables","Esprit de forêt","Gardien de pierre","Chat astral","Chouette oracle","Axolotl royal"};
  return k;
}
const std::array<const char*,20>& archetype_lineages(){
  static const std::array<const char*,20> k={"des Braises","des Marées","de Sylvaris","de Rocavel","des Tempêtes","d'Aurore","du Soleil","des Brumes","de Chromys","Astral",
  "Fossile","Cristal","des Échos","des Ancêtres","Arc-en-ciel","Obsidienne","des Runes","des Saisons","du Vide","Leaf"};
  return k;
}
const std::array<const char*,8>& era_names(){
  static const std::array<const char*,8> k={"Préhistoire","Antiquité","Médiéval","Renaissance","Industriel","Moderne","Futur","Cosmique"};
  return k;
}
struct ArchetypeInfo{int id=0,kind=0,lineage=0,era=0,body_plan=0,element=0;std::string name,kind_name,talent,role,habitat,accessory,silhouette,signature,favorite;};
ArchetypeInfo archetype_for_id(int id){
  ArchetypeInfo a; a.id=std::clamp(id,0,999); a.kind=a.id%50; a.lineage=a.id/50; a.era=(a.lineage+a.kind)%8;
  // Silhouette lisible par type (licorne != insecte != kraken), lignée = variation.
  static const int kind_plan[]={0,2,8,7,11,9,2,11,2,5,0,6,15,2,2,5,3,4,13,14,12,10,7,11,10,1,2,9,5,11,2,9,1,2,11,11,15,7,7,5,2,5,7,11,5,15,10,11,7,9};
  a.body_plan=kind_plan[a.kind]; a.element=(a.kind*3+a.lineage)%10;
  a.kind_name=creature_kinds()[a.kind];
  a.name=a.kind_name+" "+archetype_lineages()[a.lineage];
  static const char* talents[]={"Souffle élémentaire","Corne guérisseuse","Ailes de soie","Renaissance de flamme","Regard du ciel","Tentacules des profondeurs","Triple garde","Énigme protectrice","Course des nuages","Têtes régénérantes","Corps composite","Île vivante","Illusion douce","Hurlement lunaire","Armure cristal","Mue régénérante","Pince forteresse","Dard runique","Toile astrale","Écholocation","Crinière de corail","Cœur de pierre","Poussière de lumière","Chance des bois","Cœur mécanique","Rugissement fossile","Défenses de givre","Nageoires du ciel","Regard pétrifiant","Queue de tempête","Galop des rivières","Manteau des marées","Ailes de vouivre","Pas de jade","Mange-rêves","Farce métamorphe","Neuf queues de feu","Ailes de montagne","Serres du soleil","Capuchon royal","Faim de lune","Anneau des mers","Lance d'aurore","Lampe des sables","Vents du désert","Racines gardiennes","Porte de pierre","Griffes d'étoiles","Vision des destins","Sourire régénérant"};
  static const char* lineage_traits[]={"flamme patiente","marée dansante","feuilles chantantes","pierre fidèle","vent joueur","aube douce","soleil brave","brume discrète","prisme curieux","étoile guide","mémoire fossile","cristal pur","écho lointain","sagesse ancienne","arc-en-ciel rare","ombre élégante","rune vivante","saison changeante","vide apaisé","cœur Leaf"};
  static const char* lineage_materials[]={"braise","perle","feuille","granite","plume","rosée","or solaire","brume","prisme","poussière d'étoile","fossile","cristal","coquillage écho","bois ancien","opale","obsidienne","rune","pétale","verre du vide","feuille Leaf"};
  static const char* lineage_places[]={"près des volcans doux","au bord des marées","dans les forêts claires","sur les plateaux","dans les vents hauts","aux jardins de l'aube","dans les plaines solaires","près des lacs de brume","aux grottes de prisme","sous les étoiles","dans les ruines fossiles","aux îles cristal","dans les donjons d'écho","près des temples anciens","aux prairies arc-en-ciel","dans les vallées d'ombre","aux cercles de runes","dans les vergers des saisons","aux portes du vide","au cœur du royaume Leaf"};
  a.talent=std::string(talents[a.kind])+" • "+lineage_traits[a.lineage];
  static const char* roles[]={"Frappe","Soutien","Vitesse","Frappe","Vitesse","Contrôle","Mur","Contrôle","Vitesse","Mur"};
  a.role=roles[a.kind%10];
  static const char* habitats[]={"Habitats élémentaires","Prairies arc-en-ciel","Serres et forêts","Volcans et temples","Cimes et tours","Ports et abysses","Portes du royaume","Ruines et bibliothèques","Îles flottantes","Marais et rivières"};
  a.habitat=std::string(habitats[a.kind%10])+", "+lineage_places[a.lineage]+" ("+era_names()[a.era]+")";
  static const char* accessories[]={"Couronne de feuilles","Corne torsadée","Ailes irisées","Plumes de braise","Crête d'aigle","Perles des abysses","Collier triple","Coiffe dorée","Fer à cheval d'argent","Écailles multiples","Queue de serpent","Jardin sur carapace","Masque esprit","Croissant lunaire","Cristaux dorsaux","Anneaux runiques","Coquillage royal","Aiguillon doré","Diadème de toile","Oreilles sonar","Crinière corail","Rune de cœur","Baguette de lumière","Chapeau de mousse","Antenne Leaf","Crête fossile","Défenses gravées","Aileron céleste","Couronne de pierre","Crinière de lion","Bride de jonc","Manteau de perles","Ailes de cuir","Bois de jade","Sac de rêves","Feuille métamorphe","Queue de flamme","Plume géante","Soleil miniature","Capuchon de cobra","Chaîne brisée","Écaille du monde","Ailes de lumière","Lampe miniature","Turbant des sables","Couronne de racines","Clé de pierre","Collier d'étoiles","Monocle oracle","Branche régénérante"};
  a.accessory=std::string(accessories[a.kind])+" en "+lineage_materials[a.lineage];
  a.silhouette=std::string(body_plan_name(a.body_plan))+" "+lineage_traits[a.lineage];
  a.signature=a.talent+" — geste signature de la lignée "+archetype_lineages()[a.lineage];
  static const char* foods[]={"baies chaudes","algues sucrées","nectar de fleurs","graines dorées","poissons volants","fruits des nuages","miel de montagne","champignons doux","cristaux de sucre","herbes étoilées"};
  a.favorite=foods[(a.kind+a.lineage)%10];
  return a;
}
void enrich_species(Species& s,int idx){
  s.catalog_index=idx; s.visual_seed=int(hash64(uint64_t(idx+1)*0x9e3779b97f4a7c15ULL)%2000000000ULL)+1;
  uint64_t h=hash64(uint64_t(idx+1)*0x9e3779b97f4a7c15ULL ^ uint64_t(s.element+3));
  s.sp_atk=8+s.rarity*8+int(h%17); s.sp_def=7+s.rarity*7+int((h>>8)%15);
  s.acc=82+int((h>>16)%18); s.eva=3+int((h>>24)%22)+s.rarity; s.crit=3+int((h>>32)%24)+s.rarity*2;
  s.body=idx%12; s.horn=(idx/12)%10; s.wing=(idx/120)%10; s.tail=(idx/7)%10;
  // 5.0 : body_plan = body existant (aucun id/nom/stat changé), 250 familles
  // de 4 variantes selon l'index du catalogue, motif d'œuf déterministe.
  s.body_plan=idx<1000?s.body:idx%16; s.body=s.body_plan; s.family_id=idx/4; s.variant=idx%4;
  s.accessory=(idx/5)%16; s.pet_kind=(idx/9)%12;
  s.family_name=family_name_for(s.family_id); s.egg_pattern=(idx*7+3)%12;
  { auto arch=archetype_for_id(idx/2); s.archetype_id=arch.id; s.creature_kind=arch.kind;
    s.archetype_lineage=arch.lineage; s.era=arch.era; s.archetype_name=arch.name;
    s.creature_kind_name=arch.kind_name; s.archetype_talent=arch.talent; s.archetype_role=arch.role;
    s.archetype_habitat=arch.habitat; s.archetype_accessory=arch.accessory;
    s.archetype_silhouette=arch.silhouette; s.archetype_signature=arch.signature; s.archetype_favorite=arch.favorite;
    s.body_plan=arch.body_plan; s.body=arch.body_plan; }
  s.pattern=(idx/11)%12; s.material=(idx/13)%8; s.color_shift=(idx/17)%12;
  s.height_cm=45+int((h>>40)%420)+s.rarity*35; s.weight_kg=4+int((h>>48)%900)+s.rarity*45;
  static const char* origins[]={"Île des Braises","Archipel des Marées","Forêt de Sylvaris","Plateau de Rocavel","Cimes des Tempêtes","Banquise d'Aurore","Jardins du Soleil","Vallée des Brumes","Forges de Chromys","Sanctuaire Astral","Ruines Fossiles","Île Cristal","Donjon des Échos","Ciel des Ancêtres"};
  static const char* talents[]={"Regard perçant","Écailles régénérantes","Souffle concentré","Pas silencieux","Aura protectrice","Instinct de chasse","Cœur de tempête","Mémoire ancienne","Vol acrobatique","Carapace vivante","Flamme intérieure","Lien mystique"};
  s.origin=origins[idx%14]; s.talent=talents[(idx/3)%12]; static const char* pers[]={"Douce","Brave","Rusée","Calme","Fougueuse"}; s.personality=pers[idx%5];
  s.weakness=kElements[(s.element+8)%10].name;
  s.fragment_cost=10+s.rarity*15+(s.exclusive?40:0);
  s.evolution=s.rarity>=4?"Forme ancestrale X/Y/Z":"Évolution par niveau, fusion et fragments";
  s.endurance=35+s.rarity*12+int((h>>52)%45); s.luck=3+int((h>>20)%35)+s.rarity*3; s.charm=5+int((h>>28)%55)+s.rarity*5;
  s.role=s.def+s.sp_def>=s.atk+s.sp_atk+18?"Mur":s.spd>=34?"Vitesse":s.sp_atk>s.atk+12?"Contrôle":s.hp>=260?"Soutien":"Frappe";
  if(s.exclusive){
    static const char* types[]={"Exclusif événement","Exclusif donjon","Exclusif guilde","Exclusif saison","Exclusif unique"};
    static const char* sources[]={"Événements rotatifs et fragments","Donjons et fragments","Boss/missions de guilde et fragments","Saison de la route des îles et fragments","Rencontre rare, échange ou fragments"};
    int k=idx%5; s.exclusivity_type=types[k]; s.exclusivity_source=sources[k];
  }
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
  for(int idx=60; idx<2000; ++idx){
    int n=idx-60;
    Species s;
    s.element=idx%10;
    s.element2=(idx%3==0)?(s.element+1+(idx/10)%9)%10:-1;
    int roll=int(hash64(uint64_t(idx)*2654435761ULL)%100);
    s.rarity=roll<34?0:roll<62?1:roll<82?2:roll<94?3:4;
    s.exclusive=(idx%37==0)||(s.rarity==4&&idx%5==0);
    std::string name=std::string(pre[n%40])+mid[(n/40)%40]+suf[(n/1600+n*7)%40];
    if(idx>=1000){ static const char* extra[]={"ara","elo","ira","ora","una","exa","ilo","ova","yra","aza",
      "emi","oni","uki","eza","aro","ila","uno","evi","oxa","yri","ama","eno","isi","oru","uva",
      "ezi","aki","olo","umi","eri","oxi","yva","azae","emir","onix","ulys","ezan","arok","iluna","unor","evia"};
      name += extra[(n/40)%40]; }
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

struct DecorInfo { const char* id; const char* name; const char* emoji; int cost; const char* function; const char* interior; };
inline const std::vector<DecorInfo>& decor_catalog(){
  static const std::vector<DecorInfo> d={
   {"arbre","Arbre ancien","🌳",120,"Fruits, baies et nids","Canopée aux lucioles"},{"rocher","Rocher runique","🪨",100,"Minerais et runes","Grotte des échos"},
   {"fontaine","Fontaine claire","⛲",450,"Soin et eau pure","Source souterraine"},{"chateau","Château Leaf","🏰",2500,"Trône, quêtes royales, trésor","Salle du trône"},
   {"tour","Tour du guet","🗼",1200,"Observation et défense","Observatoire de la tour"},{"nid","Nid douillet","🪺",600,"Œufs et bébés dragons","Nurserie perchée"},
   {"portail_decor","Portail ancien","🌀",900,"Voyages et anomalies","Entre-mondes"},{"cristal","Cristal mystique","🔮",800,"Énergie et fragments","Cœur de cristal"},
   {"ruine","Ruine oubliée","🏛️",700,"Fossiles et secrets","Temple enfoui"},{"phare","Phare des brumes","🗽",1500,"Navigation et signaux","Chambre de la lumière"},
   {"mare","Mare aux nénuphars","🪷",350,"Poissons, perles, calme","Reflet secret"},{"cascade","Cascade chantante","🌊",650,"Énergie eau et trésors","Grotte derrière la chute"},
   {"pont","Pont arc-en-ciel","🌈",550,"Passage et rencontres","Arche des voyageurs"},{"marche","Marché flottant","🧺",900,"Échanges et prix du jour","Échoppes des bots"},
   {"atelier","Atelier Leaf","🛠️",1000,"Équipements et runes","Forge des inventeurs"},{"bibliotheque","Bibliothèque vivante","📚",1100,"Talents et cartes","Rayonnages secrets"},
   {"serre","Serre tropicale","🌺",850,"Nourriture rare","Jardin intérieur"},{"observatoire","Observatoire astral","🔭",1400,"Étoiles et shiny","Coupole des constellations"},
   {"forge","Forge volcanique","🔥",1300,"Force et équipements","Cœur de la forge"},{"sanctuaire","Sanctuaire paisible","🕊️",1200,"Soin, lien, endurance","Jardin de méditation"},
   {"grotte","Grotte aux échos","🦇",750,"Donjon miniature","Galeries sonores"},{"volcan","Mini-volcan","🌋",1600,"Feu, minerais, boss","Chambre de magma"},
   {"glacier","Glacier miniature","🧊",1500,"Glace et fossiles","Palais de givre"},{"jardin","Jardin des saisons","🌷",500,"Événements et nourriture","Serre des quatre saisons"},
   {"theatre","Théâtre des dragons","🎭",950,"Spectacles et charme","Scène secrète"},{"ecole","École des dresseurs","🎓",1000,"Stratégie et entraînement","Salle des cartes"}};
  return d;
}
const DecorInfo* find_decor(const std::string& id){ for(auto& d:decor_catalog()) if(id==d.id) return &d; return nullptr; }
struct EventInfo { const char* id; const char* name; const char* desc; const char* kind; const char* track; int goal; int days; };
inline const std::vector<EventInfo>& event_catalog(){
  static const std::vector<EventInfo> e={
   {"festival_combat","Festival des Combats","Gagne des combats, tournoi et cartes tactiques.","battle","quotidien",5,1},
   {"chasse_shiny","Chasse Shiny","Capture des sauvages, shiny plus fréquents.","capture","quotidien",3,1},
   {"semaine_donjons","Semaine des Donjons","Termine des donjons, exclusives et fragments.","dungeon","hebdomadaire",4,7},
   {"eclosions","Fête des Éclosions","Fais éclore des œufs.","hatch","quotidien",2,1},
   {"grande_exploration","Grande Exploration","Explore, voyage sur la route des 25 îles.","explore","quotidien",12,1},
   {"printemps_dragons","Printemps des Dragons","Reproductions et lien renforcé.","breed","saison",6,14},
   {"recolte_royale","Récolte du Royaume","Récolte, décore et fais vivre tes îles.","collect","quotidien",5,1},
   {"invasion_monstres","Invasion de Monstres","Repousse les monstres des îles voisines.","monster","hebdomadaire",4,7},
   {"boss_monde","Boss du Monde","Affronte le gardien colossal avec ta guilde simulée.","guild","hebdomadaire",3,7},
   {"ile_temporaire","Île Temporaire Mystère","Voyage, entre dans les lieux, trouve le trésor.","interior","hebdomadaire",5,7},
   {"tournoi_cartes","Tournoi des Cartes","Gagne avec cartes, combos et formation.","battle","hebdomadaire",6,7},
   {"migration","Grande Migration","Rencontre les dragons migrateurs sur la route des 25 îles.","capture","saison",8,14},
   {"eclipse","Éclipse Astrale","Shiny, formes X/Y/Z et sanctuaires renforcés.","interior","saison",6,14},
   {"marche_nocturne","Marché Nocturne","Échange, enchéris, négocie avec les dresseurs simulés.","trade","hebdomadaire",5,7},
   {"guerre_guildes","Guerre des Guildes","Prépare ta défense et attaque les bases simulées.","guild","saison",6,14},
   {"expedition_coop","Expédition Coopérative","Explore et aide ta guilde simulée.","explore","hebdomadaire",16,7}};
  return e;
}
struct BotInfo { const char* id; const char* name; const char* personality; const char* guild; const char* role; int base_level; int element; };
inline const std::vector<BotInfo>& bot_catalog(){
  static const std::vector<BotInfo> b={
   {"lina","Lina la Brave","protectrice","Ailes de Jade","Cheffe",12,0},{"kael","Kael des Cimes","compétitif","Gardiens du Ciel","Attaquant",15,4},
   {"mira","Mira Cristal","collectionneuse","Ordre Cristal","Éclaireuse",11,5},{"noa","Noa Tempête","imprévisible","Gardiens du Ciel","Éclaireur",14,4},
   {"sacha","Sacha Brume","stratège","Ordre Cristal","Tacticienne",16,7},{"elio","Élio Soleil","généreux","Ailes de Jade","Soutien",10,6},
   {"nina","Nina Fossile","exploratrice","Ailes de Jade","Archéologue",13,3},{"rayan","Rayan Nova","marchand","Ordre Cristal","Négociateur",12,8},
   {"iris","Iris Astrale","mystique","Gardiens du Ciel","Oracle",17,9},{"tom","Tom Obsidienne","rival loyal","Gardiens du Ciel","Défenseur",15,7},
   {"maya","Maya Marée","calme","Ailes de Jade","Soigneuse",11,1},{"hugo","Hugo Forge","artisan","Ordre Cristal","Forgeron",13,8},
   {"lea","Léa Sylve","jardinière","Ailes de Jade","Décoratrice",9,2},{"enzo","Enzo Volcan","fonceur","Gardiens du Ciel","Attaquant",14,0},
   {"zoe","Zoé Givre","précise","Ordre Cristal","Contrôle",12,5},{"adam","Adam Roc","patient","Ailes de Jade","Mur",13,3},
   {"eva","Eva Éclipse","secrète","Ordre Cristal","Éclaireuse",18,7},{"leo","Léo Zéphyr","joyeux","Gardiens du Ciel","Vitesse",10,4},
   {"ana","Ana Perle","négociatrice","Ailes de Jade","Marchande",12,1},{"max","Max Titan","ambitieux","Gardiens du Ciel","Champion",19,8},
   {"nia","Nia Rêve","rêveuse","Ordre Cristal","Soutien",11,9},{"sam","Sam Braise","rival amical","Ailes de Jade","Attaquant",13,0},
   {"ila","Ila Aurore","guide","Gardiens du Ciel","Guide",14,6},{"rex","Rex Fossile","collectionneur féroce","Ordre Cristal","Chasseur",17,3}};
  return b;
}
const BotInfo* find_bot(const std::string& id){ for(auto& b:bot_catalog()) if(id==b.id) return &b; return nullptr; }

// ---------------- Titres attrayants (pas seulement "Exclusif") ----------------
struct TitleInfo{ std::string id,label,family,icon,color,source,effect; int rarity=0,power_bonus=0,trade_bonus=0,bot_desire=0; bool obtainable=true; };
inline std::string title_slug(const std::string& label){
  std::string out; for(size_t i=0;i<label.size();){ unsigned char c=label[i];
    if(c<128){ if(std::isalnum(c)) out+=char(std::tolower(c)); else if(!out.empty()&&out.back()!='_') out+='_'; i++; }
    else { std::string two=label.substr(i,2); char m='x';
      if(two=="é"||two=="è"||two=="ê")m='e'; else if(two=="à"||two=="â")m='a'; else if(two=="î"||two=="ï")m='i';
      else if(two=="ô")m='o'; else if(two=="ù"||two=="û")m='u'; else if(two=="ç")m='c';
      if(m!='x') out+=m; i+=2; } }
  while(!out.empty()&&out.back()=='_') out.pop_back(); return out;
}
inline const std::vector<TitleInfo>& title_catalog(){
  static const std::vector<TitleInfo> catalog=[]{
    std::vector<TitleInfo> out;
    auto add_family=[&](const char* family,const char* icon,const char* color,const char* source,const char* effect,
                        const std::vector<const char*>& labels,int rarity_base){
      for(size_t i=0;i<labels.size();++i){ TitleInfo t; t.label=labels[i]; t.id=title_slug(t.label); t.family=family; t.icon=icon; t.color=color;
        t.rarity=std::clamp(rarity_base+int(i*7/std::max<size_t>(1,labels.size())),0,7);
        t.source=source; t.effect=effect;
        t.power_bonus=t.rarity*2+(std::string(family)=="Rôle"?3:std::string(family)=="Forme"?2:1);
        t.trade_bonus=4+t.rarity*9+(std::string(family)=="Source"?12:0);
        t.bot_desire=10+t.rarity*13+(std::string(family)=="Source"?18:0);
        t.obtainable=!(t.label=="Anniversaire"||t.label=="Première édition"||t.label=="Prototype"||t.label=="Introuvable");
        if(!t.obtainable) t.source="Titre passé : échange, fragments ou retour d'événement";
        out.push_back(t); }
    };
    add_family("Prestige","👑","#FFD166","Rareté de l'espèce, rang, grade et exploits","Puissance, aura de carte et valeur d'échange",
      {"Commun","Peu commun","Rare","Très rare","Épique","Légendaire","Mythique","Divin","Cosmique","Primordial","Ancestral","Éternel","Infini","Absolu","Ultime","Royal","Impérial","Noble","Souverain","Gardien","Champion","Héros","Maître","Seigneur","Empereur"},0);
    add_family("Source","✨","#C084FC","Événements, donjons, guilde, arène, quêtes et secrets","Désir des bots, fragments et bonus de source",
      {"Exclusif","Édition limitée","Événement","Festival","Saison","Anniversaire","Invasion","Boss","Donjon","Guilde","Arène","Tournoi","Quête","Secret","Caché","Introuvable","Unique","Prototype","Expérimental","Première édition","Numéroté","Collector","Trésor","Relique","Artefact vivant"},2);
    add_family("Forme","🌀","#67E8F9","Forme, shiny, fusion, aura, personnalisation et évolution","Stats, effet visuel et valeur de collection",
      {"Forme X","Forme Y","Forme Z","Alpha","Oméga","Prime","Néo","Ultra","Méga","Giga","Titan","Colossal","Mini","Shiny","Chromatique","Arc-en-ciel","Doré","Argenté","Cristal","Ombre","Lumière","Corrompu","Purifié","Éveillé","Transcendant","Fusionné","Hybride","Mutant","Fossile","Mécanique","Spectral","Runique"},1);
    add_family("Rôle","⚔️","#FCA5A5","Rôle tactique et vraies statistiques","Force, endurance, défense, vitesse ou énergie selon le rôle",
      {"Tank","Défenseur","Berserker","Assassin","Stratège","Soigneur","Soutien","Contrôleur","Brise-bouclier","Chasseur de boss","Maître d'élément","Endurant","Foudroyant","Mur vivant","Éclaireur","Gardien du groupe"},1);
    add_family("Personnalité","💚","#86EFAC","Nature, talent, lien, lignée, stade et compagnon","Lien, charme, reproduction et désir des collectionneurs",
      {"Nature douce","Nature brave","Nature rusée","Nature calme","Nature fougueuse","Talent caché","Affinité rare","Bébé","Jeune","Adulte","Ancien","Volant","Monture","Compagnon","Lignée pure","Sang ancien","Pedigree royal","Âme jumelle"},0);
    return out;
  }();
  return catalog;
}
const TitleInfo* find_title(const std::string& id_or_label){
  std::string slug=title_slug(id_or_label);
  for(auto& t:title_catalog()) if(t.id==slug||t.label==id_or_label) return &t; return nullptr;
}
json title_json(const TitleInfo& t){
  return {{"id",t.id},{"label",t.label},{"family",t.family},{"icon",t.icon},{"color",t.color},{"rarity",t.rarity},
          {"source",t.source},{"obtainable",t.obtainable},{"availability",t.obtainable?"Actuellement obtainable":"Passé : échange/fragments/retour"},
          {"effect",t.effect},{"power_bonus",t.power_bonus},{"trade_bonus",t.trade_bonus},{"bot_desire",t.bot_desire}};
}
void add_title_unique(std::vector<const TitleInfo*>& out,const std::string& label){ auto* t=find_title(label); if(t&&std::find(out.begin(),out.end(),t)==out.end()) out.push_back(t); }
std::vector<const TitleInfo*> titles_for_species(const Species& sp){
  std::vector<const TitleInfo*> out;
  static const char* rarity_titles[]={"Commun","Peu commun","Rare","Épique","Légendaire","Mythique","Divin"};
  add_title_unique(out,rarity_titles[std::clamp(sp.rarity,0,6)]);
  if(sp.exclusive){ add_title_unique(out,"Exclusif");
    if(sp.exclusivity_type.find("événement")!=std::string::npos) add_title_unique(out,"Événement");
    else if(sp.exclusivity_type.find("donjon")!=std::string::npos) add_title_unique(out,"Donjon");
    else if(sp.exclusivity_type.find("guilde")!=std::string::npos) add_title_unique(out,"Guilde");
    else if(sp.exclusivity_type.find("saison")!=std::string::npos) add_title_unique(out,"Saison");
    else add_title_unique(out,"Unique");
    if(sp.rarity>=5) add_title_unique(out,"Collector");
  }
  add_title_unique(out,sp.role=="Mur"?"Tank":sp.role=="Soutien"?"Soigneur":sp.role=="Contrôle"?"Contrôleur":sp.role=="Vitesse"?"Foudroyant":"Berserker");
  if(sp.endurance>=95) add_title_unique(out,"Endurant");
  if(sp.rarity>=6) add_title_unique(out,"Primordial");
  std::sort(out.begin(),out.end(),[](const TitleInfo* a,const TitleInfo* b){return a->rarity>b->rarity;});
  return out;
}
int titles_trade_bonus(const std::vector<const TitleInfo*>& titles){ int n=0; for(auto* t:titles)n+=t->trade_bonus; return std::min(260,n); }
int titles_power_bonus(const std::vector<const TitleInfo*>& titles){ int n=0; for(auto* t:titles)n+=t->power_bonus; return std::min(38,n); }

// ---------------------------------------------------------------- state
struct Dragon {
  int id; std::string species, name;
  int level = 1, xp = 0, stage = 0;  // 29.0: 0 bébé ... 8 transcendant (œuf = stade visuel 0/10)
  bool fav = false;
  int habitat = -1;                   // element index housed in, -1 = réserve
  int stars=0, rank=0, grade=0, form=0; // form 0 none 1 X 2 Y 3 Z
  bool shiny=false, companion=false;
  int custom1=-1, custom2=-1, custom3=-1, custom_material=-1, aura=0, island=0;
  int material1=-1, material2=-1, material3=-1, anim_pose=0, habitat_slot=0;
  bool wishlist=false;
  std::string role="Auto", equipment="", rune="";
  int talent_level=0, endurance_training=0, bond=0, formation=0;
  std::vector<std::string> earned_titles;
  int evolution_pity=0, evolution_attempts=0;
  std::vector<std::string> evolution_history;
  std::string evolution_branch="Sûre";
  // LeafDragons 8.0 : pet deck / inventaire cartes.
  int size_tier=0; bool locked=false; int deck_slot=-1;
  // LeafDragons 11.0 (schéma 12) : généalogie persistante.
  int parent_a=-1, parent_b=-1, generation=0;
  std::vector<std::string> inherited_traits;
  // 36.0 additif : IV 0..31 par stat (-1 = inconnu, anciennes saves), nature.
  std::array<int,6> iv36{{-1,-1,-1,-1,-1,-1}};
  std::string nature36;
};
struct Egg { int id; std::string species; int64_t ready_at = 0, total = 60; bool shiny=false; int form=0; int xp_reward=0; int size_tier=0; bool secret=false;
  int parent_a=-1, parent_b=-1, generation=0; std::vector<std::string> inherited_traits; };
struct Placement { int uid=0; std::string kind,item,label; int x=0,y=0,rot=0; double fx=-1,fy=-1; std::string origin="player"; }; // 39 origin player/system/legacy // fx/fy libres 0..1000 (10.0), x/y = ancien quadrillage migré
struct Island { int id=0, theme=2, level=1; std::string name; std::vector<Placement> placements; };
struct Expedition { int dragon_id = -1; int64_t ends_at = 0; int kind = 0; };

struct Game {
  int schema = 17;
  std::string profile = "Royaume";
  int64_t gold = 1500, food = 300, gems = 25;
  int player_level = 1, player_xp = 0;
  std::vector<Dragon> dragons;
  std::vector<Egg> eggs;
  int breed_a = -1, breed_b = -1;
  int64_t breed_ready_at = 0;
  std::string breed_species; int breed_xp_reward = 0;   // choisi pondéré au breed_start (5.0)
  int breed_preview_a = -1, breed_preview_b = -1;        // dernier aperçu (sans consommation)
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
  int schema_v2 = 17;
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
  std::map<std::string,int> inventory;
  std::vector<std::string> trade_history;
  std::map<std::string,int> bot_xp, bot_relations, market_sold, event_progress_map, event_stage, interior_visits;
  std::map<std::string,int64_t> interior_last;
  std::vector<std::string> discovered_nodes, visited_nodes;
  int archipelago_x=0, archipelago_y=0, guild_war_points=0, guild_war_wins=0;
  std::string interior_item, interior_label, interior_npc, interior_room;
  int interior_island=0, interior_uid=-1, interior_seed=0, interior_room_index=0;
  bool interior_active=false, notifications=true;
  int quality_mode=1; // 0 calme 1 équilibré 2 riche
  int dungeon_run_id=-1, dungeon_run_floor=0, dungeon_run_room=0;
  int64_t trades_done=0, interiors_done=0, travels_done=0;
  // LeafDragons 4.0
  std::array<int64_t,10> habitat_bank{};
  std::vector<std::string> wishlist_species;
  std::map<std::string,int> negotiation_round, negotiation_patience, auction_high, auction_round;
  std::map<std::string,std::string> negotiation_status, auction_leader, people_mood;
  int64_t people_progress_at=0;
  // LeafDragons 5.0 (schéma 7) : îles thématiques + tours gardiennes.
  std::array<bool,8> themed_unlocked{{true,false,false,false,false,false,false,false}};
  std::array<int,8> themed_level{{1,0,0,0,0,0,0,0}};
  int current_themed_island = 0;
  std::array<int,10> tower_level{{1,1,1,1,1,1,1,1,1,1}};
  std::array<int,10> tower_dragon{{-1,-1,-1,-1,-1,-1,-1,-1,-1,-1}};
  // LeafDragons 6.0 (schéma 8)
  std::map<std::string,int> structure_inventory;
  int hero_power=0; std::string world_zone="capitale_leaf"; std::vector<std::string> visited_zones{"capitale_leaf"};
  int64_t daily_last_day=-1; int daily_streak=0; int64_t daily_claimed_day=-1;
  bool trade_active=false; std::string trade_bot; std::vector<int> trade_my_dragons;
  std::map<std::string,int> trade_my_items, trade_bot_items; std::vector<std::string> trade_bot_species;
  bool trade_my_accept=false, trade_bot_accept=false; int64_t trade_deadline=0; int trade_round=0;
  // LeafDragons 7.0 (schéma 9) : ères, royaume défensif, raids, héros, donjons.
  int current_era=0; std::array<bool,8> era_unlocked{{true,false,false,false,false,false,false,false}};
  std::map<std::string,int> artifacts; int museum_level=1; int64_t museum_donations=0;
  std::map<std::string,int> kingdom_levels;
  int hero_level=1, hero_talent=0, hero_equipment=0, hero_rune=0;
  int trophies=0, raid_wins=0, raid_losses=0, defense_wins=0, defense_losses=0;
  int64_t shield_until=0; std::string scouted_kingdom; std::vector<std::string> raid_history;
  int dungeon_route=0; int64_t dungeon_sweeps=0;
  // LeafDragons 8.0 (schéma 10) : boutique d'œufs, deck, index.
  std::map<std::string,int> egg_pity;
  std::vector<std::string> egg_history, egg_last_results, index_rewards_claimed;
  int64_t eggs_opened=0; int egg_luck_charges=3; bool egg_auto_hatch=true;
  // LeafDragons 10.0 : tableau trade actualisable/recherchable.
  int trade_refresh_count=0, trade_filter_element=-1, trade_filter_rarity=-1;
  int trade_min_value=0, trade_max_value=0, trade_sort=0; std::string trade_query;
  // LeafDragons 11.0 (schéma 12) : guilde vivante, journal, lignée, destination.
  int guild_banner=0; std::vector<std::string> guild_chat, guild_quests_claimed;
  std::vector<std::string> trainer_journal, breed_history;
  double avatar_tx=-1, avatar_ty=-1;
  // LeafDragons 12.0 (schéma 13) : stratégie, chantiers, simulations.
  std::map<std::string,int64_t> construction_finish;
  std::map<std::string,std::string> layouts;
  std::array<int,6> formation_dragons{{-1,-1,-1,-1,-1,-1}};
  std::array<std::string,6> formation_roles{{"Tank","Dégâts","Dégâts","Soin","Contrôle","Invocation"}};
  std::map<std::string,int> skill_levels;
  std::string ai_mode="Équilibrée";
  int64_t sim_day=0; std::vector<std::string> sim_journal, battle_replay;
  std::map<std::string,int> market_prices;
  int defense_tests=0, defense_test_wins=0;
  std::string season_choice="Équilibre";
  // LeafDragons 13.0 (schéma 15) : pets bulle, grand royaume, attaques monde.
  int64_t bubble_gum=0; int bubble_size=10, bubble_world=0, bubble_best=10;
  std::map<std::string,int> bubble_enchants, bubble_potions;
  int64_t bubble_boost_until=0, bubble_blows=0;
  int districts_unlocked=1, army_level=1;
  std::map<std::string,int> spell_levels;
  int league_points=0, raid_stars=0, war_attack_points=0;
  int64_t raid_loot_gold=0;
  std::vector<std::string> revenge_targets, diagnostic_log;
  // LeafDragons 14.0 (schéma 15) : île agrandissable, idle XP, village, modes.
  int64_t wood=260, stone=160, tools=20;
  int island_ring=0;
  std::map<std::string,int> terraform_levels;
  int idle_stage=1, idle_wave=1, prestige_count=0, reputation=0;
  bool idle_auto=false;
  std::map<std::string,int> gear_levels, talent_levels;
  int64_t offline_last_claim=0, daily14_day=-1, idle_boss_wins=0;
  std::map<std::string,int> village_counts, village_jobs;
  int villagers=8;
  int64_t village_last_collect=0, village_collected=0;
  std::map<std::string,int> mode_levels, mode_wins, mode_extra;
  int64_t mode_plays=0;
  // LeafDragons 15.0 (schéma 16) : navigation 4 boutons, monde ouvert 3D.
  int adventure_chapter=1, adventure_node=1;
  std::map<std::string,int> adventure15_stars;
  std::string wild_species; int wild_level=1, wild_hp=0, wild_max_hp=0;
  std::string wild_animation="repos"; int64_t wild_captures=0, wild_wins=0;
  int openworld_islands_bought=0;
  std::map<std::string,int> forge15_levels;
  int character_style=0, character_color=0, character_title=0;
  int td15_level=1, arena_card15_level=1;
  int tournament15_wins=0, boss_war15_damage=0, kingdom_visits15=0;
  std::vector<std::string> replays15;
  int breed_relaunch_count=0;
  int crowns15=0, chest_opens15=0, summons15=0, clan_attacks_used15=0;
  bool chest_ready15=false; std::vector<std::string> chest_rewards15;
  std::map<std::string,int> card_collection15;
  int siege15_level=1, emblem15=0, relics15=0;
  // Leaf of Legend 16.0 (schéma 17) : royaume manipulable 3D.
  int kingdom_theme16=0, kingdom_ground16=0, kingdom_banner16=0;
  std::map<std::string,int> stored16;              // inventaire de placement
  std::map<std::string,std::string> building_pos16; // id -> "fx,fy,rot"
  std::map<std::string,int> shop16_bought;
  int wild16_step=0; // 0 loin, 1 approché, 2 affaibli, 3 capturé/fui
  int boss16_hp=12000, boss16_max_hp=12000, boss16_level=1;
  std::vector<std::string> boss16_participants;
  int guild16_donations=0, guild16_quests_done=0, guild16_coffers=0;
  std::string visit16_target; int visit16_count=0;
  std::string evo16_species; int evo16_stage=0;
  int loading16_seen=0, menu16_battles=0;
  // Leaf of Legend 25.0 : raid temps réel cartes -> royaume ennemi.
  int raid25_deck=0, raid25_wins=0, raid25_losses=0, raid25_best_destruction=0;
  int64_t raid25_loot_gold=0, raid25_loot_gems=0, raid25_loot_fragments=0;
  int raid25_cards_won=0, raid25_eggs_won=0, raid25_sim_day=0;
  std::map<std::string,int> raid25_card_levels;
  std::vector<std::string> raid25_replays, raid25_journal;
  std::string raid25_last_target, raid25_last_result;
  // Leaf of Legend 30.0 (schéma 17, champs additifs "v30") : modes/fonctionnalités.
  int64_t dd30_day=-1; int dd30_attempts=0; int64_t dd30_wins_total=0;
  int tower30_floor=0, tower30_best=0, tower30_checkpoint=0; int64_t tower30_wins=0;
  int64_t pass30_season=-1; int pass30_points=0; std::vector<int> pass30_claimed;
  std::vector<std::string> achievements30_claimed, element_coll30_claimed;
  std::map<std::string,int> fish30_collection; int fish30_best_cm=0; int64_t fish30_casts=0;
  int quiz30_streak=0, quiz30_best_streak=0;
  int64_t companion30_care_day=-1; int companion30_cares_today=0; int64_t companion30_cares_total=0;
  // Leaf of Legend 31.0 (schéma 17, champs additifs "v31") : intégration exhaustive.
  std::map<std::string,int> levels31, counts31;
  std::vector<std::string> claimed31, defense_log31, friends31;
  int64_t shield_until31=0, boost_until31=0, login_day31=-1, mail_day31=-1;
  int64_t gem_collect31=0, farm_collect31=0;
  int login_streak31=0, clan_troops31=0, sweep_tickets31=3, revenge_ready31=0;
  std::string last_attacker31;
  // Leaf of Legend 32.0 (schéma 17, champs additifs "v32") : tous les jeux
  // de Pierre en boucles jouables visibles + progression arène persistante.
  std::map<std::string,int> plays32, wins32, best32;
  int arena32_trophies=0, arena32_crowns=0, arena32_chests=0;
  int arena32_wins=0, arena32_losses=0, arena32_draws=0;
  int arena32_streak=0, arena32_best_streak=0, td32_best_wave=0;
  std::vector<std::string> arena32_claimed;
  // Leaf of Legend 33.0 (schéma 17, champs additifs "v33") : La Légende Vivante.
  std::map<std::string,int> branch33, week_branch33, month_sap33, choices33, daily_op33;
  int sap33=0, total_actions33=0, guardian_bond33=0, streak33=0;
  int64_t last_day33=-1, rift_week33=-1;
  int rift_progress33=0, rift_wins33=0;
  int boss_damage33=0, boss_attempts33=0, boss_wins33=0;
  int64_t boss_day33=-1;
  std::vector<std::string> claimed33, journal33, titles33;
  // Leaf of Legend 34.0 (schéma 17, champs additifs "v34") : Atelier Anime.
  std::map<std::string,int> counts34, best34, daily34, values34;
  std::vector<std::string> journal34;
  int total34=0, wins34=0;
  // Leaf of Legend 35.0 (schéma 17, champs additifs "v35") : Titans anime +
  // mécanismes partiels des autres jeux complétés (génétique, meubles,
  // conditions d'évolution, sets de runes, spark, presets, recherche,
  // garnison, saison, production, combat d'action).
  std::map<std::string,int> counts35, values35, furniture35, research35, garrison35, prod35;
  std::vector<std::string> journal35, presets35;
  int total35=0, wins35=0, spark35=0, pity35=0, rune_set35=0, rune_power35=0;
  int genome_a35=0, genome_b35=20, nature_lock35=0, evo_cond35=0, comfort35=0;
  int season35=0, season_points35=0; int64_t season_start35=-1;
  int action_best35=0, action_wins35=0;
  int genome_dragon_a35=-1, genome_dragon_b35=-1; // vrais parents si choisis
  std::map<std::string,int> daily35; // quotas anti-farm 36 (clé id:jour)
  // Leaf of Legend 36.0 (schéma 17, champs additifs "v36") : 48 systèmes
  // Guerre/Héros/Base/Guilde/Campagne/Collection, simulés hors ligne.
  std::map<std::string,int> counts36, best36, daily36, values36;
  std::vector<std::string> journal36;
  int total36=0, wins36=0, war36=0; // war36 = puissance de guerre branchée
  // Leaf of Legend 37.0 (schéma 17, champs additifs "v37") : 5 hubs,
  // évolution par nourriture, îles directes, pets errants, tiers visuels.
  int hub37_last=0, feed_evolutions37=0, islands_direct37=0;
  int wander_seen37=0, building_tier_ups37=0;
  std::vector<std::string> journal37;
  // Leaf of Legend 38.0 (schéma 17, champs additifs "v38") : caméra raid
  // Castle Clash 360°/zoom/pan mémorisée dans la sauvegarde du jeu.
  double cam38_yaw=-0.62, cam38_pitch=0.84, cam38_dist=46.0;
  double cam38_panx=0.0, cam38_panz=-2.0; int cam38_uses=0, coevo38_count=0;
  int interact40_count=0, duel40_wins=0, duel40_played=0; std::map<std::string,int> interact40_kinds;
  // Leaf of Legend 42.0 (schéma 17, bloc additif "v42") : GDD hybride,
  // 5 piliers capture-amitié/invocation, tribus, combat cartes, sanctuaire, radar.
  std::map<std::string,int> counts42; std::vector<std::string> journal42;
  std::map<std::string,int> assign42; // bâtiment -> dragon_id (pets qui travaillent)
  int pity42=0; std::string radar42_species; int radar42_level=1, radar42_friend=0, radar42_step=0;
  bool battle42_active=false; int battle42_enemy_hp=0,battle42_enemy_max=0,battle42_turn=0;
  int battle42_energy=0,battle42_shield=0,battle42_trap=-1,battle42_enemy_ult=0;
  std::vector<int> hand42; std::string battle42_log;
  // Leaf of Legend 43.0 (schéma 17, bloc additif "v43") : menu 2D déplaçable,
  // MMO 4D (couches temps), sauvage 5D (dimensions), jeux nommés, style pets.
  int menu43_x=500, menu43_pet=-1, layer43=1, biome43=0;
  std::map<std::string,int> counts43, wins43;
  std::map<std::string,std::string> style43; // dragon_id -> "aura|accessoire|palette|traînée"
  std::vector<std::string> journal43;
  // Leaf of Legend 44.0 (schéma 17, bloc additif "v44") : choix explicite
  // du pet par contexte (jamais aléatoire), adversaires progression/visite.
  std::map<std::string,int> chosen44; // menu/combat/raid/breed_a/breed_b/team/dev/style
  std::map<std::string,int> opponent44; // bot_id -> visites+scouts+revanches
  std::vector<std::string> journal44;
  // Leaf of Legend 45.0 (schéma 17, bloc additif "v45") : formes de
  // royaumes, bâtiments/habitats détaillés, fond menu selon œuf/pet,
  // arène élixir et village sauvage 5D. Aucun ancien champ retiré.
  int menu45_element=-1; std::string menu45_egg_id, menu45_source;
  std::map<std::string,int> building45_assign; // bâtiment -> dragon_id
  std::map<std::string,int> counts45;
  int wild45_captures=0, wild45_visits=0;
  std::vector<std::string> journal45;
  // Leaf of Legend 46.0 (schéma 17, bloc additif "v46") : rassemblement
  // des boutons — favoris, récents, recherche universelle. Aucun ancien
  // champ retiré.
  std::vector<std::string> fav46, recent46, journal46;
  std::map<std::string,int> counts46;
  // Leaf of Legend 47.0 (schéma 17, bloc additif "v47") : défis quotidiens/
  // hebdomadaires, difficultés, modificateurs, synergies d'équipe, records
  // et historique. Aucun ancien champ retiré ; adversaires simulés hors ligne.
  int difficulty47=2; // 1 facile, 2 normal, 3 héroïque
  std::map<std::string,int> modifiers47;   // id connu -> 0/1
  std::map<std::string,int64_t> records47; // best_destruction, fastest_raid_s...
  std::vector<std::string> history47;      // borné 30
  std::map<std::string,int> challenges47;  // "d<jour>:d_<id>"/"w<semaine>:w_<id>" -> 1 réclamé
  std::map<std::string,int64_t> baselines47; // même clé -> compteur source au début de période
  std::map<std::string,int> counts47;
  std::vector<std::string> journal47;      // borné 40
  // Leaf of Legend 48.0 (schéma 17, bloc additif "v48") : récolte pleine
  // qui clignote, équipes par jeu (pets possédés), expédition d'équipe,
  // boutique unique (exposition) et météo du jour à bonus réel.
  std::map<std::string,std::vector<int>> teams48; // présence = choix explicite
  bool exp48_active=false; std::vector<int> exp48_pets;
  int64_t exp48_ends_at=0, exp48_reward_gold=0, exp48_reward_food=0;
  int exp48_hours=0;
  int64_t harvest48_count=0, harvest48_gold=0, harvest48_full_count=0;
  int64_t expedition48_done=0;
  std::map<std::string,int> counts48;
  std::vector<std::string> journal48;      // borné 40
  // Leaf of Legend 49.0 (schéma 17, bloc additif "v49") : pets IA de
  // toutes les facettes (turnaround 8 vues) dans le royaume/raid/fiche,
  // même artwork que Menu/Index ; repli 3D procédural 48 au choix.
  std::string pet_mode49="ia"; // "ia" | "procedural"
  std::map<std::string,int> counts49;
  std::vector<std::string> journal49;      // borné 40
  // Leaf of Legend 50.0 (schéma 17, bloc additif "v50") : facettes IA
  // partout (bâtiments/décor/poses), Atelier de création, réglages
  // graphisme/gameplay étendus, défi personnalisé, défense, boss rush,
  // photo, livre de visites simulé. Aucun ancien champ retiré.
  std::map<std::string,std::string> settings50; // clé connue -> valeur validée
  std::string preset50="personnalise"; // beau|fluide|calme|personnalise
  int variant50_dragon=-1, variant50_palette=0, variant50_accessory=0, variant50_aura=0;
  std::string variant50_name, variant50_title;
  int banner50_c1=2, banner50_c2=6, banner50_emblem=0; std::string banner50_motto;
  int theme50=0; // thème de royaume créé/choisi (0..7)
  std::string challenge50_mode="combat"; int challenge50_difficulty=2;
  std::map<std::string,int> challenge50_mods; std::vector<int> challenge50_team;
  int challenge50_plays=0, challenge50_wins=0; int64_t challenge50_best=0;
  std::map<std::string,std::vector<int>> team_presets50; // "jeu|nom" -> ids possédés
  std::map<std::string,int> counts50;
  std::vector<std::string> guestbook50; // visites simulées hors ligne, borné 20
  std::vector<std::string> journal50; // borné 40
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
bool habitat_compatible(const Species* sp,int element){ return sp&&(element==sp->element||element==sp->element2); }
// ---- LeafDragons 5.0 : 8 îles thématiques, bonus réels revenus/XP ----
struct ThemedIslandInfo { const char* name; const char* theme; const char* theme_name; int unlock_cost; int income_pct; int xp_pct; };
constexpr std::array<ThemedIslandInfo,8> kThemedIslands = {{
  {"Île Prairie Arc-en-ciel","prairie_arc_en_ciel","Prairie arc-en-ciel",0,5,0},
  {"Île de Glace","glace","Glace",8,8,5},
  {"Île de Lave","lave","Lave",12,12,0},
  {"Île du Désert","desert","Désert",18,10,8},
  {"Île de l'Ombre","ombre","Ombre",25,14,10},
  {"Île de Cristal","cristal","Cristal",35,16,12},
  {"Île Forêt Rivière","foret_riviere","Forêt rivière",50,18,15},
  {"Île Centrale","centrale","Centrale",75,25,20},
}};
int themed_income_pct_for(int id,int level){ if(id<0||id>7) return 0; return kThemedIslands[id].income_pct+std::max(0,level-1)*2; }
int themed_xp_pct_for(int id,int level){ if(id<0||id>7) return 0; return kThemedIslands[id].xp_pct+std::max(0,level-1); }
int themed_upgrade_cost(int id,int level){ return level>=10?0:600*std::max(1,level)+id*400; }
int current_themed_income_pct(){ int id=std::clamp(g.current_themed_island,0,7);
  return g.themed_unlocked[id]?themed_income_pct_for(id,g.themed_level[id]):0; }
int current_themed_xp_pct(){ int id=std::clamp(g.current_themed_island,0,7);
  return g.themed_unlocked[id]?themed_xp_pct_for(id,g.themed_level[id]):0; }
int effective_player_xp(int xp){ if(xp<=0) return xp; return (xp*(100+current_themed_xp_pct())+99)/100; }

// ---- LeafDragons 7.0 : ères + royaume défensif (inspiration mécanique générique) ----
struct KingdomBuildingInfo{const char* id;const char* name;const char* desc;int base_cost;int power;};
constexpr std::array<KingdomBuildingInfo,10> kKingdomBuildings={{
 {"hotel_ville","Hôtel de ville Leaf","Cœur du royaume : débloque la croissance des autres bâtiments.",500,20},
 {"murs","Murs du royaume","Ralentissent les vagues et les raids simulés.",350,14},
 {"portes","Portes gardiennes","Entrées fortifiées, bonus de défense.",400,12},
 {"tours_defense","Tours de défense","Tirent sur les envahisseurs, spécialisables par ère.",650,22},
 {"caserne","Caserne des compagnons","Entraîne dragons et pets défenseurs.",600,16},
 {"autel_heros","Autel des héros","Renforce ton héros, ses talents et son retour au combat.",700,18},
 {"entrepot_or","Entrepôt d'or","Protège et augmente le butin défensif.",450,8},
 {"entrepot_nourriture","Grenier royal","Nourriture des héros et des dragons.",450,8},
 {"laboratoire","Laboratoire des ères","Technologies, runes et équipements.",800,15},
 {"musee","Musée de l'histoire Leaf","Artefacts, frise des ères et culture du royaume.",750,10}}};
int kingdom_level(const std::string& id){
  auto it=g.kingdom_levels.find(id); if(it!=g.kingdom_levels.end()) return std::max(0,it->second);
  return id=="hotel_ville"?1:0;
}
int64_t kingdom_upgrade_cost(const KingdomBuildingInfo& b,int level){
  double cost=double(b.base_cost)*std::pow(1.55,level)*(1.0+level*0.18);
  return int64_t(std::min(50000000.0,std::max(100.0,cost)));
}
int legend_choice33(const std::string& id){ auto it=g.choices33.find(id); return it==g.choices33.end()?-1:it->second; }
// ---- 36.0 : bonus 35/36 réellement branchés (bornés, sans récursion) ----
int map_get36(const std::map<std::string,int>& m,const std::string& k){
  auto it=m.find(k); return it==m.end()?0:it->second; }
int research_total35(){ int t=0; for(int i=0;i<6;++i)
  t+=std::clamp(map_get36(g.research35,std::to_string(i)),0,10); return t; }
int garrison_total35(){ int t=0; for(auto* r:{"avant","ailes","arriere"})
  t+=std::clamp(map_get36(g.garrison35,r),0,100); return t; }
int comfort35_real(){ return std::min<int>(int(g.furniture35.size()),36)*4; }
int equipes35(){ return std::clamp(map_get36(g.prod35,"equipes"),0,20); }
int rune_pct35(){ return std::clamp(g.rune_power35,0,60); }
int war_power36(){ return std::clamp(g.war36,0,600); }
int bonus35_kingdom(){ // recherche+garnison+équipements+confort+guerre36
  int b=research_total35()*12+garrison_total35()*2+equipes35()*15
        +comfort35_real()/2+war_power36();
  return std::min(b,1500); }
int kingdom_power(){
  int p=0; for(auto& b:kKingdomBuildings) p+=kingdom_level(b.id)*b.power;
  // 31.0 : pièges, murs renforcés, coffre-fort, château de clan et troupes données
  for(auto& kv:g.levels31){ const std::string& k=kv.first;
    if(k.rfind("trap_",0)==0) p+=kv.second*18;
    else if(k=="walls31") p+=kv.second*22;
    else if(k=="vault31") p+=kv.second*8;
    else if(k=="clan_castle31") p+=kv.second*20;
    else if(k=="research_def31") p+=kv.second*15; }
  p+=g.clan_troops31*2;
  p+=g.hero_level*8+g.hero_talent*12+g.hero_equipment*10+g.hero_rune*10+g.museum_level*5;
  if(legend_choice33("couronne")==1) p=p*103/100; // choix permanent Défense
  for(int e=0;e<10;++e) if(g.tower_dragon[e]>=0) p+=15+g.tower_level[e]*3;
  p+=bonus35_kingdom(); // 36.0 : systèmes 35 + guerre 36 comptent vraiment
  return p;
}

// ---- LeafDragons 12.0 : paliers visuels, stratégie, simulations ----
int dragon_power(const Dragon& d);
int bot_level(const BotInfo& b,int64_t now);
void journal_push(const std::string& line);
int building_tier(int level){ return level<=0?0:level<3?1:level<6?2:level<10?3:level<15?4:5; }
const char* building_tier_name(int level){
  static const char* n[]={"Terrain","Bois","Pierre","Marbre coloré","Cristal royal","Légende dorée"};
  return n[building_tier(level)];
}
// 37.0 évolution UNIQUEMENT par nourriture : seuils de niveau du pet
// (jamais niveau joueur/royaume), déclenchée dès le seuil atteint.
constexpr std::array<int,8> kEvoNeed37{{4,8,14,22,32,44,58,75}};
constexpr std::array<const char*,10> kStageNames37{{"Œuf","Bébé","Enfant","Jeune","Adolescent","Adulte","Alpha","Ancien","Légendaire","Transcendant"}};
int evo_next_level37(const Dragon& d){ return d.stage>=8?0:kEvoNeed37[std::clamp(d.stage,0,7)]; }
// Applique toutes les évolutions dues (rattrapage anciennes saves incluse).
// Retourne le nombre de paliers franchis. Aucun coût or/nourriture en plus :
// la nourriture déjà donnée pour monter de niveau EST le déclencheur.
int apply_feed_evolution37(Dragon& d){
  int n=0;
  while(d.stage<8 && d.level>=kEvoNeed37[std::clamp(d.stage,0,7)]){
    ++d.stage; ++n; ++g.feed_evolutions37;
    d.evolution_history.push_back(fmt::format("37: évolution par nourriture au niveau {} -> {}",
        d.level,kStageNames37[std::min(9,d.stage+1)]));
    if(d.evolution_history.size()>20) d.evolution_history.erase(d.evolution_history.begin());
  }
  if(n>0){ g.evo16_species=d.species; g.evo16_stage=d.stage;
    g.journal37.push_back(fmt::format("{} évolue en nourrissant (niveau {})",d.name,d.level));
    if(g.journal37.size()>12) g.journal37.erase(g.journal37.begin()); }
  return n;
}
int construction_seconds(int level){ return 30+std::min(3600,level*level*20+level*45); }
int worker_count(){ return std::clamp(2+kingdom_level("hotel_ville")/5,2,5); }
void complete_constructions(int64_t now){
  for(auto it=g.construction_finish.begin();it!=g.construction_finish.end();){
    if(it->second<=now){ g.kingdom_levels[it->first]=kingdom_level(it->first)+1;
      it=g.construction_finish.erase(it); }
    else ++it;
  }
}
struct SkillInfo{const char* id;const char* name;const char* kind;const char* desc;int base_cost;};
constexpr std::array<SkillInfo,12> kSkills12={{
 {"mur_vivant","Mur vivant","Tank passif","Réduit les dégâts reçus par la première ligne.",400},
 {"charge_braise","Charge de braise","Actif dégâts","Frappe ciblée, recharge courte.",500},
 {"pluie_soin","Pluie de soin","Actif soin","Soigne l'allié le plus faible.",500},
 {"voile_brume","Voile de brume","Contrôle","Ralentit et aveugle les attaquants.",650},
 {"appel_familier","Appel du familier","Invocation","Invoque un familier élémentaire temporaire.",800},
 {"rune_foudre","Rune de foudre","Rune","Critiques et vitesse de l'équipe.",700},
 {"crete_gardien","Crête du gardien","Crête","Bouclier de début de combat.",700},
 {"artefact_soleil","Artefact solaire","Artefact","Énergie de départ supplémentaire.",900},
 {"talent_chasseur","Talent chasseur","Talent","Dégâts contre boss et donjons.",600},
 {"synergie_faction","Synergie de faction","Faction","Bonus si trois rôles différents sont présents.",750},
 {"monture_vent","Monture de vent","Monture","Déplacement et esquive en exploration.",650},
 {"transcendance","Transcendance Leaf","Transcendance","Aura, titres et puissance des pets anciens.",1500}}};
int skill_level12(const std::string& id){ auto it=g.skill_levels.find(id); return it==g.skill_levels.end()?0:it->second; }
int64_t skill_cost12(const SkillInfo& sk,int level){
  return int64_t(std::min(50000000.0,sk.base_cost*std::pow(1.55,level)*(1.0+level*0.12)));
}
int synergy_pct30(); // 30.0 : synergies d'équipe nommées, appliquées à la puissance
int formation_power12(){
  int power=kingdom_power(); std::vector<int> elements; std::vector<std::string> roles;
  for(int i=0;i<6;++i){ Dragon* d=find_dragon(g.formation_dragons[i]); if(!d) continue;
    power+=dragon_power(*d)/3; const Species* sp=find_species(d->species);
    if(sp&&std::find(elements.begin(),elements.end(),sp->element)==elements.end())elements.push_back(sp->element);
    if(std::find(roles.begin(),roles.end(),g.formation_roles[i])==roles.end())roles.push_back(g.formation_roles[i]);
  }
  power+=int(elements.size())*45+int(roles.size())*60;
  for(auto& sk:kSkills12)power+=skill_level12(sk.id)*28;
  // 31.0 : recherches attaque, runes, équipement, livres, éveil, sorts fabriqués
  for(auto& kv:g.levels31){ const std::string& k=kv.first;
    if(k=="research_atk31") power+=kv.second*30;
    else if(k=="rune31") power+=kv.second*26;
    else if(k=="gear31") power+=kv.second*24;
    else if(k=="skill_book31") power+=kv.second*18;
    else if(k=="awakening31") power+=kv.second*45; }
  auto sp31=g.counts31.find("spell31"); if(sp31!=g.counts31.end()) power+=std::min(200,sp31->second*4);
  int total=power*(100+synergy_pct30())/100; if(legend_choice33("couronne")==0) total=total*103/100; return total;
}
json strategy12_json(int64_t now){
  json buildings=json::array();
  for(auto& b:kKingdomBuildings){int lvl=kingdom_level(b.id);int tier=building_tier(lvl);
    int64_t finish=g.construction_finish.count(b.id)?g.construction_finish.at(b.id):0;
    buildings.push_back({{"id",b.id},{"name",b.name},{"desc",b.desc},{"level",lvl},
      {"tier",tier},{"tier_name",building_tier_name(lvl)},
      {"next_tier_name",building_tier_name(lvl+1)},
      {"visual_scale_pct",82+tier*17},{"visual_height_pct",80+tier*34},
      {"next_visual_scale_pct",82+building_tier(lvl+1)*17},
      {"cost",kingdom_upgrade_cost(b,lvl)},{"build_seconds",construction_seconds(lvl)},
      {"building",finish>now},{"ready_in",std::max<int64_t>(0,finish-now)},
      {"speedup_gems",finish>now?std::max(1,int((finish-now+299)/300)):0},
      {"production",lvl*b.power},{"defense",lvl*(b.power+4)},{"range",2+tier},
      {"damage",lvl*b.power*2},{"storage",1000+lvl*lvl*250}});}
  json formation=json::array();
  static const char* pos[]={"Avant gauche","Avant centre","Avant droite","Arrière gauche","Arrière centre","Arrière droite"};
  for(int i=0;i<6;++i){Dragon* d=find_dragon(g.formation_dragons[i]);
    formation.push_back({{"slot",i},{"position",pos[i]},{"role",g.formation_roles[i]},
      {"dragon_id",g.formation_dragons[i]},{"dragon_name",d?d->name:"— vide —"},
      {"species",d?d->species:""},{"power",d?dragon_power(*d):0}});}
  json skills=json::array();
  for(auto& sk:kSkills12){int lvl=skill_level12(sk.id);
    skills.push_back({{"id",sk.id},{"name",sk.name},{"kind",sk.kind},{"desc",sk.desc},
      {"level",lvl},{"cost",skill_cost12(sk,lvl)},{"energy",2+(lvl>5?1:0)},
      {"cooldown",std::max(1,5-lvl/4)},{"effect_pct",lvl*4}});}
  json layouts=json::array();
  for(auto& kv:g.layouts)layouts.push_back({{"name",kv.first},{"saved",true}});
  json recommendations=json::array();
  bool has_tank=false,has_heal=false;
  for(auto& r:g.formation_roles){has_tank=has_tank||r=="Tank";has_heal=has_heal||r=="Soin";}
  if(!has_tank)recommendations.push_back("Ajoute un Tank en première ligne pour protéger tes dégâts.");
  if(!has_heal)recommendations.push_back("Un rôle Soin rend les vagues et boss beaucoup plus stables.");
  if(g.construction_finish.empty())recommendations.push_back("Un ouvrier est libre : lance un chantier de bâtiment.");
  recommendations.push_back("Mélange éléments et rôles : chaque diversité ajoute de la puissance de synergie.");
  return {{"buildings",buildings},{"workers",worker_count()},
    {"workers_busy",int(g.construction_finish.size())},{"formation",formation},
    {"formation_power",formation_power12()},{"skills",skills},{"layouts",layouts},
    {"ai_mode",g.ai_mode},{"recommendations",recommendations},
    {"defense_tests",g.defense_tests},{"defense_test_wins",g.defense_test_wins},
    {"battle_replay",g.battle_replay},
    {"mechanics",json::array({"habitats/reproduction/œufs/index/deck","factions idle","runes/crêtes/artefacts",
      "tours/cartes de stratégie","ville de production","titans/héros","trade d'âge de pets",
      "œufs pity","types/évolutions","guildes/événements/saisons","expéditions/forge/enchantement",
      "fusion/éveil/transcendance","reliques/familiers/montures/skins/maison/déco",
      "île agrandissable anneaux/terraformage","idle stages/forge/prestige/hors ligne",
      "village métiers/chaînes de production","capture/TD/alchimie/cartes/quiz/pêche/roguelike/lane"})}};
}
json simulation12_json(int64_t now){
  int64_t day=now/86400+g.sim_day;
  static const char* seasons[]={"Printemps Leaf","Été de braise","Automne doré","Hiver de givre"};
  static const char* weathers[]={"Clair","Pluie douce","Neige légère","Vent de migration","Aurore","Brume dorée"};
  static const char* migrations[]={"Dragons nature vers la forêt","Pets eau vers le lac miroir",
    "Wyvernes feu vers le volcan","Licornes lumière vers la capitale","Krakens vers le port des marées"};
  json prices=json::array();
  static const char* goods[]={"Or","Nourriture","Fragments","Minerai astral","Cartes","Reliques"};
  for(int i=0;i<6;++i){int base=100+i*35;int drift=int(hash64(uint64_t(day*97+i*131))%41)-20;
    int stored=g.market_prices.count(goods[i])?g.market_prices.at(goods[i]):0;
    prices.push_back({{"name",goods[i]},{"index",std::clamp(base+drift+stored,45,240)},
      {"trend",drift+stored>4?"hausse":drift+stored<-4?"baisse":"stable"}});}
  json kingdoms=json::array();
  for(size_t i=0;i<bot_catalog().size()&&i<8;++i){auto& b=bot_catalog()[i];int lv=bot_level(b,now);
    kingdoms.push_back({{"name",std::string("Royaume de ")+b.name},{"owner",b.name},
      {"simulated",true},{"level",lv},{"power",kingdom_power()/3+lv*80+int(hash64(uint64_t(day*31+i*17))%240)},
      {"activity",i%4==0?"Améliore ses murs":i%4==1?"Prépare un raid":i%4==2?"Commerce au marché":"Aide sa guilde"}});}
  return {{"simulated",true},{"day",day},{"season",seasons[(day/30)%4]},
    {"weather",weathers[day%6]},{"migration",migrations[day%5]},
    {"season_choice",g.season_choice},{"market",prices},{"kingdoms",kingdoms},
    {"journal",g.sim_journal},
    {"note","Dresseurs, guildes, royaumes, marché et enchères simulés hors ligne : aucun faux multijoueur."}};
}
void simulation_advance12(int days,int64_t now){
  days=std::clamp(days,1,30); g.sim_day+=days;
  static const char* events[]={"Le marché a bougé, les dresseurs simulés ont échangé des pets.",
    "Une guilde simulée a repoussé son boss et décoré son hall.",
    "Migration de créatures : de nouveaux visiteurs près des habitats.",
    "Les royaumes voisins ont amélioré murs et tours.",
    "Saison et météo ont changé les prix et les rencontres."};
  for(int i=0;i<std::min(days,5);++i){
    std::string line=fmt::format("Jour simulé +{} : {}",g.sim_day,events[(g.sim_day+i)%5]);
    g.sim_journal.push_back(line);
  }
  if(g.sim_journal.size()>30)g.sim_journal.erase(g.sim_journal.begin(),g.sim_journal.end()-30);
  for(auto& kv:g.market_prices)kv.second=std::clamp(kv.second+int(hash64(uint64_t(g.sim_day*71+kv.first.size()))%9)-4,-30,30);
  int gold=days*(120+g.player_level*12); g.gold+=gold; g.food+=days*45;
  journal_push(fmt::format("Simulation du monde avancée de {} jour(s) : +{} or de commerce simulé",days,gold));
  (void)now;
}

// ---- LeafDragons 13.0 : pets bulle, districts, attaques guilde/mondial ----
std::vector<const Dragon*> deck_dragons();
int deck_multiplier_x100(const std::string& kind);
void diag_push(const std::string& line){
  g.diagnostic_log.push_back(line);
  if(g.diagnostic_log.size()>40) g.diagnostic_log.erase(g.diagnostic_log.begin(),g.diagnostic_log.end()-40);
}
struct BubbleWorldInfo{const char* name;const char* desc;int req_size;int mult_pct;int secret_pct;};
constexpr std::array<BubbleWorldInfo,8> kBubbleWorlds={{
 {"Prairie Bonbon","Herbes douces, premiers pets bulle et bulles faciles.",0,100,1},
 {"Forêt Guimauve","Arbres roses, pets nature et œufs cachés.",60,140,2},
 {"Plage Soda","Vagues pétillantes, pets eau et bulles géantes.",140,190,3},
 {"Volcan Caramel","Chaleur, pets feu et multiplicateurs brûlants.",260,260,4},
 {"Grotte Cristal","Cristaux, pets secrets et enchantements rares.",420,360,6},
 {"Ciel Barbapapa","Nuages sucrés, pets volants dorés.",650,500,8},
 {"Océan Arc-en-ciel","Variantes arc-en-ciel et œufs énormes.",950,700,10},
 {"Lune Chewing-Gum","Zone secrète : pets géants et titres exclusifs.",1400,1000,14}}};
struct BubbleEnchantInfo{const char* id;const char* name;const char* desc;int base_cost;};
constexpr std::array<BubbleEnchantInfo,6> kBubbleEnchants={{
 {"souffle","Souffle renforcé","+15% de chewing-gum par bulle et niveau.",120},
 {"taille","Bulles géantes","Ta bulle grandit plus vite, zones débloquées plus tôt.",180},
 {"chance","Poudre de chance","+1% d'œuf secret par niveau (plafonné).",260},
 {"vitesse","Ailes bonbon","Pets suiveurs plus rapides, +8% gains.",200},
 {"or","Paillettes d'or","Les bulles rapportent aussi de l'or.",300},
 {"arc","Aura arc-en-ciel","Variantes dorées/arc-en-ciel plus visibles, +10% gains.",450}}};
int bubble_enchant_level(const std::string& id){auto it=g.bubble_enchants.find(id);return it==g.bubble_enchants.end()?0:it->second;}
int bubble_multiplier_pct(int64_t now){
  int pct=kBubbleWorlds[std::clamp(g.bubble_world,0,7)].mult_pct;
  pct+=bubble_enchant_level("souffle")*15+bubble_enchant_level("vitesse")*8+bubble_enchant_level("arc")*10;
  pct=pct*deck_multiplier_x100("gold")/100;
  if(g.bubble_boost_until>now)pct*=2;
  return std::clamp(pct,50,20000);
}
json bubble13_json(int64_t now){
  json worlds=json::array();
  for(int i=0;i<8;++i){auto& w=kBubbleWorlds[i];
    worlds.push_back({{"id",i},{"name",w.name},{"desc",w.desc},{"req_size",w.req_size},
      {"mult_pct",w.mult_pct},{"secret_pct",w.secret_pct},
      {"unlocked",g.bubble_best>=w.req_size},{"current",g.bubble_world==i}});}
  json ench=json::array();
  for(auto& e:kBubbleEnchants){int lvl=bubble_enchant_level(e.id);
    ench.push_back({{"id",e.id},{"name",e.name},{"desc",e.desc},{"level",lvl},
      {"cost_gum",int64_t(e.base_cost)*std::pow(1.6,std::min(lvl,40))}});}
  json team=json::array();
  for(auto* d:deck_dragons()){const Species* sp=find_species(d->species);
    team.push_back({{"dragon_id",d->id},{"name",d->name},{"species",d->species},
      {"element",sp?sp->element:0},{"shiny",d->shiny},{"size_tier",d->size_tier},
      {"variant",d->size_tier>=2?4:d->form>0?3:d->shiny?1:0}});}
  json ranking=json::array();
  for(size_t i=0;i<bot_catalog().size()&&i<6;++i){auto& b=bot_catalog()[i];
    ranking.push_back({{"name",b.name},{"simulated",true},
      {"bubble_size",120+bot_level(b,now)*37+int(hash64(uint64_t(i*91+7))%180)},
      {"collection",40+bot_level(b,now)*3}});}
  ranking.push_back({{"name",g.profile+" (toi)"},{"simulated",false},
    {"bubble_size",g.bubble_best},{"collection",int(g.discovered.size())}});
  std::sort(ranking.begin(),ranking.end(),[](const json& a,const json& b){
    return a.value("bubble_size",0)>b.value("bubble_size",0);});
  return {{"gum",g.bubble_gum},{"size",g.bubble_size},{"best",g.bubble_best},
    {"world",g.bubble_world},{"world_name",kBubbleWorlds[std::clamp(g.bubble_world,0,7)].name},
    {"multiplier_pct",bubble_multiplier_pct(now)},{"blows",g.bubble_blows},
    {"boost_active",g.bubble_boost_until>now},{"boost_ready_in",std::max<int64_t>(0,g.bubble_boost_until-now)},
    {"worlds",worlds},{"enchants",ench},{"team",team},{"ranking",ranking},
    {"potions",{{"boost",g.bubble_potions.count("boost")?g.bubble_potions.at("boost"):0},
                {"chance",g.bubble_potions.count("chance")?g.bubble_potions.at("chance"):0}}},
    {"note","Pets bulle originaux qui te suivent en 3D ; classement simulé hors ligne."}};
}
struct DistrictInfo{const char* name;const char* desc;int req_level;int64_t cost_gold;int cost_gems;int bonus_pct;};
constexpr std::array<DistrictInfo,7> kDistricts={{
 {"Cœur Leaf","Hôtel de ville, habitats et murs du royaume.",1,0,0,0},
 {"Quartier des Forgerons","Caserne, forge et armée de compagnons.",3,4000,0,8},
 {"Port des Marées","Commerce, marché et entrepôts protégés.",5,9000,5,12},
 {"Jardins Bonbon","Pets bulle, fontaines et production douce.",7,16000,8,16},
 {"Citadelle des Tours","Tours, pièges et défense en profondeur.",9,28000,12,22},
 {"Académie des Sorts","Sorts, familiers et héros renforcés.",12,45000,18,28},
 {"Capitale Céleste","District légendaire : bannières, cristaux, ligues.",16,80000,30,40}}};
int district_bonus_pct(){int n=std::clamp(g.districts_unlocked,1,7);return kDistricts[n-1].bonus_pct;}
struct SpellInfo{const char* id;const char* name;const char* desc;int base_cost;};
constexpr std::array<SpellInfo,6> kSpells13={{
 {"meteore","Météore Leaf","Frappe une zone de la base adverse.",600},
 {"gel","Gel des tours","Ralentit tours et défenseurs adverses.",550},
 {"soin_royaume","Soin du royaume","Soigne ton armée pendant l'attaque.",500},
 {"rage","Rage des pets","Tes pets bulle frappent plus fort.",700},
 {"bouclier_sort","Bouclier astral","Protège ton déploiement quelques secondes.",650},
 {"portal","Portail de renfort","Invoque des renforts de guilde simulés.",900}}};
int spell_level13(const std::string& id){auto it=g.spell_levels.find(id);return it==g.spell_levels.end()?0:it->second;}
int attack_power13(){
  int p=formation_power12()+g.army_level*45+district_bonus_pct()*6+bubble_multiplier_pct(0)/10;
  for(auto& sp:kSpells13)p+=spell_level13(sp.id)*35;
  return p;
}
const char* league_name13(int pts){
  return pts<300?"Bronze Leaf":pts<800?"Argent Leaf":pts<1600?"Or Leaf":
         pts<3000?"Cristal Leaf":pts<5500?"Légende Leaf":"Champion du Monde Leaf";
}
json kingdom13_json(int64_t now){
  json districts=json::array();
  for(int i=0;i<7;++i){auto& d=kDistricts[i];
    districts.push_back({{"id",i},{"name",d.name},{"desc",d.desc},
      {"unlocked",i<g.districts_unlocked},{"next",i==g.districts_unlocked},
      {"req_level",d.req_level},{"cost_gold",d.cost_gold},{"cost_gems",d.cost_gems},
      {"bonus_pct",d.bonus_pct}});}
  json spells=json::array();
  for(auto& sp:kSpells13){int lvl=spell_level13(sp.id);
    spells.push_back({{"id",sp.id},{"name",sp.name},{"desc",sp.desc},{"level",lvl},
      {"cost",int64_t(sp.base_cost)*std::pow(1.55,std::min(lvl,40))}});}
  json opponents=json::array();
  for(size_t i=0;i<bot_catalog().size();++i){auto& b=bot_catalog()[i];int lv=bot_level(b,now);
    int defense=260+lv*62+int(i%7)*45+(g.bot_xp.count(b.id)?g.bot_xp.at(b.id)/4:0);
    opponents.push_back({{"bot_id",b.id},{"name",std::string("Royaume de ")+b.name},
      {"owner",b.name},{"guild",b.guild},{"simulated",true},{"level",lv},
      {"defense_power",defense},{"loot_gold",600+lv*110},{"loot_food",150+lv*30},
      {"loot_gum",80+lv*18},{"trophies",12+lv},
      {"shield_active",((now/3600+int(i))%17)==0},
      {"scouted",g.scouted_kingdom==b.id},
      {"revenge",std::find(g.revenge_targets.begin(),g.revenge_targets.end(),std::string(b.id))!=g.revenge_targets.end()},
      {"win_chance_pct",std::clamp(50+(attack_power13()-defense)/18,5,97)}});}
  json guilds=json::array();
  for(auto* gn:{"Ailes de Jade","Gardiens du Ciel","Ordre Cristal"}){
    int members=0,power=0;for(size_t i=0;i<bot_catalog().size();++i)
      if(std::string(bot_catalog()[i].guild)==gn){members++;power+=bot_level(bot_catalog()[i],now)*90;}
    guilds.push_back({{"name",gn},{"simulated",true},{"members",members},{"power",power},
      {"war_points",int(hash64(uint64_t(now/86400+members*31))%900)}});}
  return {{"districts",districts},{"districts_unlocked",g.districts_unlocked},
    {"district_bonus_pct",district_bonus_pct()},{"army_level",g.army_level},
    {"army_cost_food",200+g.army_level*120},{"spells",spells},
    {"attack_power",attack_power13()},{"league_points",g.league_points},
    {"league",league_name13(g.league_points)},{"raid_stars",g.raid_stars},
    {"raid_loot_gold",g.raid_loot_gold},{"war_attack_points",g.war_attack_points},
    {"shield_active",g.shield_until>now},{"shield_ready_in",std::max<int64_t>(0,g.shield_until-now)},
    {"opponents",opponents},{"guild_rivals",guilds},{"revenge_targets",g.revenge_targets},
    {"note","Adversaires, guildes et ligues simulés hors ligne : aucun vrai joueur attaqué."}};
}

// ---- LeafDragons 14.0 : île agrandissable, idle XP, village, modes captures ----
struct IslandRingInfo{const char* name;const char* desc;int req_level;int64_t gold,wood,stone;int size_pct;};
constexpr std::array<IslandRingInfo,7> kIslandRings={{
 {"Cœur Leaf","Ton île actuelle, habitats et royaume.",1,0,0,0,100},
 {"Plage Dorée","Anneau de sable, parcelles et palmiers.",3,800,120,60,118},
 {"Baie des Ponts","Ponts de bois vers de nouvelles parcelles.",6,2500,300,180,136},
 {"Falaises Leaf","Falaises, cascades et habitats en hauteur.",10,7000,700,500,155},
 {"Rivière Cristal","Rivière traversante, moulins et pêche.",15,16000,1500,1100,175},
 {"Parcelles Royales","Grands quartiers, routes et jardins.",22,38000,3200,2400,196},
 {"Île Géante Capitale","Anneau immense : capitale, port et merveilles.",30,90000,7000,5500,220}}};
struct TerraformInfo{const char* id;const char* name;const char* desc;int64_t gold,wood,stone;int bonus_pct;};
constexpr std::array<TerraformInfo,6> kTerraform={{
 {"plage","🏖️ Plage","Sable fin : bonheur village +production.",300,20,0,2},
 {"falaise","⛰️ Falaise","Hauteurs défensives et cascades.",500,0,80,3},
 {"pont","🌉 Pont","Relie les anneaux, visiteurs plus nombreux.",450,90,20,3},
 {"riviere","🏞️ Rivière","Eau vive : fermes et pêche renforcées.",600,40,60,4},
 {"parcelle","🧱 Parcelle","Terrain plat prêt à bâtir.",350,30,30,2},
 {"foret","🌲 Forêt","Arbres plantés : bois et pets nature.",400,0,0,3}}};
int terraform_level(const std::string& id){auto it=g.terraform_levels.find(id);return it==g.terraform_levels.end()?0:it->second;}
int island_bonus_pct(){int b=g.island_ring*4;for(auto& t:kTerraform)b+=terraform_level(t.id)*t.bonus_pct;return b;}
json island14_json(){
  json rings=json::array();
  for(int i=0;i<7;++i){auto& r=kIslandRings[i];
    rings.push_back({{"id",i},{"name",r.name},{"desc",r.desc},{"req_level",r.req_level},
      {"cost_gold",r.gold},{"cost_wood",r.wood},{"cost_stone",r.stone},{"size_pct",r.size_pct},
      {"unlocked",i<=g.island_ring},{"next",i==g.island_ring+1}});}
  json terra=json::array();
  for(auto& t:kTerraform){int lvl=terraform_level(t.id);
    terra.push_back({{"id",t.id},{"name",t.name},{"desc",t.desc},{"level",lvl},
      {"cost_gold",int64_t(t.gold*std::pow(1.7,std::min(lvl,30)))},
      {"cost_wood",int64_t(t.wood*std::pow(1.6,std::min(lvl,30)))},
      {"cost_stone",int64_t(t.stone*std::pow(1.6,std::min(lvl,30)))},
      {"bonus_pct",t.bonus_pct}});}
  return {{"ring",g.island_ring},{"ring_name",kIslandRings[std::clamp(g.island_ring,0,6)].name},
    {"size_pct",kIslandRings[std::clamp(g.island_ring,0,6)].size_pct},
    {"bonus_pct",island_bonus_pct()},{"wood",g.wood},{"stone",g.stone},{"tools",g.tools},
    {"rings",rings},{"terraform",terra},
    {"note","Anneaux déblocables en séquence : l'île grandit visiblement en 3D, bâtiments déplaçables dans les nouvelles zones."}};
}
struct GearInfo{const char* id;const char* name;const char* desc;int64_t base_cost;};
constexpr std::array<GearInfo,6> kGear={{
 {"arme","⚔️ Arme du héros","Dégâts de formation et stages.",250},
 {"armure","🛡️ Armure Leaf","Vie et défense du royaume.",220},
 {"casque","⛑️ Casque cristal","Contrôle et résistance.",180},
 {"bottes","🥾 Bottes de vent","Vitesse, esquive, exploration.",160},
 {"anneau","💍 Anneau d'aura","Critiques et auras pets.",300},
 {"amulette","📿 Amulette étoile","XP, chance et récompenses idle.",320}}};
struct TalentInfo{const char* id;const char* name;const char* desc;};
constexpr std::array<TalentInfo,6> kTalents={{
 {"force","💪 Force","Puissance stages et raids."},
 {"vie","❤️ Vitalité","Défense et survie des vagues."},
 {"vitesse","💨 Vitesse","Actions plus rapides, esquive."},
 {"chance","🍀 Chance","Butin, œufs secrets, critiques."},
 {"sagesse","📚 Sagesse","XP héros et pets."},
 {"charisme","👑 Charisme","Village, visiteurs, réputation."}}};
int gear_level(const std::string& id){auto it=g.gear_levels.find(id);return it==g.gear_levels.end()?0:it->second;}
int talent_level(const std::string& id){auto it=g.talent_levels.find(id);return it==g.talent_levels.end()?0:it->second;}
const char* gear_rarity(int lvl){static const char* r[]={"Commun","Rare","Épique","Légendaire","Mythique","Transcendant"};
  return r[std::clamp(lvl/5,0,5)];}
int idle_power14(){
  int gear=0;for(auto& e:kGear)gear+=gear_level(e.id);
  int tal=0;for(auto& t:kTalents)tal+=talent_level(t.id);
  return formation_power12()+gear*22+tal*14+g.prestige_count*180+g.reputation*6
      +g.player_level*12+island_bonus_pct()*3;
}
int idle_enemy_power(){int base=120+g.idle_stage*55+g.idle_wave*20;
  return g.idle_wave>=5?base*16/10:base;}
int64_t offline_pending_gold(int64_t now){
  int64_t elapsed=g.offline_last_claim<=0?3600:std::max<int64_t>(0,now-g.offline_last_claim);
  int64_t hours=std::min<int64_t>(12,elapsed/3600);
  if(elapsed>=900&&hours==0)hours=1;
  int64_t rate=60+g.idle_stage*9+g.player_level*6+island_bonus_pct()*2;
  return hours*rate*(100+g.reputation)/100;
}
json idle14_json(int64_t now){
  json gear=json::array();
  for(auto& e:kGear){int lvl=gear_level(e.id);
    gear.push_back({{"id",e.id},{"name",e.name},{"desc",e.desc},{"level",lvl},
      {"rarity",gear_rarity(lvl)},{"next_rarity",gear_rarity(lvl+1)},
      {"cost",int64_t(e.base_cost*std::pow(1.55,std::min(lvl,40)))}});}
  json talents=json::array();
  for(auto& t:kTalents){int lvl=talent_level(t.id);
    talents.push_back({{"id",t.id},{"name",t.name},{"desc",t.desc},{"level",lvl},
      {"cost",int64_t(180*std::pow(1.6,std::min(lvl,40)))}});}
  int mine=idle_power14(), enemy=idle_enemy_power();
  int win=std::clamp(50+(mine-enemy)/14,5,97);
  return {{"stage",g.idle_stage},{"wave",g.idle_wave},{"boss",g.idle_wave>=5},
    {"auto",g.idle_auto},{"power",mine},{"enemy_power",enemy},{"win_chance_pct",win},
    {"prestige",g.prestige_count},{"reputation",g.reputation},
    {"prestige_ready",g.idle_stage>=30},{"boss_wins",g.idle_boss_wins},
    {"offline_gold",offline_pending_gold(now)},
    {"daily_ready",g.daily14_day!=now/86400},
    {"gear",gear},{"talents",talents},
    {"note","Stages/vagues/boss, XP héros et pets, forge d'équipements par rareté, coffre hors ligne (plafond 12 h), prestige dès le stage 30 sans perdre dragons ni titres."}};
}
struct VillageInfo{const char* id;const char* name;const char* desc;int64_t gold,wood,stone;};
constexpr std::array<VillageInfo,8> kVillage={{
 {"maison","🏠 Maison","Loge +4 villageois, métiers ouverts.",300,60,20},
 {"ferme","🌾 Ferme","Nourriture chaque collecte, récoltes de saison.",350,50,10},
 {"atelier","🔨 Atelier","Transforme le bois en outils.",500,80,40},
 {"marche","🏪 Marché","Or des visiteurs et villageois.",600,70,50},
 {"route","🛤️ Route","Relie les quartiers, bonheur +.",200,30,30},
 {"deco","🌸 Décoration","Jardins, fontaines, bonheur village.",250,20,20},
 {"puits","⛲ Puits","Eau fraîche, fermes renforcées.",300,10,60},
 {"ecole","🏫 École","Savoir : XP et métiers efficaces.",700,90,70}}};
int village_count(const std::string& id){auto it=g.village_counts.find(id);return it==g.village_counts.end()?0:it->second;}
int village_job(const std::string& id){auto it=g.village_jobs.find(id);return it==g.village_jobs.end()?0:it->second;}
int village_capacity(){return 8+village_count("maison")*4;}
int village_happiness(){
  int h=52+village_count("deco")*3+village_count("puits")*3+village_count("route")*2
      +village_count("ecole")*4+terraform_level("plage")*2+talent_level("charisme")*2;
  h-=std::max(0,g.villagers-village_capacity())*4;
  return std::clamp(h,5,100);
}
json village14_json(int64_t now){
  json buildings=json::array();
  for(auto& v:kVillage){int n=village_count(v.id);
    buildings.push_back({{"id",v.id},{"name",v.name},{"desc",v.desc},{"count",n},
      {"cost_gold",int64_t(v.gold*std::pow(1.45,std::min(n,30)))},
      {"cost_wood",int64_t(v.wood*std::pow(1.4,std::min(n,30)))},
      {"cost_stone",int64_t(v.stone*std::pow(1.4,std::min(n,30)))}});}
  static const char* jobs[]={"fermier","bucheron","mineur","artisan","marchand"};
  static const char* job_names[]={"🌾 Fermiers","🪓 Bûcherons","⛏️ Mineurs","🔨 Artisans","🏪 Marchands"};
  json job_arr=json::array();int assigned=0;
  for(int i=0;i<5;++i){assigned+=village_job(jobs[i]);
    job_arr.push_back({{"id",jobs[i]},{"name",job_names[i]},{"count",village_job(jobs[i])}});}
  int64_t elapsed=g.village_last_collect<=0?3600:std::max<int64_t>(0,now-g.village_last_collect);
  return {{"villagers",g.villagers},{"capacity",village_capacity()},
    {"happiness",village_happiness()},{"assigned",assigned},
    {"visitors",village_happiness()/12+village_count("marche")*2+terraform_level("pont")},
    {"wood",g.wood},{"stone",g.stone},{"tools",g.tools},
    {"collect_ready_min",int(std::min<int64_t>(480,elapsed/60))},
    {"collected",g.village_collected},{"buildings",buildings},{"jobs",job_arr},
    {"note","Village vivant : métiers, chaînes bois/pierre/nourriture/outils, bonheur, visiteurs, récoltes de saison. Collecte plafonnée à 8 h."}};
}
struct ModeInfo{const char* id;const char* name;const char* desc;int req_power;};
constexpr std::array<ModeInfo,23> kModes14={{
 {"capture","🎯 Capture monde ouvert","Approche, vise, capture sans blesser : évolutions et index.",120},
 {"oeufs_village","🥚 Œufs du village","Collection d'œufs du village, éclosions et habitats.",100},
 {"construction","🧱 Construction libre","Blocs, maison et déco du royaume.",90},
 {"survie","🌙 Survie de base","Ressources le jour, défense la nuit.",260},
 {"clans","🛡️ Clans idle","Missions de clan et progression collective simulée.",180},
 {"roi","👑 Chemin du roi","Choix de règne : bonheur, trésor ou armée.",150},
 {"td","🏹 Défense en lignes","Vagues en ligne, tours et sorts placés.",300},
 {"alchimie","⚗️ Alchimie merge","Fusionne éléments, découvre des recettes.",110},
 {"cartes","🃏 Cartes de deck","Duels de cartes, combos et raretés.",220},
 {"minijeux","🎲 Mini-jeux salon","Dés, mémoire et réflexes contre dresseurs simulés.",80},
 {"histoire","📖 Histoire à choix","Décisions textuelles, conséquences et trésors.",100},
 {"quiz","🌍 Quiz du monde","Capitales, animaux, éléments : réponds juste.",60},
 {"peche","🎣 Pêche collection","Poissons, records de taille, lac de la rivière.",90},
 {"roguelike","🗝️ Donjon roguelike","Choix de salles, reliques, boss final.",380},
 {"defense_magique","🔮 Défense magique","Sorts en chaîne contre les vagues sombres.",340},
 {"pixel","🕹️ Héros pixel","Aventure pixel, niveaux et trésors cachés.",200},
 {"mmo","🧭 Zones MMO","PNJ, quêtes de zone, dresseurs simulés présents.",240},
 {"cache","🙈 Cache-cache","Explore et retrouve les pets cachés.",70},
 {"clicker","👆 Clicker monstres","Tape, combo, boss minute et multiplicateurs.",130},
 {"donjon_idle","😈 Donjon idle","Monstres, pièges et salles qui produisent.",280},
 {"tour_conquete","♜ Tour conquête","Monte la tour, étage par étage.",320},
 {"factions","⚖️ Factions héros","Alliances, bonus de faction et rivalités.",260},
 {"lane","🐾 Lane battle pets","Pets en ligne, timing et contre-éléments.",300}}};
int mode_level(const std::string& id){auto it=g.mode_levels.find(id);return it==g.mode_levels.end()?0:it->second;}

// ---- Leaf of Legend 30.0 : donjon quotidien, tour infinie, passe de saison,
// succès, collection par élément, pêche interactive, familier, synergies ----
// Quiz élargi 30.0 : 24 questions (avant : 6), série de bonnes réponses bonifiée.
struct Quiz30{const char* q;const char* c[3];int answer;};
constexpr std::array<Quiz30,24> kQuiz30={{
 {"Quelle est la capitale de la France ?",{"Paris","Lyon","Nice"},0},
 {"Quel élément éteint le feu ?",{"Eau","Terre","Vent"},0},
 {"Combien de pattes a une araignée ?",{"6","8","10"},1},
 {"Quel animal pond des œufs et vole ?",{"La poule","Le chat","Le poisson"},0},
 {"Quelle planète est la plus proche du Soleil ?",{"Vénus","Mercure","Mars"},1},
 {"Combien font 7 x 8 ?",{"54","56","64"},1},
 {"Quel est le plus grand océan ?",{"Atlantique","Indien","Pacifique"},2},
 {"Combien de côtés a un hexagone ?",{"5","6","8"},1},
 {"Quel gaz les plantes absorbent-elles ?",{"Oxygène","Azote","CO2"},2},
 {"Quelle est la capitale du Japon ?",{"Séoul","Tokyo","Pékin"},1},
 {"Combien font 15 + 27 ?",{"42","32","52"},0},
 {"Quel animal est le plus rapide sur terre ?",{"Lion","Guéparé","Cheval"},1},
 {"Quelle saison suit l'été ?",{"Hiver","Printemps","Automne"},2},
 {"Combien de minutes dans 2 heures ?",{"90","120","180"},1},
 {"Quel métal est liquide à température ambiante ?",{"Fer","Mercure","Cuivre"},1},
 {"Quelle est la capitale de l'Italie ?",{"Madrid","Rome","Athènes"},1},
 {"Combien font 9 x 9 ?",{"72","81","99"},1},
 {"Quel organe pompe le sang ?",{"Foie","Poumon","Cœur"},2},
 {"Quelle couleur obtient-on avec bleu + jaune ?",{"Vert","Violet","Orange"},0},
 {"Combien de continents sur Terre ?",{"5","7","9"},1},
 {"Quel est le plus long fleuve du monde ?",{"Amazone","Nil","Mississippi"},1},
 {"Combien font 100 - 37 ?",{"63","67","73"},0},
 {"Quel animal dort la tête en bas ?",{"Chauve-souris","Hibou","Koala"},0},
 {"Quelle planète est surnommée la planète rouge ?",{"Vénus","Jupiter","Mars"},2}}};
int quiz30_index(int64_t now){ return int((now/3600+g.mode_plays)%24); }

// Synergies d'équipe : paires élémentaires nommées + diversité, bonus réel %.
struct Synergy30{int pct=0; std::vector<std::string> lines;};
Synergy30 synergy30_calc(){
  Synergy30 out; std::vector<int> elements; std::vector<std::string> roles;
  std::array<int,10> per_element{};
  for(int i=0;i<6;++i){ Dragon* d=find_dragon(g.formation_dragons[i]); if(!d) continue;
    const Species* sp=find_species(d->species); if(!sp) continue;
    per_element[sp->element]++;
    if(std::find(elements.begin(),elements.end(),sp->element)==elements.end())elements.push_back(sp->element);
    if(std::find(roles.begin(),roles.end(),sp->role)==roles.end())roles.push_back(sp->role);
  }
  auto has=[&](int e){ return per_element[e]>0; };
  struct Pair{int a,b,pct;const char* name;};
  static const Pair pairs[]={{6,7,6,"Duo Soleil×Lune (Lumière+Ombre)"},{0,1,4,"Vapeur vive (Feu+Eau)"},
    {2,3,4,"Racines profondes (Nature+Terre)"},{4,8,4,"Circuit vivant (Foudre+Métal)"},
    {5,9,4,"Rêve de givre (Glace+Esprit)"},{0,2,3,"Braise forestière (Feu+Nature)"}};
  for(auto& pr:pairs) if(has(pr.a)&&has(pr.b)){ out.pct+=pr.pct;
    out.lines.push_back(fmt::format("{} +{}%",pr.name,pr.pct)); }
  for(int e=0;e<10;++e) if(per_element[e]>=3){ out.pct+=5;
    out.lines.push_back(fmt::format("Meute {} (3+ pets du même élément) +5%",kElements[e].name)); break; }
  if(int(elements.size())>=5){ out.pct+=5; out.lines.push_back("Arc-en-ciel élémentaire (5+ éléments) +5%"); }
  if(int(roles.size())>=4){ out.pct+=5; out.lines.push_back("Équipe complète (4+ rôles) +5%"); }
  out.pct=std::min(25,out.pct);
  if(out.lines.empty()) out.lines.push_back("Aucune synergie active : mélange éléments et rôles dans ta formation");
  return out;
}
int synergy_pct30(){ return synergy30_calc().pct; }

// Passe de saison : cycle 28 jours, 30 paliers, points gagnés en jouant les modes.
int64_t pass30_season_of(int64_t now){ return now/(28*86400); }
void pass30_roll(int64_t now){
  int64_t season=pass30_season_of(now);
  if(g.pass30_season!=season){ g.pass30_season=season; g.pass30_points=0; g.pass30_claimed.clear(); }
}
void pass30_add(int points,int64_t now){ if(points<=0)return; pass30_roll(now);
  g.pass30_points=std::min(3000,g.pass30_points+points); }
std::string pass30_reward_label(int tier){
  if(tier>=30) return "25 gemmes + 20 orbes";
  if(tier%10==0) return fmt::format("{} gemmes",10+tier/2);
  switch(tier%5){ case 0: return fmt::format("{} fragments universels",8+tier);
    case 1: return fmt::format("{} or",300+tier*60);
    case 2: return fmt::format("{} nourriture",150+tier*30);
    case 3: return fmt::format("{} orbes",3+tier/5);
    default: return fmt::format("{} gemmes",3+tier/6); }
}
std::string pass30_grant(int tier){
  if(tier>=30){ g.gems+=25; g.orbs+=20; }
  else if(tier%10==0) g.gems+=10+tier/2;
  else switch(tier%5){ case 0: g.universal_fragments+=8+tier; break;
    case 1: g.gold+=300+tier*60; break;
    case 2: g.food+=150+tier*30; break;
    case 3: g.orbs+=3+tier/5; break;
    default: g.gems+=3+tier/6; break; }
  return pass30_reward_label(tier);
}

// Succès : catalogue sur les compteurs réels existants + nouveaux modes 30.0.
struct Achievement30{const char* id;const char* name;const char* desc;int goal;int gold;int gems;};
constexpr std::array<Achievement30,20> kAchievements30={{
 {"hatch10","Premier nid","Faire éclore 10 œufs",10,500,2},
 {"hatch100","Nurserie légendaire","Faire éclore 100 œufs",100,5000,15},
 {"battle25","Combattant","Gagner 25 combats",25,600,2},
 {"battle200","Champion du royaume","Gagner 200 combats",200,6000,20},
 {"capture20","Dresseur sauvage","Capturer 20 pets sauvages",20,800,3},
 {"dungeon10","Explorateur de donjons","Terminer 10 donjons",10,800,3},
 {"trade10","Marchand Leaf","Réussir 10 échanges",10,700,3},
 {"modes50","Joueur de modes","Jouer 50 parties de modes",50,900,4},
 {"modes300","Maître des modes","Jouer 300 parties de modes",300,7000,20},
 {"discover100","Naturaliste","Découvrir 100 espèces",100,1000,5},
 {"discover500","Grand naturaliste","Découvrir 500 espèces",500,8000,25},
 {"dragons30","Grande famille","Posséder 30 pets",30,900,4},
 {"level20","Royaume prospère","Atteindre le niveau 20",20,1200,5},
 {"level40","Royaume légendaire","Atteindre le niveau 40",40,9000,30},
 {"breed20","Éleveur","Réussir 20 reproductions",20,800,3},
 {"arena20","Gladiateur","Gagner 20 combats d'arène",20,1000,5},
 {"tower25","Grimpeur de tour","Atteindre l'étage 25 de la Tour infinie",25,2500,10},
 {"tower50","Sommet sans fin","Atteindre l'étage 50 de la Tour infinie",50,9000,30},
 {"fish12","Collectionneur de poissons","Découvrir les 12 poissons",12,1500,6},
 {"quiz10","Série parfaite","10 bonnes réponses de quiz d'affilée",10,1000,5}}};
int64_t achievement30_value(const std::string& id){
  if(id=="hatch10"||id=="hatch100") return g.hatched;
  if(id=="battle25"||id=="battle200") return g.battles_won;
  if(id=="capture20") return g.captures+g.wild_captures;
  if(id=="dungeon10") return g.dungeons_won+g.dd30_wins_total;
  if(id=="trade10") return g.trades_done;
  if(id=="modes50"||id=="modes300") return g.mode_plays;
  if(id=="discover100"||id=="discover500") return int64_t(g.discovered.size());
  if(id=="dragons30") return int64_t(g.dragons.size());
  if(id=="level20"||id=="level40") return g.player_level;
  if(id=="breed20") return g.bred;
  if(id=="arena20") return g.arena_wins;
  if(id=="tower25"||id=="tower50") return g.tower30_best;
  if(id=="fish12") return int64_t(g.fish30_collection.size());
  if(id=="quiz10") return g.quiz30_best_streak;
  return 0;
}

// Collection par élément : espèces découvertes par élément, paliers récompensés.
constexpr std::array<int,7> kElementCollTiers={{5,15,30,60,100,150,200}};
int element_discovered30(int element){
  std::unordered_set<std::string> seen(g.discovered.begin(),g.discovered.end());
  int n=0; for(auto& sp:catalog()) if(sp.element==element&&seen.count(sp.id)) ++n; return n;
}
int element_total30(int element){ int n=0; for(auto& sp:catalog()) if(sp.element==element) ++n; return n; }

// Pêche interactive 30.0 : 12 poissons, rareté selon le timing du joueur.
struct Fish30{const char* id;const char* name;int rarity;int base_cm;int gold;};
constexpr std::array<Fish30,12> kFish30={{
 {"goujon","Goujon Leaf",0,12,30},{"perche","Perche dorée",0,22,45},{"carpe","Carpe miroir",0,35,60},
 {"brochet","Brochet vif",1,48,110},{"truite","Truite arc-en-ciel",1,40,130},{"silure","Silure ancien",1,80,160},
 {"koi","Koï de cristal",2,55,300},{"anguille","Anguille électrique",2,70,340},{"lune","Poisson-lune",2,45,380},
 {"dragon_eau","Dragon d'eau miniature",3,90,800},{"phoenix_eau","Phénix des marées",3,75,950},
 {"leviathan","Bébé Léviathan",4,160,2500}}};

// Donjon quotidien + tour infinie : chances annoncées, mêmes règles que mode_play.
int dd30_element(int64_t now){ return int((now/86400)%10); }
int dd30_attempts_today(int64_t now){ return g.dd30_day==now/86400?g.dd30_attempts:0; }
int dd30_req_power(int64_t now){ return 250+dd30_attempts_today(now)*180+g.player_level*15; }
int dd30_win_pct(int64_t now){ return std::clamp(55+(idle_power14()-dd30_req_power(now))/16,5,97); }
int tower30_next_floor(){ return g.tower30_floor+1; }
bool tower30_is_boss(int floor){ return floor%10==0; }
int tower30_req_power(int floor){ int req=200+floor*45; return tower30_is_boss(floor)?req*3/2:req; }
const char* tower30_modifier(int floor){
  static const char* mods[]={"Vent favorable (+5% victoire)","Brume épaisse (-5% victoire)",
    "Cristaux d'or (or x2)","Source de vie (nourriture bonus)","Écho des anciens (XP bonus)"};
  return mods[(floor-1)%5];
}
int tower30_win_pct(int floor){
  int pct=std::clamp(55+(idle_power14()-tower30_req_power(floor))/16,5,97);
  if((floor-1)%5==0) pct+=5; if((floor-1)%5==1) pct-=5;
  return std::clamp(pct,5,97);
}
Dragon* companion30(){ for(auto& d:g.dragons) if(d.companion) return &d; return nullptr; }
int companion30_bond_level(){ Dragon* d=companion30(); return d?std::min(10,d->bond/20):0; }

json modes30_json(int64_t now){
  // Donjon quotidien + calendrier 7 jours (événement + élément du jour).
  static const char* ev_names[]={"Festival des Combats","Chasse aux dragons sauvages","Semaine des Donjons",
    "Fête des Éclosions","Grande Exploration","Printemps des Dragons","Récolte du Royaume"};
  json calendar=json::array();
  for(int i=0;i<7;++i){ int64_t day=now/86400+i;
    calendar.push_back({{"in_days",i},{"event",ev_names[day%7]},
      {"dungeon_element",kElements[day%10].name},{"today",i==0}}); }
  int dd_attempts=dd30_attempts_today(now);
  json daily_dungeon={{"element",dd30_element(now)},{"element_name",kElements[dd30_element(now)].name},
    {"attempts_left",std::max(0,3-dd_attempts)},{"attempts_total",3},
    {"win_chance_pct",dd30_win_pct(now)},{"req_power",dd30_req_power(now)},
    {"cost_food",25+dd_attempts*15},{"wins_total",g.dd30_wins_total},{"calendar",calendar}};
  int next_floor=tower30_next_floor();
  json tower={{"floor",g.tower30_floor},{"next_floor",next_floor},{"best",g.tower30_best},
    {"checkpoint",g.tower30_checkpoint},{"boss_next",tower30_is_boss(next_floor)},
    {"modifier",tower30_modifier(next_floor)},{"win_chance_pct",tower30_win_pct(next_floor)},
    {"req_power",tower30_req_power(next_floor)},{"cost_food",12+next_floor},{"wins",g.tower30_wins}};
  // Passe de saison (affichage sans mutation si la saison a tourné).
  bool same_season=g.pass30_season==pass30_season_of(now);
  int pass_points=same_season?g.pass30_points:0;
  int tier_reached=std::min(30,pass_points/100);
  int next_claimable=0;
  if(same_season) for(int t=1;t<=tier_reached;++t)
    if(std::find(g.pass30_claimed.begin(),g.pass30_claimed.end(),t)==g.pass30_claimed.end()){ next_claimable=t; break; }
  int64_t season_ends=(pass30_season_of(now)+1)*28*86400;
  json pass={{"points",pass_points},{"tier_reached",tier_reached},{"tiers_total",30},
    {"points_next_tier",tier_reached>=30?3000:(tier_reached+1)*100},
    {"next_claimable",next_claimable},
    {"next_reward",next_claimable?pass30_reward_label(next_claimable):(tier_reached<30?pass30_reward_label(tier_reached+1):"Passe terminé !")},
    {"claimed_count",same_season?int(g.pass30_claimed.size()):0},
    {"ends_in_days",int(std::max<int64_t>(0,(season_ends-now+86399)/86400))}};
  json achievements=json::array(); int ach_claimed=0, ach_available=0;
  for(auto& a:kAchievements30){
    bool claimed=std::find(g.achievements30_claimed.begin(),g.achievements30_claimed.end(),a.id)!=g.achievements30_claimed.end();
    int64_t value=achievement30_value(a.id);
    bool available=!claimed&&value>=a.goal;
    if(claimed)ach_claimed++; if(available)ach_available++;
    achievements.push_back({{"id",a.id},{"name",a.name},{"desc",a.desc},
      {"progress",std::min<int64_t>(value,a.goal)},{"goal",a.goal},
      {"claimed",claimed},{"available",available},{"gold",a.gold},{"gems",a.gems}});
  }
  json element_coll=json::array();
  std::array<int,10> discovered_by_element{}; std::array<int,10> total_by_element{};
  { std::unordered_set<std::string> seen(g.discovered.begin(),g.discovered.end());
    for(auto& sp:catalog()){ total_by_element[sp.element]++;
      if(seen.count(sp.id)) discovered_by_element[sp.element]++; } }
  for(int e=0;e<10;++e){
    int discovered=discovered_by_element[e], total=total_by_element[e];
    int next_tier=0, claimable=0;
    for(int tier:kElementCollTiers){
      std::string key=fmt::format("{}:{}",e,tier);
      bool claimed=std::find(g.element_coll30_claimed.begin(),g.element_coll30_claimed.end(),key)!=g.element_coll30_claimed.end();
      if(!claimed&&discovered>=tier&&!claimable) claimable=tier;
      if(!claimed&&!next_tier) next_tier=tier;
    }
    element_coll.push_back({{"element",e},{"name",kElements[e].name},
      {"discovered",discovered},{"total",total},{"next_tier",next_tier},{"claimable_tier",claimable}});
  }
  json fish_list=json::array();
  for(auto& f:kFish30) fish_list.push_back({{"id",f.id},{"name",f.name},{"rarity",f.rarity},
    {"count",g.fish30_collection.count(f.id)?g.fish30_collection.at(f.id):0}});
  static const char* weathers[]={"Clair","Pluie","Tempête","Brume","Aurore","Neige"};
  std::string weather=weathers[(now/3600)%6];
  json fishing={{"distinct",int(g.fish30_collection.size())},{"total",12},
    {"best_cm",g.fish30_best_cm},{"casts",g.fish30_casts},{"fish",fish_list},
    {"weather",weather},{"weather_bonus",weather=="Pluie"?8:weather=="Aurore"?5:0},{"cost_food",5}};
  Dragon* comp=companion30();
  int cares_today=g.companion30_care_day==now/86400?g.companion30_cares_today:0;
  json companion={{"name",comp?comp->name:"Aucun familier désigné"},
    {"bond",comp?comp->bond:0},{"bond_level",companion30_bond_level()},
    {"xp_bonus_pct",companion30_bond_level()},{"cares_left",std::max(0,6-cares_today)},
    {"cares_total",g.companion30_cares_total}};
  Synergy30 syn=synergy30_calc();
  json synergy={{"pct",syn.pct},{"lines",syn.lines}};
  return {{"daily_dungeon",daily_dungeon},{"tower",tower},{"season_pass",pass},
    {"achievements",achievements},{"achievements_claimed",ach_claimed},
    {"achievements_available",ach_available},{"achievements_total",int(kAchievements30.size())},
    {"element_collection",element_coll},{"fishing",fishing},
    {"companion",companion},{"synergy",synergy},
    {"quiz_streak",g.quiz30_streak},{"quiz_best_streak",g.quiz30_best_streak},
    {"note","30.0 : donjon quotidien, tour infinie, passe de saison, succès, collection par élément, pêche au timing, familier et synergies — adversaires simulés hors ligne."}};
}

// ---- Leaf of Legend 31.0 : intégration exhaustive des manquants ----
// Catalogue original inspiré des mécaniques de référence (Castle Clash,
// Clash of Lords/Clans/Royale, Monster Legends, Dragon City, Pokémon,
// Yo-kai, Bubble Gum, Orbo, Adopt Me, Idle Heroes, Summoners) : aucun
// asset, nom ni musique copié. Chaque entrée a un effet réel (défense,
// puissance, butin, production, progression) et une entrée UI visible.
struct Feature31{const char* id;const char* name;const char* cat;const char* desc;
  int gold;int food;int gems;int max_level;}; // max_level>0 : améliorable ; 0 : action répétable
constexpr std::array<Feature31,38> kFeatures31={{
 {"trap_bomb31","💣 Piège bombe","Défense","Explose sur les attaquants au sol : +défense du royaume.",400,0,0,20},
 {"trap_spring31","🌀 Piège ressort","Défense","Éjecte les pets ennemis hors de ta base : +défense.",450,0,0,20},
 {"trap_air31","🎈 Mine aérienne","Défense","Dégâts aux pets volants qui attaquent ton village.",500,0,0,20},
 {"walls31","🧱 Murs renforcés","Défense","Segments de murs plus solides tout autour du royaume.",600,0,0,25},
 {"vault31","🔐 Coffre-fort royal","Défense","Protège une part de ton or/nourriture lors des attaques.",700,0,0,20},
 {"clan_castle31","🏯 Château de clan","Défense","Accueille les troupes données par ta guilde (capacité +10/niv.).",800,0,0,15},
 {"shield31","🛡️ Bouclier royal 12 h","Défense","Aucune perte de butin pendant 12 h (cumulable 72 h).",0,0,10,0},
 {"defense_test31","⚔️ Attaque subie simulée","Défense","Un dresseur simulé attaque ton royaume : journal + revanche.",0,30,0,0},
 {"revenge31","🔥 Revanche","Défense","Reprends ton butin à ton dernier attaquant simulé.",0,40,0,0},
 {"research_atk31","🔬 Recherche Attaque","Recherche","Laboratoire : +puissance de formation permanente.",900,200,0,20},
 {"research_def31","🔬 Recherche Défense","Recherche","Laboratoire : +défense du royaume permanente.",900,200,0,20},
 {"research_prod31","🔬 Recherche Production","Recherche","Mines et fermes produisent davantage à chaque collecte.",800,150,0,20},
 {"research_loot31","🔬 Recherche Butin","Recherche","Revanches, labyrinthe et expéditions rapportent plus.",800,150,0,20},
 {"rune31","🔮 Runes de pet","Pets","Graver une rune : +puissance, visible dans la formation.",0,0,3,20},
 {"gear31","🗡️ Équipement héros +","Pets","Renforcer l'équipement du héros (forge avancée).",1200,0,0,25},
 {"spell31","✨ Fabrique de sorts","Pets","Fabriquer un sort (soin/rage/foudre) : +puissance d'équipe.",300,120,0,0},
 {"skill_book31","📖 Livres de compétences","Pets","Monter les compétences des pets : +puissance permanente.",600,250,0,20},
 {"awakening31","🌟 Éveil légendaire","Pets","Éveiller la lignée : gros bonus de puissance, fragments requis.",0,0,5,10},
 {"nursery31","🥚 Nurserie améliorée","Pets","Emplacements d'œufs et éclosions plus rentables.",1000,300,0,10},
 {"breeding_den31","💞 Antre d'élevage +","Pets","Reproductions plus rentables, bébés plus forts.",1000,300,0,10},
 {"troop_train31","🪖 Entraîner des troupes","Royaume","Troupes de garnison dans le château de clan : +défense.",200,150,0,0},
 {"builder_boost31","🔨 Accélérer les chantiers","Royaume","Tous les chantiers en cours avancent de 30 minutes.",0,0,2,0},
 {"resource_boost31","⚡ Boost de production 4 h","Royaume","Mines et fermes x2 pendant 4 h.",0,0,4,0},
 {"gem_mine31","💎 Mine de gemmes","Royaume","Collecter les gemmes produites (toutes les 4 h).",0,0,0,0},
 {"food_farm31","🌾 Ferme royale","Royaume","Collecter la nourriture produite (toutes les 4 h).",0,0,0,0},
 {"hero_revive31","⛩️ Autel de résurrection","Royaume","Raviver le héros : XP joueur et or de gloire.",500,100,0,0},
 {"mail31","📬 Courrier du royaume","Quotidien","Récompenses du jour envoyées par la guilde simulée.",0,0,0,0},
 {"login31","📅 Calendrier de connexion","Quotidien","Récompense de connexion, série de jours bonifiée.",0,0,0,0},
 {"merchant31","🧳 Marchand du jour","Quotidien","Offre rotative : tickets, orbes ou fragments à prix doux.",800,0,0,0},
 {"friend31","🤝 Amis et cadeaux","Quotidien","Nouvel ami simulé + cadeau échangé.",0,50,0,0},
 {"sweep31","🧹 Balayage de donjon","Quotidien","Ticket de balayage : butin de donjon instantané.",0,0,0,0},
 {"star_bonus31","⭐ Bonus d'étoiles","Quotidien","Étoiles de raid du jour converties en coffre.",0,0,0,0},
 {"maze31","🌀 Labyrinthe du trésor","Modes","Choisir un chemin, éviter les pièges, coffre au bout.",0,60,0,0},
 {"cooking31","🍳 Cuisine royale","Modes","Recette du jour : festin qui rapporte or et XP.",0,180,0,0},
 {"mining31","⛏️ Mine de cristal","Modes","Creuser : gemmes et fragments de races secrètes.",0,80,0,0},
 {"expedition31","🗺️ Carte d'expédition","Modes","Nœud d'expédition suivant : butin croissant.",0,90,0,0},
 {"roguelike31","🎲 Donjon roguelike","Modes","Étage aléatoire, choix risqué, butin ou consolation.",0,70,0,0},
 {"world_boss31","👹 Boss mondial simulé","Modes","Frapper le boss du jour, classement de dégâts simulé.",0,100,0,0},
}};
const Feature31* find_feature31(const std::string& id){
  for(auto& f:kFeatures31) if(id==f.id) return &f; return nullptr; }
int level31(const std::string& id){ auto it=g.levels31.find(id); return it==g.levels31.end()?0:it->second; }
int count31(const std::string& id){ auto it=g.counts31.find(id); return it==g.counts31.end()?0:it->second; }
bool claimed31_has(const std::string& key){
  return std::find(g.claimed31.begin(),g.claimed31.end(),key)!=g.claimed31.end(); }
int defense_power31(){
  // 36.0 : garnison/confort/guerre36 renforcent la défense au-delà du royaume.
  return kingdom_power()+garrison_total35()*3+comfort35_real()/2+war_power36()/2; }
int loot_bonus31_pct(){ return level31("research_loot31")*4+(legend_choice33("couronne")==2?5:0); }
int prod_bonus31_pct(){ return level31("research_prod31")*6; }
json modes31_json(int64_t now){
  json entries=json::array();
  for(auto& f:kFeatures31){
    int lvl=level31(f.id), cnt=count31(f.id);
    double scale=f.max_level>0?std::pow(1.45,lvl):1.0;
    int64_t gold=int64_t(f.gold*scale), food=int64_t(f.food*scale);
    int gems=f.gems+(f.max_level>0?lvl/5:0);
    std::string status;
    if(f.max_level>0) status=lvl>=f.max_level?"Niveau MAX":fmt::format("Niveau {}/{}",lvl,f.max_level);
    else if(std::string(f.id)=="shield31")
      status=g.shield_until31>now?fmt::format("Actif encore {} h",int((g.shield_until31-now+3599)/3600)):"Inactif";
    else if(std::string(f.id)=="revenge31")
      status=g.revenge_ready31?("Contre "+g.last_attacker31):"Aucune revanche en attente";
    else if(std::string(f.id)=="sweep31") status=fmt::format("{} tickets",g.sweep_tickets31);
    else if(std::string(f.id)=="gem_mine31"||std::string(f.id)=="food_farm31"){
      int64_t last=std::string(f.id)=="gem_mine31"?g.gem_collect31:g.farm_collect31;
      status=now-last>=4*3600?"Prêt à collecter !":fmt::format("Prêt dans {} h",int((4*3600-(now-last)+3599)/3600)); }
    else if(std::string(f.id)=="mail31") status=g.mail_day31==now/86400?"Déjà récupéré aujourd'hui":"Courrier en attente !";
    else if(std::string(f.id)=="login31") status=g.login_day31==now/86400?fmt::format("Série {} jours, fait aujourd'hui",g.login_streak31):"À récupérer !";
    else status=fmt::format("Fait {} fois",cnt);
    std::string cost;
    if(gold) cost+=fmt::format("{}🪙 ",gold);
    if(food) cost+=fmt::format("{}🍖 ",food);
    if(gems) cost+=fmt::format("{}💎",gems);
    if(cost.empty()) cost="Gratuit";
    entries.push_back({{"id",f.id},{"name",f.name},{"cat",f.cat},{"desc",f.desc},
      {"level",lvl},{"max_level",f.max_level},{"count",cnt},{"status",status},
      {"cost_label",cost},{"gold",gold},{"food",food},{"gems",gems}});
  }
  json log=json::array();
  for(size_t i=g.defense_log31.size()>5?g.defense_log31.size()-5:0;i<g.defense_log31.size();++i)
    log.push_back(g.defense_log31[i]);
  return {{"entries",entries},{"total",int(kFeatures31.size())},
    {"defense_power",defense_power31()},
    {"shield_hours_left",g.shield_until31>now?int((g.shield_until31-now+3599)/3600):0},
    {"boost_hours_left",g.boost_until31>now?int((g.boost_until31-now+3599)/3600):0},
    {"clan_troops",g.clan_troops31},{"clan_capacity",10+level31("clan_castle31")*10},
    {"sweep_tickets",g.sweep_tickets31},{"revenge_ready",g.revenge_ready31>0},
    {"last_attacker",g.last_attacker31},{"defense_log",log},
    {"friends",int(g.friends31.size())},{"login_streak",g.login_streak31},
    {"note","31.0 : pièges, bouclier/revanche, recherches, runes, courrier, calendrier, marchand, labyrinthe et plus — dresseurs simulés hors ligne, aucun asset copié."}};
}

json respond(bool ok,const std::string& msg,int64_t now,bool full=false);
void gain_player_xp(int xp);
// ---- Leaf of Legend 34.0 : Atelier Anime, 32 boucles jouables originales ----
// Chaque entrée reçoit un vrai input joueur (choix éclairé par un indice +
// timing/placement mesuré en quality 0..100 par l'UI), refus avant paiement,
// récompense calculée moteur, quota 3/jour/activité, aucun pet perdu,
// adversaires et voisins simulés hors ligne. Assets IA anime originaux.
struct Feature34{const char* id;const char* name;const char* cat;const char* desc;
  const char* clue;const char* opt0;const char* opt1;const char* opt2;int correct;
  int food_cost;int sprite_kind;int sprite;};
constexpr std::array<Feature34,32> kFeatures34={{
 {"aqueduc34","Aqueduc des habitats","Royaume","Relie la source aux habitats en posant les tuyaux au bon moment.","L'eau suit la pente douce vers les habitats.","Tuyau droit","Coude doré","Vanne cristal",0,20,1,4},
 {"moulin34","Moulin météo","Royaume","Oriente les voiles selon le vent du royaume.","Le vent pousse les nuages vers l'est.","Voiles nord","Voiles est","Voiles sud",1,0,1,14},
 {"rucher34","Rucher de sakura","Royaume","Plante les fleurs puis récolte le miel dans la fenêtre dorée.","Les abeilles aiment les fleurs roses au matin.","Fleurs de sakura","Fleurs de glace","Fleurs de lave",0,30,1,5},
 {"port34","Port et cargo","Royaume","Charge le navire en équilibrant les caisses des deux côtés.","Un cargo équilibré vogue plus vite et plus loin.","Tout à gauche","Équilibré","Tout à droite",1,40,1,8},
 {"phare34","Phare des étoiles","Royaume","Allume les balises dans la séquence lumineuse.","La balise bleue guide les expéditions de nuit.","Balise rouge","Balise verte","Balise bleue",2,0,1,14},
 {"atelier34","Atelier de fabrication","Royaume","Fabrique cartes de soin et boucliers avec tes ressources.","Le bouclier de feuille protège toute l'équipe.","Carte soin","Bouclier feuille","Potion arc-en-ciel",1,60,2,3},
 {"photo34","Studio photo anime","Pets","Compose la pose, le fond et l'autocollant de ton pet vedette.","Un fond sakura fait ressortir les écailles.","Fond sakura","Fond volcan","Fond abysses",0,10,0,8},
 {"defile34","Défilé de beauté","Pets","Présente ton pet dans la catégorie où il brille le plus.","Les grandes ailes gagnent la catégorie ciel.","Catégorie ciel","Catégorie océan","Catégorie forêt",0,20,0,15},
 {"mentor34","Mentorat des anciens","Pets","Un ancien pet enseigne une leçon à un jeune, sans risque.","La patience donne les plus belles évolutions.","Leçon vitesse","Leçon patience","Leçon sieste",1,30,0,1},
 {"regime34","Régime élémentaire","Pets","Compose le menu adapté à l'élément de ton pet.","Les pets de nature adorent les festins de feuilles.","Festin feuille","Festin magma","Festin glace",0,50,2,14},
 {"sieste34","Sieste réparatrice","Pets","Choisis la durée de repos avant le prochain combat.","Une sieste courte recharge sans endormir.","Sieste courte","Sieste longue","Pas de sieste",0,0,0,10},
 {"jouet34","Jouet préféré","Pets","Découvre le jouet préféré caché de ton pet.","Les pets curieux courent après les bulles.","Bulle géante","Os doré","Plume étoile",0,10,0,10},
 {"gauntlet34","Gauntlet des cinq duels","Combat","Enchaîne cinq duels, PV reportés, ordre d'équipe choisi.","Commencer par le plus rapide casse le rythme adverse.","Rapide d'abord","Tank d'abord","Soigneur d'abord",0,60,0,2},
 {"siege34","Siège à visée","Combat","Angle et force de catapulte contre la tour ennemie simulée.","Viser la base fragilise toute la tour.","Viser le sommet","Viser la base","Viser le ciel",1,40,1,7},
 {"escorte34","Escorte de convoi","Combat","Place tes gardes avant, centre et arrière du convoi.","Les embuscades frappent d'abord l'arrière.","Gardes devant","Gardes au centre","Gardes derrière",2,50,0,9},
 {"miroir34","Duel miroir","Combat","Affronte le clone simulé de ton propre deck.","Contre ton clone, la défense patiente gagne.","Attaque totale","Défense patiente","Hasard joyeux",1,30,2,13},
 {"tresor34","Fouille au trésor","Combat","Creuse avec les indices de distance du coffre caché.","Le sol doré indique un coffre tout proche.","Creuser au nord","Creuser au centre","Creuser au sud",1,20,2,5},
 {"carto34","Cartographie du brouillard","Combat","Révèle les tuiles de la carte avec ton budget de points.","Les rivières révèlent les chemins cachés.","Suivre la rivière","Suivre les montagnes","Suivre les nuages",0,20,1,14},
 {"banque34","Banque de guilde","Social","Dépôt, intérêts et confiance de guilde simulée.","Un dépôt régulier fait grandir la confiance.","Dépôt régulier","Tout retirer","Prêt géant",0,0,1,11},
 {"diplomatie34","Diplomatie des royaumes","Social","Alliance, tribut ou défi envers un royaume voisin simulé.","Une alliance rapporte des cadeaux chaque semaine.","Alliance","Tribut","Défi",0,30,1,0},
 {"election34","Élection du maire","Social","Promesse de campagne et budget du village.","Les villageois veulent plus de fleurs et de fêtes.","Fleurs et fêtes","Murs partout","Sieste obligatoire",0,50,1,13},
 {"festival34","Festival organisé","Social","Programme, budget et invités du grand festival Leaf.","Un défilé de pets attire tous les visiteurs.","Défilé de pets","Concours de sieste","Marché silencieux",0,80,0,15},
 {"postale34","Carte postale","Social","Envoie un motif à un dresseur simulé, réponse cadeau différée.","Les motifs sakura reçoivent les plus belles réponses.","Motif sakura","Motif volcan","Motif abysses",0,10,2,15},
 {"expo34","Exposition musée","Collection","Place trois artefacts sur un thème cohérent.","Un thème cristal attire les collectionneurs.","Thème cristal","Thème boue","Thème vide",0,30,1,2},
 {"herbier34","Herbier et minéraux","Collection","Identifie plantes et pierres grâce aux indices.","La feuille dorée pousse près des sources.","Feuille dorée","Pierre de lave","Coquillage géant",0,10,2,11},
 {"relique34","Relique à assembler","Collection","Ordonne les pièces de la relique ancienne.","La pièce centrale porte l'emblème feuille.","Emblème feuille au centre","Emblème au bord","Sans emblème",0,40,2,7},
 {"blason34","Blason du royaume","Collection","Compose forme, couleur et symbole de ton blason.","La feuille d'or est le symbole des légendes.","Feuille d'or","Éclair violet","Vague bleue",0,0,2,3},
 {"hymne34","Hymne du royaume","Collection","Compose la mélodie que le village chantera.","Une mélodie douce rend le village heureux.","Mélodie douce","Mélodie tonnerre","Silence total",0,0,2,15},
 {"contrat34","Contrat personnel","Monde","Choisis ton objectif de la semaine parmi tes compteurs réels.","Un objectif atteignable vaut mieux qu'un rêve lointain.","Objectif équilibré","Objectif impossible","Aucun objectif",0,0,2,1},
 {"defi34","Défi de dresseur","Monde","Bats le score cible annoncé d'un dresseur simulé.","Viser juste au-dessus de la cible suffit pour gagner.","Score précis","Score énorme","Abandonner",0,30,0,4},
 {"eclipse34","Observatoire-éclipse","Monde","Aligne les lentilles au moment exact de l'éclipse.","La lentille bleue révèle les étoiles rares.","Lentille rouge","Lentille bleue","Lentille verte",1,20,1,14},
 {"volcan34","Sauvetage volcan","Monde","Priorise les bâtiments à protéger avant l'éruption, sans aucune perte.","Protéger la nurserie d'abord sauve les bébés.","Nurserie d'abord","Marché d'abord","Tour d'abord",0,40,1,3},
}};
const Feature34* find_feature34(const std::string& id){
  for(auto& f:kFeatures34) if(id==f.id) return &f; return nullptr; }
int count34(const std::string& id){ auto it=g.counts34.find(id); return it==g.counts34.end()?0:it->second; }
json modes34_json(int64_t now){
  json entries=json::array(); int64_t day=now/86400;
  for(auto& f:kFeatures34){
    int cnt=count34(f.id);
    int today=g.daily34.count(fmt::format("{}:{}",f.id,day))?g.daily34.at(fmt::format("{}:{}",f.id,day)):0;
    entries.push_back({{"id",f.id},{"name",f.name},{"cat",f.cat},{"desc",f.desc},
      {"clue",f.clue},{"options",json::array({f.opt0,f.opt1,f.opt2})},
      {"count",cnt},{"level",1+cnt/5},{"best",g.best34.count(f.id)?g.best34.at(f.id):0},
      {"today",today},{"today_max",3},{"food_cost",f.food_cost},
      {"sprite_kind",f.sprite_kind},{"sprite",f.sprite},
      {"status",today>=3?"Fait 3 fois aujourd'hui, reviens demain":fmt::format("Niveau {} • fait {} fois • {}/3 aujourd'hui",1+cnt/5,cnt,today)}});
  }
  json journal=json::array();
  for(size_t i=g.journal34.size()>6?g.journal34.size()-6:0;i<g.journal34.size();++i) journal.push_back(g.journal34[i]);
  return {{"entries",entries},{"total",int(kFeatures34.size())},{"plays",g.total34},
    {"wins",g.wins34},{"journal",journal},
    {"note","34.0 Atelier Anime : 32 activités jouables au doigt, choix éclairé + timing, récompenses réelles, voisins simulés hors ligne, assets IA anime originaux, aucune forme géométrique."}};
}
std::string feature34_command(const json& cmd,int64_t now){
  std::string id=cmd.value("id",std::string(""));
  const Feature34* f=find_feature34(id);
  if(!f) return "";
  int choice=cmd.value("choice",-1);
  int quality=std::clamp(cmd.value("quality",0),0,100);
  if(choice<0||choice>2) return respond(false,"Choisis une des trois options de l'activité",now).dump();
  int64_t day=now/86400;
  std::string dkey=fmt::format("{}:{}",id,day);
  int today=g.daily34.count(dkey)?g.daily34.at(dkey):0;
  if(today>=3) return respond(false,fmt::format("{} déjà fait 3 fois aujourd'hui : reviens demain",f->name),now).dump();
  if(g.food<f->food_cost) return respond(false,fmt::format("Il faut {} nourriture pour {}",f->food_cost,f->name),now).dump();
  g.food-=f->food_cost;
  bool right=choice==f->correct;
  int score=std::clamp(int(quality*0.7)+(right?30:8),0,100);
  bool win=score>=55;
  int lvl=1+count34(id)/5;
  int64_t gold=(win?180+score*3:60+score)*(100+lvl*5)/100;
  int64_t food=win?40+score/2:15;
  int gems=(win&&score>=85)?3:(win&&score>=70)?1:0;
  int orbs=(win&&std::string(f->cat)=="Pets")?2:0;
  int frags=(win&&score>=80)?2:0;
  g.gold+=gold; g.food+=food; g.gems+=gems; g.orbs+=orbs; g.universal_fragments+=frags;
  g.counts34[id]++; g.daily34[dkey]=today+1; g.total34++; if(win)g.wins34++;
  g.best34[id]=std::max(g.best34.count(id)?g.best34[id]:0,score);
  g.values34[id]=choice;
  gain_player_xp(win?30:12); pass30_add(win?10:4,now);
  std::string line=fmt::format("{} {} — score {}/100{}",win?"🌟":"🌿",f->name,score,
    right?" • bon choix":" • l'indice disait autre chose");
  g.journal34.push_back(line);
  if(g.journal34.size()>80) g.journal34.erase(g.journal34.begin(),g.journal34.end()-80);
  return respond(true,fmt::format("{} {} : score {}/100{} • +{} or, +{} nourriture{}{}{} • niveau {} ({}/3 aujourd'hui)",
    win?"🌟":"🌿",f->name,score,right?" (bon choix !)":" (l'indice guidait ailleurs)",
    gold,food,gems?fmt::format(", +{} gemmes",gems):std::string(""),
    orbs?fmt::format(", +{} orbes",orbs):std::string(""),
    frags?fmt::format(", +{} fragments universels",frags):std::string(""),
    1+count34(id)/5,today+1),now).dump();
}


// ---- Leaf of Legend 35.0 : Titans anime + mécanismes complétés ----
// IV/nature hérités affichés avant élevage, meubles plaçables, conditions
// d'évolution, sets de runes 2/4 + reroll, bannière ciblée spark/pitié,
// presets d'équipe, arbre de recherche à prérequis, garnison, saison de
// ligue, chaîne miner->fondre->forger->équiper, combat d'action esquive.
// Tout est original, simulé hors ligne, aucun asset copié.
static const char* kNatures35[]={"Brave","Calme","Féroce","Sage","Vif","Mystique","Royal","Sauvage"};
static const char* kRuneSets35[]={"Aucun set","Feuille vive (2)","Tempête (2)","Titan (4)","Cosmos (4)"};
static const char* kResearch35[]={"Logistique","Forge avancée","Runes majeures","Garnison d'élite","Alchimie royale","Citadelle céleste"};
static const char* kEvoCond35[]={"Nuit étoilée","Amitié max","Objet cristal","Victoire boss","Lieu sacré","Duo yin-yang"};
int count35(const std::string& id){ auto it=g.counts35.find(id); return it==g.counts35.end()?0:it->second; }
int genome_iv35(int parent,int stat,int seed){
  int base=8+((parent*37+stat*17+seed*13)%24);
  return std::clamp(base,0,31); }
void discover_species(const std::string& id); // défini plus bas
// 36.0 anti-farm 35 : quotas quotidiens persistés (daily35), refus avant paiement.
int daily35_count(const std::string& id,int64_t now){
  return map_get36(g.daily35,fmt::format("{}:{}",id,now/86400)); }
void daily35_bump(const std::string& id,int64_t now){
  g.daily35[fmt::format("{}:{}",id,now/86400)]=daily35_count(id,now)+1; }
// Espèce vedette déterministe existante (rareté >=3), même pour bannière/spark.
const Species* banner_species35(){
  std::vector<const Species*> pool;
  for(auto& sp:catalog()) if(sp.rarity>=3) pool.push_back(&sp);
  return pool.empty()?&catalog()[0]:pool[35%pool.size()]; }
Dragon* add_pet35(const Species* sp,int level,int stage){
  Dragon d; d.id=g.next_id++; d.species=sp->id; d.name=sp->name;
  d.level=level; d.stage=stage; d.habitat=-1;
  g.dragons.push_back(d); discover_species(sp->id);
  return &g.dragons.back(); }
int parent_iv35(bool is_a,int stat){
  int did=is_a?g.genome_dragon_a35:g.genome_dragon_b35;
  Dragon* d=find_dragon(did);
  if(d&&d->iv36[stat]>=0) return d->iv36[stat];
  int idx=is_a?g.genome_a35:g.genome_b35;
  return genome_iv35(idx,stat,is_a?1:2); }
std::string parent_nature35(bool is_a){
  int did=is_a?g.genome_dragon_a35:g.genome_dragon_b35;
  Dragon* d=find_dragon(did);
  if(d&&!d->nature36.empty()) return d->nature36;
  int idx=is_a?g.genome_a35:g.genome_b35;
  return kNatures35[((idx%8)+8)%8]; }
json modes35_json(int64_t now){
  json ivs=json::array();
  static const char* stats[]={"PV","Attaque","Défense","Vitesse","Magie","Chance"};
  for(int i=0;i<6;++i){
    int a=parent_iv35(true,i), b=parent_iv35(false,i);
    ivs.push_back({{"stat",stats[i]},{"parent_a",a},{"parent_b",b},
      {"child_min",std::min(a,b)},{"child_max",31},{"inherit_pct",55}});
  }
  json furn=json::array();
  for(auto& kv:g.furniture35) furn.push_back({{"cell",kv.first},{"item",kv.second}});
  json research=json::array();
  for(int i=0;i<6;++i){ int lvl=std::clamp(map_get36(g.research35,std::to_string(i)),0,10);
    research.push_back({{"id",i},{"name",kResearch35[i]},{"level",lvl},{"max_level",10},
      {"prereq",i==0?-1:i-1},{"cost_gold",(800+i*700)*(lvl+1)}}); }
  json journal=json::array();
  for(size_t i=g.journal35.size()>6?g.journal35.size()-6:0;i<g.journal35.size();++i) journal.push_back(g.journal35[i]);
  const Species* feat=banner_species35();
  return {{"total",g.total35},{"wins",g.wins35},
    {"genome",{{"parent_a",g.genome_a35},{"parent_b",g.genome_b35},
      {"dragon_a",g.genome_dragon_a35},{"dragon_b",g.genome_dragon_b35},
      {"nature_a",parent_nature35(true)},{"nature_b",parent_nature35(false)},
      {"nature_lock",g.nature_lock35},{"ivs",ivs}}},
    {"furniture",furn},{"comfort",comfort35_real()},
    {"evo_cond",g.evo_cond35},{"evo_cond_name",kEvoCond35[std::clamp(g.evo_cond35,0,5)]},
    {"rune_set",g.rune_set35},{"rune_set_name",kRuneSets35[std::clamp(g.rune_set35,0,4)]},
    {"rune_power",rune_pct35()},
    {"spark",g.spark35},{"spark_goal",30},{"pity",g.pity35},
    {"banner_species",feat->id},{"banner_species_name",feat->name},
    {"banner_featured_pct",8},{"banner_pity_goal",10},
    {"presets",int(g.presets35.size())},
    {"research",research},
    {"garrison",{{"avant",map_get36(g.garrison35,"avant")},
      {"ailes",map_get36(g.garrison35,"ailes")},
      {"arriere",map_get36(g.garrison35,"arriere")}}},
    {"season",g.season35},{"season_points",g.season_points35},
    {"production",{{"minerai",map_get36(g.prod35,"minerai")},
      {"lingots",map_get36(g.prod35,"lingots")},
      {"armes",map_get36(g.prod35,"armes")},
      {"equipes",map_get36(g.prod35,"equipes")}}},
    {"action_best",g.action_best35},{"action_wins",g.action_wins35},
    {"bonus",{{"kingdom",bonus35_kingdom()},{"rune_pct",rune_pct35()},
      {"research_total",research_total35()},{"garrison_total",garrison_total35()},
      {"equipes",equipes35()},{"comfort",comfort35_real()},{"war36",war_power36()},
      {"kingdom_power",kingdom_power()},{"defense_power",defense_power31()}}},
    {"quotas_today",{{"season_claim",daily35_count("season_claim",now)},
      {"production",daily35_count("production",now)},
      {"rune_set",daily35_count("rune_set",now)},
      {"rune_reroll",daily35_count("rune_reroll",now)},
      {"genome_hatch",daily35_count("genome_hatch",now)}}},
    {"journal",journal},
    {"note","35/36 : bonus branchés puissance/défense/combat, quotas anti-farm, bannière 8% moteur + pitié 10 + spark 30 = pet vedette réel, génome = vrai pet IV/nature stockés. Simulés hors ligne."}};
}
std::string feature35_command(const json& cmd,int64_t now){
  std::string id=cmd.value("id",std::string(""));
  int choice=cmd.value("choice",0);
  int quality=std::clamp(cmd.value("quality",50),0,100); // timing seulement
  auto done=[&](bool win,const std::string& msg){
    g.counts35[id]++; g.total35++; if(win)g.wins35++;
    g.journal35.push_back(msg);
    if(g.journal35.size()>80) g.journal35.erase(g.journal35.begin(),g.journal35.end()-80);
    // Anti-farm XP/passe : seuls les 3 premiers succès du jour par système comptent.
    if(daily35_count("xp:"+id,now)<3){ daily35_bump("xp:"+id,now);
      gain_player_xp(win?28:10); pass30_add(win?10:4,now); }
    return respond(true,msg,now).dump(); };
  auto quota_refuse=[&](const std::string& qid,int maxq,const std::string& label)->std::string{
    if(daily35_count(qid,now)>=maxq)
      return respond(false,fmt::format("{} : quota du jour atteint ({}/{}), reviens demain — rien payé",label,maxq,maxq),now).dump();
    return ""; };
  if(id=="genome_parents"){
    int da=cmd.value("dragon_a",cmd.value("a_id",-1));
    int db=cmd.value("dragon_b",cmd.value("b_id",-1));
    if(da>=0||db>=0){
      Dragon* A=find_dragon(da); Dragon* B=find_dragon(db);
      if(!A||!B) return respond(false,"Parents génome introuvables dans ta collection — rien changé",now).dump();
      if(da==db) return respond(false,"Choisis deux parents différents — rien changé",now).dump();
      g.genome_dragon_a35=da; g.genome_dragon_b35=db;
      g.genome_a35=std::abs(da)%64; g.genome_b35=std::abs(db)%64;
      return done(true,fmt::format("🧬 Parents réels {} ({}) × {} ({}) : IV/natures affichés avant élevage",
        A->name,parent_nature35(true),B->name,parent_nature35(false)));
    }
    g.genome_dragon_a35=-1; g.genome_dragon_b35=-1;
    g.genome_a35=std::clamp(cmd.value("a",0),0,63);
    g.genome_b35=std::clamp(cmd.value("b",20),0,63);
    return done(true,fmt::format("🧬 Parents titans choisis : IV et natures {} × {} affichés avant élevage",
      parent_nature35(true),parent_nature35(false))); }
  if(id=="genome_hatch"){
    std::string q=quota_refuse("genome_hatch",3,"Œuf génétique"); if(!q.empty()) return q;
    if(g.food<120) return respond(false,"Il faut 120 nourriture pour l'œuf génétique — rien payé",now).dump();
    Dragon* A=find_dragon(g.genome_dragon_a35);
    Dragon* B=find_dragon(g.genome_dragon_b35);
    const Species* sp=nullptr;
    if(A&&B) sp=find_species(rng_int(100)<50?A->species:B->species);
    if(!sp) sp=&catalog()[(size_t(g.genome_a35*64+g.genome_b35)*37+11)%catalog().size()];
    g.food-=120; daily35_bump("genome_hatch",now);
    std::array<int,6> iv; int perfect=0,total_iv=0;
    for(int i=0;i<6;++i){ int a=parent_iv35(true,i),b=parent_iv35(false,i);
      int inherited=rng_int(100)<55?std::max(a,b):std::min(a,b);
      iv[i]=std::clamp(inherited+rng_int(6)-2,0,31);
      if(iv[i]>=28)perfect++; total_iv+=iv[i]; }
    std::string nature=g.nature_lock35?parent_nature35(true):
      (rng_int(100)<50?parent_nature35(true):parent_nature35(false));
    Dragon* baby=add_pet35(sp,1,0);
    baby->iv36=iv; baby->nature36=nature;
    if(A&&B){ baby->parent_a=A->id; baby->parent_b=B->id;
      baby->generation=std::max(A->generation,B->generation)+1; }
    baby->inherited_traits.push_back("Nature "+nature);
    int baby_id=baby->id; std::string baby_name=baby->name;
    g.orbs+=2; g.hatched++;
    return done(true,fmt::format("🥚 {} ({}) rejoint ta collection ! IV total {}/186, {} IV excellents, nature {} stockée sur le pet, +2 orbes",
      baby_name,sp->name,total_iv,perfect,nature)); (void)baby_id; }
  if(id=="nature_lock"){ g.nature_lock35=g.nature_lock35?0:1;
    return done(true,g.nature_lock35?"🔒 Nature du parent A verrouillée pour l'héritage":"🔓 Verrou de nature retiré"); }
  if(id=="furniture_place"){
    int cell=std::clamp(cmd.value("cell",0),0,35);
    int item=std::clamp(choice,0,7);
    std::string key=std::to_string(cell);
    auto it=g.furniture35.find(key);
    if(it!=g.furniture35.end()&&it->second==item)
      return respond(false,"Ce meuble est déjà sur cette case — rien payé",now).dump();
    std::string q=quota_refuse("furniture_place",10,"Meubles"); if(!q.empty()) return q;
    bool occupied=it!=g.furniture35.end();
    if(!occupied&&g.gold<150) return respond(false,"Il faut 150 or pour poser un meuble — rien payé",now).dump();
    if(!occupied) g.gold-=150; // case pleine : déplacement/remplacement sans repayer
    daily35_bump("furniture_place",now);
    g.furniture35[key]=item; g.comfort35=comfort35_real();
    return done(true,fmt::format("🛋️ Meuble {} : confort {} ({} meubles, +{} défense/royaume){}",
      occupied?"déplacé sans repayer":"posé pour 150 or",g.comfort35,
      int(g.furniture35.size()),comfort35_real()/2,occupied?"":"")); }
  if(id=="furniture_clear"){
    if(g.furniture35.empty()) return respond(false,"Maison déjà vide — rien à ranger",now).dump();
    g.furniture35.clear(); g.comfort35=0;
    return done(true,"🧹 Maison rangée : tous les meubles retirés, aucun pet perdu"); }
  if(id=="evo_condition"){
    int cond=std::clamp(choice,0,5);
    static const int need_levels[]={4,8,14,22,32,44,58,75};
    Dragon* target=nullptr;
    int did=cmd.value("dragon_id",-1);
    if(did>=0){ target=find_dragon(did);
      if(!target) return respond(false,"Pet d'évolution introuvable — rien payé",now).dump();
      if(target->stage>=8) return respond(false,fmt::format("{} est déjà transcendant — rien payé",target->name),now).dump();
      if(target->level<need_levels[target->stage] && target->stage<1)
        return respond(false,fmt::format("Nourris {} jusqu'au niveau {} : il évoluera en mangeant, puis l'épreuve donnera son bonus (actuel {}) — rien payé",
          target->name,need_levels[target->stage],target->level),now).dump();
      apply_feed_evolution37(*target); // rattrapage ancienne save, voie unique
    } else {
      for(auto& d:g.dragons) if(d.stage>=1)
        if(!target||dragon_power(d)>dragon_power(*target)) target=&d;
      if(!target) return respond(false,"Aucun pet éligible : nourris un pet jusqu'au niveau 4, il évoluera en mangeant — rien payé, aucune récompense",now).dump();
    }
    if(quality<45) return respond(false,fmt::format("Timing {} /100 insuffisant pour « {} » (45 requis) — rien payé, réessaie le geste",quality,kEvoCond35[cond]),now).dump();
    // 37 voie unique : l'épreuve ne fait plus évoluer en parallèle.
    // Elle célèbre/bonus l'évolution déjà gagnée en nourrissant.
    g.evo_cond35=cond;
    std::string name=target->name; int old_stage=target->stage;
    g.evo16_species=target->species; g.evo16_stage=target->stage;
    bool bonus=quality>=70;
    if(bonus){ g.orbs+=3; g.universal_fragments+=6; }
    return done(true,fmt::format("🌟 Épreuve « {} » réussie pour {} (forme {}/9, évolution par nourriture)",
      kEvoCond35[cond],name,target->stage+1,
      bonus?" • bonus timing : +3 orbes, +6 fragments":" • pas de bonus timing (70 requis)")); }
  if(id=="rune_set"){
    int set=std::clamp(choice,0,4);
    if(set==g.rune_set35) return respond(false,fmt::format("Set « {} » déjà équipé — rien payé",kRuneSets35[set]),now).dump();
    std::string q=quota_refuse("rune_set",3,"Changements de set de runes"); if(!q.empty()) return q;
    if(g.gold<100) return respond(false,"Il faut 100 or pour changer de set de runes — rien payé",now).dump();
    g.gold-=100; daily35_bump("rune_set",now);
    int set_bonus=set==0?0:(set<=2?12:28);
    int extra=std::clamp(g.rune_power35-(g.rune_set35==0?0:(g.rune_set35<=2?12:28)),0,32);
    g.rune_set35=set; g.rune_power35=std::min(60,set_bonus+extra);
    return done(true,fmt::format("🔮 Set de runes équipé : {} (+{}% puissance pets en combat, royaume {})",
      kRuneSets35[set],rune_pct35(),kingdom_power())); }
  if(id=="rune_reroll"){
    if(g.rune_set35==0) return respond(false,"Équipe d'abord un set de runes avant le reroll — rien payé",now).dump();
    if(rune_pct35()>=60) return respond(false,"Puissance runes déjà au maximum (60%) — rien payé",now).dump();
    std::string q=quota_refuse("rune_reroll",3,"Rerolls de rune"); if(!q.empty()) return q;
    if(g.gems<3) return respond(false,"Il faut 3 gemmes pour relancer les sous-stats de rune — rien payé",now).dump();
    g.gems-=3; daily35_bump("rune_reroll",now);
    int bonus=2+rng_int(7)+(quality>=80?1:0); // tirage moteur, timing = +1 max
    g.rune_power35=std::min(60,g.rune_power35+bonus);
    return done(true,fmt::format("🎲 Reroll moteur : +{}% (puissance runes {}%, timing {} /100)",
      bonus,rune_pct35(),quality)); }
  if(id=="banner_pull"){
    if(g.gems<12) return respond(false,"Il faut 12 gemmes pour la bannière ciblée — rien payé",now).dump();
    g.gems-=12; g.spark35++; g.pity35++;
    bool featured=g.pity35>=10||rng_int(100)<8; // taux affiché = tirage moteur
    const Species* feat=banner_species35();
    std::string pet_msg;
    if(featured){ g.pity35=0; Dragon* pet=add_pet35(feat,5,1);
      pet->earned_titles.push_back("vedette"); pet_msg=pet->name;
      g.orbs+=10; g.universal_fragments+=20; }
    else { g.orbs+=2; g.universal_fragments+=4; }
    return done(featured,fmt::format("{} Bannière ciblée (vedette 8%, pitié 10) : spark {}/30, pitié {}/10{}",
      featured?"🌟":"✨",g.spark35,g.pity35,
      featured?fmt::format(" • {} rejoint ta collection ! (+10 orbes, +20 fragments)",pet_msg)
              :" • +2 orbes, +4 fragments")); }
  if(id=="banner_spark"){
    if(g.spark35<30) return respond(false,fmt::format("Spark {}/30 : continue la bannière ciblée — rien échangé",g.spark35),now).dump();
    g.spark35-=30; const Species* feat=banner_species35();
    Dragon* pet=add_pet35(feat,5,1); pet->earned_titles.push_back("vedette");
    std::string pet_name=pet->name;
    g.orbs+=25; g.universal_fragments+=50;
    return done(true,fmt::format("👑 Spark échangé : {} rejoint ta collection, +25 orbes, +50 fragments",pet_name)); }
  if(id=="preset_save"){
    std::array<int,6> ids=g.formation_dragons;
    if(cmd.contains("ids")&&cmd["ids"].is_array()){
      if(cmd["ids"].size()>6) return respond(false,"Preset : 6 pets maximum — rien sauvegardé",now).dump();
      ids.fill(-1); std::vector<int> seen;
      for(size_t i=0;i<cmd["ids"].size();++i){
        if(!cmd["ids"][i].is_number_integer()) return respond(false,"Preset : identifiant invalide — rien sauvegardé",now).dump();
        int pid=cmd["ids"][i].get<int>(); ids[i]=pid;
        if(pid>=0){ if(!find_dragon(pid)) return respond(false,fmt::format("Preset : pet {} introuvable — rien sauvegardé",pid),now).dump();
          if(std::find(seen.begin(),seen.end(),pid)!=seen.end()) return respond(false,"Preset : pet en double — rien sauvegardé",now).dump();
          seen.push_back(pid); } }
    } else {
      std::vector<int> seen;
      for(int pid:ids) if(pid>=0){
        if(!find_dragon(pid)) return respond(false,fmt::format("Formation actuelle : pet {} introuvable — preset non sauvegardé",pid),now).dump();
        if(std::find(seen.begin(),seen.end(),pid)!=seen.end()) return respond(false,"Formation actuelle : pet en double — preset non sauvegardé",now).dump();
        seen.push_back(pid); }
    }
    std::string cur; for(int i=0;i<6;++i){ if(i)cur+=","; cur+=std::to_string(ids[i]); }
    int slot=std::clamp(choice,0,2);
    while(int(g.presets35.size())<=slot) g.presets35.push_back("");
    g.presets35[slot]=cur;
    return done(true,fmt::format("💾 Preset d'équipe {} sauvegardé (pets validés)",slot+1)); }
  if(id=="preset_load"){
    int slot=std::clamp(choice,0,2);
    if(slot>=int(g.presets35.size())||g.presets35[slot].empty())
      return respond(false,fmt::format("Preset {} vide : sauvegarde-le d'abord",slot+1),now).dump();
    std::array<int,6> ids; ids.fill(-1);
    std::stringstream ss(g.presets35[slot]); std::string tok; int i=0;
    std::vector<int> seen;
    while(std::getline(ss,tok,',')&&i<6){
      int pid; try{ pid=std::stoi(tok); }catch(...){
        return respond(false,"Preset corrompu (identifiant illisible) — formation inchangée",now).dump(); }
      if(pid>=0){ if(!find_dragon(pid))
          return respond(false,fmt::format("Preset : pet {} n'existe plus — formation inchangée",pid),now).dump();
        if(std::find(seen.begin(),seen.end(),pid)!=seen.end())
          return respond(false,"Preset : pet en double — formation inchangée",now).dump();
        seen.push_back(pid); }
      ids[i++]=pid; }
    g.formation_dragons=ids; // atomique : seulement après validation complète
    return done(true,fmt::format("⚔️ Preset d'équipe {} chargé ({} pets validés)",slot+1,int(seen.size()))); }
  if(id=="research"){
    int node=std::clamp(choice,0,5);
    int lvl=std::clamp(map_get36(g.research35,std::to_string(node)),0,10);
    if(lvl>=10) return respond(false,fmt::format("« {} » déjà au niveau maximum (10) — rien payé",kResearch35[node]),now).dump();
    if(node>0&&map_get36(g.research35,std::to_string(node-1))<1)
      return respond(false,fmt::format("Prérequis manquant : recherche d'abord « {} » — rien payé",kResearch35[node-1]),now).dump();
    int64_t cost=int64_t(800+node*700)*(lvl+1);
    if(g.gold<cost) return respond(false,fmt::format("Il faut {} or pour « {} » — rien payé",cost,kResearch35[node]),now).dump();
    g.gold-=cost; g.research35[std::to_string(node)]=lvl+1;
    return done(true,fmt::format("🔬 Recherche « {} » niveau {}/10 : royaume {}, défense {}",
      kResearch35[node],lvl+1,kingdom_power(),defense_power31())); }
  if(id=="garrison"){
    static const char* roles[]={"avant","ailes","arriere"};
    std::string role=roles[std::clamp(choice,0,2)];
    int cur=std::clamp(map_get36(g.garrison35,role),0,100);
    if(cur>=100) return respond(false,fmt::format("Garnison {} pleine (100) — rien payé",role),now).dump();
    int cost=60+(cur/5)*10;
    if(g.food<cost) return respond(false,fmt::format("Il faut {} nourriture pour entraîner la garnison — rien payé",cost),now).dump();
    g.food-=cost; g.garrison35[role]=std::min(100,cur+5);
    return done(true,fmt::format("🛡️ Garnison {} : {} défenseurs, défense du royaume {}",
      role,g.garrison35[role],defense_power31())); }
  if(id=="season_claim"){
    std::string q=quota_refuse("season_claim",1,"Récompense de saison"); if(!q.empty()) return q;
    if(g.season_start35<0) g.season_start35=now;
    daily35_bump("season_claim",now);
    int pts=20+quality/4; g.season_points35+=pts;
    int64_t gold=200+pts*4; g.gold+=gold; g.gems+=2;
    return done(true,fmt::format("🏆 Saison de ligue {} : +{} points (total {}), +{} or, +2 gemmes (1 fois/jour)",
      g.season35+1,pts,g.season_points35,gold)); }
  if(id=="season_reset"){
    if(g.season_start35<0||now-g.season_start35<28*86400)
      return respond(false,"La saison dure 28 jours avant réinitialisation des ligues — rien changé",now).dump();
    int reward=5+std::min(20,g.season_points35/100); g.gems+=reward;
    g.season35++; g.season_points35=0; g.season_start35=now;
    return done(true,fmt::format("🌅 Nouvelle saison {} : récompense de fin +{} gemmes, ligues réinitialisées",g.season35+1,reward)); }
  if(id=="production"){
    int step=std::clamp(choice,0,3);
    std::string q=quota_refuse("production_step"+std::to_string(step),3,"Production"); if(!q.empty()) return q;
    if(step==0){
      if(g.food<30) return respond(false,"Il faut 30 nourriture pour faire travailler la mine — rien payé",now).dump();
      g.food-=30; daily35_bump("production_step0",now); daily35_bump("production",now);
      g.prod35["minerai"]+=6;
      return done(true,fmt::format("⛏️ Mine : +6 minerai (stock {}, 3 fois/jour max)",g.prod35["minerai"])); }
    if(step==1){ if(map_get36(g.prod35,"minerai")<3) return respond(false,"Il faut 3 minerai à fondre — rien consommé",now).dump();
      daily35_bump("production_step1",now); daily35_bump("production",now);
      g.prod35["minerai"]-=3; g.prod35["lingots"]+=2;
      return done(true,fmt::format("🔥 Fonte : +2 lingots (stock {})",g.prod35["lingots"])); }
    if(step==2){ if(map_get36(g.prod35,"lingots")<2) return respond(false,"Il faut 2 lingots à forger — rien consommé",now).dump();
      daily35_bump("production_step2",now); daily35_bump("production",now);
      g.prod35["lingots"]-=2; g.prod35["armes"]+=1;
      return done(true,fmt::format("🔨 Forge : +1 arme légendaire (stock {})",g.prod35["armes"])); }
    if(equipes35()>=20) return respond(false,"Équipements au maximum (20) — arme non consommée",now).dump();
    if(map_get36(g.prod35,"armes")<1) return respond(false,"Forge d'abord une arme à équiper — rien consommé",now).dump();
    daily35_bump("production_step3",now); daily35_bump("production",now);
    g.prod35["armes"]-=1; g.prod35["equipes"]+=1;
    g.rune_power35=std::min(60,g.rune_power35+2);
    return done(true,fmt::format("⚔️ Arme équipée : {} équipements, royaume {}, runes {}%",
      g.prod35["equipes"],kingdom_power(),rune_pct35())); }
  if(id=="action_result"){
    std::string q=quota_refuse("action_result",3,"Combat d'action récompensé"); if(!q.empty()) return q;
    daily35_bump("action_result",now);
    int score=std::clamp(cmd.value("score",0),0,10000);
    bool win=cmd.value("win",0)!=0&&score>=500;
    int dodges=std::clamp(cmd.value("dodges",0),0,99);
    g.action_best35=std::max(g.action_best35,score);
    if(win)g.action_wins35++;
    int64_t gold=150+score/10+dodges*15; g.gold+=gold; g.food+=60;
    if(win){ g.gems+=3; g.universal_fragments+=8; }
    return done(win,fmt::format("{} Combat d'action {} : score {}, {} esquives, +{} or, +60 nourriture{} (3 récompenses/jour)",
      win?"🌟":"🌿",win?"gagné":"terminé sans victoire validée",score,dodges,gold,
      win?", +3 gemmes, +8 fragments":"")); }
  if(id=="duo_trial"){
    if(g.food<100) return respond(false,"Il faut 100 nourriture pour l'épreuve du duo yin-yang — rien payé",now).dump();
    g.food-=100; bool win=quality>=50;
    if(win){ g.orbs+=6; g.universal_fragments+=12; }
    return done(win,fmt::format("{} Duo Soleil×Lune yin-yang {}{}",
      win?"☯️":"🌿",win?"en harmonie":"à réaccorder",
      win?" : +6 orbes, +12 fragments":" : aucune récompense, réessaie le timing")); }
  return "";
}

// ---- Leaf of Legend 36.0 : 48 systèmes jouables (6 catégories) ----
// Inspirés des mécaniques génériques des jeux de Pierre (guerre de base,
// héros, guilde, campagne, collection) : noms/assets originaux, adversaires
// simulés hors ligne, choix éclairé + timing, refus avant paiement,
// quota 3/jour/système, effets réels branchés (guerre36 -> royaume/défense).
struct Feature36{const char* id;const char* name;const char* cat;const char* desc;
  const char* clue;const char* opt0;const char* opt1;const char* opt2;int correct;
  int food_cost;int gold_cost;int sprite_kind;int sprite;};
constexpr std::array<Feature36,48> kFeatures36={{
 {"siege36","Raid du territoire ennemi","Guerre","Entre dans la base dense simulée : butin selon la destruction, étoiles selon le bâtiment principal et le pourcentage détruit.","La porte en bois cède avant la pierre.","Porte en bois","Tour de pierre","Toit doré",0,50,100,1,7},
 {"eclaireur36","Éclaireur de raid","Guerre","Repère le butin et les pièges d'un royaume simulé avant l'attaque.","Les traces fraîches mènent au coffre.","Suivre les traces","Foncer tête baissée","Dormir au camp",0,30,0,0,4},
 {"vagues36","Défense de base dense","Guerre","Murs, tours et garnison de ta base dense face aux vagues simulées qui arrivent par l'est.","L'ennemi vient de l'est, protège ce côté.","Gardes à l'est","Gardes à l'ouest","Aucun garde",0,40,80,1,0},
 {"artillerie36","Artillerie de feuilles","Guerre","Règle l'angle de la catapulte sur la tour simulée.","Viser la base fragilise toute la tour.","Sommet","Base","Ciel",1,40,120,1,7},
 {"pieges36","Atelier de pièges","Guerre","Pose pièges ressort et mines sur le chemin des attaquants simulés.","Le chemin étroit force l'ennemi à passer là.","Chemin étroit","Plaine ouverte","Lac profond",0,20,150,2,5},
 {"escouade36","Déploiement de cartes","Guerre","Déploie tes pets depuis leurs cartes sur le territoire ennemi simulé, au bon endroit.","Déployer près des tours les fait tomber avant les murs.","Près des tours","Loin de tout","Sur les pièges",0,60,0,0,2},
 {"banniere36","Jauge de compétence héros","Guerre","Charge la jauge du héros en frappant, puis libère sa compétence de zone simulée.","La jauge pleine au milieu des défenseurs fait le plus de dégâts.","Jauge pleine au centre","Jauge vide","Compétence sur le vide",0,0,100,2,3},
 {"revanche36","Revanche ciblée","Guerre","Reprends ton butin à l'attaquant simulé par le flanc faible.","Son flanc sud est sans tour.","Flanc sud","Porte principale","Attendre demain",0,50,0,0,9},
 {"entrainement36","Entraînement du héros","Héros","Séance d'entraînement du héros avec ton meilleur pet.","Régularité plutôt que force brute.","Séance régulière","Séance géante unique","Sieste",0,60,0,0,1},
 {"talent36","Talent caché","Héros","Révèle le talent caché d'un pet par un exercice adapté.","Observer avant de pousser.","Observer puis guider","Forcer","Ignorer",0,40,100,0,8},
 {"artefact36","Artefact du héros","Héros","Charge l'artefact du héros à la source de lumière.","La lumière du matin charge le cristal.","Aube","Minuit","Pluie",0,0,150,2,7},
 {"monture36","Monture ailée","Héros","Apprivoise la monture qui portera ton héros en exploration.","La patience et les fruits doux gagnent sa confiance.","Fruits doux","Corde serrée","Course forcée",0,50,0,0,15},
 {"serment36","Serment du gardien","Héros","Prête serment devant l'arbre gardien pour un lien renforcé.","Un serment simple tenu chaque jour.","Promesse quotidienne","Promesse impossible","Aucune promesse",0,0,0,1,2},
 {"duel36","Duel d'honneur","Héros","Duel simulé contre un héros voisin, sans perte de pet.","Lire l'adversaire avant de frapper.","Observer puis frapper","Frapper au hasard","Fuir",0,50,50,0,6},
 {"forgeheros36","Forge du héros","Héros","Améliore l'équipement du héros à la forge du royaume.","Un métal chauffé lentement est plus solide.","Chauffe lente","Chauffe éclair","Métal froid",0,0,200,1,3},
 {"aura36","Aura de chef","Héros","Développe l'aura qui motive toute l'équipe en combat.","Protéger les plus faibles inspire l'équipe.","Protéger les faibles","Crier fort","Se cacher",0,30,0,0,12},
 {"murs36","Murs, tours et portes","Base","Base dense manipulable : renforce murs, tours et portes contre les raids simulés, ressources protégées.","La porte est toujours le point faible.","Renforcer la porte","Peindre les murs","Ouvrir tout",0,0,180,1,0},
 {"ferme36","Ferme royale","Base","Optimise les récoltes de nourriture du royaume.","Récolter à maturité donne le plus.","À maturité","Trop tôt","Trop tard",0,0,80,1,5},
 {"mine36","Mine du royaume","Base","Creuse le filon de minerai pour la chaîne de production.","Le filon brillant est le plus riche.","Filon brillant","Roche vide","Sable",0,40,0,1,11},
 {"entrepot36","Entrepôts protégés","Base","Protège or et nourriture dans les entrepôts fortifiés.","Répartir les stocks limite les pertes.","Stocks répartis","Tout au même endroit","Dehors",0,0,150,1,11},
 {"ouvriers36","Ouvriers du royaume","Base","Planifie les chantiers pour ne jamais laisser un ouvrier inactif.","Un chantier fini en libère un autre.","Enchaîner les chantiers","Tout commencer","Rien lancer",0,30,100,1,14},
 {"habitats36","Habitats confortables","Base","Améliore le confort des habitats pour des pets heureux.","Chaque élément aime son décor.","Décor élémentaire","Décor unique","Pas de décor",0,50,100,1,4},
 {"marche36","Marché du royaume","Base","Vends le surplus au meilleur prix du jour simulé.","Vendre quand la demande monte.","Demande haute","Demande basse","Jamais vendre",0,0,0,1,8},
 {"energie36","Énergie du royaume","Base","Relie moulins et sources pour alimenter les ateliers.","Le vent et l'eau se complètent.","Vent + eau","Vent seul","Rien",0,20,120,1,14},
 {"quete36","Quête de guilde","Guilde","Accomplis la quête commune de ta guilde simulée.","Partager l'effort finit plus vite.","Effort partagé","Solo égoïste","Abandonner",0,50,0,0,13},
 {"don36","Don au coffre","Guilde","Verse au coffre de guilde pour les projets communs.","Les petits dons réguliers construisent grand.","Don régulier","Tout d'un coup","Jamais",0,0,150,2,11},
 {"bossguilde36","Boss de guilde","Guilde","Boss colossal de guilde simulé : dégâts comptés, récompense selon ta part.","Viser ensemble le même point faible.","Point faible commun","Chacun son coin","Regarder",0,80,0,0,10},
 {"guerre36","Guerre de guildes","Guilde","Prépare l'attaque coordonnée contre la guilde simulée rivale.","Coordonner les heures d'attaque.","Attaque coordonnée","Attaque désordre","Dormir",0,60,100,0,9},
 {"entraide36","Entraide de guilde","Guilde","Envoie des troupes d'aide à un allié simulé attaqué.","Aider vite sauve sa base.","Aide immédiate","Aide demain","Refuser",0,40,0,0,3},
 {"conseil36","Conseil de guilde","Guilde","Vote la stratégie de la semaine avec les membres simulés.","Écouter avant de décider.","Écouter puis voter","Imposer","Ignorer",0,0,0,2,1},
 {"banquet36","Banquet de guilde","Guilde","Organise le banquet qui soude la guilde simulée.","Un repas partagé crée des liens.","Repas partagé","Chacun chez soi","Pas de repas",0,70,50,1,13},
 {"banniereg36","Bannière de guilde","Guilde","Améliore la bannière que tous les membres simulés portent.","Un symbole simple se reconnaît de loin.","Symbole simple","Symbole confus","Pas de symbole",0,0,120,2,3},
 {"chapitre36","Chapitre d'aventure","Campagne","Avance dans le chapitre en choisissant la route sûre.","La route éclairée évite les embuscades.","Route éclairée","Raccourci sombre","Retour",0,50,0,0,4},
 {"donjon36","Donjons en étages","Campagne","Donjons simulés en étages : héros déployés depuis leurs cartes, compétences à jauge, butin croissant.","Garder une potion pour le gardien.","Potion pour le gardien","Tout boire tôt","Jeter les potions",0,60,0,0,10},
 {"tour36","Tour sans fin","Campagne","Monte la tour étage par étage contre des gardiens simulés.","Le repos entre étages conserve l'équipe.","Repos régulier","Foncer sans pause","Redescendre",0,50,50,1,7},
 {"expedition36","Expédition lointaine","Campagne","Envoie une expédition vers l'île lointaine simulée.","Préparer vivres et carte avant de partir.","Vivres + carte","Partir sans rien","Nager",0,70,0,0,8},
 {"boss36","Boss de campagne","Campagne","Affronte le gardien du chapitre, faiblesse élémentaire visible.","Son élément craint le tien bien choisi.","Contre-élément","Même élément","Hasard",0,80,0,0,6},
 {"tresor36","Chasse au trésor","Campagne","Suis la carte au trésor avec les indices du terrain.","La croix est près du vieil arbre.","Vieil arbre","Milieu du lac","Sommet nu",0,40,0,2,5},
 {"escorte36","Escorte de caravane","Campagne","Protège la caravane simulée sur la route des îles.","Les gardes à l'arrière stoppent les embuscades.","Gardes arrière","Gardes devant seuls","Aucun garde",0,60,80,0,9},
 {"survie36","Arène des héros","Campagne","Arène simulée : héros et pets déployés depuis leurs cartes, étoiles et butin à la clé.","Soigner entre les vagues prolonge la tenue.","Soin entre vagues","Attaque seule","Fuir vague 1",0,60,0,0,2},
 {"index36","Index des espèces","Collection","Complète l'index en étudiant une espèce inconnue.","Observer l'habitat révèle l'espèce.","Observer l'habitat","Deviner","Ignorer",0,20,0,2,15},
 {"fragments36","Fragments de race","Collection","Assemble les fragments d'une race peu connue.","Les fragments d'une même race s'assemblent.","Même race","Mélanger tout","Jeter",0,0,100,2,7},
 {"shiny36","Chasse chromatique","Collection","Cherche la variante chromatique dans l'habitat simulé.","Les reflets rares brillent à l'aube.","Chercher à l'aube","Chercher la nuit noire","Ne pas chercher",0,50,0,0,12},
 {"oeuf36","Œuf mystère","Collection","Choisis l'œuf mystère dont les motifs promettent le plus.","Les motifs dorés annoncent une rareté.","Motifs dorés","Motifs ternes","Coquille cassée",0,0,150,2,14},
 {"evolution36","Arbre d'évolutions","Collection","Étudie l'arbre d'évolutions mystère d'un pet.","Nourriture et niveau révèlent la forme.","Nourrir et monter","Fragments seuls","Attendre sans rien",0,60,0,0,1},
 {"trade36","Échange équitable","Collection","Propose un échange équitable à un dresseur simulé.","La valeur des titres compte dans l'échange.","Compter les titres","Ignorer la valeur","Tout donner",0,0,0,0,13},
 {"album36","Album de collection","Collection","Range tes plus beaux pets dans l'album du royaume.","Un thème cohérent rend l'album précieux.","Thème cohérent","Désordre total","Album vide",0,10,50,2,2},
 {"genetique36","Génétique et natures","Collection","Étudie IV et natures avant la prochaine reproduction.","Les meilleurs IV des parents se transmettent souvent.","Choisir les parents IV","Hasard total","Ignorer les natures",0,40,80,0,11},
}};
const Feature36* find_feature36(const std::string& id){
  for(auto& f:kFeatures36) if(id==f.id) return &f; return nullptr; }
int count36(const std::string& id){ return map_get36(g.counts36,id); }
json modes36_json(int64_t now){
  json entries=json::array(); int64_t day=now/86400;
  for(auto& f:kFeatures36){
    int cnt=count36(f.id);
    int today=map_get36(g.daily36,fmt::format("{}:{}",f.id,day));
    entries.push_back({{"id",f.id},{"name",f.name},{"cat",f.cat},{"desc",f.desc},
      {"clue",f.clue},{"options",json::array({f.opt0,f.opt1,f.opt2})},
      {"correct",f.correct},{"food_cost",f.food_cost},{"gold_cost",f.gold_cost},
      {"sprite_kind",f.sprite_kind},{"sprite",f.sprite},
      {"count",cnt},{"level",1+cnt/5},{"best",map_get36(g.best36,f.id)},
      {"today",today},{"today_max",3},
      {"status",today>=3?"Fait 3 fois aujourd'hui, reviens demain":
        fmt::format("Niveau {} • fait {} fois • {}/3 aujourd'hui",1+cnt/5,cnt,today)}});
  }
  json journal=json::array();
  for(size_t i=g.journal36.size()>6?g.journal36.size()-6:0;i<g.journal36.size();++i)
    journal.push_back(g.journal36[i]);
  return {{"entries",entries},{"total",int(kFeatures36.size())},
    {"plays",g.total36},{"wins",g.wins36},{"journal",journal},
    {"war_power",war_power36()},{"kingdom_power",kingdom_power()},
    {"defense_power",defense_power31()},
    {"categories",json::array({"Guerre","Héros","Base","Guilde","Campagne","Collection"})},
    {"note","36.0 : 48 systèmes Guerre/Héros/Base/Guilde/Campagne/Collection, choix + timing, effets réels (guerre36 branchée royaume/défense/raid), simulés hors ligne, aucun asset copié."}};
}
std::string feature36_command(const json& cmd,int64_t now){
  std::string id=cmd.value("id",std::string(""));
  const Feature36* f=find_feature36(id);
  if(!f) return "";
  int choice=cmd.value("choice",-1);
  int quality=std::clamp(cmd.value("quality",0),0,100); // timing seulement
  if(choice<0||choice>2) return respond(false,"Choisis une des trois options du système",now).dump();
  int64_t day=now/86400;
  std::string dkey=fmt::format("{}:{}",id,day);
  int today=map_get36(g.daily36,dkey);
  if(today>=3) return respond(false,fmt::format("{} déjà fait 3 fois aujourd'hui : reviens demain (rien payé)",f->name),now).dump();
  if(g.food<f->food_cost) return respond(false,fmt::format("Il faut {} nourriture pour {} (rien payé)",f->food_cost,f->name),now).dump();
  if(g.gold<f->gold_cost) return respond(false,fmt::format("Il faut {} or pour {} (rien payé)",f->gold_cost,f->name),now).dump();
  g.food-=f->food_cost; g.gold-=f->gold_cost;
  bool right=choice==f->correct;
  int score=std::clamp(int(quality*0.7)+(right?30:8),0,100);
  bool win=score>=55;
  int lvl=1+count36(id)/5;
  int64_t gold=(win?160+score*3:50+score)*(100+lvl*5)/100;
  int64_t food=win?35+score/2:12;
  int gems=(win&&score>=85)?2:0;
  int orbs=0, frags=(win&&score>=80)?2:0;
  std::string effect;
  std::string cat=f->cat;
  if(cat=="Guerre"){
    int gain=win?8+score/10:3;
    int before=war_power36(); g.war36=std::min(600,g.war36+gain);
    g.war_attack_points+=win?25:8; if(win)g.trophies+=4;
    effect=fmt::format("puissance de guerre {} -> {} (royaume {}, défense {})",
      before,war_power36(),kingdom_power(),defense_power31());
  } else if(cat=="Héros"){
    orbs=win?3:1;
    Dragon* best=nullptr; for(auto& d:g.dragons) if(!best||d.companion) best=&d;
    if(best){ best->xp+=win?40:15; best->bond=std::min(100,best->bond+(win?3:1));
      effect=fmt::format("{} +{} XP pet, lien {}/100, +{} orbes",best->name,win?40:15,best->bond,orbs); }
    else effect=fmt::format("+{} orbes",orbs);
  } else if(cat=="Base"){
    g.wood+=win?30:10; g.stone+=win?20:6; g.tools+=win?3:1;
    if(win)g.prod35["minerai"]+=2;
    int before=war_power36(); g.war36=std::min(600,g.war36+(win?4:1));
    effect=fmt::format("+{} bois, +{} pierre, +{} outils{} • défense de base {} -> {} (défense totale {})",
      win?30:10,win?20:6,win?3:1,win?", +2 minerai (production)":"",
      before,war_power36(),defense_power31());
  } else if(cat=="Guilde"){
    int gx=win?45:15; g.guild_xp+=gx; g.guild16_coffers+=win?60:20;
    g.guild_boss_hp=std::max(0,g.guild_boss_hp-(win?150+score*2:40));
    if(g.guild_boss_hp==0){ g.guild_boss_hp=5000+g.guild_level*1000; g.gems+=2; }
    if(g.guild_xp>=g.guild_level*200){ g.guild_xp-=g.guild_level*200; g.guild_level++; }
    frags+=win?3:1;
    effect=fmt::format("guilde simulée +{} XP (niveau {}), coffre +{}",gx,g.guild_level,win?60:20);
  } else if(cat=="Campagne"){
    int dmg=win?200+score*4:60; g.boss_damage33+=dmg; frags+=win?4:1;
    if(win){ g.arena_points+=10; g.raid_stars=std::min(999,g.raid_stars+1); }
    effect=fmt::format("campagne/donjons/arène +{} dégâts de boss annuel, +{} fragments{}",dmg,frags,win?", +10 points d'arène, +1 étoile de raid":"");
  } else { // Collection
    orbs=win?2:0; frags+=win?5:2;
    const Species& sp=catalog()[(count36(id)*131+int(id.size())*17)%int(catalog().size())];
    g.species_fragments[sp.id]+=win?5:2;
    effect=fmt::format("+{} fragments {}, +{} fragments universels{}",win?5:2,sp.name,frags,
      orbs?fmt::format(", +{} orbes",orbs):std::string(""));
  }
  g.gold+=gold; g.food+=food; g.gems+=gems; g.orbs+=orbs;
  g.universal_fragments+=frags;
  g.counts36[id]++; g.daily36[dkey]=today+1; g.total36++; if(win)g.wins36++;
  g.best36[id]=std::max(map_get36(g.best36,id),score);
  g.values36[id]=choice;
  gain_player_xp(win?32:12); pass30_add(win?12:5,now);
  std::string line=fmt::format("{} {} [{}] — score {}/100{} • {}",
    win?"🌟":"🌿",f->name,cat,score,right?" • bon choix":" • l'indice disait autre chose",effect);
  g.journal36.push_back(line);
  if(g.journal36.size()>80) g.journal36.erase(g.journal36.begin(),g.journal36.end()-80);
  return respond(true,fmt::format("{} {} : score {}/100{} • +{} or, +{} nourriture{} • {} • niveau {} ({}/3 aujourd'hui)",
    win?"🌟":"🌿",f->name,score,right?" (bon choix !)":" (l'indice guidait ailleurs)",
    gold,food,gems?fmt::format(", +{} gemmes",gems):std::string(""),effect,
    1+count36(id)/5,today+1),now).dump();
}


json modes14_json(int64_t now){
  json modes=json::array();
  for(auto& m:kModes14){int lvl=mode_level(m.id);
    modes.push_back({{"id",m.id},{"name",m.name},{"desc",m.desc},{"level",lvl},
      {"wins",g.mode_wins.count(m.id)?g.mode_wins.at(m.id):0},
      {"req_power",m.req_power+lvl*35},
      {"win_chance_pct",std::clamp(55+(idle_power14()-(m.req_power+lvl*35))/16,5,97)},
      {"cost_food",15+lvl*4}});}
  int qi=quiz30_index(now); // 30.0 : 24 questions en rotation
  return {{"modes",modes},{"plays",g.mode_plays},
    {"quiz_question",kQuiz30[qi].q},
    {"quiz_choices",json::array({kQuiz30[qi].c[0],kQuiz30[qi].c[1],kQuiz30[qi].c[2]})},
    {"quiz_streak",g.quiz30_streak},{"quiz_best_streak",g.quiz30_best_streak},
    {"fish_caught",g.mode_extra.count("poissons")?g.mode_extra.at("poissons"):0},
    {"fish_record_cm",g.mode_extra.count("poisson_record")?g.mode_extra.at("poisson_record"):0},
    {"recipes",g.mode_extra.count("recettes")?g.mode_extra.at("recettes"):0},
    {"note","Modes originaux inspirés de tes jeux, intégrés au royaume : aucun asset ni nom copié, adversaires simulés hors ligne."}};
}

// ---- Leaf of Legend 32.0 : catalogue des jeux jouables visibles ----
// Chaque entrée est une vraie boucle manipulée au doigt dans Play32.java
// (placement, timing, choix, fusion, récolte...), jamais un bouton chance.
// Mécaniques inspirées des familles de jeux envoyées par Pierre depuis le
// 29 décembre ; aucun asset, nom ni musique copié, adversaires simulés.
struct Play32Info{const char* id;const char* name;const char* cat;const char* desc;int base_gold;};
constexpr std::array<Play32Info,30> kPlay32={{
 {"td32","🏹 Tower Defense cartes","Défense","Place tes tours sur le chemin, vagues visibles, sorts manuels, boss.",220},
 {"arene32","🃏 Arène cartes","Défense","Voies, ponts, élixir, couronnes, trophées, coffres et ligues.",200},
 {"campagne32","⭐ Campagne idle","Combat","Tes pets attaquent, tu déclenches compétences et ultimes par stage.",180},
 {"boss32","👹 Boss en vagues","Combat","Boss énorme, adds en vagues, compétences à cooldown, dégâts classés.",240},
 {"capture32","🎯 Monde capture","Monde","Approche le pet sauvage, affaiblis-le, capture au timing.",160},
 {"village_social32","🏡 Village social","Monde","Visite les maisons, likes, livre d'or, cadeaux et demandes.",140},
 {"village_vivant32","🏙️ Village vivant","Monde","Métiers, collecte, bonheur et demandes des habitants.",150},
 {"mmo32","🌍 Monde MMO simulé","Monde","Déplacement, quête PNJ, portail, monture et chat simulé.",170},
 {"guilde32","🛡️ Guilde & guerre","Combat","Carte des bases, scout, contribution et attaque de clan.",190},
 {"cuisine32","🍳 Cuisine royale","Mini-jeux","Reproduis la recette dans l'ordre, avant la fin du minuteur.",130},
 {"mine32","⛏️ Mine de cristal","Mini-jeux","Creuse la grille : cristaux, fragments et pièges cachés.",150},
 {"labyrinthe32","🌀 Labyrinthe du trésor","Mini-jeux","Déplace-toi case par case, clés, pièges et coffre final.",160},
 {"expedition32","🗺️ Expédition","Mini-jeux","Choisis ta route sur la carte, événements et provisions.",170},
 {"roguelike32","🎲 Donjon roguelike","Combat","3 salles au choix par étage, reliques empilables, boss final.",220},
 {"peche32","🎣 Pêche au timing","Mini-jeux","Lance au bon moment dans la zone dorée, collection de poissons.",120},
 {"quiz32","🌍 Quiz du monde","Mini-jeux","Questions, série de bonnes réponses et record.",110},
 {"alchimie32","⚗️ Alchimie merge","Création","Fusionne deux ingrédients identiques, découvre les recettes.",140},
 {"agriculture32","🌾 Agriculture & ferme","Création","Plante, arrose, récolte : la nourriture nourrit tes pets.",140},
 {"clicker32","👆 Clicker monstres","Mini-jeux","Tape le monstre, combo, améliorations et boss minute.",130},
 {"memoire32","🃏 Mémoire de cartes","Mini-jeux","Retrouve les paires de pets en un minimum de coups.",110},
 {"portes32","🚪 Portes-énigmes","Mini-jeux","Indices, portes en série, trésor ou piège derrière chacune.",120},
 {"rythme32","🎵 Rythme Leaf","Mini-jeux","Touche les notes quand elles traversent la ligne dorée.",130},
 {"geo32","🧭 Géo-quiz carte","Mini-jeux","Touche le bon continent sur la carte du monde.",110},
 {"course32","🐾 Course de pets","Mini-jeux","Change de couloir, évite les obstacles, ramasse les étoiles.",140},
 {"deck32","🃏 Duel de deck","Combat","Main de cartes, énergie, combos contre le héros rival.",180},
 {"autobattler32","♟️ Auto-battler pets","Combat","Draft tes pets, place avant/arrière, bataille automatique.",190},
 {"survie32","🌙 Survie de base","Défense","Collecte le jour, défends la base la nuit contre les vagues.",200},
 {"construction32","🧱 Construction & déco","Création","Pose bâtiments et décors sur la grille, variété récompensée.",130},
 {"histoire32","📖 Histoire à choix","Monde","Décisions de règne : bonheur, trésor, armée et conséquences.",120},
 {"tycoon32","🛍️ Boutique tycoon","Création","Sers les clients dans l'ordre, files d'attente et upgrades.",150}}};
const Play32Info* find_play32(const std::string& id){
  for(auto& f:kPlay32) if(id==f.id) return &f; return nullptr; }
int play32_count(const std::map<std::string,int>& m,const std::string& id){
  auto it=m.find(id); return it==m.end()?0:it->second; }
const char* arena32_league_name(int trophies){
  if(trophies>=5000) return "Titan Leaf"; if(trophies>=3200) return "Champion";
  if(trophies>=2000) return "Maître"; if(trophies>=1200) return "Cristal";
  if(trophies>=700) return "Or"; if(trophies>=300) return "Argent"; return "Bronze"; }
int arena32_next_league_at(int trophies){
  static const int steps[]={300,700,1200,2000,3200,5000};
  for(int v:steps) if(trophies<v) return v; return 0; }
json modes32_json(int64_t now){
  (void)now;
  json games=json::array();
  int total_plays=0,total_wins=0;
  for(auto& f:kPlay32){
    int plays=play32_count(g.plays32,f.id), wins=play32_count(g.wins32,f.id);
    total_plays+=plays; total_wins+=wins;
    games.push_back({{"id",f.id},{"name",f.name},{"cat",f.cat},{"desc",f.desc},
      {"plays",plays},{"wins",wins},{"best",play32_count(g.best32,f.id)},
      {"level",1+wins/3}});
  }
  int next=arena32_next_league_at(g.arena32_trophies);
  return {{"games",games},{"total",int(kPlay32.size())},
    {"total_plays",total_plays},{"total_wins",total_wins},
    {"arena",{{"trophies",g.arena32_trophies},{"league",arena32_league_name(g.arena32_trophies)},
      {"next_league_at",next},{"crowns",g.arena32_crowns},
      {"chest_progress",g.arena32_crowns%10},{"chest_goal",10},
      {"chests",g.arena32_chests},{"wins",g.arena32_wins},
      {"losses",g.arena32_losses},{"draws",g.arena32_draws},
      {"streak",g.arena32_streak},{"best_streak",g.arena32_best_streak}}},
    {"td_best_wave",g.td32_best_wave},
    {"note","32.0 : chaque jeu est une boucle jouable visible (placement, timing, choix, fusion, récolte) reliée à ta progression. Dresseurs simulés hors ligne, aucun asset copié."}};
}
// ---- Leaf of Legend 33.0 : La Légende Vivante (cadeau 2027) ----
// Arbre géant alimenté par les vraies actions réussies dans tous les modes.
// Aucun bouton de probabilité : sève, branches, fruits, constellation,
// gardien, quêtes, faille et boss progressent par ce que Pierre fait.
void gain_player_xp(int xp);
json respond(bool ok,const std::string& msg,int64_t now,bool full);
struct LegendBranch33{const char* id;const char* name;const char* icon;const char* desc;int sprite;};
constexpr std::array<LegendBranch33,8> kLegendBranches33={{
 {"raid","Raid & défense","🏰","Raids, arène, clan, défense du royaume",4},
 {"capture","Capture","🎯","Pets sauvages approchés, affaiblis, capturés",12},
 {"elevage","Élevage & liens","💞","Reproduction, éclosion, nourriture, évolution, familier",8},
 {"jeux","Jeux 32","🎮","Les 30 jeux jouables au doigt",19},
 {"guilde","Guilde","🛡️","Dons, quêtes, boss et entraide simulée",26},
 {"royaume","Royaume","🏗️","Bâtiments, habitats, placement, collectes, recherches",2},
 {"collection","Collection","🥚","Invocation, œufs, trade, index, personnalisation",15},
 {"aventure","Aventure","🗺️","Campagne, donjons, monde, tournois, boss",22},
}};
struct LegendMonth33{const char* name;const char* season;const char* fruit;const char* desc;int goal;};
constexpr std::array<LegendMonth33,12> kLegendMonths33={{
 {"Janvier","Hiver","Fruit de Givre","La première feuille perce la neige.",35},
 {"Février","Hiver","Fruit du Lien","Le gardien apprend ton style.",40},
 {"Mars","Printemps","Fruit des Bourgeons","Les branches se réveillent.",45},
 {"Avril","Printemps","Fruit de Pluie","Chaque action fait grandir une feuille.",50},
 {"Mai","Printemps","Fruit des Fleurs","La constellation s'illumine.",55},
 {"Juin","Été","Fruit du Soleil","Le royaume chante sous la canopée.",60},
 {"Juillet","Été","Fruit des Marées","La faille hebdomadaire devient légende.",65},
 {"Août","Été","Fruit d'Or","Les fruits mûrissent avec tes victoires.",70},
 {"Septembre","Automne","Fruit des Routes","Chaque mode laisse une trace.",75},
 {"Octobre","Automne","Fruit de Brume","Le boss annuel observe tes choix.",80},
 {"Novembre","Automne","Fruit des Anciens","Les souvenirs deviennent des titres.",90},
 {"Décembre","Hiver","Fruit de la Légende","Le dernier fruit ouvre le cœur de l'arbre.",100},
}};
int legend_count33(const std::map<std::string,int>& m,const std::string& id){
  auto it=m.find(id); return it==m.end()?0:it->second; }
bool legend_claimed33(const std::string& key){
  return std::find(g.claimed33.begin(),g.claimed33.end(),key)!=g.claimed33.end(); }
void legend_journal33(const std::string& line){
  if(!g.journal33.empty()&&g.journal33.back()==line) return;
  g.journal33.push_back(line);
  if(g.journal33.size()>80) g.journal33.erase(g.journal33.begin(),g.journal33.end()-80); }
void legend_title33(const std::string& title){
  if(std::find(g.titles33.begin(),g.titles33.end(),title)==g.titles33.end()){
    g.titles33.push_back(title); legend_journal33("👑 Titre gagné : "+title); } }
struct LegendDate33{int year,month,day;};
LegendDate33 legend_date33(int64_t now){
  int64_t z=now/86400+719468;
  int64_t era=(z>=0?z:z-146096)/146097;
  int64_t doe=z-era*146097;
  int64_t yoe=(doe-doe/1460+doe/36524-doe/146096)/365;
  int64_t y=yoe+era*400;
  int64_t doy=doe-(365*yoe+yoe/4-yoe/100);
  int64_t mp=(5*doy+2)/153;
  int64_t d=doy-(153*mp+2)/5+1;
  int64_t m=mp<10?mp+3:mp-9;
  return {int(y+(m<=2)),int(m),int(d)}; }
std::string legend_month_key33(int year,int month){ return fmt::format("{}-{:02d}",year,month); }
int legend_level33(){ return 1+int(std::sqrt(std::max(0,g.sap33)/25.0)); }
int legend_guardian_stage33(){
  int v=g.sap33+g.guardian_bond33*2;
  return v>=900?5:v>=550?4:v>=320?3:v>=160?2:v>=60?1:0; }
const LegendBranch33& legend_dominant33(){
  const LegendBranch33* best=&kLegendBranches33[0];
  for(auto& b:kLegendBranches33)
    if(legend_count33(g.branch33,b.id)>legend_count33(g.branch33,best->id)) best=&b;
  return *best; }
const LegendBranch33& legend_weakest33(){
  const LegendBranch33* best=&kLegendBranches33[0];
  for(auto& b:kLegendBranches33)
    if(legend_count33(g.branch33,b.id)<legend_count33(g.branch33,best->id)) best=&b;
  return *best; }
std::vector<std::string> legend_rift_steps33(int64_t now){
  static const char* pool[]={"raid","capture","jeux","guilde","elevage","royaume","collection","aventure"};
  int64_t week=now/(7*86400); std::vector<std::string> out;
  for(int i=0;i<5;++i) out.push_back(pool[(week*3+i*2)%8]);
  return out; }
std::string legend_branch_name33(const std::string& id){
  for(auto& b:kLegendBranches33) if(id==b.id) return std::string(b.icon)+" "+b.name;
  return id; }
void legend_refresh_week33(int64_t now){
  int64_t week=now/(7*86400);
  if(g.rift_week33!=week){ g.rift_week33=week; g.rift_progress33=0; g.week_branch33.clear(); } }
std::string legend_record33(const std::string& op,const json& cmd,int64_t now){
  legend_refresh_week33(now);
  std::string cat; int sap=2;
  auto has=[&](const char* s){ return op.find(s)!=std::string::npos; };
  if(op=="feature36"){
    const Feature36* f=find_feature36(cmd.value("id",std::string("")));
    std::string c=f?f->cat:"";
    cat=c=="Guerre"||c=="Campagne"?"raid":c=="Héros"?"elevage":c=="Guilde"?"guilde":
        c=="Collection"?"collection":"royaume"; sap=5;
  } else if(op=="feature35"){ cat="collection"; sap=5;
  } else if(op=="feature34"){
    const Feature34* f=find_feature34(cmd.value("id",std::string("")));
    std::string c=f?f->cat:"";
    cat=c=="Combat"?"raid":c=="Pets"?"elevage":c=="Social"?"guilde":
        c=="Collection"?"collection":c=="Monde"?"aventure":"royaume"; sap=5;
  } else if(op=="play32_result"){
    std::string id=cmd.value("id",std::string(""));
    cat=id=="capture32"?"capture":id=="guilde32"?"guilde":id=="td32"||id=="arene32"||id=="survie32"?"raid":"jeux";
    sap=cmd.value("win",0)?6:3;
  } else if(op=="arena32_result"||op=="raid25_finish"||op=="raid_attack"||op=="raid_attack13"||
            op=="kingdom_attack15"||op=="clan_war15"||op=="defense_wave"||op=="defense_test"){cat="raid";sap=6;}
  else if(op=="encounter_action"||op=="wild16_capture"||op=="wild_action15"){cat="capture";sap=5;}
  else if(has("breed")||op=="egg_hatch"||op=="feed"||op=="evolve"||op=="fusion"||
          op=="companion_care30"||op=="companion"){cat="elevage";sap=4;}
  else if(has("guild")||op=="boss16_attack"||op=="boss16_join"||op=="bot_help"||op=="bot_gift"){cat="guilde";sap=4;}
  else if(has("building")||has("habitat")||has("structure")||op=="collect"||op=="collect_habitat"||
          op=="kingdom_upgrade"||op=="feature31"||op=="terraform"||op=="expand_island"||op=="island_expand"){cat="royaume";sap=3;}
  else if(has("summon")||has("trade")||op=="egg_shop_buy"||op=="buy_egg"||op=="index_reward_claim"||
          has("customize")||op=="evolution_attempt"||op=="form_awaken"){cat="collection";sap=4;}
  else if(has("battle")||has("dungeon")||has("adventure")||has("explore")||has("world")||
          has("route")||has("island_travel")||has("tournament")||has("boss")||op=="daily_dungeon30"||
          op=="endless_tower30"){cat="aventure";sap=4;}
  else if(op=="quiz_answer"||op=="fishing_cast30"||has("bubble")||op=="mode_play"){cat="jeux";sap=3;}
  else return "";
  int64_t day=now/86400;
  if(g.last_day33!=day){
    g.streak33=(g.last_day33==day-1)?g.streak33+1:1;
    g.last_day33=day; g.daily_op33.clear();
    if(g.streak33==7) legend_title33("Gardien de la semaine");
    if(g.streak33==30) legend_title33("Sève de trente jours");
  }
  std::string dkey=fmt::format("{}:{}",day,op);
  int today=legend_count33(g.daily_op33,dkey); g.daily_op33[dkey]=today+1;
  if(today>=12) sap=1; // anti-farm : l'action compte, la sève ralentit
  if(legend_choice33("saison")==1&&cat=="elevage") sap+=1;
  if(legend_choice33("constellation")==2) sap+=1;
  LegendDate33 date=legend_date33(now);
  std::string mk=legend_month_key33(date.year,date.month);
  g.sap33+=sap; g.total_actions33++; g.branch33[cat]++; g.week_branch33[cat]++;
  g.month_sap33[mk]+=sap;
  if(cat=="elevage"||cat=="capture") g.guardian_bond33=std::min(1000,g.guardian_bond33+1);
  if(cat=="raid"||cat=="aventure") g.boss_damage33+=sap*25;
  std::string note;
  auto steps=legend_rift_steps33(now);
  if(g.rift_progress33<5&&steps[g.rift_progress33]==cat){
    g.rift_progress33++;
    note=fmt::format(" 🌌 Faille hebdomadaire {}/5 : {}",g.rift_progress33,
      g.rift_progress33>=5?"récompense prête dans La Légende Vivante !":
      "prochaine étape "+legend_branch_name33(steps[g.rift_progress33]));
    if(g.rift_progress33>=5) legend_journal33("🌌 Faille hebdomadaire complétée par tes vraies actions.");
  }
  if(g.total_actions33==1){ legend_journal33("🌱 Première feuille de 2027 : "+legend_branch_name33(cat)+".");
    legend_title33("Première feuille 2027"); }
  if(g.total_actions33==50) legend_title33("Ami de l'Arbre");
  if(g.total_actions33==200) legend_title33("Branches de légende");
  if(g.sap33>=500) legend_title33("Cœur de sève");
  if(g.sap33>=1500) legend_title33("Légende vivante 2027");
  int mi=std::clamp(date.month-1,0,11);
  if(date.year==2027&&g.month_sap33[mk]>=kLegendMonths33[mi].goal&&
     !legend_claimed33("fruit:"+mk)&&g.month_sap33[mk]-sap<kLegendMonths33[mi].goal){
    note+=fmt::format(" 🍎 {} prêt à cueillir !",kLegendMonths33[mi].fruit);
    legend_journal33(std::string("🍎 ")+kLegendMonths33[mi].fruit+" a mûri grâce à tes actions.");
  }
  return note;
}
json legend33_json(int64_t now){
  legend_refresh_week33(now);
  LegendDate33 date=legend_date33(now);
  int mi=std::clamp(date.month-1,0,11);
  json branches=json::array(), stars=json::array();
  static const int tiers[]={5,15,30,60,100};
  for(auto& b:kLegendBranches33){
    int n=legend_count33(g.branch33,b.id), wn=legend_count33(g.week_branch33,b.id);
    int lvl=1+int(std::sqrt(n/3.0));
    branches.push_back({{"id",b.id},{"name",b.name},{"icon",b.icon},{"desc",b.desc},
      {"actions",n},{"week_actions",wn},{"level",lvl},{"sprite",b.sprite}});
    for(int t=0;t<5;++t){
      std::string key=fmt::format("star:{}:{}",b.id,t+1);
      stars.push_back({{"branch",b.id},{"tier",t+1},{"goal",tiers[t]},{"progress",std::min(n,tiers[t])},
        {"ready",n>=tiers[t]&&!legend_claimed33(key)},{"claimed",legend_claimed33(key)}});
    }
  }
  json months=json::array();
  for(int i=0;i<12;++i){
    std::string mk=legend_month_key33(2027,i+1);
    int sap=legend_count33(g.month_sap33,mk);
    bool current=date.year==2027&&date.month==i+1;
    bool unlocked=date.year>2027||(date.year==2027&&date.month>=i+1);
    months.push_back({{"month",i+1},{"name",kLegendMonths33[i].name},{"season",kLegendMonths33[i].season},
      {"fruit",kLegendMonths33[i].fruit},{"desc",kLegendMonths33[i].desc},{"goal",kLegendMonths33[i].goal},
      {"sap",sap},{"current",current},{"unlocked",unlocked},
      {"ready",unlocked&&sap>=kLegendMonths33[i].goal&&!legend_claimed33("fruit:"+mk)},
      {"claimed",legend_claimed33("fruit:"+mk)}});
  }
  const LegendBranch33& dom=legend_dominant33();
  const LegendBranch33& weak=legend_weakest33();
  int stage=legend_guardian_stage33();
  static const char* stages[]={"Graine gardienne","Pousse curieuse","Jeune gardien","Gardien des branches","Ancien de la canopée","Légende vivante"};
  static const int stage_need[]={0,60,160,320,550,900};
  json guardian={{"name","Sylvaris, gardien de ta légende"},{"style",dom.id},{"style_name",legend_branch_name33(dom.id)},
    {"stage",stage},{"stage_name",stages[stage]},{"sprite",(dom.sprite+stage*3)%32},
    {"bond",g.guardian_bond33},{"bond_next",stage<5?stage_need[stage+1]:stage_need[5]},
    {"progress_value",g.sap33+g.guardian_bond33*2},
    {"desc","Son apparence et son style suivent la branche que tu nourris le plus. Nourris-le, joue avec lui, entraîne-le : il évolue avec toi."}};
  int64_t week=now/(7*86400);
  auto steps=legend_rift_steps33(now);
  json rift_steps=json::array();
  for(int i=0;i<5;++i) rift_steps.push_back({{"branch",steps[i]},{"name",legend_branch_name33(steps[i])},
    {"done",i<g.rift_progress33},{"current",i==g.rift_progress33}});
  json rift={{"week",week},{"progress",g.rift_progress33},{"goal",5},{"steps",rift_steps},
    {"ready",g.rift_progress33>=5&&!legend_claimed33(fmt::format("rift:{}",week))},
    {"claimed",legend_claimed33(fmt::format("rift:{}",week))},{"wins",g.rift_wins33}};
  int distinct_week=0; for(auto& b:kLegendBranches33) if(legend_count33(g.week_branch33,b.id)>0) distinct_week++;
  auto quest=[&](const char* id,const std::string& name,const std::string& desc,int prog,int goal,
                 const std::string& launch){
    std::string key=fmt::format("quest:{}:{}",id,week);
    return json{{"id",id},{"name",name},{"desc",desc},{"progress",std::min(prog,goal)},{"goal",goal},
      {"ready",prog>=goal&&!legend_claimed33(key)},{"claimed",legend_claimed33(key)},{"launch",launch}};
  };
  json quests=json::array({
    quest("weak","Nourrir la branche fragile",
      "Fais 3 vraies actions en "+legend_branch_name33(weak.id)+" cette semaine.",
      legend_count33(g.week_branch33,weak.id),3,weak.id),
    quest("strong","Signature de ton style",
      "Fais 5 vraies actions en "+legend_branch_name33(dom.id)+", ta branche dominante.",
      legend_count33(g.week_branch33,dom.id),5,dom.id),
    quest("variety","Arc-en-ciel de modes","Touche 4 branches différentes cette semaine.",distinct_week,4,"jeux"),
    quest("rift","Traverser la faille","Avance de 3 étapes dans la faille hebdomadaire.",g.rift_progress33,3,"rift"),
    quest("guardian","Lien du gardien","Atteins 25 de lien avec Sylvaris (soins, capture, élevage).",g.guardian_bond33,25,"guardian"),
    quest("month","Fruit du mois","Fais mûrir le fruit de "+std::string(kLegendMonths33[mi].name)+".",
      legend_count33(g.month_sap33,legend_month_key33(date.year,date.month)),kLegendMonths33[mi].goal,"tree")
  });
  struct Choice{const char* id;const char* name;const char* desc;const char* a;const char* b;const char* c;};
  static const Choice choices[]={
    {"couronne","Couronne de l'Arbre","Choix permanent, cosmétique + bonus réel.",
     "Couronne d'épines : +3% puissance de formation","Couronne de pierre : +3% défense du royaume","Couronne d'or : +5% récompenses de la Légende"},
    {"saison","Saison du cœur","La saison que l'arbre portera pour toi.",
     "Printemps éternel : +nourriture des fruits","Été du lien : +1 sève en élevage","Hiver étoilé : +gemmes des fruits"},
    {"gardien","Serment du gardien","Comment Sylvaris grandira à tes côtés.",
     "Protecteur : +dégâts boss annuel","Compagnon : soins du gardien renforcés","Explorateur : +sève dans la faille"},
    {"constellation","Constellation personnelle","La forme de tes souvenirs dans le ciel.",
     "Dragon : +XP des récompenses Légende","Feuille : +or des récompenses Légende","Étoile filante : +1 sève par vraie action"}};
  json choices_json=json::array();
  for(auto& ch:choices) choices_json.push_back({{"id",ch.id},{"name",ch.name},{"desc",ch.desc},
    {"options",json::array({ch.a,ch.b,ch.c})},{"selected",legend_choice33(ch.id)}});
  int boss_hp=1000000;
  int seals=std::min(12,g.sap33/125);
  json boss={{"name","Cœur d'Ombre 2027"},{"hp",std::max(0,boss_hp-g.boss_damage33)},{"max_hp",boss_hp},
    {"damage",g.boss_damage33},{"seals",seals},{"seals_total",12},
    {"attempts_left",g.boss_day33==now/86400?std::max(0,3-g.boss_attempts33):3},
    {"wins",g.boss_wins33},{"defeated",g.boss_damage33>=boss_hp},
    {"desc","Boss final annuel : tes raids, aventures et attaques au timing brisent ses 12 sceaux. Aucun pet perdu."}};
  json journal=json::array();
  for(size_t i=g.journal33.size()>14?g.journal33.size()-14:0;i<g.journal33.size();++i)
    journal.push_back(g.journal33[i]);
  return {{"year",date.year},{"month",date.month},{"day",date.day},
    {"month_name",kLegendMonths33[mi].name},{"season",kLegendMonths33[mi].season},
    {"sap",g.sap33},{"level",legend_level33()},{"total_actions",g.total_actions33},
    {"streak",g.streak33},{"branches",branches},{"months",months},{"guardian",guardian},
    {"quests",quests},{"rift",rift},{"choices",choices_json},{"constellation",stars},
    {"boss",boss},{"journal",journal},{"titles",g.titles33},
    {"note","33.0 La Légende Vivante : cadeau 2027. L'arbre grandit par tes vraies actions dans tous les modes ; dresseurs/guilde simulés hors ligne."}};
}
std::string legend33_command(const std::string& op,const json& cmd,int64_t now){
  legend_refresh_week33(now);
  LegendDate33 date=legend_date33(now);
  auto reward=[&](int64_t gold,int64_t food,int gems,int frags,int orbs){
    if(legend_choice33("couronne")==2) gold=gold*105/100;
    if(legend_choice33("constellation")==1) gold=gold*110/100;
    g.gold+=gold; g.food+=food; g.gems+=gems; g.universal_fragments+=frags; g.orbs+=orbs;
    gain_player_xp(legend_choice33("constellation")==0?45:30);
    return fmt::format("+{} or, +{} nourriture, +{} gemmes, +{} fragments, +{} orbes",gold,food,gems,frags,orbs);
  };
  if(op=="legend_claim_fruit"){
    int month=std::clamp(cmd.value("month",date.month),1,12);
    std::string mk=legend_month_key33(2027,month);
    if(date.year<2027||(date.year==2027&&date.month<month))
      return respond(false,"Ce fruit n'est pas encore né : reviens en "+std::string(kLegendMonths33[month-1].name)+" 2027",now).dump();
    if(legend_claimed33("fruit:"+mk)) return respond(false,"Fruit déjà cueilli : il reste dans ton journal",now).dump();
    int sap=legend_count33(g.month_sap33,mk), goal=kLegendMonths33[month-1].goal;
    if(sap<goal) return respond(false,fmt::format("{} : {}/{} sève ce mois-ci, nourris l'arbre par tes vraies actions",
      kLegendMonths33[month-1].fruit,sap,goal),now).dump();
    g.claimed33.push_back("fruit:"+mk);
    int64_t food=250+month*40+(legend_choice33("saison")==0?300:0);
    int gems=5+month+(legend_choice33("saison")==2?5:0);
    std::string r=reward(1200+month*350,food,gems,10+month,4);
    legend_title33(std::string("Cueilleur de ")+kLegendMonths33[month-1].name);
    legend_journal33(std::string("🍎 Fruit cueilli : ")+kLegendMonths33[month-1].fruit+".");
    return respond(true,fmt::format("🍎 {} cueilli ! {}",kLegendMonths33[month-1].fruit,r),now).dump();
  }
  if(op=="legend_star_claim"){
    std::string branch=cmd.value("branch",std::string(""));
    int tier=std::clamp(cmd.value("tier",1),1,5);
    static const int tiers[]={5,15,30,60,100};
    bool known=false; for(auto& b:kLegendBranches33) known=known||branch==b.id;
    if(!known) return respond(false,"Branche inconnue",now).dump();
    std::string key=fmt::format("star:{}:{}",branch,tier);
    if(legend_claimed33(key)) return respond(false,"Étoile déjà allumée dans ta constellation",now).dump();
    int n=legend_count33(g.branch33,branch);
    if(n<tiers[tier-1]) return respond(false,fmt::format("Constellation {} : {}/{} actions pour cette étoile",
      legend_branch_name33(branch),n,tiers[tier-1]),now).dump();
    g.claimed33.push_back(key);
    std::string r=reward(500*tier,120*tier,2*tier,4*tier,2);
    legend_journal33("⭐ Étoile allumée : "+legend_branch_name33(branch)+" niveau "+std::to_string(tier)+".");
    return respond(true,"⭐ Constellation mémoire : "+legend_branch_name33(branch)+" • "+r,now).dump();
  }
  if(op=="legend_quest_claim"){
    std::string id=cmd.value("id",std::string(""));
    json st=legend33_json(now);
    for(auto& q:st["quests"]) if(q.value("id",std::string(""))==id){
      if(q.value("claimed",false)) return respond(false,"Quête déjà récompensée cette semaine",now).dump();
      if(!q.value("ready",false)) return respond(false,fmt::format("Quête personnalisée : {}/{}",
        q.value("progress",0),q.value("goal",0)),now).dump();
      g.claimed33.push_back(fmt::format("quest:{}:{}",id,now/(7*86400)));
      std::string r=reward(900,220,4,8,3);
      legend_journal33("📜 Quête de la Légende accomplie : "+q.value("name",std::string(""))+".");
      return respond(true,"📜 "+q.value("name",std::string(""))+" accomplie ! "+r,now).dump();
    }
    return respond(false,"Quête inconnue",now).dump();
  }
  if(op=="legend_choice"){
    std::string id=cmd.value("id",std::string(""));
    int option=std::clamp(cmd.value("option",-1),-1,2);
    static const char* ids[]={"couronne","saison","gardien","constellation"};
    bool known=false; for(auto x:ids) known=known||id==x;
    if(!known||option<0) return respond(false,"Choix inconnu",now).dump();
    if(legend_choice33(id)>=0) return respond(false,"Choix permanent déjà gravé dans l'écorce",now).dump();
    g.choices33[id]=option;
    legend_journal33("🌳 Choix permanent gravé : "+id+" → option "+std::to_string(option+1)+".");
    legend_title33("Graveur de choix");
    return respond(true,"🌳 Choix permanent gravé dans l'écorce : bonus réel actif dès maintenant",now).dump();
  }
  if(op=="legend_rift_claim"){
    int64_t week=now/(7*86400);
    std::string key=fmt::format("rift:{}",week);
    if(legend_claimed33(key)) return respond(false,"Faille déjà récompensée cette semaine",now).dump();
    if(g.rift_progress33<5) return respond(false,fmt::format("Faille hebdomadaire : {}/5 étapes, prochaine {}",
      g.rift_progress33,legend_branch_name33(legend_rift_steps33(now)[g.rift_progress33])),now).dump();
    g.claimed33.push_back(key); g.rift_wins33++;
    if(legend_choice33("gardien")==2) g.sap33+=25;
    std::string r=reward(2500,500,10,20,6);
    legend_title33("Traverseur de faille");
    legend_journal33("🌌 Récompense de faille récupérée.");
    return respond(true,"🌌 Faille hebdomadaire traversée ! "+r,now).dump();
  }
  if(op=="legend_guardian_care"){
    std::string action=cmd.value("action",std::string("play"));
    int bond=0,sap=0; std::string what;
    if(action=="feed"){ if(g.food<40) return respond(false,"Il faut 40 nourriture pour nourrir Sylvaris",now).dump();
      g.food-=40; bond=8; sap=4; what="mange les fruits de l'arbre"; }
    else if(action=="play"){ if(g.gold<60) return respond(false,"Il faut 60 or pour jouer avec Sylvaris",now).dump();
      g.gold-=60; bond=6; sap=3; what="joue entre les branches"; }
    else if(action=="train"){ if(g.food<70) return respond(false,"Il faut 70 nourriture pour entraîner Sylvaris",now).dump();
      g.food-=70; bond=12; sap=6; g.boss_damage33+=250; what="s'entraîne contre l'ombre du boss"; }
    else return respond(false,"Soin inconnu : feed, play ou train",now).dump();
    if(legend_choice33("gardien")==1) bond+=4;
    int stage_before=legend_guardian_stage33();
    g.guardian_bond33=std::min(1000,g.guardian_bond33+bond); g.sap33+=sap;
    g.month_sap33[legend_month_key33(date.year,date.month)]+=sap;
    int stage_after=legend_guardian_stage33();
    if(stage_after>stage_before){
      legend_journal33("🌿 Sylvaris évolue : nouveau stade de gardien !");
      legend_title33("Ami du gardien");
    }
    return respond(true,fmt::format("🌿 Sylvaris {} : lien {}, +{} sève{}",
      what,g.guardian_bond33,sap,stage_after>stage_before?" • ÉVOLUTION DU GARDIEN !":""),now).dump();
  }
  if(op=="legend_boss_attack"){
    int64_t day=now/86400;
    if(g.boss_day33!=day){ g.boss_day33=day; g.boss_attempts33=0; }
    if(g.boss_attempts33>=3) return respond(false,"Cœur d'Ombre : 3 attaques au timing par jour, reviens demain",now).dump();
    if(g.food<30) return respond(false,"Il faut 30 nourriture pour attaquer le boss annuel",now).dump();
    int quality=std::clamp(cmd.value("quality",0),0,100);
    g.food-=30; g.boss_attempts33++;
    int dmg=formation_power12()/2+quality*35+g.sap33*2+(legend_choice33("gardien")==0?1500:0);
    int seals_before=std::min(12,g.sap33/125);
    g.boss_damage33+=dmg; g.sap33+=quality>=80?8:4;
    g.month_sap33[legend_month_key33(date.year,date.month)]+=quality>=80?8:4;
    int seals_after=std::min(12,g.sap33/125);
    std::string extra;
    if(seals_after>seals_before){ extra=fmt::format(" • sceau {}/12 brisé !",seals_after);
      legend_journal33(fmt::format("👹 Sceau {}/12 du Cœur d'Ombre brisé.",seals_after)); }
    if(g.boss_damage33>=1000000&&g.boss_wins33==0){
      g.boss_wins33=1; legend_title33("Vainqueur du Cœur d'Ombre 2027");
      legend_journal33("👑 Cœur d'Ombre 2027 vaincu : la Légende est complète.");
      extra+=" • 👑 BOSS ANNUEL VAINCU !";
      g.gems+=100; g.universal_fragments+=100;
    }
    return respond(true,fmt::format("👹 Timing {}% : {} dégâts au Cœur d'Ombre (total {}/1000000){}",
      quality,dmg,g.boss_damage33,extra),now).dump();
  }
  return "";
}

int era_required_level(int era){ return 1+era*3; }
int64_t era_unlock_cost(int era){ return era<=0?0:600LL*era*era; }
// ---- Tours gardiennes : 1 par élément, bonus si un gardien est assigné ----
int tower_income_pct_value(int level){ return 3+std::clamp(level,1,10)*2; }
int tower_defense_value(int level){ return 2+std::clamp(level,1,10)*3; }
int tower_event_pct_value(int level){ return std::clamp(level,1,10); }
int tower_upgrade_cost(int element,int level){ return level>=10?0:500*std::max(1,level)+element*100; }
int tower_income_pct(int element){ if(element<0||element>9||g.tower_dragon[element]<0||!find_dragon(g.tower_dragon[element])) return 0;
  return tower_income_pct_value(g.tower_level[element]); }
int tower_defense_for_dragon(int dragon_id){ if(dragon_id<0) return 0;
  for(int e=0;e<10;++e) if(g.tower_dragon[e]==dragon_id) return tower_defense_value(g.tower_level[e]); return 0; }
int tower_event_pct(){ int n=0; for(int e=0;e<10;++e) if(g.tower_dragon[e]>=0&&find_dragon(g.tower_dragon[e])) n+=tower_event_pct_value(g.tower_level[e]);
  return std::min(50,n); }
void clear_tower_assignment(int dragon_id){ for(int e=0;e<10;++e) if(g.tower_dragon[e]==dragon_id) g.tower_dragon[e]=-1; }
void award_title(Dragon& d,const std::string& label){ auto* t=find_title(label); std::string id=t?t->id:label; if(std::find(d.earned_titles.begin(),d.earned_titles.end(),id)==d.earned_titles.end()) d.earned_titles.push_back(id); }
std::vector<const TitleInfo*> titles_for_dragon(const Dragon& d,const Species* sp);
int island_gem_cost(int id){ return id<=0?0:8+id*4+id*id/3; } // 25 îles finies (10.0), progression douce en gemmes gagnables
int structure_cost(const std::string& kind,const std::string& item){
  if(kind=="habitat"){ int e=0; try{e=std::stoi(item.substr(item.find('_')+1));}catch(...){} return 400+e*150; }
  if(kind=="building"){ for(auto& b:kBuildings) if(item==b.id) return b.base_cost; return 800; }
  if(kind=="tower"){ int e=0; try{e=std::stoi(item.substr(item.find('_')+1));}catch(...){} return 900+e*120; }
  if(kind=="decor"){ auto* d=find_decor(item); return d?d->cost:300; }
  return 500;
}
std::string structure_label(const std::string& kind,const std::string& item){
  if(kind=="habitat"){ int e=0; try{e=std::stoi(item.substr(item.find('_')+1));}catch(...){} return std::string("Habitat ")+kElements[std::clamp(e,0,9)].name; }
  if(kind=="building"){ for(auto& b:kBuildings) if(item==b.id) return b.name; return "Bâtiment"; }
  if(kind=="tower"){ int e=0; try{e=std::stoi(item.substr(item.find('_')+1));}catch(...){} return std::string("Tour ")+kElements[std::clamp(e,0,9)].name; }
  if(kind=="decor"){ auto* d=find_decor(item); return d?d->name:"Décor"; }
  return item;
}
int dragon_trade_value(const Dragon& d){ const Species* sp=find_species(d.species); if(!sp) return 0;
  return 100+sp->rarity*180+d.level*18+d.stage*90+(d.shiny?450:0)+std::clamp(d.size_tier,0,2)*650+d.form*220+d.stars*140+d.rank*45+d.grade*55+
         titles_trade_bonus(titles_for_dragon(d,sp))*3; }
int species_trade_value(const Species* sp){ if(!sp) return 0;
  return 100+sp->rarity*180+18+90+titles_trade_bonus(titles_for_species(*sp))*3; }
int egg_xp_reward_for(const Species* sp){ return sp?20+sp->rarity*15+sp->variant*10:20; }
int dragon_income_base_min(const Dragon& d){ const Species* sp=find_species(d.species); if(!sp||d.habitat<0) return 0;
  return 2+d.level+d.stage*3+sp->rarity*2+(d.shiny?2:0)+d.stars; }
int dragon_income_min(const Dragon& d){ int base=dragon_income_base_min(d); if(base<=0) return 0;
  int pct=current_themed_income_pct()+tower_income_pct(d.habitat);
  return (base*(100+pct)+50)/100; }
int habitat_income_min(int element){ int n=0; for(auto& d:g.dragons) if(d.habitat==element) n+=dragon_income_min(d); return n; }
int64_t habitat_bank_cap(int element){ int lvl=g.habitats[element]; return lvl<=0?0:1200LL*lvl+habitat_capacity(lvl)*600LL; }
// ---- 48 météo du jour : déterministe (jour epoch % 5), bonus RÉEL +10%
// de production pour 2 éléments, appliqué dans tick() (pas qu'un label).
// Chaque élément est couvert exactement un jour sur cinq.
struct Weather48 { const char* kind; const char* label; int elem_a, elem_b; const char* bonus; };
Weather48 weather48_for(int64_t now){
  int64_t day=now>=0?now/86400:0;
  static const Weather48 w[5]={
    {"soleil","Soleil",0,6,"+10% de production des habitats Feu et Lumière aujourd'hui"},
    {"pluie","Pluie",1,2,"+10% de production des habitats Eau et Nature aujourd'hui"},
    {"neige","Neige",5,3,"+10% de production des habitats Glace et Terre aujourd'hui"},
    {"brume","Brume chargée",4,8,"+10% de production des habitats Foudre et Métal aujourd'hui"},
    {"nuit étoilée","Nuit étoilée",7,9,"+10% de production des habitats Ombre et Esprit aujourd'hui"}};
  return w[int(day%5)];
}
int weather48_pct(int element,int64_t now){
  Weather48 w=weather48_for(now);
  return (element==w.elem_a||element==w.elem_b)?10:0;
}
int breeding_odds_percent(const Dragon& d){ const Species* sp=find_species(d.species); if(!sp) return 0;
  return std::clamp(18+sp->rarity*6+d.level/2+d.bond/5+d.stars*3,5,92); }
const char* material_name(int m){ static const char* n[]={"Naturel","Cristal","Métal","Lave","Glace","Ombre","Or","Pierre","Verre","Esprit","Néon","Bois vivant"}; return n[std::clamp(m,0,11)]; }
int egg_seconds(const Species* s);
json breed_preview_json(int a_id,int b_id);
const char* anim_name(int a){ static const char* n[]={"Repos","Marche","Course","Souffle","Pose","Sommeil","Heureux"}; return n[std::clamp(a,0,6)]; }
std::string day_string(int64_t now);
// ---- LeafDragons 8.0 : pets deck, multiplicateurs réels et bornés ----
int pet_multiplier_x100(const Dragon& d){
  const Species* sp=find_species(d.species); if(!sp) return 100;
  int m=100+sp->rarity*38+d.stage*18+std::min(50,d.level)*2+d.stars*24+d.rank*9+d.grade*7
        +(d.shiny?55:0)+std::clamp(d.size_tier,0,2)*70+d.form*28+std::min(40,d.bond/2);
  return std::clamp(m,100,650);
}
const char* pet_size_name(int tier){ return tier>=2?"Méga-géant":tier==1?"Géant":"Normal"; }
std::vector<const Dragon*> deck_dragons(){
  std::vector<const Dragon*> out;
  for(auto& d:g.dragons) if(d.deck_slot>=0&&d.deck_slot<6) out.push_back(&d);
  std::sort(out.begin(),out.end(),[](const Dragon* a,const Dragon* b){return a->deck_slot<b->deck_slot;});
  return out;
}
int deck_multiplier_x100(const std::string& kind){
  int bonus=0; for(auto* d:deck_dragons()) bonus+=pet_multiplier_x100(*d)-100;
  double factor=kind=="gems"?0.22:kind=="xp"?0.38:kind=="combat"?0.30:0.50;
  return std::clamp(100+int(bonus*factor),100,kind=="gems"?260:kind=="xp"?420:kind=="combat"?380:650);
}
int deck_power_total(){ int p=0; for(auto* d:deck_dragons()) p+=pet_multiplier_x100(*d); return p; }
// ---- 48 production exacte : même formule que tick() (base, île thématique,
// tour gardienne, météo 48, multiplicateur deck), pour un revenu/min et un
// temps avant plein cohérents avec l'accumulation réelle.
int64_t habitat_gain48(int element,int64_t minutes,int64_t now){
  if(element<0||element>9||minutes<=0) return 0;
  int64_t total=0;
  for(auto& d:g.dragons) if(d.habitat==element){
    int64_t gain=minutes*dragon_income_base_min(d)*
      (100+current_themed_income_pct()+tower_income_pct(element)+weather48_pct(element,now))/100;
    gain=gain*deck_multiplier_x100("gold")/100;
    total+=std::max<int64_t>(0,gain);
  }
  return total;
}
int habitat_income48_min(int element,int64_t now){
  if(element<0||element>9) return 0;
  int64_t num=0;
  for(auto& d:g.dragons) if(d.habitat==element)
    num+=int64_t(dragon_income_base_min(d))*
      (100+current_themed_income_pct()+tower_income_pct(element)+weather48_pct(element,now))*
      deck_multiplier_x100("gold");
  return int((num+5000)/10000); // théorique arrondi, météo+deck inclus
}
// Minutes avant plein selon la formule exacte de tick ; -1 si déjà plein,
// pas d'habitat, ou aucun revenu (jamais plein).
int habitat_minutes_to_full48(int element,int64_t now){
  if(element<0||element>9||g.habitats[element]<=0) return -1;
  int64_t cap=habitat_bank_cap(element);
  int64_t bank=std::max<int64_t>(0,g.habitat_bank[element]);
  if(cap<=0||bank>=cap) return -1;
  int64_t need=cap-bank;
  if(habitat_gain48(element,1000000,now)<need) return -1;
  int64_t lo=1,hi=1000000;
  while(lo<hi){ int64_t mid=(lo+hi)/2;
    if(habitat_gain48(element,mid,now)>=need) hi=mid; else lo=mid+1; }
  return int(lo);
}
void sanitize_deck(){
  std::array<bool,6> used{}; used.fill(false);
  for(auto& d:g.dragons){
    if(d.deck_slot<0||d.deck_slot>=6||used[d.deck_slot]) d.deck_slot=-1;
    else used[d.deck_slot]=true;
  }
}
void auto_deck(){
  for(auto& d:g.dragons) d.deck_slot=-1;
  std::vector<Dragon*> sorted; for(auto& d:g.dragons) sorted.push_back(&d);
  std::sort(sorted.begin(),sorted.end(),[](Dragon* a,Dragon* b){
    int ma=pet_multiplier_x100(*a),mb=pet_multiplier_x100(*b);
    return ma!=mb?ma>mb:a->level>b->level; });
  for(size_t i=0;i<std::min<size_t>(6,sorted.size());++i) sorted[i]->deck_slot=int(i);
}
int dragon_power(const Dragon& d) {
  const Species* s = find_species(d.species);
  if (!s) return 0;
  int iv_total=0,iv_n=0;
  for(int v:d.iv36) if(v>=0){ iv_total+=std::clamp(v,0,31); iv_n++; }
  double iv_pct=iv_n?std::max(0.0,(iv_total/double(iv_n)-10.0))/200.0:0.0; // max ~10%
  double base=s->total() * (1.0 + (d.level - 1) * 0.12) * (1.0 + d.stage * 0.35) *
             (1.0 + d.stars*0.18 + d.rank*0.10 + d.grade*0.07 + (d.shiny?0.12:0) + d.form*0.16
              + std::clamp(d.size_tier,0,2)*0.22 + (d.deck_slot>=0?0.10:0));
  // 36.0 : runes 35 (moitié en puissance affichée) + IV stockés comptent.
  return int(base*(1.0+rune_pct35()/200.0+iv_pct))
         + tower_defense_for_dragon(d.id)*2 + (iv_n?iv_total/3:0);
}
std::vector<const TitleInfo*> titles_for_dragon(const Dragon& d,const Species* sp){
  std::vector<const TitleInfo*> out; if(sp) out=titles_for_species(*sp);
  for(auto& id:d.earned_titles) add_title_unique(out,id);
  if(d.form==1)add_title_unique(out,"Forme X"); else if(d.form==2)add_title_unique(out,"Forme Y"); else if(d.form==3)add_title_unique(out,"Forme Z");
  if(d.shiny){ add_title_unique(out,"Shiny"); add_title_unique(out,"Chromatique"); }
  if(d.companion) add_title_unique(out,"Compagnon");
  if(d.stage==0)add_title_unique(out,"Bébé"); else if(d.stage==1)add_title_unique(out,"Jeune"); else add_title_unique(out,"Adulte");
  if(d.level>=40)add_title_unique(out,"Ancien"); if(d.stars>=3)add_title_unique(out,"Champion"); if(d.rank>=3)add_title_unique(out,"Maître");
  if(d.grade>=3)add_title_unique(out,"Royal"); if(d.aura>0)add_title_unique(out,"Runique"); if(d.custom_material>=0)add_title_unique(out,"Cristal");
  if(d.talent_level>=5)add_title_unique(out,"Talent caché"); if(d.bond>=60)add_title_unique(out,"Âme jumelle");
  if(d.endurance_training>=10)add_title_unique(out,"Endurant");
  uint64_t h=hash64(uint64_t(d.id*1000003LL+(sp?sp->rarity*9176:0)));
  if(h%7==0)add_title_unique(out,"Lignée pure"); if(h%11==0)add_title_unique(out,"Sang ancien"); if(h%13==0)add_title_unique(out,"Numéroté");
  if(sp){ std::string nature=sp->personality; if(nature.find("Doux")!=std::string::npos||nature.find("Douce")!=std::string::npos)add_title_unique(out,"Nature douce");
    else if(nature.find("Brave")!=std::string::npos)add_title_unique(out,"Nature brave");
    else if(nature.find("Rus")!=std::string::npos)add_title_unique(out,"Nature rusée");
    else if(nature.find("Calme")!=std::string::npos)add_title_unique(out,"Nature calme");
    else add_title_unique(out,"Nature fougueuse"); }
  std::sort(out.begin(),out.end(),[](const TitleInfo* a,const TitleInfo* b){return a->rarity>b->rarity;});
  if(out.size()>12) out.resize(12); return out;
}
json titles_json(const std::vector<const TitleInfo*>& titles){ json out=json::array(); for(auto* t:titles)out.push_back(title_json(*t)); return out; }
std::string main_title(const std::vector<const TitleInfo*>& titles){ return titles.empty()?"Commun":titles[0]->label; }
void award_title_to_team(const std::string& label){
  Dragon* best=nullptr; for(auto& d:g.dragons) if(!best||d.companion||dragon_power(d)>dragon_power(*best)) best=&d;
  if(best&&std::find(best->earned_titles.begin(),best->earned_titles.end(),title_slug(label))==best->earned_titles.end()) best->earned_titles.push_back(title_slug(label));
}
std::vector<const EventInfo*> active_events(int64_t now);
const Species* evolution_target(const Species& sp,int branch,int target_element,int target_rarity){
  std::vector<const Species*> candidates;
  for(auto& c:catalog()) if(c.element==target_element&&c.rarity==std::clamp(target_rarity,0,6)&&c.id!=sp.id) candidates.push_back(&c);
  if(candidates.empty()) for(auto& c:catalog()) if(c.element==target_element&&c.id!=sp.id) candidates.push_back(&c);
  if(candidates.empty()) return &sp;
  uint64_t h=hash64(uint64_t(sp.seed*1000003LL+branch*9176+target_element*131+target_rarity*17));
  return candidates[h%candidates.size()];
}
// ---- LeafDragons 10.0 : arbre visible pour chacune des 2 000 créatures ----
json species_evolution_tree_json(const Species& sp){
  // 29.0 : 10 stades visuels, du plus petit au plus grand. Les formes
  // futures restent un mystère (silhouette ?) jusqu'à leur révélation.
  static const char* stage_names[]={"Œuf","Bébé","Enfant","Jeune","Adolescent","Adulte","Alpha","Ancien","Légendaire","Transcendant"};
  static const int stage_scale[]={24,38,50,64,82,104,128,156,190,232};
  static const int stage_level[]={0,1,4,8,14,22,32,44,58,75};
  static const char* stage_skill[]={"Éclosion","Attaque douce","Première compétence","Compétence élémentaire","Compétence de zone","Ultime","Aura de chef","Compétence ancestrale","Ultime légendaire","Compétence transcendante"};
  static const char* stage_style[]={"œuf décoré, mystère","petit et rond, grands yeux","curieux, premiers ornements","élancé, ailes/griffes visibles","silhouette affirmée","silhouette complète et forte","grand, armure et crête marquées","majestueux, motifs anciens","immense, halo discret","colossal, forme finale révélée"};
  json stages=json::array();
  for(int i=0;i<10;++i){
    int rarity=std::clamp(sp.rarity+(i>=6?1:0)+(i>=9?1:0),0,6);
    stages.push_back({{"stage",i},{"pet_stage",std::max(0,i-1)},{"name",stage_names[i]},{"scale_pct",stage_scale[i]},
      {"height_cm",std::max(8,sp.height_cm*stage_scale[i]/104)},
      {"required_level",stage_level[i]},{"skill",stage_skill[i]},
      {"mystery_until_revealed",i>0},{"silhouette","?"},{"reveal","Nourriture + niveau, jamais de fragments"},
      {"style",std::string(stage_style[i])+" • "+body_plan_name(sp.body_plan)},
      {"class",sp.role},{"rarity",rarity},{"rarity_name",rarity_name(rarity)},
      {"chance_pct",100},{"body_plan",sp.body_plan},{"visual_seed",sp.visual_seed+i*7919}});
  }
  struct B{const char* name;int base;int rd;int ed;const char* title;};
  static const B defs[]={{"Sûre",88,0,0,"Éveillé"},{"Élémentaire",62,1,1,"Hybride"},
    {"Rare",38,2,0,"Très rare"},{"Épique",20,3,2,"Épique"},
    {"Mutation",14,2,5,"Mutant"},{"Secrète",7,4,7,"Secret"}};
  json branches=json::array();
  for(int i=0;i<6;++i){
    int te=(sp.element+defs[i].ed)%10;
    int tr=std::clamp(sp.rarity+defs[i].rd,0,4);
    const Species* target=evolution_target(sp,i,te,tr);
    int chance=std::clamp(defs[i].base+sp.luck/4+(sp.exclusive?3:0),1,98);
    int failure=100-chance, partial=failure*60/100, unstable=failure*25/100, stay=failure-partial-unstable;
    branches.push_back({{"index",i},{"name",defs[i].name},{"target_species",target->id},
      {"target_name",target->name},{"target_element",target->element},
      {"target_rarity",target->rarity},{"target_rarity_name",rarity_name(target->rarity)},
      {"class",target->role},{"style",target->archetype_silhouette},
      {"title",defs[i].title},{"chance_pct",chance},
      {"outcomes",{{"succès",chance},{"partiel",partial},{"instable",unstable},{"reste",stay}}},
      {"pity","Bonus après chaque échec, garantie après 5 échecs, créature jamais perdue"}});
  }
  return {{"species",sp.id},{"stages",stages},{"stage_count",10},{"branches",branches},
          {"guarantee_at",5},{"class",sp.role},{"style",sp.archetype_silhouette}};
}
json evolution_tree_json(const Dragon& d,const Species* sp,int64_t now,const std::string& mode="aucun"){
  json tree={{"current_stage",d.stage},{"pity",d.evolution_pity},{"attempts",d.evolution_attempts},
             {"guarantee_at",5},{"history",d.evolution_history},{"branches",json::array()}};
  if(!sp) return tree;
  struct BranchDef{const char* name; const char* kind; int base; int rarity_delta; int element_delta; const char* title;};
  static const BranchDef defs[]={
    {"Branche sûre","sûre",88,0,0,"Éveillé"},
    {"Branche élémentaire","élémentaire",62,1,1,"Hybride"},
    {"Branche rare","rare",38,2,0,"Très rare"},
    {"Branche épique","épique",20,3,2,"Épique"},
    {"Branche mutation","mutation",14,2,5,"Mutant"},
    {"Branche secrète","secrète",7,4,7,"Secret"}};
  int required_level=d.stage==0?4:d.stage==1?10:18;
  for(int i=0;i<6;++i){
    auto& def=defs[i];
    int target_element=(sp->element+def.element_delta)%10;
    int target_rarity=std::clamp(sp->rarity+def.rarity_delta,0,6);
    const Species* target=evolution_target(*sp,i,target_element,target_rarity);
    int level_bonus=std::clamp((d.level-required_level)*2,0,16);
    int bond_bonus=std::clamp(d.bond/10,0,10);
    int training_bonus=std::clamp(d.endurance_training/2,0,10);
    int prestige_bonus=std::min(12,d.stars*2+d.rank+d.grade);
    int habitat_bonus=d.habitat==sp->element?5:0;
    int building_bonus=building_level("temple")*2;
    int personality_bonus=(sp->personality=="Brave"||sp->personality=="Fougueuse")?3:2;
    int event_bonus=0; for(auto* e:active_events(now)) if(std::string(e->kind)=="breed"||std::string(e->kind)=="interior") event_bonus=4;
    int pity_bonus=d.evolution_pity*8;
    int mode_bonus=mode=="securiser"?15:mode=="mutation"?(i>=4?12:-5):0;
    int raw=def.base+level_bonus+bond_bonus+training_bonus+prestige_bonus+habitat_bonus+building_bonus+personality_bonus+event_bonus+pity_bonus+mode_bonus;
    int cap=i==0?98:92;
    int chance=d.evolution_pity>=5?100:std::clamp(raw,1,cap);
    int failure=100-chance;
    int partial=failure*60/100;
    int unstable=failure*25/100;
    int stay=failure-partial-unstable;
    int shiny_chance=std::clamp(2+i*3+(d.shiny?20:0)+(mode=="mutation"?8:0),0,60);
    int form_chance=std::clamp(i*7+(mode=="mutation"?15:0),0,70);
    auto tt=titles_for_species(*target);
    tree["branches"].push_back({
      {"index",i},{"name",def.name},{"kind",def.kind},{"target_species",target->id},{"target_name",target->name},
      {"target_element",target->element},{"target_rarity",target->rarity},{"target_role",target->role},
      {"target_titles",titles_json(tt)},{"main_title",main_title(tt)},{"branch_title",def.title},
      {"stats",{{"hp",target->hp},{"atk",target->atk},{"def",target->def},{"spd",target->spd},{"endurance",target->endurance},{"total",target->total()}}},
      {"required_level",required_level},{"eligible",d.level>=required_level},
      {"conditions",fmt::format("Niveau {}+, lien, entraînement, habitat/temple, événement ; objets optionnels",required_level)},
      {"base_chance",def.base},{"chance",chance},{"cap",cap},{"guaranteed",d.evolution_pity>=5},
      {"breakdown",{{"base",def.base},{"niveau",level_bonus},{"lien",bond_bonus},{"entraînement",training_bonus},
                    {"prestige",prestige_bonus},{"habitat",habitat_bonus},{"temple",building_bonus},
                    {"personnalité",personality_bonus},{"événement",event_bonus},{"pitié",pity_bonus},{"mode",mode_bonus}}},
      {"outcomes",{{"succès",chance},{"partiel",partial},{"instable",unstable},{"reste",stay}}},
      {"shiny_chance",shiny_chance},{"form_chance",form_chance},
      {"cost_gold",300+i*250+d.stage*250},{"cost_food",120+i*80},
      {"next_branches",i<2?"Puis branches élémentaire/rare/secrète":i<4?"Puis mutation, Alpha/Oméga/Prime":"Puis forme secrète/transcendante"}});
  }
  return tree;
}
void discover_species(const std::string& id){
  if(std::find(g.discovered.begin(),g.discovered.end(),id)==g.discovered.end()) g.discovered.push_back(id);
}
Island* find_island(int id){ for(auto& i:g.islands) if(i.id==id) return &i; return nullptr; }
int island_cost(int id){ return id<=0?0:int(1200*std::pow(1.65,id-1))+id*700; }
// ---- LeafDragons 10.0 : exactement 25 îles finies, placement libre ----
constexpr int kIslandCount = 25;
struct IslandInfo{const char* name;const char* theme_name;int theme;int required_level;int income_pct;int xp_pct;int width;int height;};
constexpr std::array<IslandInfo,25> kIslands = {{
  {"Île du Royaume","Prairie Leaf",2,1,0,0,1200,800},
  {"Île Braise flottante","Volcan doux",0,2,3,0,1100,760},
  {"Île Marée royale","Lagons",1,3,3,2,1250,820},
  {"Île Sylve sauvage","Forêt claire",2,4,4,2,1150,780},
  {"Île Roc ancienne","Plateaux",3,5,5,3,1300,840},
  {"Île Tempête lumineuse","Cimes venteuses",4,6,5,4,1120,740},
  {"Île Givre secrète","Banquise",5,7,6,4,1180,800},
  {"Île Soleil dorée","Jardins solaires",6,8,7,5,1280,850},
  {"Île Brume profonde","Lacs de brume",7,9,7,6,1160,790},
  {"Île Chromys mystique","Forges de cristal",8,10,8,6,1220,810},
  {"Île Astrale perdue","Ciel étoilé",9,11,9,7,1260,830},
  {"Île Cristal royale","Grottes de prisme",8,12,9,8,1140,770},
  {"Île Fossile ancienne","Ruines fossiles",3,13,10,8,1320,860},
  {"Île Écho lumineuse","Donjons d'écho",7,14,10,9,1170,795},
  {"Île Ancêtre sauvage","Temples anciens",6,15,11,10,1240,835},
  {"Île Nova secrète","Prairies arc-en-ciel",9,16,12,10,1190,805},
  {"Île Rune dorée","Cercles de runes",8,17,12,11,1210,815},
  {"Île Corail profonde","Récifs vivants",1,18,13,12,1290,845},
  {"Île Magma mystique","Caldeiras",0,19,14,12,1130,765},
  {"Île Aurore royale","Jardins de l'aube",6,20,14,13,1270,840},
  {"Île Obsidienne perdue","Vallées d'ombre",7,21,15,14,1155,785},
  {"Île Prisma flottante","Opales et arcs-en-ciel",9,22,16,15,1230,825},
  {"Île Vesper ancienne","Crépuscule éternel",7,23,17,16,1185,800},
  {"Île Titan lumineuse","Montagnes gardiennes",3,24,18,17,1350,875},
  {"Île Cœur Leaf","Cœur du royaume",2,25,22,20,1400,900},
}};
const IslandInfo& island_info(int id){ return kIslands[std::clamp(id,0,kIslandCount-1)]; }
std::string island_name_for(int id){ return island_info(id).name; }
double placement_fx(const Placement& pl){ return pl.fx>=0?std::clamp(pl.fx,0.0,1000.0):(std::clamp(pl.x,0,11)+0.5)*1000.0/12.0; }
double placement_fy(const Placement& pl){ return pl.fy>=0?std::clamp(pl.fy,0.0,1000.0):(std::clamp(pl.y,0,7)+0.5)*1000.0/8.0; }
void normalize_placement_free(Placement& pl){ pl.fx=placement_fx(pl); pl.fy=placement_fy(pl);
  pl.x=std::clamp(int(pl.fx*12.0/1000.0),0,11); pl.y=std::clamp(int(pl.fy*8.0/1000.0),0,7); }
bool free_spot_ok(const Island& isl,double fx,double fy,int ignore_uid){
  if(fx<35||fx>965||fy<45||fy>955) return false;
  for(auto& pl:isl.placements){ if(pl.uid==ignore_uid) continue;
    double dx=placement_fx(pl)-fx, dy=(placement_fy(pl)-fy)*1.35;
    if(dx*dx+dy*dy<62.0*62.0) return false; } // collision douce, aucun quadrillage
  return true;
}
std::pair<double,double> find_free_spot(const Island& isl,double want_x,double want_y){
  if(free_spot_ok(isl,want_x,want_y,-1)) return {want_x,want_y};
  for(int r=70;r<=520;r+=45) for(int a=0;a<16;++a){
    double x=want_x+std::cos(a*3.14159265/8)*r, y=want_y+std::sin(a*3.14159265/8)*r*0.72;
    if(free_spot_ok(isl,x,y,-1)) return {x,y}; }
  return {std::clamp(want_x,40.0,960.0),std::clamp(want_y,50.0,950.0)};
}
void ensure_islands(){
  // Migration 10.0 : 25 îles maximum. Les placements d'anciennes îles au-delà
  // de 25 sont conservés sur la dernière île (aucune structure perdue).
  std::vector<Island> kept; std::vector<Placement> overflow;
  for(auto& isl:g.islands){
    if(isl.id<0||isl.id>=kIslandCount){ for(auto& pl:isl.placements) overflow.push_back(pl); continue; }
    bool dup=false; for(auto& k:kept) if(k.id==isl.id){ dup=true; for(auto& pl:isl.placements) k.placements.push_back(pl); }
    if(!dup) kept.push_back(isl);
  }
  g.islands=kept;
  // 39 royaume vide : retire uniquement les 5 placements système exacts
  // des anciennes saves (origine legacy + item + coordonnées d'origine).
  // Tout placement déplacé, renommé par coordonnée ou marqué player reste.
  for(auto& isl:g.islands) if(isl.id==0){
    auto exact_system=[](const Placement& pl){
      if(pl.origin=="player") return false;
      return (pl.item=="chateau"&&placement_fx(pl)==300&&placement_fy(pl)==150)||
             (pl.item=="feu"&&placement_fx(pl)==170&&placement_fy(pl)==360)||
             (pl.item=="nature"&&placement_fx(pl)==500&&placement_fy(pl)==330)||
             (pl.item=="ferme"&&placement_fx(pl)==300&&placement_fy(pl)==610)||
             (pl.item=="arbre"&&placement_fx(pl)==650&&placement_fy(pl)==590); };
    isl.placements.erase(std::remove_if(isl.placements.begin(),isl.placements.end(),exact_system),isl.placements.end());
  }
  if(g.islands.empty()){
    Island i; i.id=0;i.theme=2;i.level=1;i.name=island_name_for(0);
    g.islands.push_back(i);
  }
  std::sort(g.islands.begin(),g.islands.end(),[](const Island& a,const Island& b){return a.id<b.id;});
  for(auto& isl:g.islands){ isl.theme=island_info(isl.id).theme; if(isl.name.empty()) isl.name=island_name_for(isl.id);
    isl.level=std::clamp(isl.level,1,10); for(auto& pl:isl.placements) normalize_placement_free(pl); }
  if(!overflow.empty()){
    Island* last=find_island(kIslandCount-1); if(!last) last=&g.islands.back();
    for(auto& pl:overflow){ auto spot=find_free_spot(*last,500,500); pl.fx=spot.first; pl.fy=spot.second;
      normalize_placement_free(pl); last->placements.push_back(pl); }
  }
  if(!find_island(g.current_island)) g.current_island=g.islands.front().id;
}
void add_fragments(const Species* s,int n){
  if(!s||n<=0)return;
  g.species_fragments[s->id]+=n;
  g.element_fragments[s->element]+=std::max(1,n/2);
  if(n>=5) g.universal_fragments+=n/5;
}
int event_type_for_day(int64_t now){ return int((now/86400)%7); }
std::string event_period_key(const EventInfo& e,int64_t now){
  int64_t bucket=e.days>=14?(now/(86400*14)):e.days>=7?(now/(86400*7)):(now/86400);
  return fmt::format("{}:{}",e.id,bucket);
}
std::vector<const EventInfo*> active_events(int64_t now){
  // Always one daily, one weekly and one seasonal chain active.
  std::vector<const EventInfo*> out; int64_t day=now/86400;
  auto pick=[&](const char* track,int64_t salt){ std::vector<const EventInfo*> pool; for(auto& e:event_catalog()) if(std::string(e.track)==track) pool.push_back(&e); if(!pool.empty()) out.push_back(pool[size_t((day+salt)%int64_t(pool.size()))]); };
  pick("quotidien",0); pick("hebdomadaire",day/7); pick("saison",day/14); return out;
}
void event_bump(const std::string& kind,int64_t now,int n=1){
  std::string day=day_string(now);
  if(g.event_day!=day){g.event_day=day;g.event_progress=0;g.event_claimed=false;}
  int t=event_type_for_day(now);
  bool match=(t==0&&kind=="battle")||(t==1&&kind=="capture")||(t==2&&kind=="dungeon")||(t==3&&kind=="hatch")||(t==4&&kind=="explore")||(t==5&&kind=="breed")||(t==6&&kind=="collect");
  if(match) g.event_progress+=n;
  for(auto* e:active_events(now)) if(kind==e->kind || (std::string(e->kind)=="battle"&&kind=="dungeon") || (std::string(e->kind)=="explore"&&kind=="travel")) g.event_progress_map[event_period_key(*e,now)]+=n;
}
int bot_level(const BotInfo& b,int64_t now){
  int64_t day=now/86400; int xp=g.bot_xp.count(b.id)?g.bot_xp.at(b.id):0;
  return std::clamp(b.base_level+int((day+int(b.id[0]))%9)+xp/120,1,60);
}
int bot_power(const BotInfo& b,int64_t now){ int lv=bot_level(b,now); return 180+lv*95+int(hash64(uint64_t(lv*131+b.element*17+b.id[0]))%420); }
std::string item_name(const std::string& id){
  static const std::map<std::string,std::string> names={{"carte_soin","Carte Soin Leaf"},{"carte_bouclier","Carte Bouclier Leaf"},{"carte_tempete","Carte Tempête"},{"carte_terrain","Carte Terrain"},{"equipement_aile","Aile renforcée"},{"equipement_griffe","Griffe polie"},{"equipement_coeur","Cœur endurant"},{"rune_force","Rune de force"},{"rune_endurance","Rune d'endurance"},{"rune_vitesse","Rune de vitesse"},{"rune_chance","Rune de chance"},{"fossile","Fossile rare"},{"perle","Perle des marées"},{"minerai","Minerai astral"}};
  auto it=names.find(id); if(it!=names.end()) return it->second; auto* d=find_decor(id); return d?d->name:id;
}
int item_value(const std::string& id){
  if(id.rfind("carte_",0)==0) return 180; if(id.rfind("rune_",0)==0) return 650; if(id.rfind("equipement_",0)==0) return 800;
  if(id=="fossile") return 900; if(id=="perle") return 500; if(id=="minerai") return 700; auto* d=find_decor(id); return d?d->cost:250;
}
void add_item(const std::string& id,int n=1){ if(n>0) g.inventory[id]+=n; }
bool take_item(const std::string& id,int n=1){ if(g.inventory[id]<n) return false; g.inventory[id]-=n; if(g.inventory[id]==0) g.inventory.erase(id); return true; }
json market_offers(int64_t now){
  json out=json::array(); int64_t day=now/86400;
  static const char* kinds[]={"item","decor","egg","fragments","dragon_trade","item","decor","auction"};
  static const char* items[]={"carte_soin","rune_force","equipement_aile","fossile","carte_tempete","rune_endurance","perle","equipement_coeur","carte_bouclier","minerai","rune_chance","carte_terrain"};
  for(int i=0;i<12;++i){
    uint64_t h=hash64(uint64_t(day*1009+i*9176+44)); const BotInfo& bot=bot_catalog()[h%bot_catalog().size()];
    std::string kind=kinds[i%8]; std::string item=items[h%12]; const Species& sp=catalog()[(h/13)%int(catalog().size())];
    if(kind=="decor") item=decor_catalog()[(h/7)%decor_catalog().size()].id;
    int base=kind=="egg"?700+sp.rarity*450:kind=="dragon_trade"?0:kind=="fragments"?500:item_value(item);
    int demand=70+int(h%90); int price=std::max(40,base*demand/100);
    std::string id=fmt::format("offre-{}-{}",day,i);
    auto sp_titles=titles_for_species(sp); int title_bonus=titles_trade_bonus(sp_titles);
    if(kind=="egg"||kind=="dragon_trade") price=price*(100+title_bonus)/100;
    out.push_back({{"id",id},{"kind",kind},{"item",item},{"item_name",kind=="egg"||kind=="dragon_trade"?sp.name:item_name(item)},
      {"titles",titles_json(sp_titles)},{"main_title",main_title(sp_titles)},{"title_trade_bonus",title_bonus},
      {"bot_desire",std::min(100,20+title_bonus/2)},
      {"species",sp.id},{"species_name",sp.name},{"rarity",sp.rarity},{"exclusive",sp.exclusive},{"exclusivity",sp.exclusivity_type},
      {"bot_id",bot.id},{"bot_name",bot.name},{"personality",bot.personality},{"price",price},{"demand",demand},
      {"want",kind=="dragon_trade"?fmt::format("Un dragon {} ou rareté {}+",kElements[sp.element].name,std::max(0,sp.rarity-1)):fmt::format("Cherche : {}",item_name(items[(h/29)%12]))},
      {"sold",g.market_sold.count(id)>0},{"value",base},{"ends_in",86400-(now%86400)}});
  }
  return out;
}
int xp_for_level(int level) { return 40 + level * 35; }
void gain_player_xp(int xp) {
  xp = effective_player_xp(xp);  // bonus XP de l'île thématique courante (5.0)
  { int bond=0; for(auto& d:g.dragons) if(d.companion) bond=std::max(bond,d.bond);
    int pct=std::min(10,bond/20); // 30.0 : lien du familier, +1% XP par niveau de lien (max +10%)
    if(pct>0) xp=int((int64_t(xp)*(100+pct)+99)/100); }
  xp = int((int64_t(xp)*deck_multiplier_x100("xp")+99)/100); // deck pets 8.0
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
  g.dragons[0].companion=true; auto_deck();
  for(auto& d:g.dragons) discover_species(d.species);
  ensure_islands();
  g.decor_inventory["arbre"]=2; g.decor_inventory["rocher"]=2; g.decor_inventory["fontaine"]=1;
  g.inventory["carte_soin"]=2; g.inventory["carte_bouclier"]=1; g.discovered_nodes.push_back("0,0"); g.visited_nodes.push_back("0,0");
  g_started = true;
}

// Offline / elapsed production, capped at 8 hours.
void tick(int64_t now) {
  if (!g_started) new_game(now);
  complete_constructions(now);
  if (g.last_seen == 0) g.last_seen = now;
  int64_t elapsed = std::clamp<int64_t>(now - g.last_seen, 0, 8 * 3600);
  if (elapsed >= 60) {
    int64_t minutes = elapsed / 60;
    int64_t gold_gain = 0;
    for (auto& d : g.dragons) {
      if (d.habitat >= 0 && d.habitat < 10) {
        int64_t gain = minutes * dragon_income_base_min(d) *
                       (100 + current_themed_income_pct() + tower_income_pct(d.habitat)
                        + weather48_pct(d.habitat, now)) / 100; // 48 météo réelle
        gain = gain * deck_multiplier_x100("gold") / 100; // deck pets 8.0
        int64_t room = std::max<int64_t>(0, habitat_bank_cap(d.habitat) - g.habitat_bank[d.habitat]);
        int64_t stored = std::min(gain, room);
        g.habitat_bank[d.habitat] += stored; gold_gain += stored;
      }
    }
    int64_t food_gain = minutes * (2 + building_level("ferme") * 3);
    g.gold += gold_gain;
    g.food += food_gain;
    if (gold_gain || food_gain)
      logger()->info("Production habitats : {} or en bulles à collecter, +{} nourriture", gold_gain, food_gain);
    g.last_seen = now - (elapsed % 60);
  }
}


// ---- LeafDragons 8.0 : boutique d'œufs (mécanique générique, chances exactes) ----
struct EggShopInfo{
  std::string id,name,desc,kind,category,background,background_name; int era=0,element=0,themed=-1,quality=0;
  int64_t cost_gold=0,cost_gems=0; int required_deck_power=0; bool limited=false;
};
std::vector<EggShopInfo> egg_shop_catalog(int64_t now){
  std::vector<EggShopInfo> out;
  for(int era=0;era<8;++era){
    EggShopInfo e; e.id=fmt::format("oeuf_era_{}",era);
    e.name=fmt::format("Œuf {}",era_names()[era]); e.kind="era"; e.category="Ères"; e.background=fmt::format("era_{}",era); e.background_name=fmt::format("Décor {}",era_names()[era]); e.era=era; e.element=(era*3)%10;
    e.quality=era*2; e.cost_gold=250+era*era*180+era*250;
    e.required_deck_power=era==0?0:450+era*420;
    e.desc=fmt::format("Pets de l'ère {} : index, shiny, géants et secret possibles.",era_names()[era]);
    out.push_back(e);
  }
  static const int themed_element[8]={2,5,0,3,7,8,2,6};
  for(int i=0;i<8;++i){
    EggShopInfo e; e.id=fmt::format("oeuf_ile_{}",i);
    e.name=fmt::format("Œuf {}",kThemedIslands[i].theme_name); e.kind="ile"; e.category="Îles"; e.background=fmt::format("ile_{}",i); e.background_name=fmt::format("Décor {}",kThemedIslands[i].name); e.themed=i;
    e.element=themed_element[i]; e.era=i; e.quality=2+i*2; e.cost_gold=450+i*i*220+i*350;
    e.required_deck_power=i==0?300:600+i*380;
    e.desc=fmt::format("Pets {} de l'île {}, multiplicateurs de deck à collectionner.",kElements[e.element].name,kThemedIslands[i].name);
    out.push_back(e);
  }
  int64_t week=now/(86400*7);
  EggShopInfo ev; ev.id="oeuf_evenement"; ev.name="Œuf Mystère de la semaine"; ev.kind="evenement";
  ev.era=int(week%8); ev.element=int((week*3)%10); ev.quality=16; ev.cost_gems=5;
  ev.required_deck_power=1600; ev.limited=true;
  ev.desc=fmt::format("Édition limitée {} • {} : variante limitée, shiny et secret renforcés.",era_names()[ev.era],kElements[ev.element].name);
  ev.category="Événements"; ev.background="evenement_semaine"; ev.background_name="Fête du royaume";
  out.push_back(ev);
  // LeafDragons 10.0 : beaucoup plus d'œufs, chacun avec son fond de décor.
  for(int el=0;el<10;++el){ EggShopInfo e; e.id=fmt::format("oeuf_element_{}",el);
    e.name=fmt::format("Œuf {}",kElements[el].name); e.kind="element"; e.category="Éléments";
    e.background=fmt::format("element_{}",el); e.background_name=fmt::format("Sanctuaire {}",kElements[el].name);
    e.element=el; e.era=el%8; e.quality=4+el; e.cost_gold=700+el*el*90+el*160;
    e.required_deck_power=250+el*180;
    e.desc=fmt::format("Créatures {} ou hybrides {}, arbre d'évolution complet pour chacune.",kElements[el].name,kElements[el].name);
    out.push_back(e); }
  struct DecorEgg{const char* id;const char* name;const char* bg;int element;int quality;int64_t gold;};
  static const DecorEgg decor_eggs[]={
    {"oeuf_decor_prairie","Œuf Prairie fleurie","prairie_fleurie",2,5,900},
    {"oeuf_decor_volcan","Œuf Caldeira rouge","caldeira_rouge",0,9,2600},
    {"oeuf_decor_abysses","Œuf Abysses bleues","abysses_bleues",1,10,3400},
    {"oeuf_decor_ciel","Œuf Îles du ciel","iles_du_ciel",4,11,4300},
    {"oeuf_decor_cristal","Œuf Grotte de prisme","grotte_prisme",8,13,6200}};
  for(auto& d:decor_eggs){ EggShopInfo e; e.id=d.id; e.name=d.name; e.kind="decor";
    e.category="Décors"; e.background=d.bg; e.background_name=d.name; e.element=d.element;
    e.era=d.quality%8; e.quality=d.quality; e.cost_gold=d.gold;
    e.required_deck_power=500+d.quality*140;
    e.desc="Œuf lié à son décor : fond propre, variantes assorties et titres attrayants possibles.";
    out.push_back(e); }
  int64_t day=now/86400, season=(now/(86400*30))%4;
  static const char* season_names[]={"Printemps Leaf","Été solaire","Automne doré","Hiver de givre"};
  struct EventEgg{std::string id,name,bg,desc;int element,quality;int64_t gems;};
  std::vector<EventEgg> events={
    {"oeuf_evenement_jour","Œuf du jour","fete_jour","Nouveau décor et pool chaque jour, sans argent réel.",int(day%10),13,3},
    {"oeuf_saison","Œuf "+std::string(season_names[season]),"saison","Œuf de saison à décor changeant, titres saisonniers possibles.",int((season*3+2)%10),14,6},
    {"oeuf_festival","Œuf Festival Leaf","festival_leaf","Festival du royaume : confettis, variantes limitées et pitié conservée.",6,15,8},
    {"oeuf_nuit","Œuf Nuit étoilée","nuit_etoilee","Portail nocturne : formes secrètes et shiny renforcés.",7,15,8}};
  for(auto& d:events){ EggShopInfo e; e.id=d.id; e.name=d.name; e.kind="evenement";
    e.category="Événements"; e.background=d.bg; e.background_name=d.name; e.element=d.element;
    e.era=int((day+d.element)%8); e.quality=d.quality; e.cost_gems=d.gems; e.limited=true;
    e.required_deck_power=1200+d.quality*60; e.desc=d.desc; out.push_back(e); }
  struct ExEgg{const char* id;const char* name;const char* bg;const char* desc;int element;int quality;int64_t gems;};
  static const ExEgg ex_eggs[]={
    {"oeuf_exclusif_donjon","Œuf Exclusif Donjon","donjon_exclusif","Réservé aux explorateurs : titres Donjon et formes rares.",7,15,10},
    {"oeuf_exclusif_guilde","Œuf Exclusif Guilde","guilde_exclusive","Réservé à la guilde : titres Guilde, compagnons et auras.",8,15,10},
    {"oeuf_exclusif_tournoi","Œuf Exclusif Tournoi","tournoi_exclusif","Réservé aux champions : titres Champion et variantes de prestige.",6,16,12}};
  for(auto& d:ex_eggs){ EggShopInfo e; e.id=d.id; e.name=d.name; e.kind="exclusif";
    e.category="Exclusifs"; e.background=d.bg; e.background_name=d.name; e.element=d.element;
    e.era=7; e.quality=d.quality; e.cost_gems=d.gems; e.limited=true;
    e.required_deck_power=2200; e.desc=d.desc; out.push_back(e); }
  EggShopInfo secret; secret.id="oeuf_secret"; secret.name="Œuf Secret du Cœur Leaf";
  secret.kind="secret"; secret.category="Secrets"; secret.background="coeur_leaf_secret";
  secret.background_name="Cœur Leaf"; secret.element=9; secret.era=7; secret.quality=16;
  secret.cost_gems=15; secret.required_deck_power=3500; secret.limited=true;
  secret.desc="Le plus rare : secret, mythique, géant et titres exceptionnels possibles.";
  out.push_back(secret);
  return out;
}
const EggShopInfo* find_egg_shop(const std::string& id,int64_t now,EggShopInfo& storage){
  for(auto& e:egg_shop_catalog(now)) if(e.id==id){ storage=e; return &storage; }
  return nullptr;
}
bool egg_shop_unlocked(const EggShopInfo& e){
  if(e.kind=="era") return e.era>=0&&e.era<8&&g.era_unlocked[e.era];
  if(e.kind=="ile") return e.themed>=0&&e.themed<8&&g.themed_unlocked[e.themed];
  if(e.id=="oeuf_exclusif_donjon") return g.dungeons_won>0||g.dungeon_sweeps>0;
  if(e.id=="oeuf_exclusif_guilde") return g.guild_donations>0||g.guild_xp>0;
  if(e.id=="oeuf_exclusif_tournoi") return g.tournament_wins>0||g.arena_wins>=3;
  if(e.kind=="secret") return deck_power_total()>=e.required_deck_power;
  return true;
}
std::vector<const Species*> egg_pool(const EggShopInfo& e,int rarity=-1){
  std::vector<const Species*> out;
  for(auto& sp:catalog()){
    bool match=e.kind=="era"?sp.era==e.era
      :e.kind=="element"||e.kind=="ile"||e.kind=="decor"?(sp.element==e.element||sp.element2==e.element)
      :e.kind=="exclusif"?(sp.exclusive&&(sp.element==e.element||sp.rarity>=3))
      :e.kind=="secret"?(sp.rarity>=3||sp.exclusive)
      :(sp.era==e.era||sp.element==e.element);
    if(match&&(rarity<0||sp.rarity==rarity)) out.push_back(&sp);
  }
  if(out.empty()&&rarity>=0) return egg_pool(e,-1);
  if(out.empty()) for(auto& sp:catalog()) if(rarity<0||sp.rarity==rarity) out.push_back(&sp);
  return out;
}
// Chances en pour-mille (somme exacte 1000), pitié et chance incluses.
std::array<int,6> egg_outcome_chances(const EggShopInfo& e,bool use_luck){
  int q=std::clamp(e.quality,0,16);
  std::array<double,6> w={560.0-380.0*q/16,260.0+40.0*q/16,120.0+160.0*q/16,
                          45.0+115.0*q/16,14.0+51.0*q/16,1.0+14.0*q/16};
  if(use_luck){ w[2]*=1.35; w[3]*=1.55; w[4]*=1.8; w[5]*=2.2; }
  int pity=g.egg_pity.count(e.id)?g.egg_pity.at(e.id):0;
  int legend_pity=g.egg_pity.count(e.id+":legende")?g.egg_pity.at(e.id+":legende"):0;
  if(legend_pity>=99){ w={0,0,0,0,w[4],w[5]}; }
  else if(pity>=29){ w={0,0,0,w[3],w[4],w[5]}; }
  double total=0; for(double x:w) total+=x;
  std::array<int,6> out{}; int assigned=0;
  std::vector<std::pair<double,int>> remainders;
  for(int i=0;i<6;++i){ double exact=w[i]*1000.0/total; out[i]=int(exact); assigned+=out[i]; remainders.push_back({exact-out[i],i}); }
  std::sort(remainders.begin(),remainders.end(),[](auto& a,auto& b){return a.first>b.first;});
  for(int i=0;assigned<1000&&i<6;++i){ out[remainders[i].second]++; assigned++; }
  return out;
}
std::string egg_result_encode(const std::string& egg_id,const Species* sp,bool shiny,int size_tier,bool secret,int64_t now,int dragon_id){
  return fmt::format("{}|{}|{}|{}|{}|{}|{}",egg_id,sp?sp->id:"",shiny?1:0,size_tier,secret?1:0,now,dragon_id);
}
json egg_result_json(const std::string& encoded){
  std::vector<std::string> parts; std::string cur;
  for(char c:encoded){ if(c=='|'){parts.push_back(cur);cur.clear();} else cur+=c; } parts.push_back(cur);
  while(parts.size()<7) parts.push_back("");
  const Species* sp=find_species(parts[1]);
  return {{"egg_id",parts[0]},{"species",parts[1]},{"species_name",sp?sp->name:"Pet"},
          {"element",sp?sp->element:0},{"rarity",sp?sp->rarity:0},{"rarity_name",sp?rarity_name(sp->rarity):""},
          {"shiny",parts[2]=="1"},{"size_tier",std::atoi(parts[3].c_str())},
          {"size_name",pet_size_name(std::atoi(parts[3].c_str()))},{"secret",parts[4]=="1"},
          {"at",std::atoll(parts[5].c_str())},{"dragon_id",std::atoi(parts[6].c_str())}};
}
json egg_shop_json(int64_t now){
  json eggs=json::array();
  static const char* outcome_names[]={"Commun","Rare","Épique","Mythique","Légendaire","Secret"};
  for(auto& e:egg_shop_catalog(now)){
    bool use_luck=g.egg_luck_charges>0;
    auto chances=egg_outcome_chances(e,use_luck);
    json outcomes=json::array();
    for(int i=0;i<6;++i) outcomes.push_back({{"name",outcome_names[i]},{"rarity",std::min(i,4)},
      {"secret",i==5},{"chance_per_mille",chances[i]},{"chance_pct",chances[i]/10.0}});
    auto pool=egg_pool(e);
    json sample=json::array(); std::unordered_set<std::string> seen;
    // Échantillon lisible : meilleurs représentants de chaque rareté + rotation.
    for(int rarity=4;rarity>=0&&int(sample.size())<12;--rarity){
      auto rp=egg_pool(e,rarity);
      for(size_t k=0;k<rp.size()&&int(sample.size())<12;k+=std::max<size_t>(1,rp.size()/3)){
        const Species* sp=rp[(k+size_t(now/86400))%rp.size()];
        if(seen.insert(sp->id).second)
          sample.push_back({{"species",sp->id},{"name",sp->name},{"element",sp->element},
            {"rarity",sp->rarity},{"rarity_name",rarity_name(sp->rarity)},
            {"archetype_name",sp->archetype_name},{"era_name",era_names()[sp->era]},
            {"discovered",std::find(g.discovered.begin(),g.discovered.end(),sp->id)!=g.discovered.end()}});
        if(int(sample.size())>=12) break;
      }
    }
    eggs.push_back({{"id",e.id},{"name",e.name},{"desc",e.desc},{"kind",e.kind},{"category",e.category},{"background",e.background},{"background_name",e.background_name},{"era",e.era},
      {"era_name",era_names()[e.era]},{"element",e.element},{"element_name",kElements[e.element].name},
      {"themed",e.themed},{"quality",e.quality},{"cost_gold",e.cost_gold},{"cost_gems",e.cost_gems},
      {"required_deck_power",e.required_deck_power},{"unlocked",egg_shop_unlocked(e)},
      {"limited",e.limited},{"pool_count",int(pool.size())},{"sample",sample},{"outcomes",outcomes},
      {"pity_epic",g.egg_pity.count(e.id)?g.egg_pity.at(e.id):0},{"pity_epic_at",30},
      {"pity_legend",g.egg_pity.count(e.id+":legende")?g.egg_pity.at(e.id+":legende"):0},{"pity_legend_at",100},
      {"shiny_chance_per_mille",10+e.quality+(use_luck?10:0)},
      {"giant_chance_per_mille",25},{"mega_chance_per_mille",2}});
  }
  json history=json::array(),last=json::array();
  for(auto& h:g.egg_history) history.push_back(egg_result_json(h));
  for(auto& h:g.egg_last_results) last.push_back(egg_result_json(h));
  return {{"eggs",eggs},{"luck_charges",g.egg_luck_charges},{"auto_hatch",g.egg_auto_hatch},
          {"opened",g.eggs_opened},{"history",history},{"last_results",last},
          {"event_ends_in",86400*7-(now%(86400*7))}};
}
json index_progress_json(){
  std::unordered_set<std::string> discovered(g.discovered.begin(),g.discovered.end());
  std::unordered_set<std::string> owned; for(auto& d:g.dragons) owned.insert(d.species);
  std::array<int,8> era_disc{},era_total{}; std::array<int,10> el_disc{},el_total{};
  std::array<int,5> rar_disc{},rar_total{}; std::array<int,50> kind_disc{},kind_total{};
  std::unordered_set<int> archetypes;
  for(auto& sp:catalog()){
    bool disc=discovered.count(sp.id)>0;
    era_total[sp.era]++; el_total[sp.element]++; rar_total[std::clamp(sp.rarity,0,4)]++; kind_total[sp.creature_kind]++;
    if(disc){ era_disc[sp.era]++; el_disc[sp.element]++; rar_disc[std::clamp(sp.rarity,0,4)]++;
      kind_disc[sp.creature_kind]++; archetypes.insert(sp.archetype_id); }
  }
  auto groups=[&](auto& disc,auto& total,auto names){
    json out=json::array();
    for(size_t i=0;i<disc.size();++i) out.push_back({{"id",int(i)},{"name",names(i)},
      {"discovered",disc[i]},{"total",total[i]},{"pct",total[i]?disc[i]*100/total[i]:0}});
    return out;
  };
  json rewards=json::array();
  static const int thresholds[]={10,50,100,250,500,1000,1500,2000};
  for(int t:thresholds){
    std::string id=fmt::format("index_{}",t);
    bool claimed=std::find(g.index_rewards_claimed.begin(),g.index_rewards_claimed.end(),id)!=g.index_rewards_claimed.end();
    rewards.push_back({{"id",id},{"threshold",t},{"claimed",claimed},
      {"available",int(discovered.size())>=t&&!claimed},
      {"reward_gold",t*8},{"reward_gems",std::max(2,t/100)},{"reward_luck",std::max(1,t/250)}});
  }
  return {{"discovered",int(discovered.size())},{"owned_species",int(owned.size())},
    {"total_species",int(catalog().size())},{"archetypes_discovered",int(archetypes.size())},
    {"total_archetypes",1000},
    {"by_era",groups(era_disc,era_total,[](int i){return std::string(era_names()[i]);})},
    {"by_element",groups(el_disc,el_total,[](int i){return std::string(kElements[i].name);})},
    {"by_rarity",groups(rar_disc,rar_total,[](int i){return std::string(rarity_name(i));})},
    {"by_kind",groups(kind_disc,kind_total,[](int i){return creature_kinds()[i];})},
    {"rewards",rewards}};
}
json deck_json(){
  json slots=json::array({-1,-1,-1,-1,-1,-1});
  for(auto* d:deck_dragons()) slots[d->deck_slot]=d->id;
  return {{"slots",slots},{"max_slots",6},{"power",deck_power_total()},
    {"multipliers",{{"gold",deck_multiplier_x100("gold")},{"gems",deck_multiplier_x100("gems")},
                    {"xp",deck_multiplier_x100("xp")},{"combat",deck_multiplier_x100("combat")}}}};
}


// ---- LeafDragons 15.0 : monde ouvert, aventure méthodique, forge, cartes ----
int adventure15_total_stars(){int t=0;for(auto& kv:g.adventure15_stars)t+=kv.second;return t;}
json adventure15_json(){
  json chapters=json::array();
  int start=std::max(1,g.adventure_chapter-2);
  for(int ch=start;ch<start+6;++ch){json nodes=json::array();int cs=0;
    for(int n=1;n<=12;++n){std::string key=fmt::format("{}-{}",ch,n);
      int st=g.adventure15_stars.count(key)?g.adventure15_stars.at(key):0;cs+=st;
      bool unlocked=(ch<g.adventure_chapter)||(ch==g.adventure_chapter&&n<=g.adventure_node);
      nodes.push_back({{"chapter",ch},{"node",n},{"stars",st},{"unlocked",unlocked},
        {"boss",n%4==0},{"power",180+ch*95+n*38},{"reward_gold",160+ch*55+n*22}});}
    chapters.push_back({{"chapter",ch},{"name",fmt::format("Chapitre {} — {}",ch,
      ch%6==1?"Prairies Mythiques":ch%6==2?"Forêt Multiverse":ch%6==3?"Volcans Anciens":
      ch%6==4?"Abysses Cristal":ch%6==5?"Cimes Célestes":"Royaume des Titans")},
      {"stars",cs},{"max_stars",36},{"nodes",nodes}});}
  return {{"chapter",g.adventure_chapter},{"node",g.adventure_node},
    {"total_stars",adventure15_total_stars()},{"visible_max_stars",216},
    {"chapters",chapters},{"quasi_infinite",true},
    {"note","Grille méthodique chapitres x 12 noeuds, étoiles sans plafond pratique."}};
}
json openworld15_json(int64_t now){
  const Species* wild=g.wild_species.empty()?nullptr:find_species(g.wild_species);
  int next_id=int(g.islands.size());
  json islands=json::array();
  for(int i=0;i<25;++i){bool owned=false;for(auto& isl:g.islands)if(isl.id==i)owned=true;
    islands.push_back({{"id",i},{"name",island_name_for(i)},{"owned",owned},
      {"next",i==next_id},{"cost_gems",island_gem_cost(i)},
      {"req_level",0},{"buyable_direct",!owned},{"theme",island_info(i).theme}});} // 37 direct
  return {{"wild_species",g.wild_species},{"wild_name",wild?wild->name:"Aucun pet sauvage"},
    {"wild_element",wild?wild->element:-1},{"wild_level",g.wild_level},
    {"wild_hp",g.wild_hp},{"wild_max_hp",g.wild_max_hp},
    {"wild_animation",g.wild_animation},{"captures",g.wild_captures},{"wins",g.wild_wins},
    {"capture_chance_pct",wild?std::clamp(72-g.wild_level-(g.wild_max_hp?g.wild_hp*35/std::max(1,g.wild_max_hp):0),8,95):0},
    {"islands",islands},{"islands_owned",int(g.islands.size())},{"islands_total",25},
    {"openworld_bought",g.openworld_islands_bought},
    {"note","Monde ouvert 3D : pets sauvages animés, capture, compagnons et achat d'îles sur place, sans port."}};
}
json forge15_json(){
  static const char* ids[]={"pet","arme","armure","amulette","monture","familier"};
  static const char* names[]={"Forge de pet","Arme du héros","Armure du héros","Amulette mythique","Monture","Familier"};
  json items=json::array();int power=0;
  for(int i=0;i<6;++i){int lvl=g.forge15_levels.count(ids[i])?g.forge15_levels.at(ids[i]):0;power+=lvl*(i==0?55:38);
    items.push_back({{"id",ids[i]},{"name",names[i]},{"level",lvl},
      {"cost_gold",int64_t(350*std::pow(1.65,std::min(lvl,40)))},
      {"cost_tools",4+lvl*2},{"power",lvl*(i==0?55:38)}});}
  static const char* styles[]={"Chevalier Leaf","Dresseur sauvage","Mage cristal","Capitaine ciel","Gardien forêt","Prince multiverse","Forgeron royal","Chasseur mythique","Oracle étoiles","Pirate des nuages","Titan apprenti","Légende Leaf"};
  static const char* colors[]={"Vert Leaf","Bleu ciel","Rouge volcan","Violet cristal","Or royal","Noir ombre","Rose bonbon","Turquoise abysses","Blanc céleste","Orange soleil","Argent lune","Arc-en-ciel"};
  static const char* titles[]={"Nouveau dresseur","Ami des pets","Gardien du royaume","Maître des îles","Champion de guilde","Héros du monde","Forgeron légendaire","Domptteur mythique","Roi des tournois","Légende vivante","Souverain multiverse","Leaf Éternel"};
  return {{"items",items},{"power",power},{"character_style",g.character_style},
    {"character_style_name",styles[g.character_style]},{"character_color",g.character_color},
    {"character_color_name",colors[g.character_color]},{"character_title",g.character_title},
    {"character_title_name",titles[g.character_title]},
    {"note","Forge pets/équipements et personnage personnalisable, niveau royaume et guilde."}};
}
json cards15_json(){
  return {{"td_level",g.td15_level},{"td_power",formation_power12()+g.td15_level*70},
    {"arena_level",g.arena_card15_level},{"arena_power",formation_power12()+g.arena_card15_level*75},
    {"tournament_wins",g.tournament15_wins},{"boss_war_damage",g.boss_war15_damage},
    {"kingdom_visits",g.kingdom_visits15},{"replays",g.replays15},
    {"note","Tower defense et arène à cartes simulées hors ligne, déploiement par cartes."}};
}
json breed_catalog15_json(int64_t now){
  json combos=json::array();
  // Index des combinaisons par éléments + événements actifs (chances affichées).
  for(int a=0;a<10;++a)for(int b=a;b<10;++b){
    int rare=std::clamp(4+((a*7+b*11)%18)+(a==b?3:0),3,28);
    combos.push_back({{"element_a",a},{"element_b",b},
      {"label",fmt::format("{} x {}",kElements[a].name,kElements[b].name)},
      {"common_pct",100-rare},{"rare_pct",rare},
      {"event_bonus_pct",((now/86400+a+b)%5==0)?8:0},
      {"required",fmt::format("Parents {} et {}, niveau 5+, lien 30+",kElements[a].name,kElements[b].name)}});}
  json events=json::array();
  for(auto* e:active_events(now))events.push_back({{"name",e->name},{"kind",e->kind},
    {"desc",e->desc},{"bonus_pct",std::string(e->kind)=="breed"?8:0}});
  return {{"combos",combos},{"events",events},{"relaunch_count",g.breed_relaunch_count},
    {"note","Index des combinaisons : résultats et chances avant de lancer, événements selon parents."}};
}

json extras15_json(int64_t now){
  int64_t day=now/86400;
  static const char* kinds[]={"Raids","Ombre (shadow)","Méga-raid","Heure de raid","Spotlight","Découvertes du jour","Festival"};
  json cal=json::array();
  for(int i=0;i<7;++i)cal.push_back({{"day_offset",i},{"kind",kinds[(day+i)%7]},
    {"label",fmt::format("{} {}",i==0?"Aujourd'hui":i==1?"Demain":fmt::format("J+{}",i),kinds[(day+i)%7])},
    {"bonus_pct",10+int((day+i)%5)*5}});
  json lanes=json::array();
  static const char* lane_names[]={"Voie gauche","Voie centrale","Voie droite"};
  for(int i=0;i<3;++i)lanes.push_back({{"name",lane_names[i]},{"tower_hp",900+g.arena_card15_level*60+i*120},
    {"enemy_power",240+g.arena_card15_level*48+i*35}});
  json hand=json::array();
  static const char* card_names[]={"Gardien Leaf","Éclair vif","Bélier cristal","Soigneuse lune","Dragonnet feu","Mur vivant","Fée des brumes","Titan apprenti"};
  static const char* rar[]={"Commun","Rare","Épique","Légendaire"};
  for(int i=0;i<8;++i){int idx=int((day*3+i)%8);
    hand.push_back({{"id",fmt::format("carte{}",idx)},{"name",card_names[idx]},
      {"rarity",rar[idx%4]},{"cost",1+idx%5},{"owned",g.card_collection15.count(fmt::format("carte{}",idx))?g.card_collection15.at(fmt::format("carte{}",idx)):0},
      {"price_gold",180+idx*90}});}
  json shop=json::array();
  for(int i=0;i<6;++i){int idx=int((day+i*2)%8);
    shop.push_back({{"id",fmt::format("carte{}",idx)},{"name",card_names[idx]},{"rarity",rar[idx%4]},
      {"price_gold",180+idx*90},{"quantity",1+i%3}});}
  json war=json::array();
  for(int i=0;i<10;++i)war.push_back({{"node",i+1},{"stars",i<4?3:i<7?2:i<9?1:0},
    {"power",300+i*85},{"scouted",i<6}});
  json leagues=json::array();
  static const char* divs[]={"Bronze","Argent","Or","Cristal","Légende"};
  for(int i=0;i<5;++i)leagues.push_back({{"name",divs[i]},{"division",3-i%3},
    {"loot_bonus_pct",i*12},{"points_needed",i*400}});
  json roster=json::array();
  for(auto* d:deck_dragons()){const Species* sp=find_species(d->species);
    roster.push_back({{"id",d->id},{"name",d->name},{"species",sp?sp->name:""},
      {"level",d->level},{"medals",std::min(12,d->level/4+(d->shiny?2:0))},
      {"rank",d->rank},{"grade",d->grade},{"slot",d->deck_slot}});}

  json relics=json::array();
  static const char* relic_names[]={"Corne ancienne","Écaille soleil","Plume tempête","Cristal abysses","Œil de titan","Griffe comète","Cœur de forêt","Larme de lune","Rune du vent","Sceau royal","Fleur éternelle","Dent de volcan","Perle des marées","Aile d'argent","Pierre d'étoile","Masque multiverse","Clé des îles","Couronne Leaf"};
  static const char* relic_groups[]={"Dragons","Éléments","Mythologie","Royaume"};
  for(int i=0;i<18;++i)relics.push_back({{"name",relic_names[i]},{"group",relic_groups[i%4]},
    {"rarity",rar[i%4]},{"stat_bonus_pct",2+i},{"owned",i<g.relics15%19},
    {"effect",fmt::format("+{}% puissance, effet original Leaf",2+i)},
    {"lore","Relique originale du royaume Leaf, lore à découvrir en jouant."}});
  static const char* emblems[]={"Dragon Leaf","Aile cristal","Couronne forêt","Flamme douce","Lune des marées","Étoile multiverse","Gardien titan","Fée des brumes","Volcan royal","Rivière argent","Soleil levant","Souverain Leaf"};
  return {{"calendar",cal},{"lanes",lanes},{"hand",hand},{"next_card",hand[0]},
    {"elixir",10},{"hero",{{"level",g.hero_level},{"power",formation_power12()+g.hero_level*40},
      {"hp",800+g.hero_level*90},{"attack",90+g.hero_level*14},{"defense",60+g.hero_level*10},
      {"skills",json::array({{{"name","Frappe Leaf"},{"level",1+g.hero_level/5}},
        {{"name","Bouclier cristal"},{"level",1+g.hero_level/7}},
        {{"name","Soin de lune"},{"level",1+g.hero_level/9}}})}}},
    {"altar",{{"cost_x1_gems",12},{"cost_x3_gems",32},
      {"chances",json::array({{{"rarity","Rare"},{"pct",62}},{{"rarity","Épique"},{"pct",28}},
        {{"rarity","Légendaire"},{"pct",9}},{{"rarity","Mythique"},{"pct",1}}})},
      {"summons",g.summons15}}},
    {"clan_war",{{"map",war},{"attacks_left",std::max(0,2-g.clan_attacks_used15%3)},
      {"stars_total",21},{"note","Guerre de clan simulée hors ligne : scout, attaques et replays."}}},
    {"card_shop",shop},{"leagues",leagues},{"roster",roster},
    {"chest",{{"crowns",g.crowns15},{"ready",g.chest_ready15},{"opens",g.chest_opens15},
      {"rewards",g.chest_rewards15},
      {"preview","Cartes x3-x8, or, gemmes selon couronnes"}}},
    {"elite_defense",{{"name","Tour élite Leaf"},{"level",g.td15_level},
      {"hp",1200+g.td15_level*140},{"dps",85+g.td15_level*16},{"zone","Zone centrale"},
      {"speed","Rapide"},{"targets","Sol + air"},{"range",6+g.td15_level/3}}},
    {"siege",{{"name","Machine de siège Leaf"},{"level",g.siege15_level},
      {"hp_before",900+g.siege15_level*160},{"hp_after",900+(g.siege15_level+1)*160},
      {"dps_before",70+g.siege15_level*18},{"dps_after",70+(g.siege15_level+1)*18},
      {"cost_gold",500+g.siege15_level*220},{"time_seconds",60+g.siege15_level*30},
      {"hammer_cost",2+g.siege15_level}}},
    {"reward_choice",json::array({
      {{"id","carte1"},{"name","Éclair vif"},{"rarity","Rare"},{"progress","Nouvelle carte"}},
      {{"id","carte3"},{"name","Soigneuse lune"},{"rarity","Épique"},{"progress","Progression +2"}}})},
    {"arena_field",{{"towers",4},{"bridges",2},{"river",true},{"elixir",10},
      {"timer_seconds",180},{"note","Tours, ponts et rivière : déploie tes cartes par lanes."}}},
    {"relics",relics},{"emblem_name",emblems[g.emblem15]},
    {"village_dense",{{"walls",24},{"defenses",8},{"gold_rate",120+g.player_level*6},
      {"food_rate",90+g.player_level*5},{"note","Village dense : murs, défenses et ressources, boutons Attaquer et Magasin."}}},
    {"lobby",{{"chest_slots",4},{"chest_timers",json::array({"Prêt","12 min","1 h","3 h"})},
      {"buttons",json::array({"Battle","Store","Cards"})}}},
    {"note","Calendrier, lanes, autel, guerre de clan, magasin de cartes et ligues simulés hors ligne, aucun asset copié."}};
}


// ---- Leaf of Legend 16.0 : royaume manipulable 3D ----
struct Building16Info{const char* id;const char* name;const char* icon;const char* interior;int hp;int dps;int range;};
constexpr std::array<Building16Info,12> kBuildings16={{
 {"hotel_ville","Hôtel de ville Leaf","🏰","Salle du trône : profils, lois et croissance du royaume",2400,40,6},
 {"murs","Murs du royaume","🧱","Chemin de ronde : gardes et bannières",3200,10,4},
 {"portes","Portes gardiennes","🚪","Poste de garde : visiteurs et dresseurs concrets",1800,55,7},
 {"tours_defense","Tour de défense élite","🗼","Plateforme d'artillerie : cible sol et air",1500,120,10},
 {"caserne","Caserne des compagnons","⚔️","Cour d'entraînement : pets défenseurs visibles",1700,70,6},
 {"autel_heros","Autel des héros","✨","Sanctuaire : talents et invocation",1300,60,8},
 {"entrepot_or","Entrepôt d'or","🪙","Coffres et comptoir du trésor",1600,15,4},
 {"entrepot_nourriture","Grenier royal","🍖","Réserves et cuisine des pets",1600,15,4},
 {"laboratoire","Laboratoire des ères","🔬","Atelier : runes, forge et technologies",1400,85,8},
 {"musee","Musée de l'histoire Leaf","🏛️","Galeries : reliques et frise des ères",1400,35,6},
 {"habitat_leaf","Habitat Leaf partagé","🌿","Enclos vivant : tes pets placés y marchent et dorment",1200,25,5},
 {"portail_guilde","Portail de guilde","🛡️","Hall de guilde : boss 3D, quêtes, coffres et membres",1900,65,8}}};
const Building16Info* building16_info(const std::string& id){
  for(auto& b:kBuildings16) if(id==b.id) return &b; return nullptr;}
int building16_level(const std::string& id){
  if(id=="habitat_leaf"){int m=0;for(int e=0;e<10;++e)m=std::max(m,g.habitats[e]);return m;}
  if(id=="portail_guilde") return g.guild_level;
  return kingdom_level(id);}
json building16_stats(const Building16Info& b,int lvl){
  int l=std::max(0,lvl);
  return {{"hp",b.hp+l*b.hp/3},{"dps",b.dps+l*b.dps/2},{"range",b.range+l/4},
    {"speed",std::string(l>=10?"Très rapide":l>=5?"Rapide":"Normale")},
    {"targets","Sol + air"},{"tier",building_tier(l)},{"tier_name",building_tier_name(l)}};}
json kingdom16_json(int64_t now){
  json catalog=json::array();
  for(auto& b:kBuildings16){int lvl=building16_level(b.id);
    catalog.push_back({{"id",b.id},{"name",b.name},{"icon",b.icon},{"interior",b.interior},
      {"level",lvl},{"stats",building16_stats(b,lvl)},{"next_stats",building16_stats(b,lvl+1)},
      {"upgrade_cost",int64_t(300+lvl*lvl*140+lvl*260)},{"upgrade_seconds",30+lvl*45},
      {"stored",g.stored16.count(b.id)?g.stored16.at(b.id):0},
      {"pos",g.building_pos16.count(b.id)?g.building_pos16.at(b.id):std::string("")},
      {"unique",true}});}
  json inventory=json::array();
  for(auto& kv:g.stored16) if(kv.second>0){
    const Building16Info* b=building16_info(kv.first);
    inventory.push_back({{"id",kv.first},{"name",b?b->name:kv.first},
      {"icon",b?b->icon:"📦"},{"count",kv.second},{"placeable",true}});}
  for(auto& kv:g.structure_inventory) if(kv.second>0)
    inventory.push_back({{"id",kv.first},{"name",kv.first},{"icon","🏗️"},
      {"count",kv.second},{"placeable",true},{"structure",true}});
  json shop=json::array({
    {{"id","pet_egg16"},{"kind","pet"},{"name","Œuf compagnon mystère"},{"icon","🥚"},{"price_gold",900},{"desc","Un pet à faire éclore puis placer dans un habitat"}},
    {{"id","habitat_leaf"},{"kind","building"},{"name","Habitat Leaf partagé"},{"icon","🌿"},{"price_gold",1200},{"desc","Tes pets placés y sont visibles et marchent"}},
    {{"id","tours_defense"},{"kind","building"},{"name","Tour de défense élite"},{"icon","🗼"},{"price_gold",1500},{"desc","Défense sol et air, stats détaillées"}},
    {{"id","deco_fontaine"},{"kind","decor"},{"name","Fontaine arc-en-ciel"},{"icon","⛲"},{"price_gold",450},{"desc","Décoration animée du royaume"}},
    {{"id","deco_arbre"},{"kind","decor"},{"name","Arbre fruitier géant"},{"icon","🌳"},{"price_gold",380},{"desc","Ombre, fruits et oiseaux"}},
    {{"id","carte16"},{"kind","card"},{"name","Carte gardien Leaf"},{"icon","🃏"},{"price_gold",260},{"desc","Carte pour arène et tower defense"}}});
  for(auto& it:shop) it["bought"]=g.shop16_bought.count(it["id"].get<std::string>())?g.shop16_bought.at(it["id"].get<std::string>()):0;
  json habitats=json::array();
  for(int e=0;e<10;++e){json pets=json::array();
    for(auto& d:g.dragons) if(d.habitat==e){const Species* sp=find_species(d.species);
      pets.push_back({{"id",d.id},{"name",d.name},{"species",sp?sp->name:""},
        {"element",sp?sp->element:e},{"stage",d.stage},{"level",d.level}});}
    habitats.push_back({{"element",e},{"level",g.habitats[e]},
      {"capacity",habitat_capacity(g.habitats[e])},{"pets",pets},{"visible",true}});}
  const Species* wild=g.wild_species.empty()?nullptr:find_species(g.wild_species);
  json guild_members=json::array();
  for(size_t i=0;i<bot_catalog().size()&&i<12;++i){auto& b=bot_catalog()[i];
    guild_members.push_back({{"id",b.id},{"name",b.name},{"role",b.role},
      {"guild",b.guild},{"level",bot_level(b,now)},
      {"action",i%3==0?"Marche près du boss":i%3==1?"Garde le portail":"Entraîne son pet"}});}
  json visits=json::array();
  for(size_t i=0;i<bot_catalog().size()&&i<8;++i){auto& b=bot_catalog()[i];int lv=bot_level(b,now);
    visits.push_back({{"id",b.id},{"owner",b.name},{"kingdom",std::string("Royaume de ")+b.name},
      {"level",lv},{"layout_seed",int(i*131+lv*7)},{"theme",int(i%8)},
      {"visited",g.visit16_target==b.id}});}
  const Species* evo=g.evo16_species.empty()?nullptr:find_species(g.evo16_species);
  if(!evo&&!g.dragons.empty()) evo=find_species(g.dragons[0].species);
  json evo_tree=json::array();
  static const char* branches[]={"Force","Aile","Armure","Magie","Vitesse","Secret"};
  if(evo) for(int stage=0;stage<10;++stage){json row=json::array();
    for(int br=0;br<6;++br) row.push_back({{"stage",stage},{"branch",branches[br]},
      {"name",fmt::format("{} {} {}",evo->name,branches[br],stage+1)},
      {"power",(evo->atk+evo->def+evo->spd)*(stage+1)+br*37},{"unlocked",stage<=g.evo16_stage}});
    evo_tree.push_back(row);}
  static const char* themes[]={"Prairie royale","Forêt émeraude","Volcan doré","Glace cristal","Désert soleil","Ombre lune","Rivière argent","Multiverse"};
  static const char* grounds[]={"Herbe fleurie","Pavés royaux","Sable clair","Neige douce","Pierre volcan","Mousse magique","Bois clair","Cristal"};
  return {{"theme",g.kingdom_theme16},{"theme_name",themes[g.kingdom_theme16]},
    {"ground",g.kingdom_ground16},{"ground_name",grounds[g.kingdom_ground16]},
    {"banner",g.kingdom_banner16},{"catalog",catalog},{"inventory",inventory},{"shop",shop},
    {"habitats",habitats},
    {"wild",{{"species",g.wild_species},{"name",wild?wild->name:"Aucun pet sauvage"},
      {"element",wild?wild->element:-1},{"level",g.wild_level},{"hp",g.wild_hp},
      {"max_hp",g.wild_max_hp},{"step",g.wild16_step},
      {"step_name",g.wild16_step==0?"Loin dans les herbes":g.wild16_step==1?"Approché, il te regarde":
        g.wild16_step==2?"Affaibli, prêt à capturer":"Capturé ou fui"},
      {"animation",g.wild_animation}}},
    {"boss",{{"name","Titan Leaf de guilde"},{"level",g.boss16_level},{"hp",g.boss16_hp},
      {"max_hp",g.boss16_max_hp},{"participants",g.boss16_participants},
      {"joined",std::find(g.boss16_participants.begin(),g.boss16_participants.end(),g.profile)!=g.boss16_participants.end()}}},
    {"guild",{{"members",guild_members},{"donations",g.guild16_donations},
      {"quests_done",g.guild16_quests_done},{"coffers",g.guild16_coffers},
      {"level",g.guild_level},{"xp",g.guild_xp}}},
    {"visits",visits},{"visit_count",g.visit16_count},
    {"evolution",{{"species",evo?evo->id:""},{"name",evo?evo->name:""},
      {"stage",g.evo16_stage},{"tree",evo_tree},{"combinations",60},{"stage_count",10},
      {"note","Un pet à la fois : œuf + 9 formes = 10 stades, taille croissante, futurs stades en silhouette mystère."}}},
    {"loading_seen",g.loading16_seen},{"menu_battles",g.menu16_battles},
    {"note","Royaume manipulable : améliorer, entrer, déplacer, stocker, supprimer, placer. Dresseurs concrets hors ligne, pas de vrais humains."}};
}


// ---- Leaf of Legend 25.0 : cibles, deck, simulation monde/guilde ----
int synergy47_bonus_pct(const std::vector<const Dragon*>& team); // 47 (défini plus bas)
bool modifier47_on(const std::string& id); // 47
json raid25_json(int64_t now){
  static const char* biomes[]={"Citadelle Obsidienne","Forteresse Magma","Sanctuaire Abyssal","Royaume Engrenages"};
  static const char* layouts[]={"Losange","Carré","Rectangle","Croix","Anneau","Spirale",
    "Îlots défensifs","Couloirs croisés","Étoile","Triangle","Fer à cheval","Labyrinthe"};
  json targets=json::array();
  // 45 : 24 dresseurs simulés x 5 tranches = 120 adversaires, niveaux
  // étalés du débutant au champion, 12 formes de royaume différentes.
  for(int tier=0;tier<5;++tier) for(size_t i=0;i<bot_catalog().size();++i){
    auto& b=bot_catalog()[i];
    int idx=tier*int(bot_catalog().size())+int(i);
    int lv=std::clamp(2+tier*19+int((i*7+tier*3)%17),1,100);
    int layout=idx%12;
    int seed=int(hash64(uint64_t(idx*1000003+now/3600+g.raid25_sim_day*7919))%100000);
    std::string bid=fmt::format("{}#{}",b.id,tier);
    int league_pts=180+lv*72+int(i%9)*90;
    targets.push_back({{"bot_id",bid},{"base_bot_id",b.id},
      {"name",fmt::format("Royaume {} de {}",layouts[layout],b.name)},{"owner",b.name},
      {"guild",b.guild},{"level",lv},{"tier45",tier},{"biome",int((i+tier)%4)},
      {"biome_name",biomes[(i+tier)%4]},{"layout",layout},{"layout_name",layouts[layout]},
      {"shape45",layouts[layout]},{"seed",seed},
      {"defense_power",260+lv*68+int(i%7)*45},
      {"towers",3+std::min(6,lv/14)+int(i%3)},{"walls",14+lv/2+int(i%9)},
      {"heroes",1+std::min(4,lv/22)},{"pets",3+std::min(9,lv/10)+int(i%4)},
      {"loot_gold",700+lv*165},{"loot_gems",2+lv/4},{"loot_fragments",10+lv*2},
      {"shield_active",((now/3600+idx)%23)==0},
      {"league",league_name13(league_pts)},{"league_points",league_pts},
      {"power",760+lv*138+int(i%7)*110},
      {"buildings",8+std::min(24,lv/3)+int(i%6)},
      {"progression",std::clamp(6+lv+int(i%9),5,99)},
      {"trend",int((i+tier)%3)-1},
      {"history",g.opponent44.count(bid)?g.opponent44.at(bid):0},
      {"last_result",g.raid25_last_target==bid?g.raid25_last_result:std::string("")},
      {"revenge",std::find(g.revenge_targets.begin(),g.revenge_targets.end(),bid)!=g.revenge_targets.end()},
      {"simulated",true}});}
  // 39 deck raid = uniquement les pets possédés de Pierre, uniques :
  // équipe choisie d'abord, puis ses plus forts pour compléter à 8.
  // Aucune carte générique, aucun sort/troupe/siège dans le deck.
  static const char* glb_by_plan[]={"lunadragon","leafwyvern","pyrofang","kryscrab",
    "umbrastinger","hydroserpent","terratortoise","voltwing","luxlantern","umbrashark",
    "terragolem","sylstag","solfin","rubyspider","pyroape","lunafox"};
  std::vector<const Dragon*> deck_pets;
  for(auto& d:g.dragons) if(d.deck_slot>=0) deck_pets.push_back(&d);
  std::sort(deck_pets.begin(),deck_pets.end(),[](const Dragon* a,const Dragon* b){return a->deck_slot<b->deck_slot;});
  std::vector<const Dragon*> rest;
  // 41 si Pierre a choisi ses pets, seuls ceux-ci partent (aucun ajout).
  if(deck_pets.empty()) for(auto& d:g.dragons) if(d.deck_slot<0) rest.push_back(&d);
  std::sort(rest.begin(),rest.end(),[](const Dragon* a,const Dragon* b){return dragon_power(*a)>dragon_power(*b);});
  for(auto* d:rest){ if(deck_pets.size()>=8) break; deck_pets.push_back(d); }
  if(deck_pets.size()>6) deck_pets.resize(6);
  json cards=json::array();
  int synergy47=synergy47_bonus_pct(deck_pets); // 47 appliqué PV/dégâts des cartes
  for(size_t i=0;i<deck_pets.size();++i){
    const Dragon* pet=deck_pets[i]; const Species* sp=find_species(pet->species);
    int plan=sp?std::clamp(sp->body_plan,0,15):0;
    int visual=sp?std::abs((sp->visual_seed*31+plan*7+sp->element*13)%64):int(i);
    int power=dragon_power(*pet);
    cards.push_back({{"id","pet_"+std::to_string(pet->id)},{"name",pet->name},
      {"kind","Pet de Pierre"},{"art",visual},{"visual_index",visual},
      {"cost",std::clamp(2+pet->stage/3,2,5)},{"level",pet->level},
      {"hp",(700+power*2+pet->stage*160)*(100+synergy47)/100},
      {"dps",(70+power/2+pet->stage*18)*(100+synergy47)/100},
      {"synergy47_pct",synergy47},
      {"count",1},{"ultimate",pet->stage>=6},{"upgrade_cost",0},
      {"pet_id",pet->id},{"pet_name",pet->name},{"species",pet->species},
      {"species_name",sp?sp->name:pet->name},{"body_plan",plan},
      {"pet_stage",pet->stage},{"pet_level",pet->level},{"element",sp?sp->element:2},
      {"glb_lineage",glb_by_plan[plan]},{"glb_stage",std::clamp(1+pet->stage/2,1,5)},
      {"owned",true},{"deck_slot",pet->deck_slot},
      {"exact_pet45",true},{"visual_stage45",pet->stage},
      {"deploy_delay45",(2.2+pet->stage*0.35)*(modifier47_on("pets_rapides")?0.8:1.0)},
      {"skill45",sp?skills()[std::clamp(sp->element,0,9)][3].name:"Compétence Leaf"},
      {"skill_power45",sp?skills()[std::clamp(sp->element,0,9)][3].power:2.0},
      {"skill_kind45",sp?skills()[std::clamp(sp->element,0,9)][3].kind:0}});
  }
  json world=json::array();
  for(int i=0;i<12;++i){const auto& b=bot_catalog()[i%bot_catalog().size()];
    world.push_back({{"rank",i+1},{"name",b.name},{"guild",b.guild},
      {"points",g.league_points+int(hash64(uint64_t(i*131+g.raid25_sim_day*17))%2400)},
      {"simulated",true}});}
  return {{"targets",targets},{"cards",cards},{"deck",g.raid25_deck},
    {"wins",g.raid25_wins},{"losses",g.raid25_losses},
    {"best_destruction",g.raid25_best_destruction},{"loot_gold",g.raid25_loot_gold},
    {"loot_gems",g.raid25_loot_gems},{"loot_fragments",g.raid25_loot_fragments},
    {"cards_won",g.raid25_cards_won},{"eggs_won",g.raid25_eggs_won},
    {"sim_day",g.raid25_sim_day},{"replays",g.raid25_replays},{"journal",g.raid25_journal},
    {"last_target",g.raid25_last_target},{"last_result",g.raid25_last_result},
    {"world_ranking",world},{"league",league_name13(g.league_points)},
    {"league_points",g.league_points},{"shield_active",g.shield_until>now},
    {"note","Royaumes, guildes et classement simulés hors ligne et évolutifs; aucun vrai joueur attaqué."}};
}

// ---------------------------------------------------------------- 46 routes
// Registre unique 46 : ids de ROUTES37 (MainActivity) + extras 46, chacun
// avec son hub (0 Royaume, 1 Guerre, 2 Pets, 3 Jeux, 4 Légende) et son
// libellé FR. Source de vérité moteur pour favoris/récents/recherche.
struct Route46 { const char* id; int hub; const char* label; };
const std::vector<Route46>& routes46(){
  static const std::vector<Route46> routes={
    {"royaume",0,"Mon royaume"},{"iles",0,"Îles & pets errants"},
    {"batiments",0,"Bâtiments, habitats & tours"},{"placement",0,"Placement"},
    {"boutique",0,"Boutique"},{"visiter",0,"Visiter / Scout"},
    {"ages",0,"Âges & rivaux"},{"tours",0,"Tours gardiennes"},
    {"personnaliser",0,"Personnaliser"},
    {"mmo4d44",1,"Monde MMO 4D"},{"wild5d44",1,"Monde sauvage 5D"},
    {"adversaires44",1,"Adversaires & royaumes"},
    {"dimensions43",1,"Dimensions 43"},{"sanctuaire42",1,"Sanctuaire 42"},
    {"raid",1,"Raid ennemi"},{"guerre",1,"Guerre"},
    {"combat",1,"Combat & donjons"},{"arene",1,"Arène Élixir Leaf"},
    {"clan",1,"Guerre de clan"},{"aventure",1,"Aventure"},
    {"guilde",1,"Guilde"},{"boss",1,"Boss par vagues"},
    {"campagne",1,"Campagne idle"},
    {"oeufs",2,"Œufs & Index"},{"mespets",2,"Mes pets"},
    {"elevage",2,"Élevage"},{"equipe",2,"Équipe"},
    {"trade",2,"Trade"},{"inventaire",2,"Inventaire"},
    {"titres",2,"Titres"},{"evolutions",2,"Évolutions"},
    {"titans",2,"Titans"},
    {"jeux",3,"Jeux"},{"atelier",3,"Atelier Anime"},
    {"village",3,"Village"},{"ville",3,"Ville"},
    {"mmosim",3,"Monde partagé"},{"monde",3,"Monde & événements"},
    {"legende",4,"Légende Vivante"},{"quetes",4,"Quêtes"},
    {"forge",4,"Forge"},{"strategie",4,"Stratégie"},
    {"reglages",4,"Plus & réglages"},
    // Extras 46 (arene et batiments sont déjà ci-dessus, pas de doublon).
    {"invocation",2,"Invocation"},{"choisir_pet",2,"Choisir un pet"},
    {"recherche",4,"Recherche universelle"},{"favoris",4,"Favoris"},
    {"recents",4,"Récents"},{"style_pet",2,"Style du pet"},
    {"elevage_equipes",2,"Élevage & équipes"},{"adversaires",1,"Adversaires"},
    {"mmo4d",1,"Monde MMO 4D"},{"sauvage5d",1,"Monde sauvage 5D"},
    // Extra 47 : défis/difficultés/records dans le hub Jeux.
    {"defis47",3,"Défis, difficultés & records"}};
  return routes;
}
const Route46* find_route46(const std::string& id){
  for(auto& r:routes46()) if(id==r.id) return &r;
  return nullptr;
}
bool route46_id_ok(const std::string& id){ // [a-z0-9_]{1,32}
  if(id.empty()||id.size()>32) return false;
  for(char c:id) if(!((c>='a'&&c<='z')||(c>='0'&&c<='9')||c=='_')) return false;
  return true;
}
// Nettoie une liste d'ids de routes lue en sauvegarde : format, allowlist,
// dédoublonnage (ordre gardé), borne.
std::vector<std::string> clean46_routes(const std::vector<std::string>& in,size_t cap){
  std::vector<std::string> out;
  for(auto& id:in){
    if(out.size()>=cap) break;
    if(!route46_id_ok(id)||!find_route46(id)) continue;
    if(std::find(out.begin(),out.end(),id)==out.end()) out.push_back(id);
  }
  return out;
}
// Minuscules + accents retirés (UTF-8 latin) pour la recherche universelle :
// "oeuf", "Œufs" et "OEUF" trouvent tous « Œufs & Index ».
std::string fold46(const std::string& in){
  std::string out;
  for(size_t i=0;i<in.size();++i){
    unsigned char c=static_cast<unsigned char>(in[i]);
    if(c<0x80){ out.push_back(c=='_'?' ':char(std::tolower(c))); continue; }
    if(c==0xC5&&i+1<in.size()){ // Œ œ
      unsigned char d=static_cast<unsigned char>(in[i+1]);
      if(d==0x92||d==0x93){ out+="oe"; ++i; continue; }
    }
    if(c==0xC3&&i+1<in.size()){
      unsigned char d=static_cast<unsigned char>(in[i+1]); ++i;
      if(d==0x86||d==0xA6) out+="ae";                       // Æ æ
      else if(d==0x9F) out+="ss";                           // ß
      else if((d>=0x80&&d<=0x85)||(d>=0xA0&&d<=0xA5)) out.push_back('a');
      else if(d==0x87||d==0xA7) out.push_back('c');
      else if((d>=0x88&&d<=0x8B)||(d>=0xA8&&d<=0xAB)) out.push_back('e');
      else if((d>=0x8C&&d<=0x8F)||(d>=0xAC&&d<=0xAF)) out.push_back('i');
      else if(d==0x90||d==0xB0) out.push_back('d');
      else if(d==0x91||d==0xB1) out.push_back('n');
      else if((d>=0x92&&d<=0x96)||d==0x98||(d>=0xB2&&d<=0xB6)||d==0xB8) out.push_back('o');
      else if((d>=0x99&&d<=0x9C)||(d>=0xB9&&d<=0xBC)) out.push_back('u');
      else if(d==0x9D||d==0xBD||d==0xBF) out.push_back('y');
      continue;
    }
    // Autre séquence UTF-8 : ignorée pour la recherche.
    while(i+1<in.size()&&(static_cast<unsigned char>(in[i+1])&0xC0)==0x80) ++i;
  }
  return out;
}
int search46_count(const std::string& query){
  std::string q=fold46(query);
  if(q.empty()) return int(routes46().size());
  int n=0;
  for(auto& r:routes46())
    if(fold46(std::string(r.label)+" "+r.id).find(q)!=std::string::npos) ++n;
  return n;
}


// ---------------------------------------------------------------- 47 défis
// 47 : difficultés, modificateurs, synergies, défis, records, historique.
// Tout est local et simulé hors ligne ; aucun adversaire réel.
struct Difficulty47 { int level; const char* id; const char* label; const char* desc;
  int enemy_hp_pct, enemy_dps_pct, loot_pct, elixir_pct; };
const std::array<Difficulty47,3>& difficulties47(){
  static const std::array<Difficulty47,3> d={{
    {1,"facile","Facile","Adversaires simulés plus doux, butin un peu réduit, élixir plus rapide.",80,80,90,120},
    {2,"normal","Normal","Équilibre de base de Leaf of Legend.",100,100,100,100},
    {3,"heroique","Héroïque","Adversaires simulés bien plus forts, butin augmenté de moitié.",135,130,150,90}}};
  return d;
}
const Difficulty47& difficulty47_info(){
  return difficulties47()[std::clamp(g.difficulty47,1,3)-1];
}
struct Modifier47 { const char* id; const char* label; const char* desc; const char* effet; };
const std::array<Modifier47,6>& modifiers47_catalog(){
  static const std::array<Modifier47,6> m={{
    {"elixir_double","Élixir double","L'élixir d'arène se recharge deux fois plus vite.","elixir_pct x2 (UI arène)"},
    {"tours_fortes","Tours fortes","Les tours adverses simulées ont +25% de PV.","tower_hp_pct=125 (UI raid/arène)"},
    {"pets_rapides","Pets rapides","Tes pets se déploient 20% plus vite en raid.","deploy_delay45 x0.8 (cartes raid25)"},
    {"nuit_raid","Nuit de raid","Raid de nuit : +25% de butin, tours adverses +10% de dégâts.","butin raid x1.25 (moteur) + tower_dps_pct=110 (UI)"},
    {"butin_double","Butin double","Le butin de raid est doublé.","butin raid x2 (moteur raid25_finish)"},
    {"capture_douce","Capture douce","+12 points de chance de capture sauvage (affichée et réelle).","chance capture +12, plafond 95 (moteur)"}}};
  return m;
}
bool modifier47_known(const std::string& id){
  for(auto& m:modifiers47_catalog()) if(id==m.id) return true;
  return false;
}
bool modifier47_on(const std::string& id){
  auto it=g.modifiers47.find(id); return it!=g.modifiers47.end()&&it->second!=0;
}
// Multiplicateur de butin raid total (difficulté x modificateurs), en %.
int loot47_pct(){
  int pct=difficulty47_info().loot_pct;
  if(modifier47_on("butin_double")) pct=pct*200/100;
  if(modifier47_on("nuit_raid")) pct=pct*125/100;
  return pct;
}
int elixir47_pct(){
  int pct=difficulty47_info().elixir_pct;
  if(modifier47_on("elixir_double")) pct*=2;
  return pct;
}
// Chance de capture cohérente affichage/réel : base clampée comme en 45,
// +12 si capture_douce (plafond relevé à 95 dans ce cas seulement).
int capture47_chance(int base){
  int c=std::clamp(base,25,88);
  if(modifier47_on("capture_douce")) c=std::clamp(c+12,25,95);
  return c;
}
void journal47_push(const std::string& msg){
  g.journal47.push_back(msg);
  if(g.journal47.size()>40) g.journal47.erase(g.journal47.begin(),g.journal47.end()-40);
}
std::string clean47_label(std::string in,size_t cap=80){
  if(in.size()>cap){ in=in.substr(0,cap);
    while(!in.empty()&&(static_cast<unsigned char>(in.back())&0xC0)==0x80) in.pop_back();
    if(!in.empty()&&(static_cast<unsigned char>(in.back())&0xE0)==0xC0) in.pop_back(); }
  return in;
}
void history47_push(const std::string& msg){
  g.history47.push_back(clean47_label(msg,160));
  if(g.history47.size()>30) g.history47.erase(g.history47.begin(),g.history47.end()-30);
}
// Équipe réelle pour les synergies : deck choisi, sinon les 6 plus forts
// (même règle que les cartes raid25, aucun pet inventé).
std::vector<const Dragon*> team47_pets(){
  std::vector<const Dragon*> deck=deck_dragons();
  if(!deck.empty()) return deck;
  std::vector<const Dragon*> rest;
  for(auto& d:g.dragons) rest.push_back(&d);
  std::sort(rest.begin(),rest.end(),
    [](const Dragon* a,const Dragon* b){return dragon_power(*a)>dragon_power(*b);});
  if(rest.size()>6) rest.resize(6);
  return rest;
}
struct Synergy47 { const char* name; const char* desc; int bonus_pct; bool active; };
std::vector<Synergy47> synergies47_for(const std::vector<const Dragon*>& team){
  bool present[10]={}; int primary[10]={};
  for(auto* d:team){ const Species* sp=find_species(d->species); if(!sp) continue;
    int e=std::clamp(sp->element,0,9); present[e]=true; primary[e]++;
    if(sp->element2>=0&&sp->element2<10) present[sp->element2]=true; }
  struct Pair{int a,b,bonus; const char* name; const char* desc;};
  static const Pair pairs[]={
    {0,1,6,"Vapeur","Feu + Eau : brouillard brûlant, +6% PV/dégâts en raid."},
    {2,4,6,"Orage vivant","Nature + Foudre : la forêt crépite, +6% PV/dégâts en raid."},
    {0,3,5,"Magma","Feu + Terre : roche fondue, +5% PV/dégâts en raid."},
    {1,5,5,"Banquise","Eau + Glace : mer gelée protectrice, +5% PV/dégâts en raid."},
    {6,7,7,"Éclipse","Lumière + Ombre : jour et nuit ensemble, +7% PV/dégâts en raid."},
    {8,4,6,"Dynamo","Métal + Foudre : engrenages chargés, +6% PV/dégâts en raid."},
    {2,1,5,"Marée verte","Nature + Eau : rivière nourricière, +5% PV/dégâts en raid."},
    {9,7,6,"Songe noir","Esprit + Ombre : rêves profonds, +6% PV/dégâts en raid."},
    {3,8,5,"Forge tellurique","Terre + Métal : forge des profondeurs, +5% PV/dégâts en raid."},
    {5,4,5,"Tempête de grésil","Glace + Foudre : ciel électrique gelé, +5% PV/dégâts en raid."}};
  std::vector<Synergy47> out;
  for(auto& pr:pairs)
    out.push_back({pr.name,pr.desc,pr.bonus,present[pr.a]&&present[pr.b]});
  bool meute=false; for(int c:primary) if(c>=3) meute=true;
  out.push_back({"Meute élémentaire","3 pets ou plus du même élément principal : +5% PV/dégâts en raid.",5,meute});
  int distinct=0; for(bool b:present) if(b) distinct++;
  out.push_back({"Arc-en-ciel Leaf","5 éléments différents ou plus dans l'équipe : +8% PV/dégâts en raid.",8,distinct>=5});
  return out;
}
int synergy47_bonus_pct(const std::vector<const Dragon*>& team){
  int total=0;
  for(auto& s:synergies47_for(team)) if(s.active) total+=s.bonus_pct;
  return std::clamp(total,0,20); // plafond honnête : +20% maximum
}
// Défis : progression depuis des compteurs réels existants, avec baseline
// prise au premier passage de la période (le passé ne complète pas le jour).
struct Challenge47Def { const char* base_id; const char* source; const char* label;
  const char* desc; int daily_target, weekly_target, daily_gold, daily_food; };
const std::array<Challenge47Def,9>& challenges47_pool(){
  static const std::array<Challenge47Def,9> pool={{
    {"raid_victoires","raid_wins","Raids gagnés","Gagne des raids contre des royaumes simulés hors ligne.",1,5,400,120},
    {"raid_destruction","destruction_total","Destruction totale","Détruis des bâtiments en raid (points de destruction cumulés).",80,400,450,140},
    {"captures_sauvages","wild_captures","Captures sauvages","Capture des pets dans le village sauvage 5D.",1,3,350,160},
    {"evolutions","feed_evolutions","Évolutions par nourriture","Fais évoluer des pets en les nourrissant.",1,3,500,200},
    {"arene_victoires","arena_wins","Victoires d'arène","Gagne des batailles d'Arène Élixir Leaf (simulée hors ligne).",1,4,400,120},
    {"reproductions","bred","Reproductions","Lance des reproductions qui aboutissent à un œuf.",1,2,350,180},
    {"eclosions","hatched","Éclosions","Fais éclore des œufs.",1,3,350,160},
    {"jeux_joues","games_played","Jeux joués","Joue aux mini-jeux du hub Jeux.",3,12,300,100},
    {"combats_gagnes","battles_won","Combats gagnés","Gagne des combats et donjons.",2,8,400,140}}};
  return pool;
}
int64_t challenge47_source(const std::string& source){
  if(source=="raid_wins") return g.raid25_wins;
  if(source=="destruction_total") return g.counts47.count("destruction_total")?g.counts47.at("destruction_total"):0;
  if(source=="wild_captures") return g.wild45_captures;
  if(source=="feed_evolutions") return g.feed_evolutions37;
  if(source=="arena_wins") return g.arena32_wins;
  if(source=="bred") return g.bred;
  if(source=="hatched") return g.hatched;
  if(source=="games_played"){ int64_t n=0; for(auto& kv:g.plays32) n+=kv.second; return n; }
  if(source=="battles_won") return g.battles_won;
  return 0;
}
struct Challenge47 { const Challenge47Def* def; std::string id, period, period_key, key;
  int target; int64_t progress; int reward_gold, reward_food; bool claimed, done; };
std::vector<Challenge47> challenges47_current(int64_t now){
  int64_t day=now/86400; if(now<0) day=0;
  int64_t week=day/7;
  std::string dkey="d"+std::to_string(day), wkey="w"+std::to_string(week);
  // Ménage : seules les périodes courantes gardent baseline/réclamation
  // (le total historique vit dans records47.challenge_claimed_total).
  for(auto it=g.baselines47.begin();it!=g.baselines47.end();){
    if(it->first.rfind(dkey+":",0)!=0&&it->first.rfind(wkey+":",0)!=0)
      it=g.baselines47.erase(it); else ++it; }
  for(auto it=g.challenges47.begin();it!=g.challenges47.end();){
    if(it->first.rfind(dkey+":",0)!=0&&it->first.rfind(wkey+":",0)!=0)
      it=g.challenges47.erase(it); else ++it; }
  std::vector<Challenge47> out;
  const auto& pool=challenges47_pool();
  auto add=[&](bool weekly,int64_t seed){
    int start=int(((seed%9)+9)%9);
    for(int i=0;i<3;++i){
      const Challenge47Def& def=pool[size_t((start+i*3)%9)];
      Challenge47 c; c.def=&def;
      c.period=weekly?"weekly":"daily";
      c.period_key=weekly?wkey:dkey;
      c.id=std::string(weekly?"w_":"d_")+def.base_id;
      c.key=c.period_key+":"+c.id;
      c.target=weekly?def.weekly_target:def.daily_target;
      c.reward_gold=def.daily_gold*(weekly?5:1);
      c.reward_food=def.daily_food*(weekly?5:1);
      int64_t src=challenge47_source(def.source);
      if(!g.baselines47.count(c.key)) g.baselines47[c.key]=src;
      c.progress=std::clamp<int64_t>(src-g.baselines47[c.key],0,c.target);
      c.done=c.progress>=c.target;
      c.claimed=g.challenges47.count(c.key)&&g.challenges47.at(c.key)!=0;
      out.push_back(c);
    } };
  add(false,day);
  add(true,week*2+1);
  return out;
}
const std::array<const char*,7>& record47_kinds(){
  static const std::array<const char*,7> k={"best_destruction","fastest_raid_s",
    "arena_crowns_best","combo_best","battle_damage_best","capture_streak_best",
    "games_score_best"};
  return k;
}
bool record47_known(const std::string& kind){
  for(auto* k:record47_kinds()) if(kind==k) return true;
  return false;
}
int64_t record47_clamp(const std::string& kind,int64_t v){
  if(kind=="best_destruction") return std::clamp<int64_t>(v,0,100);
  if(kind=="fastest_raid_s") return std::clamp<int64_t>(v,0,600);
  if(kind=="arena_crowns_best") return std::clamp<int64_t>(v,0,999);
  return std::clamp<int64_t>(v,0,100000000);
}
// Met à jour un record ; retourne true si amélioré. fastest = minimum > 0.
bool record47_update(const std::string& kind,int64_t value){
  int64_t v=record47_clamp(kind,value);
  int64_t cur=g.records47.count(kind)?g.records47.at(kind):0;
  bool better=(kind=="fastest_raid_s")?(v>0&&(cur==0||v<cur)):(v>cur);
  if(better) g.records47[kind]=v;
  else if(!g.records47.count(kind)) g.records47[kind]=cur;
  return better;
}
json modes47_json(int64_t now){
  const Difficulty47& diff=difficulty47_info();
  json diffs=json::array();
  for(auto& d:difficulties47())
    diffs.push_back({{"level",d.level},{"id",d.id},{"label",d.label},{"desc",d.desc},
      {"enemy_hp_pct",d.enemy_hp_pct},{"enemy_dps_pct",d.enemy_dps_pct},
      {"loot_pct",d.loot_pct},{"elixir_pct",d.elixir_pct},
      {"selected",d.level==diff.level}});
  json mods=json::array();
  for(auto& m:modifiers47_catalog())
    mods.push_back({{"id",m.id},{"label",m.label},{"desc",m.desc},
      {"on",modifier47_on(m.id)},{"effet",m.effet}});
  json daily=json::array(), weekly=json::array(), all_ch=json::array();
  for(auto& c:challenges47_current(now)){
    json cj={{"id",c.id},{"base_id",c.def->base_id},{"period",c.period},
      {"period_key",c.period_key},{"label",c.def->label},{"desc",c.def->desc},
      {"source",c.def->source},{"target",c.target},{"progress",c.progress},
      {"reward_gold",c.reward_gold},{"reward_food",c.reward_food},
      {"claimed",c.claimed},{"done",c.done}};
    (c.period=="weekly"?weekly:daily).push_back(cj); all_ch.push_back(cj);
  }
  auto team=team47_pets();
  json syns=json::array(); json team_elems=json::array();
  for(auto* d:team){ const Species* sp=find_species(d->species);
    team_elems.push_back({{"pet_id",d->id},{"name",d->name},
      {"element",sp?sp->element:2},{"element_name",sp?kElements[std::clamp(sp->element,0,9)].name:"Nature"}}); }
  for(auto& s:synergies47_for(team))
    syns.push_back({{"name",s.name},{"desc",s.desc},
      {"bonus_pct",s.bonus_pct},{"active",s.active}});
  json records=json::object();
  for(auto* k:record47_kinds())
    records[k]=g.records47.count(k)?g.records47.at(k):int64_t(0);
  records["challenge_claimed_total"]=
    g.records47.count("challenge_claimed_total")?g.records47.at("challenge_claimed_total"):int64_t(0);
  records["raid_wins_total"]=g.raid25_wins;
  records["arena_wins_total"]=g.arena32_wins;
  return {{"difficulty",diff.level},{"difficulty_id",diff.id},
    {"difficulty_label",diff.label},{"difficulty_desc",diff.desc},{"difficulties",diffs},
    {"multipliers",{{"enemy_hp",diff.enemy_hp_pct/100.0},
      {"enemy_dps",diff.enemy_dps_pct/100.0},{"loot",loot47_pct()/100.0},
      {"elixir",elixir47_pct()/100.0}}},
    {"enemy_hp_pct",diff.enemy_hp_pct},{"enemy_dps_pct",diff.enemy_dps_pct},
    {"loot_pct",loot47_pct()},{"elixir_pct",elixir47_pct()},
    {"tower_hp_pct",modifier47_on("tours_fortes")?125:100},
    {"tower_dps_pct",modifier47_on("nuit_raid")?110:100},
    {"capture_bonus_pct",modifier47_on("capture_douce")?12:0},
    {"modifiers",mods},
    {"challenges",all_ch},{"challenges_daily",daily},{"challenges_weekly",weekly},
    {"synergies",syns},{"synergy_bonus_pct",synergy47_bonus_pct(team)},
    {"synergy_cap_pct",20},{"team_elements",team_elems},
    {"records",records},
    {"history",std::vector<std::string>(g.history47.rbegin(),g.history47.rend())},
    {"counts",g.counts47},
    {"journal",g.journal47},
    {"route","defis47"},{"route_label","Défis, difficultés & records"},
    {"note","47 : défis, difficultés, modificateurs, synergies et records. Adversaires et royaumes simulés hors ligne, aucun vrai joueur."}};
}

// ---------------------------------------------------------------- 48 récolte/équipes/expédition/boutique/météo
// 48 : bouton récolte qui clignote quand l'habitat est PLEIN (bank>=cap),
// une seule boutique exposée en onglets (aucune op d'achat retirée),
// équipes par jeu composées uniquement de pets possédés, expédition
// d'équipe 1/4/8 h et météo du jour à bonus réel. Tout est local,
// adversaires/marchands simulés hors ligne, aucun argent réel.
int team48_cap(const std::string& game){
  if(game=="raid") return 8;
  if(game=="arena"||game=="combat"||game=="minigames") return 6;
  if(game=="expedition") return 4;
  return 0;
}
bool team48_game_known(const std::string& game){ return team48_cap(game)>0; }
// Filtre une liste d'ids : possédés seulement, dédoublonnés, plafonnés.
std::vector<int> team48_filter(const std::vector<int>& ids,int cap){
  std::vector<int> out;
  for(int id:ids){
    if(int(out.size())>=cap) break;
    if(!find_dragon(id)) continue;
    if(std::find(out.begin(),out.end(),id)!=out.end()) continue;
    out.push_back(id);
  }
  return out;
}
// Équipe résolue pour un jeu : choix explicite 48 s'il existe (même vide),
// sinon défauts existants filtrés aux possédés — deck (raid), formation
// (arène/combat/mini-jeux/expédition), pet choisi 44 en tête, sinon les
// plus forts possédés. Jamais d'id inventé ni de pet générique.
std::vector<int> team48_resolved(const std::string& game){
  int cap=team48_cap(game);
  if(cap<=0) return {};
  auto it=g.teams48.find(game);
  if(it!=g.teams48.end()) return team48_filter(it->second,cap);
  std::vector<int> ids;
  auto chosen=g.chosen44.find(game);
  if(chosen!=g.chosen44.end()&&find_dragon(chosen->second)) ids.push_back(chosen->second);
  if(game=="raid"){
    for(auto* d:deck_dragons()) ids.push_back(d->id);
    for(int id:g.formation_dragons) if(id>=0) ids.push_back(id);
  }else{
    for(int id:g.formation_dragons) if(id>=0) ids.push_back(id);
    for(auto* d:deck_dragons()) ids.push_back(d->id);
  }
  if(team48_filter(ids,cap).empty())
    for(auto* d:team47_pets()) ids.push_back(d->id);
  return team48_filter(ids,cap);
}
void journal48_push(const std::string& msg){
  g.journal48.push_back(clean47_label(msg,200));
  if(g.journal48.size()>40) g.journal48.erase(g.journal48.begin(),g.journal48.end()-40);
}
json v48_json(int64_t now){
  // Récolte : un item par habitat construit. full = bank>=cap (le bouton
  // clignote), ready = bank>=cap/2 (seuil 47, inclut les pleins).
  json items=json::array();
  int full_count=0,ready_count=0;
  int64_t total_bank=0,total_cap=0;
  for(int e=0;e<10;++e){
    if(g.habitats[e]<=0) continue;
    int64_t cap=habitat_bank_cap(e);
    int64_t bank=std::max<int64_t>(0,g.habitat_bank[e]);
    bool full=cap>0&&bank>=cap;
    bool ready=cap>0&&bank*2>=cap;
    if(full) full_count++;
    if(ready) ready_count++;
    total_bank+=bank; total_cap+=cap;
    items.push_back({{"kind","habitat"},{"element",e},
      {"element_name",kElements[e].name},{"level",g.habitats[e]},
      {"bank",bank},{"cap",cap},{"full",full},{"ready",ready},
      {"fill_pct",cap>0?int(std::min<int64_t>(100,bank*100/cap)):0},
      {"income_per_min",habitat_income48_min(e,now)},
      {"minutes_to_full",habitat_minutes_to_full48(e,now)},
      {"weather_bonus_pct",weather48_pct(e,now)}});
  }
  json harvest={{"full_count",full_count},{"ready_count",ready_count},
    {"total_bank",total_bank},{"total_cap",total_cap},{"items",items}};
  json teams={{"raid",team48_resolved("raid")},
    {"arena",team48_resolved("arena")},
    {"combat",team48_resolved("combat")},
    {"minigames",team48_resolved("minigames")},
    {"expedition",team48_resolved("expedition")}};
  bool exp_ready=g.exp48_active&&now>=g.exp48_ends_at;
  json expedition={{"active",g.exp48_active},
    {"pet_ids",team48_filter(g.exp48_pets,4)},
    {"ends_at",g.exp48_active?g.exp48_ends_at:int64_t(0)},
    {"hours",g.exp48_active?g.exp48_hours:0},
    {"reward_gold",g.exp48_active?g.exp48_reward_gold:int64_t(0)},
    {"reward_food",g.exp48_active?g.exp48_reward_food:int64_t(0)},
    {"ready",exp_ready},
    {"remaining_sec",g.exp48_active?std::max<int64_t>(0,g.exp48_ends_at-now):int64_t(0)}};
  // Boutique unique : onglets + comptes depuis les catalogues existants.
  // Les doublons historiques (shop Dragons vs egg_shop, shop16, guilde…)
  // restent achetables par leurs ops ; l'UI reroute les portes ici.
  json tabs=json::array({"Œufs","Nourriture","Objets","Bâtiments","Décor","Cosmétiques","Échange"});
  std::map<std::string,int> counts={
    {"Œufs",int(egg_shop_catalog(now).size())},              // egg_shop 40
    {"Nourriture",4},                                        // buy_food + 3 packs
    {"Objets",12},                                           // cartes15 6 + guilde 4 + orbes + échange gemmes
    {"Bâtiments",int(kBuildings.size())+10+int(kBuildings16.size())}, // 6 + 10 habitats + 12 royaume16
    {"Décor",int(decor_catalog().size())+2},                 // catalogue décor + 2 décors shop16
    {"Cosmétiques",12},                                      // styles personnage forge15
    {"Échange",int(market_offers(now).size())}};             // offres marché du jour
  json tab_counts=json::array();
  for(auto& t:tabs) tab_counts.push_back(counts[t.get<std::string>()]);
  json shop48={{"tabs",tabs},{"counts",counts},{"tab_counts",tab_counts},
    {"sources",{{"Œufs",json::array({"egg_shop.eggs (egg_shop_buy)","shop Dragons (shop_buy, doublon)","buy_egg (doublon)"})},
      {"Nourriture",json::array({"buy_food","shop Packs (shop_buy/buy_pack)"})},
      {"Objets",json::array({"extras15.card_shop (card_shop_buy15)","guild.shop (guild_shop_buy)","buy_orbs","exchange_gems","shop16 carte16 (shop16_buy)"})},
      {"Bâtiments",json::array({"shop Bâtiments/Habitats/Agrandir (shop_buy)","kingdom16.catalog (shop16_buy)","buy_structure","buy_island/openworld_buy_island"})},
      {"Décor",json::array({"shop Décor (shop_buy)","decor_catalog (buy_decor)","kingdom16.shop décors (shop16_buy)"})},
      {"Cosmétiques",json::array({"forge15 styles (dim43_style/customize)"})},
      {"Échange",json::array({"market (market_buy/market_counter/market_auction/market_sell)","trade_board (trade_*)","guild16_shop"})}}},
    {"note","48 : une seule boutique en 7 onglets. Aucun achat retiré : les anciennes portes (shop, egg_shop, shop16, guilde, marché) sont reroutées vers ces onglets, leurs ops restent valables. Monnaies gagnées en jeu seulement, aucun argent réel, marchands simulés hors ligne."}};
  Weather48 w=weather48_for(now);
  json weather48={{"kind",w.kind},{"label",w.label},{"bonus",w.bonus},
    {"bonus_pct",10},{"elements",json::array({w.elem_a,w.elem_b})},
    {"element_names",json::array({kElements[w.elem_a].name,kElements[w.elem_b].name})},
    {"day",now>=0?now/86400:int64_t(0)}};
  return {{"harvest",harvest},{"teams48",teams},
    {"team_caps",{{"raid",8},{"arena",6},{"combat",6},{"minigames",6},{"expedition",4}}},
    {"expedition",expedition},{"shop48",shop48},{"weather48",weather48},
    {"counters",{{"harvest_count",g.harvest48_count},
      {"harvest_gold",g.harvest48_gold},
      {"harvest_full_count",g.harvest48_full_count},
      {"expedition_done",g.expedition48_done}}},
    {"counts",g.counts48},{"journal",g.journal48},
    {"note","48 : récolte pleine qui clignote, équipes de tes pets possédés pour chaque jeu, expédition d'équipe, boutique unique et météo du jour à bonus réel. Tout est simulé hors ligne."}};
}

void journal49_push(const std::string& msg){
  g.journal49.push_back(clean47_label(msg,200));
  if(g.journal49.size()>40) g.journal49.erase(g.journal49.begin(),g.journal49.end()-40);
}
json v49_json(int64_t now){
  (void)now;
  return {{"pet_mode",g.pet_mode49},
    {"views",8},
    {"view_names",json::array({"Face","Trois-quarts droit","Profil droit",
      "Arrière droit","Dos","Arrière gauche","Profil gauche","Trois-quarts gauche"})},
    {"atlas",{{"baby",16},{"mid",16},{"titan",64},{"total",96},{"views_total",768}}},
    {"counts",g.counts49},{"journal",g.journal49},
    {"note","49 : tes pets IA de toutes les facettes — 8 vues par pet, la vue suit l'angle de la caméra dans le royaume et le raid, même artwork que le Menu et la fiche. Vues IA détourées dans la scène 3D, pas encore un vrai modèle 3D articulé généré par IA."}};
}

// ---------------------------------------------------------------- save

// ---- Leaf of Legend 50.0 : facettes partout, création, réglages ----
void journal50_push(const std::string& msg){
  g.journal50.push_back(clean47_label(msg,200));
  if(g.journal50.size()>40) g.journal50.erase(g.journal50.begin(),g.journal50.end()-40);
}
// Catalogue des réglages 50 : clé -> valeurs autorisées (validation stricte).
const std::map<std::string,std::vector<std::string>>& settings50_catalog(){
  static const std::map<std::string,std::vector<std::string>> c={
    {"building_mode",{"ia","procedural"}},
    {"decor_density",{"0","1","2"}},
    {"effects",{"0","1","2"}},
    {"shadows",{"0","1"}},
    {"quality",{"auto","beau","fluide"}},
    {"ui_theme",{"nuit","jour","foret","violet","ocean"}},
    {"button_size",{"0","1","2"}},
    {"ambience",{"auto","jour","nuit","meteo"}},
    {"cam_speed",{"0","1","2"}},
    {"cam_zoom",{"0","1","2"}},
    {"difficulty_default",{"1","2","3"}},
    {"combat_speed",{"1","2"}},
    {"auto_skill",{"0","1"}},
    {"harvest_blink",{"0","1","2"}},
    {"reminders",{"0","1"}},
    {"music",{"0","1"}},
    {"sfx",{"0","1"}},
    {"confirm_spend",{"0","1"}}};
  return c;
}
std::string setting50(const std::string& key){
  auto it=g.settings50.find(key);
  if(it!=g.settings50.end()) return it->second;
  static const std::map<std::string,std::string> def={
    {"building_mode","ia"},{"decor_density","2"},{"effects","2"},
    {"shadows","1"},{"quality","auto"},{"ui_theme","nuit"},
    {"button_size","1"},{"ambience","auto"},{"cam_speed","1"},
    {"cam_zoom","1"},{"difficulty_default","2"},{"combat_speed","1"},
    {"auto_skill","0"},{"harvest_blink","1"},{"reminders","1"},
    {"music","1"},{"sfx","1"},{"confirm_spend","0"}};
  auto d=def.find(key); return d==def.end()?"":d->second;
}
bool setting50_valid(const std::string& key,const std::string& value){
  auto it=settings50_catalog().find(key); if(it==settings50_catalog().end()) return false;
  for(auto& v:it->second) if(v==value) return true;
  return false;
}
void apply_preset50(const std::string& preset){
  if(preset=="beau"){
    g.settings50["decor_density"]="2"; g.settings50["effects"]="2";
    g.settings50["shadows"]="1"; g.settings50["quality"]="beau";
    g.settings50["building_mode"]="ia";
  }else if(preset=="fluide"){
    g.settings50["decor_density"]="1"; g.settings50["effects"]="1";
    g.settings50["shadows"]="0"; g.settings50["quality"]="fluide";
  }else if(preset=="calme"){
    g.settings50["decor_density"]="0"; g.settings50["effects"]="0";
    g.settings50["shadows"]="0"; g.settings50["harvest_blink"]="0";
    g.settings50["quality"]="fluide";
  }
  g.preset50=preset;
}
const Dragon* dragon50_by_id(int id){
  for(auto& d:g.dragons) if(d.id==id) return &d;
  return nullptr;
}
int64_t team50_power(const std::vector<int>& ids){
  int64_t p=0; for(int id:ids){ const Dragon* d=dragon50_by_id(id);
    if(d) p+=dragon_power(*d); } return p;
}
json v50_json(int64_t now){
  (void)now;
  json settings=json::object();
  for(auto& kv:settings50_catalog()) settings[kv.first]=setting50(kv.first);
  json catalog=json::object();
  for(auto& kv:settings50_catalog()) catalog[kv.first]=kv.second;
  json presets=json::array();
  for(auto& kv:g.team_presets50)
    presets.push_back({{"key",kv.first},{"team",kv.second},
      {"power",team50_power(kv.second)}});
  const Dragon* var=dragon50_by_id(g.variant50_dragon);
  return {{"settings",settings},{"settings_catalog",catalog},
    {"preset",g.preset50},
    {"facets",{{"pet_views",8},{"pet_poses",4},{"pet_atlas",96},
      {"pose_views_total",384},{"buildings",38},{"building_views",4},
      {"building_views_total",152},{"decor",16},{"eggs",10},
      {"egg_views_total",40},{"icons",16},{"arena",3}}},
    {"variant",{{"dragon_id",g.variant50_dragon},
      {"exists",var!=nullptr},{"palette",g.variant50_palette},
      {"accessory",g.variant50_accessory},{"aura",g.variant50_aura},
      {"name",g.variant50_name},{"title",g.variant50_title}}},
    {"banner",{{"c1",g.banner50_c1},{"c2",g.banner50_c2},
      {"emblem",g.banner50_emblem},{"motto",g.banner50_motto}}},
    {"theme",g.theme50},
    {"challenge",{{"mode",g.challenge50_mode},
      {"difficulty",g.challenge50_difficulty},{"mods",g.challenge50_mods},
      {"team",g.challenge50_team},{"team_power",team50_power(g.challenge50_team)},
      {"plays",g.challenge50_plays},{"wins",g.challenge50_wins},
      {"best",g.challenge50_best}}},
    {"team_presets",presets},{"counts",g.counts50},
    {"guestbook",g.guestbook50},{"journal",g.journal50},
    {"note","50 : facettes IA partout (pets poses, bâtiments 4 vues, décor, œufs, icônes, arène), Atelier de création et réglages graphisme/gameplay. Vues IA détourées dans la scène 3D choisies selon l'angle, pas un vrai modèle 3D articulé ; procédural 47/48 en repli réglable. Visites et adversaires simulés hors ligne."}};
}
json respond50(bool ok,const std::string& msg,json extra=json::object()){
  json r={{"ok",ok},{"message",msg},{"v50",v50_json(0)}};
  for(auto& [k,v]:extra.items()) r[k]=v;
  return r;
}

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
                            {"custom1",d.custom1},{"custom2",d.custom2},{"custom3",d.custom3},{"custom_material",d.custom_material},
                            {"material1",d.material1},{"material2",d.material2},{"material3",d.material3},{"anim_pose",d.anim_pose},{"habitat_slot",d.habitat_slot},{"wishlist",d.wishlist},
                            {"aura",d.aura},{"island",d.island},{"role",d.role},{"equipment",d.equipment},
                            {"rune",d.rune},{"talent_level",d.talent_level},{"endurance_training",d.endurance_training},
                            {"bond",d.bond},{"formation",d.formation},{"earned_titles",d.earned_titles},
                            {"evolution_pity",d.evolution_pity},{"evolution_attempts",d.evolution_attempts},
                            {"evolution_history",d.evolution_history},{"evolution_branch",d.evolution_branch},
                            {"size_tier",d.size_tier},{"locked",d.locked},{"deck_slot",d.deck_slot},
                            {"parent_a",d.parent_a},{"parent_b",d.parent_b},{"generation",d.generation},{"inherited_traits",d.inherited_traits},
                            {"iv36",json::array({d.iv36[0],d.iv36[1],d.iv36[2],d.iv36[3],d.iv36[4],d.iv36[5]})},
                            {"nature36",d.nature36}});
  j["eggs"] = json::array();
  for (auto& e : g.eggs) { const Species* esp=find_species(e.species);
    j["eggs"].push_back({{"id", e.id}, {"species", e.species},
                         {"ready_at", e.ready_at}, {"total", e.total},{"shiny",e.shiny},{"form",e.form},
                         {"egg_pattern",esp?esp->egg_pattern:0},{"xp_reward",e.xp_reward>0?e.xp_reward:egg_xp_reward_for(esp)},{"size_tier",e.size_tier},{"secret",e.secret},
                         {"parent_a",e.parent_a},{"parent_b",e.parent_b},{"generation",e.generation},{"inherited_traits",e.inherited_traits}}); }
  j["breed"] = {{"a", g.breed_a}, {"b", g.breed_b}, {"ready_at", g.breed_ready_at},
                {"species",g.breed_species},{"xp_reward",g.breed_xp_reward},
                {"preview_a",g.breed_preview_a},{"preview_b",g.breed_preview_b}};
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
  j["schema"]=17; j["orbs"]=g.orbs; j["universal_fragments"]=g.universal_fragments;
  j["element_fragments"]=g.element_fragments; j["species_fragments"]=g.species_fragments;
  j["decor_inventory"]=g.decor_inventory; j["current_island"]=g.current_island;
  j["avatar"]={{"x",g.avatar_x},{"y",g.avatar_y},{"steps",g.explore_steps}};
  j["islands"]=json::array();
  for(auto& isl:g.islands){ json ij={{"id",isl.id},{"name",isl.name},{"theme",isl.theme},{"level",isl.level},{"placements",json::array()}};
    for(auto& pl:isl.placements) ij["placements"].push_back({{"uid",pl.uid},{"kind",pl.kind},{"item",pl.item},{"label",pl.label},{"x",pl.x},{"y",pl.y},{"rot",pl.rot},{"fx",placement_fx(pl)},{"fy",placement_fy(pl)},{"origin",pl.origin}});
    j["islands"].push_back(ij); }
  j["encounter"]={{"active",g.encounter_active},{"species",g.encounter_species},{"level",g.encounter_level},{"hp",g.encounter_hp},{"max_hp",g.encounter_max_hp},{"shiny",g.encounter_shiny},{"monster",g.encounter_monster},{"catch",g.encounter_catch}};
  j["dungeon_best"]=g.dungeon_best; j["tournament"]={{"round",g.tournament_round},{"wins",g.tournament_wins},{"active",g.tournament_active}};
  j["guild"]={{"level",g.guild_level},{"xp",g.guild_xp},{"donations",g.guild_donations},{"boss_hp",g.guild_boss_hp}};
  j["event"]={{"day",g.event_day},{"progress",g.event_progress},{"claimed",g.event_claimed}};
  j["conversion"]={{"day",g.conversion_day},{"count",g.conversion_count}};
  j["captures"]=g.captures; j["dungeons_won"]=g.dungeons_won; j["discovered"]=g.discovered;
  j["inventory"]=g.inventory; j["trade_history"]=g.trade_history; j["bot_xp"]=g.bot_xp; j["bot_relations"]=g.bot_relations;
  j["market_sold"]=g.market_sold; j["event_progress_map"]=g.event_progress_map; j["event_stage"]=g.event_stage;
  j["interior_visits"]=g.interior_visits; j["interior_last"]=g.interior_last;
  j["discovered_nodes"]=g.discovered_nodes; j["visited_nodes"]=g.visited_nodes;
  j["archipelago"]={{"x",g.archipelago_x},{"y",g.archipelago_y}};
  j["guild_war"]={{"points",g.guild_war_points},{"wins",g.guild_war_wins}};
  j["interior"]={{"active",g.interior_active},{"item",g.interior_item},{"label",g.interior_label},{"npc",g.interior_npc},
                 {"room",g.interior_room},{"island",g.interior_island},{"uid",g.interior_uid},{"seed",g.interior_seed},{"room_index",g.interior_room_index}};
  j["notifications"]=g.notifications; j["quality_mode"]=g.quality_mode;
  j["dungeon_run"]={{"id",g.dungeon_run_id},{"floor",g.dungeon_run_floor},{"room",g.dungeon_run_room}};
  j["trades_done"]=g.trades_done; j["interiors_done"]=g.interiors_done; j["travels_done"]=g.travels_done;
  j["habitat_bank"]=g.habitat_bank; j["wishlist_species"]=g.wishlist_species;
  j["negotiation_round"]=g.negotiation_round; j["negotiation_patience"]=g.negotiation_patience;
  j["negotiation_status"]=g.negotiation_status; j["auction_high"]=g.auction_high;
  j["auction_round"]=g.auction_round; j["auction_leader"]=g.auction_leader;
  j["people_mood"]=g.people_mood; j["people_progress_at"]=g.people_progress_at;
  // Schéma 7 (5.0) : îles thématiques + tours gardiennes.
  j["themed_islands"]=json::array();
  for(int i=0;i<8;++i) j["themed_islands"].push_back({{"id",i},{"unlocked",g.themed_unlocked[i]},{"level",g.themed_level[i]}});
  j["current_themed_island"]=g.current_themed_island;
  j["guardian_towers"]=json::array();
  for(int e=0;e<10;++e) j["guardian_towers"].push_back({{"element",e},{"level",g.tower_level[e]},{"dragon_id",g.tower_dragon[e]}});
  j["structure_inventory"]=g.structure_inventory; j["hero_power"]=g.hero_power;
  j["world_zone"]=g.world_zone; j["visited_zones"]=g.visited_zones;
  j["daily"]={{"last_day",g.daily_last_day},{"streak",g.daily_streak},{"claimed_day",g.daily_claimed_day}};
  j["era"]={{"current",g.current_era},{"unlocked",g.era_unlocked}};
  j["artifacts"]=g.artifacts; j["museum"]={{"level",g.museum_level},{"donations",g.museum_donations}};
  j["kingdom_levels"]=g.kingdom_levels;
  j["hero"]={{"level",g.hero_level},{"talent",g.hero_talent},{"equipment",g.hero_equipment},{"rune",g.hero_rune}};
  j["kingdom_war"]={{"trophies",g.trophies},{"raid_wins",g.raid_wins},{"raid_losses",g.raid_losses},
    {"defense_wins",g.defense_wins},{"defense_losses",g.defense_losses},{"shield_until",g.shield_until},
    {"scouted",g.scouted_kingdom},{"history",g.raid_history}};
  j["dungeon_route"]=g.dungeon_route; j["dungeon_sweeps"]=g.dungeon_sweeps;
  j["egg_shop_state"]={{"pity",g.egg_pity},{"history",g.egg_history},{"last_results",g.egg_last_results},
    {"opened",g.eggs_opened},{"luck_charges",g.egg_luck_charges},{"auto_hatch",g.egg_auto_hatch}};
  j["index_rewards_claimed"]=g.index_rewards_claimed;
  j["trade_board_state"]={{"refresh",g.trade_refresh_count},{"query",g.trade_query},
    {"element",g.trade_filter_element},{"rarity",g.trade_filter_rarity},
    {"min_value",g.trade_min_value},{"max_value",g.trade_max_value},{"sort",g.trade_sort}};
  j["guild_live"]={{"banner",g.guild_banner},{"chat",g.guild_chat},{"quests_claimed",g.guild_quests_claimed}};
  j["trainer_journal"]=g.trainer_journal; j["breed_history"]=g.breed_history;
  j["avatar_target"]={{"x",g.avatar_tx},{"y",g.avatar_ty}};
  j["strategy12"]={{"construction_finish",g.construction_finish},{"layouts",g.layouts},
    {"formation_dragons",g.formation_dragons},{"formation_roles",g.formation_roles},
    {"skill_levels",g.skill_levels},{"ai_mode",g.ai_mode},{"sim_day",g.sim_day},
    {"sim_journal",g.sim_journal},{"battle_replay",g.battle_replay},
    {"market_prices",g.market_prices},{"defense_tests",g.defense_tests},
    {"defense_test_wins",g.defense_test_wins},{"season_choice",g.season_choice}};
  j["bubble13"]={{"gum",g.bubble_gum},{"size",g.bubble_size},{"best",g.bubble_best},
    {"world",g.bubble_world},{"enchants",g.bubble_enchants},{"potions",g.bubble_potions},
    {"boost_until",g.bubble_boost_until},{"blows",g.bubble_blows}};
  j["kingdom13"]={{"districts_unlocked",g.districts_unlocked},{"army_level",g.army_level},
    {"spell_levels",g.spell_levels},{"league_points",g.league_points},
    {"raid_stars",g.raid_stars},{"raid_loot_gold",g.raid_loot_gold},
    {"war_attack_points",g.war_attack_points},{"revenge_targets",g.revenge_targets},
    {"diagnostic_log",g.diagnostic_log}};
  j["v14"]={{"wood",g.wood},{"stone",g.stone},{"tools",g.tools},
    {"island_ring",g.island_ring},{"terraform",g.terraform_levels},
    {"idle_stage",g.idle_stage},{"idle_wave",g.idle_wave},{"idle_auto",g.idle_auto},
    {"prestige",g.prestige_count},{"reputation",g.reputation},
    {"gear",g.gear_levels},{"talents",g.talent_levels},
    {"offline_last_claim",g.offline_last_claim},{"daily14_day",g.daily14_day},
    {"idle_boss_wins",g.idle_boss_wins},
    {"village_counts",g.village_counts},{"village_jobs",g.village_jobs},
    {"villagers",g.villagers},{"village_last_collect",g.village_last_collect},
    {"village_collected",g.village_collected},
    {"mode_levels",g.mode_levels},{"mode_wins",g.mode_wins},
    {"mode_extra",g.mode_extra},{"mode_plays",g.mode_plays}};
  j["v15"]={{"adventure_chapter",g.adventure_chapter},{"adventure_node",g.adventure_node},
    {"adventure_stars",g.adventure15_stars},{"wild_species",g.wild_species},
    {"wild_level",g.wild_level},{"wild_hp",g.wild_hp},{"wild_max_hp",g.wild_max_hp},
    {"wild_animation",g.wild_animation},{"wild_captures",g.wild_captures},{"wild_wins",g.wild_wins},
    {"openworld_islands_bought",g.openworld_islands_bought},{"forge",g.forge15_levels},
    {"character_style",g.character_style},{"character_color",g.character_color},
    {"character_title",g.character_title},{"td_level",g.td15_level},
    {"arena_card_level",g.arena_card15_level},{"tournament_wins",g.tournament15_wins},
    {"boss_war_damage",g.boss_war15_damage},{"kingdom_visits",g.kingdom_visits15},
    {"replays",g.replays15},{"breed_relaunch",g.breed_relaunch_count},
    {"crowns",g.crowns15},{"chest_opens",g.chest_opens15},{"summons",g.summons15},
    {"clan_attacks_used",g.clan_attacks_used15},{"chest_ready",g.chest_ready15},
    {"chest_rewards",g.chest_rewards15},{"card_collection",g.card_collection15},
    {"siege_level",g.siege15_level},{"emblem",g.emblem15},{"relics",g.relics15}};
  j["v16"]={{"theme",g.kingdom_theme16},{"ground",g.kingdom_ground16},{"banner",g.kingdom_banner16},
    {"stored",g.stored16},{"pos",g.building_pos16},{"shop_bought",g.shop16_bought},
    {"wild_step",g.wild16_step},{"boss_hp",g.boss16_hp},{"boss_max_hp",g.boss16_max_hp},
    {"boss_level",g.boss16_level},{"boss_participants",g.boss16_participants},
    {"guild_donations",g.guild16_donations},{"guild_quests",g.guild16_quests_done},
    {"guild_coffers",g.guild16_coffers},{"visit_target",g.visit16_target},
    {"visit_count",g.visit16_count},{"evo_species",g.evo16_species},{"evo_stage",g.evo16_stage},
    {"loading_seen",g.loading16_seen},{"menu_battles",g.menu16_battles}};
  j["v25"]={{"deck",g.raid25_deck},{"wins",g.raid25_wins},{"losses",g.raid25_losses},
    {"best_destruction",g.raid25_best_destruction},{"loot_gold",g.raid25_loot_gold},
    {"loot_gems",g.raid25_loot_gems},{"loot_fragments",g.raid25_loot_fragments},
    {"cards_won",g.raid25_cards_won},{"eggs_won",g.raid25_eggs_won},
    {"sim_day",g.raid25_sim_day},{"card_levels",g.raid25_card_levels},
    {"replays",g.raid25_replays},{"journal",g.raid25_journal},
    {"last_target",g.raid25_last_target},{"last_result",g.raid25_last_result}};
  j["v30"]={{"dd_day",g.dd30_day},{"dd_attempts",g.dd30_attempts},{"dd_wins",g.dd30_wins_total},
    {"tower_floor",g.tower30_floor},{"tower_best",g.tower30_best},
    {"tower_checkpoint",g.tower30_checkpoint},{"tower_wins",g.tower30_wins},
    {"pass_season",g.pass30_season},{"pass_points",g.pass30_points},{"pass_claimed",g.pass30_claimed},
    {"achievements_claimed",g.achievements30_claimed},{"element_coll_claimed",g.element_coll30_claimed},
    {"fish_collection",g.fish30_collection},{"fish_best_cm",g.fish30_best_cm},{"fish_casts",g.fish30_casts},
    {"quiz_streak",g.quiz30_streak},{"quiz_best_streak",g.quiz30_best_streak},
    {"companion_care_day",g.companion30_care_day},{"companion_cares_today",g.companion30_cares_today},
    {"companion_cares_total",g.companion30_cares_total}};
  j["v31"]={{"levels",g.levels31},{"counts",g.counts31},{"claimed",g.claimed31},
    {"defense_log",g.defense_log31},{"friends",g.friends31},
    {"shield_until",g.shield_until31},{"boost_until",g.boost_until31},
    {"login_day",g.login_day31},{"mail_day",g.mail_day31},
    {"gem_collect",g.gem_collect31},{"farm_collect",g.farm_collect31},
    {"login_streak",g.login_streak31},{"clan_troops",g.clan_troops31},
    {"sweep_tickets",g.sweep_tickets31},{"revenge_ready",g.revenge_ready31},
    {"last_attacker",g.last_attacker31}};
  j["v32"]={{"plays",g.plays32},{"wins",g.wins32},{"best",g.best32},
    {"arena_trophies",g.arena32_trophies},{"arena_crowns",g.arena32_crowns},
    {"arena_chests",g.arena32_chests},{"arena_wins",g.arena32_wins},
    {"arena_losses",g.arena32_losses},{"arena_draws",g.arena32_draws},
    {"arena_streak",g.arena32_streak},{"arena_best_streak",g.arena32_best_streak},
    {"td_best_wave",g.td32_best_wave},{"arena_claimed",g.arena32_claimed}};
  j["v33"]={{"branch",g.branch33},{"week_branch",g.week_branch33},{"month_sap",g.month_sap33},
    {"choices",g.choices33},{"daily_op",g.daily_op33},{"sap",g.sap33},
    {"total_actions",g.total_actions33},{"guardian_bond",g.guardian_bond33},
    {"streak",g.streak33},{"last_day",g.last_day33},{"rift_week",g.rift_week33},
    {"rift_progress",g.rift_progress33},{"rift_wins",g.rift_wins33},
    {"boss_damage",g.boss_damage33},{"boss_attempts",g.boss_attempts33},
    {"boss_wins",g.boss_wins33},{"boss_day",g.boss_day33},
    {"claimed",g.claimed33},{"journal",g.journal33},{"titles",g.titles33}};
  j["v34"]={{"counts",g.counts34},{"best",g.best34},{"daily",g.daily34},
    {"values",g.values34},{"journal",g.journal34},{"total",g.total34},{"wins",g.wins34}};
  j["v35"]={{"counts",g.counts35},{"values",g.values35},{"furniture",g.furniture35},
    {"research",g.research35},{"garrison",g.garrison35},{"prod",g.prod35},
    {"journal",g.journal35},{"presets",g.presets35},{"total",g.total35},{"wins",g.wins35},
    {"spark",g.spark35},{"pity",g.pity35},{"rune_set",g.rune_set35},{"rune_power",g.rune_power35},
    {"genome_a",g.genome_a35},{"genome_b",g.genome_b35},{"nature_lock",g.nature_lock35},
    {"evo_cond",g.evo_cond35},{"comfort",g.comfort35},{"season",g.season35},
    {"season_points",g.season_points35},{"season_start",g.season_start35},
    {"action_best",g.action_best35},{"action_wins",g.action_wins35},
    {"genome_dragon_a",g.genome_dragon_a35},{"genome_dragon_b",g.genome_dragon_b35},
    {"daily",g.daily35}};
  j["v36"]={{"counts",g.counts36},{"best",g.best36},{"daily",g.daily36},
    {"values",g.values36},{"journal",g.journal36},{"total",g.total36},
    {"wins",g.wins36},{"war",g.war36}};
  j["v37"]={{"hub_last",g.hub37_last},{"feed_evolutions",g.feed_evolutions37},
    {"islands_direct",g.islands_direct37},{"wander_seen",g.wander_seen37},
    {"building_tier_ups",g.building_tier_ups37},{"journal",g.journal37}};
  j["v38"]={{"yaw",g.cam38_yaw},{"pitch",g.cam38_pitch},{"dist",g.cam38_dist},
    {"panx",g.cam38_panx},{"panz",g.cam38_panz},{"uses",g.cam38_uses},{"coevo",g.coevo38_count}};
  j["v39"]={{"kingdom_player_placements_only",true},{"raid_owned_pets_only",true},
    {"direction","Castle Clash + Yo-kai Watch + Pokemon, aucun Elvenar"}};
  j["v40"]={{"interactions",g.interact40_count},{"kinds",g.interact40_kinds},
    {"duel_wins",g.duel40_wins},{"duel_played",g.duel40_played}};
  j["v42"]={{"counts",g.counts42},{"journal",g.journal42},{"assign",g.assign42},
    {"pity",g.pity42},{"radar_species",g.radar42_species},{"radar_level",g.radar42_level},
    {"radar_friend",g.radar42_friend},{"radar_step",g.radar42_step},
    {"battle_active",g.battle42_active},{"enemy_hp",g.battle42_enemy_hp},
    {"enemy_max",g.battle42_enemy_max},{"turn",g.battle42_turn},{"energy",g.battle42_energy},
    {"shield",g.battle42_shield},{"trap",g.battle42_trap},{"enemy_ult",g.battle42_enemy_ult},
    {"hand",g.hand42},{"battle_log",g.battle42_log}};
  j["v43"]={{"menu_x",g.menu43_x},{"menu_pet",g.menu43_pet},{"layer",g.layer43},
    {"biome",g.biome43},{"counts",g.counts43},{"wins",g.wins43},
    {"style",g.style43},{"journal",g.journal43}};
  j["v44"]={{"chosen",g.chosen44},{"opponent",g.opponent44},{"journal",g.journal44}};
  j["v45"]={{"menu_element",g.menu45_element},{"menu_egg_id",g.menu45_egg_id},
    {"menu_source",g.menu45_source},{"building_assign",g.building45_assign},
    {"counts",g.counts45},{"wild_captures",g.wild45_captures},
    {"wild_visits",g.wild45_visits},{"journal",g.journal45}};
  j["v46"]={{"favorites",g.fav46},{"recents",g.recent46},
    {"counts",g.counts46},{"journal",g.journal46}};
  j["v47"]={{"difficulty",g.difficulty47},{"modifiers",g.modifiers47},
    {"records",g.records47},{"history",g.history47},
    {"challenges_claimed",g.challenges47},{"baselines",g.baselines47},
    {"counts",g.counts47},{"journal",g.journal47}};
  j["v48"]={{"teams48",g.teams48},
    {"expedition",{{"active",g.exp48_active},{"pet_ids",g.exp48_pets},
      {"ends_at",g.exp48_ends_at},{"hours",g.exp48_hours},
      {"reward_gold",g.exp48_reward_gold},{"reward_food",g.exp48_reward_food}}},
    {"harvest_count",g.harvest48_count},{"harvest_gold",g.harvest48_gold},
    {"harvest_full_count",g.harvest48_full_count},
    {"expedition_done",g.expedition48_done},
    {"counts",g.counts48},{"journal",g.journal48}};
  j["v49"]={{"pet_mode",g.pet_mode49},
    {"counts",g.counts49},{"journal",g.journal49}};
  j["v50"]={{"settings",g.settings50},{"preset",g.preset50},
    {"variant",{{"dragon_id",g.variant50_dragon},{"palette",g.variant50_palette},
      {"accessory",g.variant50_accessory},{"aura",g.variant50_aura},
      {"name",g.variant50_name},{"title",g.variant50_title}}},
    {"banner",{{"c1",g.banner50_c1},{"c2",g.banner50_c2},
      {"emblem",g.banner50_emblem},{"motto",g.banner50_motto}}},
    {"theme",g.theme50},
    {"challenge",{{"mode",g.challenge50_mode},{"difficulty",g.challenge50_difficulty},
      {"mods",g.challenge50_mods},{"team",g.challenge50_team},
      {"plays",g.challenge50_plays},{"wins",g.challenge50_wins},
      {"best",g.challenge50_best}}},
    {"team_presets",g.team_presets50},{"counts",g.counts50},
    {"guestbook",g.guestbook50},{"journal",g.journal50}};
  j["trade_session"]={{"active",g.trade_active},{"bot",g.trade_bot},{"my_dragons",g.trade_my_dragons},
    {"my_items",g.trade_my_items},{"bot_items",g.trade_bot_items},{"bot_species",g.trade_bot_species},
    {"my_accept",g.trade_my_accept},{"bot_accept",g.trade_bot_accept},{"deadline",g.trade_deadline},{"round",g.trade_round}};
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
      d.level = std::clamp(dj.value("level", 1), 1, 100);
      d.xp = dj.value("xp", 0);
      d.stage = std::clamp(dj.value("stage", 0), 0, 8);
      d.fav = dj.value("fav", false);
      d.habitat = dj.value("habitat", -1);
      d.stars=std::clamp(dj.value("stars",0),0,5); d.rank=std::clamp(dj.value("rank",0),0,10);
      d.grade=std::clamp(dj.value("grade",0),0,10); d.form=std::clamp(dj.value("form",0),0,3);
      d.shiny=dj.value("shiny",false); d.companion=dj.value("companion",false);
      d.custom1=dj.value("custom1",-1); d.custom2=dj.value("custom2",-1); d.custom3=dj.value("custom3",-1);
      d.material1=dj.value("material1",-1); d.material2=dj.value("material2",-1); d.material3=dj.value("material3",-1);
      d.anim_pose=std::clamp(dj.value("anim_pose",0),0,6); d.habitat_slot=std::clamp(dj.value("habitat_slot",0),0,20);
      d.wishlist=dj.value("wishlist",false);
      d.custom_material=dj.value("custom_material",-1); d.aura=dj.value("aura",0); d.island=dj.value("island",0);
      d.role=dj.value("role",std::string("Auto")); d.equipment=dj.value("equipment",std::string("")); d.rune=dj.value("rune",std::string(""));
      d.talent_level=std::clamp(dj.value("talent_level",0),0,20); d.endurance_training=std::clamp(dj.value("endurance_training",0),0,50);
      d.bond=std::clamp(dj.value("bond",0),0,100); d.formation=std::clamp(dj.value("formation",0),0,2);
      d.earned_titles=dj.value("earned_titles",std::vector<std::string>{});
      d.evolution_pity=std::clamp(dj.value("evolution_pity",0),0,20);
      d.evolution_attempts=std::max(0,dj.value("evolution_attempts",0));
      d.evolution_history=dj.value("evolution_history",std::vector<std::string>{});
      d.evolution_branch=dj.value("evolution_branch",std::string("Sûre"));
      d.size_tier=std::clamp(dj.value("size_tier",0),0,2); d.locked=dj.value("locked",false);
      d.deck_slot=std::clamp(dj.value("deck_slot",-1),-1,5);
      d.parent_a=dj.value("parent_a",-1); d.parent_b=dj.value("parent_b",-1);
      d.generation=std::clamp(dj.value("generation",0),0,999);
      d.inherited_traits=dj.value("inherited_traits",std::vector<std::string>{});
      try{ // 36.0 additif tolérant : absent/corrompu = IV inconnus, partie gardée
        if(dj.contains("iv36")&&dj["iv36"].is_array())
          for(size_t i=0;i<std::min<size_t>(dj["iv36"].size(),6);++i)
            if(dj["iv36"][i].is_number_integer())
              d.iv36[i]=std::clamp(dj["iv36"][i].get<int>(),-1,31);
        if(dj.contains("nature36")&&dj["nature36"].is_string())
          d.nature36=dj["nature36"].get<std::string>().substr(0,32);
      }catch(...){}
      ng.dragons.push_back(d);
    }
    for (auto& ej : j.value("eggs", json::array())) {
      Egg e; e.id = ej.value("id", 0);
      e.species = ej.value("species", std::string("feu_0"));
      if (!find_species(e.species)) continue;
      e.ready_at = ej.value("ready_at", int64_t(0));
      e.total = ej.value("total", int64_t(60));
      e.shiny=ej.value("shiny",false); e.form=std::clamp(ej.value("form",0),0,3);
      e.xp_reward=std::max(0,ej.value("xp_reward",0));
      e.size_tier=std::clamp(ej.value("size_tier",0),0,2); e.secret=ej.value("secret",false);
      e.parent_a=ej.value("parent_a",-1); e.parent_b=ej.value("parent_b",-1);
      e.generation=std::clamp(ej.value("generation",0),0,999);
      e.inherited_traits=ej.value("inherited_traits",std::vector<std::string>{});
      ng.eggs.push_back(e);
    }
    auto breed = j.value("breed", json::object());
    ng.breed_a = breed.value("a", -1);
    ng.breed_b = breed.value("b", -1);
    ng.breed_ready_at = breed.value("ready_at", int64_t(0));
    ng.breed_species = breed.value("species", std::string(""));
    if(!ng.breed_species.empty() && !find_species(ng.breed_species)) ng.breed_species="";
    ng.breed_xp_reward = std::max(0,breed.value("xp_reward",0));
    ng.breed_preview_a = breed.value("preview_a",-1);
    ng.breed_preview_b = breed.value("preview_b",-1);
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
    try{ auto v=j.value("v16",json::object());
      ng.kingdom_theme16=std::clamp(v.value("theme",0),0,7);
      ng.kingdom_ground16=std::clamp(v.value("ground",0),0,7);
      ng.kingdom_banner16=std::clamp(v.value("banner",0),0,11);
      ng.stored16=v.value("stored",std::map<std::string,int>{});
      for(auto& kv:ng.stored16)kv.second=std::clamp(kv.second,0,999);
      ng.building_pos16=v.value("pos",std::map<std::string,std::string>{});
      ng.shop16_bought=v.value("shop_bought",std::map<std::string,int>{});
      ng.wild16_step=std::clamp(v.value("wild_step",0),0,3);
      ng.boss16_max_hp=std::clamp(v.value("boss_max_hp",12000),100,10000000);
      ng.boss16_hp=std::clamp(v.value("boss_hp",ng.boss16_max_hp),0,ng.boss16_max_hp);
      ng.boss16_level=std::clamp(v.value("boss_level",1),1,999);
      ng.boss16_participants=v.value("boss_participants",std::vector<std::string>{});
      ng.guild16_donations=std::max(0,v.value("guild_donations",0));
      ng.guild16_quests_done=std::max(0,v.value("guild_quests",0));
      ng.guild16_coffers=std::max(0,v.value("guild_coffers",0));
      ng.visit16_target=v.value("visit_target",std::string(""));
      ng.visit16_count=std::max(0,v.value("visit_count",0));
      ng.evo16_species=v.value("evo_species",std::string(""));
      if(!ng.evo16_species.empty()&&!find_species(ng.evo16_species))ng.evo16_species="";
      ng.evo16_stage=std::clamp(v.value("evo_stage",0),0,9);
      ng.loading16_seen=std::max(0,v.value("loading_seen",0));
      ng.menu16_battles=std::max(0,v.value("menu_battles",0));
    }catch(...){ /* champs 16.0 corrompus : valeurs par défaut, partie gardée */ }
    try{auto v=j.value("v25",json::object());
      ng.raid25_deck=std::clamp(v.value("deck",0),0,3);
      ng.raid25_wins=std::max(0,v.value("wins",0)); ng.raid25_losses=std::max(0,v.value("losses",0));
      ng.raid25_best_destruction=std::clamp(v.value("best_destruction",0),0,100);
      ng.raid25_loot_gold=std::max<int64_t>(0,v.value("loot_gold",int64_t(0)));
      ng.raid25_loot_gems=std::max<int64_t>(0,v.value("loot_gems",int64_t(0)));
      ng.raid25_loot_fragments=std::max<int64_t>(0,v.value("loot_fragments",int64_t(0)));
      ng.raid25_cards_won=std::max(0,v.value("cards_won",0));
      ng.raid25_eggs_won=std::max(0,v.value("eggs_won",0));
      ng.raid25_sim_day=std::max(0,v.value("sim_day",0));
      ng.raid25_card_levels=v.value("card_levels",std::map<std::string,int>{});
      for(auto& kv:ng.raid25_card_levels)kv.second=std::clamp(kv.second,1,20);
      ng.raid25_replays=v.value("replays",std::vector<std::string>{});
      ng.raid25_journal=v.value("journal",std::vector<std::string>{});
      if(ng.raid25_replays.size()>30)ng.raid25_replays.erase(ng.raid25_replays.begin(),ng.raid25_replays.end()-30);
      if(ng.raid25_journal.size()>60)ng.raid25_journal.erase(ng.raid25_journal.begin(),ng.raid25_journal.end()-60);
      ng.raid25_last_target=v.value("last_target",std::string(""));
      ng.raid25_last_result=v.value("last_result",std::string(""));
    }catch(...){/* champs 25 corrompus: défauts, sauvegarde conservée */}
    try{ // 50 : bloc additif, chaque champ tolérant, corrompu = défaut sans perte
      if(j.contains("v50")&&j["v50"].is_object()){
        auto e=j["v50"];
        try{ if(e.contains("settings")&&e["settings"].is_object())
          for(auto& [k,v]:e["settings"].items())
            if(v.is_string()&&setting50_valid(k,v.get<std::string>()))
              ng.settings50[k]=v.get<std::string>();
        }catch(...){}
        try{ std::string pr=e.value("preset",std::string("personnalise"));
          ng.preset50=(pr=="beau"||pr=="fluide"||pr=="calme")?pr:"personnalise";
        }catch(...){}
        try{ auto v=e.value("variant",json::object());
          ng.variant50_dragon=v.value("dragon_id",-1);
          ng.variant50_palette=std::clamp(v.value("palette",0),0,9);
          ng.variant50_accessory=std::clamp(v.value("accessory",0),0,9);
          ng.variant50_aura=std::clamp(v.value("aura",0),0,9);
          ng.variant50_name=clean47_label(v.value("name",std::string("")),40);
          ng.variant50_title=clean47_label(v.value("title",std::string("")),60);
        }catch(...){}
        try{ auto b=e.value("banner",json::object());
          ng.banner50_c1=std::clamp(b.value("c1",2),0,9);
          ng.banner50_c2=std::clamp(b.value("c2",6),0,9);
          ng.banner50_emblem=std::clamp(b.value("emblem",0),0,9);
          ng.banner50_motto=clean47_label(b.value("motto",std::string("")),80);
        }catch(...){}
        try{ ng.theme50=std::clamp(e.value("theme",0),0,7); }catch(...){}
        try{ auto c=e.value("challenge",json::object());
          std::string md=c.value("mode",std::string("combat"));
          ng.challenge50_mode=(md=="raid"||md=="arene"||md=="defense"||md=="boss")?md:"combat";
          ng.challenge50_difficulty=std::clamp(c.value("difficulty",2),1,3);
          if(c.contains("mods")&&c["mods"].is_object())
            for(auto& [k,v]:c["mods"].items())
              if(modifier47_known(k)&&v.is_number()) ng.challenge50_mods[k]=v.get<int>()?1:0;
          if(c.contains("team")&&c["team"].is_array())
            for(auto& t:c["team"]) if(t.is_number_integer()&&(int)ng.challenge50_team.size()<6)
              ng.challenge50_team.push_back(t.get<int>());
          ng.challenge50_plays=std::max(0,c.value("plays",0));
          ng.challenge50_wins=std::max(0,c.value("wins",0));
          ng.challenge50_best=std::max<int64_t>(0,c.value("best",int64_t(0)));
        }catch(...){}
        try{ if(e.contains("team_presets")&&e["team_presets"].is_object())
          for(auto& [k,v]:e["team_presets"].items()){
            if(!v.is_array()||k.size()>80) continue;
            std::vector<int> ids;
            for(auto& t:v) if(t.is_number_integer()&&(int)ids.size()<8)
              ids.push_back(t.get<int>());
            if(!ids.empty()) ng.team_presets50[k]=ids;
          }
        }catch(...){}
        try{ if(e.contains("counts")&&e["counts"].is_object())
          for(auto& [k,v]:e["counts"].items())
            if(v.is_number()&&route46_id_ok(k)) ng.counts50[k]=v.get<int>();
        }catch(...){}
        try{ if(e.contains("guestbook")&&e["guestbook"].is_array())
          for(auto& t:e["guestbook"]) if(t.is_string()&&ng.guestbook50.size()<20)
            ng.guestbook50.push_back(clean47_label(t.get<std::string>(),200));
        }catch(...){}
        try{ if(e.contains("journal")&&e["journal"].is_array())
          for(auto& t:e["journal"]) if(t.is_string()&&ng.journal50.size()<40)
            ng.journal50.push_back(clean47_label(t.get<std::string>(),200));
        }catch(...){}
        // Variante/équipes pointant un pet disparu : nettoyées sans perte du reste.
        auto owned50=[&](int id){ for(auto& d:ng.dragons) if(d.id==id) return true;
          return false; };
        if(ng.variant50_dragon>=0&&!owned50(ng.variant50_dragon))
          ng.variant50_dragon=-1;
        ng.challenge50_team.erase(std::remove_if(ng.challenge50_team.begin(),
          ng.challenge50_team.end(),[&](int id){return !owned50(id);}),
          ng.challenge50_team.end());
        for(auto it=ng.team_presets50.begin();it!=ng.team_presets50.end();){
          it->second.erase(std::remove_if(it->second.begin(),it->second.end(),
            [&](int id){return !owned50(id);}),it->second.end());
          if(it->second.empty()) it=ng.team_presets50.erase(it); else ++it;
        }
      }
    }catch(...){ /* v50 absent/corrompu : défauts 50, sauvegarde gardée */ }
    ng.schema=17; ng.schema_v2=17; ng.orbs=j.value("orbs",int64_t(5)); ng.universal_fragments=j.value("universal_fragments",0);
    auto ef=j.value("element_fragments",json::array()); for(size_t i=0;i<std::min<size_t>(ef.size(),10);++i) ng.element_fragments[i]=ef[i].get<int>();
    ng.species_fragments=j.value("species_fragments",std::map<std::string,int>{});
    ng.decor_inventory=j.value("decor_inventory",std::map<std::string,int>{});
    ng.current_island=j.value("current_island",0);
    auto av=j.value("avatar",json::object()); ng.avatar_x=av.value("x",50.0); ng.avatar_y=av.value("y",55.0); ng.explore_steps=av.value("steps",int64_t(0));
    for(auto& ij:j.value("islands",json::array())){ Island isl; isl.id=ij.value("id",0); isl.name=ij.value("name",island_name_for(isl.id)); isl.theme=ij.value("theme",isl.id%10); isl.level=ij.value("level",1);
      for(auto& pj:ij.value("placements",json::array())){ Placement pl; pl.uid=pj.value("uid",0);
        pl.kind=pj.value("kind",std::string("decor")); pl.item=pj.value("item",std::string("arbre"));
        pl.label=pj.value("label",std::string("Décor")); pl.x=pj.value("x",0); pl.y=pj.value("y",0);
        pl.rot=pj.value("rot",0); pl.fx=pj.value("fx",-1.0); pl.fy=pj.value("fy",-1.0); pl.origin=pj.value("origin",std::string("legacy"));
        normalize_placement_free(pl); isl.placements.push_back(pl); }
      ng.islands.push_back(isl); }
    auto enc=j.value("encounter",json::object()); ng.encounter_active=enc.value("active",false); ng.encounter_species=enc.value("species",std::string("")); ng.encounter_level=enc.value("level",1); ng.encounter_hp=enc.value("hp",1); ng.encounter_max_hp=enc.value("max_hp",1); ng.encounter_shiny=enc.value("shiny",false); ng.encounter_monster=enc.value("monster",false); ng.encounter_catch=enc.value("catch",30);
    ng.dungeon_best=j.value("dungeon_best",std::map<std::string,int>{});
    auto tor=j.value("tournament",json::object()); ng.tournament_round=tor.value("round",0); ng.tournament_wins=tor.value("wins",0); ng.tournament_active=tor.value("active",false);
    auto gu=j.value("guild",json::object()); ng.guild_level=gu.value("level",1); ng.guild_xp=gu.value("xp",0); ng.guild_donations=gu.value("donations",0); ng.guild_boss_hp=gu.value("boss_hp",5000);
    auto ev=j.value("event",json::object()); ng.event_day=ev.value("day",std::string("")); ng.event_progress=ev.value("progress",0); ng.event_claimed=ev.value("claimed",false);
    auto cv=j.value("conversion",json::object()); ng.conversion_day=cv.value("day",std::string("")); ng.conversion_count=cv.value("count",0);
    ng.captures=j.value("captures",int64_t(0)); ng.dungeons_won=j.value("dungeons_won",int64_t(0));
    ng.discovered=j.value("discovered",std::vector<std::string>{});
    ng.inventory=j.value("inventory",std::map<std::string,int>{});
    ng.trade_history=j.value("trade_history",std::vector<std::string>{});
    ng.bot_xp=j.value("bot_xp",std::map<std::string,int>{}); ng.bot_relations=j.value("bot_relations",std::map<std::string,int>{});
    ng.market_sold=j.value("market_sold",std::map<std::string,int>{});
    ng.event_progress_map=j.value("event_progress_map",std::map<std::string,int>{});
    ng.event_stage=j.value("event_stage",std::map<std::string,int>{});
    ng.interior_visits=j.value("interior_visits",std::map<std::string,int>{});
    ng.interior_last=j.value("interior_last",std::map<std::string,int64_t>{});
    ng.discovered_nodes=j.value("discovered_nodes",std::vector<std::string>{});
    ng.visited_nodes=j.value("visited_nodes",std::vector<std::string>{});
    auto arch=j.value("archipelago",json::object()); ng.archipelago_x=arch.value("x",0); ng.archipelago_y=arch.value("y",0);
    auto gw=j.value("guild_war",json::object()); ng.guild_war_points=gw.value("points",0); ng.guild_war_wins=gw.value("wins",0);
    auto inter=j.value("interior",json::object()); ng.interior_active=inter.value("active",false); ng.interior_item=inter.value("item",std::string(""));
    ng.interior_label=inter.value("label",std::string("")); ng.interior_npc=inter.value("npc",std::string("")); ng.interior_room=inter.value("room",std::string(""));
    ng.interior_island=inter.value("island",0); ng.interior_uid=inter.value("uid",-1); ng.interior_seed=inter.value("seed",0); ng.interior_room_index=inter.value("room_index",0);
    ng.notifications=j.value("notifications",true); ng.quality_mode=std::clamp(j.value("quality_mode",1),0,2);
    auto dr=j.value("dungeon_run",json::object()); ng.dungeon_run_id=dr.value("id",-1); ng.dungeon_run_floor=dr.value("floor",0); ng.dungeon_run_room=dr.value("room",0);
    ng.trades_done=j.value("trades_done",int64_t(0)); ng.interiors_done=j.value("interiors_done",int64_t(0)); ng.travels_done=j.value("travels_done",int64_t(0));
    { auto hb=j.value("habitat_bank",json::array()); for(size_t i=0;i<std::min<size_t>(hb.size(),10);++i) ng.habitat_bank[i]=hb[i].get<int64_t>(); }
    ng.wishlist_species=j.value("wishlist_species",std::vector<std::string>{});
    ng.negotiation_round=j.value("negotiation_round",std::map<std::string,int>{});
    ng.negotiation_patience=j.value("negotiation_patience",std::map<std::string,int>{});
    ng.negotiation_status=j.value("negotiation_status",std::map<std::string,std::string>{});
    ng.auction_high=j.value("auction_high",std::map<std::string,int>{});
    ng.auction_round=j.value("auction_round",std::map<std::string,int>{});
    ng.auction_leader=j.value("auction_leader",std::map<std::string,std::string>{});
    ng.people_mood=j.value("people_mood",std::map<std::string,std::string>{});
    ng.people_progress_at=j.value("people_progress_at",int64_t(0));
    // Migration schéma 6 -> 7 sans perte : absents = prairie débloquée, tours vides niveau 1.
    for(auto& ij:j.value("themed_islands",json::array())){
      int id=ij.value("id",-1); if(id<0||id>7) continue;
      ng.themed_unlocked[id]=ij.value("unlocked",id==0);
      ng.themed_level[id]=std::clamp(ij.value("level",ng.themed_unlocked[id]?1:0),0,10);
      if(ng.themed_unlocked[id]&&ng.themed_level[id]<1) ng.themed_level[id]=1;
    }
    ng.themed_unlocked[0]=true; if(ng.themed_level[0]<1) ng.themed_level[0]=1;
    ng.current_themed_island=std::clamp(j.value("current_themed_island",0),0,7);
    if(!ng.themed_unlocked[ng.current_themed_island]) ng.current_themed_island=0;
    for(auto& tj:j.value("guardian_towers",json::array())){
      int e=tj.value("element",-1); if(e<0||e>9) continue;
      ng.tower_level[e]=std::clamp(tj.value("level",1),1,10);
      int did=tj.value("dragon_id",-1);
      const Dragon* dd=nullptr; for(auto& d:ng.dragons) if(d.id==did) dd=&d;
      bool already=false; for(int k=0;k<10;++k) if(ng.tower_dragon[k]==did&&did>=0) already=true;
      // Assignation invalide/incompatible/doublon : tour laissée vide, rien d'autre perdu.
      ng.tower_dragon[e]=(dd&&!already&&habitat_compatible(find_species(dd->species),e))?did:-1;
    }
    ng.structure_inventory=j.value("structure_inventory",std::map<std::string,int>{});
    ng.hero_power=std::clamp(j.value("hero_power",0),0,15);
    ng.world_zone=j.value("world_zone",std::string("capitale_leaf"));
    ng.visited_zones=j.value("visited_zones",std::vector<std::string>{"capitale_leaf"});
    { auto d=j.value("daily",json::object()); ng.daily_last_day=d.value("last_day",int64_t(-1));
      ng.daily_streak=std::max(0,d.value("streak",0)); ng.daily_claimed_day=d.value("claimed_day",int64_t(-1)); }
    { auto t=j.value("trade_session",json::object()); ng.trade_active=t.value("active",false);
      ng.trade_bot=t.value("bot",std::string("")); ng.trade_my_dragons=t.value("my_dragons",std::vector<int>{});
      ng.trade_my_items=t.value("my_items",std::map<std::string,int>{});
      ng.trade_bot_items=t.value("bot_items",std::map<std::string,int>{});
      ng.trade_bot_species=t.value("bot_species",std::vector<std::string>{});
      ng.trade_my_accept=t.value("my_accept",false); ng.trade_bot_accept=t.value("bot_accept",false);
      ng.trade_deadline=t.value("deadline",int64_t(0)); ng.trade_round=t.value("round",0);
      // Un trade restauré ne peut jamais être confirmé sans ré-acceptation.
      ng.trade_my_accept=false; ng.trade_bot_accept=false; ng.trade_deadline=0; }
    { auto er=j.value("era",json::object()); ng.current_era=std::clamp(er.value("current",0),0,7);
      auto un=er.value("unlocked",json::array()); for(size_t i=0;i<std::min<size_t>(un.size(),8);++i) ng.era_unlocked[i]=un[i].get<bool>();
      ng.era_unlocked[0]=true; if(!ng.era_unlocked[ng.current_era]) ng.current_era=0; }
    ng.artifacts=j.value("artifacts",std::map<std::string,int>{});
    { auto mu=j.value("museum",json::object()); ng.museum_level=std::clamp(mu.value("level",1),1,10000); ng.museum_donations=std::max<int64_t>(0,mu.value("donations",int64_t(0))); }
    ng.kingdom_levels=j.value("kingdom_levels",std::map<std::string,int>{});
    for(auto& kv:ng.kingdom_levels) kv.second=std::clamp(kv.second,0,10000);
    for(auto& kv:ng.artifacts) kv.second=std::clamp(kv.second,0,1000000);
    { auto he=j.value("hero",json::object()); ng.hero_level=std::clamp(he.value("level",1),1,999);
      ng.hero_talent=std::clamp(he.value("talent",0),0,999); ng.hero_equipment=std::clamp(he.value("equipment",0),0,999);
      ng.hero_rune=std::clamp(he.value("rune",0),0,999); }
    { auto kw=j.value("kingdom_war",json::object()); ng.trophies=std::max(0,kw.value("trophies",0));
      ng.raid_wins=std::max(0,kw.value("raid_wins",0)); ng.raid_losses=std::max(0,kw.value("raid_losses",0));
      ng.defense_wins=std::max(0,kw.value("defense_wins",0)); ng.defense_losses=std::max(0,kw.value("defense_losses",0));
      ng.shield_until=kw.value("shield_until",int64_t(0)); ng.scouted_kingdom=kw.value("scouted",std::string(""));
      ng.raid_history=kw.value("history",std::vector<std::string>{});
      if(ng.raid_history.size()>30) ng.raid_history.erase(ng.raid_history.begin(),ng.raid_history.end()-30); }
    ng.dungeon_route=std::clamp(j.value("dungeon_route",0),0,2);
    ng.dungeon_sweeps=std::max<int64_t>(0,j.value("dungeon_sweeps",int64_t(0)));
    { auto es=j.value("egg_shop_state",json::object());
      ng.egg_pity=es.value("pity",std::map<std::string,int>{});
      for(auto& kv:ng.egg_pity) kv.second=std::clamp(kv.second,0,10000);
      ng.egg_history=es.value("history",std::vector<std::string>{});
      if(ng.egg_history.size()>60) ng.egg_history.erase(ng.egg_history.begin(),ng.egg_history.end()-60);
      ng.egg_last_results=es.value("last_results",std::vector<std::string>{});
      if(ng.egg_last_results.size()>10) ng.egg_last_results.erase(ng.egg_last_results.begin(),ng.egg_last_results.end()-10);
      ng.eggs_opened=std::max<int64_t>(0,es.value("opened",int64_t(0)));
      ng.egg_luck_charges=std::clamp(es.value("luck_charges",3),0,999);
      ng.egg_auto_hatch=es.value("auto_hatch",true); }
    ng.index_rewards_claimed=j.value("index_rewards_claimed",std::vector<std::string>{});
    { auto tb=j.value("trade_board_state",json::object());
      ng.trade_refresh_count=std::max(0,tb.value("refresh",0));
      ng.trade_query=tb.value("query",std::string(""));
      ng.trade_filter_element=std::clamp(tb.value("element",-1),-1,9);
      ng.trade_filter_rarity=std::clamp(tb.value("rarity",-1),-1,4);
      ng.trade_min_value=std::max(0,tb.value("min_value",0));
      ng.trade_max_value=std::max(0,tb.value("max_value",0));
      ng.trade_sort=std::clamp(tb.value("sort",0),0,3); }
    { auto gl=j.value("guild_live",json::object());
      ng.guild_banner=std::clamp(gl.value("banner",0),0,11);
      ng.guild_chat=gl.value("chat",std::vector<std::string>{});
      if(ng.guild_chat.size()>40) ng.guild_chat.erase(ng.guild_chat.begin(),ng.guild_chat.end()-40);
      ng.guild_quests_claimed=gl.value("quests_claimed",std::vector<std::string>{}); }
    ng.trainer_journal=j.value("trainer_journal",std::vector<std::string>{});
    if(ng.trainer_journal.size()>40) ng.trainer_journal.erase(ng.trainer_journal.begin(),ng.trainer_journal.end()-40);
    ng.breed_history=j.value("breed_history",std::vector<std::string>{});
    if(ng.breed_history.size()>40) ng.breed_history.erase(ng.breed_history.begin(),ng.breed_history.end()-40);
    { auto at=j.value("avatar_target",json::object());
      ng.avatar_tx=at.value("x",-1.0); ng.avatar_ty=at.value("y",-1.0); }
    { auto st=j.value("strategy12",json::object());
      ng.construction_finish=st.value("construction_finish",std::map<std::string,int64_t>{});
      ng.layouts=st.value("layouts",std::map<std::string,std::string>{});
      auto fd=st.value("formation_dragons",json::array());
      for(size_t i=0;i<std::min<size_t>(fd.size(),6);++i)ng.formation_dragons[i]=fd[i].get<int>();
      auto fr=st.value("formation_roles",json::array());
      for(size_t i=0;i<std::min<size_t>(fr.size(),6);++i)ng.formation_roles[i]=fr[i].get<std::string>();
      ng.skill_levels=st.value("skill_levels",std::map<std::string,int>{});
      for(auto& kv:ng.skill_levels)kv.second=std::clamp(kv.second,0,999);
      ng.ai_mode=st.value("ai_mode",std::string("Équilibrée"));
      ng.sim_day=std::max<int64_t>(0,st.value("sim_day",int64_t(0)));
      ng.sim_journal=st.value("sim_journal",std::vector<std::string>{});
      ng.battle_replay=st.value("battle_replay",std::vector<std::string>{});
      ng.market_prices=st.value("market_prices",std::map<std::string,int>{});
      ng.defense_tests=std::max(0,st.value("defense_tests",0));
      ng.defense_test_wins=std::max(0,st.value("defense_test_wins",0));
      ng.season_choice=st.value("season_choice",std::string("Équilibre")); }
    try{ auto bb=j.value("bubble13",json::object());
      ng.bubble_gum=std::max<int64_t>(0,bb.value("gum",int64_t(0)));
      ng.bubble_size=std::clamp(bb.value("size",10),1,100000);
      ng.bubble_best=std::clamp(bb.value("best",ng.bubble_size),1,100000);
      ng.bubble_world=std::clamp(bb.value("world",0),0,7);
      ng.bubble_enchants=bb.value("enchants",std::map<std::string,int>{});
      ng.bubble_potions=bb.value("potions",std::map<std::string,int>{});
      for(auto& kv:ng.bubble_enchants)kv.second=std::clamp(kv.second,0,999);
      for(auto& kv:ng.bubble_potions)kv.second=std::clamp(kv.second,0,9999);
      ng.bubble_boost_until=bb.value("boost_until",int64_t(0));
      ng.bubble_blows=std::max<int64_t>(0,bb.value("blows",int64_t(0)));
    }catch(...){ /* champs bulle corrompus : valeurs par défaut, partie gardée */ }
    try{ auto kk=j.value("kingdom13",json::object());
      ng.districts_unlocked=std::clamp(kk.value("districts_unlocked",1),1,7);
      ng.army_level=std::clamp(kk.value("army_level",1),1,999);
      ng.spell_levels=kk.value("spell_levels",std::map<std::string,int>{});
      for(auto& kv:ng.spell_levels)kv.second=std::clamp(kv.second,0,999);
      ng.league_points=std::max(0,kk.value("league_points",0));
      ng.raid_stars=std::max(0,kk.value("raid_stars",0));
      ng.raid_loot_gold=std::max<int64_t>(0,kk.value("raid_loot_gold",int64_t(0)));
      ng.war_attack_points=std::max(0,kk.value("war_attack_points",0));
      ng.revenge_targets=kk.value("revenge_targets",std::vector<std::string>{});
      if(ng.revenge_targets.size()>12)ng.revenge_targets.erase(ng.revenge_targets.begin(),ng.revenge_targets.end()-12);
      ng.diagnostic_log=kk.value("diagnostic_log",std::vector<std::string>{});
      if(ng.diagnostic_log.size()>40)ng.diagnostic_log.erase(ng.diagnostic_log.begin(),ng.diagnostic_log.end()-40);
    }catch(...){ /* champs royaume corrompus : valeurs par défaut, partie gardée */ }
    try{ auto v=j.value("v14",json::object());
      ng.wood=std::max<int64_t>(0,v.value("wood",int64_t(260)));
      ng.stone=std::max<int64_t>(0,v.value("stone",int64_t(160)));
      ng.tools=std::max<int64_t>(0,v.value("tools",int64_t(20)));
      ng.island_ring=std::clamp(v.value("island_ring",0),0,6);
      ng.terraform_levels=v.value("terraform",std::map<std::string,int>{});
      ng.idle_stage=std::clamp(v.value("idle_stage",1),1,100000);
      ng.idle_wave=std::clamp(v.value("idle_wave",1),1,5);
      ng.idle_auto=v.value("idle_auto",false);
      ng.prestige_count=std::max(0,v.value("prestige",0));
      ng.reputation=std::max(0,v.value("reputation",0));
      ng.gear_levels=v.value("gear",std::map<std::string,int>{});
      ng.talent_levels=v.value("talents",std::map<std::string,int>{});
      ng.offline_last_claim=std::max<int64_t>(0,v.value("offline_last_claim",int64_t(0)));
      ng.daily14_day=v.value("daily14_day",int64_t(-1));
      ng.idle_boss_wins=std::max<int64_t>(0,v.value("idle_boss_wins",int64_t(0)));
      ng.village_counts=v.value("village_counts",std::map<std::string,int>{});
      ng.village_jobs=v.value("village_jobs",std::map<std::string,int>{});
      ng.villagers=std::clamp(v.value("villagers",8),1,10000);
      ng.village_last_collect=std::max<int64_t>(0,v.value("village_last_collect",int64_t(0)));
      ng.village_collected=std::max<int64_t>(0,v.value("village_collected",int64_t(0)));
      ng.mode_levels=v.value("mode_levels",std::map<std::string,int>{});
      ng.mode_wins=v.value("mode_wins",std::map<std::string,int>{});
      ng.mode_extra=v.value("mode_extra",std::map<std::string,int>{});
      ng.mode_plays=std::max<int64_t>(0,v.value("mode_plays",int64_t(0)));
      for(auto* m:{&ng.terraform_levels,&ng.gear_levels,&ng.talent_levels,
          &ng.village_counts,&ng.village_jobs,&ng.mode_levels,&ng.mode_wins,&ng.mode_extra})
        for(auto& kv:*m)kv.second=std::clamp(kv.second,0,100000);
    }catch(...){ /* champs 14.0 corrompus : valeurs par défaut, partie gardée */ }
    try{ auto v=j.value("v15",json::object());
      ng.adventure_chapter=std::clamp(v.value("adventure_chapter",1),1,100000);
      ng.adventure_node=std::clamp(v.value("adventure_node",1),1,12);
      ng.adventure15_stars=v.value("adventure_stars",std::map<std::string,int>{});
      for(auto& kv:ng.adventure15_stars)kv.second=std::clamp(kv.second,0,3);
      ng.wild_species=v.value("wild_species",std::string(""));
      if(!ng.wild_species.empty()&&!find_species(ng.wild_species))ng.wild_species="";
      ng.wild_level=std::clamp(v.value("wild_level",1),1,999);
      ng.wild_max_hp=std::clamp(v.value("wild_max_hp",0),0,1000000);
      ng.wild_hp=std::clamp(v.value("wild_hp",0),0,std::max(0,ng.wild_max_hp));
      ng.wild_animation=v.value("wild_animation",std::string("repos"));
      ng.wild_captures=std::max<int64_t>(0,v.value("wild_captures",int64_t(0)));
      ng.wild_wins=std::max<int64_t>(0,v.value("wild_wins",int64_t(0)));
      ng.openworld_islands_bought=std::clamp(v.value("openworld_islands_bought",0),0,24);
      ng.forge15_levels=v.value("forge",std::map<std::string,int>{});
      for(auto& kv:ng.forge15_levels)kv.second=std::clamp(kv.second,0,999);
      ng.character_style=std::clamp(v.value("character_style",0),0,11);
      ng.character_color=std::clamp(v.value("character_color",0),0,11);
      ng.character_title=std::clamp(v.value("character_title",0),0,11);
      ng.td15_level=std::clamp(v.value("td_level",1),1,100000);
      ng.arena_card15_level=std::clamp(v.value("arena_card_level",1),1,100000);
      ng.tournament15_wins=std::max(0,v.value("tournament_wins",0));
      ng.boss_war15_damage=std::max(0,v.value("boss_war_damage",0));
      ng.kingdom_visits15=std::max(0,v.value("kingdom_visits",0));
      ng.replays15=v.value("replays",std::vector<std::string>{});
      if(ng.replays15.size()>30)ng.replays15.erase(ng.replays15.begin(),ng.replays15.end()-30);
      ng.breed_relaunch_count=std::max(0,v.value("breed_relaunch",0));
      ng.crowns15=std::max(0,v.value("crowns",0));
      ng.chest_opens15=std::max(0,v.value("chest_opens",0));
      ng.summons15=std::max(0,v.value("summons",0));
      ng.clan_attacks_used15=std::max(0,v.value("clan_attacks_used",0));
      ng.chest_ready15=v.value("chest_ready",false);
      ng.chest_rewards15=v.value("chest_rewards",std::vector<std::string>{});
      ng.card_collection15=v.value("card_collection",std::map<std::string,int>{});
      ng.siege15_level=std::clamp(v.value("siege_level",1),1,100000);
      ng.emblem15=std::clamp(v.value("emblem",0),0,11);
      ng.relics15=std::max(0,v.value("relics",0));
    }catch(...){ /* champs 15.0 corrompus : valeurs par défaut, partie gardée */ }
    try{ auto v=j.value("v30",json::object()); // 30.0 additif : absent = valeurs par défaut
      ng.dd30_day=v.value("dd_day",int64_t(-1));
      ng.dd30_attempts=std::clamp(v.value("dd_attempts",0),0,3);
      ng.dd30_wins_total=std::max<int64_t>(0,v.value("dd_wins",int64_t(0)));
      ng.tower30_floor=std::clamp(v.value("tower_floor",0),0,100000);
      ng.tower30_best=std::clamp(v.value("tower_best",0),0,100000);
      ng.tower30_checkpoint=std::clamp(v.value("tower_checkpoint",0),0,100000);
      ng.tower30_wins=std::max<int64_t>(0,v.value("tower_wins",int64_t(0)));
      ng.pass30_season=v.value("pass_season",int64_t(-1));
      ng.pass30_points=std::clamp(v.value("pass_points",0),0,3000);
      ng.pass30_claimed=v.value("pass_claimed",std::vector<int>{});
      ng.achievements30_claimed=v.value("achievements_claimed",std::vector<std::string>{});
      ng.element_coll30_claimed=v.value("element_coll_claimed",std::vector<std::string>{});
      ng.fish30_collection=v.value("fish_collection",std::map<std::string,int>{});
      ng.fish30_best_cm=std::clamp(v.value("fish_best_cm",0),0,10000);
      ng.fish30_casts=std::max<int64_t>(0,v.value("fish_casts",int64_t(0)));
      ng.quiz30_streak=std::clamp(v.value("quiz_streak",0),0,100000);
      ng.quiz30_best_streak=std::clamp(v.value("quiz_best_streak",0),0,100000);
      ng.companion30_care_day=v.value("companion_care_day",int64_t(-1));
      ng.companion30_cares_today=std::clamp(v.value("companion_cares_today",0),0,6);
      ng.companion30_cares_total=std::max<int64_t>(0,v.value("companion_cares_total",int64_t(0)));
    }catch(...){ /* champs 30.0 corrompus : valeurs par défaut, partie gardée */ }
    try{ auto v=j.value("v31",json::object()); // 31.0 additif : absent = valeurs par défaut
      ng.levels31=v.value("levels",std::map<std::string,int>{});
      ng.counts31=v.value("counts",std::map<std::string,int>{});
      ng.claimed31=v.value("claimed",std::vector<std::string>{});
      ng.defense_log31=v.value("defense_log",std::vector<std::string>{});
      ng.friends31=v.value("friends",std::vector<std::string>{});
      ng.shield_until31=v.value("shield_until",int64_t(0));
      ng.boost_until31=v.value("boost_until",int64_t(0));
      ng.login_day31=v.value("login_day",int64_t(-1));
      ng.mail_day31=v.value("mail_day",int64_t(-1));
      ng.gem_collect31=v.value("gem_collect",int64_t(0));
      ng.farm_collect31=v.value("farm_collect",int64_t(0));
      ng.login_streak31=std::clamp(v.value("login_streak",0),0,100000);
      ng.clan_troops31=std::clamp(v.value("clan_troops",0),0,100000);
      ng.sweep_tickets31=std::clamp(v.value("sweep_tickets",3),0,100000);
      ng.revenge_ready31=std::clamp(v.value("revenge_ready",0),0,1);
      ng.last_attacker31=v.value("last_attacker",std::string(""));
      for(auto& kv:ng.levels31) kv.second=std::clamp(kv.second,0,100);
      for(auto& kv:ng.counts31) kv.second=std::clamp(kv.second,0,1000000);
    }catch(...){ /* champs 31.0 corrompus : valeurs par défaut, partie gardée */ }
    try{ auto v=j.value("v32",json::object()); // 32.0 additif : absent = défauts
      ng.plays32=v.value("plays",std::map<std::string,int>{});
      ng.wins32=v.value("wins",std::map<std::string,int>{});
      ng.best32=v.value("best",std::map<std::string,int>{});
      ng.arena32_trophies=std::clamp(v.value("arena_trophies",0),0,1000000);
      ng.arena32_crowns=std::clamp(v.value("arena_crowns",0),0,1000000);
      ng.arena32_chests=std::clamp(v.value("arena_chests",0),0,1000000);
      ng.arena32_wins=std::clamp(v.value("arena_wins",0),0,1000000);
      ng.arena32_losses=std::clamp(v.value("arena_losses",0),0,1000000);
      ng.arena32_draws=std::clamp(v.value("arena_draws",0),0,1000000);
      ng.arena32_streak=std::clamp(v.value("arena_streak",0),0,100000);
      ng.arena32_best_streak=std::clamp(v.value("arena_best_streak",0),0,100000);
      ng.td32_best_wave=std::clamp(v.value("td_best_wave",0),0,100000);
      ng.arena32_claimed=v.value("arena_claimed",std::vector<std::string>{});
      if(ng.arena32_claimed.size()>60)
        ng.arena32_claimed.erase(ng.arena32_claimed.begin(),ng.arena32_claimed.end()-60);
      for(auto& kv:ng.plays32) kv.second=std::clamp(kv.second,0,1000000);
      for(auto& kv:ng.wins32) kv.second=std::clamp(kv.second,0,1000000);
      for(auto& kv:ng.best32) kv.second=std::clamp(kv.second,0,100000000);
    }catch(...){ /* champs 32.0 corrompus : valeurs par défaut, partie gardée */ }
    try{ auto v=j.value("v33",json::object()); // 33.0 additif : absent = défauts
      ng.branch33=v.value("branch",std::map<std::string,int>{});
      ng.week_branch33=v.value("week_branch",std::map<std::string,int>{});
      ng.month_sap33=v.value("month_sap",std::map<std::string,int>{});
      ng.choices33=v.value("choices",std::map<std::string,int>{});
      ng.daily_op33=v.value("daily_op",std::map<std::string,int>{});
      ng.sap33=std::clamp(v.value("sap",0),0,100000000);
      ng.total_actions33=std::clamp(v.value("total_actions",0),0,100000000);
      ng.guardian_bond33=std::clamp(v.value("guardian_bond",0),0,1000);
      ng.streak33=std::clamp(v.value("streak",0),0,100000);
      ng.last_day33=v.value("last_day",int64_t(-1));
      ng.rift_week33=v.value("rift_week",int64_t(-1));
      ng.rift_progress33=std::clamp(v.value("rift_progress",0),0,5);
      ng.rift_wins33=std::clamp(v.value("rift_wins",0),0,100000);
      ng.boss_damage33=std::clamp(v.value("boss_damage",0),0,100000000);
      ng.boss_attempts33=std::clamp(v.value("boss_attempts",0),0,3);
      ng.boss_wins33=std::clamp(v.value("boss_wins",0),0,100000);
      ng.boss_day33=v.value("boss_day",int64_t(-1));
      ng.claimed33=v.value("claimed",std::vector<std::string>{});
      ng.journal33=v.value("journal",std::vector<std::string>{});
      ng.titles33=v.value("titles",std::vector<std::string>{});
      if(ng.journal33.size()>80) ng.journal33.erase(ng.journal33.begin(),ng.journal33.end()-80);
      for(auto& kv:ng.branch33) kv.second=std::clamp(kv.second,0,1000000);
      for(auto& kv:ng.week_branch33) kv.second=std::clamp(kv.second,0,1000000);
      for(auto& kv:ng.month_sap33) kv.second=std::clamp(kv.second,0,1000000);
      for(auto& kv:ng.choices33) kv.second=std::clamp(kv.second,0,2);
      for(auto& kv:ng.daily_op33) kv.second=std::clamp(kv.second,0,1000000);
    }catch(...){ /* champs 33.0 corrompus : valeurs par défaut, partie gardée */ }
    try{ auto v=j.value("v34",json::object()); // 34.0 additif : absent = défauts
      ng.counts34=v.value("counts",std::map<std::string,int>{});
      ng.best34=v.value("best",std::map<std::string,int>{});
      ng.daily34=v.value("daily",std::map<std::string,int>{});
      ng.values34=v.value("values",std::map<std::string,int>{});
      ng.journal34=v.value("journal",std::vector<std::string>{});
      ng.total34=std::clamp(v.value("total",0),0,100000000);
      ng.wins34=std::clamp(v.value("wins",0),0,100000000);
      if(ng.journal34.size()>80) ng.journal34.erase(ng.journal34.begin(),ng.journal34.end()-80);
      for(auto& kv:ng.counts34) kv.second=std::clamp(kv.second,0,1000000);
      for(auto& kv:ng.best34) kv.second=std::clamp(kv.second,0,100);
      for(auto& kv:ng.daily34) kv.second=std::clamp(kv.second,0,3);
      for(auto& kv:ng.values34) kv.second=std::clamp(kv.second,0,2);
    }catch(...){ /* champs 34.0 corrompus : valeurs par défaut, partie gardée */ }
    try{ auto v=j.value("v35",json::object()); // 35.0 additif
      ng.counts35=v.value("counts",std::map<std::string,int>{});
      ng.values35=v.value("values",std::map<std::string,int>{});
      ng.furniture35=v.value("furniture",std::map<std::string,int>{});
      ng.research35=v.value("research",std::map<std::string,int>{});
      ng.garrison35=v.value("garrison",std::map<std::string,int>{});
      ng.prod35=v.value("prod",std::map<std::string,int>{});
      ng.journal35=v.value("journal",std::vector<std::string>{});
      ng.presets35=v.value("presets",std::vector<std::string>{});
      ng.total35=std::clamp(v.value("total",0),0,100000000);
      ng.wins35=std::clamp(v.value("wins",0),0,100000000);
      ng.spark35=std::clamp(v.value("spark",0),0,100000);
      ng.pity35=std::clamp(v.value("pity",0),0,10);
      ng.rune_set35=std::clamp(v.value("rune_set",0),0,4);
      ng.rune_power35=std::clamp(v.value("rune_power",0),0,80);
      ng.genome_a35=std::clamp(v.value("genome_a",0),0,63);
      ng.genome_b35=std::clamp(v.value("genome_b",20),0,63);
      ng.nature_lock35=std::clamp(v.value("nature_lock",0),0,1);
      ng.evo_cond35=std::clamp(v.value("evo_cond",0),0,5);
      ng.comfort35=std::clamp(v.value("comfort",0),0,10000);
      ng.season35=std::clamp(v.value("season",0),0,10000);
      ng.season_points35=std::clamp(v.value("season_points",0),0,100000000);
      ng.season_start35=v.value("season_start",int64_t(-1));
      ng.action_best35=std::clamp(v.value("action_best",0),0,100000000);
      ng.action_wins35=std::clamp(v.value("action_wins",0),0,100000000);
      ng.genome_dragon_a35=v.value("genome_dragon_a",-1);
      ng.genome_dragon_b35=v.value("genome_dragon_b",-1);
      ng.daily35=v.value("daily",std::map<std::string,int>{});
      for(auto& kv:ng.daily35) kv.second=std::clamp(kv.second,0,100);
      for(auto& kv:ng.research35) kv.second=std::clamp(kv.second,0,10);
      for(auto& kv:ng.garrison35) kv.second=std::clamp(kv.second,0,100);
      for(auto& kv:ng.prod35) kv.second=std::clamp(kv.second,0,100000);
      for(auto& kv:ng.furniture35) kv.second=std::clamp(kv.second,0,7);
      ng.comfort35=std::min<int>(int(ng.furniture35.size()),36)*4;
      if(ng.journal35.size()>80) ng.journal35.erase(ng.journal35.begin(),ng.journal35.end()-80);
      if(ng.presets35.size()>3) ng.presets35.resize(3);
    }catch(...){ /* champs 35.0 corrompus : défauts, partie gardée */ }
    try{ auto v=j.value("v36",json::object()); // 36.0 additif schéma 17
      ng.counts36=v.value("counts",std::map<std::string,int>{});
      ng.best36=v.value("best",std::map<std::string,int>{});
      ng.daily36=v.value("daily",std::map<std::string,int>{});
      ng.values36=v.value("values",std::map<std::string,int>{});
      ng.journal36=v.value("journal",std::vector<std::string>{});
      ng.total36=std::clamp(v.value("total",0),0,100000000);
      ng.wins36=std::clamp(v.value("wins",0),0,100000000);
      ng.war36=std::clamp(v.value("war",0),0,600);
      for(auto& kv:ng.counts36) kv.second=std::clamp(kv.second,0,1000000);
      for(auto& kv:ng.best36) kv.second=std::clamp(kv.second,0,100);
      for(auto& kv:ng.daily36) kv.second=std::clamp(kv.second,0,3);
      for(auto& kv:ng.values36) kv.second=std::clamp(kv.second,0,2);
      if(ng.journal36.size()>80) ng.journal36.erase(ng.journal36.begin(),ng.journal36.end()-80);
    }catch(...){ /* champs 36.0 corrompus : défauts, partie gardée */ }
    try{ auto v=j.value("v37",json::object()); // 37.0 additif schéma 17
      ng.hub37_last=std::clamp(v.value("hub_last",0),0,4);
      ng.feed_evolutions37=std::clamp(v.value("feed_evolutions",0),0,1000000);
      ng.islands_direct37=std::clamp(v.value("islands_direct",0),0,25);
      ng.wander_seen37=std::clamp(v.value("wander_seen",0),0,1000000);
      ng.building_tier_ups37=std::clamp(v.value("building_tier_ups",0),0,1000000);
      ng.journal37=v.value("journal",std::vector<std::string>{});
      if(ng.journal37.size()>80) ng.journal37.erase(ng.journal37.begin(),ng.journal37.end()-80);
    }catch(...){ /* champs 37.0 corrompus : défauts, partie gardée */ }
    try{ auto v=j.value("v38",json::object()); // 38.0 additif schéma 17
      auto wrap=[](double a){ while(a>3.141592653589793)a-=6.283185307179586;
        while(a<-3.141592653589793)a+=6.283185307179586; return a; };
      ng.cam38_yaw=wrap(v.value("yaw",-0.62));
      ng.cam38_pitch=std::clamp(v.value("pitch",0.84),0.34,1.30);
      ng.cam38_dist=std::clamp(v.value("dist",46.0),20.0,74.0);
      ng.cam38_panx=std::clamp(v.value("panx",0.0),-16.0,16.0);
      ng.cam38_panz=std::clamp(v.value("panz",-2.0),-18.0,12.0);
      ng.cam38_uses=std::clamp(v.value("uses",0),0,1000000);
      ng.coevo38_count=std::clamp(v.value("coevo",0),0,1000000);
    }catch(...){ /* champs 38.0 corrompus : défauts, partie gardée */ }
    try{ auto v=j.value("v40",json::object()); // 40 additif schéma 17
      ng.interact40_count=std::clamp(v.value("interactions",0),0,100000000);
      ng.interact40_kinds=v.value("kinds",std::map<std::string,int>{});
      ng.duel40_wins=std::clamp(v.value("duel_wins",0),0,100000000);
      ng.duel40_played=std::clamp(v.value("duel_played",0),0,100000000);
      for(auto& kv:ng.interact40_kinds) kv.second=std::clamp(kv.second,0,1000000);
    }catch(...){ /* v40 corrompu : défauts, sauvegarde gardée */ }
    try{ auto v=j.value("v42",json::object()); // 42 additif schéma 17
      ng.counts42=v.value("counts",std::map<std::string,int>{});
      for(auto& kv:ng.counts42) kv.second=std::clamp(kv.second,0,1000000);
      ng.journal42=v.value("journal",std::vector<std::string>{});
      if(ng.journal42.size()>40) ng.journal42.erase(ng.journal42.begin(),ng.journal42.end()-40);
      ng.assign42=v.value("assign",std::map<std::string,int>{});
      ng.pity42=std::clamp(v.value("pity",0),0,1000);
      ng.radar42_species=v.value("radar_species",std::string(""));
      ng.radar42_level=std::clamp(v.value("radar_level",1),1,200);
      ng.radar42_friend=std::clamp(v.value("radar_friend",0),0,100);
      ng.radar42_step=std::clamp(v.value("radar_step",0),0,3);
      ng.battle42_active=v.value("battle_active",false);
      ng.battle42_enemy_max=std::clamp(v.value("enemy_max",0),0,100000000);
      ng.battle42_enemy_hp=std::clamp(v.value("enemy_hp",0),0,ng.battle42_enemy_max);
      ng.battle42_turn=std::clamp(v.value("turn",0),0,100000);
      ng.battle42_energy=std::clamp(v.value("energy",0),0,100);
      ng.battle42_shield=std::clamp(v.value("shield",0),0,1000000);
      ng.battle42_trap=std::clamp(v.value("trap",-1),-1,9);
      ng.battle42_enemy_ult=std::clamp(v.value("enemy_ult",0),0,100);
      ng.hand42=v.value("hand",std::vector<int>{});
      ng.hand42.erase(std::remove_if(ng.hand42.begin(),ng.hand42.end(),
        [](int c){return c<0||c>9;}),ng.hand42.end());
      if(ng.hand42.size()>3) ng.hand42.resize(3);
      ng.battle42_log=v.value("battle_log",std::string(""));
      if(ng.battle42_enemy_hp<=0) ng.battle42_active=false;
    }catch(...){ /* v42 corrompu : défauts, sauvegarde gardée */ }
    try{ auto v=j.value("v43",json::object()); // 43 additif schéma 17
      ng.menu43_x=std::clamp(v.value("menu_x",500),0,1000);
      ng.menu43_pet=v.value("menu_pet",-1);
      ng.layer43=std::clamp(v.value("layer",1),0,3);
      ng.biome43=std::clamp(v.value("biome",0),0,4);
      ng.counts43=v.value("counts",std::map<std::string,int>{});
      ng.wins43=v.value("wins",std::map<std::string,int>{});
      for(auto& kv:ng.counts43) kv.second=std::clamp(kv.second,0,1000000);
      for(auto& kv:ng.wins43) kv.second=std::clamp(kv.second,0,1000000);
      ng.style43=v.value("style",std::map<std::string,std::string>{});
      ng.journal43=v.value("journal",std::vector<std::string>{});
      if(ng.journal43.size()>40) ng.journal43.erase(ng.journal43.begin(),ng.journal43.end()-40);
    }catch(...){ /* v43 absent/corrompu : défauts, sauvegarde gardée */ }
    try{ auto v=j.value("v44",json::object()); // 44 additif schéma 17
      ng.chosen44=v.value("chosen",std::map<std::string,int>{});
      ng.opponent44=v.value("opponent",std::map<std::string,int>{});
      for(auto& kv:ng.opponent44) kv.second=std::clamp(kv.second,0,1000000);
      ng.journal44=v.value("journal",std::vector<std::string>{});
      if(ng.journal44.size()>40) ng.journal44.erase(ng.journal44.begin(),ng.journal44.end()-40);
    }catch(...){ /* v44 absent/corrompu : défauts, sauvegarde gardée */ }
    try{ auto v=j.value("v45",json::object()); // 45 additif schéma 17
      ng.menu45_element=std::clamp(v.value("menu_element",-1),-1,9);
      ng.menu45_egg_id=v.value("menu_egg_id",std::string(""));
      ng.menu45_source=v.value("menu_source",std::string(""));
      ng.building45_assign=v.value("building_assign",std::map<std::string,int>{});
      ng.counts45=v.value("counts",std::map<std::string,int>{});
      for(auto& kv:ng.counts45) kv.second=std::clamp(kv.second,0,1000000);
      ng.wild45_captures=std::clamp(v.value("wild_captures",0),0,1000000);
      ng.wild45_visits=std::clamp(v.value("wild_visits",0),0,1000000);
      ng.journal45=v.value("journal",std::vector<std::string>{});
      if(ng.journal45.size()>40) ng.journal45.erase(ng.journal45.begin(),ng.journal45.end()-40);
    }catch(...){ /* v45 absent/corrompu : défauts, sauvegarde gardée */ }
    try{ auto v=j.value("v46",json::object()); // 46 additif schéma 17
      auto list46=[&](const char* k,size_t cap){
        try{ return clean46_routes(v.value(k,std::vector<std::string>{}),cap); }
        catch(...){ return std::vector<std::string>{}; } };
      ng.fav46=list46("favorites",24);
      ng.recent46=list46("recents",12);
      try{ ng.counts46=v.value("counts",std::map<std::string,int>{});
        for(auto it=ng.counts46.begin();it!=ng.counts46.end();)
          if(!route46_id_ok(it->first)) it=ng.counts46.erase(it);
          else { it->second=std::clamp(it->second,0,1000000); ++it; }
      }catch(...){ ng.counts46.clear(); }
      try{ ng.journal46=v.value("journal",std::vector<std::string>{});
        if(ng.journal46.size()>40) ng.journal46.erase(ng.journal46.begin(),ng.journal46.end()-40);
      }catch(...){ ng.journal46.clear(); }
    }catch(...){ /* v46 absent/corrompu : défauts, sauvegarde gardée */ }
    try{ auto v=j.value("v47",json::object()); // 47 additif schéma 17
      if(!v.is_object()) v=json::object();
      try{ int d=v.value("difficulty",2);
        ng.difficulty47=(d>=1&&d<=3)?d:2; }catch(...){ ng.difficulty47=2; }
      try{ auto m=v.value("modifiers",std::map<std::string,int>{});
        for(auto& kv:m) if(modifier47_known(kv.first))
          ng.modifiers47[kv.first]=kv.second?1:0;
      }catch(...){ ng.modifiers47.clear(); }
      try{ auto r=v.value("records",std::map<std::string,int64_t>{});
        for(auto& kv:r){
          if(record47_known(kv.first)) ng.records47[kv.first]=record47_clamp(kv.first,kv.second);
          else if(kv.first=="challenge_claimed_total")
            ng.records47[kv.first]=std::clamp<int64_t>(kv.second,0,1000000); }
      }catch(...){ ng.records47.clear(); }
      auto key47_ok=[](const std::string& k){
        if(k.empty()||k.size()>48) return false;
        for(char c:k) if(!((c>='a'&&c<='z')||(c>='0'&&c<='9')||c=='_'||c==':')) return false;
        return true; };
      try{ auto c=v.value("challenges_claimed",std::map<std::string,int>{});
        for(auto& kv:c) if(key47_ok(kv.first)&&kv.second) ng.challenges47[kv.first]=1;
      }catch(...){ ng.challenges47.clear(); }
      try{ auto b=v.value("baselines",std::map<std::string,int64_t>{});
        for(auto& kv:b) if(key47_ok(kv.first))
          ng.baselines47[kv.first]=std::clamp<int64_t>(kv.second,0,1000000000);
      }catch(...){ ng.baselines47.clear(); }
      try{ ng.counts47=v.value("counts",std::map<std::string,int>{});
        for(auto it=ng.counts47.begin();it!=ng.counts47.end();)
          if(!route46_id_ok(it->first)) it=ng.counts47.erase(it);
          else { it->second=std::clamp(it->second,0,1000000); ++it; }
      }catch(...){ ng.counts47.clear(); }
      try{ ng.history47=v.value("history",std::vector<std::string>{});
        for(auto& h:ng.history47) h=clean47_label(h,160);
        if(ng.history47.size()>30) ng.history47.erase(ng.history47.begin(),ng.history47.end()-30);
      }catch(...){ ng.history47.clear(); }
      try{ ng.journal47=v.value("journal",std::vector<std::string>{});
        for(auto& h:ng.journal47) h=clean47_label(h,200);
        if(ng.journal47.size()>40) ng.journal47.erase(ng.journal47.begin(),ng.journal47.end()-40);
      }catch(...){ ng.journal47.clear(); }
    }catch(...){ /* v47 absent/corrompu : défauts, sauvegarde gardée */ }
    try{ auto v=j.value("v48",json::object()); // 48 additif schéma 17
      if(!v.is_object()) v=json::object();
      auto owned48=[&](int id){
        for(auto& d:ng.dragons) if(d.id==id) return true; return false; };
      auto clean_team48=[&](const json& arr,int cap){
        std::vector<int> out;
        if(!arr.is_array()) return out;
        for(auto& x:arr){
          if(int(out.size())>=cap) break;
          if(!x.is_number_integer()) continue;
          int id=x.get<int>();
          if(!owned48(id)) continue;
          if(std::find(out.begin(),out.end(),id)!=out.end()) continue;
          out.push_back(id);
        }
        return out; };
      try{ auto t=v.value("teams48",json::object());
        if(t.is_object()) for(auto& kv:t.items()){
          if(!team48_game_known(kv.key())) continue;
          if(!kv.value().is_array()) continue; // champ corrompu : défauts
          ng.teams48[kv.key()]=clean_team48(kv.value(),team48_cap(kv.key()));
        }
      }catch(...){ ng.teams48.clear(); }
      try{ auto e=v.value("expedition",json::object());
        if(e.is_object()){
          ng.exp48_pets=clean_team48(e.value("pet_ids",json::array()),4);
          ng.exp48_ends_at=std::clamp<int64_t>(e.value("ends_at",int64_t(0)),0,9000000000LL);
          int h=e.value("hours",0);
          ng.exp48_hours=(h==1||h==4||h==8)?h:0;
          ng.exp48_reward_gold=std::clamp<int64_t>(e.value("reward_gold",int64_t(0)),0,100000000);
          ng.exp48_reward_food=std::clamp<int64_t>(e.value("reward_food",int64_t(0)),0,100000000);
          ng.exp48_active=e.value("active",false)&&!ng.exp48_pets.empty()
            &&ng.exp48_ends_at>0&&ng.exp48_hours>0;
          if(!ng.exp48_active){ ng.exp48_pets.clear(); ng.exp48_ends_at=0;
            ng.exp48_hours=0; ng.exp48_reward_gold=0; ng.exp48_reward_food=0; }
        }
      }catch(...){ ng.exp48_active=false; ng.exp48_pets.clear();
        ng.exp48_ends_at=0; ng.exp48_hours=0;
        ng.exp48_reward_gold=0; ng.exp48_reward_food=0; }
      auto counter48=[&](const char* k,int64_t& dst){
        try{ dst=std::clamp<int64_t>(v.value(k,int64_t(0)),0,1000000000); }
        catch(...){ dst=0; } };
      counter48("harvest_count",ng.harvest48_count);
      counter48("harvest_gold",ng.harvest48_gold);
      counter48("harvest_full_count",ng.harvest48_full_count);
      counter48("expedition_done",ng.expedition48_done);
      try{ ng.counts48=v.value("counts",std::map<std::string,int>{});
        for(auto it=ng.counts48.begin();it!=ng.counts48.end();)
          if(!route46_id_ok(it->first)) it=ng.counts48.erase(it);
          else { it->second=std::clamp(it->second,0,1000000); ++it; }
      }catch(...){ ng.counts48.clear(); }
      try{ ng.journal48=v.value("journal",std::vector<std::string>{});
        for(auto& h:ng.journal48) h=clean47_label(h,200);
        if(ng.journal48.size()>40) ng.journal48.erase(ng.journal48.begin(),ng.journal48.end()-40);
      }catch(...){ ng.journal48.clear(); }
    }catch(...){ /* v48 absent/corrompu : défauts, sauvegarde gardée */ }
    try{ auto v=j.value("v49",json::object()); // 49 additif schéma 17
      if(!v.is_object()) v=json::object();
      try{ std::string m=v.value("pet_mode",std::string("ia"));
        ng.pet_mode49=(m=="procedural")?"procedural":"ia";
      }catch(...){ ng.pet_mode49="ia"; }
      try{ ng.counts49=v.value("counts",std::map<std::string,int>{});
        for(auto it=ng.counts49.begin();it!=ng.counts49.end();)
          if(!route46_id_ok(it->first)) it=ng.counts49.erase(it);
          else { it->second=std::clamp(it->second,0,1000000); ++it; }
      }catch(...){ ng.counts49.clear(); }
      try{ ng.journal49=v.value("journal",std::vector<std::string>{});
        for(auto& h:ng.journal49) h=clean47_label(h,200);
        if(ng.journal49.size()>40) ng.journal49.erase(ng.journal49.begin(),ng.journal49.end()-40);
      }catch(...){ ng.journal49.clear(); }
    }catch(...){ /* v49 absent/corrompu : défaut IA, sauvegarde gardée */ }
    ng.schema=17; ng.schema_v2=17;
    if(ng.inventory.empty()){ ng.inventory["carte_soin"]=2; ng.inventory["carte_bouclier"]=1; }
    if(ng.discovered_nodes.empty()) ng.discovered_nodes.push_back("0,0");
    if(ng.visited_nodes.empty()) ng.visited_nodes.push_back("0,0");
    for (auto& d : ng.dragons) ng.next_id = std::max(ng.next_id, d.id + 1);
    for (auto& e : ng.eggs) ng.next_id = std::max(ng.next_id, e.id + 1);
    if (ng.dragons.empty() && ng.eggs.empty()) return false;
    g = ng;
    sanitize_deck();
    { bool empty=true; for(int id:g.formation_dragons)empty=empty&&id<0;
      if(empty){auto deck=deck_dragons(); for(size_t i=0;i<std::min<size_t>(6,deck.size());++i)g.formation_dragons[i]=deck[i]->id;} }
    if(deck_dragons().empty()&&!g.dragons.empty()) auto_deck(); // migration 9 -> 10 : deck initial sans perte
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
  std::string role="Frappe"; int endurance=50, force=10, energy=2, position=0, bond=0;
  std::string main_title="Commun"; int title_bonus=0;
  std::array<int,4> cooldowns{{0,0,0,0}}; // 36.0 par compétence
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
  std::string terrain="Plaine Leaf", weather="Clair", bot_id;
  int combo=0, cards_used=0;
  int front_index=0, last_switch_turn=-1; // 36.0 switch / cible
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
  f.role=d.role=="Auto"?s->role:d.role; f.endurance=s->endurance+d.endurance_training*2+(d.equipment=="equipement_coeur"?18:0);
  f.force=f.atk+(d.equipment=="equipement_griffe"?8:0)+(d.rune=="rune_force"?10:0); f.bond=d.bond; f.position=d.formation;
  auto dtitles=titles_for_dragon(d,s); f.main_title=main_title(dtitles); f.title_bonus=titles_power_bonus(dtitles);
  f.max_hp=f.hp=int(f.max_hp*(1.0+f.endurance/500.0+f.title_bonus/220.0)); f.atk=int(f.force*(1.0+f.title_bonus/180.0)); f.def=int(f.def*(1.0+f.title_bonus/260.0));
  if(d.rune=="rune_vitesse") f.spd+=6; if(d.equipment=="equipement_aile") f.spd+=4;
  f.def += tower_defense_for_dragon(d.id);  // gardien de tour : défense réelle (5.0)
  if(d.id>=0){ // 36.0 : runes/confort/équipements/recherche/IV en combat réel
    int iv_atk=d.iv36[1]>=0?d.iv36[1]:0, iv_def=d.iv36[2]>=0?d.iv36[2]:0;
    int iv_hp=d.iv36[0]>=0?d.iv36[0]:0, iv_spd=d.iv36[3]>=0?d.iv36[3]:0;
    f.atk=int(f.atk*(100+rune_pct35())/100.0)+iv_atk/2+research_total35()/2;
    f.def=int(f.def*(100+rune_pct35()/2+std::min(10,equipes35()))/100.0)+iv_def/2;
    f.max_hp=f.hp=int(f.max_hp*(100+comfort35_real()/10)/100.0)+iv_hp*2;
    f.spd+=iv_spd/8+(g.rune_set35==2?3:g.rune_set35==4?2:0);
    f.force=f.atk;
  }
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
  if (g_battle.log.size() > 30) g_battle.log.erase(g_battle.log.begin());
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
  if(g_battle.terrain.find(kElements[atk.element].name)!=std::string::npos) mult*=1.12;
  if(g_battle.weather=="Pluie"&&atk.element==1) mult*=1.15;
  if(g_battle.weather=="Tempête"&&atk.element==4) mult*=1.15;
  if(atk.role=="Frappe") mult*=1.08; if(def.role=="Mur") mult*=0.88;
  double raw = atk.atk * 2.2 * skill.power * mult * (0.9 + rng_int(21) / 100.0);
  const Species* asp=find_species(atk.species); const Species* dsp=find_species(def.species);
  int crit_chance=(asp?asp->crit:5);
  if(rng_chance(crit_chance)){ raw*=1.55; battle_log(fmt::format("Coup critique de {} !",atk.name)); }
  if(dsp&&rng_chance(std::max(0,dsp->eva-8))){ battle_log(fmt::format("{} esquive l'attaque !",def.name)); return; }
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

// ---- LeafDragons 10.0 : trade actualisable + recherche cohérente ----
std::string lower_ascii(std::string v){ for(char& c:v) if(c>='A'&&c<='Z') c=char(c+32); return v; }
json trade_board_json(int64_t now){
  json offers=json::array();
  int player_level=std::max(1,g.player_level);
  int deck=deck_power_total();
  int target_rarity=std::clamp((player_level-1)/6+(deck>=1800?1:0),0,4);
  std::string q=lower_ascii(g.trade_query);
  struct Row{json j;int value=0;int score=0;};
  std::vector<Row> rows;
  for(int i=0;i<36;++i){
    uint64_t h=hash64(uint64_t(g.trade_refresh_count+1)*1000003ULL+uint64_t(i+1)*2654435761ULL+uint64_t(now/3600));
    const BotInfo& bot=bot_catalog()[h%bot_catalog().size()];
    int level=std::clamp(player_level+int(h%13)-6+int(i%5)-2,1,99);
    int rarity=std::clamp(target_rarity+int((h/7)%3)-1+(i%11==10?1:0),0,4);
    int element=int((h/13)%10);
    const Species* sp=nullptr;
    for(int k=0;k<2000;++k){ const Species& cand=catalog()[(h/17+k*37)%2000];
      if(cand.rarity==rarity&&cand.element==element){ sp=&cand; break; } }
    if(!sp) sp=&catalog()[h%2000];
    int value=species_trade_value(sp)*(90+level)/100;
    std::string want=fmt::format("Cherche {} rareté {}+ ou valeur proche de {}",
      kElements[(element+3)%10].name,std::max(0,rarity-1),value);
    std::string hay=lower_ascii(std::string(bot.name)+" "+sp->name+" "+kElements[sp->element].name+" "+
      rarity_name(sp->rarity)+" "+sp->role+" "+want);
    if(!q.empty()&&hay.find(q)==std::string::npos) continue;
    if(g.trade_filter_element>=0&&sp->element!=g.trade_filter_element) continue;
    if(g.trade_filter_rarity>=0&&sp->rarity!=g.trade_filter_rarity) continue;
    if(g.trade_min_value>0&&value<g.trade_min_value) continue;
    if(g.trade_max_value>0&&value>g.trade_max_value) continue;
    int coherence=std::clamp(100-std::abs(level-player_level)*4-std::abs(sp->rarity-target_rarity)*12,35,100);
    json j={{"offer_id",fmt::format("offre_{}_{}",g.trade_refresh_count,i)},
      {"bot_id",bot.id},{"bot_name",bot.name},{"simulated",true},{"level",level},
      {"personality",bot.personality},{"guild",bot.guild},{"species",sp->id},
      {"species_name",sp->name},{"element",sp->element},{"element_name",kElements[sp->element].name},
      {"rarity",sp->rarity},{"rarity_name",rarity_name(sp->rarity)},{"class",sp->role},
      {"value",value},{"want",want},{"coherence",coherence},
      {"expires_in_min",15+int(h%90)},{"refresh",g.trade_refresh_count}};
    rows.push_back({j,value,coherence});
  }
  std::sort(rows.begin(),rows.end(),[&](const Row& a,const Row& b){
    if(g.trade_sort==1) return a.value>b.value;
    if(g.trade_sort==2) return a.value<b.value;
    if(g.trade_sort==3) return a.j.value("level",0)>b.j.value("level",0);
    return a.score>b.score; });
  for(auto& r:rows) offers.push_back(r.j);
  return {{"refresh",g.trade_refresh_count},{"query",g.trade_query},
    {"element",g.trade_filter_element},{"rarity",g.trade_filter_rarity},
    {"min_value",g.trade_min_value},{"max_value",g.trade_max_value},{"sort",g.trade_sort},
    {"player_level",player_level},{"target_rarity",target_rarity},
    {"simulated",true},{"offers",offers}};
}
// ---- LeafDragons 11.0 : généalogie, compatibilité, guilde vivante ----
int breed_compatibility(const Dragon& a,const Dragon& b){
  const Species* sa=find_species(a.species); const Species* sb=find_species(b.species);
  if(!sa||!sb) return 0;
  int score=42;
  if(sa->element==sb->element) score+=14;
  else if(sa->element2==sb->element||sb->element2==sa->element) score+=10;
  else score+=4;
  score-=std::abs(sa->rarity-sb->rarity)*4;
  score+=std::min(12,(a.bond+b.bond)/14);
  score+=std::min(10,(a.level+b.level)/8);
  score+=std::min(8,int(a.earned_titles.size()+b.earned_titles.size())*2);
  if(a.shiny||b.shiny) score+=4;
  if(a.generation>0&&b.generation>0) score+=5;
  return std::clamp(score,5,99);
}
json inherited_trait_chances(const Dragon& a,const Dragon& b){
  json out=json::array(); std::vector<std::string> seen;
  auto add=[&](const std::string& trait,const std::string& from,int chance){
    if(trait.empty()||std::find(seen.begin(),seen.end(),trait)!=seen.end()) return;
    seen.push_back(trait);
    out.push_back({{"trait",trait},{"from",from},{"chance_pct",std::clamp(chance,5,95)}});
  };
  const Species* sa=find_species(a.species); const Species* sb=find_species(b.species);
  if(sa){ add(sa->talent,a.name,55+a.bond/4); add(sa->personality,a.name,45+a.level/2); add(sa->role,a.name,40); }
  if(sb){ add(sb->talent,b.name,55+b.bond/4); add(sb->personality,b.name,45+b.level/2); add(sb->role,b.name,40); }
  for(auto& t:a.earned_titles) add("Titre "+t,a.name,35);
  for(auto& t:b.earned_titles) add("Titre "+t,b.name,35);
  for(auto& t:a.inherited_traits) add(t,a.name,30);
  for(auto& t:b.inherited_traits) add(t,b.name,30);
  if(out.size()>8) out.erase(out.begin()+8,out.end());
  return out;
}
json breed_suggestions_json(){
  struct Row{int score; json j;};
  std::vector<Row> rows;
  size_t n=std::min<size_t>(g.dragons.size(),70);
  for(size_t i=0;i<n;++i) for(size_t k=i+1;k<n;++k){
    const Dragon& a=g.dragons[i]; const Dragon& b=g.dragons[k];
    if(a.stage<1||b.stage<1) continue;
    int score=breed_compatibility(a,b);
    const Species* sa=find_species(a.species); const Species* sb=find_species(b.species);
    std::string reason=sa&&sb&&sa->element==sb->element?"Même élément, lignée stable":
      sa&&sb&&(sa->element2==sb->element||sb->element2==sa->element)?"Éléments hybrides compatibles":
      "Titres et liens complémentaires";
    rows.push_back({score,{{"a",a.id},{"b",b.id},{"a_name",a.name},{"b_name",b.name},
      {"score",score},{"reason",reason},{"generation",std::max(a.generation,b.generation)+1}}});
  }
  std::sort(rows.begin(),rows.end(),[](const Row& x,const Row& y){return x.score>y.score;});
  json out=json::array();
  for(size_t i=0;i<std::min<size_t>(rows.size(),6);++i) out.push_back(rows[i].j);
  return out;
}
void journal_push(const std::string& line){
  g.trainer_journal.push_back(line);
  if(g.trainer_journal.size()>40) g.trainer_journal.erase(g.trainer_journal.begin(),g.trainer_journal.end()-40);
}
json guild_live_json(int64_t now){
  static const char* banners[]={"Feuille d'or","Aile de jade","Cristal astral","Braise royale","Marée perle","Sylve ancienne","Nova secrète","Rune solaire","Brume d'argent","Titan de roc","Aurore Leaf","Éclipse douce"};
  json members=json::array();
  members.push_back({{"id","toi"},{"name",g.profile+" (toi)"},{"role","Chef"},{"level",g.player_level},
    {"contribution",g.guild_donations*35+g.guild_xp},{"simulated",false},{"online",true},{"activity","Dirige le hall"}});
  int64_t day=now/86400;
  for(size_t i=0;i<bot_catalog().size()&&members.size()<13;++i){
    if(i%2==1) continue;
    const BotInfo& b=bot_catalog()[i]; int lv=bot_level(b,now);
    members.push_back({{"id",b.id},{"name",b.name},{"role",b.role},{"level",lv},
      {"contribution",120+lv*37+int(hash64(uint64_t(day*13+i*71))%180)+(g.bot_relations.count(b.id)?g.bot_relations.at(b.id)*6:0)},
      {"simulated",true},{"online",int(hash64(uint64_t(now/600+i*31))%3)!=0},
      {"activity",i%4==0?"Aide au boss":i%4==1?"Donne des ressources":i%4==2?"Prépare la guerre":"Cherche un échange"},
      {"avatar_seed",int(i*37+lv)},{"avatar_color",int(i%12)}});
  }
  json chat=json::array();
  static const char* seed_lines[]={
    "Lina la Brave (simulée) : Boss de guilde prêt, qui vient ?",
    "Élio Soleil (simulé) : J'ai donné des ressources au hall !",
    "Maya Marée (simulée) : Mon équipe a progressé, regardez mon deck.",
    "Adam Roc (simulé) : Je garde les murs pendant la guerre simulée."};
  for(auto* l:seed_lines) chat.push_back(l);
  for(auto& l:g.guild_chat) chat.push_back(l);
  auto quest=[&](const char* id,const char* name,int goal,int prog,int gold,int gems){
    bool claimed=std::find(g.guild_quests_claimed.begin(),g.guild_quests_claimed.end(),id)!=g.guild_quests_claimed.end();
    return json{{"id",id},{"name",name},{"goal",goal},{"progress",std::min(prog,goal)},
      {"gold",gold},{"gems",gems},{"claimed",claimed},{"done",prog>=goal}};
  };
  json quests=json::array({
    quest("don_hall","Nourrir le hall (dons)",3,g.guild_donations,600,3),
    quest("boss_guilde","Affaiblir le boss de guilde",1,g.guild_boss_hp<5000+g.guild_level*1000?1:0,800,5),
    quest("guerre_guilde","Gagner une guerre simulée",1,g.guild_war_wins,900,6),
    quest("entraide","Aider les membres (relations)",10,0,500,2)});
  int rel_sum=0; for(auto& kv:g.bot_relations) rel_sum+=kv.second;
  quests[3]["progress"]=std::min(rel_sum,10); quests[3]["done"]=rel_sum>=10;
  json shop=json::array({
    {{"id","guild_food"},{"name","Panier du hall"},{"desc","+400 nourriture"},{"cost",300},{"currency","or"}},
    {{"id","guild_orbs"},{"name","Orbes d'entraide"},{"desc","+6 orbes de capture"},{"cost",450},{"currency","or"}},
    {{"id","guild_frag"},{"name","Fragments de guilde"},{"desc","+15 fragments universels"},{"cost",700},{"currency","or"}},
    {{"id","guild_gem"},{"name","Gemme du phare"},{"desc","+2 gemmes gagnées en jeu"},{"cost",1200},{"currency","or"}}});
  json ranking=json::array();
  struct GR{const char* name; int pts;};
  std::vector<GR> gr={{"Guilde Leaf",g.guild_war_points+g.guild_level*120+g.guild_donations*15},
    {"Ailes de Jade",420+int(day%180)},{"Gardiens du Ciel",520+int((day*3)%220)},
    {"Ordre Cristal",470+int((day*7)%200)}};
  std::sort(gr.begin(),gr.end(),[](const GR& a,const GR& b){return a.pts>b.pts;});
  for(size_t i=0;i<gr.size();++i) ranking.push_back({{"rank",int(i+1)},{"name",gr[i].name},{"points",gr[i].pts},{"simulated",std::string(gr[i].name)!="Guilde Leaf"}});
  return {{"name","Guilde Leaf"},{"level",g.guild_level},{"xp",g.guild_xp},
    {"xp_next",g.guild_level*200},{"donations",g.guild_donations},
    {"boss_hp",g.guild_boss_hp},{"boss_max",5000+g.guild_level*1000},
    {"war_points",g.guild_war_points},{"war_wins",g.guild_war_wins},
    {"members",members},{"members_count",int(members.size())},{"simulated",true},
    {"banner",g.guild_banner},{"banner_name",banners[std::clamp(g.guild_banner,0,11)]},
    {"chat",chat},{"quests",quests},{"shop",shop},{"ranking",ranking},
    {"mission","Construire le phare, nourrir le gardien et gagner la guerre simulée"}};
}
// ---- LeafDragons 11.0 : village-menu, bâtiments cliquables ----
json village_buildings_json(){
  struct B{const char* id;const char* name;const char* desc;const char* screen;};
  static const B bs[]={
    {"boutique","Boutique équipements","Équipements, runes, habitats et packs","shop"},
    {"arene","Arène","Combats en lignes, tournoi et ligue","battle"},
    {"tour","Tour de défense","Vagues, tours gardiennes et royaume","ages"},
    {"forge","Forge","Équiper, fusionner et améliorer","inventory"},
    {"ferme","Ferme","Nourriture, récolte et merge","kingdom"},
    {"portail","Portail d'œufs","Œufs décors, événements et exclusifs","eggs"},
    {"bibliotheque","Bibliothèque","Index des 2 000 créatures et évolutions","index"},
    {"marche","Marché d'échanges","Actualiser et rechercher des offres","trade"},
    {"guilde","Hall de guilde","Membres, chat simulé, boss, quêtes et boutique","guild"},
    {"donjon","Donjon","Exploration, cartes et boss","adventure"},
    {"habitats","Habitats","Îles libres sans quadrillage","islands"},
    {"elevage","Élevage","Reproduction et arbre d'évolutions","breed"},
    {"monde","Port des 25 îles","Route structurée des 25 îles finies","route"},
    {"atelier","Atelier","Personnalisation et deck de cartes","team"}};
  json out=json::array();
  for(auto& b:bs) out.push_back({{"id",b.id},{"name",b.name},{"desc",b.desc},{"screen",b.screen}});
  return out;
}
// ---------------------------------------------------------------- snapshot
json fighter_json(const Fighter& f) {
  return {{"name", f.name}, {"species", f.species}, {"element", f.element},
          {"level", f.level}, {"stage", f.stage}, {"hp", f.hp}, {"max_hp", f.max_hp},
          {"shield", f.shield}, {"dragon_id", f.dragon_id},{"shiny",f.shiny},{"form",f.form},{"stars",f.stars},{"monster",f.monster},
          {"role",f.role},{"endurance",f.endurance},{"force",f.force},{"energy",f.energy},{"position",f.position},{"bond",f.bond},
          {"main_title",f.main_title},{"title_bonus",f.title_bonus},
          {"atk",f.atk},{"def",f.def},{"spd",f.spd},
          {"cooldowns",json::array({f.cooldowns[0],f.cooldowns[1],f.cooldowns[2],f.cooldowns[3]})}};
}

// ---- Leaf of Legend 37.0 : consolidation 5 hubs + errants + tiers ----
// Aucun contenu retiré : chaque ancien écran/mode est rangé sous UN hub.

// ---- 42.0 GDD hybride : tribus, synergies, cartes, sanctuaire, radar ----
const char* tribe42_of_element(int e){
  static const char* t[]={"Guerrier","Mystique","Sauvage","Ancien","Guerrier",
    "Mystique","Céleste","Ombre","Ancien","Mystique"};
  return t[std::clamp(e,0,9)];
}
struct Hero42{const char* name;const char* tribe;const char* element;const char* role;
  const char* stages;const char* ult;const char* building;};
constexpr std::array<Hero42,6> kHeroes42={{
 {"Tonacatl","Ancien","Terre","Tank","Galet éveillé → Gardien aztèque → Titan solaire runique",
  "Jugement du Calendrier","Mine d'énergie : +production, +défense des murs"},
 {"Rosegivre","Mystique","Glace-Plante","Contrôle","Bourgeon de givre → Serpent de roses → Reine des ronces écarlates",
  "Jardin de Givre Écarlate","Serre : +nourriture, soin des pets"},
 {"Vesperion","Guerrier","Ombre-Feu","DPS mêlée","Écuyer cendreux → Chevalier sombre → Seigneur de la lame flamboyante",
  "Sentence de Vesper","Forge runique : +équipements, +dégâts défenseurs"},
 {"Nebulith","Céleste","Cosmos","Mage","Poussière d'étoile → Dragon de nébuleuse → Souverain des orbites",
  "Alignement des Mondes","Observatoire/portail : +rencontres rares au radar"},
 {"Sylvarok","Sauvage","Nature","Combattant","Petit fauve moussu → Bête des bois → Colosse de la forêt-mère",
  "Colère de la Forêt-Mère","Habitat Nature : +production, pets errants visibles"},
 {"Hikari & Yami","Mystique","Lumière-Feu","Soutien","Deux renardeaux → Duo yin-yang → Gardiens de l'aube et du crépuscule",
  "Équilibre des Deux Soleils","Sanctuaire : +lien, soin, défense spirituelle"},
}};
struct Card42{const char* name;const char* kind;const char* desc;int energy;};
constexpr std::array<Card42,10> kCards42={{
 {"Orbe de Sève","Magie","Soigne l'escouade et purifie une brûlure",20},
 {"Cristal d'Énergie","Magie","+35 énergie partagée immédiate",0},
 {"Bannière de Tribu","Magie","Renforce le Lien de Tribu ce combat",25},
 {"Fusion Élémentaire","Magie","Réaction des deux éléments du front",30},
 {"Porte de Renfort","Magie","Esprit temporaire qui attire les attaques",35},
 {"Bouclier Miroir","Piège","Renvoie une partie du prochain ultime ennemi",15},
 {"Ronces Dormantes","Piège","Immobilise le premier ennemi qui charge",15},
 {"Cloche du Silence","Piège","Retarde l'ultime ennemi",15},
 {"Contre-Spirale","Piège","Annule un contrôle et rend de l'énergie",10},
 {"Gardien de Pierre","Piège","Une statue encaisse le prochain coup fatal",25},
}};
std::vector<Dragon*> squad42(){
  std::vector<Dragon*> out; std::vector<int> seen;
  for(int id:g.formation_dragons){ Dragon* d=find_dragon(id);
    if(d&&std::find(seen.begin(),seen.end(),id)==seen.end()){out.push_back(d);seen.push_back(id);} }
  if(out.empty()) for(auto* d:deck_dragons()) out.push_back(const_cast<Dragon*>(d));
  if(out.empty()){ std::vector<Dragon*> all; for(auto& d:g.dragons) all.push_back(&d);
    std::sort(all.begin(),all.end(),[](Dragon* a,Dragon* b){return dragon_power(*a)>dragon_power(*b);});
    for(size_t i=0;i<std::min<size_t>(6,all.size());++i) out.push_back(all[i]); }
  if(out.size()>6) out.resize(6);
  return out;
}
json synergy42_json(){
  auto sq=squad42(); std::map<std::string,int> tribes; std::vector<int> elems;
  json members=json::array(); int power=0;
  for(size_t i=0;i<sq.size();++i){ Dragon* d=sq[i]; const Species* sp=find_species(d->species);
    int e=sp?sp->element:0; std::string tr=tribe42_of_element(e); tribes[tr]++;
    if(std::find(elems.begin(),elems.end(),e)==elems.end()) elems.push_back(e);
    power+=dragon_power(*d);
    members.push_back({{"slot",int(i)},{"dragon_id",d->id},{"name",d->name},
      {"species",d->species},{"level",d->level},{"stage",d->stage},
      {"element",kElements[e].name},{"tribe",tr},{"power",dragon_power(*d)},
      {"visual_index",sp?std::clamp(sp->catalog_index,0,1999):0}}); }
  json links=json::array(); int bonus=0;
  for(auto& kv:tribes) if(kv.second>=2){ int b=6+(kv.second-2)*4; bonus+=b;
    links.push_back({{"tribe",kv.first},{"count",kv.second},{"bonus_pct",b},
      {"label",fmt::format("Lien {} x{} : +{}%",kv.first,kv.second,b)}}); }
  json reactions=json::array();
  auto has=[&](int e){return std::find(elems.begin(),elems.end(),e)!=elems.end();};
  struct R{int a,b;const char* name;};
  static const R rs[]={{5,2,"Ronces de givre"},{0,7,"Braise maudite"},{6,0,"Aube solaire"},
    {1,4,"Tempête des marées"},{3,8,"Rempart runique"},{9,6,"Chœur des esprits"}};
  for(auto& r:rs) if(has(r.a)&&has(r.b)){ bonus+=8;
    reactions.push_back({{"name",r.name},{"a",kElements[r.a].name},{"b",kElements[r.b].name},
      {"bonus_pct",8}}); }
  return {{"members",members},{"links",links},{"reactions",reactions},
    {"bonus_pct",bonus},{"power",power},{"effective_power",power*(100+bonus)/100}};
}
int sanctuary42_bonus(){
  int n=0; for(auto& kv:g.assign42) if(find_dragon(kv.second)) n++;
  return n*4;
}
json modes42_json(int64_t now){
  (void)now;
  json heroes=json::array();
  for(int i=0;i<6;++i){ auto& h=kHeroes42[i];
    heroes.push_back({{"index",i},{"name",h.name},{"tribe",h.tribe},{"element",h.element},
      {"role",h.role},{"stages",h.stages},{"ult",h.ult},{"building",h.building}}); }
  json cards=json::array();
  for(int i=0;i<10;++i){ auto& c=kCards42[i];
    cards.push_back({{"index",i},{"name",c.name},{"kind",c.kind},{"desc",c.desc},
      {"energy",c.energy}}); }
  json hand=json::array(); for(int c:g.hand42) hand.push_back(c);
  json assign=json::array();
  static const char* builds[]={"forge","mine","tour","habitat","portail","sanctuaire"};
  static const char* build_names[]={"Forge runique","Mine d'énergie","Tour de défense",
    "Habitat vivant","Portail","Sanctuaire"};
  for(int i=0;i<6;++i){ int did=g.assign42.count(builds[i])?g.assign42[builds[i]]:-1;
    Dragon* d=find_dragon(did);
    assign.push_back({{"id",builds[i]},{"name",build_names[i]},{"dragon_id",did},
      {"dragon_name",d?d->name:"— aucun pet —"},{"bonus_pct",d?4:0}}); }
  const Species* rsp=g.radar42_species.empty()?nullptr:find_species(g.radar42_species);
  int chance=rsp?std::clamp(35+g.radar42_friend/2+(g.radar42_step>=2?20:0),5,95):0;
  return {{"artifact","Grimoire-Radar Leaf"},{"heroes",heroes},{"cards",cards},
    {"synergy",synergy42_json()},{"counts",g.counts42},{"journal",g.journal42},
    {"pity",g.pity42},{"pity_max",10},
    {"rates","Commun 34% • Peu commun 28% • Rare 20% • Épique 12% • Légendaire 6% • garantie Épique+ en x10 • Aucun achat réel"},
    {"radar",{{"species",g.radar42_species},{"name",rsp?rsp->name:""},
      {"level",g.radar42_level},{"friend",g.radar42_friend},{"step",g.radar42_step},
      {"chance_pct",chance},{"element",rsp?kElements[rsp->element].name:""},
      {"tribe",rsp?tribe42_of_element(rsp->element):""}}},
    {"battle",{{"active",g.battle42_active},{"enemy_hp",g.battle42_enemy_hp},
      {"enemy_max",g.battle42_enemy_max},{"turn",g.battle42_turn},
      {"energy",g.battle42_energy},{"shield",g.battle42_shield},
      {"trap",g.battle42_trap},{"enemy_ult",g.battle42_enemy_ult},
      {"hand",hand},{"log",g.battle42_log}}},
    {"assign",assign},{"sanctuary_bonus_pct",sanctuary42_bonus()},
    {"pillars",json::array({"Capture-amitié + invocation","Tribus et synergies",
      "Combat escouade + cartes","Sanctuaire vivant","Expédition radar"})}};
}
void journal42_push(const std::string& msg){
  g.journal42.push_back(msg);
  if(g.journal42.size()>40) g.journal42.erase(g.journal42.begin(),g.journal42.end()-40);
}
void journal43_push(const std::string& msg){
  g.journal43.push_back(msg);
  if(g.journal43.size()>40) g.journal43.erase(g.journal43.begin(),g.journal43.end()-40);
}
json modes43_json(int64_t now){
  (void)now;
  static const char* layers[]={"Aube des échos","Jour partagé","Crépuscule des guildes","Nuit des portails"};
  static const char* layer_desc[]={"Les échos d'hier rejouent tes victoires en fantômes dorés.",
    "Ville partagée : dresseurs, marché et guilde visibles (simulés hors ligne).",
    "Les guildes se rassemblent : boss, dons et guerre simulés hors ligne.",
    "Portails temporels : saute d'une couche à l'autre, trésors de nuit."};
  static const char* biomes[]={"Forêt de cristal","Désert flottant","Récif sous bulle","Îles volcaniques","Aurore cosmique"};
  static const char* biome_desc[]={"Esprits de sève et de lumière entre les cristaux.",
    "Dunes suspendues, vents de sable doré, pets du soleil.",
    "Bulle d'océan dans le ciel : coraux, bulles et pets abyssaux.",
    "Îles de lave douce, forges naturelles et pets de feu.",
    "Ciel d'aurores, étoiles basses et pets cosmiques."};
  json lj=json::array(), bj=json::array();
  for(int i=0;i<4;++i) lj.push_back({{"index",i},{"name",layers[i]},{"desc",layer_desc[i]},{"active",i==g.layer43}});
  for(int i=0;i<5;++i) bj.push_back({{"index",i},{"name",biomes[i]},{"desc",biome_desc[i]},{"active",i==g.biome43}});
  struct G43{const char* id;const char* name;const char* desc;};
  static const G43 games[]={
    {"1vs1","⚔️ 1 VS 1","Duel plein écran, ton pet contre un rival."},
    {"2vs2","⚔️ 2 VS 2","Duo synchronisé, combos croisés."},
    {"3vs3","⚔️ 3 VS 3","Équipe de 3, compétences et ultimes."},
    {"4vs4","⚔️ 4 VS 4","Escouade élargie, rôles avant/arrière."},
    {"5vs5","⚔️ 5 VS 5","Bataille de guilde simulée hors ligne."},
    {"6vs6","⚔️ 6 VS 6","Escouade complète + cartes Magie/Piège."},
    {"cartes","🃏 Arène cartes","Voies, élixir, couronnes et ligues."},
    {"raid","🏰 Raid losange","Base ennemie en losange, cartes = tes pets possédés."},
    {"tower","🏹 Tower Defense","Tours, vagues et boss sur le chemin."},
    {"boss","👹 Boss géant","Coopération simulée, aucun pet perdu."},
    {"course","🐾 Course de pets","Couloirs, obstacles et étoiles."},
    {"capture","🎯 Capture sauvage","Approche, affaiblis, capture au timing."}};
  json gj=json::array();
  for(auto& gm:games) gj.push_back({{"id",gm.id},{"name",gm.name},{"desc",gm.desc},
    {"played",g.counts43.count(gm.id)?g.counts43[gm.id]:0},
    {"wins",g.wins43.count(gm.id)?g.wins43[gm.id]:0}});
  json styles=json::array();
  for(auto& kv:g.style43) styles.push_back({{"dragon_id",kv.first},{"style",kv.second}});
  return {{"menu_x",g.menu43_x},{"menu_pet",g.menu43_pet},
    {"layer",g.layer43},{"layers",lj},{"biome",g.biome43},{"biomes",bj},
    {"games",gj},{"counts",g.counts43},{"wins",g.wins43},{"journal",g.journal43},
    {"styles",styles},
    {"auras",json::array({"Aucune","Soleil","Lune","Éclairs","Pétales","Engrenages","Étoiles","Flammes douces"})},
    {"accessories",json::array({"Aucun","Écharpe","Couronne de feuilles","Lunettes rondes","Casque étoilé","Cape courte","Clochette","Masque de fête"})},
    {"palettes",json::array({"Naturelle","Pastel","Néon","Crépuscule","Glacier","Bonbon","Obsidienne","Aurore"})},
    {"trails",json::array({"Aucune","Étoiles","Bulles","Feuilles","Notes","Cristaux","Cœurs","Comètes"})},
    {"note","MMO 4D et guildes simulés hors ligne : aucun vrai multijoueur, aucun achat réel."}};
}
json modes44_json(int64_t now){
  (void)now;
  json chosen=json::object();
  for(auto& kv:g.chosen44) chosen[kv.first]=kv.second;
  return {{"chosen",chosen},{"opponent_history",g.opponent44},
    {"journal",g.journal44},
    {"contexts",json::array({"menu","combat","raid","breed_a","breed_b","team","dev","style"})},
    {"note","44 : tu choisis ton pet toi-même, aucun remplacement aléatoire. Adversaires simulés hors ligne."}};
}
// ---- Leaf of Legend 45.0 : formes, bâtiments, habitats, arène, 5D ----
int dragon_income_potential45(const Dragon& d,int element){
  const Species* sp=find_species(d.species); if(!sp) return 0;
  int base=2+d.level+d.stage*3+sp->rarity*2+(d.shiny?2:0)+d.stars;
  int pct=current_themed_income_pct()+tower_income_pct(element);
  return (base*(100+pct)+50)/100;
}
struct Building45Info{
  std::string id,name,icon,kind,role,identity,skill,skill_desc;
  int level=0,max_level=99,art=0,element=-1;
  int64_t upgrade_cost=0; int upgrade_seconds=0;
};
std::vector<Building45Info> building45_catalog(){
  std::vector<Building45Info> out;
  struct Def{const char* id;const char* role;const char* identity;const char* skill;const char* desc;int art;};
  static const Def defs[]={
    {"hotel_ville","Cœur du royaume","Toit de feuilles, horloge et salle du trône : lui seul débloque la croissance des autres.","Décret royal","Bouclier temporaire du royaume et ouvriers supplémentaires.",0},
    {"murs","Enceinte","Chemin de ronde continu qui ralentit les attaquants avant les tours.","Mur vivant","Les murs se referment et ralentissent les ennemis proches.",1},
    {"portes","Entrée fortifiée","Portes gardiennes où visiteurs et dresseurs entrent concrètement.","Herse de cristal","Ferme les entrées et repousse la première vague.",1},
    {"tours_defense","Artillerie","Tour de cristal qui cible sol et air, distincte des tours gardiennes élémentaires.","Salve prismatique","Tirs en éventail sur sol et air.",1},
    {"caserne","Entraînement","Cour où tes pets défenseurs s'entraînent et restent visibles.","Appel des compagnons","Renforts de pets défenseurs pendant un raid défensif.",2},
    {"autel_heros","Héros","Sanctuaire des talents et du retour rapide des héros.","Résurrection douce","Un héros vaincu revient avec une partie de sa vie.",5},
    {"entrepot_or","Trésor","Coffres et comptoir : protège l'or, ne produit pas de nourriture.","Coffre scellé","Réduit l'or perdu et augmente le butin défensif.",3},
    {"entrepot_nourriture","Réserves","Grenier et cuisine des pets : protège la nourriture, pas l'or.","Festin de réserve","Nourriture bonus après une récolte d'habitats.",3},
    {"laboratoire","Recherche","Runes, forge et technologies des ères, sans refaire la boutique.","Surcharge runique","Compétences des pets plus fortes pendant un combat.",3},
    {"musee","Culture","Reliques et frise des ères : prestige et titres, aucune production.","Aura des reliques","Bonus de titres et de prestige du royaume.",0},
    {"habitat_leaf","Habitat partagé","Enclos vivant où tes pets placés marchent, dorment et produisent.","Chœur des habitats","Récolte d'or renforcée selon les pets hébergés.",2},
    {"portail_guilde","Guilde","Hall de guilde simulée : boss, quêtes, coffres et membres visibles.","Renfort de guilde","Aide simulée hors ligne contre les boss.",5},
    {"ferme","Production nourriture","Champs et grange : produit de la nourriture chaque minute.","Récolte dorée","Nourriture instantanée selon son niveau.",3},
    {"nurserie","Incubation","Dôme d'œufs chauffé : éclosions plus rapides, aucun pet créé ici.","Chaleur maternelle","Réduit le temps d'incubation restant.",4},
    {"temple","Évolution","Temple des formes : évolutions moins chères, distinct de la nurserie.","Bénédiction des formes","Bonus de puissance après une évolution par nourriture.",5},
    {"tour","Combat","Tour de combat des batailles classiques, distincte de l'artillerie du raid.","Visée du guet","Bonus d'attaque en bataille.",1},
    {"portail","Expéditions","Portail des expéditions longues et rentables, distinct du portail de guilde.","Route étoilée","Expéditions plus longues et meilleur butin.",5},
    {"boutique","Commerce","Boutique du royaume : prix réduits, distincte du marché d'échange.","Solde royal","Réductions supplémentaires dans la boutique.",3}};
  for(auto& d:defs){
    Building45Info b; b.id=d.id; b.role=d.role; b.identity=d.identity;
    b.skill=d.skill; b.skill_desc=d.desc; b.art=d.art;
    const Building16Info* b16=building16_info(b.id);
    if(b16){ b.name=b16->name; b.icon=b16->icon; b.kind="royaume";
      b.level=building16_level(b.id);
      b.upgrade_cost=300+int64_t(b.level)*b.level*140+b.level*260;
      b.upgrade_seconds=30+b.level*45; }
    else { b.kind="royaume";
      for(auto& p:kBuildings) if(b.id==p.id){ b.name=p.name; b.icon="🏠";
        b.level=building_level(p.id); b.max_level=5;
        b.upgrade_cost=b.level>=5?0:int64_t(p.base_cost)*(b.level+1); } }
    out.push_back(b);
  }
  static const char* hab_identity[]={
    "Caldeira chaude, roches de braise et nids fumants.",
    "Bassin, cascades et nénuphars pour les pets d'eau.",
    "Prairie, grand arbre et fleurs pour les pets nature.",
    "Terrasses de pierre et grottes pour les pets terre.",
    "Paratonnerres et nuages bas pour les pets foudre.",
    "Grotte de glace et aurores pour les pets glace.",
    "Terrasse solaire et lanternes pour les pets lumière.",
    "Bois de lune et brume douce pour les pets ombre.",
    "Atelier de métal et engrenages pour les pets acier.",
    "Observatoire cosmique et orbes pour les pets cosmos."};
  for(int e=0;e<10;++e){
    Building45Info b; b.id=fmt::format("habitat_{}",e);
    b.name=fmt::format("Habitat {}",kElements[e].name); b.icon="🌿";
    b.kind="habitat"; b.element=e; b.art=2; b.level=g.habitats[e]; b.max_level=5;
    b.role=fmt::format("Production {} selon les pets placés",kElements[e].name);
    b.identity=hab_identity[e];
    b.skill=fmt::format("Récolte {}",kElements[e].name);
    b.skill_desc="L'or par minute dépend exactement des pets hébergés, de leur niveau, stade, rareté et étoiles.";
    b.upgrade_cost=b.level<=0?400+e*150:(b.level>=5?0:350LL*b.level);
    out.push_back(b);
  }
  for(int e=0;e<10;++e){
    Building45Info b; b.id=fmt::format("tower_{}",e);
    b.name=fmt::format("Tour gardienne {}",kElements[e].name); b.icon="🗼";
    b.kind="tour"; b.element=e; b.art=1; b.level=g.tower_level[e]; b.max_level=10;
    b.role=fmt::format("Gardien {} : revenus, défense et événements",kElements[e].name);
    b.identity=fmt::format("Tour de cristal {} gardée par un pet compatible choisi par toi.",kElements[e].name);
    b.skill=fmt::format("Garde {}",kElements[e].name);
    b.skill_desc="Avec un gardien : bonus de revenus de l'habitat, défense du gardien et récompenses d'événements.";
    b.upgrade_cost=tower_upgrade_cost(e,b.level);
    out.push_back(b);
  }
  return out;
}
json building45_stats(const Building45Info& b,int level){
  int seed=0; for(char ch:b.id) seed+=int((unsigned char)ch);
  int l=std::max(0,level);
  return {{"hp",900+seed*3+l*(180+seed%90)},
    {"dps",(b.kind=="tour"||b.id=="tours_defense"||b.id=="tour")?45+l*22+seed%30:8+l*4+seed%12},
    {"range",(b.kind=="tour"||b.id=="tours_defense")?6+std::min(6,l/2):2+std::min(4,l/3)},
    {"speed",l>=10?"Très rapide":l>=5?"Rapide":"Normale"},
    {"targets",(b.kind=="tour"||b.id=="tours_defense"||b.id=="tour")?"Sol + air":"—"},
    {"production",l*(12+seed%25)},{"capacity",b.kind=="habitat"?habitat_capacity(l):0},
    {"skill_power_pct",std::min(120,l*6+seed%15)},
    {"tier",building_tier(l)},{"tier_name",building_tier_name(l)},
    {"visual_tier45",l<=1?0:l<=4?1:2},
    {"visual_scale_pct",82+building_tier(l)*17},
    {"visual_height_pct",80+building_tier(l)*34}};
}
json pet45_json(const Dragon& d,int element){
  const Species* sp=find_species(d.species);
  int income=element>=0?dragon_income_potential45(d,element):dragon_income_min(d);
  return {{"id",d.id},{"name",d.name},{"species",d.species},
    {"species_name",sp?sp->name:d.name},{"element",sp?sp->element:0},
    {"element2",sp?sp->element2:-1},{"level",d.level},{"stage",d.stage},
    {"power",dragon_power(d)},{"habitat",d.habitat},{"deck_slot",d.deck_slot},
    {"income_per_min",income},{"income_per_hour",income*60},
    {"gold_per_day",income*60*24},{"fav",d.fav},{"shiny",d.shiny},
    {"visual_index",sp?std::abs((sp->visual_seed*31+sp->body_plan*7+sp->element*13)%64):0},
    {"body_plan",sp?sp->body_plan:0}};
}
json modes45_json(int64_t now){
  static const char* shapes[]={"Losange","Carré","Rectangle","Croix","Anneau","Spirale",
    "Îlots défensifs","Couloirs croisés","Étoile","Triangle","Fer à cheval","Labyrinthe"};
  json shape_arr=json::array(); for(auto* s:shapes) shape_arr.push_back(s);
  json buildings=json::array();
  for(auto& b:building45_catalog()){
    int assigned=g.building45_assign.count(b.id)?g.building45_assign.at(b.id):-1;
    const Dragon* ad=find_dragon(assigned);
    json inside=json::array();
    if(b.kind=="habitat") for(auto& d:g.dragons) if(d.habitat==b.element)
      inside.push_back(pet45_json(d,b.element));
    if(b.kind=="tour"&&g.tower_dragon[b.element]>=0){
      const Dragon* gd=find_dragon(g.tower_dragon[b.element]);
      if(gd) inside.push_back(pet45_json(*gd,b.element));
    }
    if(ad&&b.kind!="habitat"&&b.kind!="tour") inside.push_back(pet45_json(*ad,-1));
    buildings.push_back({{"id",b.id},{"name",b.name},{"icon",b.icon},{"kind",b.kind},
      {"role",b.role},{"identity",b.identity},{"skill",b.skill},
      {"skill_desc",b.skill_desc},{"level",b.level},{"max_level",b.max_level},
      {"art45",b.art},{"element",b.element},{"upgrade_cost",b.upgrade_cost},
      {"upgrade_seconds",b.upgrade_seconds},{"stats",building45_stats(b,b.level)},
      {"next_stats",building45_stats(b,std::min(b.max_level,b.level+1))},
      {"assigned_dragon_id",ad?assigned:-1},
      {"assigned_name",ad?ad->name:std::string("")},{"pets_inside",inside},
      {"unique_function45",true}});
  }
  json habitats=json::array();
  for(int e=0;e<10;++e){
    json inside=json::array(), candidates=json::array();
    for(auto& d:g.dragons){
      const Species* sp=find_species(d.species);
      if(d.habitat==e) inside.push_back(pet45_json(d,e));
      if(habitat_compatible(sp,e)) candidates.push_back(pet45_json(d,e));
    }
    std::sort(candidates.begin(),candidates.end(),[](const json& a,const json& b){
      return a.value("income_per_min",0)>b.value("income_per_min",0);});
    if(candidates.size()>24) candidates.erase(candidates.begin()+24,candidates.end()); // 45 snapshot léger
    habitats.push_back({{"element",e},{"element_name",kElements[e].name},
      {"level",g.habitats[e]},{"capacity",habitat_capacity(g.habitats[e])},
      {"housed",housed_count(e)},{"bank",g.habitat_bank[e]},
      {"bank_cap",habitat_bank_cap(e)},{"income_per_min",habitat_income_min(e)},
      {"income_per_hour",habitat_income_min(e)*60},
      {"upgrade_cost",g.habitats[e]<=0?400+e*150:(g.habitats[e]>=5?0:350*g.habitats[e])},
      {"pets_inside",inside},{"candidates_best_first",candidates}});
  }
  json spots=json::array();
  static const float spot_xy[8][2]={{18,30},{34,62},{48,24},{58,70},{72,38},{84,64},{27,82},{66,84}};
  static const char* spot_names[]={"Pont de bois","Maison champignon","Grand arbre","Pique-nique",
    "Pont de pierre","Maison violette","Ruisseau aux galets","Maison orange"};
  int64_t day=now/86400;
  for(int i=0;i<8;++i){
    const Species& sp=catalog()[size_t(hash64(uint64_t(day*1009+i*9176+45))%catalog().size())];
    int lvl=std::max(1,g.player_level+int(hash64(uint64_t(day+i*131))%9)-2);
    int chance=capture47_chance(72-lvl/2-sp.rarity*3); // 47 capture_douce affichée = réelle
    spots.push_back({{"index",i},{"name",spot_names[i]},{"x",spot_xy[i][0]},{"y",spot_xy[i][1]},
      {"species",sp.id},{"species_name",sp.name},{"element",sp.element},
      {"rarity",sp.rarity},{"level",lvl},{"chance_pct",chance},
      {"visual_index",std::abs((sp.visual_seed*31+sp.body_plan*7+sp.element*13)%64)},
      {"body_plan",sp.body_plan}});
  }
  int menu_element=g.menu45_element;
  std::string menu_source=g.menu45_source;
  if(menu_element<0){
    Dragon* d=find_dragon(g.chosen44.count("menu")?g.chosen44.at("menu"):g.menu43_pet);
    const Species* sp=d?find_species(d->species):nullptr;
    menu_element=sp?sp->element:2; menu_source="pet";
  }
  return {{"shapes",shape_arr},{"shape_count",12},{"opponent_count",120},
    {"opponent_levels","2 à 98, 5 tranches"},{"buildings",buildings},
    {"building_count",int(buildings.size())},{"habitats",habitats},
    {"menu_element",menu_element},{"menu_egg_id",g.menu45_egg_id},
    {"menu_source",menu_source},{"wild_spots",spots},
    {"wild_captures",g.wild45_captures},{"wild_visits",g.wild45_visits},
    {"counts",g.counts45},{"journal",g.journal45},
    {"music_menu","music_menu45"},{"music_raid","music_raid45"},
    {"arena",{{"name","Arène Élixir Leaf"},{"cards","tes pets possédés"},
      {"elixir_max",10},{"towers",6},{"crowns_max",3},
      {"note","Arène originale inspirée des mécaniques cartes/élixir/tours/couronnes, aucun asset copié."}}},
    {"note","45 : formes variées, bâtiments uniques, habitats selon pets, œufs différents, village 5D rivières/ponts. Simulés hors ligne."}};
}
void journal45_push(const std::string& msg){
  g.journal45.push_back(msg);
  if(g.journal45.size()>40) g.journal45.erase(g.journal45.begin(),g.journal45.end()-40);
}

json modes46_json(int64_t now){
  (void)now;
  static const char* hub_ids[5]={"royaume","guerre","pets","jeux","legende"};
  static const char* hub_names[5]={"Royaume","Guerre","Pets","Jeux","Légende"};
  json routes=json::array(); int hub_count[5]={0,0,0,0,0};
  for(auto& r:routes46()){
    routes.push_back({{"id",r.id},{"hub",r.hub},{"label",r.label}});
    if(r.hub>=0&&r.hub<5) hub_count[r.hub]++;
  }
  json hubs=json::array();
  for(int h=0;h<5;++h)
    hubs.push_back({{"id",hub_ids[h]},{"name",hub_names[h]},{"count",hub_count[h]}});
  return {{"favorites",g.fav46},{"recents",g.recent46},
    {"counts",g.counts46},{"journal",g.journal46},
    {"hubs",hubs},{"routes",routes},
    {"route_count",int(routes46().size())},
    {"favorites_max",24},{"recents_max",12},
    {"note","46 : boutons rassemblés en 5 hubs, recherche universelle, favoris et récents. Adversaires et mondes simulés hors ligne."}};
}
void journal46_push(const std::string& msg){
  g.journal46.push_back(msg);
  if(g.journal46.size()>40) g.journal46.erase(g.journal46.begin(),g.journal46.end()-40);
}

json modes37_json(int64_t now){
  struct Hub{const char* id;const char* name;const char* desc;std::vector<const char*> entries;};
  static const std::vector<Hub> hubs={
    {"royaume","Royaume","Ton île 3D, bâtiments qui grandissent par paliers, îles achetables directement, pets errants partout.",
     {"Mon royaume 3D","Îles (achat direct)","Placement","Bâtiments & paliers","Boutique","Visiter / scout","Âges & rivaux","Tours gardiennes"}},
    {"guerre","Guerre","Raid sur le territoire ennemi d'abord : cartes, pets 3D déployés, base simple à détruire.",
     {"Raid ennemi","Guerre (base/guilde)","Combat & donjons","Arène cartes","Clan & ligues","Aventure","Route des îles","Guilde & boss"}},
    {"pets","Pets","Nourris tes pets : dès le niveau seuil, ils évoluent. Tourne-les face/profil/dos.",
     {"Œufs & Index","Mes pets","Nourrir & évoluer","Élevage","Équipe","Trade","Inventaire","Titres","Titans"}},
    {"jeux","Jeux","Tous les mini-jeux et ateliers, sans boutons en double sur le menu.",
     {"Jeux jouables","Atelier Anime","Village","Ville","Monde partagé","Campagne idle"}},
    {"legende","Légende","Ton arbre, tes quêtes et tes réglages, au même endroit.",
     {"Légende Vivante","Quêtes","Forge","Stratégie","Plus & réglages"}}};
  json hj=json::array(); int total_entries=0;
  for(size_t i=0;i<hubs.size();++i){ total_entries+=int(hubs[i].entries.size());
    json es=json::array(); for(auto* e:hubs[i].entries) es.push_back(e);
    hj.push_back({{"id",hubs[i].id},{"name",hubs[i].name},{"desc",hubs[i].desc},
      {"entries",es},{"last",int(i)==g.hub37_last}}); }
  // Pets errants sur TOUTES les îles (possédées ou non) : déterministes par
  // île+jour, élément de l'île, positions libres. Summoners/Dragon City :
  // on les voit errer avant même d'acheter l'île.
  json wander=json::array(); int64_t day=now/86400;
  for(int isl=0;isl<kIslandCount;++isl){
    const IslandInfo& info=island_info(isl); bool owned=find_island(isl)!=nullptr;
    json pets=json::array();
    for(int k=0;k<3;++k){
      uint64_t h=hash64(uint64_t(isl*1000003+k*9176+day*131+37));
      // espèce de l'élément de l'île (recherche bornée dans le catalogue)
      const Species* sp=&catalog()[h%catalog().size()];
      for(size_t t=0;t<catalog().size();++t){
        const Species& c=catalog()[(h+t*37)%catalog().size()];
        if(c.element==info.theme){ sp=&c; break; } }
      pets.push_back({{"species",sp->id},{"name",sp->name},{"element",sp->element},
        {"rarity",sp->rarity},{"level",2+isl/2+int(h%6)},
        {"fx",120+int(h%760)},{"fy",180+int((h/97)%620)},
        {"phase",int(h%628)/100.0},{"owned_island",owned}});
    }
    wander.push_back({{"island_id",isl},{"name",island_name_for(isl)},
      {"theme",info.theme},{"owned",owned},
      {"cost_gems",owned?0:island_gem_cost(isl)},{"buyable_direct",!owned},
      {"pets",pets}});
  }
  // Tiers visuels bâtiments : ce que l'écran doit montrer par palier.
  json tiers=json::array();
  static const char* tier_look[]={"Terrain nu","Bois + toit simple","Pierre + toit coloré",
    "Marbre coloré + bannières","Cristal royal + éclats lumineux","Légende dorée + couronne de lumière"};
  for(int t=0;t<=5;++t) tiers.push_back({{"tier",t},{"name",building_tier_name(t==0?0:t==1?1:t==2?3:t==3?6:t==4?10:15)},
    {"look",tier_look[t]},{"scale_pct",82+t*17},{"height_pct",80+t*34},
    {"banner",t>=3},{"crystals",t>=4},{"gold_crown",t>=5}});
  json journal=json::array();
  for(size_t i=g.journal37.size()>6?g.journal37.size()-6:0;i<g.journal37.size();++i)
    journal.push_back(g.journal37[i]);
  return {{"hubs",hj},{"hub_count",5},{"entry_count",total_entries},
    {"hub_last",g.hub37_last},{"feed_evolutions",g.feed_evolutions37},
    {"islands_direct_bought",g.islands_direct37},
    {"building_tier_ups",g.building_tier_ups37},
    {"evo_thresholds",json::array({4,8,14,22,32,44,58,75})},
    {"evo_rule","Nourrir -> niveau du pet -> évolution immédiate au seuil. Jamais niveau joueur/royaume, aucun coût en plus."},
    {"island_wanderers",wander},{"building_tiers",tiers},{"journal",journal},
    {"note","37: 5 entrées, aucun mode retiré, doublons visibles supprimés."}};
}

// ---- Leaf of Legend 38.0 : caméra raid Castle Clash 360° ----
json modes38_json(int64_t now){
  (void)now;
  return {{"yaw",g.cam38_yaw},{"pitch",g.cam38_pitch},{"dist",g.cam38_dist},
    {"panx",g.cam38_panx},{"panz",g.cam38_panz},{"uses",g.cam38_uses},
    {"yaw_deg",int(g.cam38_yaw*57.29577951308232)},
    {"orbit_360",true},{"zoom_min",20},{"zoom_max",74},
    {"gestures","1 doigt tourner gauche/droite + incliner, pincer zoomer, 2 doigts déplacer"},
    {"buttons",json::array({"⟲","⟳","＋","－","◎"})},{"coevo_count",g.coevo38_count},
    {"note","38: raid 3D rotatif/zoomable, pets GLB tous côtés, aucun rebuild au geste."}};
}

json snapshot(int64_t now, bool full=false) {
  ensure_quest_day(now);
  // Performance 7.0 : ensembles précalculés (2000 espèces sans recherche linéaire répétée).
  std::unordered_set<std::string> owned_species, discovered_species(g.discovered.begin(),g.discovered.end());
  for(auto& d:g.dragons) owned_species.insert(d.species);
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
                            {"exclusivity_type",sp.exclusivity_type},{"exclusivity_source",sp.exclusivity_source},
                            {"role",sp.role},{"endurance",sp.endurance},{"luck",sp.luck},{"charm",sp.charm},
                            {"body_plan",sp.body_plan},{"body_plan_name",body_plan_name(sp.body_plan)},
                            {"family_id",sp.family_id},{"family_name",sp.family_name},
                            {"variant",sp.variant},{"variant_name",variant_name(sp.variant)},
                            {"egg_pattern",sp.egg_pattern},{"egg_motif",egg_motif_name(sp.egg_pattern)},
                            {"accessory",sp.accessory},{"pet_kind",sp.pet_kind},
                            {"archetype_id",sp.archetype_id},{"archetype_name",sp.archetype_name},
                            {"creature_kind",sp.creature_kind},{"creature_kind_name",sp.creature_kind_name},
                            {"archetype_lineage",sp.archetype_lineage},{"era",sp.era},{"era_name",era_names()[sp.era]},
                            {"archetype_talent",sp.archetype_talent},{"archetype_role",sp.archetype_role},
                            {"archetype_habitat",sp.archetype_habitat},{"archetype_accessory",sp.archetype_accessory},
                            {"archetype_silhouette",sp.archetype_silhouette},{"archetype_signature",sp.archetype_signature},
                            {"archetype_favorite",sp.archetype_favorite},
                            {"titles",titles_json(titles_for_species(sp))},{"main_title",main_title(titles_for_species(sp))},
                            {"title_trade_bonus",titles_trade_bonus(titles_for_species(sp))},
                            {"catalog_index",sp.catalog_index},{"visual_seed",sp.visual_seed},{"evolution_summary","5 stades petit→transcendant + 6 branches, chances % visibles"},{"evolution_tree",species_evolution_tree_json(sp)},
                            {"owned", owned_species.count(sp.id)>0},
                            {"discovered", discovered_species.count(sp.id)>0},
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
                            {"body_plan",sp?sp->body_plan:0},{"body_plan_name",sp?body_plan_name(sp->body_plan):""},
                            {"family_id",sp?sp->family_id:0},{"family_name",sp?sp->family_name:""},
                            {"variant",sp?sp->variant:0},{"variant_name",sp?variant_name(sp->variant):""},
                            {"archetype_name",sp?sp->archetype_name:""},{"creature_kind_name",sp?sp->creature_kind_name:""},
                            {"era_name",sp?era_names()[sp->era]:""},{"archetype_talent",sp?sp->archetype_talent:""},
                            {"tower_element",[&]{ for(int e=0;e<10;++e) if(g.tower_dragon[e]==d.id) return e; return -1; }()},
                            {"power", dragon_power(d)},{"stars",d.stars},{"rank",d.rank},{"grade",d.grade},
                            {"shiny",d.shiny},{"form",d.form},{"companion",d.companion},
                            {"custom1",d.custom1},{"custom2",d.custom2},{"custom3",d.custom3},{"custom_material",d.custom_material},
                            {"material1",d.material1},{"material2",d.material2},{"material3",d.material3},
                            {"material_names",json::array({material_name(d.material1<0?(sp?sp->material:0):d.material1),material_name(d.material2<0?0:d.material2),material_name(d.material3<0?0:d.material3)})},
                            {"anim_pose",d.anim_pose},{"anim_name",anim_name(d.anim_pose)},{"habitat_slot",d.habitat_slot},{"wishlist",d.wishlist},
                            {"income_per_min",dragon_income_min(d)},{"income_per_hour",dragon_income_min(d)*60},
                            {"breeding_odds",breeding_odds_percent(d)},{"breeding_label",breeding_odds_percent(d)>=65?"Très bonnes":breeding_odds_percent(d)>=40?"Bonnes":breeding_odds_percent(d)>=22?"Moyennes":"Faibles"},
                            {"incubation_sec",sp?egg_seconds(sp):60},
                            {"habitat_compatible",sp?(sp->element2>=0?json::array({sp->element,sp->element2}):json::array({sp->element})):json::array()},
                            {"traits",sp?json::array({sp->role,sp->personality,sp->talent}):json::array()},
                            {"sell_value",80+dragon_power(d)/2+(sp?sp->rarity*120:0)+titles_trade_bonus(titles_for_dragon(d,sp))*4},
                            {"aura",d.aura},{"island",d.island},{"role",d.role=="Auto"&&sp?sp->role:d.role},
                            {"equipment",d.equipment},{"rune",d.rune},{"talent_level",d.talent_level},
                            {"endurance",(sp?sp->endurance:50)+d.endurance_training*2},{"force",sp?sp->atk+sp->sp_atk/2:0},
                            {"bond",d.bond},{"formation",d.formation},{"exclusivity",sp?sp->exclusivity_type:"Non exclusif"},
                            {"titles",titles_json(titles_for_dragon(d,sp))},{"main_title",main_title(titles_for_dragon(d,sp))},
                            {"title_trade_bonus",titles_trade_bonus(titles_for_dragon(d,sp))},{"title_power_bonus",titles_power_bonus(titles_for_dragon(d,sp))},
                            {"evolution_tree",evolution_tree_json(d,sp,now)},
                            {"fragments_species", g.species_fragments.count(d.species)?g.species_fragments.at(d.species):0},
                            {"size_tier",d.size_tier},{"size_name",pet_size_name(d.size_tier)},
                            {"locked",d.locked},{"deck_slot",d.deck_slot},{"equipped",d.deck_slot>=0},
                            {"multiplier_x100",pet_multiplier_x100(d)},{"trade_value",dragon_trade_value(d)},
                            {"parent_a",d.parent_a},{"parent_b",d.parent_b},{"generation",d.generation},
                            {"inherited_traits",d.inherited_traits},
                            {"iv36",json::array({d.iv36[0],d.iv36[1],d.iv36[2],d.iv36[3],d.iv36[4],d.iv36[5]})},
                            {"iv_total",[&]{int t=0;for(int v:d.iv36)if(v>=0)t+=v;return t;}()},
                            {"nature36",d.nature36},
                            {"parents",[&]{ json arr=json::array(); for(int pid:{d.parent_a,d.parent_b}){ const Dragon* pd=find_dragon(pid); if(pd) arr.push_back({{"id",pd->id},{"name",pd->name},{"species",pd->species},{"generation",pd->generation}}); } return arr; }()},
                            {"grandparents",[&]{ json arr=json::array(); for(int pid:{d.parent_a,d.parent_b}){ const Dragon* pd=find_dragon(pid); if(!pd) continue; for(int gid:{pd->parent_a,pd->parent_b}){ const Dragon* gd=find_dragon(gid); if(gd) arr.push_back({{"id",gd->id},{"name",gd->name},{"species",gd->species},{"generation",gd->generation}}); } } return arr; }()},
                            {"children",[&]{ json arr=json::array(); for(auto& c:g.dragons) if(c.parent_a==d.id||c.parent_b==d.id) arr.push_back({{"id",c.id},{"name",c.name},{"species",c.species},{"generation",c.generation}}); return arr; }()},
                            {"feed_cost", 10 + d.level * 8},
                            {"evolve_cost", d.stage >= 8 ? 0 : std::max(80,(d.stage+1)*160 - building_level("temple") * 20)},{"evolve_food_cost",d.stage>=8?0:5*(d.stage+1)*(d.stage+1)},{"evolve_required_level",evo_next_level37(d)},{"evo_by_food_only",true},{"evo_ready",d.stage<8&&d.level>=evo_next_level37(d)},{"stage_max",8},{"stage_visual",d.stage+1},{"stage_count",10}});
  }
  s["eggs"] = json::array();
  for (auto& e : g.eggs) {
    const Species* sp = find_species(e.species);
    s["eggs"].push_back({{"id", e.id}, {"species", e.species},{"species_name",sp?sp->name:""},
                         {"element", sp ? sp->element : 0}, {"rarity", sp ? sp->rarity : 0},
                         {"ready_in", std::max<int64_t>(0, e.ready_at - now)}, {"total", e.total},
                         {"shiny",e.shiny},{"form",e.form},
                         {"egg_pattern",sp?sp->egg_pattern:0},{"egg_motif",sp?egg_motif_name(sp->egg_pattern):""},
                         {"variant",sp?sp->variant:0},{"variant_name",sp?variant_name(sp->variant):""},
                         {"body_plan_name",sp?body_plan_name(sp->body_plan):""},
                         {"xp_reward",e.xp_reward>0?e.xp_reward:egg_xp_reward_for(sp)},
                         {"size_tier",e.size_tier},{"size_name",pet_size_name(e.size_tier)},{"secret",e.secret},
                         {"parent_a",e.parent_a},{"parent_b",e.parent_b},{"generation",e.generation},{"inherited_traits",e.inherited_traits},
                         {"habitat_compatible",sp?(sp->element2>=0?json::array({sp->element,sp->element2}):json::array({sp->element})):json::array()}});
  }
  s["breed"] = {{"a", g.breed_a}, {"b", g.breed_b},
                {"ready_in", g.breed_a < 0 ? 0 : std::max<int64_t>(0, g.breed_ready_at - now)}};
  s["habitats"] = json::array();
  for (int e = 0; e < 10; ++e) {
    int lvl = g.habitats[e];
    json housed_ids=json::array(); for(auto& d:g.dragons) if(d.habitat==e) housed_ids.push_back(d.id);
    s["habitats"].push_back({{"element", e}, {"level", lvl},
                             {"capacity", habitat_capacity(lvl)}, {"housed", housed_count(e)},
                             {"housed_ids",housed_ids},{"bank",g.habitat_bank[e]},{"bank_cap",habitat_bank_cap(e)},
                             {"income_per_min",habitat_income_min(e)},{"income_per_hour",habitat_income_min(e)*60},
                             {"required_level",1+e},{"buy_cost", 400 + e * 150}, {"upgrade_cost", lvl <= 0 ? 0 : 350 * lvl}});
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
                   {"dungeons",16},{"archetypes",1000},{"creature_kinds",50},{"eras",8},
                   {"kingdom_buildings",10},{"rival_kingdoms",int(bot_catalog().size())},{"decor_types",int(decor_catalog().size())},{"events",int(event_catalog().size())},
                   {"bots",int(bot_catalog().size())},{"interiors",int(decor_catalog().size())+16},
                   {"route_islands",25},{"market_offers",12},{"titles",int(title_catalog().size())},{"version","25.0.0"},{"raid25_cards",16},{"raid25_biomes",4},{"egg_types",40},{"islands_total",25},{"placement","libre sans quadrillage"},{"creature_renderer","Filament PBR + repli OpenGL"},{"deck_slots",6},{"shop_categories",6},{"people",int(bot_catalog().size())},{"animations",7},{"materials",12},
                   {"body_plans",16},{"mesh_materials",6},{"mesh_accessories",9},{"mesh_mutations",8},{"mesh_face_variants",6},{"families",500},{"variants",4},{"themed_islands",8},{"guardian_towers",10},
                   {"world_zones",12},{"structure_types",52},{"orientation","landscape"},
                   {"renderer","OpenGL ES vraie 3D low-poly"},{"building_tiers",6},
                   {"strategy_skills",12},{"formation_slots",6},{"simulated_kingdoms",int(bot_catalog().size())},{"bubble_worlds",8},{"bubble_enchants",6},{"districts",7},{"spells",6},{"renderer_static_dynamic","VBO statique + dynamique uniform"},
                   {"island_rings",7},{"terraform_types",6},{"gear_slots",6},{"talents",6},{"village_buildings14",8},{"modes14",23}};
  s["orbs"]=g.orbs;
  s["fragments"]={{"universal",g.universal_fragments},{"elements",g.element_fragments},{"species",g.species_fragments}};
  s["decor_inventory"]=g.decor_inventory;
  s["current_island"]=g.current_island;
  s["avatar"]={{"x",g.avatar_x},{"y",g.avatar_y},{"steps",g.explore_steps},{"target_x",g.avatar_tx},{"target_y",g.avatar_ty}};
  s["islands"]=json::array();
  {
    ensure_islands();
    int next_id=-1; for(int id=0;id<kIslandCount;++id) if(!find_island(id)){ next_id=id; break; }
    for(int id=0;id<kIslandCount;++id){
      const IslandInfo& info=island_info(id); Island* isl=find_island(id);
      bool owned=isl!=nullptr;
      bool sequence_ok=true; // 37 achat direct : aucun ordre imposé
      bool level_ok=true;    // 37 aucun niveau joueur/royaume requis
      json ij={{"id",id},{"name",owned?isl->name:std::string(info.name)},
        {"theme",info.theme},{"theme_name",info.theme_name},{"owned",owned},
        {"level",owned?isl->level:0},{"size",12},{"width",info.width},{"height",info.height},
        {"free_placement",true},{"cost",0},{"cost_gems",owned?0:island_gem_cost(id)},
        {"required_level",info.required_level},{"income_pct",info.income_pct},{"xp_pct",info.xp_pct},
        {"unlockable",!owned},{"buyable_direct",!owned},{"next",id==next_id},
        {"lock_reason",""},
        {"seed",id*7919+13},{"placements",json::array()}};
      if(owned) for(auto& pl:isl->placements)
        ij["placements"].push_back({{"uid",pl.uid},{"kind",pl.kind},{"item",pl.item},
          {"label",pl.label},{"x",pl.x},{"y",pl.y},{"rot",pl.rot},
          {"fx",placement_fx(pl)},{"fy",placement_fy(pl)},{"origin",pl.origin}});
      s["islands"].push_back(ij);
    }
    s["islands_owned"]=int(g.islands.size()); s["islands_total"]=kIslandCount;
    s["next_island_id"]=next_id;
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
    static const char* dn[]={"Ruines Fossiles","Volcan Ancestral","Grotte de Glace","Donjon des Ombres","Caverne Cristal","Temple du Ciel","Forge Obsidienne","Sanctuaire Astral",
      "Nécropole Antique","Château Hanté","Atelier Renaissance","Usine des Engrenages","Métro des Dragons","Station Orbitale","Cité Engloutie","Cœur Cosmique"};
    for(int i=0;i<16;++i){ std::string id=fmt::format("donjon{}",i); int best=g.dungeon_best.count(id)?g.dungeon_best.at(id):0;
      const Species& ex=catalog()[(i*127+311)%int(catalog().size())];
      int era=i/2;
      s["dungeons"].push_back({{"id",id},{"name",dn[i]},{"element",i%10},{"floor",best+1},{"best",best},
        {"era",era},{"era_name",era_names()[era]},{"route",g.dungeon_route},
        {"routes",json::array({"Trésors","Fragments","Artefacts"})},
        {"desc",fmt::format("Étage {} • {} • pièges, coffres, boss, fragments et artefact possibles",best+1,era_names()[era])},{"exclusive_species",ex.id},
        {"unlocked",g.era_unlocked[era]},{"recommended_power",250+i*180+best*220},{"rooms",3+best%4},
        {"sweep_available",best>=1},{"exclusivity","Exclusif donjon"}}); }
  }
  { const Species& rw=catalog()[(int(now/604800)*97+701)%int(catalog().size())];
    s["tournament"]={{"wins",g.tournament_wins},{"round",g.tournament_round},{"active",g.tournament_active},
                   {"rounds_total",5},{"ends_in",604800-(now%604800)},{"reward_species",rw.id},{"reward_name",rw.name},
                   {"reward_rarity",rw.rarity},{"reward_element",rw.element}}; }
  s["bots"]=json::array();
  {
    int64_t day=now/86400;
    for(size_t i=0;i<bot_catalog().size();++i){ auto& b=bot_catalog()[i]; int lv=bot_level(b,now); int pts=bot_power(b,now);
      const Species& team=catalog()[(i*83+lv*7)%int(catalog().size())];
      double bx=8+double(hash64(uint64_t(day*31+i*101))%84), by=12+double(hash64(uint64_t(day*17+i*57))%72);
      s["bots"].push_back({{"id",b.id},{"name",b.name},{"simulated",true},{"label","Dresseur simulé"},{"personality",b.personality},
        {"guild",b.guild},{"role",b.role},{"level",lv},{"xp",g.bot_xp.count(b.id)?g.bot_xp.at(b.id):0},{"points",pts},
        {"league",pts>=1800?"Légende":pts>=1200?"Diamant":pts>=750?"Or":pts>=400?"Argent":"Bronze"},
        {"collection",18+lv*2+int(i%17)},{"islands",1+lv/6},{"relation",g.bot_relations.count(b.id)?g.bot_relations.at(b.id):0},
        {"x",bx},{"y",by},{"island",int(i%std::max<size_t>(1,g.islands.size()))},{"team_species",team.id},{"team_name",team.name},
        {"want",fmt::format("Cherche {} / {}",kElements[(b.element+3)%10].name,item_name(i%3==0?"fossile":i%3==1?"perle":"minerai"))},
        {"activity",i%4==0?"Explore une île":i%4==1?"Prépare un donjon":i%4==2?"Négocie au marché":"Entraîne son équipe"},
        {"avatar_seed",int(i*37+lv)},{"avatar_color",int(i%12)},{"mood",g.people_mood.count(b.id)?g.people_mood.at(b.id):(i%4==0?"Joyeux":i%4==1?"Concentré":i%4==2?"Pressé":"Calme")},
        {"location",i%4==0?"Marché des échanges":i%4==1?"Habitats":i%4==2?"Place du village":"Donjon"},
        {"dialogue",i%4==0?"Je cherche un dragon titré, fais-moi une belle offre !":i%4==1?"Ton habitat est magnifique, je peux visiter ?":i%4==2?"Je surenchéris si le titre me plaît !":"Je progresse, défie-moi quand tu veux !"},
        {"wishlist_species",catalog()[(i*61+lv)%int(catalog().size())].id},{"wishlist_name",catalog()[(i*61+lv)%int(catalog().size())].name},
        {"reputation",40+int(i%55)+(g.bot_relations.count(b.id)?g.bot_relations.at(b.id):0)},
        {"presence_x",8+double((hash64(uint64_t(now/300+i*101))%84))},{"presence_y",18+double((hash64(uint64_t(now/300+i*57))%62))},
        {"style",std::array<const char*,6>{"Élégant","Sauvage","Royal","Mystique","Artisan","Explorateur"}[i%6]},
        {"goal",std::array<const char*,6>{"Compléter son index","Gagner la ligue","Fonder la plus belle île","Collectionner les titres rares","Vaincre le boss de guilde","Trouver un shiny secret"}[(i+day)%6]},
        {"preference",kElements[b.element].name},{"deck_species",json::array({catalog()[(i*83+lv*7)%int(catalog().size())].id,catalog()[(i*131+lv*11+40)%int(catalog().size())].id,catalog()[(i*197+lv*13+80)%int(catalog().size())].id})},
        {"contribution",120+lv*37+int(hash64(uint64_t(day*13+i*71))%180)},
        {"progress_pct",int((hash64(uint64_t(day*101+i*37))+(g.bot_xp.count(b.id)?g.bot_xp.at(b.id):0))%100)},
        {"xp_next",200+lv*40},{"recent_gain",int(hash64(uint64_t(day*57+i*19))%90)+10},
        {"last_active",std::array<const char*,4>{"à l'instant","il y a 12 min","il y a 1 h","ce matin"}[i%4]},
        {"online",int(hash64(uint64_t(now/600+i*31))%3)!=0},
        {"negotiation_round",g.negotiation_round.count(b.id)?g.negotiation_round.at(b.id):0},
        {"negotiation_status",g.negotiation_status.count(b.id)?g.negotiation_status.at(b.id):std::string("ouvert")}});
    }
    s["bots"].push_back({{"id","toi"},{"name",g.profile+" (toi)"},{"simulated",false},{"label","Toi"},{"personality","dresseur Leaf"},
      {"guild","Guilde Leaf"},{"role","Chef"},{"level",g.player_level},{"points",g.arena_points},{"league",s["arena_league"]},
      {"collection",int(g.discovered.size())},{"islands",int(g.islands.size())},{"x",g.avatar_x},{"y",g.avatar_y}});
    std::sort(s["bots"].begin(),s["bots"].end(),[](const json& a,const json& b){return a.value("points",0)>b.value("points",0);});
  }
  s["guild"]=guild_live_json(now);
  s["trainer_journal"]=g.trainer_journal;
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
    b["log"] = g_battle.log; b["terrain"]=g_battle.terrain; b["weather"]=g_battle.weather; b["combo"]=g_battle.combo; b["cards_used"]=g_battle.cards_used;
    b["front_index"]=g_battle.front_index;
    s["battle"] = b;
  }
  // ---- LeafDragons 3.0 living world snapshot ----
  s["title_catalog"]=json::array(); for(auto& t:title_catalog()) s["title_catalog"].push_back(title_json(t));
  s["decor_catalog"]=json::array();
  for(auto& d:decor_catalog()) s["decor_catalog"].push_back({{"id",d.id},{"name",d.name},{"emoji",d.emoji},{"cost",d.cost},{"function",d.function},{"interior",d.interior},{"enterable",true}});
  s["events"]=json::array();
  for(auto* e:active_events(now)){
    std::string key=event_period_key(*e,now); int stage=g.event_stage.count(key)?g.event_stage.at(key):0;
    int prog=g.event_progress_map.count(key)?g.event_progress_map.at(key):0; int goal=e->goal*(stage+1);
    const Species& ex=catalog()[(int(now/86400)*67+stage*131+std::string(e->id).size()*37)%int(catalog().size())];
    int64_t period=e->days*86400LL;
    s["events"].push_back({{"id",e->id},{"key",key},{"name",e->name},{"desc",e->desc},{"kind",e->kind},{"track",e->track},
      {"stage",stage+1},{"goal",goal},{"progress",std::min(prog,goal)},{"claimed",false},{"ends_in",period-(now%period)},
      {"reward_gold",700+stage*450+g.player_level*60},{"reward_gems",5+stage*3},{"reward_fragments",14+stage*10},
      {"exclusive_species",ex.id},{"exclusive_name",ex.name},{"exclusivity","Exclusif événement"}});
  }
  {
    auto act=active_events(now); const EventInfo* next=&event_catalog()[(now/86400+3)%event_catalog().size()];
    s["next_event"]={{"id",next->id},{"name",next->name},{"desc",next->desc},{"track",next->track}};
    s["world"]={{"weather",std::array<const char*,6>{"Clair","Pluie","Tempête","Brume","Aurore","Neige"}[(now/3600)%6]},
                {"day_phase",(now%86400)<21600?"Nuit":(now%86400)<43200?"Matin":(now%86400)<64800?"Jour":"Soir"},
                {"season",std::array<const char*,4>{"Printemps Leaf","Été des Marées","Automne Fossile","Hiver Astral"}[(now/(86400*14))%4]},
                {"notifications",g.notifications},{"quality_mode",g.quality_mode},{"simulated_world",true}};
  }
  // 11.0 : plus d'archipel — route structurée des 25 îles finies.
  s["route_25"]={{"current",g.current_island},{"total",25},{"finite",true},{"nodes",json::array()}};
  {
    int next_id=-1; for(int id=0;id<kIslandCount;++id) if(!find_island(id)){ next_id=id; break; }
    s["route_25"]["next"]=next_id;
    for(int id=0;id<kIslandCount;++id){
      const IslandInfo& info=island_info(id); bool owned=find_island(id)!=nullptr;
      s["route_25"]["nodes"].push_back({{"island_id",id},{"name",island_name_for(id)},
        {"theme",info.theme},{"theme_name",info.theme_name},{"owned",owned},
        {"current",id==g.current_island},{"next",id==next_id},
        {"required_level",info.required_level},{"cost_gems",owned?0:island_gem_cost(id)},
        {"travel_cost",owned?20+std::abs(id-g.current_island)*10:0},
        {"lock_reason",""},{"buyable_direct",!owned}}); // 37 achat direct, sans ordre ni niveau joueur
    }
  }
  s["interior"]={{"active",g.interior_active},{"item",g.interior_item},{"label",g.interior_label},{"npc",g.interior_npc},
                 {"room",g.interior_room},{"island",g.interior_island},{"uid",g.interior_uid},{"seed",g.interior_seed},{"room_index",g.interior_room_index},
                 {"choices",json::array({"Explorer le hasard","Parler / aider","Mini-jeu / atelier","Chercher un secret"})}};
  s["inventory"]=json::array();
  for(auto& kv:g.inventory) s["inventory"].push_back({{"id",kv.first},{"name",item_name(kv.first)},{"count",kv.second},{"value",item_value(kv.first)}});
  s["market"]=market_offers(now); s["trade_history"]=g.trade_history;
  {
    json analysis={{"roles",json::object()},{"elements",json::object()},{"weaknesses",json::array()},{"advice","Équilibre frappe, mur et soutien."},{"team_power",0}};
    std::vector<Dragon*> sorted; for(auto& d:g.dragons) sorted.push_back(&d);
    std::sort(sorted.begin(),sorted.end(),[](Dragon* a,Dragon* b){return dragon_power(*a)>dragon_power(*b);});
    std::map<std::string,int> roles, elems; int power=0;
    for(size_t i=0;i<std::min<size_t>(3,sorted.size());++i){ auto* sp=find_species(sorted[i]->species); if(sp){ roles[sorted[i]->role=="Auto"?sp->role:sorted[i]->role]++; elems[kElements[sp->element].name]++; power+=dragon_power(*sorted[i]); } }
    analysis["roles"]=roles; analysis["elements"]=elems; analysis["team_power"]=power;
    if(!roles.count("Mur")) analysis["weaknesses"].push_back("Pas de Mur : un boss peut balayer ton équipe.");
    if(!roles.count("Soutien")) analysis["weaknesses"].push_back("Pas de Soutien : soin/bouclier limités.");
    if(elems.size()<3) analysis["weaknesses"].push_back("Éléments peu variés : risque de contre élémentaire.");
    if(analysis["weaknesses"].empty()) analysis["advice"]="Équipe équilibrée : vise les combos et le terrain.";
    s["strategy"]=analysis;
  }
  s["wishlist_species"]=g.wishlist_species;
  s["shop"]=json::array();
  {
    auto add_shop=[&](const std::string& cat,const std::string& id,const std::string& name,const std::string& desc,
                      int price,int gems,int req,int element,int rarity,const std::string& species){
      s["shop"].push_back({{"category",cat},{"id",id},{"name",name},{"desc",desc},{"price",price},{"gems",gems},
        {"required_level",req},{"locked",g.player_level<req},{"element",element},{"rarity",rarity},{"species",species}}); };
    for(int e=0;e<10;++e){ const Species& sp=catalog()[(e*97+41)%int(catalog().size())];
      add_shop("Dragons",fmt::format("egg_{}",e),fmt::format("Œuf {}",kElements[e].name),"Éclot à la nurserie, puis tu choisis son habitat.",300+e*40,0,1+e/2,e,sp.rarity,sp.id); }
    for(int e=0;e<10;++e) add_shop("Habitats",fmt::format("habitat_{}",e),fmt::format("Habitat {}",kElements[e].name),
      g.habitats[e]>0?fmt::format("Niveau {} • capacité {} • revenus collectables",g.habitats[e],habitat_capacity(g.habitats[e])):"Parcelle vivante pour tes dragons de cet élément.",
      g.habitats[e]>0?350*g.habitats[e]:400+e*150,0,1+e,e,2,"");
    for(auto& b:kBuildings){ int lvl=building_level(b.id);
      add_shop("Bâtiments",b.id,b.name,b.desc,lvl>=5?0:b.base_cost*(lvl+1),0,1+lvl,-1,1,""); }
    for(auto& d:decor_catalog()) add_shop("Décor",d.id,d.name,d.function,d.cost,0,1+d.cost/900,-1,1,"");
    add_shop("Agrandir","expand_island","Agrandir mon île","Plus de place pour habitats, bâtiments et décors.",800,0,2,-1,2,"");
    add_shop("Agrandir","buy_island","Nouvelle île","Achetée avec des gemmes gagnées en jeu, puis plaçable/décorable.",0,island_gem_cost(int(g.islands.size())),4,-1,3,"");
    add_shop("Packs","pack_petit","Pack Leaf découverte","Nourriture, orbes et fragments. Aucun argent réel.",0,5,1,-1,2,"");
    add_shop("Packs","pack_moyen","Pack Leaf dresseur","Plus de nourriture, orbes, fragments et cartes.",0,12,3,-1,3,"");
    add_shop("Packs","pack_grand","Pack Leaf légende","Gros pack de ressources du royaume.",0,25,6,-1,4,"");
  }
  s["event_island"]=json::array();
  {
    static const char* bosses[]={"Gardien des Braises","Titan des Marées","Colosse Sylvestre","Veilleur Astral","Roi des Ruines"};
    static const char* tasks[]={"Collecter de l'or","Nourrir tes dragons","Terminer des quêtes","Gagner en ligue","Faire éclore des œufs"};
    for(int i=0;i<5;++i){ const Species& sp=catalog()[(i*173+int(now/86400)*13)%int(catalog().size())];
      int prog=std::min(10,int((g.event_progress+i*2)%11));
      s["event_island"].push_back({{"name",bosses[i]},{"species",sp.id},{"element",sp.element},{"rarity",sp.rarity},
        {"locked",i>0&&g.event_progress<i*2},{"task",tasks[i]},{"progress",prog},{"goal",10},
        {"reward",fmt::format("Objet événement {}/{}",prog,10)}}); }
  }
  // ---- LeafDragons 5.0 : îles thématiques, tours gardiennes, aperçu reproduction ----
  s["themed_islands"]=json::array();
  for(int i=0;i<8;++i){ auto& info=kThemedIslands[i]; bool unlocked=g.themed_unlocked[i]; int lvl=g.themed_level[i];
    int income=themed_income_pct_for(i,std::max(1,lvl)), xp=themed_xp_pct_for(i,std::max(1,lvl));
    s["themed_islands"].push_back({{"id",i},{"name",info.name},{"theme",info.theme},{"theme_name",info.theme_name},
      {"unlocked",unlocked},{"cost",unlocked?themed_upgrade_cost(i,lvl):0},
      {"unlock_cost",0},{"unlock_gems",info.unlock_cost},{"cost_gems",unlocked?0:info.unlock_cost},{"upgrade_cost",unlocked?themed_upgrade_cost(i,lvl):0},
      {"level",lvl},{"max_level",10},{"bonus",income},{"bonus_income_pct",income},{"bonus_xp_pct",xp},
      {"bonus_desc",fmt::format("+{}% revenus des habitats, +{}% XP joueur quand c'est ton île courante",income,xp)},
      {"current",g.current_themed_island==i}}); }
  s["current_themed_island"]=g.current_themed_island;
  s["guardian_towers"]=json::array();
  for(int e=0;e<10;++e){ int lvl=g.tower_level[e]; int did=g.tower_dragon[e];
    const Dragon* gd=did>=0?find_dragon(did):nullptr;
    s["guardian_towers"].push_back({{"element",e},{"element_name",kElements[e].name},{"level",lvl},{"max_level",10},
      {"dragon_id",gd?did:-1},{"dragon_name",gd?gd->name:""},{"cost",tower_upgrade_cost(e,lvl)},
      {"bonus_income_pct",tower_income_pct_value(lvl)},{"bonus_defense",tower_defense_value(lvl)},
      {"bonus_event_pct",tower_event_pct_value(lvl)},
      {"bonus_desc",fmt::format("Avec un gardien {} : +{}% revenus habitat {}, +{} défense du gardien, +{}% récompenses d'événements",
                                 kElements[e].name,tower_income_pct_value(lvl),kElements[e].name,
                                 tower_defense_value(lvl),tower_event_pct_value(lvl))}}); }
  // ---- LeafDragons 6.0 : structures, monde, quotidien, trade, évolutions ----
  s["structure_inventory"]=g.structure_inventory;
  s["structure_catalog"]=json::array();
  for(int e=0;e<10;++e){ std::string item=fmt::format("habitat_{}",e);
    s["structure_catalog"].push_back({{"kind","habitat"},{"item",item},{"label",structure_label("habitat",item)},
      {"cost",structure_cost("habitat",item)},{"element",e},{"owned",g.structure_inventory.count("habitat:"+item)?g.structure_inventory.at("habitat:"+item):0}}); }
  for(auto& b:kBuildings){ std::string item=b.id;
    s["structure_catalog"].push_back({{"kind","building"},{"item",item},{"label",b.name},{"desc",b.desc},
      {"cost",structure_cost("building",item)},{"element",-1},{"owned",g.structure_inventory.count("building:"+item)?g.structure_inventory.at("building:"+item):0}}); }
  for(int e=0;e<10;++e){ std::string item=fmt::format("tower_{}",e);
    s["structure_catalog"].push_back({{"kind","tower"},{"item",item},{"label",structure_label("tower",item)},
      {"cost",structure_cost("tower",item)},{"element",e},{"owned",g.structure_inventory.count("tower:"+item)?g.structure_inventory.at("tower:"+item):0}}); }
  for(auto& d:decor_catalog()){ std::string item=d.id;
    s["structure_catalog"].push_back({{"kind","decor"},{"item",item},{"label",d.name},{"desc",d.function},{"emoji",d.emoji},
      {"cost",d.cost},{"element",-1},{"owned",g.decor_inventory.count(item)?g.decor_inventory.at(item):0}}); }
  {
    struct Zone{const char* id;const char* name;const char* type;int x;int y;const char* services;};
    static const Zone zones[]={
      {"capitale_leaf","Capitale Leaf","ville",50,48,"Marché, guilde, arène, soin gratuit"},
      {"port_marees","Port des Marées","port",18,68,"Bateaux, pêche, échanges"},
      {"foret_sylvaris","Forêt de Sylvaris","forêt",28,28,"Rencontres nature, serre, quêtes"},
      {"desert_soleil","Désert du Soleil","désert",74,24,"Ruines, fossiles, oasis"},
      {"cimes_givre","Cimes de Givre","neige",82,52,"Glacier, observatoire, aurores"},
      {"volcan_braises","Volcan des Braises","volcan",64,76,"Forge, donjon feu, minerais"},
      {"plaine_vents","Plaine des Vents","plaine",42,18,"Courses, vol, tours gardiennes"},
      {"lac_miroir","Lac Miroir","lac",36,78,"Soin, pêche, dragons eau"},
      {"cite_cristal","Cité Cristal","ville",88,82,"Cartes, écussons, laboratoire"},
      {"vallee_brumes","Vallée des Brumes","ombre",12,38,"Sanctuaire, secrets, esprit"},
      {"arene_ancetres","Arène des Ancêtres","arène",56,62,"Ligues, tournois, spectateurs"},
      {"guilde_ciel","Guilde du Ciel","guilde",70,40,"Boss, guerres simulées, missions"}};
    s["world_zones"]=json::array();
    for(auto& z:zones) s["world_zones"].push_back({{"id",z.id},{"name",z.name},{"type",z.type},{"x",z.x},{"y",z.y},
      {"services",z.services},{"current",g.world_zone==z.id},
      {"visited",std::find(g.visited_zones.begin(),g.visited_zones.end(),z.id)!=g.visited_zones.end()}});
    s["world_zone"]=g.world_zone; s["hero_power"]=g.hero_power;
    s["hero_powers"]=json::array({
      {{"id","dash"},{"name","Dash de vent"},{"unlocked",bool(g.hero_power&1)},{"cost_gems",3}},
      {{"id","bouclier"},{"name","Bouclier Leaf"},{"unlocked",bool(g.hero_power&2)},{"cost_gems",5}},
      {{"id","vol"},{"name","Vol du maître"},{"unlocked",bool(g.hero_power&4)},{"cost_gems",10}},
      {{"id","element"},{"name","Aura élémentaire"},{"unlocked",bool(g.hero_power&8)},{"cost_gems",15}}});
    int64_t day=now/86400;
    const BotInfo& visitor=bot_catalog()[size_t(day%int64_t(bot_catalog().size()))];
    const Species& coll=catalog()[size_t((day*131+17)%int64_t(catalog().size()))];
    static const char* weathers[]={"Clair","Pluie douce","Brume dorée","Vent de migration","Aurore","Neige légère"};
    static const char* surprises[]={"Visiteur marchand","Pluie d'étoiles","Dragon migrateur","Marché en fête","Œuf mystère","Alerte de maître"};
    s["daily"]={{"day",day},{"streak",g.daily_streak},{"claimed",g.daily_claimed_day==day},
      {"weather",weathers[day%6]},{"visitor_id",visitor.id},{"visitor_name",visitor.name},
      {"collection_species",coll.id},{"collection_name",coll.name},
      {"surprise",surprises[day%6]},{"market_modifier_pct",int((day*7)%31)-10},
      {"reward_gems",3+std::min(7,g.daily_streak)},{"reward_gold",500+g.player_level*60},
      {"no_punition",true},{"message","Reviens quand tu veux : rien n'est perdu si tu manques un jour."}};
    s["league"]={{"season",int(now/(86400*14))+1},{"ends_in",14*86400-(now%(14*86400))},
      {"points",g.arena_points},{"league",s["arena_league"]},{"simulated_players",int(bot_catalog().size())}};
  }
  {
    json tr={{"active",g.trade_active},{"bot_id",g.trade_bot},{"my_accept",g.trade_my_accept},
             {"bot_accept",g.trade_bot_accept},{"deadline",g.trade_deadline},{"round",g.trade_round},
             {"my_dragons",json::array()},{"bot_dragons",json::array()},
             {"my_items",g.trade_my_items},{"bot_items",g.trade_bot_items},{"my_value",0},{"bot_value",0}};
    int mv=0,bv=0;
    for(int id:g.trade_my_dragons){ Dragon* d=find_dragon(id); if(!d) continue; int v=dragon_trade_value(*d); mv+=v;
      tr["my_dragons"].push_back({{"id",d->id},{"species",d->species},{"name",d->name},{"value",v},
        {"level",d->level},{"stage",d->stage},{"shiny",d->shiny},{"form",d->form}}); }
    for(auto& kv:g.trade_my_items) mv+=item_value(kv.first)*kv.second;
    for(auto& sid:g.trade_bot_species){ const Species* sp=find_species(sid); if(!sp) continue; int v=species_trade_value(sp); bv+=v;
      tr["bot_dragons"].push_back({{"species",sp->id},{"name",sp->name},{"value",v},{"rarity",sp->rarity},
        {"element",sp->element},{"body_plan_name",body_plan_name(sp->body_plan)}}); }
    for(auto& kv:g.trade_bot_items) bv+=item_value(kv.first)*kv.second;
    tr["my_value"]=mv; tr["bot_value"]=bv;
    tr["fairness"]=(!mv&&!bv)?"Vide":(bv>=mv*0.9&&bv<=mv*1.1)?"Équitable":bv>mv?"Avantageux pour toi":"Désavantageux pour toi";
    const BotInfo* bot=find_bot(g.trade_bot); tr["bot_name"]=bot?bot->name:"";
    s["trade_session"]=tr;
  }
  if(full){
    s["evolution_index"]=json::array();
    for(int fam=0;fam<500;++fam){
      json variants=json::array(); int owned=0, discovered=0;
      for(int v=0;v<4;++v){ const Species& sp=catalog()[fam*4+v];
        bool own=owned_species.count(sp.id)>0;
        bool disc=discovered_species.count(sp.id)>0;
        owned+=own?1:0; discovered+=disc?1:0;
        variants.push_back({{"species",sp.id},{"name",sp.name},{"variant",v},{"variant_name",variant_name(v)},
          {"element",sp.element},{"rarity",sp.rarity},{"owned",own},{"discovered",disc},
          {"body_plan_name",body_plan_name(sp.body_plan)},{"egg_motif",egg_motif_name(sp.egg_pattern)}}); }
      const Species& first=catalog()[fam*4];
      s["evolution_index"].push_back({{"family_id",fam},{"family_name",first.family_name},
        {"body_plan",first.body_plan},{"body_plan_name",body_plan_name(first.body_plan)},
        {"owned",owned},{"discovered",discovered},{"variants",variants},
        {"stages",json::array({"Bébé","Jeune","Adulte","Évolution rare","Évolution secrète"})},
        {"branches",json::array({"Sûre","Élémentaire","Rare","Épique","Mutation","Secrète"})},
        {"pity","Bonus après chaque échec, garantie après 5 échecs, dragon jamais perdu"}});
    }
  }
  // ---- LeafDragons 7.0 : ères, royaume, rivaux, musée ----
  s["eras"]=json::array();
  {
    static const char* era_desc[]={"Fossiles, grottes, premiers nids et feu apprivoisé.","Temples, pyramides Leaf, cartes et légendes.","Châteaux, chevaliers dragons, guildes et tournois.","Ateliers, art, inventions et cartes du ciel.","Engrenages, forges, trains et usines de nourriture.","Villes, centres de soin, laboratoires et ligues.","Robots, stations, tours néon et dragons mécaniques.","Étoiles, portails, artefacts et gardiens cosmiques."};
    static const char* era_skin[]={"Pierre et os","Or et marbre","Bois et bannières","Toiles et cuivre","Fer et vapeur","Verre et jardins","Néon et chrome","Cristal et étoiles"};
    for(int i=0;i<8;++i) s["eras"].push_back({{"id",i},{"name",era_names()[i]},{"desc",era_desc[i]},{"skin",era_skin[i]},
      {"unlocked",g.era_unlocked[i]},{"current",g.current_era==i},{"required_level",era_required_level(i)},
      {"unlock_cost",g.era_unlocked[i]?0:era_unlock_cost(i)}});
  }
  s["current_era"]=g.current_era;
  s["artifacts"]=g.artifacts;
  s["museum"]={{"level",g.museum_level},{"donations",g.museum_donations},
    {"artifact_total",[&]{int n=0;for(auto& kv:g.artifacts)n+=kv.second;return n;}()}};
  s["kingdom"]={{"power",kingdom_power()},{"trophies",g.trophies},{"shield_until",g.shield_until},
    {"shield_active",g.shield_until>now},{"raid_wins",g.raid_wins},{"raid_losses",g.raid_losses},
    {"defense_wins",g.defense_wins},{"defense_losses",g.defense_losses},{"scouted",g.scouted_kingdom},
    {"history",g.raid_history},{"buildings",json::array()},
    {"hero",{{"level",g.hero_level},{"talent",g.hero_talent},{"equipment",g.hero_equipment},{"rune",g.hero_rune},
      {"power",g.hero_level*8+g.hero_talent*12+g.hero_equipment*10+g.hero_rune*10}}}};
  for(auto& b:kKingdomBuildings){ int lvl=kingdom_level(b.id);
    s["kingdom"]["buildings"].push_back({{"id",b.id},{"name",b.name},{"desc",b.desc},{"level",lvl},
      {"cost",kingdom_upgrade_cost(b,lvl)},{"power",lvl*b.power},{"next_power",b.power},
      {"era_skin",era_names()[g.current_era]},{"unbounded",true},
      {"tier",building_tier(lvl)},{"tier_name",building_tier_name(lvl)},
      {"visual_scale_pct",82+building_tier(lvl)*17},
      {"visual_height_pct",80+building_tier(lvl)*34}}); }
  s["rival_kingdoms"]=json::array();
  for(size_t i=0;i<bot_catalog().size();++i){ auto& b=bot_catalog()[i]; int lv=bot_level(b,now);
    int era=int((i+lv)%8); int defense=180+lv*55+int(i%7)*35+(g.bot_xp.count(b.id)?g.bot_xp.at(b.id)/4:0);
    s["rival_kingdoms"].push_back({{"bot_id",b.id},{"name",std::string("Royaume de ")+b.name},{"owner",b.name},
      {"simulated",true},{"level",lv},{"era",era},{"era_name",era_names()[era]},{"defense_power",defense},
      {"loot_gold",500+lv*90},{"loot_food",120+lv*25},{"trophies",12+lv},
      {"shield_active",((now/3600+i)%17)==0},{"scouted",g.scouted_kingdom==b.id},
      {"layout_seed",int(i*97+lv)},{"guild",b.guild},{"team_species",catalog()[(i*83+lv*7)%int(catalog().size())].id}}); }
  if(full){
    s["archetype_catalog"]=json::array();
    for(int id=0;id<1000;++id){ auto a=archetype_for_id(id);
      bool owned=false,discovered=false;
      for(int k=0;k<2;++k){ const Species& sp=catalog()[id*2+k];
        owned=owned||owned_species.count(sp.id)>0;
        discovered=discovered||discovered_species.count(sp.id)>0; }
      s["archetype_catalog"].push_back({{"id",a.id},{"name",a.name},{"kind",a.kind},{"kind_name",a.kind_name},
        {"lineage",a.lineage},{"lineage_name",archetype_lineages()[a.lineage]},{"era",a.era},{"era_name",era_names()[a.era]},
        {"body_plan",a.body_plan},{"body_plan_name",body_plan_name(a.body_plan)},{"element",a.element},
        {"talent",a.talent},{"role",a.role},{"habitat",a.habitat},{"accessory",a.accessory},
        {"silhouette",a.silhouette},{"signature",a.signature},{"favorite",a.favorite},
        {"owned",owned},{"discovered",discovered},{"species_count",2}}); }
  }
  s["island14"]=island14_json(); s["idle14"]=idle14_json(now);
  s["village14"]=village14_json(now); s["modes14"]=modes14_json(now); s["modes30"]=modes30_json(now); s["modes31"]=modes31_json(now); s["modes32"]=modes32_json(now); s["legend33"]=legend33_json(now); s["modes34"]=modes34_json(now); s["modes35"]=modes35_json(now); s["modes36"]=modes36_json(now); s["modes37"]=modes37_json(now); s["modes38"]=modes38_json(now); s["modes39"]={{"kingdom_empty",true},{"raid_owned_pets_only",true},{"direction","Castle Clash + Yo-kai Watch + Pokemon"},{"assets","IA originaux anime39"}}; s["modes40"]={{"interactions",g.interact40_count},{"kinds",g.interact40_kinds},{"duel_wins",g.duel40_wins},{"duel_played",g.duel40_played},{"assets","IA originaux anime40"},{"direction","Castle Clash + Yo-kai Watch + Pokemon"}}; s["modes41"]={{"simple",true},{"combat_fixed_view",true},{"raid_chosen_pets_only",true},{"assets","IA originaux anime41"},{"direction","Castle Clash + Yo-kai Watch + Pokemon"}}; s["modes42"]=modes42_json(now); s["modes43"]=modes43_json(now); s["modes44"]=modes44_json(now); s["modes45"]=modes45_json(now); s["modes46"]=modes46_json(now); s["modes47"]=modes47_json(now); s["v48"]=v48_json(now); s["v49"]=v49_json(now); s["v50"]=v50_json(now);
  s["bubble13"]=bubble13_json(now);
  s["kingdom13"]=kingdom13_json(now);
  s["diagnostic"]={{"log",g.diagnostic_log},{"schema",17},
    {"note","Journal diagnostic exportable : erreurs récupérables, aucune donnée personnelle."}};
  s["strategy12"]=strategy12_json(now);
  s["simulation12"]=simulation12_json(now);
  s["trade_board"]=trade_board_json(now); s["village_buildings"]=village_buildings_json();
  s["deck"]=deck_json(); s["egg_shop"]=egg_shop_json(now); s["index_progress"]=index_progress_json();
  s["breed_preview"]=breed_preview_json(g.breed_preview_a,g.breed_preview_b);
  s["breed_suggestions"]=breed_suggestions_json();
  s["breed_history"]=g.breed_history;
  s["nav15"]={{"bottom",json::array({"Menu","Royaume","Œufs (Index)","Combat"})},{"hubs37",true},
    {"bubble_taps_removed",true},{"islands_button_removed",true},
    {"habitats_button_removed",true},{"port_removed",true},{"view_2d_removed",true}};
  s["adventure15"]=adventure15_json();
  s["openworld15"]=openworld15_json(now);
  s["forge15"]=forge15_json();
  s["cards15"]=cards15_json();
  s["breed_catalog15"]=breed_catalog15_json(now);
  s["extras15"]=extras15_json(now);
  s["kingdom16"]=kingdom16_json(now);
  s["raid25"]=raid25_json(now);
  // Last journal lines for the in-game journal screen.
  std::string log_text = g_log_stream.str();
  if (log_text.size() > 4000) log_text = log_text.substr(log_text.size() - 4000);
  s["journal"] = log_text;
  s["save"] = save_json().dump();
  return s;
}

json respond(bool ok, const std::string& msg, int64_t now, bool full) {
  return {{"ok", ok}, {"msg", msg}, {"state", snapshot(now,full)}};
}

int egg_seconds(const Species* s) {
  int base = 45 + s->rarity * 90;
  int nursery = building_level("nurserie");
  return std::max(15, base - nursery * 10);
}

// ---- Reproduction 5.0 : aperçu transparent, mêmes chances au lancement ----
// Résultats déterministes (aucun tirage RNG dans l'aperçu) : espèce des deux
// parents, hybride des éléments, variante de famille, variante rare,
// variante secrète. Poids selon raretés/titres/lien/niveaux des parents,
// pourcentages entiers sommant exactement à 100 (plus grands restes).
struct BreedOutcome { const Species* sp; int percent; };
std::vector<BreedOutcome> breed_outcomes(const Dragon& a, const Dragon& b) {
  const Species* sa = find_species(a.species);
  const Species* sb = find_species(b.species);
  if (!sa || !sb) return {};
  int ea = sa->element, eb = sb->element;
  auto elem_match = [&](const Species& s) {
    return s.element == ea || s.element == eb || s.element2 == ea || s.element2 == eb;
  };
  uint64_t seed = hash64(uint64_t(a.id) * 1000003ULL ^ uint64_t(b.id) * 9176ULL ^
                         uint64_t(sa->seed) * 131ULL ^ uint64_t(sb->seed) * 17ULL);
  std::vector<std::string> used;
  auto pick = [&](const std::vector<const Species*>& pool, uint64_t salt) -> const Species* {
    if (pool.empty()) return nullptr;
    size_t start = size_t(hash64(seed ^ salt) % pool.size());
    for (size_t k = 0; k < pool.size(); ++k) {
      const Species* c = pool[(start + k) % pool.size()];
      if (std::find(used.begin(), used.end(), c->id) == used.end()) { used.push_back(c->id); return c; }
    }
    return nullptr;
  };
  auto pool_if = [&](auto pred) {
    std::vector<const Species*> pool;
    for (auto& s : catalog()) if (pred(s)) pool.push_back(&s);
    return pool;
  };
  std::vector<const Species*> candidates;
  used.push_back(sa->id); candidates.push_back(sa);
  if (sb->id != sa->id) { used.push_back(sb->id); candidates.push_back(sb); }
  else candidates.push_back(pick(pool_if([&](const Species& s){ return s.family_id == sb->family_id && s.variant != sb->variant; }), 11));
  const Species* hybrid = pick(pool_if([&](const Species& s){
      return (s.element == ea && s.element2 == eb) || (s.element == eb && s.element2 == ea); }), 22);
  if (!hybrid) hybrid = pick(pool_if([&](const Species& s){ return elem_match(s) && s.element2 >= 0; }), 23);
  candidates.push_back(hybrid);
  const Species* family = pick(pool_if([&](const Species& s){
      return (s.family_id == sa->family_id || s.family_id == sb->family_id) && (s.variant == 1 || s.variant == 2); }), 33);
  if (!family) family = pick(pool_if([&](const Species& s){ return s.family_id == sa->family_id || s.family_id == sb->family_id; }), 34);
  candidates.push_back(family);
  int avg_rarity = (sa->rarity + sb->rarity) / 2;
  const Species* rare = pick(pool_if([&](const Species& s){
      return s.variant == 2 && elem_match(s) && s.rarity >= std::min(3, avg_rarity + 1); }), 44);
  if (!rare) rare = pick(pool_if([&](const Species& s){ return s.variant == 2 && elem_match(s); }), 45);
  candidates.push_back(rare);
  const Species* secret = pick(pool_if([&](const Species& s){
      return s.variant == 3 && elem_match(s) && s.rarity >= 3; }), 55);
  if (!secret) secret = pick(pool_if([&](const Species& s){ return s.variant == 3 && elem_match(s); }), 56);
  candidates.push_back(secret);
  candidates.erase(std::remove(candidates.begin(), candidates.end(), nullptr), candidates.end());
  // Poids plausibles : parents fréquents, secret rare mais boosté par
  // rareté/titres des parents, hybride boosté par le lien.
  std::vector<double> weights = {30, 24, 20, 12, 9, 5};
  weights.resize(candidates.size(), 5);
  int title_bonus = (titles_power_bonus(titles_for_dragon(a, sa)) +
                     titles_power_bonus(titles_for_dragon(b, sb))) / 2;
  if (weights.size() > 2) weights[2] += (a.bond + b.bond) / 25.0;
  if (weights.size() > 3) weights[3] += (a.level + b.level) / 20.0;
  if (weights.size() > 4) weights[4] += avg_rarity + title_bonus / 12.0;
  if (weights.size() > 5) weights[5] += avg_rarity / 2.0 + title_bonus / 10.0;
  for (auto& w : weights) w = std::max(2.0, w);
  double total_w = 0; for (double w : weights) total_w += w;
  std::vector<int> percents(candidates.size());
  std::vector<double> remainders(candidates.size());
  int assigned = 0;
  for (size_t i = 0; i < candidates.size(); ++i) {
    double exact = weights[i] * 100.0 / total_w;
    percents[i] = std::max(1, int(exact));
    remainders[i] = exact - int(exact);
    assigned += percents[i];
  }
  std::vector<size_t> order(candidates.size());
  for (size_t i = 0; i < order.size(); ++i) order[i] = i;
  std::sort(order.begin(), order.end(), [&](size_t x, size_t y){ return remainders[x] > remainders[y]; });
  for (size_t k = 0; assigned < 100; ++k) { percents[order[k % order.size()]]++; assigned++; }
  for (size_t k = 0; assigned > 100; ++k) {
    size_t i = order[order.size() - 1 - (k % order.size())];
    if (percents[i] > 1) { percents[i]--; assigned--; }
  }
  std::vector<BreedOutcome> out;
  for (size_t i = 0; i < candidates.size(); ++i) out.push_back({candidates[i], percents[i]});
  std::sort(out.begin(), out.end(), [](const BreedOutcome& x, const BreedOutcome& y){ return x.percent > y.percent; });
  return out;
}
json breed_preview_json(int a_id, int b_id) {
  json preview = {{"a", a_id}, {"b", b_id}, {"outcomes", json::array()},
                  {"total_percent", 0}, {"incubation_seconds", 0}, {"xp_reward", 0}};
  const Dragon* a = find_dragon(a_id);
  const Dragon* b = find_dragon(b_id);
  if (!a || !b || a_id == b_id) return preview;
  int total = 0; double incubation = 0, xp = 0;
  for (auto& o : breed_outcomes(*a, *b)) {
    const Species* sp = o.sp;
    total += o.percent;
    incubation += o.percent * egg_seconds(sp) / 100.0;
    xp += o.percent * egg_xp_reward_for(sp) / 100.0;
    preview["outcomes"].push_back({
        {"species", sp->id}, {"name", sp->name}, {"rarity", sp->rarity},
        {"rarity_name", rarity_name(sp->rarity)}, {"element", sp->element}, {"element2", sp->element2},
        {"body_plan", sp->body_plan}, {"body_plan_name", body_plan_name(sp->body_plan)},
        {"family_id", sp->family_id}, {"family_name", sp->family_name},
        {"variant", sp->variant}, {"variant_name", variant_name(sp->variant)},
        {"percent", o.percent}, {"egg_seconds", egg_seconds(sp)},
        {"egg_pattern", sp->egg_pattern}, {"egg_motif", egg_motif_name(sp->egg_pattern)},
        {"xp_reward", egg_xp_reward_for(sp)}});
  }
  preview["compatibility"]=breed_compatibility(*a,*b);
  preview["inherited_traits"]=inherited_trait_chances(*a,*b);
  preview["generation"]=std::max(a->generation,b->generation)+1;
  preview["lineage"]=fmt::format("Génération {} • {} (gén. {}) × {} (gén. {})",
    std::max(a->generation,b->generation)+1,a->name,a->generation,b->name,b->generation);
  preview["total_percent"] = total;  // exactement 100 quand l'aperçu est valide
  preview["incubation_seconds"] = int(incubation + 0.5);
  preview["xp_reward"] = int(xp + 0.5);
  return preview;
}
// Choix pondéré réel : mêmes résultats/pourcentages que l'aperçu affiché.
const Species* breed_weighted_pick(const Dragon& a, const Dragon& b) {
  auto outcomes = breed_outcomes(a, b);
  if (outcomes.empty()) return find_species("feu_0");
  int roll = rng_int(100);
  for (auto& o : outcomes) { if (roll < o.percent) return o.sp; roll -= o.percent; }
  return outcomes.back().sp;
}
std::string breed_outcome(const Dragon& a, const Dragon& b) {
  return breed_weighted_pick(a, b)->id;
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
  std::sort(team.begin(),team.end(),[](Dragon* a,Dragon* b){return a->formation<b->formation;});
  if(mode=="duel40" && team.size()>1) team.resize(1); // 40 vrai 1 VS 1
  for (auto* d : team) g_battle.player.push_back(make_fighter(*d));
  if(mode=="raid"||mode=="defense"){
    // Bâtiments/héros réels mais bornés : le royaume aide sans rendre le combat trivial.
    double buff=1.0+std::min(0.60,kingdom_power()/4000.0);
    for(auto& f:g_battle.player){ f.max_hp=f.hp=int(f.max_hp*buff); f.atk=int(f.atk*buff); f.def=int(f.def*buff);
      if(mode=="defense") f.shield+=kingdom_level("murs")*8+kingdom_level("tours_defense")*6; }
  }
  static const char* terrains[]={"Plaine Leaf","Volcan Feu","Lac Eau","Forêt Nature","Montagne Terre","Cimes Foudre","Banquise Glace","Jardin Lumière","Vallée Ombre","Forge Métal","Sanctuaire Esprit"};
  static const char* weathers[]={"Clair","Pluie","Tempête","Brume","Aurore","Neige"};
  g_battle.terrain=terrains[std::abs(level_index)%11]; g_battle.weather=weathers[std::abs(level_index/3)%6];
  int enemy_level = mode == "aventure" ? 1 + level_index / 2
                    : mode == "boss" || mode=="guilde" ? 8 + g.player_level
                    : mode == "donjon" ? 3 + (level_index%100) * 2 + (level_index/100)
                    : mode == "tournoi" ? 3 + g.tournament_round * 2
                    : mode == "monstre" ? 2 + g.player_level
                    : mode == "raid" || mode=="defense" ? 3 + level_index/3 + g.player_level/2
                    : mode == "duel40" ? (team.empty()?2:team[0]->level+1)
                    : mode == "bot" || mode=="guerre" ? 4 + g.player_level + level_index/4
                                     : 2 + g.arena_points / 60 + rng_int(3);
  int enemy_count = (mode == "boss" || mode=="guilde" || mode=="monstre" || mode=="duel40") ? 1 : 3;
  for (int i = 0; i < enemy_count; ++i) {
    Fighter e = make_enemy(enemy_level + rng_int(2), -1);
    if (mode == "boss" || mode=="guilde") { e.max_hp = e.hp = e.max_hp * 3; e.name = "Gardien " + e.name; }
    if (mode == "monstre") { e.monster=true; e.max_hp=e.hp=e.max_hp*2; e.name="Monstre "+e.name; }
    if (mode == "duel40") { e.max_hp=e.hp=int(e.max_hp*1.35); e.atk=int(e.atk*1.08); }
    if (rng_chance(2)) e.shiny=true;
    g_battle.enemy.push_back(e);
  }
  ++g.battles_played;
  battle_log(fmt::format("Combat {} : à toi de jouer ! Terrain {}, météo {}.", mode,g_battle.terrain,g_battle.weather));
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
    } else if (g_battle.mode == "duel40") {
      g.duel40_wins++; gold += 260; food += 70; xp += 45; g.arena_points += 18;
      if(rng_chance(35)) g.gems += 1;
    } else if (g_battle.mode == "arene") {
      g.arena_points += 30; ++g.arena_wins; gold += 150;
      if (rng_chance(30)) g.gems += 1;
    } else if (g_battle.mode == "boss") {
      gold += 600; g.gems += 3; xp += 80;
    } else if (g_battle.mode == "donjon") {
      int dungeon_idx=std::clamp(g_battle.level_index/100,0,15); int floor=(g_battle.level_index%100)+1; gold += 250+floor*90; xp += 45+floor*8;
      std::string did=fmt::format("donjon{}",dungeon_idx); g.dungeon_best[did]=std::max(g.dungeon_best[did],floor);
      g.dungeons_won++; g.dungeon_run_floor=floor; g.dungeon_run_room++; event_bump("dungeon",now); award_title_to_team("Donjon"); award_title_to_team("Chasseur de boss");
      const Species& ex=catalog()[(dungeon_idx*127+311)%int(catalog().size())];
      add_fragments(&ex,6+floor+(g.dungeon_route==1?8:0)); g.universal_fragments+=2;
      if(g.dungeon_route==0) gold+=300+floor*80;
      if(g.dungeon_route==2||rng_chance(45)){ std::string art=fmt::format("artefact_{}",era_names()[dungeon_idx/2]); g.artifacts[art]++; battle_log("Artefact d'ère récupéré pour le musée !"); }
      if(rng_chance(18)){ Egg e;e.id=g.next_id++;e.species=ex.id;e.shiny=rng_chance(5);e.total=egg_seconds(&ex);e.ready_at=now+e.total;g.eggs.push_back(e); battle_log("Œuf exclusif de donjon récupéré !"); }
    } else if (g_battle.mode == "tournoi") {
      gold += 300+g.tournament_round*120; xp += 50; g.tournament_round++; g.tournament_wins++;
      if(g.tournament_round>=5){ g.tournament_active=false; g.tournament_round=0; g.gems+=15; const Species& ex=catalog()[(int(now/604800)*97+701)%int(catalog().size())]; add_fragments(&ex,25); battle_log("Tournoi gagné ! Fragments du dragon récompense reçus."); }
    } else if (g_battle.mode == "guilde") {
      gold += 500; xp += 70; g.guild_xp+=80; g.guild_boss_hp=std::max(0,g.guild_boss_hp-1200);
      if(g.guild_boss_hp==0){ g.guild_level++; g.guild_boss_hp=5000+g.guild_level*1000; g.gems+=10; battle_log("Boss de guilde vaincu, guilde niveau supérieur !"); }
    } else if (g_battle.mode == "monstre") {
      gold += 350; xp += 55; g.universal_fragments+=3; event_bump("monster",now);
    } else if (g_battle.mode == "bot") {
      gold += 420; xp += 60; g.arena_points += 45; g.bot_xp[g_battle.bot_id]+=80; g.bot_relations[g_battle.bot_id]+=3; add_item(rng_chance(35)?"carte_tempete":"carte_soin");
    } else if (g_battle.mode == "raid") {
      const BotInfo* bot=find_bot(g_battle.bot_id); int lv=bot?bot_level(*bot,now):5;
      gold += 500+lv*90; food += 120+lv*25; xp += 70; int troph=12+lv;
      g.trophies+=troph; g.raid_wins++; g.shield_until=now+4*3600;
      std::string art=fmt::format("artefact_{}",era_names()[(lv)%8]); g.artifacts[art]++;
      if(bot){ g.bot_xp[bot->id]+=40; g.bot_relations[bot->id]+=1;
        g.raid_history.push_back(fmt::format("Raid gagné contre le royaume de {} : +{} trophées, bouclier 4 h (simulé)",bot->name,troph)); }
      if(g.raid_history.size()>30) g.raid_history.erase(g.raid_history.begin());
      battle_log(fmt::format("Royaume visité et vaincu : +{} trophées, artefact, bouclier de paix 4 h",troph));
    } else if (g_battle.mode == "defense") {
      gold += 450+g.defense_wins*60; xp += 65; g.defense_wins++; g.trophies+=10;
      std::string art=fmt::format("artefact_{}",era_names()[g.current_era]); g.artifacts[art]++;
      g.raid_history.push_back("Vague de défense repoussée : murs, tours et héros ont tenu (simulé)");
      if(g.raid_history.size()>30) g.raid_history.erase(g.raid_history.begin());
      battle_log("Défense du royaume réussie : +10 trophées, artefact d'ère");
    } else if (g_battle.mode == "guerre") {
      gold += 650; xp += 85; g.guild_war_points+=120; g.guild_war_wins++; g.guild_xp+=90; event_bump("guild",now); add_item("rune_endurance"); award_title_to_team("Guilde");
    }
    event_bump("battle",now);
    gold=int(int64_t(gold)*deck_multiplier_x100("gold")/100);
    if(deck_multiplier_x100("gems")>=180&&rng_chance(35)) g.gems+=1; // bonus gemmes du deck, borné
    g.gold += gold; g.food += food;
    gain_player_xp(xp);
    for (auto& f : g_battle.player)
      if (auto* d = find_dragon(f.dragon_id)) {
        d->xp += 25;
        while (d->xp >= xp_for_level(d->level) && d->level < 100) {
          d->xp -= xp_for_level(d->level); ++d->level;
        }
      }
    battle_log(fmt::format("Victoire ! +{} or, +{} nourriture, +{} XP", gold, food, xp));
    logger()->info("Combat gagné ({}) +{} or", g_battle.mode, gold);
  } else {
    if(g_battle.mode=="raid"){ g.raid_losses++; g.trophies=std::max(0,g.trophies-5);
      g.raid_history.push_back("Raid repoussé : aucun dragon perdu, reconnaissance à refaire (simulé)");
      if(g.raid_history.size()>30) g.raid_history.erase(g.raid_history.begin()); }
    if(g_battle.mode=="defense"){ g.defense_losses++; g.shield_until=now+2*3600;
      g.raid_history.push_back("Défense percée : bouclier de paix 2 h, rien n'est détruit définitivement (simulé)");
      if(g.raid_history.size()>30) g.raid_history.erase(g.raid_history.begin()); }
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

std::string handle_command_inner33(const std::string& command_json) {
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

    if (op == "collect" || op == "collect_habitat") {
      int64_t total = 0;
      if (op == "collect_habitat") {
        int e = std::clamp(cmd.value("element", 0), 0, 9);
        total = g.habitat_bank[e]; g.habitat_bank[e] = 0;
        if (total <= 0) return respond(false, fmt::format("Habitat {} : aucune bulle d'or pour le moment ({} or/min)", kElements[e].name, habitat_income_min(e)), now).dump();
      } else {
        for (int e = 0; e < 10; ++e) { total += g.habitat_bank[e]; g.habitat_bank[e] = 0; }
        total += 10 + g.player_level * 2;
      }
      g.gold += total;
      quest_bump("collect"); event_bump("collect",now);
      return respond(true, fmt::format("Bulles des habitats collectées : +{} or", total), now).dump();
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
      const Species* sp = find_species(d->species);
      if (!habitat_compatible(sp, e))
        return respond(false, fmt::format("{} ne peut pas vivre dans l'habitat {} (éléments compatibles : {}{})", d->name, kElements[e].name, kElements[sp->element].name, sp->element2>=0?std::string(" + ")+kElements[sp->element2].name:std::string("")), now).dump();
      if (housed_count(e) >= habitat_capacity(g.habitats[e]) && d->habitat != e)
        return respond(false, "Habitat plein : améliore-le ou choisis l'autre élément compatible", now).dump();
      d->habitat = e; d->habitat_slot = std::max(0, housed_count(e) - 1);
      return respond(true, fmt::format("{} vit maintenant dans l'habitat {}", d->name, kElements[e].name), now).dump();
    }
    if (op == "feed" || op == "feed_batch") {
      // 37 voie UNIQUE : nourrir -> niveau du pet -> évolution immédiate
      // dès le seuil (4/8/14/22/32/44/58/75). Jamais niveau joueur/royaume,
      // aucun coût d'évolution en plus. feed_batch = transaction unique,
      // refus AVANT paiement si la nourriture ne suffit pas pour tout.
      Dragon* d = find_dragon(cmd.value("dragon_id", -1));
      if (!d) return respond(false, "Dragon introuvable", now).dump();
      int count = op == "feed" ? 1 : std::clamp(cmd.value("count", 1), 1, 200);
      if (cmd.contains("until_stage") && (cmd["until_stage"].is_boolean() ? cmd["until_stage"].get<bool>() : cmd["until_stage"].get<int>() > 0)) {
        // Nombre exact de repas pour atteindre le prochain seuil.
        if (d->stage >= 8) return respond(false, d->name + " est déjà transcendant", now).dump();
        int need = kEvoNeed37[std::clamp(d->stage,0,7)];
        int lvl = d->level, xp = d->xp; count = 0;
        while (lvl < need && count < 5000) { xp += 30; ++count; // 43 plafond sûr > besoin réel
          while (xp >= xp_for_level(lvl) && lvl < 100) { xp -= xp_for_level(lvl); ++lvl; } }
        if (count == 0) count = 1; // seuil déjà atteint (ancienne save) : 1 repas déclenche
      }
      // Coût total exact (le coût par repas monte avec le niveau).
      int64_t total_cost = 0; { int lvl = d->level, xp = d->xp;
        for (int i = 0; i < count; ++i) { total_cost += 10 + lvl * 8; xp += 30;
          while (xp >= xp_for_level(lvl) && lvl < 100) { xp -= xp_for_level(lvl); ++lvl; } } }
      if (g.food < total_cost)
        return respond(false, fmt::format("Il faut {} nourriture pour {} repas (tu as {}) — rien payé",
            total_cost, count, g.food), now).dump();
      g.food -= total_cost;
      int old_level = d->level, old_stage = d->stage;
      d->xp += 30 * count;
      while (d->xp >= xp_for_level(d->level) && d->level < 100) {
        d->xp -= xp_for_level(d->level); ++d->level;
      }
      int evolved = apply_feed_evolution37(*d);
      quest_bump("feed", count);
      gain_player_xp(4 * count);
      std::string msg;
      if (evolved > 0)
        msg = fmt::format("🌿 ÉVOLUTION ! {} niveau {} devient {} (forme {}/9) en mangeant — aucun coût en plus",
            d->name, d->level, kStageNames37[std::min(9,d->stage+1)], d->stage+1);
      else if (d->level > old_level)
        msg = fmt::format("{} passe niveau {} ! Prochaine évolution au niveau {} (continue de le nourrir)",
            d->name, d->level, evo_next_level37(*d));
      else
        msg = fmt::format("{} mange avec appétit (+{} XP, niveau {}, évolution au niveau {})",
            d->name, 30*count, d->level, evo_next_level37(*d));
      (void)old_stage;
      return respond(true, msg, now).dump();
    }
    if (op == "evolve") {
      // 37 compatibilité : même voie unique, gratuite si le seuil est atteint
      // (normalement déjà déclenchée par le repas qui a franchi le seuil).
      Dragon* d = find_dragon(cmd.value("dragon_id", -1));
      if (!d) return respond(false, "Dragon introuvable", now).dump();
      if (d->stage >= 8) return respond(false, "Forme transcendante finale déjà révélée", now).dump();
      int need = kEvoNeed37[std::clamp(d->stage,0,7)];
      if (d->level < need)
        return respond(false, fmt::format("Nourris {} jusqu'au niveau {} : il évoluera tout seul en mangeant (actuel {})",
            d->name, need, d->level), now).dump();
      int n = apply_feed_evolution37(*d);
      gain_player_xp(25 + d->stage * 5);
      return respond(true, fmt::format("🌿 ÉVOLUTION ! {} devient {} (forme {}/9), par la nourriture",
          d->name, kStageNames37[std::min(9,d->stage+1)], d->stage+1), now).dump();
      (void)n;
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
      if(d->locked||d->deck_slot>=0) return respond(false,"Pet verrouille ou equipe dans le deck",now).dump();
      int gain = 50 + dragon_power(*d);
      std::string name = d->name;
      clear_tower_assignment(id);
      g.dragons.erase(std::remove_if(g.dragons.begin(), g.dragons.end(),
                                     [&](const Dragon& x) { return x.id == id; }), g.dragons.end());
      g.gold += gain;
      return respond(true, fmt::format("{} repart en liberté : +{} or", name, gain), now).dump();
    }
    if (op == "breed_preview") {
      Dragon* a = find_dragon(cmd.value("a", -1));
      Dragon* b = find_dragon(cmd.value("b", -1));
      if (!a || !b || a->id == b->id) return respond(false, "Choisis deux dragons différents pour l'aperçu", now).dump();
      // Aperçu seulement : aucune ressource consommée, aucune reproduction lancée.
      g.breed_preview_a = a->id; g.breed_preview_b = b->id;
      return respond(true, fmt::format("Aperçu reproduction {} + {} : chances affichées, total 100%", a->name, b->name), now).dump();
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
      g.breed_preview_a = a->id; g.breed_preview_b = b->id;
      // Même logique pondérée que breed_preview : espèce tirée selon les %.
      const Species* chosen = breed_weighted_pick(*a, *b);
      g.breed_species = chosen->id; g.breed_xp_reward = egg_xp_reward_for(chosen);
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
      // Espèce choisie au breed_start selon l'aperçu ; anciennes sauvegardes
      // en cours (schéma <=6) : tirage pondéré de secours, rien n'est perdu.
      std::string species = !g.breed_species.empty() && find_species(g.breed_species)
          ? g.breed_species : (a && b) ? breed_outcome(*a, *b) : "feu_0";
      const Species* sp = find_species(species);
      Egg e; e.id = g.next_id++; e.species = species;
      e.xp_reward = g.breed_xp_reward > 0 ? g.breed_xp_reward : egg_xp_reward_for(sp);
      e.shiny=rng_chance(event_type_for_day(now)==5?8:2); e.form=sp->exclusive&&rng_chance(25)?1+rng_int(3):0;
      e.total = egg_seconds(sp); e.ready_at = now + e.total;
      if(a&&b){
        e.parent_a=a->id; e.parent_b=b->id;
        e.generation=std::max(a->generation,b->generation)+1;
        for(auto& t:inherited_trait_chances(*a,*b))
          if(rng_chance(t.value("chance_pct",0))) e.inherited_traits.push_back(t.value("trait",std::string("")));
        if(e.inherited_traits.size()>4) e.inherited_traits.resize(4);
        g.breed_history.push_back(fmt::format("Œuf {} génération {} : {} × {} (traits : {})",
          sp->name,e.generation,a->name,b->name,
          e.inherited_traits.empty()?"aucun":e.inherited_traits[0]));
        if(g.breed_history.size()>40) g.breed_history.erase(g.breed_history.begin(),g.breed_history.end()-40);
      }
      g.eggs.push_back(e);
      g.breed_a = g.breed_b = -1; g.breed_species = ""; g.breed_xp_reward = 0;
      gain_player_xp(15);
      return respond(true, fmt::format("Un œuf {} ({}, variante {}, motif {}) arrive à la nurserie ! Éclosion : +{} XP joueur",
                                        kElements[sp->element].name, rarity_name(sp->rarity),
                                        variant_name(sp->variant), egg_motif_name(sp->egg_pattern), e.xp_reward), now).dump();
    }
    if (op == "egg_hatch" || op == "hatch_place") {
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
      int want_habitat = cmd.value("element", -2);
      if (want_habitat >= 0) {
        want_habitat = std::clamp(want_habitat, 0, 9);
        if (!habitat_compatible(sp, want_habitat))
          return respond(false, fmt::format("Habitat {} incompatible avec ce bébé {} : choisis {}{}", kElements[want_habitat].name, kElements[sp->element].name, kElements[sp->element].name, sp->element2>=0?std::string(" ou ")+kElements[sp->element2].name:std::string("")), now).dump();
        if (g.habitats[want_habitat] <= 0)
          return respond(false, fmt::format("Habitat {} non construit : construis-le ou laisse le bébé en réserve", kElements[want_habitat].name), now).dump();
        if (housed_count(want_habitat) >= habitat_capacity(g.habitats[want_habitat]))
          return respond(false, fmt::format("Habitat {} plein ({}/{}) : améliore-le avant l'éclosion", kElements[want_habitat].name, housed_count(want_habitat), habitat_capacity(g.habitats[want_habitat])), now).dump();
      }
      int hatch_xp = 20 + (it->xp_reward > 0 ? it->xp_reward : egg_xp_reward_for(sp));
      Dragon d; d.id = g.next_id++; d.species = it->species; d.name = sp->name; d.shiny=it->shiny; d.form=it->form;
      d.size_tier=it->size_tier; if(it->secret) award_title(d,"Secret");
      d.parent_a=it->parent_a; d.parent_b=it->parent_b;
      d.generation=it->generation; d.inherited_traits=it->inherited_traits;
      discover_species(d.species); event_bump("hatch",now);
      if (want_habitat >= 0) { d.habitat = want_habitat; d.habitat_slot = housed_count(want_habitat); }
      else if (want_habitat == -2 && g.habitats[sp->element] > 0 && housed_count(sp->element) < habitat_capacity(g.habitats[sp->element]))
        d.habitat = sp->element;
      g.eggs.erase(it);
      g.dragons.push_back(d);
      ++g.hatched;
      quest_bump("hatch");
      gain_player_xp(hatch_xp);
      logger()->info("Éclosion : {} ({})", sp->name, rarity_name(sp->rarity));
      return respond(true, fmt::format("Éclosion ! {} ({}, {}, variante {}) rejoint ton royaume{} : +{} XP joueur",
                                        sp->name, rarity_name(sp->rarity), body_plan_name(sp->body_plan),
                                        variant_name(sp->variant),
                                        d.habitat>=0?fmt::format(" et vit dans l'habitat {}", kElements[d.habitat].name):std::string(" (réserve : place-le dans un habitat)"),
                                        effective_player_xp(hatch_xp)), now).dump();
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
    if (op == "pet_interact40") { // 40 menu vivant : caresser/jouer/appeler
      Dragon* d=find_dragon(cmd.value("dragon_id",-1));
      std::string kind=cmd.value("kind",std::string("caresse"));
      if(!d) return respond(false,"Pet introuvable — aucune interaction appliquée",now).dump();
      if(kind!="caresse"&&kind!="jouer"&&kind!="appeler"&&kind!="danser")
        return respond(false,"Interaction inconnue — aucun effet",now).dump();
      int gain=kind=="jouer"?3:kind=="danser"?2:1;
      d->bond=std::min(100,d->bond+gain); d->xp+=kind=="jouer"?4:2;
      g.interact40_count++; g.interact40_kinds[kind]++;
      std::string cry=kind=="appeler"?"répond par un petit cri joyeux !":kind=="jouer"?"saute partout avec sa balle !":kind=="danser"?"tourne et danse avec des étoiles !":"ferme les yeux, tout content !";
      return respond(true,fmt::format("{} {} Lien {}/100 • interactions {}",d->name,cry,d->bond,g.interact40_count),now).dump();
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
      if(mode=="duel40") g.duel40_played++;
      start_battle(mode, level_index, team);
      return respond(true, "Combat commencé !", now).dump();
    }
    if (op == "battle_switch") {
      // 36.0 : changer le pet de front (1 fois par tour, sans consommer le tour).
      if (!g_battle.active || g_battle.finished) return respond(false, "Aucun combat en cours", now).dump();
      int idx=cmd.value("switch_index",cmd.value("switch_to",cmd.value("index",-1)));
      if(idx<0||idx>=int(g_battle.player.size())||!g_battle.player[idx].alive())
        return respond(false,"Switch impossible : pet introuvable ou K.O. — front inchangé",now).dump();
      if(g_battle.last_switch_turn==g_battle.turn)
        return respond(false,"Switch déjà utilisé ce tour — front inchangé",now).dump();
      g_battle.front_index=idx; g_battle.last_switch_turn=g_battle.turn;
      battle_log(fmt::format("{} passe en front !",g_battle.player[idx].name));
      return respond(true,fmt::format("{} en front : il utilisera la compétence choisie et sera ciblé en priorité",
        g_battle.player[idx].name),now).dump();
    }
    if (op == "battle_action") {
      // 36.0 : chaque pet vivant des deux camps agit, ordre de vitesse.
      // Payload compatible : {skill} ; nouveau : {target_index, switch_index}.
      if (!g_battle.active || g_battle.finished) return respond(false, "Aucun combat en cours", now).dump();
      int skill_idx = std::clamp(cmd.value("skill", 0), 0, 3);
      int target_index = cmd.value("target_index", -1);
      int switch_index = cmd.value("switch_index", cmd.value("switch_to", -1));
      if(switch_index>=0){
        if(switch_index>=int(g_battle.player.size())||!g_battle.player[switch_index].alive())
          return respond(false,"Switch impossible : pet introuvable ou K.O. — tour non consommé",now).dump();
        g_battle.front_index=switch_index;
      }
      if(g_battle.front_index<0||g_battle.front_index>=int(g_battle.player.size())||
         !g_battle.player[g_battle.front_index].alive()){
        g_battle.front_index=0;
        for(size_t i=0;i<g_battle.player.size();++i)
          if(g_battle.player[i].alive()){ g_battle.front_index=int(i); break; }
      }
      Fighter* hero = first_alive(g_battle.player);
      Fighter* foe = first_alive(g_battle.enemy);
      if (!hero || !foe) { finish_battle_if_done(now); return respond(true, "", now).dump(); }
      Fighter& front=g_battle.player[g_battle.front_index];
      int skill_cost=skill_idx==3?2:skill_idx==0?0:1;
      // Refus avant tout effet : cooldown/énergie du front (tick du tour inclus).
      int eff_cd=std::max(0,front.cooldowns[skill_idx]-1);
      if(eff_cd>0) return respond(false,fmt::format(
        "Compétence « {} » en recharge encore {} tour(s) pour {} — tour non consommé",
        skills()[front.element][skill_idx].name,eff_cd,front.name),now).dump();
      if(std::min(5,front.energy+1)<skill_cost) return respond(false,fmt::format(
        "Énergie insuffisante : {}/{} (attaque de base gratuite) — tour non consommé",
        std::min(5,front.energy+1),skill_cost),now).dump();
      ++g_battle.turn;
      for(auto& f:g_battle.player) for(int& c:f.cooldowns) c=std::max(0,c-1);
      for(auto& f:g_battle.enemy) for(int& c:f.cooldowns) c=std::max(0,c-1);
      auto weakest=[&](std::vector<Fighter>& team)->Fighter*{
        Fighter* best=nullptr;
        for(auto& f:team) if(f.alive()&&(!best||
          f.hp*1.0/std::max(1,f.max_hp)<best->hp*1.0/std::max(1,best->max_hp))) best=&f;
        return best; };
      struct Actor{bool player;int idx;int spd;};
      std::vector<Actor> order;
      for(size_t i=0;i<g_battle.player.size();++i)
        if(g_battle.player[i].alive()) order.push_back({true,int(i),g_battle.player[i].spd});
      for(size_t i=0;i<g_battle.enemy.size();++i)
        if(g_battle.enemy[i].alive()) order.push_back({false,int(i),g_battle.enemy[i].spd});
      std::sort(order.begin(),order.end(),[](const Actor& a,const Actor& b){
        if(a.spd!=b.spd) return a.spd>b.spd;
        if(a.player!=b.player) return a.player;
        return a.idx<b.idx; });
      for(auto actor:order){
        if(!team_alive(g_battle.player)||!team_alive(g_battle.enemy)) break;
        Fighter& f=actor.player?g_battle.player[actor.idx]:g_battle.enemy[actor.idx];
        if(!f.alive()) continue;
        f.energy=std::min(5,f.energy+1);
        fighter_upkeep(f);
        if(!f.alive()) continue;
        if(f.stun_turns>0){ --f.stun_turns;
          battle_log(f.name+" est étourdi et perd son action !"); continue; }
        int idx=0;
        if(actor.player&&actor.idx==g_battle.front_index) idx=skill_idx;
        else if(actor.player){
          // Alliés : soin si un allié est bas et compétence prête, sinon base.
          Fighter* low=weakest(g_battle.player);
          const Skill& s2=skills()[f.element][2];
          if(low&&low->hp*2<low->max_hp&&(s2.kind==1||s2.kind==2)&&
             f.cooldowns[2]==0&&f.energy>=1) idx=2;
          else idx=0;
        } else {
          int want=f.hp*2<f.max_hp&&rng_chance(55)?2:rng_chance(45)?1:rng_chance(35)?3:0;
          int cost=want==3?2:want==0?0:1;
          idx=(f.cooldowns[want]==0&&f.energy>=cost)?want:0;
        }
        int cost=idx==3?2:idx==0?0:1;
        if(f.cooldowns[idx]>0||f.energy<cost){ idx=0; cost=0; }
        f.energy-=cost;
        f.cooldowns[idx]=idx==3?3:idx==0?0:2;
        const Skill& skill=skills()[f.element][idx];
        if(skill.kind==1||skill.kind==2){
          std::vector<Fighter>& team=actor.player?g_battle.player:g_battle.enemy;
          Fighter* target=nullptr;
          if(actor.player&&actor.idx==g_battle.front_index&&target_index>=0&&
             target_index<int(team.size())&&team[target_index].alive())
            target=&team[target_index];
          if(!target) target=weakest(team);
          if(target) apply_hit(f,*target,skill);
        } else {
          std::vector<Fighter>& foes=actor.player?g_battle.enemy:g_battle.player;
          Fighter* target=nullptr;
          if(actor.player&&actor.idx==g_battle.front_index&&target_index>=0&&
             target_index<int(foes.size())&&foes[target_index].alive())
            target=&foes[target_index]; // cible choisie par le joueur
          if(!target&&!actor.player&&g_battle.front_index>=0&&
             g_battle.front_index<int(foes.size())&&foes[g_battle.front_index].alive()&&
             rng_chance(65))
            target=&foes[g_battle.front_index]; // front ciblé en priorité
          if(!target) target=weakest(foes); // défaut intelligent : plus faible
          if(target){
            apply_hit(f,*target,skill);
            if(actor.player){ g_battle.combo++;
              if(g_battle.combo>=3){ g_battle.combo=0;
                f.energy=std::min(5,f.energy+1);
                battle_log("Combo x3 : +1 énergie tactique !"); } }
          }
        }
      }
      finish_battle_if_done(now);
      return respond(true, g_battle.finished ? (g_battle.won ? "Victoire !" : "Défaite") : "", now).dump();
    }
    if (op == "battle_flee") {
      g_battle.active = false;
      return respond(true, "Tu fuis le combat", now).dump();
    }

    if(op=="island_unlock"||op=="island_travel"||op=="island_upgrade"){
      int id=cmd.value("island_id",-1);
      if(id<0||id>7) return respond(false,"Île thématique introuvable",now).dump();
      auto& info=kThemedIslands[id];
      if(op=="island_unlock"){
        if(g.themed_unlocked[id]) return respond(false,fmt::format("{} déjà débloquée",info.name),now).dump();
        if(!cmd.value("confirm",false)) return respond(false,fmt::format("Confirme l'achat de {} pour {} gemmes gagnées en jeu",info.name,info.unlock_cost),now).dump();
        if(g.gems<info.unlock_cost) return respond(false,fmt::format("Il faut {} gemmes pour acheter {} (quêtes, événements, conversion or)",info.unlock_cost,info.name),now).dump();
        g.gems-=info.unlock_cost; g.themed_unlocked[id]=true; g.themed_level[id]=std::max(1,g.themed_level[id]);
        gain_player_xp(40);
        return respond(true,fmt::format("{} débloquée ! Voyage dessus pour +{}% revenus habitats, +{}% XP joueur",
                                        info.name,themed_income_pct_for(id,g.themed_level[id]),themed_xp_pct_for(id,g.themed_level[id])),now).dump();
      }
      if(!g.themed_unlocked[id]) return respond(false,fmt::format("{} verrouillée : achète-la pour {} gemmes",info.name,info.unlock_cost),now).dump();
      if(op=="island_travel"){
        g.current_themed_island=id;
        return respond(true,fmt::format("Tu voyages sur {} (niveau {}) : +{}% revenus habitats, +{}% XP joueur",
                                        info.name,g.themed_level[id],current_themed_income_pct(),current_themed_xp_pct()),now).dump();
      }
      if(g.themed_level[id]>=10) return respond(false,fmt::format("{} au niveau maximum",info.name),now).dump();
      int cost=themed_upgrade_cost(id,g.themed_level[id]);
      if(g.gold<cost) return respond(false,fmt::format("Il faut {} or pour améliorer {}",cost,info.name),now).dump();
      g.gold-=cost; g.themed_level[id]++; gain_player_xp(30);
      return respond(true,fmt::format("{} niveau {} : bonus +{}% revenus, +{}% XP quand c'est ton île courante",
                                      info.name,g.themed_level[id],themed_income_pct_for(id,g.themed_level[id]),themed_xp_pct_for(id,g.themed_level[id])),now).dump();
    }
    if(op=="tower_assign"||op=="tower_unassign"||op=="tower_upgrade"){
      int element=cmd.value("element",-1);
      if(element<0||element>9) return respond(false,"Tour gardienne introuvable (élément 0 à 9)",now).dump();
      if(op=="tower_unassign"){
        if(g.tower_dragon[element]<0) return respond(false,fmt::format("Tour {} : aucun gardien assigné",kElements[element].name),now).dump();
        Dragon* old=find_dragon(g.tower_dragon[element]); std::string name=old?old->name:"Le gardien";
        g.tower_dragon[element]=-1;
        return respond(true,fmt::format("{} quitte la tour gardienne {}",name,kElements[element].name),now).dump();
      }
      if(op=="tower_upgrade"){
        if(g.tower_level[element]>=10) return respond(false,fmt::format("Tour {} au niveau maximum",kElements[element].name),now).dump();
        int cost=tower_upgrade_cost(element,g.tower_level[element]);
        if(g.gold<cost) return respond(false,fmt::format("Il faut {} or pour améliorer la tour {}",cost,kElements[element].name),now).dump();
        g.gold-=cost; g.tower_level[element]++; gain_player_xp(25);
        return respond(true,fmt::format("Tour gardienne {} niveau {} : +{}% revenus habitat, +{} défense, +{}% événements (avec gardien)",
                                        kElements[element].name,g.tower_level[element],tower_income_pct_value(g.tower_level[element]),
                                        tower_defense_value(g.tower_level[element]),tower_event_pct_value(g.tower_level[element])),now).dump();
      }
      Dragon* d=find_dragon(cmd.value("dragon_id",-1));
      if(!d) return respond(false,"Dragon introuvable",now).dump();
      const Species* sp=find_species(d->species);
      if(!habitat_compatible(sp,element))
        return respond(false,fmt::format("{} ne peut pas garder la tour {} (éléments compatibles : {}{})",d->name,kElements[element].name,
                                         kElements[sp->element].name,sp->element2>=0?std::string(" + ")+kElements[sp->element2].name:std::string("")),now).dump();
      clear_tower_assignment(d->id);  // un dragon = une seule tour
      g.tower_dragon[element]=d->id;
      return respond(true,fmt::format("{} garde la tour {} (niveau {}) : +{}% revenus habitat {}, +{} défense, +{}% événements",
                                      d->name,kElements[element].name,g.tower_level[element],
                                      tower_income_pct_value(g.tower_level[element]),kElements[element].name,
                                      tower_defense_value(g.tower_level[element]),tower_event_pct_value(g.tower_level[element])),now).dump();
    }
    if(op=="buy_island"){
      ensure_islands();
      int id=cmd.value("island_id",-1);
      if(id<0||id>=kIslandCount) return respond(false,"Il y a exactement 25 îles finies : aucune île au-delà",now).dump();
      if(find_island(id)) return respond(false,"Île déjà possédée",now).dump();
      const IslandInfo& info=island_info(id); // 37 achat direct : ni ordre, ni niveau joueur
      int cost=island_gem_cost(id);
      if(!cmd.value("confirm",false)) return respond(false,fmt::format("Confirme l'achat de {} pour {} gemmes gagnées en jeu",info.name,cost),now).dump();
      if(g.gems<cost) return respond(false,fmt::format("Il faut {} gemmes pour cette île (quêtes, événements, conversion or)",cost),now).dump();
      g.gems-=cost; Island isl; isl.id=id; isl.theme=info.theme; isl.level=1; isl.name=info.name;
      g.islands.push_back(isl); g.current_island=id; gain_player_xp(60); g.islands_direct37++;
      return respond(true,fmt::format("{} achetée directement ({}/25) ! Ses pets errants t'attendent, placement libre",isl.name,int(g.islands.size())),now).dump();
    }
    if(op=="select_island"){ int id=cmd.value("island_id",0); if(!find_island(id)) return respond(false,"Achète d'abord cette île",now).dump(); g.current_island=id; g.avatar_x=50;g.avatar_y=55; return respond(true,"Île sélectionnée",now).dump(); }
    if(op=="expand_island"){ Island* isl=find_island(cmd.value("island_id",g.current_island)); if(!isl) return respond(false,"Île introuvable",now).dump(); if(isl->level>=10) return respond(false,"Île au maximum",now).dump(); int cost=800*isl->level+isl->id*250; if(g.gold<cost) return respond(false,fmt::format("Il faut {} or",cost),now).dump(); g.gold-=cost; isl->level++; gain_player_xp(35); return respond(true,fmt::format("{} agrandie niveau {}",isl->name,isl->level),now).dump(); }
    if(op=="rename_island"){ Island* isl=find_island(cmd.value("island_id",g.current_island)); std::string name=cmd.value("name",std::string("")); if(!isl||name.empty()||name.size()>32) return respond(false,"Nom invalide",now).dump(); isl->name=name; return respond(true,"Île renommée : "+name,now).dump(); }
    if(op=="buy_decor"){
      std::string decor=cmd.value("decor",std::string("arbre"));
      const DecorInfo* info=find_decor(decor); if(!info) return respond(false,"Décor inconnu",now).dump();
      if(g.gold<info->cost) return respond(false,fmt::format("Il faut {} or",info->cost),now).dump();
      g.gold-=info->cost; g.decor_inventory[decor]++; event_bump("collect",now);
      Island* isl=find_island(g.current_island);
      if(isl){ auto spot=find_free_spot(*isl,500,520);
        Placement pl; pl.uid=g.next_id++; pl.kind="decor"; pl.item=decor; pl.label=info->name;
        pl.fx=spot.first; pl.fy=spot.second; normalize_placement_free(pl);
        isl->placements.push_back(pl); g.decor_inventory[decor]--;
        return respond(true,fmt::format("{} acheté et placé librement : {} (touche-le pour entrer, déplace-le où tu veux)",info->name,info->function),now).dump(); }
      return respond(true,"Décor acheté, rangé dans ton inventaire",now).dump();
    }
    if(op=="buy_structure"){
      std::string kind=cmd.value("kind",std::string("decor")), item=cmd.value("item",std::string("arbre"));
      bool valid=(kind=="habitat"||kind=="tower") ? (item.size()>2&&item.back()>='0'&&item.back()<='9')
        : kind=="building" ? building_level(item.c_str())>=0 && std::any_of(kBuildings.begin(),kBuildings.end(),[&](const Building& b){return item==b.id;})
        : kind=="decor" ? find_decor(item)!=nullptr : false;
      if(!valid) return respond(false,"Structure inconnue",now).dump();
      int cost=structure_cost(kind,item);
      if(g.gold<cost) return respond(false,fmt::format("Il faut {} or pour {}",cost,structure_label(kind,item)),now).dump();
      g.gold-=cost;
      if(kind=="decor") g.decor_inventory[item]++; else g.structure_inventory[kind+":"+item]++;
      return respond(true,fmt::format("{} acheté : choisis une île et un endroit libre pour le placer",structure_label(kind,item)),now).dump();
    }
    if(op=="place_item"||op=="move_item"||op=="place_structure"||op=="move_structure"||op=="rotate_structure"){
      Island* isl=find_island(cmd.value("island_id",g.current_island)); if(!isl) return respond(false,"Île introuvable",now).dump();
      int uid=cmd.value("uid",-1);
      if(op=="rotate_structure"){
        for(auto& pl:isl->placements) if(pl.uid==uid){ pl.rot=(pl.rot+1)%4;
          return respond(true,fmt::format("{} tourné (orientation {})",pl.label,pl.rot),now).dump(); }
        return respond(false,"Élément introuvable",now).dump();
      }
      // 10.0 : coordonnées libres fx/fy 0..1000. Anciens payloads x/y de
      // grille acceptés et convertis (migration sans perte).
      double fx=cmd.value("fx",-1.0), fy=cmd.value("fy",-1.0);
      if(fx<0||fy<0){ int x=std::clamp(cmd.value("x",0),0,11), y=std::clamp(cmd.value("y",0),0,7);
        fx=(x+0.5)*1000.0/12.0; fy=(y+0.5)*1000.0/8.0; }
      if(fx<20||fx>980||fy<25||fy>975)
        return respond(false,"Hors de l'île : choisis un endroit sur la terre",now).dump();
      if(!free_spot_ok(*isl,fx,fy,uid))
        return respond(false,"Trop près d'un autre habitat/bâtiment : éloigne-le un peu (placement libre, sans quadrillage)",now).dump();
      if(op=="move_item"||op=="move_structure"){
        for(auto& pl:isl->placements) if(pl.uid==uid){
          pl.fx=fx; pl.fy=fy; normalize_placement_free(pl);
          if(cmd.contains("rot")) pl.rot=std::clamp(cmd.value("rot",0),0,3);
          return respond(true,fmt::format("{} déplacé librement sur {}",pl.label,isl->name),now).dump(); }
        return respond(false,"Élément introuvable",now).dump();
      }
      std::string kind=cmd.value("kind",std::string("decor")), item=cmd.value("item",std::string("arbre"));
      if(kind=="decor"){ if(g.decor_inventory[item]<=0) return respond(false,"Aucun décor de ce type en inventaire",now).dump(); g.decor_inventory[item]--; }
      else { std::string key=kind+":"+item;
        if(g.structure_inventory[key]<=0) return respond(false,fmt::format("Achète d'abord {} dans Structures",structure_label(kind,item)),now).dump();
        g.structure_inventory[key]--; }
      std::string label=structure_label(kind,item);
      Placement pl; pl.uid=g.next_id++; pl.kind=kind; pl.item=item; pl.label=label;
      pl.fx=fx; pl.fy=fy; pl.rot=std::clamp(cmd.value("rot",0),0,3); normalize_placement_free(pl);
      isl->placements.push_back(pl);
      if(kind=="habitat"){ int e=std::clamp(item.back()-'0',0,9); if(g.habitats[e]<=0) g.habitats[e]=1; }
      if(kind=="building"&&building_level(item.c_str())<=0) g.buildings[item]=1;
      return respond(true,fmt::format("{} placé librement sur {}",label,isl->name),now).dump();
    }
    if(op=="store_item"||op=="store_structure"||op=="sell_structure"){
      Island* isl=find_island(cmd.value("island_id",g.current_island)); int uid=cmd.value("uid",-1);
      if(!isl) return respond(false,"Île introuvable",now).dump();
      for(size_t i=0;i<isl->placements.size();++i) if(isl->placements[i].uid==uid){
        auto pl=isl->placements[i];
        if(op=="sell_structure"){
          if(!cmd.value("confirm",false)) return respond(false,fmt::format("Confirme la vente de {} pour {} or",pl.label,structure_cost(pl.kind,pl.item)/2),now).dump();
          if(pl.kind=="habitat"){ int e=std::clamp(pl.item.back()-'0',0,9);
            if(housed_count(e)>0) return respond(false,"Habitat occupé : déplace d'abord ses dragons",now).dump(); }
          if(pl.kind=="tower"){ int e=std::clamp(pl.item.back()-'0',0,9);
            if(g.tower_dragon[e]>=0) return respond(false,"Tour gardée : retire d'abord son gardien",now).dump(); }
          int gain=structure_cost(pl.kind,pl.item)/2; g.gold+=gain;
          isl->placements.erase(isl->placements.begin()+i);
          return respond(true,fmt::format("{} vendu : +{} or",pl.label,gain),now).dump();
        }
        if(pl.kind=="decor") g.decor_inventory[pl.item]++; else g.structure_inventory[pl.kind+":"+pl.item]++;
        isl->placements.erase(isl->placements.begin()+i);
        return respond(true,fmt::format("{} rangé dans Structures",pl.label),now).dump();
      }
      return respond(false,"Élément introuvable",now).dump();
    }
    if(op=="explore_destination"){
      g.avatar_tx=std::clamp(cmd.value("x",g.avatar_x),2.0,98.0);
      g.avatar_ty=std::clamp(cmd.value("y",g.avatar_y),8.0,92.0);
      return respond(true,"Destination marquée : ton dresseur marche vers le point touché",now).dump();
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
    if(op=="dungeon_start"||op=="dungeon_enter"){
      // Bug 2.0 corrigé : l'UI envoyait dungeon_id en nombre (optInt sur "donjon0")
      // alors que le moteur exigeait un texte -> exception et donjon inaccessible.
      int idx=0;
      if(cmd.contains("dungeon_id")&&cmd["dungeon_id"].is_number()) idx=cmd["dungeon_id"].get<int>();
      else { std::string did=cmd.value("dungeon_id",std::string("donjon0")); try{idx=std::stoi(did.size()>6?did.substr(6):did);}catch(...){idx=0;} }
      idx=std::clamp(idx,0,15); std::string did=fmt::format("donjon{}",idx);
      if(!g.era_unlocked[idx/2]) return respond(false,fmt::format("Débloque d'abord l'ère {} dans le Royaume des ères",era_names()[idx/2]),now).dump();
      int floor=g.dungeon_best.count(did)?g.dungeon_best.at(did):0;
      if(cmd.value("floor",0)>0) floor=std::clamp(cmd.value("floor",0)-1,0,99);
      g.dungeon_run_id=idx; g.dungeon_run_floor=floor; g.dungeon_run_room=0;
      start_battle("donjon",idx*100+floor,{});
      return respond(true,fmt::format("Donjon ouvert ! Étage {}, salle 1 : à toi de jouer !",floor+1),now).dump();
    }
    if(op=="dungeon_next"){
      if(g.dungeon_run_id<0) return respond(false,"Choisis d'abord un donjon",now).dump();
      int idx=g.dungeon_run_id; int floor=g.dungeon_run_floor+1; g.dungeon_run_floor=floor; g.dungeon_run_room=0;
      start_battle("donjon",idx*100+floor,{});
      return respond(true,fmt::format("Descente à l'étage {} du donjon !",floor+1),now).dump();
    }
    if(op=="tournament_start"){ if(!g.tournament_active){g.tournament_active=true;g.tournament_round=0;} start_battle("tournoi",g.tournament_round,{}); return respond(true,fmt::format("Tournoi manche {}/5",g.tournament_round+1),now).dump(); }
    if(op=="guild_donate"){ if(g.gold<250) return respond(false,"Il faut 250 or",now).dump(); g.gold-=250; g.guild_donations++; g.guild_xp+=35; if(g.guild_xp>=g.guild_level*200){g.guild_xp-=g.guild_level*200;g.guild_level++;} return respond(true,"Don à la Guilde Leaf : +35 XP de guilde",now).dump(); }
    if(op=="guild_boss"){ start_battle("guilde",g.guild_level,{}); return respond(true,"Boss de guilde simulé : les bots t'encouragent !",now).dump(); }
    if(op=="guild_banner"){ g.guild_banner=(g.guild_banner+1)%12;
      return respond(true,fmt::format("Bannière de guilde changée : {}",guild_live_json(now).value("banner_name",std::string(""))),now).dump(); }
    if(op=="guild_chat"){
      std::string text=cmd.value("text",std::string("Bonjour la guilde !"));
      if(text.size()>120) text=text.substr(0,120);
      g.guild_chat.push_back(g.profile+" (toi) : "+text);
      const BotInfo& reply=bot_catalog()[std::abs(int(now/60))%bot_catalog().size()];
      static const char* replies[]={"Bien reçu chef, je prépare mon équipe !","Je donne au hall tout de suite.","On tente le boss ensemble ?","Bel échange en vue au marché !"};
      g.guild_chat.push_back(fmt::format("{} (simulé) : {}",reply.name,replies[std::abs(int(now/3600))%4]));
      if(g.guild_chat.size()>40) g.guild_chat.erase(g.guild_chat.begin(),g.guild_chat.end()-40);
      g.bot_relations[reply.id]+=1;
      return respond(true,fmt::format("{} (simulé) te répond dans le chat de guilde",reply.name),now).dump(); }
    if(op=="guild_quest_claim"){
      std::string qid=cmd.value("quest_id",std::string(""));
      json gj=guild_live_json(now);
      for(auto& q:gj["quests"]) if(q.value("id",std::string(""))==qid){
        if(q.value("claimed",false)) return respond(false,"Quête de guilde déjà récupérée",now).dump();
        if(!q.value("done",false)) return respond(false,fmt::format("Quête coop : {}/{}",q.value("progress",0),q.value("goal",0)),now).dump();
        g.guild_quests_claimed.push_back(qid);
        g.gold+=q.value("gold",0); g.gems+=q.value("gems",0); g.guild_xp+=40;
        journal_push(fmt::format("Quête de guilde terminée : {}",q.value("name",std::string(""))));
        return respond(true,fmt::format("Quête coop terminée : +{} or, +{} gemmes",q.value("gold",0),q.value("gems",0)),now).dump();
      }
      return respond(false,"Quête de guilde inconnue",now).dump(); }
    if(op=="guild_shop_buy"){
      std::string id=cmd.value("id",std::string(""));
      json gj=guild_live_json(now);
      for(auto& item:gj["shop"]) if(item.value("id",std::string(""))==id){
        int cost=item.value("cost",0);
        if(g.gold<cost) return respond(false,fmt::format("Il faut {} or",cost),now).dump();
        g.gold-=cost;
        if(id=="guild_food") g.food+=400;
        else if(id=="guild_orbs") g.orbs+=6;
        else if(id=="guild_frag") g.universal_fragments+=15;
        else if(id=="guild_gem") g.gems+=2;
        return respond(true,fmt::format("Boutique de guilde : {} obtenu",item.value("name",std::string(""))),now).dump();
      }
      return respond(false,"Article de guilde inconnu",now).dump(); }
    if(op=="guild_help"||op=="bot_help"){
      const BotInfo* bot=find_bot(cmd.value("bot_id",std::string("lina")));
      if(!bot) return respond(false,"Dresseur simulé introuvable",now).dump();
      if(g.food<40) return respond(false,"Il faut 40 nourriture pour aider",now).dump();
      g.food-=40; g.bot_relations[bot->id]+=2; g.bot_xp[bot->id]+=35; g.guild_xp+=15;
      journal_push(fmt::format("Tu as aidé {} (simulé) : il progresse et te remercie",bot->name));
      return respond(true,fmt::format("{} (simulé) : « Merci ! Je progresse grâce à toi. » Relation +2",bot->name),now).dump(); }
    if(op=="event_claim"&&cmd.contains("event_id")){
      std::string eid=cmd.value("event_id",std::string(""));
      for(auto* e:active_events(now)) if(eid==e->id){
        std::string key=event_period_key(*e,now); int stage=g.event_stage.count(key)?g.event_stage.at(key):0;
        int prog=g.event_progress_map.count(key)?g.event_progress_map.at(key):0; int goal=e->goal*(stage+1);
        if(prog<goal) return respond(false,fmt::format("{} étape {} : {}/{}",e->name,stage+1,prog,goal),now).dump();
        g.event_stage[key]=stage+1; int ev_pct=tower_event_pct();
        int gold=(700+stage*450+g.player_level*60)*(100+ev_pct)/100; int gems=5+stage*3; int frag=(14+stage*10)*(100+ev_pct)/100;
        g.gold+=gold; g.gems+=gems; g.universal_fragments+=frag;
        const Species& ex=catalog()[(int(now/86400)*67+stage*131+std::string(e->id).size()*37)%int(catalog().size())]; add_fragments(&ex,10+stage*5);
        Egg egg; egg.id=g.next_id++; egg.species=ex.id; egg.shiny=rng_chance(12); egg.form=ex.exclusive?1+rng_int(3):0; egg.total=egg_seconds(&ex); egg.ready_at=now+egg.total; g.eggs.push_back(egg);
        gain_player_xp(60); award_title_to_team("Événement"); award_title_to_team("Édition limitée");
        return respond(true,fmt::format("{} étape {} terminée : +{} or, +{} gemmes, +{} fragments, œuf {} exclusif événement !",e->name,stage+1,gold,gems,frag,ex.name),now).dump();
      }
      return respond(false,"Événement non actif (voir le calendrier)",now).dump();
    }
    if(op=="event_claim"){
      std::string day=day_string(now); if(g.event_day!=day){g.event_day=day;g.event_progress=0;g.event_claimed=false;}
      int goal=event_type_for_day(now)==4?12:event_type_for_day(now)==0?5:3;
      if(g.event_claimed) return respond(false,"Événement déjà récupéré aujourd'hui",now).dump();
      if(g.event_progress<goal) return respond(false,fmt::format("Événement : {}/{}",g.event_progress,goal),now).dump();
      g.event_claimed=true; int ev_pct=tower_event_pct();
      int gold=(600+g.player_level*80)*(100+ev_pct)/100; g.gold+=gold; g.gems+=5; g.universal_fragments+=12*(100+ev_pct)/100;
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
      if(!sp->exclusive && sp->rarity<3) return respond(false,"Les fragments débloquent seulement les races secrètes ou peu connues ; les pets connus s'obtiennent par œufs, capture et reproduction.",now).dump();
      int have=g.species_fragments.count(sp->id)?g.species_fragments[sp->id]:0;
      int use_species=std::min(have,sp->fragment_cost); int missing=sp->fragment_cost-use_species;
      if(missing>g.universal_fragments) return respond(false,fmt::format("Il faut {} fragments de {} (tu en as {} + {} universels)",sp->fragment_cost,sp->name,have,g.universal_fragments),now).dump();
      g.species_fragments[sp->id]-=use_species; g.universal_fragments-=missing;
      Egg e;e.id=g.next_id++;e.species=sp->id;e.shiny=rng_chance(3);e.form=sp->exclusive?1+rng_int(3):0;e.total=egg_seconds(sp);e.ready_at=now+e.total;g.eggs.push_back(e); discover_species(sp->id);
      return respond(true,fmt::format("Race secrète débloquée par fragments : œuf {} à la nurserie !",sp->name),now).dump();
    }
    if(op=="fusion"){
      Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Dragon introuvable",now).dump(); if(d->stars>=5) return respond(false,"Déjà 5 étoiles",now).dump();
      int food_need=250+d->stars*250; int gold_need=400+d->stars*400;
      Dragon* dup=nullptr; for(auto& x:g.dragons) if(x.id!=d->id&&x.species==d->species&&!x.fav&&!x.companion&&!x.locked&&x.deck_slot<0) dup=&x;
      if(dup){ int dup_id=dup->id; clear_tower_assignment(dup_id); g.dragons.erase(std::remove_if(g.dragons.begin(),g.dragons.end(),[&](const Dragon& x){return x.id==dup_id;}),g.dragons.end()); }
      else if(g.food>=food_need&&g.gold>=gold_need){ g.food-=food_need; g.gold-=gold_need; }
      else return respond(false,fmt::format("Amélioration : il faut un doublon ou {} nourriture + {} or (jamais de fragments)",food_need,gold_need),now).dump();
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
      if(g.food<900||g.gems<10) return respond(false,"Il faut 900 nourriture et 10 gemmes (jamais de fragments)",now).dump();
      g.food-=900; g.gems-=10; d->form=form;
      return respond(true,fmt::format("{} éveille sa forme {} !",d->name,form==1?"X":form==2?"Y":"Z"),now).dump();
    }
    if(op=="customize"){
      Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Dragon introuvable",now).dump();
      d->custom1=(d->custom1+1)%12; d->custom2=(d->custom2+3)%12; d->custom3=(d->custom3+5)%12; d->material1=(d->material1+1)%12; d->material2=(d->material2+2)%12; d->material3=(d->material3+3)%12; d->custom_material=d->material1; d->aura=(d->aura+1)%12;
      return respond(true,fmt::format("{} change de couleurs, matériau et aura",d->name),now).dump();
    }
    if(op=="customize_set"){
      Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Dragon introuvable",now).dump();
      std::string field=cmd.value("field",std::string("")); int value=cmd.value("value",0);
      if(field=="custom1") d->custom1=std::clamp(value,-1,11);
      else if(field=="custom2") d->custom2=std::clamp(value,-1,11);
      else if(field=="custom3") d->custom3=std::clamp(value,-1,11);
      else if(field=="material1"){ d->material1=std::clamp(value,-1,11); d->custom_material=d->material1; }
      else if(field=="material2") d->material2=std::clamp(value,-1,11);
      else if(field=="material3") d->material3=std::clamp(value,-1,11);
      else if(field=="aura") d->aura=std::clamp(value,0,11);
      else if(field=="anim_pose") d->anim_pose=std::clamp(value,0,6);
      else return respond(false,"Réglage de personnalisation inconnu",now).dump();
      return respond(true,fmt::format("{} : {} mis à jour (visible immédiatement)",d->name,field),now).dump();
    }
    if(op=="wishlist_toggle"){
      std::string species=cmd.value("species",std::string(""));
      Dragon* d=find_dragon(cmd.value("dragon_id",-1));
      if(d){ d->wishlist=!d->wishlist; species=d->species; }
      if(species.empty()||!find_species(species)) return respond(false,"Espèce introuvable pour la liste de souhaits",now).dump();
      auto it=std::find(g.wishlist_species.begin(),g.wishlist_species.end(),species);
      bool added=false;
      if(it==g.wishlist_species.end()){ g.wishlist_species.push_back(species); added=true; }
      else if(!d) g.wishlist_species.erase(it);
      else if(!d->wishlist) g.wishlist_species.erase(it);
      return respond(true,added?fmt::format("{} ajouté à ta liste de souhaits",find_species(species)->name):fmt::format("{} retiré de ta liste de souhaits",find_species(species)->name),now).dump();
    }
    if(op=="sell_dragon"){
      int id=cmd.value("dragon_id",-1); Dragon* d=find_dragon(id);
      if(!d) return respond(false,"Dragon introuvable",now).dump();
      if(d->fav||d->companion||d->locked||d->deck_slot>=0) return respond(false,"Protection : favori/compagnon/verrouille/equipe non vendable. Retire d'abord le favori/suivi.",now).dump();
      if(g.dragons.size()<=3) return respond(false,"Garde au moins 3 dragons",now).dump();
      if(!cmd.value("confirm",false)) return respond(false,"Vente à confirmer dans la fiche du dragon",now).dump();
      const Species* sp=find_species(d->species);
      int gain=80+dragon_power(*d)/2+(sp?sp->rarity*120:0)+titles_trade_bonus(titles_for_dragon(*d,sp))*4;
      std::string name=d->name;
      clear_tower_assignment(id);
      g.dragons.erase(std::remove_if(g.dragons.begin(),g.dragons.end(),[&](const Dragon& x){return x.id==id;}),g.dragons.end());
      g.gold+=gain; g.trades_done++;
      g.trade_history.push_back(fmt::format("Vente de {} pour {} or (boutique du royaume)",name,gain));
      return respond(true,fmt::format("{} vendu : +{} or (titres et puissance comptés)",name,gain),now).dump();
    }
    if(op=="shop_buy"){
      std::string category=cmd.value("category",std::string("")); std::string id=cmd.value("id",std::string(""));
      json snap=snapshot(now); json item; for(auto& it:snap["shop"]) if(it.value("category",std::string(""))==category&&it.value("id",std::string(""))==id) item=it;
      if(item.is_null()) return respond(false,"Article de boutique introuvable",now).dump();
      int req=item.value("required_level",1);
      if(g.player_level<req) return respond(false,fmt::format("Niveau {} requis pour {} (tu es niveau {})",req,item.value("name",std::string("cet article")),g.player_level),now).dump();
      int price=item.value("price",0), gems=item.value("gems",0);
      if(g.gold<price) return respond(false,fmt::format("Il faut {} or",price),now).dump();
      if(g.gems<gems) return respond(false,fmt::format("Il faut {} gemmes du jeu (aucun argent réel)",gems),now).dump();
      if(category=="Dragons"){
        int e=std::clamp(item.value("element",0),0,9);
        std::vector<const Species*> pool; for(auto& sp2:catalog()) if(sp2.element==e&&sp2.rarity<=3) pool.push_back(&sp2);
        const Species* sp=pool[rng_int(int(pool.size()))];
        g.gold-=price; Egg egg; egg.id=g.next_id++; egg.species=sp->id; egg.total=egg_seconds(sp); egg.ready_at=now+egg.total; g.eggs.push_back(egg);
        return respond(true,fmt::format("Boutique Dragons : œuf {} à la nurserie, éclosion dans {} s, puis choix de l'habitat",kElements[e].name,egg.total),now).dump();
      }
      if(category=="Habitats"){
        int e=std::clamp(item.value("element",0),0,9);
        if(g.habitats[e]>=5) return respond(false,"Habitat au maximum",now).dump();
        g.gold-=price; g.structure_inventory[fmt::format("habitat:habitat_{}",e)]++;
        if(g.habitats[e]<=0){ g.habitats[e]=1; gain_player_xp(20); return respond(true,fmt::format("Habitat {} construit ! Place-le sur l'île choisie dans Structures, puis tes dragons dedans.",kElements[e].name),now).dump(); }
        g.habitats[e]++; gain_player_xp(20);
        return respond(true,fmt::format("Habitat {} niveau {} : capacité {}",kElements[e].name,g.habitats[e],habitat_capacity(g.habitats[e])),now).dump();
      }
      if(category=="Bâtiments"){
        const Building* found=nullptr; for(auto& b:kBuildings) if(id==b.id) found=&b;
        if(!found) return respond(false,"Bâtiment inconnu",now).dump();
        int lvl=building_level(found->id); if(lvl>=5) return respond(false,"Bâtiment au maximum",now).dump();
        g.gold-=price; g.buildings[found->id]=lvl+1; g.structure_inventory[std::string("building:")+found->id]++; gain_player_xp(20);
        return respond(true,fmt::format("{} niveau {} sur ton île",found->name,lvl+1),now).dump();
      }
      if(category=="Décor"){
        if(!find_decor(id)) return respond(false,"Décor inconnu",now).dump();
        g.gold-=price; g.decor_inventory[id]++;
        return respond(true,fmt::format("{} ajouté à ton inventaire : place-le sur l'île, puis entre dedans",find_decor(id)->name),now).dump();
      }
      if(category=="Agrandir"&&id=="expand_island"){
        Island* isl=find_island(g.current_island); if(!isl) return respond(false,"Île introuvable",now).dump();
        if(isl->level>=10) return respond(false,"Île au maximum",now).dump();
        g.gold-=price; isl->level++; gain_player_xp(35);
        return respond(true,fmt::format("{} agrandie niveau {} : plus de place pour habitats et décors",isl->name,isl->level),now).dump();
      }
      if(category=="Agrandir"&&id=="buy_island"){
        ensure_islands();
        int nid=-1; for(int i=0;i<kIslandCount;++i) if(!find_island(i)){ nid=i; break; }
        if(nid<0) return respond(false,"Tu possèdes déjà les 25 îles finies",now).dump();
        // 37 achat direct sans niveau joueur
        int real_cost=island_gem_cost(nid);
        if(!cmd.value("confirm",false)) return respond(false,fmt::format("Confirme l'achat de {} pour {} gemmes gagnées en jeu",island_name_for(nid),real_cost),now).dump();
        if(g.gems<real_cost) return respond(false,fmt::format("Il faut {} gemmes pour {}",real_cost,island_name_for(nid)),now).dump();
        g.gems-=real_cost; Island isl; isl.id=nid; isl.theme=island_info(nid).theme; isl.level=1; isl.name=island_name_for(nid);
          g.islands.push_back(isl); g.current_island=nid; gain_player_xp(60);
        return respond(true,fmt::format("Nouvelle île : {} ({}/25) !",isl.name,int(g.islands.size())),now).dump();
      }
      if(category=="Packs"){
        g.gems-=gems;
        int mult=id=="pack_grand"?5:id=="pack_moyen"?3:1;
        g.food+=250*mult; g.orbs+=5*mult; g.universal_fragments+=12*mult; add_item("carte_soin"); if(mult>=3) add_item("carte_tempete");
        return respond(true,fmt::format("Pack ouvert : +{} nourriture, +{} orbes, +{} fragments (gemmes du jeu seulement)",250*mult,5*mult,12*mult),now).dump();
      }
      return respond(false,"Catégorie de boutique inconnue",now).dump();
    }
    if(op=="companion"){
      Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Dragon introuvable",now).dump();
      d->companion=!d->companion;
      return respond(true,d->companion?d->name+" te suit en exploration":d->name+" reste au royaume",now).dump();
    }
    // ---------------- LeafDragons 3.0 : monde vivant ----------------
    if(op=="route_travel"){
      int id=std::clamp(cmd.value("island_id",g.current_island),0,kIslandCount-1);
      Island* isl=find_island(id);
      if(!isl) return respond(false,fmt::format("{} pas encore achetée : passe par le Port des 25 îles",island_name_for(id)),now).dump();
      int cost=id==g.current_island?0:20+std::abs(id-g.current_island)*10;
      if(g.gold<cost) return respond(false,fmt::format("Il faut {} or pour la route",cost),now).dump();
      g.gold-=cost; g.current_island=id; g.travels_done++;
      g.avatar_x=50; g.avatar_y=55; g.avatar_tx=-1; g.avatar_ty=-1;
      event_bump("travel",now); event_bump("explore",now,2); gain_player_xp(18);
      journal_push(fmt::format("Route des 25 îles : arrivée sur {}",isl->name));
      return respond(true,fmt::format("Route des 25 îles : tu arrives sur {} ({}/25)",isl->name,id+1),now).dump();
    }
    if(op=="enter_place"){
      Island* isl=find_island(cmd.value("island_id",g.current_island)); if(!isl) isl=find_island(g.current_island);
      int uid=cmd.value("uid",-1); std::string item=cmd.value("item",std::string("")); std::string label=cmd.value("label",std::string(""));
      if(isl&&uid>=0){ for(auto& pl:isl->placements) if(pl.uid==uid){ item=pl.item; label=pl.label; } }
      if(item.empty()&&isl&&!isl->placements.empty()){ auto& pl=isl->placements[std::abs(int(now/60))%isl->placements.size()]; uid=pl.uid; item=pl.item; label=pl.label; }
      if(item.empty()) item="chateau";
      const DecorInfo* info=find_decor(item);
      std::string visit_key=fmt::format("{}:{}",isl?isl->id:0,uid>=0?std::to_string(uid):item);
      int visits=g.interior_visits.count(visit_key)?g.interior_visits[visit_key]:0;
      g.interior_active=true; g.interior_item=item; g.interior_label=label.empty()?(info?info->name:item):label;
      g.interior_island=isl?isl->id:g.current_island; g.interior_uid=uid; g.interior_room_index=0;
      g.interior_seed=int(hash64(uint64_t(now/3600+visits*131+item.size()*17))%100000);
      const BotInfo& npc=bot_catalog()[g.interior_seed%bot_catalog().size()]; g.interior_npc=npc.name;
      g.interior_room=info?info->interior:"Lieu mystère";
      return respond(true,fmt::format("Tu entres dans {} : {} • {} (dresseur simulé) t'accueille. Le hasard du lieu change à chaque visite.",g.interior_label,g.interior_room,g.interior_npc),now).dump();
    }
    if(op=="interior_action"){
      if(!g.interior_active) return respond(false,"Entre d'abord dans un bâtiment ou un décor",now).dump();
      int choice=std::clamp(cmd.value("choice",0),0,3);
      std::string visit_key=fmt::format("{}:{}",g.interior_island,g.interior_uid>=0?std::to_string(g.interior_uid):g.interior_item);
      int visits=g.interior_visits[visit_key]++; g.interiors_done++; g.interior_room_index++;
      uint64_t h=hash64(uint64_t(g.interior_seed+visits*977+choice*131+now/3600));
      std::string msg;
      if(choice==0){ int gold=120+int(h%420)+g.player_level*8; g.gold+=gold; if(h%3==0) g.universal_fragments+=3; msg=fmt::format("Hasard du lieu : coffre caché, +{} or{}",gold,h%3==0?" et +3 fragments":""); }
      else if(choice==1){ int food=90+int(h%220); g.food+=food; for(auto& b:bot_catalog()) if(g.interior_npc==b.name) g.bot_relations[b.id]+=2; msg=fmt::format("{} te remercie : +{} nourriture, relation +2",g.interior_npc,food); }
      else if(choice==2){ static const char* rewards[]={"carte_soin","carte_bouclier","carte_tempete","carte_terrain","rune_vitesse","equipement_aile"}; std::string it=rewards[h%6]; add_item(it); gain_player_xp(35); msg=fmt::format("Mini-jeu/atelier réussi : {} obtenu !",item_name(it)); }
      else { if(h%4==0){ const Species& ex=catalog()[h%int(catalog().size())]; add_fragments(&ex,8); msg=fmt::format("Secret découvert : +8 fragments de {} ({})",ex.name,ex.exclusivity_type); }
             else { int gems=1+int(h%4); g.gems+=gems; msg=fmt::format("Secret du lieu : +{} gemmes",gems); } }
      event_bump("interior",now); gain_player_xp(22);
      if(g.interior_room_index>=3){ g.interior_active=false; msg+=" • Tu ressors, le lieu se régénérera autrement."; }
      return respond(true,msg,now).dump();
    }
    if(op=="interior_exit"){ g.interior_active=false; return respond(true,"Tu ressors sur l'île",now).dump(); }
    if(op=="bot_chat"||op=="bot_gift"||op=="bot_visit"||op=="bot_challenge"){
      const BotInfo* bot=find_bot(cmd.value("bot_id",std::string("lina"))); if(!bot) return respond(false,"Dresseur simulé introuvable",now).dump();
      if(op=="bot_challenge"){ g_battle.bot_id=bot->id; start_battle("bot",bot_level(*bot,now),{}); g_battle.bot_id=bot->id;
        return respond(true,fmt::format("{} (dresseur simulé, niveau {}) accepte ton défi stratégique !",bot->name,bot_level(*bot,now)),now).dump(); }
      if(op=="bot_gift"){ if(g.food<50) return respond(false,"Il faut 50 nourriture pour un cadeau",now).dump(); g.food-=50; g.bot_relations[bot->id]+=3; g.bot_xp[bot->id]+=25;
        journal_push(fmt::format("Cadeau offert à {} (simulé) : relation +3",bot->name));
        return respond(true,fmt::format("{} apprécie ton cadeau : relation +3, il progresse",bot->name),now).dump(); }
      if(op=="bot_visit"){ g.bot_relations[bot->id]+=1; gain_player_xp(15); event_bump("explore",now);
        return respond(true,fmt::format("Visite de l'île de {} : niveau {}, {} dragons, guilde {}. Il te montre son équipe et ses décors fonctionnels.",bot->name,bot_level(*bot,now),18+bot_level(*bot,now)*2,bot->guild),now).dump(); }
      int rel=++g.bot_relations[bot->id]; g.bot_xp[bot->id]+=10;
      journal_push(fmt::format("Discussion avec {} (simulé) : relation {}",bot->name,rel));
      static const char* lines[]={"Je prépare une équipe contre les donjons, tu veux échanger ?","Mon île a un nouveau décor fonctionnel, viens le visiter !","Je cherche des fragments pour une exclusive, le marché bouge !","La guerre de guildes simulée approche, protège ton Mur !","J'ai progressé depuis hier, défie-moi quand tu veux !"};
      return respond(true,fmt::format("{} (simulé) : « {} » Relation {}",bot->name,lines[std::abs(rel+int(now/3600))%5],rel),now).dump();
    }
    if(op=="guild_war"){ start_battle("guerre",g.guild_level+g.guild_war_wins,{}); event_bump("guild",now);
      return respond(true,"Guerre de guildes simulée : prépare formation, cartes et survivants !",now).dump(); }
    if(op=="negotiate"||op=="auction_bid"){
      std::string oid=cmd.value("offer_id",std::string("")); json offer;
      for(auto& o:market_offers(now)) if(o.value("id",std::string(""))==oid) offer=o;
      if(offer.is_null()) return respond(false,"Offre expirée : les personnages ont bougé, le marché a tourné",now).dump();
      if(offer.value("sold",false)||g.market_sold.count(oid)) return respond(false,"Offre déjà conclue avec un autre dresseur simulé",now).dump();
      std::string bot_id=offer.value("bot_id",std::string("")); std::string bot_name=offer.value("bot_name",std::string("Dresseur simulé"));
      int price=offer.value("price",0); int value=offer.value("value",price);
      if(op=="auction_bid"){
        int bid=cmd.value("price",price+50);
        int high=g.auction_high.count(oid)?g.auction_high[oid]:price;
        if(bid<=high) return respond(false,fmt::format("Enchère trop basse : {} mène à {} or, dépasse-le",g.auction_leader.count(oid)?g.auction_leader[oid]:bot_name,high),now).dump();
        if(g.gold<bid) return respond(false,fmt::format("Il faut {} or pour enchérir",bid),now).dump();
        int round=++g.auction_round[oid];
        // Living auction: rivals fight for titled/rare offers, then give up.
        int desire=offer.value("bot_desire",30);
        if(round<3 && rng_chance(std::clamp(25+desire/3-round*18,5,80))){
          int rival=bid+40+rng_int(120)+desire;
          g.auction_high[oid]=rival;
          const BotInfo& rival_bot=bot_catalog()[(round+oid.size())%bot_catalog().size()];
          g.auction_leader[oid]=std::string(rival_bot.name)+" (simulé)";
          g.bot_xp[rival_bot.id]+=20; g.people_mood[rival_bot.id]="Déterminé";
          return respond(false,fmt::format("Enchère vivante : {} surenchérit à {} or pour ce titre/objet ! Réenchéris ou négocie.",g.auction_leader[oid],rival),now).dump();
        }
        if(offer.value("kind",std::string(""))=="dragon_trade") return respond(false,"Dragon titré : passe par l'échange protégé, pas l'enchère en or",now).dump();
        g.gold-=bid; g.market_sold[oid]=1; g.trades_done++; g.auction_high[oid]=bid; g.auction_leader[oid]="Toi";
        std::string got;
        std::string kind=offer.value("kind",std::string("item"));
        if(kind=="egg"){ const Species* sp=find_species(offer.value("species",std::string(""))); Egg e; e.id=g.next_id++; e.species=sp->id; e.total=egg_seconds(sp); e.ready_at=now+e.total; g.eggs.push_back(e); got="œuf "+sp->name; }
        else if(kind=="fragments"){ g.universal_fragments+=18; got="18 fragments universels"; }
        else if(kind=="decor"){ std::string item=offer.value("item",std::string("arbre")); g.decor_inventory[item]++; got=item_name(item); }
        else { std::string item=offer.value("item",std::string("carte_soin")); add_item(item); got=item_name(item); }
        g.trade_history.push_back(fmt::format("Enchère gagnée {} pour {} or contre {} (simulé)",got,bid,bot_name));
        if(g.trade_history.size()>30) g.trade_history.erase(g.trade_history.begin());
        event_bump("trade",now); gain_player_xp(30);
        return respond(true,fmt::format("Enchère gagnée après {} manche(s) : {} pour {} or. {} applaudit, beau combat d'échange !",round,got,bid,bot_name),now).dump();
      }
      // Multi-round negotiation with patience and motivated counter-offers.
      int round=++g.negotiation_round[bot_id+":"+oid];
      int patience=g.negotiation_patience.count(bot_id)?g.negotiation_patience[bot_id]:3;
      int proposed=cmd.value("price",int(price*0.85));
      if(round>patience+2){ g.negotiation_status[bot_id]="fâché"; g.people_mood[bot_id]="Impatient";
        return respond(false,fmt::format("{} perd patience après {} propositions : reviens plus tard ou accepte son prix",bot_name,round),now).dump(); }
      int floor_price=int(value*(0.72+0.05*std::min(round,4)));
      if(proposed<floor_price){
        int counter=int((proposed+price)/2)+40;
        g.negotiation_status[bot_id]="contre-offre"; g.people_mood[bot_id]=round>=3?"Impatient":"Joueur";
        return respond(false,fmt::format("{} (simulé, manche {}) : « Trop bas pour sa valeur {} et ses titres. Je te le laisse à {} or, sinon un autre dresseur le prend. »",bot_name,round,value,counter),now).dump();
      }
      if(g.gold<proposed) return respond(false,fmt::format("Il faut {} or pour conclure",proposed),now).dump();
      if(offer.value("kind",std::string(""))=="dragon_trade") return respond(false,"Dragon titré : utilise l'échange protégé avec ton dragon sélectionné",now).dump();
      g.gold-=proposed; g.market_sold[oid]=1; g.trades_done++; g.bot_xp[bot_id]+=70; g.bot_relations[bot_id]+=2;
      g.negotiation_status[bot_id]="conclu"; g.people_mood[bot_id]="Joyeux";
      std::string got; std::string kind=offer.value("kind",std::string("item"));
      if(kind=="egg"){ const Species* sp=find_species(offer.value("species",std::string(""))); Egg e; e.id=g.next_id++; e.species=sp->id; e.total=egg_seconds(sp); e.ready_at=now+e.total; g.eggs.push_back(e); got="œuf "+sp->name; }
      else if(kind=="fragments"){ g.universal_fragments+=18; got="18 fragments universels"; }
      else if(kind=="decor"){ std::string item=offer.value("item",std::string("arbre")); g.decor_inventory[item]++; got=item_name(item); }
      else { std::string item=offer.value("item",std::string("carte_soin")); add_item(item); got=item_name(item); }
      g.trade_history.push_back(fmt::format("Négociation {} manches : {} pour {} or avec {} (simulé)",round,got,proposed,bot_name));
      if(g.trade_history.size()>30) g.trade_history.erase(g.trade_history.begin());
      event_bump("trade",now); gain_player_xp(25);
      return respond(true,fmt::format("{} accepte après {} manche(s) : {} pour {} or. Relation +2, il progresse.",bot_name,round,got,proposed),now).dump();
    }
    if(op=="market_buy"||op=="market_counter"||op=="market_auction"||op=="trade_dragon"){
      std::string oid=cmd.value("offer_id",std::string("")); json offer;
      for(auto& o:market_offers(now)) if(o.value("id",std::string(""))==oid) offer=o;
      if(offer.is_null()) return respond(false,"Offre expirée : le marché a tourné",now).dump();
      if(offer.value("sold",false)) return respond(false,"Offre déjà vendue",now).dump();
      std::string kind=offer.value("kind",std::string("item")); std::string bot_id=offer.value("bot_id",std::string(""));
      int price=offer.value("price",0);
      if(op=="market_counter"){
        int proposed=cmd.value("price",int(price*0.85));
        if(proposed<price*0.55) return respond(false,fmt::format("{} refuse : offre trop basse (valeur estimée {})",offer.value("bot_name",std::string("Bot")),offer.value("value",price)),now).dump();
        if(g.gold<proposed) return respond(false,fmt::format("Il faut {} or",proposed),now).dump();
        price=proposed;
      }
      if(op=="market_auction"){
        int bid=cmd.value("price",price+50);
        if(bid<=price) return respond(false,fmt::format("Enchère trop basse : dépasse {} or",price),now).dump();
        if(g.gold<bid) return respond(false,fmt::format("Il faut {} or",bid),now).dump();
        if(rng_chance(35)){ g.bot_xp[bot_id]+=30; return respond(false,fmt::format("Un dresseur simulé surenchérit à {} or : réessaie ou négocie",bid+80),now).dump(); }
        price=bid;
      }
      if(kind=="dragon_trade"&&op!="trade_dragon") return respond(false,"Échange de dragon : choisis un dragon à proposer (pas favori, pas compagnon)",now).dump();
      if(op=="trade_dragon"){
        if(kind!="dragon_trade") return respond(false,"Cette offre n'est pas un échange de dragon",now).dump();
        Dragon* give=find_dragon(cmd.value("dragon_id",-1)); if(!give) return respond(false,"Dragon à échanger introuvable",now).dump();
        if(give->fav||give->companion) return respond(false,"Protection anti-perte : favori/compagnon non échangeable",now).dump();
        if(g.dragons.size()<=3) return respond(false,"Garde au moins 3 dragons",now).dump();
        const Species* wanted=find_species(offer.value("species",std::string(""))); const Species* given=find_species(give->species);
        if(!wanted||!given) return respond(false,"Espèce inconnue",now).dump();
        int given_value=given->rarity*100+titles_trade_bonus(titles_for_dragon(*give,given));
        int wanted_value=wanted->rarity*100+titles_trade_bonus(titles_for_species(*wanted));
        if(given_value+120<wanted_value) return respond(false,fmt::format("{} refuse : titres/valeur trop déséquilibrés ({} contre {}, titres {}% contre {}%)",offer.value("bot_name",std::string("Bot")),rarity_name(given->rarity),rarity_name(wanted->rarity),titles_trade_bonus(titles_for_dragon(*give,given)),titles_trade_bonus(titles_for_species(*wanted))),now).dump();
        std::string given_name=give->name; int give_id=give->id;
        clear_tower_assignment(give_id);
        g.dragons.erase(std::remove_if(g.dragons.begin(),g.dragons.end(),[&](const Dragon& x){return x.id==give_id;}),g.dragons.end());
        Dragon nd; nd.id=g.next_id++; nd.species=wanted->id; nd.name=wanted->name; nd.level=std::clamp(3+g.player_level/2,1,50);
        nd.stage=nd.level>=10?2:nd.level>=4?1:0; nd.shiny=rng_chance(4); nd.form=wanted->exclusive?1+rng_int(3):0; nd.bond=10;
        g.dragons.push_back(nd); discover_species(wanted->id);
        g.market_sold[oid]=1; g.trades_done++; g.bot_xp[bot_id]+=90; g.bot_relations[bot_id]+=2;
        g.trade_history.push_back(fmt::format("{} ↔ {} avec {} (simulé)",given_name,wanted->name,offer.value("bot_name",std::string("bot"))));
        if(g.trade_history.size()>30) g.trade_history.erase(g.trade_history.begin());
        event_bump("trade",now);
        return respond(true,fmt::format("Échange conclu avec {} : {} part, {} ({}) arrive !",offer.value("bot_name",std::string("bot")),given_name,wanted->name,wanted->exclusivity_type),now).dump();
      }
      if(g.gold<price) return respond(false,fmt::format("Il faut {} or",price),now).dump();
      g.gold-=price; g.market_sold[oid]=1; g.trades_done++; g.bot_xp[bot_id]+=70; g.bot_relations[bot_id]+=1;
      std::string got;
      if(kind=="egg"){ const Species* sp=find_species(offer.value("species",std::string(""))); Egg e; e.id=g.next_id++; e.species=sp->id; e.shiny=rng_chance(5); e.form=sp->exclusive?1+rng_int(3):0; e.total=egg_seconds(sp); e.ready_at=now+e.total; g.eggs.push_back(e); got="œuf "+sp->name; }
      else if(kind=="fragments"){ g.universal_fragments+=18; got="18 fragments universels"; }
      else if(kind=="decor"){ std::string item=offer.value("item",std::string("arbre")); g.decor_inventory[item]++; got=item_name(item); }
      else { std::string item=offer.value("item",std::string("carte_soin")); add_item(item); got=item_name(item); }
      g.trade_history.push_back(fmt::format("Achat {} pour {} or à {} (simulé)",got,price,offer.value("bot_name",std::string("bot"))));
      if(g.trade_history.size()>30) g.trade_history.erase(g.trade_history.begin());
      event_bump("trade",now); gain_player_xp(25);
      return respond(true,fmt::format("Marché conclu avec {} : {} pour {} or",offer.value("bot_name",std::string("bot")),got,price),now).dump();
    }
    if(op=="market_sell"){
      std::string item=cmd.value("item",std::string("")); int qty=std::clamp(cmd.value("qty",1),1,20);
      bool decor=find_decor(item)!=nullptr;
      if(decor){ if(g.decor_inventory[item]<qty) return respond(false,"Stock insuffisant",now).dump(); g.decor_inventory[item]-=qty; }
      else if(!take_item(item,qty)) return respond(false,"Objet insuffisant dans l'inventaire",now).dump();
      int demand=75+int(hash64(uint64_t(now/86400+item.size()*31))%70); int gain=item_value(item)*qty*demand/100;
      g.gold+=gain; g.trades_done++; event_bump("trade",now);
      g.trade_history.push_back(fmt::format("Vente {} x{} pour {} or (marché simulé)",item_name(item),qty,gain));
      return respond(true,fmt::format("Vendu {} x{} : +{} or (demande {}%)",item_name(item),qty,gain,demand),now).dump();
    }
    if(op=="set_role"||op=="set_formation"||op=="train_endurance"||op=="talent_up"||op=="equip_item"){
      Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Dragon introuvable",now).dump();
      if(op=="set_role"){ static const char* roles[]={"Auto","Frappe","Mur","Soutien","Contrôle","Vitesse"}; int idx=0; for(int i=0;i<6;++i) if(d->role==roles[i]) idx=i; d->role=roles[(idx+1)%6];
        return respond(true,fmt::format("{} : rôle {}",d->name,d->role),now).dump(); }
      if(op=="set_formation"){ d->formation=(d->formation+1)%3; return respond(true,fmt::format("{} : position {} (0 avant, 1 centre, 2 arrière)",d->name,d->formation),now).dump(); }
      if(op=="train_endurance"){ int cost=180+d->endurance_training*90; if(g.food<cost) return respond(false,fmt::format("Il faut {} nourriture",cost),now).dump(); if(d->endurance_training>=50) return respond(false,"Endurance au maximum",now).dump();
        g.food-=cost; d->endurance_training++; d->bond=std::min(100,d->bond+2); return respond(true,fmt::format("{} entraîne son endurance (+2) et son lien",d->name),now).dump(); }
      if(op=="talent_up"){ int cost=400+d->talent_level*350; if(g.gold<cost) return respond(false,fmt::format("Il faut {} or",cost),now).dump(); if(d->talent_level>=20) return respond(false,"Talent au maximum",now).dump();
        g.gold-=cost; d->talent_level++; return respond(true,fmt::format("{} : talent niveau {}",d->name,d->talent_level),now).dump(); }
      std::string item=cmd.value("item",std::string(""));
      if(item.empty()){ for(auto& kv:g.inventory) if(kv.first.rfind("equipement_",0)==0||kv.first.rfind("rune_",0)==0){ item=kv.first; break; } }
      if(item.empty()||!take_item(item)) return respond(false,"Aucun équipement/rune en inventaire : marché, donjons, intérieurs",now).dump();
      if(item.rfind("rune_",0)==0){ if(!d->rune.empty()) add_item(d->rune); d->rune=item; }
      else { if(!d->equipment.empty()) add_item(d->equipment); d->equipment=item; }
      return respond(true,fmt::format("{} équipe {}",d->name,item_name(item)),now).dump();
    }
    if(op=="battle_card"){
      if(!g_battle.active||g_battle.finished) return respond(false,"Aucun combat en cours",now).dump();
      std::string card=cmd.value("card",std::string("carte_soin"));
      if(!take_item(card)) return respond(false,"Carte absente de ton inventaire",now).dump();
      Fighter* hero=first_alive(g_battle.player); Fighter* foe=first_alive(g_battle.enemy); if(!hero){ add_item(card); return respond(false,"Équipe K.O.",now).dump(); }
      g_battle.cards_used++; g_battle.combo++;
      if(card=="carte_soin"){ int heal=hero->max_hp/3; hero->hp=std::min(hero->max_hp,hero->hp+heal); battle_log(fmt::format("Carte Soin : {} +{} PV",hero->name,heal)); }
      else if(card=="carte_bouclier"){ for(auto& f:g_battle.player) if(f.alive()) f.shield+=f.max_hp/4; battle_log("Carte Bouclier : toute l'équipe protégée"); }
      else if(card=="carte_tempete"&&foe){ int dmg=hero->atk*2; foe->hp=std::max(0,foe->hp-dmg); battle_log(fmt::format("Carte Tempête : {} -{} PV",foe->name,dmg)); }
      else if(card=="carte_terrain"){ g_battle.terrain=fmt::format("{} {}",kElements[hero->element].name,"Leaf"); battle_log("Carte Terrain : avantage à ton élément !"); }
      else { add_item(card); return respond(false,"Carte inconnue",now).dump(); }
      hero->energy=std::min(5,hero->energy+1); finish_battle_if_done(now);
      return respond(true,"Carte tactique jouée",now).dump();
    }
    if(op=="world_travel"){
      std::string zone=cmd.value("zone",std::string("capitale_leaf"));
      static const char* zones[]={"capitale_leaf","port_marees","foret_sylvaris","desert_soleil","cimes_givre","volcan_braises",
        "plaine_vents","lac_miroir","cite_cristal","vallee_brumes","arene_ancetres","guilde_ciel"};
      bool ok=false; for(auto z:zones) if(zone==z) ok=true;
      if(!ok) return respond(false,"Zone du monde introuvable",now).dump();
      int cost=(g.hero_power&4)?0:60;
      if(g.gold<cost) return respond(false,fmt::format("Il faut {} or pour voyager (vol du maître = gratuit)",cost),now).dump();
      g.gold-=cost; g.world_zone=zone;
      if(std::find(g.visited_zones.begin(),g.visited_zones.end(),zone)==g.visited_zones.end()) g.visited_zones.push_back(zone);
      event_bump("explore",now,2); gain_player_xp(20);
      return respond(true,fmt::format("Tu arrives dans une nouvelle zone du monde Leaf ({}) : PNJ, boutiques, soin et rencontres t'attendent",zone),now).dump();
    }
    if(op=="hero_power_unlock"){
      std::string id=cmd.value("power",std::string("dash"));
      int bit=id=="dash"?1:id=="bouclier"?2:id=="vol"?4:id=="element"?8:0;
      int cost=id=="dash"?3:id=="bouclier"?5:id=="vol"?10:15;
      if(!bit) return respond(false,"Pouvoir inconnu",now).dump();
      if(g.hero_power&bit) return respond(false,"Pouvoir déjà débloqué",now).dump();
      if(g.gems<cost) return respond(false,fmt::format("Il faut {} gemmes gagnées en jeu",cost),now).dump();
      g.gems-=cost; g.hero_power|=bit; gain_player_xp(35);
      return respond(true,fmt::format("Pouvoir de maître débloqué : {}",id),now).dump();
    }
    if(op=="daily_claim"){
      int64_t day=now/86400;
      if(g.daily_claimed_day==day) return respond(false,"Surprise du jour déjà récupérée : reviens demain, rien n'est perdu",now).dump();
      g.daily_streak=(g.daily_last_day==day-1)?g.daily_streak+1:std::max(1,g.daily_streak);
      g.daily_last_day=day; g.daily_claimed_day=day;
      int gems=3+std::min(7,g.daily_streak); int gold=500+g.player_level*60;
      g.gems+=gems; g.gold+=gold; g.food+=150; add_item("carte_soin"); gain_player_xp(40);
      return respond(true,fmt::format("Jour Leaf vivant : +{} gemmes, +{} or, +150 nourriture, visiteur et marché du jour actifs (série douce {})",gems,gold,g.daily_streak),now).dump();
    }
    if(op=="trade_refresh"){
      g.trade_refresh_count++;
      return respond(true,fmt::format("Tableau d'échanges actualisé (#{}) : nouveaux dresseurs simulés, offres cohérentes avec ton niveau {}",g.trade_refresh_count,g.player_level),now).dump();
    }
    if(op=="trade_search"){
      g.trade_query=cmd.value("query",std::string(""));
      if(g.trade_query.size()>40) g.trade_query=g.trade_query.substr(0,40);
      g.trade_filter_element=std::clamp(cmd.value("element",-1),-1,9);
      g.trade_filter_rarity=std::clamp(cmd.value("rarity",-1),-1,4);
      g.trade_min_value=std::max(0,cmd.value("min_value",0));
      g.trade_max_value=std::max(0,cmd.value("max_value",0));
      g.trade_sort=std::clamp(cmd.value("sort",0),0,3);
      json board=trade_board_json(now);
      return respond(true,fmt::format("Recherche d'échanges : {} offre(s) simulée(s) trouvée(s)",int(board["offers"].size())),now).dump();
    }
    if(op=="trade_start"||op=="trade_toggle_dragon"||op=="trade_toggle_item"||op=="trade_bot_offer"||
       op=="trade_accept"||op=="trade_confirm"||op=="trade_cancel"){
      auto reset_accept=[&]{ g.trade_my_accept=false; g.trade_bot_accept=false; g.trade_deadline=0; };
      auto my_value=[&]{ int v=0; for(int id:g.trade_my_dragons){ Dragon* d=find_dragon(id); if(d)v+=dragon_trade_value(*d); }
        for(auto& kv:g.trade_my_items)v+=item_value(kv.first)*kv.second; return v; };
      auto bot_value=[&]{ int v=0; for(auto& sid:g.trade_bot_species){ auto* sp=find_species(sid); if(sp)v+=species_trade_value(sp); }
        for(auto& kv:g.trade_bot_items)v+=item_value(kv.first)*kv.second; return v; };
      if(op=="trade_start"){
        const BotInfo* bot=find_bot(cmd.value("bot_id",std::string("lina")));
        if(!bot) return respond(false,"Dresseur simulé introuvable",now).dump();
        g.trade_active=true; g.trade_bot=bot->id; g.trade_my_dragons.clear(); g.trade_my_items.clear();
        g.trade_bot_items.clear(); g.trade_bot_species.clear(); g.trade_round=0; reset_accept();
        const Species* offered=find_species(cmd.value("offer_species",std::string("")));
        const Species& sp=offered?*offered:catalog()[size_t(hash64(uint64_t(now/86400+bot->base_level*97))%catalog().size())];
        g.trade_bot_species.push_back(sp.id); g.trade_bot_items["carte_soin"]=1;
        return respond(true,fmt::format("Fenêtre d'échange ouverte avec {} (simulé) : ajoute tes pets/objets, tout changement annule les acceptations",bot->name),now).dump();
      }
      if(!g.trade_active) return respond(false,"Aucun échange ouvert",now).dump();
      if(op=="trade_cancel"){ g.trade_active=false; reset_accept();
        return respond(true,"Échange annulé : rien n'a bougé",now).dump(); }
      if(op=="trade_toggle_dragon"){
        Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Dragon introuvable",now).dump();
        auto it=std::find(g.trade_my_dragons.begin(),g.trade_my_dragons.end(),d->id);
        if(it!=g.trade_my_dragons.end()){ g.trade_my_dragons.erase(it); reset_accept();
          return respond(true,fmt::format("{} retiré de l'échange, acceptations annulées",d->name),now).dump(); }
        if(d->fav||d->companion||d->locked||d->deck_slot>=0) return respond(false,"Pet protege : favori/compagnon/verrouille/equipe protégé : retire cette protection avant de l'échanger",now).dump();
        for(int e=0;e<10;++e) if(g.tower_dragon[e]==d->id) return respond(false,"Gardien de tour protégé",now).dump();
        if(d->id==g.breed_a||d->id==g.breed_b) return respond(false,"Dragon en reproduction protégé",now).dump();
        g.trade_my_dragons.push_back(d->id); reset_accept();
        return respond(true,fmt::format("{} ajouté à ton offre (valeur {}), acceptations annulées",d->name,dragon_trade_value(*d)),now).dump();
      }
      if(op=="trade_toggle_item"){
        std::string item=cmd.value("item",std::string("carte_soin"));
        int have=g.inventory.count(item)?g.inventory.at(item):0;
        int offered=g.trade_my_items.count(item)?g.trade_my_items.at(item):0;
        if(offered>0){ g.trade_my_items.erase(item); reset_accept();
          return respond(true,fmt::format("{} retiré de l'échange",item_name(item)),now).dump(); }
        if(have<=0) return respond(false,"Objet absent de ton inventaire",now).dump();
        g.trade_my_items[item]=1; reset_accept();
        return respond(true,fmt::format("{} ajouté à ton offre",item_name(item)),now).dump();
      }
      if(op=="trade_bot_offer"){
        g.trade_round++; reset_accept();
        int mv=my_value(), bv=bot_value();
        if(bv<mv*0.9){ // le bot contre-propose en ajoutant un objet/dragon
          if(g.trade_round%2==1) g.trade_bot_items["minerai"]=g.trade_bot_items["minerai"]+1;
          else { const Species& sp=catalog()[size_t(hash64(uint64_t(now+g.trade_round*131))%catalog().size())];
            if(std::find(g.trade_bot_species.begin(),g.trade_bot_species.end(),sp.id)==g.trade_bot_species.end())
              g.trade_bot_species.push_back(sp.id); }
          return respond(true,fmt::format("Contre-offre du dresseur simulé : sa valeur passe à {} contre {} pour toi",bot_value(),mv),now).dump();
        }
        return respond(true,fmt::format("Le dresseur simulé trouve l'offre déjà équilibrée ({} contre {})",bv,mv),now).dump();
      }
      if(op=="trade_accept"){
        if(g.trade_my_dragons.empty()&&g.trade_my_items.empty())
          return respond(false,"Ajoute au moins un pet ou un objet à ton offre",now).dump();
        int mv=my_value(), bv=bot_value();
        g.trade_my_accept=true;
        if(bv>0&&mv>=bv*0.8){ g.trade_bot_accept=true; g.trade_deadline=now+5;
          return respond(true,fmt::format("Double acceptation ! Vérifie les deux offres pendant 5 secondes, puis confirme ({} contre {})",mv,bv),now).dump(); }
        g.trade_bot_accept=false; g.trade_deadline=0;
        return respond(false,fmt::format("Le dresseur simulé refuse pour l'instant : ton offre vaut {} contre {} (demande une contre-offre ou ajoute un pet/objet)",mv,bv),now).dump();
      }
      if(op=="trade_confirm"){
        if(!g.trade_my_accept||!g.trade_bot_accept)
          return respond(false,"Double acceptation requise avant confirmation",now).dump();
        if(now<g.trade_deadline)
          return respond(false,fmt::format("Compte à rebours anti-arnaque : encore {} s pour vérifier",g.trade_deadline-now),now).dump();
        if(!cmd.value("confirm",false)) return respond(false,"Confirme l'échange après vérification des deux offres",now).dump();
        std::vector<std::string> given_names;
        for(int id:g.trade_my_dragons){ Dragon* d=find_dragon(id); if(d) given_names.push_back(d->name); }
        g.dragons.erase(std::remove_if(g.dragons.begin(),g.dragons.end(),[&](const Dragon& d){
          return std::find(g.trade_my_dragons.begin(),g.trade_my_dragons.end(),d.id)!=g.trade_my_dragons.end(); }),g.dragons.end());
        for(auto& kv:g.trade_my_items){ g.inventory[kv.first]-=kv.second; if(g.inventory[kv.first]<=0) g.inventory.erase(kv.first); }
        std::vector<std::string> got_names;
        for(auto& sid:g.trade_bot_species){ const Species* sp=find_species(sid); if(!sp) continue;
          Dragon d; d.id=g.next_id++; d.species=sp->id; d.name=sp->name; d.level=5; d.stage=1;
          d.habitat=-1; discover_species(sp->id); g.dragons.push_back(d); got_names.push_back(sp->name); }
        for(auto& kv:g.trade_bot_items) for(int i=0;i<kv.second;++i) add_item(kv.first);
        const BotInfo* bot=find_bot(g.trade_bot);
        g.trade_history.push_back(fmt::format("Trade fenêtre : {} ↔ {} avec {} (simulé, double acceptation)",
          given_names.empty()?"objets":given_names[0],got_names.empty()?"objets":got_names[0],bot?bot->name:"dresseur"));
        g.trades_done++; event_bump("trade",now); gain_player_xp(35);
        g.trade_active=false; g.trade_my_dragons.clear(); g.trade_my_items.clear();
        g.trade_bot_species.clear(); g.trade_bot_items.clear(); reset_accept();
        return respond(true,"Échange conclu en toute sécurité : pets et objets transférés, historique enregistré",now).dump();
      }
    }
    if(op=="era_travel"||op=="era_unlock"){
      int era=std::clamp(cmd.value("era",0),0,7);
      if(!g.era_unlocked[era]){
        if(era>0&&!g.era_unlocked[era-1]) return respond(false,fmt::format("Débloque d'abord l'ère {}",era_names()[era-1]),now).dump();
        if(g.player_level<era_required_level(era)) return respond(false,fmt::format("Niveau {} requis pour l'ère {}",era_required_level(era),era_names()[era]),now).dump();
        int64_t cost=era_unlock_cost(era);
        if(g.gold<cost) return respond(false,fmt::format("Il faut {} or pour ouvrir l'ère {}",cost,era_names()[era]),now).dump();
        g.gold-=cost; g.era_unlocked[era]=true; gain_player_xp(60+era*20);
      }
      g.current_era=era; event_bump("explore",now);
      return respond(true,fmt::format("Bienvenue dans l'ère {} : bâtiments, îles, donjons et artefacts changent de style",era_names()[era]),now).dump();
    }
    if(op=="museum_donate"){
      int total=0; for(auto& kv:g.artifacts) total+=kv.second;
      if(total<=0) return respond(false,"Aucun artefact : donjons, raids et défenses en rapportent",now).dump();
      g.artifacts.clear(); g.museum_donations+=total;
      int levels=int(g.museum_donations/5); g.museum_level=std::max(g.museum_level,1+levels);
      int gold=total*350; g.gold+=gold; gain_player_xp(total*20);
      return respond(true,fmt::format("{} artefact(s) exposés au musée : +{} or, musée niveau {}",total,gold,g.museum_level),now).dump();
    }
    if(op=="strategy_formation"){
      int slot=std::clamp(cmd.value("slot",0),0,5);
      if(cmd.contains("role")){
        static const char* roles[]={"Tank","Dégâts","Soin","Contrôle","Invocation","Vitesse"};
        std::string role=cmd.value("role",std::string("Tank")); bool valid=false;
        for(auto* r:roles)valid=valid||role==r;
        if(!valid)return respond(false,"Rôle de formation inconnu",now).dump();
        g.formation_roles[slot]=role;
        return respond(true,fmt::format("Position {} : rôle {}",slot+1,role),now).dump();
      }
      // Cycle vers le prochain dragon non déjà placé (bouton UI simple).
      std::vector<int> ids; for(auto& d:g.dragons)ids.push_back(d.id);
      if(ids.empty())return respond(false,"Aucun dragon à placer",now).dump();
      int current=g.formation_dragons[slot]; size_t start=0;
      for(size_t i=0;i<ids.size();++i)if(ids[i]==current)start=i+1;
      for(size_t k=0;k<ids.size();++k){int id=ids[(start+k)%ids.size()];bool used=false;
        for(int i=0;i<6;++i)if(i!=slot&&g.formation_dragons[i]==id)used=true;
        if(!used){g.formation_dragons[slot]=id;Dragon* d=find_dragon(id);
          return respond(true,fmt::format("{} placé en position {} ({})",d?d->name:"Dragon",slot+1,g.formation_roles[slot]),now).dump();}}
      return respond(false,"Tous tes dragons sont déjà en formation",now).dump();
    }
    if(op=="strategy_ai"){
      static const char* modes[]={"Équilibrée","Agressive","Défensive","Soin d'abord","Contrôle"};
      int idx=0; for(int i=0;i<5;++i)if(g.ai_mode==modes[i])idx=i;
      g.ai_mode=modes[(idx+1)%5];
      return respond(true,"IA de combat réglée : "+g.ai_mode,now).dump();
    }
    if(op=="skill_upgrade"){
      std::string id=cmd.value("id",std::string("mur_vivant")); const SkillInfo* found=nullptr;
      for(auto& sk:kSkills12)if(id==sk.id)found=&sk;
      if(!found)return respond(false,"Compétence inconnue",now).dump();
      int lvl=skill_level12(id); if(lvl>=999)return respond(false,"Compétence au maximum pratique",now).dump();
      int64_t cost=skill_cost12(*found,lvl);
      if(g.gold<cost)return respond(false,fmt::format("Il faut {} or pour {} niveau {}",cost,found->name,lvl+1),now).dump();
      g.gold-=cost; g.skill_levels[id]=lvl+1; gain_player_xp(18+lvl);
      return respond(true,fmt::format("{} niveau {} • effet +{}% • puissance formation {}",found->name,lvl+1,(lvl+1)*4,formation_power12()),now).dump();
    }
    if(op=="layout_save"||op=="layout_load"){
      std::string name=cmd.value("name",std::string("Défense"));
      if(name!="Défense"&&name!="Attaque"&&name!="Beauté")
        return respond(false,"Layout inconnu : Défense, Attaque ou Beauté",now).dump();
      Island* isl=find_island(g.current_island); if(!isl)return respond(false,"Île introuvable",now).dump();
      if(op=="layout_save"){
        json arr=json::array();
        for(auto& pl:isl->placements)arr.push_back({{"uid",pl.uid},{"fx",placement_fx(pl)},{"fy",placement_fy(pl)},{"rot",pl.rot}});
        g.layouts[name]=arr.dump();
        return respond(true,fmt::format("Layout {} sauvegardé ({} éléments, île {})",name,int(isl->placements.size()),isl->name),now).dump();
      }
      auto it=g.layouts.find(name);
      if(it==g.layouts.end())return respond(false,"Aucun layout "+name+" sauvegardé",now).dump();
      try{auto arr=json::parse(it->second);int moved=0;
        for(auto& pj:arr)for(auto& pl:isl->placements)if(pl.uid==pj.value("uid",-1)){
          pl.fx=pj.value("fx",placement_fx(pl));pl.fy=pj.value("fy",placement_fy(pl));
          pl.rot=std::clamp(pj.value("rot",0),0,3);normalize_placement_free(pl);moved++;}
        return respond(true,fmt::format("Layout {} appliqué : {} éléments replacés",name,moved),now).dump();
      }catch(...){return respond(false,"Layout illisible, rien n'a été déplacé",now).dump();}
    }
    if(op=="defense_test"){
      int wave=1+g.defense_tests%10;
      int enemy=420+wave*260+g.player_level*35;
      int mine=formation_power12()+kingdom_power();
      bool won=mine>=enemy; g.defense_tests++; if(won)g.defense_test_wins++;
      std::string line=fmt::format("Test défense vague {} : ta puissance {} contre {} — {}",
          wave,mine,enemy,won?"victoire, portes et tours ont tenu":"défaite simulée, rien n'est détruit");
      g.battle_replay.push_back(line);
      if(g.battle_replay.size()>20)g.battle_replay.erase(g.battle_replay.begin(),g.battle_replay.end()-20);
      if(won){int gold=300+wave*90;g.gold+=gold;gain_player_xp(25);
        return respond(true,line+fmt::format(" • +{} or",gold),now).dump();}
      return respond(true,line+" • renforce murs, tours, Tank et Soin",now).dump();
    }
    if(op=="simulation_advance"){
      int days=std::clamp(cmd.value("days",1),1,30);
      simulation_advance12(days,now);
      auto sim=simulation12_json(now);
      return respond(true,fmt::format("Monde simulé avancé de {} jour(s) : {}, {}, {}",
          days,sim.value("season",std::string("")),sim.value("weather",std::string("")),
          sim.value("migration",std::string(""))),now).dump();
    }
    if(op=="season_choice"){
      static const char* choices[]={"Équilibre","Production","Combat","Collection","Commerce"};
      int idx=0;for(int i=0;i<5;++i)if(g.season_choice==choices[i])idx=i;
      g.season_choice=choices[(idx+1)%5];
      return respond(true,"Priorité de saison : "+g.season_choice+" (les simulations s'y adaptent)",now).dump();
    }
    if(op=="building_speedup"){
      std::string id=cmd.value("id",std::string("murs"));
      auto it=g.construction_finish.find(id);
      if(it==g.construction_finish.end())return respond(false,"Aucun chantier en cours sur ce bâtiment",now).dump();
      int gems=std::max(1,int((it->second-now+299)/300));
      if(g.gems<gems)return respond(false,fmt::format("Il faut {} gemmes gagnées en jeu pour finir tout de suite",gems),now).dump();
      g.gems-=gems; it->second=now; complete_constructions(now);
      return respond(true,fmt::format("Chantier terminé avec {} gemme(s) : bâtiment niveau {} ({})",
          gems,kingdom_level(id),building_tier_name(kingdom_level(id))),now).dump();
    }
    if(op=="kingdom_upgrade"||op=="building_start_upgrade"){
      std::string id=cmd.value("id",std::string("murs")); const KingdomBuildingInfo* found=nullptr;
      for(auto& b:kKingdomBuildings) if(id==b.id) found=&b;
      if(!found) return respond(false,"Bâtiment du royaume inconnu",now).dump();
      if(g.construction_finish.count(id))
        return respond(false,fmt::format("{} est déjà en chantier ({} s restantes)",found->name,
            std::max<int64_t>(0,g.construction_finish.at(id)-now)),now).dump();
      if(int(g.construction_finish.size())>=worker_count())
        return respond(false,fmt::format("Tous tes {} ouvriers sont occupés : attends ou accélère un chantier",worker_count()),now).dump();
      int lvl=kingdom_level(id);
      if(id!="hotel_ville"&&lvl>=kingdom_level("hotel_ville")+5)
        return respond(false,"Améliore d'abord l'Hôtel de ville Leaf pour continuer ce bâtiment",now).dump();
      int64_t cost=kingdom_upgrade_cost(*found,lvl);
      if(g.gold<cost) return respond(false,fmt::format("Il faut {} or pour {} niveau {}",cost,found->name,lvl+1),now).dump();
      g.gold-=cost; int secs=construction_seconds(lvl);
      g.construction_finish[id]=now+secs; gain_player_xp(20+lvl);
      return respond(true,fmt::format("Chantier lancé : {} niveau {} dans {} s • palier {} → {} (plus grand, couleurs et toit changent)",
          found->name,lvl+1,secs,building_tier_name(lvl),building_tier_name(lvl+1)),now).dump();
    }
    if(op=="hero_upgrade"){
      std::string kind=cmd.value("kind",std::string("level"));
      int* target=kind=="level"?&g.hero_level:kind=="talent"?&g.hero_talent:kind=="equipment"?&g.hero_equipment:kind=="rune"?&g.hero_rune:nullptr;
      if(!target) return respond(false,"Amélioration de héros inconnue",now).dump();
      if(*target>=999) return respond(false,"Héros au maximum pratique",now).dump();
      int64_t cost=int64_t(std::min(50000000.0,std::max(100.0,300*std::pow(1.35,std::min(*target,80))*(1.0+*target*0.05))));
      if(g.gold<cost) return respond(false,fmt::format("Il faut {} or pour améliorer le héros ({})",cost,kind),now).dump();
      g.gold-=cost; (*target)++; gain_player_xp(25);
      return respond(true,fmt::format("Héros amélioré ({}) niveau {} • puissance du royaume {}",kind,*target,kingdom_power()),now).dump();
    }
    if(op=="defense_wave"){
      start_battle("defense",g.defense_wins*2+g.player_level,{});
      return respond(true,fmt::format("Vague de défense : tes murs, tours et héros (puissance {}) protègent le royaume",kingdom_power()),now).dump();
    }

    if(op=="bubble_blow"){
      int mult=bubble_multiplier_pct(now);
      int64_t gum=std::max<int64_t>(1,(8+g.player_level*2+g.bubble_size/25)*mult/100);
      int growth=1+bubble_enchant_level("taille")+(g.bubble_boost_until>now?2:0)+rng_int(3);
      g.bubble_gum+=gum; g.bubble_size+=growth; g.bubble_blows++;
      g.bubble_best=std::max(g.bubble_best,g.bubble_size);
      int64_t gold_gain=bubble_enchant_level("or")*3;
      if(gold_gain>0)g.gold+=gold_gain;
      int secret_pct=kBubbleWorlds[std::clamp(g.bubble_world,0,7)].secret_pct
          +std::min(5,bubble_enchant_level("chance"));
      std::string extra_msg;
      if(rng_int(1000)<secret_pct*3){ // œuf secret rare, chances affichées dans l'UI
        Egg e;e.id=g.next_id++;e.species=catalog()[rng_int(int(catalog().size()))].id;
        e.total=egg_seconds(find_species(e.species));e.ready_at=now+e.total;e.secret=true;
        e.shiny=rng_chance(12);g.eggs.push_back(e);discover_species(e.species);
        extra_msg=" • ŒUF SECRET trouvé dans la bulle !";
      }
      gain_player_xp(3);
      return respond(true,fmt::format("Bulle soufflée : +{} chewing-gum (x{}%), taille {} cm{}{}",
          gum,mult,g.bubble_size,gold_gain>0?fmt::format(" • +{} or",gold_gain):"",extra_msg),now).dump();
    }
    if(op=="bubble_world"){
      int id=std::clamp(cmd.value("id",0),0,7); auto& w=kBubbleWorlds[id];
      if(g.bubble_best<w.req_size)
        return respond(false,fmt::format("Il faut une bulle de {} cm pour {} (record {})",w.req_size,w.name,g.bubble_best),now).dump();
      g.bubble_world=id; event_bump("explore",now);
      return respond(true,fmt::format("Bienvenue : {} • multiplicateur x{}% • œuf secret {}%",
          w.name,w.mult_pct,w.secret_pct),now).dump();
    }
    if(op=="bubble_enchant"){
      std::string id=cmd.value("id",std::string("souffle")); const BubbleEnchantInfo* found=nullptr;
      for(auto& e:kBubbleEnchants)if(id==e.id)found=&e;
      if(!found)return respond(false,"Enchantement bulle inconnu",now).dump();
      int lvl=bubble_enchant_level(id);
      int64_t cost=int64_t(found->base_cost*std::pow(1.6,std::min(lvl,40)));
      if(g.bubble_gum<cost)return respond(false,fmt::format("Il faut {} chewing-gum pour {} niveau {}",cost,found->name,lvl+1),now).dump();
      g.bubble_gum-=cost; g.bubble_enchants[id]=lvl+1; gain_player_xp(12+lvl);
      return respond(true,fmt::format("{} niveau {} • multiplicateur bulle x{}%",found->name,lvl+1,bubble_multiplier_pct(now)),now).dump();
    }
    if(op=="bubble_potion"){
      std::string kind=cmd.value("kind",std::string("boost"));
      if(kind=="buy_boost"||kind=="buy_chance"){
        int64_t cost=kind=="buy_boost"?350:500;
        if(g.bubble_gum<cost)return respond(false,fmt::format("Il faut {} chewing-gum pour cette potion",cost),now).dump();
        g.bubble_gum-=cost; g.bubble_potions[kind=="buy_boost"?"boost":"chance"]++;
        return respond(true,"Potion bulle achetée et rangée",now).dump();
      }
      if(kind=="use_boost"){
        if(g.bubble_potions["boost"]<=0)return respond(false,"Aucune potion boost : achète-en une avec du chewing-gum",now).dump();
        g.bubble_potions["boost"]--; g.bubble_boost_until=now+600;
        return respond(true,"Potion boost : gains bulle x2 pendant 10 minutes",now).dump();
      }
      if(kind=="use_chance"){
        if(g.bubble_potions["chance"]<=0)return respond(false,"Aucune potion chance en réserve",now).dump();
        g.bubble_potions["chance"]--; g.egg_luck_charges+=3;
        return respond(true,"Potion chance : +3 charges de chance pour les œufs",now).dump();
      }
      return respond(false,"Potion bulle inconnue",now).dump();
    }
    if(op=="district_unlock"){
      int id=std::clamp(cmd.value("id",g.districts_unlocked),0,6);
      if(id<g.districts_unlocked)return respond(false,"District déjà débloqué",now).dump();
      if(id>g.districts_unlocked)return respond(false,"Débloque d'abord le district précédent (royaume qui grandit pas à pas)",now).dump();
      auto& d=kDistricts[id];
      if(g.player_level<d.req_level)return respond(false,fmt::format("Niveau {} requis pour {}",d.req_level,d.name),now).dump();
      if(g.gold<d.cost_gold||g.gems<d.cost_gems)
        return respond(false,fmt::format("Il faut {} or et {} gemmes gagnées en jeu pour {}",d.cost_gold,d.cost_gems,d.name),now).dump();
      g.gold-=d.cost_gold; g.gems-=d.cost_gems; g.districts_unlocked=id+1;
      gain_player_xp(60+id*30); journal_push(fmt::format("District débloqué : {} (royaume agrandi, bonus {}%)",d.name,d.bonus_pct));
      return respond(true,fmt::format("District débloqué : {} • ton royaume grandit en 3D • bonus global {}%",d.name,d.bonus_pct),now).dump();
    }
    if(op=="army_train"){
      int64_t cost=200+g.army_level*120;
      if(g.food<cost)return respond(false,fmt::format("Il faut {} nourriture pour entraîner l'armée niveau {}",cost,g.army_level+1),now).dump();
      g.food-=cost; g.army_level++; gain_player_xp(25);
      return respond(true,fmt::format("Armée de compagnons niveau {} • puissance d'attaque {}",g.army_level,attack_power13()),now).dump();
    }
    if(op=="spell_upgrade"){
      std::string id=cmd.value("id",std::string("meteore")); const SpellInfo* found=nullptr;
      for(auto& sp:kSpells13)if(id==sp.id)found=&sp;
      if(!found)return respond(false,"Sort inconnu",now).dump();
      int lvl=spell_level13(id);
      int64_t cost=int64_t(found->base_cost*std::pow(1.55,std::min(lvl,40)));
      if(g.gold<cost)return respond(false,fmt::format("Il faut {} or pour {} niveau {}",cost,found->name,lvl+1),now).dump();
      g.gold-=cost; g.spell_levels[id]=lvl+1; gain_player_xp(20+lvl);
      return respond(true,fmt::format("{} niveau {} • puissance d'attaque {}",found->name,lvl+1,attack_power13()),now).dump();
    }
    if(op=="raid_attack13"){
      const BotInfo* bot=find_bot(cmd.value("bot_id",std::string("lina")));
      if(!bot)return respond(false,"Adversaire simulé introuvable",now).dump();
      std::string scope=cmd.value("scope",std::string("world"));
      if(scope!="world"&&scope!="guild"&&scope!="revenge")
        return respond(false,"Portée d'attaque inconnue : world, guild ou revenge",now).dump();
      size_t bot_index=0;for(size_t i=0;i<bot_catalog().size();++i)if(bot_catalog()[i].id==bot->id)bot_index=i;
      if(((now/3600+int(bot_index))%17)==0)
        return respond(false,fmt::format("Le royaume simulé de {} a un bouclier de paix actif : choisis un autre adversaire",bot->name),now).dump();
      int lv=bot_level(*bot,now);
      int defense=260+lv*62+int(bot_index%7)*45+(g.bot_xp.count(bot->id)?g.bot_xp.at(bot->id)/4:0);
      int mine=attack_power13();
      int roll=rng_int(21)-10; // ±10% de bataille, annoncé dans le replay
      int effective=mine*(100+roll)/100;
      int stars=effective>=defense*13/10?3:effective>=defense?2:effective>=defense*3/4?1:0;
      int64_t loot_gold=stars>0?(600+lv*110)*stars/3:0;
      int64_t loot_food=stars>0?(150+lv*30)*stars/3:0;
      int64_t loot_gum=stars>0?(80+lv*18)*stars/3:0;
      int trophies=stars>0?8+lv+stars*4:-5;
      g.gold+=loot_gold; g.food+=loot_food; g.bubble_gum+=loot_gum;
      g.raid_loot_gold+=loot_gold; g.raid_stars+=stars;
      g.trophies=std::max(0,g.trophies+trophies);
      g.league_points=std::max(0,g.league_points+(stars>0?stars*18+lv:-8));
      if(stars>0){g.raid_wins++;g.shield_until=now+4*3600;}else g.raid_losses++;
      if(scope=="guild"){int wp=stars*40+lv*2;g.war_attack_points+=wp;g.guild_war_points+=wp;g.guild_xp+=stars*15;
        if(stars>=2)g.guild_war_wins++;}
      if(scope=="revenge"){
        g.revenge_targets.erase(std::remove(g.revenge_targets.begin(),g.revenge_targets.end(),std::string(bot->id)),g.revenge_targets.end());
      }else if(stars==0){
        if(std::find(g.revenge_targets.begin(),g.revenge_targets.end(),std::string(bot->id))==g.revenge_targets.end())
          g.revenge_targets.push_back(bot->id);
        if(g.revenge_targets.size()>12)g.revenge_targets.erase(g.revenge_targets.begin());
      }
      std::string line=fmt::format("Attaque {} contre {} ({}) : puissance {} ({}%) vs défense {} — {} étoile(s), butin {} or/{} nourriture/{} chewing-gum (simulé)",
          scope=="guild"?"de guerre de guilde":scope=="revenge"?"revanche":"mondiale",
          bot->name,bot->guild,mine,roll,defense,stars,loot_gold,loot_food,loot_gum);
      g.battle_replay.push_back(line);
      if(g.battle_replay.size()>20)g.battle_replay.erase(g.battle_replay.begin(),g.battle_replay.end()-20);
      g.raid_history.push_back(line);
      if(g.raid_history.size()>30)g.raid_history.erase(g.raid_history.begin(),g.raid_history.end()-30);
      gain_player_xp(stars>0?35:12); event_bump("battle",now);
      return respond(stars>0,line+fmt::format(" • ligue {} ({} pts){}",league_name13(g.league_points),
          g.league_points,stars>0?" • bouclier 4 h":" • revanche disponible, aucun dragon perdu"),now).dump();
    }

    if(op=="island_expand"){
      int next=g.island_ring+1;
      if(next>6)return respond(false,"Île déjà au maximum : Île Géante Capitale (220%)",now).dump();
      auto& r=kIslandRings[next];
      if(g.player_level<r.req_level)return respond(false,fmt::format("Niveau {} requis pour {} (tu es niveau {})",r.req_level,r.name,g.player_level),now).dump();
      if(g.gold<r.gold||g.wood<r.wood||g.stone<r.stone)
        return respond(false,fmt::format("Il faut {} or, {} bois et {} pierre pour {} (tu as {}/{}/{})",r.gold,r.wood,r.stone,r.name,g.gold,g.wood,g.stone),now).dump();
      g.gold-=r.gold;g.wood-=r.wood;g.stone-=r.stone;g.island_ring=next;
      gain_player_xp(80+next*40);
      journal_push(fmt::format("Île agrandie : {} (taille {}%)",r.name,r.size_pct));
      return respond(true,fmt::format("🏝️ Île agrandie : {} • taille {}% • nouvelles parcelles en 3D, déplace tes bâtiments librement",r.name,r.size_pct),now).dump();
    }
    if(op=="terraform"){
      std::string id=cmd.value("id",std::string("plage"));const TerraformInfo* f=nullptr;
      for(auto& t:kTerraform)if(id==t.id)f=&t;
      if(!f)return respond(false,"Terraformage inconnu",now).dump();
      int lvl=terraform_level(id);
      int64_t cg=int64_t(f->gold*std::pow(1.7,std::min(lvl,30)));
      int64_t cw=int64_t(f->wood*std::pow(1.6,std::min(lvl,30)));
      int64_t cs=int64_t(f->stone*std::pow(1.6,std::min(lvl,30)));
      if(g.gold<cg||g.wood<cw||g.stone<cs)
        return respond(false,fmt::format("Il faut {} or, {} bois, {} pierre pour {} niveau {}",cg,cw,cs,f->name,lvl+1),now).dump();
      g.gold-=cg;g.wood-=cw;g.stone-=cs;g.terraform_levels[id]=lvl+1;
      gain_player_xp(15+lvl*2);
      return respond(true,fmt::format("{} niveau {} • bonus île total {}%",f->name,lvl+1,island_bonus_pct()),now).dump();
    }
    if(op=="idle_fight"){
      int mine=idle_power14(),enemy=idle_enemy_power();
      int win=std::clamp(50+(mine-enemy)/14,5,97);
      bool boss=g.idle_wave>=5;
      bool victory=rng_int(100)<win;
      int64_t gold=0,food=0;int xp=0;
      if(victory){
        gold=(90+g.idle_stage*22+g.idle_wave*15)*(boss?4:1)*(100+island_bonus_pct())/100;
        food=(25+g.idle_stage*5)*(boss?3:1);
        xp=(boss?60:18)+g.idle_stage/2+talent_level("sagesse")*2;
        g.gold+=gold;g.food+=food;
        if(boss){g.idle_boss_wins++;g.gems+=2+g.idle_stage/10;g.idle_stage++;g.idle_wave=1;}
        else g.idle_wave++;
        gain_player_xp(xp);event_bump("battle",now);
        return respond(true,fmt::format("{} Stage {} vague {} gagnée ({}% annoncé) : +{} or, +{} nourriture, +{} XP{}",boss?"👑 BOSS VAINCU !":"⚔️",g.idle_stage,boss?5:g.idle_wave-1,win,gold,food,xp,boss?" • gemmes gagnées, stage suivant ouvert":""),now).dump();
      }
      gain_player_xp(6);
      return respond(false,fmt::format("Vague repoussée ({}% annoncé, puissance {} vs {}) : forge ton équipement, monte tes talents ou reviens plus fort — aucun dragon perdu",win,mine,enemy),now).dump();
    }
    if(op=="idle_auto"){g.idle_auto=!g.idle_auto;
      return respond(true,g.idle_auto?"Mode auto activé : tes pets enchaînent les vagues quand tu appuies sur Combattre":"Mode auto désactivé : tu choisis chaque vague",now).dump();}
    if(op=="gear_forge"){
      std::string id=cmd.value("id",std::string("arme"));const GearInfo* f=nullptr;
      for(auto& e:kGear)if(id==e.id)f=&e;
      if(!f)return respond(false,"Équipement inconnu",now).dump();
      int lvl=gear_level(id);
      int64_t cost=int64_t(f->base_cost*std::pow(1.55,std::min(lvl,40)));
      if(g.gold<cost)return respond(false,fmt::format("Il faut {} or pour forger {} niveau {}",cost,f->name,lvl+1),now).dump();
      g.gold-=cost;g.gear_levels[id]=lvl+1;gain_player_xp(14+lvl);
      return respond(true,fmt::format("🔨 {} niveau {} ({}) • puissance idle {}",f->name,lvl+1,gear_rarity(lvl+1),idle_power14()),now).dump();
    }
    if(op=="talent14_up"){
      std::string id=cmd.value("id",std::string("force"));const TalentInfo* f=nullptr;
      for(auto& t:kTalents)if(id==t.id)f=&t;
      if(!f)return respond(false,"Talent inconnu",now).dump();
      int lvl=talent_level(id);
      int64_t cost=int64_t(180*std::pow(1.6,std::min(lvl,40)));
      if(g.gold<cost)return respond(false,fmt::format("Il faut {} or pour {} niveau {}",cost,f->name,lvl+1),now).dump();
      g.gold-=cost;g.talent_levels[id]=lvl+1;gain_player_xp(12+lvl);
      return respond(true,fmt::format("{} niveau {} • puissance idle {}",f->name,lvl+1,idle_power14()),now).dump();
    }
    if(op=="offline_claim"){
      int64_t gold=offline_pending_gold(now);
      if(gold<=0)return respond(false,"Coffre hors ligne vide : reviens dans au moins 15 minutes",now).dump();
      int64_t food=gold/4;g.gold+=gold;g.food+=food;g.offline_last_claim=now;
      gain_player_xp(20);
      return respond(true,fmt::format("🎁 Coffre de retour : +{} or, +{} nourriture (plafond 12 h, aucun dragon perdu pendant ton absence)",gold,food),now).dump();
    }
    if(op=="prestige"){
      if(g.idle_stage<30)return respond(false,fmt::format("Prestige dès le stage 30 (tu es au stage {})",g.idle_stage),now).dump();
      int rep=g.idle_stage/10;g.reputation+=rep;g.prestige_count++;
      int64_t gems=10+g.prestige_count*5;g.gems+=gems;
      g.idle_stage=1;g.idle_wave=1;gain_player_xp(100);
      journal_push(fmt::format("Prestige {} : +{} réputation",g.prestige_count,rep));
      return respond(true,fmt::format("👑 Prestige {} : +{} réputation permanente, +{} gemmes, stages relancés plus fort — dragons, titres et équipements conservés",g.prestige_count,rep,gems),now).dump();
    }
    if(op=="daily14_claim"){
      int64_t day=now/86400;
      if(g.daily14_day==day)return respond(false,"Quête du jour déjà réclamée : reviens demain",now).dump();
      g.daily14_day=day;
      int64_t gold=300+g.player_level*40;g.gold+=gold;g.food+=120;g.wood+=60;g.stone+=40;g.gems+=3;
      gain_player_xp(40);
      return respond(true,fmt::format("📅 Quête du jour : +{} or, +120 nourriture, +60 bois, +40 pierre, +3 gemmes",gold),now).dump();
    }
    if(op=="village_build"){
      std::string id=cmd.value("id",std::string("maison"));const VillageInfo* f=nullptr;
      for(auto& v:kVillage)if(id==v.id)f=&v;
      if(!f)return respond(false,"Bâtiment de village inconnu",now).dump();
      int n=village_count(id);
      int64_t cg=int64_t(f->gold*std::pow(1.45,std::min(n,30)));
      int64_t cw=int64_t(f->wood*std::pow(1.4,std::min(n,30)));
      int64_t cs=int64_t(f->stone*std::pow(1.4,std::min(n,30)));
      if(g.gold<cg||g.wood<cw||g.stone<cs)
        return respond(false,fmt::format("Il faut {} or, {} bois, {} pierre pour {} n°{}",cg,cw,cs,f->name,n+1),now).dump();
      g.gold-=cg;g.wood-=cw;g.stone-=cs;g.village_counts[id]=n+1;
      if(id=="maison")g.villagers=std::min(village_capacity(),g.villagers+2);
      gain_player_xp(18+n*2);
      return respond(true,fmt::format("{} construit ({} au total) • villageois {}/{} • bonheur {}%",f->name,n+1,g.villagers,village_capacity(),village_happiness()),now).dump();
    }
    if(op=="village_job"){
      std::string id=cmd.value("id",std::string("fermier"));
      static const char* jobs[]={"fermier","bucheron","mineur","artisan","marchand"};
      bool ok=false;for(auto j:jobs)if(id==j)ok=true;
      if(!ok)return respond(false,"Métier inconnu",now).dump();
      int assigned=0;for(auto j:jobs)assigned+=village_job(j);
      if(assigned>=g.villagers)return respond(false,fmt::format("Tous tes {} villageois ont déjà un métier : construis des maisons",g.villagers),now).dump();
      g.village_jobs[id]=village_job(id)+1;
      return respond(true,fmt::format("Villageois assigné : {} ({} au total, {}/{} assignés)",id,g.village_jobs[id],assigned+1,g.villagers),now).dump();
    }
    if(op=="village_collect"){
      int64_t elapsed=g.village_last_collect<=0?3600:std::max<int64_t>(0,now-g.village_last_collect);
      int64_t minutes=std::clamp<int64_t>(elapsed/60,15,480);
      double hours=minutes/60.0;
      int happy=village_happiness();
      int64_t food=int64_t(hours*(village_count("ferme")*26+village_job("fermier")*14+terraform_level("riviere")*8)*(100+happy)/100);
      int64_t wood=int64_t(hours*(village_job("bucheron")*16+terraform_level("foret")*6+4));
      int64_t stone=int64_t(hours*(village_job("mineur")*12+terraform_level("falaise")*5+2));
      int64_t tools=int64_t(hours*(village_count("atelier")*5+village_job("artisan")*4));
      int64_t wood_used=std::min(g.wood+wood,tools*2);
      int64_t gold=int64_t(hours*(village_count("marche")*34+village_job("marchand")*18+(happy/12+village_count("marche")*2)*6));
      g.food+=food;g.wood+=wood-wood_used;g.stone+=stone;g.tools+=tools;g.gold+=gold;
      g.village_last_collect=now;g.village_collected++;
      if(happy>=65&&g.villagers<village_capacity())g.villagers++;
      gain_player_xp(16);
      return respond(true,fmt::format("🧺 Collecte du village ({} min, bonheur {}%) : +{} nourriture, +{} bois, +{} pierre, +{} outils, +{} or • villageois {}/{}",minutes,happy,food,wood-wood_used,stone,tools,gold,g.villagers,village_capacity()),now).dump();
    }
    if(op=="mode_play"){
      std::string id=cmd.value("id",std::string("capture"));const ModeInfo* f=nullptr;
      for(auto& m:kModes14)if(id==m.id)f=&m;
      if(!f)return respond(false,"Mode inconnu",now).dump();
      int lvl=mode_level(id);
      int64_t cost=15+lvl*4;
      if(g.food<cost)return respond(false,fmt::format("Il faut {} nourriture pour {}",cost,f->name),now).dump();
      g.food-=cost;g.mode_plays++;
      int req=f->req_power+lvl*35;
      int win=std::clamp(55+(idle_power14()-req)/16,5,97);
      bool victory=rng_int(100)<win;
      std::string extra;
      if(id=="peche"){
        int cm=12+rng_int(90)+lvl*3;
        g.mode_extra["poissons"]++;
        g.mode_extra["poisson_record"]=std::max(g.mode_extra["poisson_record"],cm);
        extra=fmt::format(" • poisson de {} cm (record {} cm, {} poissons)",cm,g.mode_extra["poisson_record"],g.mode_extra["poissons"]);
      }
      if(id=="alchimie"&&victory&&rng_chance(45)){g.mode_extra["recettes"]++;
        extra=fmt::format(" • nouvelle recette découverte ({} au total)",g.mode_extra["recettes"]);}
      if(id=="capture"&&victory&&rng_chance(18)){
        Egg e;e.id=g.next_id++;e.species=catalog()[rng_int(int(catalog().size()))].id;
        e.total=egg_seconds(find_species(e.species));e.ready_at=now+e.total;e.secret=true;
        e.shiny=rng_chance(10);g.eggs.push_back(e);discover_species(e.species);
        extra+=" • œuf de créature capturée ajouté à tes œufs !";
      }
      if(id=="histoire"||id=="roi"){
        int choice=std::clamp(cmd.value("choice",0),0,2);
        static const char* outcomes[]={"tu aides le village : bonheur et réputation montent",
          "tu gardes le trésor : l'or rentre, les villageois murmurent",
          "tu renforces l'armée : la défense du royaume grandit"};
        extra=std::string(" • ")+outcomes[choice];
        if(choice==0)g.reputation+=1;
      }
      if(!victory){gain_player_xp(5);
        return respond(false,fmt::format("{} : essai repoussé ({}% annoncé){} — aucun dragon perdu, réessaie plus fort",f->name,win,extra),now).dump();}
      g.mode_levels[id]=lvl+1;g.mode_wins[id]++;pass30_add(10,now); // 30.0 passe de saison
      int64_t gold=(140+lvl*45)*(100+island_bonus_pct())/100;
      int64_t food=30+lvl*8;g.gold+=gold;g.food+=food;
      if(lvl%5==4)g.gems+=2;
      gain_player_xp(16+lvl);event_bump("explore",now);
      return respond(true,fmt::format("{} niveau {} réussi ({}% annoncé) : +{} or, +{} nourriture{}",f->name,lvl+1,win,gold,food,extra),now).dump();
    }
    if(op=="quiz_answer"){
      int choice=std::clamp(cmd.value("choice",0),0,2);
      int qi=quiz30_index(now); // 30.0 : 24 questions
      g.mode_plays++;
      if(choice!=kQuiz30[qi].answer){ g.quiz30_streak=0;
        return respond(false,"Mauvaise réponse au quiz du monde : série perdue, la question change, réessaie !",now).dump(); }
      g.quiz30_streak++; g.quiz30_best_streak=std::max(g.quiz30_best_streak,g.quiz30_streak);
      g.mode_levels["quiz"]++;g.mode_wins["quiz"]++;
      int64_t gold=180+mode_level("quiz")*30+std::min(200,g.quiz30_streak*20); // bonus de série
      g.gold+=gold;gain_player_xp(22);pass30_add(5,now);
      return respond(true,fmt::format("🌍 Bonne réponse ! +{} or • série {} • quiz niveau {}",gold,g.quiz30_streak,mode_level("quiz")),now).dump();
    }


    // ---- Leaf of Legend 30.0 : nouveaux modes/fonctionnalités ----
    if(op=="daily_dungeon30"){
      int64_t day=now/86400;
      if(g.dd30_day!=day){ g.dd30_day=day; g.dd30_attempts=0; }
      if(g.dd30_attempts>=3)
        return respond(false,"Donjon quotidien terminé pour aujourd'hui (3/3) : nouvel élément demain, voir le calendrier",now).dump();
      int attempt=g.dd30_attempts;
      int64_t cost=25+attempt*15;
      if(g.food<cost) return respond(false,fmt::format("Il faut {} nourriture pour le donjon quotidien",cost),now).dump();
      int element=dd30_element(now), win=dd30_win_pct(now);
      g.food-=cost; g.dd30_attempts++; g.mode_plays++;
      if(rng_int(100)>=win){ int64_t consolation=40+attempt*20; g.gold+=consolation; gain_player_xp(6);
        return respond(false,fmt::format("🗝️ Donjon {} : essai {}/3 repoussé ({}% annoncé) • +{} or de consolation, aucun dragon perdu",
          kElements[element].name,g.dd30_attempts,win,consolation),now).dump(); }
      g.dd30_wins_total++; g.dungeons_won++;
      int64_t gold=(350+attempt*220+g.player_level*15)*(100+island_bonus_pct())/100;
      int frags=3+attempt*2; g.element_fragments[element]+=frags;
      g.universal_fragments+=2+attempt;
      int gems=attempt==2?3:0; g.gems+=gems; g.gold+=gold;
      gain_player_xp(30+attempt*10); event_bump("dungeon",now); pass30_add(15,now);
      return respond(true,fmt::format("🗝️ Donjon quotidien {} réussi ({}/3, {}% annoncé) : +{} or, +{} fragments {}, +{} fragments universels{}",
        kElements[element].name,g.dd30_attempts,win,gold,frags,kElements[element].name,2+attempt,
        gems?fmt::format(", +{} gemmes (3e victoire du jour !)",gems):std::string("")),now).dump();
    }
    if(op=="endless_tower30"){
      int floor=tower30_next_floor();
      int64_t cost=12+floor;
      if(g.food<cost) return respond(false,fmt::format("Il faut {} nourriture pour monter à l'étage {}",cost,floor),now).dump();
      int win=tower30_win_pct(floor); bool boss=tower30_is_boss(floor);
      g.food-=cost; g.mode_plays++;
      if(rng_int(100)>=win){
        int back=g.tower30_checkpoint; g.tower30_floor=back; gain_player_xp(8);
        return respond(false,fmt::format("♜ Tour infinie : étage {} repoussé ({}% annoncé, {}) — retour au palier {}, record {} conservé, aucun dragon perdu",
          floor,win,tower30_modifier(floor),back,g.tower30_best),now).dump(); }
      g.tower30_floor=floor; g.tower30_best=std::max(g.tower30_best,floor); g.tower30_wins++;
      g.tower30_checkpoint=floor/10*10;
      g.mode_levels["tour_conquete"]=std::max(mode_level("tour_conquete"),floor);
      int64_t gold=(120+floor*35)*(100+island_bonus_pct())/100;
      if((floor-1)%5==2) gold*=2; // cristaux d'or
      int64_t food=(floor-1)%5==3?60+floor*2:15+floor;
      int gems=floor%5==0?2:0;
      g.gold+=gold; g.food+=food; g.gems+=gems;
      std::string extra;
      if(boss){ g.orbs+=5; g.universal_fragments+=10; extra=" • BOSS vaincu : +5 orbes, +10 fragments universels, nouveau palier de reprise !"; }
      gain_player_xp((floor-1)%5==4?40+floor:18+floor); pass30_add(10,now);
      return respond(true,fmt::format("♜ Tour infinie : étage {} franchi ({}% annoncé, {}) : +{} or, +{} nourriture{}{} • record {}",
        floor,win,tower30_modifier(floor),gold,food,gems?fmt::format(", +{} gemmes",gems):std::string(""),extra,g.tower30_best),now).dump();
    }
    if(op=="season_pass_claim30"){
      pass30_roll(now);
      int tier=cmd.value("tier",0);
      if(tier<1||tier>30) return respond(false,"Palier de passe inconnu (1 à 30)",now).dump();
      if(std::find(g.pass30_claimed.begin(),g.pass30_claimed.end(),tier)!=g.pass30_claimed.end())
        return respond(false,fmt::format("Palier {} déjà récupéré cette saison",tier),now).dump();
      if(g.pass30_points<tier*100)
        return respond(false,fmt::format("Passe de saison : {} points, il en faut {} pour le palier {} (joue les modes pour en gagner)",
          g.pass30_points,tier*100,tier),now).dump();
      g.pass30_claimed.push_back(tier);
      std::string reward=pass30_grant(tier); gain_player_xp(15);
      return respond(true,fmt::format("🎟️ Passe de saison palier {} : {} !",tier,reward),now).dump();
    }
    if(op=="achievement_claim30"){
      std::string id=cmd.value("id",std::string(""));
      for(auto& a:kAchievements30) if(id==a.id){
        if(std::find(g.achievements30_claimed.begin(),g.achievements30_claimed.end(),id)!=g.achievements30_claimed.end())
          return respond(false,fmt::format("Succès « {} » déjà récupéré",a.name),now).dump();
        int64_t value=achievement30_value(id);
        if(value<a.goal)
          return respond(false,fmt::format("Succès « {} » : {}/{} — {}",a.name,value,a.goal,a.desc),now).dump();
        g.achievements30_claimed.push_back(id);
        g.gold+=a.gold; g.gems+=a.gems; pass30_add(20,now); gain_player_xp(20);
        return respond(true,fmt::format("🏆 Succès « {} » : +{} or, +{} gemmes !",a.name,a.gold,a.gems),now).dump();
      }
      return respond(false,"Succès inconnu",now).dump();
    }
    if(op=="element_collection_claim30"){
      int element=std::clamp(cmd.value("element",-1),0,9);
      int tier=cmd.value("tier",0);
      bool valid_tier=false; for(int t:kElementCollTiers) valid_tier=valid_tier||t==tier;
      if(cmd.value("element",-1)<0||cmd.value("element",-1)>9||!valid_tier)
        return respond(false,"Collection par élément : élément ou palier inconnu",now).dump();
      std::string key=fmt::format("{}:{}",element,tier);
      if(std::find(g.element_coll30_claimed.begin(),g.element_coll30_claimed.end(),key)!=g.element_coll30_claimed.end())
        return respond(false,fmt::format("Collection {} palier {} déjà récupérée",kElements[element].name,tier),now).dump();
      int discovered=element_discovered30(element);
      if(discovered<tier)
        return respond(false,fmt::format("Collection {} : {}/{} espèces découvertes pour ce palier",
          kElements[element].name,discovered,tier),now).dump();
      g.element_coll30_claimed.push_back(key);
      int frags=5+tier/5; g.element_fragments[element]+=frags;
      int orbs=tier>=60?5:tier>=30?3:1; g.orbs+=orbs;
      int gems=tier>=100?5:0; g.gems+=gems;
      pass30_add(15,now); gain_player_xp(20);
      return respond(true,fmt::format("📚 Collection {} : {} espèces ! +{} fragments {}, +{} orbes{}",
        kElements[element].name,tier,frags,kElements[element].name,orbs,
        gems?fmt::format(", +{} gemmes",gems):std::string("")),now).dump();
    }
    if(op=="fishing_cast30"){
      int quality=std::clamp(cmd.value("quality",0),0,100); // timing du joueur (jauge Java)
      if(g.food<5) return respond(false,"Il faut 5 nourriture comme appât",now).dump();
      static const char* weathers[]={"Clair","Pluie","Tempête","Brume","Aurore","Neige"};
      std::string weather=weathers[(now/3600)%6];
      int weather_bonus=weather=="Pluie"?8:weather=="Aurore"?5:0;
      g.food-=5; g.fish30_casts++; g.mode_plays++;
      int roll=quality+weather_bonus+rng_int(31)-10;
      int rarity=roll>=95?4:roll>=82?3:roll>=65?2:roll>=45?1:0;
      std::vector<const Fish30*> pool;
      for(auto& f:kFish30) if(f.rarity==rarity) pool.push_back(&f);
      const Fish30* fish=pool[rng_int(int(pool.size()))];
      int cm=fish->base_cm+quality/2+rng_int(20);
      bool is_new=g.fish30_collection.count(fish->id)==0;
      g.fish30_collection[fish->id]++;
      g.fish30_best_cm=std::max(g.fish30_best_cm,cm);
      g.mode_extra["poissons"]++;
      g.mode_extra["poisson_record"]=std::max(g.mode_extra["poisson_record"],cm);
      g.mode_levels["peche"]=std::max(mode_level("peche"),int(g.fish30_collection.size()));
      int64_t gold=fish->gold+cm; g.gold+=gold;
      int gems=is_new&&rarity>=2?2:0; g.gems+=gems;
      gain_player_xp(8+rarity*6); pass30_add(4,now);
      static const char* rarity_labels[]={"commun","peu commun","rare","épique","LÉGENDAIRE"};
      return respond(true,fmt::format("🎣 {} {} de {} cm (timing {}%{}) : +{} or{}{} • collection {}/12, record {} cm",
        fish->name,rarity_labels[rarity],cm,quality,
        weather_bonus?fmt::format(", météo {} +{}",weather,weather_bonus):std::string(""),
        gold,is_new?" • NOUVELLE espèce !":"",gems?fmt::format(", +{} gemmes",gems):std::string(""),
        int(g.fish30_collection.size()),g.fish30_best_cm),now).dump();
    }
    if(op=="companion_care30"){
      Dragon* d=companion30();
      if(!d) return respond(false,"Aucun familier désigné : choisis un compagnon dans tes pets",now).dump();
      int64_t day=now/86400;
      if(g.companion30_care_day!=day){ g.companion30_care_day=day; g.companion30_cares_today=0; }
      if(g.companion30_cares_today>=6)
        return respond(false,fmt::format("{} a eu ses 6 soins du jour : reviens demain",d->name),now).dump();
      std::string action=cmd.value("action",std::string("play"));
      int bond_gain=0; std::string what;
      if(action=="feed"){ if(g.food<20) return respond(false,"Il faut 20 nourriture pour nourrir ton familier",now).dump();
        g.food-=20; bond_gain=6; what="mange avec appétit"; }
      else if(action=="train"){ if(g.food<35) return respond(false,"Il faut 35 nourriture pour l'entraînement du familier",now).dump();
        g.food-=35; bond_gain=10; d->xp+=25; what="s'entraîne (+25 XP pet)"; }
      else if(action=="play"){ if(g.gold<30) return respond(false,"Il faut 30 or pour jouer avec ton familier",now).dump();
        g.gold-=30; bond_gain=4; what="joue partout dans le royaume"; }
      else return respond(false,"Soin inconnu : feed, play ou train",now).dump();
      d->bond=std::min(200,d->bond+bond_gain);
      g.companion30_cares_today++; g.companion30_cares_total++;
      gain_player_xp(6); pass30_add(3,now);
      return respond(true,fmt::format("🐾 {} {} : lien {}/200 (niveau {}, +{}% XP joueur) • soins restants aujourd'hui : {}",
        d->name,what,d->bond,companion30_bond_level(),companion30_bond_level(),
        6-g.companion30_cares_today),now).dump();
    }


    // ---- Leaf of Legend 32.0 : résultats des jeux jouables visibles ----
    if(op=="play32_result"){
      std::string id=cmd.value("id",std::string(""));
      const Play32Info* f=find_play32(id);
      if(!f) return respond(false,"Jeu 32.0 inconnu",now).dump();
      int score=std::clamp(cmd.value("score",0),0,100000);
      bool win=cmd.value("win",0)!=0;
      int plays_before=play32_count(g.plays32,id);
      int wins_before=play32_count(g.wins32,id);
      int best_before=play32_count(g.best32,id);
      bool new_best=score>best_before;
      g.plays32[id]=plays_before+1;
      if(win) g.wins32[id]=wins_before+1;
      if(new_best) g.best32[id]=score;
      g.mode_plays++;
      // Lien avec les anciens modes : la carte 14/31 avance par le vrai jeu.
      std::string old_id=cmd.value("old_id",std::string(""));
      for(auto& m:kModes14) if(old_id==m.id){
        if(win){ g.mode_levels[old_id]=mode_level(old_id)+1; g.mode_wins[old_id]++; }
        break; }
      std::string old_feature=cmd.value("old_feature",std::string(""));
      if(find_feature31(old_feature)) g.counts31[old_feature]++;
      if(id=="td32") g.td32_best_wave=std::max(g.td32_best_wave,
          std::clamp(cmd.value("wave",0),0,100000));
      int64_t gold=std::min<int64_t>(900,(f->base_gold+score/8)*(100+loot_bonus31_pct())/100);
      if(!win) gold/=2;
      int64_t food=std::min<int64_t>(140,20+score/40);
      int gems=(win&&(wins_before==0||new_best))?2:0;
      int orbs=(id=="capture32"&&win)?3:0;
      int frags=(score>=800)?3:0;
      g.gold+=gold; g.food+=food; g.gems+=gems; g.orbs+=orbs;
      g.universal_fragments+=frags;
      gain_player_xp(win?24:10); pass30_add(win?8:3,now);
      event_bump("explore",now);
      return respond(true,fmt::format("{} {} : score {}{} • +{} or, +{} nourriture{}{}{} • parties {}, victoires {}, record {}",
        f->name,win?"réussi":"terminé",score,new_best?" (nouveau record !)":"",gold,food,
        gems?fmt::format(", +{} gemmes",gems):std::string(""),
        orbs?fmt::format(", +{} orbes",orbs):std::string(""),
        frags?fmt::format(", +{} fragments universels",frags):std::string(""),
        g.plays32[id],g.wins32[id],g.best32[id]),now).dump();
    }
    if(op=="arena32_result"){
      std::string battle_id=cmd.value("battle_id",std::string(""));
      if(battle_id.empty()||battle_id.size()>80)
        return respond(false,"Arène : identifiant de bataille manquant",now).dump();
      if(std::find(g.arena32_claimed.begin(),g.arena32_claimed.end(),battle_id)
          !=g.arena32_claimed.end())
        return respond(false,"Arène : coffre de cette bataille déjà récupéré",now).dump();
      int pc=std::clamp(cmd.value("player_crowns",0),0,3);
      int ec=std::clamp(cmd.value("enemy_crowns",0),0,3);
      int outcome=std::clamp(cmd.value("outcome",0),-1,1); // 1 victoire, 0 nul, -1 défaite
      bool clan=cmd.value("clan",0)!=0;
      g.arena32_claimed.push_back(battle_id);
      if(g.arena32_claimed.size()>60)
        g.arena32_claimed.erase(g.arena32_claimed.begin(),g.arena32_claimed.end()-60);
      record47_update("arena_crowns_best",pc); // 47 record couronnes
      int crowns_before=g.arena32_crowns;
      g.arena32_crowns+=pc;
      int chests_opened=g.arena32_crowns/10-crowns_before/10;
      g.arena32_chests+=chests_opened;
      int delta=outcome>0?24+6*pc:outcome<0?-(12-3*pc):6;
      std::string league_name_before=arena32_league_name(g.arena32_trophies);
      g.arena32_trophies=std::max(0,g.arena32_trophies+delta);
      if(outcome>0){ g.arena32_wins++; g.arena32_streak++;
        g.arena32_best_streak=std::max(g.arena32_best_streak,g.arena32_streak); }
      else if(outcome<0){ g.arena32_losses++; g.arena32_streak=0; }
      else { g.arena32_draws++; g.arena32_streak=0; }
      g.plays32["arene32"]++; if(outcome>0) g.wins32["arene32"]++;
      g.best32["arene32"]=std::max(g.best32["arene32"],pc*100+g.arena32_trophies/10);
      g.mode_plays++; g.crowns15+=pc; if(pc>0) g.chest_ready15=true;
      g.league_points+=std::max(0,delta);
      if(clan&&outcome>0){ g.war_attack_points+=40; g.clan_attacks_used15++; }
      int64_t gold=(outcome>0?220+110*pc:outcome<0?60+30*pc:120+40*pc)
          *(100+loot_bonus31_pct())/100;
      int64_t food=30+20*pc;
      int gems=chests_opened*5+(outcome>0&&pc==3?2:0);
      g.gold+=gold; g.food+=food; g.gems+=gems;
      gain_player_xp(outcome>0?36:14); pass30_add(outcome>0?12:4,now);
      event_bump("battle",now);
      std::string league_name_after=arena32_league_name(g.arena32_trophies);
      return respond(true,fmt::format("🃏 Arène {} {}-{} : {:+} trophées (total {}, ligue {}) • +{} or, +{} nourriture{}{}{} • coffre {}/10 couronnes{}",
        outcome>0?"VICTOIRE":outcome<0?"défaite":"match nul",pc,ec,delta,
        g.arena32_trophies,league_name_after,gold,food,
        gems?fmt::format(", +{} gemmes",gems):std::string(""),
        chests_opened?fmt::format(" • 🎁 {} coffre(s) de couronnes ouvert(s)",chests_opened):std::string(""),
        clan?" • guerre de clan comptée":"",g.arena32_crowns%10,
        league_name_after!=league_name_before
          ?fmt::format(" • 🏆 PROMOTION ligue {} !",league_name_after):std::string("")),now).dump();
    }

    if(op=="feature36"){
      std::string r36=feature36_command(cmd,now);
      if(!r36.empty()) return r36;
      return respond(false,"Système 36.0 inconnu",now).dump();
    }
    if(op=="feature35"){
      std::string r35=feature35_command(cmd,now);
      if(!r35.empty()) return r35;
      return respond(false,"Système 35.0 inconnu",now).dump();
    }
    if(op=="feature34"){
      std::string r34=feature34_command(cmd,now);
      if(!r34.empty()) return r34;
      return respond(false,"Activité 34.0 inconnue",now).dump();
    }
    if(op.rfind("legend_",0)==0){
      std::string r33=legend33_command(op,cmd,now);
      if(!r33.empty()) return r33;
    }
    // ---- Leaf of Legend 31.0 : intégration exhaustive (feature31) ----
    if(op=="feature31"){
      std::string id=cmd.value("id",std::string(""));
      const Feature31* f=find_feature31(id);
      if(!f) return respond(false,"Fonctionnalité 31.0 inconnue",now).dump();
      int lvl=level31(id);
      if(f->max_level>0&&lvl>=f->max_level)
        return respond(false,fmt::format("{} déjà au niveau maximum ({})",f->name,f->max_level),now).dump();
      double scale=f->max_level>0?std::pow(1.45,lvl):1.0;
      int64_t gold=int64_t(f->gold*scale), food=int64_t(f->food*scale);
      int gems=f->gems+(f->max_level>0?lvl/5:0);
      int64_t day=now/86400;
      // Refus spécifiques avant paiement
      if(id=="revenge31"&&!g.revenge_ready31)
        return respond(false,"Aucune revanche en attente : lance une attaque subie simulée d'abord",now).dump();
      if(id=="mail31"&&g.mail_day31==day)
        return respond(false,"Courrier déjà récupéré aujourd'hui, reviens demain",now).dump();
      if(id=="login31"&&g.login_day31==day)
        return respond(false,fmt::format("Calendrier déjà récupéré aujourd'hui (série {} jours)",g.login_streak31),now).dump();
      if(id=="sweep31"&&g.sweep_tickets31<=0)
        return respond(false,"Plus de ticket de balayage : le marchand du jour et le courrier en donnent",now).dump();
      if(id=="gem_mine31"&&now-g.gem_collect31<4*3600)
        return respond(false,fmt::format("Mine de gemmes : prête dans {} h",int((4*3600-(now-g.gem_collect31)+3599)/3600)),now).dump();
      if(id=="food_farm31"&&now-g.farm_collect31<4*3600)
        return respond(false,fmt::format("Ferme royale : prête dans {} h",int((4*3600-(now-g.farm_collect31)+3599)/3600)),now).dump();
      if(id=="merchant31"&&claimed31_has(fmt::format("merchant:{}",day)))
        return respond(false,"Marchand déjà vu aujourd'hui : nouvelle offre demain",now).dump();
      if(id=="star_bonus31"&&claimed31_has(fmt::format("stars:{}",day)))
        return respond(false,"Bonus d'étoiles déjà récupéré aujourd'hui",now).dump();
      if(id=="builder_boost31"&&g.construction_finish.empty())
        return respond(false,"Aucun chantier en cours à accélérer",now).dump();
      if(id=="troop_train31"&&g.clan_troops31>=10+level31("clan_castle31")*10)
        return respond(false,"Château de clan plein : améliore-le pour accueillir plus de troupes",now).dump();
      if(g.gold<gold) return respond(false,fmt::format("Il faut {} or pour {}",gold,f->name),now).dump();
      if(g.food<food) return respond(false,fmt::format("Il faut {} nourriture pour {}",food,f->name),now).dump();
      if(g.gems<gems) return respond(false,fmt::format("Il faut {} gemmes pour {}",gems,f->name),now).dump();
      g.gold-=gold; g.food-=food; g.gems-=gems;
      g.counts31[id]++; pass30_add(6,now);
      std::string msg;
      if(f->max_level>0){
        g.levels31[id]=lvl+1; gain_player_xp(18+lvl*2);
        msg=fmt::format("{} niveau {}/{} ! Défense du royaume {}, puissance de formation {}",
          f->name,lvl+1,f->max_level,defense_power31(),formation_power12());
        if(id=="awakening31"){ g.universal_fragments+=3;
          msg+=fmt::format(" • +3 fragments universels (races secrètes)"); }
        if(id=="nursery31"||id=="breeding_den31"){ g.orbs+=2; msg+=" • +2 orbes de capture"; }
        return respond(true,msg,now).dump();
      }
      // Actions répétables / quotidiennes : effets réels
      int cnt=count31(id);
      if(id=="shield31"){
        g.shield_until31=std::min(now+72*3600,std::max(now,g.shield_until31)+12*3600);
        msg=fmt::format("🛡️ Bouclier royal actif encore {} h : aucune perte de butin",
          int((g.shield_until31-now+3599)/3600));
      } else if(id=="defense_test31"){
        static const char* attackers[]={"Dresseuse Luna","Seigneur Brume","Capitaine Éclair",
          "Reine des Marées","Baron Cendre","Princesse Sakura","Général Quartz","Sorcière Nocturne"};
        std::string attacker=attackers[rng_int(8)];
        int atk=300+g.player_level*35+rng_int(400);
        int def=defense_power31()+formation_power12()/4;
        bool shielded=g.shield_until31>now;
        g.last_attacker31=attacker; g.revenge_ready31=1;
        if(shielded){
          msg=fmt::format("🛡️ {} a attaqué ton royaume mais ton bouclier a tout bloqué : 0 perte ! Revanche disponible",attacker);
          g.defense_log31.push_back(fmt::format("{} bloqué par le bouclier",attacker));
        } else if(def>=atk){
          int64_t reward=(250+g.player_level*20)*(100+loot_bonus31_pct())/100;
          g.gold+=reward; gain_player_xp(25);
          msg=fmt::format("🏰 Défense victorieuse contre {} (défense {} vs attaque {}) : +{} or, revanche disponible",
            attacker,def,atk,reward);
          g.defense_log31.push_back(fmt::format("{} repoussé ({} vs {})",attacker,def,atk));
        } else {
          int protect_pct=std::min(80,level31("vault31")*4);
          int64_t loss_gold=std::min<int64_t>(g.gold/20,400+g.player_level*15)*(100-protect_pct)/100;
          int64_t loss_food=std::min<int64_t>(g.food/20,200+g.player_level*8)*(100-protect_pct)/100;
          g.gold-=loss_gold; g.food-=loss_food; gain_player_xp(10);
          msg=fmt::format("💥 {} a percé tes défenses ({} vs {}) : -{} or, -{} nourriture (coffre-fort -{}%) • revanche disponible, aucun pet perdu",
            attacker,def,atk,loss_gold,loss_food,protect_pct);
          g.defense_log31.push_back(fmt::format("{} a volé {} or",attacker,loss_gold));
        }
        if(g.defense_log31.size()>20) g.defense_log31.erase(g.defense_log31.begin());
      } else if(id=="revenge31"){
        int win=std::clamp(55+(formation_power12()-g.player_level*40)/18,10,97);
        std::string target=g.last_attacker31; g.revenge_ready31=0;
        if(rng_int(100)>=win){ int64_t consolation=120+g.player_level*10; g.gold+=consolation;
          msg=fmt::format("🔥 Revanche contre {} repoussée ({}% annoncé) : +{} or de consolation",target,win,consolation);
        } else {
          int64_t loot=(600+g.player_level*45)*(100+loot_bonus31_pct())/100;
          int64_t food_loot=(250+g.player_level*18)*(100+loot_bonus31_pct())/100;
          g.gold+=loot; g.food+=food_loot; g.gems+=2; gain_player_xp(35); event_bump("battle",now);
          msg=fmt::format("🔥 Revanche réussie contre {} ({}% annoncé) : +{} or, +{} nourriture, +2 gemmes !",target,win,loot,food_loot);
        }
      } else if(id=="troop_train31"){
        int add=std::min(5,10+level31("clan_castle31")*10-g.clan_troops31);
        g.clan_troops31+=add; gain_player_xp(12);
        msg=fmt::format("🪖 +{} troupes de garnison ({}/{} dans le château de clan) : défense {}",
          add,g.clan_troops31,10+level31("clan_castle31")*10,defense_power31());
      } else if(id=="builder_boost31"){
        int done=0; for(auto& kv:g.construction_finish){ kv.second-=1800; if(kv.second<=now) done++; }
        complete_constructions(now); gain_player_xp(10);
        msg=fmt::format("🔨 Chantiers accélérés de 30 min{} !",done?fmt::format(" • {} terminé(s)",done):std::string(""));
      } else if(id=="resource_boost31"){
        g.boost_until31=std::min(now+24*3600,std::max(now,g.boost_until31)+4*3600);
        msg=fmt::format("⚡ Boost de production actif encore {} h : mines et fermes x2",
          int((g.boost_until31-now+3599)/3600));
      } else if(id=="gem_mine31"){
        g.gem_collect31=now;
        int amount=(2+g.player_level/10)*(100+prod_bonus31_pct())/100;
        if(g.boost_until31>now) amount*=2;
        g.gems+=amount; gain_player_xp(8);
        msg=fmt::format("💎 Mine de gemmes : +{} gemmes{} • prochaine collecte dans 4 h",
          amount,g.boost_until31>now?" (boost x2)":"");
      } else if(id=="food_farm31"){
        g.farm_collect31=now;
        int64_t amount=(300+g.player_level*30)*(100+prod_bonus31_pct())/100;
        if(g.boost_until31>now) amount*=2;
        g.food+=amount; gain_player_xp(8);
        msg=fmt::format("🌾 Ferme royale : +{} nourriture{} • prochaine collecte dans 4 h",
          amount,g.boost_until31>now?" (boost x2)":"");
      } else if(id=="hero_revive31"){
        int64_t reward=200+g.player_level*15; g.gold+=reward; gain_player_xp(30);
        msg=fmt::format("⛩️ Héros ravivé à l'autel : +{} or de gloire, XP joueur bonifiée",reward);
      } else if(id=="mail31"){
        g.mail_day31=day; g.sweep_tickets31+=1;
        int64_t reward=300+g.player_level*25; g.gold+=reward; g.orbs+=2; gain_player_xp(15);
        msg=fmt::format("📬 Courrier de la guilde : +{} or, +2 orbes, +1 ticket de balayage",reward);
      } else if(id=="login31"){
        g.login_streak31=(g.login_day31==day-1)?g.login_streak31+1:1;
        g.login_day31=day;
        int64_t reward=(250+g.login_streak31*60)*(100+std::min(50,g.login_streak31*5))/100;
        g.gold+=reward; if(g.login_streak31%7==0) g.gems+=10;
        gain_player_xp(15);
        msg=fmt::format("📅 Connexion jour {} d'affilée : +{} or{}",g.login_streak31,reward,
          g.login_streak31%7==0?", +10 gemmes (semaine complète !)":"");
      } else if(id=="merchant31"){
        g.claimed31.push_back(fmt::format("merchant:{}",day));
        int offer=int(day%4);
        if(offer==0){ g.sweep_tickets31+=3; msg="🧳 Marchand : +3 tickets de balayage"; }
        else if(offer==1){ g.orbs+=8; msg="🧳 Marchand : +8 orbes de capture"; }
        else if(offer==2){ g.universal_fragments+=12; msg="🧳 Marchand : +12 fragments universels (races secrètes)"; }
        else { g.gems+=6; msg="🧳 Marchand : +6 gemmes à prix doux"; }
        gain_player_xp(12);
      } else if(id=="friend31"){
        static const char* names[]={"Milo","Sakura","Raven","Pivoine","Atlas","Lune","Braise","Ondine","Kaito","Flora"};
        std::string name=names[cnt%10];
        if(std::find(g.friends31.begin(),g.friends31.end(),name)==g.friends31.end())
          g.friends31.push_back(name);
        int64_t reward=150+g.player_level*10; g.gold+=reward; gain_player_xp(12);
        msg=fmt::format("🤝 {} est ton ami simulé ({} amis) : cadeau échangé +{} or",
          name,int(g.friends31.size()),reward);
      } else if(id=="sweep31"){
        g.sweep_tickets31--;
        int64_t loot=(450+g.player_level*35)*(100+loot_bonus31_pct())/100;
        g.gold+=loot; g.universal_fragments+=2; gain_player_xp(20); g.dungeons_won++;
        msg=fmt::format("🧹 Balayage de donjon : +{} or, +2 fragments • tickets restants {}",
          loot,g.sweep_tickets31);
      } else if(id=="star_bonus31"){
        g.claimed31.push_back(fmt::format("stars:{}",day));
        int stars=std::min(15,g.raid25_wins%16);
        int64_t reward=(200+stars*80)*(100+loot_bonus31_pct())/100;
        g.gold+=reward; g.gems+=1+stars/5; gain_player_xp(15);
        msg=fmt::format("⭐ Bonus d'étoiles ({} victoires de raid) : +{} or, +{} gemmes",
          g.raid25_wins,reward,1+stars/5);
      } else if(id=="spell31"){
        static const char* spells[]={"Soin royal","Rage de braise","Foudre céleste","Bouclier de cristal"};
        gain_player_xp(10);
        msg=fmt::format("✨ Sort « {} » fabriqué ({} sorts) : puissance de formation {}",
          spells[cnt%4],cnt,formation_power12());
      } else if(id=="maze31"||id=="expedition31"||id=="roguelike31"){
        int win=std::clamp(60+(formation_power12()-g.player_level*35)/20,15,97);
        g.mode_plays++;
        if(rng_int(100)>=win){ int64_t consolation=100+g.player_level*8; g.gold+=consolation;
          msg=fmt::format("{} repoussé ({}% annoncé) : +{} or de consolation, aucun pet perdu",
            f->name,win,consolation);
        } else {
          int64_t loot=(400+cnt*25+g.player_level*30)*(100+loot_bonus31_pct())/100;
          g.gold+=loot; if(cnt%3==0) g.gems+=2; gain_player_xp(28);
          msg=fmt::format("{} réussi ({}% annoncé, {} fois) : +{} or{} !",
            f->name,win,cnt,loot,cnt%3==0?", +2 gemmes":"");
        }
      } else if(id=="cooking31"){
        int64_t reward=(350+g.player_level*20)*(100+prod_bonus31_pct())/100;
        g.gold+=reward; gain_player_xp(22);
        msg=fmt::format("🍳 Festin royal servi au village : +{} or, tout le royaume est content",reward);
      } else if(id=="mining31"){
        int gems_found=1+rng_int(3); g.gems+=gems_found; g.universal_fragments+=3;
        gain_player_xp(14);
        msg=fmt::format("⛏️ Mine de cristal : +{} gemmes, +3 fragments universels (races secrètes)",gems_found);
      } else if(id=="world_boss31"){
        int damage=formation_power12()/2+rng_int(500);
        int64_t reward=(300+g.player_level*25)*(100+loot_bonus31_pct())/100;
        g.gold+=reward; g.orbs+=3; gain_player_xp(30); event_bump("guild",now);
        msg=fmt::format("👹 Boss mondial simulé frappé pour {} dégâts : +{} or, +3 orbes (classement simulé hors ligne)",
          damage,reward);
      } else {
        gain_player_xp(10);
        msg=fmt::format("{} fait ({} fois)",f->name,cnt);
      }
      return respond(true,msg,now).dump();
    }


    if(op=="pick44"||op=="opponent44"){ // 44 choix explicite + adversaires
      if(op=="pick44"){
        std::string ctx=cmd.value("context",std::string("menu"));
        static const char* ctxs[]={"menu","combat","raid","breed_a","breed_b","team","dev","style"};
        bool ok=false; for(auto* x:ctxs) if(ctx==x) ok=true;
        if(!ok) return respond(false,"Contexte de choix inconnu",now).dump();
        int pid=cmd.value("dragon_id",-1); Dragon* d=find_dragon(pid);
        if(!d) return respond(false,"Choisis un pet que tu possèdes",now).dump();
        g.chosen44[ctx]=pid;
        if(ctx=="menu") g.menu43_pet=pid;
        std::string m=fmt::format("✅ {} choisi par toi pour {} (aucun hasard)",d->name,ctx);
        g.journal44.push_back(m);
        if(g.journal44.size()>40) g.journal44.erase(g.journal44.begin(),g.journal44.end()-40);
        return respond(true,m,now).dump();
      }
      std::string bid=cmd.value("bot_id",std::string(""));
      std::string action=cmd.value("action",std::string("visit"));
      bool found=false; std::string bname;
      std::string base45=bid.substr(0,bid.find('#'));
      for(auto& b:bot_catalog()) if(base45==b.id){found=true;bname=b.name;}
      if(!found) return respond(false,"Adversaire inconnu",now).dump();
      if(action!="visit"&&action!="scout"&&action!="revenge")
        return respond(false,"Action adversaire inconnue",now).dump();
      g.opponent44[bid]++; gain_player_xp(6);
      std::string m=fmt::format("👀 {} : {} enregistré ({} fois, royaume 3D simulé hors ligne)",
        bname,action,g.opponent44[bid]);
      g.journal44.push_back(m);
      if(g.journal44.size()>40) g.journal44.erase(g.journal44.begin(),g.journal44.end()-40);
      return respond(true,m,now).dump();
    }

    if(op.rfind("v45_",0)==0){ // 45 bâtiments/habitats/menu/village 5D
      auto bump45=[&](const std::string& k){ g.counts45[k]++; };
      if(op=="v45_menu_theme"){
        std::string src=cmd.value("source",std::string("pet"));
        if(src=="pet"){ g.menu45_element=-1; g.menu45_source="pet"; }
        else if(src=="egg"){ if(g.menu45_egg_id.empty()) return respond(false,"Achète d'abord un œuf pour son décor",now).dump(); g.menu45_source="egg"; }
        else return respond(false,"Source de décor inconnue",now).dump();
        bump45("menu_theme");
        return respond(true,src=="pet"?"🎨 Fond du Menu : couleur de ton pet équipé":"🎨 Fond du Menu : décor de ton dernier œuf acheté",now).dump();
      }
      if(op=="v45_building_assign"){
        std::string id=cmd.value("id",std::string(""));
        int pid=cmd.value("dragon_id",-1);
        bool known=false; std::string bname;
        for(auto& b:building45_catalog()) if(b.id==id){known=true;bname=b.name;}
        if(!known) return respond(false,"Bâtiment inconnu",now).dump();
        if(pid<0){ g.building45_assign.erase(id); bump45("assign_off");
          return respond(true,fmt::format("🏠 {} : aucun pet assigné",bname),now).dump(); }
        Dragon* d=find_dragon(pid);
        if(!d) return respond(false,"Choisis un pet que tu possèdes",now).dump();
        g.building45_assign[id]=pid; bump45("assign");
        std::string m=fmt::format("🏠 {} veille sur {} (visible à l'intérieur)",d->name,bname);
        journal45_push(m); return respond(true,m,now).dump();
      }
      if(op=="v45_habitat_best"){
        int e=std::clamp(cmd.value("element",0),0,9);
        if(g.habitats[e]<=0) return respond(false,"Construis d'abord cet habitat",now).dump();
        std::vector<Dragon*> cand;
        for(auto& d:g.dragons) if(habitat_compatible(find_species(d.species),e)) cand.push_back(&d);
        std::sort(cand.begin(),cand.end(),[&](Dragon* a,Dragon* b){
          return dragon_income_potential45(*a,e)>dragon_income_potential45(*b,e);});
        int cap=habitat_capacity(g.habitats[e]), placed=0;
        for(auto& d:g.dragons) if(d.habitat==e) d.habitat=-1;
        for(Dragon* d:cand){ if(placed>=cap) break; d->habitat=e; placed++; }
        bump45("habitat_best"); gain_player_xp(15);
        std::string m=fmt::format("🌿 Habitat {} : {} meilleur(s) producteur(s) placé(s), {} or/min, {} or/heure",
          kElements[e].name,placed,habitat_income_min(e),habitat_income_min(e)*60);
        journal45_push(m); return respond(true,m,now).dump();
      }
      if(op=="v45_wild_capture"){
        int idx=std::clamp(cmd.value("index",0),0,7);
        int64_t day=now/86400;
        const Species& sp=catalog()[size_t(hash64(uint64_t(day*1009+idx*9176+45))%catalog().size())];
        int lvl=std::max(1,g.player_level+int(hash64(uint64_t(day+idx*131))%9)-2);
        int chance=capture47_chance(72-lvl/2-sp.rarity*3); // 47 capture_douce effective
        bump45("wild_try"); g.wild45_visits++;
        if(rng_int(100)<chance){
          Dragon d; d.id=g.next_id++; d.species=sp.id; d.name=sp.name;
          d.level=lvl; d.stage=std::min(2,lvl/10); d.bond=55;
          if(g.habitats[sp.element]>0&&housed_count(sp.element)<habitat_capacity(g.habitats[sp.element]))
            d.habitat=sp.element;
          g.dragons.push_back(d); g.captures++; g.wild45_captures++;
          discover_species(sp.id); gain_player_xp(40); event_bump("capture",now);
          std::string m=fmt::format("✨ Village 5D : {} niveau {} capturé par amitié ({}% annoncé), aucun pet perdu",sp.name,lvl,chance);
          journal45_push(m); return respond(true,m,now).dump();
        }
        g.food+=30;
        std::string m=fmt::format("🍃 {} s'éloigne vers le pont ({}% annoncé) : +30 nourriture, réessaie, aucun pet perdu",sp.name,chance);
        journal45_push(m); return respond(false,m,now).dump();
      }
      if(op=="v45_arena_open"){
        bump45("arena_open"); g.wild45_visits+=0;
        return respond(true,"🃏 Arène Élixir Leaf : tes pets possédés, élixir, tours et couronnes",now).dump();
      }
      return respond(false,"Opération 45 inconnue",now).dump();
    }
    if(op.rfind("v46_",0)==0){ // 46 rassemblement : favoris/récents/recherche
      auto str46=[&](const char* k){
        return cmd.contains(k)&&cmd[k].is_string()?cmd[k].get<std::string>():std::string(""); };
      if(op=="v46_nav"){
        std::string action=str46("action"), route=str46("route");
        const Route46* r=find_route46(route);
        if(!r) return respond(false,"Route inconnue",now).dump();
        if(action=="visit"){
          g.recent46.erase(std::remove(g.recent46.begin(),g.recent46.end(),route),g.recent46.end());
          g.recent46.insert(g.recent46.begin(),route);
          if(g.recent46.size()>12) g.recent46.resize(12);
          g.counts46["visit"]++;
          std::string m=fmt::format("🧭 {} (récents : {})",r->label,int(g.recent46.size()));
          journal46_push(m); return respond(true,m,now).dump();
        }
        if(action=="fav"){
          if(std::find(g.fav46.begin(),g.fav46.end(),route)!=g.fav46.end())
            return respond(true,fmt::format("⭐ {} est déjà dans tes favoris",r->label),now).dump();
          if(g.fav46.size()>=24)
            return respond(false,"Favoris pleins (24 max) : retire-en un d'abord",now).dump();
          g.fav46.push_back(route); g.counts46["fav"]++;
          std::string m=fmt::format("⭐ {} ajouté à tes favoris ({}/24)",r->label,int(g.fav46.size()));
          journal46_push(m); return respond(true,m,now).dump();
        }
        if(action=="unfav"){
          auto it=std::find(g.fav46.begin(),g.fav46.end(),route);
          if(it==g.fav46.end())
            return respond(true,fmt::format("{} n'était pas dans tes favoris",r->label),now).dump();
          g.fav46.erase(it); g.counts46["unfav"]++;
          return respond(true,fmt::format("☆ {} retiré de tes favoris ({}/24)",r->label,int(g.fav46.size())),now).dump();
        }
        return respond(false,"Action de navigation inconnue",now).dump();
      }
      if(op=="v46_search"){
        std::string query=str46("query");
        if(query.size()>80) query=query.substr(0,80);
        g.counts46["search"]++;
        int n=search46_count(query);
        return respond(true,fmt::format("🔎 Recherche « {} » : {} route(s) trouvée(s) sur {}",
          query,n,int(routes46().size())),now).dump();
      }
      if(op=="v46_quick"){
        std::string action=str46("action");
        const char* msg=nullptr;
        if(action=="top") msg="⬆️ Retour en haut";
        else if(action=="anchor") msg="⚓ Retour à l'ancre";
        else if(action=="search") msg="🔎 Recherche universelle";
        else if(action=="fav") msg="⭐ Tes favoris";
        else if(action=="recent") msg="🕘 Tes récents";
        else return respond(false,"Action rapide inconnue",now).dump();
        g.counts46["quick_"+action]++;
        return respond(true,msg,now).dump();
      }
      return respond(false,"Opération 46 inconnue",now).dump();
    }
    if(op.rfind("v47_",0)==0){ // 47 défis/difficultés/modificateurs/records
      auto str47=[&](const char* k){
        return cmd.contains(k)&&cmd[k].is_string()?cmd[k].get<std::string>():std::string(""); };
      if(op=="v47_difficulty"){
        if(!cmd.contains("level")||!cmd["level"].is_number_integer())
          return respond(false,"Difficulté : niveau 1, 2 ou 3 requis",now).dump();
        int lvl=cmd["level"].get<int>();
        if(lvl<1||lvl>3)
          return respond(false,"Difficulté inconnue : 1 facile, 2 normal, 3 héroïque",now).dump();
        g.difficulty47=lvl; g.counts47["difficulty"]++;
        const Difficulty47& d=difficulty47_info();
        std::string m=fmt::format("🎚️ Difficulté {} : adversaires simulés PV {}%, dégâts {}%, butin {}%, élixir {}%",
          d.label,d.enemy_hp_pct,d.enemy_dps_pct,loot47_pct(),elixir47_pct());
        journal47_push(m); return respond(true,m,now).dump();
      }
      if(op=="v47_modifier"){
        std::string id=str47("id");
        if(!modifier47_known(id))
          return respond(false,"Modificateur inconnu",now).dump();
        bool on;
        if(cmd.contains("on")&&cmd["on"].is_boolean()) on=cmd["on"].get<bool>();
        else if(cmd.contains("on")&&cmd["on"].is_number_integer())
          on=cmd["on"].get<int>()!=0;
        else return respond(false,"Modificateur : champ on (true/false) requis",now).dump();
        g.modifiers47[id]=on?1:0; g.counts47["modifier"]++;
        const Modifier47* info=nullptr;
        for(auto& mm:modifiers47_catalog()) if(id==mm.id) info=&mm;
        std::string m=fmt::format("{} {} : {} ({})",on?"✅":"⬜",info->label,
          on?"activé":"désactivé",info->effet);
        journal47_push(m); return respond(true,m,now).dump();
      }
      if(op=="v47_challenge_claim"){
        std::string id=str47("id");
        for(auto& c:challenges47_current(now)){
          if(c.id!=id) continue;
          if(c.claimed)
            return respond(false,fmt::format("Défi « {} » déjà réclamé pour cette période : rien payé deux fois",c.def->label),now).dump();
          if(!c.done)
            return respond(false,fmt::format("Défi « {} » pas encore fini : {}/{} — rien payé",c.def->label,c.progress,c.target),now).dump();
          // Transactionnel : marquer d'abord, payer ensuite, une seule fois.
          g.challenges47[c.key]=1;
          g.gold+=c.reward_gold; g.food+=c.reward_food;
          g.records47["challenge_claimed_total"]=
            (g.records47.count("challenge_claimed_total")?g.records47.at("challenge_claimed_total"):0)+1;
          g.counts47["challenge_claim"]++;
          std::string m=fmt::format("🏅 Défi {} « {} » réclamé : +{} or, +{} nourriture",
            c.period=="weekly"?"hebdomadaire":"quotidien",c.def->label,
            c.reward_gold,c.reward_food);
          history47_push(m); journal47_push(m);
          return respond(true,m,now).dump();
        }
        return respond(false,"Défi inconnu pour aujourd'hui/cette semaine",now).dump();
      }
      if(op=="v47_record"){
        std::string kind=str47("kind");
        if(kind=="raid") kind="best_destruction";       // alias UI raid
        else if(kind=="arena"||kind=="arene") kind="arena_crowns_best"; // alias UI arène
        else if(kind=="combat") kind="battle_damage_best"; // alias UI combat
        if(!record47_known(kind))
          return respond(false,"Record inconnu",now).dump();
        if(!cmd.contains("value")||!cmd["value"].is_number_integer())
          return respond(false,"Record : valeur entière requise",now).dump();
        int64_t value=record47_clamp(kind,cmd["value"].get<int64_t>());
        std::string label=clean47_label(str47("label"),80);
        bool better=record47_update(kind,value);
        g.counts47["record"]++;
        std::string m=fmt::format("{} Record {} : {} (meilleur : {}){}",
          better?"🏆":"📌",kind,value,g.records47[kind],
          label.empty()?"":" — "+label);
        history47_push(m); journal47_push(m);
        return respond(true,m,now).dump();
      }
      if(op=="v47_synergy"){
        auto team=team47_pets();
        std::string names;
        for(auto& s:synergies47_for(team)) if(s.active){
          if(!names.empty()) names+=", ";
          names+=fmt::format("{} +{}%",s.name,s.bonus_pct); }
        int bonus=synergy47_bonus_pct(team);
        g.counts47["synergy"]++;
        std::string m=names.empty()
          ?"🧩 Aucune synergie active : mélange les éléments de ton équipe (ex. Feu + Eau = Vapeur)"
          :fmt::format("🧩 Synergies actives : {} — total +{}% PV/dégâts en raid (plafond +20%)",names,bonus);
        return respond(true,m,now).dump();
      }
      if(op=="v47_tutorial"){
        std::string topic=str47("topic");
        const char* text=nullptr;
        if(topic=="raid") text="🏰 Raid : choisis tes pets possédés, déploie-les sur le territoire ennemi simulé, vise l'hôtel de ville et 50% de destruction pour les étoiles. Difficulté et modificateurs changent le butin.";
        else if(topic=="arene"||topic=="arène") text="🃏 Arène Élixir Leaf : pose tes pets quand l'élixir suffit, détruis les tours adverses simulées pour gagner des couronnes. Élixir double recharge deux fois plus vite.";
        else if(topic=="combat") text="⚔️ Combat : vue fixe, ton pet choisi attaque sans basculer d'écran. Les synergies d'équipe renforcent tes pets en raid.";
        else if(topic=="capture") text="🍃 Capture : dans le village sauvage 5D, la chance affichée est la vraie chance. Capture douce ajoute +12 points, aucun pet n'est jamais perdu.";
        else if(topic=="batiments"||topic=="bâtiments") text="🏠 Bâtiments : tu places uniquement tes bâtiments dans ton royaume, ils grandissent visiblement quand tu les améliores et un pet peut veiller dedans.";
        else return respond(false,"Tutoriel inconnu : raid, arene, combat, capture ou batiments",now).dump();
        g.counts47["tutorial"]++;
        return respond(true,text,now).dump();
      }
      return respond(false,"Opération 47 inconnue",now).dump();
    }
    if(op.rfind("v48_",0)==0){ // 48 récolte/équipes/expédition
      auto respond48=[&](bool ok,const std::string& msg,const json& result){
        json r=respond(ok,msg,now); r["v48_result"]=result; return r.dump(); };
      // Lit pet_ids : tableau d'entiers requis. Retourne false si illisible.
      auto read_pet_ids=[&](std::vector<int>& out,std::vector<int>& unknown){
        out.clear(); unknown.clear();
        if(!cmd.contains("pet_ids")||!cmd["pet_ids"].is_array()) return false;
        for(auto& x:cmd["pet_ids"]){
          if(!x.is_number_integer()) return false;
          int id=x.get<int>();
          if(!find_dragon(id)){ if(std::find(unknown.begin(),unknown.end(),id)==unknown.end()) unknown.push_back(id); }
          else if(std::find(out.begin(),out.end(),id)==out.end()) out.push_back(id);
        }
        return true; };
      auto ids_label=[&](const std::vector<int>& ids){
        std::string t; for(size_t i=0;i<ids.size();++i){ if(i) t+=", "; t+=std::to_string(ids[i]); }
        return t; };
      if(op=="v48_harvest_one"){
        if(!cmd.contains("element")||!cmd["element"].is_number_integer())
          return respond48(false,"Récolte : élément d'habitat requis (0 à 9)",
            {{"gain",0},{"element",-1}});
        int e=cmd["element"].get<int>();
        if(e<0||e>9||g.habitats[e]<=0)
          return respond48(false,"Récolte : cet habitat n'est pas construit",
            {{"gain",0},{"element",e}});
        int64_t cap=habitat_bank_cap(e);
        int64_t bank_before=std::max<int64_t>(0,g.habitat_bank[e]);
        bool full_before=cap>0&&bank_before>=cap;
        // Transactionnel : vider la bulle d'abord, payer ensuite, une fois.
        // Double appel immédiat : second gain 0, jamais négatif.
        int64_t gain=bank_before;
        g.habitat_bank[e]=0;
        if(gain>0){
          g.gold+=gain;
          g.harvest48_count++; g.harvest48_gold+=gain;
          if(full_before) g.harvest48_full_count++;
          g.counts48["harvest_one"]++;
          quest_bump("collect"); event_bump("collect",now);
        }
        std::string m=gain>0
          ?fmt::format("🫧 Habitat {} récolté{} : +{} or",kElements[e].name,
              full_before?" (il était plein !)":"",gain)
          :fmt::format("Habitat {} : rien à récolter pour le moment ({} or/min)",
              kElements[e].name,habitat_income48_min(e,now));
        if(gain>0) journal48_push(m);
        return respond48(true,m,{{"gain",gain},{"element",e},
          {"full_before",full_before},{"full_after",false},
          {"bank_before",bank_before},{"bank_after",0},{"cap",cap}});
      }
      if(op=="v48_harvest_all_full"){
        int64_t gain=0; json elements=json::array();
        for(int e=0;e<10;++e){
          if(g.habitats[e]<=0) continue;
          int64_t cap=habitat_bank_cap(e);
          int64_t bank=std::max<int64_t>(0,g.habitat_bank[e]);
          if(cap<=0||bank<cap) continue; // seulement les pleins
          g.habitat_bank[e]=0; gain+=bank; elements.push_back(e);
        }
        int count=int(elements.size());
        if(count>0){
          g.gold+=gain;
          g.harvest48_count+=count; g.harvest48_gold+=gain;
          g.harvest48_full_count+=count; g.counts48["harvest_all_full"]++;
          quest_bump("collect",count); event_bump("collect",now,count);
        }
        std::string m=count>0
          ?fmt::format("🫧 {} habitat(s) plein(s) récolté(s) : +{} or",count,gain)
          :"Aucun habitat plein pour le moment : rien récolté, rien perdu";
        if(count>0) journal48_push(m);
        return respond48(true,m,{{"gain",gain},{"count",count},{"elements",elements}});
      }
      if(op=="v48_team_set"){
        std::string game=cmd.contains("game")&&cmd["game"].is_string()
          ?cmd["game"].get<std::string>():std::string("");
        if(!team48_game_known(game))
          return respond48(false,"Équipe : jeu inconnu (raid, arena, combat, minigames ou expedition)",
            {{"game",game},{"pet_ids",json::array()}});
        std::vector<int> ids,unknown;
        if(!read_pet_ids(ids,unknown))
          return respond48(false,"Équipe : pet_ids (tableau d'ids de tes pets) requis",
            {{"game",game},{"pet_ids",json::array()}});
        if(!unknown.empty())
          return respond48(false,fmt::format(
            "Équipe {} refusée : pet(s) {} pas dans ton inventaire — équipe inchangée",
            game,ids_label(unknown)),
            {{"game",game},{"pet_ids",team48_resolved(game)},{"unknown_ids",unknown}});
        int cap=team48_cap(game);
        bool truncated=int(ids.size())>cap;
        if(truncated) ids.resize(size_t(cap));
        g.teams48[game]=ids; g.counts48["team_set"]++;
        if(!ids.empty()) g.chosen44[game]=ids[0]; else g.chosen44.erase(game);
        // Branchement réel : raid = deck des cartes, combat = formation.
        if(game=="raid"){
          for(auto& d:g.dragons) d.deck_slot=-1;
          for(size_t i=0;i<std::min<size_t>(6,ids.size());++i)
            if(Dragon* d=find_dragon(ids[i])) d->deck_slot=int(i);
        }else if(game=="combat"){
          g.formation_dragons.fill(-1);
          for(size_t i=0;i<std::min<size_t>(6,ids.size());++i)
            g.formation_dragons[i]=ids[i];
        }
        std::string names;
        for(size_t i=0;i<ids.size();++i){ if(i) names+=", ";
          Dragon* d=find_dragon(ids[i]); names+=d?d->name:std::to_string(ids[i]); }
        std::string m=fmt::format("👥 Équipe {} : {}{}",game,
          ids.empty()?"vide (tu choisiras tes pets)":names,
          truncated?fmt::format(" (plafonnée à {} pets)",cap):"");
        journal48_push(m);
        return respond48(true,m,{{"game",game},{"pet_ids",ids},{"cap",cap}});
      }
      if(op=="v48_expedition_start"){
        if(!cmd.contains("hours")||!cmd["hours"].is_number_integer())
          return respond48(false,"Expédition : durée 1, 4 ou 8 heures requise",
            {{"active",g.exp48_active}});
        int hours=cmd["hours"].get<int>();
        if(hours!=1&&hours!=4&&hours!=8)
          return respond48(false,"Expédition : durée 1, 4 ou 8 heures seulement",
            {{"active",g.exp48_active}});
        if(g.exp48_active)
          return respond48(false,now>=g.exp48_ends_at
            ?"Expédition terminée : récolte-la d'abord, rien n'est perdu"
            :fmt::format("Une expédition est déjà en cours (retour dans {} min)",
                int((g.exp48_ends_at-now+59)/60)),
            {{"active",true},{"ends_at",g.exp48_ends_at}});
        std::vector<int> ids,unknown;
        if(!read_pet_ids(ids,unknown))
          return respond48(false,"Expédition : pet_ids (tes pets) requis",
            {{"active",false}});
        if(!unknown.empty())
          return respond48(false,fmt::format(
            "Expédition refusée : pet(s) {} pas dans ton inventaire",ids_label(unknown)),
            {{"active",false},{"unknown_ids",unknown}});
        if(ids.empty())
          return respond48(false,"Expédition : choisis au moins 1 de tes pets",
            {{"active",false}});
        bool truncated=int(ids.size())>4;
        if(truncated) ids.resize(4);
        // Récompense depuis puissance/niveau réels des pets choisis.
        int64_t base=0;
        for(int id:ids){ Dragon* d=find_dragon(id);
          base+=40+d->level*6+dragon_power(*d)/10; }
        int64_t reward_gold=base*hours;
        int64_t reward_food=reward_gold/3;
        g.exp48_active=true; g.exp48_pets=ids; g.exp48_hours=hours;
        g.exp48_ends_at=now+int64_t(hours)*3600;
        g.exp48_reward_gold=reward_gold; g.exp48_reward_food=reward_food;
        g.teams48["expedition"]=ids; g.counts48["expedition_start"]++;
        std::string names;
        for(size_t i=0;i<ids.size();++i){ if(i) names+=", ";
          Dragon* d=find_dragon(ids[i]); names+=d?d->name:std::to_string(ids[i]); }
        std::string m=fmt::format(
          "🗺️ Expédition de {} h : {} partent{} — retour avec +{} or, +{} nourriture (ils restent utilisables dans tes autres jeux)",
          hours,names,truncated?" (4 pets maximum)":"",reward_gold,reward_food);
        journal48_push(m);
        return respond48(true,m,{{"active",true},{"pet_ids",ids},
          {"ends_at",g.exp48_ends_at},{"hours",hours},
          {"reward_gold",reward_gold},{"reward_food",reward_food},{"ready",false}});
      }
      if(op=="v48_expedition_collect"){
        if(!g.exp48_active)
          return respond48(false,"Aucune expédition en cours",
            {{"gain_gold",0},{"gain_food",0},{"active",false}});
        if(now<g.exp48_ends_at)
          return respond48(false,fmt::format(
            "Expédition pas encore rentrée : retour dans {} min",
            int((g.exp48_ends_at-now+59)/60)),
            {{"gain_gold",0},{"gain_food",0},{"active",true},
             {"ends_at",g.exp48_ends_at},
             {"remaining_sec",g.exp48_ends_at-now}});
        // Transactionnel : fermer d'abord, payer ensuite, une seule fois.
        int64_t gain_gold=g.exp48_reward_gold, gain_food=g.exp48_reward_food;
        std::vector<int> ids=g.exp48_pets;
        g.exp48_active=false; g.exp48_pets.clear(); g.exp48_ends_at=0;
        g.exp48_hours=0; g.exp48_reward_gold=0; g.exp48_reward_food=0;
        g.gold+=gain_gold; g.food+=gain_food;
        g.expedition48_done++; g.counts48["expedition_collect"]++;
        quest_bump("expedition"); event_bump("explore",now);
        std::string m=fmt::format("🗺️ Expédition rentrée : +{} or, +{} nourriture",
          gain_gold,gain_food);
        journal48_push(m);
        return respond48(true,m,{{"gain_gold",gain_gold},{"gain_food",gain_food},
          {"pet_ids",ids},{"active",false}});
      }
      return respond48(false,"Opération 48 inconnue",json::object());
    }
    if(op.rfind("v49_",0)==0){ // 49 pets IA toutes les facettes
      auto respond49=[&](bool ok,const std::string& msg,const json& result){
        json r=respond(ok,msg,now); r["v49_result"]=result; return r.dump(); };
      if(op=="v49_pet_mode"){
        std::string mode=cmd.value("mode",std::string(""));
        if(mode!="ia"&&mode!="procedural")
          return respond49(false,"Mode pets : \"ia\" ou \"procedural\" requis",
            {{"pet_mode",g.pet_mode49}});
        g.pet_mode49=mode; g.counts49["pet_mode"]++;
        std::string m=mode=="ia"
          ?"🐉 Pets du royaume : IA toutes les vues — tes pets de la fiche, de tous les côtés"
          :"🐉 Pets du royaume : 3D procédural 48";
        journal49_push(m);
        return respond49(true,m,{{"pet_mode",g.pet_mode49},{"views",8}});
      }
      return respond49(false,"Opération 49 inconnue",json::object());
    }
    if(op.rfind("v50_",0)==0){ // 50 facettes partout, création, réglages
      auto respond50op=[&](bool ok,const std::string& msg,const json& result){
        json r=respond(ok,msg,now); r["v50_result"]=result; return r.dump(); };
      auto valid_team=[&](const json& arr,int cap,std::vector<int>& out)->bool{
        if(!arr.is_array()) return false;
        out.clear();
        for(auto& e:arr){ if(!e.is_number_integer()) return false;
          int id=e.get<int>(); if(!dragon50_by_id(id)) return false;
          if(std::find(out.begin(),out.end(),id)==out.end()) out.push_back(id); }
        return (int)out.size()<=cap;
      };
      if(op=="v50_setting"){
        std::string key=cmd.value("key",std::string(""));
        std::string value=cmd.value("value",std::string(""));
        if(!setting50_valid(key,value))
          return respond50op(false,"Réglage 50 inconnu ou valeur refusée : "+key,
            {{"key",key},{"value",setting50(key)}});
        g.settings50[key]=value; g.preset50="personnalise";
        g.counts50["setting"]++;
        if(key=="difficulty_default") g.difficulty47=std::stoi(value);
        std::string m="🎛️ Réglage enregistré : "+key+" = "+value;
        journal50_push(m);
        return respond50op(true,m,{{"key",key},{"value",value},
          {"settings",v50_json(now)["settings"]}});
      }
      if(op=="v50_preset"){
        std::string preset=cmd.value("preset",std::string(""));
        if(preset!="beau"&&preset!="fluide"&&preset!="calme"&&preset!="personnalise")
          return respond50op(false,"Préréglage inconnu : beau, fluide, calme ou personnalise",
            {{"preset",g.preset50}});
        apply_preset50(preset); g.counts50["preset"]++;
        std::string m="🎨 Préréglage graphisme : "+preset;
        journal50_push(m);
        return respond50op(true,m,{{"preset",g.preset50},
          {"settings",v50_json(now)["settings"]}});
      }
      if(op=="v50_create_pet"){
        int id=cmd.value("dragon_id",-1);
        if(!dragon50_by_id(id))
          return respond50op(false,"Choisis un de tes pets possédés pour la variante",
            {{"dragon_id",g.variant50_dragon}});
        g.variant50_dragon=id;
        g.variant50_palette=std::clamp(cmd.value("palette",0),0,9);
        g.variant50_accessory=std::clamp(cmd.value("accessory",0),0,9);
        g.variant50_aura=std::clamp(cmd.value("aura",0),0,9);
        g.variant50_name=clean47_label(cmd.value("name",std::string("")),40);
        g.variant50_title=clean47_label(cmd.value("title",std::string("")),60);
        g.counts50["create_pet"]++;
        std::string m="✨ Variante créée : "+
          (g.variant50_name.empty()?std::string("ton pet"):g.variant50_name)+
          (g.variant50_title.empty()?"":" — "+g.variant50_title);
        journal50_push(m);
        return respond50op(true,m,{{"variant",v50_json(now)["variant"]}});
      }
      if(op=="v50_create_banner"){
        g.banner50_c1=std::clamp(cmd.value("c1",g.banner50_c1),0,9);
        g.banner50_c2=std::clamp(cmd.value("c2",g.banner50_c2),0,9);
        g.banner50_emblem=std::clamp(cmd.value("emblem",g.banner50_emblem),0,9);
        g.banner50_motto=clean47_label(cmd.value("motto",g.banner50_motto),80);
        g.counts50["create_banner"]++;
        std::string m="🚩 Bannière de royaume mise à jour"+
          (g.banner50_motto.empty()?"":(" : « "+g.banner50_motto+" »"));
        journal50_push(m);
        return respond50op(true,m,{{"banner",v50_json(now)["banner"]}});
      }
      if(op=="v50_theme"){
        int theme=cmd.value("theme",-1);
        if(theme<0||theme>7)
          return respond50op(false,"Thème de royaume : 0 à 7",{{"theme",g.theme50}});
        g.theme50=theme; g.counts50["theme"]++;
        std::string m="🌈 Thème de royaume n°"+std::to_string(theme+1)+" appliqué";
        journal50_push(m);
        return respond50op(true,m,{{"theme",g.theme50}});
      }
      if(op=="v50_challenge_set"){
        std::string mode=cmd.value("mode",std::string("combat"));
        if(mode!="combat"&&mode!="raid"&&mode!="arene"&&mode!="defense"&&mode!="boss")
          return respond50op(false,"Mode de défi inconnu",{{"mode",g.challenge50_mode}});
        int diff=cmd.value("difficulty",2);
        if(diff<1||diff>3)
          return respond50op(false,"Difficulté de défi : 1, 2 ou 3",{{"difficulty",g.challenge50_difficulty}});
        std::vector<int> team;
        if(cmd.contains("team")&&!valid_team(cmd["team"],6,team))
          return respond50op(false,"Équipe de défi : tes pets possédés seulement (6 max)",
            {{"team",g.challenge50_team}});
        g.challenge50_mode=mode; g.challenge50_difficulty=diff;
        if(cmd.contains("team")) g.challenge50_team=team;
        if(cmd.contains("mods")&&cmd["mods"].is_object()){
          g.challenge50_mods.clear();
          for(auto& [k,v]:cmd["mods"].items())
            if(modifier47_known(k)) g.challenge50_mods[k]=v.is_number()? (v.get<int>()?1:0):0;
        }
        g.counts50["challenge_set"]++;
        std::string m="🏆 Défi personnalisé prêt : "+mode+
          ", difficulté "+std::to_string(diff)+", "+
          std::to_string(g.challenge50_team.size())+" pet(s) de ton inventaire";
        journal50_push(m);
        return respond50op(true,m,{{"challenge",v50_json(now)["challenge"]}});
      }
      if(op=="v50_challenge_play"){
        if(g.challenge50_team.empty())
          return respond50op(false,"Crée d'abord ton défi avec une équipe de tes pets",
            {{"challenge",v50_json(now)["challenge"]}});
        int64_t power=team50_power(g.challenge50_team);
        int64_t target=900LL*g.challenge50_difficulty
          + (int64_t)g.challenge50_team.size()*220;
        for(auto& [k,v]:g.challenge50_mods) if(v) target=target*112/100;
        // Issue déterministe par puissance + graine jour/essais (pas de hasard caché).
        int64_t seed=(now/86400)*131+g.challenge50_plays*17;
        int64_t score=power+ (seed%300);
        bool win=score>=target;
        g.challenge50_plays++;
        int64_t reward=0;
        if(win){ g.challenge50_wins++;
          reward=250LL*g.challenge50_difficulty+score/20;
          g.gold+=reward; }
        if(score>g.challenge50_best) g.challenge50_best=score;
        g.counts50["challenge_play"]++; if(win) g.counts50["challenge_win"]++;
        quest_bump("challenge50"); event_bump("challenge50",now);
        std::string m=win
          ? fmt::format("🏆 Défi gagné ! Score {} / cible {} — +{} or",score,target,reward)
          : fmt::format("💪 Défi perdu de peu : score {} / cible {} — renforce ton équipe et réessaie",score,target);
        journal50_push(m);
        return respond50op(true,m,{{"win",win},{"score",score},{"target",target},
          {"reward_gold",reward},{"challenge",v50_json(now)["challenge"]}});
      }
      if(op=="v50_team_preset"){
        std::string game=cmd.value("game",std::string(""));
        std::string name=clean47_label(cmd.value("name",std::string("")),40);
        if(!route46_id_ok(game)||name.empty()||name.find('|')!=std::string::npos)
          return respond50op(false,"Préréglage d'équipe : jeu et nom requis",json::object());
        std::vector<int> team;
        if(!valid_team(cmd.value("team",json::array()),8,team)||team.empty())
          return respond50op(false,"Équipe : tes pets possédés seulement (8 max)",json::object());
        std::string key=game+"|"+name;
        g.team_presets50[key]=team; g.counts50["team_preset"]++;
        std::string m="👥 Équipe « "+name+" » enregistrée pour "+game+
          " ("+std::to_string(team.size())+" pets)";
        journal50_push(m);
        return respond50op(true,m,{{"key",key},{"team",team},
          {"power",team50_power(team)}});
      }
      if(op=="v50_team_preset_apply"){
        std::string key=cmd.value("key",std::string(""));
        auto it=g.team_presets50.find(key);
        if(it==g.team_presets50.end())
          return respond50op(false,"Préréglage d'équipe introuvable",{{"key",key}});
        std::vector<int> alive;
        for(int id:it->second) if(dragon50_by_id(id)) alive.push_back(id);
        if(alive.empty())
          return respond50op(false,"Ces pets ne sont plus dans ton inventaire",{{"key",key}});
        g.counts50["team_preset_apply"]++;
        std::string m="👥 Équipe appliquée : "+key+" ("+
          std::to_string(alive.size())+" pets de ton inventaire)";
        journal50_push(m);
        return respond50op(true,m,{{"key",key},{"team",alive},
          {"power",team50_power(alive)}});
      }
      if(op=="v50_team_preset_delete"){
        std::string key=cmd.value("key",std::string(""));
        if(!g.team_presets50.erase(key))
          return respond50op(false,"Préréglage d'équipe introuvable",{{"key",key}});
        g.counts50["team_preset_delete"]++;
        return respond50op(true,"🗑️ Préréglage d'équipe supprimé : "+key,{{"key",key}});
      }
      if(op=="v50_photo"){
        g.counts50["photo"]++;
        std::string m="📸 Photo du royaume prise avec tes pets (enregistrée dans l'APK)";
        journal50_push(m);
        return respond50op(true,m,{{"photos",g.counts50["photo"]}});
      }
      if(op=="v50_defense"||op=="v50_boss_rush"){
        bool boss=(op=="v50_boss_rush");
        std::vector<int> team;
        if(cmd.contains("team")&&!valid_team(cmd["team"],6,team))
          return respond50op(false,"Tes pets possédés seulement (6 max)",json::object());
        if(team.empty()){ // équipe combat 48 (tes pets possédés)
          for(int id:team48_resolved("combat"))
            if((int)team.size()<6) team.push_back(id);
        }
        if(team.empty())
          return respond50op(false,"Aucun pet dans ton inventaire pour défendre",json::object());
        int64_t power=team50_power(team);
        int waves=boss?5:8;
        int64_t per_wave=350+ (int64_t)std::max(1,g.player_level)*25;
        int cleared=0; int64_t hp=power;
        for(int w=1;w<=waves;w++){ hp-=per_wave*w/2; if(hp<=0) break; cleared=w; }
        bool win=cleared>=waves;
        int64_t reward=cleared*(boss?180:90);
        g.gold+=reward;
        std::string ck=boss?"boss_rush":"defense";
        g.counts50[ck]++; if(win) g.counts50[ck+"_win"]++;
        if(cleared>g.counts50[ck+"_best"]) g.counts50[ck+"_best"]=cleared;
        quest_bump(ck.c_str()); event_bump(ck,now);
        std::string m=fmt::format("{} {} : {}/{} {} franchies avec tes pets — +{} or",
          boss?"👹":"🛡️",boss?"Boss rush":"Défense de vagues",cleared,waves,
          boss?"boss":"vagues",reward);
        journal50_push(m);
        return respond50op(true,m,{{"win",win},{"cleared",cleared},
          {"waves",waves},{"reward_gold",reward},{"team",team},
          {"power",power}});
      }
      if(op=="v50_guestbook"){
        static const char* visitors[]={"Lina la dresseuse","Marco du village",
          "Sora l'exploratrice","Néo le forgeron","Aya la botaniste",
          "Rex le champion","Mia la musicienne","Tom le pêcheur"};
        static const char* notes[]={"Royaume magnifique, tes pets sont superbes !",
          "J'adore ta bannière, on sent ta touche personnelle.",
          "Tes habitats sont très bien rangés, bravo !",
          "Ce pet en pose joie m'a fait sourire.",
          "Je reviendrai défier ton équipe un jour !",
          "Le décor est harmonieux, très inspirant."};
        int day=(int)(now/86400);
        std::string entry=std::string(visitors[std::abs(day)%8])+" : "+
          notes[std::abs(day/3)%6]+" (visite simulée hors ligne)";
        if(g.guestbook50.empty()||g.guestbook50.back()!=entry){
          g.guestbook50.push_back(entry);
          if(g.guestbook50.size()>20)
            g.guestbook50.erase(g.guestbook50.begin(),g.guestbook50.end()-20);
        }
        g.counts50["guestbook"]++;
        return respond50op(true,"📖 Livre de visites : "+entry,
          {{"guestbook",g.guestbook50}});
      }
      if(op=="v50_delete_creation"){
        std::string what=cmd.value("what",std::string(""));
        if(what=="variant"){ g.variant50_dragon=-1; g.variant50_name.clear();
          g.variant50_title.clear(); }
        else if(what=="banner"){ g.banner50_motto.clear(); g.banner50_emblem=0; }
        else if(what=="challenge"){ g.challenge50_team.clear(); }
        else return respond50op(false,"Création inconnue : variant, banner ou challenge",
          {{"what",what}});
        g.counts50["delete_creation"]++;
        std::string m="🗑️ Création supprimée : "+what+" (tes pets et ton royaume sont intacts)";
        journal50_push(m);
        return respond50op(true,m,{{"what",what}});
      }
      return respond50op(false,"Opération 50 inconnue",json::object());
    }
    if(op.rfind("dim43_",0)==0){ // 43 dimensions : menu 2D, MMO 4D, sauvage 5D, jeux, style
      auto bump43=[&](const std::string& k){ g.counts43[k]++; };
      if(op=="dim43_move"){
        g.menu43_x=std::clamp(cmd.value("x",g.menu43_x),0,1000);
        int pid=cmd.value("pet_id",-1);
        if(pid>=0 && find_dragon(pid)) g.menu43_pet=pid;
        bump43("menu_move");
        Dragon* d=find_dragon(g.menu43_pet);
        std::string m=fmt::format("🚶 {} marche dans le village 2D (position {}/1000)",
          d?d->name:std::string("Ton pet"),g.menu43_x);
        return respond(true,m,now).dump();
      }
      if(op=="dim43_layer"){
        g.layer43=std::clamp(cmd.value("layer",g.layer43),0,3);
        bump43("layer"); gain_player_xp(8);
        static const char* names[]={"Aube des échos","Jour partagé","Crépuscule des guildes","Nuit des portails"};
        std::string m=fmt::format("🕰️ Monde MMO 4D : couche « {} » (dresseurs et guilde simulés hors ligne)",names[g.layer43]);
        journal43_push(m); return respond(true,m,now).dump();
      }
      if(op=="dim43_echo"){
        bump43("echo"); gain_player_xp(20);
        int64_t gold=120+g.layer43*60+g.player_level*8; g.gold+=gold; g.food+=60;
        std::string m=fmt::format("✨ Écho temporel récolté : +{} or, +60 nourriture (couche {}/4)",gold,g.layer43+1);
        journal43_push(m); return respond(true,m,now).dump();
      }
      if(op=="dim43_portal"){
        g.layer43=(g.layer43+1)%4; bump43("portal"); gain_player_xp(15);
        if(rng_chance(35)){ g.gems+=1; }
        std::string m=fmt::format("🌀 Portail temporel traversé : nouvelle couche {}/4{}",g.layer43+1,
          std::string(""));
        journal43_push(m); return respond(true,m,now).dump();
      }
      if(op=="dim43_biome"){
        g.biome43=std::clamp(cmd.value("biome",g.biome43),0,4);
        bump43("biome"); gain_player_xp(8);
        static const char* names[]={"Forêt de cristal","Désert flottant","Récif sous bulle","Îles volcaniques","Aurore cosmique"};
        std::string m=fmt::format("🌌 Monde sauvage 5D : dimension « {} » ({}/5)",names[g.biome43],g.biome43+1);
        journal43_push(m); return respond(true,m,now).dump();
      }
      if(op=="dim43_radar"){
        bump43("radar5d"); gain_player_xp(18);
        const Species& sp=catalog()[rng_int(int(catalog().size()))];
        discover_species(sp.id); g.food+=40;
        std::string m=fmt::format("📡 Radar 5D : esprit de {} repéré dans cette dimension (+40 nourriture, fiche Index révélée)",sp.name);
        journal43_push(m); return respond(true,m,now).dump();
      }
      if(op=="dim43_style"){
        int pid=cmd.value("dragon_id",-1); Dragon* d=find_dragon(pid);
        if(!d) return respond(false,"Choisis d'abord un de tes pets",now).dump();
        std::string style=cmd.value("style",std::string(""));
        if(style.empty()||style.size()>80) return respond(false,"Style invalide",now).dump();
        g.style43[std::to_string(pid)]=style; bump43("style"); gain_player_xp(6);
        std::string m=fmt::format("🎨 {} porte maintenant : {} (personnalisation Leaf originale)",d->name,style);
        journal43_push(m); return respond(true,m,now).dump();
      }
      if(op=="dim43_game"){
        std::string id=cmd.value("id",std::string("2vs2"));
        static const char* ids[]={"1vs1","2vs2","3vs3","4vs4","5vs5","6vs6","cartes","raid","tower","boss","course","capture"};
        bool ok=false; for(auto* x:ids) if(id==x) ok=true;
        if(!ok) return respond(false,"Mode inconnu",now).dump();
        auto deck=deck_dragons();
        if(deck.empty()) return respond(false,"Aucun pet possédé pour jouer",now).dump();
        int power=0; for(auto* d:deck) power+=dragon_power(*d);
        int need=(id=="2vs2"?2:id=="4vs4"?4:id=="5vs5"?5:id=="6vs6"?6:id=="3vs3"?3:1);
        int win=std::clamp(52+(power/ std::max(1,int(deck.size()))-220)/18-(need-1)*3,12,94);
        bump43(id); gain_player_xp(25);
        if(rng_int(100)<win){ g.wins43[id]++;
          int64_t gold=180+need*70+g.player_level*10; g.gold+=gold; g.food+=50;
          std::string m=fmt::format("🏆 {} gagné ({}% annoncé, équipe de {} pets possédés) : +{} or, +50 nourriture",
            id,win,need,gold);
          journal43_push(m); return respond(true,m,now).dump(); }
        std::string m=fmt::format("💫 {} perdu de peu ({}% annoncé) : aucun pet perdu, réessaie après nourrissage",
          id,win);
        journal43_push(m); return respond(false,m,now).dump();
      }
      return respond(false,"Dimension 43 inconnue",now).dump();
    }
    if(op.rfind("hybrid42_",0)==0){ // 42 GDD hybride, 5 piliers, aucun achat réel
      auto bump42=[&](const std::string& k){ g.counts42[k]++; };
      if(op=="hybrid42_radar"){
        std::string action=cmd.value("action",std::string("scan"));
        if(action=="scan"){
          const Species& sp=catalog()[rng_int(int(catalog().size()))];
          g.radar42_species=sp.id; g.radar42_level=std::max(1,g.player_level+rng_int(7)-2);
          g.radar42_friend=10+rng_int(20); g.radar42_step=1; discover_species(sp.id);
          bump42("radar"); gain_player_xp(12);
          std::string m=fmt::format("📡 Grimoire-Radar : {} caché détecté ({} • tribu {}), amitié {}/100",
            sp.name,kElements[sp.element].name,tribe42_of_element(sp.element),g.radar42_friend);
          journal42_push(m); return respond(true,m,now).dump();
        }
        if(action=="seal"){
          if(g.radar42_species.empty()) return respond(false,"Scanne d'abord avec le Grimoire-Radar",now).dump();
          g.radar42_step=std::max(g.radar42_step,2); g.radar42_friend=std::min(100,g.radar42_friend+25);
          bump42("seal"); gain_player_xp(18);
          std::string m=fmt::format("🔏 Sceau ancien résolu : amitié {}/100, capture plus sûre",g.radar42_friend);
          journal42_push(m); return respond(true,m,now).dump();
        }
        if(action=="boss"){
          auto sq=squad42(); if(sq.empty()) return respond(false,"Aucun pet possédé pour le boss coopératif simulé",now).dump();
          int power=synergy42_json().value("effective_power",0);
          int win=std::clamp(55+(power-600)/25,10,96);
          bump42("boss"); gain_player_xp(35);
          if(rng_int(100)<win){ int64_t gold=500+g.player_level*25; g.gold+=gold; g.gems+=3;
            g.universal_fragments+=6;
            std::string m=fmt::format("👹 Boss géant vaincu en coopération simulée ({}% annoncé) : +{} or, +3 gemmes gagnables, +6 fragments",win,gold);
            journal42_push(m); return respond(true,m,now).dump(); }
          std::string m=fmt::format("👹 Boss géant repoussé ({}% annoncé) : aucun pet perdu, réessaie avec de meilleures synergies",win);
          journal42_push(m); return respond(false,m,now).dump();
        }
        return respond(false,"Radar 42 : scan, seal ou boss",now).dump();
      }
      if(op=="hybrid42_friend"){
        std::string action=cmd.value("action",std::string("offer"));
        const Species* sp=g.radar42_species.empty()?nullptr:find_species(g.radar42_species);
        if(!sp) return respond(false,"Aucun esprit au radar : scanne d'abord",now).dump();
        if(action=="offer"){
          if(g.food<20) return respond(false,"Il faut 20 nourriture pour l'offrande — rien payé",now).dump();
          g.food-=20; g.radar42_friend=std::min(100,g.radar42_friend+30);
          g.radar42_step=std::max(g.radar42_step,2); bump42("offer");
          std::string m=fmt::format("🍖 Offrande acceptée par {} : amitié {}/100",sp->name,g.radar42_friend);
          journal42_push(m); return respond(true,m,now).dump();
        }
        if(action=="minigame"){
          int quality=std::clamp(cmd.value("quality",60),0,100);
          int gain=15+quality/4; g.radar42_friend=std::min(100,g.radar42_friend+gain);
          g.radar42_step=std::max(g.radar42_step,2); bump42("minigame");
          std::string m=fmt::format("🎵 Mini-jeu d'amitié réussi ({}/100) : {} amitié {}/100",quality,sp->name,g.radar42_friend);
          journal42_push(m); return respond(true,m,now).dump();
        }
        if(action=="capture"){
          int chance=std::clamp(35+g.radar42_friend/2+(g.radar42_step>=2?20:0),5,95);
          bump42("capture_try");
          if(rng_int(100)<chance){
            Dragon d; d.id=g.next_id++; d.species=sp->id; d.name=sp->name;
            d.level=g.radar42_level; d.stage=std::min(4,g.radar42_level/12);
            d.habitat=-1; d.bond=std::max(45,g.radar42_friend);
            g.dragons.push_back(d); g.captures++; discover_species(sp->id);
            std::string nm=sp->name; g.radar42_species=""; g.radar42_friend=0; g.radar42_step=0;
            bump42("capture"); gain_player_xp(45); event_bump("capture",now);
            std::string m=fmt::format("✨ Capture-amitié réussie ({}% annoncé) : {} rejoint ton sanctuaire",chance,nm);
            journal42_push(m); return respond(true,m,now).dump();
          }
          g.radar42_friend=std::min(100,g.radar42_friend+10);
          std::string m=fmt::format("🌿 {} hésite ({}% annoncé) : amitié +10, aucun pet perdu, réessaie",sp->name,chance);
          journal42_push(m); return respond(false,m,now).dump();
        }
        return respond(false,"Amitié 42 : offer, minigame ou capture",now).dump();
      }
      if(op=="hybrid42_summon"){
        int count=cmd.value("count",1);
        if(count!=1&&count!=10) return respond(false,"Portail 42 : invocation x1 ou x10",now).dump();
        int64_t cost=count==1?12:100;
        if(g.gems<cost) return respond(false,fmt::format("Il faut {} gemmes gagnables — aucun achat réel, rien payé",cost),now).dump();
        g.gems-=cost; std::string got; bool guaranteed=false;
        for(int i=0;i<count;++i){
          int roll=rng_int(100);
          int want=roll<34?0:roll<62?1:roll<82?2:roll<94?3:4;
          if(g.pity42>=9) want=std::max(want,3);
          if(count==10&&i==count-1&&!guaranteed) want=std::max(want,3);
          const Species* chosen=&catalog()[rng_int(int(catalog().size()))];
          for(int t=0;t<500;++t){ const Species& c=catalog()[rng_int(int(catalog().size()))];
            if(c.rarity==want){ chosen=&c; break; } }
          if(chosen->rarity>=3){ guaranteed=true; g.pity42=0; } else g.pity42++;
          Dragon d; d.id=g.next_id++; d.species=chosen->id; d.name=chosen->name;
          d.level=std::max(1,g.player_level/2); d.stage=1; d.habitat=-1; d.bond=45;
          g.dragons.push_back(d); discover_species(chosen->id);
          got+=(got.empty()?"":", ")+chosen->name; bump42("summon");
        }
        g.universal_fragments+=count; gain_player_xp(25*count);
        std::string m=fmt::format("🌀 Portail x{} : {}{} • pitié {}/10 • +{} fragments de consolation",
          count,got,count==10?" (garantie Épique+ incluse)":"",g.pity42,count);
        journal42_push(m); return respond(true,m,now).dump();
      }
      if(op=="hybrid42_assign"){
        std::string building=cmd.value("building",std::string("forge"));
        static const char* builds[]={"forge","mine","tour","habitat","portail","sanctuaire"};
        bool ok=false; for(auto b:builds) ok=ok||building==b;
        if(!ok) return respond(false,"Bâtiment du sanctuaire inconnu",now).dump();
        int did=cmd.value("dragon_id",-1);
        Dragon* d=find_dragon(did);
        if(!d){ // choisir le pet possédé le plus fort non assigné ailleurs
          for(auto& cand:g.dragons){ bool used=false;
            for(auto& kv:g.assign42) used=used||(kv.second==cand.id&&kv.first!=building);
            if(!used&&(!d||dragon_power(cand)>dragon_power(*d))) d=&cand; }
        }
        if(!d) return respond(false,"Aucun pet possédé disponible pour ce bâtiment",now).dump();
        for(auto it=g.assign42.begin();it!=g.assign42.end();){
          if(it->second==d->id&&it->first!=building) it=g.assign42.erase(it); else ++it; }
        g.assign42[building]=d->id; bump42("assign"); gain_player_xp(10);
        std::string m=fmt::format("🏰 {} travaille au sanctuaire ({}) : bonus sanctuaire +{}%, défense renforcée",
          d->name,building,sanctuary42_bonus());
        journal42_push(m); return respond(true,m,now).dump();
      }
      if(op=="hybrid42_squad_auto"){
        std::vector<Dragon*> all; for(auto& d:g.dragons) all.push_back(&d);
        if(all.empty()) return respond(false,"Aucun pet possédé pour l'escouade",now).dump();
        std::sort(all.begin(),all.end(),[](Dragon* a,Dragon* b){
          return dragon_power(*a)>dragon_power(*b); });
        g.formation_dragons.fill(-1);
        for(size_t i=0;i<std::min<size_t>(6,all.size());++i) g.formation_dragons[i]=all[i]->id;
        bump42("squad");
        auto syn=synergy42_json();
        std::string m=fmt::format("🐉 Escouade de {} pets possédés prête : synergies +{}%, puissance {}",
          int(syn["members"].size()),syn.value("bonus_pct",0),syn.value("effective_power",0));
        journal42_push(m); return respond(true,m,now).dump();
      }
      if(op=="hybrid42_battle_start"){
        auto sq=squad42(); if(sq.empty()) return respond(false,"Aucun pet possédé pour combattre",now).dump();
        g.battle42_active=true; g.battle42_turn=1; g.battle42_energy=35;
        g.battle42_shield=sanctuary42_bonus()*8; g.battle42_trap=-1; g.battle42_enemy_ult=20;
        g.battle42_enemy_max=900+g.player_level*120+int(sq.size())*180;
        g.battle42_enemy_hp=g.battle42_enemy_max;
        g.hand42.clear(); for(int i=0;i<3;++i) g.hand42.push_back(rng_int(10));
        g.battle42_log="Escouade déployée : attaques automatiques, à toi les ultimes et les cartes.";
        bump42("battle");
        return respond(true,"⚔️ Combat hybride commencé : vue fixe, énergie partagée, main de 3 cartes",now).dump();
      }
      if(op=="hybrid42_battle"){
        if(!g.battle42_active) return respond(false,"Aucun combat hybride en cours : lance-le d'abord",now).dump();
        std::string action=cmd.value("action",std::string("attack"));
        if(action=="flee"){ g.battle42_active=false; g.battle42_log="Retraite propre, aucun pet perdu.";
          return respond(true,"🏳️ Retraite propre : aucun pet perdu",now).dump(); }
        auto syn=synergy42_json(); int power=syn.value("effective_power",0);
        int dmg=0; std::string m;
        if(action=="attack"){
          dmg=120+power/18+rng_int(80); g.battle42_energy=std::min(100,g.battle42_energy+22);
          m=fmt::format("⚔️ Escouade automatique : -{} PV, énergie {}/100",dmg,g.battle42_energy);
        } else if(action=="ult"){
          if(g.battle42_energy<50) return respond(false,"Ultime : il faut 50 énergie partagée",now).dump();
          g.battle42_energy-=50; dmg=420+power/8+rng_int(160); bump42("ult");
          m=fmt::format("🌟 ULTIME du front : -{} PV, synergies +{}%",dmg,syn.value("bonus_pct",0));
        } else if(action=="card"){
          int idx=cmd.value("index",-1);
          if(idx<0||idx>=int(g.hand42.size())) return respond(false,"Carte introuvable dans ta main de 3",now).dump();
          int card=g.hand42[idx]; const Card42& c=kCards42[card];
          if(g.battle42_energy<c.energy)
            return respond(false,fmt::format("{} : il faut {} énergie",c.name,c.energy),now).dump();
          g.battle42_energy-=c.energy; bump42("card");
          if(card==0){ g.battle42_shield+=220; m="🃏 Orbe de Sève : soin et bouclier +220"; }
          else if(card==1){ g.battle42_energy=std::min(100,g.battle42_energy+35);
            m=fmt::format("🃏 Cristal d'Énergie : énergie {}/100",g.battle42_energy); }
          else if(card==2){ dmg=180+syn.value("bonus_pct",0)*8;
            m=fmt::format("🃏 Bannière de Tribu : -{} PV grâce aux liens",dmg); }
          else if(card==3){ dmg=320+int(syn["reactions"].size())*90;
            m=fmt::format("🃏 Fusion Élémentaire : -{} PV",dmg); }
          else if(card==4){ g.battle42_shield+=320; dmg=140;
            m="🃏 Porte de Renfort : esprit temporaire, bouclier +320, -140 PV"; }
          else { g.battle42_trap=card;
            m=fmt::format("🪤 Piège posé : {} attend l'ultime ennemi",c.name); }
          g.hand42.erase(g.hand42.begin()+idx);
          g.hand42.push_back(rng_int(10)); // pioche : toujours 3 cartes visibles
        } else return respond(false,"Combat 42 : attack, ult, card ou flee",now).dump();
        g.battle42_enemy_hp=std::max(0,g.battle42_enemy_hp-dmg);
        if(g.battle42_enemy_hp<=0){
          g.battle42_active=false; int64_t gold=450+g.player_level*30;
          g.gold+=gold; g.food+=80; g.gems+=2; bump42("battle_win"); gain_player_xp(50);
          m+=fmt::format(" • 🏆 Bastion vaincu : +{} or, +80 nourriture, +2 gemmes gagnables",gold);
          g.battle42_log=m; journal42_push(m); return respond(true,m,now).dump();
        }
        g.battle42_enemy_ult=std::min(100,g.battle42_enemy_ult+28);
        if(g.battle42_enemy_ult>=100){
          g.battle42_enemy_ult=0;
          if(g.battle42_trap>=5){
            int trap=g.battle42_trap; g.battle42_trap=-1; bump42("trap_trigger");
            if(trap==5){ int back=260; g.battle42_enemy_hp=std::max(0,g.battle42_enemy_hp-back);
              m+=fmt::format(" • 🪤 Bouclier Miroir : ultime ennemi renvoyé, -{} PV",back); }
            else if(trap==6){ m+=" • 🪤 Ronces Dormantes : charge ennemie immobilisée"; }
            else if(trap==7){ g.battle42_enemy_ult=35; m+=" • 🪤 Cloche du Silence : ultime retardé"; }
            else if(trap==8){ g.battle42_energy=std::min(100,g.battle42_energy+30);
              m+=" • 🪤 Contre-Spirale : contrôle annulé, +30 énergie"; }
            else { g.battle42_shield+=400; m+=" • 🪤 Gardien de Pierre : coup fatal encaissé, bouclier +400"; }
          } else {
            int hit=180+rng_int(120);
            int absorbed=std::min(g.battle42_shield,hit); g.battle42_shield-=absorbed;
            m+=fmt::format(" • 💥 Ultime ennemi : {} dégâts, {} absorbés par le bouclier",hit,absorbed);
          }
        } else {
          int hit=60+rng_int(70); int absorbed=std::min(g.battle42_shield,hit);
          g.battle42_shield-=absorbed;
          m+=fmt::format(" • Ennemi -{} ({} absorbés), ultime ennemi {}/100",hit,absorbed,g.battle42_enemy_ult);
        }
        g.battle42_turn++; g.battle42_log=m; journal42_push(m);
        if(g.battle42_enemy_hp<=0){ g.battle42_active=false; g.gold+=450; g.gems+=2;
          m+=" • 🏆 Bastion vaincu par le piège : +450 or, +2 gemmes gagnables"; }
        return respond(true,m,now).dump();
      }
      return respond(false,"Commande hybride 42 inconnue",now).dump();
    }
    if(op=="hub37"){ g.hub37_last=std::clamp(cmd.value("hub",0),0,4);
      return respond(true,"",now).dump(); }
    if(op=="camera38"){ // 38 caméra raid mémorisée (bornée, yaw 360°)
      auto wrap=[](double a){ while(a>3.141592653589793)a-=6.283185307179586;
        while(a<-3.141592653589793)a+=6.283185307179586; return a; };
      g.cam38_yaw=wrap(cmd.value("yaw",g.cam38_yaw));
      g.cam38_pitch=std::clamp(cmd.value("pitch",g.cam38_pitch),0.34,1.30);
      g.cam38_dist=std::clamp(cmd.value("dist",g.cam38_dist),20.0,74.0);
      g.cam38_panx=std::clamp(cmd.value("panx",g.cam38_panx),-16.0,16.0);
      g.cam38_panz=std::clamp(cmd.value("panz",g.cam38_panz),-18.0,12.0);
      g.cam38_uses++;
      return respond(true,"",now).dump(); }
    if(op=="coevolve38"){ // 38 co-évolution : deux pets, aucun perdu
      Dragon* a=find_dragon(cmd.value("a",-1));
      Dragon* b=find_dragon(cmd.value("b",-1));
      if(!a||!b||a==b) return respond(false,"Choisis deux pets différents pour co-évoluer",now).dump();
      if(a->level<8||b->level<8)
        return respond(false,"Co-évolution : les deux pets doivent être niveau 8+ (nourris-les)",now).dump();
      if(g.food<120) return respond(false,"Co-évolution : il faut 120 nourriture",now).dump();
      g.food-=120; a->bond=std::min(1000,a->bond+12); b->bond=std::min(1000,b->bond+12);
      a->evolution_history.push_back("co-évolution avec "+b->name);
      b->evolution_history.push_back("co-évolution avec "+a->name);
      g.coevo38_count++; gain_player_xp(25); event_bump("pets",now);
      return respond(true,fmt::format("💞 CO-ÉVOLUTION ! {} + {} : lien renforcé, aucun pet perdu ({} co-évolutions)",
        a->name,b->name,g.coevo38_count),now).dump(); }
    if(op=="wander37"){ g.wander_seen37++;
      return respond(true,fmt::format("🐾 Pets errants de {} : ils vivent sur l'île, achetée ou non",
          island_name_for(std::clamp(cmd.value("island_id",g.current_island),0,kIslandCount-1))),now).dump(); }
    if(op=="openworld_buy_island"){
      ensure_islands();
      if(int(g.islands.size())>=25)return respond(false,"Les 25 îles du monde ouvert sont déjà à toi",now).dump();
      // 37 achat direct de N'IMPORTE quelle île (id fourni), sans ordre/niveau.
      int id=cmd.value("island_id",-1);
      if(id<0||id>=kIslandCount){ id=-1; for(int i=0;i<kIslandCount;++i) if(!find_island(i)){id=i;break;} }
      if(id<0||find_island(id))return respond(false,"Île déjà possédée",now).dump();
      int cost=island_gem_cost(id);
      if(g.gems<cost)return respond(false,fmt::format("Il faut {} gemmes gagnables pour {}",cost,island_name_for(id)),now).dump();
      g.gems-=cost;Island isl;isl.id=id;isl.name=island_name_for(id);isl.theme=island_info(id).theme;isl.level=1;
      g.islands.push_back(isl);g.current_island=id;g.openworld_islands_bought++;g.islands_direct37++;gain_player_xp(60);
      return respond(true,fmt::format("🏝️ {} achetée directement dans le monde ouvert 3D ({}/25), sans port ni bouton Îles",isl.name,int(g.islands.size())),now).dump();
    }
    if(op=="wild_encounter15"){
      const Species& sp=catalog()[rng_int(int(catalog().size()))];
      g.wild_species=sp.id;g.wild_level=std::max(1,g.player_level+rng_int(7)-2);
      g.wild_max_hp=120+g.wild_level*28+sp.rarity*45;g.wild_hp=g.wild_max_hp;
      g.wild_animation="apparition";discover_species(sp.id);
      return respond(true,fmt::format("🌿 Pet sauvage {} niveau {} apparaît dans les hautes herbes du monde ouvert !",sp.name,g.wild_level),now).dump();
    }
    if(op=="wild_action15"){
      if(g.wild_species.empty()||g.wild_hp<=0)return respond(false,"Aucun pet sauvage : cherche dans le monde ouvert",now).dump();
      std::string action=cmd.value("action",std::string("attack"));
      if(action!="attack"&&action!="capture"&&action!="flee")
        return respond(false,"Action sauvage inconnue : attaque, capture ou fuite",now).dump();
      const Species* sp=find_species(g.wild_species);
      if(action=="flee"){g.wild_animation="fuite";g.wild_species="";g.wild_hp=0;
        return respond(true,"Tu fuis proprement, ton compagnon te suit",now).dump();}
      if(action=="capture"){
        int chance=std::clamp(72-g.wild_level-g.wild_hp*35/std::max(1,g.wild_max_hp),8,95);
        g.wild_animation="capture";
        if(rng_int(100)<chance){Dragon d;d.id=g.next_id++;d.species=sp->id;d.name=sp->name;
          d.level=g.wild_level;d.stage=std::min(4,g.wild_level/12);d.habitat=-1;d.bond=45;
          g.dragons.push_back(d);g.wild_captures++;g.captures++;g.wild_species="";g.wild_hp=0;
          gain_player_xp(45);event_bump("capture",now);
          return respond(true,fmt::format("✨ Capture réussie ({}% annoncé) : {} rejoint ton inventaire et peut devenir compagnon",chance,sp->name),now).dump();}
        g.wild_hp=std::min(g.wild_max_hp,g.wild_hp+18);
        return respond(false,fmt::format("Capture ratée ({}% annoncé) : {} se libère, affaiblis-le encore",chance,sp->name),now).dump();}
      int dmg=45+formation_power12()/12+rng_int(55);
      g.wild_hp-=dmg;g.wild_animation="attaque";
      if(g.wild_hp<=0){g.wild_wins++;int64_t gold=140+g.wild_level*24;g.gold+=gold;g.food+=35;
        std::string name=sp->name;g.wild_species="";g.wild_hp=0;gain_player_xp(38);event_bump("battle",now);
        return respond(true,fmt::format("⚔️ Animation d'attaque : {} est vaincu, +{} or +35 nourriture, aucun pet perdu",name,gold),now).dump();}
      return respond(true,fmt::format("⚔️ Ton compagnon attaque {} : -{} PV, il reste {}/{} PV",sp->name,dmg,g.wild_hp,g.wild_max_hp),now).dump();
    }
    if(op=="breed_relaunch15"){
      g.breed_relaunch_count++;
      if(g.breed_preview_a>=0&&g.breed_preview_b>=0){
        // Relancer = nouvel aperçu des mêmes parents, sans consommer ni perdre.
        return respond(true,fmt::format("🔁 Élevage relancé : mêmes parents, résultats possibles recalculés (relance n°{})",g.breed_relaunch_count),now).dump();}
      return respond(true,"🔁 Choisis deux parents visibles, puis Relancer recalculera les résultats possibles",now).dump();
    }
    if(op=="adventure15_play"){
      int ch=std::clamp(cmd.value("chapter",g.adventure_chapter),1,100000);
      int node=std::clamp(cmd.value("node",g.adventure_node),1,12);
      if(ch>g.adventure_chapter||(ch==g.adventure_chapter&&node>g.adventure_node))
        return respond(false,"Nœud verrouillé : avance dans la grille méthodique chapitre par chapitre",now).dump();
      if(g.food<25)return respond(false,"Il faut 25 nourriture pour ce nœud d'aventure",now).dump();
      g.food-=25;int power=180+ch*95+node*38;
      int win=std::clamp(58+(formation_power12()+g.td15_level*20-power)/18,5,97);
      if(rng_int(100)>=win){gain_player_xp(8);
        return respond(false,fmt::format("Chapitre {} nœud {} repoussé ({}% annoncé) : aucun pet perdu",ch,node,win),now).dump();}
      int stars=win>=82?3:win>=62?2:1;
      std::string key=fmt::format("{}-{}",ch,node);
      g.adventure15_stars[key]=std::max(g.adventure15_stars.count(key)?g.adventure15_stars.at(key):0,stars);
      if(ch==g.adventure_chapter&&node==g.adventure_node){
        if(node>=12){g.adventure_chapter++;g.adventure_node=1;}else g.adventure_node++;}
      int64_t gold=160+ch*55+node*22;g.gold+=gold;g.food+=30;gain_player_xp(24+ch);
      g.replays15.push_back(fmt::format("Aventure chapitre {} nœud {} : {} étoile(s)",ch,node,stars));
      if(g.replays15.size()>30)g.replays15.erase(g.replays15.begin(),g.replays15.end()-30);
      return respond(true,fmt::format("⭐ Chapitre {} nœud {} réussi : {} étoile(s), total {}, +{} or",ch,node,stars,adventure15_total_stars(),gold),now).dump();
    }
    if(op=="kingdom_attack15"||op=="tournament15"||op=="boss_war15"||op=="visit_kingdom15"){
      std::string scope=cmd.value("scope",std::string(op=="kingdom_attack15"?"world":"guild"));
      if(scope=="guilde")scope="guild"; if(scope=="mondial")scope="world";
      if(scope!="world"&&scope!="guild")return respond(false,"Portée inconnue : guilde ou mondial",now).dump();
      int power=formation_power12()+g.army_level*45+g.td15_level*25;
      int enemy=320+g.player_level*55+(scope=="world"?180:90)+rng_int(220);
      int win=std::clamp(55+(power-enemy)/16,5,97);
      bool victory=rng_int(100)<win;
      std::string label=op=="tournament15"?"Tournoi":op=="boss_war15"?"Guerre de boss":
        op=="visit_kingdom15"?"Visite de royaume":(scope=="guild"?"Attaque de guilde":"Attaque mondiale");
      if(op=="visit_kingdom15"){g.kingdom_visits15++;gain_player_xp(18);
        g.replays15.push_back("Visite royaume simulé : défense observée");
        return respond(true,"👀 Royaume simulé visité : bâtiments, défense et dernier combat observés, replay ajouté",now).dump();}
      if(!victory){gain_player_xp(10);
        if(op=="boss_war15"){g.boss_war15_damage+=power/2;
          g.replays15.push_back("Guerre de boss : dégâts infligés, replay regardable");
          return respond(true,fmt::format("👹 Guerre de boss : {} dégâts infligés à l'invitation de ta guilde simulée ({}% victoire annoncé)",power/2,win),now).dump();}
        return respond(false,fmt::format("{} repoussé ({}% annoncé, adversaires simulés hors ligne)",label,win),now).dump();}
      int64_t gold=500+g.player_level*70;g.gold+=gold;g.league_points+=45;
      if(op=="tournament15")g.tournament15_wins++;
      if(op=="boss_war15")g.boss_war15_damage+=power;
      g.war_attack_points+=scope=="guild"?60:35;g.raid_stars+=2;
      g.replays15.push_back(fmt::format("{} {} : victoire, replay regardable",label,scope));
      if(g.replays15.size()>30)g.replays15.erase(g.replays15.begin(),g.replays15.end()-30);
      gain_player_xp(42);event_bump("battle",now);
      return respond(true,fmt::format("🏆 {} {} réussi ({}% annoncé) : +{} or, replay ajouté, adversaires simulés hors ligne",label,scope,win,gold),now).dump();
    }
    if(op=="forge15"){
      std::string id=cmd.value("id",std::string("pet"));
      static const char* ids[]={"pet","arme","armure","amulette","monture","familier"};
      bool ok=false;for(auto x:ids)if(id==x)ok=true;
      if(!ok)return respond(false,"Forge inconnue",now).dump();
      int lvl=g.forge15_levels.count(id)?g.forge15_levels.at(id):0;
      int64_t cost=int64_t(350*std::pow(1.65,std::min(lvl,40)));
      int tools=4+lvl*2;
      if(g.gold<cost||g.tools<tools)return respond(false,fmt::format("Il faut {} or et {} outils pour forger",cost,tools),now).dump();
      g.gold-=cost;g.tools-=tools;g.forge15_levels[id]=lvl+1;gain_player_xp(30);
      return respond(true,fmt::format("🔨 Forge {} niveau {} : puissance royaume/guilde renforcée",id,lvl+1),now).dump();
    }
    if(op=="character15"){
      std::string part=cmd.value("part",std::string("style"));
      if(part=="style")g.character_style=(g.character_style+1)%12;
      else if(part=="color")g.character_color=(g.character_color+1)%12;
      else if(part=="title")g.character_title=(g.character_title+1)%12;
      else return respond(false,"Personnalisation inconnue : style, couleur ou titre",now).dump();
      return respond(true,"🎨 Personnage personnalisé : visible au royaume et dans la guilde",now).dump();
    }
    if(op=="td_card15"||op=="arena_card15"){
      bool td=op=="td_card15";
      int lvl=td?g.td15_level:g.arena_card15_level;
      if(g.food<30)return respond(false,"Il faut 30 nourriture pour placer tes cartes",now).dump();
      g.food-=30;int power=formation_power12()+lvl*70;
      int enemy=300+lvl*62+rng_int(180);
      int win=std::clamp(56+(power-enemy)/16,5,97);
      if(rng_int(100)>=win){gain_player_xp(10);
        return respond(false,fmt::format("{} : cartes repoussées ({}% annoncé), aucun pet perdu",td?"Tower defense":"Arène cartes",win),now).dump();}
      if(td)g.td15_level++;else g.arena_card15_level++;
      int64_t gold=320+lvl*48;g.gold+=gold;gain_player_xp(34);
      g.crowns15+=3;g.chest_ready15=true;g.replays15.push_back(fmt::format("{} niveau {} : victoire cartes, +3 couronnes",td?"Tower defense":"Arène cartes",lvl));
      return respond(true,fmt::format("🃏 {} niveau {} réussi ({}% annoncé) : cartes placées, +{} or",td?"Tower defense":"Arène cartes",lvl,win,gold),now).dump();
    }

    if(op=="summon15"){
      // 20.0 Summon Showcase: x1/x10, taux affichés, garantie Épique+ en x10.
      int count=cmd.value("count",1); if(count!=1&&count!=10&&count!=3)
        return respond(false,"Summon Showcase : invocation x1 ou x10 seulement",now).dump();
      int64_t cost=count==1?12:count==10?100:32;
      if(g.gems<cost)return respond(false,fmt::format("Il faut {} gemmes gagnables pour l'invocation",cost),now).dump();
      g.gems-=cost; std::string got; bool guaranteed=false;
      auto pick=[&](int min_rarity)->const Species&{
        // Taux: Commun 34%, Peu commun 28%, Rare 20%, Épique 12%, Légendaire 6%.
        int roll=rng_int(100);
        int want=roll<34?0:roll<62?1:roll<82?2:roll<94?3:4;
        if(want<min_rarity)want=min_rarity;
        for(int tries=0;tries<400;++tries){
          const Species& cand=catalog()[rng_int(int(catalog().size()))];
          if(cand.rarity==want)return cand;
        }
        return catalog()[rng_int(int(catalog().size()))];
      };
      for(int i=0;i<count;++i){
        int min_r=(count==10&&i==count-1&&!guaranteed)?3:0;
        const Species& sp=pick(min_r);
        if(sp.rarity>=3)guaranteed=true;
        Dragon d;d.id=g.next_id++;d.species=sp.id;d.name=sp.name;d.level=std::max(1,g.player_level/2);
        d.stage=1;d.habitat=-1;d.bond=40;g.dragons.push_back(d);discover_species(sp.id);
        got+=(got.empty()?"":", ")+sp.name;g.summons15++;}
      gain_player_xp(25*count);
      return respond(true,fmt::format("✨ Invocation x{} : {} rejoint ton inventaire{}",count,got,
        count==10?" (garantie Épique ou mieux incluse)":""),now).dump();
    }
    if(op=="chest_open15"){
      if(!g.chest_ready15&&g.crowns15<10)
        return respond(false,"Coffre de victoire : gagne des couronnes en arène/tower defense d'abord",now).dump();
      g.chest_ready15=false;g.crowns15=std::max(0,g.crowns15-10);g.chest_opens15++;
      g.chest_rewards15.clear();int64_t gold=400+rng_int(500);g.gold+=gold;int gems=3+rng_int(6);g.gems+=gems;
      g.chest_rewards15.push_back(fmt::format("{} or",gold));
      g.chest_rewards15.push_back(fmt::format("{} gemmes",gems));
      for(int i=0;i<3;++i){std::string id=fmt::format("carte{}",rng_int(8));int q=1+rng_int(4);
        g.card_collection15[id]+=q;g.chest_rewards15.push_back(fmt::format("{} x{}",id,q));}
      return respond(true,"🎁 Coffre ouvert : récompenses et quantités de cartes affichées dans Combat > Cartes",now).dump();
    }
    if(op=="clan_war15"){
      std::string action=cmd.value("action",std::string("scout"));
      if(action=="scout")return respond(true,"🗺️ Scout guerre de clan simulée : défenses et étoiles visibles avant d'attaquer",now).dump();
      if(action!="attack")return respond(false,"Guerre de clan : scout ou attack",now).dump();
      if(g.clan_attacks_used15%3>=2)return respond(false,"Attaques de guerre épuisées pour cette manche simulée",now).dump();
      g.clan_attacks_used15++;int64_t gold=350+rng_int(300);g.gold+=gold;gain_player_xp(30);
      g.replays15.push_back("Guerre de clan simulée : attaque et replay");
      return respond(true,fmt::format("⚔️ Attaque de guerre de clan simulée réussie : +{} or, replay ajouté",gold),now).dump();
    }
    if(op=="card_shop_buy15"){
      std::string id=cmd.value("id",std::string(""));
      if(id.rfind("carte",0)!=0)return respond(false,"Carte du magasin introuvable",now).dump();
      int idx=0;try{idx=std::stoi(id.substr(5));}catch(...){return respond(false,"Carte invalide",now).dump();}
      int64_t price=180+idx*90;
      if(g.gold<price)return respond(false,fmt::format("Il faut {} or pour cette carte",price),now).dump();
      g.gold-=price;g.card_collection15[id]++;
      return respond(true,fmt::format("🃏 Carte achetée dans la rotation du jour : {} (collection x{})",id,g.card_collection15[id]),now).dump();
    }
    if(op=="league_claim15"||op=="hero_skill15"){
      int64_t gold=250+g.player_level*12;g.gold+=gold;gain_player_xp(18);
      return respond(true,fmt::format("{} : +{} or, bonus de ligue/compétence appliqué (simulé hors ligne)",
        op=="league_claim15"?"🏆 Ligues et divisions":"🦸 Fiche héros",gold),now).dump();
    }

    if(op=="siege_upgrade15"){
      int64_t cost=500+g.siege15_level*220;
      if(g.gold<cost)return respond(false,fmt::format("Machine de siège : il faut {} or (avant/après affichés)",cost),now).dump();
      g.gold-=cost;g.siege15_level++;
      return respond(true,fmt::format("🔨 Machine de siège améliorée niveau {} : PV et DPS augmentés, temps et marteaux affichés",g.siege15_level),now).dump();
    }
    if(op=="reward_choice15"){
      std::string id=cmd.value("id",std::string(""));
      if(id!="carte1"&&id!="carte3")return respond(false,"Choisis 1 récompense parmi les 2 cartes proposées",now).dump();
      g.card_collection15[id]+=2;
      return respond(true,fmt::format("🎁 Récompense choisie : {} x2 ajoutée à ta collection",id),now).dump();
    }
    if(op=="emblem15"){g.emblem15=(g.emblem15+1)%12;
      return respond(true,"🐉 Emblème dragons du royaume changé : visible au royaume et en guilde",now).dump();}
    if(op=="relic_claim15"){g.relics15++;gain_player_xp(20);
      return respond(true,fmt::format("🏺 Relique obtenue : {} relique(s) dans l'index des reliques",g.relics15),now).dump();}
    if(op=="diagnostic_export"){
      diag_push(fmt::format("Diagnostic demandé : schéma 16, {} dragons, {} districts, ligue {}",
          int(g.dragons.size()),g.districts_unlocked,league_name13(g.league_points)));
      return respond(true,fmt::format("Diagnostic prêt dans l'écran Stratégie ({} lignes) : sauvegarde schéma 16, erreurs récupérables journalisées, aucune donnée personnelle",
          int(g.diagnostic_log.size())),now).dump();
    }
    if(op=="raid_scout"||op=="raid_attack"){
      const BotInfo* bot=find_bot(cmd.value("bot_id",std::string("lina")));
      if(!bot) return respond(false,"Royaume rival simulé introuvable",now).dump();
      if(op=="raid_scout"){ g.scouted_kingdom=bot->id; gain_player_xp(10);
        return respond(true,fmt::format("Reconnaissance : royaume de {} niveau {}, défense estimée {}, butin visible, aucun vrai joueur attaqué",bot->name,bot_level(*bot,now),180+bot_level(*bot,now)*55),now).dump(); }
      size_t bot_index=0; for(size_t i=0;i<bot_catalog().size();++i) if(bot_catalog()[i].id==bot->id) bot_index=i;
      if(((now/3600+bot_index)%17)==0)
        return respond(false,fmt::format("Le royaume simulé de {} a un bouclier de paix actif : reconnais un autre royaume ou reviens plus tard",bot->name),now).dump();
      g.scouted_kingdom=bot->id;
      start_battle("raid",bot_level(*bot,now),{}); g_battle.bot_id=bot->id;
      return respond(true,fmt::format("Visite-raid du royaume simulé de {} : déploie tes dragons, vise l'hôtel de ville et les entrepôts",bot->name),now).dump();
    }
    if(op=="dungeon_route"){
      g.dungeon_route=std::clamp(cmd.value("route",0),0,2);
      static const char* routes[]={"Trésors","Fragments","Artefacts"};
      return respond(true,fmt::format("Route de donjon choisie : {}",routes[g.dungeon_route]),now).dump();
    }
    if(op=="dungeon_sweep"){
      int idx=0; std::string did=cmd.value("dungeon_id",std::string("donjon0"));
      try{idx=std::stoi(did.size()>6?did.substr(6):did);}catch(...){idx=0;}
      idx=std::clamp(idx,0,15); did=fmt::format("donjon{}",idx);
      if(!g.era_unlocked[idx/2]) return respond(false,fmt::format("Débloque d'abord l'ère {}",era_names()[idx/2]),now).dump();
      int best=g.dungeon_best.count(did)?g.dungeon_best.at(did):0;
      if(best<1) return respond(false,"Termine d'abord ce donjon une fois pour débloquer le balayage",now).dump();
      int64_t food_cost=80+best*20;
      if(g.food<food_cost) return respond(false,fmt::format("Il faut {} nourriture pour balayer ce donjon",food_cost),now).dump();
      g.food-=food_cost; g.dungeon_sweeps++;
      int gold=250+best*90+(g.dungeon_route==0?250:0);
      g.gold+=gold; g.universal_fragments+=2+(g.dungeon_route==1?6:0);
      if(g.dungeon_route==2||g.dungeon_sweeps%3==0){ std::string art=fmt::format("artefact_{}",era_names()[idx/2]); g.artifacts[art]++; }
      gain_player_xp(30); event_bump("dungeon",now);
      return respond(true,fmt::format("Balayage du donjon terminé : +{} or, fragments{}, aucun combat à refaire",gold,g.dungeon_route==2?", artefact d'ère":""),now).dump();
    }
    if(op=="set_notifications"){ g.notifications=!g.notifications; return respond(true,g.notifications?"Rappels d'événements dans le jeu activés":"Rappels désactivés",now).dump(); }
    if(op=="set_quality"){ g.quality_mode=(g.quality_mode+1)%4; return respond(true,fmt::format("Qualité graphique : {}",g.quality_mode==0?"calme":g.quality_mode==1?"équilibrée":g.quality_mode==2?"riche":"auto (LOD adaptatif FPS)"),now).dump(); }
    if(op=="evolution_attempt"){
      // 37 voie UNIQUE : la branche choisit la forme, mais l'évolution ne
      // vient que du niveau atteint en nourrissant. Aucun coût, aucun hasard.
      Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Dragon introuvable",now).dump();
      const Species* sp=find_species(d->species); if(!sp) return respond(false,"Espèce introuvable",now).dump();
      if(d->stage>=8) return respond(false,d->name+" est déjà transcendant",now).dump();
      int need=kEvoNeed37[std::clamp(d->stage,0,7)];
      if(d->level<need) return respond(false,fmt::format(
        "Nourris {} jusqu'au niveau {} : l'évolution partira toute seule en mangeant (actuel {}, rien payé)",
        d->name,need,d->level),now).dump();
      int branch=std::clamp(cmd.value("branch",0),0,5);
      json tree=evolution_tree_json(*d,sp,now,cmd.value("mode",std::string("aucun")));
      json b=tree["branches"][branch];
      const Species* target=find_species(b.value("target_species",std::string("")));
      if(target){ d->species=target->id; discover_species(target->id); }
      d->evolution_branch=b.value("name",std::string(""));
      apply_feed_evolution37(*d); d->evolution_pity=0; d->evolution_attempts++;
      std::string title=b.value("branch_title",std::string("Éveillé"));
      if(std::find(d->earned_titles.begin(),d->earned_titles.end(),title_slug(title))==d->earned_titles.end())
        d->earned_titles.push_back(title_slug(title));
      d->bond=std::min(100,d->bond+5);
      event_bump("breed",now); gain_player_xp(30);
      return respond(true,fmt::format("🌿 ÉVOLUTION {} ! {} devient {} (forme {}/9) • titre {}",
        d->evolution_branch,d->name,target?target->name:sp->name,d->stage+1,title),now).dump();
    }

    // ---- LeafDragons 8.0 : deck, inventaire, index, boutique d'œufs ----
    if(op=="deck_toggle"||op=="pet_lock"||op=="deck_auto"||op=="deck_clear"||
       op=="inventory_fuse_duplicates"||op=="index_reward_claim"||
       op=="egg_shop_buy"||op=="egg_luck_buy"||op=="egg_auto_hatch_toggle"){
      if(op=="deck_auto"){ auto_deck(); return respond(true,fmt::format("Meilleur deck équipé : puissance {}, or x{}%",deck_power_total(),deck_multiplier_x100("gold")),now).dump(); }
      if(op=="deck_clear"){ for(auto& d:g.dragons) d.deck_slot=-1; return respond(true,"Deck vidé (aucun pet perdu)",now).dump(); }
      if(op=="deck_toggle"){
        Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Pet introuvable",now).dump();
        if(d->deck_slot>=0){ d->deck_slot=-1; return respond(true,fmt::format("{} retiré du deck",d->name),now).dump(); }
        sanitize_deck(); std::array<bool,6> used{}; used.fill(false);
        for(auto& x:g.dragons) if(x.deck_slot>=0) used[x.deck_slot]=true;
        int slot=cmd.value("slot",-1);
        if(slot<0||slot>=6||used[slot]){ slot=-1; for(int i=0;i<6;++i) if(!used[i]){slot=i;break;} }
        if(slot<0) return respond(false,"Deck plein (6 pets) : retire un pet ou lance Meilleur deck",now).dump();
        d->deck_slot=slot;
        return respond(true,fmt::format("{} équipé dans le deck, slot {} • multiplicateur x{}%",d->name,slot+1,pet_multiplier_x100(*d)),now).dump();
      }
      if(op=="pet_lock"){
        Dragon* d=find_dragon(cmd.value("dragon_id",-1)); if(!d) return respond(false,"Pet introuvable",now).dump();
        d->locked=!d->locked;
        return respond(true,fmt::format("{} {}",d->name,d->locked?"verrouillé 🔒":"déverrouillé"),now).dump();
      }
      if(op=="inventory_fuse_duplicates"){
        // Fusionne les doublons non protégés dans le meilleur exemplaire de chaque espèce.
        std::map<std::string,std::vector<Dragon*>> by_species;
        for(auto& d:g.dragons) by_species[d.species].push_back(&d);
        std::unordered_set<int> remove_ids; int fused=0,gained_stars=0;
        for(auto& kv:by_species){
          auto& list=kv.second; if(list.size()<2) continue;
          std::sort(list.begin(),list.end(),[](Dragon* a,Dragon* b){
            int score_a=pet_multiplier_x100(*a)+(a->locked?10000:0)+(a->deck_slot>=0?5000:0)+(a->fav?3000:0);
            int score_b=pet_multiplier_x100(*b)+(b->locked?10000:0)+(b->deck_slot>=0?5000:0)+(b->fav?3000:0);
            return score_a>score_b; });
          Dragon* keep=list[0];
          for(size_t i=1;i<list.size();++i){
            Dragon* d=list[i];
            if(d->locked||d->fav||d->companion||d->deck_slot>=0) continue;
            remove_ids.insert(d->id); fused++;
            keep->bond=std::min(100,keep->bond+4); keep->xp+=30;
            if(keep->stars<5&&(fused%2==0)){ keep->stars++; gained_stars++; }
            add_fragments(find_species(d->species),2);
          }
        }
        if(fused==0) return respond(false,"Aucun doublon fusionnable (les pets verrouillés/favoris/équipés sont protégés)",now).dump();
        g.dragons.erase(std::remove_if(g.dragons.begin(),g.dragons.end(),
          [&](const Dragon& d){return remove_ids.count(d.id)>0;}),g.dragons.end());
        sanitize_deck(); gain_player_xp(20+fused*3);
        return respond(true,fmt::format("{} doublons fusionnés, +{} étoiles, fragments récupérés (protégés intacts)",fused,gained_stars),now).dump();
      }
      if(op=="index_reward_claim"){
        std::string id=cmd.value("reward_id",std::string(""));
        for(auto& r:index_progress_json()["rewards"]) if(r.value("id","")==id){
          if(r.value("claimed",false)) return respond(false,"Récompense d'index déjà récupérée",now).dump();
          if(!r.value("available",false)) return respond(false,fmt::format("Index : découvre {} espèces pour cette récompense",r.value("threshold",0)),now).dump();
          g.index_rewards_claimed.push_back(id);
          g.gold+=r.value("reward_gold",0); g.gems+=r.value("reward_gems",0);
          g.egg_luck_charges+=r.value("reward_luck",0);
          return respond(true,fmt::format("Index {} espèces : +{} or, +{} gemmes, +{} chance d'œuf",r.value("threshold",0),r.value("reward_gold",0),r.value("reward_gems",0),r.value("reward_luck",0)),now).dump();
        }
        return respond(false,"Récompense d'index inconnue",now).dump();
      }
      if(op=="egg_luck_buy"){
        int packs=std::clamp(cmd.value("packs",1),1,5); int cost=3*packs;
        if(g.gems<cost) return respond(false,fmt::format("Il faut {} gemmes gagnables (quêtes, donjons, index)",cost),now).dump();
        g.gems-=cost; g.egg_luck_charges+=10*packs;
        return respond(true,fmt::format("+{} charges de chance d'œuf (total {})",10*packs,g.egg_luck_charges),now).dump();
      }
      if(op=="egg_auto_hatch_toggle"){
        g.egg_auto_hatch=!g.egg_auto_hatch;
        return respond(true,g.egg_auto_hatch?"Auto-éclosion activée : les œufs achetés révèlent leurs pets tout de suite":"Auto-éclosion désactivée : l'œuf x1 part en nurserie",now).dump();
      }
      // egg_shop_buy
      EggShopInfo storage; const EggShopInfo* shop=find_egg_shop(cmd.value("egg_id",std::string("")),now,storage);
      if(!shop) return respond(false,"Œuf inconnu dans la boutique",now).dump();
      EggShopInfo e=*shop;
      int count=cmd.value("count",1);
      if(count!=1&&count!=3&&count!=10) return respond(false,"Choisis x1, x3 ou x10",now).dump();
      if(!egg_shop_unlocked(e)) return respond(false,fmt::format("{} verrouillé : débloque d'abord son ère ou son île",e.name),now).dump();
      if(deck_power_total()<e.required_deck_power)
        return respond(false,fmt::format("Monde verrouillé : puissance de deck {}/{} requise (équipe de meilleurs pets)",deck_power_total(),e.required_deck_power),now).dump();
      int discount_pct=count==10?10:count==3?5:0;
      int64_t total_gold=e.cost_gold*count*(100-discount_pct)/100;
      int64_t total_gems=e.cost_gems*count*(100-discount_pct)/100;
      if((total_gold>=5000||total_gems>0)&&!cmd.value("confirm",false))
        return respond(false,fmt::format("Confirmation requise : {} x{} = {} or / {} gemmes",e.name,count,total_gold,total_gems),now).dump();
      if(g.gold<total_gold) return respond(false,fmt::format("Il faut {} or (solde {}). Gagne de l'or avec habitats, combats et quêtes",total_gold,g.gold),now).dump();
      if(g.gems<total_gems) return respond(false,fmt::format("Il faut {} gemmes gagnables (solde {})",total_gems,g.gems),now).dump();
      g.gold-=total_gold; g.gems-=total_gems;
      g.egg_last_results.clear();
      std::string best_name; int best_rarity=-1;
      for(int n=0;n<count;++n){
        bool use_luck=g.egg_luck_charges>0;
        if(use_luck) g.egg_luck_charges--;
        auto chances=egg_outcome_chances(e,use_luck);
        int roll=rng_int(1000),outcome=0,acc=0;
        for(int i=0;i<6;++i){ acc+=chances[i]; if(roll<acc){outcome=i;break;} outcome=i; }
        int rarity=std::min(outcome,4); bool secret=outcome==5;
        auto pool=egg_pool(e,rarity);
        const Species* sp=pool[size_t(rng_int(int(pool.size())))];
        bool shiny=rng_int(1000)<10+e.quality+(use_luck?10:0);
        int size_roll=rng_int(1000); int size_tier=size_roll<2?2:size_roll<27?1:0;
        int form=(e.limited&&rng_chance(12))?1+rng_int(3):(sp->exclusive&&rng_chance(18)?1+rng_int(3):0);
        // Pitié : épique+ garanti au 30e, légendaire/secret au 100e sans résultat.
        if(rarity>=3) g.egg_pity[e.id]=0; else g.egg_pity[e.id]++;
        if(rarity>=4) g.egg_pity[e.id+":legende"]=0; else g.egg_pity[e.id+":legende"]++;
        g.eggs_opened++; quest_bump("hatch"); event_bump("hatch",now);
        int dragon_id=-1;
        bool instant=g.egg_auto_hatch||count>1;
        if(instant){
          Dragon d; d.id=g.next_id++; dragon_id=d.id; d.species=sp->id; d.name=sp->name;
          d.shiny=shiny; d.size_tier=size_tier; d.form=form; d.island=g.current_island;
          if(secret) award_title(d,"Secret");
          if(e.limited&&form>0) award_title(d,"Édition limitée");
          if(g.habitats[sp->element]>0&&housed_count(sp->element)<habitat_capacity(g.habitats[sp->element])) d.habitat=sp->element;
          discover_species(sp->id); g.dragons.push_back(d);
        }else{
          Egg egg; egg.id=g.next_id++; egg.species=sp->id; egg.shiny=shiny; egg.form=form;
          egg.size_tier=size_tier; egg.secret=secret; egg.total=egg_seconds(sp); egg.ready_at=now+egg.total;
          egg.xp_reward=egg_xp_reward_for(sp); g.eggs.push_back(egg);
        }
        std::string encoded=egg_result_encode(e.id,sp,shiny,size_tier,secret,now,dragon_id);
        g.egg_last_results.push_back(encoded); g.egg_history.push_back(encoded);
        if(rarity>best_rarity){best_rarity=rarity;best_name=sp->name;}
      }
      if(g.egg_history.size()>60) g.egg_history.erase(g.egg_history.begin(),g.egg_history.end()-60);
      g.menu45_element=std::clamp(e.element,0,9); g.menu45_egg_id=e.id; g.menu45_source="egg";
      g.counts45["egg_theme"]++;
      gain_player_xp(10*count);
      return respond(true,fmt::format("{} x{} ouvert{} ! Meilleur pet : {} ({}) — voir l'inventaire deck et l'index",e.name,count,count>1?"s":"",best_name,rarity_name(best_rarity)),now).dump();
    }

    // ---- Leaf of Legend 16.0 : royaume manipulable ----
    if(op=="kingdom16_personalize"){
      std::string what=cmd.value("what",std::string("theme"));
      if(what=="ground") g.kingdom_ground16=(g.kingdom_ground16+1)%8;
      else if(what=="banner") g.kingdom_banner16=(g.kingdom_banner16+1)%12;
      else g.kingdom_theme16=(g.kingdom_theme16+1)%8;
      return respond(true,"🎨 Royaume personnalisé : thème, sol et bannière visibles en 3D",now).dump();
    }
    if(op=="building16_upgrade"){
      std::string id=cmd.value("id",std::string(""));
      const Building16Info* b=building16_info(id);
      if(!b) return respond(false,"Bâtiment introuvable",now).dump();
      int lvl=building16_level(id);
      int64_t cost=300+int64_t(lvl)*lvl*140+lvl*260;
      if(g.gold<cost) return respond(false,fmt::format("Il faut {} 🪙 pour améliorer {}",cost,b->name),now).dump();
      g.gold-=cost;
      if(id=="habitat_leaf"){int e=0;for(int i=0;i<10;++i)if(g.habitats[i]<g.habitats[e])e=i;g.habitats[e]++;}
      else if(id=="portail_guilde"){g.guild_level++;g.guild_xp+=50;}
      else g.kingdom_levels[id]=lvl+1;
      if(building_tier(lvl+1)>building_tier(lvl)) g.building_tier_ups37++;
      gain_player_xp(25);
      return respond(true,fmt::format("⬆ {} niveau {} : palier {} — plus grand, plus haut, nouveau look visible en 3D",b->name,lvl+1,building_tier_name(lvl+1)),now).dump();
    }
    if(op=="building16_store"||op=="building16_delete"){
      std::string id=cmd.value("id",std::string(""));
      const Building16Info* b=building16_info(id);
      if(!b) return respond(false,"Bâtiment introuvable",now).dump();
      if(id=="hotel_ville") return respond(false,"L'hôtel de ville est le cœur du royaume : il reste en place",now).dump();
      g.building_pos16.erase(id);
      if(op=="building16_store"){g.stored16[id]++;
        return respond(true,fmt::format("📦 {} rangé dans l'inventaire de placement",b->name),now).dump();}
      int refund=200+building16_level(id)*120; g.gold+=refund;
      return respond(true,fmt::format("🗑️ {} supprimé du royaume, +{} 🪙 récupérés",b->name,refund),now).dump();
    }
    if(op=="building16_place"||op=="inventory16_place"){
      std::string id=cmd.value("id",std::string(""));
      if(g.stored16[id]<=0&&g.structure_inventory[id]<=0)
        return respond(false,"Rien à placer : achète-le au magasin ou stocke un bâtiment",now).dump();
      if(g.stored16[id]>0)g.stored16[id]--; else g.structure_inventory[id]--;
      int fx=200+rng_int(600), fy=200+rng_int(600);
      g.building_pos16[id]=fmt::format("{},{},{}",fx,fy,rng_int(4));
      return respond(true,"🏗️ Placé dans le royaume 3D : touche-le pour améliorer, entrer ou déplacer",now).dump();
    }
    if(op=="shop16_buy"){
      std::string id=cmd.value("id",std::string(""));
      int price=id=="pet_egg16"?900:id=="habitat_leaf"?1200:id=="tours_defense"?1500:
        id=="deco_fontaine"?450:id=="deco_arbre"?380:id=="carte16"?260:-1;
      if(price<0) return respond(false,"Article introuvable au magasin",now).dump();
      if(g.gold<price) return respond(false,fmt::format("Il faut {} 🪙",price),now).dump();
      g.gold-=price; g.shop16_bought[id]++;
      if(id=="pet_egg16"){
        const Species& sp=catalog()[rng_int(int(catalog().size()))];
        Egg e;e.id=g.next_id++;e.species=sp.id;e.shiny=rng_chance(4);e.total=egg_seconds(&sp);
        e.ready_at=now+e.total;g.eggs.push_back(e);discover_species(sp.id);
        return respond(true,fmt::format("🥚 Œuf compagnon acheté : {} en incubation",sp.name),now).dump();
      }
      if(id=="carte16"){g.card_collection15["carte0"]++;
        return respond(true,"🃏 Carte gardien Leaf ajoutée à ta collection",now).dump();}
      g.stored16[id]++;
      return respond(true,"🛍️ Acheté et rangé dans l'inventaire de placement",now).dump();
    }
    if(op=="wild16_approach"||op=="wild16_weaken"||op=="wild16_capture"){
      if(g.wild_species.empty()){
        const Species& sp=catalog()[rng_int(int(catalog().size()))];
        g.wild_species=sp.id;g.wild_level=std::max(1,g.player_level+rng_int(7)-2);
        g.wild_max_hp=120+g.wild_level*28+sp.rarity*45;g.wild_hp=g.wild_max_hp;
        g.wild16_step=0;g.wild_animation="apparition";discover_species(sp.id);
        if(op!="wild16_approach") return respond(false,fmt::format("🌿 Un {} sauvage apparaît : approche-toi d'abord",sp.name),now).dump();
      }
      const Species* sp=find_species(g.wild_species);
      if(op=="wild16_approach"){g.wild16_step=std::max(g.wild16_step,1);g.wild_animation="marche";
        return respond(true,fmt::format("👣 Tu approches {} pas à pas, il te regarde sans fuir",sp?sp->name:"le pet"),now).dump();}
      if(op=="wild16_weaken"){
        if(g.wild16_step<1) return respond(false,"Approche-toi d'abord du pet sauvage",now).dump();
        int dmg=std::max(20,g.wild_max_hp/3); g.wild_hp=std::max(1,g.wild_hp-dmg);
        g.wild16_step=2;g.wild_animation="attaque";
        return respond(true,fmt::format("⚔️ Ton pet attaque : {} est affaibli et fatigué, prêt à capturer",sp?sp->name:"le pet"),now).dump();
      }
      if(g.wild16_step<2) return respond(false,"Affaiblis-le d'abord en combat, puis capture-le",now).dump();
      g.wild_animation="capture";
      if(sp){Dragon d;d.id=g.next_id++;d.species=sp->id;d.name=sp->name;
        d.level=g.wild_level;d.stage=std::min(4,g.wild_level/12);
        d.habitat=sp->element;d.bond=55;g.dragons.push_back(d);
        g.wild_captures++;g.captures++;discover_species(sp->id);gain_player_xp(40);}
      std::string nm=sp?sp->name:"Pet"; g.wild_species="";g.wild_hp=0;g.wild16_step=3;
      return respond(true,fmt::format("🎉 {} capturé concrètement et placé dans son habitat : il y marche déjà !",nm),now).dump();
    }
    if(op=="boss16_join"||op=="boss16_attack"){
      if(std::find(g.boss16_participants.begin(),g.boss16_participants.end(),g.profile)==g.boss16_participants.end()){
        g.boss16_participants.push_back(g.profile);
        for(size_t i=0;i<bot_catalog().size()&&i<6;++i)
          if(std::find(g.boss16_participants.begin(),g.boss16_participants.end(),bot_catalog()[i].name)==g.boss16_participants.end())
            g.boss16_participants.push_back(bot_catalog()[i].name);
      }
      if(op=="boss16_join")
        return respond(true,"🛡️ Tu rejoins le boss de guilde 3D, les autres dresseurs marchent autour de l'arène",now).dump();
      int dmg=180+g.player_level*35+int(deck_dragons().size())*60;
      g.boss16_hp-=dmg; g.boss_war15_damage+=dmg;
      if(g.boss16_hp<=0){g.boss16_level++;g.boss16_max_hp=12000*g.boss16_level;g.boss16_hp=g.boss16_max_hp;
        g.gold+=1500;g.gems+=8;g.guild16_coffers++;
        return respond(true,"🏆 Titan Leaf vaincu avec la guilde : +1500 🪙 +8 💎, un boss plus fort arrive",now).dump();}
      return respond(true,fmt::format("⚔️ Attaque de guilde : -{} PV au Titan Leaf, les autres dresseurs frappent aussi",dmg),now).dump();
    }
    if(op=="guild16_donate"||op=="guild16_quest"||op=="guild16_shop"){
      if(op=="guild16_donate"){if(g.gold<200)return respond(false,"Il faut 200 🪙",now).dump();
        g.gold-=200;g.guild16_donations++;g.guild_xp+=30;
        return respond(true,"🛡️ Don à la guilde : le hall grandit, les membres te remercient",now).dump();}
      if(op=="guild16_quest"){g.guild16_quests_done++;g.gold+=350;gain_player_xp(30);
        return respond(true,"📜 Quête de guilde terminée avec les membres : +350 🪙",now).dump();}
      if(g.gold<300)return respond(false,"Il faut 300 🪙",now).dump();
      g.gold-=300;g.inventory["carte_soin"]++;
      return respond(true,"🛍️ Boutique de guilde : carte de soin ajoutée à l'inventaire",now).dump();
    }
    if(op=="visit16_kingdom"){
      std::string id=cmd.value("id",std::string(""));
      const BotInfo* b=find_bot(id);
      if(!b) return respond(false,"Royaume introuvable",now).dump();
      g.visit16_target=id;g.visit16_count++;g.kingdom_visits15++;
      return respond(true,fmt::format("🏰 Tu visites le royaume de {} : bâtiments, habitats et pets visibles en 3D",b->name),now).dump();
    }
    if(op=="habitat16_assign"){
      Dragon* d=find_dragon(cmd.value("dragon_id",-1));
      if(!d) return respond(false,"Pet introuvable",now).dump();
      const Species* sp=find_species(d->species);
      int e=sp?sp->element:0;
      if(g.habitats[e]<=0)g.habitats[e]=1;
      d->habitat=e;
      return respond(true,fmt::format("🌿 {} placé dans son habitat : il y est visible et marche dedans",d->name),now).dump();
    }
    if(op=="evolution16_select"){
      std::string id=cmd.value("species",std::string(""));
      if(!find_species(id)) return respond(false,"Pet introuvable dans l'arbre",now).dump();
      g.evo16_species=id;g.evo16_stage=std::clamp(cmd.value("stage",0),0,9);
      return respond(true,"🌳 Arbre d'évolutions : 5 stades x 6 branches pour ce pet",now).dump();
    }
    if(op=="loading16_seen"){g.loading16_seen++;
      return respond(true,"Chargement Leaf of Legend terminé",now).dump();}

    if(op=="raid25_deck"){g.raid25_deck=std::clamp(cmd.value("deck",0),0,3);
      return respond(true,fmt::format("Deck de raid {} sélectionné : héros, pets, troupes, sorts et siège prêts",g.raid25_deck+1),now).dump();}
    if(op=="raid25_card_upgrade"){
      std::string id=cmd.value("id",std::string("hero_dragon"));
      int lvl=g.raid25_card_levels.count(id)?g.raid25_card_levels.at(id):1;
      int64_t cost=250LL*lvl*lvl;
      if(g.gold<cost)return respond(false,fmt::format("Il faut {} or pour améliorer cette carte niveau {}",cost,lvl+1),now).dump();
      g.gold-=cost;g.raid25_card_levels[id]=std::min(20,lvl+1);gain_player_xp(18);
      return respond(true,fmt::format("Carte de raid améliorée niveau {} : PV et dégâts augmentent en raid",g.raid25_card_levels[id]),now).dump();}
    if(op=="raid25_simulate"){
      int days=std::clamp(cmd.value("days",1),1,30);g.raid25_sim_day+=days;
      for(int d=0;d<days;++d){
        const auto& b=bot_catalog()[(g.raid25_sim_day*7+d)%bot_catalog().size()];
        g.bot_xp[b.id]+=18;g.guild_xp+=12;
        std::string line=fmt::format("Jour simulé {} : {} renforce son royaume, sa guilde {} gagne une guerre, le classement mondial bouge (hors ligne).",
          g.raid25_sim_day,b.name,b.guild);
        g.raid25_journal.push_back(line);g.sim_journal.push_back(line);}
      if(g.raid25_journal.size()>60)g.raid25_journal.erase(g.raid25_journal.begin(),g.raid25_journal.end()-60);
      if(g.sim_journal.size()>80)g.sim_journal.erase(g.sim_journal.begin(),g.sim_journal.end()-80);
      return respond(true,fmt::format("Simulation hors ligne avancée de {} jour(s) : royaumes, guildes, boss, tournois et classement ont évolué",days),now).dump();}
    if(op=="raid25_finish"){
      std::string bid45=cmd.value("bot_id",std::string("lina"));
      const BotInfo* bot=find_bot(bid45.substr(0,bid45.find('#')));
      if(!bot)return respond(false,"Royaume ennemi simulé introuvable",now).dump();
      int destruction=std::clamp(cmd.value("destruction",0),0,100);
      int town_hall=std::clamp(cmd.value("town_hall",0),0,1);
      int seconds=std::clamp(cmd.value("seconds",0),0,600);
      int deployed=std::clamp(cmd.value("deployed",0),0,80);
      int stars=destruction>=100?3:(destruction>=50&&town_hall)?2:(destruction>=50||town_hall)?1:0;
      int lv=std::clamp(cmd.value("target_level",bot_level(*bot,now)),1,100);
      int loot47=loot47_pct(); // 47 difficulté + butin_double + nuit_raid
      int64_t loot_gold=(900+lv*180)*destruction/100*loot47/100;
      int64_t loot_gems=(destruction>=50?(3+lv/3):0)*loot47/100;
      int64_t loot_fragments=(12+lv*2)*destruction/100*loot47/100;
      int cards=stars>=2?2:stars==1?1:0;
      int eggs=(stars==3&&rng_chance(35))?1:0;
      g.gold+=loot_gold;g.gems+=loot_gems;g.universal_fragments+=int(loot_fragments);
      g.raid25_loot_gold+=loot_gold;g.raid25_loot_gems+=loot_gems;g.raid25_loot_fragments+=loot_fragments;
      g.raid25_cards_won+=cards;g.raid25_eggs_won+=eggs;
      g.raid25_best_destruction=std::max(g.raid25_best_destruction,destruction);
      g.counts47["destruction_total"]+=destruction; // 47 source défi destruction
      record47_update("best_destruction",destruction);
      if(destruction>=50&&seconds>0&&record47_update("fastest_raid_s",seconds))
        history47_push(fmt::format("🏆 Record raid le plus rapide : {}s ({}% détruit)",seconds,destruction));
      g.raid_stars+=stars;g.raid_loot_gold+=loot_gold;
      g.trophies=std::max(0,g.trophies+(stars?8+stars*6:-6));
      g.league_points=std::max(0,g.league_points+(stars?stars*22+lv:-8));
      std::string scope=cmd.value("scope",std::string("world"));
      if(scope=="guild"){g.war_attack_points+=stars*45;g.guild_war_points+=stars*45;g.guild_xp+=stars*18;if(stars>=2)g.guild_war_wins++;}
      if(stars>0){g.raid25_wins++;g.raid_wins++;g.shield_until=now+4*3600;
        g.revenge_targets.erase(std::remove(g.revenge_targets.begin(),g.revenge_targets.end(),std::string(bot->id)),g.revenge_targets.end());}
      else{g.raid25_losses++;g.raid_losses++;
        if(std::find(g.revenge_targets.begin(),g.revenge_targets.end(),std::string(bot->id))==g.revenge_targets.end())g.revenge_targets.push_back(bot->id);}
      if(cards>0){static const char* ids[]={"hero_dragon","hero_phoenix","golem_cristal","loup_foudre","serpent_abysse","chevalier_engrenage","canon_dragon","forteresse_volante","meteore","prison_glace","soin_feuille","tempete","dome_bouclier","fleur_poison","gravite","resurrection"};
        for(int i=0;i<cards;++i)g.card_collection15[ids[rng_int(16)]]++;}
      if(eggs>0){const Species& sp=catalog()[rng_int(int(catalog().size()))];Egg e;e.id=g.next_id++;e.species=sp.id;e.shiny=rng_chance(5);e.total=egg_seconds(&sp);e.ready_at=now+e.total;g.eggs.push_back(e);discover_species(sp.id);}
      std::string line=fmt::format("Raid cartes contre {} ({}) : {}% détruit, hôtel de ville {}, {} carte(s) déployée(s), {}s, {} étoile(s), butin {} or, {} gemmes, {} fragments, {} carte(s), {} œuf(s) (simulé hors ligne).",
        bot->name,bot->guild,destruction,town_hall?"détruit":"debout",deployed,seconds,stars,loot_gold,loot_gems,loot_fragments,cards,eggs);
      g.raid25_last_target=bid45;g.raid25_last_result=line;
      g.raid25_replays.push_back(line);g.raid25_journal.push_back(line);
      g.battle_replay.push_back(line);g.raid_history.push_back(line);g.replays15.push_back(line);
      if(g.raid25_replays.size()>30)g.raid25_replays.erase(g.raid25_replays.begin(),g.raid25_replays.end()-30);
      if(g.raid25_journal.size()>60)g.raid25_journal.erase(g.raid25_journal.begin(),g.raid25_journal.end()-60);
      if(g.battle_replay.size()>20)g.battle_replay.erase(g.battle_replay.begin(),g.battle_replay.end()-20);
      if(g.raid_history.size()>30)g.raid_history.erase(g.raid_history.begin(),g.raid_history.end()-30);
      if(g.replays15.size()>30)g.replays15.erase(g.replays15.begin(),g.replays15.end()-30);
      gain_player_xp(stars?45:15);event_bump("battle",now);
      return respond(stars>0,line+fmt::format(" Ligue {} ({} pts){}.",league_name13(g.league_points),g.league_points,
        stars?" Bouclier 4 h activé":" Revanche disponible, aucun pet perdu"),now).dump();}
    if(op=="menu16_battle"){g.menu16_battles++;
      return respond(true,"⚔️ Bataille du lobby lancée",now).dump();}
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
    diag_push("Commande inconnue ignorée sans casse : " + op);
    return respond(false, "Commande inconnue : " + op, now).dump();
  } catch (const std::exception& e) {
    logger()->error("Erreur commande {} : {}", op, e.what());
    try{ diag_push("Erreur récupérable sur " + op + " : partie intacte"); }catch(...){}
    return json{{"ok", false}, {"msg", std::string("Erreur interne : ") + e.what()}}.dump();
  }
}

std::string handle_command(const std::string& command_json) {
  json cmd; try{ cmd=json::parse(command_json); }catch(...){ cmd=json::object(); }
  std::string op=cmd.value("op",std::string("state"));
  int64_t now=cmd.value("now",int64_t(0));
  std::string out=handle_command_inner33(command_json);
  try{
    json r=json::parse(out);
    if(r.value("ok",false)&&g_started&&op!="state"&&op!="tick"&&op!="load"&&
       op!="new_game"&&op!="import_save"&&op!="reset"&&op.rfind("legend_",0)!=0){
      std::string note=legend_record33(op,cmd,now);
      if(!note.empty()||true){
        bool full=r.contains("state")&&r["state"].contains("catalog");
        r["state"]=snapshot(now,full);
        if(!note.empty()) r["msg"]=r.value("msg",std::string(""))+note;
        out=r.dump();
      }
    }
  }catch(...){ /* la réponse d'origine reste valable */ }
  return out;
}
}  // namespace leaf::dragons
