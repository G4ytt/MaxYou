package dev.g4ytt.maxyou.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.dp
import dev.g4ytt.maxyou.ui.components.openUriSafely
import io.ktor.http.Url

internal data class LinkReview(val host: String, val warning: String?, val blocked: Boolean = false)

/** Local inspection only: neither the target nor a reputation service is contacted. */
internal fun reviewLink(raw: String): LinkReview {
    fun blocked() = LinkReview("Ссылка заблокирована", "Неподдерживаемый или некорректный адрес", true)
    if (raw.any { it.isISOControl() || it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069' || it == '\\' }) return blocked()
    if (raw.startsWith("mailto:", true)) return LinkReview("Электронная почта", null)
    if (raw.startsWith("tel:", true)) return LinkReview("Номер телефона", null)
    if (!raw.startsWith("https://", true) && !raw.startsWith("http://", true)) return blocked()
    val address = raw.substringAfter("://").takeWhile { it != '/' && it != '?' && it != '#' }
    if (address.isEmpty() || address.any { it.isWhitespace() || it == '%' }) return blocked()
    val host = runCatching { Url(raw).host.lowercase() }.getOrNull()?.takeIf { it.isNotBlank() } ?: return blocked()
    val warning = when {
        '@' in address -> "Адрес содержит данные перед @. Проверьте настоящий домен."
        raw.startsWith("http:", true) -> "Соединение с сайтом не зашифровано."
        host.contains("xn--") || address.any { it.code > 127 } -> "В домене есть символы, похожие на другие буквы. Проверьте написание."
        host.all { it.isDigit() || it == '.' } || ':' in host -> "Вместо домена указан IP-адрес."
        host in setOf("bit.ly", "tinyurl.com", "clck.ru", "t.co", "goo.gl", "vk.cc", "is.gd") -> "Короткая ссылка скрывает конечный адрес."
        else -> null
    }
    return LinkReview(host, warning)
}

@Composable
internal fun ExternalLinks(enabled: Boolean, content: @Composable () -> Unit) {
    val system = LocalUriHandler.current
    var pending by remember { mutableStateOf<String?>(null) }
    val handler = remember(system, enabled) {
        object : UriHandler {
            override fun openUri(uri: String) {
                val review = reviewLink(uri)
                if (enabled || review.blocked) pending = uri else system.openUriSafely(uri)
            }
        }
    }
    CompositionLocalProvider(LocalUriHandler provides handler, content = content)
    pending?.let { url ->
        val review = remember(url) { reviewLink(url) }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(if (review.blocked) review.host else "Открыть ссылку?") },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    if (!review.blocked) Text(review.host, style = MaterialTheme.typography.titleMedium)
                    review.warning?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    SelectionContainer { Text(url, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                if (!review.blocked) TextButton(onClick = { pending = null; system.openUriSafely(url) }) { Text("Открыть") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Отмена") } },
        )
    }
}
