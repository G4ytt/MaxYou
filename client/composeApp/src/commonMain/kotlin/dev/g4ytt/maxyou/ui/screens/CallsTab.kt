package dev.g4ytt.maxyou.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.g4ytt.maxyou.ui.*
import dev.g4ytt.maxyou.ui.components.*
import dev.g4ytt.maxyou.ui.theme.isLightTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CallsTab(state: AppState, vm: AppViewModel, padding: PaddingValues) {
    val cs = MaterialTheme.colorScheme
    var picker by remember { mutableStateOf(false) }
    var clear by remember { mutableStateOf(false) }
    val users = remember(state.contactsList, state.chats, state.account) {
        val own = state.account?.userId
        val peers = state.chats.filter { it.isDialog && it.id != 0L && own != null }.map {
            dev.g4ytt.maxyou.model.UserInfo(it.id xor (own ?: 0L), it.title, it.avatarUrl)
        }
        (state.contactsList + peers).filter { it.id != own && it.id > 0L }
            .distinctBy { it.id }.sortedBy { it.name.lowercase() }
    }
    if (picker) {
        AppSheet(onDismiss = { picker = false }) {
            var query by remember { mutableStateOf("") }
            Text("Позвонить контакту", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleLarge)
            PillTextField(query, { query = it }, "Поиск", Modifier.fillMaxWidth().padding(12.dp))
            val shown = users.filter { it.name.contains(query.trim(), true) }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 440.dp).navigationBarsPadding()) {
                if (shown.isEmpty()) item {
                    Text(if (users.isEmpty()) "Сначала добавьте контакт или начните диалог" else "Никого не найдено", Modifier.padding(20.dp))
                }
                items(shown, key = { it.id }) { person ->
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(person.name, person.avatarUrl, 40.dp)
                        Text(person.name, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { picker = false; vm.startCall(person.id, false) }) { Icon(AppIcons.Call, "Позвонить", tint = cs.primary) }
                        IconButton(onClick = { picker = false; vm.startCall(person.id, true) }) { Icon(AppIcons.VideoCall, "Видеозвонок", tint = cs.primary) }
                    }
                }
            }
        }
    }
    if (clear) AlertDialog(
        onDismissRequest = { clear = false },
        title = { Text("Очистить историю звонков?") },
        text = { Text("Записи исчезнут только на этом устройстве.") },
        confirmButton = { TextButton(onClick = { clear = false; vm.clearCallHistory() }) { Text("Очистить", color = cs.error) } },
        dismissButton = { TextButton(onClick = { clear = false }) { Text("Отмена") } },
    )
    Column(Modifier.fillMaxSize().padding(padding)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Звонки", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (state.recentCalls.isNotEmpty()) TextButton(onClick = { clear = true }) { Text("Очистить") }
        }
        Row(Modifier.fillMaxWidth().clickable { picker = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.Call, null, tint = cs.primary)
            Text("Позвонить контакту", Modifier.padding(start = 14.dp), style = MaterialTheme.typography.titleMedium, color = cs.primary)
        }
        if (state.recentCalls.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val alpha = if (isLightTheme()) .20f else .65f
                Box(Modifier.size(300.dp).background(Brush.radialGradient(listOf(cs.tertiary.copy(alpha = alpha), cs.primary.copy(alpha = alpha * .65f), Color.Transparent))))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(AppIcons.PhoneTab, "Выбрать контакт", Modifier.size(76.dp).background(cs.primary.copy(alpha = .14f), CircleShape)
                        .clickable { picker = true }.padding(24.dp), tint = cs.primary)
                    Spacer(Modifier.height(24.dp))
                    Text("С кем хотите поговорить?", style = MaterialTheme.typography.titleLarge)
                    Text("Здесь будет история звонков", color = cs.onSurfaceVariant)
                }
            }
        } else {
            val contacts = remember(users) { users.associateBy { it.id } }
            LazyColumn {
                items(state.recentCalls) { call ->
                    val person = contacts[call.peerId]
                    val name = person?.name ?: state.contacts[call.peerId] ?: "Пользователь ${call.peerId}"
                    val missed = call.incoming && !call.answered
                    Row(Modifier.fillMaxWidth().clickable { vm.openUser(call.peerId) }.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(name, person?.avatarUrl, 46.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(name, color = if (missed) cs.error else cs.onSurface, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(when { missed -> "Без ответа"; call.incoming -> "Входящий"; else -> "Исходящий" } + " · " + formatListTime(call.time),
                                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        }
                        IconButton(onClick = { vm.startCall(call.peerId, call.video) }) {
                            Icon(if (call.video) AppIcons.VideoCall else AppIcons.Call, "Перезвонить", tint = cs.primary)
                        }
                    }
                }
            }
        }
    }
}
