package com.pandalai.trove.shared.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandalai.trove.shared.ui.modules.ModuleSpecs
import com.pandalai.trove.shared.ui.modules.ModulesWithoutScreen
import com.pandalai.trove.shared.ui.modules.NoConsumerBefore
import com.siddharth.kmp.designsystem.SectionCard
import com.siddharth.kmp.designsystem.StatusPill
import com.siddharth.kmp.designsystem.StatusTone

/** The toolkit proofs: every module Trove uses, each one a live screen. Reached from Settings, About, never from a tab. */
@Composable
fun UnderTheHood(
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenColumn(
        "Under the hood",
        eyebrow = "kmp-toolkit",
        subtitle = "${ModuleSpecs.size} modules, each with a screen that uses it for real",
        modifier = modifier,
    ) {
        ModuleSpecs.forEach { spec ->
            SectionCard(modifier = Modifier.fillMaxWidth().clickable { onOpen(spec.id) }, title = spec.title, subtitle = spec.module) {
                Text(spec.blurb, style = MaterialTheme.typography.bodyMedium)
                if (spec.id in NoConsumerBefore) StatusPill("First real consumer", StatusTone.Info)
            }
        }
        SectionCard(title = "Not here, and why") {
            ModulesWithoutScreen.forEach { (name, why) -> KeyValue(name, why) }
        }
    }
}
