ALTER TABLE outbox_event ADD COLUMN sender_username VARCHAR(255);
ALTER TABLE outbox_event ADD COLUMN recipient_username VARCHAR(255);

UPDATE outbox_event
SET sender_username = transfer.username,
    recipient_username = account.owner_username
FROM transfer
JOIN account ON account.id = transfer.target_account_id
WHERE transfer.id = outbox_event.transfer_id;

ALTER TABLE outbox_event ALTER COLUMN sender_username SET NOT NULL;
ALTER TABLE outbox_event ALTER COLUMN recipient_username SET NOT NULL;
