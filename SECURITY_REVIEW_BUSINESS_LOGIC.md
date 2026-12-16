# SECURITY REVIEW — ScoutLy (ScoutingAppForSchool)

**Repository:** /home/daniel/dev/ScoutingAppForSchool  
**Review type:** Authorized security review — business-logic flaws, authorization bypass, UI feature enumeration, input validation, data integrity, error handling  
**Constraint honored:** No source code was modified. This report is read-and-report only.

---

## 1. Summary

ScoutLy is an Android (Java) scouting app for FRC events. Users sign up/log in with email+password via Firebase Auth, pick a district, and are routed to either a Scouter or Admin main activity based on a client-side role flag. Scouters view pending match assignments and submit scouting forms (game-piece counts L1–L4/NET/PROCESSOR, climb result, team number, game number). Admins can view all scouters and create assignments (game/team/district → scouter). Two prediction screens show team averages derived either from TBA event data (Game tab) or Firebase team averages (Manual tab).

**Overall assessment: weak.** The app trusts the client for almost every security decision: authentication session state, admin role, assignment ownership, team membership, and form submission scope are all enforced client-side only. Firebase Realtime Database appears to have no security rules in the repository, so once a user is authenticated the client can read/write any path. Several critical findings (open signup, spoofable admin role, no admin authorization gate on AdminPanelActivity, forgeable assignment submissions, prediction poisoning, embedded secrets) allow a low-privilege scouter to reach admin functions, corrupt data, and impersonate other users.

---

## 2. UI Features Enumerated

| Screen / Layout | File | Purpose | Security-relevant notes |
|---|---|---|---|
| Login screen | activity_login_screen.xml / LoginScreen.java | Email/password login; routes to district picker | Distinguishes "user not found" vs "wrong password" (user enumeration). Non-cancelable district picker. |
| Signup screen | activity_signup_screen.xml / SignupScreen.java | Open account creation (name, email, password, confirm) | Open to anyone, no invite code. Min password length 6, no complexity. "Email already in use" message (enumeration). |
| Loading screen | LoadingScreen.java | Fetches TBA teams/stats/games + Firebase team stats; bootstraps TeamStats | Routes by prefs.isAdmin() (client-side). Creates TeamStats entries for Israeli teams if missing. |
| Scouter main | activity_scouter_main.xml / ScouterMainActivity.java | Bottom nav: home/games/stats/profile. Profile panel shows "👤 Scouter", assignments list, logout | Session check = prefs.isUserLoggedIn() only (client-side). Logout = Firebase signOut + prefs.logout(). AppCache NOT cleared. |
| Admin main | activity_admin_main.xml / AdminMainActivity.java | Admin panel button; no scouting-form button | Routes non-admins to ScouterMainActivity based on client-side isAdmin(). |
| Admin panel | activity_admin_panel.xml / AdminPanelActivity.java | Scouter list (RV), assign-dialog trigger | **No admin authorization check in onCreate/onResume.** showAssignDialog lets admin assign any game/team/district to any scouter. |
| Assign dialog | dialog_assign.xml | District spinner, game EditText, team EditText | No validation that target scouter belongs to district or team exists at event. |
| Assignment item | item_assignment.xml | Row: scouter name/email, pending count, arrow | Read-only display. |
| Scouting form | activity_forms.xml / FormsActivity.java | Auto/Teleop L1–L4, NET, PROCESSOR counts; climb radio group; team number; game number; save button | Validation: teamNum 0–12000, game pieces 0–12. Non-numeric → 0. Team-membership check skipped if AppCache null. assignmentKey/districtKey/gameNumber/teamNumber passed via Intent and forgeable. completeAssignment uses prefs userId — no ownership check. onSaveSuccess called even on failure. |
| Games list | activity_games_list.xml / GamesListActivity.java | List of games; team filter EditText (0–10000) | Read-only. Team filter allows 0–10000 (FRC teams are <10000 but 0 is odd). |
| Game detail | activity_game_detail.xml / GameDetailActivity.java | Red/Blue alliance cards, 3 teams each, points, height, climb, piece breakdown | Read-only. |
| Team stats | activity_team_stats.xml / TeamStatsActivity.java | Team list sorted by average points; team filter 0–10000 | Live listener getUpdatedTeamsStats — any authenticated user can subscribe. |
| Team profile | activity_team_profile.xml / TeamProfileActivity.java | Team number/name, avg points, climb rate, games played, game history RV | Read-only. |
| Prediction screen | activity_prediction_screen.xml / PredictionScreen.java | Two tabs: Game (TBA) / Manual (Firebase averages) | Both tabs display predictions derived from submissions — poisonable. |
| Game prediction fragment | fragment_game_prediction.xml | TBA DEFAULT_EVENT + Firebase team averages | TBA data trusted; Firebase averages poisonable via bad submissions. |
| Manual prediction fragment | fragment_manual_prediction.xml | Raw team numbers, no range/validation beyond non-empty | No team-number range validation. |
| Bottom nav | bottom_nav_menu.xml | בית (home), משחקים (games), סטטיסטיקות (stats), פרופיל (profile) | RTL Hebrew labels. |
| Manifest | AndroidManifest.xml | LoginScreen exported=true (MAIN/LAUNCHER); all others exported=false; allowBackup="true"; supportsRtl="true" | allowBackup=true allows ADB backup extraction of app data incl. SharedPreferences session. |

---

## 3. Authorization Matrix (Who Can Do What)

| Action | Unauthenticated | Scouter (authenticated) | Admin (authenticated) | Notes |
|---|---|---|---|---|
| View login/signup screens | Yes | Yes | Yes | |
| Create account (open signup) | Yes | Yes | Yes | No invite code, min password 6 |
| Log in | Yes | Yes | Yes | Distinct error messages (enumeration) |
| Pick district | Yes (post-login) | Yes | Yes | Non-cancelable dialog |
| View scouting form (own assignments) | No | Yes | Yes | Via Scouter main |
| Submit scouting form for assigned match | No | Yes | Yes | No check that scouter owns the assignment |
| Submit scouting form for **any** team/game | No | **Yes** (forge Intent) | Yes | F7/F9 |
| Complete/claim another scouter's assignment | No | **Yes** | Yes | F8 — trusts prefs userId |
| View all scouters + user data | No | **Yes** (no gate) | Yes | F5 — AdminPanelActivity has no role check |
| Create assignments for any scouter | No | **Yes** (direct nav) | Yes | F5 |
| Read all teams/stats | No | Yes | Yes | No rules |
| Write/overwrite any team stats | No | **Yes** | Yes | F10 — full setValue, no ownership |
| View predictions | No | Yes | Yes | Data poisonable |
| Poison predictions with garbage submissions | No | **Yes** | Yes | F11 |
| Log out (client session only) | N/A | Yes | Yes | Server session may remain; AppCache not cleared |
| Read/write Firebase at any path | No (needs auth) | **Yes** (no rules) | **Yes** | F6 |

> Bottom line: **there is no effective server-side authorization.** A scouter can reach every admin function and modify any data path once authenticated.

---

## 4. Findings

Each finding includes: severity, location (file:line), description, how to reproduce / attack, impact, recommended fix.

---

### F1 — Open signup; anyone can create an account

- **Severity:** High
- **Location:** SignupScreen.java (account creation flow); DataHelper.java registerUser (auto-creates user, role default SCOUTER)
- **Description:** Signup is open to the public with no invite code, no admin approval, and no email verification. DataHelper.registerUser writes the new user to Firebase users/{uid} with role hardcoded to SCOUTER. There is no restriction on who may join.
- **How to reproduce:** Open the app → Signup → enter any name/email/password (min 6 chars) → account created and user is logged in, assigned district, and routed to Scouter main activity.
- **Impact:** Unrestricted user onboarding. An attacker can create unlimited accounts to enumerate data, submit bogus scouting forms, poison predictions, and probe for further flaws.
- **Fix:** Require an invite code or admin approval before account creation; or restrict signup to a known set of emails. Add email verification.

---

### F2 — Weak password policy

- **Severity:** Medium
- **Location:** SignupScreen.java (~line 60)
- **Description:** Password minimum length is 6 characters. No complexity requirements (no uppercase, digit, symbol, or length beyond 6). No password strength feedback.
- **How to reproduce:** Sign up with password "123456" or "aaaaaa" — accepted.
- **Impact:** Weak passwords are trivial to brute-force or guess, leading to account takeover and unauthorized scouting submissions.
- **Fix:** Enforce a stronger policy (e.g. min 8–12 chars with mixed case/digits/symbols) and show strength feedback. Consider rate-limiting failed attempts.

---

### F3 — User enumeration via distinct error messages

- **Severity:** Medium
- **Location:** DataHelper.java loginUser (~lines 143–147) — distinct "User not found" vs "Wrong password"; SignupScreen.java — "email already in use" message
- **Description:** Login returns different messages depending on whether the email exists. Signup reveals whether an email is already registered. This lets an attacker confirm valid emails.
- **How to reproduce:** Attempt login with a random email → "User not found". Attempt with a known email + wrong password → "Wrong password". Attempt signup with existing email → "email already in use".
- **Impact:** Email enumeration enables targeted phishing, credential stuffing against confirmed accounts, and user harvesting.
- **Fix:** Use a single generic message ("Invalid email or password") for all login failures. For signup, either avoid revealing email-existence or use a generic success message with email verification.

---

### F4 — Role/isAdmin enforced client-side only (spoofable)

- **Severity:** Critical
- **Location:** SharedPrefHelper.java isAdmin() (~line 148) reads role from SharedPreferences; DataHelper.java writes role=SCOUTER hardcoded at registration
- **Description:** The admin decision is made entirely from client-side SharedPreferences. There is no server-side role claim (no Firebase custom claim, no server-side role field checked on writes). A user with root/ADB access can edit SharedPreferences and set role=ADMIN, isLoggedIn=true.
- **How to reproduce:** Install app, log in as a normal scouter. Use ADB (`adb shell run-as com.example.mainapp shared_prefs ...`) or a rooted-device prefs editor to change the role value to ADMIN and isLoggedIn to true. Relaunch → routed to AdminMainActivity; AdminPanelActivity accessible.
- **Impact:** Complete privilege escalation. Any scouter (or anyone with physical/ADB access to the device) can become admin and manage users/assignments.
- **Fix:** Store role server-side (Firebase custom claim or a server-checked field) and validate the role on the server for admin operations. Do not trust client-side role flags for authorization.

---

### F5 — AdminPanelActivity has no authorization gate

- **Severity:** Critical
- **Location:** AdminPanelActivity.java onCreate/onResume (no role check); AdminMainActivity.java routes by client-side isAdmin() only
- **Description:** AdminPanelActivity (user management + assignment creation) performs no admin check at all. A scouter who knows the class name can launch it directly via an internal Intent and reach the full admin panel: view all scouters, read all user data, and create assignments for any scouter.
- **How to reproduce:** From ScouterMainActivity, launch AdminPanelActivity by class name (e.g. via a custom shortcut, ADB am start, or by modifying the app's own navigation). The admin panel loads with the full scouter list (getAllUsers reads the entire users table) and the assign dialog.
- **Impact:** A scouter gains admin capabilities: user enumeration, assignment creation/manipulation for any user, cross-district assignment abuse.
- **Fix:** Add a server-verified admin check at the top of AdminPanelActivity.onCreate/onResume and redirect non-admins. Better: enforce authorization server-side via security rules/custom claims.

---

### F6 — No Firebase Realtime Database security rules found

- **Severity:** Critical
- **Location:** Repository — no database.rules.json or equivalent rules file found; DataHelper.java performs unrestricted setValue/getValue on users/, teams/, assignments/
- **Description:** Once a user is authenticated via Firebase Auth, the SDK can read/write any path in the Realtime Database. There are no server-side rules enforcing that a user can only read their own data or write only their assignments/teams.
- **How to reproduce:** Authenticate as any user. Use the Firebase SDK (or REST API with the embedded API key from google-services.json/strings.xml) to read users/ or write to teams/{anyNumber} or assignments/{anyUser}/...
- **Impact:** Any authenticated user can read all user data, overwrite any team's stats, create/modify/delete any assignment, and corrupt the entire database. Combined with F4/F5 this is total data compromise.
- **Fix:** Write and deploy Firebase Realtime Database security rules that (a) require authentication, (b) restrict users/{uid} reads/writes to the owner or admins, (c) restrict assignments so a user can only write their own assignments, (d) restrict team stats so only authorized roles write, and (e) validate data shapes (ranges, types).

---

### F7 — Scouter can submit a scouting form for any team/game (assignment not enforced)

- **Severity:** High
- **Location:** FormsActivity.java (lines 65–82 extract assignmentKey/gameNumber/teamNumber/districtKey from Intent; lines 118–121 team-membership check skipped when cache null)
- **Description:** The scouting form receives assignmentKey, gameNumber, teamNumber, districtKey via Intent extras. There is no server-side check that the submitted form matches an assignment belonging to the submitting scouter, or that the scouter is assigned to that game/team/district. A scouter can forge the Intent to submit a form for any team and any game number.
- **How to reproduce:** As a logged-in scouter, launch FormsActivity with fabricated Intent extras (teamNumber=9999, gameNumber=999, districtKey=2025isde1, assignmentKey=forged) and submit the form. The form saves to Firebase without validating ownership.
- **Impact:** Scouting data integrity is destroyed — a scouter can fabricate submissions for teams they never scouted, in games they weren't assigned to, corrupting averages, predictions, and team stats.
- **Fix:** On form save, verify server-side (or via security rules) that the assignment exists, belongs to the submitting user's uid, matches the district/game/team, and is in pending state. Mark it completed only after a valid submission.

---

### F8 — completeAssignment trusts client userId; scouter can complete another's assignment

- **Severity:** High
- **Location:** FormsActivity.java completeAssignment (~lines 202–222) uses userId from prefs and assignmentDistrict from prefs
- **Description:** When completing an assignment, the app writes to assignments/{userId}/{district}/{pending|completed}/{key} using the userId taken from client-side SharedPreferences. There is no check that the scouter actually owns that assignment or that the district matches their own. A scouter can complete (or delete) another scouter's pending assignment by forging the prefs userId/district.
- **How to reproduce:** As scouter A, modify SharedPreferences userId to scouter B's uid and district to B's district. Call completeAssignment for one of B's pending keys. B's assignment is moved to completed (or removed) under A's identity.
- **Impact:** Assignment hijacking — a scouter can claim credit for another's work, hide assignments, or block others from completing their assigned matches. Distorts workload and scouting coverage.
- **Fix:** Store the assignment owner server-side and verify the submitting uid matches the assignment's owner uid before moving it to completed. Validate district against the user's assigned district from the server.

---

### F9 — Team-membership validation skipped when AppCache is null/empty

- **Background:** TeamsAtEvent is populated from TBA during LoadingScreen. If the cache is null or empty, FormsActivity skips the check that the submitted team number belongs to the event.
- **Severity:** Medium
- **Location:** FormsActivity.java (~lines 117–121): `if (teamsAtEvent != null && !teamsAtEvent.isEmpty()) { ... check ... }` — when null/empty the check is bypassed entirely
- **Description:** When AppCache.teamsAtEvent hasn't loaded (e.g. offline, TBA request failed, or cache cleared), the app accepts any team number in the 0–12000 range without confirming the team actually competes at the selected district event.
- **How to reproduce:** Force AppCache.teamsAtEvent to be null/empty (airplane mode during load, or clear cache). Submit a form for a team number that is not at the event (e.g. 99999 within range, or a non-Israeli team). The submission is accepted.
- **Impact:** Invalid/phantom team submissions pollute team stats and predictions. Combined with F7, an attacker can submit forms for arbitrary teams not at the event.
- **Fix:** Always validate team membership against a server-authoritative list before accepting a form. Fail closed (reject the submission) when the team list is unavailable instead of skipping the check.

---

### F10 — Team stats overwritten with full setValue; no ownership check; race conditions

- **Severity:** High
- **Location:** DataHelper.java replace() (~lines 376–378) and persistToFirebase/createTeamStats (~lines 178–195) use setValue / full overwrite of TeamStats
- **Description:** Team stats are written as a complete object overwrite (setValue). Any authenticated user can write any team's stats. There is no per-field merge, no versioning, and no ownership check. Concurrent submissions for the same team cause lost updates (last write wins).
- **How to reproduce:** Two scouters submit forms for the same team at the same time. The second submission's setValue overwrites the first, losing the first scouter's data. Alternatively, as any authenticated user, write teams/{arbitraryNumber} with fabricated stats.
- **Impact:** Data loss from race conditions; fabricated team stats; corrupted averages feeding the prediction screens; no audit trail of who changed what.
- **Fix:** Use server-side security rules to restrict team-stat writes to authorized roles. Use transactions or atomic field increments (additive updates) rather than full-object overwrite. Add a last-updated-by/at timestamp for audit.

---

### F11 — Predictions poisonable by garbage submissions

- **Severity:** Medium
- **Location:** GamePredictionFragment / ManualPredictionFragment; averages computed from all Firebase team stats submissions (DataHelper.getAvgOfTeam / readAllTeamStats)
- **Description:** Both prediction tabs compute team averages from all submissions stored in Firebase. Since any authenticated user can submit bogus forms (F7/F9/F10), an attacker can inject garbage values (e.g. 12 pieces every match, extreme climb values) that skew averages and predictions.
- **How to reproduce:** Submit many scouting forms with inflated piece counts for a target team. Refresh the prediction screen — the team's predicted average rises artificially.
- **Impact:** Predictions lose integrity. Teams appear stronger/weaker than they are, affecting match scouting decisions and alliance selection.
- **Fix:** Restrict which submissions count toward averages (e.g. only completed assignments owned by the submitting scouter, only validated forms). Weight or outlier-filter submissions. Consider server-side validation of submission plausibility.

---

### F12 — Secrets embedded client-side

- **Severity:** Medium
- **Location:** TBAApiManager.java — hardcoded TBA API key `GagyYX9zQGMokeKeZ21B1Ze5Wu0L1yT99J6Z9bQPjnW8ry2IqWYTPUSgumqy3YZV`; strings.xml — api_key (TBA key); google-services.json — Firebase config/API key `AIzaSyBp3ylaOtxNOWVT8EuoFyjYPXv0UD1HltU`
- **Description:** The TBA API key and Firebase configuration are embedded in the APK and in source control. An attacker who decompiles the APK obtains the TBA key (can be abused/revoked affecting all users) and Firebase project identifiers.
- **How to reproduce:** Decompile the APK or read strings.xml / TBAApiManager.java / google-services.json in the repo to extract the keys.
- **Impact:** TBA key abuse (rate-limit exhaustion, quota theft, key revocation breaking the app for everyone). Firebase config exposure enables client-side database access (mitigated only by rules, which are absent — see F6).
- **Fix:** Remove keys from source control and the APK. Fetch the TBA key from a secure backend at runtime, or use a restricted HTTP referer key. Rotate the exposed TBA API key and Firebase API key. Add Firebase RTDB security rules so the exposed Firebase config cannot be used for unrestricted reads/writes.

---

### F13 — Logout does not clear AppCache; session is prefs-only

- **Severity:** Medium
- **Location:** AppCache.java (singleton never cleared on logout); SharedPrefHelper.logout() clears flags but keeps role=SCOUTER; ScouterMainActivity.logout = Firebase signOut + prefs.logout()
- **Description:** After logout, the in-memory AppCache still holds allTeamStats, gamesList, israeliTeams, teamCount, totalGames, teamsAtEvent. The session check on resume is only prefs.isUserLoggedIn(). If a user re-opens the app without re-authenticating (e.g. Firebase Auth token still valid), they may be let back in with stale cache data. Firebase Auth server session may also remain valid after client signOut.
- **How to reproduce:** Log in, populate cache, log out, clear app task, relaunch. If prefs still show isLoggedIn (or Firebase token is still valid), the app may restore the previous session without a fresh login. Cache retains prior user's data.
- **Impact:** Stale-session access and data leakage between users on a shared device. A second user opening the app may see the first user's cached teams/games/stats.
- **Fix:** Clear AppCache on logout. Invalidate Firebase Auth tokens on the server (or rely on short-lived tokens). Make onResume re-verify session server-side rather than trusting prefs alone.

---

### F14 — No rate limiting on signup/login

- **Severity:** Medium
- **Location:** SignupScreen.java / LoginScreen.java — calls to Firebase Auth directly with no client-side or server-side rate limiting
- **Description:** There is no CAPTCHA, no attempt throttling, and no account lockout after repeated failed logins or rapid signups. Firebase Auth applies some default protections, but the app adds none and there is no visible handling of rate-limit errors.
- **How to reproduce:** Automated script attempts hundreds of logins/signups in quick succession — no app-level blocking or delay.
- **Impact:** Credential stuffing against login, brute-force of weak passwords (F2), and mass account creation (F1) are practical.
- **Fix:** Add server-side rate limiting (Firebase Auth / Firebase App Check + Cloud Functions or Identity Platform). Handle rate-limit errors gracefully in the UI.

---

### F15 — Hebrew RTL UI — direct text rendering of Firebase-stored fields

- **Severity:** Low
- **Location:** Layouts throughout (activity_scouter_main.xml, item_scouter.xml, activity_admin_panel.xml, etc.) use TextView to render names/emails/team names from Firebase
- **Description:** The app renders user-supplied and Firebase-stored text (scouter names, team names, district names) directly into TextView widgets. There is no HTML/WebView rendering, so classic XSS is unlikely. However, long or right-to-left control characters in stored fields could cause layout confusion, text spoofing (e.g. RTL/LTR mixing to impersonate another user's name), or UI misalignment.
- **How to reproduce:** Register or set a display name containing Unicode RTL overrides or very long strings; observe rendering in scouter list/item_assignment/profile panels.
- **Impact:** Minor UI spoofing/confusion; possible phishing via lookalike names in the admin scouter list.
- **Fix:** Sanitize/truncate display strings; set android:textDirection or use ellipsize; avoid embedding raw user input in security-sensitive UI contexts without validation.

---

### F16 — Team-number range validation is loose / inconsistent

- **Severity:** Low
- **Location:** GamesListActivity/TeamStatsActivity team filter allows 0–10000; ManualPredictionFragment accepts any non-empty team string; FormsActivity teamNum 0–12000
- **Description:** Different screens use different ranges for team numbers. The manual prediction screen performs no numeric range check at all beyond non-empty, so a non-numeric or absurd team number is accepted and queried. FRC team numbers are positive integers, realistically < 10000 (historically < 10000, currently up to ~9999).
- **How to reproduce:** In Manual Prediction, enter "abc", "-5", "999999", or "" — observe behavior (crash, empty prediction, or garbage query). In team filter, enter 0 or 10000.
- **Impact:** Poor UX; potential crashes or exceptions from parsing invalid input; garbage queries to Firebase/TBA; predictions computed for nonexistent teams.
- **Fix:** Use a single validated range (e.g. 1–9999) for team numbers everywhere. Show a clear error for out-of-range/non-numeric input before querying.

---

## 5. Assumptions

1. **Firebase RTDB security rules:** No `database.rules.json` or rules file was found in the repository. All DataHelper reads/writes appear unrestricted once authenticated. I assume the deployed Firebase project currently has default/open rules or no rules, consistent with the client-side trust model observed in the code.
2. **Role enforcement:** The `userRole` (ADMIN/SCOUTER) is written client-side and stored only in SharedPreferences. There is no server-side role claim visible in the code. I assume admin decisions are made purely from client prefs.
3. **Activity navigation:** Activities are `android:exported="false"` except LoginScreen, so they cannot be launched directly from other apps. However, internal Intents within the app can target any activity by class name, so a scouter with control of the app (root/ADB or a modified APK) can reach AdminPanelActivity directly (F5).
4. **SharedPreferences spoofing:** On a rooted device or via `adb run-as`, SharedPreferences can be edited. I assume an attacker with physical/ADB access can set `isLoggedIn=true` and `role=ADMIN` (F4).
5. **Firebase Auth server session:** `logoutUser` calls Firebase signOut only. I assume the server-side refresh token may remain valid unless explicitly revoked, meaning the client logout is not a full session termination (F13).
6. **TBA API key:** The hardcoded key in TBAApiManager.java is treated as a live secret. I assume it is still valid and was not rotated after being committed.
7. **Build/config:** google-services.json maps to Firebase project `scoutingapp-7bb4e` (region europe-west1). I assume this is the project the app connects to in production.
8. **No source modifications:** Per the review constraint, no source code was changed; all findings are based on reading the repository as-is.

---

### Recommended remediation order (priority)

1. Deploy Firebase Realtime Database security rules (F6) — this is the foundational fix.
2. Add server-side role verification; stop trusting client-side `isAdmin()` (F4, F5).
3. Gate admin panel with an authorization check (F5).
4. Enforce assignment ownership on form submit and complete (F7, F8).
5. Restrict signup (invite code / admin approval) and strengthen password policy (F1, F2).
6. Use generic auth error messages (F3).
7. Fix team-stat writes (transactions/increments + ownership) (F10).
8. Remove embedded secrets; rotate exposed keys (F12).
9. Clear cache on logout; server-verify session on resume (F13).
10. Add rate limiting on login/signup (F14).

---

### Files reviewed (read-only, unmodified)

- app/src/main/java/com/example/mainapp/Utils/DatabaseUtils/DataHelper.java
- app/src/main/java/com/example/mainapp/Utils/DatabaseUtils/AppCache.java
- app/src/main/java/com/example/mainapp/Utils/DatabaseUtils/SharedPrefHelper.java
- app/src/main/java/com/example/mainapp/Utils/UserRole.java
- app/src/main/java/com/example/mainapp/Screens/LoginScreen.java
- app/src/main/java/com/example/mainapp/Screens/SignupScreen.java
- app/src/main/java/com/example/mainapp/Screens/ScouterMainActivity.java
- app/src/main/java/com/example/mainapp/Screens/AdminMainActivity.java
- app/src/main/java/com/example/mainapp/Screens/AdminPanelActivity.java
- app/src/main/java/com/example/mainapp/Screens/FormsActivity.java
- app/src/main/java/com/example/mainapp/Screens/LoadingScreen.java
- app/src/main/java/com/example/mainapp/Screens/GamesListActivity.java
- app/src/main/java/com/example/mainapp/Screens/GameDetailActivity.java
- app/src/main/java/com/example/mainapp/Screens/TeamStatsActivity.java
- app/src/main/java/com/example/mainapp/Screens/TeamProfileActivity.java
- app/src/main/java/com/example/mainapp/Screens/PredictionScreen.java
- app/src/main/java/com/example/mainapp/Fragments/GamePredictionFragment.java
- app/src/main/java/com/example/mainapp/Fragments/ManualPredictionFragment.java
- app/src/main/java/com/example/mainapp/Utils/TBAApiManager.java
- app/src/main/java/com/example/mainapp/Utils/EVENTS.java
- app/src/main/java/com/example/mainapp/Utils/Constants.java
- app/src/main/java/com/example/mainapp/Models/*.java (User, Assignment, Climb, TeamStats, Team, TeamAtGame, TeamUtils, GamePiece, Game)
- app/src/main/java/com/example/mainapp/Utils/JsonParser.java, InternetUtils.java
- Layouts: activity_login_screen.xml, activity_signup_screen.xml, activity_scouter_main.xml, activity_admin_main.xml, activity_admin_panel.xml, activity_forms.xml, activity_games_list.xml, activity_game_detail.xml, activity_team_stats.xml, activity_team_profile.xml, activity_prediction_screen.xml, fragment_game_prediction.xml, fragment_manual_prediction.xml, dialog_assign.xml, item_assignment.xml, item_scouter.xml, item_team_stats.xml, item_game_history.xml, game_layout.xml, bottom_nav_menu.xml
- AndroidManifest.xml, google-services.json, strings.xml, build.gradle.kts