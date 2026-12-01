-- Additive migration for existing conversations; safe to run more than once.
ALTER TABLE chat.conversations ADD COLUMN IF NOT EXISTS description text;
COMMENT ON COLUMN chat.conversations.description IS 'Optional group description supplied by the creator.';
