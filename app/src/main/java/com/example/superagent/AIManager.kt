package com.example.superagent

import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.FunctionDeclaration
import com.google.ai.client.generativeai.type.Tool
import com.google.ai.client.generativeai.type.content

class AIManager(apiKey: String) {
    // Definimos las herramientas que la IA puede invocar
    private val volumeTool = FunctionDeclaration.name("setVolume") {
        description("Ajusta el volumen multimedia del teléfono")
        parameter("level", "integer", "Nivel de volumen (0-100)")
    }
    
    private val gitCloneTool = FunctionDeclaration.name("gitClone") {
        description("Clona un repositorio de GitHub")
        parameter("repoUrl", "string", "URL del repo")
        parameter("dest", "string", "Carpeta de destino")
    }

    private val installAppTool = FunctionDeclaration.name("installApp") {
        description("Instala un APK desde una ruta del sistema")
        parameter("apkPath", "string", "Ruta absoluta al APK")
    }

    private val model = GenerativeModel(
        modelName = "gemini-1.5-flash",
        apiKey = apiKey,
        tools = listOf(Tool(listOf(volumeTool, gitCloneTool, installAppTool))),
        systemInstruction = content { 
            text("Eres un Super Agente de Android con acceso total a Shizuku y Termux. " +
                 "Si el usuario pide acciones, usa las herramientas provistas. " +
                 "Sé directo y eficaz.")
        }
    )

    suspend fun ask(prompt: String): com.google.ai.client.generativeai.type.GenerateContentResponse {
        return model.generateContent(prompt)
    }
}
