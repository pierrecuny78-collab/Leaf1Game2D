#include "leafgame/Game.hpp"
#include <cassert>
#include <string>
using namespace leafgame;
int main(){
 Game g; auto s=g.snapshot(); assert(s.level==1 && s.coins==250 && s.eggs==1);
 g.collect(); s=g.snapshot(); assert(s.wood==0 && s.herbs==0 && s.eggs==1);
 for(int i=0;i<6;i++)g.move(0,1);
 s=g.snapshot(); assert(s.player_x==7 && s.player_y==11);
 g.collect(); s=g.snapshot(); assert(s.wood==2);
 g.hatch(); s=g.snapshot(); assert(s.eggs==0 && s.creatures==1 && s.creature_level>=1);
 Game restored;
 restored.restore(s.player_x,s.player_y,s.coins,s.xp,s.level,s.eggs,s.creatures,s.battles_won,s.health,
 s.wood,s.stone,s.herbs,s.creature_level,s.creature_xp,s.dungeon_floor,s.event_tokens,s.hatch_count,s.creature_rarity,s.creature_name,s.herb_ready,s.egg_node_ready,s.wood_node_ready,s.stone_node_ready);
 auto r=restored.snapshot(); assert(r.wood==s.wood && r.creatures==s.creatures && r.creature_name==s.creature_name && r.wood_ready==s.wood_ready);
 Game dungeon; dungeon.restore(20,7,250,0,3,1,1,0,100,0,0,0,10,0,0,0,1,"rare","Renard mousse",true,true,true,true);
 dungeon.enterDungeon(); auto d=dungeon.snapshot(); assert(d.dungeon_floor==1 && d.coins>250 && d.evolution_stage==1);
 Game event; event.claimEvent(); auto e=event.snapshot(); assert(e.event_tokens==1 && e.coins==230);
 auto json=snapshot_json(e); assert(json.find("\"eventTokens\":1")!=std::string::npos);
 return 0;
}
