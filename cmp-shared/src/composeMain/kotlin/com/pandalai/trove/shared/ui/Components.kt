package com.pandalai.trove.shared.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandalai.trove.brand.Trove
import com.pandalai.trove.brand.TroveGem
import com.pandalai.trove.brand.figures
import com.pandalai.trove.brand.languageColor
import com.pandalai.trove.shared.data.SavedOps
import com.pandalai.trove.shared.data.SavedRepo
import com.pandalai.trove.shared.format.LanguageShare
import com.pandalai.trove.shared.format.compactCount
import com.pandalai.trove.shared.github.Repo
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.LocalReducedMotion
import com.siddharth.kmp.designsystem.StatusBanner
import com.siddharth.kmp.designsystem.StatusPill
import com.siddharth.kmp.designsystem.StatusTone
import com.siddharth.kmp.offlinesync.OutboxEntry
import com.siddharth.kmp.offlinesync.OutboxStatus
import kotlin.math.roundToInt

/** What a list row needs to know about a repository, whether it came from a search or from the Trove. */
data class RepoRowModel(
    val fullName: String,
    val description: String?,
    val language: String?,
    val stars: Int,
    val forks: Int,
    val kept: Boolean,
    val shelf: String? = null,
    val note: String = "",
)

fun Repo.toRowModel(kept: Boolean) = RepoRowModel(fullName, description, language, stars, forks, kept)

fun SavedRepo.toRowModel() = RepoRowModel(fullName, description, language, stars, forks, kept = true, shelf = shelf, note = note)

/** The owner's initials on a tint taken from the name, standing in for an avatar: nothing is fetched, so nothing leaks. */
@Composable
fun Monogram(
    owner: String,
    modifier: Modifier = Modifier,
    size: Dp = DesignTokens.Size.monogramLg,
) {
    val base = Trove.colors.languageColor(owner)
    Box(
        modifier
            .size(size)
            .clip(DesignTokens.Shape.monogram)
            .background(base.copy(alpha = 0.16f))
            .semantics { contentDescription = "" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            owner.take(2).uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** One repository in a list: monogram, name, two lines of description, then language, stars and forks. */
@Composable
fun RepoRow(
    model: RepoRowModel,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
) {
    val owner = model.fullName.substringBefore('/')
    val name = model.fullName.substringAfter('/')
    Row(
        modifier
            .fillMaxWidth()
            .clip(DesignTokens.Shape.card)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, DesignTokens.Shape.card)
            .clickable(onClick = onClick)
            .padding(DesignTokens.Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.m),
        verticalAlignment = Alignment.Top,
    ) {
        Monogram(owner)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
            Text(owner, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            model.description?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (model.note.isNotBlank()) {
                Text(
                    "Note: ${model.note.lineSequence().first()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Trove.colors.keep,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                model.language?.let { LanguageDot(it) }
                Text("${compactCount(model.stars)} stars", style = MaterialTheme.typography.labelMedium.figures())
                Text("${compactCount(model.forks)} forks", style = MaterialTheme.typography.labelMedium.figures())
            }
            model.shelf?.let { TagShelf(it) }
            footer?.invoke()
        }
        when {
            trailing != null -> trailing()
            model.kept -> KeptMark()
        }
    }
}

/** The kept marker in lists: a small filled gem. Words for screen readers, since the gem is the only cue. */
@Composable
fun KeptMark(modifier: Modifier = Modifier) {
    TroveGem(modifier.size(22.dp, 18.dp).semantics { contentDescription = "Kept in your Trove" })
}

@Composable
fun TagShelf(name: String) {
    Text(
        name,
        style = MaterialTheme.typography.labelSmall,
        color = Trove.colors.onKeepContainer,
        modifier =
            Modifier
                .clip(DesignTokens.Shape.badge)
                .background(Trove.colors.keepContainer)
                .padding(horizontal = DesignTokens.Spacing.s, vertical = DesignTokens.Spacing.xxs),
    )
}

@Composable
fun LanguageDot(language: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(Trove.colors.languageColor(language)))
        Text(language, style = MaterialTheme.typography.labelMedium)
    }
}

/** A labelled number. The figure is in the mono face; [label] sits under it. */
@Composable
fun Stat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier.widthIn(min = 72.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge.figures(), maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The language bar: segments sized by share, growing from the left over the slow motion step (a snap under reduced
 * motion), with a legend that names every segment so colour is never the only signal.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguageBar(
    shares: List<LanguageShare>,
    modifier: Modifier = Modifier,
) {
    if (shares.isEmpty()) return
    val reduced = LocalReducedMotion.current
    val grow = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            grow.animateTo(
                1f,
                com.siddharth.kmp.designsystem
                    .motionTween(reduced, DesignTokens.Motion.SLOW_MS),
            )
        }
    }
    val summary = shares.joinToString(", ") { "${it.name} ${it.percent.roundToInt()} percent" }
    Column(
        modifier.semantics {
            contentDescription = "Languages: $summary"
        },
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(DesignTokens.Size.barTrackHeight)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            shares.forEach { share ->
                val color = if (share.name == "Other") MaterialTheme.colorScheme.outline else Trove.colors.languageColor(share.name)
                Box(
                    Modifier
                        .weight(
                            share.percent.coerceAtLeast(0.5f) * grow.value.coerceAtLeast(0.001f),
                        ).height(DesignTokens.Size.barTrackHeight)
                        .background(color),
                )
            }
            // The unfilled remainder while the bar grows; zero-width once it is full.
            Box(Modifier.weight((1f - grow.value).coerceAtLeast(0.001f) * 100f))
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.m),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            shares.forEach { share ->
                val color = if (share.name == "Other") MaterialTheme.colorScheme.outline else Trove.colors.languageColor(share.name)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                    Text(share.name, style = MaterialTheme.typography.labelMedium)
                    Text(
                        "${formatPercent(share.percent)}%",
                        style = MaterialTheme.typography.labelMedium.figures(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun formatPercent(p: Float): String = if (p < 1f) "<1" else p.roundToInt().toString()

// ---- Sync ----

/** What a kept repository's sync chip says. Saving, shelving and noting are device-only and never wait. */
enum class SyncChipState { ON_DEVICE, WAITING, SET_ASIDE }

/** Only star and unstar ever wait for GitHub, so only they can make a repository "waiting" or "set aside". */
fun syncChipFor(
    repo: SavedRepo,
    entries: List<OutboxEntry>,
): SyncChipState {
    val star = entries.filter { it.op.entityId == repo.fullName && (it.op.kind == SavedOps.STAR || it.op.kind == SavedOps.UNSTAR) }
    return when {
        star.any { it.status == OutboxStatus.DEAD } -> SyncChipState.SET_ASIDE
        star.isNotEmpty() -> SyncChipState.WAITING
        else -> SyncChipState.ON_DEVICE
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SyncChips(
    repo: SavedRepo,
    entries: List<OutboxEntry>,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
    ) {
        when (syncChipFor(repo, entries)) {
            SyncChipState.ON_DEVICE -> StatusPill("On this device", StatusTone.Neutral)
            SyncChipState.WAITING -> StatusPill("Waiting for GitHub", StatusTone.Warning)
            SyncChipState.SET_ASIDE -> StatusPill("Set aside", StatusTone.Danger)
        }
        if (repo.starred) StatusPill("Starred", StatusTone.Info)
    }
}

/**
 * The outbox strip, in the pattern of the field-ops sample: a status pill, a count in plain words, and the one action.
 * Shown only while a star is waiting or set aside; device-only changes never put it on screen.
 */
@Composable
fun SyncStrip(
    entries: List<OutboxEntry>,
    onSync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val star = entries.filter { it.op.kind == SavedOps.STAR || it.op.kind == SavedOps.UNSTAR }
    if (star.isEmpty()) return
    val dead = star.count { it.status == OutboxStatus.DEAD }
    val waiting = star.size - dead
    StatusBanner(
        message = if (waiting > 0) "Needs a token and a connection" else "GitHub refused these stars",
        tone = if (dead > 0) StatusTone.Danger else StatusTone.Warning,
        modifier = modifier,
        title = if (dead > 0) "Set aside" else "Waiting",
        badge = if (dead > 0) "$dead set aside" else "$waiting waiting",
        actionLabel = "Sync now",
        onAction = onSync,
    )
}

/** A thin horizontal bar for relative size, growing over the slow step (a snap under reduced motion). */
@Composable
fun RelativeBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val reduced = LocalReducedMotion.current
    val grow = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(fraction) {
        if (!reduced) {
            grow.animateTo(
                1f,
                com.siddharth.kmp.designsystem
                    .motionTween(reduced, DesignTokens.Motion.SLOW_MS),
            )
        } else {
            grow.snapTo(1f)
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(Modifier.fillMaxWidth((fraction * grow.value).coerceIn(0.02f, 1f)).height(4.dp).background(color))
    }
}
