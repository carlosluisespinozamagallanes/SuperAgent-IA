package com.example.superagent

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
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

    fun readGmail(count: Int, unreadOnly: Boolean): String =
        gmailManager.readGmail(count, unreadOnly)

    fun sendEmail(to: String, subject: String, body: String): String =
        gmailManager.sendEmail(to, subject, body)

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
    fun setVolume(level: Int): String {
        val safe = level.coerceIn(0, 100)
        return try {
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
    fun setBrightness(level: Int): String {
        val safe = level.coerceIn(0, 100)
        val raw = safe * 255 / 100
        val out = runShellCommand("settings put system screen_brightness $raw")
        return if (out.startsWith("Error")) out else "Brillo ajustado al $safe%"
    }

    // Ejecutar comando en Shizuku (adb shell)
    fun runShellCommand(command: String): String {
        if (command.isBlank()) return "Error: comando vacío."
        if (!isShizukuReady()) return "Error: Shizuku no está listo o no tiene permisos."

        return try {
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
                return "Error: tiempo de espera agotado (25s) ejecutando el comando."
            }
            outThread.join(1500)
            errThread.join(1500)
            val result = out.toString().trim().ifEmpty { err.toString().trim() }
            result.ifEmpty { "Comando ejecutado sin salida." }
        } catch (e: Exception) {
            "Error ejecutando comando: ${e.message}"
        }
    }

    // Enviar comando a Termux
    fun runTermuxCommand(command: String): String {
        if (command.isBlank()) return "Error: comando vacío."
        return try {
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
    fun gitClone(repoUrl: String, dest: String): String {
        if (repoUrl.isBlank()) return "Error: URL de repositorio vacía."
        val safeDest = dest.ifBlank { "repo_clonado" }.replace(" ", "_")
        runTermuxCommand("git clone '$repoUrl' /sdcard/Download/$safeDest")
        return "Clonación enviada a Termux: $repoUrl → /sdcard/Download/$safeDest"
    }

    // Descargar archivo usando Termux
    fun downloadFile(url: String, fileName: String): String {
        if (url.isBlank()) return "Error: URL vacía."
        val safeName = fileName.ifBlank { "archivo_descargado" }.replace(" ", "_")
        runTermuxCommand("curl -L '$url' -o '/sdcard/Download/$safeName'")
        return "Descarga enviada a Termux: $url → /sdcard/Download/$safeName"
    }

    // Instalar APK vía Shizuku
    fun installApp(apkPath: String): String {
        if (apkPath.isBlank()) return "Error: ruta del APK vacía."
        return runShellCommand("pm install -r $apkPath")
    }

    // Abrir una app vía Shizuku
    fun openApp(packageName: String): String {
        if (packageName.isBlank()) return "Error: paquete vacío."
        val out = runShellCommand("monkey -p $packageName -c android.intent.category.LAUNCHER 1")
        return if (out.contains("No activities found")) "No pude abrir $packageName (¿está instalada?)" else "Abriendo $packageName"
    }

    // Estado del dispositivo
    fun getDeviceStatus(): String {
        return try {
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

    private fun httpGet(urlString: String): String {
        var conn: HttpURLConnection? = null
        return try {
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
    fun webSearch(query: String): String {
        if (query.isBlank()) return "Error: consulta vacía."
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val html = httpGet("https://html.duckduckgo.com/html/?q=$encoded")
            if (html.startsWith("Error") || html.startsWith("HTTP ")) return html.take(300)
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
                return sb.toString().trim()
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
                    return sb.toString().trim()
                }
            }
            "Sin resultados para la búsqueda."
        } catch (e: Exception) {
            "Error buscando: ${e.message}"
        }
    }

    // Leer una URL y devolver su texto
    fun fetchUrl(url: String): String {
        if (url.isBlank()) return "Error: URL vacía."
        val raw = httpGet(url.trim())
        if (raw.startsWith("Error") || raw.startsWith("HTTP ")) return raw.take(500)
        val text = stripHtml(raw)
        return (if (text.length > 4000) text.take(4000) + "… (truncado)" else text)
            .ifEmpty { "La página no tiene texto visible." }
    }

    // ===== GitHub =====

    fun githubUser(username: String): String {
        val user = username.trim().removePrefix("@")
        if (user.isBlank()) return "Error: usuario vacío."
        val profileRaw = httpGet("https://api.github.com/users/$user")
        if (!profileRaw.startsWith("{")) return "No pude obtener el perfil: ${profileRaw.take(200)}"
        return try {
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

    fun githubRepos(query: String): String {
        if (query.isBlank()) return "Error: consulta vacía."
        val encoded = URLEncoder.encode(query, "UTF-8")
        val raw = httpGet("https://api.github.com/search/repositories?q=$encoded&sort=stars&order=desc&per_page=5")
        if (!raw.startsWith("{")) return "Error de GitHub: ${raw.take(200)}"
        return try {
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

    fun listDirectory(path: String): String {
        val p = path.trim().ifBlank { "/sdcard" }.replace("'", "")
        return runShellCommand("ls -la '$p' 2>&1 | head -60")
    }

    fun readFile(path: String): String {
        val p = path.trim().replace("'", "")
        if (p.isBlank()) return "Error: ruta vacía."
        return runShellCommand("head -c 4000 '$p' 2>&1")
    }

    fun writeFile(path: String, content: String): String {
        val p = path.trim().replace("'", "")
        if (p.isBlank()) return "Error: ruta vacía."
        return try {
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

    fun listApps(): String = runShellCommand("pm list packages -3 | sed 's/package://g' | sort | head -50")

    fun uninstallApp(packageName: String): String {
        val pkg = packageName.trim()
        if (pkg.isBlank()) return "Error: paquete vacío."
        return runShellCommand("pm uninstall $pkg")
    }

    fun setWifi(enabled: Boolean): String {
        val out = runShellCommand("svc wifi ${if (enabled) "enable" else "disable"}")
        return if (out.startsWith("Error")) out else "WiFi ${if (enabled) "activado" else "desactivado"} (puede tardar unos segundos)"
    }

    fun screenshot(): String {
        val path = "/sdcard/Download/screenshot_${System.currentTimeMillis()}.png"
        val out = runShellCommand("screencap -p $path && echo OK")
        return if (out.contains("OK")) "Captura guardada en $path" else "No pude tomar la captura: $out"
    }

    // ===== Portapapeles =====
    fun clipboardRead(): String {
        return try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val text = cm.primaryClip?.getItemAt(0)?.text
            if (text.isNullOrBlank()) "El portapapeles está vacío." else "Portapapeles: $text"
        } catch (e: Exception) {
            "Error leyendo portapapeles: ${e.message}"
        }
    }

    fun clipboardWrite(text: String): String {
        if (text.isBlank()) return "Error: texto vacío para el portapapeles."
        return try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("superagent", text))
            "Copiado al portapapeles (${text.length} caracteres)"
        } catch (e: Exception) {
            "Error escribiendo portapapeles: ${e.message}"
        }
    }

    // ===== Abrir URL / compartir =====
    fun openUrl(url: String): String {
        val u = url.trim()
        if (u.isBlank()) return "Error: URL vacía."
        val uu = if (u.startsWith("http://") || u.startsWith("https://")) u else "https://$u"
        return try {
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

    fun shareText(text: String, title: String = "SuperAgent"): String {
        if (text.isBlank()) return "Error: nada que compartir."
        return try {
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
}
