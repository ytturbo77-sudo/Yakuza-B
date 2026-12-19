package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.config.LocalYakuzaStrings
import com.example.model.BrowserTab
import com.example.model.ClosedTabRecord
import com.example.model.INTERNAL_HOME_URL
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.domainInitial
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.PrivateAccent

@Composable
fun TabsManagerScreen(
    tabs: List<BrowserTab>,
    activeTabId: String,
    closedTabs: List<ClosedTabRecord>,
    onBack: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCloseAll: (privateOnly: Boolean) -> Unit,
    onNewTab: (isPrivate: Boolean) -> Unit,
    onRestoreClosed: () -> Unit,
) {
    val s = LocalYakuzaStrings.current
    val initialMode = if (tabs.firstOrNull { it.id == activeTabId }?.isPrivate == true) 1 else 0
    var selectedSection by remember { mutableIntStateOf(initialMode) }
    val showPrivate = selectedSection == 1
    val normalTabs = tabs.filter { !it.isPrivate }
    val privateTabs = tabs.filter { it.isPrivate }
    val displayed = if (showPrivate) privateTabs else normalTabs

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SubScreenHeader(
            title = "${s.tabs} (${tabs.size})",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { onCloseAll(showPrivate) },
                    modifier = Modifier.testTag("tabs_close_all_button"),
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = s.closeAll)
                }
            },
        )

        TabRow(
            selectedTabIndex = selectedSection,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedSection]),
                    color = if (showPrivate) PrivateAccent else CrimsonPrimary,
                )
            },
        ) {
            Tab(
                selected = !showPrivate,
                onClick = { selectedSection = 0 },
                text = { Text("${s.normalTabs} (${normalTabs.size})") },
                icon = { Icon(Icons.Filled.Public, null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tabs_section_normal"),
            )
            Tab(
                selected = showPrivate,
                onClick = { selectedSection = 1 },
                text = { Text("${s.privateTabs} (${privateTabs.size})") },
                icon = { Icon(Icons.Filled.VisibilityOff, null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tabs_section_private"),
            )
        }

        if (!showPrivate && closedTabs.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Restore, null, tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = closedTabs.first().title,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onRestoreClosed,
                        modifier = Modifier.testTag("tabs_restore_closed_button"),
                    ) {
                        Text(s.restoreTab)
                    }
                }
            }
        }

        if (displayed.isEmpty()) {
            EmptyStatePanel(
                icon = if (showPrivate) Icons.Filled.VisibilityOff else Icons.Filled.Tab,
                title = s.noTabsOpen,
                subtitle = if (showPrivate) s.privateLimitationsBody else null,
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(displayed, key = { it.id }) { tab ->
                    val isActive = tab.id == activeTabId
                    val accent = if (tab.isPrivate) PrivateAccent else CrimsonPrimary
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .testTag("tab_card_${tab.id}")
                            .clickable { onSelectTab(tab.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (tab.isPrivate) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            width = if (isActive) 2.dp else 1.dp,
                            color = if (isActive) accent else MaterialTheme.colorScheme.outline,
                        ),
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = tab.title.ifBlank { "Tab" },
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { onCloseTab(tab.id) },
                                    modifier = Modifier.testTag("close_tab_${tab.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = s.close,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainerLowest,
                                        RoundedCornerShape(10.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(8.dp),
                                ) {
                                    Text(
                                        text = if (tab.url == INTERNAL_HOME_URL) "Y" else domainInitial(tab.url),
                                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                        color = accent,
                                    )
                                    Text(
                                        text = if (tab.url == INTERNAL_HOME_URL) s.home else tab.url.substringAfter("://"),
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

        // Bottom controls
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { onNewTab(true) },
                    modifier = Modifier.weight(1f).testTag("new_private_tab_button"),
                ) {
                    Icon(Icons.Filled.VisibilityOff, null, modifier = Modifier.size(18.dp), tint = PrivateAccent)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.newPrivateTab, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = { onNewTab(showPrivate) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showPrivate) PrivateAccent else CrimsonPrimary,
                    ),
                    modifier = Modifier.weight(1f).testTag("new_tab_button"),
                ) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.newTab, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
