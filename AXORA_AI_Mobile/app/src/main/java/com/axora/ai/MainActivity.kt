package com.axora.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private val Ink = Color(0xFF101114)
private val Panel = Color(0xFF1B1C20)
private val Soft = Color(0xFF292B31)
private val Accent = Color(0xFFB9C7B5)
private val MainText = Color(0xFFF1F1F1)
private val Muted = Color(0xFF9A9DA5)

data class ChatLine(val fromUser: Boolean, val text: String)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) tts?.language = Locale.FRENCH
        }
        setContent { AxoraScreen { text ->
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "axora_reply")
        } }
    }
    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AxoraScreen(onSpeak: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val model = remember { AxoraModel(context.applicationContext) }
    var input by remember { mutableStateOf("") }
    var lines by remember { mutableStateOf(listOf(ChatLine(false,
        "Salut ! Je suis AXORA. Charge un modèle local dans les paramètres pour commencer."))) }
    var status by remember { mutableStateOf("IA locale non configurée") }
    var busy by remember { mutableStateOf(false) }
    var speakReplies by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }
    val modelFile = remember { File(context.filesDir, "axora-model.litertlm") }

    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            status = "Importation du modèle…"
            try {
                context.contentResolver.openInputStream(uri).use { stream ->
                    requireNotNull(stream) { "Impossible de lire le fichier sélectionné." }
                    modelFile.outputStream().use { output -> stream.copyTo(output) }
                }
                status = "Chargement du modèle sur le téléphone…"
                model.load(modelFile)
                status = "AXORA est prêt • Fonctionnement local"
                lines = lines + ChatLine(false, "Modèle chargé. Tu peux discuter avec moi hors ligne.")
            } catch (t: Throwable) {
                modelFile.delete()
                status = "Échec du chargement"
                lines = lines + ChatLine(false, "Impossible de charger ce modèle : ${t.message ?: "erreur inconnue"}")
            } finally { busy = false }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) input = spoken
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Parle à AXORA")
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            try { speechLauncher.launch(intent) } catch (_: Exception) { status = "Reconnaissance vocale indisponible" }
        } else status = "Autorisation du microphone refusée"
    }

    fun startListening() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            try { speechLauncher.launch(intent) } catch (_: Exception) { status = "Micro indisponible" }
        } else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun send() {
        val prompt = input.trim()
        if (prompt.isEmpty() || busy) return
        if (!model.isLoaded()) {
            lines = lines + ChatLine(true, prompt) + ChatLine(false,
                "Mon modèle IA local n'est pas encore chargé. Ouvre Paramètres → Installer le modèle.")
            input = ""
            return
        }
        input = ""
        lines = lines + ChatLine(true, prompt) + ChatLine(false, "…")
        busy = true
        status = "AXORA réfléchit…"
        scope.launch {
            try {
                val answer = model.ask(prompt) { /* streamed chunks are collected by LiteRT-LM */ }
                lines = lines.dropLast(1) + ChatLine(false, answer.ifBlank { "Je n'ai pas généré de réponse." })
                if (speakReplies && answer.isNotBlank()) onSpeak(answer)
                status = "IA locale • Prête"
            } catch (t: Throwable) {
                lines = lines.dropLast(1) + ChatLine(false, "Erreur IA : ${t.message ?: "problème inconnu"}")
                status = "Erreur"
            } finally { busy = false }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink, surface = Panel, primary = Accent,
        onBackground = MainText, onSurface = MainText
    )) {
        Scaffold(
            containerColor = Ink,
            topBar = {
                TopAppBar(
                    title = { Column {
                        Text("AXORA", fontWeight = FontWeight.Bold, fontSize = 19.sp, letterSpacing = 2.sp)
                        Text(status, fontSize = 11.sp, color = Muted)
                    } },
                    actions = { TextButton(onClick = { showSettings = true }) { Text("Paramètres", color = Accent) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Ink)
                )
            },
            bottomBar = {
                Column(Modifier.fillMaxWidth().background(Ink).navigationBarsPadding().imePadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(26.dp)).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { startListening() }) { Text("🎙", fontSize = 20.sp) }
                        Box(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            if (input.isEmpty()) Text("Écrire à AXORA…", color = Muted)
                            BasicTextField(value = input, onValueChange = { input = it },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = TextStyle(color = MainText, fontSize = 15.sp), maxLines = 5)
                        }
                        Button(onClick = { send() }, enabled = !busy && input.isNotBlank(),
                            shape = CircleShape, contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(42.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink)) {
                            Text("↑", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("Le modèle IA traite les messages sur ce téléphone.",
                        color = Muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp))
                }
            }
        ) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (lines.size == 1 && !model.isLoaded()) item {
                    Spacer(Modifier.height(42.dp))
                    Text("Comment puis-je t'aider ?", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                    Text("Une IA privée, directement sur ton téléphone.", color = Muted, modifier = Modifier.padding(top = 8.dp))
                    Card(Modifier.padding(top = 18.dp), colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Commencer", fontWeight = FontWeight.Bold)
                            Text("Installe un modèle compatible dans les paramètres. Le fichier fait environ 0,6 Go.",
                                color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                            Button(onClick = { showSettings = true }, modifier = Modifier.padding(top = 12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink)) {
                                Text("Configurer AXORA")
                            }
                        }
                    }
                }
                items(lines) { line ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (line.fromUser) Alignment.End else Alignment.Start) {
                        Text(if (line.fromUser) "VOUS" else "AXORA", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Surface(color = if (line.fromUser) Soft else Ink, shape = RoundedCornerShape(16.dp)) {
                            Text(line.text, color = MainText, fontSize = 15.sp, lineHeight = 22.sp,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp))
                        }
                    }
                }
            }
        }

        if (showSettings) AlertDialog(
            onDismissRequest = { showSettings = false },
            containerColor = Panel,
            title = { Text("Paramètres AXORA") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("IA locale", fontWeight = FontWeight.Bold)
                    Text(if (model.isLoaded()) "Modèle chargé : ${modelFile.name}" else "Aucun modèle chargé",
                        color = Muted, fontSize = 13.sp)
                    Button(onClick = { showSettings = false; modelPicker.launch(arrayOf("*/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink),
                        modifier = Modifier.fillMaxWidth()) { Text("Importer un fichier .litertlm") }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = speakReplies, onCheckedChange = { speakReplies = it })
                        Text("Lire les réponses à voix haute")
                    }
                    Text("Le modèle doit être compatible LiteRT-LM. Son téléchargement est séparé de l'APK.",
                        color = Muted, fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Fermer") } }
        )
    }
}
