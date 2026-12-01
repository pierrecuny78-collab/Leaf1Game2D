#include "leafgame/Game.hpp"
#include <algorithm>
#include <cstdlib>
#include <sstream>
namespace leafgame {
Game::Game() = default;
void Game::move(int dx,int dy) {
 dx=std::clamp(dx,-1,1); dy=std::clamp(dy,-1,1);
 if(dx==0&&dy==0)return;
 int nx=std::clamp(x_+dx,0,29), ny=std::clamp(y_+dy,0,15);
 bool river=((nx>=10&&nx<=13&&ny<=5)||(nx>=11&&nx<=14&&ny==6));
 bool trunk=((nx==3&&ny==2)||(nx==5&&ny==5)||(nx==25&&ny==2)||(nx==27&&ny==5)||(nx==3&&ny==12)||(nx==26&&ny==12));
 if(!river&&!trunk){x_=nx;y_=ny;}
}
void Game::collect() {
 auto near=[&](int x,int y){return std::abs(x_-x)+std::abs(y_-y)<=1;};
 if(near(15,8)&&herb_ready_){herb_ready_=false;++herbs_;coins_+=3;gainXp(4);}
 else if(near(23,7)&&egg_node_ready_){egg_node_ready_=false;++eggs_;gainXp(2);}
 else if(near(7,11)&&wood_node_ready_){wood_node_ready_=false;wood_+=2;gainXp(2);}
 else if(near(19,12)&&stone_node_ready_){stone_node_ready_=false;stone_+=2;gainXp(2);}
}
void Game::gainXp(int amount){
 xp_+=amount; while(xp_>=100){xp_-=100;++level_;health_=100;}
 if(creatures_>0){creature_xp_+=amount;while(creature_xp_>=100){creature_xp_-=100;++creature_level_;}}
}
void Game::hatch(){
 if(eggs_<=0)return;--eggs_;++creatures_;++hatch_count_;
 int roll=std::rand()%100;
 if(hatch_count_%10==0||roll>=97){creature_rarity_="legendary";creature_name_="Auroreflamme";}
 else if(roll>=85){creature_rarity_="epic";creature_name_="Luciole astrale";}
 else if(roll>=60){creature_rarity_="rare";creature_name_="Renard mousse";}
 else {creature_rarity_="common";creature_name_="Mousse";}
 if(creature_level_==0)creature_level_=1;
 creature_xp_+=20;while(creature_xp_>=100){creature_xp_-=100;++creature_level_;}
}
void Game::battle(){
 if(x_>=20&&y_>=4&&y_<=11){if(health_>=25){health_-=25;++battles_won_;coins_+=8;gainXp(20);}else health_=100;}
 else health_=std::min(100,health_+10);
}
void Game::enterDungeon(){
 if(level_<3)return;
 if(health_>=35){health_-=35;++dungeon_floor_;coins_+=30+dungeon_floor_*5;gainXp(35);if(dungeon_floor_%3==0)++eggs_;++battles_won_;}
 else health_=100;
}
void Game::claimEvent(){if(coins_>=20){coins_-=20;event_tokens_+=1;gainXp(5);}}
void Game::restore(int x,int y,int coins,int xp,int level,int eggs,int creatures,int battles,int health,
 int wood,int stone,int herbs,int creatureLevel,int creatureXp,int dungeonFloor,int eventTokens,int hatchCount,
 const std::string& rarity,const std::string& creatureName,bool herbReady,bool eggReady,bool woodReady,bool stoneReady) {
 x_=std::clamp(x,0,29);y_=std::clamp(y,0,15);coins_=std::max(0,coins);
 xp_=std::clamp(xp,0,99);level_=std::max(1,level);eggs_=std::max(0,eggs);
 creatures_=std::max(0,creatures);battles_won_=std::max(0,battles);health_=std::clamp(health,1,100);
 wood_=std::max(0,wood);stone_=std::max(0,stone);herbs_=std::max(0,herbs);
 creature_level_=std::max(0,creatureLevel);creature_xp_=std::clamp(creatureXp,0,99);
 dungeon_floor_=std::max(0,dungeonFloor);event_tokens_=std::max(0,eventTokens);hatch_count_=std::max(0,hatchCount);
 creature_rarity_=rarity;creature_name_=creatureName;
 herb_ready_=herbReady;egg_node_ready_=eggReady;wood_node_ready_=woodReady;stone_node_ready_=stoneReady;
}
Snapshot Game::snapshot() const {
 return {x_,y_,coins_,xp_,level_,30,16,eggs_,creatures_,battles_won_,health_,wood_,stone_,herbs_,creature_level_,creature_xp_,dungeon_floor_,event_tokens_,hatch_count_,creature_level_>0?(creature_level_-1)/10:0,creature_rarity_,creature_name_,herb_ready_,egg_node_ready_,wood_node_ready_,stone_node_ready_};
}
std::string snapshot_json(const Snapshot& s){
 std::ostringstream o;
 o<<"{\"x\":"<<s.player_x<<",\"y\":"<<s.player_y<<",\"coins\":"<<s.coins<<",\"xp\":"<<s.xp<<",\"level\":"<<s.level
 <<",\"worldWidth\":"<<s.world_width<<",\"worldHeight\":"<<s.world_height<<",\"eggs\":"<<s.eggs<<",\"creatures\":"<<s.creatures
 <<",\"battles\":"<<s.battles_won<<",\"health\":"<<s.health<<",\"wood\":"<<s.wood<<",\"stone\":"<<s.stone<<",\"herbs\":"<<s.herbs
 <<",\"creatureLevel\":"<<s.creature_level<<",\"creatureXp\":"<<s.creature_xp<<",\"dungeonFloor\":"<<s.dungeon_floor
 <<",\"eventTokens\":"<<s.event_tokens<<",\"hatchCount\":"<<s.hatch_count<<",\"evolutionStage\":"<<s.evolution_stage
 <<",\"creatureRarity\":\""<<s.creature_rarity<<"\",\"creatureName\":\""<<s.creature_name<<"\""
 <<",\"herbReady\":"<<(s.herb_ready?"true":"false")<<",\"eggReady\":"<<(s.egg_node_ready?"true":"false")
 <<",\"woodReady\":"<<(s.wood_node_ready?"true":"false")<<",\"stoneReady\":"<<(s.stone_node_ready?"true":"false")<<"}";
 return o.str();
}
}
