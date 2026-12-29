package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatThread
import com.example.data.UserAccount
import com.example.data.WEEKLY_CREDIT_ALLOWANCE
import com.example.ui.theme.EmeraldOnline
import java.text.NumberFormat
import java.util.Locale

enum class DrawerSection {
    CHAT,
    STUDIO,
    BOTS,
}

@Composable
fun NexusDrawerContent(
    userDisplayName: String,
    userEmail: String,
    account: UserAccount?,
    threads: List<ChatThread>,
    activeThreadId: String?,
    activeSection: DrawerSection,
    isOnline: Boolean,
    manualOfflineMode: Boolean,
    darkMode: Boolean,
    autoReadAloud: Boolean,
    selectedVoiceName: String,
    onNewChat: () -> Unit,
    onSelectSection: (DrawerSection) -> Unit,
    onOpenVoiceMode: () -> Unit,
    onOpenVoicePicker: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onSelectThread: (ChatThread) -> Unit,
    onDeleteThread: (String) -> Unit,
    onToggleOfflineMode: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleAutoReadAloud: (Boolean) -> Unit,
    onOpenProfileSettings: () -> Unit,
    onCloseDrawer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredThreads = remember(threads, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) threads
        else threads.filter {
            it.title.lowercase().contains(q) ||
                it.botName.lowercase().contains(q) ||
                it.lastPreview.lowercase().contains(q)
        }
    }

    val remaining = account?.weeklyCreditsRemaining ?: WEEKLY_CREDIT_ALLOWANCE.toLong()
    val limit = account?.weeklyCreditsLimit ?: WEEKLY_CREDIT_ALLOWANCE.toLong()
    val creditProgress = (remaining.toFloat() / limit.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerContentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.widthIn(max = 328.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Top Brand & New Chat Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KairoBrandMark(size = 34.dp)
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(onClick = onCloseDrawer) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close menu",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Gemini-style New Chat Pill Button
            Surface(
                onClick = {
                    onNewChat()
                    onCloseDrawer()
                },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .testTag("drawer_new_chat_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddComment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp),
                    )
                    Text(
                        text = stringResource(R.string.new_chat),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Scrollable Body: Explore + Search + Chats + Quick Controls
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // Quick Destinations
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    DrawerSectionHeader(text = "Explore")
                    DrawerNavRow(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        label = "Chats",
                        selected = activeSection == DrawerSection.CHAT,
                        onClick = {
                            onSelectSection(DrawerSection.CHAT)
                            onCloseDrawer()
                        },
                        testTag = "drawer_nav_chat",
                    )
                    DrawerNavRow(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "Creative Studio",
                        selected = activeSection == DrawerSection.STUDIO,
                        onClick = {
                            onSelectSection(DrawerSection.STUDIO)
                            onCloseDrawer()
                        },
                        testTag = "drawer_nav_studio",
                    )
                    DrawerNavRow(
                        icon = Icons.Rounded.SmartToy,
                        label = "Bots & Personas",
                        selected = activeSection == DrawerSection.BOTS,
                        onClick = {
                            onSelectSection(DrawerSection.BOTS)
                            onCloseDrawer()
                        },
                        testTag = "drawer_nav_bots",
                    )
                    DrawerNavRow(
                        icon = Icons.Rounded.GraphicEq,
                        label = "Live Voice Mode",
                        selected = false,
                        onClick = {
                            onCloseDrawer()
                            onOpenVoiceMode()
                        },
                        testTag = "drawer_nav_voice",
                    )
                }

                // Credits mini-card
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        onClick = {
                            onCloseDrawer()
                            onOpenProfileSettings()
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                            .testTag("drawer_credits_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Weekly Credits",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = "${fmt.format(remaining)} left",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { creditProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                        }
                    }
                }

                // Quick toggles
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    DrawerSectionHeader(text = "Preferences")
                    DrawerNavRow(
                        icon = Icons.Rounded.RecordVoiceOver,
                        label = "Voice: $selectedVoiceName",
                        selected = false,
                        onClick = {
                            onCloseDrawer()
                            onOpenVoicePicker()
                        },
                        testTag = "drawer_voice_picker_row",
                    )
                    DrawerNavRow(
                        icon = Icons.Rounded.Palette,
                        label = "Theme Color",
                        selected = false,
                        onClick = {
                            onCloseDrawer()
                            onOpenThemePicker()
                        },
                        testTag = "drawer_theme_picker_row",
                    )
                    DrawerSwitchRow(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        iconTint = MaterialTheme.colorScheme.primary,
                        label = "Auto Read Aloud",
                        checked = autoReadAloud,
                        onCheckedChange = onToggleAutoReadAloud,
                        testTag = "drawer_auto_read_switch",
                    )
                    DrawerSwitchRow(
                        icon = if (manualOfflineMode) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                        iconTint = if (manualOfflineMode) MaterialTheme.colorScheme.tertiary else EmeraldOnline,
                        label = if (manualOfflineMode) "Offline Mode" else "Online Mode",
                        checked = manualOfflineMode,
                        onCheckedChange = onToggleOfflineMode,
                        testTag = "drawer_offline_switch",
                    )
                    DrawerSwitchRow(
                        icon = Icons.Rounded.DarkMode,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        label = "Dark Mode",
                        checked = darkMode,
                        onCheckedChange = onToggleDarkMode,
                        testTag = "drawer_dark_mode_switch",
                    )
                }

                // Recent Conversations Header + Search
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    DrawerSectionHeader(text = "Recent")
                    if (threads.size >= 3) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Search chats",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(50),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp, vertical = 4.dp),
                        )
                    }
                }

                if (filteredThreads.isEmpty()) {
                    item {
                        Text(
                            text = if (searchQuery.isBlank()) {
                                "Your conversations will appear here and stay available offline."
                            } else {
                                "No chats match \"$searchQuery\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                } else {
                    items(filteredThreads, key = { it.id }) { thread ->
                        val active = thread.id == activeThreadId
                        Surface(
                            onClick = {
                                onSelectThread(thread)
                                onCloseDrawer()
                            },
                            shape = RoundedCornerShape(50),
                            color = if (active) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                Color.Transparent
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = thread.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { onDeleteThread(thread.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete conversation",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }

            // Pinned Account / Profile Footer (Gemini-style)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onCloseDrawer()
                        onOpenProfileSettings()
                    }
                    .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
                    .testTag("drawer_profile_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary,
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = userDisplayName.trim().take(1).uppercase().ifEmpty { "N" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(if (isOnline) EmeraldOnline else MaterialTheme.colorScheme.tertiary),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userDisplayName.ifBlank { "Kairo Creator" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = userEmail.ifBlank { "Profile, credits & sign out" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = {
                        onCloseDrawer()
                        onOpenProfileSettings()
                    },
                    modifier = Modifier.testTag("drawer_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Account and settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun DrawerNavRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun DrawerSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
