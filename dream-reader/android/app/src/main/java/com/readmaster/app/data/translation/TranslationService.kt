package com.readmaster.app.data.translation

import com.readmaster.app.data.dictionary.BilingualDictionary
import com.readmaster.app.data.dictionary.VocabEntry
import com.readmaster.app.data.dictionary.VocabSense
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * Intelligent online & offline translation engine.
 * Supports:
 * 1. Single-word deep lookup with IPA phonetics, definitions, and synonyms.
 * 2. Full-sentence and multi-line phrase translation (English to Hindi & Nepali) in parallel.
 * 3. Graceful offline fallback to embedded glossary without polluting cache.
 */
object TranslationService {

    private val cache = HashMap<String, VocabEntry>()

    suspend fun translateText(rawText: String): VocabEntry = withContext(Dispatchers.IO) {
        val normalized = rawText.replace(Regex("\\s+"), " ").trim()
        if (normalized.isEmpty()) {
            return@withContext BilingualDictionary.lookup("")
        }

        val cacheKey = normalized.lowercase()
        synchronized(cache) {
            val cached = cache[cacheKey]
            if (cached != null) return@withContext cached
        }

        val isSentence = normalized.contains(' ')
        val lookupToken = if (isSentence) normalized else normalized.trim(
            '"', '\'', '.', ',', ';', ':', '?', '!', '(', ')', '[', ']', '{', '}', '“', '”', '‘', '’'
        ).ifBlank { normalized }

        val offlineHit = if (!isSentence) BilingualDictionary.findExactHit(lookupToken) else null

        try {
            val (hindiText, nepaliText, dictData) = coroutineScope {
                val hiDeferred = async { runCatching { fetchGoogleTranslation(lookupToken, "hi") }.getOrDefault("") }
                val neDeferred = async { runCatching { fetchGoogleTranslation(lookupToken, "ne") }.getOrDefault("") }
                val dictDeferred = async {
                    if (!isSentence) runCatching { fetchWordDefinition(lookupToken) }.getOrNull() else null
                }
                Triple(hiDeferred.await(), neDeferred.await(), dictDeferred.await())
            }

            // If all network calls returned empty (offline / unreachable), fall back safely without caching failure
            if (hindiText.isBlank() && nepaliText.isBlank() && dictData == null) {
                return@withContext offlineHit ?: BilingualDictionary.lookup(lookupToken)
            }

            val definition: String
            val phonetics: String
            val synonyms = mutableListOf<String>()
            val antonyms = mutableListOf<String>()
            val examples = mutableListOf<String>()
            val partOfSpeech: String

            if (!isSentence) {
                if (dictData != null) {
                    definition = dictData.definition.ifBlank {
                        offlineHit?.senses?.firstOrNull()?.englishDefinition ?: "Dictionary definition unavailable."
                    }
                    phonetics = dictData.phonetic.ifBlank { offlineHit?.phonetic ?: "/$lookupToken/" }
                    partOfSpeech = dictData.partOfSpeech.ifBlank { "vocabulary term" }
                    synonyms.addAll(dictData.synonyms)
                    antonyms.addAll(dictData.antonyms)
                    if (dictData.example.isNotBlank()) {
                        examples.add(dictData.example)
                    }
                } else if (offlineHit != null) {
                    val sense = offlineHit.senses.first()
                    definition = sense.englishDefinition
                    phonetics = offlineHit.phonetic
                    partOfSpeech = sense.partOfSpeech
                    synonyms.addAll(sense.synonyms)
                    antonyms.addAll(sense.antonyms)
                    examples.addAll(sense.additionalExamples)
                } else {
                    definition = "Live translation retrieved for '$lookupToken'."
                    phonetics = "/$lookupToken/"
                    partOfSpeech = "vocabulary term"
                }
            } else {
                definition = "Complete sentence translated into Hindi and Nepali."
                phonetics = ""
                partOfSpeech = "sentence"
                examples.add(lookupToken)
            }

            val finalHindi = if (hindiText.isNotBlank()) {
                listOf(hindiText)
            } else {
                offlineHit?.senses?.firstOrNull()?.hindi ?: listOf("हिन्दी अनुवाद उपलब्ध नहीं है")
            }
            val finalNepali = if (nepaliText.isNotBlank()) {
                listOf(nepaliText)
            } else {
                offlineHit?.senses?.firstOrNull()?.nepali ?: listOf("नेपाली अनुवाद उपलब्ध छैन")
            }

            val entry = VocabEntry(
                word = lookupToken,
                phonetic = phonetics,
                devanagariPhonetic = if (!isSentence) hindiText.split(" ").firstOrNull() ?: "" else "",
                isOfflineFallback = false,
                senses = listOf(
                    VocabSense(
                        partOfSpeech = partOfSpeech,
                        hindi = finalHindi,
                        nepali = finalNepali,
                        englishDefinition = definition,
                        exampleSentence = examples.firstOrNull() ?: lookupToken,
                        synonyms = synonyms.distinct(),
                        antonyms = antonyms.distinct(),
                        additionalExamples = examples.drop(1).distinctBy { it.trim().lowercase() }
                    )
                )
            )

            // Only cache valid online results
            if (hindiText.isNotBlank() || nepaliText.isNotBlank()) {
                synchronized(cache) {
                    cache[cacheKey] = entry
                }
            }

            return@withContext entry
        } catch (_: Exception) {
            return@withContext offlineHit ?: BilingualDictionary.lookup(lookupToken)
        }
    }

    private fun fetchGoogleTranslation(text: String, targetLang: String): String {
        val encoded = URLEncoder.encode(text, "UTF-8")
        val urlStr = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetLang&dt=t&q=$encoded"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 6000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Android; Mobile)")
        }

        try {
            if (conn.responseCode != 200) return ""
            val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONArray(jsonStr)
            val parts = root.optJSONArray(0) ?: return ""
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONArray(i) ?: continue
                val trans = part.optString(0, "")
                if (trans.isNotEmpty()) {
                    sb.append(trans)
                }
            }
            return sb.toString().replace(Regex("\\s+"), " ").trim()
        } finally {
            conn.disconnect()
        }
    }

    private data class DictData(
        val definition: String,
        val phonetic: String,
        val partOfSpeech: String,
        val example: String,
        val synonyms: List<String>,
        val antonyms: List<String>
    )

    private fun fetchWordDefinition(word: String): DictData? {
        val clean = word.lowercase().replace(Regex("[^a-z]"), "")
        if (clean.isBlank()) return null
        val urlStr = "https://api.dictionaryapi.dev/api/v2/entries/en/$clean"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 6000
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }

        try {
            if (conn.responseCode != 200) return null
            val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONArray(jsonStr)
            if (root.length() == 0) return null
            val first = root.getJSONObject(0)

            var phonetic = first.optString("phonetic", "")
            if (phonetic.isBlank()) {
                val phoneticsArray = first.optJSONArray("phonetics")
                if (phoneticsArray != null) {
                    for (i in 0 until phoneticsArray.length()) {
                        val p = phoneticsArray.optJSONObject(i)?.optString("text", "") ?: ""
                        if (p.isNotBlank()) {
                            phonetic = p
                            break
                        }
                    }
                }
            }

            val meanings = first.optJSONArray("meanings") ?: return null
            if (meanings.length() == 0) return null

            val firstMeaning = meanings.getJSONObject(0)
            val pos = firstMeaning.optString("partOfSpeech", "term")
            val defs = firstMeaning.optJSONArray("definitions")
            var def = ""
            var example = ""
            if (defs != null && defs.length() > 0) {
                val firstDef = defs.getJSONObject(0)
                def = firstDef.optString("definition", "")
                example = firstDef.optString("example", "")
            }

            val syns = mutableListOf<String>()
            val synArray = firstMeaning.optJSONArray("synonyms")
            if (synArray != null) {
                for (i in 0 until synArray.length().coerceAtMost(6)) {
                    val s = synArray.getString(i)
                    if (s.isNotBlank()) syns.add(s)
                }
            }

            val ants = mutableListOf<String>()
            val antArray = firstMeaning.optJSONArray("antonyms")
            if (antArray != null) {
                for (i in 0 until antArray.length().coerceAtMost(4)) {
                    val a = antArray.getString(i)
                    if (a.isNotBlank()) ants.add(a)
                }
            }

            return DictData(
                definition = def,
                phonetic = phonetic,
                partOfSpeech = pos,
                example = example,
                synonyms = syns,
                antonyms = ants
            )
        } catch (_: Exception) {
            return null
        } finally {
            conn.disconnect()
        }
    }
}
