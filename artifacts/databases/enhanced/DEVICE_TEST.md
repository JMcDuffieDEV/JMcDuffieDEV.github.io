# Device test: upgrading a real version 1 database on Android

The unit tests and `db_checks.py` cannot run Android's own SQLite, so I also ran
the upgrade on the Pixel 8 emulator (API 37).

## What I did

1. Built the debug APK and installed it on the emulator.
2. Made a version 1 database with `device_test/make_v1_db.py`. It uses the
   original schema, `PRAGMA user_version = 1`, one account (`olduser`) whose
   password was hashed the OLD way (10,000 rounds), and 25 events.
3. Copied it into the app's private `databases` folder before the app opened it.
4. Launched the app. It opened the database, which started the upgrade.
5. Pulled the database back off the phone and inspected it with
   `device_test/inspect_db.py`.
6. Used the real login screen: 5 wrong passwords, then the correct one while
   locked, then the correct one after the lock ended.

## What happened

| Step | Result |
|---|---|
| After the first launch | `user_version` 2. All 25 events present, same first and last rows. Three new columns on `users`. Index `idx_events_user_start` exists. `integrity_check` ok. |
| The old account | Unchanged: 10,000 rounds, 0 failures. Its hash was not touched until the owner logged in. |
| 5 wrong passwords | "Incorrect username or password" each time. |
| Correct password right after | Refused: "Too many failed attempts. Try again in 26 seconds." |
| Correct password after waiting | Logged in. The database now shows 310,000 rounds, 0 failed attempts, a new salt. |
| Independent check | Python re-computed PBKDF2-HMAC-SHA256 from the password, the new salt and 310,000 rounds and got exactly the stored hash, so the Kotlin hash matches a second implementation. |
| Reminder query | The emulator already had SMS reminders switched on from earlier testing. "Old event 5" (starting right now, today) was found by the new query, texted and marked sent. That is why 6 events show as sent and not the 5 I seeded. |
| Crashes | None in the log. |

## What this does not show

- It is an emulator, not a phone, so it says nothing about how long 310,000
  rounds takes on real hardware.
- I did not run the hourly alarm on a schedule, only the reminder that ran when
  the app opened.

## To repeat it

```
python device_test/make_v1_db.py device_test/event_tracker_v1.db
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb push device_test/event_tracker_v1.db /data/local/tmp/
adb shell "run-as com.cs360.eventtracker sh -c 'mkdir -p databases && cp /data/local/tmp/event_tracker_v1.db databases/event_tracker.db'"
# open the app, then pull the database back:
adb exec-out "run-as com.cs360.eventtracker cat databases/event_tracker.db" > event_tracker.db
adb exec-out "run-as com.cs360.eventtracker cat databases/event_tracker.db-wal" > event_tracker.db-wal
python device_test/inspect_db.py event_tracker.db
```
