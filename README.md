# 七号岛

[![CI](https://github.com/1077DONG/7Isle/actions/workflows/ci.yml/badge.svg)](https://github.com/1077DONG/7Isle/actions/workflows/ci.yml)

**为平板横屏双栏而作的 X 岛揭示板第三方 Android 客户端。**

七号岛是 X 岛揭示板（[www.nmbxd1.com](https://www.nmbxd1.com)）的非官方 Android 客户端。它把平板横屏的双栏阅读当作第一场景，同时照顾手机单栏和不同宽度的窗口：左栏浏览串列表，右栏读正文；订阅、看图、发串、回应和本地备份都围绕这套体验展开。

- 平台：Android 7.0 及以上（minSdk 24，targetSdk 35）
- 技术：Kotlin、Jetpack Compose、Material 3
- 当前版本：**1.3.27**
- 许可：MIT

项目由个人维护。实现过程大量借助 AI 编程工具，产品取舍、需求与交付由维护者负责。

> **非官方声明**：七号岛是个人独立开发的第三方客户端，与 X 岛揭示板运营方没有隶属、合作、赞助或授权关系，也不代表站点立场。站内的文字、图片、头像等内容归发布者、原作者与站点所有；本应用只按站点公开接口读取、呈现与提交您自己的操作。内容投诉、举报及账号、饼干问题，请通过站点官方渠道处理。

正式版安装包见 [GitHub Releases](https://github.com/1077DONG/7Isle/releases)，问题反馈请使用 [GitHub Issues](https://github.com/1077DONG/7Isle/issues)。

## 最新正式版 1.3.27

本版为今天发布的正式版，主要带来：

- **新版本检测与统一公告**：优先读取 GitHub Releases 更新清单；GitHub 不可达时用发布串公告提醒；同一版本只自动提示一次，普通公告照常显示。
- **应用内更新**：提供应用内下载并安装、前往发布串最新回复、前往 GitHub Releases 三个选项；下载后校验大小、SHA-256、包名、版本与签名，再交系统安装器确认。
- **安装恢复与稳定性**：系统安装器取消或应用进程被回收后可恢复「继续安装」；公告去重、下载安全与坏缓存清理同步加固。
- **回复体验**：短回应与长编辑器同步发送饼干；首次自动填充默认名字不再作废短回应的失败确认。

历史版本与完整变更见 [GitHub Releases](https://github.com/1077DONG/7Isle/releases)。


## 功能全景

以下按使用场景列出 1.3.27 当前具备的能力；同一功能经多个版本打磨后只写最终形态。

### 宽屏布局

- 按窗口可用宽度分三档：小于 600dp 为底部导航加单栏；600–839dp 为侧边导航加单栏；840dp 及以上为侧边导航加左右双栏。横竖屏切换、分屏与调整窗口时跟随宽度变化。
- 双栏左侧是串列表，右侧是当前串的正文；在左栏点另一条串即可原位切换，不必离开列表。中间分隔条默认比例 42%，可在 30%–70% 之间拖动，松手后记住比例。
- 宽屏的内容宽度可选「标准」「宽松」「全宽」三档，影响平板横屏下的列表与设置页；手机竖屏不受此项影响。

### 阅读与版块

- 浏览版块与时间线；收藏的版块会置顶，版块分组可折叠。时间线可按来源版块隐藏不想看的来源，普通版块页有独立的版规入口。
- 版块、时间线列表可持续下滑加载；点「刷新」后会回到列表顶部并取新内容。已知串号时可用「按串号打开」直接进入。
- 串内支持分页加载、跳页、从较后页补载上一页、只看 PO；第二栏显示已载入回应数，多页串还显示当前页、总页数并支持点按跳页。串内下拉或底部刷新保留当前位置，不会把读到一半的正文弹回顶部。
- 本机记住每串看到哪一楼，以及楼内的滚动偏移；退出后再进入、重新打开应用都可以接着读。
- 点击正文中的 `>>No.xxxx` 会打开引用小窗；小窗中也会标出是否为 PO，里面的图片可以直接点开大图。轻点楼号会把该楼引用插入到回复的光标或选区处，并可撤销。
- 正文里的串号与站内链接在应用内打开，外部链接交给系统浏览器；从串内跳去另一个串后，返回会回到上一个串。
- 显示回应自带标题、PO、管理员、SAGE 与可展开的防剧透内容。串和回应可举报；长按正文可复制正文、串号和链接，或交给浏览器打开、举报。轻点楼号引用，长按楼号只复制串号。

### 订阅与追更

- 可在串内订阅或取消订阅。订阅列表的「+N 新回应」表示自上次进入该串后新增的回应；可以「仅看有更新」、按来源版块筛选，也可在当前分段检索、多选取消订阅或删除记录。
- 可把某一串设为「不再提示新回应」：它仍正常更新回应数，只是不再显示新回应角标与更新强调线；在「静音」分类里可集中查看并恢复，静音名单随备份迁移。
- 订阅分类最多 100 个，可新建、改名、解散，默认分类不能改名或解散但可排序；可拖动分类把手或用上下箭头调整顺序。分类索引可搜索、显示每类条数，并可进入管理；新建、索引与管理入口都在订阅页分类条上。
- 订阅关系保存在订阅 ID 下，与饼干无关；可复制或填回已有 ID、生成新 ID，也可把当前 ID 显示为二维码。换成另一个 ID 后，会逐页加载全部订阅，支持查看进度、停止与稍后继续，可在设置里关闭自动加载。
- 从订阅分类点进串再返回，保留分类、搜索词、来源筛选、仅看有更新和列表位置；离开订阅页后回来则回到「全部」并清空临时筛选。
- 浏览历史与「我的发言」保存在本机；「我的发言」可按站点身份编号筛选，筛选仅在本机完成。

### 发串与回应

- 普通版块可发新串，串内可发回应。短回应面板可切到「带图／长文」编辑器；两者共用一份回应草稿，切换入口不丢，只在本次运行内保留，应用关闭后不恢复，已选图片也不随草稿保存。发新串另有自动留在本机的草稿。
- 退出时如有未发送内容会先确认。回应可选继续写、复制内容、收起（保留草稿）或不保留；发新串可选继续写、复制内容或不保存。空正文退出不弹窗；只选图未写正文也会被算作未发送内容。
- 编辑器可展开填写名字与标题；发帖默认值可预设默认名字、邮箱和上传图片是否加水印。骰子由服务端投掷，可自定上下限，支持 0 和负数；颜文字面板包含站点常用颜文字、自建与收藏，自建条目可设简称，长按可收藏、复制、删除。
- 发送前可选是否确认饼干：开启「发送前选择饼干」时，多块饼干走确认弹层，只显示名称；关闭时仍可在发送框内更换。只要正文、标题、名字与附件未改，无论再次点发送、点重试，还是换到短回应或带图／长文编辑器继续发，都沿用同一次已确认的饼干；改动、丢弃或换串后失效。
- 支持引用插入与撤销，也可一键插入防剧透等站点快捷标记。

### 图片、看图与分享

- 图片加载分为「不加载」「缩略图（默认）」「全图」三档；还可开启仅 Wi-Fi 下加载图片。开启后移动网络下不自动加载配图，但主动打开的大图查看仍会放行。
- 点列表、正文或引用小窗中的图片可进入大图。支持双指缩放、拖动与双击放大或还原；长截图可上下、横向长图可左右滑动浏览，并可缩小到全览。串内图片可左右滑动连续翻看。
- 大图可保存原图到系统相册、复制图片地址，或分享原图；Android 10 及以上保存图片不需要存储权限。
- 列表中的动图只显示首帧并标有 GIF，打开大图后正常播放；正文超长图以可读预览显示并标「长图」。
- 分享通过系统分享面板完成：可分享整串（标题、正文开头与链接）、单条回应（链接带楼层锚点）和原图。应用内没有第三方分享或统计组件。

### 外观与阅读设置

- 深浅模式可选跟随系统、浅色或深色；配色独立于深浅模式，共五套：海青（默认）、晴沙、松烟、夜航、暮紫。每套都有完整的浅色与深色方案，选择后会保存，设置项前有对应色卡。
- 字号可调；正文行间距可选 90%–150%，正文字重可选常规、中黑、偏粗。行间距与字重只作用于正文，不影响标题与标签。
- 各套配色除主色、底色外，还成套调整正文、次色、容器、按钮、错误、边框，以及链接、引用、PO、SAGE、订阅标记等语义色；站点正文里作者自行指定的 HTML 颜色保持原样。

### 本地数据与备份

- 饼干（访问站点的身份凭据）最多保存 5 块：支持手动粘贴、相册图片识别二维码和扫码导入；可命名、写备注、排序、验证、复制、导出二维码内容或删除；可指定用于发言的饼干。仅浏览时通常不需要配置饼干。
- 屏蔽只在本机生效，可按串、按饼干、按时间线的来源版块设置；屏蔽串后会立即从当前列表移除。
- 数据备份可自选要带走的内容：饼干、我的发言、订阅、浏览历史、收藏版块、屏蔽的串、屏蔽的版块、屏蔽的饼干、阅读位置与已读快照、自建颜文字与收藏。偏好设置及功能提示的开关、已看状态会随备份附带，导入时可选择是否一并应用。导入会与现有记录融合，动手前自动保留导入前的本机快照。**备份文件未加密；包含饼干时等同于账号凭据，请勿公开分享。**
- 异常记录仅保存在本机，不包含账号信息，可复制或导出为 TXT；设置里可清理图片缓存。

### 帮助、引导与公告

- 首次使用前须阅读并同意服务条款与隐私说明。之后以一张短欢迎卡可选地了解基本操作，不强制按步骤完成。
- 应用内「使用说明」支持按任务分组与搜索，和欢迎卡、按需提示共用同一套内容。功能提示默认开启，只在第一次遇到相关界面时出现一次，可在「设置 → 引导与提示」关闭；编辑或键盘弹出时不插入提示。使用说明仍可随时查阅。
- 应用内可显示站点公告与应用更新 / 公告提示：站点公告来自社区维护的公告源；新版本检查读取 GitHub Releases，并在 GitHub 不可达时用标记串公告作为兜底。没有常驻后台轮询或系统推送。版规、设置与使用说明都可在应用内查看。

## 获取与安装

本仓库提供源码。正式版 APK 由维护者使用私有发布密钥签名后另行发布，并随发布提供 SHA-256；发布私钥不进入公开仓库。

维护者正式版 APK 的签名证书 SHA-256 指纹为：

`2F:41:47:B9:07:C8:F5:63:E7:8E:02:5F:45:A5:E1:C9:D6:68:E1:14:9E:2B:09:31:9B:D1:C3:44:F4:E9:7F:42`

可用 `apksigner verify --print-certs <apk>` 核对；指纹不符的 APK 不是本项目发布的版本。

从源码自行构建的 APK 使用您自己的签名（或未签名），**无法覆盖安装维护者正式版**，反之亦然。切换前请先在「我的 → 数据备份与迁移」导出备份；备份包含饼干，请妥善保管。

### 下载正式版

请前往 [GitHub Releases](https://github.com/1077DONG/7Isle/releases) 下载维护者签名发布的正式版 APK。每个正式版附有对应版本的更新说明与 SHA-256 校验值，历史版本也可在 Releases 中查看。

## 从源码构建与测试

### 环境

- JDK 17
- Android SDK：Platform 35、Build-Tools 35.0.0（`compileSdk = 35`）
- Gradle 8.10.2（Android Gradle Plugin 8.7.3、Kotlin 2.0.21）
- 仓库自带 Gradle Wrapper（Gradle 8.10.2），无需预先安装 Gradle；也能用本机 Gradle 8.10.x 或 Android Studio 自带的 Gradle。首次运行 Wrapper 需要联网下载对应发行包，之后使用本地缓存。
- 公开仓库不包含维护者的本地发布脚本；直接使用下面的 Gradle 命令构建与测试即可。

在 `qihaodao-android/local.properties` 写入 `sdk.dir=<Android SDK 的绝对路径>`，或设置 `ANDROID_HOME` / `ANDROID_SDK_ROOT`。`local.properties` 已被 `.gitignore` 排除。

已验证环境：Windows + JDK 17 + Gradle 8.10.2 + Android SDK 35。其他平台未逐一验证；构建脚本没有依赖平台特有功能，若遇到路径或换行问题请附完整日志反馈。

### 构建命令

```bash
cd qihaodao-android
export JAVA_HOME=/path/to/jdk-17          # Windows 示例：C:\path\to\jdk-17

./gradlew testDebugUnitTest --tests "com.qihaodao.xdnmb.CoreLogicTest"  # 离线核心测试
./gradlew assembleDebug                         # debug APK
./gradlew assembleRelease                       # release APK；默认未签名
```

Windows PowerShell / cmd 中把 `./gradlew` 换成 `.\gradlew.bat`。也可以在仓库根目录直接运行集成检查：`bash scripts/check.sh`（Windows：`.\scripts\check.ps1`），它会执行离线核心测试并构建 Debug 与未签名 Release。

产物位置（`app/build.gradle.kts` 把构建目录固定到了 `~/.qhd-build/app`，不在工程目录内）：

| 任务 | 产物 |
|---|---|
| `assembleDebug` | `~/.qhd-build/app/outputs/apk/debug/app-debug.apk` |
| `assembleRelease`（默认未签名） | `~/.qhd-build/app/outputs/apk/release/app-release-unsigned.apk` |
| `testDebugUnitTest` 报告 | `~/.qhd-build/app/test-results/testDebugUnitTest/TEST-*.xml` |

想彻底清理时，删除 `~/.qhd-build/app` 即可。

### 持续集成（CI）与本地检查

公开仓在向 `main` 推送、向 `main` 提交 Pull Request 以及手动触发时运行 [`.github/workflows/ci.yml`](.github/workflows/ci.yml)：

- 校验仓库自带的 Gradle Wrapper，使用 JDK 17、Android SDK Platform 35 与 Build-Tools 35.0.0；
- 只执行离线的 `CoreLogicTest`，随后运行 `assembleDebug` 与 `assembleRelease`（默认**未签名**）；
- 将测试报告、Debug APK 与未签名 Release APK 作为 Actions 构建产物保留 7 天；这些 APK 仅用于验证构建，不是维护者签名的正式发布包；
- 不设置 `QHD_TEST_COOKIE`、`QHD_ALLOW_REAL_POST`、签名密码或任何站点凭据，不运行 `LiveApiTest` / `RealPostTest`，也不创建 Release 或写入仓库。

贡献者可在本机用 `bash scripts/check.sh` 或 `.\scripts\check.ps1` 运行同一组检查。Dependabot 每周检查 GitHub Actions 与 Gradle 依赖；其 PR 同样必须通过 CI。贡献与反馈约定见 [`CONTRIBUTING.md`](CONTRIBUTING.md)，安全问题见 [`SECURITY.md`](SECURITY.md)。

### 离线测试与真实站点边界

- `CoreLogicTest`：纯本地逻辑，不联网，是公开 CI 与贡献前应跑的部分：

  ```bash
  ./gradlew testDebugUnitTest --tests "com.qihaodao.xdnmb.CoreLogicTest"
  ```

- 直接运行 `./gradlew testDebugUnitTest` 还包括联网用例：`LiveApiTest` 会向真实站点发只读请求；`RealPostTest` 只有在同时设置 `QHD_ALLOW_REAL_POST=1` 与 `QHD_TEST_COOKIE` 时才会执行，并且只允许向源码中写死的、已获明确授权的专用测试串发一条带时间标记的回复，不会新建串或向其他串发帖。**公开 CI 与贡献测试不要设置 `QHD_TEST_COOKIE`、`QHD_ALLOW_REAL_POST` 或真实饼干**；不要运行联网用例，也不要提交任何真实饼干。
- 请不要对站点做批量抓取、压力测试或自动化发帖；本项目默认不提供自动发帖或轮询。

### 签名自己的构建

公开仓库不包含发布私钥与密码，默认 `./gradlew assembleRelease` 产出未签名 APK，不需要任何私钥。要用自己的证书签名：

1. 生成自己的 keystore（示例；请换成自己的路径与强密码，并妥善备份）：

   ```bash
   mkdir -p qihaodao-android/keystore
   keytool -genkeypair -v -keystore qihaodao-android/keystore/my-release.jks \
     -alias mykey -keyalg RSA -keysize 2048 -validity 10000
   ```

2. 在 `qihaodao-android/keystore/keystore.properties` 填写四项（均必填，没有默认值，也**不要**提交）：

   ```properties
   storeFile=keystore/my-release.jks
   storePassword=<你的 keystore 密码>
   keyAlias=mykey
   keyPassword=<你的密钥密码>
   ```

   `storeFile` 的相对路径按 `qihaodao-android/` 解析。请勿把私钥、`keystore.properties`、密码或含饼干的备份提交到任何地方；仓库的 `.gitignore` 已排除常见签名与构建文件。

3. 显式启用签名后构建：

   ```bash
   cd qihaodao-android
   ./gradlew assembleRelease -PqhdReleaseSigning=true
   # 产物：~/.qhd-build/app/outputs/apk/release/app-release.apk
   ```

   也可以用 `-PqhdSigningProperties=/absolute/path/to/keystore.properties`，或环境变量 `QHD_RELEASE_SIGNING=true` + `QHD_SIGNING_PROPERTIES=<路径>` 指向其他位置的本地配置。开关未开启时 Gradle **不会读取** `keystore.properties`。开启后若配置缺失、字段为空或 keystore 不存在，构建会直接失败，不会回落到任何默认密码。

**维护者正式发布**：维护者在本机用私有签名配置显式开启签名构建正式版，沿用上方的发布证书并校验指纹。`keystore/` 与 `keystore.properties` 只留在维护者本机，绝不进入仓库。

## 权限、隐私与网络边界

本应用没有属于开发者的服务器，也没有开发者账号体系或后端中转。应用不包含广告、统计或第三方推送 SDK，不申请通讯录、位置、麦克风等与功能无关的权限。

### 网络访问

网络请求均为 HTTPS（`usesCleartextTraffic=false`），用于完成您主动发起或需要的功能：

| 地址 | 用途 |
|---|---|
| `www.nmbxd1.com` | 站点与主要接口：版块、串、订阅、图片页面及按您的操作提交发帖、回应等请求 |
| `www.nmbxd.com` | 站内链接与旧域名，会跳转到主域 |
| `api.nmb.best` | 站点返回的官方备用接口域名（若配置） |
| `image.nmb.best` | 站内图片的默认 CDN；实际图片地址由站点内容给出 |
| `nmb.ovear.info/nmb-notice.json` | 社区维护的站点公告源 |
| `github.com/1077DONG/7Isle` | 新版本检测（发布清单）、Release 页面与更新 APK 下载；仅在启动检查、手动检查或您选择下载时访问 |
| `api.github.com` | 发布清单缺失或异常时的 GitHub 版本信息兜底 |
| `objects.githubusercontent.com` | GitHub Release 附件重定向后的 APK / 校验文件下载 |

除上述站点功能与 GitHub 更新检查所必需的请求外，应用不会把您的数据发送给开发者或广告、统计等第三方。更新检查不会发送站点饼干或 GitHub Token。您主动打开外部链接、分享，或被系统分享面板唤起时，由系统浏览器或目标应用处理，不属于本应用自身请求。

### 本地数据

饼干（userhash）、订阅、浏览历史、我的发言、阅读位置、屏蔽名单、颜文字、设置与异常记录只保存在本机。应用关闭了系统备份（`allowBackup=false`），这些数据不会随系统云备份同步，也无法由作者恢复；卸载、清除应用数据或丢失设备后可能永久丢失，重要内容请自行导出备份。

**导出的备份是未加密文件，包含饼干时等同于账号凭据，请勿公开分享或上传到公开 Issue、日志或截图。**

### 权限

| 权限 | 用途 |
|---|---|
| `INTERNET` | 访问站点接口、图片与公告；按您的操作提交发帖、回应等请求 |
| `ACCESS_NETWORK_STATE` | 判断网络状态，用于请求、提示与「仅 Wi-Fi 加载图片」 |
| `CAMERA`（可选） | 仅在您主动使用扫码（如导入饼干二维码）时申请；拒绝后其余功能不受影响 |
| `WRITE_EXTERNAL_STORAGE`（仅 Android 9 及以下，`maxSdkVersion=28`） | 保存原图到系统相册；Android 10 起改用系统 MediaStore，不再申请该权限 |
| `REQUEST_INSTALL_PACKAGES` | 应用内更新下载并校验官方 APK 后调起系统安装器；不会静默安装，Android 8 及以上首次还需在系统设置中允许「安装未知应用」 |

## 反馈与安全

- 问题反馈与功能建议：请先读 [`CONTRIBUTING.md`](CONTRIBUTING.md)，再通过项目的 [GitHub Issues](https://github.com/1077DONG/7Isle/issues) 提交。当前只以 Issues 接收反馈，不征集 PR，也不承诺响应时限。提交前请去掉真实饼干、Cookie、keystore、密码、备份内容与未打码的日志或截图。
- 安全漏洞或凭据泄露：请先读 [`SECURITY.md`](SECURITY.md)，优先使用仓库的[私密漏洞报告](https://github.com/1077DONG/7Isle/security/advisories/new)（Security → Report a vulnerability），不要公开披露可利用细节或真实凭据。提供复现时也不要附上仍有效的真实饼干。
- 若怀疑自己的饼干已泄露：请尽快在站点侧更换或作废饼干，并清理本机备份中的旧值。

## 许可证与致谢

- 除非另有说明，本项目代码以 **MIT License** 发布，版权归 1077DONG 所有；全文见 [`LICENSE`](LICENSE)。
- 第三方库与素材的致谢、许可证提示见 [`NOTICE`](NOTICE)。应用图标 v3 的原始稿由 1077DONG 提供并声明拥有版权，经授权按原轮廓重制；图标等美术素材的权利不因代码开源自动变更，单独再许可或再分发前请与权利人确认。
- 感谢 Oa5pHuB肥哥对本项目各方面、特别是订阅夹部分提出的大量反馈与意见；也感谢 DeepSeek、WorkBuddy 等 AI 编程工具在实现、整理与走查过程中的协助。
- 「X 岛揭示板」及其站点内容、名称与接口归站点与原作者所有，本项目不主张权利。

## 目录

| 路径 | 内容 |
|---|---|
| `qihaodao-android/` | Android 工程：`app/src/main` 为应用源码与资源，`app/src/test` 为单元测试 |
| `LICENSE` / `NOTICE` | 许可证与第三方组件、素材说明 |
| `.github/` | CI 工作流、Issue / PR 模板与 Dependabot 配置 |
| `scripts/` | 贡献者本地检查脚本（离线核心测试 + 构建） |
| `CONTRIBUTING.md` / `SECURITY.md` | 贡献与反馈指南、私密安全报告说明 |

本仓库**不包含**发布签名（`keystore/`、`keystore.properties`）、内部文档、历史交付与构建产物。
