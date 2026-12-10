package com.pandalai.trove.shared.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The three tab icons, drawn as 24dp outlines so the app needs no icon library. Tinted by the navigation bar. */
object TroveIcons {
    val Discover: ImageVector by lazy { outline("Discover", "M10.5 4.5a6 6 0 1 0 0 12a6 6 0 1 0 0-12z M15 15l5 5") }
    val Trove: ImageVector by lazy { outline("Trove", "M7 4H17L21 10L12 20L3 10Z M3 10H21 M7 4L12 10L17 4 M12 10V20") }
    val Settings: ImageVector by lazy {
        outline("Settings", "M4 7h10 M14 7a3 3 0 1 0 6 0a3 3 0 1 0-6 0 M10 17h10 M4 17a3 3 0 1 0 6 0a3 3 0 1 0-6 0")
    }
}

private fun outline(
    name: String,
    path: String,
): ImageVector =
    ImageVector
        .Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
