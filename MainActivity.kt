
package com.jarvis.advanced

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("hi", "IN")
            }
        }
        setContent {
            JarvisScreen(onSpeak = {
                tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
            })
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun JarvisScreen(onSpeak: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var apiKey by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var answer by remember {
        mutableStateOf("नमस्ते! मैं Jarvis हूँ। अपनी Gemini API key डालकर बातचीत शुरू करें।")
    }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    val speechLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                prompt = result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                    .orEmpty()
            }
        }

    MaterialTheme {
        Column(
            Modifier.fillMaxSize().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("JARVIS", style = MaterialTheme.typography.headlineLarge)
            Text("Advanced AI Voice Assistant")

            OutlinedTextField(
                apiKey,
                { apiKey = it },
                label = { Text("Gemini API Key (अपने फोन में ही रखें)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Text(status, color = MaterialTheme.colorScheme.primary)

            Surface(
                Modifier.weight(1f).fillMaxWidth(),
                tonalElevation = 2.dp
            ) {
                LazyColumn(Modifier.padding(12.dp)) {
                    item { Text(answer) }
                }
            }

            OutlinedTextField(
                prompt,
                { prompt = it },
                label = { Text("अपना सवाल लिखें या mic दबाएँ") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val intent = Intent(
                        RecognizerIntent.ACTION_RECOGNIZE_SPEECH
                    ).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                        )
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE,
                            "hi-IN"
                        )
                    }

                    try {
                        speechLauncher.launch(intent)
                    } catch (_: Exception) {
                        status = "इस फोन में voice recognition उपलब्ध नहीं है।"
                    }
                }) {
                    Text("🎙 बोलें")
                }

                Button(
                    enabled = !busy &&
                        apiKey.isNotBlank() &&
                        prompt.isNotBlank(),
                    onClick = {
                        busy = true
                        status = "सोच रहा हूँ..."

                        scope.launch {
                            try {
                                answer = askGemini(
                                    apiKey.trim(),
                                    prompt.trim()
                                )
                                onSpeak(answer)
                                status = "तैयार"
                            } catch (e: Exception) {
                                status =
                                    "Error: ${e.message ?: "Request failed"}"
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) {
                    Text(if (busy) "..." else "पूछें")
                }
            }

            Text(
                "नोट: यह शुरुआती build है। फोन के संवेदनशील कामों के लिए अलग permission और confirmation जोड़ी जाएगी।",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

suspend fun askGemini(
    key: String,
    question: String
): String = withContext(Dispatchers.IO) {

    val url = URL(
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$key"
    )

    val connection =
        (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 30000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }

    try {
        val body = JSONObject()
            .put(
                "contents",
                org.json.JSONArray().put(
                    JSONObject().put(
                        "parts",
                        org.json.JSONArray().put(
                            JSONObject().put("text", question)
                        )
                    )
                )
            ).toString()

        connection.outputStream.use {
            it.write(body.toByteArray(Charsets.UTF_8))
        }

        val responseCode = connection.responseCode
        val stream =
            if (responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

        val response = stream.bufferedReader().use { it.readText() }

        if (responseCode !in 200..299) {
            throw Exception("Gemini API: $response")
        }

        JSONObject(response)
            .getJSONArray("candidates")
            .getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")

    } finally {
        connection.disconnect()
    }
}
