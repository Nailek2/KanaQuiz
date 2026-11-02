package fr.enssat.kanaquiz.khamard.sgourmel.data

import org.json.JSONArray
import org.json.JSONObject

/** Converts raw JSON strings into model objects (uses org.json, built into Android). */
object CharacterParser {

    private val SCRIPTS = mapOf("hiragana" to Script.HIRAGANA, "katakana" to Script.KATAKANA)
    private val KANJI_GRADES = 1..9

    /** A kanji entry of the source JSON whose grade is within [KANJI_GRADES]. */
    private data class KanjiEntry(val character: String, val grade: Int, val item: JSONObject)

    // ---------------------------------------------------------------- Kana

    /**
     * kana_data.json:
     * { "hiragana": { "<category>": { "<group>": [ { "char": "あ", "romaji": "a" }, ... ] } },
     *   "katakana": { ... } }
     */
    fun parseKana(json: String): List<Kana> {
        val root = JSONObject(json)
        return root.keys().asSequence()
            .mapNotNull { key -> SCRIPTS[key]?.let { script -> script to root.getJSONObject(key) } }
            .flatMap { (script, categories) ->
                categories.objectEntries().flatMap { (category, groups) ->
                    groups.arrayEntries().flatMap { (group, items) ->
                        items.objects().map { item ->
                            Kana(
                                character = item.getString("char"),
                                romaji = item.getString("romaji"),
                                script = script,
                                category = category,
                                group = group,
                            )
                        }
                    }
                }
            }
            .toList()
    }

    // ---------------------------------------------------------------- Kanji

    /**
     * Shrinks the full kanji.json from davidluzgouveia/kanji-data (~5.5 MB, 13 000 kanji)
     * to the fields we use, keeping only grades 1–9, sorted by grade then frequency.
     * The output has the same shape as the source, so [parseKanji] reads both.
     *
     * Source: { "一": { "grade": 1, "freq": 2, "meanings": [...], "readings_on": [...], "readings_kun": [...], ... } }
     * Any field can be null.
     */
    fun compactKanjiSource(json: String): String =
        gradedEntries(JSONObject(json))
            .sortedWith(
                compareBy<KanjiEntry> { it.grade }
                    .thenBy { it.item.intOrNull("freq") ?: Int.MAX_VALUE }
            )
            .associate { entry -> entry.character to entry.compact() }
            .let { JSONObject(it) }
            .toString()

    /** Parses kanji (full source or compact cache). */
    fun parseKanji(json: String): List<Kanji> =
        gradedEntries(JSONObject(json))
            .map { it.toKanji() }
            .toList()

    private fun gradedEntries(root: JSONObject): Sequence<KanjiEntry> =
        root.objectEntries().mapNotNull { (character, item) ->
            item.intOrNull("grade")
                ?.takeIf { it in KANJI_GRADES }
                ?.let { grade -> KanjiEntry(character, grade, item) }
        }

    private fun KanjiEntry.compact(): JSONObject = JSONObject()
        .put("grade", grade)
        .put("meanings", item.optJSONArray("meanings") ?: JSONArray())
        .put("readings_on", item.optJSONArray("readings_on") ?: JSONArray())
        .put("readings_kun", item.optJSONArray("readings_kun") ?: JSONArray())

    private fun KanjiEntry.toKanji() = Kanji(
        character = character,
        meanings = item.optJSONArray("meanings").strings(),
        readings = readings("readings_on", ReadingType.ON) +
            readings("readings_kun", ReadingType.KUN),
        grade = grade,
    )

    private fun KanjiEntry.readings(field: String, type: ReadingType): List<Reading> =
        item.optJSONArray(field).strings()
            .map(::cleanReading)
            .filter(String::isNotBlank)
            .distinct()
            .map { Reading(it, type) }

    /** Readings look like "ひと.つ" or "-のう": drop the okurigana dot and affix dashes. */
    private fun cleanReading(reading: String): String =
        reading.filterNot { it == '.' || it == '-' }

    // ---------------------------------------------------------------- org.json helpers

    private fun JSONObject.objectEntries(): Sequence<Pair<String, JSONObject>> =
        keys().asSequence().map { it to getJSONObject(it) }

    private fun JSONObject.arrayEntries(): Sequence<Pair<String, JSONArray>> =
        keys().asSequence().map { it to getJSONArray(it) }

    private fun JSONObject.intOrNull(name: String): Int? =
        if (isNull(name)) null else getInt(name)

    private fun JSONArray.objects(): Sequence<JSONObject> =
        (0 until length()).asSequence().map { getJSONObject(it) }

    private fun JSONArray?.strings(): List<String> =
        this?.let { array -> List(array.length()) { array.getString(it) } }.orEmpty()
}
