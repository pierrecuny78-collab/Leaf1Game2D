#include "leafgame/Game.hpp"
#include <jni.h>
#include <cstdio>
static leafgame::Game game;

extern "C" JNIEXPORT void JNICALL
Java_com_leafvibe_leaf2games2d_GameBridge_nativeMove(JNIEnv*, jclass, jint dx, jint dy) {
    game.move(dx, dy);
}
extern "C" JNIEXPORT void JNICALL
Java_com_leafvibe_leaf2games2d_GameBridge_nativeCollect(JNIEnv*, jclass) {
    game.collect();
}
extern "C" JNIEXPORT void JNICALL
Java_com_leafvibe_leaf2games2d_GameBridge_nativeHatch(JNIEnv*, jclass) {
    game.hatch();
}
extern "C" JNIEXPORT void JNICALL
Java_com_leafvibe_leaf2games2d_GameBridge_nativeBattle(JNIEnv*, jclass) {
    game.battle();
}
extern "C" JNIEXPORT void JNICALL
Java_com_leafvibe_leaf2games2d_GameBridge_nativeRestore(JNIEnv* env, jclass, jstring json) {
    const char* raw = env->GetStringUTFChars(json, nullptr);
    int x=7, y=5, coins=25, xp=0, level=1, eggs=1, creatures=0, battles=0, health=100;
    if (raw) {
        std::sscanf(raw,
            "{\\"x\\":%d,\\"y\\":%d,\\"coins\\":%d,\\"xp\\":%d,\\"level\\":%d,\\"worldWidth\\":%*d,\\"worldHeight\\":%*d,\\"eggs\\":%d,\\"creatures\\":%d,\\"battles\\":%d,\\"health\\":%d}",
            &x,&y,&coins,&xp,&level,&eggs,&creatures,&battles,&health);
        env->ReleaseStringUTFChars(json, raw);
    }
    game.restore(x,y,coins,xp,level,eggs,creatures,battles,health);
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_leafvibe_leaf2games2d_GameBridge_nativeSnapshot(JNIEnv* env, jclass) {
    auto snapshot = leafgame::snapshot_json(game.snapshot());
    return env->NewStringUTF(snapshot.c_str());
}
