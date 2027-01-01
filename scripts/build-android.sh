#!/usr/bin/env bash
# 在安卓上出 APK：先编 C++ 原生库，再走 aapt2 → javac → d8 → zip → zipalign → apksigner
# 需要：Android SDK（build-tools 34 + platforms/android-34）、NDK r26、JDK 17
# 用法：ANDROID_SDK_ROOT=/path/sdk ANDROID_NDK_ROOT=/path/ndk JAVA_HOME=/path/jdk ./scripts/build-android.sh
set -e

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_SDK_ROOT:?请设置 ANDROID_SDK_ROOT}"
NDK="${ANDROID_NDK_ROOT:?请设置 ANDROID_NDK_ROOT}"
JAVA_HOME="${JAVA_HOME:?请设置 JAVA_HOME}"
BT="$SDK/build-tools/34.0.0"
JAR="$SDK/platforms/android-34/android.jar"
TC="$NDK/toolchains/llvm/prebuilt/linux-x86_64"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$TC/bin:$PATH"
export LD_LIBRARY_PATH="$TC/lib:$LD_LIBRARY_PATH"

OUT="$ROOT/build/android"
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex" "$OUT/libs/arm64-v8a" "$OUT/libs/armeabi-v7a"

echo "==> 1/6 编译 C++ 核心（arm64-v8a + armeabi-v7a）"
for ABI in arm64-v8a:arm64-linux-android21 armeabi-v7a:armv7a-linux-androideabi21; do
  d=${ABI%%:*}; t=${ABI##*:}
  clang++ --target=$t -shared -fPIC -O2 -std=c++17 -I"$ROOT/cpp" \
    "$ROOT/cpp/android/jni_bridge.cpp" "$ROOT/cpp/core/sim.cpp" \
    -o "$OUT/libs/$d/libthreebody.so" -static-libstdc++ -Wl,--build-id=none
  llvm-strip --strip-all "$OUT/libs/$d/libthreebody.so"
done

echo "==> 2/6 编译资源"
"$BT/aapt2" compile --dir "$ROOT/app/res" -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$JAR" \
  --manifest "$ROOT/app/AndroidManifest.xml" --java "$OUT/gen" \
  --min-sdk-version 21 --target-sdk-version 34 \
  --version-code 18 --version-name 3.3.3 "$OUT/res.zip"

echo "==> 3/6 编译 Java"
find "$ROOT/app/java" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 -classpath "$JAR" -d "$OUT/classes" @"$OUT/sources.txt"
"$BT/d8" --release --min-api 21 --lib "$JAR" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')

echo "==> 4/6 打包 dex 与 .so"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -u "$OUT/unsigned.apk" classes.dex)
# 必须放进 lib/<abi>/，否则 System.loadLibrary 找不到
for d in arm64-v8a armeabi-v7a; do
  mkdir -p "$OUT/lib/$d"
  cp "$OUT/libs/$d/libthreebody.so" "$OUT/lib/$d/libthreebody.so"
done
(cd "$OUT" && zip -q -u "$OUT/unsigned.apk" \
   lib/arm64-v8a/libthreebody.so lib/armeabi-v7a/libthreebody.so)

echo "==> 5/6 对齐"
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

echo "==> 6/6 签名"
KS="$ROOT/keystore/local.jks"
if [ ! -f "$KS" ]; then
  mkdir -p "$(dirname "$KS")"
  keytool -genkeypair -keystore "$KS" -alias santi -keyalg RSA -keysize 2048 -validity 10950 \
    -storepass santi2026 -keypass santi2026 -dname "CN=SanTi, O=SanTi, C=CN"
fi
"$BT/apksigner" sign --ks "$KS" --ks-key-alias santi \
  --ks-pass pass:santi2026 --key-pass pass:santi2026 --min-sdk-version 21 \
  --out "$ROOT/build/三体运动可视模拟-v3.3.3.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify --print-certs "$ROOT/build/三体运动可视模拟-v3.3.3.apk" | head -3
ls -lh "$ROOT/build/三体运动可视模拟-v3.3.3.apk"
