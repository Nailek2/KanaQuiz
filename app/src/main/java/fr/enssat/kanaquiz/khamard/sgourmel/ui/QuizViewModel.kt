package fr.enssat.kanaquiz.khamard.sgourmel.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.enssat.kanaquiz.khamard.sgourmel.data.CharacterRepository
import fr.enssat.kanaquiz.khamard.sgourmel.data.KanaQuizDatabase
import fr.enssat.kanaquiz.khamard.sgourmel.data.Kanji
import fr.enssat.kanaquiz.khamard.sgourmel.data.QuizResult
import fr.enssat.kanaquiz.khamard.sgourmel.data.Script
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.AnswerState
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QUESTIONS_PER_QUIZ
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.Question
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.Quiz
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuizGenerator
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuizSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * State of the quiz being played.
 * A ViewModel survives the rotation of the phone, so the quiz is not drawn again.
 */
class QuizViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CharacterRepository(application)
    private val resultDao = KanaQuizDatabase.getDatabase(application).quizResultDao()

    private var settings: QuizSettings? = null

    /** Null while the characters are loading. */
    var quiz by mutableStateOf<Quiz?>(null)
        private set

    /** Not null if the characters could not be loaded. */
    var errorMessage by mutableStateOf<String?>(null)
        private set

    /** One state per question. */
    var answers by mutableStateOf(List(QUESTIONS_PER_QUIZ) { AnswerState.NOT_ANSWERED })
        private set

    /** Index of the question being asked. */
    var currentIndex by mutableIntStateOf(0)
        private set

    val isFinished: Boolean
        get() {
            return currentIndex >= QUESTIONS_PER_QUIZ
        }

    val correctCount: Int
        get() {
            return answers.count { state ->
                state == AnswerState.CORRECT
            }
        }

    val currentQuestion: Question?
        get() {
            val currentQuiz = quiz
            if (currentQuiz == null || isFinished) {
                return null
            }
            return currentQuiz.questions[currentIndex]
        }

    /** Generates the quiz the first time only (not again after a rotation). */
    fun start(quizSettings: QuizSettings) {
        if (settings != null) {
            return
        }
        settings = quizSettings
        load()
    }

    /** Loads the characters, then generates the quiz. Called again by the Retry button. */
    fun load() {
        val quizSettings = settings
        if (quizSettings == null) {
            return
        }
        errorMessage = null
        viewModelScope.launch {
            try {
                val kana = repository.loadKana()
                // The kanji are only needed (and downloaded) for a kanji quiz.
                var kanji = emptyList<Kanji>()
                if (quizSettings.script == Script.KANJI) {
                    kanji = repository.loadKanji()
                }
                quiz = QuizGenerator.generate(quizSettings, kana, kanji)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message ?: e.javaClass.simpleName
            }
        }
    }

    /** Saves the result of the current question and moves to the next one. */
    fun answer(choiceIndex: Int) {
        val question = currentQuestion
        if (question == null) {
            return
        }

        val newAnswers = answers.toMutableList()
        if (choiceIndex == question.correctIndex) {
            newAnswers[currentIndex] = AnswerState.CORRECT
        } else {
            newAnswers[currentIndex] = AnswerState.INCORRECT
        }
        answers = newAnswers
        currentIndex = currentIndex + 1

        if (isFinished) {
            saveResult()
        }
    }

    /** Writes the result of the finished quiz in the database. */
    private fun saveResult() {
        val quizSettings = settings
        if (quizSettings == null) {
            return
        }
        val result = QuizResult(
            date = System.currentTimeMillis(),
            script = quizSettings.script,
            questionType = quizSettings.questionType,
            grade = quizSettings.grade,
            withHelp = quizSettings.withHelp,
            correctCount = correctCount,
            questionCount = QUESTIONS_PER_QUIZ,
        )
        viewModelScope.launch {
            resultDao.insert(result)
        }
    }
}
