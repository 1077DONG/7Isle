# 贡献与反馈指南

七号岛是个人维护的开源项目，反馈、建议和代码改动都欢迎，但不承诺响应时限。先开 Issue 说明情况或认领已有 Issue 都可以；较大的改动请先讨论，未经沟通的 PR 可能不会被合并。提交 Issue 或 PR 即表示同意相关内容按项目现有的 MIT 许可证处理。

## 先读这些

- 功能、安装与数据边界：[README.md](README.md)
- 代码怎么读、测试写在哪：[DEVELOPMENT.md](DEVELOPMENT.md)
- 安全漏洞和饼干泄露：请勿开公开 Issue，见 [SECURITY.md](SECURITY.md)
- 运行环境：JDK 17、Android SDK Platform 35、Build-Tools 35.0.0

## 本地构建与测试

仓库自带 Gradle Wrapper（8.10.2）。在仓库根目录运行一次检查：

```bash
bash scripts/check.sh          # macOS / Linux / Git Bash
```

```powershell
.\scripts\check.ps1            # Windows PowerShell
```

脚本只会运行离线的 `CoreLogicTest` 并构建 Debug 与未签名 Release；它不会设置真实饼干，也不会运行 `LiveApiTest` 或 `RealPostTest`。产物在 `~/.qhd-build/app`，不会写进仓库。

也可以手动执行：

```bash
cd qihaodao-android
./gradlew testDebugUnitTest --tests "com.qihaodao.xdnmb.CoreLogicTest"
./gradlew assembleDebug assembleRelease
```

在 Windows 上把 `./gradlew` 换成 `.\gradlew.bat`。首次构建需要联网下载 Gradle 发行包与依赖，之后可离线使用缓存。

### CI

GitHub Actions 在推送到 `main` 与面向 `main` 的 Pull Request 上运行 [.github/workflows/ci.yml](.github/workflows/ci.yml)：校验 Wrapper、运行 `CoreLogicTest`、构建 Debug 与未签名 Release，并在 7 天内保留测试报告与 APK 产物。CI 不读取签名密钥、不设置站点凭据、不跑真实站点测试。Actions 里的 APK 只是用于验证构建，**不是维护者签名的正式发布包**。

## 想帮忙，从哪开始

不用先把几万行代码读完。先看置顶的[下一轮候选需求总览](https://github.com/1077DONG/7Isle/issues/25)，每条候选都单独开了 Issue，写了现状、相关位置和还没定的地方。看中哪条就在对应 Issue 下说一声，免得撞车；标了 `help wanted` 的可以认领，标了 `good first issue` 的一般边界更小，适合第一次参与。

还不知道方案，或者只是发现了一个小毛病，也欢迎先开 Issue 说。代码怎么分块、改完往哪加测试，见 [DEVELOPMENT.md](DEVELOPMENT.md)；有拿不准的地方就在 Issue 里问，不用等全看懂再开口。

## 反馈与改动原则

- **安全与隐私第一**：Issue、PR、截图、日志和测试数据里都不能出现真实饼干、Cookie、keystore、密码、备份文件或仍可用的登录凭据。需要示例时使用明显虚构的值。
- **不要向真实站点发测试帖**：本项目只授权维护者在特定沙盒串内做人工连通性验证；公开 CI 与贡献测试不得设置 `QHD_ALLOW_REAL_POST`、`QHD_TEST_COOKIE`，不要批量抓取、压测、轮询或自动化发帖。
- **保持范围集中**：一个 PR 尽量只解决一件事，不做无关的全文件重排或批量格式化，避免把功能改动和格式噪声混在一起。
- **先讨论依赖**：新增第三方库、网络框架、数据库、图片库或后台服务前先开 Issue 说明必要性与替代方案；项目刻意保持依赖精简。
- **逻辑要有离线测试**：状态机、分页、设置、备份解析、颜色对比度等纯逻辑优先在 `CoreLogicTest` 里补可复现用例；不要为了测试向真实站点发请求。
- **界面要说清场景**：涉及布局的改动请说明测试设备、Android 版本、横竖屏以及单双栏情况；未做真机或模拟器验证时请如实标注，截图先去敏。
- **遵守现有风格**：Kotlin 4 空格缩进；界面文案使用中文，延续项目中的术语（饼干、串、回应、发串、版块）；不要改动发布签名配置或提交签名材料。

## 提交 PR 时

1. 从最新 `main` 创建分支，说明问题、做法与影响范围。
2. 运行上面的本地检查，或在 PR 中如实说明哪项无法运行及原因。
3. 确认没有提交 APK、AAB、`local.properties`、`keystore/`、`keystore.properties`、真实备份或敏感截图。
4. 填写 Pull Request 模板里的验证与兼容性说明。

CI 会在 PR 上自动运行；维护者会根据时间与项目方向决定是否合并，不承诺固定响应时限。
