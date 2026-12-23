package com.ariftxn.nexuschess.connected.auth

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/**
 * Pengelola alur Authorization Code + PKCE untuk integrasi resmi Chess.com.
 *
 * - Tidak meminta/menyimpan password Chess.com.
 * - Tidak menyimpan client_secret di APK.
 * - Tidak pernah menulis access_token / refresh_token / state ke log.
 * - Jika OAuthConfig belum dikonfigurasi dengan kredensial resmi, selalu
 *   mengembalikan AuthError.NotConfigured secara transparan.
 */
class ChessComOAuthManager(
    private val config: OAuthConfig,
    private val tokenStore: SecureTokenStore
) {
    companion object {
        private const val MAX_PENDING_AGE_MS = 10 * 60 * 1000L // 10 menit
    }

    fun isConfigured(): Boolean = config.isConfigured()

    fun currentSession(): OAuthSession? = tokenStore.loadSession()

    fun startAuthorization(): OAuthFlowResult<PendingOAuthRequest> {
        if (!config.isConfigured()) {
            return OAuthFlowResult.Failure(AuthError.NotConfigured)
        }

        val state = PkceUtil.generateState()
        val verifier = PkceUtil.generateCodeVerifier()
        val builder = Uri.parse(config.authorizationEndpoint).buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", config.clientId)
            .appendQueryParameter("redirect_uri", config.redirectUri)
            .appendQueryParameter("state", state)

        if (config.scopes.isNotEmpty()) {
            builder.appendQueryParameter("scope", config.scopes.joinToString(" "))
        }
        if (config.usePkce) {
            builder
                .appendQueryParameter("code_challenge", PkceUtil.computeCodeChallengeS256(verifier))
                .appendQueryParameter("code_challenge_method", "S256")
        }

        val req = PendingOAuthRequest(
            state = state,
            codeVerifier = verifier,
            authorizationUrl = builder.build().toString()
        )
        tokenStore.savePendingRequest(req)
        return OAuthFlowResult.Success(req)
    }

    suspend fun handleCallback(callbackUri: Uri): OAuthFlowResult<OAuthSession> {
        if (!config.isConfigured()) {
            return OAuthFlowResult.Failure(AuthError.NotConfigured)
        }
        if (!config.isMatchingRedirect(callbackUri)) {
            return OAuthFlowResult.Failure(AuthError.InvalidRedirect)
        }

        val pending = tokenStore.consumePendingRequest()
            ?: return OAuthFlowResult.Failure(AuthError.StateMismatch)

        if (System.currentTimeMillis() - pending.createdAtEpochMs > MAX_PENDING_AGE_MS) {
            return OAuthFlowResult.Failure(AuthError.StateMismatch)
        }

        val returnedState = callbackUri.getQueryParameter("state")
        if (!PkceUtil.constantTimeEquals(pending.state, returnedState)) {
            return OAuthFlowResult.Failure(AuthError.StateMismatch)
        }

        val errorParam = callbackUri.getQueryParameter("error")
        if (!errorParam.isNullOrBlank()) {
            return if (errorParam == "access_denied") {
                OAuthFlowResult.Failure(AuthError.Cancelled)
            } else {
                OAuthFlowResult.Failure(AuthError.ProviderError(errorParam))
            }
        }

        val code = callbackUri.getQueryParameter("code")
        if (code.isNullOrBlank()) {
            return OAuthFlowResult.Failure(AuthError.MissingAuthCode)
        }

        return exchangeCodeWithBackend(code, pending.codeVerifier, pending.state)
    }

    suspend fun ensureValidSession(): OAuthFlowResult<OAuthSession> {
        val session = tokenStore.loadSession()
            ?: return OAuthFlowResult.Failure(AuthError.TokenExpired)
        if (!session.isExpired()) {
            return OAuthFlowResult.Success(session)
        }
        val refresh = session.refreshToken
            ?: return OAuthFlowResult.Failure(AuthError.TokenExpired)
        if (!config.isConfigured()) {
            return OAuthFlowResult.Failure(AuthError.NotConfigured)
        }
        return refreshSessionWithBackend(refresh)
    }

    suspend fun logout() {
        val session = tokenStore.loadSession()
        tokenStore.clearAll()
        if (session != null && config.isConfigured()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val payload = JSONObject().apply {
                        put("access_token", session.accessToken)
                        session.refreshToken?.let { put("refresh_token", it) }
                    }
                    postJson(config.revokeEndpoint(), payload)
                }
            }
        }
    }

    private suspend fun exchangeCodeWithBackend(
        code: String,
        verifier: String,
        state: String
    ): OAuthFlowResult<OAuthSession> {
        val payload = JSONObject().apply {
            put("code", code)
            put("code_verifier", verifier)
            put("redirect_uri", config.redirectUri)
            put("state", state)
        }
        return requestSession(config.exchangeEndpoint(), payload)
    }

    private suspend fun refreshSessionWithBackend(refreshToken: String): OAuthFlowResult<OAuthSession> {
        val payload = JSONObject().apply {
            put("refresh_token", refreshToken)
        }
        return requestSession(config.refreshEndpoint(), payload)
    }

    private suspend fun requestSession(
        endpoint: String,
        payload: JSONObject
    ): OAuthFlowResult<OAuthSession> = withContext(Dispatchers.IO) {
        try {
            val (status, body) = postJson(endpoint, payload)
            if (status == 401) return@withContext OAuthFlowResult.Failure(AuthError.TokenExpired)
            if (status !in 200..299) return@withContext OAuthFlowResult.Failure(AuthError.HttpFailure(status))

            val json = JSONObject(body)
            val accessToken = json.optString("access_token", "")
            val username = json.optString("username", "")
            val expiresInSec = json.optLong("expires_in", 3600L).coerceAtLeast(60L)
            if (accessToken.isBlank() || username.isBlank()) {
                return@withContext OAuthFlowResult.Failure(
                    AuthError.Unexpected("Respons backend tidak lengkap.")
                )
            }

            val session = OAuthSession(
                accessToken = accessToken,
                refreshToken = json.optString("refresh_token", "").ifBlank { null },
                expiresAtEpochMs = System.currentTimeMillis() + (expiresInSec * 1000L),
                username = username,
                scope = json.optString("scope", "")
            )
            tokenStore.saveSession(session)
            OAuthFlowResult.Success(session)
        } catch (_: SocketTimeoutException) {
            OAuthFlowResult.Failure(AuthError.NetworkTimeout)
        } catch (ex: Exception) {
            OAuthFlowResult.Failure(AuthError.Unexpected(ex.javaClass.simpleName))
        }
    }

    private fun postJson(endpoint: String, payload: JSONObject): Pair<Int, String> {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = config.connectTimeoutMs
            readTimeout = config.readTimeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to text
        } finally {
            conn.disconnect()
        }
    }
}
