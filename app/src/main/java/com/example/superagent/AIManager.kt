@file:OptIn(com.google.ai.client.generativeai.type.GenerativeBeta::class)

package com.example.superagent

import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.GenerateContentResponse
import com.google.ai.client.generativeai.type.Schema
import com.google.ai.client.generativeai.type.Tool
import com.google.ai.client.generativeai.type.content
import com.google.ai.client.generativeai.type.defineFunction
import org.json.JSONObject

class AIManager(apiKey: String) {
    // Herramientas que la IA puede invocar (Gemini Tool Calling)
    private val volumeTool = defineFunction(
        name = "setVolume",
        description = "Ajusta el volumen multimedia del teléfono",
        arg1 = Schema.int("level", "Nivel de volumen (0-100)")
    ) { level -> JSONObject().put("status", "ok").put("level", level) }

    private val gitCloneTool = defineFunction(
        name = "gitClone",
        description = "Clona un repositorio de GitHub",
        arg1 = Schema.str("repoUrl", "URL del repo"),
        arg2 = Schema.str("dest", "Carpeta de destino")
    ) { repoUrl, dest -> JSONObject().put("status", "ok").put("repoUrl", repoUrl).put("dest", dest) }

    private val installAppTool = defineFunction(
        name = "installApp",
        description = "Instala un APK desde una ruta del sistema",
        arg1 = Schema.str("apkPath", "Ruta absoluta al APK")
    ) { apkPath -> JSONObject().put("status", "ok").put("apkPath", apkPath) }

    private val model = GenerativeModel(
        modelName = "gemini-1.5-flash",
        apiKey = apiKey,
        tools = listOf(Tool(listOf(volumeTool, gitCloneTool, installAppTool))),
        systemInstruction = content {
            text(
                "Eres un Super Agente de Android con acceso total a Shizuku y Termux. " +
                    "Si el usuario pide acciones, usa las herramientas provistas. " +
                    "Sé directo y eficaz."
            )
        }
    )

    suspend fun ask(prompt: String): GenerateContentResponse {
        return model.generateContent(prompt)
    }
}
