import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

/**
 * 发布签名是显式的本地选择，默认不签、不读取任何私钥配置：
 *
 * - 不传开关：release 不配置签名，产物是 app-release-unsigned.apk；
 *   不读取 keystore.properties，也不需要或内置任何密码。
 * - 签名构建：传入 `-PqhdReleaseSigning=true`（或环境变量
 *   QHD_RELEASE_SIGNING=true），默认读取 `keystore/keystore.properties`。
 *   也可以用 `-PqhdSigningProperties=<路径>` 或环境变量 QHD_SIGNING_PROPERTIES
 *   指向其他位置的本地配置。storeFile / storePassword / keyAlias / keyPassword
 *   均必填，storeFile 相对路径按工程根解析；缺文件、缺字段或 keystore 不存在时
 *   构建直接失败，绝不静默回落到别的证书或默认密码。该配置文件不可提交。
 *
 * 读取签名配置放在这里而不是 android{} 里，是因为 android{} 内部的 `java`
 * 会被解析成 java 扩展，写 java.util.Properties 会编译不过。
 */
val releaseSigningRequested: Boolean =
    (providers.gradleProperty("qhdReleaseSigning").orNull
        ?: providers.environmentVariable("QHD_RELEASE_SIGNING").orNull)
        ?.equals("true", ignoreCase = true) == true

val releaseSigningPropertiesFile: File = rootProject.file(
    providers.gradleProperty("qhdSigningProperties").orNull?.takeIf { it.isNotBlank() }
        ?: providers.environmentVariable("QHD_SIGNING_PROPERTIES").orNull?.takeIf { it.isNotBlank() }
        ?: "keystore/keystore.properties"
)

val releaseKeystoreProperties: Properties? = if (releaseSigningRequested) {
    val f: File = releaseSigningPropertiesFile
    require(f.isFile) {
        "已启用发布签名（-PqhdReleaseSigning=true / QHD_RELEASE_SIGNING=true），但找不到签名配置：${f.path}。" +
            "公开构建请去掉该开关，即得到未签名 release；" +
            "官方发布请确认本机 keystore/keystore.properties 存在；自签请按 README 准备本地签名配置。"
    }
    Properties().apply { f.inputStream().use { stream -> load(stream) } }
} else {
    null
}

/** 读取必填签名项；没有硬编码默认值。密码类字段不 trim，避免改动原值。 */
fun signingProperty(name: String, trim: Boolean = true): String {
    val raw = releaseKeystoreProperties?.getProperty(name)
    val value = (if (trim) raw?.trim() else raw)?.takeIf { it.isNotBlank() }
        ?: error(
            "签名配置 ${releaseSigningPropertiesFile.path} 缺少必填项 $name；" +
                "本项目不提供默认密码，请在本机 keystore.properties 中填写。"
        )
    return value
}

android {
    namespace = "com.qihaodao.xdnmb"
    compileSdk = 35

    /**
     * 构建产物固定在用户目录下的 ~/.qhd-build/app，不写进仓库。
     *
     * 这样构建缓存、测试报告与 APK 不会污染工作树，也避免工作区路径包含
     * 非 ASCII 字符时部分构建工具或测试进程出现命令行字符集问题。
     */
    layout.buildDirectory.set(
        File(System.getProperty("user.home"), ".qhd-build/app")
    )

    defaultConfig {
        applicationId = "com.qihaodao.xdnmb"
        minSdk = 24
        targetSdk = 35
        versionCode = 101
        versionName = "1.3.21"
        resourceConfigurations += listOf("zh", "en")
    }

    signingConfigs {
        if (releaseSigningRequested) {
            create("releaseLocal") {
                // 只有显式启用时才创建/读取；证书文件与密码都只留在本机。
                val keystoreFile: File = rootProject.file(signingProperty("storeFile"))
                require(keystoreFile.isFile) {
                    "签名配置指向的 keystore 不存在：${keystoreFile.path}（相对路径按工程根 $rootDir 解析）。"
                }
                storeFile = keystoreFile
                storePassword = signingProperty("storePassword", trim = false)
                keyAlias = signingProperty("keyAlias")
                keyPassword = signingProperty("keyPassword", trim = false)
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // 默认不签；只有显式开关才使用本地签名配置。
            // 维护者正式发布时同样以 -PqhdReleaseSigning=true 启用私有发布证书。
            if (releaseSigningRequested) {
                signingConfig = signingConfigs.getByName("releaseLocal")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-opt-in=kotlin.RequiresOptIn")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/INDEX.LIST"
            )
        }
    }

    lint {
        abortOnError = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    tasks.withType<Test>().configureEach {
        // 真实发帖之类的用例需要看到 println 才能拿到串号
        testLogging {
            showStandardStreams = true
            events("passed", "skipped", "failed")
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    // 看着像多余（MainActivity 是 ComponentActivity，不用 AppCompat），
    // 但 themes.xml 里两个主题都继承 Theme.AppCompat.*，
    // 去掉就得重做主题体系（含日夜切换和扫码界面样式），只省几十 KB，不划算，保留。
    implementation("androidx.appcompat:appcompat:1.7.0")

    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    // 三档宽度断点是自己在 AppRoot 用 BoxWithConstraints 算的，没用 WindowSizeClass，故不引这个库。
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.datastore:datastore-preferences:1.1.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-gif:2.7.0")

    implementation("com.google.zxing:core:3.5.3")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

    // 网页登录取饼干用的是系统自带的 android.webkit.WebView，
    // 不需要 androidx.webkit —— 原先加了但从没被引用，R8 每次打包都把它整个删掉（132 个类）。

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
