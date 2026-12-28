pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io") {
            content { includeGroupByRegex("com\\.github\\.HaoZai000.*") }
        }
    }
}

rootProject.name = "Glaze"
include(":app")

// 本地源码复合构建：零改动上游 SoftGlass 与 NexioUI 仓库
includeBuild("../third_party/SoftGlass-main") {
    dependencySubstitution {
        substitute(module("com.github.HaoZai000.SoftGlass:softglass")).using(project(":"))
    }
}
includeBuild("../third_party/NexioUI-main") {
    dependencySubstitution {
        substitute(module("com.github.HaoZai000.NexioUI:nexioui")).using(project(":nexioui"))
    }
}
