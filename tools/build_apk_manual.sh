#!/usr/bin/env bash
# Manual APK assembly (proven Leaf route when the Gradle daemon cannot run).
# 17.0: Filament 1.71.2 AAR via FILAMENT_AAR (Maven Central, Apache-2.0),
# matériaux PBR précompilés dans assets (pas de filamat embarqué).
# Usage: ANDROID_SDK=... JAVA_HOME=... KEYSTORE=... tools/build_apk_manual.sh [debug|release] [out.apk]
set -euo pipefail
VARIANT="${1:-debug}"
OUT="$(realpath -m "${2:-LeafDragons-$VARIANT.apk}")"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_SDK:?set ANDROID_SDK}"
JAVA_HOME="${JAVA_HOME:?set JAVA_HOME}"
KEYSTORE="${KEYSTORE:?set KEYSTORE}"
BT="$SDK/build-tools/35.0.0"
NDK="$SDK/ndk/27.2.12479018"
CLANG_DIR="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
export PATH="$JAVA_HOME/bin:$PATH"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
if [ "$VARIANT" = release ]; then OPT="-O2"; else OPT="-O0 -g"; fi

# 1. Java -> dex (framework only: Android Canvas + OpenGL ES + org.json, no AndroidX)
mkdir -p "$WORK/classes" "$WORK/dex"
FILAMENT_AAR="${FILAMENT_AAR:?set FILAMENT_AAR to filament-android-1.71.2.aar}"
GLTFIO_AAR="${GLTFIO_AAR:?set GLTFIO_AAR to gltfio-android-1.71.2.aar}"
mkdir -p "$WORK/filament" && (cd "$WORK/filament" && unzip -q -o "$FILAMENT_AAR")
mkdir -p "$WORK/gltfio" && (cd "$WORK/gltfio" && unzip -q -o "$GLTFIO_AAR")
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 17 -target 17 \
  -cp "$SDK/platforms/android-35/android.jar:$WORK/filament/classes.jar:$WORK/gltfio/classes.jar" \
  -d "$WORK/classes" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/MainActivity.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/LeafGLView.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/CreatureMesh.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/World3DGeometry.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/World3DRenderer.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/World3DView.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/FilamentWorldView.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/Raid25.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/Raid3DView.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/RaidFilamentView.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/Arena27.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/Play32.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/Legend33.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/Anime34.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/Titans35.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/War36.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/Hybrid42.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/Dimensions43.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/Models47.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/Turn49.java" \
  "$ROOT/app/src/main/java/com/leafvibe/leaf1game2d/Facet50.java"
mkdir -p "$WORK/filament-classes" && (cd "$WORK/filament-classes" && unzip -q -o "$WORK/filament/classes.jar")
mkdir -p "$WORK/gltfio-classes" && (cd "$WORK/gltfio-classes" && unzip -q -o "$WORK/gltfio/classes.jar")
"$BT/d8" --lib "$SDK/platforms/android-35/android.jar" --min-api 23 --output "$WORK/dex" \
  $(find "$WORK/classes" "$WORK/filament-classes" "$WORK/gltfio-classes" -name '*.class')

# 2. Resources + binary manifest
mkdir -p "$WORK/res"
"$BT/aapt2" compile --dir "$ROOT/app/src/main/res" -o "$WORK/res.zip"
"$BT/aapt2" link -o "$WORK/base.apk" -I "$SDK/platforms/android-35/android.jar" \
  --manifest "$ROOT/app/src/main/AndroidManifest.xml" \
  --min-sdk-version 23 --target-sdk-version 34 \
  --version-code 500 --version-name 50.0.0 "$WORK/res.zip"

# 3. Native C++ engine (arm64 + armv7, static libc++)
for ABI in arm64-v8a armeabi-v7a; do
  if [ "$ABI" = arm64-v8a ]; then CXX="$CLANG_DIR/aarch64-linux-android23-clang++";
  else CXX="$CLANG_DIR/armv7a-linux-androideabi23-clang++"; fi
  mkdir -p "$WORK/lib/$ABI"
  "$CXX" -std=c++17 $OPT -fPIC -shared -static-libstdc++ \
    -I"$ROOT/engine/include" -I"$ROOT/engine/third_party" -I"$ROOT/engine/third_party/spdlog" \
    "$ROOT/engine/src/engine.cpp" "$ROOT/engine/src/scene.cpp" \
    "$ROOT/engine/src/game.cpp" "$ROOT/engine/src/dragons.cpp" \
    "$ROOT/engine/src/jni_bridge.cpp" \
    -o "$WORK/lib/$ABI/libleafengine.so" -llog
  if [ "$VARIANT" = release ]; then "$CLANG_DIR/llvm-strip" "$WORK/lib/$ABI/libleafengine.so"; fi
done

# 4. Package, align, sign
cd "$WORK"
cp base.apk unsigned.apk
mkdir -p staging && cp dex/classes.dex staging/ && cp -r lib staging/
cp "$WORK/filament/jni/arm64-v8a/libfilament-jni.so" staging/lib/arm64-v8a/
cp "$WORK/filament/jni/armeabi-v7a/libfilament-jni.so" staging/lib/armeabi-v7a/
cp "$WORK/gltfio/jni/arm64-v8a/libgltfio-jni.so" staging/lib/arm64-v8a/
cp "$WORK/gltfio/jni/armeabi-v7a/libgltfio-jni.so" staging/lib/armeabi-v7a/
mkdir -p staging/assets && cp -r "$ROOT/app/src/main/assets/." staging/assets/
(cd staging && zip -q -r ../unsigned.apk classes.dex lib assets -x '*.ogg' && find assets -name '*.ogg' -print | zip -q -0 ../unsigned.apk -@)
"$BT/zipalign" -f 4 unsigned.apk aligned.apk
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android \
  --ks-key-alias androiddebugkey --key-pass pass:android \
  --out "$OUT" aligned.apk
echo "Built $OUT ($VARIANT)"
