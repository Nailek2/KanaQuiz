package fr.enssat.kanaquiz.khamard.sgourmel.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import fr.enssat.kanaquiz.khamard.sgourmel.quiz.QuestionType

/**
 * The result of one finished quiz: one row of the "quiz_results" table.
 *
 * @param date         end of the quiz, in milliseconds since 1970 (System.currentTimeMillis())
 * @param correctCount number of right answers, out of [questionCount]
 * @param isFake       true for the results written by the instrumented tests, so they can be deleted
 */
@Entity(tableName = "quiz_results")
data class QuizResult(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val date: Long,
    val script: Script,
    val questionType: QuestionType,
    val grade: Int,
    val withHelp: Boolean,
    val correctCount: Int,
    val questionCount: Int,
    val isFake: Boolean = false,
)
