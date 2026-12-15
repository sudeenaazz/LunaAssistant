
package com.luna.assistant

object LocalAiEngine {

    interface Callback {
        fun onSuccess(result: String)
        fun onError(error: String)
    }

    @JvmStatic
    fun initialize(
        modelPath: String,
        cachePath: String,
        callback: Callback
    ) {
        callback.onError(
            "Çevrimdışı yapay zekâ motoru şu anda devre dışı."
        )
    }

    @JvmStatic
    fun ask(
        prompt: String,
        callback: Callback
    ) {
        callback.onError(
            "Yapay zekâ motoru henüz başlatılmadı."
        )
    }

    @JvmStatic
    fun isReady(): Boolean = false

    @JvmStatic
    fun close() {
        // Şimdilik yapılacak işlem yok.
    }
}
