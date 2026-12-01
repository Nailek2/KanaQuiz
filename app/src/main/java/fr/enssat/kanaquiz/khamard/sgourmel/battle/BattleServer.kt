package fr.enssat.kanaquiz.khamard.sgourmel.battle

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import fr.enssat.kanaquiz.khamard.sgourmel.BuildConfig
import io.socket.client.Ack
import io.socket.client.IO
import io.socket.client.Manager
import io.socket.client.Socket
import io.socket.engineio.client.transports.WebSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlin.coroutines.resume
import kotlin.math.max

/**
 * Connection to the Socket.IO server of the TP3: login, list / create / join a room,
 * send and receive messages. The callbacks are called on the main thread.
 */
class BattleServer {

    private var socket: Socket? = null
    private var user = ""
    private var room = ""
    private val mainHandler = Handler(Looper.getMainLooper())
    private var nextFreeTime = 0L

    /** [text] is what the other player sent: a JSON text or a JSON object. */
    var onMessage: ((user: String, text: Any?) -> Unit)? = null
    var onNotification: ((title: String, description: String) -> Unit)? = null

    /** Logs in with the clientId and the clientSecret, then opens the socket. */
    suspend fun connect() {
        val token = login()
        val options = IO.Options.builder()
            .setTransports(arrayOf(WebSocket.NAME))
            .setAuth(mapOf("token" to token))
            .build()
        val newSocket = IO.socket(URI.create(SERVER_URL), options)

        newSocket.on("message") { args ->
            val json = args.firstOrNull()
            if (json is JSONObject) {
                val sender = json.optString("user")
                val text = json.opt("text")
                mainHandler.post {
                    onMessage?.invoke(sender, text)
                }
            }
        }
        newSocket.on("notification") { args ->
            val json = args.firstOrNull()
            if (json is JSONObject) {
                val title = json.optString("title")
                val description = json.optString("description")
                mainHandler.post {
                    onNotification?.invoke(title, description)
                }
            }
        }
        // After a reconnection, the server must know the new socket of the user.
        newSocket.io().on(Manager.EVENT_RECONNECT) {
            if (user.isNotEmpty()) {
                newSocket.emit("updateSocketId", userAndRoom())
            }
        }

        newSocket.connect()
        socket = newSocket
    }

    private suspend fun login(): String {
        return withContext(Dispatchers.IO) {
            if (BuildConfig.BATTLE_CLIENT_SECRET.isEmpty()) {
                throw IOException("clientSecret manquant dans local.properties")
            }
            val body = JSONObject()
            body.put("username", BuildConfig.APPLICATION_ID)
            body.put("password", BuildConfig.BATTLE_CLIENT_SECRET)

            val connection = URI.create("$SERVER_URL/auth/login").toURL().openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.doOutput = true
                connection.setRequestProperty("content-type", "application/json")
                connection.setRequestProperty("accept", "application/json")
                connection.outputStream.use { stream ->
                    stream.write(body.toString().toByteArray())
                }
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IOException("Connexion refusée par le serveur (HTTP ${connection.responseCode})")
                }
                val response = connection.inputStream.bufferedReader().use { reader ->
                    reader.readText()
                }
                JSONObject(response).getString("token")
            } finally {
                connection.disconnect()
            }
        }
    }

    /** Rooms with only one player (full rooms are not listed by the server). */
    suspend fun getRooms(): List<String> {
        val result = emitWithAck("getRooms", arrayOf())
        val rooms = mutableListOf<String>()
        val array = result.firstOrNull()
        if (array is JSONArray) {
            for (index in 0 until array.length()) {
                rooms.add(array.optString(index))
            }
        }
        return rooms
    }

    /** Joins [roomName], or creates it if it does not exist. */
    suspend fun signin(userName: String, roomName: String) {
        user = userName
        room = roomName
        val result = emitWithAck("signin", arrayOf(userAndRoom()))
        val error = result.firstOrNull()
        if (error != null && error != JSONObject.NULL) {
            throw IOException(error.toString())
        }
    }

    /**
     * The server refuses messages sent too quickly ("Rate limit exceeded"),
     * so the messages are sent in order, at least [MIN_DELAY_BETWEEN_MESSAGES] ms apart.
     */
    fun send(text: String) {
        mainHandler.postAtTime({
            val currentSocket = socket
            if (currentSocket != null) {
                currentSocket.emit("sendMessage", arrayOf<Any>(text), Ack { args ->
                    val error = args.firstOrNull()
                    if (error != null && error != JSONObject.NULL) {
                        Log.e(TAG, "sendMessage failed: $error")
                    }
                })
            }
        }, nextSendTime())
    }

    /** Waits for the messages not sent yet (for example "leave") before disconnecting. */
    fun disconnect() {
        mainHandler.postAtTime({
            val currentSocket = socket
            if (currentSocket != null) {
                currentSocket.off()
                currentSocket.disconnect()
            }
            socket = null
        }, nextSendTime())
    }

    private fun nextSendTime(): Long {
        val sendTime = max(SystemClock.uptimeMillis(), nextFreeTime)
        nextFreeTime = sendTime + MIN_DELAY_BETWEEN_MESSAGES
        return sendTime
    }

    private fun userAndRoom(): JSONObject {
        val json = JSONObject()
        json.put("user", user)
        json.put("room", room)
        return json
    }

    /** Sends [event] and waits for the answer of the server (at most 10 seconds). */
    private suspend fun emitWithAck(event: String, args: Array<Any>): Array<Any?> {
        val currentSocket = socket
        if (currentSocket == null) {
            throw IOException("Pas connecté au serveur")
        }
        val result = withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine { continuation ->
                currentSocket.emit(event, args, Ack { result ->
                    if (continuation.isActive) {
                        continuation.resume(result)
                    }
                })
            }
        }
        if (result == null) {
            throw IOException("Le serveur ne répond pas")
        }
        return result
    }

    companion object {
        const val SERVER_URL = "https://websockets-481512577946.europe-west9.run.app"
        private const val TAG = "BattleServer"
        private const val MIN_DELAY_BETWEEN_MESSAGES = 300L
    }
}
