package fr.enssat.kanaquiz.khamard.sgourmel.data

import android.content.Context
import androidx.annotation.RawRes
import fr.enssat.kanaquiz.khamard.sgourmel.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

/**
 * Kana come from the app's raw resources.
 * Kanji are downloaded once from GitHub, then served from a cache file in internal storage.
 */
class CharacterRepository(private val context: Context) {

    private val cacheFile = File(context.filesDir, "kanji_cache.json")

    suspend fun loadKana(): List<Kana> = withContext(Dispatchers.IO) {
        CharacterParser.parseKana(loadJsonFromRaw(context, R.raw.kana_data))
    }

    suspend fun loadKanji(): List<Kanji> = withContext(Dispatchers.IO) {
        val json = cacheFile.takeIf { it.exists() }?.readText() ?: downloadAndCache()
        CharacterParser.parseKanji(json)
    }

    private fun downloadAndCache(): String {
        val compact = CharacterParser.compactKanjiSource(download(KANJI_URL))
        // Write to a temp file first so an interrupted write never leaves a corrupt cache.
        val tmp = File(cacheFile.path + ".tmp")
        tmp.writeText(compact)
        if (!tmp.renameTo(cacheFile)) throw IOException("Could not write kanji cache")
        return compact
    }

    private fun download(url: String): String =
        (URI(url).toURL().openConnection() as HttpURLConnection).run {
            try {
                connectTimeout = 10_000
                readTimeout = 30_000
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    throw IOException("HTTP $responseCode while downloading kanji")
                }
                inputStream.bufferedReader().use { it.readText() }
            } finally {
                disconnect()
            }
        }

    fun loadJsonFromRaw(context: Context, @RawRes rawResId: Int): String {
        return context.resources.openRawResource(rawResId).bufferedReader().use {
            it.readText()
        }
    }

    companion object {
        private const val KANJI_URL =
            "https://raw.githubusercontent.com/davidluzgouveia/kanji-data/master/kanji.json"
    }
}
