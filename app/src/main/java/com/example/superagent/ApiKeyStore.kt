package com.example.superagent

import android.content.Context

class ApiKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences("superagent_prefs", Context.MODE_PRIVATE)

    fun getApiKey(): String = prefs.getString("gemini_api_key", "").orEmpty()

    fun setApiKey(key: String) {
        prefs.edit().putString("gemini_api_key", key.trim()).apply()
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

    fun getGmailPassword(): String = prefs.getString("gmail_app_password", "").orEmpty()

    fun setGmailPassword(password: String) {
        prefs.edit().putString("gmail_app_password", password.replace(" ", "").trim()).apply()
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
    }
}
