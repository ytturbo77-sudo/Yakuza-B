package com.example.ui.screens

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.config.LocalYakuzaStrings
import com.example.engine.WebViewPool
import com.example.model.AppScreen
import com.example.model.BrowserTab
import com.example.model.INTERNAL_HOME_URL
import com.example.ui.components.SearchSuggestionsCard
import com.example.ui.components.TabCountBadge
import com.example.ui.components.YakuzaOmnibox
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.PrivateAccent

@Composable
fun ActiveBrowserScreen(
    tab: BrowserTab,
    tabsCount: Int,
    suggestions: List<String>,
    webViewPool: WebViewPool,
    fullscreenView: View?,
    onExitFullscreen: () -> Unit,
    onSubmitAddress: (String) -> Unit,
    onQueryChanged: (String) -> Unit,
    onClearSuggestions: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onGoHome: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onBookmarkCurrent: () -> Unit,
    onCopyUrl: (String) -> Unit,
    onOpenScreen: (AppScreen) -> Unit,
    onOpenAi: () -> Unit,
) {
    val s = LocalYakuzaStrings.current
    val context = LocalContext.current
    var addressText by remember(tab.id, tab.url) { mutableStateOf(tab.url) }
    var menuExpanded by remember { mutableStateOf(false) }
    var findVisible by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }

    LaunchedEffect(tab.url) {
        addressText = tab.url
    }

    BackHandler {
        when {
            fullscreenView != null -> onExitFullscreen()
            findVisible -> {
                findVisible = false
                webViewPool.clearMatches(tab.id)
            }
            else -> onBack()
        }
    }

    if (fullscreenView != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        (fullscreenView.parent as? ViewGroup)?.removeView(fullscreenView)
                        addView(fullscreenView)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp),
            ) {
                IconButton(onClick = onExitFullscreen) {
                    Icon(Icons.Filled.Close, contentDescription = s.exitFullscreen)
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Browser Chrome + Omnibox
        Surface(
            color = if (tab.isPrivate) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    YakuzaOmnibox(
                        value = addressText,
                        onValueChange = {
                            addressText = it
                            onQueryChanged(it)
                        },
                        onSubmit = {
                            onClearSuggestions()
                            onSubmitAddress(addressText)
                        },
                        placeholder = s.searchOrAddress,
                        isPrivate = tab.isPrivate,
                        showSecurityIcon = true,
                        isSecure = tab.url.startsWith("https://", ignoreCase = true),
                        trailing = {
                            IconButton(
                                onClick = onReloadOrStop,
                                modifier = Modifier.testTag("browser_reload_stop_button"),
                            ) {
                                Icon(
                                    imageVector = if (tab.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                                    contentDescription = if (tab.isLoading) s.stop else s.reload,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "browser_address_input",
                    )

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("browser_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = s.menu,
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(s.addBookmark) },
                                leadingIcon = { Icon(Icons.Filled.BookmarkAdd, null) },
                                onClick = {
                                    menuExpanded = false
                                    onBookmarkCurrent()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (tab.desktopMode) "✓ ${s.desktopSite}" else s.desktopSite) },
                                leadingIcon = { Icon(Icons.Filled.DesktopWindows, null) },
                                onClick = {
                                    menuExpanded = false
                                    onToggleDesktopMode()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(s.findInPage) },
                                leadingIcon = { Icon(Icons.Filled.FindInPage, null) },
                                onClick = {
                                    menuExpanded = false
                                    findVisible = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(s.copyUrl) },
                                leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                                onClick = {
                                    menuExpanded = false
                                    onCopyUrl(tab.url)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(s.share) },
                                leadingIcon = { Icon(Icons.Filled.Share, null) },
                                onClick = {
                                    menuExpanded = false
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, tab.url)
                                        putExtra(Intent.EXTRA_SUBJECT, tab.title)
                                    }
                                    context.startActivity(Intent.createChooser(send, s.share))
                                },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(s.bookmarks) },
                                leadingIcon = { Icon(Icons.Filled.Bookmark, null) },
                                onClick = { menuExpanded = false; onOpenScreen(AppScreen.BOOKMARKS) },
                            )
                            DropdownMenuItem(
                                text = { Text(s.history) },
                                leadingIcon = { Icon(Icons.Filled.History, null) },
                                onClick = { menuExpanded = false; onOpenScreen(AppScreen.HISTORY) },
                            )
                            DropdownMenuItem(
                                text = { Text(s.downloads) },
                                leadingIcon = { Icon(Icons.Filled.Download, null) },
                                onClick = { menuExpanded = false; onOpenScreen(AppScreen.DOWNLOADS) },
                            )
                            DropdownMenuItem(
                                text = { Text(s.privacySecurity) },
                                leadingIcon = { Icon(Icons.Filled.Shield, null) },
                                onClick = { menuExpanded = false; onOpenScreen(AppScreen.PRIVACY_SETTINGS) },
                            )
                            DropdownMenuItem(
                                text = { Text(s.settings) },
                                leadingIcon = { Icon(Icons.Filled.Settings, null) },
                                onClick = { menuExpanded = false; onOpenScreen(AppScreen.GENERAL_SETTINGS) },
                            )
                            DropdownMenuItem(
                                text = { Text(s.accountSync) },
                                leadingIcon = { Icon(Icons.Filled.AccountCircle, null) },
                                onClick = { menuExpanded = false; onOpenScreen(AppScreen.ACCOUNT) },
                            )
                            DropdownMenuItem(
                                text = { Text(s.about) },
                                leadingIcon = { Icon(Icons.Filled.Info, null) },
                                onClick = { menuExpanded = false; onOpenScreen(AppScreen.ABOUT) },
                            )
                        }
                    }
                }

                if (tab.isLoading && tab.progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { tab.progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = if (tab.isPrivate) PrivateAccent else CrimsonPrimary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                }

                if (findVisible) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = findQuery,
                            onValueChange = {
                                findQuery = it
                                if (it.isNotEmpty()) webViewPool.findAllAsync(tab.id, it)
                                else webViewPool.clearMatches(tab.id)
                            },
                            placeholder = { Text(s.findInPage) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("find_in_page_input"),
                        )
                        IconButton(onClick = { webViewPool.findNext(tab.id, false) }) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Previous")
                        }
                        IconButton(onClick = { webViewPool.findNext(tab.id, true) }) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Next")
                        }
                        IconButton(onClick = {
                            findVisible = false
                            findQuery = ""
                            webViewPool.clearMatches(tab.id)
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = s.close)
                        }
                    }
                }
            }
        }

        // Main WebView viewport with floating suggestions overlay
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (tab.url != INTERNAL_HOME_URL) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    update = { container ->
                        val wv = webViewPool.getOrCreate(tab)
                        if (container.getChildAt(0) !== wv) {
                            container.removeAllViews()
                            (wv.parent as? ViewGroup)?.removeView(wv)
                            container.addView(
                                wv,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize().testTag("real_webview_container"),
                )
            }

            if (suggestions.isNotEmpty()) {
                SearchSuggestionsCard(
                    suggestions = suggestions,
                    onSelect = { selected ->
                        onClearSuggestions()
                        onSubmitAddress(selected)
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // Bottom Browser Navigation Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("nav_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = s.back,
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onForward,
                    enabled = tab.canGoForward,
                    modifier = Modifier.testTag("nav_forward_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = s.forward,
                        tint = if (tab.canGoForward) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    )
                }
                IconButton(
                    onClick = onGoHome,
                    modifier = Modifier.testTag("nav_home_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Home,
                        contentDescription = s.home,
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onOpenAi,
                    modifier = Modifier.testTag("nav_ai_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = s.askYakuzaAi,
                        tint = CrimsonPrimary,
                    )
                }
                TabCountBadge(
                    count = tabsCount,
                    isPrivate = tab.isPrivate,
                    onClick = { onOpenScreen(AppScreen.TABS) },
                )
            }
        }
    }
}
