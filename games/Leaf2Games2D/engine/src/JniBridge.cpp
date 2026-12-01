#include "leafgame/Game.hpp"
#include <jni.h>\n#include <cstdio>\n#include <string>
static leafgame::Game game;
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeMove(JNIEnv*,jclass,jint dx,jint dy){game.move(dx,dy);}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeCollect(JNIEnv*,jclass){game.collect();}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeHatch(JNIEnv*,jclass){game.hatch();}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeBattle(JNIEnv*,jclass){game.battle();}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeRestore(JNIEnv* env,jclass,jstring json){\n const char* raw=env->GetStringUTFChars(json,nullptr); int x=7,y=5,coins=25,xp=0,level=1,eggs=1,creatures=0,battles=0,health=100;\n if(raw){ std::sscanf(raw,"{\\"x\\":%d,\\"y\\":%d,\\"coins\\":%d,\\"xp\\":%d,\\"level\\":%d,\\"worldWidth\\":%*d,\\"worldHeight\\":%*d,\\"eggs\\":%d,\\"creatures\\":%d,\\"battles\\":%d,\\"health\\":%d}",&x,&y,&coins,&xp,&level,&eggs,&creatures,&battles,&health); env->ReleaseStringUTFChars(json,raw); }\n game.restore(x,y,coins,xp,level,eggs,creatures,battles,health);\n}\nextern "C" JNIEXPORT jstring JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeSnapshot(JNIEnv* env,jclass){auto s=leafgame::snapshot_json(game.snapshot());return env->NewStringUTF(s.c_str());}
