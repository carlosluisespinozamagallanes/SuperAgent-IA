package com.example.superagent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class MessageRole { USER, ASSISTANT, TOOL }

data class ChatMessage(
    val id: Long,
    val role: MessageRole,
    val text: String,
    val isError: Boolean = false
)

class ChatStore(context: Context) {
    private val prefs = context.getSharedPreferences("superagent_prefs", Context.MODE_PRIVATE)

    fun load(): List<ChatMessage> {
        val raw = prefs.getString("chat_history", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<ChatMessage>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    ChatMessage(
                        id = o.optLong("id", System.nanoTime() + i),
                        role = MessageRole.valueOf(o.optString("role", "ASSISTANT")),
                        text = o.optString("text", ""),
                        isError = o.optBoolean("isError", false)
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(messages: List<ChatMessage>) {
        try {
            val arr = JSONArray()
            messages.forEach { m ->
                arr.put(
                    JSONObject()
                        .put("id", m.id)
                        .put("role", m.role.name)
                        .put("text", m.text)
                        .put("isError", m.isError)
                )
            }
            prefs.edit().putString("chat_history", arr.toString()).apply()
        } catch (e: Exception) {
            // Ignorar errores de serialización
        }
    }

    fun clear() {
        prefs.edit().remove("chat_history").apply()
    }
}
