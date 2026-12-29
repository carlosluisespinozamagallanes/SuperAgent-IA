@file:OptIn(com.google.ai.client.generativeai.type.GenerativeBeta::class)

package com.example.superagent

import com.google.ai.client.generativeai.Chat
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.GenerateContentResponse
import com.google.ai.client.generativeai.type.Schema
import com.google.ai.client.generativeai.type.Tool
import com.google.ai.client.generativeai.type.content
import com.google.ai.client.generativeai.type.defineFunction
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

class AIManager(apiKey: String, modelName: String) {

    // Herramientas que la IA puede invocar (Gemini Tool Calling)
    private val volumeTool = defineFunction(
        name = "setVolume",
        description = "Ajusta el volumen multimedia del teléfono",
        arg1 = Schema.int("level", "Nivel de volumen (0-100)")
    ) { level -> JSONObject().put("status", "ok").put("level", level) }

    private val brightnessTool = defineFunction(
        name = "setBrightness",
        description = "Ajusta el brillo de la pantalla usando Shizuku",
        arg1 = Schema.int("level", "Nivel de brillo (0-100)")
    ) { level -> JSONObject().put("status", "ok").put("level", level) }

    private val statusTool = defineFunction(
        name = "getDeviceStatus",
        description = "Consulta el estado del dispositivo: volumen, batería, red y Shizuku"
    ) { JSONObject().put("status", "ok") }

    private val gitCloneTool = defineFunction(
        name = "gitClone",
        description = "Clona un repositorio de GitHub en /sdcard/Download usando Termux",
        arg1 = Schema.str("repoUrl", "URL del repositorio"),
        arg2 = Schema.str("dest", "Nombre de la carpeta de destino")
    ) { repoUrl, dest -> JSONObject().put("status", "ok").put("repoUrl", repoUrl).put("dest", dest) }

    private val downloadTool = defineFunction(
        name = "downloadFile",
        description = "Descarga un archivo desde una URL a /sdcard/Download usando Termux",
        arg1 = Schema.str("url", "URL del archivo"),
        arg2 = Schema.str("fileName", "Nombre del archivo de destino")
    ) { url, fileName -> JSONObject().put("status", "ok").put("url", url).put("fileName", fileName) }

    private val installAppTool = defineFunction(
        name = "installApp",
        description = "Instala un APK desde una ruta del sistema usando Shizuku",
        arg1 = Schema.str("apkPath", "Ruta absoluta al APK")
    ) { apkPath -> JSONObject().put("status", "ok").put("apkPath", apkPath) }

    private val shellTool = defineFunction(
        name = "runShellCommand",
        description = "Ejecuta un comando de shell Android (adb shell) usando Shizuku",
        arg1 = Schema.str("command", "Comando de shell a ejecutar")
    ) { command -> JSONObject().put("status", "ok").put("command", command) }

    private val termuxTool = defineFunction(
        name = "runTermuxCommand",
        description = "Ejecuta un comando en Termux",
        arg1 = Schema.str("command", "Comando de Termux a ejecutar")
    ) { command -> JSONObject().put("status", "ok").put("command", command) }

    private val openAppTool = defineFunction(
        name = "openApp",
        description = "Abre una aplicación instalada por su nombre de paquete",
        arg1 = Schema.str("packageName", "Paquete de la app, por ejemplo com.google.android.youtube")
    ) { packageName -> JSONObject().put("status", "ok").put("packageName", packageName) }

    private val model = GenerativeModel(
        modelName = modelName,
        apiKey = apiKey,
        tools = listOf(
            Tool(
                listOf(
                    volumeTool,
                    brightnessTool,
                    statusTool,
                    gitCloneTool,
                    downloadTool,
                    installAppTool,
                    shellTool,
                    termuxTool,
                    openAppTool
                )
            )
        ),
        systemInstruction = content {
            text(
                "Eres SuperAgent, un agente autónomo de Android con acceso a Shizuku y Termux. " +
                    "Puedes controlar el volumen, brillo, abrir apps, ejecutar comandos, descargar archivos, " +
                    "clonar repositorios e instalar APKs usando las herramientas provistas. " +
                    "Cuando el usuario pida una acción, invoca la herramienta adecuada; el usuario confirmará antes de ejecutarse. " +
                    "Responde siempre en español, sé claro, directo y útil. " +
                    "Cuando escribas código, usa bloques de código con ```lenguaje y escribe código limpio y completo."
            )
        }
    )

    private var chat: Chat = model.startChat()

    fun stream(prompt: String): Flow<GenerateContentResponse> {
        return chat.sendMessageStream(prompt)
    }

    fun resetChat() {
        chat = model.startChat()
    }
}
