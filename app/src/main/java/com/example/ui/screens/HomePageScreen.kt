package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.config.LocalYakuzaStrings
import com.example.model.AppLanguage
import com.example.model.AppScreen
import com.example.model.BrowserSettings
import com.example.model.HistoryItem
import com.example.model.SearchEngine
import com.example.model.ShortcutItem
import com.example.ui.components.BookmarkEditorDialog
import com.example.ui.components.SearchSuggestionsCard
import com.example.ui.components.TabCountBadge
import com.example.ui.components.YakuzaLogoEmblem
import com.example.ui.components.YakuzaOmnibox
import com.example.ui.components.domainInitial
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.PrivateAccent
import com.example.ui.theme.SilverMetallic

@Composable
fun HomePageScreen(
    isPrivate: Boolean,
    tabsCount: Int,
    settings: BrowserSettings,
    shortcuts: List<ShortcutItem>,
    recentHistory: List<HistoryItem>,
    suggestions: List<String>,
    blockedCount: Int,
    onQueryChanged: (String) -> Unit,
    onSubmitAddress: (String) -> Unit,
    onOpenShortcut: (String) -> Unit,
    onAddShortcut: (title: String, url: String) -> Unit,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleAdBlock: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenScreen: (AppScreen) -> Unit,
    onOpenAi: () -> Unit,
) {
    val s = LocalYakuzaStrings.current
    var addressInput by remember { mutableStateOf("") }
    var showAddShortcutDialog by remember { mutableStateOf(false) }

    val backgroundBrush = if (isPrivate) {
        Brush.verticalGradient(
            listOf(Color(0xFF141022), MaterialTheme.colorScheme.background)
        )
    } else {
        Brush.verticalGradient(
            listOf(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.colorScheme.background)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
    ) {
        // Subtle atmospheric banner on private tabs
        if (isPrivate) {
            Image(
                painter = painterResource(id = R.drawable.img_private_banner),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .alpha(0.32f),
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top minimal utility bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (isPrivate) PrivateAccent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isPrivate) PrivateAccent.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .testTag("home_shield_chip")
                            .clickable { onOpenScreen(AppScreen.PRIVACY_SETTINGS) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (isPrivate) Icons.Filled.VisibilityOff else Icons.Filled.Shield,
                                contentDescription = s.privacySecurity,
                                tint = if (isPrivate) PrivateAccent else CrimsonPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPrivate) s.privateModeActive else "$blockedCount",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier.testTag("home_language_toggle"),
                    ) {
                        Text(
                            text = if (settings.language == AppLanguage.EN) "AR" else "EN",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = SilverMetallic,
                        )
                    }
                    IconButton(
                        onClick = { onOpenScreen(AppScreen.ACCOUNT) },
                        modifier = Modifier.testTag("home_account_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountCircle,
                            contentDescription = s.accountSync,
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    TabCountBadge(
                        count = tabsCount,
                        isPrivate = isPrivate,
                        onClick = { onOpenScreen(AppScreen.TABS) },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Hero Yakuza B identity header
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.height(6.dp))
                    YakuzaLogoEmblem(size = 82.dp, isPrivate = isPrivate)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "YAKUZA ",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            ),
                        )
                        Text(
                            text = "B",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (isPrivate) PrivateAccent else CrimsonPrimary,
                            ),
                        )
                    }
                    Text(
                        text = if (isPrivate) s.privateModeBadge else s.tagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                // Search / Address Omnibox + suggestions
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    YakuzaOmnibox(
                        value = addressInput,
                        onValueChange = {
                            addressInput = it
                            onQueryChanged(it)
                        },
                        onSubmit = {
                            if (addressInput.isNotBlank()) {
                                onSubmitAddress(addressInput)
                                addressInput = ""
                            }
                        },
                        placeholder = s.searchOrAddress,
                        isPrivate = isPrivate,
                        testTag = "home_address_input",
                    )
                    SearchSuggestionsCard(
                        suggestions = suggestions,
                        onSelect = { selected ->
                            onSubmitAddress(selected)
                            addressInput = ""
                        },
                    )

                    // Search engine quick selector strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SearchEngine.entries.forEach { engine ->
                            val selected = settings.searchEngine == engine
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectSearchEngine(engine) },
                                label = {
                                    Text(
                                        text = engine.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (isPrivate) PrivateAccent.copy(alpha = 0.25f) else CrimsonPrimary.copy(alpha = 0.22f),
                                    selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier.testTag("engine_chip_${engine.name.lowercase()}"),
                            )
                        }
                    }
                }

                // Yakuza AI Assistant shortcut hero card
                Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_ai_shortcut")
                            .clickable(onClick = onOpenAi),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            Brush.horizontalGradient(
                                listOf(CrimsonPrimary.copy(alpha = 0.7f), MaterialTheme.colorScheme.outline)
                            )
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CrimsonPrimary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = s.askYakuzaAi,
                                    tint = CrimsonPrimary,
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.askYakuzaAi,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = s.aiSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                // Favorites / Custom Shortcuts Grid
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = s.favorites,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "+ ${s.addShortcut}",
                                style = MaterialTheme.typography.labelMedium,
                                color = CrimsonPrimary,
                                modifier = Modifier
                                    .testTag("home_add_shortcut_button")
                                    .clickable { showAddShortcutDialog = true }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                            )
                        }
                        val chunked = shortcuts.chunked(3)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            chunked.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    rowItems.forEach { sc ->
                                        ShortcutTile(
                                            shortcut = sc,
                                            isPrivate = isPrivate,
                                            onClick = { onOpenShortcut(sc.url) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                            if (shortcuts.isEmpty()) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showAddShortcutDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, tint = CrimsonPrimary)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(s.addShortcut, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                }

                // Quick settings & navigation strip
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = s.quickControls,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickActionPill(
                            icon = Icons.Filled.VisibilityOff,
                            label = s.privateBrowsing,
                            highlighted = isPrivate,
                            onClick = onNewPrivateTab,
                            testTag = "quick_private_tab",
                        )
                        QuickActionPill(
                            icon = Icons.Filled.Shield,
                            label = if (settings.blockAdsAndTrackers) "Shield ON" else "Shield OFF",
                            highlighted = settings.blockAdsAndTrackers,
                            onClick = onToggleAdBlock,
                            testTag = "quick_adblock_toggle",
                        )
                        QuickActionPill(
                            icon = Icons.Filled.Bookmark,
                            label = s.bookmarks,
                            onClick = { onOpenScreen(AppScreen.BOOKMARKS) },
                            testTag = "quick_bookmarks",
                        )
                        QuickActionPill(
                            icon = Icons.Filled.History,
                            label = s.history,
                            onClick = { onOpenScreen(AppScreen.HISTORY) },
                            testTag = "quick_history",
                        )
                        QuickActionPill(
                            icon = Icons.Filled.Download,
                            label = s.downloads,
                            onClick = { onOpenScreen(AppScreen.DOWNLOADS) },
                            testTag = "quick_downloads",
                        )
                        QuickActionPill(
                            icon = Icons.Filled.Settings,
                            label = s.settings,
                            onClick = { onOpenScreen(AppScreen.GENERAL_SETTINGS) },
                            testTag = "quick_settings",
                        )
                    }
                }

                // Recently visited websites
                if (recentHistory.isNotEmpty() && !isPrivate) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = s.recentlyVisited,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                            ) {
                                Column {
                                    recentHistory.take(5).forEach { entry ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenShortcut(entry.url) }
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Public,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = entry.title,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = entry.url,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                    }
                }
            }

            // Bottom quick bar respecting system navigation bar insets
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { onOpenScreen(AppScreen.BOOKMARKS) }) {
                        Icon(Icons.Filled.Bookmark, contentDescription = s.bookmarks)
                    }
                    IconButton(onClick = { onOpenScreen(AppScreen.HISTORY) }) {
                        Icon(Icons.Filled.History, contentDescription = s.history)
                    }
                    Surface(
                        shape = CircleShape,
                        color = CrimsonPrimary,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_bottom_ai_button")
                            .clickable(onClick = onOpenAi),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = s.askYakuzaAi, tint = Color.White)
                        }
                    }
                    IconButton(onClick = { onOpenScreen(AppScreen.DOWNLOADS) }) {
                        Icon(Icons.Filled.Download, contentDescription = s.downloads)
                    }
                    IconButton(onClick = { onOpenScreen(AppScreen.GENERAL_SETTINGS) }) {
                        Icon(Icons.Filled.Settings, contentDescription = s.settings)
                    }
                }
            }
        }
    }

    if (showAddShortcutDialog) {
        BookmarkEditorDialog(
            dialogTitle = s.addShortcut,
            initialTitle = "",
            initialUrl = "https://",
            includeFolder = false,
            onDismiss = { showAddShortcutDialog = false },
            onSave = { title, url, _ ->
                onAddShortcut(title, url)
                showAddShortcutDialog = false
            },
        )
    }
}

@Composable
private fun ShortcutTile(
    shortcut: ShortcutItem,
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(82.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isPrivate) PrivateAccent.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surfaceContainerHighest
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = domainInitial(shortcut.title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isPrivate) PrivateAccent else SilverMetallic,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = shortcut.title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (highlighted) CrimsonPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (highlighted) CrimsonPrimary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.testTag(testTag),
    )
}
