package dev.g4ytt.maxyou.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import dev.g4ytt.maxyou.resources.Res
import dev.g4ytt.maxyou.resources.translate_message
import dev.g4ytt.maxyou.resources.tab_bubble
import dev.g4ytt.maxyou.resources.tab_phone
import dev.g4ytt.maxyou.resources.add
import dev.g4ytt.maxyou.resources.alternate_email
import dev.g4ytt.maxyou.resources.arrow_back
import dev.g4ytt.maxyou.resources.arrow_downward
import dev.g4ytt.maxyou.resources.attach_file
import dev.g4ytt.maxyou.resources.bar_chart
import dev.g4ytt.maxyou.resources.block
import dev.g4ytt.maxyou.resources.bookmark_filled
import dev.g4ytt.maxyou.resources.brightness_auto
import dev.g4ytt.maxyou.resources.call
import dev.g4ytt.maxyou.resources.call_end
import dev.g4ytt.maxyou.resources.cameraswitch
import dev.g4ytt.maxyou.resources.campaign_filled
import dev.g4ytt.maxyou.resources.chat
import dev.g4ytt.maxyou.resources.chat_filled
import dev.g4ytt.maxyou.resources.check
import dev.g4ytt.maxyou.resources.check_circle_filled
import dev.g4ytt.maxyou.resources.chevron_right
import dev.g4ytt.maxyou.resources.cleaning_services
import dev.g4ytt.maxyou.resources.close
import dev.g4ytt.maxyou.resources.collapse_content
import dev.g4ytt.maxyou.resources.content_copy
import dev.g4ytt.maxyou.resources.dark_mode
import dev.g4ytt.maxyou.resources.database
import dev.g4ytt.maxyou.resources.delete
import dev.g4ytt.maxyou.resources.description_filled
import dev.g4ytt.maxyou.resources.devices_filled
import dev.g4ytt.maxyou.resources.done_all
import dev.g4ytt.maxyou.resources.download
import dev.g4ytt.maxyou.resources.edit
import dev.g4ytt.maxyou.resources.expand_content
import dev.g4ytt.maxyou.resources.favorite_filled
import dev.g4ytt.maxyou.resources.folder
import dev.g4ytt.maxyou.resources.format_size
import dev.g4ytt.maxyou.resources.forward
import dev.g4ytt.maxyou.resources.group
import dev.g4ytt.maxyou.resources.group_add
import dev.g4ytt.maxyou.resources.group_filled
import dev.g4ytt.maxyou.resources.image_filled
import dev.g4ytt.maxyou.resources.info
import dev.g4ytt.maxyou.resources.keep_off
import dev.g4ytt.maxyou.resources.keyboard_arrow_down
import dev.g4ytt.maxyou.resources.keyboard_arrow_up
import dev.g4ytt.maxyou.resources.keyboard_return
import dev.g4ytt.maxyou.resources.light_mode
import dev.g4ytt.maxyou.resources.link
import dev.g4ytt.maxyou.resources.location_on
import dev.g4ytt.maxyou.resources.lock
import dev.g4ytt.maxyou.resources.logout
import dev.g4ytt.maxyou.resources.mark_chat_read
import dev.g4ytt.maxyou.resources.mark_chat_unread
import dev.g4ytt.maxyou.resources.mic
import dev.g4ytt.maxyou.resources.mic_off
import dev.g4ytt.maxyou.resources.mood
import dev.g4ytt.maxyou.resources.more_vert
import dev.g4ytt.maxyou.resources.notifications
import dev.g4ytt.maxyou.resources.notifications_off
import dev.g4ytt.maxyou.resources.open_in_new
import dev.g4ytt.maxyou.resources.palette_filled
import dev.g4ytt.maxyou.resources.pause
import dev.g4ytt.maxyou.resources.person_add
import dev.g4ytt.maxyou.resources.person_filled
import dev.g4ytt.maxyou.resources.photo_camera_filled
import dev.g4ytt.maxyou.resources.play_arrow
import dev.g4ytt.maxyou.resources.push_pin
import dev.g4ytt.maxyou.resources.qr_code_scanner
import dev.g4ytt.maxyou.resources.refresh
import dev.g4ytt.maxyou.resources.reply
import dev.g4ytt.maxyou.resources.schedule
import dev.g4ytt.maxyou.resources.search
import dev.g4ytt.maxyou.resources.send
import dev.g4ytt.maxyou.resources.settings
import dev.g4ytt.maxyou.resources.settings_filled
import dev.g4ytt.maxyou.resources.share
import dev.g4ytt.maxyou.resources.shield_filled
import dev.g4ytt.maxyou.resources.smart_toy_filled
import dev.g4ytt.maxyou.resources.verified_filled
import dev.g4ytt.maxyou.resources.video_chat
import dev.g4ytt.maxyou.resources.videocam
import dev.g4ytt.maxyou.resources.videocam_off
import dev.g4ytt.maxyou.resources.visibility
import dev.g4ytt.maxyou.resources.visibility_off
import dev.g4ytt.maxyou.resources.zoom_in
import org.jetbrains.compose.resources.painterResource

/**
 * Material Symbols (Rounded) icons, downloaded as SVGs under composeResources/drawable and
 * exposed as [Painter]s for use with `Icon(...)`. Each painter is monochrome, so
 * `Icon` tints it with the current content color (or an explicit `tint`).
 *
 * Replaces the Unicode/emoji glyphs we used to render via `Text(...)`, which
 * relied on the platform fallback font and looked inconsistent across Android
 * and desktop.
 */
object AppIcons {
    val Back: Painter @Composable get() = painterResource(Res.drawable.arrow_back)
    val More: Painter @Composable get() = painterResource(Res.drawable.more_vert)
    val Send: Painter @Composable get() = painterResource(Res.drawable.send)

    /** Re-send a message whose attachments failed to upload. */
    val Retry: Painter @Composable get() = painterResource(Res.drawable.refresh)
    val Close: Painter @Composable get() = painterResource(Res.drawable.close)
    val Edit: Painter @Composable get() = painterResource(Res.drawable.edit)
    val Play: Painter @Composable get() = painterResource(Res.drawable.play_arrow)

    /** Stop playing a voice message. */
    val Pause: Painter @Composable get() = painterResource(Res.drawable.pause)
    val Attach: Painter @Composable get() = painterResource(Res.drawable.attach_file)

    /** Record a voice message. */
    val Mic: Painter @Composable get() = painterResource(Res.drawable.mic)

    /** Record a round video message. */
    val VideoNote: Painter @Composable get() = painterResource(Res.drawable.video_chat)

    /** Open an already-downloaded file in another app. */
    val Open: Painter @Composable get() = painterResource(Res.drawable.open_in_new)
    val Search: Painter @Composable get() = painterResource(Res.drawable.search)

    // Message context-menu actions.
    val Reply: Painter @Composable get() = painterResource(Res.drawable.reply)
    val Copy: Painter @Composable get() = painterResource(Res.drawable.content_copy)
    val Forward: Painter @Composable get() = painterResource(Res.drawable.forward)
    val Delete: Painter @Composable get() = painterResource(Res.drawable.delete)

    // Expand/collapse the extra row of reactions.
    val Expand: Painter @Composable get() = painterResource(Res.drawable.expand_content)
    val Collapse: Painter @Composable get() = painterResource(Res.drawable.collapse_content)

    // Message delivery state: single check = delivered, double check = read.
    val Delivered: Painter @Composable get() = painterResource(Res.drawable.check)
    val Read: Painter @Composable get() = painterResource(Res.drawable.done_all)

    // Bottom navigation tabs.
    val Translate: Painter @Composable get() = painterResource(Res.drawable.translate_message)
    val ChatTab: Painter @Composable get() = painterResource(Res.drawable.tab_bubble)
    val PhoneTab: Painter @Composable get() = painterResource(Res.drawable.tab_phone)
    val Chats: Painter @Composable get() = painterResource(Res.drawable.chat)
    val Contacts: Painter @Composable get() = painterResource(Res.drawable.group)
    val Settings: Painter @Composable get() = painterResource(Res.drawable.settings)

    // Filled variants for the selected tab, per Material 3 navigation-bar guidance.
    val ChatsSelected: Painter @Composable get() = painterResource(Res.drawable.chat_filled)
    val ContactsSelected: Painter @Composable get() = painterResource(Res.drawable.group_filled)
    val SettingsSelected: Painter @Composable get() = painterResource(Res.drawable.settings_filled)

    /** Muted chat marker in the chat list. */
    val Muted: Painter @Composable get() = painterResource(Res.drawable.notifications_off)
    val Unmuted: Painter @Composable get() = painterResource(Res.drawable.notifications)
    val Pin: Painter @Composable get() = painterResource(Res.drawable.push_pin)

    // Settings rows (filled, drawn white on a colored tile).
    val QrScan: Painter @Composable get() = painterResource(Res.drawable.qr_code_scanner)
    val Lock: Painter @Composable get() = painterResource(Res.drawable.lock)
    val Clean: Painter @Composable get() = painterResource(Res.drawable.cleaning_services)
    val Info: Painter @Composable get() = painterResource(Res.drawable.info)
    val Logout: Painter @Composable get() = painterResource(Res.drawable.logout)
    val HideOnline: Painter @Composable get() = painterResource(Res.drawable.visibility_off)

    // Calls: chat-header buttons and in-call controls.
    // Jump-to-latest button in the chat.
    val ScrollDown: Painter @Composable get() = painterResource(Res.drawable.arrow_downward)
    val Call: Painter @Composable get() = painterResource(Res.drawable.call)
    val VideoCall: Painter @Composable get() = painterResource(Res.drawable.video_chat)
    val CallEnd: Painter @Composable get() = painterResource(Res.drawable.call_end)
    val MicOff: Painter @Composable get() = painterResource(Res.drawable.mic_off)
    val Video: Painter @Composable get() = painterResource(Res.drawable.videocam)
    val VideoOff: Painter @Composable get() = painterResource(Res.drawable.videocam_off)
    val SwitchCamera: Painter @Composable get() = painterResource(Res.drawable.cameraswitch)

    // Redesign additions.
    val Add: Painter @Composable get() = painterResource(Res.drawable.add)
    val PersonAdd: Painter @Composable get() = painterResource(Res.drawable.person_add)
    val GroupAdd: Painter @Composable get() = painterResource(Res.drawable.group_add)
    val Link: Painter @Composable get() = painterResource(Res.drawable.link)
    val Share: Painter @Composable get() = painterResource(Res.drawable.share)
    val ArrowDown: Painter @Composable get() = painterResource(Res.drawable.keyboard_arrow_down)
    val ArrowUp: Painter @Composable get() = painterResource(Res.drawable.keyboard_arrow_up)
    val Emoji: Painter @Composable get() = painterResource(Res.drawable.mood)
    val MarkRead: Painter @Composable get() = painterResource(Res.drawable.mark_chat_read)
    val MarkUnread: Painter @Composable get() = painterResource(Res.drawable.mark_chat_unread)
    val Location: Painter @Composable get() = painterResource(Res.drawable.location_on)
    val Poll: Painter @Composable get() = painterResource(Res.drawable.bar_chart)
    val Block: Painter @Composable get() = painterResource(Res.drawable.block)
    val Devices: Painter @Composable get() = painterResource(Res.drawable.devices_filled)
    val Palette: Painter @Composable get() = painterResource(Res.drawable.palette_filled)
    val Shield: Painter @Composable get() = painterResource(Res.drawable.shield_filled)
    val Channel: Painter @Composable get() = painterResource(Res.drawable.campaign_filled)
    val Person: Painter @Composable get() = painterResource(Res.drawable.person_filled)
    val Username: Painter @Composable get() = painterResource(Res.drawable.alternate_email)
    val Clock: Painter @Composable get() = painterResource(Res.drawable.schedule)
    val Unpin: Painter @Composable get() = painterResource(Res.drawable.keep_off)
    val Download: Painter @Composable get() = painterResource(Res.drawable.download)
    val DarkMode: Painter @Composable get() = painterResource(Res.drawable.dark_mode)
    val LightMode: Painter @Composable get() = painterResource(Res.drawable.light_mode)
    val AutoMode: Painter @Composable get() = painterResource(Res.drawable.brightness_auto)
    val ChevronRight: Painter @Composable get() = painterResource(Res.drawable.chevron_right)
    val Visibility: Painter @Composable get() = painterResource(Res.drawable.visibility)
    val Bookmark: Painter @Composable get() = painterResource(Res.drawable.bookmark_filled)
    val Image: Painter @Composable get() = painterResource(Res.drawable.image_filled)
    val Camera: Painter @Composable get() = painterResource(Res.drawable.photo_camera_filled)
    val Document: Painter @Composable get() = painterResource(Res.drawable.description_filled)
    val Folder: Painter @Composable get() = painterResource(Res.drawable.folder)
    val Storage: Painter @Composable get() = painterResource(Res.drawable.database)
    val FontSize: Painter @Composable get() = painterResource(Res.drawable.format_size)
    val Zoom: Painter @Composable get() = painterResource(Res.drawable.zoom_in)
    val Verified: Painter @Composable get() = painterResource(Res.drawable.verified_filled)
    val CheckCircle: Painter @Composable get() = painterResource(Res.drawable.check_circle_filled)
    val Enter: Painter @Composable get() = painterResource(Res.drawable.keyboard_return)
    val Heart: Painter @Composable get() = painterResource(Res.drawable.favorite_filled)
    val Bot: Painter @Composable get() = painterResource(Res.drawable.smart_toy_filled)
}
