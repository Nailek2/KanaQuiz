package fr.enssat.kanaquiz.khamard.sgourmel

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fr.enssat.kanaquiz.khamard.sgourmel.data.KanaQuizDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Deletes the fake results written by [FakeResultsTest], and keeps the real results of the user. */
@RunWith(AndroidJUnit4::class)
class CleanFakeResultsTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val resultDao = KanaQuizDatabase.getDatabase(context).quizResultDao()

    @Test
    fun deleteFakeResults() {
        runBlocking {
            val resultsBefore = resultDao.getAllResults().first()
            val realCountBefore = resultsBefore.count { result ->
                !result.isFake
            }

            resultDao.deleteFakeResults()

            val resultsAfter = resultDao.getAllResults().first()
            val fakeCountAfter = resultsAfter.count { result ->
                result.isFake
            }
            // No fake result left, and all the real results are still there.
            assertEquals(0, fakeCountAfter)
            assertEquals(realCountBefore, resultsAfter.size)
        }
    }
}
