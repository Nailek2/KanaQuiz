package fr.enssat.kanaquiz.khamard.sgourmel.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.enssat.kanaquiz.khamard.sgourmel.battle.BattleMessage
import fr.enssat.kanaquiz.khamard.sgourmel.battle.BattleProtocol
import fr.enssat.kanaquiz.khamard.sgourmel.battle.BattleServer
import fr.enssat.kanaquiz.khamard.sgourmel.battle.MessageKind
import fr.enssat.kanaquiz.khamard.sgourmel.battle.RemoteQuestion
import fr.enssat.kanaquiz.khamard.sgourmel.data.CharacterRepository
import fr.enssat.kanaquiz.khamard.sgourmel.data.KanaQuizDatabase
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.AnswerState
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.GradeCalculator
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QUESTIONS_PER_QUIZ
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuestionType
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.Quiz
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuizGenerator
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuizSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class RemoteStep { CONNECTING, LOBBY, WAITING, PLAYING, FINISHED }

/**
 * Battle against a player on another phone, following WEBSOCKET_PROTOCOL_v3.md.
 * The host (who created the room) generates the questions and counts the points.
 */
class RemoteBattleViewModel(application: Application) : AndroidViewModel(application) {

    private val server = BattleServer()
    private val repository = CharacterRepository(application)
    private val resultDao = KanaQuizDatabase.getDatabase(application).quizResultDao()
    private var playerGrade = 0

    var step by mutableStateOf(RemoteStep.CONNECTING)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var rooms by mutableStateOf(emptyList<String>())
        private set

    var isHost by mutableStateOf(false)
        private set

    var userName by mutableStateOf("")
        private set

    var roomName by mutableStateOf("")
        private set

    var opponentName by mutableStateOf("")
        private set

    var opponentLeft by mutableStateOf(false)
        private set

    var amount by mutableIntStateOf(QUESTIONS_PER_QUIZ)
        private set

    var questionNumber by mutableIntStateOf(0)
        private set

    var question by mutableStateOf<RemoteQuestion?>(null)
        private set

    /** Null while the player has not answered the current question. */
    var myChoice by mutableStateOf<String?>(null)
        private set

    var myAnswers by mutableStateOf(emptyList<AnswerState>())
        private set

    var myScore by mutableIntStateOf(0)
        private set

    var opponentScore by mutableIntStateOf(0)
        private set

    // Only used by the host.
    private var hostSettings: QuizSettings? = null
    private var quiz: Quiz? = null
    private var gameStarted = false
    private var clientChoice: String? = null

    /** The server sends us back our own messages: we recognize them by their exact text. */
    private val sentMessages = mutableSetOf<String>()

    init {
        server.onMessage = { sender, text ->
            onMessage(sender, text)
        }
        viewModelScope.launch {
            val results = resultDao.getAllResults().first()
            playerGrade = GradeCalculator.userGrade(results).roundToInt()
        }
        connect()
    }

    fun connect() {
        errorMessage = null
        step = RemoteStep.CONNECTING
        viewModelScope.launch {
            try {
                server.connect()
                step = RemoteStep.LOBBY
                rooms = server.getRooms()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message ?: e.javaClass.simpleName
            }
        }
    }

    fun refreshRooms() {
        errorMessage = null
        viewModelScope.launch {
            try {
                rooms = server.getRooms()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message ?: e.javaClass.simpleName
            }
        }
    }

    fun createRoom(pseudo: String, room: String, settings: QuizSettings) {
        // signin joins an existing room, so a new room must have a new name.
        if (room.trim() in rooms) {
            errorMessage = "Cette room existe déjà : rejoins-la ou choisis un autre nom"
            return
        }
        hostSettings = settings
        isHost = true
        signin(pseudo, room)
    }

    fun joinRoom(pseudo: String, room: String) {
        isHost = false
        signin(pseudo, room)
    }

    private fun signin(pseudo: String, room: String) {
        if (pseudo.isBlank() || room.isBlank()) {
            errorMessage = "Choisis un pseudo et une room"
            return
        }
        errorMessage = null
        viewModelScope.launch {
            try {
                server.signin(pseudo.trim(), room.trim())
                userName = pseudo.trim()
                roomName = room.trim()
                step = RemoteStep.WAITING
                if (!isHost) {
                    send(BattleProtocol.join(userName, playerGrade))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message ?: e.javaClass.simpleName
            }
        }
    }

    /** The player clicked on one of the proposed answers. */
    fun answer(choiceIndex: Int) {
        val currentQuestion = question
        if (currentQuestion == null || step != RemoteStep.PLAYING || myChoice != null) {
            return
        }
        val choice = currentQuestion.answers[choiceIndex]
        myChoice = choice
        if (isHost) {
            endQuestionIfBothAnswered()
        } else {
            send(BattleProtocol.submitAnswer(userName, questionNumber, choice))
        }
    }

    private fun send(text: String) {
        sentMessages.add(text)
        server.send(text)
    }

    private fun onMessage(sender: String, text: Any?) {
        // Works even if the opponent chose the same pseudo.
        if (text is String && sentMessages.remove(text)) {
            return
        }
        if (step == RemoteStep.CONNECTING || step == RemoteStep.LOBBY) {
            return
        }
        val message = BattleProtocol.parse(text)
        if (message == null) {
            return
        }
        if (opponentName.isEmpty()) {
            opponentName = sender
        }

        if (message.kind == MessageKind.LEAVE) {
            if (step != RemoteStep.FINISHED) {
                opponentLeft = true
                question = null
                step = RemoteStep.FINISHED
            }
            return
        }

        if (isHost) {
            onHostMessage(message)
        } else {
            onClientMessage(message)
        }
    }

    private fun onHostMessage(message: BattleMessage) {
        val payload = message.payload
        when (message.kind) {
            MessageKind.JOIN -> {
                opponentName = payload.optString("user", opponentName)
                send(BattleProtocol.joinAck(userName, playerGrade))
            }

            MessageKind.READY -> {
                startGame()
            }

            MessageKind.SUBMIT_ANSWER -> {
                val number = payload.optInt("question_number", -1)
                // Only the first answer to the current question counts.
                if (step == RemoteStep.PLAYING && number == questionNumber && clientChoice == null) {
                    clientChoice = payload.optString("answer")
                    endQuestionIfBothAnswered()
                }
            }
        }
    }

    private fun onClientMessage(message: BattleMessage) {
        val payload = message.payload
        when (message.kind) {
            MessageKind.JOIN_ACK -> {
                opponentName = payload.optString("user", opponentName)
                send(BattleProtocol.ready(userName))
            }

            MessageKind.START_GAME -> {
                amount = payload.optInt("amount", QUESTIONS_PER_QUIZ)
                myAnswers = List(amount) { AnswerState.NOT_ANSWERED }
                step = RemoteStep.PLAYING
            }

            MessageKind.SEND_QUESTION -> {
                val receivedQuestion = BattleProtocol.parseQuestion(payload)
                if (receivedQuestion != null) {
                    // In case the host did not send start_game.
                    if (myAnswers.isEmpty()) {
                        myAnswers = List(amount) { AnswerState.NOT_ANSWERED }
                    }
                    questionNumber = payload.optInt("question_number", questionNumber)
                    question = receivedQuestion
                    myChoice = null
                    step = RemoteStep.PLAYING
                }
            }

            MessageKind.END_QUESTION -> {
                val number = payload.optInt("question_number", questionNumber)
                val correctAnswer = payload.optString("answer")
                myAnswers = withResult(myAnswers, number, myChoice == correctAnswer)
                myScore = payload.optInt("score_client", myScore)
                opponentScore = payload.optInt("score_host", opponentScore)
            }

            MessageKind.END_GAME -> {
                myScore = payload.optInt("score_client", myScore)
                opponentScore = payload.optInt("score_host", opponentScore)
                question = null
                step = RemoteStep.FINISHED
            }
        }
    }

    private fun startGame() {
        val settings = hostSettings
        if (settings == null || gameStarted) {
            return
        }
        gameStarted = true
        viewModelScope.launch {
            try {
                val kanji = repository.loadKanji()
                val newQuiz = QuizGenerator.generate(settings, emptyList(), kanji)
                quiz = newQuiz
                amount = newQuiz.questions.size
                myAnswers = List(amount) { AnswerState.NOT_ANSWERED }
                send(BattleProtocol.startGame(userName, amount, settings.grade))
                step = RemoteStep.PLAYING
                sendQuestion(0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message ?: e.javaClass.simpleName
            }
        }
    }

    private fun sendQuestion(number: Int) {
        val currentQuiz = quiz
        val settings = hostSettings
        if (currentQuiz == null || settings == null) {
            return
        }
        val quizQuestion = currentQuiz.questions[number]
        var kind = BattleProtocol.QUESTION_WORD
        if (settings.questionType == QuestionType.CHARACTER_TO_MEANING) {
            kind = BattleProtocol.QUESTION_KANJI
        }
        val remoteQuestion = RemoteQuestion(kind, quizQuestion.prompt, quizQuestion.choices)

        questionNumber = number
        question = remoteQuestion
        myChoice = null
        clientChoice = null
        send(BattleProtocol.sendQuestion(userName, remoteQuestion, number))
    }

    private fun endQuestionIfBothAnswered() {
        val currentQuiz = quiz
        val hostChoice = myChoice
        val otherChoice = clientChoice
        if (currentQuiz == null || hostChoice == null || otherChoice == null) {
            return
        }
        val quizQuestion = currentQuiz.questions[questionNumber]
        val correctAnswer = quizQuestion.choices[quizQuestion.correctIndex]

        if (hostChoice == correctAnswer) {
            myScore = myScore + 1
        }
        if (otherChoice == correctAnswer) {
            opponentScore = opponentScore + 1
        }
        myAnswers = withResult(myAnswers, questionNumber, hostChoice == correctAnswer)
        send(BattleProtocol.endQuestion(userName, questionNumber, correctAnswer, myScore, opponentScore))

        if (questionNumber + 1 < amount) {
            sendQuestion(questionNumber + 1)
        } else {
            var winner = BattleProtocol.DRAW
            if (myScore > opponentScore) {
                winner = userName
            } else if (opponentScore > myScore) {
                winner = opponentName
            }
            send(BattleProtocol.endGame(userName, winner, myScore, opponentScore))
            question = null
            step = RemoteStep.FINISHED
        }
    }

    private fun withResult(answers: List<AnswerState>, index: Int, isCorrect: Boolean): List<AnswerState> {
        if (index !in answers.indices) {
            return answers
        }
        val newAnswers = answers.toMutableList()
        if (isCorrect) {
            newAnswers[index] = AnswerState.CORRECT
        } else {
            newAnswers[index] = AnswerState.INCORRECT
        }
        return newAnswers
    }

    override fun onCleared() {
        // As soon as we are in a room, even after end_game.
        if (step == RemoteStep.WAITING || step == RemoteStep.PLAYING || step == RemoteStep.FINISHED) {
            send(BattleProtocol.leave(userName))
        }
        server.disconnect()
    }
}
