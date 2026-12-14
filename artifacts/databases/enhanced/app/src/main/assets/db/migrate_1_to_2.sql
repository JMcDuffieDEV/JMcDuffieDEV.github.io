-- Upgrade a version 1 database to version 2 WITHOUT deleting anything.
-- (The old onUpgrade dropped both tables, so the first future change to the
-- schema would have wiped every user and event.)
--
-- Every statement below only adds something, so existing rows are kept.
-- Existing users get iterations = 10000 because that is the setting their
-- password hashes were made with. AuthService re-hashes each of them with
-- the stronger setting the next time they log in.

ALTER TABLE users ADD COLUMN iterations INTEGER NOT NULL DEFAULT 10000;
ALTER TABLE users ADD COLUMN failed_attempts INTEGER NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN locked_until INTEGER NOT NULL DEFAULT 0;

-- Both event lookups filter by user and sort or range by start time. Without
-- this index SQLite had to read every event in the table to answer them.
CREATE INDEX idx_events_user_start ON events(user_id, start_millis);
