package io.summerwarrior.loreweaver.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscordPkceAuthTest {

    @Test
    fun computeCodeChallenge_matchesRfc7636AppendixBTestVector() {
        // Official RFC 7636 Appendix B test vector
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"

        val actualChallenge = DiscordOAuthPkce.computeCodeChallenge(verifier)

        assertEquals(expectedChallenge, actualChallenge)
        assertFalse("PKCE S256 challenge must not contain '=' padding", actualChallenge.contains('='))
        assertFalse("PKCE S256 challenge must be URL-safe (no '+')", actualChallenge.contains('+'))
        assertFalse("PKCE S256 challenge must be URL-safe (no '/')", actualChallenge.contains('/'))
    }

    @Test
    fun createSession_generatesValidUnpaddedUniqueVerifierChallengeAndState() {
        val sessionA = DiscordOAuthPkce.createSession()
        val sessionB = DiscordOAuthPkce.createSession()

        val urlSafeRegex = Regex("^[A-Za-z0-9_-]+$")

        assertTrue("Verifier must be 43..128 chars", sessionA.codeVerifier.length in 43..128)
        assertTrue("Verifier must use URL-safe unpadded alphabet", urlSafeRegex.matches(sessionA.codeVerifier))
        assertTrue("Challenge must use URL-safe unpadded alphabet", urlSafeRegex.matches(sessionA.codeChallenge))
        assertTrue("State nonce must be at least 22 chars", sessionA.state.length >= 22)
        assertTrue("State nonce must use URL-safe unpadded alphabet", urlSafeRegex.matches(sessionA.state))
        assertEquals("S256", sessionA.codeChallengeMethod)
        assertEquals(
            DiscordOAuthPkce.computeCodeChallenge(sessionA.codeVerifier),
            sessionA.codeChallenge
        )
        assertNotEquals("Each PKCE session must produce a fresh verifier", sessionA.codeVerifier, sessionB.codeVerifier)
        assertNotEquals("Each PKCE session must produce a fresh CSRF state", sessionA.state, sessionB.state)
    }

    @Test
    fun buildAuthorizeUrl_usesAuthorizationCodeAndPkceNotImplicitTokenGrant() {
        val session = DiscordOAuthPkce.createSession()
        val url = DiscordOAuthPkce.buildAuthorizeUrl(
            clientId = "123456789012345678",
            session = session
        )

        assertTrue(url.startsWith("https://discord.com/oauth2/authorize?"))
        assertTrue("Must use authorization code flow", url.contains("response_type=code"))
        assertFalse("Must NOT use deprecated implicit token grant", url.contains("response_type=token"))
        assertTrue("Must include S256 method", url.contains("code_challenge_method=S256"))
        assertTrue("Must include code_challenge", url.contains("code_challenge=${session.codeChallenge}"))
        assertTrue("Must include state nonce", url.contains("state=${session.state}"))
        assertTrue(
            "Must include loreweaver://discord-auth redirect URI",
            url.contains("redirect_uri=loreweaver%3A%2F%2Fdiscord-auth")
        )
    }

    @Test
    fun validateCallbackParams_acceptsMatchingStateAndRejectsTamperedOrInvalidCallbacks() {
        val session = DiscordOAuthPkce.createSession()

        // 1. Valid code + matching state
        val validResult = DiscordOAuthPkce.validateCallbackParams(
            expectedState = session.state,
            pendingVerifier = session.codeVerifier,
            pendingClientId = "client_999",
            callbackCode = "abc123456789xyz",
            callbackState = session.state,
            callbackError = null,
            callbackErrorDescription = null
        )
        assertTrue(validResult is DiscordOAuthCallbackResult.CodeVerifiedAwaitingTokenExchange)
        val verified = validResult as DiscordOAuthCallbackResult.CodeVerifiedAwaitingTokenExchange
        assertEquals(session.state, verified.verifiedState)
        assertEquals("client_999", verified.clientId)
        assertTrue(verified.message.contains("client secret", ignoreCase = true))

        // 2. State mismatch (CSRF attempt)
        val mismatchResult = DiscordOAuthPkce.validateCallbackParams(
            expectedState = session.state,
            pendingVerifier = session.codeVerifier,
            pendingClientId = "client_999",
            callbackCode = "abc123456789xyz",
            callbackState = "forged_state_value",
            callbackError = null,
            callbackErrorDescription = null
        )
        assertTrue(mismatchResult is DiscordOAuthCallbackResult.Failed)
        assertTrue((mismatchResult as DiscordOAuthCallbackResult.Failed).reason.contains("state", ignoreCase = true))

        // 3. OAuth error returned by Discord
        val errorResult = DiscordOAuthPkce.validateCallbackParams(
            expectedState = session.state,
            pendingVerifier = session.codeVerifier,
            pendingClientId = "client_999",
            callbackCode = null,
            callbackState = session.state,
            callbackError = "access_denied",
            callbackErrorDescription = "User cancelled authorization"
        )
        assertTrue(errorResult is DiscordOAuthCallbackResult.Failed)
        assertTrue((errorResult as DiscordOAuthCallbackResult.Failed).reason.contains("User cancelled"))

        // 4. Missing active session
        val missingSessionResult = DiscordOAuthPkce.validateCallbackParams(
            expectedState = null,
            pendingVerifier = null,
            pendingClientId = "",
            callbackCode = "abc123456789xyz",
            callbackState = session.state,
            callbackError = null,
            callbackErrorDescription = null
        )
        assertTrue(missingSessionResult is DiscordOAuthCallbackResult.Failed)
    }
}
