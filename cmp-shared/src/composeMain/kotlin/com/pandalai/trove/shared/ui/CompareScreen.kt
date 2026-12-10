package com.pandalai.trove.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pandalai.trove.brand.figures
import com.pandalai.trove.shared.AppContainer
import com.pandalai.trove.shared.data.CompareRow
import com.pandalai.trove.shared.data.MaxCompare
import com.pandalai.trove.shared.data.MinCompare
import com.pandalai.trove.shared.data.SavedRepo
import com.pandalai.trove.shared.data.compare
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.PageHeader

private val LabelWidth = 112.dp
private val ColumnWidth = 168.dp

/** Two or three kept repositories side by side. Reads only from the kept copies, so it works with no connection. */
@Composable
fun CompareScreen(
    app: AppContainer,
    names: List<String>,
    modifier: Modifier = Modifier,
) {
    val saved by remember { app.store.observeSaved() }.collectAsState(initial = emptyList())
    val repos = remember(saved, names) { names.mapNotNull { n -> saved.firstOrNull { it.fullName == n } } }
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(DesignTokens.Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.m),
    ) {
        PageHeader(
            title = "Compare",
            eyebrow = "From your Trove",
            subtitle = "The best value in a row is marked in words as well as colour.",
        )
        if (repos.size !in MinCompare..MaxCompare) {
            Notice("Pick two or three kept repositories.", "Some of the ones you chose are no longer in your Trove.")
        } else {
            CompareTableView(repos)
        }
    }
}

@Composable
private fun CompareTableView(repos: List<SavedRepo>) {
    val table = remember(repos) { compare(repos) }
    Column(Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
        Row {
            Text("", Modifier.width(LabelWidth))
            repos.forEach { repo ->
                Column(
                    Modifier.width(ColumnWidth).padding(end = DesignTokens.Spacing.s),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                ) {
                    Monogram(repo.fullName.substringBefore('/'))
                    Text(repo.fullName.substringAfter('/'), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(
                        repo.fullName.substringBefore('/'),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        val maxStars = repos.maxOf { it.stars }.coerceAtLeast(1)
        val maxForks = repos.maxOf { it.forks }.coerceAtLeast(1)
        table.rows.forEach { row ->
            Row(Modifier.background(MaterialTheme.colorScheme.surface).padding(vertical = DesignTokens.Spacing.s)) {
                Text(
                    row.label,
                    Modifier.width(LabelWidth).padding(start = DesignTokens.Spacing.s),
                    style = MaterialTheme.typography.labelLarge,
                )
                row.cells.forEachIndexed { i, cell ->
                    val fraction =
                        when (row.label) {
                            "Stars" -> repos[i].stars / maxStars.toFloat()
                            "Forks" -> repos[i].forks / maxForks.toFloat()
                            else -> null
                        }
                    Cell(row, i, cell, fraction)
                }
            }
        }
        if (table.commonTopics.isEmpty()) {
            Text("These share no topics.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Cell(
    row: CompareRow,
    index: Int,
    text: String,
    fraction: Float?,
) {
    val leads = index in row.leaders
    val spoken = if (leads) "$text, ${row.leaderWord}" else text
    Column(
        Modifier.width(ColumnWidth).padding(end = DesignTokens.Spacing.s).semantics(mergeDescendants = true) {
            contentDescription =
                "${row.label}: $spoken"
        },
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium.let { if (row.label in NUMERIC) it.figures() else it },
            fontWeight = if (leads) FontWeight.Bold else FontWeight.Normal,
            color = if (leads) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (leads) Text(row.leaderWord.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        if (fraction != null) RelativeBar(fraction, Modifier.fillMaxWidth())
    }
}

private val NUMERIC = setOf("Stars", "Forks", "Open issues")
