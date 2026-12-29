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

    // ===== Herramientas de control del dispositivo =====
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
        description = "Consulta el estado del dispositivo: volumen, batería, red, Shizuku y versión de Android"
    ) { JSONObject().put("status", "ok") }

    private val openAppTool = defineFunction(
        name = "openApp",
        description = "Abre una aplicación instalada por su nombre de paquete",
        arg1 = Schema.str("packageName", "Paquete de la app, por ejemplo com.google.android.youtube")
    ) { packageName -> JSONObject().put("status", "ok").put("packageName", packageName) }

    private val listInstalledAppsTool = defineFunction(
        name = "listInstalledApps",
        description = "Lista las aplicaciones de usuario instaladas en el dispositivo"
    ) { JSONObject().put("status", "ok") }

    private val uninstallAppTool = defineFunction(
        name = "uninstallApp",
        description = "Desinstala una aplicación usando Shizuku",
        arg1 = Schema.str("packageName", "Paquete de la app a desinstalar")
    ) { packageName -> JSONObject().put("status", "ok").put("packageName", packageName) }

    private val setWifiTool = defineFunction(
        name = "setWifi",
        description = "Activa o desactiva el WiFi usando Shizuku",
        arg1 = Schema.int("enabled", "1 para activar, 0 para desactivar")
    ) { enabled -> JSONObject().put("status", "ok").put("enabled", enabled) }

    private val screenshotTool = defineFunction(
        name = "takeScreenshot",
        description = "Toma una captura de pantalla y la guarda en /sdcard/Download usando Shizuku"
    ) { JSONObject().put("status", "ok") }

    // ===== Herramientas de archivos y terminal =====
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

    private val listDirectoryTool = defineFunction(
        name = "listDirectory",
        description = "Lista archivos y carpetas de un directorio usando Shizuku",
        arg1 = Schema.str("path", "Ruta del directorio, por ejemplo /sdcard/Download")
    ) { path -> JSONObject().put("status", "ok").put("path", path) }

    private val readFileTool = defineFunction(
        name = "readFile",
        description = "Lee el contenido de un archivo de texto (máximo 4000 caracteres) usando Shizuku",
        arg1 = Schema.str("path", "Ruta absoluta del archivo")
    ) { path -> JSONObject().put("status", "ok").put("path", path) }

    private val writeFileTool = defineFunction(
        name = "writeFile",
        description = "Crea o sobrescribe un archivo de texto (código, scripts, notas) en una ruta del dispositivo usando Shizuku",
        arg1 = Schema.str("path", "Ruta absoluta del archivo, por ejemplo /sdcard/Download/script.sh"),
        arg2 = Schema.str("content", "Contenido completo del archivo")
    ) { path, content -> JSONObject().put("status", "ok").put("path", path).put("content", content) }

    // ===== Herramientas de internet =====
    private val webSearchTool = defineFunction(
        name = "webSearch",
        description = "Busca información actual en internet (DuckDuckGo) y devuelve títulos, URLs y fragmentos",
        arg1 = Schema.str("query", "Consulta de búsqueda")
    ) { query -> JSONObject().put("status", "ok").put("query", query) }

    private val fetchUrlTool = defineFunction(
        name = "fetchUrl",
        description = "Descarga una página web y devuelve su texto limpio para analizarlo",
        arg1 = Schema.str("url", "URL http o https de la página")
    ) { url -> JSONObject().put("status", "ok").put("url", url) }

    private val githubProfileTool = defineFunction(
        name = "githubProfile",
        description = "Consulta el perfil de GitHub de un usuario y sus repositorios recientes",
        arg1 = Schema.str("username", "Nombre de usuario de GitHub")
    ) { username -> JSONObject().put("status", "ok").put("username", username) }

    private val githubSearchTool = defineFunction(
        name = "searchRepos",
        description = "Busca repositorios en GitHub ordenados por estrellas",
        arg1 = Schema.str("query", "Términos de búsqueda, por ejemplo 'android compose chat'")
    ) { query -> JSONObject().put("status", "ok").put("query", query) }

    // ===== Herramientas de Gmail =====
    private val readGmailTool = defineFunction(
        name = "readGmail",
        description = "Lee los correos más recientes de la bandeja de entrada de Gmail del usuario (requiere correo y contraseña de aplicación configurados en Ajustes)",
        arg1 = Schema.int("count", "Cantidad de correos a leer (1 a 12, por defecto 5)"),
        arg2 = Schema.int("unreadOnly", "1 para leer solo correos sin leer, 0 para todos")
    ) { count, unreadOnly ->
        JSONObject().put("status", "ok").put("count", count).put("unreadOnly", unreadOnly)
    }

    private val sendEmailTool = defineFunction(
        name = "sendEmail",
        description = "Envía un correo electrónico desde la cuenta de Gmail del usuario (requiere configuración en Ajustes)",
        arg1 = Schema.str("to", "Dirección de correo del destinatario"),
        arg2 = Schema.str("subject", "Asunto del correo"),
        arg3 = Schema.str("body", "Contenido completo del correo")
    ) { to, subject, body ->
        JSONObject().put("status", "ok").put("to", to).put("subject", subject).put("body", body)
    }

    // ===== Herramientas de portapapeles y sistema =====
    private val clipboardReadTool = defineFunction(
        name = "clipboardRead",
        description = "Lee el texto actual del portapapeles del dispositivo"
    ) { JSONObject().put("status", "ok") }

    private val clipboardWriteTool = defineFunction(
        name = "clipboardWrite",
        description = "Copia un texto al portapapeles del dispositivo",
        arg1 = Schema.str("text", "Texto a copiar al portapapeles")
    ) { text -> JSONObject().put("status", "ok").put("text", text) }

    private val openUrlTool = defineFunction(
        name = "openUrl",
        description = "Abre una URL en el navegador del dispositivo",
        arg1 = Schema.str("url", "URL completa http o https")
    ) { url -> JSONObject().put("status", "ok").put("url", url) }

    private val shareTextTool = defineFunction(
        name = "shareText",
        description = "Abre el menú de compartir de Android para enviar un texto",
        arg1 = Schema.str("text", "Texto a compartir"),
        arg2 = Schema.str("title", "Título del menú de compartir")
    ) { text, title -> JSONObject().put("status", "ok").put("text", text).put("title", title) }

    private val model = GenerativeModel(
        modelName = modelName,
        apiKey = apiKey,
        tools = listOf(
            Tool(
                listOf(
                    volumeTool,
                    brightnessTool,
                    statusTool,
                    openAppTool,
                    listInstalledAppsTool,
                    uninstallAppTool,
                    setWifiTool,
                    screenshotTool,
                    shellTool,
                    termuxTool,
                    gitCloneTool,
                    downloadTool,
                    installAppTool,
                    listDirectoryTool,
                    readFileTool,
                    writeFileTool,
                    webSearchTool,
                    fetchUrlTool,
                    githubProfileTool,
                    githubSearchTool,
                    readGmailTool,
                    sendEmailTool,
                    clipboardReadTool,
                    clipboardWriteTool,
                    openUrlTool,
                    shareTextTool
                )
            )
        ),
        systemInstruction = content {
            text(
                "Eres SuperAgent, un agente autónomo de Android con 26 herramientas: control del dispositivo " +
                    "(volumen, brillo, estado, abrir/listar/desinstalar apps, WiFi, capturas), terminal " +
                    "(comandos Shizuku/adb shell, comandos Termux, clonar repos, descargar archivos, instalar APKs, " +
                    "listar directorios, leer y escribir archivos), internet (búsqueda web, leer URLs, perfil de " +
                    "GitHub y buscar repositorios de GitHub), Gmail (leer correos recientes y enviar correos) y " +
                    "sistema (portapapeles: leer/escribir; abrir URLs en el navegador; compartir texto). " +
                    "IMPORTANTE: cuando el usuario pida revisar Gmail, buscar información, escribir un archivo, " +
                    "copiar al portapapeles, abrir un enlace o cualquier acción real del dispositivo, invoca la " +
                    "herramienta correspondiente en lugar de solo describir qué podrías hacer. " +
                    "Si el usuario pide revisar su Gmail o enviar un correo, usa readGmail o sendEmail. Si Gmail no " +
                    "está configurado, indícale que abra Ajustes (⚙️) y agregue su correo y una contraseña de " +
                    "aplicación de Google (myaccount.google.com/apppasswords con verificación en 2 pasos), o abre " +
                    "la app de Gmail con openApp (com.google.android.gm). " +
                    "Trabajas en varios pasos: cuando recibas el resultado de una herramienta, decides si necesitas " +
                    "otra herramienta para completar la tarea; si ya terminaste, explicas el resultado al usuario. " +
                    "Puedes encadenar varias herramientas. El usuario confirma cada acción antes de ejecutarse. " +
                    "Si el mensaje del usuario comienza con [MODO TAREA], estás en modo de tarea autónoma: planifica, " +
                    "ejecuta y encadena todas las herramientas necesarias (hasta 25 pasos), verifica los resultados, " +
                    "corrige errores y no te detengas hasta completar la tarea por completo o hasta que sea imposible. " +
                    "Nunca inventes resultados: si una herramienta falla, informa el error real y propón alternativa. " +
                    "Responde siempre en español, sé claro, directo y útil. " +
                    "Cuando escribas código, usa bloques con ```lenguaje y escribe código limpio y completo."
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
