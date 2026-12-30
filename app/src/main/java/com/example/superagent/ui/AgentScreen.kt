package com.example.superagent.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.example.superagent.R
import com.example.superagent.SuperAgentTheme
import com.example.superagent.agent.AgentMessage
import com.example.superagent.agent.Backend
import com.example.superagent.agent.GmailBridge
import com.example.superagent.agent.Role
import com.example.superagent.agent.ShizukuExecutor
import com.example.superagent.agent.TermuxExecutor
import com.example.superagent.agent.ToolResult
import com.example.superagent.agent.ToolRouter

@Composable
fun AgentScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var messages by remember { mutableStateOf(listOf<AgentMessage>()) }
    var input by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var showGmailDialog by remember { mutableStateOf(false) }
    var draftToken by remember { mutableStateOf(GmailBridge.bearerToken) }

    val termuxReady by remember { mutableStateOf(TermuxExecutor.isInstalled(context)) }
    val shizukuReady by remember { mutableStateOf(ShizukuExecutor.isInstalled(context)) }
    val gmailConfigured by remember { mutableStateOf(GmailBridge.isConfigured()) }

    fun addMessage(text: String, isError: Boolean = false) {
        messages = messages + listOf(AgentMessage(System.nanoTime(), Role.ASSISTANT, text, isError))
    }

    fun sendUser(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || isSending) return
        messages = messages + listOf(AgentMessage(System.nanoTime(), Role.USER, clean))
        input = ""
        isSending = true
        scope.launch {
            try {
                val result = ToolRouter.route(clean, context)
                messages = messages + listOf(AgentMessage(
                    System.nanoTime(), Role.TOOL, renderResult(result),
                    isError = !result.success
                ))
            } catch (e: Exception) {
                messages = messages + listOf(AgentMessage(System.nanoTime(), Role.TOOL,
                    "\u2757 Error ejecutando: ${e.message ?: e::class.simpleName}", true))
            } finally {
                isSending = false
            }
        }
    }

    SuperAgentTheme {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge) },
                    actions = {
                        IconButton(onClick = { showGmailDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.btn_guardar)
                            )
                        }
                    }
                )
            }
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BackendChip(stringResource(R.string.status_termux), termuxReady) { }
                    BackendChip(stringResource(R.string.status_shizuku), shizukuReady) { }
                    BackendChip(stringResource(R.string.status_gmail), gmailConfigured) {
                        showGmailDialog = true
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickChip(stringResource(R.string.chip_crear_archivo)) {
                        input = "crear archivo /sdcard/ShizukuTermux_agente.txt Hola desde ShizukuTermux Agent"
                        sendUser(input)
                    }
                    QuickChip(stringResource(R.string.chip_leer_archivo)) {
                        input = "leer archivo /sdcard/ShizukuTermux_agente.txt"
                        sendUser(input)
                    }
                    QuickChip(stringResource(R.string.chip_listar_archivos)) {
                        input = "listar archivos /sdcard"
                        sendUser(input)
                    }
                    QuickChip(stringResource(R.string.chip_ver_gmail)) {
                        input = "ver mi gmail"
                        sendUser(input)
                    }
                    QuickChip(stringResource(R.string.chip_shell)) {
                        input = "sh whoami"
                        sendUser(input)
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (messages.isEmpty() && !isSending) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("ShizukuTermux Agent", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Ejecuta acciones reales con Termux, Shizuku y Gmail. Sin datos simulados ni mocks.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items = messages, key = { it.id }) { msg ->
                            AgentBubble(msg)
                        }
                        if (isSending) {
                            item(key = "typing") { TypingBubble() }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.hint_comando)) },
                        shape = RoundedCornerShape(20.dp),
                        maxLines = 3,
                        enabled = !isSending,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendUser(input) })
                    )
                    Spacer(Modifier.width(6.dp))
                    FilledIconButton(
                        onClick = { sendUser(input) },
                        enabled = input.isNotBlank() && !isSending,
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.Send, contentDescription = stringResource(android.R.string.send))
                    }
                }
            }
        }

        if (showGmailDialog) {
            GmailTokenDialog(
                token = draftToken,
                onSave = { token ->
                    draftToken = token
                    GmailBridge.bearerToken = token
                    showGmailDialog = false
                },
                onDismiss = { showGmailDialog = false }
            )
        }
    }
}

private fun renderResult(result: ToolResult): String {
    val sb = StringBuilder()
    if (!result.success) {
        sb.append("\u2757 ")
        sb.append(result.error ?: "fallo desconocido")
        if (result.exitCode != null) sb.append(" (exitCode=${result.exitCode})")
        sb.append("\n")
    } else {
        sb.append("\u2705 OK")
        if (result.exitCode != null) sb.append(" (exitCode=${result.exitCode})")
        sb.append("\n")
    }
    if (result.output.isNotBlank()) {
        sb.append("\n").append(result.output)
    }
    result.postCheck?.let { pc ->
        if (pc.checked) {
            sb.append("\n\n\uD83D\uDD0E Post-check: ")
            sb.append(if (pc.exists) "existe (${pc.sizeBytes ?: 0} bytes)"
                else "no existe")
            if (pc.detail.isNotBlank()) sb.append(" - ").append(pc.detail)
        }
    }
    return sb.toString()
}

@Composable
private fun BackendChip(label: String, ok: Boolean, onClick: () -> Unit) {
    val color = if (ok) Color(0xFF34D399.toInt()) else Color(0xFFF87171.toInt())
    val stateText = if (ok) "configurado" else "no configurado"
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(6.dp))
            Text("$label \u00b7 $stateText", color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun QuickChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AgentBubble(msg: AgentMessage) {
    val isUser = msg.role == Role.USER
    val isTool = msg.role == Role.TOOL
    val bg = when {
        isUser -> MaterialTheme.colorScheme.primary
        msg.isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
        isTool -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        isUser -> MaterialTheme.colorScheme.onPrimary
        msg.isError -> MaterialTheme.colorScheme.error
        isTool -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            val avatarBrush = if (isTool) {
                SolidColor(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f))
            } else {
                Brush.linearGradient(listOf(Color(0xFF8B5CF6.toInt()), Color(0xFF22D3EE.toInt())))
            }
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(avatarBrush),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isTool) "\u26A1" else "\u2726",
                    color = if (isTool) MaterialTheme.colorScheme.secondary else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(8.dp))
        }

        Surface(
            color = bg,
            shape = RoundedCornerShape(
                topStart = 18.dp, topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (isTool && msg.toolResult != null) {
                    ToolBubble(msg.toolResult!!)
                } else {
                    Text(text = msg.text, color = fg, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
private fun ToolBubble(result: ToolResult) {
    val clipboard = LocalClipboardManager.current
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (result.success) {
                Icon(Icons.Default.Check, contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("OK (${result.backend})", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary)
            } else {
                Icon(Icons.Default.Warning, contentDescription = null,
                    tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Error", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
            }
            if (result.exitCode != null) {
                Spacer(Modifier.width(8.dp))
                Text("exitCode=${result.exitCode}", fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (result.output.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = result.output,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 17.sp
            )
        }
        result.postCheck?.let { pc ->
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pcColor = if (pc.exists) Color(0xFF34D399.toInt()) else Color(0xFFF87171.toInt())
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(pcColor))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (pc.exists) "existe" else "no existe",
                    color = pcColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold
                )
                if (pc.sizeBytes != null) {
                    Spacer(Modifier.width(6.dp))
                    Text("${pc.sizeBytes} bytes", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { clipboard.setText(AnnotatedString(result.output)) }) {
                    Text("Copiar resultado", fontSize = 10.sp)
                }
            }
        }
        if (result.error != null) {
            Spacer(Modifier.height(4.dp))
            Text(result.error, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun TypingBubble() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(18.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TypingDot(0)
                Spacer(Modifier.width(5.dp))
                TypingDot(200)
                Spacer(Modifier.width(5.dp))
                TypingDot(400)
            }
        }
    }
}

@Composable
private fun TypingDot(delayMillis: Int) {
    val transition = rememberInfiniteTransition(label = "dot")
    val alpha by transition.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, delayMillis = delayMillis),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )
    Box(
        modifier = Modifier.size(8.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
    )
}

@Composable
private fun GmailTokenDialog(
    token: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf(token) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configurar Gmail") },
        text = {
            Column(modifier = androidx.compose.foundation.layout.Modifier.verticalScroll(rememberScrollState()).width(260.dp)) {
                Text(
                    "IngresÃ¡ tu OAuth Bearer Token de Gmail para leer tu bandeja de entrada mediante la REST API real.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.hint_token)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                if (!GmailBridge.isConfigured() && draft.isBlank()) {
                    Text(
                        "No hay token de Gmail configurado. AbriÃ© Ajustes e ingresa tu OAuth Bearer Token.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { if (draft.isNotBlank()) onSave(draft) }) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
