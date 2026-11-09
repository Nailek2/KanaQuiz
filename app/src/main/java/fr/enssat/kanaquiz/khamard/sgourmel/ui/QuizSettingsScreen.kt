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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.enssat.kanaquiz.khamard.sgourmel.data.Script
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.KANA_QUIZ_GRADE
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.KANJI_QUIZ_GRADES
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuestionType
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuizSettings

/** Lets the user choose the parameters of the quiz, then starts it. */
@Composable
fun QuizSettingsScreen(
    onStartClick: (QuizSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    var script by rememberSaveable { mutableStateOf(Script.HIRAGANA) }
    var questionType by rememberSaveable { mutableStateOf(QuestionType.CHARACTER_TO_ROMAJI) }
    var kanjiGrade by rememberSaveable { mutableIntStateOf(KANJI_QUIZ_GRADES.first()) }
    var withHelp by rememberSaveable { mutableStateOf(false) }
    var withSpeech by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("Type de caractère", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (item in Script.entries) {
                FilterChip(
                    selected = item == script,
                    onClick = {
                        script = item
                        // The question types of kana and kanji are different.
                        questionType = QuestionType.availableFor(item).first()
                    },
                    label = {
                        Text(item.name.lowercase().replaceFirstChar { it.uppercase() })
                    },
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Type de question", style = MaterialTheme.typography.titleMedium)
        for (item in QuestionType.availableFor(script)) {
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

        // Kana quizzes always have the grade 1.
        if (script == Script.KANJI) {
            Spacer(Modifier.height(16.dp))
            Text("Grade", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (grade in KANJI_QUIZ_GRADES) {
                    FilterChip(
                        selected = grade == kanjiGrade,
                        onClick = {
                            kanjiGrade = grade
                        },
                        label = {
                            Text(grade.toString())
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = withHelp, onCheckedChange = { checked -> withHelp = checked })
            Text("Aide")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = withSpeech, onCheckedChange = { checked -> withSpeech = checked })
            Text("Synthèse vocale")
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                val grade = if (script == Script.KANJI) {
                    kanjiGrade
                } else {
                    KANA_QUIZ_GRADE
                }
                onStartClick(QuizSettings(script, questionType, grade, withHelp, withSpeech))
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Commencer")
        }
    }
}
