# Security Review — Attack Surface & Data Security
**App:** ScoutLy (`com.example.mainapp`)  
**Repo:** `/home/daniel/dev/ScoutingAppForSchool`  
**Scope:** Source-code review only (static analysis). No APK built/instrumented, no live Firebase instance probed.  
**Method:** Read `AndroidManifest.xml`, `build.gradle*` files, `google-services.json`, all Java sources, layouts, and values. No source was modified.

---

## Summary

ScoutLy is an FRC scouting app with two roles (Scouter, Admin). It uses Firebase Authentication (email/password) + Firebase Realtime Database for cloud data, The Blue Alliance (TBA) API v3 for match/team data, and SharedPreferences for the local session. The app is a thin client: nearly every authorization decision (who is admin, what a user may read/write) is enforced **only inside the app**, not by Firebase Realtime Database rules. Because the Database rules file is not present in the repository, the server-side authorization posture cannot be verified from source; if the rules are permissive (or default), the issues below become directly exploitable over the network.

Highest-risk findings:
1. **TBA API key hardcoded in source and in `strings.xml`** — exfiltratable from the APK (no code minification).
2. **Client-side-only role enforcement** — admin status is read from unencrypted SharedPreferences and can be spoofed on a rooted device.
3. **No Firebase Realtime Database rules file in the repo** — server-side read/write authorization for users, teams, and assignments cannot be confirmed; likely wide open or default-locked.
4. **IDOR vector** — assignments and all users are read by `userId`/`path` with no ownership check visible in code; exploitable if DB rules allow it.
5. **Sensitive session data stored unencrypted in SharedPreferences** with `allowBackup="true"`.

Each finding below lists severity, location, description, attack path, impact, and fix.

---

## Firebase / Authentication Inventory

| Item | Value / Observation | File |
|---|---|---|
| Firebase project | `scoutingapp-7bb4e` (number `742321552421`) | `google-services.json` |
| Database URL | `https://scoutingapp-7bb4e-default-rtdb.europe-west1.firebasedatabase.app` | `DataHelper.java:39` |
| Firebase API key (web) | `AIzaSyBp3ylaOtxNOWVT8EuoFyjYPXv0UD1HltU` | `google-services.json:18` |
| Android app ID | `1:742321552421:android:c46ac17d4efc4604db13cc` | `google-services.json:10` |
| Package name | `com.example.mainapp` | `google-services.json:12` |
| Firebase Auth providers | Email/password only. No anonymous, no phone, no social seen. | `DataHelper.java:90-152` |
| Registration | Open to anyone; min password length 6, no complexity. | `SignupScreen.java:60-63` |
| Password reset / MFA | Not implemented. | — |
| Database rules file | **Not present in repository.** Rules live only in Firebase console. | — |
| TBA API v3 key | `GagyYX9zQGMokeKeZ21B1Ze5Wu0L1yT99J6Z9bQPjnW8ry2IqWYTPUSgumqy3YZV` | `TBAApiManager.java:31`, `strings.xml:3` |
| TBA base URL | `https://www.thebluealliance.com/api/v3` (HTTPS) | `TBAApiManager.java:32` |
| Tables/paths used | `users`, `teams`, `assignments/<userId>/<district>/pending\|completed/<key>` | `Constants.java:13-16`, `DataHelper.java:213-216` |

Database collections and their meaning:
- `users/<uid>` — `User` {fullName, email, role(ADMIN|SCOUTER), userId}
- `teams/<teamNumber>` — `TeamStats` {team, allGames[TeamAtGame]}
- `assignments/<userId>/<districtEventKey>/pending\|completed/<game>-<team>` — `Assignment` {gameNumber, teamNumber, key}

---

## Findings

### F1 — TBA API key hardcoded in source and resources (High)

**Location:**
- `app/src/main/java/com/example/mainapp/TBAHelpers/TBAApiManager.java:31`
- `app/src/main/res/values/strings.xml:3`

**Description:**
The TBA v3 API key `GagyYX9zQGMokeKeZ21B1Ze5Wu0L1yT99J6Z9bQPjnW8ry2IqWYTPUSgumqy3YZV` is a plain `static final String` in `TBAApiManager` and is duplicated as a string resource. Release builds disable code minification (`isMinifyEnabled = false`, `app/build.gradle.kts:22`) and ship no ProGuard obfuscation, so the key is recoverable by anyone who obtains the APK (e.g. `strings` on the APK or dex decompilation).

**How to reproduce / attack:**
1. Obtain the APK.
2. Run `strings`/`apktool`/`jadx` and locate the key literal.
3. Use the key against `https://www.thebluealliance.com/api/v3/...` to consume the project's TBA quota, enumerate TBA data under the project's identity, or cause rate-limiting of the legitimate app.

**Impact:**
- TBA quota exhaustion / rate limiting for legitimate users.
- Abuse of the TBA key tied to this project; possible TBA account-level action against the key.
- Confirms that secrets are trivially extractable (sets precedent for any future secrets).

**Recommended fix:**
- Remove the key from source/resources. The correct long-term fix is a thin backend that proxies TBA requests so the key never ships in the client.
- Short-term: enable ProGuard/R8 minification in release and obfuscate string constants, understanding this is only obscurity, not a boundary.

---

### F2 — Firebase Realtime Database rules not present; server-side authZ unverifiable (Critical)

**Location:**
- No `database.rules.json` / `firestore.rules` file anywhere in the repo.
- Data paths are defined in `app/src/main/java/com/example/mainapp/Utils/Constants.java:13-16` and accessed in `DataHelper.java`.

**Description:**
The app reads/writes `users`, `teams`, and `assignments` directly from the Android client via `FirebaseDatabase`. Authorization for those operations is enforced only by the Firebase Realtime Database rules, which are configured in the Firebase console and are **not checked into this repository**. The client code performs no server-independent authorization (it trusts `SharedPrefHelper.isAdmin()` and `userId`, both client-controlled). Because the rules file is absent, we cannot confirm whether reads/writes are gated on `auth != null` or ownership.

**How to reproduce / attack (if rules are permissive or default-locked-open):**
1. Discover the Database URL (`...firebasedatabase.app`, visible in `DataHelper.java:39` and `google-services.json`).
2. Issue REST requests to `https://scoutingapp-7bb4e-default-rtdb.europe-west1.firebasedatabase.app/users.json` or `/assignments.json` (with no auth token).
3. If rules allow unauthenticated read/write: enumerate all users, read every scouter's assignments, overwrite team stats, or inject assignments for any user.

**Impact:**
- Complete compromise of data confidentiality and integrity if rules are open: all user accounts, all team scouting data, all assignments readable/writable by anyone on the internet.
- Even if rules are locked (`auth != null`), the absence of the rules file from version control means changes are untracked and the intended policy is unknown.

**Recommended check:**
- Log into the Firebase console → Realtime Database → Rules and export the current rules.
- Add a `database.rules.json` to the repo (e.g. `app/database.rules.json`) and keep it in sync with the console.

**Recommended fix (rules):**
```json
{
  "rules": {
    "users": {
      "$uid": {
        ".read": "auth != null && auth.uid === $uid",
        ".write": "auth != null && auth.uid === $uid"
      }
    },
    "teams": {
      "$teamId": {
        ".read": "auth != null",
        ".write": "auth != null && token.admin === true"
      }
    },
    "assignments": {
      "$userId": {
        ".read": "auth != null && auth.uid === $userId",
        ".write": "auth != null && auth.uid === $userId"
      }
    }
  }
}
```
(Admin writes to `teams`/`assignments` should be gated on a Firebase Auth custom claim `admin`, not on client-side `SharedPrefHelper`.)

---

### F3 — Client-side-only admin enforcement; role spoofable via SharedPreferences (High)

**Location:**
- `app/src/main/java/com/example/mainapp/Utils/SharedPrefHelper.java:139-148` (`getRole`, `isAdmin`)
- `app/src/main/java/com/example/mainapp/Screens/AdminScreens/AdminMainActivity.java:79` (`if(!SharedPrefHelper...isAdmin())`)
- `app/src/main/java/com/example/mainapp/Screens/AdminScreens/AdminPanelActivity.java`

**Description:**
`isAdmin()` returns true when `SharedPreferences` key `role` equals `ADMIN`. That preference is written by `LoginScreen` after login from `user.getRole()` (from Firebase/Auth response) and saved by `SharedPrefHelper.saveUser(...)`. On a rooted device (or via `adb backup`/`adb shell run-as`), the `MainAppPreferences.xml` file can be edited to set `role` to `ADMIN`, bypassing the admin gate. There is no server-side verification of the admin claim (e.g. Firebase Auth custom claim checked against the DB).

**How to reproduce / attack:**
1. Root the device or obtain a backup (`adb backup com.example.mainapp` — enabled by `allowBackup="true"`).
2. Extract `shared_prefs/MainAppPreferences.xml`.
3. Edit `<string name="role">ADMIN</string>`, restore backup, relaunch.
4. The app shows "🔑 Admin" and grants access to `AdminPanelActivity` (view all scouters, create assignments).

**Impact:**
- Privilege escalation from Scouter to Admin.
- Admin can read all user accounts (`getAllUsers`) and create assignments for any scouter.

**Recommended fix:**
- Store the admin flag as a Firebase Auth **custom claim** and verify it against Firebase (or in DB rules) rather than trusting a client-side preference.
- At minimum, treat `isAdmin()` as UI hint only; enforce authorization in Database rules on `auth.token.admin === true`.

---

### F4 — IDOR: assignments and users read by userId/path with no ownership enforcement in client (High)

**Location:**
- `app/src/main/java/com/example/mainapp/Utils/DatabaseUtils/DataHelper.java:178-199` (`getAllUsers`)
- `app/src/main/java/com/example/mainapp/Utils/DatabaseUtils/DataHelper.java:246-289` (`getPendingAssignments`, `listenToPendingAssignments`)
- `app/src/main/java/com/example/mainapp/Utils/DatabaseUtils/DataHelper.java:218-227` (`saveAssignment`)

**Description:**
`getAllUsers()` reads the entire `users` node. `getPendingAssignments(userId, district)` and `listenToPendingAssignments(userId, district)` read `assignments/<userId>/<district>/pending`. `saveAssignment` writes under `assignments/<userId>/...`. The caller supplies `userId` from `SharedPrefHelper.getUserId()` — client-controlled. There is no check that the calling user owns the `userId` they are reading/writing. If Database rules allow the request, a scouter can read another scouter's pending/completed assignments or enumerate every user account.

**How to reproduce / attack (if DB rules permit cross-user access):**
1. Log in as Scouter A; capture `userId_A`.
2. Modify the app (or call the Database REST API with Scouter A's Firebase ID token) to request `assignments/<userId_B>/<district>/pending.json` for a different scouter B.
3. If rules allow `auth.uid !== $userId` reads, Scouter A receives B's assignments.

Likewise `getAllUsers.json` returns every user's email/fullName/role to any authenticated client.

**Impact:**
- Cross-user reading of assignments (who is assigned to which team/match) — privacy leak and competitive-intelligence leak in an FRC context.
- Enumeration of all user accounts (emails, names, roles).

**Recommended fix:**
- Enforce ownership in Database rules: `.read`/`.write` on `assignments/$userId/...` only when `auth.uid === $userId`.
- Restrict `getAllUsers` to admin callers (custom claim) in rules; do not expose the full users list to every scouter.

---

### F5 — Weak password policy and open registration (Medium)

**Location:**
- `app/src/main/java/com/example/mainapp/Screens/AuthenticationScreens/SignupScreen.java:60-63` (min 6 chars)
- `app/src/main/java/com/example/mainapp/Screens/AuthenticationScreens/LoginScreen.java` (no rate-limiting visible)

**Description:**
Registration is open to anyone with an email address. Password policy is a single client-side check: length ≥ 6. No complexity requirements, no password-breach check, no account lockout, no MFA, no email verification shown. Enforcement relies on Firebase Auth; the app adds no client-side rate limiting on login attempts.

**How to reproduce / attack:**
1. Register many accounts with weak passwords.
2. Perform offline/online password guessing against known or enumerated emails (login responses distinguish "User not found" vs "Wrong password" — `LoginScreen.java:88-93`, enabling user enumeration).
3. No lockout slows brute force.

**Impact:**
- Credential stuffing / brute-force account takeover.
- User enumeration via differentiated login error messages.

**Recommended fix:**
- Require stronger passwords (length + complexity) and generic login failure messages ("Invalid email or password") to prevent enumeration.
- Enable Firebase Auth account-protection / rate limiting; consider email verification and optional MFA.
- Consider invite-only or admin-approved registration rather than open sign-up.

---

### F6 — Session data stored unencrypted in SharedPreferences; backup enabled (Medium)

**Location:**
- `app/src/main/java/com/example/mainapp/Utils/SharedPrefHelper.java:48-55` (stores `full_name`, `email`, `user_id`, `role`, `is_logged_in`)
- `app/src/main/AndroidManifest.xml:10` (`android:allowBackup="true"`)
- `app/src/main/res/xml/backup_rules.xml` and `data_extraction_rules.xml` are effectively empty (no excludes).

**Description:**
After login, the app writes email, Firebase `userId`, role, full name, and login flag into `MainAppPreferences.xml` (`MODE_PRIVATE`). `allowBackup="true"` means `adb backup` can pull the app's private data (including SharedPreferences) without root on many devices. The backup rules file contains no exclusions, so the preferences file is included.

**How to reproduce / attack:**
1. `adb backup -noapk com.example.mainapp -f backup.ab` (or use a rooted device to read `/data/data/com.example.mainapp/shared_prefs/MainAppPreferences.xml`).
2. Extract and read `email`, `user_id`, `role`.

**Impact:**
- Session hijacking: an attacker with the backup/XML can learn the user's email, userId, and role, and (combined with F3) elevate to admin.
- On a rooted device, any app or process can read the preferences.

**Recommended fix:**
- Set `android:allowBackup="false"` in the manifest.
- Add `<exclude domain="sharedpref" path="."/>` (or exclude the specific file) to `backup_rules.xml` / `data_extraction_rules.xml`.
- Migrate to `EncryptedSharedPreferences` (AndroidX Security) for email/userId/role; do not persist auth tokens here (Firebase Auth handles its own token cache).

---

### F7 — No certificate pinning; no Network Security Config (Medium)

**Location:**
- `app/src/main/java/com/example/mainapp/TBAHelpers/TBAApiManager.java:34-37` (plain `new OkHttpClient()`)
- `app/src/main/AndroidManifest.xml` (no `android:networkSecurityConfig` attribute)

**Description:**
TBA API calls and Firebase calls use a default `OkHttpClient` with the platform trust store. There is no `CertificatePinner`, no custom `hostnameVerifier`, and no `networkSecurityConfig` pinning for `thebluealliance.com` or the Firebase Database URL. The TBA API key travels in the `X-TBA-Auth-Key` header over TLS.

**How to reproduce / attack:**
1. Convince the user to install a malicious CA certificate (or use a rooted device with a user-installed CA).
2. Intercept TLS via a MITM proxy (e.g. Burp Suite) and capture the TBA key from the `X-TBA-Auth-Key` header and any Firebase payloads.

**Impact:**
- TBA key exfiltration (compounding F1).
- Potential interception/modification of Firebase data in transit if a rogue CA is trusted.

**Recommended fix:**
- Add `CertificatePinner` pinning the public key of `thebluealliance.com` and the Firebase Database host.
- Declare `android:networkSecurityConfig` with `cleartextTrafficPermitted="false"` and pinning for the app's domains.

---

### F8 — `usesCleartextTraffic` not explicitly declared (Low)

**Location:**
- `app/src/main/AndroidManifest.xml` — `<application>` tag has no `android:usesCleartextTraffic`.

**Description:**
On `targetSdk=34`, the default is `false`, so cleartext is blocked by default. However, it is not explicitly declared, so the intent is not documented and a future lowering of `targetSdk` could silently re-enable cleartext.

**How to reproduce / attack:**
N/A (configuration hygiene).

**Impact:**
- Risk of accidental cleartext HTTP if `targetSdk` is lowered or a WebView/legacy connection is added.

**Recommended fix:**
- Add `android:usesCleartextTraffic="false"` to `<application>` and keep `targetSdk` current.

---

### F9 — Last-write-wins race on TeamStats (Medium — data integrity)

**Location:**
- `app/src/main/java/com/example/mainapp/Utils/DatabaseUtils/DataHelper.java:298-301` (`createTeamStats` → `setValue`)
- `app/src/main/java/com/example/mainapp/Utils/DatabaseUtils/DataHelper.java:376-378` (`replace` → `setValue`)
- `app/src/main/java/com/example/mainapp/Screens/FormsActivity.java:180-195` (`persistToFirebase` reads stats then `replace`s the whole `TeamStats` object)

**Description:**
`FormsActivity` reads a team's `TeamStats`, appends a new `TeamAtGame`, then writes the whole object back with `setValue`/`replace`. If two scouters submit scouting for the same team at the same time, the second write overwrites the first (lost update). There is no Firebase transaction (`runTransaction`) or atomic merge.

**How to reproduce / attack:**
1. Two scouters open the same team's form for the same match.
2. Both submit; the later `setValue` wins and the earlier scouting entry is lost.

**Impact:**
- Data loss / integrity loss for scouting records. Not a confidentiality issue, but affects the correctness of predictions/stats.

**Recommended fix:**
- Use `FirebaseDatabase.runTransaction` on the team node, or write each game as a child under `teams/<team>/games/<gameId>` and aggregate server-side / via Cloud Function.

---

### F10 — No code minification in release; attack surface easier to reverse (Low)

**Location:**
- `app/build.gradle.kts:22` (`isMinifyEnabled = false`)

**Description:**
Release builds ship with full symbol names and plain string literals. Combined with F1 (hardcoded TBA key) and the embedded Firebase project/config, an attacker can fully reverse the API paths, data model, and logic.

**Impact:**
- Easier exploitation of F1–F4; key and endpoint extraction is trivial.

**Recommended fix:**
- Set `isMinifyEnabled = true` with a `proguard-rules.pro` that keeps Firebase/OkHttp entry points but obfuscates application classes.

---

### F11 — minSdk 24 (Android 7.0) is end-of-life (Low — informational)

**Location:**
- `app/build.gradle.kts:12` (`minSdk = 24`)

**Description:**
Android 7.0 (API 24) no longer receives security patches from Google. Devices on API 24 lack modern TLS/root-detection/backup protections.

**Impact:**
- Users on old devices run known-vulnerable platform components.

**Recommended fix:**
- Raise `minSdk` to a supported version (e.g. API 24 → 26 or higher) if device coverage allows.

---

### F12 — Team names from TBA rendered in UI (Low — informational / XSS-adjacent)

**Location:**
- `TeamProfileActivity.java:97` (`tvTeamName.setText(team.getTeamName())`)
- `TeamStatsAdapter.java:65-66`

**Description:**
Team nicknames come from the TBA API and are placed into `TextView.setText(...)`. `TextView` does not render HTML by default, so there is no stored XSS in the normal UI. This is noted for completeness if a WebView or HTML-capable view is ever added.

**Recommended fix:**
- If HTML rendering is ever introduced, escape/validate team names.

---

### Observations that are NOT findings (defense in place)

- All network calls to Firebase and TBA use **HTTPS**.
- Only `LoginScreen` is `android:exported="true"`; all other activities are `exported="false"` (no exposed activity hijack via intent).
- No exported services/receivers/providers declared.
- Permissions are limited to `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`.
- Form input is range-checked (team number 0–12000; game-piece counts 0–12) in `FormsActivity.java:110-113, 312-315`.
- `minifyEnabled` off and no pinning are weaknesses, but TLS itself is used.

---

## Assumptions

1. The Firebase Realtime Database rules file is genuinely absent from the repository; server-side authorization could not be reviewed and is assumed to be either default or unknown. Findings F2–F4 are conditional on rules being permissive; if rules are strict and tied to Firebase Auth custom claims, their exploitability drops, but the client-side trust issues (F3, F6) remain.
2. Firebase Authentication is email/password only; no anonymous or social providers are configured (none seen in source).
3. The hardcoded TBA key is a real v3 key (format matches TBA); it was not validated against the live TBA service.
4. `allowBackup="true"` combined with empty backup rules means SharedPreferences are includable in ADB backups on devices where backup is permitted.
5. No build artifacts (APK, signing keys) were present in the repo, so APK-side analysis (dex strings, ProGuard output) was inferred from `build.gradle.kts` rather than performed.

---

## Recommended priority order

1. Export and review Firebase Database rules; add `database.rules.json` to the repo with `auth != null` + ownership checks (addresses F2, F4).
2. Move admin authorization to Firebase Auth custom claims and enforce server-side; stop trusting `SharedPrefHelper.isAdmin()` for access control (addresses F3).
3. Remove/harden the TBA API key; enable release minification (addresses F1, F10).
4. Set `allowBackup="false"` and migrate session prefs to `EncryptedSharedPreferences` (addresses F6).
5. Add certificate pinning and `networkSecurityConfig`; explicitly disable cleartext (addresses F7, F8).
6. Harden registration/login policy and use generic failure messages (addresses F5).
7. Use Firebase transactions for TeamStats writes (addresses F9).
