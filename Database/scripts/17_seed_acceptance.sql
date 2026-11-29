-- Acceptance only: run 00_install.sql, then 16_seed_demo.sql, then this file.
-- One-shot fixture; reset by recreating relay_acceptance. No trigger bypasses.
-- Fixed registrations/openings/logins; service-generated timestamps remain runtime.
\set ON_ERROR_STOP on
BEGIN;
SET LOCAL TIME ZONE 'UTC';
DO $$
BEGIN
    IF current_database() <> 'relay_acceptance'
       OR (inet_server_addr() IS NOT NULL AND inet_server_addr() NOT IN
           ('127.0.0.1'::inet, '::1'::inet)) THEN
        RAISE EXCEPTION 'Use only the isolated local database relay_acceptance';
    END IF;
    IF (SELECT count(*) FROM chat.users) <> 5
       OR (SELECT count(*) FROM chat.users WHERE username IN
           ('alex.morgan','sophia.chen','marcus.johnson','sarah.connor','relay.admin')) <> 5
       OR (SELECT count(*) FROM chat.messages) <> 4
       OR (SELECT count(*) FROM chat.conversations) <> 2
       OR EXISTS (SELECT 1 FROM chat.users WHERE created_at < '2026-01-01 00:00:00+00') THEN
        RAISE EXCEPTION 'Requires a fresh, unmodified 16_seed_demo.sql baseline (outside historical fixture dates)';
    END IF;
END $$;

-- These insert paths accept explicit dates and keep all integrity triggers enabled.
-- Service helpers do not accept historical timestamps for these records.
INSERT INTO chat.users(username,email,password_hash,full_name,created_at)
SELECT v.username, v.username || '@example.com', demo.password_hash, v.full_name, v.created_at
FROM (VALUES
    ('acc.ada',  'Acceptance Ada',  timestamptz '2023-12-31 23:59:59+00'),
    ('acc.ben',  'Acceptance Ben',  timestamptz '2024-01-01 00:00:00+00'),
    ('acc.cora', 'Acceptance Cora', timestamptz '2024-03-01 00:00:00+00'),
    ('acc.dan',  'Acceptance Dan',  timestamptz '2024-01-31 23:59:59+00'),
    ('acc.eva',  'Acceptance Eva',  timestamptz '2024-12-31 00:00:00+00'),
    ('acc.finn', 'Acceptance Finn', timestamptz '2025-01-01 00:00:00+00')
) AS v(username,full_name,created_at)
CROSS JOIN (SELECT password_hash FROM chat.users WHERE username='alex.morgan') demo;

-- Diamond Ada--Ben--Dan--Cora--Ada, plus Dan--Eva. Finn has no friends.
INSERT INTO chat.friendships(user_id_1,user_id_2,created_at)
SELECT least(a.user_id,b.user_id), greatest(a.user_id,b.user_id), '2025-01-02 00:00:00+00'
FROM (VALUES ('acc.ada','acc.ben'),('acc.ada','acc.cora'),
             ('acc.ben','acc.dan'),('acc.cora','acc.dan'),('acc.dan','acc.eva')) v(a,b)
JOIN chat.users a ON a.username=v.a JOIN chat.users b ON b.username=v.b;

INSERT INTO chat.activity_logs(user_id,event_type,occurred_at)
SELECT u.user_id,'APP_OPEN',v.at FROM (VALUES
    ('acc.ada',  timestamptz '2023-12-31 23:59:59+00'),
    ('acc.ada',  timestamptz '2024-01-01 00:00:00+00'),
    ('acc.ada',  timestamptz '2024-01-01 00:01:00+00'),
    ('acc.ada',  timestamptz '2024-01-02 12:00:00+00'),
    ('acc.ben',  timestamptz '2024-01-31 23:59:59+00'),
    ('acc.ada',  timestamptz '2024-03-01 00:00:00+00'),
    ('acc.ben',  timestamptz '2024-03-01 12:00:00+00'),
    ('acc.cora', timestamptz '2024-04-01 00:30:00+07'), -- March in UTC, April in Saigon
    ('acc.cora', timestamptz '2024-12-31 23:59:58+00'),
    ('acc.dan',  timestamptz '2024-12-31 23:59:59+00'),
    ('acc.ada',  timestamptz '2025-01-01 00:00:00+00')
) v(username,at) JOIN chat.users u USING(username);

INSERT INTO chat.login_history(user_id,logged_in_at)
SELECT u.user_id,v.at FROM (VALUES
    ('acc.ada',  timestamptz '2024-01-01 00:00:00+00'),
    ('acc.ada',  timestamptz '2024-01-02 12:00:00+00'),
    ('acc.ben',  timestamptz '2024-01-31 23:59:59+00'),
    ('acc.cora', timestamptz '2024-04-01 00:30:00+07'),
    ('acc.eva',  timestamptz '2024-12-31 12:00:00+00')
) v(username,at) JOIN chat.users u USING(username);

DO $$
DECLARE
    a bigint; b bigint; c bigint; d bigint; e bigint; admin_id bigint;
    ab bigint; ac bigint; de bigint; g1 bigint; g2 bigint;
    reported_message bigint; report_id bigint;
BEGIN
    SELECT user_id INTO STRICT a FROM chat.users WHERE username='acc.ada';
    SELECT user_id INTO STRICT b FROM chat.users WHERE username='acc.ben';
    SELECT user_id INTO STRICT c FROM chat.users WHERE username='acc.cora';
    SELECT user_id INTO STRICT d FROM chat.users WHERE username='acc.dan';
    SELECT user_id INTO STRICT e FROM chat.users WHERE username='acc.eva';
    SELECT user_id INTO STRICT admin_id FROM chat.users WHERE username='relay.admin';
    ab := chat.create_direct_conversation(a,b);
    ac := chat.create_direct_conversation(a,c);
    de := chat.create_direct_conversation(d,e);
    PERFORM chat.create_direct_conversation(b,e); -- empty, must not count as chatting
    g1 := chat.create_group(a,'Acceptance G1',ARRAY[b,c,d]);
    g2 := chat.create_group(a,'Acceptance G2',ARRAY[c,e]);
    PERFORM chat.create_group(b,'Acceptance Empty',ARRAY[d]);
    PERFORM chat.send_text_message(a,ab,'Acceptance private one');
    PERFORM chat.send_text_message(a,ab,'Acceptance private repeat');
    reported_message := chat.send_text_message(b,ab,'Acceptance private reply');
    PERFORM chat.submit_spam_report(a,reported_message,'Acceptance pending report');
    PERFORM chat.send_text_message(a,ac,'Acceptance second person');
    PERFORM chat.send_text_message(c,ac,'Acceptance second reply');
    PERFORM chat.send_text_message(d,de,'Acceptance receive-only Eva');
    PERFORM chat.send_text_message(a,g1,'Acceptance group one');
    PERFORM chat.send_text_message(a,g1,'Acceptance group repeat');
    PERFORM chat.send_text_message(b,g1,'Acceptance Ben group reply');
    reported_message := chat.send_text_message(c,g1,'Acceptance Cora group reply');
    report_id := chat.submit_spam_report(a,reported_message,'Acceptance dismissed report');
    PERFORM chat.moderate_report(admin_id,report_id,'DISMISS','Acceptance fixture decision');
    PERFORM chat.send_text_message(a,g2,'Acceptance group two');
    PERFORM chat.send_text_message(c,g2,'Acceptance Cora second group');
END $$;
SET CONSTRAINTS ALL IMMEDIATE;
COMMIT;
