package com.example.superagent

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ApiKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences("superagent_prefs", Context.MODE_PRIVATE)
    private val secureStore = SecureStore(context)

    fun getApiKey(): String = secureStore.getGeminiApiKey()

    fun setApiKey(key: String) {
        secureStore.setGeminiApiKey(key.trim())
    }

    fun getModel(): String {
        val saved = prefs.getString("model_name", "").orEmpty()
        return saved.ifBlank { DEFAULT_MODEL }
    }

    fun setModel(model: String) {
        prefs.edit().putString("model_name", model.trim()).apply()
    }

    fun getGmailEmail(): String = prefs.getString("gmail_email", "").orEmpty()

    fun setGmailEmail(email: String) {
        prefs.edit().putString("gmail_email", email.trim()).apply()
    }

    fun getGmailPassword(): String = secureStore.getGmailAppPassword()

    fun setGmailPassword(password: String) {
        secureStore.setGmailAppPassword(password.replace(" ", "").trim())
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
    }
}
