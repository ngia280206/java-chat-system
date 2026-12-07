# V2-02 acceptance test data

Prepared for [issue #21](https://github.com/ngia280206/java-chat-system/issues/21). The lecturer coverage review and manual cases are in [ACCEPTANCE_MATRIX.md](ACCEPTANCE_MATRIX.md), covering every Admin 1–9 and User 1–12 item/subitem. No application acceptance result is implied. The course self-assessment form and live email/LLM readiness remain unresolved.

**Database verification passed, 2026-11-29, branch `Test_Matrix`, commit `652cdd3`.** PostgreSQL 16.15 in Ubuntu 24.04 WSL executed installation, both seeds and all reference assertions twice in a private temporary cluster. Dropping/recreating `relay_acceptance` produced byte-identical baseline outputs. Years 2023/2025, January 2024 and the actual runtime message-date range also passed. See [EXECUTION_LOG.txt](EXECUTION_LOG.txt) for captured outputs. Application acceptance remains NOT EXECUTED.

## Sources and scope

Review authority is `docs/C_Requirement.pdf`, pages 2–3. Its extracted text was verified identical to `Final Project.pdf`. Where the lecturer leaves behavior unspecified, the choices below are candidate project conventions, not requirements inferred from the mock. See the matrix for source gaps in reset email, LLM, multi-message deletion, search-hit navigation, group encryption and active-user filtering.

Read `docs/Final Project.pdf` (Admin 5–9), `Database/scripts/01_*.sql` through `15_*.sql`, `16_seed_demo.sql`, the database READMEs and existing SQL regression tests, `Backend/README.md`, frontend README/report/demo documentation, `AnalyticsController`, mock authentication/services and their tests. Issue [#21](https://github.com/ngia280206/java-chat-system/issues/21) has no comments. Also read [#20](https://github.com/ngia280206/java-chat-system/issues/20) (JDBC setup), [#23](https://github.com/ngia280206/java-chat-system/issues/23) (authentication integration) and [#29](https://github.com/ngia280206/java-chat-system/issues/29) (statistics integration). The related acceptance issues reserve application checks for [#24](https://github.com/ngia280206/java-chat-system/issues/24), [#26](https://github.com/ngia280206/java-chat-system/issues/26), [#28](https://github.com/ngia280206/java-chat-system/issues/28), [#30](https://github.com/ngia280206/java-chat-system/issues/30) and [#32](https://github.com/ngia280206/java-chat-system/issues/32).

The existing schema has 18 tables. No schema, trigger, application code or dependency changes are needed for these fixtures. `16_seed_demo.sql` is reused unchanged. The new seed is one-shot and transactional; it rejects other database names, non-loopback server addresses, an unexpected demo baseline, and reruns. Run as the local database owner using PostgreSQL 16+ and psql. Keep applications disconnected while preparing or checking the baseline.

## Accounts and password verification

All accounts below use the **development-only** password `DemoPass123!`. Use the first three User accounts as A/B/C and the Admin for application acceptance after a backend adapter exists.

| Role | Username | Email |
| --- | --- | --- |
| User A | alex.morgan | alex.morgan@example.com |
| User B | sophia.chen | sophia.chen@example.com |
| User C | marcus.johnson | marcus.johnson@example.com |
| Additional User | sarah.connor | sarah.connor@example.com |
| Admin | relay.admin | admin@relay.example |

The statistical users are `acc.ada`, `acc.ben`, `acc.cora`, `acc.dan`, `acc.eva`, `acc.finn`, all role USER, email `<username>@example.com`, with the same demo hash. All eleven accounts start ACTIVE. No real mailbox, production password or external service secret is used. These example addresses cannot establish real email acceptance.

**Actually executed:** the seed's bcrypt cost-12 payload matched `DemoPass123!` and rejected `WrongPass123!`, using already installed PyCryptodome 3.23.0. PyCryptodome accepts `$2a$`, so the check changed only the `$2b$` version marker in memory; for this ASCII password the bcrypt payload is compatible. The seed hash was not modified. Exact verification command (PowerShell, from repository root):

```powershell
@'
from pathlib import Path
import re
from Crypto.Protocol.KDF import bcrypt_check
text = Path('Database/scripts/16_seed_demo.sql').read_text(encoding='utf-8')
hash_text = re.search(r'\$2b\$12\$[^\x27]+', text).group()
check_hash = hash_text.replace('$2b$', '$2a$', 1).encode()
bcrypt_check(b'DemoPass123!', check_hash)
print('DemoPass123!: MATCH')
try:
    bcrypt_check(b'WrongPass123!', check_hash)
except ValueError:
    print('WrongPass123!: REJECTED')
else:
    raise AssertionError('wrong password accepted')
'@ | python -X utf8 -
```

**Authentication compatibility: NOT EXECUTED / blocked.** Backend currently provides only a JDBC connection check, not a password authenticator or bcrypt dependency. Frontend `InMemoryAuthService` compares mock credentials; it never reads `chat.users.password_hash`, and Admin currently has no authentication workflow. Thus this verifies the bcrypt payload, not the Java login path or `$2b$` support of a future Java library. Confirm the unchanged seed hash with the eventual server's verifier in #24. Do not add a hashing framework just for this data task.

## Setup, capture and reset

The PowerShell commands below are reusable examples; the actual run used extracted Ubuntu packages `postgresql-16`, `postgresql-client-16`, `libpq5` version `16.15-0ubuntu0.24.04.1` without installing system services or adding project dependencies. Cluster `/var/tmp/relay-acceptance.mZxgGn/data` used UTF-8, locale `C.UTF-8`, timezone UTC and a private Unix socket under that directory, port 55421, user `ky`. TCP listening was disabled. Local trust authentication was confined to the private cluster directory; no production credentials were used. JIT was disabled because the extracted runtime lacked optional LLVM. The server was stopped after verification.

Actual cluster commands (inside Ubuntu WSL; `work` is the temporary directory above, PostgreSQL `bin` on PATH and its extracted library directory on `LD_LIBRARY_PATH`):

```bash
export PGHOST="$work/socket" PGPORT=55421 PGUSER=ky PGDATABASE=relay_acceptance
initdb -D "$work/data" --locale=C.UTF-8 -E UTF8 --auth-local=trust --auth-host=reject
pg_ctl -D "$work/data" -l "$work/server.log" -o "-p 55421 -k $work/socket -c listen_addresses='' -c jit=off" -w start
# Each build: createdb -T template0 relay_acceptance, then the four psql -f commands below.
# Between builds: dropdb relay_acceptance. Both baseline outputs were compared with cmp/sha256sum.
pg_ctl -D "$work/data" -m fast -w stop
```

Always target an isolated local database; never substitute an existing application database. For the PowerShell examples, PostgreSQL tools must be on PATH. Authenticate interactively or with a local password file; do not record real passwords.

Run from the repository root. `createdb` must succeed; if the name already exists, inspect it before using the separate reset commands below. Installation is `00_install.sql` (which includes scripts 01–15), not a wildcard over all SQL files.

```powershell
$pgArgs = @('-h','127.0.0.1','-p','5432','-U','postgres')
createdb @pgArgs -T template0 relay_acceptance
if ($LASTEXITCODE -ne 0) { throw 'Database creation failed; stop' }
$dbArgs = $pgArgs + @('-d','relay_acceptance','-X','-v','ON_ERROR_STOP=1','-P','pager=off')
$captureDir = Join-Path $env:TEMP 'relay-acceptance-results'
New-Item -ItemType Directory -Force -Path $captureDir | Out-Null
foreach ($file in @('00_install.sql','16_seed_demo.sql','17_seed_acceptance.sql')) {
    psql @dbArgs -f "Database/scripts/$file" *> (Join-Path $captureDir "$file.log")
    if ($LASTEXITCODE -ne 0) { throw "Failed: $file; see captured log" }
}
psql @dbArgs -f Database/scripts/tests/acceptance_statistics.sql *> (Join-Path $captureDir 'baseline-1.txt')
if ($LASTEXITCODE -ne 0) { throw 'Reference verification failed' }
psql @dbArgs -c 'SELECT min(sent_at) AS first_message_utc,max(sent_at) AS last_message_utc FROM chat.messages;' *> (Join-Path $captureDir 'runtime-window-1.txt')
if ($LASTEXITCODE -ne 0) { throw 'Runtime window capture failed' }
Get-Content (Join-Path $captureDir 'baseline-1.txt')
```

The exact executed independent reference SQL is [acceptance_statistics.sql](../../Database/scripts/tests/acceptance_statistics.sql), including its known-record assertions. The script contains no calls to application aggregation functions or views; its temporary reference views query base tables and are rolled back. Defaults are year 2024 and `[2024-01-01T00:00Z, 2025-01-01T00:00Z)`. Alternate years/ranges below were also executed using the WSL connection settings:

```powershell
psql @dbArgs -v selected_year=2023 -f Database/scripts/tests/acceptance_statistics.sql
psql @dbArgs -v selected_year=2025 -f Database/scripts/tests/acceptance_statistics.sql
# Inclusive UI end date 2024-01-31 becomes exclusive midnight 2024-02-01 UTC.
psql @dbArgs -v 'from_utc=2024-01-01 00:00:00+00' -v 'until_utc=2024-02-01 00:00:00+00' -f Database/scripts/tests/acceptance_statistics.sql
# Actual runtime interval used in this verification:
psql @dbArgs -v 'from_utc=2026-11-29 00:00:00+00' -v 'until_utc=2026-11-30 00:00:00+00' -f Database/scripts/tests/acceptance_statistics.sql
```

Reset removes **only the disposable database created above**. Stop any acceptance clients first. No truncate, trigger disabling, clock replacement or schema migration is used. Repeat the complete installation, demo seed and acceptance seed, then compare the captured statistical outputs:

```powershell
dropdb @pgArgs relay_acceptance
if ($LASTEXITCODE -ne 0) { throw 'Reset failed; stop' }
createdb @pgArgs -T template0 relay_acceptance
if ($LASTEXITCODE -ne 0) { throw 'Database recreation failed; stop' }
foreach ($file in @('00_install.sql','16_seed_demo.sql','17_seed_acceptance.sql')) {
    psql @dbArgs -f "Database/scripts/$file" *> (Join-Path $captureDir "reset-$file.log")
    if ($LASTEXITCODE -ne 0) { throw "Failed: $file" }
}
psql @dbArgs -f Database/scripts/tests/acceptance_statistics.sql *> (Join-Path $captureDir 'baseline-2.txt')
if ($LASTEXITCODE -ne 0) { throw 'Second reference verification failed' }
psql @dbArgs -c 'SELECT min(sent_at) AS first_message_utc,max(sent_at) AS last_message_utc FROM chat.messages;' *> (Join-Path $captureDir 'runtime-window-2.txt')
if ($LASTEXITCODE -ne 0) { throw 'Second runtime window capture failed' }
$firstHash = (Get-FileHash (Join-Path $captureDir 'baseline-1.txt')).Hash
$secondHash = (Get-FileHash (Join-Path $captureDir 'baseline-2.txt')).Hash
if ($firstHash -ne $secondHash) { throw 'Baseline outputs differ; inspect both captures' }
'Baseline statistical outputs are identical'
```

This reset comparison deliberately excludes runtime timestamps from statistical output, retaining them in separate captures. Both actual baseline files had SHA-256 `9e40e323b0f01d41db346015ff0feb974194230bf59b99d31ee8e6357a323830`; `cmp` exited 0. Reuse the same PostgreSQL/psql version, parameters and formatting for byte comparison.

## Fixture values confirmed by PostgreSQL

Historical registrations are new records because `users_guard` forbids changing `created_at`. Demo account registrations, their existing three APP_OPENs/four logins, and all service-generated conversation/member/message/report/decision timestamps remain runtime. As agreed during this task, triggers stay enabled and runtime message timestamps are an explicit exception to fixed timestamps. Thus the historical statistics and lifetime counts are deterministic, but a complete byte-identical database or historical chat chronology is not provided.

| Fixture user | Registration UTC | Direct | Including two-hop | All-time openings | 2024 openings | People sent to | Groups sent in |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| acc.ada | 2023-12-31 23:59:59 | 2 | 3 | 6 | 4 | 2 | 2 |
| acc.ben | 2024-01-01 00:00:00 | 2 | 4 | 2 | 2 | 1 | 1 |
| acc.cora | 2024-03-01 00:00:00 | 2 | 4 | 2 | 2 | 1 | 2 |
| acc.dan | 2024-01-31 23:59:59 | 3 | 4 | 1 | 1 | 1 | 0 |
| acc.eva | 2024-12-31 00:00:00 | 1 | 3 | 0 | 0 | 0 | 0 |
| acc.finn | 2025-01-01 00:00:00 | 0 | 0 | 0 | 0 | 0 | 0 |

Friend edges are Ada–Ben, Ada–Cora, Ben–Dan, Cora–Dan, Dan–Eva. The two paths from Ada to Dan must count Dan once. Eva is three hops from Ada and must not enter Ada's extended count. Finn is isolated; demo Sarah and Admin also have no friends. Demo Alex–Sophia remains a separate component; pending requests do not count as friendships.

The default 2024 registration range includes Ben, Dan, Cora, Eva in chronological order, excludes Ada just before the start, and excludes Finn exactly at the end. It includes four registrations and nine opening events by four distinct users across the entire year. Ada opens three times in January but counts once in that month's active-users bar. Cora's `2024-04-01 00:30+07` event belongs to **March in UTC**.

| 2024 month | Registrations | Distinct users opening |
| --- | ---: | ---: |
| January | 2 | 2 |
| February | 0 | 0 |
| March | 1 | 3 |
| April | 0 | 0 |
| May | 0 | 0 |
| June | 0 | 0 |
| July | 0 | 0 |
| August | 0 | 0 |
| September | 0 | 0 |
| October | 0 | 0 |
| November | 0 | 0 |
| December | 1 | 2 |

2023 has one December registration/opening user; 2025 has one January registration/opening user (Finn registers, Ada opens). Other months in those years are zero, provided the demo was seeded after 2025; the current intended execution year is 2026. The seed rejects demo registrations within the historical test window.

Added private messages: Ada→Ben twice, Ben→Ada once, Ada→Cora once, Cora→Ada once, Dan→Eva once. Ben–Eva is an empty private conversation. G1 members Ada/Ben/Cora/Dan: Ada sends twice, Ben once, Cora once. G2 members Ada/Cora/Eva: Ada and Cora each send once. The third added group (Ben/Dan) is empty. Eva receives messages but never sends; under the provisional sent-only oracle her chat counts are zero. The lecturer does not specify whether receiving counts as chatting: under private send-or-receive participation Eva has one person, and all other seeded private-person counts stay the same. Mere empty membership is not evidence of an exchange. Added message totals: Ada 6, Ben 2, Cora 3, Dan 1 = 12.

The unchanged demo adds four messages: Alex/Sophia each send privately, Alex/Marcus each send in its group. Their lifetime `(opens, people, groups)` are Alex `(1,1,1)`, Sophia `(1,1,0)`, Marcus `(1,0,1)`, Sarah/Admin `(0,0,0)`.

Measured full database totals: **11 users, 6 friendship edges, 9 conversations, 16 messages, 30 activity rows, 9 login rows, 3 spam reports**. The seed defines 5 private/4 group conversations and 14 APP_OPEN/16 MESSAGE_SENT rows. Two reports were PENDING (demo and Ada reporting Ben); one was DISMISSED (Ada reporting Cora, decision by relay.admin). Five fixed login records belong to Ada twice and Ben/Cora/Eva once; login rows are not interchangeable with APP_OPEN events.

The default historical range contains no messages: all message timestamps are runtime. Run a range covering the captured execution dates to exercise date-filtered chat counts; compare against the lifetime table if that range includes every message. In 2024, activity-only rows are Ada/Ben/Cora/Dan with openings `(4,2,2,1)` and zero chats. Eva's 2024 login does not make her active under the chosen activity definition.

## Filtering and sorting confirmed by PostgreSQL

Reference name search uses a literal, case-insensitive display-name substring. The supplied constants have no surrounding whitespace; trim user-entered filters before applying the same rule, as the mock does. `%` and `_` have no wildcard meaning. SQL examples filter `Acceptance` to make the fixture subset explicit. `COR` selects only Cora; a nonexistent substring selects nobody. Do not silently filter by username when comparing a display-name filter.

| Filter on Acceptance users | Expected names, name A–Z |
| --- | --- |
| direct friends = 2 | Ada, Ben, Cora |
| direct friends < 2 | Eva, Finn |
| direct friends > 2 | Dan |
| lifetime opens = 2 | Ben, Cora |
| lifetime opens < 2 | Dan, Eva, Finn |
| lifetime opens > 2 | Ada |
| lifetime people = 2 | Ada |
| lifetime people < 2 | Ben, Cora, Dan, Eva, Finn |
| lifetime people > 2 | empty |
| lifetime groups = 2 | Ada, Cora |
| lifetime groups < 2 | Ben, Dan, Eva, Finn |
| lifetime groups > 2 | empty |

This lifetime matrix is a diagnostic over all six fixtures, including inactive controls; it is not the Admin 8 selected-range acceptance list. The SQL also prints the required active-only **2024 range** filter matrix, newest first: opens =2 gives Cora/Ben, <2 gives Dan, >2 gives Ada; people/groups <2 give Cora/Dan/Ben/Ada, with =2 and >2 empty. Eva/Finn remain excluded from this active list even for comparisons that match zero. The complete fixture sorting control is:

- Name A–Z: Ada, Ben, Cora, Dan, Eva, Finn.
- Oldest first: Ada, Ben, Dan, Cora, Eva, Finn.
- Newest first: Finn, Eva, Cora, Dan, Ben, Ada.

Within default registration results, name order is Ben, Cora, Dan, Eva; newest is Eva, Cora, Dan, Ben. Name/time ties use username ascending in the references for a deterministic order. The frontend comparator currently has no explicit tie-break for analytics; this fixture does not assert UI tie behavior.

## Business rules and remaining limitations

- Admin 5/6/7/9 references provisionally include all account roles/statuses. Here all accounts are ACTIVE. The lecturer does not specify treatment of Admin/locked/deleted accounts; confirm the population and test controlled transitions separately.
- Candidate date policy: inclusive calendar date inputs interpreted in **UTC**, converted to half-open instants `[start, midnight after end)`. Exactly-at-end events are excluded. This matches the mock but is not specified by the lecturer; confirm UTC versus Asia/Saigon before final acceptance.
- Candidate Admin 7 interpretation: distinct union of direct and exactly two-hop friends, excluding self, not unbounded transitive reach or a sum of path counts. Counts use the current graph rather than a historical snapshot; confirm that time convention if historical graph counts are requested.
- Candidate Admin 8 metric interpretation: APP_OPEN events, distinct **other private participants sent to**, distinct groups sent in. Received-only chat/group peer inclusion and visibility after hiding/clearing are unspecified by the lecturer. The references retain historical sends. Current schema permits one private conversation per pair, but the reference counts people explicitly. Final sign-off must settle these ambiguities, not treat this candidate as lecturer-approved.
- Admin 8 explicitly requires users **with activity**, so the acceptance list excludes inactive users; the mock currently fails to apply that predicate in source. What constitutes activity is still a convention: this reference uses openings or sends, not login-only records. All-users/lifetime output is diagnostic only. Admin 9 explicitly counts people opening the app; message-only events do not qualify. A8c does not name a single activity metric: the script exercises comparisons on each of the three metrics and leaves any requested combined measure unresolved.
- Service functions are used for conversation creation, messages, reports and moderation. Fixed historical users, friendships, APP_OPENs and login records use direct inserts because the helpers have no historical timestamp arguments. All checks/triggers remain enabled; MESSAGE_SENT is generated only by the message trigger. No session replication override, trigger disabling or clock replacement is used.
- Runtime dates are intentionally not fixed. Full historical chat-range reproducibility and a completely fixed demo baseline remain unavailable under the existing schema. Rebuilding is intended to reproduce **historical chart and lifetime count outputs**, not runtime timestamps. Run after 2025 so live demo events cannot enter the historical windows.
- Installation, seeds, reference assertions and reset reproducibility passed on PostgreSQL 16.15. No SQL fixes were needed. The older general regression/concurrency suites were not rerun for this task; `Database/scripts/TEST_RESULTS.md` is not evidence for this fixture or other PostgreSQL versions.
- Password payload verification passed, but provisioning these rows is **NOT** proof of successful database-backed User/Admin authentication. No application workflow, real email, live LLM call, offline delivery, encrypted group behavior or cross-client behavior was tested. Those remain in #24/#26/#28/#30/#32.

## Actual measured results

| Check | Actual result |
| --- | --- |
| bcrypt payload / correct password | MATCH (executed) |
| bcrypt payload / wrong password | REJECTED (executed) |
| Static source-data audit | Six per-user expectation rows and 2024 monthly expectations match parsed seed records; 12 message calls, 11 fixed openings, 5 new friendship edges (not SQL execution) |
| PostgreSQL runtime | 16.15, private Ubuntu WSL cluster; no TCP listener; stopped afterward |
| Fresh acceptance database + installation | PASS, both builds; exit 0 |
| Demo and acceptance seeds | PASS, both builds; exit 0 |
| Admin 5–9 reference SQL and expected-value assertions | PASS on both builds and all four alternate runs |
| Actual statistical query outputs | Captured in EXECUTION_LOG.txt; match the fixture tables above |
| Recreate database / identical statistics | PASS; byte-identical baseline files, SHA-256 recorded above |
| Runtime-date activity | 7 active users; Ada/Ben/Cora/Dan chat counts 2/2, 1/1, 1/2, 1/0 (people/groups); Eva/Finn excluded |
| Application authentication and acceptance | NOT EXECUTED — backend adapter/authenticator absent |


Password123!
Testing123!
!PSY5sjX&U5l