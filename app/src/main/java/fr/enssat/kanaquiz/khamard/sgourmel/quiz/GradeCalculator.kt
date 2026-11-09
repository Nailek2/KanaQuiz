package fr.enssat.kanaquiz.khamard.sgourmel.quiz

import fr.enssat.kanaquiz.khamard.sgourmel.data.QuizResult
import java.util.Locale

/**
 * Computes the grade of the user from the results of their quizzes.
 *
 * Score of one quiz = quiz grade × (right answers / questions), × [HELP_FACTOR] if help was enabled.
 * Example: a kanji quiz of grade 3 with 8 / 10 right answers is worth 3 × 0.8 = 2.4.
 *
 * Grade of the user = average score of their last [WINDOW_SIZE] quizzes (sliding window).
 *
 * Why this formula:
 * - succeeding at harder quizzes raises the grade more than succeeding at easy ones;
 * - help makes a quiz easier, so it is worth a bit less;
 * - with the sliding window, old results leave the computation: the grade follows the
 *   current level of the user, who sees it rise quickly when they improve.
 */
object GradeCalculator {

    /** Number of recent quizzes used to compute the grade. */
    const val WINDOW_SIZE = 10

    /** A quiz done with help is worth 80 % of the same quiz without help. */
    const val HELP_FACTOR = 0.8

    fun quizScore(result: QuizResult): Double {
        val successRate = result.correctCount.toDouble() / result.questionCount
        var score = result.grade * successRate
        if (result.withHelp) {
            score = score * HELP_FACTOR
        }
        return score
    }

    /**
     * @param results all the results of the user, the oldest first
     * @return the grade of the user, 0 if they have not done any quiz yet
     */
    fun userGrade(results: List<QuizResult>): Double {
        if (results.isEmpty()) {
            return 0.0
        }
        // If there are fewer than WINDOW_SIZE results, takeLast returns all of them.
        val window = results.takeLast(WINDOW_SIZE)

        var total = 0.0
        for (result in window) {
            total = total + quizScore(result)
        }
        return total / window.size
    }

    /**
     * The grade of the user just after each quiz, for the progress chart.
     * Element i is the grade computed with results 0 to i.
     */
    fun gradeHistory(results: List<QuizResult>): List<Double> {
        val history = mutableListOf<Double>()
        for (index in results.indices) {
            val resultsUntilThisQuiz = results.subList(0, index + 1)
            history.add(userGrade(resultsUntilThisQuiz))
        }
        return history
    }

    /** The grade with one decimal, e.g. "2.4" (or "2,4" on a French phone). */
    fun formatGrade(grade: Double): String {
        return String.format(Locale.getDefault(), "%.1f", grade)
    }
}
