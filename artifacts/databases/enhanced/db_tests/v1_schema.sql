-- The version 1 database exactly as the original DatabaseHelper.onCreate made it.
-- db_checks.py builds one of these, fills it with data, and then upgrades it with
-- the real migrate_1_to_2.sql to prove nothing is lost.

CREATE TABLE users (
    _id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT NOT NULL UNIQUE COLLATE NOCASE,
    password_hash TEXT NOT NULL,
    salt TEXT NOT NULL
);

CREATE TABLE events (
    _id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL REFERENCES users(_id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    date TEXT NOT NULL,
    time TEXT NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    start_millis INTEGER NOT NULL,
    sms_sent INTEGER NOT NULL DEFAULT 0
);
