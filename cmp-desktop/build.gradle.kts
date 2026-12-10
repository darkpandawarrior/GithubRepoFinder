import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvm()

    sourceSets {
        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(project(":cmp-shared"))
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.pandalai.trove.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Trove"
            packageVersion = "1.0.0"
            macOS { iconFile.set(project.file("appicon/trove.icns")) }
            windows { iconFile.set(project.file("appicon/trove.ico")) }
            linux { iconFile.set(project.file("appicon/trove.png")) }
        }
    }
}
