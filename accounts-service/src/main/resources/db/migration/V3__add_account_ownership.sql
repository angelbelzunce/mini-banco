ALTER TABLE account ADD COLUMN owner_username VARCHAR(255);
UPDATE account SET owner_username = LOWER(holder);
ALTER TABLE account ALTER COLUMN owner_username SET NOT NULL;

ALTER TABLE transfer ADD COLUMN username VARCHAR(255);
UPDATE transfer SET username = 'ana';
ALTER TABLE transfer ALTER COLUMN username SET NOT NULL;

ALTER TABLE transfer DROP CONSTRAINT uk_transfer_idempotency_key;
ALTER TABLE transfer ADD CONSTRAINT uk_transfer_username_idempotency_key UNIQUE (username, idempotency_key);
