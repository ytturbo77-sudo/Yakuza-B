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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutFromYakuza
import com.example.config.LocalYakuzaStrings
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.YakuzaLogoEmblem
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.SuccessGreen
import com.google.firebase.auth.FirebaseUser

@Composable
fun AccountScreen(
    currentUser: FirebaseUser?,
    syncStatus: String?,
    isSyncing: Boolean,
    bookmarksCount: Int,
    historyCount: Int,
    shortcutsCount: Int,
    onBack: () -> Unit,
    onSyncNow: () -> Unit,
    onAuthFeedback: (String) -> Unit,
) {
    val s = LocalYakuzaStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isSigningIn by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SubScreenHeader(title = s.accountSync, onBack = onBack)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (currentUser != null) SuccessGreen.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outline
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (currentUser != null) Icons.Filled.CheckCircle else Icons.Filled.AccountCircle,
                                contentDescription = null,
                                tint = if (currentUser != null) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (currentUser != null) s.signedInAs else s.accountSync,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = currentUser?.displayName
                                        ?: currentUser?.email
                                        ?: s.notSignedIn,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (currentUser?.email != null && currentUser.displayName != null) {
                                    Text(
                                        text = currentUser.email.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (!syncStatus.isNullOrBlank()) {
                            Text(
                                text = syncStatus,
                                style = MaterialTheme.typography.labelMedium,
                                color = SuccessGreen,
                            )
                        }

                        if (currentUser == null) {
                            Button(
                                onClick = {
                                    isSigningIn = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onAuthSuccess = {
                                            isSigningIn = false
                                            onAuthFeedback("Signed in with Google")
                                        },
                                        onAuthError = { msg ->
                                            isSigningIn = false
                                            onAuthFeedback(msg)
                                        },
                                        onAuthCancelled = {
                                            isSigningIn = false
                                        },
                                    )
                                },
                                enabled = !isSigningIn,
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("google_sign_in_button"),
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White,
                                    )
                                } else {
                                    Text(s.signInWithGoogle)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = !isSyncing,
                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                    modifier = Modifier.weight(1f).testTag("sync_now_button"),
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White,
                                        )
                                    } else {
                                        Icon(Icons.Filled.Sync, null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(s.syncNow)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        signOutFromYakuza(credentialManager, scope) {
                                            onAuthFeedback("Signed out")
                                        }
                                    },
                                    modifier = Modifier.testTag("sign_out_button"),
                                ) {
                                    Icon(Icons.Filled.Logout, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.signOut)
                                }
                            }
                        }
                    }
                }
            }

            // Sync Scope Cards
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (currentUser != null) s.syncedStatus else s.localOnlyStatus,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        SyncCategoryRow(Icons.Filled.Bookmark, s.syncBookmarks, "$bookmarksCount local", currentUser != null)
                        SyncCategoryRow(Icons.Filled.History, s.syncHistory, "$historyCount local", currentUser != null)
                        SyncCategoryRow(Icons.Filled.Star, s.syncShortcuts, "$shortcutsCount local", currentUser != null)
                        SyncCategoryRow(Icons.Filled.Settings, s.syncSettings, "Preferences", currentUser != null)
                    }
                }
            }

            // Transparent status for additional identity providers
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Email, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(s.emailAuthTitle, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = s.providerRequiresConsole,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Key, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(s.microsoftAuthTitle, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = s.providerRequiresConsole,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncCategoryRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    detail: String,
    active: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            text = if (active) "Synced · $detail" else "Local · $detail",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AboutScreen(
    diagnosticsLog: List<String>,
    onBack: () -> Unit,
) {
    val s = LocalYakuzaStrings.current
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SubScreenHeader(title = s.about, onBack = onBack)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    YakuzaLogoEmblem(size = 86.dp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("YAKUZA B", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${s.versionLabel} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Engine & Architecture", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "• Real Android WebView engine with per-tab state isolation\n" +
                                "• Strict SSL certificate handling & HTTPS-first navigation\n" +
                                "• OkHttp streaming downloads manager with FileProvider\n" +
                                "• Room local cache + DataStore prefs + Firestore cloud sync\n" +
                                "• Yakuza AI powered by Firebase AI Logic + App Check\n" +
                                "• English (LTR) & Arabic (RTL) native layouts",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Text(s.diagnostics, style = MaterialTheme.typography.titleMedium)
            }

            if (diagnosticsLog.isEmpty()) {
                item {
                    Text(
                        text = "No diagnostic events recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(diagnosticsLog) { entry ->
                    Text(
                        text = entry,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
