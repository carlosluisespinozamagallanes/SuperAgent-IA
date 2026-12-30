package com.example.superagent.agent

import android.content.Context
import java.io.File

object ToolRouter {
    fun route(input: String, context: Context): ToolResult {
        val trimmed = input.trim()
        val lower = trimmed.lowercase()

        return when {
            lower.startsWith("crear archivo ") -> {
                val rest = trimmed.substringAfter("crear archivo ").trim()
                val parts = rest.split(" ", limit = 2)
                val path = parts[0]
                val content = if (parts.size > 1) parts[1] else ""
                TermuxExecutor.createFile(context, path, content)
            }

            lower.startsWith("leer archivo ") -> {
                val path = trimmed.substringAfter("leer archivo ").trim()
                TermuxExecutor.readFile(context, path)
            }

            lower == "listar archivos" || lower.startsWith("listar archivos ") -> {
                val dir = if (lower == "listar archivos") "." else trimmed.removePrefix("listar archivos ").trim()
                TermuxExecutor.listFiles(context, dir)
            }

            lower == "ver mi gmail" || lower.contains("gmail") -> GmailBridge.listMessages()

            lower.startsWith("sh ") -> {
                val cmd = trimmed.substringAfter("sh ").trim()
                ShizukuExecutor.runShell(cmd).toToolResult(Backend.SHIZUKU, cmd)
            }

            else -> ToolResult(
                backend = Backend.SYSTEM,
                command = trimmed,
                success = false,
                output = "",
                error = "Comando no reconocido. UsÃ¡: crear archivo <ruta>, leer archivo <ruta>, listar archivos [dir], ver mi gmail, sh <comando>.",
                exitCode = null,
                postCheck = null
            )
        }
    }
}
