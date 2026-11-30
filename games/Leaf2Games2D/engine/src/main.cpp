#include "leafgame/Game.hpp"
#include <iostream>
int main(){ leafgame::Game game; game.move(1,0); game.collect(); std::cout << leafgame::snapshot_json(game.snapshot()) << "\n"; return 0; }
