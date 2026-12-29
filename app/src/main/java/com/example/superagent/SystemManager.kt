package com.example.superagent

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class SystemManager(private val context: Context) {

    private val gmailManager = GmailManager(context)

    suspend fun readGmail(count: Int, unreadOnly: Boolean): String =
        withContext(Dispatchers.IO) { gmailManager.readGmail(count, unreadOnly) }

    suspend fun sendEmail(to: String, subject: String, body: String): String =
        withContext(Dispatchers.IO) { gmailManager.sendEmail(to, subject, body) }

    fun isShizukuReady(): Boolean {
        return try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }

    fun isTermuxInstalled(): Boolean {
        return try {
            context.packageManager.getPackageInfo("com.termux", 0)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun requestShizukuPermission(requestCode: Int) {
        try {
            if (Shizuku.pingBinder()) {
                Shizuku.requestPermission(requestCode)
            }
        } catch (e: Exception) {
            // Shizuku no disponible
        }
    }

    // Cambiar volumen (API estándar, no requiere Shizuku)
    suspend fun setVolume(level: Int): String = withContext(Dispatchers.IO) {
        val safe = level.coerceIn(0, 100)
        return@withContext try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val target = (safe * maxVolume) / 100
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
            "Volumen ajustado al $safe%"
        } catch (e: Exception) {
            "Error ajustando volumen: ${e.message}"
        }
    }

    // Cambiar brillo de pantalla vía Shizuku
    suspend fun setBrightness(level: Int): String = withContext(Dispatchers.IO) {
        val safe = level.coerceIn(0, 100)
        val raw = safe * 255 / 100
        val out = runShellCommand("settings put system screen_brightness $raw")
        return@withContext if (out.startsWith("Error")) out else "Brillo ajustado al $safe%"
    }

    // Ejecutar comando en Shizuku (adb shell)
    suspend fun runShellCommand(command: String): String {
        if (command.isBlank()) return "Error: comando vacío."
        if (!isShizukuReady()) return "Error: Shizuku no está listo o no tiene permisos."

        return withContext(Dispatchers.IO) {
            try {
                val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
                val out = StringBuilder()
                val err = StringBuilder()
                val outThread = Thread {
                    try {
                        out.append(process.inputStream.bufferedReader().readText())
                    } catch (_: Exception) {
                    }
                }
                val errThread = Thread {
                    try {
                        err.append(process.errorStream.bufferedReader().readText())
                    } catch (_: Exception) {
                    }
                }
                outThread.start()
                errThread.start()
                val finished = process.waitFor(25, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroy()
                    try { process.destroyForcibly() } catch (_: Exception) {}
                    return@withContext "Error: tiempo de espera agotado (25s) ejecutando el comando."
                }
                outThread.join(1500)
                errThread.join(1500)
                val result = out.toString().trim().ifEmpty { err.toString().trim() }
                result.ifEmpty { "Comando ejecutado sin salida." }
            } catch (e: Exception) {
                "Error ejecutando comando: ${e.message}"
            }
        }
    }

    // Enviar comando a Termux
    suspend fun runTermuxCommand(command: String): String = withContext(Dispatchers.IO) {
        if (command.isBlank()) return@withContext "Error: comando vacío."
        return@withContext try {
            val intent = Intent("com.termux.RUN_COMMAND")
            intent.setClassName("com.termux", "com.termux.app.RunCommandService")
            intent.putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
            intent.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", command))
            intent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
            context.startService(intent)
            "Comando enviado a Termux: $command"
        } catch (e: Exception) {
            "Error enviando a Termux: ${e.message}"
        }
    }

    // Clonar repositorio de GitHub usando Termux
    suspend fun gitClone(repoUrl: String, dest: String): String = withContext(Dispatchers.IO) {
        if (repoUrl.isBlank()) return@withContext "Error: URL de repositorio vacía."
        val safeDest = dest.ifBlank { "repo_clonado" }.replace(" ", "_")
        runTermuxCommand("git clone '$repoUrl' /sdcard/Download/$safeDest")
        return@withContext "Clonación enviada a Termux: $repoUrl → /sdcard/Download/$safeDest"
    }

    // Descargar archivo usando Termux
    suspend fun downloadFile(url: String, fileName: String): String = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext "Error: URL vacía."
        val safeName = fileName.ifBlank { "archivo_descargado" }.replace(" ", "_")
        runTermuxCommand("curl -L '$url' -o '/sdcard/Download/$safeName'")
        return@withContext "Descarga enviada a Termux: $url → /sdcard/Download/$safeName"
    }

    // Instalar APK vía Shizuku
    suspend fun installApp(apkPath: String): String = withContext(Dispatchers.IO) {
        if (apkPath.isBlank()) return@withContext "Error: ruta del APK vacía."
        return@withContext runShellCommand("pm install -r $apkPath")
    }

    // Abrir una app vía Shizuku
    suspend fun openApp(packageName: String): String = withContext(Dispatchers.IO) {
        if (packageName.isBlank()) return@withContext "Error: paquete vacío."
        val out = runShellCommand("monkey -p $packageName -c android.intent.category.LAUNCHER 1")
        return@withContext if (out.contains("No activities found")) "No pude abrir $packageName (¿está instalada?)" else "Abriendo $packageName"
    }

    // Estado del dispositivo
    suspend fun getDeviceStatus(): String = withContext(Dispatchers.IO) {
        return@withContext try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val curVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val volumePct = if (maxVolume > 0) curVolume * 100 / maxVolume else 0

            val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val batteryPct = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork
            val caps = if (network != null) cm.getNetworkCapabilities(network) else null
            val networkType = when {
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "WiFi"
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Datos móviles"
                else -> "Sin conexión"
            }

            val shizuku = if (isShizukuReady()) "activo" else "inactivo"

            "Volumen: $volumePct% | Batería: $batteryPct% | Red: $networkType | Shizuku: $shizuku | Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
        } catch (e: Exception) {
            "Error obteniendo estado del dispositivo: ${e.message ?: "fallo desconocido"}"
        }
    }

    // ===== Red / Web =====

    private suspend fun httpGet(urlString: String): String = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        return@withContext try {
            val url = URL(urlString)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 15000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "SuperAgent/2.7 (Android)")
                setRequestProperty("Accept", "*/*")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code in 200..299) text else "HTTP $code: ${text.take(300)}"
        } catch (e: Exception) {
            "Error de red: ${e.message}"
        } finally {
            conn?.disconnect()
        }
    }

    private fun stripHtml(html: String): String {
        var s = html.replace(Regex("(?is)<script.*?</script>"), " ")
        s = s.replace(Regex("(?is)<style.*?</style>"), " ")
        s = s.replace(Regex("(?s)<[^>]+>"), " ")
        s = s.replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
        return s.replace(Regex("\\s+"), " ").trim()
    }

    private fun decodeDuckDuckGoUrl(raw: String): String {
        val marker = "uddg="
        val idx = raw.indexOf(marker)
        if (idx >= 0) {
            val encoded = raw.substring(idx + marker.length).substringBefore("&")
            return try {
                URLDecoder.decode(encoded, "UTF-8")
            } catch (e: Exception) {
                raw
            }
        }
        return if (raw.startsWith("//")) "https:$raw" else raw
    }

    // Buscar en la web (DuckDuckGo HTML)
    suspend fun webSearch(query: String): String = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext "Error: consulta vacía."
        return@withContext try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val html = httpGet("https://html.duckduckgo.com/html/?q=$encoded")
            if (html.startsWith("Error") || html.startsWith("HTTP ")) return@withContext html.take(300)
            val anchorRegex = Regex("<a([^>]*class=\"result__a\"[^>]*)>(.*?)</a>", RegexOption.DOT_MATCHES_ALL)
            val hrefRegex = Regex("href=\"([^\"]+)\"")
            val snippetRegex = Regex("class=\"result__snippet\"[^>]*>(.*?)</(?:a|div)>", RegexOption.DOT_MATCHES_ALL)
            val anchors = anchorRegex.findAll(html).toList()
            val snippets = snippetRegex.findAll(html).map { stripHtml(it.groupValues[1]) }.toList()
            if (anchors.isNotEmpty()) {
                val sb = StringBuilder()
                anchors.take(6).forEachIndexed { i, m ->
                    val href = hrefRegex.find(m.groupValues[1])?.groupValues?.get(1)?.let { decodeDuckDuckGoUrl(it) }.orEmpty()
                    val title = stripHtml(m.groupValues[2])
                    val snippet = snippets.getOrNull(i) ?: ""
                    sb.append("${i + 1}. $title\n   $href\n   $snippet\n")
                }
                return@withContext sb.toString().trim()
            }
            // Fallback: versión lite de DuckDuckGo
            val lite = httpGet("https://lite.duckduckgo.com/lite/?q=$encoded")
            if (!lite.startsWith("Error") && !lite.startsWith("HTTP ")) {
                val linkRegex = Regex("<a[^>]*class=[\"']result-link[\"'][^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>", RegexOption.DOT_MATCHES_ALL)
                val liteSnippetRegex = Regex("class=[\"']result-snippet[\"'][^>]*>(.*?)</td>", RegexOption.DOT_MATCHES_ALL)
                val links = linkRegex.findAll(lite).toList()
                val liteSnippets = liteSnippetRegex.findAll(lite).map { stripHtml(it.groupValues[1]) }.toList()
                if (links.isNotEmpty()) {
                    val sb = StringBuilder()
                    links.take(6).forEachIndexed { i, m ->
                        val href = decodeDuckDuckGoUrl(stripHtml(m.groupValues[1]))
                        val title = stripHtml(m.groupValues[2])
                        val snippet = liteSnippets.getOrNull(i) ?: ""
                        sb.append("${i + 1}. $title\n   $href\n   $snippet\n")
                    }
                    return@withContext sb.toString().trim()
                }
            }
            "Sin resultados para la búsqueda."
        } catch (e: Exception) {
            "Error buscando: ${e.message}"
        }
    }

    // Leer una URL y devolver su texto
    suspend fun fetchUrl(url: String): String = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext "Error: URL vacía."
        val raw = httpGet(url.trim())
        if (raw.startsWith("Error") || raw.startsWith("HTTP ")) return@withContext raw.take(500)
        val text = stripHtml(raw)
        return@withContext (if (text.length > 4000) text.take(4000) + "… (truncado)" else text)
            .ifEmpty { "La página no tiene texto visible." }
    }

    // ===== GitHub =====

    suspend fun githubUser(username: String): String = withContext(Dispatchers.IO) {
        val user = username.trim().removePrefix("@")
        if (user.isBlank()) return@withContext "Error: usuario vacío."
        return@withContext try {
            val profileRaw = httpGet("https://api.github.com/users/$user")
            if (!profileRaw.startsWith("{")) return@withContext "No pude obtener el perfil: ${profileRaw.take(200)}"
            val o = JSONObject(profileRaw)
            val sb = StringBuilder()
            sb.append("Usuario: ${o.optString("login")}\n")
            sb.append("Nombre: ${o.optString("name")}\n")
            sb.append("Bio: ${o.optString("bio")}\n")
            sb.append("Repos públicos: ${o.optInt("public_repos")} | Seguidores: ${o.optInt("followers")} | Siguiendo: ${o.optInt("following")}\n")
            sb.append("Creado: ${o.optString("created_at").take(10)}\n")
            val reposRaw = httpGet("https://api.github.com/users/$user/repos?sort=updated&per_page=5")
            if (reposRaw.startsWith("[")) {
                val arr = JSONArray(reposRaw)
                sb.append("Repos recientes:\n")
                for (i in 0 until arr.length()) {
                    val r = arr.getJSONObject(i)
                    sb.append("- ${r.optString("name")} (⭐ ${r.optInt("stargazers_count")}, ${r.optString("language")}): ${r.optString("description")} → ${r.optString("html_url")}\n")
                }
            }
            sb.toString().trim()
        } catch (e: Exception) {
            "Error interpretando respuesta: ${e.message}"
        }
    }

    suspend fun githubRepos(query: String): String = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext "Error: consulta vacía."
        val encoded = URLEncoder.encode(query, "UTF-8")
        val raw = httpGet("https://api.github.com/search/repositories?q=$encoded&sort=stars&order=desc&per_page=5")
        if (!raw.startsWith("{")) return@withContext "Error de GitHub: ${raw.take(200)}"
        return@withContext try {
            val root = JSONObject(raw)
            val items = root.optJSONArray("items") ?: JSONArray()
            val sb = StringBuilder()
            for (i in 0 until items.length()) {
                val r = items.getJSONObject(i)
                sb.append("${i + 1}. ${r.optString("full_name")} (⭐ ${r.optInt("stargazers_count")}, ${r.optString("language")})\n   ${r.optString("description")}\n   ${r.optString("html_url")}\n")
            }
            sb.toString().trim().ifEmpty { "Sin resultados." }
        } catch (e: Exception) {
            "Error interpretando resultados: ${e.message}"
        }
    }

    // ===== Archivos y apps =====

    suspend fun listDirectory(path: String): String = withContext(Dispatchers.IO) {
        val p = path.trim().ifBlank { "/sdcard" }.replace("'", "")
        return@withContext runShellCommand("ls -la '$p' 2>&1 | head -60")
    }

    suspend fun readFile(path: String): String = withContext(Dispatchers.IO) {
        val p = path.trim().replace("'", "")
        if (p.isBlank()) return@withContext "Error: ruta vacía."
        return@withContext runShellCommand("head -c 4000 '$p' 2>&1")
    }

    suspend fun writeFile(path: String, content: String): String = withContext(Dispatchers.IO) {
        val p = path.trim().replace("'", "")
        if (p.isBlank()) return@withContext "Error: ruta vacía."
        return@withContext try {
            val b64 = android.util.Base64.encodeToString(
                content.toByteArray(Charsets.UTF_8),
                android.util.Base64.NO_WRAP
            )
            val out = runShellCommand(
                "mkdir -p \"$(dirname '$p')\" && echo '$b64' | base64 -d > '$p' && echo OK"
            )
            if (out.contains("OK")) {
                "Archivo escrito en $p (${content.toByteArray(Charsets.UTF_8).size} bytes)"
            } else {
                "No pude escribir el archivo: $out"
            }
        } catch (e: Exception) {
            "Error escribiendo archivo: ${e.message}"
        }
    }

    suspend fun listApps(): String = runShellCommand("pm list packages -3 | sed 's/package://g' | sort | head -50")

    suspend fun uninstallApp(packageName: String): String = withContext(Dispatchers.IO) {
        val pkg = packageName.trim()
        if (pkg.isBlank()) return@withContext "Error: paquete vacío."
        return@withContext runShellCommand("pm uninstall $pkg")
    }

    suspend fun setWifi(enabled: Boolean): String = withContext(Dispatchers.IO) {
        val out = runShellCommand("svc wifi ${if (enabled) "enable" else "disable"}")
        return@withContext if (out.startsWith("Error")) out else "WiFi ${if (enabled) "activado" else "desactivado"} (puede tardar unos segundos)"
    }

    suspend fun screenshot(): String = withContext(Dispatchers.IO) {
        val path = "/sdcard/Download/screenshot_${System.currentTimeMillis()}.png"
        val out = runShellCommand("screencap -p $path && echo OK")
        return@withContext if (out.contains("OK")) "Captura guardada en $path" else "No pude tomar la captura: $out"
    }

    // ===== Portapapeles =====
    suspend fun clipboardRead(): String = withContext(Dispatchers.IO) {
        return@withContext try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val text = cm.primaryClip?.getItemAt(0)?.text
            if (text.isNullOrBlank()) "El portapapeles está vacío." else "Portapapeles: $text"
        } catch (e: Exception) {
            "Error leyendo portapapeles: ${e.message}"
        }
    }

    suspend fun clipboardWrite(text: String): String = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext "Error: texto vacío para el portapapeles."
        return@withContext try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("superagent", text))
            "Copiado al portapapeles (${text.length} caracteres)"
        } catch (e: Exception) {
            "Error escribiendo portapapeles: ${e.message}"
        }
    }

    // ===== Abrir URL / compartir =====
    suspend fun openUrl(url: String): String = withContext(Dispatchers.IO) {
        val u = url.trim()
        if (u.isBlank()) return@withContext "Error: URL vacía."
        val uu = if (u.startsWith("http://") || u.startsWith("https://")) u else "https://$u"
        return@withContext try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = android.net.Uri.parse(uu)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(intent)
            "Abriendo $uu"
        } catch (e: Exception) {
            "Error abriendo URL: ${e.message}"
        }
    }

    suspend fun shareText(text: String, title: String = "SuperAgent"): String = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext "Error: nada que compartir."
        return@withContext try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(Intent.createChooser(intent, title))
            "Abriendo menú de compartir."
        } catch (e: Exception) {
            "Error al compartir: ${e.message}"
        }
    }

    // Encender/apagar linterna de la cámara (CameraManager.setTorchMode)
    fun toggleFlashlight(enabled: Boolean): String {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull()
                ?: return "No se encontró ninguna cámara disponible."
            cameraManager.setTorchMode(cameraId, enabled)
            "Linterna ${if (enabled) "encendida" else "apagada"}"
        } catch (e: Exception) {
            "Error controlando la linterna: ${e.message ?: "fallo desconocido"}"
        }
    }

    // Activar/desactivar modo avión vía Shizuku ("svc airplane enable/disable")
    suspend fun setAirplaneMode(enabled: Boolean): String {
        val comando = "svc airplane ${if (enabled) "enable" else "disable"}"
        val out = runShellCommand(comando)
        return if (out.startsWith("Error")) out
            else "Modo avión ${if (enabled) "activado" else "desactivado"}"
    }

    // Mostrar notificación local (NotificationManager + NotificationCompat)
    fun postNotification(title: String, body: String): String {
        return try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = "superagent_local"
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    channelId,
                    "SuperAgent",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Notificaciones locales de SuperAgent" }
                manager.createNotificationChannel(channel)
            }
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .build()
            manager.notify(1, notification)
            "Notificación mostrada: $title"
        } catch (e: Exception) {
            "Error mostrando notificación: ${e.message ?: "fallo desconocido"}"
        }
    }

    // Verifica que el volumen real coincida con el objetivo (post-check)
    suspend fun verifyVolume(targetPct: Int): String = withContext(Dispatchers.IO) {
        val safe = targetPct.coerceIn(0, 100)
        return@withContext try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val curVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val realPct = if (maxVolume > 0) curVolume * 100 / maxVolume else 0
            val diff = kotlin.math.abs(realPct - safe)
            if (diff <= 5) {
                "Verificación de volumen OK: real $realPct% vs objetivo $safe% (desviación $diff%)"
            } else {
                "Verificación de volumen FALLÓ: real $realPct% vs objetivo $safe% (desviación $diff%)"
            }
        } catch (e: Exception) {
            "Error verificando volumen: ${e.message ?: "fallo desconocido"}"
        }
    }

    // Verifica que un archivo fue escrito con el contenido esperado (post-check)
    suspend fun verifyFileWritten(path: String, expectedContent: String): String = withContext(Dispatchers.IO) {
        val p = path.trim().replace("'", "")
        if (p.isBlank()) return@withContext "Error: ruta vacía para verificar archivo."
        return@withContext try {
            val out = runShellCommand("cat '$p' 2>&1")
            if (out.startsWith("Error")) {
                "Verificación de archivo FALLÓ: no se pudo leer '$p': $out"
            } else if (out.contains(expectedContent)) {
                "Verificación de archivo OK: '$p' contiene el contenido esperado."
            } else {
                "Verificación de archivo FALLÓ: '$p' no coincide con el contenido esperado.\n" +
                    "Esperado: $expectedContent\n" +
                    "Obtenido: ${out.take(500)}"
            }
        } catch (e: Exception) {
            "Error verificando archivo: ${e.message ?: "fallo desconocido"}"
        }
    }

    // Verifica que el estado real de WiFi coincida con el esperado (post-check)
    suspend fun verifyWifi(enabled: Boolean): String = withContext(Dispatchers.IO) {
        return@withContext try {
            val out = runShellCommand("settings get global wifi_on 2>&1")
            val realEnabled = out.trim() == "1"
            if (realEnabled == enabled) {
                "Verificación de WiFi OK: WiFi está ${if (enabled) "activado" else "desactivado"}."
            } else {
                "Verificación de WiFi FALLÓ: se esperaba ${if (enabled) "activado" else "desactivado"} pero el estado real es ${if (realEnabled) "activado" else "desactivado"}."
            }
        } catch (e: Exception) {
            // Fallback a ConnectivityManager
            try {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val network = cm.activeNetwork
                val caps = if (network != null) cm.getNetworkCapabilities(network) else null
                val wifiReal = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                if (wifiReal == enabled) {
                    "Verificación de WiFi OK (red activa): WiFi está ${if (enabled) "activado" else "desactivado"}."
                } else {
                    "Verificación de WiFi FALLÓ (red activa): se esperaba ${if (enabled) "activado" else "desactivado"} pero el estado real es ${if (wifiReal) "activado" else "desactivado"}."
                }
            } catch (e2: Exception) {
                "Error verificando WiFi: ${e.message ?: "fallo desconocido"}"
            }
        }
    }
}
