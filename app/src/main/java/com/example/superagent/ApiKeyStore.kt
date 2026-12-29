package com.example.superagent

import android.content.Context

class ApiKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences("superagent_prefs", Context.MODE_PRIVATE)

    fun getApiKey(): String = prefs.getString("gemini_api_key", "").orEmpty()

    fun setApiKey(key: String) {
        prefs.edit().putString("gemini_api_key", key.trim()).apply()
    }
}
