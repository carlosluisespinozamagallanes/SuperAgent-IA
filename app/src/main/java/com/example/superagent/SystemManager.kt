package com.example.superagent

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import rikka.shizuku.Shizuku

class SystemManager(private val context: Context) {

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
            val output = process.inputStream.bufferedReader().readText()
            val err = process.errorStream.bufferedReader().readText()
            process.waitFor()
            val result = output.trim().ifEmpty { err.trim() }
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

        return "Volumen: $volumePct% | Batería: $batteryPct% | Red: $networkType | Shizuku: $shizuku | Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
    }
}
