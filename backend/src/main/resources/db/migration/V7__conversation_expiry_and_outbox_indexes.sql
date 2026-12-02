ALTER TABLE whatsapp_conversation_state
    ADD COLUMN expires_at TIMESTAMP(6);

UPDATE whatsapp_conversation_state
SET expires_at = TIMESTAMPADD(MINUTE, 30, updated_at)
WHERE expires_at IS NULL;

ALTER TABLE whatsapp_conversation_state
    MODIFY expires_at TIMESTAMP(6) NOT NULL;

CREATE INDEX ix_whatsapp_conversation_expiry
    ON whatsapp_conversation_state (expires_at);

CREATE INDEX ix_notification_outbox_status_lease
    ON notification_outbox (status, lease_until);

CREATE INDEX ix_notification_outbox_status_created
    ON notification_outbox (status, created_at);
