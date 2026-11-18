"""
Fills the Instakill database with fake users and posts for load testing.

Supports both the SQLite database (default backend profile) and PostgreSQL
(`postgres` Spring profile). Start the backend once against the target database
first so Hibernate creates the tables and seeds alice/bob.

Usage:
    python populate_db.py                    # SQLite at backend/instakill.db
    python populate_db.py --db postgres      # PostgreSQL (see PG* env vars below)

PostgreSQL connection settings (defaults match application-postgres.yaml):
    PGHOST=localhost PGPORT=5432 PGDATABASE=instakill PGUSER=instakill PGPASSWORD=instakill_password
"""
import argparse
import os
import random
import uuid
from datetime import datetime, timedelta, timezone

import bcrypt
from faker import Faker

# Configuration
TOTAL_USERS = 10000
SQLITE_PATH = "backend/instakill.db"
BATCH_SIZE = 1000

fake = Faker()


def hash_password(password: str) -> str:
    return bcrypt.hashpw(password.encode('utf-8'), bcrypt.gensalt()).decode('utf-8')


class SqliteTarget:
    """SQLite stores Instants as epoch milliseconds and uses ? placeholders."""
    name = "SQLite"

    def __init__(self, path):
        import sqlite3
        print(f"Connecting to SQLite database at {path}...")
        self.conn = sqlite3.connect(path)

    @staticmethod
    def timestamp(dt: datetime):
        return int(dt.timestamp() * 1000)

    def execute(self, cursor, sql, params=()):
        cursor.execute(sql.replace("%s", "?"), params)

    def insert_many(self, cursor, sql, rows):
        placeholders = ", ".join(["?"] * len(rows[0]))
        cursor.executemany(f"{sql} VALUES ({placeholders})", rows)


class PostgresTarget:
    """PostgreSQL stores Instants as timestamptz; bulk inserts via execute_values."""
    name = "PostgreSQL"

    def __init__(self):
        import psycopg2
        params = dict(
            host=os.environ.get("PGHOST", "localhost"),
            port=os.environ.get("PGPORT", "5432"),
            dbname=os.environ.get("PGDATABASE", "instakill"),
            user=os.environ.get("PGUSER", "instakill"),
            password=os.environ.get("PGPASSWORD", "instakill_password"),
        )
        print(f"Connecting to PostgreSQL {params['user']}@{params['host']}:{params['port']}/{params['dbname']}...")
        self.conn = psycopg2.connect(**params)

    @staticmethod
    def timestamp(dt: datetime):
        return dt.astimezone(timezone.utc)

    def execute(self, cursor, sql, params=()):
        cursor.execute(sql, params)

    def insert_many(self, cursor, sql, rows):
        from psycopg2.extras import execute_values
        execute_values(cursor, f"{sql} VALUES %s", rows, page_size=BATCH_SIZE)


def run(target):
    conn = target.conn
    cursor = conn.cursor()
    try:
        # 1. Clear existing data using the EXACT plural table names
        print("Clearing old data...")
        target.execute(cursor, "DELETE FROM comments")
        target.execute(cursor, "DELETE FROM likes")
        target.execute(cursor, "DELETE FROM posts")
        target.execute(cursor, "DELETE FROM users WHERE username NOT IN ('alice', 'bob')")

        # 2. Pre-hash password once for massive speed optimization
        common_password_hash = hash_password('password')
        now = datetime.now(timezone.utc)

        # 3. Make sure the Locust test accounts exist: alice/bob are normally created by the
        #    backend's DataInitializer, but only when the users table is empty at startup.
        for username in ('alice', 'bob'):
            target.execute(cursor, "SELECT 1 FROM users WHERE username = %s", (username,))
            if cursor.fetchone() is None:
                print(f"Creating missing test user '{username}'...")
                target.execute(cursor, """
                    INSERT INTO users (id, created_at, email, password_hash, username)
                    VALUES (%s, %s, %s, %s, %s)
                """, (str(uuid.uuid4()), target.timestamp(now), f'{username}@example.com',
                      common_password_hash, username))

        # Add 'charlie' (Matching the exact 'users' schema columns)
        target.execute(cursor, """
            INSERT INTO users (id, created_at, email, password_hash, username)
            VALUES (%s, %s, %s, %s, %s)
        """, (str(uuid.uuid4()), target.timestamp(now), 'charlie@example.com', common_password_hash, 'charlie'))

        # 4. Generate 10,000 Users
        print(f"Generating {TOTAL_USERS} users and their posts... (This may take a minute)")
        users = []
        posts = []
        start_date = now - timedelta(days=7)

        for i in range(TOTAL_USERS):
            user_id = str(uuid.uuid4())
            username = fake.unique.user_name()[:20] + str(i)  # Ensure absolute uniqueness

            users.append((user_id, target.timestamp(now), f"{username}@example.com", common_password_hash, username))

            # Generate 10-20 posts per user
            for _ in range(random.randint(10, 20)):
                media_type = random.choice(["photo", "video"])
                created_at = target.timestamp(
                    fake.date_time_between_dates(datetime_start=start_date, datetime_end=now, tzinfo=timezone.utc))
                posts.append((
                    str(uuid.uuid4()),                                  # id
                    user_id,                                            # author_id
                    random.randint(0, 10),                              # comment_count
                    " ".join(fake.words(nb=random.randint(1, 10))),     # content
                    created_at,                                         # created_at
                    f"/media/{uuid.uuid4().hex}.{'mp4' if media_type == 'video' else 'jpg'}",  # image_url
                    random.randint(0, 20),                              # like_count
                    created_at,                                         # updated_at
                ))

        # 5. Execute Batch Inserts (single transaction)
        print(f"Committing {len(users)} users and {len(posts)} posts to {target.name}...")
        for i in range(0, len(users), BATCH_SIZE):
            target.insert_many(cursor, "INSERT INTO users (id, created_at, email, password_hash, username)",
                               users[i:i + BATCH_SIZE])
        for i in range(0, len(posts), BATCH_SIZE):
            target.insert_many(cursor, "INSERT INTO posts (id, author_id, comment_count, content, created_at, "
                                       "image_url, like_count, updated_at)", posts[i:i + BATCH_SIZE])
        conn.commit()

        if target.name == "PostgreSQL":
            # Refresh planner statistics after the bulk load
            conn.autocommit = True
            cursor.execute("ANALYZE")
        print("Database successfully populated!")
    except Exception as e:
        conn.rollback()
        print(f"Error occurred during insertion: {e}")
        raise
    finally:
        conn.close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--db", choices=["sqlite", "postgres"], default="sqlite")
    parser.add_argument("--sqlite-path", default=SQLITE_PATH)
    args = parser.parse_args()
    run(PostgresTarget() if args.db == "postgres" else SqliteTarget(args.sqlite_path))
