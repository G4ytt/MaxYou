package dev.g4ytt.maxyou

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.g4ytt.maxyou.data.Prefs
import dev.g4ytt.maxyou.net.MaxClient
import dev.g4ytt.maxyou.ui.App
import dev.g4ytt.maxyou.ui.AppViewModel

/**
 * Desktop entry point. Reuses the same shared [App] composable and [AppViewModel]
 * as Android — only the storage backend and window host differ.
 */
fun main() =
    application {
        val prefs = Prefs(DesktopStorage())
        val viewModel = AppViewModel(prefs, MaxClient())

        Window(
            onCloseRequest = ::exitApplication,
            title = "MaxYou",
            state = rememberWindowState(width = 420.dp, height = 720.dp),
        ) {
            App(viewModel)
        }
    }
