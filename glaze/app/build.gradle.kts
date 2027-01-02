import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use(::load)
    }
}

val syncPropsFile = rootProject.file("sync.properties")
val syncProps = Properties().apply {
    if (syncPropsFile.exists()) {
        syncPropsFile.inputStream().use(::load)
    }
}

fun quoteForBuildConfig(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "").replace("\r", "") + "\""

val syncGithubRepo = syncProps.getProperty("github.repo")?.trim()?.ifEmpty { "AwakeningIce/glaze-cloud" }
    ?: "AwakeningIce/glaze-cloud"
val syncGithubBranch = syncProps.getProperty("github.branch")?.trim()?.ifEmpty { "main" } ?: "main"
val syncGithubToken = syncProps.getProperty("github.token")?.trim().orEmpty()
val syncGiteeRepo = syncProps.getProperty("gitee.repo")?.trim()?.ifEmpty { "AwakeningIce/glaze-cloud" }
    ?: "AwakeningIce/glaze-cloud"
val syncGiteeBranch = syncProps.getProperty("gitee.branch")?.trim()?.ifEmpty { "master" } ?: "master"
val syncGiteeToken = syncProps.getProperty("gitee.token")?.trim().orEmpty()

android {
    namespace = "com.snuff.glaze"
    // 下游 Android 工程 compileSdk ≥ 37.1，本机已安装 37.2
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.snuff.glaze"
        minSdk = 26
        targetSdk = 36
        versionCode = 72
        versionName = "beta-0.59"

        // 公开包默认不包含任何私有同步令牌
        buildConfigField("String", "BUILTIN_GITHUB_REPO", quoteForBuildConfig("AwakeningIce/glaze-cloud"))
        buildConfigField("String", "BUILTIN_GITHUB_BRANCH", quoteForBuildConfig("main"))
        buildConfigField("String", "BUILTIN_GITHUB_TOKEN", quoteForBuildConfig(""))
        buildConfigField("String", "BUILTIN_GITEE_REPO", quoteForBuildConfig("AwakeningIce/glaze-cloud"))
        buildConfigField("String", "BUILTIN_GITEE_BRANCH", quoteForBuildConfig("master"))
        buildConfigField("String", "BUILTIN_GITEE_TOKEN", quoteForBuildConfig(""))
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "BUILTIN_GITHUB_REPO", quoteForBuildConfig(syncGithubRepo))
            buildConfigField("String", "BUILTIN_GITHUB_BRANCH", quoteForBuildConfig(syncGithubBranch))
            buildConfigField("String", "BUILTIN_GITHUB_TOKEN", quoteForBuildConfig(syncGithubToken))
            buildConfigField("String", "BUILTIN_GITEE_REPO", quoteForBuildConfig(syncGiteeRepo))
            buildConfigField("String", "BUILTIN_GITEE_BRANCH", quoteForBuildConfig(syncGiteeBranch))
            buildConfigField("String", "BUILTIN_GITEE_TOKEN", quoteForBuildConfig(syncGiteeToken))
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // 显式置空，确保公开发布到 GitHub / Gitee Releases 的 APK 绝不泄露令牌
            buildConfigField("String", "BUILTIN_GITHUB_TOKEN", quoteForBuildConfig(""))
            buildConfigField("String", "BUILTIN_GITEE_TOKEN", quoteForBuildConfig(""))
        }
        create("personalRelease") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            // 仅自用变体注入本机 sync.properties（严禁上传至公开 Release）
            buildConfigField("String", "BUILTIN_GITHUB_REPO", quoteForBuildConfig(syncGithubRepo))
            buildConfigField("String", "BUILTIN_GITHUB_BRANCH", quoteForBuildConfig(syncGithubBranch))
            buildConfigField("String", "BUILTIN_GITHUB_TOKEN", quoteForBuildConfig(syncGithubToken))
            buildConfigField("String", "BUILTIN_GITEE_REPO", quoteForBuildConfig(syncGiteeRepo))
            buildConfigField("String", "BUILTIN_GITEE_BRANCH", quoteForBuildConfig(syncGiteeBranch))
            buildConfigField("String", "BUILTIN_GITEE_TOKEN", quoteForBuildConfig(syncGiteeToken))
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

    androidResources {
        noCompress += listOf("mp4", "ogg", "m4a", "u8", "bin", "mesh", "rgba16f", "z")
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.nexioui)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)
}
