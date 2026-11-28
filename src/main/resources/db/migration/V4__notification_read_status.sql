-- Reading and delivery are independent; existing notifications remain unread.
ALTER TABLE notifications ADD COLUMN read_at DATETIME(6) NULL;
