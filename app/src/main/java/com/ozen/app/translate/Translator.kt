package com.ozen.app.translate

interface Translator {
    /** Hebrew to Russian, on the device. Throws on failure. */
    suspend fun translate(hebrew: String): String
}
