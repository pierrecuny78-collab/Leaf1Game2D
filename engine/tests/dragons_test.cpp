#include "catch_amalgamated.hpp"
#include "leaf/dragons.hpp"
#include "nlohmann/json.hpp"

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
  REQUIRE(s["counters"]["species"] == 60);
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
  auto s = cmd("tick", 1000 + 3600)["state"];  // 1 hour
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
