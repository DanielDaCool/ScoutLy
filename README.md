# ScoutLy

An Android app for FRC scouting teams: scouters record match data, admins assign scouting tasks, and the app turns the collected data into team stats and match predictions.

## The problem it solves

During an FRC district event a scouting team has to watch many robots across many matches and keep the data in one place. ScoutLy covers that workflow on phones. An admin assigns a scouter a specific match and team. The scouter fills in a form for it. The result is stored in Firebase and rolled up into per-team statistics that everyone can browse.

## Features

All features below are present in the source. Paths are relative to `app/src/main/java/com/example/mainapp/`.

- **Accounts and roles.** Email/password sign-up and login through Firebase Authentication. New accounts are created as scouters, and admins get a separate home screen. (`Screens/AuthenticationScreens/LoginScreen.java`, `SignupScreen.java`, `Utils/DatabaseUtils/DataHelper.java`, `Utils/DatabaseUtils/UserRole.java`)
- **Event data from The Blue Alliance.** Fetches the team list and qualification matches for an event through the TBA v3 API. (`TBAHelpers/TBAApiManager.java`, `JsonParser.java`)
- **District selection.** Events are defined in an enum covering five 2025 Israeli events: four district events and the district championship. The current district is stored locally. (`TBAHelpers/EVENTS.java`, `Utils/SharedPrefHelper.java`)
- **Scouting form.** Records a team's scoring per match: auto and teleop counts at levels L1 to L4, plus net and processor in teleop, and a climb result (high, low, failed, didn't try). It checks that the team competes at the selected event, and it needs an internet connection to save. (`Screens/FormsActivity.java`, `Utils/GamePiece.java`, `Utils/DatabaseUtils/Climb.java`)
- **Admin assignments.** An admin picks a scouter, a district, a game number and a team number. The scouter sees pending assignments, and finishing the form moves the assignment to completed. (`Screens/AdminScreens/AdminPanelActivity.java`, `Screens/ScouterMainActivity.java`, `Utils/DatabaseUtils/Assignment.java`)
- **Team statistics.** Lists teams with games played, average points, average climb, and most-scored game piece, with a per-team profile and match history. (`Screens/TeamStatsActivity.java`, `Screens/TeamProfileActivity.java`, `Utils/TeamUtils/TeamStats.java`)
- **Match list and details.** Browses the event's qualification matches and their alliances. (`Screens/GamesListActivity.java`, `Screens/GameDetailActivity.java`)
- **Match predictions.** Two tabs: pick a scheduled match, or build alliances by hand. Each side's score is the sum of its teams' average points from the stored scouting data, and the higher total is predicted to win. (`Screens/Predictions/`)
- **Connectivity checks.** Screens that need the network check for a connection first. (`Utils/InternetUtils.java`)

The UI text is in Hebrew.

## Screenshots

<!-- add screenshot: docs/screenshots/login.png -->
<!-- add screenshot: docs/screenshots/scouter-home.png -->
<!-- add screenshot: docs/screenshots/scouting-form.png -->
<!-- add screenshot: docs/screenshots/team-stats.png -->
<!-- add screenshot: docs/screenshots/admin-panel.png -->
<!-- add screenshot: docs/screenshots/prediction.png -->

## Tech stack

| Area | Detail |
|---|---|
| Language | Java 17 |
| Platform | Android, `minSdk` 24, `targetSdk` 34, `compileSdk` 35 |
| Build | Gradle (Kotlin DSL), Android Gradle Plugin 8.6.0, Google Services plugin 4.4.4 |
| UI | AndroidX AppCompat 1.7.0, Material 1.12.0, Activity 1.10.0, ConstraintLayout 2.2.0 |
| Backend | Firebase (BoM 33.7.0): Realtime Database and Authentication |
| Networking | OkHttp 4.12.0 |
| JSON | Gson 2.10.1 (the TBA parsing code uses `org.json`) |
| Tests | JUnit 4.13.2, AndroidX Test JUnit 1.2.1, Espresso 3.6.1 (declared; no test sources in the repo) |

## Build and run

Requirements: Android Studio with a JDK 17 and an Android SDK that includes API 35.

1. Clone the repo and open it in Android Studio. Let Gradle sync.
2. Firebase: create a Firebase project, enable Email/Password auth and the Realtime Database, download your own `google-services.json` into `app/` (replacing the one committed in the repo), and set the database URL in `Utils/DatabaseUtils/DataHelper.java`.
3. The Blue Alliance: get a read API key from your TBA account page and add it to `local.properties` (git-ignored):
   ```
   tbaApiKey=<your key>
   ```
   The build passes it to the app as `BuildConfig.TBA_API_KEY`.
4. Run on an emulator or device (Android 7.0 or newer).

Command line, on Windows:

```
gradlew.bat assembleDebug
```

On macOS or Linux, use `./gradlew assembleDebug`. The debug APK is written to `app/build/outputs/apk/debug/`.

## Project structure

```
app/src/main/
  AndroidManifest.xml
  java/com/example/mainapp/
    Screens/          activities: login, loading, scouter and admin home, forms, stats, games
      AdminScreens/
      AuthenticationScreens/
      Predictions/    prediction activity and its two fragments
    Adapters/         RecyclerView and ViewPager adapters
    TBAHelpers/       The Blue Alliance client, JSON parsing, event list
    Utils/            Firebase DataHelper, cache, models (Game, Team, TeamStats, Assignment), helpers
    UML.puml          class diagram source
  res/                layouts, drawables, themes
```

## Status

A school project that works end to end, but it is not production-ready. Known limits:

- Saving a scouting form requires an internet connection. An earlier offline mode was removed (see the git history).
- The Realtime Database URL is still hard-coded in `DataHelper.java`.
- Event keys and scoring values are hard-coded for the 2025 season.
- No automated tests.

## Credits and notes

Built with AI assistance. Commit messages mention Claude for parts of the code, and the Javadoc comments were generated with Gemini.

Match data comes from [The Blue Alliance](https://www.thebluealliance.com/).

No license file is included yet, so all rights are reserved by default.
