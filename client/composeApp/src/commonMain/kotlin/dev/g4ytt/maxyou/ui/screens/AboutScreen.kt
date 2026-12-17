package dev.g4ytt.maxyou.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import dev.g4ytt.maxyou.ui.components.GroupCard
import dev.g4ytt.maxyou.ui.components.groupRowDivider
import dev.g4ytt.maxyou.ui.components.openUriSafely
import dev.g4ytt.maxyou.ui.theme.Spacing

internal const val APP_VERSION = "0.3.0"

/** "About" screen: what the app is, its version, and the official channel. */
@Composable
internal fun AboutScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = { SubPageBar("О программе", onBack) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.l, vertical = Spacing.l),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Text("MaxYou", style = MaterialTheme.typography.headlineMedium, maxLines = 1)
            Text(
                "Версия $APP_VERSION",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Неофициальный клиент MAX от G4ytt. Лицензия GNU GPLv3.",
                style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Paragraph),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.s),
            )
            val uriHandler = LocalUriHandler.current
            GroupCard(modifier = Modifier.fillMaxWidth()) {
                SupportLink(
                    title = "@MaxYou_Official",
                    text = "Канал MaxYou в Telegram",
                    onClick = { uriHandler.openUriSafely(MAXYOU_CHANNEL) },
                )
            }
        }
    }
}

@Composable
private fun SupportLink(
    title: String,
    text: String,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .groupRowDivider(Spacing.l)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.l, vertical = Spacing.m),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
