-- Independent reference queries: only base tables, no application statistics helpers/views.
-- Read-only persistent data; temporary objects are rolled back. psql exits on failure.
\set ON_ERROR_STOP on
\pset pager off
\pset null '(null)'
\if :{?selected_year}
\else
\set selected_year 2024
\endif
\if :{?from_utc}
\else
\set from_utc '2024-01-01 00:00:00+00'
\endif
\if :{?until_utc}
\else
\set until_utc '2025-01-01 00:00:00+00'
\endif
BEGIN;
SET LOCAL TIME ZONE 'UTC';
CREATE TEMP TABLE ref_parameters AS
SELECT :'selected_year'::integer AS selected_year,
       :'from_utc'::timestamptz AS from_utc, :'until_utc'::timestamptz AS until_utc;
DO $$
BEGIN
    IF current_database() <> 'relay_acceptance' THEN
        RAISE EXCEPTION 'Use the isolated relay_acceptance database';
    END IF;
    IF EXISTS (SELECT 1 FROM ref_parameters WHERE from_utc >= until_utc) THEN
        RAISE EXCEPTION 'from_utc must be earlier than until_utc';
    END IF;
END $$;

\echo 'Acceptance accounts: role/status availability; hash payload is checked separately'
SELECT username,email,system_role,status FROM chat.users ORDER BY username;

\echo 'Admin 5: registrations in [from_utc, until_utc), name A-Z'
CREATE TEMP VIEW ref_registrations AS
SELECT u.* FROM chat.users u CROSS JOIN ref_parameters p
WHERE u.created_at >= p.from_utc AND u.created_at < p.until_utc;
SELECT username,full_name,created_at FROM ref_registrations
ORDER BY lower(full_name) COLLATE "C",username;
\echo 'Admin 5a/b: literal name substring COR, newest first'
SELECT username,created_at FROM ref_registrations
WHERE strpos(lower(full_name),lower('COR')) > 0 ORDER BY created_at DESC,username;
\echo 'Admin 5a: oldest and newest order'
SELECT 'oldest' AS ordering,string_agg(username,',' ORDER BY created_at,username) AS usernames FROM ref_registrations
UNION ALL
SELECT 'newest',string_agg(username,',' ORDER BY created_at DESC,username) FROM ref_registrations;

\echo 'Admin 6 and 9: twelve UTC months, including zeros'
CREATE TEMP VIEW ref_months AS
SELECT m,make_timestamptz(p.selected_year,m,1,0,0,0,'UTC') AS start_at
FROM ref_parameters p CROSS JOIN generate_series(1,12) m;
CREATE TEMP VIEW ref_monthly AS
SELECT m.m AS month,
    (SELECT count(*) FROM chat.users u
     WHERE u.created_at >= m.start_at AND u.created_at < m.start_at+interval '1 month') AS registrations,
    (SELECT count(DISTINCT a.user_id) FROM chat.activity_logs a
     WHERE a.event_type='APP_OPEN' AND a.occurred_at >= m.start_at
       AND a.occurred_at < m.start_at+interval '1 month') AS opening_users
FROM ref_months m;
SELECT * FROM ref_monthly ORDER BY month;

\echo 'Admin 7: direct friends and union of direct plus two-hop friends, excluding self'
CREATE TEMP VIEW ref_edges AS
SELECT user_id_1 AS source,user_id_2 AS target FROM chat.friendships
UNION ALL SELECT user_id_2,user_id_1 FROM chat.friendships;
CREATE TEMP VIEW ref_reachable AS
SELECT source,target FROM ref_edges
UNION -- removes overlap between paths and between direct/two-hop friends
SELECT e.source,f.target FROM ref_edges e JOIN ref_edges f ON f.source=e.target
WHERE e.source<>f.target;
CREATE TEMP VIEW ref_friends AS
SELECT u.user_id,u.username,u.full_name,u.created_at,
    (SELECT count(*) FROM ref_edges e WHERE e.source=u.user_id) AS direct_friends,
    (SELECT count(*) FROM ref_reachable r WHERE r.source=u.user_id) AS extended_friends
FROM chat.users u;
SELECT username,direct_friends,extended_friends FROM ref_friends ORDER BY username;
\echo 'Admin 7a/b/c: fixture name filter, comparison against 2, name A-Z'
SELECT v.comparison,COALESCE(string_agg(f.username,',' ORDER BY lower(f.full_name) COLLATE "C",f.username),'') AS usernames
FROM (VALUES ('='),('<'),('>')) v(comparison)
LEFT JOIN ref_friends f ON strpos(lower(f.full_name),'acceptance')>0 AND
    CASE v.comparison WHEN '=' THEN f.direct_friends=2 WHEN '<' THEN f.direct_friends<2 ELSE f.direct_friends>2 END
GROUP BY v.comparison ORDER BY v.comparison;

-- PROVISIONAL interpretation: count participants/groups a user sent to.
-- The lecturer does not define sent-only vs received participation; see ACCEPTANCE_MATRIX.md.
CREATE TEMP VIEW ref_private_sends AS
SELECT m.sender_id,m.sent_at,peer.user_id AS person_id
FROM chat.messages m JOIN chat.conversations c USING(conversation_id)
JOIN chat.conversation_members peer ON peer.conversation_id=m.conversation_id AND peer.user_id<>m.sender_id
WHERE c.type='DIRECT';
CREATE TEMP VIEW ref_group_sends AS
SELECT m.sender_id,m.sent_at,m.conversation_id FROM chat.messages m
JOIN chat.conversations c USING(conversation_id) WHERE c.type='GROUP';
CREATE TEMP VIEW ref_activity_range AS
SELECT u.user_id,u.username,u.full_name,u.created_at,
    (SELECT count(*) FROM chat.activity_logs a WHERE a.user_id=u.user_id AND a.event_type='APP_OPEN'
       AND a.occurred_at>=p.from_utc AND a.occurred_at<p.until_utc) AS opens,
    (SELECT count(DISTINCT s.person_id) FROM ref_private_sends s WHERE s.sender_id=u.user_id
       AND s.sent_at>=p.from_utc AND s.sent_at<p.until_utc) AS people,
    (SELECT count(DISTINCT s.conversation_id) FROM ref_group_sends s WHERE s.sender_id=u.user_id
       AND s.sent_at>=p.from_utc AND s.sent_at<p.until_utc) AS groups
FROM chat.users u CROSS JOIN ref_parameters p;
\echo 'Admin 8 diagnostic: all users, including inactive controls (not the acceptance list)'
SELECT username,opens,people,groups FROM ref_activity_range ORDER BY username;
CREATE TEMP VIEW ref_active_range AS
SELECT * FROM ref_activity_range WHERE opens+people+groups>0;
\echo 'Admin 8 acceptance candidate: only users with activity in the selected range'
SELECT username,opens,people,groups FROM ref_active_range
ORDER BY lower(full_name) COLLATE "C",username;
\echo 'Admin 8a/b/c: selected-range active users, Acceptance name filter, each metric compared with 2'
CREATE TEMP VIEW ref_range_filters AS
SELECT metric,comparison,COALESCE(string_agg(username,',' ORDER BY created_at DESC,username),'') AS usernames
FROM (VALUES ('opens'),('people'),('groups')) m(metric)
CROSS JOIN (VALUES ('='),('<'),('>')) v(comparison)
LEFT JOIN ref_active_range a ON strpos(lower(a.full_name),'acceptance')>0 AND
    CASE v.comparison
        WHEN '=' THEN (CASE m.metric WHEN 'opens' THEN a.opens WHEN 'people' THEN a.people ELSE a.groups END)=2
        WHEN '<' THEN (CASE m.metric WHEN 'opens' THEN a.opens WHEN 'people' THEN a.people ELSE a.groups END)<2
        ELSE (CASE m.metric WHEN 'opens' THEN a.opens WHEN 'people' THEN a.people ELSE a.groups END)>2 END
GROUP BY metric,comparison;
SELECT * FROM ref_range_filters ORDER BY metric,comparison;

\echo 'Admin 8: lifetime controls for runtime messages; fixed counts, variable timestamps'
CREATE TEMP VIEW ref_activity_all AS
SELECT u.user_id,u.username,u.full_name,u.created_at,
    (SELECT count(*) FROM chat.activity_logs a WHERE a.user_id=u.user_id AND a.event_type='APP_OPEN') AS opens,
    (SELECT count(DISTINCT s.person_id) FROM ref_private_sends s WHERE s.sender_id=u.user_id) AS people,
    (SELECT count(DISTINCT s.conversation_id) FROM ref_group_sends s WHERE s.sender_id=u.user_id) AS groups
FROM chat.users u;
SELECT username,opens,people,groups FROM ref_activity_all ORDER BY username;
\echo 'Diagnostic lifetime matrix: includes inactive zero controls; not selected-range acceptance'
SELECT metric,comparison,COALESCE(string_agg(username,',' ORDER BY created_at DESC,username),'') AS usernames
FROM (VALUES ('opens'),('people'),('groups')) m(metric)
CROSS JOIN (VALUES ('='),('<'),('>')) v(comparison)
LEFT JOIN ref_activity_all a ON strpos(lower(a.full_name),'acceptance')>0 AND
    CASE v.comparison
        WHEN '=' THEN (CASE m.metric WHEN 'opens' THEN a.opens WHEN 'people' THEN a.people ELSE a.groups END)=2
        WHEN '<' THEN (CASE m.metric WHEN 'opens' THEN a.opens WHEN 'people' THEN a.people ELSE a.groups END)<2
        ELSE (CASE m.metric WHEN 'opens' THEN a.opens WHEN 'people' THEN a.people ELSE a.groups END)>2 END
GROUP BY metric,comparison ORDER BY metric,comparison;
\echo 'Admin 7/8 sorting controls: Acceptance users by name, oldest, newest'
SELECT 'name' AS ordering,string_agg(username,',' ORDER BY lower(full_name) COLLATE "C",username) AS usernames
FROM ref_activity_all WHERE strpos(lower(full_name),'acceptance')>0
UNION ALL SELECT 'oldest',string_agg(username,',' ORDER BY created_at,username)
FROM ref_activity_all WHERE strpos(lower(full_name),'acceptance')>0
UNION ALL SELECT 'newest',string_agg(username,',' ORDER BY created_at DESC,username)
FROM ref_activity_all WHERE strpos(lower(full_name),'acceptance')>0;

\echo 'Supporting records'
SELECT 'users' AS object,count(*) AS rows FROM chat.users
UNION ALL SELECT 'friendships',count(*) FROM chat.friendships
UNION ALL SELECT 'conversations',count(*) FROM chat.conversations
UNION ALL SELECT 'messages',count(*) FROM chat.messages
UNION ALL SELECT 'activity_logs',count(*) FROM chat.activity_logs
UNION ALL SELECT 'login_history',count(*) FROM chat.login_history
UNION ALL SELECT 'spam_reports',count(*) FROM chat.spam_reports ORDER BY object;
SELECT status,count(*) FROM chat.spam_reports GROUP BY status ORDER BY status;

-- Known-record assertions are separate from the reference implementation above.
-- They intentionally fail after interactive testing; reset before baseline verification.
DO $$
BEGIN
    IF (SELECT count(*) FROM chat.users)<>11 OR (SELECT count(*) FROM chat.messages)<>16
       OR (SELECT count(*) FROM chat.conversations)<>9 OR (SELECT count(*) FROM chat.friendships)<>6
       OR (SELECT count(*) FROM chat.activity_logs)<>30 OR (SELECT count(*) FROM chat.login_history)<>9
       OR (SELECT count(*) FROM chat.spam_reports)<>3 THEN
        RAISE EXCEPTION 'FAIL: fixture table totals';
    END IF;
    IF (SELECT count(*) FROM chat.users WHERE status='ACTIVE' AND system_role='USER')<>10
       OR NOT EXISTS (SELECT 1 FROM chat.users WHERE username='relay.admin' AND system_role='ADMIN' AND status='ACTIVE')
       OR EXISTS (SELECT 1 FROM chat.users WHERE password_hash IS DISTINCT FROM
           (SELECT password_hash FROM chat.users WHERE username='alex.morgan')) THEN
        RAISE EXCEPTION 'FAIL: active User/Admin accounts with shared demo hash';
    END IF;
    IF EXISTS (
        SELECT 1 FROM (VALUES
            ('acc.ada',2,3,6,2,2),('acc.ben',2,4,2,1,1),('acc.cora',2,4,2,1,2),
            ('acc.dan',3,4,1,1,0),('acc.eva',1,3,0,0,0),('acc.finn',0,0,0,0,0),
            ('alex.morgan',1,1,1,1,1),('sophia.chen',1,1,1,1,0),
            ('marcus.johnson',0,0,1,0,1),('sarah.connor',0,0,0,0,0),('relay.admin',0,0,0,0,0)
        ) e(username,direct_friends,extended_friends,opens,people,groups)
        LEFT JOIN ref_friends f USING(username) LEFT JOIN ref_activity_all a USING(username)
        WHERE f.user_id IS NULL OR a.user_id IS NULL OR
          (f.direct_friends,f.extended_friends,a.opens,a.people,a.groups)
          IS DISTINCT FROM (e.direct_friends,e.extended_friends,e.opens,e.people,e.groups)
    ) THEN RAISE EXCEPTION 'FAIL: known friendship/lifetime activity counts'; END IF;
    IF (SELECT count(*) FROM chat.spam_reports WHERE status='PENDING')<>2
       OR (SELECT count(*) FROM chat.spam_reports WHERE status='DISMISSED')<>1 THEN
        RAISE EXCEPTION 'FAIL: spam report status totals';
    END IF;
    IF EXISTS (
        (SELECT sender_id,conversation_id,sent_at,count(*) FROM chat.messages GROUP BY 1,2,3
         EXCEPT
         SELECT user_id,conversation_id,occurred_at,count(*) FROM chat.activity_logs
         WHERE event_type='MESSAGE_SENT' GROUP BY 1,2,3)
        UNION ALL
        (SELECT user_id,conversation_id,occurred_at,count(*) FROM chat.activity_logs
         WHERE event_type='MESSAGE_SENT' GROUP BY 1,2,3
         EXCEPT
         SELECT sender_id,conversation_id,sent_at,count(*) FROM chat.messages GROUP BY 1,2,3)
    ) THEN RAISE EXCEPTION 'FAIL: message trigger activity correspondence'; END IF;
    IF (SELECT selected_year=2024 FROM ref_parameters) AND EXISTS (
        SELECT 1 FROM (VALUES (1,2,2),(2,0,0),(3,1,3),(4,0,0),(5,0,0),(6,0,0),
            (7,0,0),(8,0,0),(9,0,0),(10,0,0),(11,0,0),(12,1,2)) e(month,registrations,opening_users)
        JOIN ref_monthly a USING(month)
        WHERE (a.registrations,a.opening_users) IS DISTINCT FROM (e.registrations,e.opening_users)
    ) THEN RAISE EXCEPTION 'FAIL: 2024 monthly counts'; END IF;
    IF (SELECT selected_year IN (2023,2025) FROM ref_parameters) AND EXISTS (
        SELECT 1 FROM ref_monthly m CROSS JOIN ref_parameters p
        WHERE m.registrations<>CASE WHEN m.month=CASE p.selected_year WHEN 2023 THEN 12 ELSE 1 END THEN 1 ELSE 0 END
           OR m.opening_users<>CASE WHEN m.month=CASE p.selected_year WHEN 2023 THEN 12 ELSE 1 END THEN 1 ELSE 0 END
    ) THEN RAISE EXCEPTION 'FAIL: alternate-year monthly counts'; END IF;
    IF (SELECT from_utc='2024-01-01 00:00:00+00' AND until_utc='2025-01-01 00:00:00+00' FROM ref_parameters) THEN
        IF (SELECT array_agg(username ORDER BY created_at,username) FROM ref_registrations)
             IS DISTINCT FROM ARRAY['acc.ben','acc.dan','acc.cora','acc.eva']::varchar[]
           OR (SELECT sum(opens) FROM ref_activity_range)<>9
           OR (SELECT sum(people+groups) FROM ref_activity_range)<>0 THEN
            RAISE EXCEPTION 'FAIL: 2024 range boundaries/activity';
        END IF;
        IF EXISTS (
            SELECT 1 FROM (VALUES ('acc.ada',4),('acc.ben',2),('acc.cora',2),
                ('acc.dan',1),('acc.eva',0),('acc.finn',0)) e(username,opens)
            LEFT JOIN ref_activity_range a USING(username)
            WHERE a.opens IS DISTINCT FROM e.opens
        ) THEN RAISE EXCEPTION 'FAIL: known 2024 per-user openings'; END IF;
        IF (SELECT string_agg(username,',' ORDER BY lower(full_name) COLLATE "C",username) FROM ref_active_range)
               IS DISTINCT FROM 'acc.ada,acc.ben,acc.cora,acc.dan'
           OR (SELECT string_agg(username,',' ORDER BY lower(full_name) COLLATE "C",username) FROM ref_registrations)
               IS DISTINCT FROM 'acc.ben,acc.cora,acc.dan,acc.eva'
           OR (SELECT string_agg(username,',' ORDER BY username) FROM ref_registrations
               WHERE strpos(lower(full_name),lower('COR'))>0) IS DISTINCT FROM 'acc.cora' THEN
            RAISE EXCEPTION 'FAIL: active-only list / registration name filter and sorting';
        END IF;
        IF EXISTS (
            SELECT 1 FROM (VALUES
                ('opens','=','acc.cora,acc.ben'),('opens','<','acc.dan'),('opens','>','acc.ada'),
                ('people','=',''),('people','<','acc.cora,acc.dan,acc.ben,acc.ada'),('people','>',''),
                ('groups','=',''),('groups','<','acc.cora,acc.dan,acc.ben,acc.ada'),('groups','>','')
            ) e(metric,comparison,usernames)
            LEFT JOIN ref_range_filters r USING(metric,comparison)
            WHERE r.usernames IS DISTINCT FROM e.usernames
        ) THEN RAISE EXCEPTION 'FAIL: selected-range activity filtering / newest sorting'; END IF;
    END IF;
    RAISE NOTICE 'PASS: known-record baseline assertions (database only)';
END $$;
ROLLBACK;
