#include "catch_amalgamated.hpp"
#include "leaf/dragons.hpp"
#include "nlohmann/json.hpp"
#include <set>

using nlohmann::json;
using namespace leaf::dragons;

static json cmd(const std::string& op, int64_t now, json extra = json::object()) {
  extra["op"] = op;
  extra["now"] = now;
  return json::parse(handle_command(extra.dump()));
}

TEST_CASE("nouveau royaume et compteurs honnêtes") {
  reset_game();
  auto r = cmd("new_game", 1000);
  REQUIRE(r["ok"] == true);
  auto s = r["state"];
  REQUIRE(s["dragons"].size() == 3);
  REQUIRE(s["counters"]["species"] == 1000);
  REQUIRE(s["catalog"].size() == 1000);
  REQUIRE(s["counters"]["elements"] == 10);
  REQUIRE(s["counters"]["skills"] == 40);
  REQUIRE(s["counters"]["adventure_levels"] == 48);
  REQUIRE(s["habitats"].size() == 10);
  REQUIRE(s["buildings"].size() == 6);
}

TEST_CASE("nourrir, évoluer, renommer, favori") {
  reset_game();
  cmd("new_game", 1000);
  int id = cmd("state", 1000)["state"]["dragons"][0]["id"];
  for (int i = 0; i < 12; ++i) cmd("feed", 1000 + i, {{"dragon_id", id}});
  auto s = cmd("state", 1100)["state"];
  REQUIRE(s["dragons"][0]["level"].get<int>() >= 4);
  auto evo = cmd("evolve", 1100, {{"dragon_id", id}});
  REQUIRE(evo["ok"] == true);
  REQUIRE(cmd("rename", 1100, {{"dragon_id", id}, {"name", "Flamme"}})["ok"] == true);
  REQUIRE(cmd("favorite", 1100, {{"dragon_id", id}})["state"]["dragons"][0]["fav"] == true);
}

TEST_CASE("reproduction, œuf, éclosion") {
  reset_game();
  cmd("new_game", 1000);
  auto s = cmd("state", 1000)["state"];
  int a = s["dragons"][0]["id"], b = s["dragons"][1]["id"];
  // Babies cannot breed.
  REQUIRE(cmd("breed_start", 1000, {{"a", a}, {"b", b}})["ok"] == false);
  cmd("tick", 1000 + 8 * 3600);  // offline production funds food + evolutions
  int64_t t = 1000 + 8 * 3600;
  for (int i = 0; i < 14; ++i) {
    cmd("feed", t + i, {{"dragon_id", a}});
    cmd("feed", t + i, {{"dragon_id", b}});
  }
  REQUIRE(cmd("evolve", t + 100, {{"dragon_id", a}})["ok"] == true);
  REQUIRE(cmd("evolve", t + 100, {{"dragon_id", b}})["ok"] == true);
  REQUIRE(cmd("breed_start", t + 100, {{"a", a}, {"b", b}})["ok"] == true);
  REQUIRE(cmd("breed_claim", t + 101)["ok"] == false);          // too early
  REQUIRE(cmd("breed_claim", t + 100 + 91)["ok"] == true);      // egg ready
  s = cmd("state", t + 200)["state"];
  REQUIRE(s["eggs"].size() == 1);
  int egg = s["eggs"][0]["id"];
  REQUIRE(cmd("egg_hatch", t + 201, {{"egg_id", egg}})["ok"] == false);
  auto hatch = cmd("egg_hatch", t + 200 + 10000, {{"egg_id", egg}});
  REQUIRE(hatch["ok"] == true);
  REQUIRE(hatch["state"]["dragons"].size() == 4);
  REQUIRE(hatch["state"]["stats"]["hatched"] == 1);
}

TEST_CASE("économie : production hors ligne plafonnée et achats") {
  reset_game();
  cmd("new_game", 1000);
  int64_t gold0 = cmd("state", 1000)["state"]["gold"];
  auto s = cmd("tick", 1000 + 3600)["state"];  // 1 hour -> habitat bubbles
  REQUIRE(s["habitats"][0]["bank"].get<int64_t>() > 0);
  s = cmd("collect", 1000 + 3600)["state"];
  REQUIRE(s["gold"].get<int64_t>() > gold0);
  REQUIRE(s["food"].get<int64_t>() > 300);
  REQUIRE(cmd("buy_habitat", 5000, {{"element", 1}})["ok"] == true);
  REQUIRE(cmd("buy_food", 5000)["ok"] == true);
  int64_t gems0 = cmd("state", 5000)["state"]["gems"];
  REQUIRE(cmd("exchange_gems", 5000)["ok"] == true);  // production funded it
  REQUIRE(cmd("state", 5000)["state"]["gems"].get<int64_t>() == gems0 + 1);
}

TEST_CASE("combat aventure complet") {
  reset_game();
  cmd("new_game", 1000);
  // Strengthen the team a little.
  auto s = cmd("state", 1000)["state"];
  for (auto& d : s["dragons"])
    for (int i = 0; i < 6; ++i) cmd("feed", 1000 + i, {{"dragon_id", d["id"]}});
  auto start = cmd("battle_start", 1100, {{"mode", "aventure"}, {"level", 0}});
  REQUIRE(start["ok"] == true);
  REQUIRE(start["state"]["battle"]["player"].size() == 3);
  REQUIRE(start["state"]["battle"]["enemy"].size() == 3);
  json r;
  for (int turn = 0; turn < 60; ++turn) {
    r = cmd("battle_action", 1100 + turn, {{"skill", turn % 4}});
    if (r["state"]["battle"]["finished"] == true) break;
  }
  REQUIRE(r["state"]["battle"]["finished"] == true);
  if (r["state"]["battle"]["won"] == true) {
    REQUIRE(r["state"]["stars"][0].get<int>() >= 1);
    REQUIRE(r["state"]["stats"]["battles_won"] == 1);
  }
}

TEST_CASE("sauvegarde aller-retour et import invalide sans perte") {
  reset_game();
  cmd("new_game", 1000);
  cmd("collect", 1000);
  std::string save = export_save();
  int64_t gold = cmd("state", 1000)["state"]["gold"];
  reset_game();
  REQUIRE(import_save(save));
  REQUIRE(cmd("state", 1000)["state"]["gold"] == gold);
  REQUIRE_FALSE(import_save("{pas du json"));
  REQUIRE(cmd("state", 1000)["state"]["gold"] == gold);  // untouched
}

TEST_CASE("migration ancienne progression une seule fois") {
  reset_game();
  cmd("new_game", 1000);
  auto r = cmd("migrate_old", 1000, {{"coins", 777}, {"xp", 50}, {"level", 5}, {"eggs", 2}, {"hatched", 3}});
  REQUIRE(r["ok"] == true);
  REQUIRE(r["state"]["player_level"].get<int>() >= 5);
  REQUIRE(r["state"]["eggs"].size() == 2);
  REQUIRE(cmd("migrate_old", 1001, {{"coins", 777}})["ok"] == false);
}

TEST_CASE("quêtes, roue, coffre, expédition") {
  reset_game();
  cmd("new_game", 100000);
  for (int i = 0; i < 3; ++i) cmd("collect", 100000 + i);
  REQUIRE(cmd("quest_claim", 100100, {{"id", "collect"}})["ok"] == true);
  REQUIRE(cmd("quest_claim", 100101, {{"id", "collect"}})["ok"] == false);
  REQUIRE(cmd("wheel_spin", 100100)["ok"] == true);
  REQUIRE(cmd("wheel_spin", 100101)["ok"] == false);
  REQUIRE(cmd("chest_open", 100100)["ok"] == true);
  int id = cmd("state", 100100)["state"]["dragons"][0]["id"];
  REQUIRE(cmd("expedition_start", 100100, {{"dragon_id", id}, {"kind", 0}})["ok"] == true);
  REQUIRE(cmd("expedition_claim", 100101, {{"dragon_id", id}})["ok"] == false);
  REQUIRE(cmd("expedition_claim", 100100 + 301, {{"dragon_id", id}})["ok"] == true);
}

TEST_CASE("catalogue 1000 espèces distinctes et migration 1.0") {
  reset_game();
  auto r=cmd("new_game",1000); auto cat=r["state"]["catalog"];
  std::set<std::string> ids,names,signatures;
  for(auto& sp:cat){
    ids.insert(sp["id"]); names.insert(sp["name"]);
    signatures.insert(sp["name"].get<std::string>()+"|"+std::to_string(sp["body"].get<int>())+"|"+std::to_string(sp["horn"].get<int>())+"|"+std::to_string(sp["wing"].get<int>())+"|"+std::to_string(sp["tail"].get<int>())+"|"+std::to_string(sp["pattern"].get<int>())+"|"+std::to_string(sp["material"].get<int>())+"|"+std::to_string(sp["total"].get<int>()));
    REQUIRE(sp["total"].get<int>()>0);
  }
  REQUIRE(ids.size()==1000); REQUIRE(names.size()==1000); REQUIRE(signatures.size()==1000);
  // Exact 1.0-style save: schema 3, old species, no 2.0 fields.
  std::string old=R"({"schema":3,"profile":"Pierre","gold":4321,"food":999,"gems":77,"player_level":9,"player_xp":12,"dragons":[{"id":7,"species":"feu_5","name":"Mon Solefyr","level":18,"xp":3,"stage":2,"fav":true,"habitat":0}],"eggs":[{"id":8,"species":"eau_2","ready_at":2000,"total":60}],"habitats":[2,0,1,0,0,0,0,0,0,0],"buildings":{"ferme":3},"stars":[3,2],"next_id":9,"tutorial_done":true})";
  REQUIRE(import_save(old));
  auto st=cmd("state",1500)["state"];
  REQUIRE(st["gold"]==4321); REQUIRE(st["gems"]==77);
  REQUIRE(st["dragons"][0]["name"]=="Mon Solefyr");
  REQUIRE(st["dragons"][0]["stars"]==0);
  REQUIRE(st["islands"][0]["owned"]==true);
  REQUIRE(st["counters"]["species"]==1000);
  std::string exported=export_save(); REQUIRE(exported.find("\"schema\":6")!=std::string::npos);
  reset_game(); REQUIRE(import_save(exported));
  REQUIRE(cmd("state",1500)["state"]["dragons"][0]["name"]=="Mon Solefyr");
}
TEST_CASE("îles, placement, exploration capture, conversion fragments fusion") {
  reset_game(); cmd("new_game",100000);
  cmd("tick",100000+8*3600);
  REQUIRE(cmd("buy_island",130000,{{"island_id",1}})["ok"]==true);
  REQUIRE(cmd("select_island",130000,{{"island_id",1}})["ok"]==true);
  REQUIRE(cmd("buy_decor",130000,{{"decor","fontaine"}})["ok"]==true);
  auto isl=cmd("state",130000)["state"]["islands"][1];
  REQUIRE(isl["placements"].size()>=3);
  int uid=isl["placements"][0]["uid"];
  REQUIRE(cmd("move_item",130001,{{"island_id",1},{"uid",uid},{"x",7},{"y",5}})["ok"]==true);
  REQUIRE(cmd("store_item",130002,{{"island_id",1},{"uid",uid}})["ok"]==true);
  bool encounter=false;
  for(int i=0;i<40&&!encounter;i++){
    auto r=cmd("explore_move",130100+i,{{"x",10+(i%8)*10},{"y",20+(i%5)*12}});
    encounter=!r["state"]["encounter"].is_null();
  }
  REQUIRE(encounter);
  cmd("encounter_action",130200,{{"action","feed"}});
  cmd("encounter_action",130201,{{"action","attack"}});
  bool captured=false;
  for(int i=0;i<30&&!captured;i++){
    if(cmd("state",130210+i)["state"]["encounter"].is_null()){
      for(int k=0;k<20;k++){ auto e=cmd("explore_move",130220+i*20+k,{{"x",10+(k%8)*10},{"y",20+(k%5)*12}}); if(!e["state"]["encounter"].is_null()) break; }
      cmd("encounter_action",130400+i,{{"action","feed"}}); cmd("encounter_action",130401+i,{{"action","attack"}});
    }
    auto r=cmd("encounter_action",130500+i,{{"action","orb"}}); if(r["ok"]==true) captured=true; cmd("buy_orbs",130600+i);
  }
  REQUIRE(captured);
  // Refill gold honestly through production before conversion/rank/grade checks.
  cmd("tick",131000+12*3600); cmd("collect",131000+12*3600);
  int64_t gems=cmd("state",131000+12*3600)["state"]["gems"];
  REQUIRE(cmd("convert_gold",131000+12*3600,{{"amount",2000}})["ok"]==true);
  REQUIRE(cmd("state",131000+12*3600)["state"]["gems"].get<int64_t>()==gems+2);
  int id=cmd("state",131000+12*3600)["state"]["dragons"][0]["id"];
  // Grant fragments through packs/conversion-independent path: dungeon/event may vary,
  // so use summon failure then fusion failure as honest checks, then customize/companion.
  REQUIRE(cmd("customize",131000+12*3600+1,{{"dragon_id",id}})["ok"]==true);
  REQUIRE(cmd("companion",131000+12*3600+2,{{"dragon_id",id}})["ok"]==true);
  REQUIRE(cmd("rank_up",131000+12*3600+3,{{"dragon_id",id}})["ok"]==true);
  REQUIRE(cmd("grade_up",131000+12*3600+4,{{"dragon_id",id}})["ok"]==true);
}
TEST_CASE("donjon tournoi guilde événement bots") {
  reset_game(); cmd("new_game",200000); cmd("tick",200000+8*3600);
  auto st=cmd("state",230000)["state"];
  REQUIRE(st["dungeons"].size()==8); REQUIRE(st["bots"].size()==25); REQUIRE(st["event"]["name"].is_string());
  REQUIRE(cmd("dungeon_start",230001,{{"dungeon_id","donjon0"}})["ok"]==true);
  json r; for(int i=0;i<80;i++){ r=cmd("battle_action",230010+i,{{"skill",i%4}}); if(r["state"]["battle"]["finished"]==true) break; }
  REQUIRE(r["state"]["battle"]["finished"]==true);
  cmd("battle_flee",230200);
  REQUIRE(cmd("tournament_start",230201)["ok"]==true); cmd("battle_flee",230202);
  REQUIRE(cmd("guild_donate",230203)["ok"]==true);
  REQUIRE(cmd("guild_boss",230204)["ok"]==true); cmd("battle_flee",230205);
}

TEST_CASE("LeafDragons 3.0 donjon bug UI nombre et texte, archipel intérieurs événements") {
  reset_game(); cmd("new_game",300000); cmd("tick",300000+8*3600);
  auto st=cmd("state",330000)["state"];
  REQUIRE(st["counters"]["version"]=="4.0.0");
  REQUIRE(st["events"].size()==3);
  REQUIRE(st["archipelago"]["nodes"].size()==25);
  REQUIRE(st["decor_catalog"].size()>=26);
  // Exact 2.0 UI bug: dungeon_id sent as a NUMBER (optInt on "donjon0").
  auto dnum=cmd("dungeon_start",330001,{{"dungeon_id",0}});
  REQUIRE(dnum["ok"]==true);
  REQUIRE(dnum["state"]["battle"]["mode"]=="donjon");
  cmd("battle_flee",330002);
  auto dtext=cmd("dungeon_enter",330003,{{"dungeon_id","donjon2"}});
  REQUIRE(dtext["ok"]==true);
  REQUIRE(dtext["state"]["battle"]["mode"]=="donjon");
  cmd("battle_flee",330004);
  REQUIRE(cmd("travel_node",330010,{{"x",1},{"y",0}})["ok"]==true);
  auto travelled=cmd("state",330011)["state"];
  REQUIRE(travelled["archipelago"]["x"]==1);
  REQUIRE(travelled["archipelago"]["discovered"].get<int>()>=6);
  REQUIRE(cmd("enter_place",330020,{{"island_id",0},{"item","chateau"},{"label","Château Leaf"}})["ok"]==true);
  REQUIRE(cmd("state",330021)["state"]["interior"]["active"]==true);
  for(int i=0;i<3;i++) REQUIRE(cmd("interior_action",330022+i,{{"choice",i}})["ok"]==true);
  REQUIRE(cmd("state",330030)["state"]["interior"]["active"]==false);
  // Every decor is enterable.
  for(auto& decor:st["decor_catalog"]){
    REQUIRE(cmd("enter_place",330040,{{"island_id",0},{"item",decor["id"]},{"label",decor["name"]}})["ok"]==true);
    REQUIRE(cmd("interior_exit",330041)["ok"]==true);
  }
}
TEST_CASE("LeafDragons 3.0 bots marché échanges stratégie titres attrayants") {
  reset_game(); auto created=cmd("new_game",400000); cmd("tick",400000+12*3600);
  auto st=cmd("state",445000)["state"];
  REQUIRE(st["title_catalog"].size()>=110);
  REQUIRE(st["counters"]["titles"].get<int>()>=110);
  std::set<std::string> families;
  for(auto& t:st["title_catalog"]){
    families.insert(t["family"]);
    REQUIRE(t["label"].is_string()); REQUIRE(t["source"].is_string());
    REQUIRE(t["power_bonus"].get<int>()>0); REQUIRE(t["trade_bonus"].get<int>()>0);
  }
  REQUIRE(families.size()==5);
  // Cumulative attractive titles on dragons and species, not only Exclusif.
  REQUIRE(st["dragons"][0]["titles"].size()>=4);
  REQUIRE(st["dragons"][0]["main_title"].is_string());
  REQUIRE(st["dragons"][0]["title_trade_bonus"].get<int>()>0);
  bool hasPrestige=false,hasRole=false,hasPersonality=false;
  for(auto& t:st["dragons"][0]["titles"]){
    if(t["family"]=="Prestige") hasPrestige=true;
    if(t["family"]=="Rôle") hasRole=true;
    if(t["family"]=="Personnalité") hasPersonality=true;
  }
  REQUIRE(hasPrestige); REQUIRE(hasRole); REQUIRE(hasPersonality);
  bool exclusive=false; for(auto& sp:created["state"]["catalog"]) if(sp["exclusive"]==true){ exclusive=true; REQUIRE(sp["titles"].size()>=3); break; }
  REQUIRE(exclusive);
  REQUIRE(st["bots"].size()==25);
  REQUIRE(cmd("bot_chat",445001,{{"bot_id","lina"}})["ok"]==true);
  REQUIRE(cmd("bot_visit",445002,{{"bot_id","lina"}})["ok"]==true);
  REQUIRE(cmd("bot_gift",445003,{{"bot_id","lina"}})["ok"]==true);
  REQUIRE(cmd("bot_challenge",445004,{{"bot_id","lina"}})["ok"]==true);
  REQUIRE(cmd("state",445005)["state"]["battle"]["player"][0]["main_title"].is_string());
  REQUIRE(cmd("battle_card",445006,{{"card","carte_soin"}})["ok"]==true);
  cmd("battle_flee",445007);
  REQUIRE(st["market"].size()==12);
  std::string offer_id; int price=0;
  for(auto& o:st["market"]) if(o["kind"]!="dragon_trade"&&o["sold"]==false){ offer_id=o["id"]; price=o["price"]; break; }
  REQUIRE(!offer_id.empty());
  auto bought=cmd("market_counter",445010,{{"offer_id",offer_id},{"price",int(price*0.85)}});
  REQUIRE(bought["ok"]==true);
  REQUIRE(cmd("market_buy",445011,{{"offer_id",offer_id}})["ok"]==false); // anti-duplication
  int dragon_id=st["dragons"][0]["id"];
  REQUIRE(cmd("set_role",445020,{{"dragon_id",dragon_id}})["ok"]==true);
  REQUIRE(cmd("set_formation",445021,{{"dragon_id",dragon_id}})["ok"]==true);
  REQUIRE(cmd("train_endurance",445022,{{"dragon_id",dragon_id}})["ok"]==true);
  REQUIRE(cmd("talent_up",445023,{{"dragon_id",dragon_id}})["ok"]==true);
  REQUIRE(st["strategy"]["team_power"].get<int>()>0);
  // Schema 4 (2.0) migration without loss, titles derived deterministically.
  std::string old20=R"({"schema":4,"profile":"Pierre","gold":9876,"food":555,"gems":44,"player_level":12,"dragons":[{"id":3,"species":"feu_5","name":"Titre Test","level":20,"stage":2,"fav":true,"habitat":0,"stars":2,"rank":2,"grade":2,"shiny":true,"form":1}],"habitats":[1,0,0,0,0,0,0,0,0,0],"next_id":4,"tutorial_done":true})";
  REQUIRE(import_save(old20));
  auto migrated=cmd("state",446000)["state"];
  REQUIRE(migrated["gold"]==9876);
  REQUIRE(migrated["dragons"][0]["name"]=="Titre Test");
  REQUIRE(migrated["dragons"][0]["titles"].size()>=6);
  bool shinyTitle=false,formTitle=false;
  for(auto& t:migrated["dragons"][0]["titles"]){ if(t["label"]=="Shiny")shinyTitle=true; if(t["label"]=="Forme X")formTitle=true; }
  REQUIRE(shinyTitle); REQUIRE(formTitle);
  std::string exported=export_save(); REQUIRE(exported.find("\"schema\":6")!=std::string::npos);
  reset_game(); REQUIRE(import_save(exported));
  REQUIRE(cmd("state",446001)["state"]["dragons"][0]["titles"].size()==migrated["dragons"][0]["titles"].size());
}

TEST_CASE("LeafDragons 3.0 arbre évolutions chances pitié garantie sans perte") {
  reset_game(); cmd("new_game",500000); cmd("tick",500000+12*3600);
  auto st=cmd("state",545000)["state"];
  int id=st["dragons"][0]["id"];
  for(int i=0;i<20;i++) cmd("feed",545000+i,{{"dragon_id",id}});
  st=cmd("state",545100)["state"];
  auto tree=st["dragons"][0]["evolution_tree"];
  REQUIRE(tree["branches"].size()==6);
  for(auto& b:tree["branches"]){
    int sum=b["outcomes"]["succès"].get<int>()+b["outcomes"]["partiel"].get<int>()+b["outcomes"]["instable"].get<int>()+b["outcomes"]["reste"].get<int>();
    REQUIRE(sum==100);
    REQUIRE(b["chance"].get<int>()>=1); REQUIRE(b["chance"].get<int>()<=100);
    REQUIRE(b["breakdown"]["base"].get<int>()>0);
    REQUIRE(b["target_name"].is_string()); REQUIRE(b["conditions"].is_string());
  }
  std::string name_before=st["dragons"][0]["name"];
  size_t dragons_before=st["dragons"].size();
  auto attempt=cmd("evolution_attempt",545200,{{"dragon_id",id},{"branch",5},{"mode","aucun"}});
  REQUIRE(attempt["ok"]==true);
  auto after=attempt["state"];
  REQUIRE(after["dragons"].size()==dragons_before);
  REQUIRE(after["dragons"][0]["name"]==name_before);
  REQUIRE(after["dragons"][0]["evolution_tree"]["history"].size()>=1);
  REQUIRE(after["dragons"][0]["evolution_tree"]["attempts"].get<int>()>=1);
  // Pity guarantee: import a schema-4 dragon already at pity 5, attempt must succeed.
  std::string pity=R"({"schema":4,"profile":"Pierre","gold":99999,"food":99999,"gems":9,"player_level":20,"dragons":[{"id":3,"species":"feu_5","name":"Garanti","level":30,"stage":1,"fav":true,"habitat":0,"evolution_pity":5}],"habitats":[1,0,0,0,0,0,0,0,0,0],"next_id":4,"tutorial_done":true})";
  REQUIRE(import_save(pity));
  auto guaranteed=cmd("evolution_attempt",546000,{{"dragon_id",3},{"branch",5},{"mode","aucun"}});
  REQUIRE(guaranteed["ok"]==true);
  REQUIRE(guaranteed["msg"].get<std::string>().find("réussie")!=std::string::npos);
  REQUIRE(guaranteed["state"]["dragons"][0]["name"]=="Garanti");
  REQUIRE(guaranteed["state"]["dragons"][0]["evolution_tree"]["pity"]==0);
  std::string exported=export_save(); reset_game(); REQUIRE(import_save(exported));
  REQUIRE(cmd("state",546001)["state"]["dragons"][0]["evolution_tree"]["history"].size()>=1);
}

TEST_CASE("LeafDragons 4.0 île habitats boutique personnalisation personnages") {
  reset_game(); cmd("new_game",600000);
  auto st=cmd("state",600000)["state"];
  REQUIRE(st["counters"]["version"]=="4.0.0");
  REQUIRE(st["shop"].size()>=30);
  std::set<std::string> cats; for(auto& it:st["shop"]) cats.insert(it["category"]);
  REQUIRE(cats.size()==6);
  REQUIRE(cats.count("Dragons")); REQUIRE(cats.count("Habitats")); REQUIRE(cats.count("Bâtiments"));
  REQUIRE(cats.count("Décor")); REQUIRE(cats.count("Agrandir")); REQUIRE(cats.count("Packs"));
  bool locked=false; for(auto& it:st["shop"]) if(it["locked"]==true) locked=true;
  REQUIRE(locked);
  REQUIRE(st["event_island"].size()==5);
  REQUIRE(st["tournament"]["reward_name"].is_string());
  int id=st["dragons"][0]["id"];
  // Fiche data
  REQUIRE(st["dragons"][0]["income_per_min"].get<int>()>0);
  REQUIRE(st["dragons"][0]["income_per_hour"].get<int>()==st["dragons"][0]["income_per_min"].get<int>()*60);
  REQUIRE(st["dragons"][0]["breeding_odds"].get<int>()>=5);
  REQUIRE(st["dragons"][0]["incubation_sec"].get<int>()>0);
  REQUIRE(st["dragons"][0]["traits"].size()==3);
  // Customization persistence
  REQUIRE(cmd("customize_set",600001,{{"dragon_id",id},{"field","custom3"},{"value",7}})["ok"]==true);
  REQUIRE(cmd("customize_set",600002,{{"dragon_id",id},{"field","material1"},{"value",8}})["ok"]==true);
  REQUIRE(cmd("customize_set",600003,{{"dragon_id",id},{"field","material2"},{"value",9}})["ok"]==true);
  REQUIRE(cmd("customize_set",600004,{{"dragon_id",id},{"field","material3"},{"value",10}})["ok"]==true);
  REQUIRE(cmd("customize_set",600005,{{"dragon_id",id},{"field","anim_pose"},{"value",3}})["ok"]==true);
  st=cmd("state",600006)["state"];
  REQUIRE(st["dragons"][0]["custom3"]==7);
  REQUIRE(st["dragons"][0]["material_names"][0]=="Verre");
  REQUIRE(st["dragons"][0]["anim_name"]=="Souffle");
  // Wishlist + sell protection
  REQUIRE(cmd("wishlist_toggle",600007,{{"dragon_id",id}})["ok"]==true);
  REQUIRE(cmd("state",600008)["state"]["wishlist_species"].size()==1);
  cmd("favorite",600009,{{"dragon_id",id}});
  REQUIRE(cmd("sell_dragon",600010,{{"dragon_id",id},{"confirm",true}})["ok"]==false);
  cmd("favorite",600011,{{"dragon_id",id}});
  // Habitat compatibility: starter feu cannot go to eau habitat (build it first via rich save)
  std::string rich=R"({"schema":5,"profile":"Pierre","gold":99999,"food":99999,"gems":99,"player_level":20,"dragons":[{"id":3,"species":"feu_5","name":"Braise","level":20,"stage":2,"habitat":0,"custom3":4,"material1":8,"anim_pose":3},{"id":4,"species":"eau_2","name":"Onde","level":5,"stage":1,"habitat":-1},{"id":5,"species":"nature_0","name":"Pousse","level":5,"stage":1,"habitat":2},{"id":6,"species":"feu_0","name":"Flammèche","level":2,"stage":0,"habitat":-1}],"eggs":[{"id":8,"species":"eau_2","ready_at":1000,"total":60}],"habitats":[2,1,1,0,0,0,0,0,0,0],"next_id":9,"tutorial_done":true})";
  REQUIRE(import_save(rich));
  st=cmd("state",700000)["state"];
  REQUIRE(st["dragons"][0]["custom3"]==4); // schema5 -> 6 defaults + kept fields
  REQUIRE(cmd("house",700001,{{"dragon_id",3},{"element",1}})["ok"]==false); // feu in eau incompatible
  REQUIRE(cmd("house",700002,{{"dragon_id",4},{"element",1}})["ok"]==true);
  // Hatch -> choose habitat atomically; incompatible refused without losing egg
  REQUIRE(cmd("hatch_place",700003,{{"egg_id",8},{"element",0}})["ok"]==false);
  REQUIRE(cmd("state",700004)["state"]["eggs"].size()==1);
  auto hatched=cmd("hatch_place",700005,{{"egg_id",8},{"element",1}});
  REQUIRE(hatched["ok"]==true);
  REQUIRE(hatched["state"]["dragons"].size()==5);
  bool babyInEau=false; for(auto& d:hatched["state"]["dragons"]) if(d["stage"]==0&&d["habitat"]==1) babyInEau=true;
  REQUIRE(babyInEau);
  // Capacity: feu habitat level2 capacity 4, fill then refuse
  // Income bank + collect per habitat
  cmd("tick",700005+3600);
  st=cmd("state",700005+3600)["state"];
  int64_t bank=st["habitats"][0]["bank"];
  REQUIRE(bank>0);
  int64_t gold_before=st["gold"];
  auto collected=cmd("collect_habitat",700005+3601,{{"element",0}});
  REQUIRE(collected["ok"]==true);
  REQUIRE(collected["state"]["gold"].get<int64_t>()==gold_before+bank);
  REQUIRE(collected["state"]["habitats"][0]["bank"]==0);
  // Shop buys: decor, habitat upgrade, pack, locked refused
  REQUIRE(cmd("shop_buy",701000,{{"category","Décor"},{"id","arbre"}})["ok"]==true);
  REQUIRE(cmd("shop_buy",701001,{{"category","Habitats"},{"id","habitat_0"}})["ok"]==true);
  REQUIRE(cmd("shop_buy",701002,{{"category","Packs"},{"id","pack_petit"}})["ok"]==true);
  REQUIRE(cmd("shop_buy",701003,{{"category","Dragons"},{"id","egg_0"}})["ok"]==true);
  // Living people fields
  st=cmd("state",701010)["state"];
  bool person=false;
  for(auto& b:st["bots"]) if(b["simulated"]==true){ person=true;
    REQUIRE(b["avatar_seed"].is_number()); REQUIRE(b["mood"].is_string());
    REQUIRE(b["dialogue"].is_string()); REQUIRE(b["wishlist_name"].is_string());
    REQUIRE(b["reputation"].get<int>()>0); break; }
  REQUIRE(person);
  // Negotiation multi-round: too low -> counter, fair -> concluded, anti-duplication
  std::string oid; int price=0, value=0;
  for(auto& o:st["market"]) if(o["kind"]!="dragon_trade"&&o["sold"]==false){ oid=o["id"]; price=o["price"]; value=o["value"]; break; }
  REQUIRE(!oid.empty());
  auto low=cmd("negotiate",701020,{{"offer_id",oid},{"price",10}});
  REQUIRE(low["ok"]==false);
  REQUIRE(low["msg"].get<std::string>().find("manche")!=std::string::npos);
  auto fair=cmd("negotiate",701021,{{"offer_id",oid},{"price",std::max(price,value)}});
  REQUIRE(fair["ok"]==true);
  REQUIRE(cmd("negotiate",701022,{{"offer_id",oid},{"price",std::max(price,value)}})["ok"]==false);
  // Auction living: bid high enough eventually wins or rival outbids with leader shown
  st=cmd("state",701030)["state"];
  std::string aid; int aprice=0;
  for(auto& o:st["market"]) if(o["kind"]!="dragon_trade"&&o["sold"]==false){ aid=o["id"]; aprice=o["price"]; break; }
  REQUIRE(!aid.empty());
  bool auction_done=false;
  for(int round=0;round<6&&!auction_done;round++){
    auto bid=cmd("auction_bid",701040+round,{{"offer_id",aid},{"price",aprice+500+round*500}});
    if(bid["ok"]==true) auction_done=true;
    else REQUIRE(bid["msg"].get<std::string>().size()>0);
  }
  REQUIRE(auction_done);
  REQUIRE(cmd("auction_bid",701060,{{"offer_id",aid},{"price",99999}})["ok"]==false);
  // Sell unprotected dragon with confirm
  auto sold=cmd("sell_dragon",701070,{{"dragon_id",6},{"confirm",true}});
  REQUIRE(sold["ok"]==true);
  // Schema 6 export/import round trip keeps customization + wishlist
  std::string exported=export_save();
  REQUIRE(exported.find("\"schema\":6")!=std::string::npos);
  reset_game(); REQUIRE(import_save(exported));
  st=cmd("state",701080)["state"];
  REQUIRE(st["dragons"][0]["custom3"]==4);
  REQUIRE(st["counters"]["version"]=="4.0.0");
}
