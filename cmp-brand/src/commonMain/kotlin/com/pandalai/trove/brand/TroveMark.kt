package com.pandalai.trove.brand

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp

private val GemPaths: List<Pair<Path, Color>> =
    WordmarkData.FACETS.map { (points, argb) -> facetPath(points) to Color(argb) }

private fun facetPath(points: String): Path =
    Path().apply {
        points.split(' ').forEachIndexed { i, pair ->
            val (x, y) = pair.split(',').map { it.toFloat() }
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

// The gem's bounding box inside its 108 by 108 viewport.
private const val GemLeft = 28f
private const val GemTop = 33f
private const val GemWidth = 52f
private const val GemHeight = 42f

private fun DrawScope.drawGem(
    width: Float,
    outline: Color?,
) {
    val s = width / GemWidth
    translate(-GemLeft * s, -GemTop * s) {
        scale(s, s, pivot = Offset.Zero) {
            if (outline == null) {
                GemPaths.forEach { (path, color) -> drawPath(path, color) }
            } else {
                GemPaths.forEach { (path, _) -> drawPath(path, outline, style = Stroke(width = 2.2f)) }
            }
        }
    }
}

/**
 * The gem. [filled] false draws it as an outline in [outlineColor] (the unkept state); true draws the five gold facets.
 */
@Composable
fun TroveGem(
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    outlineColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Canvas(modifier.aspectRatio(GemWidth / GemHeight)) {
        drawGem(size.width, if (filled) null else outlineColor)
    }
}

/** The "trove" wordmark: the letters in [ink] and the gem for the "o". Sized by [height]. */
@Composable
fun TroveWordmark(
    height: Dp,
    modifier: Modifier = Modifier,
    ink: Color = MaterialTheme.colorScheme.onSurface,
) {
    val letters = remember { PathParser().parsePathString(WordmarkData.LETTERS).toPath() }
    val ratio = WordmarkData.VIEW_W / WordmarkData.VIEW_H
    Canvas(modifier.height(height).aspectRatio(ratio)) {
        val s = size.height / WordmarkData.VIEW_H
        scale(s, s, pivot = Offset.Zero) {
            translate(-WordmarkData.VIEW_X, -WordmarkData.VIEW_Y) {
                drawPath(letters, ink)
                translate(WordmarkData.GEM_DX, WordmarkData.GEM_DY) {
                    scale(WordmarkData.GEM_SCALE, WordmarkData.GEM_SCALE, pivot = Offset.Zero) {
                        GemPaths.forEach { (path, color) -> drawPath(path, color) }
                    }
                }
            }
        }
    }
}
