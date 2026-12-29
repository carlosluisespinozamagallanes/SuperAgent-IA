package com.example.superagent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.ai.client.generativeai.type.FunctionCallPart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MessageRole { USER, ASSISTANT, TOOL }

data class ChatMessage(
    val id: Long,
    val role: MessageRole,
    val text: String,
    val isError: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = ApiKeyStore(this)
        val chatStore = ChatStore(this)
        val systemManager = SystemManager(this)

        setContent {
            SuperAgentTheme {
                SuperAgentApp(prefs, chatStore, systemManager)
            }
        }
    }
}

@Composable
fun SuperAgentApp(prefs: ApiKeyStore, chatStore: ChatStore, systemManager: SystemManager) {
    var apiKey by remember { mutableStateOf(prefs.getApiKey()) }

    if (apiKey.isBlank()) {
        ApiKeyScreen(onSave = { key ->
            prefs.setApiKey(key)
            apiKey = key
        })
    } else {
        ChatScreen(
            apiKey = apiKey,
            chatStore = chatStore,
            systemManager = systemManager,
            onChangeKey = { key ->
                prefs.setApiKey(key)
                apiKey = key
            }
        )
    }
}

@Composable
fun ApiKeyScreen(onSave: (String) -> Unit) {
    var key by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF120B2E), Color(0xFF070B14))))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFF22D3EE)))),
                contentAlignment = Alignment.Center
            ) {
                Text("✦", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(20.dp))
            Text("SuperAgent IA", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Tu agente autónomo para Android",
                color = Color(0xFF94A3B8),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Conecta tu API Key de Gemini", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Es gratis en aistudio.google.com. Se guarda solo en este dispositivo.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = key,
                        onValueChange = { key = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("AIza…") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { if (key.isNotBlank()) onSave(key.trim()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        enabled = key.isNotBlank(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Empezar", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "Shizuku + Termux + control del sistema",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
fun ChatScreen(
    apiKey: String,
    chatStore: ChatStore,
    systemManager: SystemManager,
    onChangeKey: (String) -> Unit
) {
    val aiManager = remember(apiKey) { AIManager(apiKey) }
    val messages = remember { mutableStateListOf<ChatMessage>().apply { addAll(chatStore.load()) } }
    var input by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var pendingCall by remember { mutableStateOf<FunctionCallPart?>(null) }
    var showConfirm by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val suggestions = remember {
        listOf(
            "Sube el volumen al 80%",
            "¿Cómo está mi dispositivo?",
            "Abre YouTube",
            "Clona un repo de GitHub"
        )
    }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || isSending) return
        messages.add(ChatMessage(System.nanoTime(), MessageRole.USER, clean))
        input = ""
        isSending = true
        scope.launch {
            try {
                val response = aiManager.ask(clean)
                val call = response.functionCall
                if (call != null) {
                    pendingCall = call
                    showConfirm = true
                } else {
                    messages.add(
                        ChatMessage(
                            System.nanoTime(),
                            MessageRole.ASSISTANT,
                            response.text ?: "No obtuve respuesta del modelo."
                        )
                    )
                }
            } catch (e: Exception) {
                messages.add(
                    ChatMessage(
                        System.nanoTime(),
                        MessageRole.ASSISTANT,
                        "⚠️ Error: ${e.message ?: "fallo desconocido"}",
                        isError = true
                    )
                )
            } finally {
                isSending = false
            }
        }
    }

    LaunchedEffect(messages.size, isSending) {
        val total = messages.size + if (isSending) 1 else 0
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    LaunchedEffect(messages.size) {
        if (!isSending) chatStore.save(messages)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Header con gradiente
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(Color(0xFF4C1D95), Color(0xFF0E7490))))
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✦", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("SuperAgent IA", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        "Gemini 3.5 Flash Lite · Shizuku + Termux",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 11.sp
                    )
                }
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Default.Settings, contentDescription = "Ajustes", tint = Color.White)
                }
            }
        }

        if (messages.isEmpty() && !isSending) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("¿Qué hacemos hoy?", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Dime una tarea y yo uso Shizuku o Termux para cumplirla.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                suggestions.forEach { suggestion ->
                    Surface(
                        onClick = { send(suggestion) },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            suggestion,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    MessageBubble(msg)
                }
                if (isSending) {
                    item(key = -1L) { TypingBubble() }
                }
            }
        }

        // Barra de entrada
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Pide algo a tu agente…") },
                shape = RoundedCornerShape(24.dp),
                maxLines = 4,
                enabled = !isSending
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { send(input) },
                enabled = input.isNotBlank() && !isSending,
                modifier = Modifier.size(52.dp),
                shape = CircleShape
            ) {
                Icon(Icons.Default.Send, contentDescription = "Enviar")
            }
        }
    }

    if (showConfirm && pendingCall != null) {
        val call = pendingCall!!
        ConfirmToolDialog(
            call = call,
            onConfirm = {
                showConfirm = false
                pendingCall = null
                scope.launch {
                    val result = executeCall(call, systemManager)
                    aiManager.resetChat()
                    messages.add(
                        ChatMessage(
                            System.nanoTime(),
                            MessageRole.TOOL,
                            "⚡ ${toolLabel(call.name)} → $result"
                        )
                    )
                }
            },
            onDismiss = {
                showConfirm = false
                aiManager.resetChat()
                messages.add(
                    ChatMessage(
                        System.nanoTime(),
                        MessageRole.TOOL,
                        "Acción cancelada: ${toolLabel(pendingCall?.name ?: "")}"
                    )
                )
                pendingCall = null
            }
        )
    }

    if (showSettings) {
        SettingsDialog(
            apiKey = apiKey,
            onChangeKey = onChangeKey,
            onClearChat = {
                messages.clear()
                chatStore.clear()
                aiManager.resetChat()
            },
            onDismiss = { showSettings = false }
        )
    }
}

@Composable
fun MessageBubble(msg: ChatMessage) {
    val isUser = msg.role == MessageRole.USER
    val bg = when {
        isUser -> MaterialTheme.colorScheme.primary
        msg.isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
        msg.role == MessageRole.TOOL -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        isUser -> MaterialTheme.colorScheme.onPrimary
        msg.isError -> MaterialTheme.colorScheme.error
        msg.role == MessageRole.TOOL -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = bg,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Text(
                text = msg.text,
                color = fg,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                fontSize = 15.sp
            )
        }
    }
}

@Composable
fun TypingBubble() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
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
fun TypingDot(delayMillis: Int) {
    val transition = rememberInfiniteTransition(label = "dot")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, delayMillis = delayMillis),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
    )
}

@Composable
fun ConfirmToolDialog(call: FunctionCallPart, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        title = { Text("Confirmar acción") },
        text = {
            Column {
                Text("La IA quiere ejecutar:", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(toolLabel(call.name), color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                if (call.args.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    call.args.forEach { (key, value) ->
                        Text("• $key: $value", fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "¿Permitir esta acción?",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text("Permitir") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun SettingsDialog(
    apiKey: String,
    onChangeKey: (String) -> Unit,
    onClearChat: () -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf(apiKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajustes") },
        text = {
            Column {
                Text("API Key de Gemini", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = { Text("AIza…") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = {
                    onClearChat()
                    onDismiss()
                }) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Borrar conversación")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (draft.isNotBlank()) {
                    onChangeKey(draft.trim())
                    onDismiss()
                }
            }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

private fun toolLabel(name: String): String = when (name) {
    "setVolume" -> "Ajustar volumen"
    "setBrightness" -> "Ajustar brillo"
    "getDeviceStatus" -> "Consultar estado del dispositivo"
    "gitClone" -> "Clonar repositorio"
    "downloadFile" -> "Descargar archivo"
    "installApp" -> "Instalar aplicación"
    "runShellCommand" -> "Ejecutar comando del sistema"
    "runTermuxCommand" -> "Ejecutar comando en Termux"
    "openApp" -> "Abrir aplicación"
    else -> name
}

private suspend fun executeCall(call: FunctionCallPart, systemManager: SystemManager): String =
    withContext(Dispatchers.IO) {
        when (call.name) {
            "setVolume" -> systemManager.setVolume(call.args["level"]?.toIntOrNull() ?: 50)
            "setBrightness" -> systemManager.setBrightness(call.args["level"]?.toIntOrNull() ?: 50)
            "getDeviceStatus" -> systemManager.getDeviceStatus()
            "gitClone" -> systemManager.gitClone(
                call.args["repoUrl"].orEmpty(),
                call.args["dest"].orEmpty()
            )
            "downloadFile" -> systemManager.downloadFile(
                call.args["url"].orEmpty(),
                call.args["fileName"].orEmpty()
            )
            "installApp" -> systemManager.installApp(call.args["apkPath"].orEmpty())
            "runShellCommand" -> systemManager.runShellCommand(call.args["command"].orEmpty())
            "runTermuxCommand" -> systemManager.runTermuxCommand(call.args["command"].orEmpty())
            "openApp" -> systemManager.openApp(call.args["packageName"].orEmpty())
            else -> "Herramienta desconocida: ${call.name}"
        }
    }
