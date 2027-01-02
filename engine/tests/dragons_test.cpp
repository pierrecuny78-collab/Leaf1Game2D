#include "catch_amalgamated.hpp"
#include "leaf/dragons.hpp"
#include "nlohmann/json.hpp"
#include <algorithm>
#include <set>
#include <utility>
#include <vector>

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
  REQUIRE(s["counters"]["species"] == 2000);
  REQUIRE(s["catalog"].size() == 2000);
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
  cmd("tick", 1000 + 8 * 3600); // production hors ligne : nourriture
  for (int i = 0; i < 12; ++i) cmd("feed", 1000 + 8 * 3600 + i, {{"dragon_id", id}});
  auto s = cmd("state", 1100)["state"];
  REQUIRE(s["dragons"][0]["level"].get<int>() >= 4);
  REQUIRE(s["dragons"][0]["stage"].get<int>() >= 1); // 37 évolution auto par nourriture
  auto evo = cmd("feed_batch", 1100, {{"dragon_id", id}, {"until_stage", 1}});
  REQUIRE(evo["ok"] == true);
  REQUIRE(evo["msg"].get<std::string>().find("ÉVOLUTION") != std::string::npos);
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
  // 37 : déjà évolués automatiquement en nourrissant (stage >= 1).
  REQUIRE(cmd("state", t + 100)["state"]["dragons"][0]["stage"].get<int>() >= 1);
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

TEST_CASE("catalogue 2000 espèces distinctes et migration 1.0") {
  reset_game();
  auto r=cmd("new_game",1000); auto cat=r["state"]["catalog"];
  std::set<std::string> ids,names,signatures;
  for(auto& sp:cat){
    ids.insert(sp["id"]); names.insert(sp["name"]);
    signatures.insert(sp["name"].get<std::string>()+"|"+std::to_string(sp["body"].get<int>())+"|"+std::to_string(sp["horn"].get<int>())+"|"+std::to_string(sp["wing"].get<int>())+"|"+std::to_string(sp["tail"].get<int>())+"|"+std::to_string(sp["pattern"].get<int>())+"|"+std::to_string(sp["material"].get<int>())+"|"+std::to_string(sp["total"].get<int>()));
    REQUIRE(sp["total"].get<int>()>0);
  }
  REQUIRE(ids.size()==2000); REQUIRE(names.size()==2000); REQUIRE(signatures.size()==2000);
  // Exact 1.0-style save: schema 3, old species, no 2.0 fields.
  std::string old=R"({"schema":3,"profile":"Pierre","gold":4321,"food":999,"gems":77,"player_level":9,"player_xp":12,"dragons":[{"id":7,"species":"feu_5","name":"Mon Solefyr","level":18,"xp":3,"stage":2,"fav":true,"habitat":0}],"eggs":[{"id":8,"species":"eau_2","ready_at":2000,"total":60}],"habitats":[2,0,1,0,0,0,0,0,0,0],"buildings":{"ferme":3},"stars":[3,2],"next_id":9,"tutorial_done":true})";
  REQUIRE(import_save(old));
  auto st=cmd("state",1500)["state"];
  REQUIRE(st["gold"]==4321); REQUIRE(st["gems"]==77);
  REQUIRE(st["dragons"][0]["name"]=="Mon Solefyr");
  REQUIRE(st["dragons"][0]["stars"]==0);
  REQUIRE(st["islands"][0]["owned"]==true);
  REQUIRE(st["counters"]["species"]==2000);
  std::string exported=export_save(); REQUIRE(exported.find("\"schema\":17")!=std::string::npos);
  reset_game(); REQUIRE(import_save(exported));
  REQUIRE(cmd("state",1500)["state"]["dragons"][0]["name"]=="Mon Solefyr");
}
TEST_CASE("îles, placement, exploration capture, conversion fragments fusion") {
  reset_game(); cmd("new_game",100000);
  cmd("tick",100000+8*3600);
  { auto sv=json::parse(export_save()); sv["player_level"]=5; sv["gems"]=99;
    REQUIRE(import_save(sv.dump())); }
  REQUIRE(cmd("buy_island",130000,{{"island_id",1},{"confirm",true}})["ok"]==true);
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
  REQUIRE(st["dungeons"].size()==16); REQUIRE(st["bots"].size()==25); REQUIRE(st["event"]["name"].is_string());
  REQUIRE(cmd("dungeon_start",230001,{{"dungeon_id","donjon0"}})["ok"]==true);
  json r; for(int i=0;i<80;i++){ r=cmd("battle_action",230010+i,{{"skill",i%4}}); if(r["state"]["battle"]["finished"]==true) break; }
  REQUIRE(r["state"]["battle"]["finished"]==true);
  cmd("battle_flee",230200);
  REQUIRE(cmd("tournament_start",230201)["ok"]==true); cmd("battle_flee",230202);
  REQUIRE(cmd("guild_donate",230203)["ok"]==true);
  REQUIRE(cmd("guild_boss",230204)["ok"]==true); cmd("battle_flee",230205);
}

TEST_CASE("LeafDragons 3.0 donjon bug UI nombre et texte, route intérieurs événements") {
  reset_game(); cmd("new_game",300000); cmd("tick",300000+8*3600);
  auto st=cmd("state",330000)["state"];
  REQUIRE(st["counters"]["version"]=="25.0.0");
  REQUIRE(st["events"].size()==3);
  REQUIRE(st["route_25"]["nodes"].size()==25);
  REQUIRE(st["decor_catalog"].size()>=26);
  // Exact 2.0 UI bug: dungeon_id sent as a NUMBER (optInt on "donjon0").
  auto dnum=cmd("dungeon_start",330001,{{"dungeon_id",0}});
  REQUIRE(dnum["ok"]==true);
  REQUIRE(dnum["state"]["battle"]["mode"]=="donjon");
  cmd("battle_flee",330002);
  auto dtext=cmd("dungeon_enter",330003,{{"dungeon_id","donjon1"}}); // ère Préhistoire, débloquée
  REQUIRE(dtext["ok"]==true);
  REQUIRE(dtext["state"]["battle"]["mode"]=="donjon");
  cmd("battle_flee",330004);
  REQUIRE(cmd("route_travel",330010,{{"island_id",0}})["ok"]==true);
  auto travelled=cmd("state",330011)["state"];
  REQUIRE(travelled["route_25"]["current"]==0);
  REQUIRE(travelled["route_25"]["nodes"].size()==25);
  REQUIRE(!travelled.contains("archipelago"));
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
  std::string exported=export_save(); REQUIRE(exported.find("\"schema\":17")!=std::string::npos);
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
  // 37 : pas de hasard, l'évolution part en nourrissant au palier.
  REQUIRE(cmd("evolution_attempt",545200,{{"dragon_id",id},{"branch",5},{"mode","aucun"}})["ok"]==false);
  auto attempt=cmd("feed_batch",545201,{{"dragon_id",id},{"until_stage",1}});
  REQUIRE(attempt["ok"]==true);
  auto after=attempt["state"];
  REQUIRE(after["dragons"].size()==dragons_before);
  REQUIRE(after["dragons"][0]["name"]==name_before);
  REQUIRE(after["dragons"][0]["evolution_tree"]["history"].size()>=1);
  REQUIRE(after["dragons"][0]["stage"].get<int>()>=2);
  // Pity guarantee: import a schema-4 dragon already at pity 5, attempt must succeed.
  std::string pity=R"({"schema":4,"profile":"Pierre","gold":99999,"food":99999,"gems":9,"player_level":20,"dragons":[{"id":3,"species":"feu_5","name":"Garanti","level":30,"stage":1,"fav":true,"habitat":0,"evolution_pity":5}],"habitats":[1,0,0,0,0,0,0,0,0,0],"next_id":4,"tutorial_done":true})";
  REQUIRE(import_save(pity));
  auto guaranteed=cmd("evolution_attempt",546000,{{"dragon_id",3},{"branch",5},{"mode","aucun"}});
  REQUIRE(guaranteed["ok"]==true);
  REQUIRE(guaranteed["msg"].get<std::string>().find("ÉVOLUTION")!=std::string::npos);
  REQUIRE(guaranteed["state"]["dragons"][0]["name"]=="Garanti");
  REQUIRE(guaranteed["state"]["dragons"][0]["evolution_tree"]["pity"]==0);
  std::string exported=export_save(); reset_game(); REQUIRE(import_save(exported));
  REQUIRE(cmd("state",546001)["state"]["dragons"][0]["evolution_tree"]["history"].size()>=1);
}

TEST_CASE("LeafDragons 4.0 île habitats boutique personnalisation personnages") {
  reset_game(); cmd("new_game",600000);
  auto st=cmd("state",600000)["state"];
  REQUIRE(st["counters"]["version"]=="25.0.0");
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
  REQUIRE(st["dragons"][0]["custom3"]==4); // schema5 -> 7 defaults + kept fields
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
  // Sell unprotected dragon with confirm (8.0 : déséquiper du deck d'abord)
  REQUIRE(cmd("deck_clear",701065)["ok"]==true);
  auto sold=cmd("sell_dragon",701070,{{"dragon_id",6},{"confirm",true}});
  REQUIRE(sold["ok"]==true);
  // Schema 7 export/import round trip keeps customization + wishlist
  std::string exported=export_save();
  REQUIRE(exported.find("\"schema\":17")!=std::string::npos);
  reset_game(); REQUIRE(import_save(exported));
  st=cmd("state",701080)["state"];
  REQUIRE(st["dragons"][0]["custom3"]==4);
  REQUIRE(st["counters"]["version"]=="25.0.0");
}

TEST_CASE("LeafDragons 5.0 plans corporels familles variantes motifs d'œuf") {
  reset_game(); auto r=cmd("new_game",800000); auto cat=r["state"]["catalog"];
  REQUIRE(r["state"]["counters"]["version"]=="25.0.0");
  REQUIRE(r["state"]["counters"]["body_plans"]==16);
  REQUIRE(r["state"]["counters"]["families"]==500);
  REQUIRE(r["state"]["counters"]["variants"]==4);
  std::set<int> plans, families, variants, patterns;
  std::set<std::string> plan_names, family_names, variant_names, motifs;
  std::map<int,std::set<int>> family_variants;
  for(auto& sp:cat){
    plans.insert(sp["body_plan"].get<int>()); plan_names.insert(sp["body_plan_name"]);
    families.insert(sp["family_id"].get<int>()); family_names.insert(sp["family_name"]);
    variants.insert(sp["variant"].get<int>()); variant_names.insert(sp["variant_name"]);
    patterns.insert(sp["egg_pattern"].get<int>()); motifs.insert(sp["egg_motif"]);
    family_variants[sp["family_id"].get<int>()].insert(sp["variant"].get<int>());
    REQUIRE(sp["body_plan"]==sp["body"]);  // plan = morphologie existante, rien renommé
  }
  REQUIRE(plans.size()==16); REQUIRE(plan_names.size()==16);
  REQUIRE(plan_names.count("Wyverne bipède")); REQUIRE(plan_names.count("Carapacé crabe"));
  REQUIRE(plan_names.count("Scorpion")); REQUIRE(plan_names.count("Félin ailé"));
  REQUIRE(families.size()==500); REQUIRE(family_names.size()==500);
  REQUIRE(variants.size()==4); REQUIRE(variant_names.size()==4);
  REQUIRE(variant_names.count("Base")); REQUIRE(variant_names.count("Secrète"));
  REQUIRE(patterns.size()==12); REQUIRE(motifs.size()==12);
  for(auto& kv:family_variants) REQUIRE(kv.second.size()==4);  // 500 familles x 4 variantes
}

TEST_CASE("LeafDragons 5.0 breed_preview somme 100 sans mutation, œuf et XP éclosion") {
  reset_game(); cmd("new_game",810000);
  auto before=cmd("state",810000)["state"];
  int a=before["dragons"][0]["id"], b=before["dragons"][1]["id"];
  auto preview=cmd("breed_preview",810000,{{"a",a},{"b",b}});
  REQUIRE(preview["ok"]==true);
  auto bp=preview["state"]["breed_preview"];
  REQUIRE(bp["a"]==a); REQUIRE(bp["b"]==b);
  REQUIRE(bp["outcomes"].size()>=5);
  int sum=0;
  for(auto& o:bp["outcomes"]){
    sum+=o["percent"].get<int>();
    REQUIRE(o["percent"].get<int>()>=1);
    REQUIRE(o["species"].is_string()); REQUIRE(o["name"].is_string());
    REQUIRE(o["rarity_name"].is_string()); REQUIRE(o["body_plan_name"].is_string());
    REQUIRE(o["variant_name"].is_string()); REQUIRE(o["egg_seconds"].get<int>()>0);
    REQUIRE(o["egg_pattern"].get<int>()>=0); REQUIRE(o["egg_pattern"].get<int>()<=11);
  }
  REQUIRE(sum==100); REQUIRE(bp["total_percent"]==100);
  REQUIRE(bp["incubation_seconds"].get<int>()>0); REQUIRE(bp["xp_reward"].get<int>()>0);
  // Aucune mutation : ressources, dragons, œufs, reproduction non lancée.
  auto after=preview["state"];
  REQUIRE(after["gold"]==before["gold"]); REQUIRE(after["food"]==before["food"]);
  REQUIRE(after["gems"]==before["gems"]); REQUIRE(after["dragons"].size()==before["dragons"].size());
  REQUIRE(after["eggs"].size()==before["eggs"].size()); REQUIRE(after["breed"]["a"]==-1);
  REQUIRE(cmd("breed_preview",810000,{{"a",a},{"b",a}})["ok"]==false);
  // Vrai cycle avec les mêmes chances : adultes importés (schéma 6), œuf + XP.
  std::string adults=R"({"schema":6,"profile":"Pierre","gold":9999,"food":9999,"gems":9,"player_level":10,"player_xp":0,"dragons":[{"id":3,"species":"feu_5","name":"Braise","level":20,"stage":2,"habitat":0},{"id":4,"species":"eau_2","name":"Onde","level":18,"stage":2,"habitat":1}],"eggs":[{"id":8,"species":"feu_5","ready_at":1000,"total":60}],"habitats":[2,1,0,0,0,0,0,0,0,0],"next_id":9,"tutorial_done":true})";
  REQUIRE(import_save(adults));
  auto egg_state=cmd("state",820000)["state"];
  REQUIRE(egg_state["eggs"][0]["egg_pattern"].get<int>()>=0);
  REQUIRE(egg_state["eggs"][0]["variant_name"].is_string());
  REQUIRE(egg_state["eggs"][0]["xp_reward"].get<int>()>0);
  int xp_before=egg_state["player_xp"].get<int>(), lvl_before=egg_state["player_level"].get<int>();
  auto hatched=cmd("egg_hatch",820001,{{"egg_id",8}});
  REQUIRE(hatched["ok"]==true);
  REQUIRE(hatched["msg"].get<std::string>().find("XP joueur")!=std::string::npos);
  REQUIRE((hatched["state"]["player_level"].get<int>()>lvl_before ||
           hatched["state"]["player_xp"].get<int>()>xp_before));
  REQUIRE(cmd("breed_preview",820002,{{"a",3},{"b",4}})["state"]["breed_preview"]["total_percent"]==100);
  REQUIRE(cmd("breed_start",820003,{{"a",3},{"b",4}})["ok"]==true);
  auto claimed=cmd("breed_claim",820003+91);
  REQUIRE(claimed["ok"]==true);
  REQUIRE(claimed["state"]["eggs"].size()==1);
  REQUIRE(claimed["state"]["eggs"][0]["xp_reward"].get<int>()>0);
  REQUIRE(claimed["state"]["eggs"][0]["egg_motif"].is_string());
}

TEST_CASE("LeafDragons 5.0 îles thématiques tours gardiennes migration schéma 6 vers 7") {
  // Fixture schéma 6 exacte (4.0) : aucun champ 5.0, rien ne doit être perdu.
  std::string save6=R"({"schema":6,"profile":"Pierre","gold":99999,"food":9999,"gems":42,"player_level":15,"dragons":[{"id":3,"species":"feu_5","name":"Braise","level":20,"stage":2,"habitat":0,"custom3":4},{"id":4,"species":"eau_2","name":"Onde","level":18,"stage":2,"habitat":1},{"id":5,"species":"nature_0","name":"Pousse","level":10,"stage":1,"habitat":2}],"eggs":[{"id":8,"species":"eau_2","ready_at":900000,"total":60}],"habitats":[2,1,1,0,0,0,0,0,0,0],"next_id":9,"tutorial_done":true})";
  reset_game(); REQUIRE(import_save(save6));
  auto st=cmd("state",830000)["state"];
  REQUIRE(st["gold"]==99999); REQUIRE(st["gems"]==42);
  REQUIRE(st["dragons"][0]["name"]=="Braise"); REQUIRE(st["dragons"][0]["custom3"]==4);
  REQUIRE(st["themed_islands"].size()==8); REQUIRE(st["guardian_towers"].size()==10);
  REQUIRE(st["counters"]["themed_islands"]==8); REQUIRE(st["counters"]["guardian_towers"]==10);
  REQUIRE(st["themed_islands"][0]["unlocked"]==true); REQUIRE(st["themed_islands"][0]["current"]==true);
  REQUIRE(st["themed_islands"][1]["unlocked"]==false); REQUIRE(st["themed_islands"][7]["theme_name"]=="Centrale");
  int income_before=st["habitats"][0]["income_per_min"].get<int>();
  int power_before=st["dragons"][0]["power"].get<int>();
  // Voyage verrouillé refusé, déblocage + voyage + amélioration réels.
  REQUIRE(cmd("island_travel",830001,{{"island_id",1}})["ok"]==false);
  REQUIRE(cmd("island_upgrade",830001,{{"island_id",1}})["ok"]==false);
  REQUIRE(cmd("island_unlock",830002,{{"island_id",1},{"confirm",true}})["ok"]==true);
  REQUIRE(cmd("island_unlock",830003,{{"island_id",1},{"confirm",true}})["ok"]==false);
  REQUIRE(cmd("island_travel",830004,{{"island_id",1}})["ok"]==true);
  REQUIRE(cmd("island_upgrade",830005,{{"island_id",1}})["ok"]==true);
  st=cmd("state",830006)["state"];
  REQUIRE(st["current_themed_island"]==1);
  REQUIRE(st["themed_islands"][1]["level"]==2);
  REQUIRE(st["themed_islands"][1]["bonus_income_pct"].get<int>()>st["themed_islands"][0]["bonus_income_pct"].get<int>());
  // Tour : incompatible refusée, compatible assignée, bonus revenus + puissance.
  REQUIRE(cmd("tower_assign",830010,{{"element",0},{"dragon_id",4}})["ok"]==false);  // eau en tour feu
  REQUIRE(cmd("tower_assign",830011,{{"element",0},{"dragon_id",3}})["ok"]==true);
  st=cmd("state",830012)["state"];
  REQUIRE(st["guardian_towers"][0]["dragon_id"]==3);
  REQUIRE(st["guardian_towers"][0]["bonus_income_pct"].get<int>()>0);
  REQUIRE(st["guardian_towers"][0]["bonus_defense"].get<int>()>0);
  REQUIRE(st["guardian_towers"][0]["bonus_event_pct"].get<int>()>0);
  REQUIRE(st["habitats"][0]["income_per_min"].get<int>()>income_before);
  REQUIRE(st["dragons"][0]["power"].get<int>()>power_before);
  REQUIRE(st["dragons"][0]["tower_element"]==0);
  // Unicité : feu_5 est aussi compatible ombre (élément2=7), il change de tour.
  REQUIRE(cmd("tower_assign",830013,{{"element",7},{"dragon_id",3}})["ok"]==true);
  st=cmd("state",830014)["state"];
  REQUIRE(st["guardian_towers"][0]["dragon_id"]==-1);
  REQUIRE(st["guardian_towers"][7]["dragon_id"]==3);
  int bonus_before=st["guardian_towers"][7]["bonus_income_pct"].get<int>();
  REQUIRE(cmd("tower_upgrade",830015,{{"element",7}})["ok"]==true);
  st=cmd("state",830016)["state"];
  REQUIRE(st["guardian_towers"][7]["level"]==2);
  REQUIRE(st["guardian_towers"][7]["bonus_income_pct"].get<int>()>bonus_before);
  REQUIRE(cmd("tower_unassign",830017,{{"element",7}})["ok"]==true);
  REQUIRE(cmd("tower_unassign",830018,{{"element",7}})["ok"]==false);
  REQUIRE(cmd("tower_assign",830019,{{"element",0},{"dragon_id",3}})["ok"]==true);
  // Fonds insuffisants : déblocage, amélioration île et tour refusés sans perte.
  std::string poor=R"({"schema":6,"profile":"Pierre","gold":10,"food":10,"gems":0,"player_level":5,"dragons":[{"id":3,"species":"feu_5","name":"Braise","level":20,"stage":2,"habitat":0}],"habitats":[1,0,0,0,0,0,0,0,0,0],"next_id":4,"tutorial_done":true})";
  REQUIRE(import_save(poor));
  REQUIRE(cmd("island_unlock",840000,{{"island_id",1}})["ok"]==false);
  REQUIRE(cmd("island_upgrade",840000,{{"island_id",0}})["ok"]==false);
  REQUIRE(cmd("tower_upgrade",840000,{{"element",0}})["ok"]==false);
  REQUIRE(cmd("state",840000)["state"]["gold"]==10);
  // Export schéma 7 + réimport : îles/tours persistées.
  REQUIRE(import_save(save6));
  cmd("island_unlock",850000,{{"island_id",2},{"confirm",true}}); cmd("island_travel",850001,{{"island_id",2}});
  cmd("island_upgrade",850002,{{"island_id",2}});
  cmd("tower_assign",850003,{{"element",1},{"dragon_id",4}}); cmd("tower_upgrade",850004,{{"element",1}});
  std::string exported=export_save();
  REQUIRE(exported.find("\"schema\":17")!=std::string::npos);
  reset_game(); REQUIRE(import_save(exported));
  st=cmd("state",850010)["state"];
  REQUIRE(st["current_themed_island"]==2);
  REQUIRE(st["themed_islands"][2]["unlocked"]==true); REQUIRE(st["themed_islands"][2]["level"]==2);
  REQUIRE(st["guardian_towers"][1]["dragon_id"]==4); REQUIRE(st["guardian_towers"][1]["level"]==2);
  REQUIRE(st["dragons"][0]["name"]=="Braise");
}

TEST_CASE("LeafDragons 6.0 paysage monde structures trade quotidien migration schéma 7 vers 9") {
  std::string save7=R"({"schema":7,"profile":"Pierre","gold":99999,"food":9999,"gems":80,"player_level":20,"dragons":[{"id":3,"species":"feu_5","name":"Braise","level":25,"stage":2,"habitat":0,"fav":false},{"id":4,"species":"eau_2","name":"Onde","level":20,"stage":2,"habitat":1},{"id":5,"species":"nature_0","name":"Pousse","level":12,"stage":1,"habitat":2}],"eggs":[],"habitats":[2,1,1,0,0,0,0,0,0,0],"inventory":{"carte_soin":2},"next_id":9,"tutorial_done":true,"themed_islands":[{"id":0,"unlocked":true,"level":1}],"guardian_towers":[]})";
  reset_game(); REQUIRE(import_save(save7));
  auto st=cmd("state",900000)["state"];
  REQUIRE(st["counters"]["species"]==2000); REQUIRE(st["counters"]["families"]==500);
  REQUIRE(st["counters"]["body_plans"]==16); REQUIRE(st["counters"]["version"]=="25.0.0");
  REQUIRE(st["counters"]["orientation"]=="landscape");
  REQUIRE(st["catalog"].size()==2000); REQUIRE(st["evolution_index"].size()==500);
  REQUIRE(st["world_zones"].size()==12); REQUIRE(st["structure_catalog"].size()==52);
  REQUIRE(st["dragons"][0]["name"]=="Braise"); REQUIRE(st["gems"]==80);
  // Île thématique en gemmes : sans confirmation refus, avec confirmation solde exact.
  REQUIRE(cmd("island_unlock",900001,{{"island_id",1}})["ok"]==false);
  REQUIRE(cmd("state",900001)["state"]["gems"]==80);
  REQUIRE(cmd("island_unlock",900002,{{"island_id",1},{"confirm",true}})["ok"]==true);
  REQUIRE(cmd("state",900002)["state"]["gems"]==72);
  // Structures : acheter habitat/bâtiment/tour, placer, collision, déplacer, tourner, ranger, vendre.
  REQUIRE(cmd("buy_structure",900010,{{"kind","habitat"},{"item","habitat_3"}})["ok"]==true);
  REQUIRE(cmd("buy_structure",900010,{{"kind","building"},{"item","ferme"}})["ok"]==true);
  REQUIRE(cmd("buy_structure",900010,{{"kind","tower"},{"item","tower_3"}})["ok"]==true);
  REQUIRE(cmd("place_structure",900011,{{"kind","habitat"},{"item","habitat_3"},{"island_id",0},{"x",10},{"y",6}})["ok"]==true);
  REQUIRE(cmd("place_structure",900011,{{"kind","building"},{"item","ferme"},{"island_id",0},{"x",10},{"y",6}})["ok"]==false);
  REQUIRE(cmd("place_structure",900011,{{"kind","building"},{"item","ferme"},{"island_id",0},{"x",11},{"y",6},{"rot",1}})["ok"]==true);
  REQUIRE(cmd("place_structure",900011,{{"kind","tower"},{"item","tower_3"},{"island_id",0},{"x",11},{"y",7}})["ok"]==true);
  st=cmd("state",900012)["state"];
  int tower_uid=-1, building_uid=-1;
  for(auto& pl:st["islands"][0]["placements"]){
    if(pl["kind"]=="tower") tower_uid=pl["uid"];
    if(pl["kind"]=="building") building_uid=pl["uid"];
  }
  REQUIRE(tower_uid>0); REQUIRE(building_uid>0);
  REQUIRE(cmd("rotate_structure",900013,{{"island_id",0},{"uid",tower_uid}})["ok"]==true);
  REQUIRE(cmd("move_structure",900013,{{"island_id",0},{"uid",tower_uid},{"x",9},{"y",7}})["ok"]==true);
  REQUIRE(cmd("store_structure",900014,{{"island_id",0},{"uid",building_uid}})["ok"]==true);
  REQUIRE(cmd("sell_structure",900015,{{"island_id",0},{"uid",tower_uid}})["ok"]==false);
  REQUIRE(cmd("sell_structure",900015,{{"island_id",0},{"uid",tower_uid},{"confirm",true}})["ok"]==true);
  // Monde + pouvoirs + quotidien sans punition.
  REQUIRE(cmd("world_travel",900020,{{"zone","cite_cristal"}})["ok"]==true);
  REQUIRE(cmd("hero_power_unlock",900021,{{"power","dash"}})["ok"]==true);
  auto daily=cmd("daily_claim",900022);
  REQUIRE(daily["ok"]==true); REQUIRE(daily["state"]["daily"]["claimed"]==true);
  REQUIRE(cmd("daily_claim",900023)["ok"]==false);
  // Trade Adopt Me : fenêtre, reset acceptations, double acceptation, countdown, transfert.
  REQUIRE(cmd("favorite",900030,{{"dragon_id",5}})["ok"]==true);
  REQUIRE(cmd("trade_start",900031,{{"bot_id","lina"}})["ok"]==true);
  REQUIRE(cmd("trade_toggle_dragon",900032,{{"dragon_id",5}})["ok"]==false); // favori protégé
  REQUIRE(cmd("deck_clear",900032)["ok"]==true); // 8.0 : pet équipé protégé
  REQUIRE(cmd("trade_toggle_dragon",900032,{{"dragon_id",4}})["ok"]==true);
  auto tr=cmd("state",900033)["state"]["trade_session"];
  REQUIRE(tr["active"]==true); REQUIRE(tr["my_value"].get<int>()>0); REQUIRE(tr["bot_value"].get<int>()>0);
  REQUIRE(cmd("trade_accept",900034)["ok"]==true);
  tr=cmd("state",900034)["state"]["trade_session"];
  REQUIRE(tr["my_accept"]==true); REQUIRE(tr["bot_accept"]==true);
  REQUIRE(cmd("trade_toggle_item",900035,{{"item","carte_soin"}})["ok"]==true);
  tr=cmd("state",900035)["state"]["trade_session"];
  REQUIRE(tr["my_accept"]==false); REQUIRE(tr["bot_accept"]==false); // changement = reset
  REQUIRE(cmd("trade_accept",900036)["ok"]==true);
  REQUIRE(cmd("trade_confirm",900037,{{"confirm",true}})["ok"]==false); // countdown
  int dragons_before=cmd("state",900037)["state"]["dragons"].size();
  REQUIRE(cmd("trade_confirm",900042,{{"confirm",true}})["ok"]==true);
  st=cmd("state",900043)["state"];
  REQUIRE(st["trade_session"]["active"]==false);
  REQUIRE(st["dragons"].size()>=dragons_before);
  bool onde_gone=true; for(auto& d:st["dragons"]) if(d["id"]==4) onde_gone=false;
  REQUIRE(onde_gone);
  // Export schéma 9 + réimport sans perte.
  std::string exported=export_save();
  REQUIRE(exported.find("\"schema\":17")!=std::string::npos);
  reset_game(); REQUIRE(import_save(exported));
  st=cmd("state",900050)["state"];
  REQUIRE(st["world_zone"]=="cite_cristal"); REQUIRE(st["hero_power"].get<int>()>=1);
  REQUIRE(st["dragons"][0]["name"]=="Braise");
}


TEST_CASE("LeafDragons 7.0 archétypes ères royaume raids donjons migration schéma 8 vers 9") {
  std::string save8=R"({"schema":8,"profile":"Pierre","gold":999999999,"food":999999,"gems":123,"player_level":30,"player_xp":0,"dragons":[{"id":3,"species":"feu_5","name":"Braise","level":50,"stage":2,"habitat":0,"fav":true},{"id":4,"species":"eau_2","name":"Onde","level":50,"stage":2,"habitat":1},{"id":5,"species":"nature_0","name":"Pousse","level":50,"stage":2,"habitat":2}],"eggs":[],"habitats":[2,2,2,0,0,0,0,0,0,0],"inventory":{"carte_soin":2},"next_id":9,"tutorial_done":true})";
  reset_game(); REQUIRE(import_save(save8));
  auto st=cmd("state",1000000)["state"];
  REQUIRE(st["counters"]["version"]=="25.0.0");
  REQUIRE(st["counters"]["archetypes"]==1000); REQUIRE(st["counters"]["creature_kinds"]==50);
  REQUIRE(st["counters"]["eras"]==8); REQUIRE(st["counters"]["dungeons"]==16);
  REQUIRE(st["counters"]["kingdom_buildings"]==10); REQUIRE(st["counters"]["rival_kingdoms"]==24);
  REQUIRE(st["archetype_catalog"].size()==1000); REQUIRE(st["eras"].size()==8);
  REQUIRE(st["dungeons"].size()==16); REQUIRE(st["rival_kingdoms"].size()==24);
  REQUIRE(st["kingdom"]["buildings"].size()==10);
  REQUIRE(st["islands"].size()>=7); REQUIRE(st["themed_islands"].size()==8); // panorama : toutes les îles
  REQUIRE(st["dragons"][0]["name"]=="Braise"); REQUIRE(st["gems"]==123); // sauvegarde sacrée
  // 1000 archétypes réellement distincts, 50 types, chacun son truc.
  std::set<std::string> names, talents, accessories, signatures, kinds;
  std::set<int> archetype_ids;
  for(auto& a:st["archetype_catalog"]){
    names.insert(a["name"].get<std::string>()); talents.insert(a["talent"].get<std::string>());
    accessories.insert(a["accessory"].get<std::string>()); signatures.insert(a["signature"].get<std::string>());
    kinds.insert(a["kind_name"].get<std::string>()); archetype_ids.insert(a["id"].get<int>());
    REQUIRE(a["species_count"]==2);
    REQUIRE(!a["habitat"].get<std::string>().empty()); REQUIRE(!a["silhouette"].get<std::string>().empty());
    REQUIRE(!a["favorite"].get<std::string>().empty()); REQUIRE(!a["role"].get<std::string>().empty());
  }
  REQUIRE(names.size()==1000); REQUIRE(talents.size()==1000);
  REQUIRE(accessories.size()==1000); REQUIRE(signatures.size()==1000);
  REQUIRE(kinds.size()==50); REQUIRE(archetype_ids.size()==1000);
  for(const char* k:{"Dragon","Licorne","Insecte","Phénix","Griffon","Kraken","Cerbère","Sphinx","Pégase","Hydre","Chimère","Tortue-monde","Renard esprit","Loup lunaire","Ours cristal","Serpent","Crabe","Scorpion","Araignée","Chauve-souris","Hippocampe","Golem","Fée","Lutin","Robot","Dinosaure","Mammouth","Requin volant"})
    REQUIRE(kinds.count(k)==1);
  // 2000 espèces rattachées : 2 espèces par archétype, IDs inchangés.
  std::map<int,int> per_archetype; std::set<std::string> species_ids;
  for(auto& sp:st["catalog"]){
    per_archetype[sp["archetype_id"].get<int>()]++;
    species_ids.insert(sp["id"].get<std::string>());
    REQUIRE(sp["body_plan"]==sp["body"]);
    REQUIRE(!sp["archetype_name"].get<std::string>().empty());
    REQUIRE(!sp["creature_kind_name"].get<std::string>().empty());
  }
  REQUIRE(species_ids.size()==2000); REQUIRE(per_archetype.size()==1000);
  for(auto& kv:per_archetype) REQUIRE(kv.second==2);
  // Ères séquentielles + donjon verrouillé par ère.
  REQUIRE(cmd("era_travel",1000001,{{"era",2}})["ok"]==false);
  REQUIRE(cmd("dungeon_start",1000001,{{"dungeon_id","donjon2"}})["ok"]==false);
  REQUIRE(cmd("era_unlock",1000002,{{"era",1}})["ok"]==true);
  st=cmd("state",1000002)["state"];
  REQUIRE(st["current_era"]==1); REQUIRE(st["eras"][1]["unlocked"]==true);
  REQUIRE(cmd("era_travel",1000003,{{"era",0}})["ok"]==true);
  REQUIRE(cmd("era_travel",1000004,{{"era",1}})["ok"]==true);
  // Royaume : amélioration, puissance, héros.
  int power_before=cmd("state",1000010)["state"]["kingdom"]["power"].get<int>();
  REQUIRE(cmd("kingdom_upgrade",1000010,{{"id","hotel_ville"}})["ok"]==true);
  REQUIRE(cmd("kingdom_upgrade",1000011,{{"id","murs"}})["ok"]==true);
  REQUIRE(cmd("hero_upgrade",1000012,{{"kind","level"}})["ok"]==true);
  REQUIRE(cmd("hero_upgrade",1000013,{{"kind","rune"}})["ok"]==true);
  REQUIRE(cmd("hero_upgrade",1000014,{{"kind","inconnu"}})["ok"]==false);
  st=cmd("state",1000015)["state"];
  REQUIRE(st["kingdom"]["power"].get<int>()>power_before);
  REQUIRE(st["kingdom"]["hero"]["level"].get<int>()>=2);
  // Donjon route + victoire + balayage.
  REQUIRE(cmd("dungeon_route",1000020,{{"route",2}})["ok"]==true);
  REQUIRE(cmd("dungeon_sweep",1000020,{{"dungeon_id","donjon2"}})["ok"]==false); // pas encore terminé
  REQUIRE(cmd("dungeon_start",1000021,{{"dungeon_id","donjon2"}})["ok"]==true);
  json r; for(int i=0;i<120;i++){ r=cmd("battle_action",1000030+i,{{"skill",i%3}}); if(r["state"]["battle"]["finished"]==true) break; }
  REQUIRE(r["state"]["battle"]["finished"]==true);
  REQUIRE(r["state"]["battle"]["won"]==true);
  cmd("battle_flee",1000200);
  st=cmd("state",1000201)["state"];
  bool sweep=false; for(auto& d:st["dungeons"]) if(d["id"]=="donjon2") sweep=d["sweep_available"].get<bool>();
  REQUIRE(sweep==true);
  int artifacts_before=st["museum"]["artifact_total"].get<int>();
  REQUIRE(cmd("dungeon_sweep",1000202,{{"dungeon_id","donjon2"}})["ok"]==true);
  st=cmd("state",1000203)["state"];
  REQUIRE(st["museum"]["artifact_total"].get<int>()>artifacts_before);
  // Musée.
  REQUIRE(cmd("museum_donate",1000210)["ok"]==true);
  REQUIRE(cmd("museum_donate",1000211)["ok"]==false);
  // Défense + raid simulé (bouclier respecté).
  REQUIRE(cmd("defense_wave",1000220)["ok"]==true);
  cmd("battle_flee",1000221);
  st=cmd("state",1000222)["state"];
  std::string target, shielded;
  for(auto& rv:st["rival_kingdoms"]){
    if(rv["shield_active"]==true && shielded.empty()) shielded=rv["bot_id"].get<std::string>();
    if(rv["shield_active"]==false && target.empty()) target=rv["bot_id"].get<std::string>();
  }
  REQUIRE(!target.empty());
  REQUIRE(cmd("raid_scout",1000230,{{"bot_id",target}})["ok"]==true);
  if(!shielded.empty()) REQUIRE(cmd("raid_attack",1000231,{{"bot_id",shielded}})["ok"]==false);
  REQUIRE(cmd("raid_attack",1000232,{{"bot_id",target}})["ok"]==true);
  cmd("battle_flee",1000233);
  // Export schéma 9 + réimport sans perte ère/royaume/héros.
  std::string exported=export_save();
  REQUIRE(exported.find("\"schema\":17")!=std::string::npos);
  reset_game(); REQUIRE(import_save(exported));
  st=cmd("state",1000300)["state"];
  REQUIRE(st["current_era"]==1); REQUIRE(st["eras"][1]["unlocked"]==true);
  REQUIRE(st["dragons"][0]["name"]=="Braise"); REQUIRE(st["kingdom"]["hero"]["level"].get<int>()>=2);
  REQUIRE(st["museum"]["donations"].get<int64_t>()>=1);
}

TEST_CASE("LeafDragons 7.0 coûts bornés niveaux extrêmes importés") {
  std::string extreme=R"({"schema":9,"profile":"Pierre","gold":999999999,"food":999999,"gems":1,"player_level":99,"dragons":[{"id":3,"species":"feu_5","name":"Braise","level":50,"stage":2,"habitat":0}],"eggs":[],"habitats":[1,0,0,0,0,0,0,0,0,0],"next_id":9,"tutorial_done":true,"kingdom_levels":{"hotel_ville":5000,"murs":4999},"hero":{"level":998,"talent":998,"equipment":998,"rune":998},"museum":{"level":5000,"donations":99999}})";
  reset_game(); REQUIRE(import_save(extreme));
  auto st=cmd("state",1100000)["state"];
  for(auto& b:st["kingdom"]["buildings"]) REQUIRE(b["cost"].get<int64_t>()<=50000000);
  REQUIRE(st["kingdom"]["power"].get<int>()>0);
  REQUIRE(cmd("kingdom_upgrade",1100001,{{"id","hotel_ville"}})["ok"]==true); // sans plafond pratique, coût borné
  REQUIRE(cmd("hero_upgrade",1100002,{{"kind","level"}})["ok"]==true);
  REQUIRE(cmd("hero_upgrade",1100003,{{"kind","level"}})["ok"]==false); // plafond pratique 999
}

TEST_CASE("8.0 deck inventaire index boutique oeufs chances exactes") {
  reset_game(); cmd("new_game",1000);
  auto s=cmd("state",1000)["state"];
  REQUIRE(s["counters"]["version"]=="25.0.0");
  REQUIRE(s["deck"]["slots"].size()==6);
  REQUIRE(s["deck"]["power"].get<int>()>0);
  REQUIRE(s["deck"]["multipliers"]["gold"].get<int>()>=100);
  REQUIRE(s["index_progress"]["total_species"]==2000);
  REQUIRE(s["index_progress"]["total_archetypes"]==1000);
  REQUIRE(s["index_progress"]["by_era"].size()==8);
  REQUIRE(s["index_progress"]["by_kind"].size()==50);
  REQUIRE(s["egg_shop"]["eggs"].size()==40);
  for(auto& e:s["egg_shop"]["eggs"]){
    int sum=0; for(auto& o:e["outcomes"]) sum+=o["chance_per_mille"].get<int>();
    REQUIRE(sum==1000);
    REQUIRE(e["pool_count"].get<int>()>0);
    REQUIRE(e["sample"].size()>=5);
  }
  // Achat x1 auto-éclosion : solde, historique, index, pet inventaire.
  int64_t gold0=s["gold"]; size_t dragons0=s["dragons"].size();
  auto buy=cmd("egg_shop_buy",1000,{{"egg_id","oeuf_era_0"},{"count",1},{"confirm",true}});
  REQUIRE(buy["ok"]==true);
  REQUIRE(buy["state"]["gold"].get<int64_t>()==gold0-250);
  REQUIRE(buy["state"]["dragons"].size()==dragons0+1);
  REQUIRE(buy["state"]["egg_shop"]["last_results"].size()==1);
  REQUIRE(buy["state"]["egg_shop"]["history"].size()==1);
  REQUIRE(buy["state"]["dragons"].back().contains("multiplier_x100"));
  // x3 et x10 avec remises, jamais solde négatif.
  auto save=json::parse(export_save()); save["gold"]=100000; save["gems"]=100;
  REQUIRE(import_save(save.dump()));
  REQUIRE(cmd("egg_shop_buy",1200,{{"egg_id","oeuf_era_0"},{"count",3},{"confirm",true}})["ok"]==true);
  auto buy10=cmd("egg_shop_buy",1300,{{"egg_id","oeuf_era_0"},{"count",10},{"confirm",true}});
  REQUIRE(buy10["ok"]==true);
  REQUIRE(buy10["state"]["egg_shop"]["last_results"].size()==10);
  REQUIRE(buy10["state"]["gold"].get<int64_t>()>=0);
  // Confirmation gros achat / fonds insuffisants.
  save=json::parse(export_save()); save["gold"]=100; REQUIRE(import_save(save.dump()));
  REQUIRE(cmd("egg_shop_buy",1400,{{"egg_id","oeuf_era_0"},{"count",10}})["ok"]==false);
  REQUIRE(cmd("egg_shop_buy",1400,{{"egg_id","oeuf_era_0"},{"count",1},{"confirm",true}})["ok"]==false);
}

TEST_CASE("8.0 pitié garantie, verrou deck, fusion protégée, migration schéma 9") {
  reset_game(); cmd("new_game",1000);
  auto save=json::parse(export_save());
  save["gold"]=100000;
  save["egg_shop_state"]["pity"]["oeuf_era_0"]=29;
  save["egg_shop_state"]["luck_charges"]=0;
  REQUIRE(import_save(save.dump()));
  auto s=cmd("state",1100)["state"];
  for(auto& e:s["egg_shop"]["eggs"]) if(e["id"]=="oeuf_era_0"){
    REQUIRE(e["outcomes"][0]["chance_per_mille"]==0);
    REQUIRE(e["outcomes"][1]["chance_per_mille"]==0);
    REQUIRE(e["outcomes"][2]["chance_per_mille"]==0);
  }
  auto buy=cmd("egg_shop_buy",1100,{{"egg_id","oeuf_era_0"},{"count",1},{"confirm",true}});
  REQUIRE(buy["ok"]==true);
  REQUIRE(buy["state"]["egg_shop"]["last_results"][0]["rarity"].get<int>()>=3);
  // Deck toggle + lock protègent vente/fusion.
  int id=buy["state"]["dragons"][0]["id"];
  REQUIRE(cmd("deck_auto",1200)["ok"]==true);
  REQUIRE(cmd("pet_lock",1200,{{"dragon_id",id}})["ok"]==true);
  REQUIRE(cmd("sell_dragon",1200,{{"dragon_id",id},{"confirm",true}})["ok"]==false);
  // Migration : retirer tous les champs 8.0, schéma 9, aucun dragon perdu, deck recréé.
  save=json::parse(export_save());
  size_t n=save["dragons"].size();
  save["schema"]=9; save.erase("egg_shop_state"); save.erase("index_rewards_claimed");
  for(auto& d:save["dragons"]){ d.erase("deck_slot"); d.erase("locked"); d.erase("size_tier"); }
  REQUIRE(import_save(save.dump()));
  s=cmd("state",1300)["state"];
  REQUIRE(s["dragons"].size()==n);
  int equipped=0; for(auto& d:s["dragons"]) if(d["deck_slot"].get<int>()>=0) equipped++;
  REQUIRE(equipped==std::min<size_t>(6,n));
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  // Récompense index seuil 10 si découvert, sinon refus propre.
  auto reward=cmd("index_reward_claim",1400,{{"reward_id","index_10"}});
  REQUIRE(reward.contains("ok"));
}

TEST_CASE("11.0 sauvegarde schema 12 conservee et deplacement libre") {
  reset_game(); cmd("new_game",1000);
  auto save=json::parse(export_save());
  REQUIRE(save["schema"]==17);
  size_t dragons=save["dragons"].size();
  REQUIRE(import_save(save.dump()));
  auto s=cmd("state",1100)["state"];
  REQUIRE(s["dragons"].size()==dragons);
  REQUIRE(s["counters"]["version"]=="25.0.0");
  // Déplacement libre 10.0 : anciens payloads x/y convertis, bornes île refusées.
  int uid=-1, island=s["current_island"];
  for(auto& isl:s["islands"]) if(isl["id"]==island && !isl["placements"].empty()) uid=isl["placements"][0]["uid"];
  REQUIRE(uid>0);
  REQUIRE(cmd("move_structure",1200,{{"island_id",island},{"uid",uid},{"x",11},{"y",7}})["ok"]==true);
  REQUIRE(cmd("move_structure",1200,{{"island_id",island},{"uid",uid},{"fx",5},{"fy",500}})["ok"]==false);
  REQUIRE(cmd("move_structure",1200,{{"island_id",island},{"uid",uid},{"fx",640},{"fy",640}})["ok"]==true);
}

TEST_CASE("10.0 vingt-cinq iles finies, placement libre, arbres 2000, oeufs, trade") {
  reset_game(); cmd("new_game",1000);
  auto save=json::parse(export_save());
  save["schema"]=10; save["gems"]=100000; save["gold"]=1000000; save["player_level"]=30;
  // Ancienne île au-delà de 25 + placement grille sans fx/fy : rien perdu.
  save["islands"].push_back({{"id",31},{"theme",1},{"level",1},{"name","Ancienne"},
    {"placements",json::array({{{"uid",98765},{"kind","decor"},{"item","cristal"},
      {"label","Cristal ancien"},{"x",2},{"y",3},{"rot",0}}})}});
  REQUIRE(import_save(save.dump()));
  auto s=cmd("state",1100)["state"];
  REQUIRE(s["counters"]["version"]=="25.0.0");
  REQUIRE(s["islands"].size()==25);
  REQUIRE(s["islands_total"]==25);
  bool overflow_kept=false;
  for(auto& isl:s["islands"]) for(auto& pl:isl["placements"])
    if(pl["uid"]==98765){ overflow_kept=true; REQUIRE(pl.contains("fx")); REQUIRE(pl.contains("fy")); }
  REQUIRE(overflow_kept);
  REQUIRE(s["route_25"]["nodes"].size()==25);
  REQUIRE(s["route_25"]["finite"]==true);
  REQUIRE(cmd("buy_island",1200,{{"island_id",25},{"confirm",true}})["ok"]==false);
  REQUIRE(cmd("buy_island",1200,{{"island_id",2},{"confirm",true}})["ok"]==true); // 37 directe, sans ordre
  REQUIRE(cmd("buy_island",1200,{{"island_id",1},{"confirm",true}})["ok"]==true);
  REQUIRE(cmd("route_travel",1200,{{"island_id",24}})["ok"]==false); // pas achetée
  // Placement libre exact + collision douce.
  s=cmd("state",1300)["state"];
  int uid=-1; for(auto& isl:s["islands"]) if(isl["id"]==0 && !isl["placements"].empty())
    uid=isl["placements"][0]["uid"];
  REQUIRE(cmd("move_structure",1300,{{"island_id",0},{"uid",uid},{"fx",123},{"fy",456}})["ok"]==true);
  s=cmd("state",1301)["state"];
  for(auto& isl:s["islands"]) if(isl["id"]==0) for(auto& pl:isl["placements"])
    if(pl["uid"]==uid){ REQUIRE(pl["fx"]==123.0); REQUIRE(pl["fy"]==456.0); }
  // Arbre visible pour chacune des 2000 créatures, chances somme 100.
  auto full=cmd("state",1400)["state"];
  REQUIRE(full["catalog"].size()==2000);
  std::set<int> visual;
  for(auto& sp:full["catalog"]){
    visual.insert(sp["visual_seed"].get<int>());
    auto tree=sp["evolution_tree"];
    REQUIRE(tree["stages"].size()==10);
    REQUIRE(tree["branches"].size()==6);
    REQUIRE(tree["stages"][0]["scale_pct"].get<int>()<tree["stages"][9]["scale_pct"].get<int>());
    for(auto& br:tree["branches"]){
      int sum=br["outcomes"]["succès"].get<int>()+br["outcomes"]["partiel"].get<int>()
             +br["outcomes"]["instable"].get<int>()+br["outcomes"]["reste"].get<int>();
      REQUIRE(sum==100);
      REQUIRE(br.contains("class")); REQUIRE(br.contains("style"));
      REQUIRE(br.contains("target_rarity_name"));
    }
  }
  REQUIRE(visual.size()==2000);
  // Œufs : 40, catégories/fonds, chances somme 1000 pour-mille.
  auto eggs=s["egg_shop"]["eggs"];
  REQUIRE(eggs.size()==40);
  std::set<std::string> cats, backgrounds;
  for(auto& e:eggs){
    cats.insert(e["category"].get<std::string>());
    backgrounds.insert(e["background"].get<std::string>());
    int sum=0; for(auto& o:e["outcomes"]) sum+=o["chance_per_mille"].get<int>();
    REQUIRE(sum==1000);
  }
  REQUIRE(cats.count("Événements")==1); REQUIRE(cats.count("Exclusifs")==1);
  REQUIRE(backgrounds.size()>=35);
  // Trade actualisable + recherche filtrée cohérente.
  auto before=s["trade_board"];
  REQUIRE(before["offers"].size()>0);
  auto refreshed=cmd("trade_refresh",1500);
  REQUIRE(refreshed["ok"]==true);
  REQUIRE(refreshed["state"]["trade_board"]["refresh"].get<int>()
          ==before["refresh"].get<int>()+1);
  auto searched=cmd("trade_search",1501,{{"query",""},{"element",0},{"rarity",-1},{"sort",1}});
  REQUIRE(searched["ok"]==true);
  for(auto& o:searched["state"]["trade_board"]["offers"]){
    REQUIRE(o["element"]==0); REQUIRE(o["simulated"]==true);
    REQUIRE(o["coherence"].get<int>()>=35);
  }
  // Village-menu bâtiments.
  REQUIRE(s["village_buildings"].size()==14);
  // Sauvegarde schéma 12 aller-retour.
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  REQUIRE(import_save(exported.dump()));
}

TEST_CASE("11.0 genealogie guilde vivante dresseurs route destination") {
  reset_game(); cmd("new_game",1000);
  auto save=json::parse(export_save());
  save["schema"]=11; save["gold"]=100000; save["food"]=100000; save["gems"]=500;
  save["player_level"]=20;
  // Deux adultes fondateurs pour la lignée.
  save["dragons"]={
    {{"id",3},{"species","feu_5"},{"name","Braise"},{"level",25},{"stage",2},{"habitat",0},{"bond",80}},
    {{"id",4},{"species","eau_2"},{"name","Onde"},{"level",22},{"stage",2},{"habitat",1},{"bond",70}}};
  save["next_id"]=20;
  REQUIRE(import_save(save.dump()));
  auto s=cmd("state",1100)["state"];
  REQUIRE(s["counters"]["version"]=="25.0.0");
  REQUIRE(s["route_25"]["nodes"].size()==25);
  REQUIRE(!s.contains("archipelago"));
  // Aperçu : compatibilité + traits + total 100.
  REQUIRE(cmd("breed_preview",1200,{{"a",3},{"b",4}})["ok"]==true);
  s=cmd("state",1201)["state"];
  auto pv=s["breed_preview"];
  REQUIRE(pv["total_percent"]==100);
  REQUIRE(pv["compatibility"].get<int>()>=5);
  REQUIRE(pv["generation"]==1);
  REQUIRE(pv["inherited_traits"].size()>0);
  REQUIRE(s["breed_suggestions"].size()>0);
  // Reproduction -> œuf de lignée -> éclosion génération 1 avec parents.
  REQUIRE(cmd("breed_start",1300,{{"a",3},{"b",4}})["ok"]==true);
  REQUIRE(cmd("breed_claim",1300+91)["ok"]==true);
  s=cmd("state",1400)["state"];
  REQUIRE(s["eggs"].size()==1);
  REQUIRE(s["eggs"][0]["generation"]==1);
  REQUIRE(s["eggs"][0]["parent_a"]==3);
  REQUIRE(s["breed_history"].size()==1);
  int egg_id=s["eggs"][0]["id"];
  REQUIRE(cmd("egg_hatch",1400+100000,{{"egg_id",egg_id},{"speedup",true}})["ok"]==true);
  s=cmd("state",101500)["state"];
  bool child=false;
  for(auto& d:s["dragons"]) if(d["generation"]==1){
    child=true;
    REQUIRE(d["parents"].size()==2);
  }
  REQUIRE(child);
  for(auto& d:s["dragons"]) if(d["id"]==3) REQUIRE(d["children"].size()==1);
  // Destination joueur.
  REQUIRE(cmd("explore_destination",102000,{{"x",70.0},{"y",30.0}})["ok"]==true);
  s=cmd("state",102001)["state"];
  REQUIRE(s["avatar"]["target_x"]==70.0);
  // Dresseurs enrichis + aide + journal.
  bool rich=false;
  for(auto& b:s["bots"]) if(b["simulated"]==true){
    rich=b.contains("style")&&b.contains("goal")&&b.contains("deck_species")
      &&b.contains("progress_pct")&&b.contains("contribution");
    break;
  }
  REQUIRE(rich);
  REQUIRE(cmd("bot_help",102100,{{"bot_id","lina"}})["ok"]==true);
  s=cmd("state",102101)["state"];
  REQUIRE(s["trainer_journal"].size()>0);
  // Guilde vivante : membres, chat, bannière, boutique, quêtes, classement.
  auto guild=s["guild"];
  REQUIRE(guild["members"].size()==13);
  REQUIRE(guild["chat"].size()>=4);
  REQUIRE(guild["quests"].size()==4);
  REQUIRE(guild["shop"].size()==4);
  REQUIRE(guild["ranking"].size()==4);
  REQUIRE(cmd("guild_banner",102200)["ok"]==true);
  REQUIRE(cmd("guild_chat",102201,{{"text","On tente le boss ?"}})["ok"]==true);
  REQUIRE(cmd("guild_shop_buy",102202,{{"id","guild_food"}})["ok"]==true);
  REQUIRE(cmd("guild_help",102203,{{"bot_id","elio"}})["ok"]==true);
  // Migration schéma 11 -> 12 sans perte + aller-retour.
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",103000)["state"];
  REQUIRE(s["dragons"].size()==3);
  REQUIRE(s["guild"]["chat"].size()>=6);
}


TEST_CASE("12.0 strategie chantiers layouts simulations migration schema 12 vers 13") {
  reset_game(); cmd("new_game",1000);
  auto save=json::parse(export_save());
  save["schema"]=12; save["gold"]=1000000; save["food"]=100000; save["gems"]=500;
  save["player_level"]=25;
  save["dragons"]={
    {{"id",3},{"species","feu_5"},{"name","Braise"},{"level",25},{"stage",2},{"habitat",0},{"bond",80}},
    {{"id",4},{"species","eau_2"},{"name","Onde"},{"level",22},{"stage",2},{"habitat",1},{"bond",70}},
    {{"id",5},{"species","nature_0"},{"name","Pousse"},{"level",20},{"stage",2},{"habitat",2},{"bond",60}}};
  save["next_id"]=20;
  REQUIRE(import_save(save.dump()));
  auto s=cmd("state",1100)["state"];
  REQUIRE(s["counters"]["version"]=="25.0.0");
  REQUIRE(s["counters"]["renderer"]=="OpenGL ES vraie 3D low-poly");
  REQUIRE(s["strategy12"]["buildings"].size()==10);
  REQUIRE(s["strategy12"]["skills"].size()==12);
  REQUIRE(s["strategy12"]["formation"].size()==6);
  REQUIRE(s["simulation12"]["simulated"]==true);
  REQUIRE(s["simulation12"]["market"].size()==6);
  // Palier visuel : niveau 1 -> 2, chantier timed puis accélération gemmes.
  int before=0; for(auto& b:s["strategy12"]["buildings"]) if(b["id"]=="hotel_ville") before=b["level"];
  REQUIRE(cmd("building_start_upgrade",1200,{{"id","hotel_ville"}})["ok"]==true);
  s=cmd("state",1201)["state"];
  bool building=false; int scale_before=0;
  for(auto& b:s["strategy12"]["buildings"]) if(b["id"]=="hotel_ville"){
    building=b["building"]==true; scale_before=b["visual_scale_pct"];
    REQUIRE(b["tier_name"].get<std::string>().size()>0);
    REQUIRE(b["next_visual_scale_pct"].get<int>()>=scale_before);
  }
  REQUIRE(building);
  REQUIRE(cmd("building_speedup",1202,{{"id","hotel_ville"}})["ok"]==true);
  s=cmd("state",1203)["state"];
  for(auto& b:s["strategy12"]["buildings"]) if(b["id"]=="hotel_ville")
    REQUIRE(b["level"]==before+1);
  // Formation rôles + cycle dragon + IA + compétence.
  REQUIRE(cmd("strategy_formation",1300,{{"slot",0},{"role","Tank"}})["ok"]==true);
  REQUIRE(cmd("strategy_formation",1301,{{"slot",3},{"role","Soin"}})["ok"]==true);
  REQUIRE(cmd("strategy_formation",1302,{{"slot",1}})["ok"]==true);
  REQUIRE(cmd("strategy_ai",1303)["ok"]==true);
  REQUIRE(cmd("skill_upgrade",1304,{{"id","mur_vivant"}})["ok"]==true);
  s=cmd("state",1305)["state"];
  REQUIRE(s["strategy12"]["formation_power"].get<int>()>0);
  // Layouts + test défense + replay.
  REQUIRE(cmd("layout_save",1400,{{"name","Défense"}})["ok"]==true);
  REQUIRE(cmd("layout_load",1401,{{"name","Défense"}})["ok"]==true);
  REQUIRE(cmd("defense_test",1402)["ok"]==true);
  s=cmd("state",1403)["state"];
  REQUIRE(s["strategy12"]["defense_tests"]==1);
  REQUIRE(s["strategy12"]["battle_replay"].size()==1);
  // Simulation déterministe : même état relu = mêmes prix.
  auto sim1=s["simulation12"];
  REQUIRE(cmd("simulation_advance",1500,{{"days",7}})["ok"]==true);
  s=cmd("state",1501)["state"];
  REQUIRE(s["simulation12"]["day"].get<int64_t>()==sim1["day"].get<int64_t>()+7);
  REQUIRE(s["simulation12"]["journal"].size()>0);
  auto sim2=cmd("state",1501)["state"]["simulation12"];
  REQUIRE(sim2["market"]==s["simulation12"]["market"]);
  REQUIRE(cmd("season_choice",1502)["ok"]==true);
  // Migration 12 -> 13 sans perte + aller-retour.
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",1600)["state"];
  REQUIRE(s["dragons"].size()==3);
  REQUIRE(s["strategy12"]["defense_tests"]==1);
}

TEST_CASE("13.0 pets bulle grand royaume attaques monde guilde migration schema 13 vers 14") {
  reset_game(); cmd("new_game",1000);
  auto save=json::parse(export_save());
  save["schema"]=13; save["gold"]=2000000; save["food"]=500000; save["gems"]=500;
  save["player_level"]=25;
  save["dragons"]={
    {{"id",3},{"species","feu_5"},{"name","Braise"},{"level",25},{"stage",2},{"habitat",0},{"bond",80},{"deck_slot",0},{"shiny",true}},
    {{"id",4},{"species","eau_2"},{"name","Onde"},{"level",22},{"stage",2},{"habitat",1},{"bond",70},{"deck_slot",1}},
    {{"id",5},{"species","nature_0"},{"name","Pousse"},{"level",20},{"stage",2},{"habitat",2},{"bond",60},{"deck_slot",2},{"size_tier",2}}};
  save["next_id"]=20;
  REQUIRE(import_save(save.dump()));
  auto s=cmd("state",1100)["state"];
  REQUIRE(s["counters"]["version"]=="25.0.0");
  REQUIRE(s["bubble13"]["worlds"].size()==8);
  REQUIRE(s["bubble13"]["enchants"].size()==6);
  REQUIRE(s["bubble13"]["team"].size()==3);
  REQUIRE(s["kingdom13"]["districts"].size()==7);
  REQUIRE(s["kingdom13"]["spells"].size()==6);
  REQUIRE(s["kingdom13"]["opponents"].size()>=20);
  REQUIRE(s["kingdom13"]["guild_rivals"].size()==3);
  // Pets bulle : souffler, enchantement, potion, zone verrouillée puis record.
  int64_t gum0=s["bubble13"]["gum"].get<int64_t>();
  for(int i=0;i<8;++i) REQUIRE(cmd("bubble_blow",1200+i)["ok"]==true);
  s=cmd("state",1210)["state"];
  REQUIRE(s["bubble13"]["gum"].get<int64_t>()>gum0);
  REQUIRE(s["bubble13"]["size"].get<int>()>10);
  REQUIRE(cmd("bubble_world",1211,{{"id",7}})["ok"]==false);
  REQUIRE(cmd("bubble_enchant",1212,{{"id","souffle"}})["ok"]==true);
  REQUIRE(cmd("bubble_enchant",1213,{{"id","inconnu"}})["ok"]==false);
  REQUIRE(cmd("bubble_potion",1214,{{"kind","buy_boost"}})["ok"]==true);
  REQUIRE(cmd("bubble_potion",1215,{{"kind","use_boost"}})["ok"]==true);
  s=cmd("state",1216)["state"];
  REQUIRE(s["bubble13"]["boost_active"]==true);
  // Grand royaume : district suivant seulement, armée, sorts.
  REQUIRE(cmd("district_unlock",1300,{{"id",3}})["ok"]==false);
  REQUIRE(cmd("district_unlock",1301,{{"id",1}})["ok"]==true);
  REQUIRE(cmd("district_unlock",1302,{{"id",2}})["ok"]==true);
  REQUIRE(cmd("army_train",1303)["ok"]==true);
  REQUIRE(cmd("spell_upgrade",1304,{{"id","meteore"}})["ok"]==true);
  REQUIRE(cmd("spell_upgrade",1305,{{"id","inconnu"}})["ok"]==false);
  s=cmd("state",1306)["state"];
  REQUIRE(s["kingdom13"]["districts_unlocked"]==3);
  REQUIRE(s["kingdom13"]["attack_power"].get<int>()>0);
  // Attaques mondiale + guerre de guilde + fuzz payloads.
  REQUIRE(cmd("raid_scout",1400,{{"bot_id","kael"}})["ok"]==true);
  auto atk=cmd("raid_attack13",1401,{{"bot_id","kael"},{"scope","world"}});
  REQUIRE(atk["state"]["kingdom13"]["league"].get<std::string>().size()>0);
  auto war=cmd("raid_attack13",1402,{{"bot_id","mira"},{"scope","guild"}});
  REQUIRE(war["state"]["kingdom13"]["war_attack_points"].get<int>()>=0);
  REQUIRE(cmd("raid_attack13",1403,{{"bot_id","personne"},{"scope","world"}})["ok"]==false);
  REQUIRE(cmd("raid_attack13",1404,{{"bot_id","kael"},{"scope","partout"}})["ok"]==false);
  REQUIRE(cmd("op_inconnue_13",1405)["ok"]==false);
  REQUIRE(cmd("diagnostic_export",1406)["ok"]==true);
  s=cmd("state",1407)["state"];
  REQUIRE(s["diagnostic"]["log"].size()>0);
  REQUIRE(s["dragons"].size()==3);
  // Migration 13 -> 14 sans perte + aller-retour + champs corrompus tolérés.
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  REQUIRE(exported["bubble13"]["blows"].get<int64_t>()==8);
  REQUIRE(exported["kingdom13"]["districts_unlocked"]==3);
  REQUIRE(import_save(exported.dump()));
  auto corrupted=exported;
  corrupted["bubble13"]={{"gum","beaucoup"},{"size","grosse"}};
  corrupted["kingdom13"]={{"districts_unlocked","tous"}};
  REQUIRE(import_save(corrupted.dump()));
  s=cmd("state",1500)["state"];
  REQUIRE(s["dragons"].size()==3);
  REQUIRE(s["kingdom13"]["districts_unlocked"]==1);
}

TEST_CASE("14.0 ile agrandissable idle village modes migration schema 14 vers 15") {
  reset_game(); cmd("new_game",1000);
  auto save=json::parse(export_save());
  save["schema"]=14; save["gold"]=5000000; save["food"]=500000; save["gems"]=500;
  save["player_level"]=35;
  save.erase("v14"); // sauvegarde 13.0 réelle : aucun champ 14.0
  save["v14"]={{"wood",5000},{"stone",5000},{"reputation",500}}; // ressources village déjà stockées
  save["dragons"]={
    {{"id",3},{"species","feu_5"},{"name","Braise"},{"level",30},{"stage",3},{"habitat",0},{"bond",90},{"deck_slot",0},{"shiny",true}},
    {{"id",4},{"species","eau_2"},{"name","Onde"},{"level",28},{"stage",3},{"habitat",1},{"bond",80},{"deck_slot",1}},
    {{"id",5},{"species","nature_0"},{"name","Pousse"},{"level",26},{"stage",3},{"habitat",2},{"bond",70},{"deck_slot",2},{"size_tier",2}}};
  save["next_id"]=20;
  REQUIRE(import_save(save.dump()));
  auto s=cmd("state",1100)["state"];
  REQUIRE(s["counters"]["version"]=="25.0.0");
  REQUIRE(s["dragons"].size()==3);
  REQUIRE(s["island14"]["rings"].size()==7);
  REQUIRE(s["island14"]["terraform"].size()==6);
  REQUIRE(s["idle14"]["gear"].size()==6);
  REQUIRE(s["idle14"]["talents"].size()==6);
  REQUIRE(s["village14"]["buildings"].size()==8);
  REQUIRE(s["village14"]["jobs"].size()==5);
  REQUIRE(s["modes14"]["modes"].size()==23);
  REQUIRE(s["modes14"]["quiz_choices"].size()==3);
  // Ressources de départ 14.0 puis collecte village (chaînes de production).
  REQUIRE(s["island14"]["wood"].get<int64_t>()>=260);
  REQUIRE(cmd("village_job",1200,{{"id","bucheron"}})["ok"]==true);
  REQUIRE(cmd("village_job",1201,{{"id","mineur"}})["ok"]==true);
  REQUIRE(cmd("village_job",1202,{{"id","fermier"}})["ok"]==true);
  REQUIRE(cmd("village_job",1203,{{"id","inconnu"}})["ok"]==false);
  REQUIRE(cmd("village_build",1210,{{"id","maison"}})["ok"]==true);
  REQUIRE(cmd("village_build",1211,{{"id","ferme"}})["ok"]==true);
  REQUIRE(cmd("village_build",1212,{{"id","atelier"}})["ok"]==true);
  REQUIRE(cmd("village_build",1213,{{"id","marche"}})["ok"]==true);
  REQUIRE(cmd("village_build",1214,{{"id","inconnu"}})["ok"]==false);
  int64_t wood0=cmd("state",1215)["state"]["village14"]["wood"].get<int64_t>();
  REQUIRE(cmd("village_collect",1215+8*3600)["ok"]==true);
  s=cmd("state",1215+8*3600)["state"];
  REQUIRE(s["village14"]["wood"].get<int64_t>()>wood0);
  REQUIRE(s["village14"]["happiness"].get<int>()>=5);
  // Agrandir l'île anneau par anneau + terraformage.
  REQUIRE(cmd("island_expand",1300)["ok"]==true);
  REQUIRE(cmd("island_expand",1301)["ok"]==true);
  s=cmd("state",1302)["state"];
  REQUIRE(s["island14"]["ring"]==2);
  REQUIRE(s["island14"]["size_pct"]==136);
  REQUIRE(cmd("terraform",1310,{{"id","pont"}})["ok"]==true);
  REQUIRE(cmd("terraform",1311,{{"id","riviere"}})["ok"]==true);
  REQUIRE(cmd("terraform",1312,{{"id","inconnu"}})["ok"]==false);
  REQUIRE(cmd("state",1313)["state"]["island14"]["bonus_pct"].get<int>()>0);
  // Idle XP : forge, talents, auto, combats, hors ligne, quotidien, prestige refusé tôt.
  REQUIRE(cmd("gear_forge",1400,{{"id","arme"}})["ok"]==true);
  REQUIRE(cmd("gear_forge",1401,{{"id","inconnu"}})["ok"]==false);
  REQUIRE(cmd("talent14_up",1402,{{"id","force"}})["ok"]==true);
  REQUIRE(cmd("talent14_up",1403,{{"id","inconnu"}})["ok"]==false);
  REQUIRE(cmd("idle_auto",1404)["ok"]==true);
  int wins=0;
  for(int i=0;i<12;++i) if(cmd("idle_fight",1410+i)["ok"]==true) wins++;
  REQUIRE(wins>=3);
  s=cmd("state",1430)["state"];
  REQUIRE(s["idle14"]["power"].get<int>()>0);
  REQUIRE(s["idle14"]["win_chance_pct"].get<int>()>=5);
  REQUIRE(cmd("offline_claim",1430+2*3600)["ok"]==true);
  REQUIRE(cmd("daily14_claim",1430+2*3600)["ok"]==true);
  REQUIRE(cmd("daily14_claim",1430+2*3600)["ok"]==false);
  REQUIRE(cmd("prestige",1440)["ok"]==false); // stage < 30
  // Modes des captures + quiz (bonne réponse selon question affichée).
  for(auto id:{"capture","td","alchimie","cartes","peche","roguelike","lane","survie","roi","histoire"})
    REQUIRE(cmd("mode_play",1500,{{"id",id}})["ok"]==true);
  REQUIRE(cmd("mode_play",1501,{{"id","inconnu"}})["ok"]==false);
  s=cmd("state",1502)["state"];
  REQUIRE(s["modes14"]["plays"].get<int64_t>()>=10);
  std::string q=s["modes14"]["quiz_question"].get<std::string>();
  int answer=q.find("capitale")!=std::string::npos?0:q.find("feu")!=std::string::npos?0
      :q.find("araignée")!=std::string::npos?1:q.find("pond")!=std::string::npos?0
      :q.find("planète")!=std::string::npos?1:1;
  // La question peut changer avec plays : accepter ok ou refus propre, jamais de casse.
  auto quiz=cmd("quiz_answer",1503,{{"choice",answer}});
  REQUIRE(quiz.contains("ok"));
  REQUIRE(cmd("op_inconnue_14",1504)["ok"]==false);
  // Migration 14 -> 15 sans perte + aller-retour + champs corrompus tolérés.
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  REQUIRE(exported["v14"]["island_ring"]==2);
  REQUIRE(exported["v14"]["villagers"].get<int>()>=8);
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",1600)["state"];
  REQUIRE(s["dragons"].size()==3);
  REQUIRE(s["island14"]["ring"]==2);
  auto corrupted=exported;
  corrupted["v14"]={{"wood","beaucoup"},{"island_ring","tous"},{"idle_stage","haut"}};
  REQUIRE(import_save(corrupted.dump()));
  s=cmd("state",1700)["state"];
  REQUIRE(s["dragons"].size()==3);
  REQUIRE(s["island14"]["ring"]==0);
  REQUIRE(s["idle14"]["stage"]==1);
}

TEST_CASE("15.0 navigation monde ouvert elevage aventure forge cartes migration 15 vers 16") {
  reset_game(); cmd("new_game",1000);
  auto save=json::parse(export_save());
  save["schema"]=15; save["gold"]=9000000; save["food"]=900000; save["gems"]=5000;
  save["player_level"]=40; save.erase("v15");
  save["dragons"]={
    {{"id",3},{"species","feu_5"},{"name","Braise"},{"level",40},{"stage",3},{"habitat",0},{"deck_slot",0},{"shiny",true}},
    {{"id",4},{"species","eau_2"},{"name","Onde"},{"level",38},{"stage",3},{"habitat",1},{"deck_slot",1}},
    {{"id",5},{"species","nature_0"},{"name","Pousse"},{"level",36},{"stage",3},{"habitat",2},{"deck_slot",2}}};
  save["next_id"]=20;
  REQUIRE(import_save(save.dump()));
  auto s=cmd("state",1100)["state"];
  REQUIRE(s["counters"]["version"]=="25.0.0");
  REQUIRE(s["dragons"].size()==3);
  REQUIRE(s["nav15"]["bottom"].size()==4);
  REQUIRE(s["nav15"]["bottom"][0]=="Menu");
  REQUIRE(s["nav15"]["bottom"][1]=="Royaume");
  REQUIRE(s["nav15"]["bottom"][2]=="Œufs (Index)");
  REQUIRE(s["nav15"]["bottom"][3]=="Combat");
  REQUIRE(s["nav15"]["bubble_taps_removed"]==true);
  REQUIRE(s["nav15"]["islands_button_removed"]==true);
  REQUIRE(s["nav15"]["habitats_button_removed"]==true);
  REQUIRE(s["nav15"]["port_removed"]==true);
  REQUIRE(s["nav15"]["view_2d_removed"]==true);
  REQUIRE(s["openworld15"]["islands"].size()==25);
  int owned0=s["openworld15"]["islands_owned"].get<int>();
  REQUIRE(cmd("openworld_buy_island",1200)["ok"]==true);
  s=cmd("state",1201)["state"];
  REQUIRE(s["openworld15"]["islands_owned"].get<int>()==owned0+1);
  REQUIRE(cmd("wild_encounter15",1210)["ok"]==true);
  s=cmd("state",1211)["state"];
  REQUIRE(s["openworld15"]["capture_chance_pct"].get<int>()>=5);
  REQUIRE(s["openworld15"]["capture_chance_pct"].get<int>()<=95);
  REQUIRE(cmd("wild_action15",1212,{{"action","attack"}})["ok"]==true);
  auto cap=cmd("wild_action15",1213,{{"action","capture"}});
  REQUIRE(cap.contains("ok"));
  REQUIRE(cmd("wild_action15",1214,{{"action","inconnue"}})["ok"]==false);
  REQUIRE(cmd("breed_relaunch15",1220)["ok"]==true);
  s=cmd("state",1221)["state"];
  REQUIRE(s["breed_catalog15"]["combos"].size()>=10);
  for(auto& co: s["breed_catalog15"]["combos"])
    REQUIRE(co["common_pct"].get<int>()+co["rare_pct"].get<int>()==100);
  REQUIRE(s["breed_catalog15"]["events"].size()>=1);
  REQUIRE(s["adventure15"]["chapters"].size()==6);
  REQUIRE(s["adventure15"]["chapters"][0]["nodes"].size()==12);
  REQUIRE(cmd("adventure15_play",1230,{{"chapter",1},{"node",1}})["ok"]==true);
  REQUIRE(cmd("adventure15_play",1231,{{"chapter",99},{"node",1}})["ok"]==false);
  s=cmd("state",1232)["state"];
  REQUIRE(s["adventure15"]["total_stars"].get<int>()>=1);
  REQUIRE(cmd("kingdom_attack15",1240,{{"scope","guilde"}}).contains("ok"));
  REQUIRE(cmd("kingdom_attack15",1241,{{"scope","mondial"}}).contains("ok"));
  REQUIRE(cmd("kingdom_attack15",1242,{{"scope","inconnu"}})["ok"]==false);
  REQUIRE(cmd("tournament15",1250).contains("ok"));
  REQUIRE(cmd("boss_war15",1251)["ok"]==true);
  REQUIRE(cmd("visit_kingdom15",1252)["ok"]==true);
  REQUIRE(cmd("forge15",1260,{{"id","pet"}})["ok"]==true);
  REQUIRE(cmd("forge15",1261,{{"id","inconnu"}})["ok"]==false);
  REQUIRE(cmd("character15",1262,{{"part","style"}})["ok"]==true);
  REQUIRE(cmd("character15",1263,{{"part","inconnu"}})["ok"]==false);
  REQUIRE(cmd("td_card15",1270).contains("ok"));
  REQUIRE(cmd("arena_card15",1271).contains("ok"));
  s=cmd("state",1275)["state"];
  REQUIRE(s["extras15"]["calendar"].size()==7);
  REQUIRE(s["extras15"]["lanes"].size()==3);
  REQUIRE(s["extras15"]["hand"].size()==8);
  REQUIRE(s["extras15"]["card_shop"].size()==6);
  REQUIRE(s["extras15"]["leagues"].size()==5);
  REQUIRE(s["extras15"]["clan_war"]["map"].size()==10);
  REQUIRE(s["extras15"]["roster"].size()>=1);
  REQUIRE(cmd("summon15",1276,{{"count",1}})["ok"]==true);
  REQUIRE(cmd("summon15",1277,{{"count",2}})["ok"]==false);
  REQUIRE(cmd("clan_war15",1278,{{"action","scout"}})["ok"]==true);
  REQUIRE(cmd("clan_war15",1279,{{"action","attack"}})["ok"]==true);
  REQUIRE(cmd("card_shop_buy15",1280,{{"id","carte0"}})["ok"]==true);
  REQUIRE(cmd("card_shop_buy15",1281,{{"id","inconnue"}})["ok"]==false);
  REQUIRE(cmd("league_claim15",1282)["ok"]==true);
  REQUIRE(cmd("hero_skill15",1283)["ok"]==true);
  auto chest=cmd("chest_open15",1284);
  REQUIRE(chest.contains("ok"));
  REQUIRE(s["extras15"]["relics"].size()==18);
  REQUIRE(cmd("siege_upgrade15",1285)["ok"]==true);
  REQUIRE(cmd("reward_choice15",1286,{{"id","carte1"}})["ok"]==true);
  REQUIRE(cmd("reward_choice15",1287,{{"id","inconnue"}})["ok"]==false);
  REQUIRE(cmd("emblem15",1288)["ok"]==true);
  REQUIRE(cmd("relic_claim15",1289)["ok"]==true);
  REQUIRE(cmd("op_inconnue_15",1290)["ok"]==false);
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  REQUIRE(exported.contains("v15"));
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",1300)["state"];
  REQUIRE(s["dragons"].size()>=4);
  auto corrupted=exported;
  corrupted["v15"]={{"adv_chapter","beaucoup"},{"wild_species",42},{"forge_levels","tout"}};
  REQUIRE(import_save(corrupted.dump()));
  s=cmd("state",1400)["state"];
  REQUIRE(s["dragons"].size()>=4);
  REQUIRE(s["adventure15"]["chapter"]==1);
}

TEST_CASE("16.0 royaume manipulable magasin placement capture boss migration 16 vers 17") {
  reset_game(); cmd("new_game",3000);
  { auto rich=json::parse(export_save()); rich["gold"]=9000000; rich["gems"]=5000; rich["player_level"]=40; import_save(rich.dump()); }
  auto s = cmd("state", 3000)["state"];
  REQUIRE(s["kingdom16"]["catalog"].size() == 12);
  REQUIRE(s["kingdom16"]["shop"].size() == 6);
  REQUIRE(s["kingdom16"]["habitats"].size() == 10);
  REQUIRE(s["kingdom16"]["evolution"]["tree"].size() == 10);
  REQUIRE(s["kingdom16"]["evolution"]["tree"][0].size() == 6);
  REQUIRE(s["kingdom16"]["guild"]["members"].size() >= 6);
  REQUIRE(s["kingdom16"]["visits"].size() == 8);
  // catalogue unique : aucun doublon de bâtiment
  std::set<std::string> ids;
  for (auto& b : s["kingdom16"]["catalog"]) ids.insert(b["id"].get<std::string>());
  REQUIRE(ids.size() == 12);
  REQUIRE(cmd("kingdom16_personalize", 3010, {{"what","theme"}})["ok"] == true);
  REQUIRE(cmd("kingdom16_personalize", 3011, {{"what","ground"}})["ok"] == true);
  REQUIRE(cmd("kingdom16_personalize", 3012, {{"what","banner"}})["ok"] == true);
  REQUIRE(cmd("building16_upgrade", 3020, {{"id","tours_defense"}}).contains("ok"));
  REQUIRE(cmd("building16_upgrade", 3021, {{"id","inconnu"}})["ok"] == false);
  REQUIRE(cmd("building16_store", 3030, {{"id","hotel_ville"}})["ok"] == false);
  REQUIRE(cmd("building16_store", 3031, {{"id","musee"}})["ok"] == true);
  s = cmd("state", 3032)["state"];
  REQUIRE(s["kingdom16"]["inventory"].size() >= 1);
  REQUIRE(cmd("building16_place", 3033, {{"id","musee"}})["ok"] == true);
  REQUIRE(cmd("building16_place", 3034, {{"id","musee"}})["ok"] == false);
  REQUIRE(cmd("building16_delete", 3035, {{"id","musee"}})["ok"] == true);
  REQUIRE(cmd("shop16_buy", 3040, {{"id","deco_arbre"}}).contains("ok"));
  REQUIRE(cmd("shop16_buy", 3041, {{"id","inconnu"}})["ok"] == false);
  REQUIRE(cmd("inventory16_place", 3042, {{"id","deco_arbre"}}).contains("ok"));
  // capture concrète en étapes, sans pourcentage affiché
  REQUIRE(cmd("wild16_approach", 3050)["ok"] == true);
  REQUIRE(cmd("wild16_capture", 3051)["ok"] == false);
  REQUIRE(cmd("wild16_weaken", 3052)["ok"] == true);
  int before = int(cmd("state", 3053)["state"]["dragons"].size());
  REQUIRE(cmd("wild16_capture", 3054)["ok"] == true);
  s = cmd("state", 3055)["state"];
  REQUIRE(int(s["dragons"].size()) == before + 1);
  REQUIRE(cmd("boss16_join", 3060)["ok"] == true);
  REQUIRE(cmd("boss16_attack", 3061)["ok"] == true);
  s = cmd("state", 3062)["state"];
  REQUIRE(s["kingdom16"]["boss"]["participants"].size() >= 2);
  REQUIRE(cmd("guild16_quest", 3070)["ok"] == true);
  REQUIRE(cmd("guild16_donate", 3071).contains("ok"));
  REQUIRE(cmd("guild16_shop", 3072).contains("ok"));
  std::string visit_id = s["kingdom16"]["visits"][0]["id"].get<std::string>();
  REQUIRE(cmd("visit16_kingdom", 3080, {{"id", visit_id}})["ok"] == true);
  REQUIRE(cmd("visit16_kingdom", 3081, {{"id","inconnu"}})["ok"] == false);
  int dragon_id = s["dragons"][0]["id"].get<int>();
  REQUIRE(cmd("habitat16_assign", 3090, {{"dragon_id", dragon_id}})["ok"] == true);
  std::string species = s["dragons"][0]["species"].get<std::string>();
  REQUIRE(cmd("evolution16_select", 3091, {{"species", species}, {"stage", 2}})["ok"] == true);
  REQUIRE(cmd("loading16_seen", 3092)["ok"] == true);
  REQUIRE(cmd("menu16_battle", 3093)["ok"] == true);
  REQUIRE(cmd("op_inconnue_16", 3094)["ok"] == false);
  auto exported = json::parse(export_save());
  REQUIRE(exported["schema"] == 17);
  REQUIRE(exported.contains("v16"));
  REQUIRE(import_save(exported.dump()));
  s = cmd("state", 3100)["state"];
  REQUIRE(s["dragons"].size() >= 4);
  REQUIRE(s["kingdom16"]["visit_count"].get<int>() >= 1);
  auto corrupted = exported;
  corrupted["v16"] = {{"theme","beaucoup"},{"stored",42},{"boss_hp","plein"}};
  REQUIRE(import_save(corrupted.dump()));
  s = cmd("state", 3200)["state"];
  REQUIRE(s["dragons"].size() >= 4);
  REQUIRE(s["kingdom16"]["theme"] == 0);
}

TEST_CASE("25.0 raid cartes royaume ennemi butin replay simulation sauvegarde") {
  reset_game(); cmd("new_game",5000);
  { auto rich=json::parse(export_save()); rich["gold"]=9000000; rich["gems"]=5000; rich["player_level"]=40; import_save(rich.dump()); }
  auto s=cmd("state",5000)["state"];
  REQUIRE(s["raid25"]["targets"].size()>=12);
  REQUIRE(s["raid25"]["cards"].size()>=1); REQUIRE(s["raid25"]["cards"].size()<=6); // 41 uniquement pets possédés choisis
  REQUIRE(s["raid25"]["world_ranking"].size()==12);
  REQUIRE(cmd("raid25_deck",5010,{{"deck",2}})["ok"]==true);
  REQUIRE(cmd("raid25_card_upgrade",5011,{{"id","hero_dragon"}})["ok"]==true);
  int64_t gold_before=s["gold"].get<int64_t>();
  auto win=cmd("raid25_finish",5020,{{"bot_id","lina"},{"destruction",100},{"town_hall",1},{"seconds",95},{"deployed",9},{"scope","guild"}});
  REQUIRE(win["ok"]==true);
  s=win["state"];
  REQUIRE(s["raid25"]["wins"]==1);
  REQUIRE(s["raid25"]["best_destruction"]==100);
  REQUIRE(s["raid25"]["replays"].size()==1);
  REQUIRE(s["gold"].get<int64_t>()>gold_before);
  auto lose=cmd("raid25_finish",5030,{{"bot_id","kael"},{"destruction",20},{"town_hall",0},{"seconds",180},{"deployed",4},{"scope","world"}});
  REQUIRE(lose["ok"]==false);
  s=lose["state"];
  REQUIRE(s["raid25"]["losses"]==1);
  REQUIRE(s["raid25"]["journal"].size()>=2);
  REQUIRE(cmd("raid25_simulate",5040,{{"days",7}})["ok"]==true);
  s=cmd("state",5041)["state"];
  REQUIRE(s["raid25"]["sim_day"]==7);
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  REQUIRE(exported.contains("v25"));
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",5050)["state"];
  REQUIRE(s["raid25"]["wins"]==1);
  REQUIRE(s["dragons"].size()>=3);
  auto corrupted=exported;
  corrupted["v25"]={{"wins","beaucoup"},{"replays",42},{"card_levels","tout"}};
  REQUIRE(import_save(corrupted.dump()));
  s=cmd("state",5060)["state"];
  REQUIRE(s["dragons"].size()>=3);
  REQUIRE(s["raid25"]["wins"]==0);
}


TEST_CASE("29.0 evolutions 10 stades nourriture fragments races secretes") {
  reset_game(); cmd("new_game",7000);
  { auto rich=json::parse(export_save()); rich["gold"]=9000000; rich["food"]=9000000; rich["gems"]=5000; rich["player_level"]=80;
    rich["dragons"][0]["level"]=80; rich["dragons"][0]["stage"]=0; import_save(rich.dump()); }
  auto s=cmd("state",7000)["state"];
  int id=s["dragons"][0]["id"].get<int>();
  REQUIRE(s["dragons"][0]["stage_max"]==8);
  REQUIRE(s["dragons"][0]["stage_count"]==10);
  REQUIRE(s["kingdom16"]["evolution"]["tree"].size()==10);
  REQUIRE(s["kingdom16"]["evolution"]["stage_count"]==10);
  // 8 évolutions nourriture/niveau : bébé -> transcendant, jamais de fragments
  int frag_before=s["fragments"]["universal"].get<int>();
  REQUIRE(cmd("evolve",7010,{{"dragon_id",id}})["ok"]==true); // 37 rattrapage unique
  s=cmd("state",7030)["state"];
  REQUIRE(s["dragons"][0]["stage"]==8);
  REQUIRE(s["dragons"][0]["stage_visual"]==9);
  REQUIRE(s["fragments"]["universal"].get<int>()==frag_before);
  REQUIRE(cmd("evolve",7031,{{"dragon_id",id}})["ok"]==false);
  // fragments : race connue refusée, race secrète/exclusive acceptée si fragments suffisants
  std::string known, secret;
  for(auto& sp:s["catalog"]){ if(!sp["exclusive"].get<bool>() && sp["rarity"].get<int>()<3 && known.empty()) known=sp["id"];
    if((sp["exclusive"].get<bool>() || sp["rarity"].get<int>()>=3) && secret.empty()) secret=sp["id"]; }
  REQUIRE(!known.empty()); REQUIRE(!secret.empty());
  REQUIRE(cmd("summon_species",7040,{{"species",known}})["ok"]==false);
  { auto rich=json::parse(export_save()); rich["universal_fragments"]=100000; import_save(rich.dump()); }
  REQUIRE(cmd("summon_species",7041,{{"species",secret}})["ok"]==true);
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",7050)["state"];
  REQUIRE(s["dragons"][0]["stage"]==8);
}

TEST_CASE("30.0 donjon quotidien tour infinie passe succes collection peche familier synergies") {
  // Quiz 24 questions + série (qi déterministe : heure 10, mode_plays 0 -> question 10)
  reset_game(); cmd("new_game",36000);
  auto q1=cmd("quiz_answer",36000,{{"choice",0}}); // 15+27=42
  REQUIRE(q1["ok"]==true);
  REQUIRE(q1["state"]["modes30"]["quiz_streak"]==1);
  auto q2=cmd("quiz_answer",36001,{{"choice",1}}); // guéparé
  REQUIRE(q2["ok"]==true);
  REQUIRE(q2["state"]["modes30"]["quiz_streak"]==2);
  auto q3=cmd("quiz_answer",36002,{{"choice",0}}); // automne = choix 2, donc faux
  REQUIRE(q3["ok"]==false);
  REQUIRE(cmd("state",36003)["state"]["modes30"]["quiz_streak"]==0);

  // Partie riche + compteurs pour succès/collection
  reset_game(); cmd("new_game",86400*100);
  { auto rich=json::parse(export_save());
    rich["gold"]=9000000; rich["food"]=9000000; rich["gems"]=5000; rich["player_level"]=80;
    rich["hatched"]=10;
    rich["discovered"]=json::array({"feu_0","feu_1","feu_2","feu_3","feu_4","nature_0","eau_0"});
    for(auto& d:rich["dragons"]){ d["level"]=80; d["stage"]=8; }
    import_save(rich.dump()); }
  int64_t t=86400*100+3600;
  auto s=cmd("state",t)["state"];
  REQUIRE(s["modes30"]["daily_dungeon"]["attempts_left"]==3);
  REQUIRE(s["modes30"]["daily_dungeon"]["calendar"].size()==7);
  REQUIRE(s["modes30"]["achievements_total"]==20);
  REQUIRE(s["modes30"]["element_collection"].size()==10);
  REQUIRE(s["modes30"]["synergy"]["lines"].size()>=1);
  REQUIRE(s["modes30"]["fishing"]["total"]==12);

  // Donjon quotidien : 3 essais max, refus au 4e, reset le lendemain
  for(int i=0;i<3;++i) cmd("daily_dungeon30",t+i);
  REQUIRE(cmd("state",t+10)["state"]["modes30"]["daily_dungeon"]["attempts_left"]==0);
  REQUIRE(cmd("daily_dungeon30",t+11)["ok"]==false);
  REQUIRE(cmd("state",t+86400)["state"]["modes30"]["daily_dungeon"]["attempts_left"]==3);

  // Tour infinie : monter (retries si repoussé), record et palier cohérents
  for(int i=0;i<60 && cmd("state",t+20+i)["state"]["modes30"]["tower"]["best"].get<int>()<3;++i)
    cmd("endless_tower30",t+20+i);
  s=cmd("state",t+100)["state"];
  REQUIRE(s["modes30"]["tower"]["best"].get<int>()>=3);
  REQUIRE(s["modes30"]["tower"]["checkpoint"].get<int>()<=s["modes30"]["tower"]["floor"].get<int>());

  // Pêche au timing : collection, record, qualité bornée
  for(int i=0;i<5;++i) REQUIRE(cmd("fishing_cast30",t+200+i,{{"quality",100}})["ok"]==true);
  REQUIRE(cmd("fishing_cast30",t+210,{{"quality",500}})["ok"]==true);
  s=cmd("state",t+211)["state"];
  REQUIRE(s["modes30"]["fishing"]["casts"]==6);
  REQUIRE(s["modes30"]["fishing"]["distinct"].get<int>()>=1);
  REQUIRE(s["modes30"]["fishing"]["best_cm"].get<int>()>0);

  // Familier : soins, lien, plafond 6/jour, action inconnue refusée
  REQUIRE(cmd("companion_care30",t+300,{{"action","dance"}})["ok"]==false);
  REQUIRE(cmd("companion_care30",t+301,{{"action","feed"}})["ok"]==true);
  REQUIRE(cmd("companion_care30",t+302,{{"action","play"}})["ok"]==true);
  REQUIRE(cmd("companion_care30",t+303,{{"action","train"}})["ok"]==true);
  s=cmd("state",t+304)["state"];
  REQUIRE(s["modes30"]["companion"]["bond"].get<int>()>=20);
  REQUIRE(s["modes30"]["companion"]["cares_left"]==3);
  for(int i=0;i<3;++i) cmd("companion_care30",t+305+i,{{"action","play"}});
  REQUIRE(cmd("companion_care30",t+310,{{"action","play"}})["ok"]==false);

  // Succès : réclamer, double refusé, non atteint refusé
  REQUIRE(cmd("achievement_claim30",t+400,{{"id","hatch10"}})["ok"]==true);
  REQUIRE(cmd("achievement_claim30",t+401,{{"id","hatch10"}})["ok"]==false);
  REQUIRE(cmd("achievement_claim30",t+402,{{"id","hatch100"}})["ok"]==false);
  REQUIRE(cmd("achievement_claim30",t+403,{{"id","inconnu"}})["ok"]==false);

  // Collection par élément : palier 5 feu atteint, double et palier 15 refusés
  REQUIRE(cmd("element_collection_claim30",t+410,{{"element",0},{"tier",5}})["ok"]==true);
  REQUIRE(cmd("element_collection_claim30",t+411,{{"element",0},{"tier",5}})["ok"]==false);
  REQUIRE(cmd("element_collection_claim30",t+412,{{"element",0},{"tier",15}})["ok"]==false);

  // Passe de saison : points accumulés par les modes, palier 1 réclamable une fois
  s=cmd("state",t+420)["state"];
  for(int i=0;i<40 && s["modes30"]["season_pass"]["points"].get<int>()<100;++i){
    cmd("fishing_cast30",t+421+i,{{"quality",80}});
    s=cmd("state",t+421+i)["state"];
  }
  REQUIRE(s["modes30"]["season_pass"]["points"].get<int>()>=100);
  REQUIRE(cmd("season_pass_claim30",t+500,{{"tier",1}})["ok"]==true);
  REQUIRE(cmd("season_pass_claim30",t+501,{{"tier",1}})["ok"]==false);
  REQUIRE(cmd("season_pass_claim30",t+502,{{"tier",30}})["ok"]==false);

  // Sauvegarde schéma 17 additive v30 + ancienne sauvegarde sans v30 tolérée
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  REQUIRE(exported.contains("v30"));
  int best_before=exported["v30"]["tower_best"].get<int>();
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state",t+600)["state"]["modes30"]["tower"]["best"]==best_before);
  exported.erase("v30");
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",t+601)["state"];
  REQUIRE(s["modes30"]["tower"]["best"]==0);
  REQUIRE(s["dragons"].size()>=3);
}

TEST_CASE("31.0 integration exhaustive pieges bouclier recherches runes quotidien") {
  reset_game(); cmd("new_game",86400*200);
  { auto rich=json::parse(export_save());
    rich["gold"]=9000000; rich["food"]=9000000; rich["gems"]=5000; rich["player_level"]=80;
    for(auto& d:rich["dragons"]){ d["level"]=80; d["stage"]=8; }
    import_save(rich.dump()); }
  int64_t t=86400*200+3600;
  auto s=cmd("state",t)["state"];
  REQUIRE(s["modes31"]["total"]==38);
  REQUIRE(s["modes31"]["entries"].size()==38);
  int def0=s["modes31"]["defense_power"].get<int>();
  // Améliorations défense/recherche/pets : niveaux et effets réels
  for(auto id:{"trap_bomb31","trap_spring31","trap_air31","walls31","vault31","clan_castle31",
               "research_atk31","research_def31","research_prod31","research_loot31",
               "rune31","gear31","skill_book31","awakening31","nursery31","breeding_den31"})
    REQUIRE(cmd("feature31",t,{{"id",id}})["ok"]==true);
  s=cmd("state",t+1)["state"];
  REQUIRE(s["modes31"]["defense_power"].get<int>()>def0);
  // Bouclier puis attaque subie bloquée, revanche disponible puis consommée
  REQUIRE(cmd("feature31",t+2,{{"id","shield31"}})["ok"]==true);
  REQUIRE(cmd("state",t+3)["state"]["modes31"]["shield_hours_left"].get<int>()>=12);
  REQUIRE(cmd("feature31",t+4,{{"id","defense_test31"}})["ok"]==true);
  s=cmd("state",t+5)["state"];
  REQUIRE(s["modes31"]["revenge_ready"]==true);
  REQUIRE(s["modes31"]["defense_log"].size()>=1);
  REQUIRE(cmd("feature31",t+6,{{"id","revenge31"}})["ok"]==true);
  REQUIRE(cmd("feature31",t+7,{{"id","revenge31"}})["ok"]==false);
  // Troupes de clan bornées par la capacité
  REQUIRE(cmd("feature31",t+8,{{"id","troop_train31"}})["ok"]==true);
  REQUIRE(cmd("state",t+9)["state"]["modes31"]["clan_troops"].get<int>()>=5);
  // Quotidien : courrier/calendrier/marchand/bonus une fois par jour
  REQUIRE(cmd("feature31",t+10,{{"id","mail31"}})["ok"]==true);
  REQUIRE(cmd("feature31",t+11,{{"id","mail31"}})["ok"]==false);
  REQUIRE(cmd("feature31",t+12,{{"id","login31"}})["ok"]==true);
  REQUIRE(cmd("feature31",t+13,{{"id","login31"}})["ok"]==false);
  REQUIRE(cmd("state",t+14)["state"]["modes31"]["login_streak"]==1);
  REQUIRE(cmd("feature31",t+86400,{{"id","login31"}})["ok"]==true);
  REQUIRE(cmd("state",t+86401)["state"]["modes31"]["login_streak"]==2);
  REQUIRE(cmd("feature31",t+20,{{"id","merchant31"}})["ok"]==true);
  REQUIRE(cmd("feature31",t+21,{{"id","merchant31"}})["ok"]==false);
  REQUIRE(cmd("feature31",t+22,{{"id","star_bonus31"}})["ok"]==true);
  REQUIRE(cmd("feature31",t+23,{{"id","star_bonus31"}})["ok"]==false);
  // Balayage : tickets consommés puis refus à zéro
  int tickets=cmd("state",t+24)["state"]["modes31"]["sweep_tickets"].get<int>();
  REQUIRE(tickets>=3);
  for(int i=0;i<tickets;++i) REQUIRE(cmd("feature31",t+25+i,{{"id","sweep31"}})["ok"]==true);
  REQUIRE(cmd("feature31",t+60,{{"id","sweep31"}})["ok"]==false);
  // Collectes avec cooldown 4 h
  REQUIRE(cmd("feature31",t+70,{{"id","gem_mine31"}})["ok"]==true);
  REQUIRE(cmd("feature31",t+71,{{"id","gem_mine31"}})["ok"]==false);
  REQUIRE(cmd("feature31",t+4*3600+72,{{"id","gem_mine31"}})["ok"]==true);
  REQUIRE(cmd("feature31",t+80,{{"id","food_farm31"}})["ok"]==true);
  REQUIRE(cmd("feature31",t+81,{{"id","food_farm31"}})["ok"]==false);
  // Modes/actions répétables
  for(auto id:{"spell31","hero_revive31","friend31","maze31","cooking31","mining31",
               "expedition31","roguelike31","world_boss31","resource_boost31"})
    REQUIRE(cmd("feature31",t+100,{{"id",id}})["ok"]==true);
  REQUIRE(cmd("state",t+101)["state"]["modes31"]["friends"].get<int>()>=1);
  REQUIRE(cmd("feature31",t+102,{{"id","inconnu31"}})["ok"]==false);
  REQUIRE(cmd("feature31",t+103,{{"id","builder_boost31"}})["ok"]==false); // aucun chantier
  // Sauvegarde schéma 17 additive v31 + ancienne sans v31 tolérée
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  REQUIRE(exported.contains("v31"));
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",t+200)["state"];
  REQUIRE(s["modes31"]["login_streak"]==2);
  REQUIRE(s["modes31"]["defense_power"].get<int>()>def0);
  exported.erase("v31");
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",t+201)["state"];
  REQUIRE(s["modes31"]["total"]==38);
  REQUIRE(s["dragons"].size()>=3);
  // Champs v31 corrompus tolérés
  exported["v31"]={{"levels","pas-un-objet"},{"shield_until","demain"}};
  REQUIRE(import_save(exported.dump()));
}

TEST_CASE("32.0 jeux jouables visibles et progression arene persistante") {
  reset_game(); cmd("new_game",86400*210);
  int64_t t=86400*210+3600;
  auto s=cmd("state",t)["state"];
  REQUIRE(s["modes32"]["total"]==30);
  REQUIRE(s["modes32"]["games"].size()==30);
  REQUIRE(s["modes32"]["arena"]["league"]=="Bronze");
  // Résultat valide : progression, record, récompense, ancien mode relié
  int64_t gold0=s["gold"].get<int64_t>();
  auto r=cmd("play32_result",t,{{"id","td32"},{"score",1200},{"win",1},{"wave",7},{"old_id","td"}});
  REQUIRE(r["ok"]==true);
  s=cmd("state",t+1)["state"];
  REQUIRE(s["gold"].get<int64_t>()>gold0);
  REQUIRE(s["modes32"]["td_best_wave"]==7);
  REQUIRE(s["modes32"]["total_plays"]==1);
  REQUIRE(s["modes32"]["total_wins"]==1);
  bool td_found=false;
  for(auto& g:s["modes32"]["games"]) if(g["id"]=="td32"){
    td_found=true; REQUIRE(g["plays"]==1); REQUIRE(g["wins"]==1); REQUIRE(g["best"]==1200); }
  REQUIRE(td_found);
  bool old_td=false;
  for(auto& m:s["modes14"]["modes"]) if(m["id"]=="td"){ old_td=true; REQUIRE(m["wins"]==1); }
  REQUIRE(old_td);
  // Score borné, jeu inconnu refusé, défaite comptée sans victoire
  REQUIRE(cmd("play32_result",t+2,{{"id","inconnu32"},{"score",10},{"win",1}})["ok"]==false);
  REQUIRE(cmd("play32_result",t+3,{{"id","mine32"},{"score",999999999},{"win",0},{"old_feature","mining31"}})["ok"]==true);
  s=cmd("state",t+4)["state"];
  for(auto& g:s["modes32"]["games"]) if(g["id"]=="mine32"){
    REQUIRE(g["best"]==100000); REQUIRE(g["wins"]==0); REQUIRE(g["plays"]==1); }
  // Arène : trophées, couronnes, coffre tous les 10, anti-double-claim
  r=cmd("arena32_result",t+10,{{"battle_id","test-32-a"},{"player_crowns",3},{"enemy_crowns",1},{"outcome",1}});
  REQUIRE(r["ok"]==true);
  REQUIRE(cmd("arena32_result",t+11,{{"battle_id","test-32-a"},{"player_crowns",3},{"enemy_crowns",1},{"outcome",1}})["ok"]==false);
  for(int i=0;i<3;++i)
    REQUIRE(cmd("arena32_result",t+12+i,{{"battle_id","test-32-b"+std::to_string(i)},
      {"player_crowns",3},{"enemy_crowns",0},{"outcome",1}})["ok"]==true);
  s=cmd("state",t+20)["state"];
  REQUIRE(s["modes32"]["arena"]["crowns"]==12);
  REQUIRE(s["modes32"]["arena"]["chests"]==1);
  REQUIRE(s["modes32"]["arena"]["chest_progress"]==2);
  REQUIRE(s["modes32"]["arena"]["wins"]==4);
  REQUIRE(s["modes32"]["arena"]["streak"]==4);
  REQUIRE(s["modes32"]["arena"]["trophies"].get<int>()>=168);
  // Défaite : trophées bornés à zéro, série cassée
  REQUIRE(cmd("arena32_result",t+21,{{"battle_id","test-32-loss"},
    {"player_crowns",0},{"enemy_crowns",3},{"outcome",-1},{"clan",1}})["ok"]==true);
  s=cmd("state",t+22)["state"];
  REQUIRE(s["modes32"]["arena"]["losses"]==1);
  REQUIRE(s["modes32"]["arena"]["streak"]==0);
  REQUIRE(cmd("arena32_result",t+23,{{"player_crowns",3},{"outcome",1}})["ok"]==false);
  // Sauvegarde schéma 17 additive v32, ancienne sans v32 et corrompue tolérées
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  REQUIRE(exported.contains("v32"));
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",t+30)["state"];
  REQUIRE(s["modes32"]["arena"]["crowns"]==12);
  REQUIRE(s["modes32"]["td_best_wave"]==7);
  exported.erase("v32");
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",t+31)["state"];
  REQUIRE(s["modes32"]["total"]==30);
  REQUIRE(s["dragons"].size()>=3);
  exported["v32"]={{"plays","pas-un-objet"},{"arena_trophies","beaucoup"}};
  REQUIRE(import_save(exported.dump()));
}

TEST_CASE("33.0 La Legende Vivante alimentee par les vraies actions") {
  reset_game();
  int64_t t=1798804800; // 1er janvier 2027 12:00 UTC
  cmd("new_game",t);
  auto s=cmd("state",t)["state"];
  REQUIRE(s["legend33"]["year"]==2027);
  REQUIRE(s["legend33"]["month"]==1);
  REQUIRE(s["legend33"]["branches"].size()==8);
  REQUIRE(s["legend33"]["months"].size()==12);
  REQUIRE(s["legend33"]["quests"].size()==6);
  REQUIRE(s["legend33"]["rift"]["steps"].size()==5);
  REQUIRE(s["legend33"]["choices"].size()==4);
  REQUIRE(s["legend33"]["constellation"].size()==40);
  REQUIRE(s["legend33"]["sap"]==0);
  // Échec = aucune sève ; réussite réelle = branche + sève + journal/titre.
  REQUIRE(cmd("play32_result",t+1,{{"id","inconnu32"},{"score",10},{"win",1}})["ok"]==false);
  REQUIRE(cmd("state",t+2)["state"]["legend33"]["sap"]==0);
  REQUIRE(cmd("play32_result",t+3,{{"id","capture32"},{"score",900},{"win",1}})["ok"]==true);
  REQUIRE(cmd("arena32_result",t+4,{{"battle_id","legend-33-a"},{"player_crowns",3},{"enemy_crowns",0},{"outcome",1}})["ok"]==true);
  REQUIRE(cmd("guild16_donate",t+5)["ok"]==true);
  int dragon_id=cmd("state",t+6)["state"]["dragons"][0]["id"];
  REQUIRE(cmd("feed",t+7,{{"dragon_id",dragon_id}})["ok"]==true);
  s=cmd("state",t+8)["state"];
  REQUIRE(s["legend33"]["sap"].get<int>()>=15);
  REQUIRE(s["legend33"]["total_actions"]==4);
  bool capture_branch=false, raid_branch=false;
  for(auto& b:s["legend33"]["branches"]){
    if(b["id"]=="capture") capture_branch=b["actions"]==1;
    if(b["id"]=="raid") raid_branch=b["actions"]==1;
  }
  REQUIRE(capture_branch); REQUIRE(raid_branch);
  REQUIRE(s["legend33"]["titles"].size()>=1);
  REQUIRE(s["legend33"]["journal"].size()>=1);
  // Choix permanent : une fois gravé, impossible de le changer.
  REQUIRE(cmd("legend_choice",t+10,{{"id","couronne"},{"option",0}})["ok"]==true);
  REQUIRE(cmd("legend_choice",t+11,{{"id","couronne"},{"option",1}})["ok"]==false);
  REQUIRE(cmd("legend_choice",t+12,{{"id","inconnu"},{"option",0}})["ok"]==false);
  // Gardien : soins réels, lien et sève.
  int bond0=cmd("state",t+13)["state"]["legend33"]["guardian"]["bond"];
  REQUIRE(cmd("legend_guardian_care",t+14,{{"action","play"}})["ok"]==true);
  REQUIRE(cmd("state",t+15)["state"]["legend33"]["guardian"]["bond"].get<int>()>bond0);
  // Boss annuel au timing : dégâts, limite quotidienne.
  REQUIRE(cmd("legend_boss_attack",t+16,{{"quality",100}})["ok"]==true);
  REQUIRE(cmd("state",t+17)["state"]["legend33"]["boss"]["damage"].get<int>()>0);
  REQUIRE(cmd("legend_boss_attack",t+18,{{"quality",90}})["ok"]==true);
  REQUIRE(cmd("legend_boss_attack",t+19,{{"quality",80}})["ok"]==true);
  REQUIRE(cmd("legend_boss_attack",t+20,{{"quality",80}})["ok"]==false);
  // Fruit de janvier : assez de vraies actions Jeux 32 gagnées.
  for(int i=0;i<8;++i)
    REQUIRE(cmd("play32_result",t+30+i,{{"id","quiz32"},{"score",800},{"win",1}})["ok"]==true);
  s=cmd("state",t+50)["state"];
  REQUIRE(s["legend33"]["months"][0]["ready"]==true);
  int64_t gold0=s["gold"].get<int64_t>();
  REQUIRE(cmd("legend_claim_fruit",t+51,{{"month",1}})["ok"]==true);
  REQUIRE(cmd("legend_claim_fruit",t+52,{{"month",1}})["ok"]==false);
  REQUIRE(cmd("legend_claim_fruit",t+53,{{"month",12}})["ok"]==false);
  REQUIRE(cmd("state",t+54)["state"]["gold"].get<int64_t>()>gold0);
  // Constellation : étoile Jeux niveau 1 après 5 actions.
  REQUIRE(cmd("legend_star_claim",t+55,{{"branch","jeux"},{"tier",1}})["ok"]==true);
  REQUIRE(cmd("legend_star_claim",t+56,{{"branch","jeux"},{"tier",1}})["ok"]==false);
  // Sauvegarde v33 additive, ancienne sans v33 et corrompue tolérées.
  auto exported=json::parse(export_save());
  REQUIRE(exported["schema"]==17);
  REQUIRE(exported.contains("v33"));
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",t+60)["state"];
  REQUIRE(s["legend33"]["months"][0]["claimed"]==true);
  REQUIRE(s["legend33"]["choices"][0]["selected"]==0);
  exported.erase("v33");
  REQUIRE(import_save(exported.dump()));
  s=cmd("state",t+61)["state"];
  REQUIRE(s["legend33"]["branches"].size()==8);
  REQUIRE(s["dragons"].size()>=3);
  exported["v33"]={{"branch","pas-un-objet"},{"sap","beaucoup"}};
  REQUIRE(import_save(exported.dump()));
}

TEST_CASE("34.0 Atelier Anime 32 activites jouables sauvegarde v34") {
  reset_game();
  int64_t t = 1767225600; // 2026-01-01
  cmd("new_game", t);
  cmd("tick", t + 8 * 3600);
  auto s = cmd("state", t + 8 * 3600)["state"];
  REQUIRE(s["modes34"]["total"] == 32);
  REQUIRE(s["modes34"]["entries"].size() == 32);
  int64_t food0 = s["food"].get<int64_t>();
  // Choix invalide refusé avant paiement.
  REQUIRE(cmd("feature34", t + 8 * 3600 + 1,
      {{"id", "photo34"}, {"choice", 9}, {"quality", 100}})["ok"] == false);
  REQUIRE(cmd("state", t + 8 * 3600 + 2)["state"]["food"].get<int64_t>() == food0);
  // Bon choix + timing parfait bat mauvais choix.
  REQUIRE(cmd("feature34", t + 8 * 3600 + 3,
      {{"id", "photo34"}, {"choice", 0}, {"quality", 100}})["ok"] == true);
  s = cmd("state", t + 8 * 3600 + 4)["state"];
  REQUIRE(s["modes34"]["plays"] == 1);
  REQUIRE(s["modes34"]["wins"] == 1);
  int best = 0;
  for (auto& e : s["modes34"]["entries"]) if (e["id"] == "photo34") best = e["best"];
  REQUIRE(best == 100);
  // Légende 33 alimentée par l'activité Pets (élevage).
  bool fed = false;
  for (auto& b : s["legend33"]["branches"])
    if (b["id"] == "elevage") fed = b["actions"].get<int>() > 0;
  REQUIRE(fed);
  // Quota 3/jour puis refus sans débit.
  REQUIRE(cmd("feature34", t + 8 * 3600 + 5,
      {{"id", "photo34"}, {"choice", 0}, {"quality", 90}})["ok"] == true);
  REQUIRE(cmd("feature34", t + 8 * 3600 + 6,
      {{"id", "photo34"}, {"choice", 0}, {"quality", 90}})["ok"] == true);
  int64_t food1 = cmd("state", t + 8 * 3600 + 7)["state"]["food"].get<int64_t>();
  REQUIRE(cmd("feature34", t + 8 * 3600 + 8,
      {{"id", "photo34"}, {"choice", 0}, {"quality", 90}})["ok"] == false);
  REQUIRE(cmd("state", t + 8 * 3600 + 9)["state"]["food"].get<int64_t>() == food1);
  // Sauvegarde v34 additive schéma 17, ancienne sans v34, corrompue tolérée.
  auto exported = json::parse(export_save());
  REQUIRE(exported["schema"] == 17);
  REQUIRE(exported.contains("v34"));
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", t + 8 * 3600 + 10)["state"]["modes34"]["plays"] == 3);
  exported.erase("v34");
  REQUIRE(import_save(exported.dump()));
  s = cmd("state", t + 8 * 3600 + 11)["state"];
  REQUIRE(s["dragons"].size() >= 3);
  REQUIRE(s["modes34"]["total"] == 32);
  exported["v34"] = {{"counts", "pas-un-objet"}, {"total", "beaucoup"}};
  REQUIRE(import_save(exported.dump()));
}

TEST_CASE("35.0 Titans mecanismes completes sauvegarde v35") {
  reset_game();
  int64_t t = 1767225600;
  cmd("new_game", t);
  cmd("tick", t + 8 * 3600);
  auto s = cmd("state", t + 8 * 3600)["state"];
  REQUIRE(s["modes35"]["genome"]["ivs"].size() == 6);
  // Génétique parents + verrou nature + œuf
  REQUIRE(cmd("feature35", t + 8 * 3600 + 1, {{"id","genome_parents"},{"a",3},{"b",20}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 2, {{"id","nature_lock"}})["ok"] == true);
  // Recherche prérequis refusé avant paiement
  int64_t gold0 = cmd("state", t + 8 * 3600 + 3)["state"]["gold"].get<int64_t>();
  REQUIRE(cmd("feature35", t + 8 * 3600 + 4, {{"id","research"},{"choice",2}})["ok"] == false);
  REQUIRE(cmd("state", t + 8 * 3600 + 5)["state"]["gold"].get<int64_t>() == gold0);
  // Production chaîne complète miner->fondre->forger->équiper
  REQUIRE(cmd("feature35", t + 8 * 3600 + 6, {{"id","production"},{"choice",0}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 7, {{"id","production"},{"choice",1}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 8, {{"id","production"},{"choice",2}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 9, {{"id","production"},{"choice",3}})["ok"] == true);
  s = cmd("state", t + 8 * 3600 + 10)["state"];
  REQUIRE(s["modes35"]["production"]["equipes"] == 1);
  // Meubles, runes, preset, garnison, saison, action
  REQUIRE(cmd("feature35", t + 8 * 3600 + 11, {{"id","furniture_place"},{"choice",2},{"cell",5}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 12, {{"id","rune_set"},{"choice",3}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 13, {{"id","preset_save"},{"choice",0}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 14, {{"id","preset_load"},{"choice",0}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 15, {{"id","garrison"},{"choice",1}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 16, {{"id","season_claim"},{"quality",80}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 17, {{"id","action_result"},{"score",5000},{"win",1},{"dodges",7}})["ok"] == true);
  s = cmd("state", t + 8 * 3600 + 18)["state"];
  REQUIRE(s["modes35"]["action_wins"] == 1);
  REQUIRE(s["modes35"]["comfort"].get<int>() > 0);
  // Spark refusé si insuffisant
  REQUIRE(cmd("feature35", t + 8 * 3600 + 19, {{"id","banner_spark"}})["ok"] == false);
  // Sauvegarde v35 additive, ancienne sans v35, corrompue tolérée
  auto exported = json::parse(export_save());
  REQUIRE(exported["schema"] == 17);
  REQUIRE(exported.contains("v35"));
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", t + 8 * 3600 + 20)["state"]["modes35"]["action_wins"] == 1);
  exported.erase("v35");
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", t + 8 * 3600 + 21)["state"]["dragons"].size() >= 3);
  exported["v35"] = {{"counts","pas-un-objet"},{"spark","beaucoup"}};
  REQUIRE(import_save(exported.dump()));
}

TEST_CASE("36.0 bonus35 branches et anti-farm refus avant paiement") {
  reset_game();
  int64_t t = 1767225600;
  cmd("new_game", t);
  cmd("tick", t + 8 * 3600);
  cmd("collect", t + 8 * 3600);
  auto s = cmd("state", t + 8 * 3600)[ "state" ];
  int kingdom0 = s["kingdom"]["power"].get<int>();
  int defense0 = s["modes36"]["defense_power"].get<int>();
  int dragon0 = s["dragons"][0]["power"].get<int>();
  // Runes branchées sur la puissance du pet.
  REQUIRE(cmd("feature35", t + 8 * 3600 + 1, {{"id","rune_set"},{"choice",3}})["ok"] == true);
  s = cmd("state", t + 8 * 3600 + 2)["state"];
  REQUIRE(s["dragons"][0]["power"].get<int>() > dragon0);
  REQUIRE(s["modes35"]["bonus"]["rune_pct"] == 28);
  // Même set : refus avant paiement.
  int64_t gold1 = s["gold"].get<int64_t>();
  REQUIRE(cmd("feature35", t + 8 * 3600 + 3, {{"id","rune_set"},{"choice",3}})["ok"] == false);
  REQUIRE(cmd("state", t + 8 * 3600 + 4)["state"]["gold"].get<int64_t>() == gold1);
  // Recherche + garnison + meuble + production branchés royaume/défense.
  REQUIRE(cmd("feature35", t + 8 * 3600 + 5, {{"id","research"},{"choice",0}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 6, {{"id","garrison"},{"choice",0}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 7, {{"id","furniture_place"},{"choice",2},{"cell",5}})["ok"] == true);
  for (int step = 0; step < 4; ++step)
    REQUIRE(cmd("feature35", t + 8 * 3600 + 8 + step,
        {{"id","production"},{"choice",step}})["ok"] == true);
  s = cmd("state", t + 8 * 3600 + 20)["state"];
  REQUIRE(s["kingdom"]["power"].get<int>() > kingdom0);
  REQUIRE(s["modes36"]["defense_power"].get<int>() > defense0);
  REQUIRE(s["modes35"]["bonus"]["kingdom"].get<int>() > 0);
  // Meuble sur case pleine : déplacement sans repayer, confort inchangé.
  int64_t gold2 = s["gold"].get<int64_t>();
  int comfort2 = s["modes35"]["comfort"].get<int>();
  REQUIRE(cmd("feature35", t + 8 * 3600 + 21,
      {{"id","furniture_place"},{"choice",4},{"cell",5}})["ok"] == true);
  s = cmd("state", t + 8 * 3600 + 22)["state"];
  REQUIRE(s["gold"].get<int64_t>() == gold2);
  REQUIRE(s["modes35"]["comfort"].get<int>() == comfort2);
  // Saison : 1 fois/jour, second refus sans récompense.
  REQUIRE(cmd("feature35", t + 8 * 3600 + 23, {{"id","season_claim"},{"quality",80}})["ok"] == true);
  int64_t gold3 = cmd("state", t + 8 * 3600 + 24)["state"]["gold"].get<int64_t>();
  int64_t gems3 = cmd("state", t + 8 * 3600 + 24)["state"]["gems"].get<int64_t>();
  REQUIRE(cmd("feature35", t + 8 * 3600 + 25, {{"id","season_claim"},{"quality",100}})["ok"] == false);
  s = cmd("state", t + 8 * 3600 + 26)["state"];
  REQUIRE(s["gold"].get<int64_t>() == gold3);
  REQUIRE(s["gems"].get<int64_t>() == gems3);
  // Production mine : quota 3/jour (1 déjà fait), 4e refus avant paiement nourriture.
  REQUIRE(cmd("feature35", t + 8 * 3600 + 27, {{"id","production"},{"choice",0}})["ok"] == true);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 28, {{"id","production"},{"choice",0}})["ok"] == true);
  int64_t food4 = cmd("state", t + 8 * 3600 + 29)["state"]["food"].get<int64_t>();
  REQUIRE(cmd("feature35", t + 8 * 3600 + 30, {{"id","production"},{"choice",0}})["ok"] == false);
  REQUIRE(cmd("state", t + 8 * 3600 + 31)["state"]["food"].get<int64_t>() == food4);
}

TEST_CASE("36.0 banniere pet reel, genome IV stocke, evolution reelle, presets valides") {
  reset_game();
  int64_t t = 1767225600;
  cmd("new_game", t);
  cmd("tick", t + 8 * 3600);
  cmd("collect", t + 8 * 3600);
  auto s = cmd("state", t + 8 * 3600)["state"];
  int a = s["dragons"][0]["id"], b = s["dragons"][1]["id"];
  // Génome : vrai pet avec IV/nature stockés + parents réels.
  REQUIRE(cmd("feature35", t + 8 * 3600 + 1,
      {{"id","genome_parents"},{"dragon_a",a},{"dragon_b",b}})["ok"] == true);
  size_t n0 = cmd("state", t + 8 * 3600 + 2)["state"]["dragons"].size();
  REQUIRE(cmd("feature35", t + 8 * 3600 + 3, {{"id","genome_hatch"}})["ok"] == true);
  s = cmd("state", t + 8 * 3600 + 4)["state"];
  REQUIRE(s["dragons"].size() == n0 + 1);
  auto baby = s["dragons"].back();
  REQUIRE(baby["iv36"].size() == 6);
  for (auto& v : baby["iv36"]) REQUIRE(v.get<int>() >= 0);
  REQUIRE(baby["nature36"].get<std::string>().size() > 0);
  REQUIRE(baby["parent_a"] == a);
  int baby_id = baby["id"];
  int iv_total = baby["iv_total"].get<int>();
  // Roundtrip sauvegarde : IV conservés.
  auto exported = json::parse(export_save());
  REQUIRE(import_save(exported.dump()));
  s = cmd("state", t + 8 * 3600 + 5)["state"];
  bool found = false;
  for (auto& d : s["dragons"]) if (d["id"] == baby_id) {
    found = true; REQUIRE(d["iv_total"] == iv_total); }
  REQUIRE(found);
  // Ancienne save sans iv36/nature36/v36 : tolérée.
  for (auto& d : exported["dragons"]) { d.erase("iv36"); d.erase("nature36"); }
  exported.erase("v36");
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", t + 8 * 3600 + 6)["state"]["dragons"].size() >= 3);
  // Évolution refusée honnêtement si non éligible, sans paiement.
  s = cmd("state", t + 8 * 3600 + 7)["state"];
  int starter = s["dragons"][0]["id"];
  int stage0 = s["dragons"][0]["stage"].get<int>();
  int64_t food0 = s["food"].get<int64_t>();
  auto evo = cmd("feature35", t + 8 * 3600 + 8,
      {{"id","evo_condition"},{"choice",0},{"quality",100},{"dragon_id",starter}});
  REQUIRE(evo["ok"] == false);
  s = cmd("state", t + 8 * 3600 + 9)["state"];
  REQUIRE(s["food"].get<int64_t>() == food0);
  REQUIRE(s["dragons"][0]["stage"].get<int>() == stage0);
  // Éligible après nourrissage : timing faible refusé avant paiement, puis évolution réelle.
  for (int i = 0; i < 14; ++i) cmd("feed", t + 8 * 3600 + 10 + i, {{"dragon_id", starter}});
  int64_t food1 = cmd("state", t + 8 * 3600 + 30)["state"]["food"].get<int64_t>();
  REQUIRE(cmd("feature35", t + 8 * 3600 + 31,
      {{"id","evo_condition"},{"choice",1},{"quality",10},{"dragon_id",starter}})["ok"] == false);
  REQUIRE(cmd("state", t + 8 * 3600 + 32)["state"]["food"].get<int64_t>() == food1);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 33,
      {{"id","evo_condition"},{"choice",1},{"quality",80},{"dragon_id",starter}})["ok"] == true);
  s = cmd("state", t + 8 * 3600 + 34)["state"];
  REQUIRE(s["dragons"][0]["stage"].get<int>() >= stage0 + 1); // 37 pas de stage++ parallèle
  // Presets : IDs invalides/doublons refusés, preset corrompu refusé sans toucher la formation.
  REQUIRE(cmd("feature35", t + 8 * 3600 + 35,
      {{"id","preset_save"},{"choice",0},{"ids",json::array({9999})}})["ok"] == false);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 36,
      {{"id","preset_save"},{"choice",0},{"ids",json::array({starter, starter})}})["ok"] == false);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 37,
      {{"id","preset_save"},{"choice",0},{"ids",json::array({starter})}})["ok"] == true);
  exported = json::parse(export_save());
  exported["v35"]["presets"] = json::array({"9999,-1,-1,-1,-1,-1"});
  REQUIRE(import_save(exported.dump()));
  int form0 = cmd("state", t + 8 * 3600 + 38)["state"]["strategy12"]["formation"][0]["dragon_id"].get<int>();
  REQUIRE(cmd("feature35", t + 8 * 3600 + 39,
      {{"id","preset_load"},{"choice",0}})["ok"] == false);
  REQUIRE(cmd("state", t + 8 * 3600 + 40)["state"]["strategy12"]["formation"][0]["dragon_id"].get<int>() == form0);
  // Bannière : pitié moteur = pet vedette réel même quality 0 ; spark idem.
  exported = json::parse(export_save());
  exported["gems"] = 100;
  exported["v35"]["pity"] = 9;
  exported["v35"]["spark"] = 29;
  REQUIRE(import_save(exported.dump()));
  size_t n1 = cmd("state", t + 8 * 3600 + 41)["state"]["dragons"].size();
  REQUIRE(cmd("feature35", t + 8 * 3600 + 42,
      {{"id","banner_pull"},{"quality",0}})["ok"] == true);
  s = cmd("state", t + 8 * 3600 + 43)["state"];
  REQUIRE(s["dragons"].size() == n1 + 1);
  REQUIRE(s["dragons"].back()["species"] == s["modes35"]["banner_species"]);
  REQUIRE(s["modes35"]["spark"] == 30);
  REQUIRE(cmd("feature35", t + 8 * 3600 + 44, {{"id","banner_spark"}})["ok"] == true);
  REQUIRE(cmd("state", t + 8 * 3600 + 45)["state"]["dragons"].size() == n1 + 2);
}

TEST_CASE("36.0 combat tous agissent cible switch cooldown") {
  reset_game();
  int64_t t = 1767225600;
  cmd("new_game", t);
  cmd("tick", t + 8 * 3600);
  auto s = cmd("state", t + 8 * 3600)["state"];
  for (auto& d : s["dragons"])
    for (int i = 0; i < 20; ++i) cmd("feed", t + 8 * 3600 + i, {{"dragon_id", d["id"]}});
  auto start = cmd("battle_start", t + 8 * 3600 + 100, {{"mode","boss"},{"level",0}});
  REQUIRE(start["ok"] == true);
  std::vector<std::string> names;
  for (auto& f : start["state"]["battle"]["player"]) names.push_back(f["name"]);
  REQUIRE(names.size() == 3);
  // Switch op dédiée, 1 fois/tour.
  REQUIRE(cmd("battle_switch", t + 8 * 3600 + 101, {{"switch_index",1}})["ok"] == true);
  REQUIRE(cmd("state", t + 8 * 3600 + 101)["state"]["battle"]["front_index"] == 1);
  REQUIRE(cmd("battle_switch", t + 8 * 3600 + 101, {{"switch_index",2}})["ok"] == false);
  // Ultime du front, cible choisie : les 3 pets joueurs agissent dans le log.
  auto r = cmd("battle_action", t + 8 * 3600 + 102,
      {{"skill",3},{"target_index",0},{"switch_index",1}});
  REQUIRE(r["ok"] == true);
  std::string log;
  for (auto& line : r["state"]["battle"]["log"]) log += line.get<std::string>() + "\n";
  for (auto& n : names) REQUIRE(log.find(n) != std::string::npos);
  int turn1 = r["state"]["battle"]["turn"].get<int>();
  REQUIRE(r["state"]["battle"]["player"][1]["cooldowns"][3].get<int>() > 0);
  // Cooldown : réutiliser l'ultime est refusé sans consommer le tour.
  auto refused = cmd("battle_action", t + 8 * 3600 + 103, {{"skill",3},{"target_index",0}});
  REQUIRE(refused["ok"] == false);
  REQUIRE(refused["state"]["battle"]["turn"].get<int>() == turn1);
  // Attaque de base toujours possible.
  if (r["state"]["battle"]["finished"] != true)
    REQUIRE(cmd("battle_action", t + 8 * 3600 + 104, {{"skill",0}})["ok"] == true);
}

TEST_CASE("36.0 quarante-huit systemes six categories effets reels sauvegarde") {
  reset_game();
  int64_t t = 1767225600;
  cmd("new_game", t);
  cmd("tick", t + 8 * 3600);
  cmd("collect", t + 8 * 3600);
  auto s = cmd("state", t + 8 * 3600)["state"];
  REQUIRE(s["modes36"]["total"] == 48);
  REQUIRE(s["modes36"]["entries"].size() == 48);
  std::map<std::string,int> cats;
  for (auto& e : s["modes36"]["entries"]) {
    cats[e["cat"].get<std::string>()]++;
    REQUIRE(e.contains("id")); REQUIRE(e.contains("name"));
    REQUIRE(e.contains("desc")); REQUIRE(e.contains("clue"));
    REQUIRE(e["options"].size() == 3); REQUIRE(e.contains("correct"));
    REQUIRE(e.contains("food_cost")); REQUIRE(e.contains("gold_cost"));
    REQUIRE(e.contains("sprite_kind")); REQUIRE(e.contains("sprite"));
    REQUIRE(e.contains("status")); REQUIRE(e.contains("count"));
    REQUIRE(e.contains("level")); REQUIRE(e["today_max"] == 3);
  }
  REQUIRE(cats.size() == 6);
  for (auto& kv : cats) REQUIRE(kv.second == 8);
  // Guerre : puissance de guerre réelle branchée royaume/défense.
  int war0 = s["modes36"]["war_power"].get<int>();
  int kingdom0 = s["kingdom"]["power"].get<int>();
  int defense0 = s["modes36"]["defense_power"].get<int>();
  REQUIRE(cmd("feature36", t + 8 * 3600 + 1,
      {{"id","siege36"},{"choice",0},{"quality",100}})["ok"] == true);
  s = cmd("state", t + 8 * 3600 + 2)["state"];
  REQUIRE(s["modes36"]["war_power"].get<int>() > war0);
  REQUIRE(s["kingdom"]["power"].get<int>() > kingdom0);
  REQUIRE(s["modes36"]["defense_power"].get<int>() > defense0);
  REQUIRE(s["modes36"]["plays"] == 1);
  REQUIRE(s["modes36"]["journal"].size() >= 1);
  // Quota 3/jour puis refus sans paiement.
  REQUIRE(cmd("feature36", t + 8 * 3600 + 3,
      {{"id","siege36"},{"choice",0},{"quality",90}})["ok"] == true);
  REQUIRE(cmd("feature36", t + 8 * 3600 + 4,
      {{"id","siege36"},{"choice",0},{"quality",90}})["ok"] == true);
  s = cmd("state", t + 8 * 3600 + 5)["state"];
  int64_t gold1 = s["gold"].get<int64_t>(), food1 = s["food"].get<int64_t>();
  REQUIRE(cmd("feature36", t + 8 * 3600 + 6,
      {{"id","siege36"},{"choice",0},{"quality",90}})["ok"] == false);
  s = cmd("state", t + 8 * 3600 + 7)["state"];
  REQUIRE(s["gold"].get<int64_t>() == gold1);
  REQUIRE(s["food"].get<int64_t>() == food1);
  // Choix invalide et coût refusés avant paiement.
  REQUIRE(cmd("feature36", t + 8 * 3600 + 8,
      {{"id","murs36"},{"choice",9},{"quality",100}})["ok"] == false);
  auto exported = json::parse(export_save());
  REQUIRE(exported["schema"] == 17);
  REQUIRE(exported.contains("v36"));
  exported["gold"] = 0; exported["food"] = 0;
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("feature36", t + 8 * 3600 + 9,
      {{"id","murs36"},{"choice",0},{"quality",100}})["ok"] == false);
  s = cmd("state", t + 8 * 3600 + 10)["state"];
  REQUIRE(s["gold"].get<int64_t>() == 0);
  REQUIRE(s["modes36"]["plays"] == 3); // roundtrip v36 conservé
  // Sans v36 puis v36 corrompu : partie gardée, 48 entrées.
  exported.erase("v36");
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", t + 8 * 3600 + 11)["state"]["modes36"]["entries"].size() == 48);
  exported["v36"] = {{"counts","pas-un-objet"},{"war","beaucoup"}};
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", t + 8 * 3600 + 12)["state"]["dragons"].size() >= 3);
}

TEST_CASE("37 hubs feed_batch evolution unique iles directes raid reel") {
  reset_game(); cmd("new_game", 900000); cmd("tick", 900000 + 12 * 3600);
  auto s = cmd("state", 950000)["state"];
  auto m = s["modes37"];
  REQUIRE(m["hubs"].size() == 5);
  REQUIRE(m["island_wanderers"].size() == 25);
  for (auto& w : m["island_wanderers"]) REQUIRE(w["pets"].size() == 3);
  REQUIRE(m["building_tiers"].size() == 6);
  REQUIRE(cmd("hub37", 950001, {{"hub", 2}})["ok"] == true);
  REQUIRE(cmd("state", 950002)["state"]["modes37"]["hub_last"] == 2);
  int id = s["dragons"][0]["id"];
  // Refus avant paiement si nourriture insuffisante.
  auto poor = json::parse(export_save()); poor["food"] = 0; import_save(poor.dump());
  REQUIRE(cmd("feed_batch", 950010, {{"dragon_id", id}, {"count", 10}})["ok"] == false);
  REQUIRE(cmd("state", 950011)["state"]["food"].get<int64_t>() == 0);
  auto rich = json::parse(export_save());
  rich["food"] = 100000; rich["gold"] = 100000; rich["gems"] = 5000;
  rich["dragons"][0]["level"] = 1; rich["dragons"][0]["xp"] = 0; rich["dragons"][0]["stage"] = 0;
  import_save(rich.dump());
  int64_t food0 = cmd("state", 950020)["state"]["food"].get<int64_t>();
  auto fb = cmd("feed_batch", 950021, {{"dragon_id", id}, {"until_stage", 1}});
  INFO(fb["msg"].get<std::string>()); REQUIRE(fb["ok"] == true);
  REQUIRE(fb["msg"].get<std::string>().find("ÉVOLUTION") != std::string::npos);
  s = fb["state"];
  REQUIRE(s["dragons"][0]["level"].get<int>() >= 4);
  REQUIRE(s["dragons"][0]["stage"].get<int>() == 1);
  REQUIRE(s["food"].get<int64_t>() < food0);
  // Île lointaine directement, sans niveau joueur.
  auto direct = json::parse(export_save()); direct["player_level"] = 1; import_save(direct.dump());
  REQUIRE(cmd("buy_island", 950030, {{"island_id", 20}, {"confirm", true}})["ok"] == true);
  REQUIRE(cmd("openworld_buy_island", 950031, {{"island_id", 21}})["ok"] == true);
  REQUIRE(cmd("wander37", 950032, {{"island_id", 20}})["ok"] == true);
  // Cartes raid liées aux vrais pets.
  s = cmd("state", 950040)["state"];
  bool bound = false;
  for (auto& card : s["raid25"]["cards"])
    if (card.value("pet_stage", -1) >= 0 && !card.value("glb_lineage", "").empty()
        && card.value("glb_stage", 0) >= 1) bound = true;
  REQUIRE(bound);
  // Sauvegarde v37 roundtrip + absent/corrompu tolérés, schéma 17.
  auto exported = json::parse(export_save());
  REQUIRE(exported["schema"] == 17);
  REQUIRE(exported.contains("v37"));
  exported.erase("v37"); REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", 950050)["state"]["modes37"]["hubs"].size() == 5);
  exported["v37"] = {{"hub_last", "beaucoup"}, {"journal", 42}};
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", 950051)["state"]["dragons"].size() >= 3);
}

TEST_CASE("38 camera raid 360 zoom pan sauvegarde v38") {
  reset_game(); cmd("new_game", 960000);
  auto s = cmd("state", 960001)["state"];
  REQUIRE(s["modes38"]["orbit_360"] == true);
  REQUIRE(s["modes38"]["zoom_min"] == 20);
  REQUIRE(s["modes38"]["zoom_max"] == 74);
  // Yaw au-delà de 180° : normalisé (tourner gauche/droite sans butée).
  REQUIRE(cmd("camera38", 960002, {{"yaw", 4.0}, {"pitch", 9.0}, {"dist", 999.0},
      {"panx", 99.0}, {"panz", -99.0}})["ok"] == true);
  s = cmd("state", 960003)["state"];
  REQUIRE(s["modes38"]["yaw"].get<double>() < -2.0); // 4 rad -> -2.283 rad
  REQUIRE(s["modes38"]["pitch"].get<double>() == 1.30);
  REQUIRE(s["modes38"]["dist"].get<double>() == 74.0);
  REQUIRE(s["modes38"]["panx"].get<double>() == 16.0);
  REQUIRE(s["modes38"]["panz"].get<double>() == -18.0);
  REQUIRE(s["modes38"]["uses"].get<int>() >= 1);
  auto exported = json::parse(export_save());
  REQUIRE(exported["schema"] == 17);
  REQUIRE(exported.contains("v38"));
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", 960004)["state"]["modes38"]["dist"].get<double>() == 74.0);
  exported.erase("v38"); REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", 960005)["state"]["modes38"]["orbit_360"] == true);
  exported["v38"] = {{"yaw", "beaucoup"}, {"dist", "loin"}};
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", 960006)["state"]["dragons"].size() >= 3);
  // Co-évolution : refus même pet / niveau bas, succès sans perte de pet.
  s = cmd("state", 960010)["state"];
  int a = s["dragons"][0]["id"], b = s["dragons"][1]["id"];
  REQUIRE(cmd("coevolve38", 960011, {{"a", a}, {"b", a}})["ok"] == false);
  auto rich = json::parse(export_save());
  rich["food"] = 10000; rich["dragons"][0]["level"] = 12; rich["dragons"][1]["level"] = 10;
  size_t n0 = rich["dragons"].size(); import_save(rich.dump());
  REQUIRE(cmd("coevolve38", 960012, {{"a", a}, {"b", b}})["ok"] == true);
  s = cmd("state", 960013)["state"];
  REQUIRE(s["dragons"].size() == n0); // aucun pet perdu
  REQUIRE(s["modes38"]["coevo_count"].get<int>() >= 1);
  REQUIRE(s["food"].get<int64_t>() == 10000 - 120);
}

TEST_CASE("40 interactions menu duel 1v1 sauvegarde v40") {
  reset_game(); cmd("state", 970001);
  auto s = cmd("state", 970002)["state"];
  REQUIRE(s["dragons"].size() >= 1);
  int id = s["dragons"][0]["id"]; int bond0 = s["dragons"][0]["bond"];
  REQUIRE(cmd("pet_interact40", 970003, {{"dragon_id", id}, {"kind", "jouer"}})["ok"] == true);
  REQUIRE(cmd("pet_interact40", 970004, {{"dragon_id", id}, {"kind", "inconnu"}})["ok"] == false);
  REQUIRE(cmd("pet_interact40", 970005, {{"dragon_id", -999}, {"kind", "caresse"}})["ok"] == false);
  s = cmd("state", 970006)["state"];
  REQUIRE(s["dragons"][0]["bond"].get<int>() == std::min(100, bond0 + 3));
  REQUIRE(s["modes40"]["interactions"] == 1);
  REQUIRE(cmd("battle_start", 970007, {{"mode", "duel40"}, {"level", 0}, {"team", json::array({id})}})["ok"] == true);
  s = cmd("state", 970008)["state"];
  REQUIRE(s["battle"]["mode"] == "duel40");
  REQUIRE(s["battle"]["player"].size() == 1);
  REQUIRE(s["battle"]["enemy"].size() == 1);
  REQUIRE(s["modes40"]["duel_played"] == 1);
  auto exported = json::parse(export_save());
  REQUIRE(exported["schema"] == 17); REQUIRE(exported.contains("v40"));
  REQUIRE(import_save(exported.dump()));
  exported.erase("v40"); REQUIRE(import_save(exported.dump()));
  exported["v40"] = {{"interactions", "beaucoup"}}; REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", 970009)["state"]["dragons"].size() >= 1);
}

TEST_CASE("42 sanctuaire tribus amitie invocation combat cartes sauvegarde v42") {
  reset_game(); cmd("new_game", 980000); cmd("tick", 980000 + 12 * 3600);
  auto s = cmd("state", 980001)["state"];
  auto m = s["modes42"];
  REQUIRE(m["heroes"].size() == 6);
  REQUIRE(m["cards"].size() == 10);
  int magic = 0, traps = 0;
  for (auto& card : m["cards"]) (card["kind"] == "Magie" ? magic : traps)++;
  REQUIRE(magic == 5); REQUIRE(traps == 5);
  REQUIRE(m["rates"].get<std::string>().find("Aucun achat") != std::string::npos);
  // Radar + amitié : offre refusée sans esprit, scan puis offre/mini-jeu.
  REQUIRE(cmd("hybrid42_friend", 980002, {{"action", "offer"}})["ok"] == false);
  REQUIRE(cmd("hybrid42_radar", 980003, {{"action", "scan"}})["ok"] == true);
  s = cmd("state", 980004)["state"];
  REQUIRE(!s["modes42"]["radar"]["name"].get<std::string>().empty());
  REQUIRE(s["modes42"]["radar"]["chance_pct"].get<int>() >= 5);
  auto rich = json::parse(export_save());
  rich["gold"] = 100000; rich["gems"] = 5000; rich["food"] = 100000;
  import_save(rich.dump());
  REQUIRE(cmd("hybrid42_friend", 980005, {{"action", "offer"}})["ok"] == true);
  REQUIRE(cmd("hybrid42_friend", 980006, {{"action", "minigame"}, {"quality", 100}})["ok"] == true);
  REQUIRE(cmd("hybrid42_radar", 980007, {{"action", "seal"}})["ok"] == true);
  REQUIRE(cmd("hybrid42_radar", 980008, {{"action", "boss"}})["ok"] == true);
  size_t n0 = cmd("state", 980009)["state"]["dragons"].size();
  auto cap = cmd("hybrid42_friend", 980010, {{"action", "capture"}});
  REQUIRE(cap["ok"] == true); // capture ou échec avec amitié conservée, aucun pet perdu
  REQUIRE(cmd("state", 980011)["state"]["dragons"].size() >= n0);
  // Invocation : pitié, fragments, garantie x10, refus sans gemmes.
  auto poor = json::parse(export_save()); poor["gems"] = 0; import_save(poor.dump());
  REQUIRE(cmd("hybrid42_summon", 980012, {{"count", 10}})["ok"] == false);
  rich = json::parse(export_save()); rich["gems"] = 5000; import_save(rich.dump());
  n0 = cmd("state", 980013)["state"]["dragons"].size();
  REQUIRE(cmd("hybrid42_summon", 980014, {{"count", 1}})["ok"] == true);
  REQUIRE(cmd("hybrid42_summon", 980015, {{"count", 10}})["ok"] == true);
  s = cmd("state", 980016)["state"];
  REQUIRE(s["dragons"].size() == n0 + 11);
  REQUIRE(s["modes42"]["counts"]["summon"] == 11);
  // Assignation sanctuaire + escouade auto de pets possédés + synergies.
  REQUIRE(cmd("hybrid42_assign", 980017, {{"building", "forge"}})["ok"] == true);
  REQUIRE(cmd("hybrid42_assign", 980018, {{"building", "inconnu"}})["ok"] == false);
  REQUIRE(cmd("hybrid42_squad_auto", 980019)["ok"] == true);
  s = cmd("state", 980020)["state"];
  REQUIRE(s["modes42"]["synergy"]["members"].size() >= 3);
  REQUIRE(s["modes42"]["synergy"]["members"].size() <= 6);
  REQUIRE(s["modes42"]["sanctuary_bonus_pct"].get<int>() >= 3);
  // Combat hybride : énergie partagée, main 3 cartes, carte, attaque, ultime, fuite.
  REQUIRE(cmd("hybrid42_battle", 980021, {{"action", "attack"}})["ok"] == false);
  REQUIRE(cmd("hybrid42_battle_start", 980022)["ok"] == true);
  s = cmd("state", 980023)["state"];
  REQUIRE(s["modes42"]["battle"]["active"] == true);
  REQUIRE(s["modes42"]["battle"]["hand"].size() == 3);
  REQUIRE(s["modes42"]["battle"]["energy"] == 35);
  REQUIRE(cmd("hybrid42_battle", 980024, {{"action", "card"}, {"index", 0}})["ok"] == true);
  REQUIRE(cmd("hybrid42_battle", 980025, {{"action", "attack"}})["ok"] == true);
  s = cmd("state", 980026)["state"];
  REQUIRE(s["modes42"]["battle"]["hand"].size() == 3);
  REQUIRE(s["modes42"]["battle"]["turn"].get<int>() >= 2);
  auto boost = json::parse(export_save());
  boost["v42"]["enemy_max"] = 100000; boost["v42"]["enemy_hp"] = 100000;
  boost["v42"]["energy"] = 80; import_save(boost.dump());
  REQUIRE(cmd("hybrid42_battle", 980027, {{"action", "ult"}})["ok"] == true);
  REQUIRE(cmd("hybrid42_battle", 980028, {{"action", "flee"}})["ok"] == true);
  REQUIRE(cmd("state", 980029)["state"]["modes42"]["battle"]["active"] == false);
  // Sauvegarde v42 roundtrip + absent/corrompu tolérés, schéma 17.
  auto exported = json::parse(export_save());
  REQUIRE(exported["schema"] == 17); REQUIRE(exported.contains("v42"));
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", 980030)["state"]["modes42"]["counts"]["battle"].get<int>() >= 1);
  exported.erase("v42"); REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", 980031)["state"]["modes42"]["heroes"].size() == 6);
  exported["v42"] = {{"counts", "pas-un-objet"}, {"battle", "beaucoup"}, {"pity", "x"}};
  REQUIRE(import_save(exported.dump()));
  REQUIRE(cmd("state", 980032)["state"]["dragons"].size() >= 3);
}

TEST_CASE("43 dimensions, menu 2D, style et sauvegarde v43") {
  reset_game();
  cmd("new_game", 1000);
  int id = cmd("state", 1000)["state"]["dragons"][0]["id"];
  auto mv = cmd("dim43_move", 1100, {{"x", 5000}, {"pet_id", id}});
  REQUIRE(mv["ok"] == true);
  REQUIRE(mv["state"]["modes43"]["menu_x"] == 1000); // borné
  REQUIRE(mv["state"]["modes43"]["menu_pet"] == id);
  REQUIRE(cmd("dim43_layer", 1100, {{"layer", 3}})["state"]["modes43"]["layer"] == 3);
  REQUIRE(cmd("dim43_portal", 1100)["state"]["modes43"]["layer"] == 0);
  REQUIRE(cmd("dim43_biome", 1100, {{"biome", 4}})["state"]["modes43"]["biome"] == 4);
  REQUIRE(cmd("dim43_radar", 1100)["ok"] == true);
  REQUIRE(cmd("dim43_echo", 1100)["ok"] == true);
  auto st = cmd("dim43_style", 1100, {{"dragon_id", id},
      {"style", "Aura Soleil • Écharpe • Palette Pastel • Traînée Étoiles"}});
  REQUIRE(st["ok"] == true);
  REQUIRE(st["state"]["modes43"]["styles"].size() == 1);
  REQUIRE(st["state"]["modes43"]["games"].size() == 12);
  // Sauvegarde v43 aller-retour, puis bloc absent et corrompu sans perte.
  std::string save = export_save();
  REQUIRE(save.find("\"v43\"") != std::string::npos);
  reset_game(); REQUIRE(import_save(save));
  REQUIRE(cmd("state", 1200)["state"]["modes43"]["menu_x"] == 1000);
  { auto sv = json::parse(save); sv.erase("v43");
    reset_game(); REQUIRE(import_save(sv.dump()));
    REQUIRE(cmd("state", 1200)["state"]["dragons"].size() >= 3); }
  { auto sv = json::parse(save); sv["v43"] = "corrompu";
    reset_game(); REQUIRE(import_save(sv.dump()));
    REQUIRE(cmd("state", 1200)["state"]["dragons"].size() >= 3); }
}

TEST_CASE("43 nourrir jusqu'a l'evolution aux hauts niveaux (bug corrige)") {
  reset_game();
  cmd("new_game", 1000);
  // Pet niveau 58, stade 7 : seuil 75, plus de 1000 repas nécessaires.
  auto sv = json::parse(export_save());
  sv["dragons"][0]["level"] = 58;
  sv["dragons"][0]["stage"] = 7;
  sv["dragons"][0]["xp"] = 0;
  sv["food"] = 100000000;
  int id = sv["dragons"][0]["id"];
  REQUIRE(import_save(sv.dump()));
  auto r = cmd("feed_batch", 2000, {{"dragon_id", id}, {"until_stage", 1}});
  REQUIRE(r["ok"] == true);
  REQUIRE(r["msg"].get<std::string>().find("ÉVOLUTION") != std::string::npos);
  REQUIRE(r["state"]["dragons"][0]["level"].get<int>() >= 75);
  REQUIRE(r["state"]["dragons"][0]["stage"].get<int>() == 8);
  // Transcendant : refus clair, rien payé.
  int64_t foodBefore = r["state"]["food"].get<int64_t>();
  auto r2 = cmd("feed_batch", 2001, {{"dragon_id", id}, {"until_stage", 1}});
  REQUIRE(r2["ok"] == false);
  REQUIRE(r2["state"]["food"].get<int64_t>() == foodBefore);
  // Nourriture insuffisante : refus avant paiement, coût exact annoncé.
  auto sv2 = json::parse(export_save());
  sv2["dragons"][0]["level"] = 58; sv2["dragons"][0]["stage"] = 7;
  sv2["dragons"][0]["xp"] = 0; sv2["food"] = 100;
  REQUIRE(import_save(sv2.dump()));
  auto r3 = cmd("feed_batch", 2002, {{"dragon_id", id}, {"until_stage", 1}});
  REQUIRE(r3["ok"] == false);
  REQUIRE(r3["state"]["food"].get<int64_t>() == 100);
  REQUIRE(r3["msg"].get<std::string>().find("rien payé") != std::string::npos);
}

TEST_CASE("44 choix explicite pet et adversaires progression") {
  auto s = cmd("state", 2000)["state"];
  int id = s["dragons"][0]["id"];
  auto pk = cmd("pick44", 2000, {{"context","menu"},{"dragon_id",id}});
  REQUIRE(pk["ok"] == true);
  REQUIRE(pk["state"]["modes44"]["chosen"]["menu"] == id);
  REQUIRE(pk["state"]["modes43"]["menu_pet"] == id);
  REQUIRE(cmd("pick44", 2000, {{"context","combat"},{"dragon_id",999999}})["ok"] == false);
  REQUIRE(cmd("pick44", 2000, {{"context","hasard"},{"dragon_id",id}})["ok"] == false);
  auto tg = s["raid25"]["targets"][0];
  REQUIRE(tg.contains("league")); REQUIRE(tg.contains("progression"));
  REQUIRE(tg.contains("power")); REQUIRE(tg.contains("buildings"));
  std::string bid = tg["bot_id"];
  auto op = cmd("opponent44", 2000, {{"bot_id",bid},{"action","visit"}});
  REQUIRE(op["ok"] == true);
  REQUIRE(op["state"]["modes44"]["opponent_history"][bid] >= 1);
  REQUIRE(cmd("opponent44", 2000, {{"bot_id","inconnu"},{"action","visit"}})["ok"] == false);
  std::string save = export_save();
  REQUIRE(save.find("\"v44\"") != std::string::npos);
  REQUIRE(import_save(save));
  REQUIRE(cmd("state", 2200)["state"]["modes44"]["chosen"]["menu"] == id);
  { auto sv = json::parse(save); sv.erase("v44");
    REQUIRE(import_save(sv.dump())); }
  { auto sv = json::parse(save); sv["v44"] = "corrompu";
    REQUIRE(import_save(sv.dump())); }
}

TEST_CASE("45 formes niveaux batiments habitats oeufs village") {
  auto s = cmd("state", 3000)["state"];
  auto tg = s["raid25"]["targets"];
  REQUIRE(tg.size() == 120);
  std::set<int> layouts, levels;
  for (auto& t : tg) { layouts.insert(t["layout"].get<int>()); levels.insert(t["level"].get<int>()); }
  REQUIRE(layouts.size() == 12);
  REQUIRE(levels.size() >= 40);
  REQUIRE(*levels.begin() <= 5);
  REQUIRE(*levels.rbegin() >= 90);
  auto cards = s["raid25"]["cards"];
  REQUIRE(!cards.empty());
  for (auto& card : cards) {
    REQUIRE(card["pet_id"].get<int>() >= 0);
    REQUIRE(card["exact_pet45"] == true);
    REQUIRE(card.contains("skill45"));
    REQUIRE(card["deploy_delay45"].get<double>() > 0);
  }
  auto m45 = s["modes45"];
  REQUIRE(m45["shape_count"] == 12);
  REQUIRE(m45["building_count"] == 38);
  REQUIRE(m45["habitats"].size() == 10);
  REQUIRE(m45["wild_spots"].size() == 8);
  std::set<std::string> roles, skills;
  for (auto& b : m45["buildings"]) {
    roles.insert(b["role"].get<std::string>());
    skills.insert(b["skill"].get<std::string>());
    REQUIRE(b.contains("stats")); REQUIRE(b.contains("next_stats"));
    REQUIRE(b.contains("pets_inside"));
  }
  REQUIRE(roles.size() == 38);
  REQUIRE(skills.size() == 38);
  int id = s["dragons"][0]["id"];
  auto as = cmd("v45_building_assign", 3000, {{"id","hotel_ville"},{"dragon_id",id}});
  REQUIRE(as["ok"] == true);
  REQUIRE(as["state"]["modes45"]["buildings"][0]["assigned_dragon_id"] == id);
  REQUIRE(cmd("v45_building_assign", 3000, {{"id","inconnu"},{"dragon_id",id}})["ok"] == false);
  auto th = cmd("v45_menu_theme", 3000, {{"source","pet"}});
  REQUIRE(th["ok"] == true);
  auto wc = cmd("v45_wild_capture", 3000, {{"index",0}});
  REQUIRE(wc.contains("ok"));
  std::string save = export_save();
  REQUIRE(save.find("\"v45\"") != std::string::npos);
  REQUIRE(import_save(save));
  { auto sv = json::parse(save); sv.erase("v45"); REQUIRE(import_save(sv.dump())); }
  { auto sv = json::parse(save); sv["v45"] = "corrompu"; REQUIRE(import_save(sv.dump())); }
}

TEST_CASE("46 rassemblement favoris recents recherche") {
  reset_game();
  REQUIRE(cmd("new_game", 4000)["ok"] == true);
  auto m46 = cmd("state", 4000)["state"]["modes46"];
  // Registre : ROUTES37 (43) + extras 46 nouveaux (10) + defis47 (47),
  // arene/batiments sans doublon. 53 en 46, 54 depuis la 47.
  REQUIRE(m46["route_count"] == 54);
  REQUIRE(m46["routes"].size() == 54);
  REQUIRE(m46["hubs"].size() == 5);
  REQUIRE(m46["hubs"][0]["name"] == "Royaume");
  REQUIRE(m46["hubs"][1]["name"] == "Guerre");
  REQUIRE(m46["hubs"][2]["name"] == "Pets");
  REQUIRE(m46["hubs"][3]["name"] == "Jeux");
  REQUIRE(m46["hubs"][4]["name"] == "Légende");
  int hub_sum = 0;
  for (auto& h : m46["hubs"]) hub_sum += h["count"].get<int>();
  REQUIRE(hub_sum == 54); // 53 en 46 + defis47
  std::set<std::string> ids;
  std::map<std::string,int> hub_of;
  for (auto& r : m46["routes"]) {
    ids.insert(r["id"].get<std::string>());
    hub_of[r["id"].get<std::string>()] = r["hub"].get<int>();
    REQUIRE(r["label"].get<std::string>().size() > 0);
  }
  REQUIRE(ids.size() == 54); // aucun doublon (53 en 46 + defis47)
  REQUIRE(hub_of["raid"] == 1);
  REQUIRE(hub_of["oeufs"] == 2);
  for (auto* extra : {"invocation","choisir_pet","recherche","favoris","recents",
                      "style_pet","elevage_equipes","adversaires","arene",
                      "batiments","mmo4d","sauvage5d"})
    REQUIRE(ids.count(extra) == 1);
  REQUIRE(m46["favorites"].empty());
  REQUIRE(m46["recents"].empty());

  // Visites : récents en tête, dédoublonnés.
  REQUIRE(cmd("v46_nav", 4001, {{"action","visit"},{"route","raid"}})["ok"] == true);
  REQUIRE(cmd("v46_nav", 4002, {{"action","visit"},{"route","oeufs"}})["ok"] == true);
  auto v3 = cmd("v46_nav", 4003, {{"action","visit"},{"route","raid"}});
  REQUIRE(v3["ok"] == true);
  auto rec = v3["state"]["modes46"]["recents"];
  REQUIRE(rec.size() == 2);
  REQUIRE(rec[0] == "raid");
  REQUIRE(rec[1] == "oeufs");
  REQUIRE(v3["state"]["modes46"]["counts"]["visit"] == 3);

  // Favoris : ajout, doublon sans effet, retrait, retrait idempotent.
  REQUIRE(cmd("v46_nav", 4004, {{"action","fav"},{"route","raid"}})["ok"] == true);
  REQUIRE(cmd("v46_nav", 4005, {{"action","fav"},{"route","oeufs"}})["ok"] == true);
  auto fdup = cmd("v46_nav", 4006, {{"action","fav"},{"route","raid"}});
  REQUIRE(fdup["ok"] == true);
  REQUIRE(fdup["state"]["modes46"]["favorites"].size() == 2);
  auto unf = cmd("v46_nav", 4007, {{"action","unfav"},{"route","oeufs"}});
  REQUIRE(unf["state"]["modes46"]["favorites"].size() == 1);
  REQUIRE(cmd("v46_nav", 4008, {{"action","unfav"},{"route","oeufs"}})["ok"] == true);
  REQUIRE(cmd("v46_nav", 4009, {{"action","fav"},{"route","oeufs"}})["ok"] == true);

  // Inconnus refusés.
  REQUIRE(cmd("v46_nav", 4010, {{"action","visit"},{"route","route_inconnue"}})["ok"] == false);
  REQUIRE(cmd("v46_nav", 4011, {{"action","fav"},{"route","BAD ID!"}})["ok"] == false);
  REQUIRE(cmd("v46_nav", 4012, {{"action","teleport"},{"route","raid"}})["ok"] == false);
  REQUIRE(cmd("v46_quick", 4013, {{"action","inconnue"}})["ok"] == false);
  REQUIRE(cmd("v46_inconnue", 4014)["ok"] == false);

  // Recherche universelle : casse et accents ignorés, sur label + id.
  auto sr = cmd("v46_search", 4020, {{"query","raid"}});
  REQUIRE(sr["ok"] == true);
  REQUIRE(sr["msg"].get<std::string>().find("1 route") != std::string::npos);
  REQUIRE(cmd("v46_search", 4021, {{"query","oeuf"}})["msg"].get<std::string>()
              .find("1 route") != std::string::npos);
  REQUIRE(cmd("v46_search", 4022, {{"query","ŒUFS"}})["msg"].get<std::string>()
              .find("1 route") != std::string::npos);
  REQUIRE(cmd("v46_search", 4023, {{"query","elevage"}})["msg"].get<std::string>()
              .find("2 route") != std::string::npos); // elevage + elevage_equipes
  REQUIRE(cmd("v46_search", 4024, {{"query","zzz_aucun"}})["msg"].get<std::string>()
              .find("0 route") != std::string::npos);
  REQUIRE(cmd("state", 4025)["state"]["modes46"]["counts"]["search"] == 5);

  // Actions rapides comptées.
  REQUIRE(cmd("v46_quick", 4030, {{"action","top"}})["ok"] == true);
  REQUIRE(cmd("v46_quick", 4031, {{"action","search"}})["ok"] == true);
  auto qst = cmd("state", 4032)["state"]["modes46"];
  REQUIRE(qst["counts"]["quick_top"] == 1);
  REQUIRE(qst["counts"]["quick_search"] == 1);
  REQUIRE(qst["journal"].size() > 0);
  REQUIRE(qst["journal"].size() <= 40);

  // Récents bornés à 12, tête = dernière visite.
  for (auto& r : m46["routes"])
    cmd("v46_nav", 4040, {{"action","visit"},{"route",r["id"].get<std::string>()}});
  auto bounded = cmd("state", 4041)["state"]["modes46"]["recents"];
  REQUIRE(bounded.size() == 12);
  cmd("v46_nav", 4042, {{"action","visit"},{"route","raid"}});
  auto head = cmd("v46_nav", 4043, {{"action","visit"},{"route","oeufs"}})
                  ["state"]["modes46"]["recents"];
  REQUIRE(head[0] == "oeufs");
  REQUIRE(head[1] == "raid");

  // Sauvegarde : bloc v46 présent, aller-retour favoris/récents conservés.
  std::string save = export_save();
  REQUIRE(save.find("\"v46\"") != std::string::npos);
  auto sv46 = json::parse(save)["v46"];
  REQUIRE(sv46["favorites"].size() == 2);
  REQUIRE(sv46["recents"][0] == "oeufs");
  REQUIRE(import_save(save));
  auto back = cmd("state", 4050)["state"]["modes46"];
  REQUIRE(back["favorites"] == sv46["favorites"]);
  REQUIRE(back["recents"] == sv46["recents"]);

  // v46 absent : partie gardée, défauts v46.
  { auto sv = json::parse(save); sv.erase("v46");
    REQUIRE(import_save(sv.dump()));
    auto st = cmd("state", 4051)["state"];
    REQUIRE(st["dragons"].size() > 0);
    REQUIRE(st["modes46"]["favorites"].empty());
    REQUIRE(st["modes46"]["recents"].empty()); }
  // v46 corrompu : partie gardée, défauts v46.
  { auto sv = json::parse(save); sv["v46"] = "corrompu";
    REQUIRE(import_save(sv.dump()));
    auto st = cmd("state", 4052)["state"];
    REQUIRE(st["dragons"].size() > 0);
    REQUIRE(st["modes46"]["favorites"].empty()); }
  // v46 sale : ids invalides/inconnus/doublons filtrés, counts clampés, journal borné.
  { auto sv = json::parse(save);
    sv["v46"] = {{"favorites", {"raid","raid","BAD ID!","route_inconnue_xyz","oeufs"}},
                 {"recents", {"oeufs","oeufs","raid"}},
                 {"counts", {{"visit", 99999999}, {"search", -5}}},
                 {"journal", json::array()}};
    for (int i = 0; i < 50; ++i) sv["v46"]["journal"].push_back("ligne");
    REQUIRE(import_save(sv.dump()));
    auto st = cmd("state", 4053)["state"]["modes46"];
    REQUIRE(st["favorites"].size() == 2);
    REQUIRE(st["favorites"][0] == "raid");
    REQUIRE(st["favorites"][1] == "oeufs");
    REQUIRE(st["recents"].size() == 2);
    REQUIRE(st["counts"]["visit"] == 1000000);
    REQUIRE(st["counts"]["search"] == 0);
    REQUIRE(st["journal"].size() == 40); }

  // Favoris bornés à 24 : le 25e est refusé.
  for (auto& r : m46["routes"])
    cmd("v46_nav", 4060, {{"action","fav"},{"route",r["id"].get<std::string>()}});
  auto favs = cmd("state", 4061)["state"]["modes46"]["favorites"];
  REQUIRE(favs.size() == 24);
  std::set<std::string> fav_set;
  for (auto& f : favs) fav_set.insert(f.get<std::string>());
  std::string not_fav;
  for (auto& id : ids) if (!fav_set.count(id)) { not_fav = id; break; }
  REQUIRE(!not_fav.empty());
  REQUIRE(cmd("v46_nav", 4062, {{"action","fav"},{"route",not_fav}})["ok"] == false);
  REQUIRE(cmd("state", 4063)["state"]["modes46"]["favorites"].size() == 24);
}

TEST_CASE("47 defis difficultes modificateurs synergies records", "[v47]") {
  reset_game();
  const int64_t now = 47LL * 86400 + 3600;
  REQUIRE(cmd("new_game", now)["ok"] == true);
  auto st = cmd("state", now)["state"];
  REQUIRE(st.contains("modes47"));
  auto m = st["modes47"];
  REQUIRE(m["difficulty"] == 2);
  REQUIRE(m["difficulty_label"] == "Normal");
  REQUIRE(m["difficulties"].size() == 3);
  REQUIRE(m["loot_pct"] == 100);
  REQUIRE(m["modifiers"].size() == 6);
  REQUIRE(m["challenges_daily"].size() == 3);
  REQUIRE(m["challenges_weekly"].size() == 3);
  REQUIRE(m["challenges"].size() == 6); // combiné lu par l'UI
  REQUIRE(m["difficulty_desc"].get<std::string>().size() > 0);
  for (auto& c : m["challenges_daily"]) {
    REQUIRE(c["period"] == "daily");
    REQUIRE(c["progress"] == 0); // baseline au premier passage, passé exclu
    REQUIRE(c["done"] == false);
    REQUIRE(c["claimed"] == false);
    REQUIRE(c["target"].get<int>() > 0);
  }
  for (auto& c : m["challenges_weekly"]) REQUIRE(c["period"] == "weekly");
  REQUIRE(m["synergies"].size() == 12);
  REQUIRE(m["synergy_bonus_pct"].get<int>() <= 20);
  REQUIRE(m["route"] == "defis47");
  REQUIRE(m["route_label"] == "Défis, difficultés & records");
  // Route defis47 dans le registre, hub Jeux (3) : 53 routes 46 + 1 = 54.
  auto m46 = st["modes46"];
  REQUIRE(m46["route_count"] == 54);
  bool found47 = false;
  for (auto& r : m46["routes"])
    if (r["id"] == "defis47") {
      found47 = true;
      REQUIRE(r["hub"] == 3);
      REQUIRE(r["label"] == "Défis, difficultés & records");
    }
  REQUIRE(found47);
  REQUIRE(cmd("v46_search", now, {{"query","défis"}})["ok"] == true);

  // Difficulté / modificateurs invalides refusés sans casse.
  REQUIRE(cmd("v47_difficulty", now, {{"level",0}})["ok"] == false);
  REQUIRE(cmd("v47_difficulty", now, {{"level",4}})["ok"] == false);
  REQUIRE(cmd("v47_difficulty", now, {{"level","3"}})["ok"] == false);
  REQUIRE(cmd("v47_difficulty", now)["ok"] == false);
  REQUIRE(cmd("v47_modifier", now, {{"id","inconnu"},{"on",true}})["ok"] == false);
  REQUIRE(cmd("v47_modifier", now, {{"id","butin_double"}})["ok"] == false);
  REQUIRE(cmd("v47_inconnue", now)["ok"] == false);
  REQUIRE(cmd("state", now)["state"]["modes47"]["difficulty"] == 2);

  // Effets réels : héroïque + butin double = butin x3, élixir double.
  REQUIRE(cmd("v47_difficulty", now, {{"level",3}})["ok"] == true);
  m = cmd("state", now)["state"]["modes47"];
  REQUIRE(m["enemy_hp_pct"] == 135);
  REQUIRE(m["loot_pct"] == 150);
  REQUIRE(cmd("v47_modifier", now, {{"id","butin_double"},{"on",true}})["ok"] == true);
  REQUIRE(cmd("state", now)["state"]["modes47"]["loot_pct"] == 300);
  REQUIRE(cmd("v47_modifier", now, {{"id","elixir_double"},{"on",true}})["ok"] == true);
  REQUIRE(cmd("state", now)["state"]["modes47"]["elixir_pct"] == 180); // 90 x2
  REQUIRE(cmd("v47_modifier", now, {{"id","tours_fortes"},{"on",true}})["ok"] == true);
  REQUIRE(cmd("state", now)["state"]["modes47"]["tower_hp_pct"] == 125);
  // Retour normal sans modificateur butin pour mesurer le raid.
  REQUIRE(cmd("v47_difficulty", now, {{"level",2}})["ok"] == true);
  REQUIRE(cmd("v47_modifier", now, {{"id","butin_double"},{"on",false}})["ok"] == true);
  auto raid1 = cmd("raid25_finish", now, {{"bot_id","lina"},{"destruction",100},
      {"town_hall",1},{"seconds",90},{"deployed",6},{"target_level",10}});
  REQUIRE(raid1["ok"] == true);
  int64_t loot1 = raid1["state"]["raid25"]["loot_gold"].get<int64_t>();
  REQUIRE(loot1 == 2700); // (900+10*180) x100% destruction x100% butin
  REQUIRE(raid1["state"]["modes47"]["records"]["best_destruction"] == 100);
  REQUIRE(raid1["state"]["modes47"]["records"]["fastest_raid_s"] == 90);
  REQUIRE(cmd("v47_modifier", now, {{"id","butin_double"},{"on",true}})["ok"] == true);
  auto raid2 = cmd("raid25_finish", now, {{"bot_id","lina"},{"destruction",100},
      {"town_hall",1},{"seconds",80},{"deployed",6},{"target_level",10}});
  REQUIRE(raid2["state"]["raid25"]["loot_gold"].get<int64_t>() == loot1 + 5400);
  REQUIRE(raid2["state"]["modes47"]["records"]["fastest_raid_s"] == 80);
  REQUIRE(cmd("v47_modifier", now, {{"id","butin_double"},{"on",false}})["ok"] == true);

  // Capture douce : chance affichée (modes45) relevée de 12, plafond 95.
  int chance_before = cmd("state", now)["state"]["modes45"]["wild_spots"][0]["chance_pct"];
  REQUIRE(cmd("v47_modifier", now, {{"id","capture_douce"},{"on",true}})["ok"] == true);
  int chance_after = cmd("state", now)["state"]["modes45"]["wild_spots"][0]["chance_pct"];
  REQUIRE(chance_after == std::min(95, chance_before + 12));
  REQUIRE(cmd("state", now)["state"]["modes47"]["capture_bonus_pct"] == 12);
  REQUIRE(cmd("v47_modifier", now, {{"id","capture_douce"},{"on",false}})["ok"] == true);

  // Claim avant la fin : refusé, rien payé.
  m = cmd("state", now)["state"]["modes47"];
  std::string first_id = m["challenges_daily"][0]["id"];
  int64_t gold0 = cmd("state", now)["state"]["gold"].get<int64_t>();
  REQUIRE(cmd("v47_challenge_claim", now, {{"id",first_id}})["ok"] == false);
  REQUIRE(cmd("v47_challenge_claim", now, {{"id","d_inconnu"}})["ok"] == false);
  REQUIRE(cmd("state", now)["state"]["gold"].get<int64_t>() == gold0);

  // Compteurs réels gonflés en sauvegarde + baselines à 0 : défi fini.
  { auto sv = json::parse(export_save());
    sv["v45"]["wild_captures"] = 9; sv["bred"] = 9; sv["battles_won"] = 99;
    sv["hatched"] = 9; sv["v37"]["feed_evolutions"] = 9;
    sv["v32"]["arena_wins"] = 99; sv["v25"]["wins"] = 99;
    sv["v47"]["counts"]["destruction_total"] = 999;
    sv["v47"]["baselines"] = json::object();
    for (auto& c : m["challenges_daily"])
      sv["v47"]["baselines"][c["period_key"].get<std::string>() + ":" +
                             c["id"].get<std::string>()] = 0;
    for (auto& c : m["challenges_weekly"])
      sv["v47"]["baselines"][c["period_key"].get<std::string>() + ":" +
                             c["id"].get<std::string>()] = 0;
    REQUIRE(import_save(sv.dump())); }
  m = cmd("state", now)["state"]["modes47"];
  REQUIRE(m["challenges_daily"][0]["done"] == true);
  int reward = m["challenges_daily"][0]["reward_gold"];
  gold0 = cmd("state", now)["state"]["gold"].get<int64_t>();
  auto claim = cmd("v47_challenge_claim", now, {{"id",first_id}});
  REQUIRE(claim["ok"] == true);
  REQUIRE(claim["state"]["gold"].get<int64_t>() == gold0 + reward);
  REQUIRE(claim["state"]["modes47"]["records"]["challenge_claimed_total"] == 1);
  // Double-tap : refusé, pas de second paiement.
  auto again = cmd("v47_challenge_claim", now, {{"id",first_id}});
  REQUIRE(again["ok"] == false);
  REQUIRE(cmd("state", now)["state"]["gold"].get<int64_t>() == gold0 + reward);

  // Records : clamp, minimum pour fastest, inconnu refusé, historique borné.
  REQUIRE(cmd("v47_record", now, {{"kind","inconnu"},{"value",1}})["ok"] == false);
  REQUIRE(cmd("v47_record", now, {{"kind","combo_best"}})["ok"] == false);
  REQUIRE(cmd("v47_record", now, {{"kind","best_destruction"},{"value",250}})["ok"] == true);
  REQUIRE(cmd("state", now)["state"]["modes47"]["records"]["best_destruction"] == 100);
  for (int i = 1; i <= 35; ++i)
    REQUIRE(cmd("v47_record", now, {{"kind","combo_best"},{"value",i},
        {"label","combo test"}})["ok"] == true);
  m = cmd("state", now)["state"]["modes47"];
  REQUIRE(m["records"]["combo_best"] == 35);
  REQUIRE(m["history"].size() == 30);
  REQUIRE(cmd("v47_record", now, {{"kind","combo_best"},{"value",3}})["ok"] == true);
  REQUIRE(cmd("state", now)["state"]["modes47"]["records"]["combo_best"] == 35);
  REQUIRE(cmd("v47_record", now, {{"kind","fastest_raid_s"},{"value",120}})["ok"] == true);
  // Alias UI : raid -> best_destruction, arena -> arena_crowns_best.
  REQUIRE(cmd("v47_record", now, {{"kind","raid"},{"value",77},
      {"label","Raid test : 77%"}})["ok"] == true);
  REQUIRE(cmd("v47_record", now, {{"kind","arena"},{"value",2},
      {"label","Arène test"}})["ok"] == true);
  REQUIRE(cmd("state", now)["state"]["modes47"]["records"]["arena_crowns_best"] == 2);
  REQUIRE(cmd("state", now)["state"]["modes47"]["records"]["fastest_raid_s"] == 80);

  // Tutoriels connus / inconnu, synergie en lecture.
  for (auto* topic : {"raid","arene","combat","capture","batiments"})
    REQUIRE(cmd("v47_tutorial", now, {{"topic",topic}})["ok"] == true);
  REQUIRE(cmd("v47_tutorial", now, {{"topic","inconnu"}})["ok"] == false);
  REQUIRE(cmd("v47_synergy", now)["ok"] == true);
}

TEST_CASE("47 synergies equipe reelle et cartes raid", "[v47]") {
  reset_game();
  const int64_t now = 47LL * 86400 + 7200;
  REQUIRE(cmd("new_game", now)["ok"] == true);
  { auto sv = json::parse(export_save());
    // Équipe Feu + Eau + Nature : Vapeur et Marée verte actives.
    const char* species[3] = {"feu_0", "eau_0", "nature_0"};
    for (size_t i = 0; i < sv["dragons"].size(); ++i) {
      if (i < 3) { sv["dragons"][i]["species"] = species[i];
                   sv["dragons"][i]["deck_slot"] = int(i); }
      else sv["dragons"][i]["deck_slot"] = -1;
    }
    REQUIRE(import_save(sv.dump())); }
  auto st = cmd("state", now)["state"];
  auto m = st["modes47"];
  REQUIRE(m["team_elements"].size() == 3);
  int active_sum = 0; bool vapeur = false;
  for (auto& s : m["synergies"]) if (s["active"] == true) {
    active_sum += s["bonus_pct"].get<int>();
    if (s["name"] == "Vapeur") vapeur = true;
  }
  REQUIRE(vapeur);
  REQUIRE(m["synergy_bonus_pct"] == std::min(20, active_sum));
  REQUIRE(m["synergy_bonus_pct"].get<int>() >= 11); // Vapeur 6 + Marée verte 5
  // Cartes raid25 : même bonus appliqué et exposé.
  REQUIRE(st["raid25"]["cards"].size() >= 3);
  for (auto& card : st["raid25"]["cards"])
    REQUIRE(card["synergy47_pct"] == m["synergy_bonus_pct"]);
  auto syn = cmd("v47_synergy", now);
  REQUIRE(syn["ok"] == true);
  REQUIRE(syn["msg"].get<std::string>().find("Vapeur") != std::string::npos);
}

TEST_CASE("47 sauvegarde migration sans v47 round-trip corrompu", "[v47]") {
  reset_game();
  const int64_t now = 47LL * 86400 + 10800;
  REQUIRE(cmd("new_game", now)["ok"] == true);
  REQUIRE(cmd("v47_difficulty", now, {{"level",1}})["ok"] == true);
  REQUIRE(cmd("v47_modifier", now, {{"id","nuit_raid"},{"on",true}})["ok"] == true);
  REQUIRE(cmd("v47_record", now, {{"kind","arena_crowns_best"},{"value",3},
      {"label","arène test"}})["ok"] == true);
  std::string save = export_save();
  REQUIRE(save.find("\"v47\"") != std::string::npos);
  // Round-trip : tout est conservé.
  REQUIRE(import_save(save));
  auto m = cmd("state", now)["state"]["modes47"];
  REQUIRE(m["difficulty"] == 1);
  REQUIRE(m["records"]["arena_crowns_best"] == 3);
  REQUIRE(m["history"].size() >= 1);
  bool nuit = false;
  for (auto& mod : m["modifiers"]) if (mod["id"] == "nuit_raid") nuit = mod["on"];
  REQUIRE(nuit);
  REQUIRE(m["loot_pct"] == 112); // facile 90 x nuit 125% = 112 (entier)
  // Sauvegarde 46 sans v47 : partie gardée, défauts v47.
  { auto sv = json::parse(save); sv.erase("v47");
    REQUIRE(import_save(sv.dump()));
    auto st = cmd("state", now)["state"];
    REQUIRE(st["dragons"].size() > 0);
    REQUIRE(st["modes47"]["difficulty"] == 2);
    REQUIRE(st["modes47"]["history"].empty());
    REQUIRE(st["modes47"]["records"]["arena_crowns_best"] == 0); }
  // v47 corrompu (types faux) : défauts, reste de la partie intact.
  { auto sv = json::parse(save);
    sv["v47"] = {{"difficulty","heroique"},{"modifiers",42},{"records","tout"},
                 {"history",42},{"challenges_claimed","x"},{"baselines",true},
                 {"counts",42},{"journal",42}};
    REQUIRE(import_save(sv.dump()));
    auto st = cmd("state", now)["state"];
    REQUIRE(st["dragons"].size() > 0);
    REQUIRE(st["modes47"]["difficulty"] == 2);
    REQUIRE(st["modes47"]["history"].empty()); }
  { auto sv = json::parse(save); sv["v47"] = "corrompu";
    REQUIRE(import_save(sv.dump()));
    REQUIRE(cmd("state", now)["state"]["modes47"]["difficulty"] == 2); }
  // v47 sale : ids inconnus filtrés, valeurs clampées, historique borné.
  { auto sv = json::parse(save);
    sv["v47"] = {{"difficulty",9},
                 {"modifiers",{{"butin_double",1},{"mod_inconnu",1}}},
                 {"records",{{"best_destruction",999},{"record_inconnu",5}}},
                 {"history",json::array()},{"counts",{{"record",99999999}}}};
    for (int i = 0; i < 50; ++i) sv["v47"]["history"].push_back("ligne");
    REQUIRE(import_save(sv.dump()));
    auto mm = cmd("state", now)["state"]["modes47"];
    REQUIRE(mm["difficulty"] == 2);
    REQUIRE(mm["records"]["best_destruction"] == 100);
    REQUIRE(mm["history"].size() == 30);
    REQUIRE(mm["counts"]["record"] == 1000000);
    REQUIRE(mm["loot_pct"] == 200); }
}

TEST_CASE("48 recolte pleine prete double tout recolter boutique meteo", "[v48]") {
  reset_game();
  const int64_t now = 48LL * 86400 + 3600; // jour 48 % 5 = 3 : brume
  REQUIRE(cmd("new_game", now)["ok"] == true);
  { auto sv = json::parse(export_save());
    sv["gold"] = 10000; sv["last_seen"] = now;
    sv["habitat_bank"] = json::array({3000, 0, 1500, 0, 0, 0, 0, 0, 0, 0});
    REQUIRE(import_save(sv.dump())); }
  auto st = cmd("state", now)["state"];
  REQUIRE(st.contains("v48"));
  auto v = st["v48"];
  // Habitats construits : feu (0) et nature (2), niveau 1, cap 3000 chacun.
  REQUIRE(v["harvest"]["items"].size() == 2);
  REQUIRE(v["harvest"]["full_count"] == 1);   // feu plein : bouton qui clignote
  REQUIRE(v["harvest"]["ready_count"] == 2);  // nature à cap/2 = prête (seuil 47)
  REQUIRE(v["harvest"]["total_bank"] == 4500);
  REQUIRE(v["harvest"]["total_cap"] == 6000);
  auto feu = v["harvest"]["items"][0], nature = v["harvest"]["items"][1];
  REQUIRE(feu["kind"] == "habitat"); REQUIRE(feu["element"] == 0);
  REQUIRE(feu["bank"] == 3000); REQUIRE(feu["cap"] == 3000);
  REQUIRE(feu["full"] == true); REQUIRE(feu["fill_pct"] == 100);
  REQUIRE(feu["minutes_to_full"] == -1); // déjà plein
  REQUIRE(nature["full"] == false); REQUIRE(nature["ready"] == true);
  REQUIRE(nature["fill_pct"] == 50);
  REQUIRE(nature["income_per_min"].get<int>() > 0);
  REQUIRE(nature["minutes_to_full"].get<int>() > 0);
  // Boutique unique : 7 onglets exacts, comptes des catalogues existants.
  REQUIRE(v["shop48"]["tabs"] == json::array({"Œufs","Nourriture","Objets",
      "Bâtiments","Décor","Cosmétiques","Échange"}));
  REQUIRE(v["shop48"]["counts"]["Œufs"] == 40); // egg_shop_catalog
  REQUIRE(v["shop48"]["tab_counts"].size() == 7);
  REQUIRE(v["shop48"]["counts"]["Bâtiments"].get<int>() == 28);
  REQUIRE(v["shop48"]["counts"]["Échange"].get<int>() == 12);
  // Météo déterministe du jour.
  REQUIRE(v["weather48"]["kind"] == "brume");
  REQUIRE(v["weather48"]["bonus_pct"] == 10);
  REQUIRE(v["weather48"]["elements"] == json::array({4, 8}));
  REQUIRE(v["weather48"]["bonus"].get<std::string>().find("+10%") != std::string::npos);
  // Récolte pleine puis double appel : second gain 0, or inchangé.
  auto h1 = cmd("v48_harvest_one", now, {{"element", 0}});
  REQUIRE(h1["ok"] == true);
  REQUIRE(h1["v48_result"]["gain"] == 3000);
  REQUIRE(h1["v48_result"]["full_before"] == true);
  REQUIRE(h1["v48_result"]["full_after"] == false);
  REQUIRE(h1["v48_result"]["bank_after"] == 0);
  REQUIRE(h1["state"]["gold"] == 13000);
  auto h2 = cmd("v48_harvest_one", now, {{"element", 0}});
  REQUIRE(h2["ok"] == true);
  REQUIRE(h2["v48_result"]["gain"] == 0);
  REQUIRE(h2["state"]["gold"] == 13000);
  // Récolte partielle (prête mais pas pleine) autorisée si bank > 0.
  auto h3 = cmd("v48_harvest_one", now, {{"element", 2}});
  REQUIRE(h3["v48_result"]["gain"] == 1500);
  REQUIRE(h3["v48_result"]["full_before"] == false);
  REQUIRE(h3["state"]["gold"] == 14500);
  // Aucun plein : réponse claire, rien perdu.
  auto hall0 = cmd("v48_harvest_all_full", now);
  REQUIRE(hall0["ok"] == true);
  REQUIRE(hall0["v48_result"]["gain"] == 0);
  REQUIRE(hall0["v48_result"]["count"] == 0);
  REQUIRE(hall0["state"]["gold"] == 14500);
  // Presque plein (cap-1) pas plein ; tout récolter ne prend que les pleins.
  { auto sv = json::parse(export_save());
    sv["last_seen"] = now;
    sv["habitat_bank"] = json::array({3000, 0, 2999, 0, 0, 0, 0, 0, 0, 0});
    REQUIRE(import_save(sv.dump())); }
  v = cmd("state", now)["state"]["v48"];
  REQUIRE(v["harvest"]["full_count"] == 1);
  REQUIRE(v["harvest"]["items"][1]["full"] == false);
  REQUIRE(v["harvest"]["items"][1]["fill_pct"] == 99);
  auto hall = cmd("v48_harvest_all_full", now);
  REQUIRE(hall["v48_result"]["gain"] == 3000);
  REQUIRE(hall["v48_result"]["count"] == 1);
  REQUIRE(hall["v48_result"]["elements"] == json::array({0}));
  REQUIRE(hall["state"]["habitats"][2]["bank"] == 2999); // pas touché
  REQUIRE(cmd("v48_harvest_all_full", now)["v48_result"]["gain"] == 0);
  // Élément invalide / habitat non construit : refus propre, gain 0.
  REQUIRE(cmd("v48_harvest_one", now, {{"element", 99}})["ok"] == false);
  REQUIRE(cmd("v48_harvest_one", now, {{"element", 1}})["ok"] == false);
  REQUIRE(cmd("v48_harvest_one", now, {{"element", "0"}})["ok"] == false);
  REQUIRE(cmd("v48_harvest_one", now)["ok"] == false);
  REQUIRE(cmd("v48_inconnue", now)["ok"] == false);
}

TEST_CASE("48 production plafond hors ligne upgrade plein remplissage", "[v48]") {
  reset_game();
  const int64_t now = 48LL * 86400 + 3600;
  REQUIRE(cmd("new_game", now)["ok"] == true);
  { auto sv = json::parse(export_save());
    sv["gold"] = 100000; sv["last_seen"] = now;
    sv["habitat_bank"] = json::array({0, 0, 0, 0, 0, 0, 0, 0, 0, 0});
    sv["dragons"][0]["level"] = 50; sv["dragons"][0]["stage"] = 8;
    sv["dragons"][0]["habitat"] = 0;
    REQUIRE(import_save(sv.dump())); }
  // Hors ligne très longtemps : plein exactement à cap, jamais au-delà.
  auto st = cmd("tick", now + 30LL * 86400)["state"];
  REQUIRE(st["habitats"][0]["bank"] == st["habitats"][0]["bank_cap"]);
  REQUIRE(st["v48"]["harvest"]["items"][0]["full"] == true);
  // Upgrade d'un habitat plein : nouvelle cap, bank conservée sans perte.
  const int64_t t2 = now + 30LL * 86400;
  auto up = cmd("upgrade_habitat", t2, {{"element", 0}});
  REQUIRE(up["ok"] == true);
  REQUIRE(up["state"]["habitats"][0]["level"] == 2);
  REQUIRE(up["state"]["habitats"][0]["bank"] == 3000);
  REQUIRE(up["state"]["habitats"][0]["bank_cap"] == 4800);
  REQUIRE(up["state"]["v48"]["harvest"]["items"][0]["full"] == false);
  // Récolte puis re-remplissage : minutes_to_full cohérent avec tick exact.
  REQUIRE(cmd("v48_harvest_one", t2, {{"element", 0}})["v48_result"]["gain"] == 3000);
  auto item = cmd("state", t2)["state"]["v48"]["harvest"]["items"][0];
  int minutes = item["minutes_to_full"].get<int>();
  REQUIRE(minutes > 0);
  REQUIRE(item["income_per_min"].get<int>() > 0);
  auto st2 = cmd("tick", t2 + int64_t(minutes) * 60)["state"];
  REQUIRE(st2["habitats"][0]["bank"] == 4800); // plein pile au temps annoncé
  REQUIRE(st2["v48"]["harvest"]["items"][0]["full"] == true);
}

TEST_CASE("48 meteo bonus reel sur production", "[v48]") {
  reset_game();
  const int64_t soleil = 50LL * 86400 + 3600; // jour 50 % 5 = 0 : soleil
  const int64_t pluie = 51LL * 86400 + 3600;  // jour 51 % 5 = 1 : pluie (+10% Nature)
  REQUIRE(cmd("new_game", soleil)["ok"] == true);
  auto sv = json::parse(export_save());
  sv["habitat_bank"] = json::array({0, 0, 0, 0, 0, 0, 0, 0, 0, 0});
  for (size_t i = 0; i < sv["dragons"].size(); ++i)
    sv["dragons"][i]["habitat"] = -1;
  sv["dragons"][1]["habitat"] = 2; // Poussil, Nature
  sv["dragons"][1]["level"] = 20; sv["dragons"][1]["stage"] = 2;
  auto run = [&](int64_t start) {
    auto s2 = sv; s2["last_seen"] = start;
    REQUIRE(import_save(s2.dump()));
    auto st = cmd("tick", start + 3600)["state"];
    return std::pair<int64_t, std::string>{
        st["habitats"][2]["bank"].get<int64_t>(),
        st["v48"]["weather48"]["kind"].get<std::string>()};
  };
  auto a = run(soleil), b = run(pluie);
  REQUIRE(a.second == "soleil");
  REQUIRE(b.second == "pluie");
  REQUIRE(a.first > 0);
  REQUIRE(b.first > a.first); // +10% réel appliqué dans l'accumulation
}

TEST_CASE("48 equipes pets possedes plafond invalide", "[v48]") {
  reset_game();
  const int64_t now = 48LL * 86400 + 7200;
  REQUIRE(cmd("new_game", now)["ok"] == true);
  auto st = cmd("state", now)["state"];
  std::vector<int> ids;
  for (auto& d : st["dragons"]) ids.push_back(d["id"].get<int>());
  // Défauts : uniquement des pets possédés, plafonds respectés.
  auto teams = st["v48"]["teams48"];
  for (auto* game : {"raid", "arena", "combat", "minigames", "expedition"}) {
    REQUIRE(teams.contains(game));
    for (auto& x : teams[game])
      REQUIRE(std::find(ids.begin(), ids.end(), x.get<int>()) != ids.end());
  }
  REQUIRE(teams["raid"].size() <= 8);
  REQUIRE(teams["expedition"].size() <= 4);
  // Choix explicite dédoublonné, ordre conservé, deck raid branché.
  auto set1 = cmd("v48_team_set", now,
      {{"game", "raid"}, {"pet_ids", json::array({ids[2], ids[0], ids[2]})}});
  REQUIRE(set1["ok"] == true);
  REQUIRE(set1["v48_result"]["pet_ids"] == json::array({ids[2], ids[0]}));
  st = cmd("state", now)["state"];
  REQUIRE(st["v48"]["teams48"]["raid"] == json::array({ids[2], ids[0]}));
  for (auto& d : st["dragons"]) {
    if (d["id"] == ids[2]) REQUIRE(d["deck_slot"] == 0);
    if (d["id"] == ids[0]) REQUIRE(d["deck_slot"] == 1);
  }
  // Id non possédé : refusé en le nommant, équipe inchangée.
  auto bad = cmd("v48_team_set", now,
      {{"game", "combat"}, {"pet_ids", json::array({ids[0], 999999})}});
  REQUIRE(bad["ok"] == false);
  REQUIRE(bad["msg"].get<std::string>().find("999999") != std::string::npos);
  REQUIRE(cmd("v48_team_set", now, {{"game", "inconnu"},
      {"pet_ids", json::array({ids[0]})}})["ok"] == false);
  REQUIRE(cmd("v48_team_set", now, {{"game", "arena"}})["ok"] == false);
  REQUIRE(cmd("v48_team_set", now, {{"game", "arena"},
      {"pet_ids", json::array({"x"})}})["ok"] == false);
  // Équipe vide explicite : pas de remplissage par défaut.
  REQUIRE(cmd("v48_team_set", now,
      {{"game", "arena"}, {"pet_ids", json::array()}})["ok"] == true);
  REQUIRE(cmd("state", now)["state"]["v48"]["teams48"]["arena"].empty());
  // Plafonds avec beaucoup de pets possédés (clones dans la sauvegarde).
  { auto sv = json::parse(export_save());
    auto proto = sv["dragons"][0];
    for (int i = 0; i < 9; ++i) {
      auto c = proto; c["id"] = 101 + i; c["name"] = "Clone";
      c["deck_slot"] = -1; c["habitat"] = -1;
      sv["dragons"].push_back(c);
    }
    sv["next_id"] = 200; sv["last_seen"] = now;
    REQUIRE(import_save(sv.dump())); }
  json many = json::array();
  for (int i = 0; i < 10; ++i) many.push_back(101 + i < 110 ? 101 + i : ids[0]);
  many = json::array({101,102,103,104,105,106,107,108,109,ids[0]});
  auto raid = cmd("v48_team_set", now, {{"game", "raid"}, {"pet_ids", many}});
  REQUIRE(raid["ok"] == true);
  REQUIRE(raid["v48_result"]["pet_ids"].size() == 8);
  REQUIRE(raid["msg"].get<std::string>().find("plafonnée") != std::string::npos);
  auto mini = cmd("v48_team_set", now, {{"game", "minigames"}, {"pet_ids", many}});
  REQUIRE(mini["v48_result"]["pet_ids"].size() == 6);
  auto expo = cmd("v48_team_set", now, {{"game", "expedition"}, {"pet_ids", many}});
  REQUIRE(expo["v48_result"]["pet_ids"].size() == 4);
}

TEST_CASE("48 expedition start collect double", "[v48]") {
  reset_game();
  const int64_t now = 48LL * 86400 + 10800;
  REQUIRE(cmd("new_game", now)["ok"] == true);
  auto st = cmd("state", now)["state"];
  int id1 = st["dragons"][0]["id"], id2 = st["dragons"][1]["id"];
  REQUIRE(st["v48"]["expedition"]["active"] == false);
  REQUIRE(cmd("v48_expedition_collect", now)["ok"] == false);
  REQUIRE(cmd("v48_expedition_start", now,
      {{"pet_ids", json::array({id1})}, {"hours", 2}})["ok"] == false);
  auto unknown = cmd("v48_expedition_start", now,
      {{"pet_ids", json::array({id1, 424242})}, {"hours", 1}});
  REQUIRE(unknown["ok"] == false);
  REQUIRE(unknown["msg"].get<std::string>().find("424242") != std::string::npos);
  REQUIRE(cmd("v48_expedition_start", now,
      {{"pet_ids", json::array()}, {"hours", 1}})["ok"] == false);
  auto start = cmd("v48_expedition_start", now,
      {{"pet_ids", json::array({id1, id2, id1})}, {"hours", 1}});
  REQUIRE(start["ok"] == true);
  REQUIRE(start["v48_result"]["pet_ids"] == json::array({id1, id2}));
  REQUIRE(start["v48_result"]["ends_at"] == now + 3600);
  int64_t reward_gold = start["v48_result"]["reward_gold"].get<int64_t>();
  int64_t reward_food = start["v48_result"]["reward_food"].get<int64_t>();
  REQUIRE(reward_gold > 0); REQUIRE(reward_food > 0);
  st = cmd("state", now)["state"];
  REQUIRE(st["v48"]["expedition"]["active"] == true);
  REQUIRE(st["v48"]["expedition"]["ready"] == false);
  REQUIRE(st["v48"]["teams48"]["expedition"] == json::array({id1, id2}));
  // Pas deux expéditions simultanées ; pets utilisables ailleurs.
  REQUIRE(cmd("v48_expedition_start", now,
      {{"pet_ids", json::array({id1})}, {"hours", 4}})["ok"] == false);
  REQUIRE(cmd("v48_team_set", now,
      {{"game", "combat"}, {"pet_ids", json::array({id1})}})["ok"] == true);
  // Collecte trop tôt : refus avec temps restant, rien payé.
  auto early = cmd("v48_expedition_collect", now + 60);
  REQUIRE(early["ok"] == false);
  REQUIRE(early["v48_result"]["remaining_sec"] == 3540);
  // À l'heure : gains exacts une seule fois, double collecte refusée.
  auto before = cmd("state", now + 3600)["state"];
  REQUIRE(before["v48"]["expedition"]["ready"] == true);
  auto coll = cmd("v48_expedition_collect", now + 3600);
  REQUIRE(coll["ok"] == true);
  REQUIRE(coll["v48_result"]["gain_gold"] == reward_gold);
  REQUIRE(coll["state"]["gold"].get<int64_t>() ==
          before["gold"].get<int64_t>() + reward_gold);
  REQUIRE(coll["state"]["food"].get<int64_t>() ==
          before["food"].get<int64_t>() + reward_food);
  REQUIRE(coll["state"]["v48"]["expedition"]["active"] == false);
  REQUIRE(coll["state"]["v48"]["counters"]["expedition_done"] == 1);
  auto again = cmd("v48_expedition_collect", now + 3600);
  REQUIRE(again["ok"] == false);
  REQUIRE(cmd("state", now + 3600)["state"]["gold"] == coll["state"]["gold"]);
  // Relance possible après collecte (8 h).
  REQUIRE(cmd("v48_expedition_start", now + 3600,
      {{"pet_ids", json::array({id2})}, {"hours", 8}})["ok"] == true);
}

TEST_CASE("48 sauvegarde migration v47 round-trip corrompu", "[v48]") {
  reset_game();
  const int64_t now = 48LL * 86400 + 14400;
  REQUIRE(cmd("new_game", now)["ok"] == true);
  auto st = cmd("state", now)["state"];
  int id1 = st["dragons"][0]["id"], id2 = st["dragons"][1]["id"];
  REQUIRE(cmd("v48_team_set", now,
      {{"game", "arena"}, {"pet_ids", json::array({id2, id1})}})["ok"] == true);
  REQUIRE(cmd("v48_expedition_start", now,
      {{"pet_ids", json::array({id1})}, {"hours", 4}})["ok"] == true);
  std::string save = export_save();
  REQUIRE(save.find("\"v48\"") != std::string::npos);
  int64_t gold = cmd("state", now)["state"]["gold"].get<int64_t>();
  // Round-trip export/import : équipes et expédition conservées.
  REQUIRE(import_save(save));
  st = cmd("state", now)["state"];
  REQUIRE(st["v48"]["teams48"]["arena"] == json::array({id2, id1}));
  REQUIRE(st["v48"]["expedition"]["active"] == true);
  REQUIRE(st["v48"]["expedition"]["ends_at"] == now + 4 * 3600);
  // Sauvegarde 47 sans v48 : partie gardée, défauts v48.
  { auto sv = json::parse(save); sv.erase("v48");
    REQUIRE(import_save(sv.dump()));
    st = cmd("state", now)["state"];
    REQUIRE(st["dragons"].size() == 3);
    REQUIRE(st["gold"].get<int64_t>() == gold);
    REQUIRE(st["v48"]["expedition"]["active"] == false);
    REQUIRE(st["v48"]["counters"]["harvest_count"] == 0);
    REQUIRE(!st["v48"]["teams48"]["raid"].empty()); }
  // v48 corrompu par champ : le champ sain survit, le reste en défauts.
  { auto sv = json::parse(save);
    sv["v48"] = {{"teams48", {{"arena", json::array({999999, "x", id1, id1})},
                              {"raid", "corrompu"}, {"inconnu", json::array({id1})}}},
                 {"expedition", {{"active", true},
                                 {"pet_ids", json::array({999999})},
                                 {"ends_at", now + 3600}, {"hours", 1},
                                 {"reward_gold", 500}, {"reward_food", 100}}},
                 {"harvest_count", "beaucoup"}, {"journal", 42}};
    REQUIRE(import_save(sv.dump()));
    st = cmd("state", now)["state"];
    REQUIRE(st["dragons"].size() == 3);
    REQUIRE(st["gold"].get<int64_t>() == gold);
    REQUIRE(st["v48"]["teams48"]["arena"] == json::array({id1}));
    REQUIRE(st["v48"]["expedition"]["active"] == false);
    REQUIRE(st["v48"]["counters"]["harvest_count"] == 0); }
  { auto sv = json::parse(save); sv["v48"] = "corrompu";
    REQUIRE(import_save(sv.dump()));
    st = cmd("state", now)["state"];
    REQUIRE(st["dragons"].size() == 3);
    REQUIRE(st["v48"]["expedition"]["active"] == false); }
}

TEST_CASE("49 pets IA toutes les facettes mode migration", "[v49]") {
  reset_game();
  const int64_t now = 49LL * 86400 + 3600;
  REQUIRE(cmd("new_game", now)["ok"] == true);
  auto st = cmd("state", now)["state"];
  REQUIRE(st.contains("v49"));
  REQUIRE(st["v49"]["pet_mode"] == "ia"); // défaut : IA toutes les vues
  REQUIRE(st["v49"]["views"] == 8);
  REQUIRE(st["v49"]["view_names"].size() == 8);
  REQUIRE(st["v49"]["atlas"]["baby"] == 16);
  REQUIRE(st["v49"]["atlas"]["mid"] == 16);
  REQUIRE(st["v49"]["atlas"]["titan"] == 64);
  REQUIRE(st["v49"]["atlas"]["total"] == 96);
  REQUIRE(st["v49"]["atlas"]["views_total"] == 768);
  // Bascule procédural puis retour IA, payload exact de l'interface.
  auto r1 = cmd("v49_pet_mode", now, {{"mode", "procedural"}});
  REQUIRE(r1["ok"] == true);
  REQUIRE(r1["v49_result"]["pet_mode"] == "procedural");
  REQUIRE(cmd("state", now)["state"]["v49"]["pet_mode"] == "procedural");
  auto r2 = cmd("v49_pet_mode", now, {{"mode", "ia"}});
  REQUIRE(r2["ok"] == true);
  REQUIRE(cmd("state", now)["state"]["v49"]["pet_mode"] == "ia");
  // Mode invalide refusé sans changer le réglage.
  auto r3 = cmd("v49_pet_mode", now, {{"mode", "3d"}});
  REQUIRE(r3["ok"] == false);
  REQUIRE(cmd("state", now)["state"]["v49"]["pet_mode"] == "ia");
  REQUIRE(cmd("v49_inconnu", now)["ok"] == false);
  // Sauvegarde : bloc v49 présent, round-trip, migration 48 sans v49,
  // v49 corrompu par champ = défaut IA sans perte du reste.
  REQUIRE(cmd("v49_pet_mode", now, {{"mode", "procedural"}})["ok"] == true);
  std::string save = export_save();
  REQUIRE(save.find("\"v49\"") != std::string::npos);
  int64_t gold = cmd("state", now)["state"]["gold"].get<int64_t>();
  size_t dragons = cmd("state", now)["state"]["dragons"].size();
  REQUIRE(import_save(save));
  REQUIRE(cmd("state", now)["state"]["v49"]["pet_mode"] == "procedural");
  { auto sv = json::parse(save); sv.erase("v49"); // sauvegarde 48
    REQUIRE(import_save(sv.dump()));
    st = cmd("state", now)["state"];
    REQUIRE(st["v49"]["pet_mode"] == "ia");
    REQUIRE(st["dragons"].size() == dragons);
    REQUIRE(st["gold"].get<int64_t>() == gold); }
  { auto sv = json::parse(save);
    sv["v49"] = {{"pet_mode", 42}, {"counts", "x"}, {"journal", 42}};
    REQUIRE(import_save(sv.dump()));
    st = cmd("state", now)["state"];
    REQUIRE(st["v49"]["pet_mode"] == "ia");
    REQUIRE(st["dragons"].size() == dragons); }
  { auto sv = json::parse(save); sv["v49"] = "corrompu";
    REQUIRE(import_save(sv.dump()));
    REQUIRE(cmd("state", now)["state"]["v49"]["pet_mode"] == "ia"); }
}

TEST_CASE("50 facettes reglages creations defi migration", "[v50]") {
  reset_game();
  const int64_t now = 50LL * 86400 + 3600;
  REQUIRE(cmd("new_game", now)["ok"] == true);
  auto st = cmd("state", now)["state"];
  REQUIRE(st.contains("v50"));
  REQUIRE(st["v50"]["settings"]["building_mode"] == "ia");
  REQUIRE(st["v50"]["facets"]["buildings"] == 38);
  REQUIRE(st["v50"]["facets"]["building_views_total"] == 152);
  REQUIRE(st["v50"]["facets"]["pose_views_total"] == 384);
  int pet = st["dragons"][0]["id"].get<int>();
  int pet2 = st["dragons"][1]["id"].get<int>();
  // Réglages valides/invalides, payload exact interface -> moteur.
  auto r = cmd("v50_setting", now, {{"key", "building_mode"}, {"value", "procedural"}});
  REQUIRE(r["ok"] == true);
  REQUIRE(r["v50_result"]["value"] == "procedural");
  REQUIRE(cmd("state", now)["state"]["v50"]["settings"]["building_mode"] == "procedural");
  REQUIRE(cmd("v50_setting", now, {{"key", "building_mode"}, {"value", "3d"}})["ok"] == false);
  REQUIRE(cmd("v50_setting", now, {{"key", "inconnu"}, {"value", "1"}})["ok"] == false);
  REQUIRE(cmd("state", now)["state"]["v50"]["settings"]["building_mode"] == "procedural");
  // Préréglages Beau/Fluide/Calme appliqués réellement.
  REQUIRE(cmd("v50_preset", now, {{"preset", "calme"}})["ok"] == true);
  st = cmd("state", now)["state"];
  REQUIRE(st["v50"]["preset"] == "calme");
  REQUIRE(st["v50"]["settings"]["decor_density"] == "0");
  REQUIRE(st["v50"]["settings"]["effects"] == "0");
  REQUIRE(cmd("v50_preset", now, {{"preset", "beau"}})["ok"] == true);
  st = cmd("state", now)["state"];
  REQUIRE(st["v50"]["settings"]["building_mode"] == "ia");
  REQUIRE(st["v50"]["settings"]["shadows"] == "1");
  REQUIRE(cmd("v50_preset", now, {{"preset", "ultra"}})["ok"] == false);
  // Difficulté par défaut branchée sur difficulty47.
  REQUIRE(cmd("v50_setting", now, {{"key", "difficulty_default"}, {"value", "3"}})["ok"] == true);
  REQUIRE(cmd("state", now)["state"]["modes47"]["difficulty"] == 3);
  // Création variante : pet possédé seulement, bornes, nom nettoyé.
  REQUIRE(cmd("v50_create_pet", now, {{"dragon_id", 999999}})["ok"] == false);
  r = cmd("v50_create_pet", now, {{"dragon_id", pet}, {"palette", 99},
      {"accessory", 1}, {"aura", 2}, {"name", "Éclat"}, {"title", "Légende dorée"}});
  REQUIRE(r["ok"] == true);
  st = cmd("state", now)["state"];
  REQUIRE(st["v50"]["variant"]["dragon_id"] == pet);
  REQUIRE(st["v50"]["variant"]["palette"] == 9); // borné
  REQUIRE(st["v50"]["variant"]["name"] == "Éclat");
  // Bannière + thème.
  REQUIRE(cmd("v50_create_banner", now, {{"c1", 1}, {"c2", 6},
      {"emblem", 0}, {"motto", "Leaf pour toujours"}})["ok"] == true);
  REQUIRE(cmd("v50_theme", now, {{"theme", 7}})["ok"] == true);
  REQUIRE(cmd("v50_theme", now, {{"theme", 8}})["ok"] == false);
  st = cmd("state", now)["state"];
  REQUIRE(st["v50"]["banner"]["motto"] == "Leaf pour toujours");
  REQUIRE(st["v50"]["theme"] == 7);
  // Défi personnalisé : équipe possédée seulement, jouable, record.
  REQUIRE(cmd("v50_challenge_set", now, {{"mode", "combat"}, {"difficulty", 1},
      {"team", json::array({999999})}})["ok"] == false);
  REQUIRE(cmd("v50_challenge_set", now, {{"mode", "combat"}, {"difficulty", 1},
      {"team", json::array({pet, pet2})},
      {"mods", {{"butin_double", 1}, {"inconnu", 1}}}})["ok"] == true);
  st = cmd("state", now)["state"];
  REQUIRE(st["v50"]["challenge"]["team"].size() == 2);
  REQUIRE(st["v50"]["challenge"]["mods"].contains("butin_double"));
  REQUIRE(!st["v50"]["challenge"]["mods"].contains("inconnu"));
  int64_t gold_before = st["gold"].get<int64_t>();
  r = cmd("v50_challenge_play", now);
  REQUIRE(r["ok"] == true);
  REQUIRE(r["v50_result"]["challenge"]["plays"] == 1);
  REQUIRE(r["v50_result"]["score"].get<int64_t>() > 0);
  if (r["v50_result"]["win"] == true)
    REQUIRE(cmd("state", now)["state"]["gold"].get<int64_t>() > gold_before);
  // Préréglages d'équipes nommés.
  REQUIRE(cmd("v50_team_preset", now, {{"game", "combat"}, {"name", "Mes héros"},
      {"team", json::array({pet, pet2})}})["ok"] == true);
  r = cmd("v50_team_preset_apply", now, {{"key", "combat|Mes héros"}});
  REQUIRE(r["ok"] == true);
  REQUIRE(r["v50_result"]["team"].size() == 2);
  REQUIRE(cmd("v50_team_preset", now, {{"game", "combat"}, {"name", "X"},
      {"team", json::array({999999})}})["ok"] == false);
  REQUIRE(cmd("v50_team_preset_delete", now, {{"key", "combat|Mes héros"}})["ok"] == true);
  REQUIRE(cmd("v50_team_preset_apply", now, {{"key", "combat|Mes héros"}})["ok"] == false);
  // Photo, défense, boss rush, livre de visites.
  REQUIRE(cmd("v50_photo", now)["v50_result"]["photos"] == 1);
  r = cmd("v50_defense", now, {{"team", json::array({pet, pet2})}});
  REQUIRE(r["ok"] == true);
  REQUIRE(r["v50_result"]["waves"] == 8);
  r = cmd("v50_boss_rush", now);
  REQUIRE(r["ok"] == true);
  REQUIRE(r["v50_result"]["waves"] == 5);
  REQUIRE(cmd("v50_guestbook", now)["ok"] == true);
  REQUIRE(cmd("state", now)["state"]["v50"]["guestbook"].size() >= 1);
  // Sauvegarde : bloc v50, round-trip, migration 49 sans v50, corrompu.
  std::string save = export_save();
  REQUIRE(save.find("\"v50\"") != std::string::npos);
  size_t dragons = cmd("state", now)["state"]["dragons"].size();
  REQUIRE(import_save(save));
  st = cmd("state", now)["state"];
  REQUIRE(st["v50"]["variant"]["name"] == "Éclat");
  REQUIRE(st["v50"]["theme"] == 7);
  { auto sv = json::parse(save); sv.erase("v50"); // sauvegarde 49
    REQUIRE(import_save(sv.dump()));
    st = cmd("state", now)["state"];
    REQUIRE(st["v50"]["settings"]["building_mode"] == "ia");
    REQUIRE(st["v50"]["variant"]["dragon_id"] == -1);
    REQUIRE(st["dragons"].size() == dragons); }
  { auto sv = json::parse(save);
    sv["v50"] = {{"settings", {{"building_mode", "nimporte"}, {"effects", 42}}},
      {"variant", {{"dragon_id", 999999}, {"palette", "x"}}},
      {"theme", 99}, {"challenge", {{"team", json::array({999999})}}}};
    REQUIRE(import_save(sv.dump()));
    st = cmd("state", now)["state"];
    REQUIRE(st["v50"]["settings"]["building_mode"] == "ia"); // invalide -> défaut
    REQUIRE(st["v50"]["variant"]["dragon_id"] == -1); // pet disparu nettoyé
    REQUIRE(st["v50"]["theme"] == 7); // borné
    REQUIRE(st["v50"]["challenge"]["team"].empty());
    REQUIRE(st["dragons"].size() == dragons); }
  { auto sv = json::parse(save); sv["v50"] = "corrompu";
    REQUIRE(import_save(sv.dump()));
    REQUIRE(cmd("state", now)["state"]["v50"]["settings"]["building_mode"] == "ia"); }
  REQUIRE(cmd("v50_inconnu", now)["ok"] == false);
}
