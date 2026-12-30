package com.example.superagent

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

private const val KEY_GEMINI_API_KEY = "gemini_api_key"
private const val KEY_GMAIL_APP_PASSWORD = "gmail_app_password"
private const val PREFS_FILE_NAME = "superagent_secure_prefs"

/**
 * Almacén de credenciales cifrado usando Android Keystore a través de [EncryptedSharedPreferences].
 *
 * - La clave maestra se genera dentro del Android Keystore (TEE/EE cuando está disponible)
 *   y nunca sale del dispositivo ni se persiste en texto plano.
 * - Nombres de clave y valores se cifran antes de escribirlos en disco.
 * - Usa un archivo distinto al prefs plano (`superagent_secure_prefs`) para no colisionar
 *   con credenciales ya almacenadas sin cifrar.
 *
 * Rendimiento: [EncryptedSharedPreferences.create] hace E/S de disco e inicialización
 * criptográfica. La primera llamada bloquea brevemente; llama a los getters/setters desde
 * un hilo de fondo (p. ej. `withContext(Dispatchers.IO)` en el ViewModel).
 */
class SecureStore(private val context: Context) {

    private val appContext = context.applicationContext

    private lateinit var prefs: SharedPreferences

    init {
        val masterKeyAlias = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        prefs = EncryptedSharedPreferences.create(
            appContext,
            PREFS_FILE_NAME,
            masterKeyAlias,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun getGeminiApiKey(): String = prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty()

    fun setGeminiApiKey(apiKey: String) {
        prefs.edit().putString(KEY_GEMINI_API_KEY, apiKey.trim()).apply()
    }

    fun getGmailAppPassword(): String = prefs.getString(KEY_GMAIL_APP_PASSWORD, "").orEmpty()

    fun setGmailAppPassword(password: String) {
        prefs.edit()
            .putString(KEY_GMAIL_APP_PASSWORD, password.replace(" ", "").trim())
            .apply()
    }

    fun removeGeminiApiKey() {
        prefs.edit().remove(KEY_GEMINI_API_KEY).apply()
    }

    fun removeGmailAppPassword() {
        prefs.edit().remove(KEY_GMAIL_APP_PASSWORD).apply()
    }
}
