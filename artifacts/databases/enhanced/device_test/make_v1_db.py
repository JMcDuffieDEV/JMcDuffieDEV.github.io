"""Builds a version 1 EventTracker database (the original schema, user_version 1) with one
account whose password was hashed the OLD way (10,000 PBKDF2 rounds) and some events."""
import base64, hashlib, os, sqlite3, sys, time

out = sys.argv[1]
if os.path.exists(out):
    os.remove(out)
db = sqlite3.connect(out)
here = os.path.dirname(os.path.abspath(__file__))
schema = open(os.path.join(here, "..", "db_tests", "v1_schema.sql"), encoding="utf-8").read()
for stmt in [s.strip() for s in "\n".join(l for l in schema.splitlines() if not l.strip().startswith("--")).split(";") if s.strip()]:
    db.execute(stmt)
db.execute("CREATE TABLE android_metadata (locale TEXT)")
db.execute("INSERT INTO android_metadata VALUES ('en_US')")
salt = bytes(range(16))
h = hashlib.pbkdf2_hmac("sha256", b"old-password-1", salt, 10000, 32)
db.execute("INSERT INTO users(username,password_hash,salt) VALUES (?,?,?)",
           ("olduser", base64.b64encode(h).decode(), base64.b64encode(salt).decode()))
now_ms = int(time.time() * 1000)
rows = []
for i in range(25):
    start = now_ms + (i - 5) * 86_400_000          # some past, some future
    rows.append((1, "Old event %d" % i, "Jan 1, 2027", "3:00 PM", "kept?", start, 1 if i < 5 else 0))
db.executemany("INSERT INTO events(user_id,title,date,time,description,start_millis,sms_sent) VALUES (?,?,?,?,?,?,?)", rows)
db.execute("PRAGMA user_version = 1")
db.commit()
db.close()
print("wrote", out, os.path.getsize(out), "bytes")
