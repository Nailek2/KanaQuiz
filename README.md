# KanaQuiz

Application Android pour apprendre le japonais. Elle permet de parcourir les hiragana, les katakana et les kanji, s'entraîner avec des quiz, suivre sa progression et défier un autre joueur, sur le même téléphone ou en ligne.

Projet réalisé en binôme pour le cours d'Android de l'ENSSAT par Kélian Hamard et Steven Gourmelon.

## Répartition du travail : humain / IA

| | Nous | IA |
|---|:---:|:---:|
| Écriture du code | faible | **l'essentiel** |
| Choix et décisions | **l'essentiel** | propositions |
| Vérification et tests sur téléphone | **oui** | oui |
| Protocole de battle (comité) | **oui** | — |

### Comment nous avons utilisé l'IA

Nous avons utilisé Claude Code pour écrire une grande partie du code, tout en gardant la main sur la démarche.

- **Étape par étape.** Chaque TP a été découpé en petites étapes, avec une seule fonctionnalité à la fois, par exemple le modèle de données du quiz, puis le générateur, puis l'écran, puis la base Room. Avant de commencer, l'IA devait relever ce qui n'était pas précisé dans l'énoncé et nous poser ses questions, et c'est nous qui avons tranché.
- **Validation au fur et à mesure.** Après chaque étape, l'IA expliquait chaque ajout, modification et suppression. Nous relisions, testions sur le téléphone, puis validions avant de passer à l'étape suivante, sans enchaîner les étapes à l'aveugle.
- **Relecture du code.** Tout le code a été lu par nous, et rien n'a été envoyé sur git sans avoir été relu au préalable. Nous n'avons jamais poussé de code généré sans le regarder. Nous avons aussi imposé un style lisible (accolades partout, pas de raccourcis sur une seule ligne, peu de commentaires) afin de pouvoir le comprendre et l'expliquer.
- **Nos décisions.** Nous avons choisi une interface en français avec du code en anglais, aucun émoji, des kanji de grade supérieur ou égal à `g` comme dans l'énoncé, une battle locale où la question suivante arrive quand les deux joueurs ont répondu, un pseudo saisi par le joueur et la valeur `"draw"` en cas d'égalité. Le protocole de la battle en ligne a été décidé avec les autres groupes en comité de standardisation.
- **Problèmes trouvés en vérifiant.** Nous avons relevé deux bonnes réponses possibles pour じ et ぢ (même romaji `ji`), la limite de débit du serveur (« Rate limit exceeded »), le serveur qui nous renvoie nos propres messages, la battle locale où les 4 réponses ne tenaient pas dans une moitié d'écran et le plantage de l'APK release causé par R8.
- **Sécurité.** Le `clientSecret` du serveur reste dans `local.properties`, en dehors de git, et nous avons vérifié qu'il n'apparaît dans aucun commit.

## Télécharger l'APK

L'APK signé, prêt à installer, est généré dans [`app/release/app-release.apk`](app/release/app-release.apk).

Pour l'installer sur un téléphone (Android 7.0 / API 24 ou plus récent) :

1. Copier `app-release.apk` sur le téléphone (ou le télécharger depuis GitHub sur le téléphone).
2. L'ouvrir et autoriser l'installation d'applications de sources inconnues quand Android le demande.
3. Ou, avec le téléphone branché et le débogage USB activé : `adb install -r app/release/app-release.apk`

## Fonctionnalités

- **Apprendre les caractères** : parcourir les hiragana, les katakana et les kanji carte par carte, avec leur romaji, leurs prononciations et leurs sens, et les écouter avec la synthèse vocale japonaise (appuyer de nouveau sur *Écouter* alterne la vitesse normale et la vitesse lente).
- **Quiz** : 10 questions à choix multiples (4 réponses chacune), avec les paramètres choisis avant de commencer :
  - écriture : hiragana, katakana ou kanji ;
  - type de question : caractère → romaji, romaji → caractère (kana), caractère → sens, sens → caractère, caractère → prononciation, prononciation → caractère (kanji) ;
  - grade des kanji : 1 à 6 (kyōiku), 8 (reste des jōyō), 9 (jinmeiyō) ;
  - aide facultative (ligne du kana, prononciation ou sens du kanji) et bouton *Écouter* facultatif.
- **Grade et progression** : chaque résultat est enregistré dans une base de données Room ; le grade de l'utilisateur est la moyenne des scores de ses 10 derniers quiz, affichée sur l'écran d'accueil avec un graphique de progression.
- **Battle locale** : deux joueurs face à face sur le même téléphone ; la question suivante arrive quand les deux ont répondu.
- **Battle en ligne** : jouer contre un joueur sur un autre téléphone grâce au serveur Socket.IO du cours, en créant une room (avec le grade et le type de question) ou en rejoignant une room de la liste.

## Documentation

### Architecture

Application à une seule activité, écrite en **Kotlin** avec **Jetpack Compose** (Material 3) et **Navigation Compose**. Le code se trouve dans `app/src/main/java/fr/enssat/kanaquiz/khamard/sgourmel/` :

| Package | Contenu |
|---|---|
| `data/` | Modèles (`Kana`, `Kanji`, `JapaneseCharacter`), lecture du JSON (`CharacterParser`), chargement (`CharacterRepository`), base de données Room (`KanaQuizDatabase`, `QuizResult`, `QuizResultDao`) |
| `quiz/` | Modèle et paramètres du quiz (`Quiz`), génération aléatoire des quiz (`QuizGenerator`), calcul du grade (`GradeCalculator`) |
| `tts/` | `JapaneseSpeaker` : surcouche du `TextToSpeech` d'Android en japonais |
| `battle/` | `BattleServer` (connexion + liaison Socket.IO) et `BattleProtocol` (messages JSON du protocole de battle) |
| `ui/` | Écrans et ViewModels : `HomeScreen`, `KanaQuizScreen` (parcours), `QuizSettingsScreen`, `QuizScreen` / `QuizViewModel`, `ProgressScreen`, `BattleScreen` / `BattleViewModel`, `RemoteBattleScreen` / `RemoteBattleViewModel` ; navigation dans `KanaQuizApp` |

### Données

- **Kana** : fournis avec l'application dans `app/src/main/res/raw/kana_data.json`.
- **Kanji** : téléchargés une seule fois depuis [davidluzgouveia/kanji-data](https://github.com/davidluzgouveia/kanji-data), puis gardés dans un fichier de cache dans le stockage interne de l'application (`kanji_cache.json`). Une connexion Internet est nécessaire la première fois qu'on ouvre les kanji.
- **Résultats** : table `quiz_results` de la base Room `kanaquiz_database` (date, écriture, type de question, grade, aide, bonnes réponses).

### Calcul du grade

- Score d'un quiz = grade du quiz × (bonnes réponses / questions), × 0,8 si l'aide était activée. Les quiz de kana sont de grade 1.
- Grade de l'utilisateur = moyenne des scores des 10 derniers quiz (fenêtre glissante) ; il suit donc le niveau actuel de l'utilisateur.

### Battle en ligne

- L'application se connecte au serveur (`POST /auth/login`) avec son identifiant d'application et un `clientSecret`, puis ouvre une connexion Socket.IO avec le jeton reçu.
- Les messages suivent le protocole de battle du cours (`join`, `joinACK`, `ready`, `start_game`, `send_question`, `submit_answer`, `end_question`, `end_game`, `leave`). Le joueur qui a créé la room est le host, c'est lui qui génère les questions et compte les points.
- Les messages sont envoyés à au moins 300 ms d'intervalle, car le serveur refuse les messages envoyés trop vite.

### Principales bibliothèques

AndroidX Core, Lifecycle / ViewModel, Activity Compose, Compose BOM + Material 3, Navigation Compose, Room (avec KSP), client Socket.IO. Les versions sont dans `gradle/libs.versions.toml`.

## Compiler et lancer

### Prérequis

- Un **Android Studio** récent (le projet utilise AGP 9.4, Gradle 9.6 et `compileSdk` 37, à installer avec le SDK Manager).
- Un JDK, que Gradle télécharge lui-même (toolchain) à la première compilation.
- Un téléphone ou un émulateur Android sous **Android 7.0 (API 24)** ou plus récent, avec une **voix japonaise de synthèse vocale** installée pour les boutons *Écouter* (l'application propose de l'installer).

### Configuration

`local.properties` (à la racine du projet, hors de git) doit contenir le chemin du SDK, qu'Android Studio écrit lui-même, et le secret du serveur de battle :

```properties
sdk.dir=C\:\\Users\\<vous>\\AppData\\Local\\Android\\Sdk
battle.clientSecret=<clientSecret du serveur de battle>
```

Sans `battle.clientSecret`, l'application compile et fonctionne, mais la battle en ligne ne peut pas se connecter.

### Avec Android Studio

1. *File → Open* et sélectionner le dossier `KanaQuiz`, puis attendre la synchronisation Gradle.
2. Choisir un appareil (téléphone avec le débogage USB, ou émulateur) et appuyer sur **Run ▶** (configuration `app`).

### En ligne de commande

Sous Windows, utiliser `gradlew.bat` ; sous Linux / macOS, `./gradlew` :

```bash
# Compiler l'APK de debug -> app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleDebug

# Le compiler et l'installer sur l'appareil branché
./gradlew installDebug

# Tests unitaires
./gradlew test

# Tests instrumentés (il faut un appareil ou un émulateur)
./gradlew connectedAndroidTest
```

`FakeResultsTest` écrit de faux résultats de quiz dans la base de données pour vérifier le grade et le graphique de progression ; lancer `CleanFakeResultsTest` pour les supprimer.

### Générer l'APK signé

La version release est optimisée avec R8 et doit être signée :

1. *Build → Generate Signed App Bundle or APK… → APK*, choisir (ou créer) un keystore, variante `release`. Ne jamais commiter le keystore.
2. L'APK signé est généré dans `app/release/app-release.apk`.

Pour un test rapide, on peut utiliser à la place l'APK de debug (`./gradlew assembleDebug`), qui est signé avec la clé de debug.
