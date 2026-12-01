package fr.enssat.kanaquiz.khamard.sgourmel.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import fr.enssat.kanaquiz.khamard.sgourmel.data.KanaQuizDatabase
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.GradeCalculator

/** First screen of the app. */
@Composable
fun HomeScreen(
    onBrowseClick: () -> Unit,
    onNewQuizClick: () -> Unit,
    onGradeClick: () -> Unit,
    onBattleClick: () -> Unit,
    onRemoteBattleClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // remember: the query is created once, not at each recomposition.
    val resultsFlow = remember {
        KanaQuizDatabase.getDatabase(context).quizResultDao().getAllResults()
    }
    val results by resultsFlow.collectAsState(initial = emptyList())
    val grade = GradeCalculator.userGrade(results)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text("KanaQuiz", style = MaterialTheme.typography.headlineLarge)

        // A click on the grade opens the progress screen.
        Column(
            modifier = Modifier.clickable(onClick = onGradeClick),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Ton grade", style = MaterialTheme.typography.titleMedium)
            Text(GradeCalculator.formatGrade(grade), style = MaterialTheme.typography.displayMedium)
            Text(
                "Moyenne de tes ${GradeCalculator.WINDOW_SIZE} derniers quiz",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Touche pour voir ta progression",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Button(onClick = onNewQuizClick, modifier = Modifier.fillMaxWidth()) {
            Text("Nouveau quiz")
        }
        Button(onClick = onBattleClick, modifier = Modifier.fillMaxWidth()) {
            Text("Mode battle")
        }
        Button(onClick = onRemoteBattleClick, modifier = Modifier.fillMaxWidth()) {
            Text("Battle en ligne")
        }
        OutlinedButton(onClick = onBrowseClick, modifier = Modifier.fillMaxWidth()) {
            Text("Apprendre les caractères")
        }
    }
}
