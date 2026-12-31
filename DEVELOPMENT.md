# 开发导览

给刚打开仓库、想改点东西但不知道从哪看起的人。装环境、提交约定在 [CONTRIBUTING.md](CONTRIBUTING.md)，这里只讲代码怎么走。

## 先跑通

在仓库根目录运行 `bash scripts/check.sh`（Windows：`.\scripts\check.ps1`）。它只跑离线的 `CoreLogicTest`，再构建 Debug 和未签名 Release，不碰真实站点，也不需要签名密钥。第一次运行会下载 Gradle 和依赖，网络慢的时候可能要等一会。

产物固定在 `~/.qhd-build/app` 下，不在仓库里：

- Debug：`~/.qhd-build/app/outputs/apk/debug/app-debug.apk`，包名带 `.debug`，可以和正式版装在一起。
- 未签名 Release：`~/.qhd-build/app/outputs/apk/release/app-release-unsigned.apk`。
- 测试报告：`~/.qhd-build/app/reports/tests/testDebugUnitTest/index.html`。

用 Android Studio 的话，直接打开 `qihaodao-android/`，当普通 Gradle 工程用就行。

## 代码在哪里

| 位置 | 干什么的 |
|---|---|
| `MainActivity.kt`、`XdApp.kt` | 入口、应用主题和 `AppContainer` 里的依赖 |
| `ui/AppRoot.kt` | 最外层界面、导航和全局弹层；很多页面状态从这儿串起来 |
| `ui/screens/` | 各个页面：串列表、串详情、编辑器、订阅/历史、设置等 |
| `ui/components/` | 可复用组件和弹层：帖子、看图、引用、退出确认、更新弹窗等 |
| `ui/vm/` | 页面各自的 ViewModel 和状态逻辑 |
| `ui/common/` | 小工具和纯逻辑，更新检测在 `UpdateCenter.kt` |
| `ui/content/` | 站点 HTML 解析、截取文字和颜文字目录；解析正文从 `parsePostContent` 进 |
| `ui/theme/` | 五套配色和深浅主题，色值都在这里 |
| `data/net/` | 网络请求只走 `NmbApi.kt`；分页合并在 `Pagination.kt` |
| `data/store/` | 本地数据。订阅分类在 `SubGroupStore.kt`，备份在 `BackupStore.kt`，饼干在 `CookieStore.kt` |
| `data/model/` | 请求和本地数据用到的模型 |
| `qihaodao-android/app/src/test/` | `CoreLogicTest.kt` 是离线测试，另外两个联网测试默认不跑 |

一次操作大概是这么走的：界面（`ui/screens`、`ui/components`）→ ViewModel（`ui/vm`）→ `NmbApi` → 结果回界面。要保存的东西进 `data/store` 的 DataStore。能做成纯函数的判断尽量放到 `ui/common` 或 `data/net/Pagination.kt`，这样可以直接在 `CoreLogicTest` 里测。

## 动手前知道的几件事

- 界面里不要直接发请求，网络只走 `data/net/NmbApi`，状态放在 ViewModel 里。
- 站点请求失败不要自动重试，也不要加轮询或者一次预取好几页；README 的「离线测试与真实站点边界」有说明。
- 改本地数据的键、格式或者备份解析时，要想着旧数据还能不能读、备份导入导出还能不能兼容。用户资料不能当缓存清掉。
- 发帖和发回应只在用户自己点发送时发生；测试不要设 `QHD_ALLOW_REAL_POST`、`QHD_TEST_COOKIE`，也不要向真实站点发帖。需要测试数据就用明确虚构的值。
- 发布签名、keystore、密码不进仓库，也不要改签名配置。正常开发只要 Debug 或未签名 Release。
- 新增第三方库前先开 Issue 说清楚为什么现有办法不够，这个项目一直刻意少引依赖。
- 配色不要散落在界面里，改颜色先看 `ui/theme/Color.kt` 和 `ui/theme/Theme.kt`。

## 测试写在哪

`qihaodao-android/app/src/test/java/com/qihaodao/xdnmb/CoreLogicTest.kt` 是主要的离线测试，纯 JVM，不需要手机，也不联网。分页合并、搜索匹配、饼干选择、备份合并这类规则，能抽成纯函数就抽出来，然后在 `CoreLogicTest` 加一个能复现问题的用例，比只改界面稳得多。

`LiveApiTest` 会向真实站点发只读请求，带饼干的用例才默认跳过；`RealPostTest` 默认跳过，只有设置 `QHD_ALLOW_REAL_POST=1` 和 `QHD_TEST_COOKIE` 才会真的发回应。`scripts/check.*` 和公开 CI 只跑 `CoreLogicTest`，不跑这两个；也不要为了跑测试去设置真实凭据。

## 从哪拿第一个任务

先看置顶的[下一轮候选需求总览](https://github.com/1077DONG/7Isle/issues/25)。每条候选都单独开了 Issue，里面写了现状、涉及的地方和还没定的问题；想接哪条就在那条下面说一声，免得两个人同时做。标了 `good first issue` 的通常边界更小，适合第一次参与；其他标了 `help wanted` 的也可以认领。

方案还没定的条目先在 Issue 里聊，别急着写；小修正或者已经很明确的小功能可以直接开 PR 并关联 Issue。有拿不准的地方就在 Issue 下问，不用把整个仓库读懂了再开口。改完记得跑 `scripts/check.sh` / `check.ps1`；界面改动说明用的什么设备和系统，哪些没验证也如实写上。
