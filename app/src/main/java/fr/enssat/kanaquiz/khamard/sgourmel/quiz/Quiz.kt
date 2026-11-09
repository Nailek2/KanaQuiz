package fr.enssat.kanaquiz.khamard.sgourmel.quiz

import fr.enssat.kanaquiz.khamard.sgourmel.data.JapaneseCharacter
import fr.enssat.kanaquiz.khamard.sgourmel.data.Script

/** Number of questions in one quiz. */
const val QUESTIONS_PER_QUIZ = 10

/** Number of answers proposed for each question. */
const val CHOICES_PER_QUESTION = 4

/** Grade of every hiragana and katakana quiz. */
const val KANA_QUIZ_GRADE = 1

/** Kanji grades found in the data (grade 7 does not exist). */
val KANJI_QUIZ_GRADES = listOf(1, 2, 3, 4, 5, 6, 8, 9)

/**
 * What is given to the user and what they must find.
 *
 * @param forKanji true for kanji questions, false for hiragana / katakana questions
 */
enum class QuestionType(val label: String, val forKanji: Boolean) {
    CHARACTER_TO_ROMAJI("Caractère → romaji", false),
    ROMAJI_TO_CHARACTER("Romaji → caractère", false),
    CHARACTER_TO_MEANING("Caractère → sens (en anglais)", true),
    MEANING_TO_CHARACTER("Sens (en anglais) → caractère", true),
    CHARACTER_TO_READING("Caractère → prononciation", true),
    READING_TO_CHARACTER("Prononciation → caractère", true);

    companion object {
        /** The question types available for [script]. */
        fun availableFor(script: Script): List<QuestionType> {
            val isKanji = script == Script.KANJI
            return entries.filter { type ->
                type.forKanji == isKanji
            }
        }
    }
}

/**
 * The parameters chosen by the user before starting a quiz.
 *
 * @param grade      [KANA_QUIZ_GRADE] for kana, one of [KANJI_QUIZ_GRADES] for kanji
 * @param withHelp   shows extra information about the character of the question
 * @param withSpeech shows a button to pronounce the character of the question
 */
data class QuizSettings(
    val script: Script,
    val questionType: QuestionType,
    val grade: Int,
    val withHelp: Boolean,
    val withSpeech: Boolean,
)

/**
 * One question of a quiz.
 *
 * @param character    the Japanese character the question is about
 * @param prompt       the text shown as the question
 * @param choices      the [CHOICES_PER_QUESTION] proposed answers
 * @param correctIndex position of the right answer in [choices]
 * @param help         extra information shown when help is enabled
 * @param speechText   Japanese text pronounced by the Listen button
 */
data class Question(
    val character: JapaneseCharacter,
    val prompt: String,
    val choices: List<String>,
    val correctIndex: Int,
    val help: String,
    val speechText: String,
)

/** A series of [QUESTIONS_PER_QUIZ] questions generated with [settings]. */
data class Quiz(
    val settings: QuizSettings,
    val questions: List<Question>,
)

/** Result of one question, displayed in the list of results. */
enum class AnswerState { CORRECT, INCORRECT, NOT_ANSWERED }
