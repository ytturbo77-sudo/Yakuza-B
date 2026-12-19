package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.model.SslWarningInfo
import com.example.ui.PendingPermissionPrompt
import com.example.ui.theme.CrimsonPrimary

@Composable
fun StrictSslWarningDialog(
    warning: SslWarningInfo,
    onDismissSafe: () -> Unit,
) {
    val s = LocalYakuzaStrings.current
    var showDetails by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismissSafe,
        icon = {
            Icon(
                imageVector = Icons.Filled.GppBad,
                contentDescription = null,
                tint = CrimsonPrimary,
                modifier = Modifier.size(34.dp),
            )
        },
        title = {
            Text(text = s.sslWarningTitle, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = s.sslWarningBody, style = MaterialTheme.typography.bodyMedium)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = warning.host,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = warning.reason,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (showDetails) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "URL: ${warning.url}\nSubject: ${warning.certificateSubject}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                TextButton(
                    onClick = { showDetails = !showDetails },
                    modifier = Modifier.testTag("ssl_details_toggle"),
                ) {
                    Text(s.viewDetails)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismissSafe,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier.testTag("ssl_back_safe_button"),
            ) {
                Text(s.goBackSafe)
            }
        },
    )
}

@Composable
fun SitePermissionDialog(
    prompt: PendingPermissionPrompt,
    onResolve: (granted: Boolean, remember: Boolean) -> Unit,
) {
    val s = LocalYakuzaStrings.current
    var rememberDecision by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = { onResolve(false, false) },
        icon = {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(s.permissionRequestTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${prompt.info.origin} requests access to: ${prompt.info.permissionTypes.joinToString(", ")}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = rememberDecision,
                        onCheckedChange = { rememberDecision = it },
                        modifier = Modifier.testTag("permission_remember_checkbox"),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (s.isArabic) "تذكر القرار لهذا الموقع" else "Remember decision for this site",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onResolve(true, rememberDecision) },
                modifier = Modifier.testTag("permission_allow_button"),
            ) {
                Text(s.permissionAllow)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = { onResolve(false, rememberDecision) },
                modifier = Modifier.testTag("permission_deny_button"),
            ) {
                Text(s.permissionDeny)
            }
        },
    )
}

@Composable
fun BookmarkEditorDialog(
    dialogTitle: String,
    initialTitle: String,
    initialUrl: String,
    initialFolder: String = "General",
    includeFolder: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (title: String, url: String, folder: String) -> Unit,
) {
    val s = LocalYakuzaStrings.current
    var title by remember { mutableStateOf(initialTitle) }
    var url by remember { mutableStateOf(initialUrl) }
    var folder by remember { mutableStateOf(initialFolder) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(s.titleLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_title_input"),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(s.urlLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_url_input"),
                )
                if (includeFolder) {
                    OutlinedTextField(
                        value = folder,
                        onValueChange = { folder = it },
                        label = { Text(s.folderLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("editor_folder_input"),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, url, folder) },
                modifier = Modifier.testTag("editor_save_button"),
            ) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancel)
            }
        },
    )
}
