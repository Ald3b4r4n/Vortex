import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.mp)
}

val appVersion = rootProject.extra["appVersion"] as String

kotlin {
    jvmToolchain(17)
    sourceSets["main"].kotlin.srcDir("../shared/src/main/kotlin")
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.coroutines.core)
    implementation(libs.coroutines.swing)
    implementation(libs.libtorrent4j)
    implementation(libs.libtorrent4j.windows)
    implementation(libs.libtorrent4j.linux)
    implementation(libs.libtorrent4j.macos)
}

compose.desktop {
    application {
        mainClass = "app.vortex.desktop.MainKt"
        jvmArgs += listOf("-Xmx512m", "-Dfile.encoding=UTF-8")

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb, TargetFormat.Dmg)
            packageName = "Vortex"
            packageVersion = appVersion
            description = "Vortex - baixador de torrents rápido e elegante"
            vendor = "Vortex"
            copyright = "© 2026 Vortex. Licença MIT."
            includeAllModules = true

            windows {
                iconFile.set(project.file("icons/vortex.ico"))
                menuGroup = "Vortex"
                shortcut = true
                menu = true
                dirChooser = true
                perUserInstall = true
                upgradeUuid = "6f1c2a8e-5b9d-4e6a-9c3f-2d7b8e1a4c50"
            }
            linux {
                iconFile.set(project.file("icons/vortex.png"))
                shortcut = true
            }
            macOS {
                bundleID = "app.vortex.desktop"
            }
        }
    }
}
