#pragma once
#include <string>
namespace leafgame {
struct Snapshot {
 int player_x, player_y, coins, xp, level, world_width, world_height;
 int eggs, creatures, battles_won, health;
};
class Game {
 public:
  Game();
  void move(int dx, int dy);
  void collect();
  void hatch();
  void battle();
  void restore(int x,int y,int coins,int xp,int level,int eggs,int creatures,int battles,int health);
  Snapshot snapshot() const;
 private:
  int x_=7, y_=5, coins_=25, xp_=0, level_=1;
  int eggs_=1, creatures_=0, battles_won_=0, health_=100;
  bool herb_ready_=true;
};
std::string snapshot_json(const Snapshot& s);
}
