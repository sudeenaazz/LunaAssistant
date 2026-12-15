package com.luna.assistant

import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

object LocalAiEngine {
    interface Callback {
        fun onSuccess(result: String)
        fun onError(error: String)
    }

    private val worker = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile private var ready = false
    @Volatile private var libraryLoaded = false

    init {
        try {
            System.loadLibrary("luna_llama")
            libraryLoaded = true
        } catch (_: UnsatisfiedLinkError) {
            libraryLoaded = false
        }
    }

    private external fun nativeInitialize(modelPath: String): Boolean
    private external fun nativeAsk(prompt: String): String
    private external fun nativeClose()

    @JvmStatic
    fun initialize(modelPath: String, cachePath: String, callback: Callback) {
        worker.execute {
            try {
                if (!libraryLoaded) {
                    throw IllegalStateException("Yapay zekâ motoru yüklenemedi.")
                }
                val success = nativeInitialize(modelPath)
                ready = success
                mainHandler.post {
                    if (success) {
                        callback.onSuccess("Luna çevrimdışı kullanıma hazır. 🌸")
                    } else {
                        callback.onError("Model açılamadı. Dosyanın sağlam olduğundan emin ol.")
                    }
                }
            } catch (e: Exception) {
                ready = false
                mainHandler.post {
                    callback.onError(e.message ?: "Bilinmeyen başlatma hatası.")
                }
            } catch (e: UnsatisfiedLinkError) {
                ready = false
                mainHandler.post {
                    callback.onError("Telefonun işlemci mimarisi desteklenmiyor.")
                }
            }
        }
    }

    @JvmStatic
    fun ask(prompt: String, callback: Callback) {
        worker.execute {
            try {
                if (!ready) throw IllegalStateException("Önce modeli başlatmalısın.")
                val answer = nativeAsk(prompt)
                mainHandler.post {
                    if (answer.isBlank()) {
                        callback.onError("Yanıt oluşturulamadı. Tekrar dener misin?")
                    } else {
                        callback.onSuccess(answer.trim())
                    }
                }
            } catch (e: Exception) {
                mainHandler.post {
                    callback.onError(e.message ?: "Yanıt oluşturulurken hata oluştu.")
                }
            } catch (e: UnsatisfiedLinkError) {
                ready = false
                mainHandler.post {
                    callback.onError("Yapay zekâ motoru kullanılamıyor.")
                }
            }
        }
    }

    @JvmStatic
    fun isReady(): Boolean = ready

    @JvmStatic
    fun close() {
        worker.execute {
            try {
                if (libraryLoaded) nativeClose()
            } catch (_: Exception) {
            }
            ready = false
        }
    }
}
