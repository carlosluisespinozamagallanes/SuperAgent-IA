package com.example.superagent

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.ai.client.generativeai.type.FunctionCall
import com.google.ai.client.generativeai.type.FunctionCallPart
import rikka.shizuku.Shizuku
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import org.json.JSONObject

private const val MAX_CHAIN_STEPS = 8
private const val MAX_TASK_STEPS = 25
private const val TASK_PREFIX =
    "[MODO TAREA] Completa esta tarea de principio a fin de forma autónoma, paso a paso, usando las herramientas necesarias y verificando cada resultado. No te detengas hasta terminarla. Tarea: "

enum class MessageRole { USER, ASSISTANT, TOOL }

data class ChatMessage(
    val id: Long,
    val role: MessageRole,
    val text: String,
    val isError: Boolean = false
)

data class TextBlock(
    val content: String,
    val isCode: Boolean,
    val language: String = ""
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
    var modelName by remember { mutableStateOf(prefs.getModel()) }
    var gmailEmail by remember { mutableStateOf(prefs.getGmailEmail()) }
    var gmailPassword by remember { mutableStateOf(prefs.getGmailPassword()) }

    if (apiKey.isBlank()) {
        ApiKeyScreen(onSave = { key, model ->
            prefs.setApiKey(key)
            prefs.setModel(model)
            modelName = model
            apiKey = key
        })
    } else {
        ChatScreen(
            apiKey = apiKey,
            modelName = modelName,
            gmailEmail = gmailEmail,
            gmailPassword = gmailPassword,
            chatStore = chatStore,
            systemManager = systemManager,
            onSaveSettings = { key, model, gmail, gmailPass ->
                prefs.setApiKey(key)
                prefs.setModel(model)
                prefs.setGmailEmail(gmail)
                prefs.setGmailPassword(gmailPass)
                modelName = model
                apiKey = key
                gmailEmail = gmail
                gmailPassword = gmailPass
            }
        )
    }
}

@Composable
fun ApiKeyScreen(onSave: (String, String) -> Unit) {
    var key by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(ApiKeyStore.DEFAULT_MODEL) }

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
            Spacer(Modifier.height(24.dp))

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
                        label = { Text("API Key") },
                        placeholder = { Text("AIza…") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Modelo") },
                        placeholder = { Text(ApiKeyStore.DEFAULT_MODEL) },
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            if (key.isNotBlank()) {
                                onSave(key.trim(), model.trim().ifBlank { ApiKeyStore.DEFAULT_MODEL })
                            }
                        },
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

            Spacer(Modifier.height(18.dp))

            FeatureRow("⚡", "Controla tu Android", "Volumen, brillo, apps y comandos con Shizuku")
            FeatureRow("💻", "Termux integrado", "Descarga archivos, clona repos e instala APKs")
            FeatureRow("🛡️", "Tú tienes el control", "Apruebas cada acción antes de que se ejecute")

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "Shizuku + Termux + Gemini",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
fun FeatureRow(icon: String, title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(icon, fontSize = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}

@Composable
fun ChatScreen(
    apiKey: String,
    modelName: String,
    gmailEmail: String,
    gmailPassword: String,
    chatStore: ChatStore,
    systemManager: SystemManager,
    pendingActionsStore: PendingActionsStore,
    onSaveSettings: (String, String, String, String) -> Unit
) {
    val context = LocalContext.current

    val memory = UserProfileStore(context)
    val pendingActionsStore = PendingActionsStore(context)
    val aiManager = remember(apiKey, modelName, systemManager, memory) { AIManager(apiKey, modelName, systemManager, memory) }
    val messages = remember { mutableStateListOf<ChatMessage>().apply { addAll(chatStore.load()) } }
    var input by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var pendingCall by remember { mutableStateOf<FunctionCallPart?>(null) }
    var showConfirm by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var statusTick by remember { mutableStateOf(0) }
    var chainLog by remember { mutableStateOf("") }
    var lastUserRequest by remember { mutableStateOf("") }
    var chainSteps by remember { mutableStateOf(0) }
    var taskMode by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val callMutex = remember { Mutex() }

    // Drenar cola de acciones offline al iniciar la app
    LaunchedEffect(Unit) {
        scope.launch {
            delay(3000) // Esperar a que Shizuku esté listo
            val actions = pendingActionsStore.loadAll()
            for (action in actions) {
                val backoffMs = (2L shl action.retries) * 1000L
                val pendingMs = backoffMs - (System.currentTimeMillis() - action.createdAt)
                if (pendingMs > 0) delay(pendingMs.coerceAtLeast(0L))
                try {
                    val call = reconstructFunctionCall(action)
                    if (call != null) {
                        executeAndVerify(call, systemManager)
                        pendingActionsStore.remove(action.id)
                    }
                } catch (e: Exception) {
                    pendingActionsStore.incrementRetries(action.id)
                    if (action.retries + 1 >= 5) {
                        pendingActionsStore.remove(action.id)
                    }
                }
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val text = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!text.isNullOrBlank()) input = text
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Habla con SuperAgent…")
                }
                speechLauncher.launch(intent)
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "No hay reconocimiento de voz disponible",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {
            Toast.makeText(context, "Permiso de micrófono denegado", Toast.LENGTH_SHORT).show()
        }
    }

    val shizukuReady = remember(statusTick) { systemManager.isShizukuReady() }
    val termuxReady = remember(statusTick) { systemManager.isTermuxInstalled() }

    DisposableEffect(Unit) {
        val listener = Shizuku.OnRequestPermissionResultListener { _, _ ->
            statusTick++
        }
        Shizuku.addRequestPermissionResultListener(listener)
        onDispose {
            Shizuku.removeRequestPermissionResultListener(listener)
        }
    }

    val suggestions = remember {
        listOf(
            "¿Cómo está mi dispositivo?",
            "Sube el volumen al 80%",
            "Busca en internet las noticias de tecnología de hoy",
            "Analiza el perfil de GitHub de torvalds",
            "Lista mis apps instaladas",
            "Toma una captura de pantalla",
            "Revisa mis últimos correos de Gmail",
            "Busca repos de Android Compose en GitHub",
            "Abre YouTube"
        )
    }

    suspend fun consumeStream(prompt: String) {
        var assistantIndex = -1
        val builder = StringBuilder()
        var gotCall = false
        try {
            aiManager.stream(prompt).collect { chunk ->
                val call = chunk.functionCall
                if (call != null) {
                    gotCall = true
                    if (pendingCall == null) {
                        pendingCall = call
                        showConfirm = true
                    }
                    // Si ya hay pendingCall (espera de confirmación), no se sobrescribe
                }
                val piece = chunk.text
                if (!piece.isNullOrEmpty()) {
                    builder.append(piece)
                    if (assistantIndex < 0) {
                        messages.add(
                            ChatMessage(
                                System.nanoTime(),
                                MessageRole.ASSISTANT,
                                builder.toString()
                            )
                        )
                        assistantIndex = messages.lastIndex
                    } else {
                        messages[assistantIndex] = messages[assistantIndex].copy(text = builder.toString())
                    }
                }
            }
            if (builder.isEmpty() && !gotCall) {
                messages.add(
                    ChatMessage(
                        System.nanoTime(),
                        MessageRole.ASSISTANT,
                        "No obtuve respuesta del modelo."
                    )
                )
            }
        } catch (e: Exception) {
            if (assistantIndex >= 0) {
                messages[assistantIndex] = messages[assistantIndex].copy(
                    text = builder.toString() + "\n\n⚠️ Error: ${e.message ?: "fallo desconocido"}",
                    isError = true
                )
            } else {
                messages.add(
                    ChatMessage(
                        System.nanoTime(),
                        MessageRole.ASSISTANT,
                        "⚠️ Error: ${e.message ?: "fallo desconocido"}",
                        isError = true
                    )
                )
            }
            aiManager.resetChat()
        }
    }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || isSending) return
        if (pendingCall != null) {
            Toast.makeText(
                context,
                "Hay una acción pendiente de confirmación. Apruébala o cáncelala antes de enviar un nuevo mensaje.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        messages.add(ChatMessage(System.nanoTime(), MessageRole.USER, clean))
        input = ""
        lastUserRequest = clean
        chainLog = ""
        chainSteps = 0
        pendingCall = null
        showConfirm = false
        isSending = true
        scope.launch {
            try {
                consumeStream(if (taskMode) "$TASK_PREFIX$clean" else clean)
            } finally {
                isSending = false
            }
        }
    }

    LaunchedEffect(messages.size, isSending) {
        val total = messages.size + if (isSending) 1 else 0
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    LaunchedEffect(messages.size, isSending) {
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
                        "$modelName · Shizuku + Termux",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 11.sp
                    )
                }
                IconButton(onClick = {
                    messages.clear()
                    chatStore.clear()
                    aiManager.resetChat()
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Nueva conversación", tint = Color.White)
                }
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Default.Settings, contentDescription = "Ajustes", tint = Color.White)
                }
            }
        }

        // Indicadores de estado
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusPill("Shizuku ${if (shizukuReady) "activo" else "inactivo"}", shizukuReady) {
                if (!shizukuReady) systemManager.requestShizukuPermission(1001)
                statusTick++
            }
            StatusPill("Termux ${if (termuxReady) "listo" else "no instalado"}", termuxReady) {
                statusTick++
            }
        }

        if (messages.isEmpty() && !isSending) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("¿Qué hacemos hoy?", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "26 herramientas · Shizuku · Termux · Web · GitHub · Gmail · Sistema",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Dime una tarea y yo uso las herramientas para cumplirla paso a paso.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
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

        // Modo tarea autónoma
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { if (!isSending) taskMode = !taskMode },
                shape = RoundedCornerShape(50),
                color = if (taskMode) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                border = BorderStroke(
                    1.dp,
                    if (taskMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                )
            ) {
                Text(
                    if (taskMode) "⚡ Modo tarea activo · hasta $MAX_TASK_STEPS pasos"
                    else "⚡ Modo tarea autónoma",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (taskMode) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                enabled = !isSending,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        enabled = !isSending
                    ) {
                        Text("🎤", fontSize = 18.sp)
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send(input) })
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
                val callToExecute = call
                scope.launch {
                    callMutex.lock()
                    try {
                        isSending = true
                        try {
                            val result = executeCallWithRefinement(callToExecute, systemManager, aiManager, lastUserRequest, chainLog, attempt = 1)
                            messages.add(
                                ChatMessage(
                                    System.nanoTime(),
                                    MessageRole.TOOL,
                                    "⚡ ${toolLabel(callToExecute.name)} → $result"
                                )
                            )
                            chainSteps++
                            chainLog += "Paso $chainSteps: ${callToExecute.name}(${callToExecute.args}) → $result\n"
                            aiManager.resetChat()
                            val stepLimit = if (taskMode) MAX_TASK_STEPS else MAX_CHAIN_STEPS
                            if (chainSteps >= stepLimit) {
                                messages.add(
                                    ChatMessage(
                                        System.nanoTime(),
                                        MessageRole.ASSISTANT,
                                        "Alcancé el límite de $stepLimit acciones seguidas en una sola tarea. " +
                                            "Dime cómo continúo o pídeme lo siguiente."
                                    )
                                )
                            } else {
                                // La IA recibe los resultados y decide si encadena otra herramienta o responde
                                val taskReminder = if (taskMode) {
                                    "Estás en MODO TAREA AUTÓNOMA: sigue encadenando todas las herramientas " +
                                        "necesarias hasta completar la tarea por completo. "
                                } else {
                                    ""
                                }
                                val followUp = "Solicitud original del usuario: $lastUserRequest\n" +
                                    "Acciones ya ejecutadas y sus resultados reales:\n${chainLog}\n" +
                                    taskReminder +
                                    "Si necesitas otra herramienta para completar la tarea, invócala ahora. " +
                                    "Si ya terminaste, responde en español resumiendo brevemente lo hecho y el resultado."
                                consumeStream(followUp)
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
                    } finally {
                        callMutex.unlock()
                    }
                }
            },
            onDismiss = {
                showConfirm = false
                pendingCall = null
                chainLog = ""
                chainSteps = 0
                aiManager.resetChat()
                messages.add(
                    ChatMessage(
                        System.nanoTime(),
                        MessageRole.TOOL,
                        "Acción cancelada: ${toolLabel(call.name)}"
                    )
                )
            }
        )
    }

    if (showSettings) {
        SettingsDialog(
            apiKey = apiKey,
            modelName = modelName,
            gmailEmail = gmailEmail,
            gmailPassword = gmailPassword,
            onSave = { key, model, gmail, gmailPass ->
                onSaveSettings(key, model, gmail, gmailPass)
                showSettings = false
            },
            onClearChat = {
                messages.clear()
                chatStore.clear()
                aiManager.resetChat()
            },
            onDismiss = {
                showSettings = false
                statusTick++
            }
        )
    }
}

@Composable
fun StatusPill(label: String, ok: Boolean, onClick: () -> Unit) {
    val color = if (ok) Color(0xFF34D399) else Color(0xFFF87171)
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
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(6.dp))
            Text(label, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun MessageBubble(msg: ChatMessage) {
    val isUser = msg.role == MessageRole.USER
    val isTool = msg.role == MessageRole.TOOL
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            val avatarBrush = if (isTool) {
                SolidColor(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f))
            } else {
                Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFF22D3EE)))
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
                    if (isTool) "⚡" else "✦",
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
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (isTool) {
                    ToolBubble(msg.text)
                } else if (msg.role == MessageRole.ASSISTANT && !msg.isError) {
                    RichText(msg.text, fg)
                    if (msg.text.length > 24) {
                        Spacer(Modifier.height(6.dp))
                        CopyTextButton(msg.text)
                    }
                } else {
                    Text(
                        text = msg.text,
                        color = fg,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ToolBubble(text: String) {
    val clipboard = LocalClipboardManager.current
    val idx = text.indexOf(" → ")
    val title = if (idx >= 0) text.substring(0, idx) else text
    val body = if (idx >= 0) text.substring(idx + 3) else ""
    Column {
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.secondary
        )
        if (body.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = body,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = FontFamily.Monospace,
                lineHeight = 17.sp
            )
            if (text.length > 30) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "⧉ Copiar resultado",
                    color = MaterialTheme.colorScheme.secondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { clipboard.setText(AnnotatedString(body)) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun CopyTextButton(text: String) {
    val clipboard = LocalClipboardManager.current
    Text(
        "⧉ Copiar",
        color = MaterialTheme.colorScheme.secondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable { clipboard.setText(AnnotatedString(text)) }
            .padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
fun RichText(text: String, fg: Color) {
    val blocks = remember(text) { parseTextBlocks(text) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            if (block.isCode) {
                CodeBlock(block)
            } else if (block.content.isNotBlank()) {
                Text(
                    text = parseInlineMarkdown(block.content),
                    color = fg,
                    fontSize = 15.sp,
                    lineHeight = 21.sp
                )
            }
        }
    }
}

@Composable
fun CodeBlock(block: TextBlock) {
    val clipboard = LocalClipboardManager.current
    Surface(
        color = Color(0xFF0B1220),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF334155)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF111827))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (block.language.isBlank()) "código" else block.language,
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "Copiar",
                    color = Color(0xFF22D3EE),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { clipboard.setText(AnnotatedString(block.content)) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Text(
                text = block.content,
                color = Color(0xFFE2E8F0),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            )
        }
    }
}

private fun parseInlineMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            if (text.startsWith("**", i)) {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append("**")
                    i += 2
                }
            } else if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF22D3EE),
                            background = Color(0xFF0B1220)
                        )
                    ) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append('`')
                    i++
                }
            } else {
                append(text[i])
                i++
            }
        }
    }
}

private fun parseTextBlocks(text: String): List<TextBlock> {
    val blocks = ArrayList<TextBlock>()
    val buffer = StringBuilder()
    var inCode = false
    var language = ""
    val lines = text.split("\n")
    for (line in lines) {
        if (line.trimStart().startsWith("```")) {
            if (!inCode) {
                if (buffer.isNotBlank()) {
                    blocks.add(TextBlock(buffer.toString().trim(), false))
                }
                buffer.setLength(0)
                inCode = true
                language = line.trim().removePrefix("```").trim()
            } else {
                blocks.add(TextBlock(buffer.toString().trimEnd('\n'), true, language))
                buffer.setLength(0)
                inCode = false
                language = ""
            }
        } else {
            buffer.append(line).append("\n")
        }
    }
    if (buffer.isNotBlank()) {
        blocks.add(TextBlock(buffer.toString().trimEnd('\n'), inCode, language))
    }
    if (blocks.isEmpty()) {
        blocks.add(TextBlock(text, false))
    }
    return blocks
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
                    "Se ejecutará con permisos de Shizuku/Termux. ¿Permitir esta acción?",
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
    modelName: String,
    gmailEmail: String,
    gmailPassword: String,
    onSave: (String, String, String, String) -> Unit,
    onClearChat: () -> Unit,
    onDismiss: () -> Unit
) {
    var draftKey by remember { mutableStateOf(apiKey) }
    var draftModel by remember { mutableStateOf(modelName) }
    var draftGmailEmail by remember { mutableStateOf(gmailEmail) }
    var draftGmailPass by remember { mutableStateOf(gmailPassword) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajustes") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("API Key de Gemini", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draftKey,
                    onValueChange = { draftKey = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = { Text("AIza…") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Spacer(Modifier.height(12.dp))
                Text("Modelo", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draftModel,
                    onValueChange = { draftModel = it },
                    singleLine = true,
                    placeholder = { Text(ApiKeyStore.DEFAULT_MODEL) }
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "gemini-3.5-flash-lite",
                        "gemini-3.5-flash",
                        "gemini-3.5-pro"
                    ).forEach { preset ->
                        Surface(
                            onClick = { draftModel = preset },
                            shape = RoundedCornerShape(50),
                            color = if (draftModel == preset) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                preset.removePrefix("gemini-"),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Gmail (opcional)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Para leer y enviar correos, escribe tu Gmail y una contraseña de aplicación " +
                        "(créala en myaccount.google.com/apppasswords; requiere verificación en 2 pasos).",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draftGmailEmail,
                    onValueChange = { draftGmailEmail = it },
                    singleLine = true,
                    placeholder = { Text("tucorreo@gmail.com") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = draftGmailPass,
                    onValueChange = { draftGmailPass = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = { Text("Contraseña de aplicación") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "22 herramientas disponibles: sistema, archivos, web, GitHub y Gmail.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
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
                if (draftKey.isNotBlank()) {
                    onSave(
                        draftKey.trim(),
                        draftModel.trim().ifBlank { ApiKeyStore.DEFAULT_MODEL },
                        draftGmailEmail.trim(),
                        draftGmailPass.replace(" ", "").trim()
                    )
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
    "openApp" -> "Abrir aplicación"
    "listInstalledApps" -> "Listar apps instaladas"
    "uninstallApp" -> "Desinstalar aplicación"
    "setWifi" -> "Cambiar WiFi"
    "takeScreenshot" -> "Tomar captura de pantalla"
    "runShellCommand" -> "Ejecutar comando del sistema"
    "runTermuxCommand" -> "Ejecutar comando en Termux"
    "gitClone" -> "Clonar repositorio"
    "downloadFile" -> "Descargar archivo"
    "installApp" -> "Instalar aplicación"
    "listDirectory" -> "Listar directorio"
    "readFile" -> "Leer archivo"
    "writeFile" -> "Escribir archivo"
    "webSearch" -> "Buscar en internet"
    "fetchUrl" -> "Leer página web"
    "githubProfile" -> "Consultar perfil de GitHub"
    "searchRepos" -> "Buscar repositorios en GitHub"
    "readGmail" -> "Leer correos de Gmail"
    "sendEmail" -> "Enviar correo con Gmail"
    "clipboardRead" -> "Leer portapapeles"
    "clipboardWrite" -> "Escribir portapapeles"
    "openUrl" -> "Abrir enlace"
    "shareText" -> "Compartir texto"
    "toggleFlashlight" -> "Encender/apagar linterna"
    "setAirplaneMode" -> "Activar/desactivar modo avión"
    "postNotification" -> "Mostrar notificación"
    else -> name
}

private suspend fun executeCall(call: FunctionCallPart, systemManager: SystemManager): String =
    withContext(Dispatchers.IO) {
        when (call.name) {
            "setVolume" -> systemManager.setVolume(call.args["level"]?.toIntOrNull() ?: 50)
            "setBrightness" -> systemManager.setBrightness(call.args["level"]?.toIntOrNull() ?: 50)
            "getDeviceStatus" -> systemManager.getDeviceStatus()
            "openApp" -> systemManager.openApp(call.args["packageName"].orEmpty())
            "listInstalledApps" -> systemManager.listApps()
            "uninstallApp" -> systemManager.uninstallApp(call.args["packageName"].orEmpty())
            "setWifi" -> systemManager.setWifi((call.args["enabled"]?.toIntOrNull() ?: 0) != 0)
            "takeScreenshot" -> systemManager.screenshot()
            "runShellCommand" -> systemManager.runShellCommand(call.args["command"].orEmpty())
            "runTermuxCommand" -> systemManager.runTermuxCommand(call.args["command"].orEmpty())
            "gitClone" -> systemManager.gitClone(
                call.args["repoUrl"].orEmpty(),
                call.args["dest"].orEmpty()
            )
            "downloadFile" -> systemManager.downloadFile(
                call.args["url"].orEmpty(),
                call.args["fileName"].orEmpty()
            )
            "installApp" -> systemManager.installApp(call.args["apkPath"].orEmpty())
            "listDirectory" -> systemManager.listDirectory(call.args["path"].orEmpty())
            "readFile" -> systemManager.readFile(call.args["path"].orEmpty())
            "writeFile" -> systemManager.writeFile(
                call.args["path"].orEmpty(),
                call.args["content"].orEmpty()
            )
            "webSearch" -> systemManager.webSearch(call.args["query"].orEmpty())
            "fetchUrl" -> systemManager.fetchUrl(call.args["url"].orEmpty())
            "githubProfile" -> systemManager.githubUser(call.args["username"].orEmpty())
            "searchRepos" -> systemManager.githubRepos(call.args["query"].orEmpty())
            "readGmail" -> systemManager.readGmail(
                call.args["count"]?.toIntOrNull() ?: 5,
                (call.args["unreadOnly"]?.toIntOrNull() ?: 0) != 0
            )
            "sendEmail" -> systemManager.sendEmail(
                call.args["to"].orEmpty(),
                call.args["subject"].orEmpty(),
                call.args["body"].orEmpty()
            )
            "clipboardRead" -> systemManager.clipboardRead()
            "clipboardWrite" -> systemManager.clipboardWrite(call.args["text"].orEmpty())
            "openUrl" -> systemManager.openUrl(call.args["url"].orEmpty())
            "shareText" -> systemManager.shareText(call.args["text"].orEmpty(), call.args["title"].orEmpty())
            "toggleFlashlight" -> systemManager.toggleFlashlight(call.args["enabled"]?.toString() == "true")
            "setAirplaneMode" -> systemManager.setAirplaneMode(call.args["enabled"]?.toString() == "true")
            "postNotification" -> systemManager.postNotification(call.args["title"]?.toString().orEmpty(), call.args["body"]?.toString().orEmpty())
            else -> "Herramienta desconocida: ${call.name}"
        }
    }

    private suspend fun executeAndVerify(call: FunctionCallPart, systemManager: SystemManager): String =
        withContext(Dispatchers.IO) {
            val result = executeCall(call, systemManager)
            val verification = when (call.name) {
                "setVolume" -> {
                    val target = call.args["level"]?.toIntOrNull() ?: 50
                    systemManager.verifyVolume(target)
                }
                "writeFile" -> {
                    val path = call.args["path"].orEmpty()
                    val content = call.args["content"].orEmpty()
                    systemManager.verifyFileWritten(path, content)
                }
                "setWifi" -> {
                    val enabled = (call.args["enabled"]?.toIntOrNull() ?: 0) != 0
                    systemManager.verifyWifi(enabled)
                }
                else -> "Verificación automática no disponible para ${call.name}."
            }
            "$result\n$verification"
        }

    private const val MAX_REFINEMENT_ATTEMPTS = 3

    /// Envuelve executeCall con auto-refinamiento. Si la herramienta falla,
    /// pide al modelo que se autocorrija (máx. 3 intentos, backoff exponencial)
    /// antes de propagar el error al caller.
    private suspend fun executeCallWithRefinement(
        call: FunctionCallPart,
        systemManager: SystemManager,
        aiManager: AIManager,
        lastUserRequest: String,
        chainLog: String,
        attempt: Int
    ): String {
        return try {
            executeAndVerify(call, systemManager)
        } catch (e: Exception) {
            if (attempt >= MAX_REFINEMENT_ATTEMPTS) {
                // Encolar para reintento offline antes de propagar el error
                try {
                    val argsJson = JSONObject(call.args).toString()
                    pendingActionsStore.add(
                        PendingActionsStore.PendingAction(
                            id = "${System.currentTimeMillis()}-${call.name}",
                            toolName = call.name,
                            argsJson = argsJson,
                            createdAt = System.currentTimeMillis(),
                            retries = 0
                        )
                    )
                } catch (_: Exception) {
                    // No bloquear si falla el encolado
                }
                throw e
            }
            val delayMillis = 1000L * (1 shl (attempt - 1))
            delay(delayMillis)

            aiManager.resetChat()
            val correctionPrompt = buildToolCorrectionPrompt(call, e, attempt, lastUserRequest, chainLog)
            val correctedCall = requestCorrectionCall(correctionPrompt, aiManager)

            if (correctedCall != null) {
                return executeCallWithRefinement(correctedCall, systemManager, aiManager, lastUserRequest, chainLog, attempt + 1)
            }
            throw e
        }
    }

    /// Pide al modelo una llamada de función corregida y la devuelve.
    private suspend fun requestCorrectionCall(prompt: String, aiManager: AIManager): FunctionCallPart? {
        var correctedCall: FunctionCallPart? = null
        aiManager.stream(prompt).collect { chunk ->
            val call = chunk.functionCall
            if (call != null) correctedCall = call
        }
        aiManager.resetChat()
        return correctedCall
    }

    private fun buildToolCorrectionPrompt(
        call: FunctionCallPart,
        error: Throwable,
        attempt: Int,
        lastUserRequest: String,
        chainLog: String
    ): String {
        return "═══ AUTOCORRECCIÓN DE HERRAMIENTA — intento $attempt de $MAX_REFINEMENT_ATTEMPTS ═══\n" +
            "\n" +
            "La herramienta que invocaste falló al ejecutarse:\n" +
            "• Herramienta: ${toolLabel(call.name)} (${call.name})\n" +
            "• Argumentos enviados: ${call.args}\n" +
            "• Error devuelto: ${error.message ?: "fallo desconocido"}\n" +
            "\n" +
            "Solicitud original del usuario: $lastUserRequest\n" +
            "\n" +
            "Acciones ya ejecutadas con éxito:\n${chainLog.ifBlank { "(ninguna)" }}\n" +
            "\n" +
            "INSTRUCCIONES:\n" +
            "1. Analiza por qué falló la herramienta.\n" +
            "2. Corrige los argumentos o elige una herramienta alternativa que pueda lograr lo mismo.\n" +
            "3. Invoca la herramienta corregida AHORA (una sola llamada de función).\n" +
            "4. No preguntes al usuario: resuélvelo automáticamente.\n" +
            "5. Si incluso corrigiendo es imposible, responde solo con texto explicando por qué, sin invocar herramientas.\n" +
            "\n" +
            "Responde en español invocando la función corregida, o explicando la imposibilidad."
    }

    /// Reconstruye un FunctionCallPart desde una acción pendiente guardada.
    private fun reconstructFunctionCall(action: PendingActionsStore.PendingAction): FunctionCallPart? {
        val args: Map<String, String> = try {
            val o = JSONObject(action.argsJson)
            val keys = o.keys()
            val map = mutableMapOf<String, String>()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = o.optString(k, "")
            }
            map
        } catch (e: Exception) {
            return null
        }
        return FunctionCallPart(FunctionCall(name = action.toolName, args = args))
    }
}
