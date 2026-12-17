package dev.g4ytt.maxyou.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.g4ytt.maxyou.ui.AppIcons
import dev.g4ytt.maxyou.ui.components.Avatar
import dev.g4ytt.maxyou.ui.components.GroupCard

internal class AccountSlots(val active: Int, val labels: List<String?>, val switch: (Int) -> Unit) {
    val otherAccounts = labels.indices.filter { it != active && labels[it] != null }
    val nextAvailable = labels.indices.firstOrNull { it != active && labels[it] == null }
    val visible = (otherAccounts + active).sorted() + listOfNotNull(nextAvailable)
}
internal val LocalAccountSlots = staticCompositionLocalOf<AccountSlots?> { null }

@Composable
internal fun AccountPicker(signedIn: Boolean, demo: Boolean = false, inProfile: Boolean = false) {
    val slots = LocalAccountSlots.current ?: return
    var picker by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    if (inProfile) {
        val next = slots.nextAvailable
        if (slots.otherAccounts.isEmpty() && next != null) {
            ProfileRow(AppIcons.Add, "Добавить аккаунт", cs.primary) { slots.switch(next) }
        } else {
            ProfileRow(AppIcons.Contacts, "Сменить аккаунт", cs.primary) { picker = true }
        }
    } else if (signedIn) {
        GroupCard {
            Row(Modifier.fillMaxWidth().clickable { picker = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Contacts, null, tint = cs.primary)
                Text("Аккаунты", Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
                Text(if (demo) "Демо" else "${slots.otherAccounts.size + 1} из ${slots.labels.size}", color = cs.onSurfaceVariant)
                Icon(AppIcons.ChevronRight, null, tint = cs.onSurfaceVariant)
            }
        }
    } else if (slots.otherAccounts.size == 1) {
        val previous = slots.otherAccounts.single()
        TextButton(onClick = { slots.switch(previous) }) {
            Text("Вернуться в аккаунт «${slots.labels[previous]}»", maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    } else if (slots.active != 0 || slots.otherAccounts.isNotEmpty()) {
        TextButton(onClick = { picker = true }) { Text("Выбрать аккаунт") }
    }
    if (!picker) return
    AlertDialog(
        onDismissRequest = { picker = false },
        title = { Text("Аккаунты") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Чаты, звонки и уведомления обновляются только для выбранного аккаунта. При переключении вход сохраняется.")
                Spacer(Modifier.height(12.dp))
                slots.visible.forEach { index ->
                    val label = slots.labels[index]
                    val current = index == slots.active
                    val name = when {
                        current && demo -> "Деморежим"
                        label != null -> label
                        current -> "Аккаунт ${index + 1}"
                        else -> "Добавить аккаунт"
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = !current) {
                            picker = false
                            slots.switch(index)
                        }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (current || label != null) Avatar(name, null, 36.dp)
                        else Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { Icon(AppIcons.Add, null, tint = cs.primary) }
                        Text(name, Modifier.weight(1f).padding(horizontal = 10.dp), style = MaterialTheme.typography.titleMedium, maxLines = 2,
                            overflow = TextOverflow.Ellipsis, color = if (current || label != null) cs.onSurface else cs.primary)
                        if (current) Icon(AppIcons.CheckCircle, "Выбран", tint = cs.primary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { picker = false }) { Text("Закрыть") } },
    )
}
