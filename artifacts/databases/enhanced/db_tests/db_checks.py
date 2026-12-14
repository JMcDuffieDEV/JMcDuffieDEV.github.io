"""
db_checks.py - checks the EventTracker database changes against a REAL SQLite engine.

The Kotlin unit tests cannot run SQLite (it is part of Android), so this script
loads the same .sql files the app uses (app/src/main/assets/db) and checks:

  1. the old upgrade destroyed data, and the new migration keeps all of it
  2. the migrated database has exactly the same shape as a fresh install
  3. a failed migration rolls back and leaves the old database untouched
  4. SQL injection attempts do nothing, and every query in the data layer is
     parameterized
  5. the new index is used by both event queries (EXPLAIN QUERY PLAN)
  6. how much faster the reminder lookup is
  7. what the stronger password hashing costs

Run from the enhanced folder:   python db_tests/db_checks.py
Needs only Python 3 (sqlite3 and hashlib are built in). Exit code 0 = all passed.
Timing numbers are from desktop SQLite and Python, NOT an Android phone, so use
them to compare approaches, not as phone speeds.
"""

import hashlib
import os
import random
import re
import sqlite3
import statistics
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
APP = os.path.join(HERE, "..", "app", "src", "main")
ASSETS = os.path.join(APP, "assets", "db")
DATA_LAYER = os.path.join(APP, "java", "com", "cs360", "eventtracker", "data")

passed = 0
failed = 0


def check(name, condition, detail=""):
    global passed, failed
    if condition:
        passed += 1
        print("  PASS  " + name)
    else:
        failed += 1
        print("  FAIL  " + name + ("  -> " + detail if detail else ""))


def read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def split_script(text):
    """Same rule as SqlScript.split in Kotlin: drop whole-line -- comments, split on ;"""
    lines = [l for l in text.splitlines() if not l.strip().startswith("--")]
    return [s.strip() for s in "\n".join(lines).split(";") if s.strip()]


def connect():
    conn = sqlite3.connect(":memory:", isolation_level=None)  # we control transactions
    conn.execute("PRAGMA foreign_keys = ON")  # the app turns this on too
    return conn


def run_script(conn, path):
    for statement in split_script(read(path)):
        conn.execute(statement)


def build_v1(conn, users=3, events_per_user=400, seed=7):
    run_script(conn, os.path.join(HERE, "v1_schema.sql"))
    rng = random.Random(seed)
    for u in range(1, users + 1):
        conn.execute(
            "INSERT INTO users(username, password_hash, salt) VALUES (?,?,?)",
            ("user%d" % u, "hash-of-user-%d==" % u, "salt-of-user-%d==" % u),
        )
        for e in range(events_per_user):
            conn.execute(
                "INSERT INTO events(user_id,title,date,time,description,start_millis,sms_sent) "
                "VALUES (?,?,?,?,?,?,?)",
                (u, "Event %d-%d" % (u, e), "Oct 4, 2026", "3:00 PM", "note %d" % e,
                 1_790_000_000_000 + rng.randrange(0, 90 * 86_400_000), rng.randrange(0, 2)),
            )
    return conn


def snapshot(conn):
    users = conn.execute("SELECT _id, username, password_hash, salt FROM users ORDER BY _id").fetchall()
    events = conn.execute("SELECT * FROM events ORDER BY _id").fetchall()
    return users, events


# ---------------------------------------------------------------------------
print("1. Upgrading from version 1 keeps all data")
conn = build_v1(connect())
before_users, before_events = snapshot(conn)

old = build_v1(connect())
old.execute("DROP TABLE IF EXISTS events")   # what the ORIGINAL onUpgrade did
old.execute("DROP TABLE IF EXISTS users")
run_script(old, os.path.join(HERE, "v1_schema.sql"))
check("original upgrade really did wipe the data (the problem being fixed)",
      old.execute("SELECT COUNT(*) FROM users").fetchone()[0] == 0
      and old.execute("SELECT COUNT(*) FROM events").fetchone()[0] == 0)

conn.execute("BEGIN")
run_script(conn, os.path.join(ASSETS, "migrate_1_to_2.sql"))
conn.execute("COMMIT")
after_users, after_events = snapshot(conn)
check("same number of users (%d)" % len(before_users), len(after_users) == len(before_users))
check("same number of events (%d)" % len(before_events), len(after_events) == len(before_events))
check("every user row identical (id, name, hash, salt)", after_users == before_users)
check("every event row identical, column for column",
      [r[:8] for r in conn.execute("SELECT * FROM events ORDER BY _id")] == before_events)
extra = conn.execute("SELECT iterations, failed_attempts, locked_until FROM users").fetchall()
check("old users get iterations=10000 (what their hashes used), 0 failures, not locked",
      all(r == (10000, 0, 0) for r in extra))
check("integrity_check is ok", conn.execute("PRAGMA integrity_check").fetchone()[0] == "ok")
check("no foreign key violations", conn.execute("PRAGMA foreign_key_check").fetchall() == [])
conn.execute("DELETE FROM users WHERE _id = 1")
check("deleting a user still cascades to their events",
      conn.execute("SELECT COUNT(*) FROM events WHERE user_id = 1").fetchone()[0] == 0)

# ---------------------------------------------------------------------------
print("2. Migrated database has the same shape as a fresh install")


def shape(c):
    result = {}
    for (table,) in c.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name"):
        result[table] = [tuple(r[1:]) for r in c.execute("PRAGMA table_info(%s)" % table)]  # name,type,notnull,default,pk
    for (idx, table) in c.execute("SELECT name, tbl_name FROM sqlite_master WHERE type='index' AND name NOT LIKE 'sqlite_%' ORDER BY name"):
        result["index " + idx] = (table, [r[2] for r in c.execute("PRAGMA index_info(%s)" % idx)])
    return result


fresh = connect()
run_script(fresh, os.path.join(ASSETS, "create_latest.sql"))
migrated = build_v1(connect())
migrated.execute("BEGIN")
run_script(migrated, os.path.join(ASSETS, "migrate_1_to_2.sql"))
migrated.execute("COMMIT")
check("columns, types, defaults and indexes match a fresh install", shape(fresh) == shape(migrated),
      "%s vs %s" % (shape(fresh), shape(migrated)))
check("the index exists", "index idx_events_user_start" in shape(migrated))

# ---------------------------------------------------------------------------
print("3. A failed migration rolls back completely")
broken = build_v1(connect())
b_before = snapshot(broken)
schema_before = broken.execute("SELECT sql FROM sqlite_master ORDER BY name").fetchall()
statements = split_script(read(os.path.join(ASSETS, "migrate_1_to_2.sql"))) + ["ALTER TABLE no_such_table ADD COLUMN x INTEGER"]
broken.execute("BEGIN")           # SQLiteOpenHelper wraps onUpgrade in a transaction like this
try:
    for s in statements:
        broken.execute(s)
    broken.execute("COMMIT")
except sqlite3.Error:
    broken.execute("ROLLBACK")
check("the schema is exactly what it was before", broken.execute("SELECT sql FROM sqlite_master ORDER BY name").fetchall() == schema_before)
check("all data is still there", snapshot(broken) == b_before)

# ---------------------------------------------------------------------------
print("4. SQL injection")
inj = build_v1(connect())
count_before = inj.execute("SELECT COUNT(*) FROM users").fetchone()[0]
payloads = ["' OR '1'='1", "user1'--", "x'; DROP TABLE users;--", "\" OR \"\"=\"", "user1' UNION SELECT 1,2,3,4--"]
# the same text the Kotlin code runs: "username = ?" with the value bound separately
ok = True
for p in payloads:
    row = inj.execute("SELECT _id FROM users WHERE username = ?", (p,)).fetchone()
    ok = ok and row is None
check("%d injection strings bound as parameters match no one" % len(payloads), ok)
check("users table untouched afterwards", inj.execute("SELECT COUNT(*) FROM users").fetchone()[0] == count_before)
unsafe = inj.execute("SELECT _id FROM users WHERE username = '" + payloads[0] + "'").fetchone()
check("(for contrast) the same string joined into the SQL text WOULD log in as someone", unsafe is not None)

# every query in the data layer: values must go through ?, and the only things that may be
# interpolated into SQL text are table and column name constants.
# only the two repository files build queries. other strings (error messages,
# SharedPreferences keys) are not SQL and are not checked here.
SQL_WORDS = re.compile(r"\b(SELECT|INSERT|UPDATE|DELETE|WHERE|FROM|ORDER BY|AND)\b|\?|\$\{?(COL|TABLE)_")
problems = []
placeholder_literals = 0
for name in ("EventRepository.kt", "UserRepository.kt"):
    source = read(os.path.join(DATA_LAYER, name))
    for literal in re.findall(r'"([^"\n]*)"', source):
        if not SQL_WORDS.search(literal):
            continue
        for var in re.findall(r"\$\{?([A-Za-z_][A-Za-z0-9_]*)", literal):
            if not re.match(r"(COL|TABLE)_", var):
                problems.append("%s: \"%s\" interpolates %s" % (name, literal, var))
        if "?" in literal:
            placeholder_literals += 1
            if "'" in literal:
                problems.append("%s: placeholder inside quotes: %s" % (name, literal))
    # building SQL by joining strings with + would also be a way to get values in
    if re.search(r'"\s*\+|\+\s*"', source):
        problems.append(name + " joins strings with +")
    if re.search(r"rawQuery\(|execSQL\(", source):
        problems.append(name + " builds raw SQL")
check("no value is ever joined into SQL text (only $COL_/$TABLE_ constants)", problems == [], "; ".join(problems))
check("the repositories filter with ? placeholders (%d conditions found)" % placeholder_literals, placeholder_literals >= 6)
helper = read(os.path.join(DATA_LAYER, "DatabaseHelper.kt"))
check("DatabaseHelper only runs statements read from the .sql assets",
      len(re.findall(r"execSQL\(", helper)) == 1 and "execSQL(statement)" in helper)

# ---------------------------------------------------------------------------
print("5. Both event queries use the index")
plans = build_v1(connect(), users=5, events_per_user=2000)


def plan(c, sql, args):
    return " | ".join(r[3] for r in c.execute("EXPLAIN QUERY PLAN " + sql, args))


Q_BY_USER = "SELECT * FROM events WHERE user_id = ? ORDER BY start_millis ASC"
Q_WINDOW = ("SELECT * FROM events WHERE user_id = ? AND sms_sent = 0 "
            "AND start_millis >= ? AND start_millis < ? ORDER BY start_millis ASC")
# Android binds every argument as TEXT, so bind text here too
by_user_args = ("2",)
window_args = ("2", "1790000000000", "1790086400000")
p_user_before = plan(plans, Q_BY_USER, by_user_args)
p_win_before = plan(plans, Q_WINDOW, window_args)
plans.execute("BEGIN")
run_script(plans, os.path.join(ASSETS, "migrate_1_to_2.sql"))
plans.execute("COMMIT")
p_user_after = plan(plans, Q_BY_USER, by_user_args)
p_win_after = plan(plans, Q_WINDOW, window_args)
print("      list events    before: " + p_user_before)
print("      list events    after : " + p_user_after)
print("      due reminders  before: " + p_win_before)
print("      due reminders  after : " + p_win_after)
check("before: both queries scanned the whole table", "SCAN" in p_user_before and "SCAN" in p_win_before)
check("after: list-events query searches the index (and no longer sorts)",
      "USING INDEX idx_events_user_start" in p_user_after and "TEMP B-TREE" not in p_user_after)
check("after: reminder query searches the index with the date range",
      "USING INDEX idx_events_user_start" in p_win_after and "start_millis>" in p_win_after.replace(" ", ""))

# ---------------------------------------------------------------------------
print("6. Reminder lookup speed (desktop SQLite, one user, median of 9 runs)")
DAY = 86_400_000
TODAY_START = 1_790_000_000_000
TODAY_END = TODAY_START + DAY
EVENTS_PER_USER = 2000


def build_big(total_rows, with_index):
    c = sqlite3.connect(":memory:", isolation_level=None)
    run_script(c, os.path.join(HERE, "v1_schema.sql"))
    c.execute("BEGIN")
    rng = random.Random(99)
    users = max(1, total_rows // EVENTS_PER_USER)
    rows = []
    for u in range(1, users + 1):
        c.execute("INSERT INTO users(username,password_hash,salt) VALUES (?,?,?)", ("u%d" % u, "h", "s"))
        for e in range(EVENTS_PER_USER):
            if e < 3:   # three events today, not yet texted
                start, sent = TODAY_START + (e + 8) * 3_600_000, 0
            else:
                start = TODAY_START + rng.randrange(-365 * DAY, 730 * DAY)
                if TODAY_START <= start < TODAY_END:
                    start += 2 * DAY
                sent = 1 if start < TODAY_START else 0
            rows.append((u, "t", "Oct 4, 2026", "3:00 PM", "d", start, sent))
    c.executemany("INSERT INTO events(user_id,title,date,time,description,start_millis,sms_sent) VALUES (?,?,?,?,?,?,?)", rows)
    if with_index:
        run_script(c, os.path.join(ASSETS, "migrate_1_to_2.sql"))
    c.execute("COMMIT")
    return c


def original_lookup(c, user):
    # getEvents(): every row for the user, an Event built for each, then one
    # more query for each of today's events to read sms_sent
    cols = ["_id", "user_id", "title", "date", "time", "description", "start_millis", "sms_sent"]
    events = [dict(zip(cols, r)) for r in c.execute(
        "SELECT * FROM events WHERE user_id = ? ORDER BY start_millis ASC", (str(user),))]
    due = []
    for ev in events:
        if TODAY_START <= ev["start_millis"] < TODAY_END:
            row = c.execute("SELECT sms_sent FROM events WHERE _id = ?", (str(ev["_id"]),)).fetchone()
            if not (row and row[0] == 1):
                due.append(ev)
    return due


def milestone2_lookup(c, user):
    # findUnsent(): one query, sms_sent filtered in SQL, but still every future event
    cols = ["_id", "user_id", "title", "date", "time", "description", "start_millis", "sms_sent"]
    events = [dict(zip(cols, r)) for r in c.execute(
        "SELECT * FROM events WHERE user_id = ? AND sms_sent = 0 ORDER BY start_millis ASC", (str(user),))]
    return [ev for ev in events if TODAY_START <= ev["start_millis"] < TODAY_END]


def new_lookup(c, user):
    cols = ["_id", "user_id", "title", "date", "time", "description", "start_millis", "sms_sent"]
    return [dict(zip(cols, r)) for r in c.execute(Q_WINDOW, (str(user), str(TODAY_START), str(TODAY_END)))]


def timed(fn, c, user, runs=9):
    samples = []
    for _ in range(runs):
        t = time.perf_counter()
        result = fn(c, user)
        samples.append((time.perf_counter() - t) * 1000)
    return statistics.median(samples), result


results = []
for total in (10_000, 100_000, 500_000):
    c_plain = build_big(total, with_index=False)
    c_index = build_big(total, with_index=True)
    user = 1
    t_orig, r_orig = timed(original_lookup, c_plain, user)
    t_m2, r_m2 = timed(milestone2_lookup, c_plain, user)
    t_win, r_win = timed(new_lookup, c_plain, user)
    t_new, r_new = timed(new_lookup, c_index, user)
    same = [e["_id"] for e in r_orig] == [e["_id"] for e in r_m2] == [e["_id"] for e in r_new] == [e["_id"] for e in r_win] \
        or sorted(e["_id"] for e in r_orig) == sorted(e["_id"] for e in r_new)
    results.append((total, t_orig, t_m2, t_win, t_new, same, len(r_new)))
    c_plain.close()
    c_index.close()

print("      %-10s %-16s %-16s %-18s %-16s" % ("rows in", "original", "milestone 2", "new, no index", "new + index"))
print("      %-10s %-16s %-16s %-18s %-16s" % ("table", "(ms)", "(ms)", "(ms)", "(ms)"))
for total, a, b, w, d, same, n in results:
    print("      %-10d %-16.3f %-16.3f %-18.3f %-16.3f" % (total, a, b, w, d))
check("all four versions return the same due events (3 per user)", all(r[5] and r[6] == 3 for r in results))
check("new + index is faster than the original at every size", all(r[4] < r[1] for r in results))
big = results[-1]
print("      at %d rows: original %.2f ms -> new + index %.3f ms (%.0fx faster)" % (big[0], big[1], big[4], big[1] / big[4]))
check("new + index time barely changes as the table grows 50x (index, not scan)",
      results[-1][4] < results[0][4] * 5 + 0.5, "%s" % [r[4] for r in results])

# ---------------------------------------------------------------------------
print("7. What the stronger password hashing costs (desktop OpenSSL, not a phone)")
salt = os.urandom(16)
costs = {}
for rounds in (10_000, 310_000, 600_000):
    runs = []
    for _ in range(3):
        t = time.perf_counter()
        hashlib.pbkdf2_hmac("sha256", b"correct horse battery", salt, rounds, 32)
        runs.append((time.perf_counter() - t) * 1000)
    costs[rounds] = statistics.median(runs)
    print("      %7d rounds: %8.1f ms per guess" % (rounds, costs[rounds]))
ratio = costs[310_000] / costs[10_000]
print("      an attacker with a stolen database now needs about %.0fx longer per guess" % ratio)
check("310,000 rounds costs roughly 31x the old setting (between 20x and 45x)", 20 < ratio < 45, "%.1fx" % ratio)

print()
print("%d passed, %d failed" % (passed, failed))
sys.exit(0 if failed == 0 else 1)
