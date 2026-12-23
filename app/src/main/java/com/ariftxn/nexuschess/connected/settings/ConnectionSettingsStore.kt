package com.ariftxn.nexuschess.connected.settings

import com.ariftxn.nexuschess.connected.chesscom.GameTimeClass
import android.content.Context

/**
 * Preferensi non-sensitif (bukan tempat menyimpan access_token/secret).
 */
class ConnectionSettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("nexuschess_connection_prefs", Context.MODE_PRIVATE)

    var publicUsername: String
        get() = prefs.getString("public_username", "") ?: ""
        set(v) = prefs.edit().putString("public_username", v.trim()).apply()

    var defaultTimeClassFilter: GameTimeClass
        get() = GameTimeClass.fromApi(prefs.getString("time_class_filter", "all"))
        set(v) = prefs.edit().putString("time_class_filter", v.apiValue).apply()

    var offlineOnlyMode: Boolean
        get() = prefs.getBoolean("offline_only", false)
        set(v) = prefs.edit().putBoolean("offline_only", v).apply()

    var lastSyncEpochMs: Long
        get() = prefs.getLong("last_sync_ms", 0L)
        set(v) = prefs.edit().putLong("last_sync_ms", v).apply()

    fun clearAccountMetadata() {
        prefs.edit()
            .remove("public_username")
            .remove("last_sync_ms")
            .apply()
    }
}
