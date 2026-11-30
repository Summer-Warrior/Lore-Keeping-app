package io.summerwarrior.loreweaver.auth

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import io.summerwarrior.loreweaver.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom

private const val TAG = "Auth"
private const val DISCORD_PREFS = "loreweaver_discord_link_prefs"
private const val KEY_LINKED_HANDLE = "linked_discord_handle"
private const val KEY_LINKED_GUILD = "linked_discord_guild"
private const val KEY_LINKED_ID = "linked_discord_id"

private const val DISCORD_PKCE_PREFS = "loreweaver_discord_pkce_state"
private const val KEY_PKCE_VERIFIER = "pending_code_verifier"
private const val KEY_PKCE_STATE = "pending_oauth_state"
private const val KEY_PKCE_CLIENT_ID = "pending_client_id"
private const val KEY_PKCE_CREATED_AT = "pending_created_at"
private const val PKCE_SESSION_TTL_MS = 15L * 60L * 1000L // 15 minutes

const val DISCORD_REDIRECT_URI = "loreweaver://discord-auth"

data class CachedDiscordLink(
    val handle: String,
    val guildName: String,
    val discordUserId: String
)

data class PkceSession(
    val codeVerifier: String,
    val codeChallenge: String,
    val state: String,
    val codeChallengeMethod: String = "S256"
)

sealed class DiscordOAuthCallbackResult {
    data class CodeVerifiedAwaitingTokenExchange(
        val authorizationCodePreview: String,
        val verifiedState: String,
        val clientId: String,
        val message: String
    ) : DiscordOAuthCallbackResult()

    data class Failed(val reason: String) : DiscordOAuthCallbackResult()
}

/**
 * Pure-Kotlin RFC 7636 PKCE generator & callback validator (safe on Android API 24+ and JVM unit tests).
 */
object DiscordOAuthPkce {

    private val secureRandom = SecureRandom()
    private val BASE64_URL_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_".toCharArray()

    /**
     * Pure-Kotlin RFC 4648 URL-safe Base64 encoder without padding ('='), compatible with API 24+ & JVM.
     */
    fun base64UrlEncodeNoPadding(input: ByteArray): String {
        if (input.isEmpty()) return ""
        val out = StringBuilder((input.size * 4 + 2) / 3)
        var i = 0
        while (i < input.size) {
            val b0 = input[i].toInt() and 0xFF
            val hasB1 = i + 1 < input.size
            val hasB2 = i + 2 < input.size
            val b1 = if (hasB1) input[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) input[i + 2].toInt() and 0xFF else 0

            out.append(BASE64_URL_ALPHABET[b0 ushr 2])
            out.append(BASE64_URL_ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (hasB1) {
                out.append(BASE64_URL_ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            }
            if (hasB2) {
                out.append(BASE64_URL_ALPHABET[b2 and 0x3F])
            }
            i += 3
        }
        return out.toString()
    }

    /**
     * Generates a cryptographically strong RFC 7636 code_verifier (43-128 URL-safe chars; 32 random bytes -> 43 chars).
     */
    fun generateCodeVerifier(numBytes: Int = 48): String {
        val safeLen = numBytes.coerceIn(32, 96)
        val bytes = ByteArray(safeLen)
        secureRandom.nextBytes(bytes)
        return base64UrlEncodeNoPadding(bytes)
    }

    /**
     * Generates a high-entropy OAuth2 CSRF state nonce.
     */
    fun generateStateNonce(numBytes: Int = 24): String {
        val safeLen = numBytes.coerceIn(16, 48)
        val bytes = ByteArray(safeLen)
        secureRandom.nextBytes(bytes)
        return base64UrlEncodeNoPadding(bytes)
    }

    /**
     * Computes S256 PKCE code_challenge = BASE64URL-ENCODE(SHA256(ASCII(code_verifier))).
     */
    fun computeCodeChallenge(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        return base64UrlEncodeNoPadding(digest)
    }

    fun createSession(): PkceSession {
        val verifier = generateCodeVerifier()
        val challenge = computeCodeChallenge(verifier)
        val state = generateStateNonce()
        return PkceSession(
            codeVerifier = verifier,
            codeChallenge = challenge,
            state = state,
            codeChallengeMethod = "S256"
        )
    }

    /**
     * Builds the Discord OAuth2 Authorization Code + PKCE URL (`response_type=code`).
     */
    fun buildAuthorizeUrl(
        clientId: String,
        session: PkceSession,
        redirectUri: String = DISCORD_REDIRECT_URI,
        scope: String = "identify guilds"
    ): String {
        val encodedRedirect = java.net.URLEncoder.encode(redirectUri, "UTF-8")
        val encodedScope = java.net.URLEncoder.encode(scope, "UTF-8")
        val encodedClient = java.net.URLEncoder.encode(clientId.trim(), "UTF-8")
        val encodedChallenge = java.net.URLEncoder.encode(session.codeChallenge, "UTF-8")
        val encodedState = java.net.URLEncoder.encode(session.state, "UTF-8")
        return "https://discord.com/oauth2/authorize" +
            "?client_id=$encodedClient" +
            "&redirect_uri=$encodedRedirect" +
            "&response_type=code" +
            "&scope=$encodedScope" +
            "&code_challenge=$encodedChallenge" +
            "&code_challenge_method=${session.codeChallengeMethod}" +
            "&state=$encodedState"
    }

    /**
     * Validates an incoming OAuth2 callback's query parameters against the stored PKCE state.
     */
    fun validateCallbackParams(
        expectedState: String?,
        pendingVerifier: String?,
        pendingClientId: String,
        callbackCode: String?,
        callbackState: String?,
        callbackError: String?,
        callbackErrorDescription: String?
    ): DiscordOAuthCallbackResult {
        if (!callbackError.isNullOrBlank()) {
            val detail = callbackErrorDescription?.takeIf { it.isNotBlank() } ?: callbackError
            return DiscordOAuthCallbackResult.Failed(
                "Discord authorization was declined or returned an error: $detail"
            )
        }
        if (expectedState.isNullOrBlank() || pendingVerifier.isNullOrBlank()) {
            return DiscordOAuthCallbackResult.Failed(
                "No active Discord PKCE authorization session was found (or the session expired). Start Discord authorization from Identity settings."
            )
        }
        if (callbackState.isNullOrBlank()) {
            return DiscordOAuthCallbackResult.Failed(
                "Discord callback rejected: missing OAuth2 state parameter."
            )
        }
        val stateMatches = MessageDigest.isEqual(
            expectedState.toByteArray(Charsets.UTF_8),
            callbackState.toByteArray(Charsets.UTF_8)
        )
        if (!stateMatches) {
            return DiscordOAuthCallbackResult.Failed(
                "Discord callback rejected: OAuth2 state verification failed (possible CSRF mismatch)."
            )
        }
        if (callbackCode.isNullOrBlank()) {
            return DiscordOAuthCallbackResult.Failed(
                "Discord callback rejected: authorization code was missing."
            )
        }

        val maskedPreview = if (callbackCode.length > 8) {
            "${callbackCode.take(4)}…${callbackCode.takeLast(4)}"
        } else {
            "••••"
        }
        return DiscordOAuthCallbackResult.CodeVerifiedAwaitingTokenExchange(
            authorizationCodePreview = maskedPreview,
            verifiedState = callbackState,
            clientId = pendingClientId,
            message = "Discord PKCE authorization code ($maskedPreview) and state verified! " +
                "Because Discord's /oauth2/token endpoint requires a server-side client secret or backend token proxy (never bundled inside an Android APK), " +
                "complete token exchange on your backend or save your Discord handle & webhook below."
        )
    }
}

fun saveCachedDiscordLink(
    context: Context,
    handle: String,
    guildName: String,
    discordUserId: String
) {
    context.getSharedPreferences(DISCORD_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_LINKED_HANDLE, handle)
        .putString(KEY_LINKED_GUILD, guildName)
        .putString(KEY_LINKED_ID, discordUserId)
        .apply()
}

fun clearCachedDiscordLink(context: Context) {
    context.getSharedPreferences(DISCORD_PREFS, Context.MODE_PRIVATE)
        .edit()
        .clear()
        .apply()
}

fun getCachedDiscordLink(context: Context): CachedDiscordLink? {
    val prefs = context.getSharedPreferences(DISCORD_PREFS, Context.MODE_PRIVATE)
    val handle = prefs.getString(KEY_LINKED_HANDLE, null)?.takeIf { it.isNotBlank() } ?: return null
    val guild = prefs.getString(KEY_LINKED_GUILD, "") ?: ""
    val id = prefs.getString(KEY_LINKED_ID, "") ?: ""
    return CachedDiscordLink(handle = handle, guildName = guild, discordUserId = id)
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (e: Exception) {
        onUnauthenticated()
        return
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(context, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                Firebase.auth.signInWithCredential(authCredential).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (e: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

    scope.launch {
        try {
            val activityContext = context as? Activity ?: context
            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                Firebase.auth.signInWithCredential(authCredential).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed")
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

/**
 * Launches Discord OAuth2 Authorization Code + PKCE (`response_type=code`, `code_challenge_method=S256`, `state`)
 * and stores the pending one-time verifier/state in private SharedPreferences for callback verification.
 */
fun launchDiscordOAuthBrowser(context: Context, customClientId: String = ""): PkceSession? {
    val trimmedClientId = customClientId.trim()
    val session = if (trimmedClientId.isNotBlank()) DiscordOAuthPkce.createSession() else null
    val uri = if (session != null) {
        context.getSharedPreferences(DISCORD_PKCE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PKCE_VERIFIER, session.codeVerifier)
            .putString(KEY_PKCE_STATE, session.state)
            .putString(KEY_PKCE_CLIENT_ID, trimmedClientId)
            .putLong(KEY_PKCE_CREATED_AT, System.currentTimeMillis())
            .apply()
        Uri.parse(DiscordOAuthPkce.buildAuthorizeUrl(trimmedClientId, session))
    } else {
        Uri.parse("https://discord.com/developers/applications")
    }
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        Log.e(TAG, "Unable to open browser for Discord OAuth", e)
    }
    return session
}

/**
 * Parses and validates an incoming `loreweaver://discord-auth` OAuth2 PKCE callback URI.
 * Consumes (clears) the pending PKCE session immediately to prevent replay.
 */
fun handleDiscordOAuthCallbackUri(context: Context, callbackUri: Uri?): DiscordOAuthCallbackResult? {
    if (callbackUri == null) return null
    if (!callbackUri.scheme.equals("loreweaver", ignoreCase = true) ||
        !callbackUri.host.equals("discord-auth", ignoreCase = true)
    ) {
        return null
    }

    val prefs = context.getSharedPreferences(DISCORD_PKCE_PREFS, Context.MODE_PRIVATE)
    val expectedState = prefs.getString(KEY_PKCE_STATE, null)
    val pendingVerifier = prefs.getString(KEY_PKCE_VERIFIER, null)
    val pendingClientId = prefs.getString(KEY_PKCE_CLIENT_ID, "").orEmpty()
    val createdAt = prefs.getLong(KEY_PKCE_CREATED_AT, 0L)

    // Consume pending session immediately (one-time use)
    prefs.edit().clear().apply()

    val isExpired = createdAt > 0L && (System.currentTimeMillis() - createdAt) > PKCE_SESSION_TTL_MS
    if (isExpired) {
        return DiscordOAuthCallbackResult.Failed(
            "Discord PKCE authorization session expired after 15 minutes. Please retry authorization."
        )
    }

    return DiscordOAuthPkce.validateCallbackParams(
        expectedState = expectedState,
        pendingVerifier = pendingVerifier,
        pendingClientId = pendingClientId,
        callbackCode = callbackUri.getQueryParameter("code"),
        callbackState = callbackUri.getQueryParameter("state"),
        callbackError = callbackUri.getQueryParameter("error"),
        callbackErrorDescription = callbackUri.getQueryParameter("error_description")
    )
}
