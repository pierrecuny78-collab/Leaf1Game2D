#pragma once
#include <string>
namespace leafgame {
struct Snapshot { int player_x; int player_y; int coins; int xp; int level; int world_width; int world_height; };
class Game {
 public:
  Game();
  void move(int dx, int dy);
  void collect();
  Snapshot snapshot() const;
 private:
  int x_=8, y_=8, coins_=0, xp_=0, level_=1;
  bool coin_available_=true;
};
std::string snapshot_json(const Snapshot& s);
}
