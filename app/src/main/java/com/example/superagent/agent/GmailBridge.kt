package com.example.superagent.agent

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

object GmailBridge {
    private const val API_BASE = "https://gmail.googleapis.com/gmail/v1/users/me"

    var bearerToken: String = ""
    var emailAddress: String = ""

    fun isConfigured(): Boolean = bearerToken.isNotBlank()

    fun listMessages(maxResults: Int = 5): ToolResult {
        if (!isConfigured()) {
            return ToolResult(
                backend = Backend.GMAIL,
                command = "gmail list",
                success = false,
                output = "",
                error = "No hay token de Gmail configurado. IngresÃ¡ tu OAuth Bearer Token en Ajustes para poder leer tu Gmail.",
                exitCode = null,
                postCheck = null
            )
        }
        return try {
            val url = URL("$API_BASE/messages?maxResults=$maxResults")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Authorization", "Bearer $bearerToken")
            conn.setRequestProperty("Accept", "application/json")
            conn.connectTimeout = 15000
            conn.readTimeout = 15000

            val code = conn.responseCode
            val body = readBody(conn.inputStream, conn.errorStream)

            if (code == 200) {
                val json = JSONObject(body)
                val arr = json.optJSONArray("messages")
                val sb = StringBuilder()
                if (arr == null || arr.length() == 0) {
                    sb.append("No se encontraron mensajes recientes.")
                } else {
                    sb.append("Mensajes recientes (mÃ¡x. $maxResults):\n")
                    for (i in 0 until arr.length()) {
                        val m = arr.getJSONObject(i)
                        sb.append("â¢ id=").append(m.getString("id"))
                            .append(", threadId=").append(m.getString("threadId")).append("\n")
                    }
                }
                ToolResult(
                    backend = Backend.GMAIL,
                    command = "gmail list",
                    success = true,
                    output = sb.toString().trimEnd(),
                    error = null,
                    exitCode = code,
                    postCheck = null
                )
            } else {
                ToolResult(
                    backend = Backend.GMAIL,
                    command = "gmail list",
                    success = false,
                    output = body,
                    error = "HTTP $code",
                    exitCode = code,
                    postCheck = null
                )
            }
        } catch (e: Exception) {
            ToolResult(
                backend = Backend.GMAIL,
                command = "gmail list",
                success = false,
                output = "",
                error = "Error de red: ${e.message ?: e::class.simpleName}",
                exitCode = null,
                postCheck = null
            )
        }
    }

    private fun readBody(input: java.io.InputStream?, error: java.io.InputStream?): String {
        val stream = if (input != null) input else error
        return if (stream != null) BufferedReader(InputStreamReader(stream)).readText() else ""
    }
}
