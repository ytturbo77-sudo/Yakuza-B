package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.config.LocalYakuzaStrings
import com.example.model.DownloadItem
import com.example.model.DownloadStatus
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.formatBytes
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
fun DownloadsScreen(
    downloads: List<DownloadItem>,
    downloadFolderPath: String,
    onBack: () -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (DownloadItem) -> Unit,
    onOpen: (DownloadItem) -> Unit,
    onShare: (DownloadItem) -> Unit,
    onDelete: (DownloadItem) -> Unit,
) {
    val s = LocalYakuzaStrings.current
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SubScreenHeader(title = s.downloads, onBack = onBack)

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(s.downloadLocation, style = MaterialTheme.typography.labelLarge)
                Text(
                    text = downloadFolderPath,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (downloads.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Download,
                title = s.noDownloads,
                subtitle = s.localFolderNote,
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(downloads, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when (item.status) {
                                        DownloadStatus.COMPLETED -> Icons.Filled.CheckCircle
                                        DownloadStatus.FAILED -> Icons.Filled.ErrorOutline
                                        DownloadStatus.CANCELLED -> Icons.Filled.Cancel
                                        DownloadStatus.IN_PROGRESS -> Icons.Filled.Download
                                    },
                                    contentDescription = item.status.name,
                                    tint = when (item.status) {
                                        DownloadStatus.COMPLETED -> SuccessGreen
                                        DownloadStatus.FAILED -> CrimsonPrimary
                                        DownloadStatus.CANCELLED -> WarningAmber
                                        DownloadStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.fileName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sizeLabel = if (item.totalBytes > 0) {
                                        "${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}"
                                    } else {
                                        formatBytes(item.downloadedBytes)
                                    }
                                    Text(
                                        text = "${item.status.name} · $sizeLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (item.status == DownloadStatus.IN_PROGRESS) {
                                Spacer(modifier = Modifier.height(10.dp))
                                if (item.totalBytes > 0) {
                                    LinearProgressIndicator(
                                        progress = { (item.downloadedBytes.toFloat() / item.totalBytes).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(4.dp),
                                        color = CrimsonPrimary,
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().height(4.dp),
                                        color = CrimsonPrimary,
                                    )
                                }
                            }

                            if (!item.errorMessage.isNullOrBlank() && item.status != DownloadStatus.COMPLETED) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.errorMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                if (item.status == DownloadStatus.IN_PROGRESS) {
                                    IconButton(
                                        onClick = { onCancel(item.id) },
                                        modifier = Modifier.testTag("download_cancel_${item.id}"),
                                    ) {
                                        Icon(Icons.Filled.Cancel, contentDescription = s.cancel)
                                    }
                                }
                                if (item.status == DownloadStatus.FAILED || item.status == DownloadStatus.CANCELLED) {
                                    IconButton(onClick = { onRetry(item) }) {
                                        Icon(Icons.Filled.Refresh, contentDescription = s.retry)
                                    }
                                }
                                if (item.status == DownloadStatus.COMPLETED) {
                                    IconButton(onClick = { onOpen(item) }) {
                                        Icon(Icons.Filled.OpenInNew, contentDescription = s.open)
                                    }
                                    IconButton(onClick = { onShare(item) }) {
                                        Icon(Icons.Filled.Share, contentDescription = s.share)
                                    }
                                }
                                IconButton(onClick = { onDelete(item) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = s.delete)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
