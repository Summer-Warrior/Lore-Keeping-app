package com.example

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
import com.example.auth.authStateFlow
import com.example.auth.configureAppCheck
import com.example.data.repository.FirestoreInitializer
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.LoreWeaverWorkspace
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Initialize provisioned enterprise Firestore database instance
        FirestoreInitializer.getInstance(this)

        enableEdgeToEdge()
        val initialOpenDiscord = intent?.data?.scheme == "loreweaver"
        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LoreWeaverAppNavigation(initialOpenDiscord = initialOpenDiscord)
                }
            }
        }
    }
}

@Composable
fun LoreWeaverAppNavigation(
    auth: FirebaseAuth = Firebase.auth,
    initialOpenDiscord: Boolean = false
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var openDiscordAfterAuth by remember { mutableStateOf(initialOpenDiscord) }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { openDiscord ->
                openDiscordAfterAuth = openDiscord
            }
        )
    } else {
        key(user.uid) {
            LoreWeaverWorkspace(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "Chronicle Writer",
                userEmail = user.email ?: "",
                initialOpenDiscordHub = openDiscordAfterAuth
            )
        }
    }
}
