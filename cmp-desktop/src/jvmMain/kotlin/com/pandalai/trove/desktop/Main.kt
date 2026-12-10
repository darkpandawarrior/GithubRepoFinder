package com.pandalai.trove.desktop

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.pandalai.trove.shared.App
import com.pandalai.trove.shared.AppContainer
import com.pandalai.trove.shared.data.RoomSavedStore
import com.pandalai.trove.shared.data.buildAppDatabase
import com.pandalai.trove.shared.nav.parseDeepLink
import com.pandalai.trove.shared.platform.PersistentServices
import com.siddharth.kmp.settings.SecureSettingsFactory
import org.jetbrains.skia.Image

fun main(args: Array<String>) =
    application {
        val app =
            AppContainer(
                PersistentServices(
                    platformName = "Desktop (JVM)",
                    savedStore = RoomSavedStore(buildAppDatabase(), "Room 3 on SQLite (~/.trove)"),
                    settings = SecureSettingsFactory().create(),
                    settingsBackend = "AES-GCM file, key beside it (desktop)",
                ),
            )
        // A link as the first argument opens that repository: `run --args="trove://repo/JetBrains/compose-multiplatform"`.
        Window(onCloseRequest = ::exitApplication, title = "Trove", icon = windowIcon()) {
            App(app, initialRoutes = args.firstOrNull()?.let(::parseDeepLink))
        }
    }

/** The window and dock icon, the same gem as the packaged one (`resources/trove.png`, written by scripts/brand/gen_brand.py). */
private fun windowIcon(): BitmapPainter? =
    object {}
        .javaClass.classLoader
        .getResourceAsStream("trove.png")
        ?.use { BitmapPainter(Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap()) }
