CREATE TABLE IF NOT EXISTS chat.entities (
    entity_id       bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    identifier      varchar(64) NOT NULL,
    display_name    text NOT NULL,
    description     text,
    avatar_ref      text DEFAULT 'https://cdn.discordapp.com/embed/avatars/0.png',
    enabled         boolean NOT NULL DEFAULT true,
    CONSTRAINT ck_entities_identifier CHECK (identifier ~ '^[A-Za-z0-9_.-]{2,64}$'),
    CONSTRAINT ck_entities_display_name CHECK (display_name ~ '[^[:space:]]')
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_entities_identifier_ci ON chat.entities (lower(identifier));

CREATE TABLE IF NOT EXISTS chat.entity_members (
    entity_id       bigint NOT NULL REFERENCES chat.entities(entity_id) ON DELETE CASCADE,
    user_id         bigint NOT NULL REFERENCES chat.users(user_id) ON DELETE CASCADE,
    on_duty         boolean NOT NULL DEFAULT false,
    PRIMARY KEY (entity_id, user_id)
);

CREATE SEQUENCE IF NOT EXISTS chat.entity_queue_order_seq AS bigint;

CREATE TABLE IF NOT EXISTS chat.entity_threads (
    -- Share the ID sequence with ordinary chats so the client can key both by ID.
    thread_id       bigint PRIMARY KEY DEFAULT nextval('chat.conversations_conversation_id_seq'),
    entity_id       bigint NOT NULL REFERENCES chat.entities(entity_id) ON DELETE RESTRICT,
    requester_id    bigint NOT NULL REFERENCES chat.users(user_id) ON DELETE RESTRICT,
    assigned_responder_id bigint REFERENCES chat.users(user_id) ON DELETE RESTRICT,
    status          text NOT NULL DEFAULT 'QUEUED',
    queue_order     bigint NOT NULL DEFAULT nextval('chat.entity_queue_order_seq'),
    created_at      timestamptz NOT NULL DEFAULT clock_timestamp(),
    last_sequence   bigint NOT NULL DEFAULT 0,
    CONSTRAINT uq_entity_threads_requester UNIQUE (entity_id, requester_id),
    CONSTRAINT uq_entity_threads_thread_entity UNIQUE (thread_id, entity_id),
    CONSTRAINT ck_entity_threads_assignment CHECK (
        (status = 'QUEUED' AND assigned_responder_id IS NULL) OR
        (status = 'ASSIGNED' AND assigned_responder_id IS NOT NULL) OR
        status = 'RESOLVED'
    ),
    CONSTRAINT ck_entity_threads_not_self_assigned
        CHECK (assigned_responder_id IS DISTINCT FROM requester_id),
    CONSTRAINT ck_entity_threads_queue_order CHECK (queue_order > 0),
    CONSTRAINT ck_entity_threads_last_sequence CHECK (last_sequence >= 0)
);

CREATE INDEX IF NOT EXISTS ix_entity_threads_queue ON chat.entity_threads (entity_id, queue_order, thread_id)
    WHERE status = 'QUEUED';
CREATE INDEX IF NOT EXISTS ix_entity_threads_assigned ON chat.entity_threads (assigned_responder_id)
    WHERE status = 'ASSIGNED';

-- The send transaction allocates message_seq while holding the thread row lock.
CREATE TABLE IF NOT EXISTS chat.entity_messages (
    message_id            bigint PRIMARY KEY DEFAULT nextval('chat.messages_message_id_seq'),
    thread_id             bigint NOT NULL REFERENCES chat.entity_threads(thread_id) ON DELETE RESTRICT,
    message_seq           bigint NOT NULL,
    sender_id             bigint NOT NULL REFERENCES chat.users(user_id) ON DELETE RESTRICT,
    on_behalf_of_entity_id bigint,
    content               text NOT NULL,
    sent_at               timestamptz NOT NULL DEFAULT clock_timestamp(),
    CONSTRAINT uq_entity_messages_sequence UNIQUE (thread_id, message_seq),
    CONSTRAINT fk_entity_messages_entity FOREIGN KEY (thread_id, on_behalf_of_entity_id)
        REFERENCES chat.entity_threads(thread_id, entity_id),
    CONSTRAINT ck_entity_messages_sequence CHECK (message_seq > 0),
    CONSTRAINT ck_entity_messages_content CHECK (content ~ '[^[:space:]]')
);

CREATE TABLE IF NOT EXISTS chat.entity_thread_reads (
    thread_id           bigint NOT NULL REFERENCES chat.entity_threads(thread_id) ON DELETE CASCADE,
    user_id             bigint NOT NULL REFERENCES chat.users(user_id) ON DELETE CASCADE,
    read_through_seq    bigint NOT NULL DEFAULT 0,
    cleared_through_seq bigint NOT NULL DEFAULT 0,
    PRIMARY KEY (thread_id, user_id),
    CONSTRAINT ck_entity_thread_reads_boundaries CHECK (read_through_seq >= 0 AND cleared_through_seq >= 0)
);

CREATE TABLE IF NOT EXISTS chat.entity_hidden_messages (
    user_id    bigint NOT NULL REFERENCES chat.users(user_id) ON DELETE CASCADE,
    message_id bigint NOT NULL REFERENCES chat.entity_messages(message_id) ON DELETE CASCADE,
    hidden_at  timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (user_id, message_id)
);

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'relay_backend') THEN
        GRANT USAGE ON SCHEMA chat TO relay_backend;
        GRANT SELECT, INSERT, UPDATE, DELETE ON
            chat.entities, chat.entity_members, chat.entity_threads, chat.entity_messages,
            chat.entity_thread_reads, chat.entity_hidden_messages TO relay_backend;
        GRANT USAGE, SELECT ON SEQUENCE
            chat.entities_entity_id_seq, chat.entity_queue_order_seq,
            chat.conversations_conversation_id_seq, chat.messages_message_id_seq TO relay_backend;
    END IF;
END $$;
