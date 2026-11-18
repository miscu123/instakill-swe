"""
Removes the rows a Locust run creates (comments, likes, posts written by the
test accounts) so every experiment starts from the same seeded data set.

Usage:
    python loadtest/reset_db.py sqlite
    python loadtest/reset_db.py postgres
"""
import os
import sys

TEST_USERS = ("alice", "bob", "charlie")

STATEMENTS = [
    "DELETE FROM comments",
    "DELETE FROM likes",
    "DELETE FROM posts WHERE author_id IN "
    "(SELECT id FROM users WHERE username IN ({placeholders}))",
]


def reset(conn, placeholder):
    cursor = conn.cursor()
    placeholders = ", ".join([placeholder] * len(TEST_USERS))
    for template in STATEMENTS:
        if "{placeholders}" in template:
            cursor.execute(template.format(placeholders=placeholders), TEST_USERS)
        else:
            cursor.execute(template)
    conn.commit()
    cursor.execute("SELECT COUNT(*) FROM posts")
    print(f"reset done, {cursor.fetchone()[0]} posts remain")
    conn.close()


def main():
    target = sys.argv[1] if len(sys.argv) > 1 else "sqlite"
    if target == "sqlite":
        import sqlite3
        reset(sqlite3.connect(os.environ.get("SQLITE_PATH", "backend/instakill.db"), timeout=30), "?")
    elif target == "postgres":
        import psycopg2
        reset(psycopg2.connect(
            host=os.environ.get("PGHOST", "localhost"),
            port=os.environ.get("PGPORT", "5432"),
            dbname=os.environ.get("PGDATABASE", "instakill"),
            user=os.environ.get("PGUSER", "instakill"),
            password=os.environ.get("PGPASSWORD", "instakill_password"),
        ), "%s")
    else:
        sys.exit(f"unknown target {target!r}, expected sqlite or postgres")


if __name__ == "__main__":
    main()
