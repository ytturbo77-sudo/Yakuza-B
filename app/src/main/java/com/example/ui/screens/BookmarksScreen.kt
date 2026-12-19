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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.config.LocalYakuzaStrings
import com.example.model.BookmarkItem
import com.example.ui.components.BookmarkEditorDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SubScreenHeader
import com.example.ui.theme.CrimsonPrimary

@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkItem>,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onAddOrUpdate: (id: String?, title: String, url: String, folder: String) -> Unit,
    onDelete: (String) -> Unit,
    onPromoteToShortcut: (title: String, url: String) -> Unit,
) {
    val s = LocalYakuzaStrings.current
    var query by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var editingItem by remember { mutableStateOf<BookmarkItem?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val folders = remember(bookmarks) {
        bookmarks.map { it.folder }.distinct().sorted()
    }
    val filtered = remember(bookmarks, query, selectedFolder) {
        bookmarks.filter { bm ->
            val matchesFolder = selectedFolder == null || bm.folder == selectedFolder
            val matchesQuery = query.isBlank() ||
                bm.title.contains(query, ignoreCase = true) ||
                bm.url.contains(query, ignoreCase = true) ||
                bm.folder.contains(query, ignoreCase = true)
            matchesFolder && matchesQuery
        }
    }

    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            SubScreenHeader(
                title = s.bookmarks,
                onBack = onBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = CrimsonPrimary,
                contentColor = Color.White,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("bookmarks_add_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = s.addBookmark)
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(s.searchBookmarks) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("bookmarks_search_input"),
            )

            if (folders.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = selectedFolder == null,
                            onClick = { selectedFolder = null },
                            label = { Text("All") },
                        )
                    }
                    items(folders) { folder ->
                        FilterChip(
                            selected = selectedFolder == folder,
                            onClick = { selectedFolder = if (selectedFolder == folder) null else folder },
                            label = { Text(folder) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (filtered.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Filled.Bookmark,
                    title = s.noBookmarks,
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { bm ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUrl(bm.url) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bookmark,
                                    contentDescription = null,
                                    tint = CrimsonPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bm.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${bm.folder} · ${bm.url}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onPromoteToShortcut(bm.title, bm.url) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.StarOutline,
                                        contentDescription = s.addShortcut,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { editingItem = bm },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = s.edit,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onDelete(bm.id) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = s.delete,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        BookmarkEditorDialog(
            dialogTitle = s.addBookmark,
            initialTitle = "",
            initialUrl = "https://",
            initialFolder = selectedFolder ?: "General",
            onDismiss = { showAddDialog = false },
            onSave = { title, url, folder ->
                onAddOrUpdate(null, title, url, folder)
                showAddDialog = false
            },
        )
    }

    editingItem?.let { bm ->
        BookmarkEditorDialog(
            dialogTitle = s.editBookmark,
            initialTitle = bm.title,
            initialUrl = bm.url,
            initialFolder = bm.folder,
            onDismiss = { editingItem = null },
            onSave = { title, url, folder ->
                onAddOrUpdate(bm.id, title, url, folder)
                editingItem = null
            },
        )
    }
}
