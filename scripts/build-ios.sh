#!/usr/bin/env bash
# 出 iOS 未签名 ipa —— 必须在 macOS 上跑（Linux / Windows 上没有 Xcode，物理上做不到）
#   brew install xcodegen
#   ./scripts/build-ios.sh
# 产出的 ipa 未签名：自签需要 Apple ID 免费证书（Xcode 里选个人 Team），
# 装到非越狱手机需要用自己的证书重签（AltStore / Sideloadly 都能做）。
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT/cpp/ios"
xcodegen generate
xcodebuild -project ThreeBody.xcodeproj -scheme ThreeBody \
  -sdk iphoneos -configuration Release -derivedDataPath build \
  CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO CODE_SIGN_IDENTITY="" build
APP="$(find build/Build/Products/Release-iphoneos -maxdepth 1 -name '*.app' | head -1)"
[ -n "$APP" ] || { echo "没找到 .app"; exit 1; }
rm -rf "$ROOT/build/Payload"; mkdir -p "$ROOT/build/Payload"
cp -R "$APP" "$ROOT/build/Payload/"
(cd "$ROOT/build" && zip -qry "三体运动-3.0.0-unsigned.ipa" Payload && rm -rf Payload)
ls -lh "$ROOT/build/三体运动-3.0.0-unsigned.ipa"
