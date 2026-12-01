package fr.enssat.kanaquiz.khamard.sgourmel.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.enssat.kanaquiz.khamard.sgourmel.battle.BattleProtocol
import fr.enssat.kanaquiz.khamard.sgourmel.data.Script
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.KANJI_QUIZ_GRADES
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuestionType
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuizSettings

@Composable
fun RemoteBattleScreen(
    onHomeClick: () -> Unit,
    modifier: Modifier = Modifier,
    remoteViewModel: RemoteBattleViewModel = viewModel(),
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (remoteViewModel.step) {
            RemoteStep.CONNECTING -> {
                ConnectingContent(remoteViewModel)
            }

            RemoteStep.LOBBY -> {
                LobbyContent(remoteViewModel)
            }

            RemoteStep.WAITING -> {
                Text("Room : ${remoteViewModel.roomName}", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(16.dp))
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                if (remoteViewModel.isHost) {
                    Text("En attente d'un adversaire…")
                } else {
                    Text("En attente du début de la partie…")
                }
                if (remoteViewModel.opponentName.isNotEmpty()) {
                    Text("Adversaire : ${remoteViewModel.opponentName}")
                }
            }

            RemoteStep.PLAYING -> {
                PlayingContent(remoteViewModel)
            }

            RemoteStep.FINISHED -> {
                FinishedContent(remoteViewModel, onHomeClick)
            }
        }
    }
}

@Composable
private fun PlayingContent(remoteViewModel: RemoteBattleViewModel) {
    Text("Contre ${remoteViewModel.opponentName}", style = MaterialTheme.typography.titleMedium)
    Text("Toi : ${remoteViewModel.myScore}   Adversaire : ${remoteViewModel.opponentScore}")
    Spacer(Modifier.height(8.dp))
    ResultsRow(remoteViewModel.myAnswers)
    Spacer(Modifier.height(8.dp))

    val errorMessage = remoteViewModel.errorMessage
    if (errorMessage != null) {
        Text(errorMessage, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
    }

    val question = remoteViewModel.question
    if (question == null) {
        CircularProgressIndicator()
        Text("En attente de la question…")
        return
    }

    Text("Question ${remoteViewModel.questionNumber + 1} / ${remoteViewModel.amount}")
    Spacer(Modifier.height(16.dp))
    if (remoteViewModel.myChoice != null) {
        Text("Réponse envoyée. En attente de l'adversaire…", textAlign = TextAlign.Center)
        return
    }

    // "kanji": the statement is a kanji and the answers are words; "word": the opposite.
    val statementIsKanji = question.kind == BattleProtocol.QUESTION_KANJI
    if (statementIsKanji) {
        Text(question.enonce, fontSize = 96.sp)
    } else {
        Text(question.enonce, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    }
    Spacer(Modifier.height(24.dp))
    for ((index, answer) in question.answers.withIndex()) {
        OutlinedButton(
            onClick = {
                remoteViewModel.answer(index)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (statementIsKanji) {
                Text(answer, textAlign = TextAlign.Center)
            } else {
                Text(answer, fontSize = 32.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun FinishedContent(remoteViewModel: RemoteBattleViewModel, onHomeClick: () -> Unit) {
    if (remoteViewModel.opponentLeft) {
        Text("Ton adversaire a quitté la partie", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    } else if (remoteViewModel.myScore > remoteViewModel.opponentScore) {
        Text("Gagné !", style = MaterialTheme.typography.headlineMedium)
    } else if (remoteViewModel.myScore < remoteViewModel.opponentScore) {
        Text("Perdu", style = MaterialTheme.typography.headlineMedium)
    } else {
        Text("Égalité", style = MaterialTheme.typography.headlineMedium)
    }
    Spacer(Modifier.height(8.dp))
    Text("Toi : ${remoteViewModel.myScore}   ${remoteViewModel.opponentName} : ${remoteViewModel.opponentScore}")
    Spacer(Modifier.height(8.dp))
    ResultsRow(remoteViewModel.myAnswers)
    Spacer(Modifier.height(24.dp))
    Button(onClick = onHomeClick, modifier = Modifier.fillMaxWidth()) {
        Text("Accueil")
    }
}

@Composable
private fun ConnectingContent(remoteViewModel: RemoteBattleViewModel) {
    val errorMessage = remoteViewModel.errorMessage
    if (errorMessage == null) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text("Connexion au serveur…")
    } else {
        Text("Impossible de se connecter : $errorMessage", textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Button(onClick = { remoteViewModel.connect() }) {
            Text("Réessayer")
        }
    }
}

@Composable
private fun LobbyContent(remoteViewModel: RemoteBattleViewModel) {
    var pseudo by rememberSaveable { mutableStateOf("") }
    var newRoom by rememberSaveable { mutableStateOf("") }
    var grade by rememberSaveable { mutableIntStateOf(KANJI_QUIZ_GRADES.first()) }
    var questionType by rememberSaveable { mutableStateOf(QuestionType.CHARACTER_TO_MEANING) }

    OutlinedTextField(
        value = pseudo,
        onValueChange = { text -> pseudo = text },
        label = { Text("Ton pseudo") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    val errorMessage = remoteViewModel.errorMessage
    if (errorMessage != null) {
        Spacer(Modifier.height(8.dp))
        Text(errorMessage, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
    }

    Spacer(Modifier.height(24.dp))
    Text("Rejoindre une room", style = MaterialTheme.typography.titleMedium)
    if (remoteViewModel.rooms.isEmpty()) {
        Text("Aucune room disponible")
    }
    for (room in remoteViewModel.rooms) {
        OutlinedButton(
            onClick = {
                remoteViewModel.joinRoom(pseudo, room)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(room)
        }
    }
    Button(onClick = { remoteViewModel.refreshRooms() }) {
        Text("Actualiser")
    }

    Spacer(Modifier.height(24.dp))
    Text("Créer une room", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
        value = newRoom,
        onValueChange = { text -> newRoom = text },
        label = { Text("Nom de la room") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    Text("Grade des kanji")
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (item in KANJI_QUIZ_GRADES) {
            FilterChip(
                selected = item == grade,
                onClick = {
                    grade = item
                },
                label = {
                    Text(item.toString())
                },
            )
        }
    }
    Text("Type de question")
    // The protocol only has "kanji -> word" and "word -> kanji" questions.
    for (item in listOf(QuestionType.CHARACTER_TO_MEANING, QuestionType.MEANING_TO_CHARACTER)) {
        FilterChip(
            selected = item == questionType,
            onClick = {
                questionType = item
            },
            label = {
                Text(item.label)
            },
        )
    }
    Button(
        onClick = {
            val settings = QuizSettings(Script.KANJI, questionType, grade, withHelp = false, withSpeech = false)
            remoteViewModel.createRoom(pseudo, newRoom, settings)
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Créer")
    }
}
