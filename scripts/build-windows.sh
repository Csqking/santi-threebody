#!/usr/bin/env bash
# 交叉编译 Windows 便携版 exe（mingw-w64，静态链接，双击即用，无需运行时）
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CXX="${MINGW_CXX:-x86_64-w64-mingw32-g++}"
command -v "$CXX" >/dev/null 2>&1 || { echo "缺少 $CXX，请安装 mingw-w64" >&2; exit 1; }
mkdir -p "$ROOT/build"
"$CXX" -std=c++17 -O2 -static -municode -mwindows -I"$ROOT/cpp" \
  -o "$ROOT/build/三体运动-win64.exe" \
  "$ROOT/cpp/windows/win_main.cpp" "$ROOT/cpp/core/sim.cpp" -lgdi32 -luser32
echo "==> $ROOT/build/三体运动-win64.exe"
