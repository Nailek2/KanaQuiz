package fr.enssat.kanaquiz.khamard.sgourmel.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.enssat.kanaquiz.khamard.sgourmel.data.CharacterRepository
import fr.enssat.kanaquiz.khamard.sgourmel.data.JapaneseCharacter
import fr.enssat.kanaquiz.khamard.sgourmel.data.Kana
import fr.enssat.kanaquiz.khamard.sgourmel.data.Kanji
import fr.enssat.kanaquiz.khamard.sgourmel.data.Reading
import fr.enssat.kanaquiz.khamard.sgourmel.data.ReadingType
import fr.enssat.kanaquiz.khamard.sgourmel.data.Script
import fr.enssat.kanaquiz.khamard.sgourmel.tts.JapaneseSpeaker
import kotlinx.coroutines.CancellationException

/** Loading state for one list of characters. */
private sealed interface LoadState {
    data object Loading : LoadState
    data class Ready(val items: List<JapaneseCharacter>) : LoadState
    data class Failed(val message: String) : LoadState
}

@Composable
fun KanaQuizScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repository = remember { CharacterRepository(context.applicationContext) }

    // One speaker for the whole screen, released when the screen leaves the composition.
    val speaker = remember { JapaneseSpeaker(context) }
    DisposableEffect(speaker) {
        onDispose { speaker.shutdown() }
    }

    val kana by produceState<List<Kana>?>(initialValue = null) {
        value = repository.loadKana()
    }

    // Incrementing this re-runs the kanji download.
    var kanjiAttempt by remember { mutableIntStateOf(0) }
    val kanjiState by produceState<LoadState>(LoadState.Loading, kanjiAttempt) {
        value = LoadState.Loading
        value = try {
            LoadState.Ready(repository.loadKanji())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadState.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    var selectedScript by rememberSaveable { mutableStateOf(Script.HIRAGANA) }
    var readingFilter by rememberSaveable { mutableStateOf(ReadingFilter.ALL) }

    val state: LoadState = when (selectedScript) {
        Script.KANJI -> kanjiState
        else -> kana?.let { list -> LoadState.Ready(list.filter { it.script == selectedScript }) }
            ?: LoadState.Loading
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ScriptSelector(selected = selectedScript, onSelect = { selectedScript = it })
        if (selectedScript == Script.KANJI) {
            Spacer(Modifier.height(8.dp))
            ReadingFilterSelector(selected = readingFilter, onSelect = { readingFilter = it })
        }
        Spacer(Modifier.height(24.dp))

        when (state) {
            LoadState.Loading -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    if (selectedScript == Script.KANJI) {
                        Spacer(Modifier.height(8.dp))
                        Text("Téléchargement des kanji…")
                    }
                }
            }

            is LoadState.Failed -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Impossible de charger les kanji : ${state.message}", textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { kanjiAttempt++ }) { Text("Réessayer") }
                }
            }

            is LoadState.Ready -> CharacterBrowser(
                characters = state.items,
                script = selectedScript,
                speaker = speaker,
                readingFilter = readingFilter,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CharacterBrowser(
    characters: List<JapaneseCharacter>,
    script: Script,
    speaker: JapaneseSpeaker,
    readingFilter: ReadingFilter,
    modifier: Modifier = Modifier,
) {
    // One position per script, reset when switching.
    var index by rememberSaveable(script) { mutableIntStateOf(0) }

    if (characters.isEmpty()) {
        Text("Aucun caractère pour cette écriture.", modifier = modifier)
        return
    }
    val safeIndex = index.coerceIn(characters.indices)

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Card(modifier = Modifier.fillMaxWidth().weight(1f)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CharacterDetails(characters[safeIndex], readingFilter)
            }
        }

        Spacer(Modifier.height(16.dp))
        SpeakButton(speaker = speaker, text = speechText(characters[safeIndex], readingFilter))
        Spacer(Modifier.height(8.dp))
        Text("${safeIndex + 1} / ${characters.size}", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Wraps around at both ends.
            OutlinedButton(
                onClick = { index = (safeIndex - 1 + characters.size) % characters.size },
                modifier = Modifier.weight(1f),
            ) { Text("Précédent") }
            Button(
                onClick = { index = (safeIndex + 1) % characters.size },
                modifier = Modifier.weight(1f),
            ) { Text("Suivant") }
        }
    }
}

@Composable
private fun ScriptSelector(selected: Script, onSelect: (Script) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Script.entries.forEach { script ->
            val label = script.name.lowercase().replaceFirstChar { it.uppercase() }
            if (script == selected) {
                Button(onClick = { onSelect(script) }) { Text(label) }
            } else {
                OutlinedButton(onClick = { onSelect(script) }) { Text(label) }
            }
        }
    }
}

/** Which kanji readings are displayed and spoken. */
private enum class ReadingFilter(val label: String, val types: List<ReadingType>) {
    ALL("Toutes", listOf(ReadingType.ON, ReadingType.KUN)),
    ON("On'yomi", listOf(ReadingType.ON)),
    KUN("Kun'yomi", listOf(ReadingType.KUN)),
}

@Composable
private fun ReadingFilterSelector(selected: ReadingFilter, onSelect: (ReadingFilter) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReadingFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(filter.label) },
            )
        }
    }
}

@Composable
private fun CharacterDetails(character: JapaneseCharacter, readingFilter: ReadingFilter) {
    Text(text = character.character, fontSize = 120.sp)
    Spacer(Modifier.height(16.dp))

    when (character) {
        is Kana -> {
            Text(character.romaji, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                character.groupLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        is Kanji -> {
            Text(
                character.meanings.take(3).joinToString(", ").ifEmpty { "—" },
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            if (ReadingType.ON in readingFilter.types) {
                ReadingLine("On'yomi", character.shownReadings(ReadingType.ON))
            }
            if (ReadingType.KUN in readingFilter.types) {
                ReadingLine("Kun'yomi", character.shownReadings(ReadingType.KUN))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Grade ${character.grade}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReadingLine(label: String, readings: List<Reading>) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(readings.joinToString("、") { it.hiragana }.ifEmpty { "—" }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
}

/** At most this many readings of each type are displayed (and spoken) per kanji. */
private const val MAX_SHOWN_READINGS = 4

private fun Kanji.shownReadings(type: ReadingType): List<Reading> =
    readings.filter { it.type == type }.take(MAX_SHOWN_READINGS)

/**
 * What the Listen button pronounces. A kanji alone is ambiguous for the TTS
 * (生 can be せい, しょう, なま…), so we pronounce the readings displayed on the card.
 */
private fun speechText(character: JapaneseCharacter, filter: ReadingFilter): String = when (character) {
    is Kana -> character.character
    // Empty when the kanji has no reading of the selected type: the button is then disabled.
    is Kanji -> filter.types.flatMap { character.shownReadings(it) }.joinToString("、") { it.hiragana }
}

/** Also used by the quiz screen. */
@Composable
fun SpeakButton(speaker: JapaneseSpeaker, text: String) {
    val context = LocalContext.current
    when (speaker.status) {
        JapaneseSpeaker.Status.INITIALIZING ->
            OutlinedButton(onClick = {}, enabled = false) { Text("Chargement de la voix…") }

        JapaneseSpeaker.Status.READY ->
            FilledTonalButton(onClick = { speaker.speak(text) }, enabled = text.isNotEmpty()) {
                Text(if (speaker.isNextSlow(text)) "Écouter lentement" else "Écouter")
            }

        // speak() checks the language again, so Listen works as soon as the voice is installed.
        JapaneseSpeaker.Status.LANGUAGE_MISSING -> Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { speaker.speak(text) }) { Text("Écouter") }
            TextButton(onClick = {
                try {
                    context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
                } catch (e: ActivityNotFoundException) {
                    // No TTS engine on this phone offers to install voice data.
                }
            }) { Text("Installer la voix japonaise") }
        }

        JapaneseSpeaker.Status.ERROR ->
            Text("La synthèse vocale n'est pas disponible sur cet appareil", color = MaterialTheme.colorScheme.error)
    }
}
