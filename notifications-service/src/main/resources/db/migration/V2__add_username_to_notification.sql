DELETE FROM notification;

ALTER TABLE notification ADD COLUMN username VARCHAR(255) NOT NULL;
ALTER TABLE notification DROP CONSTRAINT uk_notification_transfer_id;
ALTER TABLE notification ADD CONSTRAINT uk_notification_transfer_id_username UNIQUE (transfer_id, username);

