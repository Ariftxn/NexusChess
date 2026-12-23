package com.ariftxn.nexuschess.connected.auth

/**
 * Representasi error OAuth secara eksplisit tanpa membocorkan token atau secret.
 */
sealed class AuthError(val userMessage: String) {
    object NotConfigured : AuthError(
        "Login resmi Chess.com belum dikonfigurasi. Kredensial OAuth dan backend penukar token diperlukan."
    )
    object Cancelled : AuthError("Autentikasi dibatalkan oleh pengguna.")
    object StateMismatch : AuthError("Validasi keamanan state OAuth gagal. Silakan ulangi login.")
    object InvalidRedirect : AuthError("Redirect URI tidak sesuai konfigurasi resmi aplikasi.")
    object MissingAuthCode : AuthError("Authorization code tidak ditemukan pada respons OAuth.")
    object TokenExpired : AuthError("Sesi login telah berakhir. Silakan hubungkan ulang akun.")
    object NetworkTimeout : AuthError("Koneksi ke server autentikasi melebihi batas waktu.")
    data class ProviderError(val code: String) : AuthError("Autentikasi ditolak ($code).")
    data class HttpFailure(val statusCode: Int) : AuthError("Server autentikasi mengembalikan HTTP $statusCode.")
    data class Unexpected(val detail: String) : AuthError("Terjadi kendala autentikasi: $detail")
}

data class OAuthSession(
    val accessToken: String,
    val refreshToken: String?,
    val expiresAtEpochMs: Long,
    val username: String,
    val scope: String
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis(), skewMs: Long = 30_000L): Boolean {
        return nowMs + skewMs >= expiresAtEpochMs
    }

    /** Aman untuk logging — tidak pernah menampilkan access/refresh token. */
    override fun toString(): String {
        return "OAuthSession(username=$username, scope=$scope, expiresAtEpochMs=$expiresAtEpochMs, token=[REDACTED])"
    }
}

sealed class OAuthFlowResult<out T> {
    data class Success<T>(val data: T) : OAuthFlowResult<T>()
    data class Failure(val error: AuthError) : OAuthFlowResult<Nothing>()
}

data class PendingOAuthRequest(
    val state: String,
    val codeVerifier: String,
    val authorizationUrl: String,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)
