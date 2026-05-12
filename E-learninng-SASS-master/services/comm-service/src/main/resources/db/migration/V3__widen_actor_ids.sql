ALTER TABLE announcement
  ALTER COLUMN author_id TYPE VARCHAR(100);

ALTER TABLE conversation
  ALTER COLUMN parent_id TYPE VARCHAR(100),
  ALTER COLUMN teacher_id TYPE VARCHAR(100);

ALTER TABLE message
  ALTER COLUMN sender_id TYPE VARCHAR(100);

ALTER TABLE media_object
  ALTER COLUMN uploaded_by TYPE VARCHAR(100);

ALTER TABLE notification
  ALTER COLUMN recipient_id TYPE VARCHAR(100);

ALTER TABLE notification_preference
  ALTER COLUMN user_id TYPE VARCHAR(100);
