# KanaQuiz

Android app to learn Japanese: browse the hiragana, katakana and kanji, practise with quizzes, follow your progress and challenge another player, on the same phone or online.

Project made as a pair for the Android course at ENSSAT by Kélian Hamard (`khamard`) and Steven Gourmel (`sgourmel`).

## Work split: human / AI

| Done by hand | Done with AI |
|:---:|:---:|
| **30 %** | **70 %** |

## Download the APK

A ready-to-install APK is in the repository: [`apk/KanaQuiz.apk`](apk/KanaQuiz.apk).

To install it on a phone (Android 7.0 / API 24 or later):

1. Copy `KanaQuiz.apk` to the phone (or download it from GitHub on the phone).
2. Open it and allow the installation of apps from unknown sources when Android asks.
3. Or, with the phone plugged in and USB debugging enabled: `adb install -r apk/KanaQuiz.apk`

## Features

- **Learn the characters**: browse hiragana, katakana and kanji card by card, with their romaji, readings and meanings, and listen to them with the Japanese text to speech (pressing *Écouter* again alternates normal and slow speed).
- **Quiz**: 10 multiple-choice questions (4 answers each), with the settings chosen before starting:
  - script: hiragana, katakana or kanji;
  - question type: character → romaji, romaji → character (kana), character → meaning, meaning → character, character → reading, reading → character (kanji);
  - kanji grade: 1 to 6 (kyōiku), 8 (rest of the jōyō), 9 (jinmeiyō);
  - optional help (line of the kana, reading or meaning of the kanji) and optional *Listen* button.
- **Grade and progress**: every result is saved in a Room database; the user grade is the average score of the last 10 quizzes, shown on the home screen with a progress chart.
- **Local battle**: two players face each other on the same phone; the next question comes when both have answered.
- **Online battle**: play against a player on another phone through the course's Socket.IO server: create a room (with grade and question type) or join one from the list.

## Documentation

### Architecture

Single-activity app written in **Kotlin** with **Jetpack Compose** (Material 3) and **Navigation Compose**. The code is in `app/src/main/java/fr/enssat/kanaquiz/khamard/sgourmel/`:

| Package | Content |
|---|---|
| `data/` | Models (`Kana`, `Kanji`, `JapaneseCharacter`), JSON parsing (`CharacterParser`), loading (`CharacterRepository`), Room database (`KanaQuizDatabase`, `QuizResult`, `QuizResultDao`) |
| `quiz/` | Quiz model and settings (`Quiz`), random quiz generation (`QuizGenerator`), grade computation (`GradeCalculator`) |
| `tts/` | `JapaneseSpeaker`: wrapper around Android's `TextToSpeech` in Japanese |
| `battle/` | `BattleServer` (login + Socket.IO connection) and `BattleProtocol` (JSON messages of the battle protocol) |
| `ui/` | Screens and ViewModels: `HomeScreen`, `KanaQuizScreen` (browse), `QuizSettingsScreen`, `QuizScreen` / `QuizViewModel`, `ProgressScreen`, `BattleScreen` / `BattleViewModel`, `RemoteBattleScreen` / `RemoteBattleViewModel`; navigation in `KanaQuizApp` |

### Data

- **Kana**: bundled with the app in `app/src/main/res/raw/kana_data.json`.
- **Kanji**: downloaded once from [davidluzgouveia/kanji-data](https://github.com/davidluzgouveia/kanji-data), then kept in a cache file in the app's internal storage (`kanji_cache.json`). An Internet connection is needed the first time kanji are opened.
- **Results**: table `quiz_results` of the Room database `kanaquiz_database` (date, script, question type, grade, help, right answers).

### Grade computation

- Score of a quiz = quiz grade × (right answers / questions), × 0.8 if help was enabled. Kana quizzes are grade 1.
- User grade = average score of the last 10 quizzes (sliding window), so it follows the current level of the user.

### Online battle

- The app logs in to the server (`POST /auth/login`) with its application id and a `clientSecret`, then opens a Socket.IO connection with the received token.
- Messages follow the battle protocol of the course (`join`, `joinACK`, `ready`, `start_game`, `send_question`, `submit_answer`, `end_question`, `end_game`, `leave`). The player who created the room is the host: he generates the questions and counts the points.
- Messages are sent at least 300 ms apart, because the server rejects messages sent too fast.

### Main libraries

AndroidX Core, Lifecycle / ViewModel, Activity Compose, Compose BOM + Material 3, Navigation Compose, Room (with KSP), Socket.IO client. Versions are in `gradle/libs.versions.toml`.

## Build and run

### Requirements

- A recent **Android Studio** (the project uses AGP 9.4, Gradle 9.6 and `compileSdk` 37, installed through the SDK Manager).
- A JDK: Gradle downloads the one it needs (toolchain) on the first build.
- An Android phone or emulator running **Android 7.0 (API 24)** or later, with a **Japanese text-to-speech voice** installed for the *Listen* buttons (the app offers to install it).

### Configuration

`local.properties` (at the root of the project, not in git) must contain the SDK path, which Android Studio writes itself, and the secret of the battle server:

```properties
sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
battle.clientSecret=<clientSecret of the battle server>
```

Without `battle.clientSecret` the app builds and works, but the online battle cannot connect.

### With Android Studio

1. *File → Open* and select the `KanaQuiz` folder, then wait for the Gradle sync.
2. Choose a device (phone with USB debugging, or an emulator) and press **Run ▶** (configuration `app`).

### From the command line

On Windows use `gradlew.bat`, on Linux / macOS `./gradlew`:

```bash
# Build the debug APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleDebug

# Build and install it on the plugged-in device
./gradlew installDebug

# Unit tests
./gradlew test

# Instrumented tests (needs a device or an emulator)
./gradlew connectedAndroidTest
```

`FakeResultsTest` writes fake quiz results in the database to check the grade and the progress chart; run `CleanFakeResultsTest` to delete them.

### Update the APK of the repository

The release build is optimized with R8 and must be signed:

1. *Build → Generate Signed App Bundle or APK… → APK*, choose (or create) a keystore, variant `release`. Never commit the keystore.
2. Copy `app/release/app-release.apk` to `apk/KanaQuiz.apk`.

For a quick test, the debug APK (`./gradlew assembleDebug`) can be copied instead: it is signed with the debug key.
