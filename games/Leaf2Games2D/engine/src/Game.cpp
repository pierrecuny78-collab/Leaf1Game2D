#include "leafgame/Game.hpp"
#include <algorithm>
#include <sstream>
namespace leafgame {
Game::Game() = default;
void Game::move(int dx,int dy) {
 x_=std::clamp(x_+dx,0,29); y_=std::clamp(y_+dy,0,15);
}
void Game::collect() {
 // Gathering point in the meadow: resources regenerate after leaving and returning.
 if (x_==15 && y_==8 && herb_ready_) { coins_+=12; xp_+=15; herb_ready_=false; }
 else if (x_==15 && y_==8 && !herb_ready_) { coins_+=2; }
 else if (x_==23 && y_==7) { eggs_+=1; coins_=std::max(0,coins_-5); xp_+=5; }
 else { coins_+=1; }
 if (xp_>=100) { xp_-=100; ++level_; health_=100; }
}
void Game::hatch() {
 if (eggs_>0) { --eggs_; ++creatures_; xp_+=20; if(xp_>=100){xp_-=100;++level_;} }
}
void Game::battle() {
 if (x_>=20 && y_>=4 && y_<=11) {
  if (health_>=25) { health_-=25; ++battles_won_; coins_+=18; xp_+=35; }
  else { health_=100; }
  if(xp_>=100){xp_-=100;++level_;health_=100;}
 } else { health_=std::min(100,health_+10); }
}
void Game::restore(int x,int y,int coins,int xp,int level,int eggs,int creatures,int battles,int health) {\n x_=std::clamp(x,0,29); y_=std::clamp(y,0,15); coins_=std::max(0,coins); xp_=std::clamp(xp,0,99); level_=std::max(1,level); eggs_=std::max(0,eggs); creatures_=std::max(0,creatures); battles_won_=std::max(0,battles); health_=std::clamp(health,1,100);\n}\nSnapshot Game::snapshot() const { return {x_,y_,coins_,xp_,level_,30,16,eggs_,creatures_,battles_won_,health_}; }
std::string snapshot_json(const Snapshot& s) {
 std::ostringstream o;
 o<<"{\"x\":"<<s.player_x<<",\"y\":"<<s.player_y<<",\"coins\":"<<s.coins
  <<",\"xp\":"<<s.xp<<",\"level\":"<<s.level<<",\"worldWidth\":"<<s.world_width
  <<",\"worldHeight\":"<<s.world_height<<",\"eggs\":"<<s.eggs<<",\"creatures\":"<<s.creatures
  <<",\"battles\":"<<s.battles_won<<",\"health\":"<<s.health<<"}";
 return o.str();
}
}
