package com.ohadsam.tehilim.search

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The last few global searches, newest first (kept on the device only). */
class SearchHistory(context: Context) {
    private val prefs = context.getSharedPreferences("search_history", Context.MODE_PRIVATE)
    private val _recent = MutableStateFlow(load())
    val recent: StateFlow<List<String>> = _recent.asStateFlow()

    private fun load(): List<String> = prefs.getString(KEY, "").orEmpty().split(SEP).filter { it.isNotBlank() }

    fun add(query: String) {
        val q = query.trim()
        if (q.length < 2) return
        persist((listOf(q) + _recent.value.filterNot { it == q }).take(MAX))
    }

    fun clear() = persist(emptyList())

    private fun persist(list: List<String>) {
        _recent.value = list
        prefs.edit().putString(KEY, list.joinToString(SEP)).apply()
    }

    private companion object {
        const val KEY = "recent"
        const val SEP = "\n"
        const val MAX = 8
    }
}
