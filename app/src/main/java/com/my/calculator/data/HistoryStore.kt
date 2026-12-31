package com.my.calculator.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One line of history: the keys that were pressed, how it looked and, if solved, the result. */
data class HistoryEntry(
    val keys: List<String>,
    val display: String,
    val result: String?,
    val time: Long
) {
    val solved: Boolean get() = result != null
}

/** What a real calculator keeps while it is off: memories, Ans and the line being typed. */
data class SessionState(
    val memory: Map<String, Double> = emptyMap(),
    val ans: Double? = null,
    val draft: List<String> = emptyList()
)

/** Keeps history and session state in one small JSON file inside the app's private storage. */
class HistoryStore(private val file: File) {

    var entries: List<HistoryEntry> = emptyList()
        private set

    var session: SessionState = SessionState()
        private set

    init {
        load()
    }

    fun add(entry: HistoryEntry) {
        if (entry.keys.isEmpty()) return
        val last = entries.firstOrNull()
        // Saving the same line again (e.g. every time the app is paused) only refreshes it.
        val rest = if (last != null && last.keys == entry.keys && last.result == entry.result) entries.drop(1) else entries
        entries = (listOf(entry) + rest).take(LIMIT)
    }

    fun remove(entry: HistoryEntry) {
        entries = entries - entry
    }

    fun clear() {
        entries = emptyList()
    }

    fun updateSession(state: SessionState) {
        session = state
    }

    /** The whole file as text; take it on the caller's thread, then write it anywhere. */
    fun snapshot(): String {
        val json = JSONObject()
        json.put("entries", JSONArray().also { array ->
            for (e in entries) {
                array.put(
                    JSONObject()
                        .put("keys", e.keys.joinToString(","))
                        .put("display", e.display)
                        .put("result", e.result ?: JSONObject.NULL)
                        .put("time", e.time)
                )
            }
        })
        json.put("memory", JSONObject().also { m -> session.memory.forEach { (k, v) -> m.put(k, v) } })
        json.put("ans", session.ans ?: JSONObject.NULL)
        json.put("draft", session.draft.joinToString(","))
        return json.toString()
    }

    @Synchronized
    fun write(text: String) {
        runCatching {
            val temp = File(file.parentFile, file.name + ".tmp")
            temp.writeText(text)
            if (!temp.renameTo(file)) file.writeText(text)
        }
    }

    private fun load() {
        runCatching {
            if (!file.exists()) return
            val json = JSONObject(file.readText())
            val array = json.optJSONArray("entries") ?: JSONArray()
            entries = (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                HistoryEntry(
                    keys = o.getString("keys").split(",").filter { it.isNotEmpty() },
                    display = o.getString("display"),
                    result = if (o.isNull("result")) null else o.getString("result"),
                    time = o.getLong("time")
                )
            }
            val memory = json.optJSONObject("memory") ?: JSONObject()
            session = SessionState(
                memory = memory.keys().asSequence().associateWith { memory.getDouble(it) },
                ans = if (json.isNull("ans")) null else json.optDouble("ans").takeIf { it.isFinite() },
                draft = json.optString("draft").split(",").filter { it.isNotEmpty() }
            )
        }
    }

    private companion object {
        const val LIMIT = 200
    }
}
