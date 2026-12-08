-- Direct account decisions are separate from spam reports. Safe to re-run.
CREATE TABLE IF NOT EXISTS chat.account_restriction_actions (
    action_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    admin_id bigint NOT NULL REFERENCES chat.users(user_id) ON DELETE RESTRICT,
    target_id bigint NOT NULL REFERENCES chat.users(user_id) ON DELETE RESTRICT,
    locked boolean NOT NULL,
    reason text,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    CONSTRAINT ck_account_restriction_reason CHECK (NOT locked OR (reason IS NOT NULL AND reason ~ '[^[:space:]]'))
);

CREATE OR REPLACE FUNCTION chat.set_account_locked(p_actor_id bigint, p_target_id bigint, p_locked boolean, p_reason text)
RETURNS void LANGUAGE plpgsql SET search_path = chat, pg_temp AS $$
BEGIN
    IF p_locked IS NULL OR p_actor_id = p_target_id THEN
        RAISE EXCEPTION 'Choose another account and an explicit lock state' USING ERRCODE = '23514';
    END IF;
    PERFORM chat.require_system_admin(p_actor_id);
    IF p_locked AND (p_reason IS NULL OR p_reason !~ '[^[:space:]]') THEN
        RAISE EXCEPTION 'A moderation decision is required' USING ERRCODE = '23514';
    END IF;
    UPDATE chat.users SET status = CASE WHEN p_locked THEN 'LOCKED'::chat.user_status ELSE 'ACTIVE'::chat.user_status END
    WHERE user_id = p_target_id AND status <> 'DELETED';
    IF NOT FOUND THEN RAISE EXCEPTION 'Account is missing or deleted' USING ERRCODE = '23514'; END IF;
    INSERT INTO chat.account_restriction_actions(admin_id, target_id, locked, reason)
    VALUES (p_actor_id, p_target_id, p_locked, btrim(p_reason));
END $$;

-- Old clients may still unlock, but cannot bypass the mandatory decision for a restriction.
CREATE OR REPLACE FUNCTION chat.set_account_locked(p_actor_id bigint, p_target_id bigint, p_locked boolean)
RETURNS void LANGUAGE plpgsql SET search_path = chat, pg_temp AS $$
BEGIN
    PERFORM chat.set_account_locked(p_actor_id, p_target_id, p_locked, NULL);
END $$;

CREATE OR REPLACE FUNCTION chat.guard_message() RETURNS trigger
LANGUAGE plpgsql SET search_path = chat, pg_temp AS $$
DECLARE v_conversation chat.conversations%ROWTYPE; v_peer bigint; v_next bigint;
BEGIN
    SELECT * INTO v_conversation FROM chat.conversations WHERE conversation_id = NEW.conversation_id FOR UPDATE;
    IF NOT FOUND THEN RAISE EXCEPTION 'Conversation does not exist' USING ERRCODE = '23503'; END IF;
    IF v_conversation.type = 'DIRECT' THEN
        SELECT user_id INTO v_peer FROM chat.conversation_members
        WHERE conversation_id = NEW.conversation_id AND user_id <> NEW.sender_id;
        IF v_peer IS NULL THEN RAISE EXCEPTION 'Direct conversation is incomplete' USING ERRCODE = '23514'; END IF;
        PERFORM chat.lock_user_pair(NEW.sender_id, v_peer);
        -- Membership is checked before revealing a recipient's permitted availability state.
        IF EXISTS (SELECT 1 FROM chat.conversation_members WHERE conversation_id = NEW.conversation_id
                AND user_id = NEW.sender_id AND left_at IS NULL)
           AND EXISTS (SELECT 1 FROM chat.users WHERE user_id = v_peer AND status = 'LOCKED') THEN
            RAISE EXCEPTION 'Recipient is restricted' USING ERRCODE = 'P2104';
        END IF;
        PERFORM chat.require_active_user(LEAST(NEW.sender_id, v_peer));
        PERFORM chat.require_active_user(GREATEST(NEW.sender_id, v_peer));
        IF chat.pair_is_blocked(NEW.sender_id, v_peer) THEN
            RAISE EXCEPTION 'Direct messages are unavailable for a blocked pair' USING ERRCODE = '23514';
        END IF;
    ELSE
        PERFORM chat.require_active_user(NEW.sender_id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM chat.conversation_members
        WHERE conversation_id = NEW.conversation_id AND user_id = NEW.sender_id AND left_at IS NULL) THEN
        RAISE EXCEPTION 'Sender must be a current member' USING ERRCODE = '23514';
    END IF;
    IF v_conversation.encryption_mode = 'NONE' AND (NEW.content IS NULL OR NEW.key_version IS NOT NULL) THEN
        RAISE EXCEPTION 'This conversation requires a plaintext payload' USING ERRCODE = '23514';
    ELSIF v_conversation.encryption_mode = 'E2EE' THEN
        IF NEW.content IS NOT NULL OR NEW.key_version IS NULL OR NOT EXISTS (
            SELECT 1 FROM chat.group_key_versions WHERE conversation_id = NEW.conversation_id
                AND key_version = NEW.key_version AND retired_at IS NULL) THEN
            RAISE EXCEPTION 'E2EE requires ciphertext and the current group key version' USING ERRCODE = '23514';
        END IF;
    END IF;
    SELECT COALESCE(max(message_seq), 0) + 1 INTO v_next FROM chat.messages WHERE conversation_id = NEW.conversation_id;
    IF NEW.message_seq IS NOT NULL AND NEW.message_seq <> v_next THEN
        RAISE EXCEPTION 'message_seq must be the next sequence (%)', v_next USING ERRCODE = '23514';
    END IF;
    NEW.message_seq := v_next;
    NEW.sent_at := clock_timestamp();
    RETURN NEW;
END $$;

REVOKE ALL ON chat.account_restriction_actions FROM PUBLIC;
REVOKE EXECUTE ON FUNCTION chat.set_account_locked(bigint,bigint,boolean,text) FROM PUBLIC;
DO $$ BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'relay_backend') THEN
        GRANT SELECT, INSERT ON chat.account_restriction_actions TO relay_backend;
        GRANT USAGE, SELECT ON SEQUENCE chat.account_restriction_actions_action_id_seq TO relay_backend;
        GRANT EXECUTE ON FUNCTION chat.set_account_locked(bigint,bigint,boolean,text) TO relay_backend;
    END IF;
END $$;
