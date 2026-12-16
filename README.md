# ScoutLy

FRC scouting app for the Israeli FRC district. Native Android app that lets scouts record match data, view team stats, and manage assignments — with Firebase Auth + Realtime Database backend and The Blue Alliance (TBA) API v3 data. Hebrew RTL UI.

**Who it's for:** FRC scouting teams and competition administrators who need a mobile-first way to collect and review match scouting data during events.

---

## Badges

| | |
|---|---|
| ![Android](https://img.shields.io/badge/Android-3DDC84?style=for-the-badge&logo=android&logoColor=white) | Android native |
| ![Java](https://img.shields.io/badge/Java-007396?style=for-the-badge&logo=java&logoColor=white) | Java 17 |
| ![Firebase](https://img.shields.io/badge/Firebase-FFCA28?style=for-the-badge&logo=firebase&logoColor=black) | Auth + Realtime Database |
| ![TBA API v3](https://img.shields.io/badge/TBA%20API-v3-000000?style=for-the-badge) | The Blue Alliance |
| ![RTL / Hebrew](https://img.shields.io/badge/UI-Hebrew%20RTL-blue?style=for-the-badge) | Right-to-left UI |
| ![License](https://img.shields.io/badge/License-MIT-green?style=for-the-badge) | MIT |

---

## Features

- **Scouting forms** — record match data per team/game and submit to Firebase.
- **Team stats** — view aggregated team statistics in real time.
- **Assignments** — admins assign teams/games to scouts; scouts complete their assigned matches.
- **Admin panel** — server-side verified admin gate, user and assignment management.
- **Authentication** — email/password sign up and login via Firebase Auth (min 8-char password, digit + letter required).
- **TBA data** — fetches Israeli district teams and matches from The Blue Alliance API v3.
- **Hebrew RTL UI** — right-to-left layouts throughout.
- **Offline-safe cache** — caches teams/games/stats locally; cleared on logout.

---

## Tech stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Platform | Android (minSdk 24, targetSdk 34, compileSdk 35) |
| Auth | Firebase Authentication |
| Database | Firebase Realtime Database |
| Networking | OkHttp |
| JSON parsing | Gson, org.json |
| External API | The Blue Alliance API v3 |
| Build | Gradle (Kotlin DSL) |
| UI | AndroidX + Material, Hebrew RTL |

---

## Screenshots

No screenshots yet. Add them here:

```
assets/screenshots/
  login.png
  scouting-form.png
  team-stats.png
  admin-panel.png
```

Then reference them in this section with Markdown image links.

---

## Setup / How to run

### Prerequisites
- Android Studio (or Gradle command line)
- JDK 17
- A Firebase project with Realtime Database and Authentication enabled

### 1. Clone
```
git clone https://github.com/DanielDaCool/ScoutingAppForSchool.git
cd ScoutingAppForSchool
```

### 2. Add Firebase config
Download `google-services.json` from your Firebase project (Project settings → General → Your apps → Android app) and place it at:

```
app/google-services.json
```

This file is gitignored and must not be committed.

### 3. Add local.properties
Create `local.properties` with your Android SDK path:

```
sdk.dir=/path/to/Android/Sdk
```

This file is gitignored.

### 4. Deploy Firebase security rules
Deploy `database.rules.json` to the Firebase console (Realtime Database → Rules → Publish). These rules require authentication and enforce per-user ownership — without them, the app's security controls are not enforced server-side.

### 5. Build & run
```
./gradlew assembleDebug
```
Then install on a device/emulator, or run from Android Studio.

---

## Security notes

ScoutLy handles competition data and user accounts, so security is treated seriously:

- **Firebase RTDB rules** (`database.rules.json`): require `auth != null` for all reads/writes. `users` and `assignments` are restricted to the owning user (or an admin with `role === 'ADMIN'`).
- **Admin gate**: admin status is verified server-side by reading `users/{uid}/role` from Firebase — never trusted from client-side SharedPreferences alone.
- **IDOR protection**: form saves verify the authenticated user owns the assignment before writing; forgeable Intent extras are not trusted.
- **AuthZ**: logout clears the local cache so a shared device never leaks the previous user's data.
- **Password policy**: minimum 8 characters, must contain at least one digit and one letter.

> `google-services.json` contains your Firebase configuration and the TBA API key is in source. Do not commit `google-services.json`. Rotate any leaked keys.

---

## License

MIT License

---

Built by **Daniel DaCool** — [github.com/DanielDaCool](https://github.com/DanielDaCool)
