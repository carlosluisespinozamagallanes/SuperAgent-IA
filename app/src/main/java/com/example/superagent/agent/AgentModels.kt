package com.example.superagent.agent

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle

enum class Backend {
    TERMUX, SHIZUKU, GMAIL, SYSTEM
}

data class PostCheck(
    val checked: Boolean = false,
    val exists: Boolean = false,
    val sizeBytes: Long? = null,
    val detail: String = ""
)

data class ToolResult(
    val backend: Backend,
    val command: String,
    val success: Boolean,
    val output: String,
    val error: String?,
    val exitCode: Int?,
    val postCheck: PostCheck? = null
)

data class ShellOut(
    val exitCode: Int,
    val output: String,
    val error: String?
)

data class AgentMessage(
    val id: Long,
    val role: Role,
    val text: String,
    val isError: Boolean = false,
    val toolResult: ToolResult? = null
)

enum class Role { USER, ASSISTANT, TOOL, SYSTEM }

fun ShellOut.toToolResult(backend: Backend, command: String): ToolResult {
    val success = exitCode == 0
    return ToolResult(
        backend = backend,
        command = command,
        success = success,
        output = if (output.isNotBlank()) output else (error ?: "(sin salida)"),
        error = if (success) null else error,
        exitCode = exitCode,
        postCheck = null
    )
}

fun SpanStyle.bold() = SpanStyle(fontWeight = FontWeight.Bold)
