package com.axora.ai

import android.content.Context
import com.google.ai.edge.litertlm.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import java.io.File

class AxoraModel(private val context: Context) {
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    suspend fun load(file: File) = withContext(Dispatchers.IO) {
        close()
        require(file.exists() && file.length() > 100_000_000L) {
            "Le fichier modèle est absent ou incomplet."
        }
        val newEngine = Engine(EngineConfig(
            modelPath = file.absolutePath,
            backend = Backend.CPU(),
            cacheDir = context.cacheDir.absolutePath
        ))
        try {
            newEngine.initialize()
            val newConversation = newEngine.createConversation(
                ConversationConfig(
                    systemInstruction = Contents.of(
                        "Tu es AXORA, un assistant IA utile, clair et respectueux. " +
                        "Réponds en français par défaut et explique simplement."
                    )
                )
            )
            engine = newEngine
            conversation = newConversation
        } catch (t: Throwable) {
            newEngine.close()
            throw t
        }
    }

    suspend fun ask(prompt: String, onChunk: (String) -> Unit): String =
        withContext(Dispatchers.IO) {
            val active = conversation ?: error("Charge d'abord un modèle IA dans les paramètres.")
            val result = StringBuilder()
            active.sendMessageAsync(prompt).collect { message ->
                val part = message.toString()
                result.append(part)
                onChunk(part)
            }
            result.toString().trim()
        }

    fun isLoaded() = conversation != null

    fun close() {
        try { conversation?.close() } catch (_: Throwable) {}
        try { engine?.close() } catch (_: Throwable) {}
        conversation = null
        engine = null
    }
}
