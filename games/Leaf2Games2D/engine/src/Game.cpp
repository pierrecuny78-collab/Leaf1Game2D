#include "leafgame/Game.hpp"
#include <algorithm>
#include <sstream>
namespace leafgame {
Game::Game() = default;
void Game::move(int dx,int dy) { x_=std::clamp(x_+dx,0,29); y_=std::clamp(y_+dy,0,15); }
void Game::collect() { if (coin_available_ && x_==15 && y_==8) { ++coins_; xp_+=10; coin_available_=false; if(xp_>=100){xp_-=100;++level_;} } }
Snapshot Game::snapshot() const { return {x_,y_,coins_,xp_,level_,30,16}; }
std::string snapshot_json(const Snapshot& s) { std::ostringstream o; o<<"{\"x\":"<<s.player_x<<",\"y\":"<<s.player_y<<",\"coins\":"<<s.coins<<",\"xp\":"<<s.xp<<",\"level\":"<<s.level<<",\"worldWidth\":"<<s.world_width<<",\"worldHeight\":"<<s.world_height<<"}"; return o.str(); }
}
