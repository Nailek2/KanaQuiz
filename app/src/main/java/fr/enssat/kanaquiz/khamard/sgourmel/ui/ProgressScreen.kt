package fr.enssat.kanaquiz.khamard.sgourmel.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.enssat.kanaquiz.khamard.sgourmel.data.KanaQuizDatabase
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.GradeCalculator
import kotlin.math.ceil

/** Progress of the grade of the user, quiz after quiz. */
@Composable
fun ProgressScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val resultsFlow = remember {
        KanaQuizDatabase.getDatabase(context).quizResultDao().getAllResults()
    }
    val results by resultsFlow.collectAsState(initial = emptyList())
    val history = GradeCalculator.gradeHistory(results)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Ta progression", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(16.dp))

        if (history.isEmpty()) {
            Text("Pas encore de quiz : fais un quiz pour voir ta progression !")
        } else {
            val currentGrade = history.last()
            val bestGrade = history.max()
            val progress = currentGrade - history.first()

            Text("Grade : " + GradeCalculator.formatGrade(currentGrade), style = MaterialTheme.typography.headlineMedium)
            Text("Meilleur grade : " + GradeCalculator.formatGrade(bestGrade))
            Text("Quiz terminés : " + history.size)
            if (progress > 0) {
                Text(
                    "+" + GradeCalculator.formatGrade(progress) + " depuis ton premier quiz, continue comme ça !",
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(24.dp))
            GradeChart(
                history = history,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp),
            )
            Text("Quiz, du plus ancien au plus récent", style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * Line chart drawn by hand with a Canvas: one point per quiz,
 * x = number of the quiz, y = grade of the user after this quiz.
 */
@Composable
private fun GradeChart(history: List<Double>, modifier: Modifier = Modifier) {
    // The colors and the text measurer must be read outside of the Canvas (not a composable).
    val lineColor = MaterialTheme.colorScheme.primary
    val axisColor = MaterialTheme.colorScheme.onSurface
    val gridColor = Color.LightGray
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = axisColor, fontSize = 12.sp)

    // The vertical axis goes from 0 to the first whole grade above the best grade.
    var maxGrade = ceil(history.max()).toInt()
    if (maxGrade < 1) {
        maxGrade = 1
    }

    // A Canvas is only pixels: this description lets accessibility services and tests find it.
    val chartModifier = modifier.semantics {
        contentDescription = "Graphique de progression : ${history.size} quiz"
    }

    Canvas(modifier = chartModifier) {
        // Room on the left for the labels of the vertical axis.
        val left = 32.dp.toPx()
        val top = 8.dp.toPx()
        val right = size.width
        val bottom = size.height - 8.dp.toPx()
        val chartWidth = right - left
        val chartHeight = bottom - top

        // Horizontal grid lines and labels: one for each whole grade.
        for (grade in 0..maxGrade) {
            val y = bottom - chartHeight * grade / maxGrade
            drawLine(gridColor, Offset(left, y), Offset(right, y), strokeWidth = 1.dp.toPx())
            drawText(
                textMeasurer = textMeasurer,
                text = grade.toString(),
                topLeft = Offset(0f, y - 8.dp.toPx()),
                style = labelStyle,
            )
        }

        // Axes.
        drawLine(axisColor, Offset(left, top), Offset(left, bottom), strokeWidth = 2.dp.toPx())
        drawLine(axisColor, Offset(left, bottom), Offset(right, bottom), strokeWidth = 2.dp.toPx())

        // Position of each point on the screen.
        val points = mutableListOf<Offset>()
        for (index in history.indices) {
            val x = if (history.size == 1) {
                left + chartWidth / 2
            } else {
                left + chartWidth * index / (history.size - 1)
            }
            val y = bottom - chartHeight * (history[index] / maxGrade).toFloat()
            points.add(Offset(x, y))
        }

        // The curve: a line between each point and the next one.
        for (index in 0 until points.size - 1) {
            drawLine(lineColor, points[index], points[index + 1], strokeWidth = 3.dp.toPx())
        }
        for (point in points) {
            drawCircle(lineColor, radius = 5.dp.toPx(), center = point)
        }
    }
}
