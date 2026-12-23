package com.ariftxn.nexuschess.connected.auth

import android.net.Uri

/**
 * Konfigurasi OAuth 2.0 resmi Chess.com.
 *
 * Catatan keamanan:
 * - JANGAN PERNAH menyimpan client_secret di APK.
 * - Biarkan field kosong ("") sampai akses OAuth resmi Chess.com disetujui.
 * - Pertukaran authorization_code -> token WAJIB dilakukan melalui backendUrl HTTPS.
 */
data class OAuthConfig(
    val authorizationEndpoint: String = "",
    val clientId: String = "",
    val redirectUri: String = "nexuschess://oauth/callback",
    val scopes: List<String> = emptyList(),
    val backendBaseUrl: String = "",
    val usePkce: Boolean = true,
    val connectTimeoutMs: Int = 10_000,
    val readTimeoutMs: Int = 12_000
) {
    fun isConfigured(): Boolean {
        return isValidHttpsUrl(authorizationEndpoint) &&
            clientId.isNotBlank() &&
            isValidRedirectUri(redirectUri) &&
            isValidHttpsUrl(backendBaseUrl)
    }

    fun isMatchingRedirect(incomingUri: Uri): Boolean {
        val expected = runCatching { Uri.parse(redirectUri) }.getOrNull() ?: return false
        return expected.scheme.equals(incomingUri.scheme, ignoreCase = true) &&
            expected.host.equals(incomingUri.host, ignoreCase = true) &&
            (expected.path ?: "") == (incomingUri.path ?: "")
    }

    fun exchangeEndpoint(): String = "${backendBaseUrl.trimEnd('/')}/oauth/chesscom/exchange"
    fun refreshEndpoint(): String = "${backendBaseUrl.trimEnd('/')}/oauth/chesscom/refresh"
    fun revokeEndpoint(): String = "${backendBaseUrl.trimEnd('/')}/oauth/chesscom/revoke"

    companion object {
        fun isValidHttpsUrl(raw: String): Boolean {
            if (raw.isBlank()) return false
            val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return false
            return uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        }

        fun isValidRedirectUri(raw: String): Boolean {
            if (raw.isBlank()) return false
            val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return false
            val scheme = uri.scheme?.lowercase() ?: return false
            return scheme != "http" && !uri.host.isNullOrBlank()
        }
    }
}
