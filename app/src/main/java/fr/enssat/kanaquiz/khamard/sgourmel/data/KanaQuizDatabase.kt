package fr.enssat.kanaquiz.khamard.sgourmel.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** The Room database of the app, opened only once (singleton). */
@Database(entities = [QuizResult::class], version = 1, exportSchema = false)
abstract class KanaQuizDatabase : RoomDatabase() {

    abstract fun quizResultDao(): QuizResultDao

    companion object {
        @Volatile
        private var instance: KanaQuizDatabase? = null

        fun getDatabase(context: Context): KanaQuizDatabase {
            // synchronized: two threads cannot create the database at the same time.
            synchronized(this) {
                var database = instance
                if (database == null) {
                    database = Room.databaseBuilder(
                        context.applicationContext,
                        KanaQuizDatabase::class.java,
                        "kanaquiz_database",
                    ).build()
                    instance = database
                }
                return database
            }
        }
    }
}
