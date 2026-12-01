package fr.enssat.kanaquiz.khamard.sgourmel.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.enssat.kanaquiz.khamard.sgourmel.data.CharacterRepository
import fr.enssat.kanaquiz.khamard.sgourmel.data.Kanji
import fr.enssat.kanaquiz.khamard.sgourmel.data.Script
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.AnswerState
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QUESTIONS_PER_QUIZ
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.Question
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.Quiz
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuizGenerator
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuizSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

enum class BattlePlayer { TOP, BOTTOM }

/** Battle on one phone: the next question is shown when both players have answered. */
class BattleViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CharacterRepository(application)

    private var settings: QuizSettings? = null

    var quiz by mutableStateOf<Quiz?>(null)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var topAnswers by mutableStateOf(List(QUESTIONS_PER_QUIZ) { AnswerState.NOT_ANSWERED })
        private set
    var bottomAnswers by mutableStateOf(List(QUESTIONS_PER_QUIZ) { AnswerState.NOT_ANSWERED })
        private set

    var topChoice by mutableStateOf<Int?>(null)
        private set
    var bottomChoice by mutableStateOf<Int?>(null)
        private set

    var currentIndex by mutableIntStateOf(0)
        private set

    val isFinished: Boolean
        get() {
            return currentIndex >= QUESTIONS_PER_QUIZ
        }

    val currentQuestion: Question?
        get() {
            val currentQuiz = quiz
            if (currentQuiz == null || isFinished) {
                return null
            }
            return currentQuiz.questions[currentIndex]
        }

    fun start(quizSettings: QuizSettings) {
        if (settings != null) {
            return
        }
        settings = quizSettings
        load()
    }

    fun load() {
        val quizSettings = settings
        if (quizSettings == null) {
            return
        }
        errorMessage = null
        viewModelScope.launch {
            try {
                val kana = repository.loadKana()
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

    fun answersOf(player: BattlePlayer): List<AnswerState> {
        if (player == BattlePlayer.TOP) {
            return topAnswers
        } else {
            return bottomAnswers
        }
    }

    fun choiceOf(player: BattlePlayer): Int? {
        if (player == BattlePlayer.TOP) {
            return topChoice
        } else {
            return bottomChoice
        }
    }

    fun scoreOf(player: BattlePlayer): Int {
        return answersOf(player).count { state ->
            state == AnswerState.CORRECT
        }
    }

    /** Null if both players have the same score. */
    fun winner(): BattlePlayer? {
        val topScore = scoreOf(BattlePlayer.TOP)
        val bottomScore = scoreOf(BattlePlayer.BOTTOM)
        if (topScore > bottomScore) {
            return BattlePlayer.TOP
        } else if (bottomScore > topScore) {
            return BattlePlayer.BOTTOM
        } else {
            return null
        }
    }

    /** Only the first answer of a player to a question counts. */
    fun answer(player: BattlePlayer, choiceIndex: Int) {
        val question = currentQuestion
        if (question == null) {
            return
        }
        if (choiceOf(player) != null) {
            return
        }

        if (player == BattlePlayer.TOP) {
            topChoice = choiceIndex
        } else {
            bottomChoice = choiceIndex
        }

        val topIndex = topChoice
        val bottomIndex = bottomChoice
        if (topIndex != null && bottomIndex != null) {
            topAnswers = withResult(topAnswers, topIndex == question.correctIndex)
            bottomAnswers = withResult(bottomAnswers, bottomIndex == question.correctIndex)
            topChoice = null
            bottomChoice = null
            currentIndex = currentIndex + 1
        }
    }

    private fun withResult(answers: List<AnswerState>, isCorrect: Boolean): List<AnswerState> {
        val newAnswers = answers.toMutableList()
        if (isCorrect) {
            newAnswers[currentIndex] = AnswerState.CORRECT
        } else {
            newAnswers[currentIndex] = AnswerState.INCORRECT
        }
        return newAnswers
    }
}
