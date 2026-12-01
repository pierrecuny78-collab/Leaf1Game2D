#include "leafgame/Game.hpp"
#include <jni.h>
#include <cstdlib>
#include <string>
static leafgame::Game game;

static int readInt(const std::string& json, const std::string& key, int fallback) {
    const std::string token = "\"" + key + "\"";
    auto pos = json.find(token);
    if (pos == std::string::npos) return fallback;
    pos = json.find(':', pos + token.size());
    if (pos == std::string::npos) return fallback;
    return std::atoi(json.c_str() + pos + 1);
}
extern "C" JNIEXPORT void JNICALL
Java_com_leafvibe_leaf2games2d_GameBridge_nativeMove(JNIEnv*, jclass, jint dx, jint dy) { game.move(dx, dy); }
extern "C" JNIEXPORT void JNICALL
Java_com_leafvibe_leaf2games2d_GameBridge_nativeCollect(JNIEnv*, jclass) { game.collect(); }
extern "C" JNIEXPORT void JNICALL
Java_com_leafvibe_leaf2games2d_GameBridge_nativeHatch(JNIEnv*, jclass) { game.hatch(); }
extern "C" JNIEXPORT void JNICALL
Java_com_leafvibe_leaf2games2d_GameBridge_nativeBattle(JNIEnv*, jclass) { game.battle(); }
extern "C" JNIEXPORT void JNICALL
Java_com_leafvibe_leaf2games2d_GameBridge_nativeRestore(JNIEnv* env, jclass, jstring saved) {
    const char* raw = env->GetStringUTFChars(saved, nullptr);
    if (raw) {
        std::string json(raw);
        env->ReleaseStringUTFChars(saved, raw);
        game.restore(readInt(json,"x",7), readInt(json,"y",5), readInt(json,"coins",25),
            readInt(json,"xp",0), readInt(json,"level",1), readInt(json,"eggs",1),
            readInt(json,"creatures",0), readInt(json,"battles",0), readInt(json,"health",100));
    }
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_leafvibe_leaf2games2d_GameBridge_nativeSnapshot(JNIEnv* env, jclass) {
    auto snapshot = leafgame::snapshot_json(game.snapshot());
    return env->NewStringUTF(snapshot.c_str());
}
