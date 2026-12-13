import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

val vortexVersion = rootProject.extra["vortexVersion"] as String

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

// Interface Compose compartilhada com o Android (mesmo código-fonte).
sourceSets["main"].kotlin.srcDir("../ui/src/main/kotlin")

dependencies {
    implementation(project(":core"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.kotlinx.coroutines.swing)
    // Biblioteca nativa do libtorrent somente do sistema em que o pacote é gerado.
    val os = System.getProperty("os.name").lowercase()
    when {
        "windows" in os -> runtimeOnly(libs.libtorrent4j.windows)
        "mac" in os -> runtimeOnly(libs.libtorrent4j.macos)
        else -> runtimeOnly(libs.libtorrent4j.linux)
    }
}

// Versão do app gerada a partir do Gradle.
val generateVersion = tasks.register("generateVersion") {
    val out = layout.buildDirectory.dir("generated/version")
    val v = vortexVersion
    inputs.property("version", v)
    outputs.dir(out)
    doLast {
        val f = out.get().file("app/vortex/desktop/BuildInfo.kt").asFile
        f.parentFile.mkdirs()
        f.writeText("package app.vortex.desktop\n\nobject BuildInfo {\n    const val VERSION = \"$v\"\n}\n")
    }
}
sourceSets["main"].kotlin.srcDir(generateVersion)

compose.desktop {
    application {
        mainClass = "app.vortex.desktop.MainKt"
        jvmArgs += listOf("-Xms64m", "-Xmx768m", "-Dfile.encoding=UTF-8", "-Dsun.stdout.encoding=UTF-8")

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Vortex"
            packageVersion = vortexVersion
            // Só ASCII: o jpackage grava a descrição no .exe sem UTF-8.
            description = "Vortex torrent downloader"
            vendor = "Vortex"
            copyright = "Copyright 2026 Antonio Rafael. MIT License."
            licenseFile.set(rootProject.file("LICENSE"))
            modules("java.naming", "jdk.unsupported", "java.net.http", "java.prefs", "java.management", "jdk.crypto.ec")

            windows {
                iconFile.set(rootProject.file("art/vortex.ico"))
                menuGroup = "Vortex"
                menu = true
                shortcut = true
                dirChooser = true
                perUserInstall = true
                // Fixo para que novas versões atualizem a instalação existente.
                upgradeUuid = "4f7d9a2e-3b1c-4e8a-9d6f-1a2b3c4d5e6f"
                fileAssociation("application/x-bittorrent", "torrent", "Arquivo torrent", rootProject.file("art/vortex.ico"))
            }
            linux {
                iconFile.set(rootProject.file("art/vortex.png"))
                packageName = "vortex"
                debMaintainer = "ald3b4r4n@users.noreply.github.com"
                menuGroup = "Network"
            }
        }
    }
}
