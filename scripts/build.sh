#!/usr/bin/env bash
# 一键构建 release APK
# 用法：
#   ./scripts/build.sh
# 前置条件：
#   1. 已安装 JDK 17+（设置 JAVA_HOME）
#   2. 已安装 Android SDK（含 Platform 37 / Build-Tools 36+），并设置 ANDROID_HOME，
#      或在项目根目录的 local.properties 中写入 sdk.dir=...
set -euo pipefail

cd "$(dirname "$0")/.."

if [ -z "${JAVA_HOME:-}" ]; then
  echo "[提示] 未设置 JAVA_HOME，将使用 PATH 中的 java"
fi

if [ ! -f local.properties ] && [ -n "${ANDROID_HOME:-}" ]; then
  echo "sdk.dir=$ANDROID_HOME" > local.properties
  echo "[信息] 已根据 ANDROID_HOME 生成 local.properties"
fi

./gradlew assembleRelease

APK="app/build/outputs/apk/release/app-release.apk"
if [ -f "$APK" ]; then
  echo ""
  echo "构建成功：$APK"
  ls -lh "$APK"
else
  echo "未找到 APK，请检查上方构建输出"
  exit 1
fi
