-- The database as a brand new install gets it (schema version 2).
-- A phone that already has version 1 is brought to the same shape by
-- migrate_1_to_2.sql. The checks in db_tests compare the two results.
--
-- Rules for these .sql files: one statement per ending semicolon, and only
-- whole-line comments (lines that start with two dashes).

CREATE TABLE users (
    _id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT NOT NULL UNIQUE COLLATE NOCASE,
    password_hash TEXT NOT NULL,
    salt TEXT NOT NULL,
    iterations INTEGER NOT NULL DEFAULT 10000,
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    locked_until INTEGER NOT NULL DEFAULT 0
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

CREATE INDEX idx_events_user_start ON events(user_id, start_millis);
