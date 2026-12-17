package dev.g4ytt.maxyou.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.g4ytt.maxyou.data.MaxOption
import dev.g4ytt.maxyou.ui.AppIcons
import dev.g4ytt.maxyou.ui.AppState
import dev.g4ytt.maxyou.ui.AppViewModel
import dev.g4ytt.maxyou.ui.components.GroupCard
import dev.g4ytt.maxyou.ui.components.groupRowDivider
import dev.g4ytt.maxyou.ui.components.openUriSafely
import dev.g4ytt.maxyou.ui.theme.isLightTheme

internal const val MAXYOU_CHANNEL = "https://t.me/MaxYou_Official"

@Composable
internal fun MaxYouSettings(state: AppState, vm: AppViewModel, back: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val opener = LocalUriHandler.current
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить сохранённые копии?") },
            text = { Text("Копии удалённых сообщений исчезнут с этого устройства. Вернуть их не получится.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.setKeepDeleted(false) }) { Text("Отключить и удалить", color = cs.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } },
        )
    }
    Column(Modifier.fillMaxSize().background(cs.background)) {
        SubPageBar("Настройки MaxYou", back)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF4933C1), Color(0xFF8341DC), Color(0xFF9B53CA))))
                    .clickable(onClickLabel = "Открыть канал MaxYou в Telegram") { opener.openUriSafely(MAXYOU_CHANNEL) }
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("MaxYou", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    Text("@MaxYou_Official", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                    Text("Новости и обновления в Telegram", color = Color.White.copy(alpha = 0.88f), style = MaterialTheme.typography.bodySmall)
                }
                Box(Modifier.size(48.dp).background(Color.White.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Send, "Telegram", tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }
            if (state.demoMode) Text("Деморежим · изменения действуют до выхода", Modifier.padding(horizontal = 10.dp), style = MaterialTheme.typography.bodySmall)
            AccountPicker(signedIn = true, demo = state.demoMode)
            GroupCard("Приватность") {
                OptionRow(AppIcons.Read, "Тихое чтение", "Не отправлять отметки о прочтении при открытии и получении сообщений", MaxOption.SILENT_READ, vm)
                OptionRow(AppIcons.Edit, "Скрыть «печатает…»", "Не сообщать собеседнику о наборе текста", MaxOption.HIDE_TYPING, vm)
                state.privacy?.let { privacy ->
                    SettingSwitch(AppIcons.HideOnline, "Скрыть «в сети»", "Изменить видимость статуса в настройках аккаунта MAX", privacy.hideOnline) {
                        vm.updatePrivacy(privacy.copy(hideOnline = it))
                    }
                }
                OptionRow(AppIcons.Unmuted, "Личные уведомления", "Скрывать имя и текст в новых уведомлениях о сообщениях", MaxOption.PRIVATE_NOTIFICATIONS, vm)
                OptionRow(AppIcons.Shield, "Защита экрана", "Запретить снимки и запись окна MaxYou на Android", MaxOption.SCREEN_GUARD, vm)
                OptionRow(AppIcons.Link, "Проверять ссылки", "Показывать адрес и предупреждать о подозрительных ссылках перед переходом", MaxOption.CHECK_LINKS, vm)
            }
            GroupCard("Переписка") {
                SettingSwitch(AppIcons.Delete, "Чтение удалённых сообщений", "Хранить в кэше до 500 полученных текстов после удаления собеседником", state.keepDeleted) {
                    if (it) vm.setKeepDeleted(true) else confirmDelete = true
                }
                OptionRow(AppIcons.Send, "Звук отправки", "Короткий сигнал после отправки текста", MaxOption.SEND_SOUND, vm)
                OptionRow(AppIcons.Visibility, "Скрыть текст в списке", "Заменять превью сообщений и черновиков подписью", MaxOption.HIDE_PREVIEW, vm)
            }
            GroupCard("Интерфейс") {
                OptionRow(AppIcons.Chats, "Компактные чаты", "Одна строка текста и небольшие аватары", MaxOption.COMPACT, vm)
                OptionRow(AppIcons.Person, "Скрыть индикаторы сети", "Убрать точки на аватарах собеседников", MaxOption.HIDE_ONLINE_DOTS, vm)
                OptionRow(AppIcons.DarkMode, "Чёрный фон", "Использовать чистый чёрный в тёмной теме", MaxOption.BLACK_THEME, vm)
            }
            Text("MaxYou $APP_VERSION  ·  G4ytt", Modifier.align(Alignment.CenterHorizontally), color = cs.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun OptionRow(icon: Painter, title: String, description: String, option: MaxOption, vm: AppViewModel) {
    SettingSwitch(icon, title, description, option in LocalMaxOptions.current) { vm.setMaxOption(option, it) }
}

internal val LocalTranslationDialog = staticCompositionLocalOf<(@Composable (String, () -> Unit) -> Unit)?> { null }

internal val LocalMaxOptions = compositionLocalOf<Set<MaxOption>> { emptySet() }

@Composable
private fun SettingSwitch(icon: Painter, title: String, description: String, checked: Boolean, change: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().groupRowDivider(56.dp).toggleable(checked, role = Role.Switch, onValueChange = change)
            .padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).background(cs.primary.copy(alpha = if (isLightTheme()) .10f else .17f), RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = cs.primary, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(3.dp))
            Text(description, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
