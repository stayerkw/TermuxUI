package com.hamed.hamedos.runtime

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Thread-safe, size-capped log list shared by the engines. */
internal class LogBuffer(
    private val maxLines: Int = 500,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _lines = MutableStateFlow<List<LogEntry>>(emptyList())
    val lines: StateFlow<List<LogEntry>> = _lines.asStateFlow()

    fun add(level: LogEntry.Level, text: String) {
        val entry = LogEntry(clock(), level, text)
        _lines.update { old ->
            val next = old + entry
            if (next.size > maxLines) next.takeLast(maxLines) else next
        }
    }

    fun clear() {
        _lines.value = emptyList()
    }
}
