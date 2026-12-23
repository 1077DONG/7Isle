#!/usr/bin/env bash
# 贡献者本地检查：只跑离线 CoreLogicTest，并构建 Debug / 未签名 Release。
# 不联网测试、不读取签名配置、不发送任何真实站点请求。
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/../qihaodao-android"

unset QHD_ALLOW_REAL_POST QHD_TEST_COOKIE QHD_RELEASE_SIGNING QHD_SIGNING_PROPERTIES || true

echo "== 七号岛本地检查：CoreLogicTest + Debug + 未签名 Release =="
echo "== 未运行 LiveApiTest / RealPostTest；未启用签名 =="

./gradlew --no-daemon --stacktrace --console=plain \
  testDebugUnitTest --tests "com.qihaodao.xdnmb.CoreLogicTest" \
  assembleDebug assembleRelease
