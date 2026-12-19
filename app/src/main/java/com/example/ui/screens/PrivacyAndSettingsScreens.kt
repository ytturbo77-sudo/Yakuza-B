package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.config.LocalYakuzaStrings
import com.example.model.AppLanguage
import com.example.model.AppScreen
import com.example.model.BrowserSettings
import com.example.model.SearchEngine
import com.example.model.SitePermissionItem
import com.example.model.ThemeMode
import com.example.ui.components.SubScreenHeader
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.PrivateAccent

@Composable
fun PrivacySettingsScreen(
    settings: BrowserSettings,
    blockedCount: Int,
    sitePermissions: List<SitePermissionItem>,
    onBack: () -> Unit,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onDeletePermission: (SitePermissionItem) -> Unit,
    onClearAllPermissions: () -> Unit,
    onClearAllBrowsingData: () -> Unit,
) {
    val s = LocalYakuzaStrings.current
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SubScreenHeader(title = s.privacySecurity, onBack = onBack)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Shield Summary Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.6f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = CrimsonPrimary,
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$blockedCount",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = s.adsBlockedLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Toggle Controls
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                ) {
                    Column {
                        SettingSwitchRow(
                            title = s.blockThirdPartyCookies,
                            checked = settings.blockThirdPartyCookies,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(blockThirdPartyCookies = v) } },
                            testTag = "privacy_3p_cookies",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        SettingSwitchRow(
                            title = s.blockPopups,
                            checked = settings.blockPopups,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(blockPopups = v) } },
                            testTag = "privacy_popup_blocker",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        SettingSwitchRow(
                            title = s.blockAdsAndTrackers,
                            checked = settings.blockAdsAndTrackers,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(blockAdsAndTrackers = v) } },
                            testTag = "privacy_ad_blocker",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        SettingSwitchRow(
                            title = s.httpsFirst,
                            checked = settings.httpsFirst,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(httpsFirst = v) } },
                            testTag = "privacy_https_first",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        SettingSwitchRow(
                            title = s.excludePrivateHistory,
                            checked = settings.excludePrivateFromHistory,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(excludePrivateFromHistory = v) } },
                            testTag = "privacy_exclude_private",
                        )
                    }
                }
            }

            // Honest Private Browsing Limitations Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, PrivateAccent.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.VisibilityOff, null, tint = PrivateAccent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.privateLimitationsTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = s.privateLimitationsBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Website Permissions List
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(s.sitePermissions, style = MaterialTheme.typography.titleMedium)
                            if (sitePermissions.isNotEmpty()) {
                                TextButton(onClick = onClearAllPermissions) {
                                    Text(s.clearAll)
                                }
                            }
                        }
                        if (sitePermissions.isEmpty()) {
                            Text(
                                text = "Camera, microphone, location & notification requests prompt before granting.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            sitePermissions.forEach { perm ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(perm.origin, style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            text = "${perm.permissionType} · ${if (perm.granted) "Allowed" else "Denied"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onDeletePermission(perm) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = s.delete)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Clear all data button
            item {
                Button(
                    onClick = onClearAllBrowsingData,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("clear_browsing_data_button"),
                ) {
                    Icon(Icons.Filled.DeleteForever, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.clearBrowsingData)
                }
            }
        }
    }
}

@Composable
fun GeneralSettingsScreen(
    settings: BrowserSettings,
    downloadFolderPath: String,
    onBack: () -> Unit,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onOpenScreen: (AppScreen) -> Unit,
    onClearAllBrowsingData: () -> Unit,
) {
    val s = LocalYakuzaStrings.current
    var homepageText by remember(settings.homepage) { mutableStateOf(settings.homepage) }
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SubScreenHeader(title = s.generalSettings, onBack = onBack)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Search Engine
            item {
                SettingsCard(title = s.searchEngine) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SearchEngine.entries.take(2).forEach { engine ->
                            FilterChip(
                                selected = settings.searchEngine == engine,
                                onClick = { onUpdateSettings { it.copy(searchEngine = engine) } },
                                label = { Text(engine.displayName) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SearchEngine.entries.drop(2).forEach { engine ->
                            FilterChip(
                                selected = settings.searchEngine == engine,
                                onClick = { onUpdateSettings { it.copy(searchEngine = engine) } },
                                label = { Text(engine.displayName) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Homepage
            item {
                SettingsCard(title = s.homepage) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = homepageText,
                            onValueChange = { homepageText = it },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = {
                            onUpdateSettings { it.copy(homepage = homepageText.ifBlank { "yakuza://home" }) }
                        }) {
                            Text(s.save)
                        }
                    }
                }
            }

            // Language (EN / AR RTL)
            item {
                SettingsCard(title = s.language) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.language == AppLanguage.EN,
                            onClick = { onUpdateSettings { it.copy(language = AppLanguage.EN) } },
                            label = { Text("English (LTR)") },
                            modifier = Modifier.testTag("settings_lang_en"),
                        )
                        FilterChip(
                            selected = settings.language == AppLanguage.AR,
                            onClick = { onUpdateSettings { it.copy(language = AppLanguage.AR) } },
                            label = { Text("العربية (RTL)") },
                            modifier = Modifier.testTag("settings_lang_ar"),
                        )
                    }
                }
            }

            // Theme
            item {
                SettingsCard(title = s.theme) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.themeMode == ThemeMode.CHARCOAL,
                            onClick = { onUpdateSettings { it.copy(themeMode = ThemeMode.CHARCOAL) } },
                            label = { Text(s.themeCharcoal) },
                        )
                        FilterChip(
                            selected = settings.themeMode == ThemeMode.OLED,
                            onClick = { onUpdateSettings { it.copy(themeMode = ThemeMode.OLED) } },
                            label = { Text(s.themeOled) },
                        )
                        FilterChip(
                            selected = settings.themeMode == ThemeMode.LIGHT,
                            onClick = { onUpdateSettings { it.copy(themeMode = ThemeMode.LIGHT) } },
                            label = { Text(s.themeLight) },
                        )
                    }
                }
            }

            // Font Scaling
            item {
                SettingsCard(title = "${s.textScaling} (${settings.fontScalePercent}%)") {
                    Slider(
                        value = settings.fontScalePercent.toFloat(),
                        onValueChange = { value ->
                            onUpdateSettings { it.copy(fontScalePercent = value.toInt()) }
                        },
                        valueRange = 80f..140f,
                        steps = 11,
                    )
                }
            }

            // Notifications & Download location
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                ) {
                    Column {
                        SettingSwitchRow(
                            title = s.notifications,
                            checked = settings.notificationsEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(notificationsEnabled = v) } },
                            testTag = "settings_notifications_toggle",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(s.downloadLocation, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = downloadFolderPath,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Links to other management screens
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                ) {
                    Column {
                        SettingsNavRow(Icons.Filled.Shield, s.privacySecurity) {
                            onOpenScreen(AppScreen.PRIVACY_SETTINGS)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        SettingsNavRow(Icons.Filled.AccountCircle, s.accountSync) {
                            onOpenScreen(AppScreen.ACCOUNT)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        SettingsNavRow(Icons.Filled.DeleteForever, s.clearBrowsingData) {
                            onClearAllBrowsingData()
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        SettingsNavRow(Icons.Filled.Info, s.about) {
                            onOpenScreen(AppScreen.ABOUT)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = CrimsonPrimary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
}
