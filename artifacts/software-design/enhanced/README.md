# Event Tracker

Event Tracker is an Android app for keeping track of upcoming events. You make an account, add events with a
date, a time and a description, and the app can text you a reminder on the day of each one.

## What it does

- You can create an account and sign in. The app never saves your password, only a scrambled (hashed) version of it.
- You can add, edit and delete events. Each one has a title, a date, a time and an optional description.
  The soonest event shows first, and anything happening today gets a "TODAY" tag.
- You can turn on text reminders from the bell icon at the top. Type in your phone number and allow the SMS
  permission when Android asks. If you say no, the rest of the app still works fine.

## How reminders work

The app checks once an hour, even when it's closed. An event gets one text on the day it happens. The text goes
out at 8:00 AM, or one hour before the event starts if that's earlier. So a 3 PM event is texted at 8 AM, and a
7 AM event is texted at 6 AM. If you edit an event, it can be texted again.

## What the app accepts

| Field | Rule |
|---|---|
| Title | Required, 60 characters at most |
| Date and time | Required, and they have to be real (no "Feb 30") |
| Description | Optional, 500 characters at most |
| Phone number | 7 to 15 digits. Spaces, dashes, brackets and a + at the start are fine |

If an event can't be saved, the app tells you now instead of failing quietly.

## How the code is laid out

The code is split into layers, and each layer only talks to the one right below it. That way I can change one
part without breaking the others. The diagram shows how they connect, and the table after it says what lives in each folder.

![How the pieces of Event Tracker fit together](architecture.png)

| Folder | What's in it |
|---|---|
| `ui/` | The screens. They show things, take taps and display errors |
| `service/` | `EventService`, which is where screens go to work with events |
| `domain/` | The plain rules, `EventValidator` and `ReminderRules` |
| `data/` | The SQLite tables, sign-in and the saved session |
| `util/` | Date parsing (`EventDates`), the alarm and the SMS sending |
| `AppContainer.kt` | Creates the shared objects the app uses |

## Running the tests

There are 38 unit tests covering dates, validation, reminder timing and the event service. From this folder run:

```
gradlew testDebugUnitTest
```

The results end up in `app/build/reports/tests/testDebugUnitTest/index.html`.

## Building

Open the folder in Android Studio and press Run, or use `gradlew assembleDebug`. You need Android 8.0 (API 26)
or newer.

## Things I haven't done yet

I'm saving a few things for a later milestone: upgrading the database without erasing data, stronger password
hashing, a limit on repeated failed sign-ins, and indexes on the events table. Also, the reminder alarm isn't
set up again after the phone restarts until the app gets opened once.
