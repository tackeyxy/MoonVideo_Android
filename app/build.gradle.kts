import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
val releaseKeystoreFile = rootProject.file(
    keystoreProperties.getProperty("storeFile", "keystore/moonvideo-release.jks")
)
val hasReleaseKeystore = releaseKeystoreFile.exists()
val releaseStorePassword = keystoreProperties.getProperty("storePassword")
    ?: System.getenv("MOONVIDEO_STORE_PASSWORD")
val releaseKeyAlias = keystoreProperties.getProperty("keyAlias")
    ?: System.getenv("MOONVIDEO_KEY_ALIAS")
val releaseKeyPassword = keystoreProperties.getProperty("keyPassword")
    ?: System.getenv("MOONVIDEO_KEY_PASSWORD")

val appPropertiesFile = rootProject.file("moonvideo.properties")
val appProperties = Properties().apply {
    if (appPropertiesFile.exists()) {
        appPropertiesFile.inputStream().use { load(it) }
    }
}

fun configValue(propertyName: String, envName: String, default: String = ""): String {
    return appProperties.getProperty(propertyName)?.trim()?.takeIf { it.isNotEmpty() }
        ?: System.getenv(envName)?.trim()?.takeIf { it.isNotEmpty() }
        ?: default
}

fun String.asBuildConfigString(): String =
    "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val apiBase = configValue(
    "apiBase",
    "MOONVIDEO_API_BASE",
    "http://129.154.52.248:3000"
)
val apiCookie = configValue("apiCookie", "MOONVIDEO_API_COOKIE")
val githubRepo = configValue(
    "githubRepo",
    "MOONVIDEO_GITHUB_REPO",
    "tackeyxy/MoonVideo_Android"
)
val buildingRelease = gradle.startParameter.taskNames.any {
    it.contains("Release", ignoreCase = true)
}
if (buildingRelease) {
    if (!hasReleaseKeystore) {
        throw GradleException(
            "Release 构建需要签名文件：请将 moonvideo-release.jks 放到 keystore/ 并配置 " +
                "keystore.properties（或 MOONVIDEO_* 环境变量）。"
        )
    }
    if (releaseStorePassword.isNullOrBlank() ||
        releaseKeyAlias.isNullOrBlank() ||
        releaseKeyPassword.isNullOrBlank()
    ) {
        throw GradleException(
            "缺少签名口令：请配置 keystore.properties 或 MOONVIDEO_STORE_PASSWORD / " +
                "MOONVIDEO_KEY_ALIAS / MOONVIDEO_KEY_PASSWORD，仓库不提供任何默认口令。"
        )
    }
}

android {
    namespace = "com.moontv.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.moontv.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 10
        versionName = "1.4.0"

        vectorDrawables.useSupportLibrary = true

        buildConfigField("String", "API_BASE", apiBase.asBuildConfigString())
        buildConfigField("String", "API_COOKIE", apiCookie.asBuildConfigString())
        buildConfigField("String", "GITHUB_REPO", githubRepo.asBuildConfigString())
    }

    signingConfigs {
        if (hasReleaseKeystore &&
            !releaseStorePassword.isNullOrBlank() &&
            !releaseKeyAlias.isNullOrBlank() &&
            !releaseKeyPassword.isNullOrBlank()
        ) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (signingConfigs.findByName("release") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/versions/9/previous-compilation-data.bin"
            excludes += "META-INF/DEPENDENCIES"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.navigation:navigation-compose:2.9.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")

    implementation("androidx.media3:media3-exoplayer:1.6.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.6.1")
    implementation("androidx.media3:media3-datasource:1.6.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.6.1")
    implementation("androidx.media3:media3-database:1.6.1")
    implementation("androidx.media3:media3-ui:1.6.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
