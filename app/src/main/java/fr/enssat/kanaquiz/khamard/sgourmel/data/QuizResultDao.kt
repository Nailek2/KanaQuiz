package fr.enssat.kanaquiz.khamard.sgourmel.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Queries on the "quiz_results" table. Room writes the code of this interface. */
@Dao
interface QuizResultDao {

    @Insert
    suspend fun insert(result: QuizResult)

    /** All the results, the oldest first. The Flow sends a new list after each change. */
    @Query("SELECT * FROM quiz_results ORDER BY date ASC, id ASC")
    fun getAllResults(): Flow<List<QuizResult>>

    /** Deletes only the results written by the instrumented tests. */
    @Query("DELETE FROM quiz_results WHERE isFake = 1")
    suspend fun deleteFakeResults()
}
