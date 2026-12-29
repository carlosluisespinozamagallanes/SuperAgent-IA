package com.example.superagent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.ai.client.generativeai.type.FunctionCallPart
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var systemManager: SystemManager
    private lateinit var aiManager: AIManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        systemManager = SystemManager(this)
        aiManager = AIManager("TU_API_KEY_AQUI")

        setContent {
            var input by remember { mutableStateOf("") }
            val messages = remember { mutableStateListOf<Pair<String, String>>() }
            val scope = rememberCoroutineScope()

            // Estado para confirmación
            var showDialog by remember { mutableStateOf(false) }
            var pendingCall by remember { mutableStateOf<FunctionCallPart?>(null) }

            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Text("SuperAgent IA", style = MaterialTheme.typography.headlineMedium)

                LazyColumn(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                    items(messages) { msg ->
                        Text("${msg.first}: ${msg.second}", modifier = Modifier.padding(4.dp))
                    }
                }

                Row {
                    TextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        val userText = input
                        messages.add("Tú" to userText)
                        input = ""
                        scope.launch {
                            val response = aiManager.ask(userText)
                            val call = response.functionCall
                            if (call != null) {
                                pendingCall = call
                                showDialog = true
                            } else {
                                messages.add("IA" to (response.text ?: "No tengo nada que decir."))
                            }
                        }
                    }) { Text("Enviar") }
                }

                if (showDialog && pendingCall != null) {
                    AlertDialog(
                        onDismissRequest = { showDialog = false },
                        title = { Text("¿Permitir acción?") },
                        text = { Text("La IA quiere ejecutar: ${pendingCall!!.name} con argumentos: ${pendingCall!!.args}") },
                        confirmButton = {
                            Button(onClick = {
                                executeCall(pendingCall!!)
                                showDialog = false
                                messages.add("IA" to "Acción ${pendingCall!!.name} ejecutada.")
                            }) { Text("Aceptar") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDialog = false }) { Text("Cancelar") }
                        }
                    )
                }
            }
        }
    }

    private fun executeCall(call: FunctionCallPart) {
        when (call.name) {
            "setVolume" -> systemManager.setVolume(call.args["level"]?.toIntOrNull() ?: 50)
            "gitClone" -> systemManager.gitClone(
                call.args["repoUrl"] ?: "",
                call.args["dest"] ?: "repo"
            )
            "installApp" -> systemManager.installApp(call.args["apkPath"] ?: "")
        }
    }
}
