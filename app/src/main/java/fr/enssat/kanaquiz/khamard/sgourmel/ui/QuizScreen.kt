package fr.enssat.kanaquiz.khamard.sgourmel.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.AnswerState
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QUESTIONS_PER_QUIZ
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.Question
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuestionType
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuizSettings
import fr.enssat.kanaquiz.khamard.sgourmel.tts.JapaneseSpeaker

@Composable
fun QuizScreen(
    settings: QuizSettings,
    onHomeClick: () -> Unit,
    onNewQuizClick: () -> Unit,
    modifier: Modifier = Modifier,
    quizViewModel: QuizViewModel = viewModel(),
) {
    LaunchedEffect(settings) {
        quizViewModel.start(settings)
    }

    // The text to speech service is only started if the user asked for it.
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val quiz = quizViewModel.quiz
        val errorMessage = quizViewModel.errorMessage
        val question = quizViewModel.currentQuestion

        if (errorMessage != null) {
            Text("Impossible de charger les caractères : $errorMessage", textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { quizViewModel.load() }) {
                Text("Réessayer")
            }
        } else if (quiz == null) {
            CircularProgressIndicator()
        } else if (question == null) {
            // All the questions are answered.
            ResultsRow(quizViewModel.answers)
            Spacer(Modifier.height(24.dp))
            Text(
                "Score : ${quizViewModel.correctCount} / $QUESTIONS_PER_QUIZ",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onNewQuizClick, modifier = Modifier.fillMaxWidth()) {
                Text("Nouveau quiz")
            }
            OutlinedButton(onClick = onHomeClick, modifier = Modifier.fillMaxWidth()) {
                Text("Accueil")
            }
        } else {
            ResultsRow(quizViewModel.answers)
            Spacer(Modifier.height(8.dp))
            Text("Question ${quizViewModel.currentIndex + 1} / $QUESTIONS_PER_QUIZ")
            Spacer(Modifier.height(16.dp))
            QuestionContent(
                question = question,
                settings = settings,
                speaker = speaker,
                onChoiceClick = { choiceIndex ->
                    quizViewModel.answer(choiceIndex)
                },
            )
        }
    }
}

/** One symbol per question: ✓ correct, ✗ incorrect, • not answered yet. */
@Composable
fun ResultsRow(answers: List<AnswerState>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (state in answers) {
            when (state) {
                AnswerState.CORRECT -> {
                    Text("✓", color = Color(0xFF2E7D32), fontSize = 24.sp)
                }

                AnswerState.INCORRECT -> {
                    Text("✗", color = Color(0xFFC62828), fontSize = 24.sp)
                }

                AnswerState.NOT_ANSWERED -> {
                    Text("•", color = Color.Gray, fontSize = 24.sp)
                }
            }
        }
    }
}

/** [compact]: smaller character and answers in a 2 x 2 grid, for the half screen of a battle. */
@Composable
fun QuestionContent(
    question: Question,
    settings: QuizSettings,
    speaker: JapaneseSpeaker?,
    onChoiceClick: (Int) -> Unit,
    compact: Boolean = false,
) {
    // A Japanese character is shown bigger than a romaji, a meaning or a reading.
    val promptIsCharacter = givesCharacter(settings.questionType)
    val choicesAreCharacters = !promptIsCharacter

    if (promptIsCharacter && compact) {
        Text(question.prompt, fontSize = 64.sp)
    } else if (promptIsCharacter) {
        Text(question.prompt, fontSize = 96.sp)
    } else {
        Text(
            question.prompt,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
    }

    if (settings.withHelp) {
        Spacer(Modifier.height(8.dp))
        Text(
            question.help,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }

    if (speaker != null) {
        Spacer(Modifier.height(8.dp))
        SpeakButton(speaker = speaker, text = question.speechText)
    }

    if (compact) {
        Spacer(Modifier.height(8.dp))
        for (rowStart in question.choices.indices step 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (index in rowStart until minOf(rowStart + 2, question.choices.size)) {
                    ChoiceButton(
                        choice = question.choices[index],
                        isCharacter = choicesAreCharacters,
                        onClick = {
                            onChoiceClick(index)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    } else {
        Spacer(Modifier.height(24.dp))
        for ((index, choice) in question.choices.withIndex()) {
            ChoiceButton(
                choice = choice,
                isCharacter = choicesAreCharacters,
                onClick = {
                    onChoiceClick(index)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ChoiceButton(
    choice: String,
    isCharacter: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(onClick = onClick, modifier = modifier) {
        if (isCharacter) {
            Text(choice, fontSize = 32.sp)
        } else {
            Text(choice, textAlign = TextAlign.Center)
        }
    }
}

/** True if the question shows the Japanese character. */
private fun givesCharacter(type: QuestionType): Boolean {
    return when (type) {
        QuestionType.CHARACTER_TO_ROMAJI -> true
        QuestionType.CHARACTER_TO_MEANING -> true
        QuestionType.CHARACTER_TO_READING -> true
        QuestionType.ROMAJI_TO_CHARACTER -> false
        QuestionType.MEANING_TO_CHARACTER -> false
        QuestionType.READING_TO_CHARACTER -> false
    }
}
