package fr.enssat.kanaquiz.khamard.sgourmel.data

/**
 * A hiragana or katakana character.
 *
 * @param category JSON section, e.g. "hiragana_alphabet", "dakuten_et_handakuten", "yoon_combinaisons"
 * @param group    JSON line, e.g. "line_K", "base_S"
 */
data class Kana(
    override val character: String,
    val romaji: String,
    override val script: Script,
    val category: String,
    val group: String,
) : JapaneseCharacter {

    /** [group] shown to the user, in French: "line_K" → "ligne K", "line_W_and_N" → "ligne W et N". */
    val groupLabel: String
        get() {
            return group.replace("line_", "ligne_").replace("_and_", "_et_").replace('_', ' ')
        }
}
