#include "leafgame/Game.hpp"
#include <jni.h>
#include <cstdlib>
#include <string>
static leafgame::Game game;
static int readInt(const std::string& j,const std::string& k,int d){auto p=j.find("\""+k+"\"");if(p==std::string::npos)return d;p=j.find(':',p);return p==std::string::npos?d:std::atoi(j.c_str()+p+1);}
static bool readBool(const std::string& j,const std::string& k,bool d){
 auto p=j.find("\""+k+"\"");if(p==std::string::npos)return d;
 p=j.find(':',p);if(p==std::string::npos)return d;
 auto v=j.find_first_not_of(" \t",p+1);return v!=std::string::npos&&j.compare(v,4,"true")==0;
}
static std::string readString(const std::string& j,const std::string& k,const std::string& d){auto p=j.find("\""+k+"\"");if(p==std::string::npos)return d;p=j.find(':',p);if(p==std::string::npos)return d;p=j.find('"',p+1);if(p==std::string::npos)return d;auto e=j.find('"',p+1);return e==std::string::npos?d:j.substr(p+1,e-p-1);}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeNewGame(JNIEnv*,jclass){game=leafgame::Game();}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeMove(JNIEnv*,jclass,jint x,jint y){game.move(x,y);}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeCollect(JNIEnv*,jclass){game.collect();}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeHatch(JNIEnv*,jclass){game.hatch();}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeBattle(JNIEnv*,jclass){game.battle();}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeDungeon(JNIEnv*,jclass){game.enterDungeon();}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeEvent(JNIEnv*,jclass){game.claimEvent();}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeRestore(JNIEnv* e,jclass,jstring s){
 const char* r=e->GetStringUTFChars(s,nullptr);if(!r)return;std::string j(r);e->ReleaseStringUTFChars(s,r);
 game.restore(readInt(j,"x",7),readInt(j,"y",5),readInt(j,"coins",250),readInt(j,"xp",0),readInt(j,"level",1),
 readInt(j,"eggs",1),readInt(j,"creatures",0),readInt(j,"battles",0),readInt(j,"health",100),readInt(j,"wood",0),
 readInt(j,"stone",0),readInt(j,"herbs",0),readInt(j,"creatureLevel",0),readInt(j,"creatureXp",0),
 readInt(j,"dungeonFloor",0),readInt(j,"eventTokens",0),readInt(j,"hatchCount",0),readString(j,"creatureRarity","none"),readString(j,"creatureName","Aucun"),readBool(j,"herbReady",true),readBool(j,"eggReady",true),readBool(j,"woodReady",true),readBool(j,"stoneReady",true));
}
extern "C" JNIEXPORT jstring JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeSnapshot(JNIEnv* e,jclass){auto s=leafgame::snapshot_json(game.snapshot());return e->NewStringUTF(s.c_str());}
