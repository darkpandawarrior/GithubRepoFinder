package com.pandalai.githubrepofinder.shared.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandalai.githubrepofinder.shared.ui.modules.ModuleSpecs
import com.pandalai.githubrepofinder.shared.ui.modules.ModulesWithoutScreen
import com.pandalai.githubrepofinder.shared.ui.modules.NoConsumerBefore
import com.siddharth.kmp.designsystem.SectionCard
import com.siddharth.kmp.designsystem.StatusPill
import com.siddharth.kmp.designsystem.StatusTone

@Composable
fun ModulesHub(
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenColumn(
        "Toolkit modules",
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
