package fr.enssat.kanaquiz.khamard.sgourmel.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QUESTIONS_PER_QUIZ
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuizSettings
import fr.enssat.kanaquiz.khamard.sgourmel.tts.JapaneseSpeaker

@Composable
fun BattleScreen(
    settings: QuizSettings,
    onHomeClick: () -> Unit,
    onNewBattleClick: () -> Unit,
    modifier: Modifier = Modifier,
    battleViewModel: BattleViewModel = viewModel(),
) {
    LaunchedEffect(settings) {
        battleViewModel.start(settings)
    }

    val context = LocalContext.current
    val speaker = remember {
        if (settings.withSpeech) {
            JapaneseSpeaker(context)
        } else {
            null
        }
    }
    DisposableEffect(speaker) {
        onDispose {
            speaker?.shutdown()
        }
    }

    val errorMessage = battleViewModel.errorMessage
    if (errorMessage != null) {
        Column(
            modifier = modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Impossible de charger les caractères : $errorMessage", textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { battleViewModel.load() }) {
                Text("Réessayer")
            }
        }
    } else if (battleViewModel.quiz == null) {
        Column(
            modifier = modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator()
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            // The top half is turned upside down, for the player on the other side of the phone.
            PlayerHalf(
                player = BattlePlayer.TOP,
                settings = settings,
                speaker = speaker,
                battleViewModel = battleViewModel,
                onHomeClick = onHomeClick,
                onNewBattleClick = onNewBattleClick,
                modifier = Modifier
                    .weight(1f)
                    .rotate(180f),
            )
            HorizontalDivider()
            PlayerHalf(
                player = BattlePlayer.BOTTOM,
                settings = settings,
                speaker = speaker,
                battleViewModel = battleViewModel,
                onHomeClick = onHomeClick,
                onNewBattleClick = onNewBattleClick,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PlayerHalf(
    player: BattlePlayer,
    settings: QuizSettings,
    speaker: JapaneseSpeaker?,
    battleViewModel: BattleViewModel,
    onHomeClick: () -> Unit,
    onNewBattleClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ResultsRow(battleViewModel.answersOf(player))
        Spacer(Modifier.height(8.dp))

        val question = battleViewModel.currentQuestion
        if (question == null) {
            BattleResult(player, battleViewModel)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onNewBattleClick, modifier = Modifier.fillMaxWidth()) {
                Text("Nouvelle battle")
            }
            OutlinedButton(onClick = onHomeClick, modifier = Modifier.fillMaxWidth()) {
                Text("Accueil")
            }
        } else if (battleViewModel.choiceOf(player) != null) {
            Text("En attente de l'autre joueur…", style = MaterialTheme.typography.titleMedium)
        } else {
            Text("Question ${battleViewModel.currentIndex + 1} / $QUESTIONS_PER_QUIZ")
            Spacer(Modifier.height(8.dp))
            QuestionContent(
                question = question,
                settings = settings,
                speaker = speaker,
                onChoiceClick = { choiceIndex ->
                    battleViewModel.answer(player, choiceIndex)
                },
                compact = true,
            )
        }
    }
}

@Composable
private fun BattleResult(player: BattlePlayer, battleViewModel: BattleViewModel) {
    var opponent = BattlePlayer.TOP
    if (player == BattlePlayer.TOP) {
        opponent = BattlePlayer.BOTTOM
    }

    val winner = battleViewModel.winner()
    val title = if (winner == null) {
        "Égalité"
    } else if (winner == player) {
        "Gagné !"
    } else {
        "Perdu"
    }

    Text(title, style = MaterialTheme.typography.headlineMedium)
    Text("Toi : ${battleViewModel.scoreOf(player)} / $QUESTIONS_PER_QUIZ")
    Text("Adversaire : ${battleViewModel.scoreOf(opponent)} / $QUESTIONS_PER_QUIZ")
}
