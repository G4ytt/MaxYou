package dev.g4ytt.maxyou.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.g4ytt.maxyou.R
import dev.g4ytt.maxyou.ui.theme.isLightTheme
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** No text goes into URLs or intents. The model download starts only after confirmation. */
private suspend fun <T> Task<T>.resultOrThrow(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        if (continuation.isActive) {
            if (task.isSuccessful) continuation.resume(task.result)
            else continuation.resumeWithException(task.exception ?: IllegalStateException("Отменено"))
        }
    }
}

private suspend fun translateLocally(text: String, preferred: String): String {
    val detector = LanguageIdentification.getClient()
    val tag = try { detector.identifyLanguage(text).resultOrThrow() } finally { detector.close() }
    val source = TranslateLanguage.fromLanguageTag(tag) ?: return "Язык не распознан. Попробуйте более длинное сообщение."
    val target = when {
        source != preferred -> preferred
        source == TranslateLanguage.RUSSIAN -> TranslateLanguage.ENGLISH
        else -> TranslateLanguage.RUSSIAN
    }
    val translator = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build())
    try {
        translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).resultOrThrow()
        return translator.translate(text).resultOrThrow()
    } finally {
        translator.close()
    }
}

@Composable
internal fun TranslationDialog(message: String, dismiss: () -> Unit) {
    var running by remember(message) { mutableStateOf(false) }
    var result by remember(message) { mutableStateOf<String?>(null) }
    var error by remember(message) { mutableStateOf<String?>(null) }
    if (running) LaunchedEffect(message) {
        try {
            result = withTimeoutOrNull(120_000L) { translateLocally(message, TranslateLanguage.RUSSIAN) }
            if (result == null) error = "Не удалось дождаться загрузки языковой модели."
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "Перевод недоступен. Проверьте сеть и наличие сервисов Google Play."
        } finally {
            running = false
        }
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Перевод сообщения") },
        text = {
            Column(Modifier.heightIn(max = 410.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (running) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Подготовка языковых моделей и перевод…")
                } else if (result != null) {
                    SelectionContainer { Text(result.orEmpty(), style = MaterialTheme.typography.bodyLarge) }
                    Image(painterResource(if (isLightTheme()) R.drawable.translate_color else R.drawable.translate_white), "Powered by Google Translate")
                } else {
                    Text("Перевод на русский, а с русского — на английский. Текст обрабатывается на устройстве. При первом запуске Google скачает языковые модели, на это может уйти несколько десятков МБ.")
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            if (!running && result == null) TextButton(onClick = { error = null; running = true }) { Text("Перевести с Google") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text(if (running) "Отмена" else "Закрыть") } },
    )
}
