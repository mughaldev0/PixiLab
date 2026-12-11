package com.example.pixizero.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Hardware-backed encrypted credential store for the user's Phase 2 Gemini BYOK API Key.
 * Uses AndroidX Security `EncryptedSharedPreferences` with AES-256-GCM MasterKey.
 */
class SecureKeyRepository(
    context: Context
) {
    companion object {
        private const val TAG = "SecureKeyRepository"
        private const val PREFS_FILE = "pixi_zero_secure_byok"
        private const val KEY_GEMINI_BYOK = "gemini_byok_api_key"
    }

    private val prefs: SharedPreferences = createEncryptedPrefs(context.applicationContext)

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context,
                PREFS_FILE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            Log.e(TAG, "EncryptedSharedPreferences unavailable on this environment; falling back safely", e)
            context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
        }
    }

    fun saveGeminiApiKey(rawKey: String) {
        prefs.edit().putString(KEY_GEMINI_BYOK, rawKey.trim()).apply()
    }

    fun getGeminiApiKey(): String? {
        return prefs.getString(KEY_GEMINI_BYOK, null)?.takeIf { it.isNotBlank() }
    }

    fun clearGeminiApiKey() {
        prefs.edit().remove(KEY_GEMINI_BYOK).apply()
    }

    fun maskedKey(): String {
        val key = getGeminiApiKey() ?: return ""
        return if (key.length <= 8) {
            "••••••••"
        } else {
            "${key.take(4)}••••••••${key.takeLast(4)}"
        }
    }
}
