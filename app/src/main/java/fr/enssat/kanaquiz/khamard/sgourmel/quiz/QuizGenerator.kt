package fr.enssat.kanaquiz.khamard.sgourmel.quiz

import fr.enssat.kanaquiz.khamard.sgourmel.data.JapaneseCharacter
import fr.enssat.kanaquiz.khamard.sgourmel.data.Kana
import fr.enssat.kanaquiz.khamard.sgourmel.data.Kanji
import fr.enssat.kanaquiz.khamard.sgourmel.data.Script

/** Builds random quizzes. Each call to [generate] gives a new, independent quiz. */
object QuizGenerator {

    /** At most this many meanings or readings are shown for one kanji. */
    private const val MAX_SHOWN_VALUES = 3

    /**
     * @param kana  all hiragana and katakana
     * @param kanji all kanji (only needed for a kanji quiz)
     */
    fun generate(settings: QuizSettings, kana: List<Kana>, kanji: List<Kanji>): Quiz {
        val pool = characterPool(settings, kana, kanji)
        if (pool.size < QUESTIONS_PER_QUIZ) {
            throw IllegalStateException("Not enough characters to build a quiz")
        }

        // 10 different characters, drawn at random.
        val askedCharacters = pool.shuffled().take(QUESTIONS_PER_QUIZ)

        val questions = mutableListOf<Question>()
        for (character in askedCharacters) {
            questions.add(createQuestion(character, settings.questionType, pool))
        }
        return Quiz(settings, questions)
    }

    /** The characters the questions (and the wrong answers) are drawn from. */
    private fun characterPool(
        settings: QuizSettings,
        kana: List<Kana>,
        kanji: List<Kanji>,
    ): List<JapaneseCharacter> {
        if (settings.script == Script.KANJI) {
            // Kanji with a grade greater than or equal to the quiz grade, with something to ask about.
            return kanji.filter { item ->
                item.grade >= settings.grade && promptOf(item, settings.questionType).isNotEmpty()
                    && answerOf(item, settings.questionType).isNotEmpty()
            }
        } else {
            return kana.filter { item ->
                item.script == settings.script
            }
        }
    }

    private fun createQuestion(
        character: JapaneseCharacter,
        type: QuestionType,
        pool: List<JapaneseCharacter>,
    ): Question {
        val prompt = promptOf(character, type)
        val correctAnswer = answerOf(character, type)

        // Some characters share the same text (じ and ぢ are both "ji"): a wrong answer must
        // have a different answer AND a different prompt, so there is only one right answer.
        val wrongAnswers = mutableListOf<String>()
        for (other in pool.shuffled()) {
            if (wrongAnswers.size == CHOICES_PER_QUESTION - 1) {
                break
            }
            val otherAnswer = answerOf(other, type)
            val isSameAnswer = otherAnswer == correctAnswer
            val isSamePrompt = promptOf(other, type) == prompt
            val isAlreadyChosen = otherAnswer in wrongAnswers
            if (!isSameAnswer && !isSamePrompt && !isAlreadyChosen) {
                wrongAnswers.add(otherAnswer)
            }
        }

        val choices = (wrongAnswers + correctAnswer).shuffled()
        return Question(
            character = character,
            prompt = prompt,
            choices = choices,
            correctIndex = choices.indexOf(correctAnswer),
            help = helpOf(character, type),
            speechText = speechTextOf(character),
        )
    }

    /** What is given to the user. */
    private fun promptOf(character: JapaneseCharacter, type: QuestionType): String {
        return when (type) {
            QuestionType.CHARACTER_TO_ROMAJI -> character.character
            QuestionType.CHARACTER_TO_MEANING -> character.character
            QuestionType.CHARACTER_TO_READING -> character.character
            QuestionType.ROMAJI_TO_CHARACTER -> romajiOf(character)
            QuestionType.MEANING_TO_CHARACTER -> meaningOf(character)
            QuestionType.READING_TO_CHARACTER -> readingOf(character)
        }
    }

    /** What the user must find. */
    private fun answerOf(character: JapaneseCharacter, type: QuestionType): String {
        return when (type) {
            QuestionType.CHARACTER_TO_ROMAJI -> romajiOf(character)
            QuestionType.CHARACTER_TO_MEANING -> meaningOf(character)
            QuestionType.CHARACTER_TO_READING -> readingOf(character)
            QuestionType.ROMAJI_TO_CHARACTER -> character.character
            QuestionType.MEANING_TO_CHARACTER -> character.character
            QuestionType.READING_TO_CHARACTER -> character.character
        }
    }

    /**
     * Extra information that is not the answer:
     * the line of a kana, the reading of a kanji for meaning questions
     * and the meaning of a kanji for reading questions.
     */
    private fun helpOf(character: JapaneseCharacter, type: QuestionType): String {
        return when (character) {
            is Kana -> {
                character.groupLabel
            }

            is Kanji -> {
                if (type == QuestionType.CHARACTER_TO_READING || type == QuestionType.READING_TO_CHARACTER) {
                    "Sens : " + meaningOf(character)
                } else {
                    "Prononciation : " + readingOf(character)
                }
            }
        }
    }

    /** A kanji alone is ambiguous for the text to speech, so we pronounce its readings. */
    private fun speechTextOf(character: JapaneseCharacter): String {
        return when (character) {
            is Kana -> {
                character.character
            }

            is Kanji -> {
                readingOf(character)
            }
        }
    }

    private fun romajiOf(character: JapaneseCharacter): String {
        if (character is Kana) {
            return character.romaji
        }
        return ""
    }

    private fun meaningOf(character: JapaneseCharacter): String {
        if (character is Kanji) {
            return character.meanings.take(MAX_SHOWN_VALUES).joinToString(", ")
        }
        return ""
    }

    private fun readingOf(character: JapaneseCharacter): String {
        if (character is Kanji) {
            return character.readings.take(MAX_SHOWN_VALUES).joinToString("、") { reading ->
                reading.hiragana
            }
        }
        return ""
    }
}
