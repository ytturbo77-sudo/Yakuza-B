package com.yakuzab.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yakuzab.shared.model.INTERNAL_HOME_URL
import com.yakuzab.shared.model.SearchEngine

@Composable
fun DesktopBrowserWindow(controller: DesktopBrowserController) {
    val settings by controller.settings.collectAsState()
    val tabs by controller.tabs.collectAsState()
    val activeTabId by controller.activeTabId.collectAsState()
    val panel by controller.panel.collectAsState()
    val bookmarks by controller.bookmarks.collectAsState()
    val history by controller.history.collectAsState()
    val downloads by controller.downloads.collectAsState()
    val sslWarning by controller.sslWarning.collectAsState()
    val statusMessage by controller.statusMessage.collectAsState()
    val blockedCount by controller.blockedCount.collectAsState()

    val s = stringsFor(settings.language)
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    var addressInput by remember(activeTab.id, activeTab.url) {
        mutableStateOf(if (activeTab.url == INTERNAL_HOME_URL) "" else activeTab.url)
    }
    var findVisible by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    val addressFocus = remember { FocusRequester() }

    LaunchedEffect(activeTab.url) {
        addressInput = if (activeTab.url == INTERNAL_HOME_URL) "" else activeTab.url
    }

    YakuzaDesktopTheme(themeMode = settings.themeMode, language = settings.language) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .onPreviewKeyEvent { ev ->
                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when {
                        ev.isCtrlPressed && ev.isShiftPressed && ev.key == Key.N -> {
                            controller.newTab(isPrivate = true); true
                        }
                        ev.isCtrlPressed && ev.isShiftPressed && ev.key == Key.T -> {
                            controller.restoreClosedTab(); true
                        }
                        ev.isCtrlPressed && ev.key == Key.T -> {
                            controller.newTab(isPrivate = false); true
                        }
                        ev.isCtrlPressed && ev.key == Key.W -> {
                            controller.closeTab(activeTab.id); true
                        }
                        ev.isCtrlPressed && ev.key == Key.L -> {
                            addressFocus.requestFocus(); true
                        }
                        ev.isCtrlPressed && ev.key == Key.R -> {
                            controller.reload(); true
                        }
                        ev.isCtrlPressed && ev.key == Key.F -> {
                            findVisible = !findVisible; true
                        }
                        ev.isCtrlPressed && ev.key == Key.B -> {
                            controller.setPanel(DesktopPanel.BOOKMARKS); true
                        }
                        ev.isCtrlPressed && ev.key == Key.H -> {
                            controller.setPanel(DesktopPanel.HISTORY); true
                        }
                        ev.isCtrlPressed && ev.key == Key.J -> {
                            controller.setPanel(DesktopPanel.DOWNLOADS); true
                        }
                        ev.isAltPressed && ev.key == Key.DirectionLeft -> {
                            controller.goBack(); true
                        }
                        ev.isAltPressed && ev.key == Key.DirectionRight -> {
                            controller.goForward(); true
                        }
                        else -> false
                    }
                }
        ) {
            // Tab strip
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Y",
                        color = YakuzaSilver,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    tabs.forEach { tab ->
                        val isActive = tab.id == activeTabId
                        val accent = if (tab.isPrivate) YakuzaPrivateAccent else YakuzaCrimson
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isActive) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(if (isActive) 1.5.dp else 0.5.dp, if (isActive) accent else MaterialTheme.colorScheme.outline),
                            modifier = Modifier.clickable { controller.selectTab(tab.id) },
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (tab.isPrivate) {
                                    Icon(Icons.Filled.VisibilityOff, contentDescription = s.privateBadge, tint = YakuzaPrivateAccent, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    text = tab.title.ifBlank { s.newTab },
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(120.dp),
                                )
                                IconButton(onClick = { controller.closeTab(tab.id) }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close tab", modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                    IconButton(onClick = { controller.newTab(isPrivate = false) }) {
                        Icon(Icons.Filled.Add, contentDescription = s.newTab)
                    }
                    IconButton(onClick = { controller.newTab(isPrivate = true) }) {
                        Icon(Icons.Filled.VisibilityOff, contentDescription = s.newPrivateTab, tint = YakuzaPrivateAccent)
                    }
                }
            }

            // Navigation & Omnibox toolbar
            Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(onClick = controller::goBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    IconButton(onClick = controller::goForward) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
                    }
                    IconButton(onClick = controller::reload) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reload")
                    }
                    IconButton(onClick = { controller.navigate(INTERNAL_HOME_URL) }) {
                        Icon(Icons.Filled.Home, contentDescription = "Home")
                    }
                    OutlinedTextField(
                        value = addressInput,
                        onValueChange = { addressInput = it },
                        placeholder = { Text(s.addressHint) },
                        leadingIcon = {
                            if (activeTab.isPrivate) {
                                Icon(Icons.Filled.VisibilityOff, null, tint = YakuzaPrivateAccent)
                            } else {
                                Icon(
                                    Icons.Filled.Lock,
                                    null,
                                    tint = if (activeTab.url.startsWith("https://")) YakuzaSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { controller.navigate(addressInput) }),
                        modifier = Modifier.weight(1f).focusRequester(addressFocus),
                    )
                    IconButton(onClick = controller::bookmarkActiveTab) {
                        Icon(Icons.Filled.Bookmark, contentDescription = s.addBookmark)
                    }
                    IconButton(onClick = { controller.setPanel(DesktopPanel.HISTORY) }) {
                        Icon(Icons.Filled.History, contentDescription = s.history)
                    }
                    IconButton(onClick = { controller.setPanel(DesktopPanel.DOWNLOADS) }) {
                        Icon(Icons.Filled.Download, contentDescription = s.downloads)
                    }
                    IconButton(onClick = { controller.setPanel(DesktopPanel.SETTINGS) }) {
                        Icon(Icons.Filled.Settings, contentDescription = s.settings)
                    }
                }
            }

            if (activeTab.isLoading) {
                LinearProgressIndicator(
                    progress = { (activeTab.progress / 100f).coerceIn(0f, 1f) },
                    color = if (activeTab.isPrivate) YakuzaPrivateAccent else YakuzaCrimson,
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )
            }

            if (findVisible) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = findQuery,
                        onValueChange = {
                            findQuery = it
                            controller.findInPage(it)
                        },
                        placeholder = { Text(s.findInPage) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        findVisible = false
                        findQuery = ""
                        controller.findInPage("")
                    }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close find")
                    }
                }
            }

            // Main content area
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (panel) {
                    DesktopPanel.BROWSER -> {
                        if (activeTab.url == INTERNAL_HOME_URL) {
                            DesktopHomeView(
                                isPrivate = activeTab.isPrivate,
                                strings = s,
                                blockedCount = blockedCount,
                                engineName = controller.engine.engineName,
                                onNavigate = controller::navigate,
                            )
                        } else {
                            val swingComponent = remember(activeTab.id, activeTab.url) {
                                controller.engineComponentForActiveTab()
                            }
                            if (swingComponent != null) {
                                SwingPanel(
                                    factory = { swingComponent },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                DesktopRuntimeNotice(
                                    title = s.runtimeUnavailableTitle,
                                    body = "${s.runtimeUnavailableBody}\n\nEngine: ${controller.engine.engineName}",
                                )
                            }
                        }
                    }

                    DesktopPanel.BOOKMARKS -> LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            Text(s.bookmarks, style = MaterialTheme.typography.headlineSmall)
                        }
                        if (bookmarks.isEmpty()) {
                            item { Text(s.emptyList, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(bookmarks, key = { it.id }) { bm ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth().clickable { controller.navigate(bm.url) },
                                ) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(bm.title, fontWeight = FontWeight.SemiBold)
                                            Text(bm.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { controller.deleteBookmark(bm.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    DesktopPanel.HISTORY -> LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(s.history, style = MaterialTheme.typography.headlineSmall)
                                TextButton(onClick = controller::clearHistory) { Text(s.clearHistory) }
                            }
                        }
                        if (history.isEmpty()) {
                            item { Text(s.emptyList, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(history, key = { it.id }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth().clickable { controller.navigate(item.url) },
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(item.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    DesktopPanel.DOWNLOADS -> LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item { Text(s.downloads, style = MaterialTheme.typography.headlineSmall) }
                        if (downloads.isEmpty()) {
                            item { Text(s.emptyList, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(downloads, key = { it.id }) { dl ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(dl.fileName, fontWeight = FontWeight.SemiBold)
                                        Text("${dl.status} · ${dl.url}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    DesktopPanel.SETTINGS -> LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item { Text(s.settings, style = MaterialTheme.typography.headlineSmall) }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SearchEngine.entries.forEach { engine ->
                                    FilterChip(
                                        selected = settings.searchEngine == engine,
                                        onClick = { controller.updateSettings { it.copy(searchEngine = engine) } },
                                        label = { Text(engine.displayName) },
                                    )
                                }
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = controller::toggleLanguage) { Text("${s.language}: ${settings.language.name}") }
                                Button(onClick = controller::cycleTheme) { Text("${s.theme}: ${settings.themeMode.name}") }
                            }
                        }
                        item {
                            DesktopToggleRow(s.adBlocker, settings.blockAdsAndTrackers) { v ->
                                controller.updateSettings { it.copy(blockAdsAndTrackers = v) }
                            }
                        }
                        item {
                            DesktopToggleRow(s.httpsFirst, settings.httpsFirst) { v ->
                                controller.updateSettings { it.copy(httpsFirst = v) }
                            }
                        }
                        item {
                            DesktopToggleRow(s.blockThirdPartyCookies, settings.blockThirdPartyCookies) { v ->
                                controller.updateSettings { it.copy(blockThirdPartyCookies = v) }
                            }
                        }
                        item {
                            DesktopToggleRow(s.blockPopups, settings.blockPopups) { v ->
                                controller.updateSettings { it.copy(blockPopups = v) }
                            }
                        }
                        item {
                            Text(
                                text = s.clearPrivateNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (statusMessage != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(statusMessage.orEmpty(), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = controller::clearStatus) { Text("OK") }
                    }
                }
            }
        }

        sslWarning?.let { warning ->
            AlertDialog(
                onDismissRequest = controller::dismissSslWarning,
                title = { Text(s.sslBlockedTitle) },
                text = { Text("${warning.host}\n${warning.reason}") },
                confirmButton = {
                    Button(
                        onClick = controller::dismissSslWarning,
                        colors = ButtonDefaults.buttonColors(containerColor = YakuzaCrimson),
                    ) { Text(s.sslBlockedDismiss) }
                },
            )
        }
    }
}

@Composable
private fun DesktopHomeView(
    isPrivate: Boolean,
    strings: DesktopStrings,
    blockedCount: Int,
    engineName: String,
    onNavigate: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Y",
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Black,
            color = if (isPrivate) YakuzaPrivateAccent else YakuzaSilver,
        )
        Text(strings.appName, style = MaterialTheme.typography.headlineMedium)
        Text(strings.homeGreeting, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.addressHint) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onNavigate(query) }),
            modifier = Modifier.width(520.dp),
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.Shield, null, tint = YakuzaCrimson)
            Text("Trackers blocked: $blockedCount · Engine: $engineName", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun DesktopRuntimeNotice(title: String, body: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.width(520.dp).padding(24.dp),
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = YakuzaCrimson)
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun DesktopToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
