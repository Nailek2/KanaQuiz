package fr.enssat.kanaquiz.khamard.sgourmel.battle

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Values of "kind" defined in WEBSOCKET_PROTOCOL_v3.md. */
object MessageKind {
    const val JOIN = "join"
    const val JOIN_ACK = "joinACK"
    const val READY = "ready"
    const val START_GAME = "start_game"
    const val SEND_QUESTION = "send_question"
    const val SUBMIT_ANSWER = "submit_answer"
    const val END_QUESTION = "end_question"
    const val END_GAME = "end_game"
    const val LEAVE = "leave"

    val ALL = listOf(JOIN, JOIN_ACK, READY, START_GAME, SEND_QUESTION, SUBMIT_ANSWER, END_QUESTION, END_GAME, LEAVE)
}

/** A received message. */
data class BattleMessage(
    val kind: String,
    val user: String,
    val payload: JSONObject,
)

/**
 * @param kind "kanji" if [enonce] is a kanji and the answers are words, "word" otherwise
 */
data class RemoteQuestion(
    val kind: String,
    val enonce: String,
    val answers: List<String>,
)

object BattleProtocol {

    const val VERSION = 1
    const val QUESTION_KANJI = "kanji"
    const val QUESTION_WORD = "word"
    const val DRAW = "draw"

    fun join(user: String, grade: Int): String {
        val payload = JSONObject()
        payload.put("user", user)
        payload.put("grade", grade)
        return message(MessageKind.JOIN, payload, user)
    }

    fun joinAck(user: String, grade: Int): String {
        val payload = JSONObject()
        payload.put("user", user)
        payload.put("grade", grade)
        return message(MessageKind.JOIN_ACK, payload, user)
    }

    fun ready(user: String): String {
        return message(MessageKind.READY, JSONObject(), user)
    }

    fun startGame(user: String, amount: Int, grade: Int): String {
        val payload = JSONObject()
        payload.put("amount", amount)
        payload.put("grade", grade)
        return message(MessageKind.START_GAME, payload, user)
    }

    fun sendQuestion(user: String, question: RemoteQuestion, questionNumber: Int): String {
        val answers = JSONArray()
        for (answer in question.answers) {
            answers.put(answer)
        }
        val questionJson = JSONObject()
        questionJson.put("kind", question.kind)
        questionJson.put("answers", answers)
        questionJson.put("enonce", question.enonce)

        val payload = JSONObject()
        payload.put("question", questionJson)
        payload.put("question_number", questionNumber)
        return message(MessageKind.SEND_QUESTION, payload, user)
    }

    fun submitAnswer(user: String, questionNumber: Int, answer: String): String {
        val payload = JSONObject()
        payload.put("question_number", questionNumber)
        payload.put("answer", answer)
        return message(MessageKind.SUBMIT_ANSWER, payload, user)
    }

    fun endQuestion(user: String, questionNumber: Int, answer: String, scoreHost: Int, scoreClient: Int): String {
        val payload = JSONObject()
        payload.put("question_number", questionNumber)
        payload.put("answer", answer)
        payload.put("score_host", scoreHost)
        payload.put("score_client", scoreClient)
        return message(MessageKind.END_QUESTION, payload, user)
    }

    fun endGame(user: String, winner: String, scoreHost: Int, scoreClient: Int): String {
        val payload = JSONObject()
        payload.put("winner", winner)
        payload.put("score_host", scoreHost)
        payload.put("score_client", scoreClient)
        return message(MessageKind.END_GAME, payload, user)
    }

    fun leave(user: String): String {
        return message(MessageKind.LEAVE, JSONObject(), user)
    }

    private fun message(kind: String, payload: JSONObject, user: String): String {
        val json = JSONObject()
        json.put("version", VERSION)
        json.put("kind", kind)
        json.put("payload", payload)
        json.put("timestamp", now())
        json.put("user", user)
        return json.toString()
    }

    /** ISO 8601 in UTC, e.g. "2026-11-30T10:30:00Z". */
    private fun now(): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date())
    }

    /**
     * Each group codes the protocol its own way, so we are tolerant:
     * the message can be a JSON text or a JSON object, the case of "kind" is ignored,
     * a missing payload is empty. Returns null if it is not a message of the protocol.
     */
    fun parse(raw: Any?): BattleMessage? {
        val json: JSONObject
        if (raw is JSONObject) {
            json = raw
        } else if (raw is String) {
            try {
                json = JSONObject(raw)
            } catch (e: JSONException) {
                return null
            }
        } else {
            return null
        }

        val receivedKind = json.optString("kind")
        var kind: String? = null
        for (knownKind in MessageKind.ALL) {
            if (knownKind.equals(receivedKind, ignoreCase = true)) {
                kind = knownKind
            }
        }
        if (kind == null) {
            return null
        }

        var payload = json.optJSONObject("payload")
        if (payload == null) {
            payload = JSONObject()
        }
        return BattleMessage(kind, json.optString("user"), payload)
    }

    /** Reads the "question" of a send_question payload. */
    fun parseQuestion(payload: JSONObject): RemoteQuestion? {
        val questionJson = payload.optJSONObject("question")
        if (questionJson == null) {
            return null
        }
        val answersJson = questionJson.optJSONArray("answers")
        if (answersJson == null) {
            return null
        }
        val answers = mutableListOf<String>()
        for (index in 0 until answersJson.length()) {
            answers.add(answersJson.optString(index))
        }
        return RemoteQuestion(
            kind = questionJson.optString("kind"),
            enonce = questionJson.optString("enonce"),
            answers = answers,
        )
    }
}
