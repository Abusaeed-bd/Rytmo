package com.abusaeed.rytmo.ai

import android.content.Context
import com.abusaeed.rytmo.data.Settings
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The model running on the phone. One conversation at a time; nothing here touches the network.
 * Every call blocks or takes long, so none of them is made on the screen's thread.
 */
class CoachEngine(private val context: Context) {
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    /** Loading takes some seconds. The graphics chip is tried first, the processor if that fails. */
    private fun loaded(): Engine {
        engine?.let { return it }
        val path = requireNotNull(CoachModel.file(context)).absolutePath
        val settings = Settings(context)
        fun start(backend: Backend): Engine {
            val made = Engine(EngineConfig(modelPath = path, backend = backend, cacheDir = context.cacheDir.path))
            try {
                made.initialize()
            } catch (e: Throwable) {
                runCatching { made.close() }
                throw e
            }
            return made
        }
        val graphics = if (settings.coachGpuTrying) null else {
            settings.coachGpuTrying = true
            runCatching { start(Backend.GPU()) }.getOrNull()
        }
        return (graphics ?: start(Backend.CPU())).also { engine = it }
    }

    /** [brief] is what the model is told before the first question of a conversation. */
    fun ask(brief: String, question: String): Flow<String> {
        val open = conversation ?: loaded().createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(brief),
                samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.6),
            ),
        ).also { conversation = it }
        return open.sendMessageAsync(question).map { it.toString() }
    }

    /** An answer came through, so whatever is in use works on this phone. */
    fun worked() {
        Settings(context).coachGpuTrying = false
    }

    fun stop() {
        runCatching { conversation?.cancelProcess() }
    }

    fun forgetConversation() {
        runCatching { conversation?.close() }
        conversation = null
    }

    fun close() {
        forgetConversation()
        runCatching { engine?.close() }
        engine = null
    }
}
