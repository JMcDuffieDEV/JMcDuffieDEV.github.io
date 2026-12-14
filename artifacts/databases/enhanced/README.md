# EventTracker (CS 499 Enhancement Three: Databases)

An Android app (Kotlin) where people create an account, log in, keep a list of
events, and can get text reminders. It was written for CS 360. This version builds
on my Milestone Two design work (service layer, validation, tests) and improves
the data layer: how the database is created and changed, how fast it answers, and
how logins and passwords are protected.

The original CS 360 code is in `../original`.

## What changed in the data layer

| Area | Before | Now |
|---|---|---|
| Schema changes | `onUpgrade` dropped both tables, wiping all data | SQL migration scripts that only add things, run in one transaction, with rollback on failure and no downgrades |
| Event queries | Full table scan for every lookup. The reminder check loaded every event the user had | One index on `(user_id, start_millis)`. The reminder check asks only for today's unsent events in a single query |
| Password hashing | 10,000 rounds, compared with `==` | 310,000 rounds saved per account, constant-time compare, old accounts upgraded at their next login |
| Login guessing | Unlimited | Lock after 5 failures, doubling up to 15 minutes, saved in the database |
| Account rules | Password of 4 characters or more, no limits | Password 8 to 128, username up to 40 (existing accounts can still log in with a password shorter than 8, but not with one longer than 128) |
| Backups | Database and phone numbers could be backed up | Backups off, with exclude rules as a second layer |
| Login screen | Hashing on the main thread | Hashing on a background thread |

The attacker list and what I did about each item is in `SECURITY.md`.

## Where things are

```
app/src/main/assets/db/           the SQL: create_latest.sql, migrate_1_to_2.sql
app/src/main/java/.../data/       DatabaseHelper, Migrations, EventRepository, UserRepository
app/src/main/java/.../security/   PasswordHasher, LoginThrottle (no Android code, so they can be tested)
app/src/main/java/.../service/    AuthService (login and account rules), EventService
app/src/test/                     85 unit tests (47 new)
db_tests/db_checks.py             checks the SQL files against a real SQLite engine
db_tests/db_check_results.txt     the output of the last run
device_test/ and DEVICE_TEST.md   upgrading a real version 1 database on the emulator
```

## How to check it

You need Android Studio (or the Android SDK) and Python 3.

```
./gradlew testDebugUnitTest        # 85 tests
./gradlew assembleDebug            # builds the APK
python db_tests/db_checks.py       # 26 checks of the SQL: data kept, index used, injection, speed
```

`local.properties` (your SDK path) is not included. Android Studio creates it.

`architecture.png` is the diagram from Milestone Two. It does not yet show `AuthService`
or the `security` package.

## Changing the database later

1. Raise `Migrations.LATEST_VERSION`.
2. Add `app/src/main/assets/db/migrate_<old>_to_<new>.sql` that only adds or copies.
3. Update `create_latest.sql` to the new shape.
4. Run `db_checks.py` (it compares a migrated database to a fresh one) and
   `MigrationsTest` (it fails if a migration drops or deletes anything).

## Limits

See the end of `SECURITY.md`. The main ones: the database and saved phone number
are not encrypted, and 310,000 hash rounds has not been timed on a low-end phone.
The speed numbers in `db_tests/db_check_results.txt` are from desktop SQLite, so
they compare approaches and are not phone speeds.
