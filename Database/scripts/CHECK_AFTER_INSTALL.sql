-- Chi doc, chay sau khi cai moi hoac nang cap. Schema gom 25 bang, ke ca nhat ky khoa tai khoan.
SELECT count(*) AS total_chat_tables
FROM information_schema.tables WHERE table_schema='chat' AND table_type='BASE TABLE';

SELECT count(*) AS users_missing_settings
FROM chat.users u LEFT JOIN chat.user_settings s USING(user_id) WHERE s.user_id IS NULL;

SELECT count(*) AS group_invitations_pointing_to_direct
FROM chat.group_invitations i JOIN chat.conversations c USING(conversation_id) WHERE c.type<>'GROUP';

SELECT count(*) AS accepted_invites_without_membership_history
FROM chat.group_invitations i WHERE i.status='ACCEPTED' AND NOT EXISTS(
    SELECT 1 FROM chat.conversation_members m WHERE m.conversation_id=i.conversation_id AND m.user_id=i.invitee_id);

SELECT count(*) AS decisions_still_pending
FROM chat.moderation_actions a JOIN chat.spam_reports r USING(report_id) WHERE r.status='PENDING';

-- Cac report da xu ly tu truoc co the chua co admin/notes; day la thong tin lich su, khong tu bia du lieu.
SELECT r.report_id,r.status,a.action_type,a.admin_id,a.notes
FROM chat.spam_reports r LEFT JOIN chat.moderation_actions a USING(report_id) ORDER BY r.report_id;

-- V2-19: bon cot kiem tra ben duoi phai la mang rong {}.
WITH expected_tables(name) AS (
    VALUES ('entities'), ('entity_members'), ('entity_threads'),
           ('entity_messages'), ('entity_thread_reads'), ('entity_hidden_messages')
), expected_constraints(table_name, name, kind) AS (
    VALUES
        ('entity_members', 'entity_members_pkey', 'p'),
        ('entity_members', 'entity_members_entity_id_fkey', 'f'),
        ('entity_members', 'entity_members_user_id_fkey', 'f'),
        ('entity_threads', 'uq_entity_threads_requester', 'u'),
        ('entity_threads', 'ck_entity_threads_assignment', 'c'),
        ('entity_threads', 'ck_entity_threads_not_self_assigned', 'c'),
        ('entity_messages', 'uq_entity_messages_sequence', 'u'),
        ('entity_messages', 'fk_entity_messages_entity', 'f'),
        ('entity_thread_reads', 'entity_thread_reads_thread_id_fkey', 'f'),
        ('entity_hidden_messages', 'entity_hidden_messages_message_id_fkey', 'f')
), expected_indexes(table_name, name, needs_unique, needs_partial) AS (
    VALUES
        ('entities', 'uq_entities_identifier_ci', true, false),
        ('entity_threads', 'ix_entity_threads_queue', false, true),
        ('entity_threads', 'ix_entity_threads_assigned', false, true)
), expected_sequences(table_name, column_name, sequence_name) AS (
    VALUES
        ('entity_threads', 'thread_id', 'conversations_conversation_id_seq'),
        ('entity_threads', 'queue_order', 'entity_queue_order_seq'),
        ('entity_messages', 'message_id', 'messages_message_id_seq')
)
SELECT
    ARRAY(SELECT name FROM expected_tables t WHERE NOT EXISTS (
        SELECT 1 FROM information_schema.tables s
        WHERE s.table_schema = 'chat' AND s.table_type = 'BASE TABLE' AND s.table_name = t.name
    ) ORDER BY name) AS missing_entity_tables,
    ARRAY(SELECT name FROM expected_constraints e WHERE NOT EXISTS (
        SELECT 1 FROM pg_constraint c
        WHERE c.conrelid = to_regclass('chat.' || e.table_name)
            AND c.conname = e.name AND c.contype::text = e.kind AND c.convalidated
    ) ORDER BY name) AS missing_entity_constraints,
    ARRAY(SELECT name FROM expected_indexes e WHERE NOT EXISTS (
        SELECT 1 FROM pg_index i
        WHERE i.indexrelid = to_regclass('chat.' || e.name)
            AND i.indrelid = to_regclass('chat.' || e.table_name)
            AND i.indisvalid AND i.indisunique = e.needs_unique
            AND (i.indpred IS NOT NULL) = e.needs_partial
    ) ORDER BY name) AS missing_entity_indexes,
    ARRAY(SELECT table_name || '.' || column_name FROM expected_sequences e WHERE NOT EXISTS (
        SELECT 1 FROM pg_attrdef d
        JOIN pg_attribute a ON a.attrelid = d.adrelid AND a.attnum = d.adnum
        JOIN pg_depend dep ON dep.classid = 'pg_attrdef'::regclass AND dep.objid = d.oid
        WHERE d.adrelid = to_regclass('chat.' || e.table_name) AND a.attname = e.column_name
            AND dep.refclassid = 'pg_class'::regclass
            AND dep.refobjid = to_regclass('chat.' || e.sequence_name)
    ) ORDER BY table_name, column_name) AS invalid_entity_sequence_defaults;
