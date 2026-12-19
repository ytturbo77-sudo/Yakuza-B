plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    id("org.jetbrains.compose") version "1.13.0"
}

kotlin {
    jvmToolchain(21)
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.kotlinx.coroutines.core)

    // Real Chromium Embedded Framework (CEF / JCEF) engine for Linux desktop
    implementation("me.friwi:jcefmaven:152.0.6")

    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "com.yakuzab.desktop.MainKt"
        nativeDistributions {
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Deb,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.AppImage,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe,
            )
            packageName = "YakuzaB"
            packageVersion = "1.0.0"
            description = "Yakuza B Cross-Platform Privacy Browser"
            vendor = "Yakuza B"
            linux {
                packageName = "yakuzab"
                debMaintainer = "maintainers@yakuzab.local"
                menuGroup = "Network;WebBrowser"
                shortcut = true
            }
            windows {
                menuGroup = "Yakuza B"
                shortcut = true
                upgradeUuid = "8d3e4f12-9b4a-4c88-a7c1-2f5e6d7a8b9c"
            }
        }
    }
}
