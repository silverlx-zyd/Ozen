package com.ozen.app.log

import java.io.File
import org.json.JSONObject

/** Local timing and scoring log, one JSON line per record. Text only, never audio (AD-12, INV-3). */
interface SessionLog {
    fun append(fields: Map<String, Any?>)
}

class FileSessionLog(val file: File) : SessionLog {
    @Synchronized
    override fun append(fields: Map<String, Any?>) {
        file.parentFile?.mkdirs()
        file.appendText(JSONObject(fields.filterValues { it != null }).toString() + "\n")
    }
}

object NoLog : SessionLog {
    override fun append(fields: Map<String, Any?>) = Unit
}
