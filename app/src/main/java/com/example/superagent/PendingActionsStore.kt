package com.example.superagent

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Cola persistente de acciones offline.
 * Si Shizuku no está listo o falla una herramienta, la acción se guarda en SharedPreferences
 * y se reintenta cuando el dispositivo esté disponible (al reanudar la app o al marcar Shizuku listo).
 */
class PendingActionsStore(context: Context) {

    private const val PREFS_NAME = "superagent_pending_actions"
    private const val KEY_ACTIONS = "pending_actions_list"

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class PendingAction(
        val id: String,
        val toolName: String,
        val argsJson: String,        // JSON serializado de los argumentos de la herramienta
        val createdAt: Long,         // System.currentTimeMillis()
        var retries: Int = 0         // número de reintentos fallidos acumulados
    )

    /** Carga todas las acciones pendientes guardadas. */
    fun loadAll(): List<PendingAction> {
        val json = prefs.getString(KEY_ACTIONS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PendingAction(
                    id = o.optString("id", ""),
                    toolName = o.optString("toolName", ""),
                    argsJson = o.optString("argsJson", "{}"),
                    createdAt = o.optLong("createdAt", 0),
                    retries = o.optInt("retries", 0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Agrega una acción (evita duplicados por id). */
    fun add(action: PendingAction) {
        val current = loadAll()
        val updated = (current + action).distinctBy { it.id }
        saveAll(updated)
    }

    /** Elimina una acción por id (por ejemplo, cuando se ejecuta correctamente). */
    fun remove(id: String) {
        saveAll(loadAll().filter { it.id != id })
    }

    /** Incrementa el contador de reintentos de una acción. */
    fun incrementRetries(id: String) {
        saveAll(
            loadAll().map {
                if (it.id == id) it.copy(retries = it.retries + 1) else it
            }
        )
    }

    /** Persiste la lista completa de acciones. */
    private fun saveAll(actions: List<PendingAction>) {
        val arr = JSONArray()
        actions.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("toolName", a.toolName)
                    put("argsJson", a.argsJson)
                    put("createdAt", a.createdAt)
                    put("retries", a.retries)
                }
            )
        }
        prefs.edit().putString(KEY_ACTIONS, arr.toString()).apply()
    }
}
