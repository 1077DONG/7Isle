# 贡献者本地检查：只跑离线 CoreLogicTest，并构建 Debug / 未签名 Release。
# 不联网测试、不读取签名配置、不发送任何真实站点请求。
$ErrorActionPreference = 'Stop'

$androidDir = Join-Path $PSScriptRoot '..\qihaodao-android'
Push-Location $androidDir
try {
    foreach ($name in @('QHD_ALLOW_REAL_POST', 'QHD_TEST_COOKIE', 'QHD_RELEASE_SIGNING', 'QHD_SIGNING_PROPERTIES')) {
        Remove-Item "Env:$name" -ErrorAction SilentlyContinue
    }

    Write-Host '== 七号岛本地检查：CoreLogicTest + Debug + 未签名 Release =='
    Write-Host '== 未运行 LiveApiTest / RealPostTest；未启用签名 =='

    & '.\gradlew.bat' --no-daemon --stacktrace --console=plain `
        testDebugUnitTest --tests 'com.qihaodao.xdnmb.CoreLogicTest' `
        assembleDebug assembleRelease
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
finally {
    Pop-Location
}
