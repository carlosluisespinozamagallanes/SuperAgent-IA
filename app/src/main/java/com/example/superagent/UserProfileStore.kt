package com.example.superagent

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class UserProfile(
    val name: String = "",
    val language: String = "es",
    val timeZone: String = ""
)

class UserProfileStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("superagent_profile", Context.MODE_PRIVATE)

    // Nombre del usuario
    fun getUserName(): String = prefs.getString("user_name", "").orEmpty()
    fun setUserName(name: String) {
        prefs.edit().putString("user_name", name.trim()).apply()
    }

    // Hechos clave-valor sobre el usuario (ej. "ciudad=Madrid", "trabajo=desarrollador")
    fun getFact(key: String): String = prefs.getString("fact_$key", "").orEmpty()
    fun setFact(key: String, value: String) {
        prefs.edit().putString("fact_$key", value.trim()).apply()
    }
    fun removeFact(key: String) {
        prefs.edit().remove("fact_$key").apply()
    }

    // Tareas completadas previamente
    fun getCompletedTasks(): List<String> {
        val raw = prefs.getString("completed_tasks", "[]") ?: return emptyList()
        return try {
            JSONArray(raw).let { arr ->
                (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            }
        } catch (_: Exception) { emptyList() }
    }
    fun addCompletedTask(task: String) {
        if (task.isBlank()) return
        val current = getCompletedTasks().toMutableList()
        if (!current.contains(task)) {
            current.add(task)
            val arr = JSONArray()
            current.forEach { arr.put(it) }
            prefs.edit().putString("completed_tasks", arr.toString()).apply()
        }
    }

    // Preferencias genéricas
    fun getPreferences(): Map<String, String> {
        val result = mutableMapOf<String, String>()
        for ((key, value) in prefs.all) {
            if (key.startsWith("pref_")) {
                result[key.removePrefix("pref_")] = value.toString()
            }
        }
        return result
    }
    fun setPreference(key: String, value: String) {
        prefs.edit().putString("pref_$key", value.trim()).apply()
    }

    // Última vez que abrió la app
    fun getLastSeenMillis(): Long = prefs.getLong("last_seen_millis", 0)
    fun markSeen() {
        prefs.edit().putLong("last_seen_millis", System.currentTimeMillis()).apply()
    }
}
