package com.example.superagent

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import dev.rikka.shizuku.Shizuku

class SystemManager(private val context: Context) {

    fun isShizukuReady(): Boolean {
        return try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }

    // Cambiar volumen vía API estándar (no requiere Shizuku)
    fun setVolume(level: Int) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (level.coerceIn(0, 100) * maxVolume) / 100
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
    }

    // Ejecutar comando en Shizuku (adb shell)
    fun runShellCommand(command: String): String {
        if (!isShizukuReady()) return "Error: Shizuku no está listo o no tiene permisos."

        return try {
            val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
            val output = process.inputStream.bufferedReader().readText()
            process.waitFor()
            output
        } catch (e: Exception) {
            "Error ejecutando comando: ${e.message}"
        }
    }

    // Enviar comando a Termux
    fun sendToTermux(command: String) {
        val intent = Intent("com.termux.RUN_COMMAND")
        intent.setClassName("com.termux", "com.termux.app.RunCommandService")
        intent.putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
        intent.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", command))
        context.startService(intent)
    }

    // Nueva capacidad: Clonar repositorios
    fun gitClone(repoUrl: String, dest: String): String {
        sendToTermux("git clone $repoUrl /sdcard/Download/$dest")
        return "Comando de clonación enviado a Termux para: $repoUrl"
    }

    // Nueva capacidad: Descargar archivos
    fun downloadFile(url: String, fileName: String): String {
        sendToTermux("curl -L '$url' -o '/sdcard/Download/$fileName'")
        return "Comando de descarga enviado: $url"
    }

    // Capacidad: Instalar APK vía Shizuku
    fun installApp(apkPath: String): String {
        return runShellCommand("pm install -r $apkPath")
    }
}
