package fr.enssat.kanaquiz.khamard.sgourmel

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fr.enssat.kanaquiz.khamard.sgourmel.data.KanaQuizDatabase
import fr.enssat.kanaquiz.khamard.sgourmel.data.QuizResult
import fr.enssat.kanaquiz.khamard.sgourmel.data.Script
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.GradeCalculator
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QUESTIONS_PER_QUIZ
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuestionType
import fr.enssat.kanaquiz.khamard.sgourmel.ui.ProgressScreen
import fr.enssat.kanaquiz.khamard.sgourmel.ui.theme.KanaQuizTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Writes fake results in the database of the app, then checks the grade and the progress chart.
 * The fake results stay in the database (to look at the chart in the app):
 * run [CleanFakeResultsTest] to delete them.
 */
@RunWith(AndroidJUnit4::class)
class FakeResultsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val resultDao = KanaQuizDatabase.getDatabase(context).quizResultDao()

    @Before
    fun insertFakeResults() {
        runBlocking {
            // The test can be run several times without adding the fake results twice.
            resultDao.deleteFakeResults()
            for (result in createFakeResults()) {
                resultDao.insert(result)
            }
        }
    }

    @Test
    fun gradeIsCorrect() {
        val allResults = runBlocking {
            resultDao.getAllResults().first()
        }
        // Only the fake results: the real results of the user must not change the expected grade.
        val fakeResults = allResults.filter { result ->
            result.isFake
        }

        assertEquals(12, fakeResults.size)
        assertEquals(EXPECTED_GRADE, GradeCalculator.userGrade(fakeResults), 0.0001)
    }

    @Test
    fun progressChartIsDisplayed() {
        val allResults = runBlocking {
            resultDao.getAllResults().first()
        }
        val chartDescription = "Graphique de progression : ${allResults.size} quiz"

        composeTestRule.setContent {
            KanaQuizTheme {
                ProgressScreen()
            }
        }

        // The screen reads the database in the background: wait until the chart appears.
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithContentDescription(chartDescription)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithContentDescription(chartDescription).assertIsDisplayed()

        // The fake results are the 10 latest results, so the grade shown is the expected one.
        val gradeText = "Grade : " + GradeCalculator.formatGrade(EXPECTED_GRADE)
        composeTestRule.onNodeWithText(gradeText).assertIsDisplayed()
    }

    /**
     * 12 fake quizzes, one minute apart, ending one minute ago (so they are the latest results).
     * The 2 first ones are outside the sliding window of 10 quizzes.
     */
    private fun createFakeResults(): List<QuizResult> {
        val startDate = System.currentTimeMillis() - 12 * ONE_MINUTE
        return listOf(
            // Outside the window.
            fakeResult(startDate, 0, Script.HIRAGANA, 1, 2, false),   // 1 × 0.2 = 0.2
            fakeResult(startDate, 1, Script.HIRAGANA, 1, 4, false),   // 1 × 0.4 = 0.4
            // Inside the window.
            fakeResult(startDate, 2, Script.HIRAGANA, 1, 10, false),  // 1 × 1.0 = 1.0
            fakeResult(startDate, 3, Script.KANJI, 2, 5, false),      // 2 × 0.5 = 1.0
            fakeResult(startDate, 4, Script.KANJI, 2, 8, false),      // 2 × 0.8 = 1.6
            fakeResult(startDate, 5, Script.KANJI, 2, 10, true),      // 2 × 1.0 × 0.8 = 1.6
            fakeResult(startDate, 6, Script.KANJI, 3, 6, false),      // 3 × 0.6 = 1.8
            fakeResult(startDate, 7, Script.KANJI, 3, 8, false),      // 3 × 0.8 = 2.4
            fakeResult(startDate, 8, Script.KANJI, 3, 10, false),     // 3 × 1.0 = 3.0
            fakeResult(startDate, 9, Script.KANJI, 4, 5, true),       // 4 × 0.5 × 0.8 = 1.6
            fakeResult(startDate, 10, Script.KANJI, 4, 8, false),     // 4 × 0.8 = 3.2
            fakeResult(startDate, 11, Script.KANJI, 5, 6, false),     // 5 × 0.6 = 3.0
        )
    }

    private fun fakeResult(
        startDate: Long,
        index: Int,
        script: Script,
        grade: Int,
        correctCount: Int,
        withHelp: Boolean,
    ): QuizResult {
        val questionType = if (script == Script.KANJI) {
            QuestionType.CHARACTER_TO_MEANING
        } else {
            QuestionType.CHARACTER_TO_ROMAJI
        }
        return QuizResult(
            date = startDate + index * ONE_MINUTE,
            script = script,
            questionType = questionType,
            grade = grade,
            withHelp = withHelp,
            correctCount = correctCount,
            questionCount = QUESTIONS_PER_QUIZ,
            isFake = true,
        )
    }

    private companion object {
        const val ONE_MINUTE = 60_000L

        /** Average of the 10 scores of the window: (1.0 + 1.0 + 1.6 + 1.6 + 1.8 + 2.4 + 3.0 + 1.6 + 3.2 + 3.0) / 10 */
        const val EXPECTED_GRADE = 2.02
    }
}
