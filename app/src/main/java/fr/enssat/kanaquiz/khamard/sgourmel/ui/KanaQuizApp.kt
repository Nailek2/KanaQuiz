package fr.enssat.kanaquiz.khamard.sgourmel.ui

import android.os.Bundle
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import fr.enssat.kanaquiz.khamard.sgourmel.data.Script
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuestionType
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuizSettings

/** The routes (names) of the screens of the app. */
private object Routes {
    const val HOME = "home"
    const val BROWSE = "browse"
    const val QUIZ_SETTINGS = "quiz_settings"
    const val PROGRESS = "progress"
    const val BATTLE_SETTINGS = "battle_settings"
    const val REMOTE_BATTLE = "remote_battle"

    /** The quiz settings are given to the quiz screen as route arguments. */
    const val QUIZ = "quiz/{script}/{questionType}/{grade}/{withHelp}/{withSpeech}"
    const val BATTLE = "battle/{script}/{questionType}/{grade}/{withHelp}/{withSpeech}"

    /** Fills the arguments of [QUIZ], e.g. "quiz/KANJI/CHARACTER_TO_MEANING/3/true/false". */
    fun quiz(settings: QuizSettings): String {
        return "quiz/" + settingsPath(settings)
    }

    fun battle(settings: QuizSettings): String {
        return "battle/" + settingsPath(settings)
    }

    private fun settingsPath(settings: QuizSettings): String {
        return "${settings.script.name}/${settings.questionType.name}/${settings.grade}" +
            "/${settings.withHelp}/${settings.withSpeech}"
    }
}

private val settingsArguments = listOf(
    navArgument("script") { type = NavType.StringType },
    navArgument("questionType") { type = NavType.StringType },
    navArgument("grade") { type = NavType.IntType },
    navArgument("withHelp") { type = NavType.BoolType },
    navArgument("withSpeech") { type = NavType.BoolType },
)

/** Reads back the settings written in the route by [Routes.quiz]. */
private fun quizSettingsFrom(arguments: Bundle?): QuizSettings {
    val values = requireNotNull(arguments) { "The quiz route has no arguments" }
    return QuizSettings(
        script = Script.valueOf(values.getString("script").orEmpty()),
        questionType = QuestionType.valueOf(values.getString("questionType").orEmpty()),
        grade = values.getInt("grade"),
        withHelp = values.getBoolean("withHelp"),
        withSpeech = values.getBoolean("withSpeech"),
    )
}

/** Navigation between the screens of the app. */
@Composable
fun KanaQuizApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()

    // The current screen: this value changes (and the UI is updated) at each navigation.
    val currentEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route

    Column(modifier = modifier) {
        // Every screen except the home screen has a back button.
        if (currentRoute != null && currentRoute != Routes.HOME) {
            TextButton(
                onClick = {
                    // Checked again here: a fast double click must not remove the home screen.
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    }
                },
            ) {
                Text("Retour")
            }
        }

        // weight(1f): the screens take all the height left under the back button.
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.weight(1f),
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onBrowseClick = {
                        navController.navigate(Routes.BROWSE)
                    },
                    onNewQuizClick = {
                        navController.navigate(Routes.QUIZ_SETTINGS)
                    },
                    onGradeClick = {
                        navController.navigate(Routes.PROGRESS)
                    },
                    onBattleClick = {
                        navController.navigate(Routes.BATTLE_SETTINGS)
                    },
                    onRemoteBattleClick = {
                        navController.navigate(Routes.REMOTE_BATTLE)
                    },
                )
            }

            composable(Routes.REMOTE_BATTLE) {
                RemoteBattleScreen(
                    onHomeClick = {
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    },
                )
            }

            composable(Routes.PROGRESS) {
                ProgressScreen()
            }

            // The screen of the TP1.
            composable(Routes.BROWSE) {
                KanaQuizScreen()
            }

            composable(Routes.QUIZ_SETTINGS) {
                QuizSettingsScreen(
                    onStartClick = { settings ->
                        navController.navigate(Routes.quiz(settings))
                    },
                )
            }

            // Same settings screen as the quiz, but Start opens a battle.
            composable(Routes.BATTLE_SETTINGS) {
                QuizSettingsScreen(
                    onStartClick = { settings ->
                        navController.navigate(Routes.battle(settings))
                    },
                )
            }

            composable(route = Routes.BATTLE, arguments = settingsArguments) { backStackEntry ->
                BattleScreen(
                    settings = quizSettingsFrom(backStackEntry.arguments),
                    onHomeClick = {
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    },
                    onNewBattleClick = {
                        navController.popBackStack()
                    },
                )
            }

            composable(route = Routes.QUIZ, arguments = settingsArguments) { backStackEntry ->
                QuizScreen(
                    settings = quizSettingsFrom(backStackEntry.arguments),
                    onHomeClick = {
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    },
                    onNewQuizClick = {
                        // Goes back to the settings screen, which is just below in the back stack.
                        navController.popBackStack()
                    },
                )
            }
        }
    }
}
