import com.android.build.api.dsl.SettingsExtension

pluginManagement {
    repositories {
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        maven { url = uri("https://repo.huaweicloud.com/repository/maven/") }
        google()
        mavenCentral()
        maven { url = uri("https://maven.google.com") }
    }
}
plugins {
    id("com.android.settings") version "8.13.0"
}

configure<SettingsExtension> {
    buildToolsVersion = "36.0.0"
    compileSdk = 36
    minSdk = 26
    ndkVersion = "27.0.12077973"
}

rootProject.name = "HPTunnel"
include(":app")

val awgTunnelDir = file("vendor/amneziawg-android/tunnel")
if (!awgTunnelDir.isDirectory || !file("vendor/amneziawg-android/tunnel/build.gradle.kts").isFile) {
    throw GradleException(
        "Official AmneziaWG 3.1 source is missing or incomplete.\n" +
            "Windows PowerShell: ./scripts/prepare-awg31.ps1\n" +
            "Git Bash/macOS/Linux: bash scripts/prepare-awg31.sh\n" +
            "Run the command from the project root (the folder containing settings.gradle.kts), " +
            "then reload Gradle. The incompatible 2.3.7 parser is not used as a fallback."
    )
}
include(":awg-tunnel")
project(":awg-tunnel").projectDir = awgTunnelDir
