package dev.g4ytt.maxyou.ui

import androidx.compose.runtime.Composable
import dev.g4ytt.maxyou.model.DeviceContact

// Desktop has no address book.
@Composable
actual fun rememberDeviceContacts(): List<DeviceContact> = emptyList()
