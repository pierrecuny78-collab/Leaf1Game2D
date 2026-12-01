#include "leafgame/Game.hpp"
#include <jni.h>
static leafgame::Game game;
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeMove(JNIEnv*,jclass,jint dx,jint dy){game.move(dx,dy);}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeCollect(JNIEnv*,jclass){game.collect();}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeHatch(JNIEnv*,jclass){game.hatch();}
extern "C" JNIEXPORT void JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeBattle(JNIEnv*,jclass){game.battle();}
extern "C" JNIEXPORT jstring JNICALL Java_com_leafvibe_leaf2games2d_GameBridge_nativeSnapshot(JNIEnv* env,jclass){auto s=leafgame::snapshot_json(game.snapshot());return env->NewStringUTF(s.c_str());}
