package com.ozen.app.speech

interface Speaker {
    /**
     * Speaks [text] on the media stream and returns when speech ends.
     * [onStart] fires when audio actually starts. Throws on TTS failure.
     */
    suspend fun speak(text: String, rate: Float, onStart: () -> Unit)
    fun stop()
}
