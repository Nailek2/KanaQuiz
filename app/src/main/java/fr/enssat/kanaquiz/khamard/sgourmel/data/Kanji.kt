package fr.enssat.kanaquiz.khamard.sgourmel.data

/** On'yomi (Chinese-derived) or kun'yomi (native Japanese) reading. */
enum class ReadingType { ON, KUN }

/** One pronunciation of a kanji, in hiragana. */
data class Reading(
    val hiragana: String,
    val type: ReadingType,
)

/**
 * A kanji.
 *
 * @param meanings English translations
 * @param readings Phonetic readings (hiragana)
 * @param grade    Learning level: 1–6 = primary school (kyōiku),
 *                 8 = rest of the jōyō kanji (secondary school), 9 = jinmeiyō (names).
 *                 Grade 7 does not exist in the source data.
 */
data class Kanji(
    override val character: String,
    val meanings: List<String>,
    val readings: List<Reading>,
    val grade: Int,
) : JapaneseCharacter {
    override val script: Script get() = Script.KANJI

    init {
        require(grade in 1..9) { "Kanji grade must be between 1 and 9 (was $grade)" }
    }
}
