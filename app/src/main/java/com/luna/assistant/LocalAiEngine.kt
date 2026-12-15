
package com.luna.assistant

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Contents
import java.util.concurrent.Executors

object LocalAiEngine {

    interface Callback {
        fun onSuccess(result: String)
        fun onError(error: String)
    }

    private val executor = Executors.newSingleThreadExecutor()

    private var engine: Engine? = null
    private var conversation: Conversation? = null

    @JvmStatic
    fun initialize(
        modelPath: String,
        cachePath: String,
        callback: Callback
    ) {
        executor.execute {
            try {
                if (conversation == null) {

                    val newEngine = Engine(
                        EngineConfig(
                            modelPath = modelPath,
                            backend = Backend.CPU(),
                            cacheDir = cachePath
                        )
                    )

                    newEngine.initialize()

                    val newConversation =
                        newEngine.createConversation(
                            ConversationConfig(
                                systemInstruction = Contents.of(
                                    "Sen Luna adında, Türkçe konuşan " +
                                    "yardımcı bir yapay zekâ asistanısın. " +
                                    "Nazik, açık ve anlaşılır cevaplar ver."
                                )
                            )
                        )

                    engine = newEngine
                    conversation = newConversation
                }

                callback.onSuccess(
                    "Luna çevrimdışı yapay zekâya hazır! 🌸"
                )

            } catch (e: Exception) {
                callback.onError(
                    e.message ?: "Model başlatılamadı."
                )
            }
        }
    }

    @JvmStatic
    fun ask(
        prompt: String,
        callback: Callback
    ) {
        executor.execute {
            try {
                val activeConversation = conversation
                    ?: throw IllegalStateException(
                        "Önce yapay zekâ modelini başlatmalısın."
                    )

                val response =
                    activeConversation.sendMessage(prompt)

                callback.onSuccess(response.text.toString())

            } catch (e: Exception) {
                callback.onError(
                    e.message ?: "Yanıt oluşturulamadı."
                )
            }
        }
    }

    @JvmStatic
    fun isReady(): Boolean {
        return conversation != null
    }

    @JvmStatic
    fun close() {
        executor.execute {
            try {
                conversation?.close()
                conversation = null

                engine?.close()
                engine = null

            } catch (_: Exception) {
            }
        }
    }
}
