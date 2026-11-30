package io.summerwarrior.loreweaver

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.summerwarrior.loreweaver.auth.DiscordOAuthCallbackResult
import io.summerwarrior.loreweaver.auth.authStateFlow
import io.summerwarrior.loreweaver.auth.configureAppCheck
import io.summerwarrior.loreweaver.auth.handleDiscordOAuthCallbackUri
import io.summerwarrior.loreweaver.data.repository.FirestoreInitializer
import io.summerwarrior.loreweaver.ui.screens.AuthScreen
import io.summerwarrior.loreweaver.ui.screens.LoreWeaverWorkspace
import io.summerwarrior.loreweaver.ui.theme.MyApplicationTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    private var discordOAuthCallbackResult by mutableStateOf<DiscordOAuthCallbackResult?>(null)
    private var openDiscordHubFromIntent by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Initialize provisioned enterprise Firestore database instance
        FirestoreInitializer.getInstance(this)

        // STEP 3: Parse incoming loreweaver://discord-auth PKCE callback URI if present
        processDiscordCallbackIntent(intent)

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LoreWeaverAppNavigation(
                        initialOpenDiscord = openDiscordHubFromIntent,
                        discordCallbackResult = discordOAuthCallbackResult,
                        onClearDiscordCallbackResult = {
                            discordOAuthCallbackResult = null
                            openDiscordHubFromIntent = false
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        processDiscordCallbackIntent(intent)
    }

    private fun processDiscordCallbackIntent(incomingIntent: Intent?) {
        val dataUri = incomingIntent?.data ?: return
        if (dataUri.scheme.equals("loreweaver", ignoreCase = true) &&
            dataUri.host.equals("discord-auth", ignoreCase = true)
        ) {
            openDiscordHubFromIntent = true
            discordOAuthCallbackResult = handleDiscordOAuthCallbackUri(this, dataUri)
        }
    }
}

@Composable
fun LoreWeaverAppNavigation(
    auth: FirebaseAuth = Firebase.auth,
    initialOpenDiscord: Boolean = false,
    discordCallbackResult: DiscordOAuthCallbackResult? = null,
    onClearDiscordCallbackResult: () -> Unit = {}
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var openDiscordAfterAuth by remember(initialOpenDiscord) { mutableStateOf(initialOpenDiscord) }
    var isOfflineDraftMode by remember { mutableStateOf(false) }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                LoreWeaverWorkspace(
                    currentUserId = user.uid,
                    userDisplayName = user.displayName ?: "Chronicle Writer",
                    userEmail = user.email ?: "",
                    initialOpenDiscordHub = openDiscordAfterAuth || initialOpenDiscord,
                    isOfflineMode = false,
                    discordCallbackResult = discordCallbackResult,
                    onConsumeDiscordCallbackResult = onClearDiscordCallbackResult,
                    onExitOfflineMode = { isOfflineDraftMode = false }
                )
            }
        }

        isOfflineDraftMode -> {
            key("offline_local_draft") {
                LoreWeaverWorkspace(
                    currentUserId = "offline_local_draft",
                    userDisplayName = "Offline Draft Writer",
                    userEmail = "Local Draft Mode (No Cloud Sync)",
                    initialOpenDiscordHub = openDiscordAfterAuth || initialOpenDiscord,
                    isOfflineMode = true,
                    discordCallbackResult = discordCallbackResult,
                    onConsumeDiscordCallbackResult = onClearDiscordCallbackResult,
                    onExitOfflineMode = { isOfflineDraftMode = false }
                )
            }
        }

        else -> {
            AuthScreen(
                onAuthSuccess = { openDiscord ->
                    isOfflineDraftMode = false
                    openDiscordAfterAuth = openDiscord
                },
                onContinueOfflineDraft = {
                    isOfflineDraftMode = true
                }
            )
        }
    }
}
