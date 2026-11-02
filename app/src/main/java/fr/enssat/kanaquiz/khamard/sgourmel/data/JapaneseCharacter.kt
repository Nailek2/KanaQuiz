package fr.enssat.kanaquiz.khamard.sgourmel.data

/** The three Japanese writing systems handled by the app. */
enum class Script { HIRAGANA, KATAKANA, KANJI }

/** Common contract for anything displayed as a "card" in the app. */
sealed interface JapaneseCharacter {
    val character: String
    val script: Script
}
