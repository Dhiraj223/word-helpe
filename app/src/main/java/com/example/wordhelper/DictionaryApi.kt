package com.example.wordhelper

import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

data class WordInfo(
    val word: String,
    val partOfSpeech: String?,
    val definition: String?,
    val synonyms: List<String>
)

/**
 * Free, no-API-key-required lookups:
 *  - Definitions: https://dictionaryapi.dev
 *  - Synonyms / better-word suggestions: https://www.datamuse.com/api/ (ml = "means like")
 */
object DictionaryApi {

    private const val DEFINITION_URL = "https://api.dictionaryapi.dev/api/v2/entries/en/"
    private const val SYNONYM_URL = "https://api.datamuse.com/words?max=5&ml="

    fun lookup(word: String): WordInfo? {
        val cleanWord = word.trim().lowercase()
        if (cleanWord.length < 2) return null

        val defResult = fetchDefinition(cleanWord)
        val synonyms = fetchSynonyms(cleanWord)

        val pos = defResult?.first
        val definition = defResult?.second

        if (definition == null && synonyms.isEmpty()) return null

        return WordInfo(cleanWord, pos, definition, synonyms)
    }

    private fun fetchDefinition(word: String): Pair<String?, String?>? {
        return try {
            val json = get("$DEFINITION_URL$word") ?: return null
            val arr = JSONArray(json)
            if (arr.length() == 0) return null
            val entry = arr.getJSONObject(0)
            val meanings = entry.optJSONArray("meanings") ?: return null
            if (meanings.length() == 0) return null
            val meaning = meanings.getJSONObject(0)
            val pos = meaning.optString("partOfSpeech", "")
            val defs = meaning.optJSONArray("definitions")
            val def = defs?.optJSONObject(0)?.optString("definition")
            Pair(pos.ifBlank { null }, def)
        } catch (e: Exception) {
            null
        }
    }

    private fun fetchSynonyms(word: String): List<String> {
        return try {
            val json = get("$SYNONYM_URL$word") ?: return emptyList()
            val arr = JSONArray(json)
            val result = mutableListOf<String>()
            for (i in 0 until minOf(arr.length(), 5)) {
                result.add(arr.getJSONObject(i).getString("word"))
            }
            result
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun get(urlStr: String): String? {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 4000
            conn.readTimeout = 4000
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }
}
