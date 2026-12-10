package com.pandalai.trove.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandalai.trove.shared.github.Repo
import com.siddharth.kmp.common.formatGrouped
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.PageHeader

/** A scrolling screen body under a [PageHeader]. Every screen uses it so the spacing is one decision. */
@Composable
fun ScreenColumn(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    actions: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(DesignTokens.Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.m),
    ) {
        PageHeader(title = title, eyebrow = eyebrow, subtitle = subtitle, actions = actions)
        content()
    }
}

@Composable
fun KeyValue(
    key: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(key, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp))
    }
}

/** The widest the content column grows: the Material expanded-window breakpoint. Wider windows centre one column of this width. */
val ContentMaxWidth = 840.dp

fun Int.grouped(): String = toDouble().formatGrouped()

fun Repo.summary(): String = listOfNotNull(language, "${stars.grouped()} stars", "${forks.grouped()} forks").joinToString("  ·  ")
