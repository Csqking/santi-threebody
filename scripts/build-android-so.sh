#!/usr/bin/env bash
# 用 NDK 直接编译 C++ 核心为 Android 原生库（不需要 Gradle / ndk-build）
# 产物：cpp/libs/<abi>/libthreebody.so
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
NDK="${ANDROID_NDK_ROOT:-${ANDROID_NDK_HOME:-}}"
[ -n "$NDK" ] || { echo "请设置 ANDROID_NDK_ROOT 指向 NDK（r26 及以上）" >&2; exit 1; }
HOST="$NDK/toolchains/llvm/prebuilt/linux-x86_64"
SRC="$ROOT/cpp"

build() { # $1=ABI $2=target $3=out
  mkdir -p "$SRC/libs/$1"
  "$HOST/bin/$2-clang++" -std=c++17 -O2 -fPIC -shared -static-libstdc++ \
    -I"$SRC" -o "$SRC/libs/$1/libthreebody.so" \
    "$SRC/android/jni_bridge.cpp" "$SRC/core/sim.cpp" -llog
  echo "==> $1 -> $SRC/libs/$1/libthreebody.so"
}

build arm64-v8a aarch64-linux-android21
build armeabi-v7a armv7a-linux-androideabi21
