package com.example.superagent.agent

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

object TermuxExecutor {
    const val PACKAGE = "com.termux"
    const val ACTION_RUN_COMMAND = "com.termux.app.RUN_COMMAND"
    const val EXTRA_COMMAND = "com.termapp.RUN_COMMAND.arg"

    fun isInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(PACKAGE, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun sendCommand(context: Context, command: String): ToolResult {
        if (!isInstalled(context)) {
            return ToolResult(
                backend = Backend.TERMUX,
                command = command,
                success = false,
                output = "",
                error = "Termux no estÃ¡ instalado en este dispositivo.",
                exitCode = null,
                postCheck = null
            )
        }
        val intent = Intent(ACTION_RUN_COMMAND).apply {
            putExtra(EXTRA_COMMAND, command)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (context.packageManager.resolveActivity(intent, 0) != null) {
            context.startActivity(intent)
            return ToolResult(
                backend = Backend.TERMUX,
                command = command,
                success = true,
                output = "Comando enviado a Termux mediante Intent RUN_COMMAND.",
                error = null,
                exitCode = null,
                postCheck = null
            )
        }
        return ToolResult(
            backend = Backend.TERMUX,
            command = command,
            success = false,
            output = "",
            error = "No hay actividad que maneje com.termux.app.RUN_COMMAND.",
            exitCode = null,
            postCheck = null
        )
    }

    fun createFile(context: Context, path: String, content: String): ToolResult {
        val send = sendCommand(context, "mkdir -p '${File(path).parent}' && printf '%s' '$content' > '$path'")
        val pc = postCheck(path)
        return send.copy(
            output = if (pc.exists) "Archivo creado: $path" else "No se pudo confirmar la creaciÃ³n de $path",
            postCheck = pc
        )
    }

    fun readFile(context: Context, path: String): ToolResult {
        val file = File(path)
        val pc = postCheck(path)
        val content = if (file.exists() && file.isFile) {
            try {
                file.readText()
            } catch (e: Exception) {
                "[no se pudo leer el contenido: ${e.message}]"
            }
        } else {
            ""
        }
        val shell = sendCommand(context, "cat '$path' 2>/dev/null || echo '[no accesible desde Termux]'")
        return ToolResult(
            backend = Backend.TERMUX,
            command = "leer archivo $path",
            success = pc.exists,
            output = content.takeIf { it.isNotBlank() } ?: shell.output,
            error = if (pc.exists) null else "El archivo no existe: $path",
            exitCode = null,
            postCheck = pc
        )
    }

    fun listFiles(context: Context, dirPath: String): ToolResult {
        val dir = File(dirPath)
        val pc = postCheck(dirPath)
        val listing = if (dir.exists() && dir.isDirectory) {
            dir.listFiles()?.joinToString("\n") { f ->
                "${if (f.isDirectory) "d" else "-"} ${f.length()} bytes  ${f.name}"
            } ?: "(directorio vacÃ­o)"
        } else {
            ""
        }
        val shell = sendCommand(context, "ls -la '$dirPath' 2>/dev/null || echo '[no se pudo listar]'")
        return ToolResult(
            backend = Backend.TERMUX,
            command = "listar archivos $dirPath",
            success = pc.exists,
            output = listing.takeIf { it.isNotBlank() } ?: shell.output,
            error = if (pc.exists) null else "El directorio no existe: $dirPath",
            exitCode = null,
            postCheck = pc
        )
    }

    fun postCheck(path: String): PostCheck {
        val file = File(path)
        val exists = file.exists()
        return PostCheck(
            checked = true,
            exists = exists,
            sizeBytes = if (exists && file.isFile) file.length() else null,
            detail = if (exists) "ruta accesible desde la app" else "ruta no encontrada"
        )
    }

    fun checkViaShell(cmd: String): ShellOut = runShell("sh", "-c", cmd)
}

private fun runShell(vararg cmd: String): ShellOut {
    return try {
        val process = Runtime.getRuntime().exec(cmd)
        val out = BufferedReader(InputStreamReader(process.inputStream)).readText()
        val err = BufferedReader(InputStreamReader(process.errorStream)).readText()
        val code = try { process.waitFor() } catch (e: InterruptedException) { -1 }
        ShellOut(code, out, err.takeIf { it.isNotBlank() })
    } catch (e: Exception) {
        ShellOut(-1, "", e.message)
    }
}
