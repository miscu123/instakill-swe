import sqlite3
import uuid
import random
import bcrypt
import time
from faker import Faker
from datetime import datetime, timedelta

# Configuration
TOTAL_USERS = 10000
DB_PATH = "backend/instakill.db"
BATCH_SIZE = 1000

fake = Faker()

def hash_password(password: str) -> str:
    return bcrypt.hashpw(password.encode('utf-8'), bcrypt.gensalt()).decode('utf-8')

def run():
    print(f"Connecting to database at {DB_PATH}...")
    conn = sqlite3.connect(DB_PATH)
    cursor = conn.cursor()

    # 1. Clear existing data using the EXACT plural table names
    print("Clearing old data...")
    cursor.execute("DELETE FROM comments")
    cursor.execute("DELETE FROM likes")
    cursor.execute("DELETE FROM posts")
    cursor.execute("DELETE FROM users WHERE username NOT IN ('alice', 'bob')") 
    
    # 2. Pre-hash password once for massive speed optimization
    common_password_hash = hash_password('password')

    # 3. Add 'charlie' (Matching the exact 'users' schema columns)
    charlie_id = str(uuid.uuid4())
    cursor.execute("""
        INSERT INTO users (id, created_at, email, password_hash, username) 
        VALUES (?, ?, ?, ?, ?)
    """, (charlie_id, int(time.time()*1000), 'charlie@example.com', common_password_hash, 'charlie'))

    # 4. Generate 10,000 Users
    print(f"Generating {TOTAL_USERS} users and their posts... (This may take a minute)")
    users = []
    posts = []
    
    end_date = datetime.now()
    start_date = end_date - timedelta(days=7)

    for i in range(TOTAL_USERS):
        user_id = str(uuid.uuid4())
        username = fake.unique.user_name()[:20] + str(i) # Ensure absolute uniqueness
        
        users.append((
            user_id, 
            int(end_date.timestamp() * 1000), 
            f"{username}@example.com", 
            common_password_hash,
            username
        ))

        # Generate 10-20 posts per user
        num_posts = random.randint(10, 20)
        for _ in range(num_posts):
            post_id = str(uuid.uuid4())
            comments_count = random.randint(0, 10)
            likes_count = random.randint(0, 20)
            
            content = " ".join(fake.words(nb=random.randint(1, 10)))
            
            media_type = random.choice(["photo", "video"])
            image_url = f"/media/{uuid.uuid4().hex}.{'mp4' if media_type == 'video' else 'jpg'}"
            
            created_at = fake.date_time_between_dates(datetime_start=start_date, datetime_end=end_date)
            created_at_ms = int(created_at.timestamp() * 1000)

            # Matching the exact 'posts' schema
            posts.append((
                post_id,
                user_id,
                comments_count,
                content,
                created_at_ms,
                image_url,
                likes_count,
                created_at_ms
            ))

    # 5. Execute Batch Inserts
    print("Committing bulk inserts to the database...")
    try:
        # SQLite automatically begins a transaction for DML operations in Python
        for i in range(0, len(users), BATCH_SIZE):
            cursor.executemany("INSERT INTO users (id, created_at, email, password_hash, username) VALUES (?, ?, ?, ?, ?)", users[i:i+BATCH_SIZE])
            
        for i in range(0, len(posts), BATCH_SIZE):
            cursor.executemany("INSERT INTO posts (id, author_id, comment_count, content, created_at, image_url, like_count, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", posts[i:i+BATCH_SIZE])
            
        conn.commit()
        print("Database successfully populated!")
    except Exception as e:
        conn.rollback()
        print(f"Error occurred during insertion: {e}")
    finally:
        conn.close()

if __name__ == "__main__":
    run()