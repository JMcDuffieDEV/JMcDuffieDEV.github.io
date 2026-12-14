# EventTracker: how an attacker could abuse it, and what was done

This is the list from my enhancement plan. I went through the app as someone who
wants to read other people's data, get into an account, or break the app, and
wrote down each way I could think of, whether I found a real problem, and what I
did. "Evidence" says how it was checked.

| # | Attack | Was it a real problem? | What I did | Evidence |
|---|---|---|---|---|
| 1 | **SQL injection** through the username or event fields | No. Every value already went in through a `?` placeholder. I confirmed it instead of assuming it. | Nothing needed. Added a check that fails if anyone later joins a value into SQL text. | `db_checks.py` section 4: 5 injection strings match no one, and the scanner flags a deliberately planted `'$username'` query (I tried it) |
| 2 | **Stolen or copied database**: guess passwords offline | **Yes.** Hashes used only 10,000 PBKDF2 rounds. | 310,000 rounds, about 31 times more work per guess. The round count is saved with each hash so it can be raised again. Old accounts are re-hashed the next time their owner logs in. | `PasswordHasherTest` (matches published PBKDF2 test vectors), `AuthServiceTest`, `db_checks.py` section 7, device test |
| 3 | **Backups**: copy the database and phone numbers off the phone with `adb backup` or cloud backup | **Yes.** `allowBackup` was `true` and the backup rules file was the empty template, so the database and saved phone numbers could leave the phone. | `allowBackup="false"`, plus rules that exclude the database and shared preferences in case it is ever switched back on. | Manifest and `res/xml` rules (APK builds) |
| 4 | **Guess passwords at the login screen** as fast as possible | **Yes.** Unlimited attempts. | After 5 wrong tries the account locks for 30 seconds, doubling each time up to 15 minutes. The count and lock time are in the database, so closing the app does not reset them. | `LoginThrottleTest`, `AuthServiceTest` (10 lock-out tests), device test (correct password refused during lock) |
| 5 | **Timing**: tell how close a guess was, or whether a username exists, by how long the app takes | **Yes, two small ones.** Hashes were compared with `==` on strings (stops at the first difference). A wrong username returned instantly, but a wrong password took a full hash. | Constant-time compare (`MessageDigest.isEqual`). A wrong username now does a dummy hash, so both cases take about the same time. A locked account now does the same dummy hash, so it does not answer faster either. | `PasswordHasherTest`, `AuthServiceTest` |
| 6 | **Weak passwords** | **Yes.** The minimum was 4 characters. | New accounts need 8 to 128 characters. Old accounts with shorter passwords still log in. | `AuthServiceTest` |
| 7 | **Giant inputs** to use up memory or time (a million-character username or password) | **Yes.** No upper limits. | Username 40 characters, password 128. Longer passwords are refused before any hashing, including at login, so an older account with a password over 128 characters can no longer log in. | `AuthServiceTest` |
| 8 | **Destroy the data** through an app update: the old upgrade dropped every table | **Yes.** The first schema change after release would have wiped all users and events. | Migrations that only add things, run in one transaction so a failure rolls back, and a downgrade is refused. | `MigrationsTest`, `db_checks.py` sections 1 and 3, device test (upgraded a real v1 database, all 25 events kept) |
| 9 | **Freeze the app**: slow hashing on the main thread | **Yes, created by fix 2.** A stronger hash on the UI thread would freeze the screen. | Login and registration hash on a background thread, and the button is disabled while it runs. | Code review of `LoginActivity`; works on the emulator |
| 10 | **Another user's events**: edit or delete by guessing an event id | Already fixed in Milestone Two (updates and deletes check the user id). | Kept. | `EventServiceTest` |
| 11 | **Phone permission abuse**: use `SEND_SMS` to text other numbers | Low. The permission needs the user's approval, and the app only texts the number the user typed in (validated to 7 to 15 digits), with the event title. | No change. | Code review of `SmsNotifier` |
| 12 | **Exposed components** another app could start | No. Only the launcher screen is exported. The reminder receiver and other screens are not. | No change. | `AndroidManifest.xml` |

## Known limits (not fixed)

These are real, and I would rather say so than hide them.

- **The database is not encrypted.** Someone with a rooted phone or a physical
  copy of the file can read events. The password hashes are strong now, but event
  titles and descriptions are plain text. Fixing this properly means SQLCipher or
  the Android Keystore.
- **The phone number is stored as plain text** in shared preferences. It sits in
  the app's private storage and is no longer backed up, but it is not encrypted.
- **The logged-in user id is also in shared preferences.** On a rooted phone
  someone could change it. Ownership checks protect against other apps and bad
  ids, not against root.
- **Accounts nobody logs in to keep their old 10,000-round hash**, because the
  upgrade needs the password, which is only available at login.
- **The lock-out only covers usernames that exist.** An attacker also cannot lock
  out an account they cannot name, but someone who knows a username can lock its
  owner out for a while. On a single-phone app I judged that acceptable.
- **Usernames can still be discovered at registration**, which has to say when a
  name is taken. The login screen no longer gives it away: wrong name, wrong
  password and locked account all show one message. An old account that still
  has a 10,000-round hash answers faster than the rest until its owner logs in.
- **`markSent` is not tied to a user id.** It is only ever called with ids from the
  current user's own query, so it is low risk, but it is not enforced in SQL.
- **310,000 rounds has not been timed on a low-end phone.** OWASP's current advice
  is 600,000. Because the round count is stored per account, changing it is one
  constant (`PasswordHasher.CURRENT_ITERATIONS`).
