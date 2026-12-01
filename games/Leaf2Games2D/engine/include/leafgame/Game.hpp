#pragma once
#include <string>
namespace leafgame {
struct Snapshot {
 int player_x,player_y,coins,xp,level,world_width,world_height,eggs,creatures,battles_won,health;
 int wood,stone,herbs,creature_level,creature_xp;
};
class Game {
 public:
 Game(); void move(int dx,int dy); void collect(); void hatch(); void battle();
 void restore(int x,int y,int coins,int xp,int level,int eggs,int creatures,int battles,int health,
              int wood,int stone,int herbs,int creatureLevel,int creatureXp);
 Snapshot snapshot() const;
 private:
 void gainXp(int amount);
 int x_=7,y_=5,coins_=25,xp_=0,level_=1,eggs_=1,creatures_=0,battles_won_=0,health_=100;
 int wood_=0,stone_=0,herbs_=0,creature_level_=0,creature_xp_=0;
 bool herb_ready_=true,egg_node_ready_=true,wood_node_ready_=true,stone_node_ready_=true;
};
std::string snapshot_json(const Snapshot& s);
}
