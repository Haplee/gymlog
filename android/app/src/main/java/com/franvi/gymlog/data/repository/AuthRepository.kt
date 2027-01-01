package com.franvi.gymlog.data.repository

import android.util.Base64
import com.franvi.gymlog.data.remote.SupabaseConfig
import com.franvi.gymlog.domain.AuthSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * AuthRepository handles Google OAuth with manual PKCE against Supabase GoTrue.
 * Never embeds any OAuth Client Secret in the Android client.
 */
class AuthRepository(
    private val gymLogRepository: GymLogRepository,
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val supabaseUrlProvider: () -> String = { SupabaseConfig.rawUrl },
    private val supabaseAnonKeyProvider: () -> String = { SupabaseConfig.anonKey },
    private val isConfiguredProvider: () -> Boolean = { SupabaseConfig.isConfigured }
) {
    /**
     * Generates a new PKCE code_verifier, persists it encrypted in DataStore so it survives
     * process recreation when returning from the browser, and returns the Supabase Google OAuth URL.
     */
    suspend fun prepareGoogleAuthorizeUrl(
        redirectTo: String = GOOGLE_REDIRECT_URI
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider()) {
            return@withContext Result.failure(IllegalStateException("SUPABASE_NOT_CONFIGURED"))
        }
        val verifier = generateCodeVerifier()
        val challenge = computeCodeChallenge(verifier)
        gymLogRepository.prefs.setPkceCodeVerifier(verifier)
        Result.success(
            buildGoogleAuthorizeUrl(
                supabaseUrl = supabaseUrlProvider(),
                codeChallenge = challenge,
                redirectTo = redirectTo
            )
        )
    }

    /**
     * Exchanges the OAuth authorization code received from `gymlog://auth/callback?code=...`
     * using the previously stored PKCE code_verifier.
     */
    suspend fun signInWithGoogleCode(code: String): Result<AuthSession> = withContext(Dispatchers.IO) {
        val cleanCode = code.trim()
        if (cleanCode.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("GOOGLE_AUTH_CANCELLED"))
        }
        if (!isConfiguredProvider()) {
            return@withContext Result.failure(IllegalStateException("SUPABASE_NOT_CONFIGURED"))
        }
        val verifier = gymLogRepository.prefs.getPkceCodeVerifier()
        if (verifier.isBlank()) {
            return@withContext Result.failure(IllegalStateException("GOOGLE_PKCE_VERIFIER_MISSING"))
        }

        val url = "${supabaseUrlProvider().trimEnd('/')}/auth/v1/token?grant_type=pkce"
        val payload = JSONObject()
            .put("auth_code", cleanCode)
            .put("code_verifier", verifier)
            .toString()
        val request = Request.Builder()
            .url(url)
            .header("apikey", supabaseAnonKeyProvider())
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val result = try {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@use Result.failure<AuthSession>(
                        IllegalStateException("GOOGLE_AUTH_HTTP_${response.code}")
                    )
                }
                val json = runCatching { JSONObject(rawBody) }.getOrNull()
                    ?: return@use Result.failure(IllegalStateException("GOOGLE_AUTH_INVALID_RESPONSE"))
                val accessToken = json.optString("access_token")
                val refreshToken = json.optString("refresh_token")
                val expiresAt = json.optLong("expires_at", 0L)
                val userObj = json.optJSONObject("user")
                val userId = userObj?.optString("id").orEmpty()
                val email = userObj?.optString("email").orEmpty()
                val meta = userObj?.optJSONObject("user_metadata")
                val displayName = meta?.optString("display_name")?.takeIf { it.isNotBlank() }
                val goal = meta?.optString("goal")?.takeIf { it.isNotBlank() }

                if (accessToken.isBlank() || userId.isBlank()) {
                    return@use Result.failure(IllegalStateException("GOOGLE_AUTH_INVALID_RESPONSE"))
                }

                val session = AuthSession(
                    userId = userId,
                    email = email,
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    expiresAtEpochSec = expiresAt
                )
                gymLogRepository.completeExternalSignIn(
                    session = session,
                    displayName = displayName,
                    goal = goal
                )
                Result.success(session)
            }
        } catch (io: IOException) {
            Result.failure(IllegalStateException("NETWORK_ERROR", io))
        } finally {
            // Always clear verifier once consumed or attempted so stale verifiers cannot be reused.
            gymLogRepository.prefs.clearPkceCodeVerifier()
        }
        result
    }

    suspend fun signOut() {
        gymLogRepository.signOut()
    }

    companion object {
        const val GOOGLE_REDIRECT_URI = "gymlog://auth/callback"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val BASE64_URL_FLAGS = Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP

        fun generateCodeVerifier(): String {
            val bytes = ByteArray(64)
            SecureRandom().nextBytes(bytes)
            return Base64.encodeToString(bytes, BASE64_URL_FLAGS)
        }

        fun computeCodeChallenge(verifier: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(verifier.toByteArray(StandardCharsets.US_ASCII))
            return Base64.encodeToString(digest, BASE64_URL_FLAGS)
        }

        fun buildGoogleAuthorizeUrl(
            supabaseUrl: String,
            codeChallenge: String,
            redirectTo: String = GOOGLE_REDIRECT_URI
        ): String {
            val base = supabaseUrl.trim().trimEnd('/')
            val encodedRedirect = URLEncoder.encode(redirectTo, StandardCharsets.UTF_8.name())
            val encodedChallenge = URLEncoder.encode(codeChallenge, StandardCharsets.UTF_8.name())
            return "$base/auth/v1/authorize?provider=google&redirect_to=$encodedRedirect&code_challenge=$encodedChallenge&code_challenge_method=s256"
        }
    }
}
