# RELAY Messenger functional acceptance result

**Recommendation: ACCEPTED.** 136 scenarios passed in the updated university acceptance scope. The follow-up ran the supplied historical statistics suite and the TCP recovery scenario. Voluntary group departure and deliberately invalid encryption inputs were removed from the planned scope at the user's request.

Testing date: 11 December 2026, Asia/Saigon (UTC+07:00). Visual design and aesthetic acceptance were explicitly excluded. Functional readability was checked where earlier findings obscured required information.

## 1. Release identification and integrity

Delivered artifact: unpacked `release/` directory. No archive/release filename was supplied. Version from application JAR filenames: **1.0.0**. Supplied commit identifier: **77b538d937fe0861fe2f251a60557b925e2d9c1d**; no source repository was accessed to authenticate that identifier.

All **32** supplied application/dependency JAR SHA-256 values were recorded before testing and rechecked unchanged afterward. Main application hashes:

| Delivered JAR | SHA-256 |
|---|---|
| release/backend/lib/backend-1.0.0.jar | `f9e74de8e0c944e8a0d2d438168c0e5f062165e10dc2b82d765dde025771b519` |
| release/user-client/lib/user-client-1.0.0.jar | `21c9662c3fbb24a3a69258eae1459f1e371849a3d7f0a17b5d306b238489ce50` |
| release/admin-client/lib/admin-client-1.0.0.jar | `f999161ce8a513390321a2a67450f095d98572da542ae0ea7434b95851f6ffca` |
| release/user-client/lib/shared-client-1.0.0.jar | `09b86618bbfcfa505688f7b410efe56fb624a572982778d0c1649af7ce69662f` |
| release/admin-client/lib/shared-client-1.0.0.jar | `09b86618bbfcfa505688f7b410efe56fb624a572982778d0c1649af7ce69662f` |

Full evidence: [before hashes](evidence/jar-hashes.json), [after hashes](evidence/jar-hashes-after.json), [environment](evidence/environment.json). Release binaries were never modified, rebuilt or replaced. Only external automation was compiled.

## 2. Environment and configuration

- OS: Windows-11-10.0.26300-SP0.
- Actual application runtime: java version "17.0.12" 2024-07-16 LTS; Java(TM) SE Runtime Environment (build 17.0.12+8-LTS-286); Java HotSpot(TM) 64-Bit Server VM (build 17.0.12+8-LTS-286, mixed mode, sharing). The host default `java` is 27.0.1.0.3; the tested launchers explicitly selected JDK 17.
- PostgreSQL 19.0; isolated loopback cluster/database at `127.0.0.1:55439/relay_acceptance`, UTF-8 client/database encoding. Existing PostgreSQL on port 5432 and unrelated Java/Ollama processes were not stopped or modified.
- Schema: 25 base tables and 3 views. Supplied installation and demo seed both exited successfully. Baseline: 5 users, 4 messages, 3 APP_OPEN events before application mutations. [Installation](evidence/database/install.txt), [seed](evidence/database/seed.txt), [baseline](evidence/database/baseline.txt). The baseline output’s “28 tables” query included views; it is not a count of base tables.
- External test DB/client configurations: `testing/runtime/database.properties`, `testing/runtime/client.properties`. Original release configuration files were preserved.
- Backend: port 58089. Three independent User processes and one Admin process used the same backend and isolated database, with separate device homes. [Launch code](scripts/launch.py); UI adapter loopback ports 58100–58103.
- SMTP: preserved `release/config/mail.properties`. TLS connectivity/authentication passed. The packaged backend delivered a real generated replacement password to the controlled `mail.from` mailbox; the user confirmed receipt and saved the secret locally. New-password login and old-password rejection passed. A separate closed-loopback-port SMTP failure configuration did not invalidate the usable password. [SMTP readiness](evidence/backend/smtp-readiness.json), [delivery verification](evidence/backend/password-reset-verified.json).
- LLM: actual local Ollama `qwen2.5:1.5b` at `http://localhost:11434/v1/chat/completions`; independent warm-up inference took 5.70s. The backend uses a 10s provider request timeout. Real rewrite/suggestion and Apply were verified through packaged clients. External failure injection produced HTTP 503, malformed output and a timeout; it forwarded real Ollama inference for successful cases. The original direct endpoint and original SMTP configuration were restored and retested. [LLM readiness](evidence/backend/llm-readiness.json), [failure proxy](scripts/failure_proxy.py), [restoration case](Case_details.md#rel-restored).

Initial sandbox failures (PostgreSQL process-token creation, SMTP network access and private device-keystore permissions), an external adapter classpath error, and adapter serialization/modal/async timing defects were environment/harness issues. They were resolved without altering the release. They are not application defects. See [harness notes](Harness_notes.md).

## 3. Method and result totals

Actual released JavaFX screens were driven with an external agent that inspects scene controls, sets inputs, fires UI actions and captures rendered scene images. It never transforms application classes or substitutes services. Released TCP request shapes were discovered from packaged interfaces/bytecode; no source checkout, Gradle, mocks or original repository was used. Backend authorization/concurrency/persistence probes and independent PostgreSQL base-table calculations supplemented desktop execution.

Layers remain distinct in [every scenario record](Case_details.md) and [the requirement ledger](Coverage.md). An API result is labelled backend verification; it is not silently presented as a clicked client workflow. Real email/LLM success was not mocked.

| Final planned scenarios | Count |
|---|---:|
| PASS | 136 |
| FAIL | 0 |
| BLOCKED | 0 |
| NOT EXECUTED | 0 |
| Total | 136 |

Execution pass rate = PASS / (PASS + FAIL) = **100.00%**.

Overall execution coverage = (PASS + FAIL) / all planned scenarios = **100.00%**.

These totals use one final result per scenario ID, including explicit retests. They do not count initial harness errors as release defects. Raw attempts remain in [cases.jsonl](evidence/cases.jsonl); final machine-readable results are [final-cases.json](evidence/final-cases.json). Mapping several requirements to one compound executed scenario does not multiply scenario totals.

The separate mandatory-bullet ledger contains 296 checks: {'PASS': 296}. These are coverage mappings, **not additional scenarios**. Full row-level results: [Coverage.md](Coverage.md), [Coverage.csv](Coverage.csv).

## 4. Complete lecturer User/Admin requirement coverage

Authority: [extracted Final Project.pdf](evidence/requirements.txt), pages 2–3. The following includes every functional row of the supplied acceptance matrix. The named acceptance screens were tested at the explicit layers linked to each row; broader robustness gaps remain below.

| Matrix ID | Requirement | Result | Supporting scenarios |
|---|---|---|---|
| A1 | User management / Users, User details | PASS | [UI-A1](Case_details.md#ui-a1), [UI-ADMIN-CREATE](Case_details.md#ui-admin-create) |
| A1a | User list filtering and ordering | PASS | [SUP-01](Case_details.md#sup-01), [API-037](Case_details.md#api-037) |
| A1b | Add, update, delete | PASS | [UI-ADMIN-CREATE](Case_details.md#ui-admin-create), [UI-ADMIN-MUTATE](Case_details.md#ui-admin-mutate), [UI-ADMIN-DELETE](Case_details.md#ui-admin-delete) |
| A1c | Lock/unlock | PASS | [UI-ADMIN-MUTATE](Case_details.md#ui-admin-mutate), [REG-ACCOUNT-FEEDBACK](Case_details.md#reg-account-feedback) |
| A1d | Update password | PASS | [UI-ADMIN-MUTATE](Case_details.md#ui-admin-mutate) |
| A1e | Per-user login history | PASS | [AUDIT-LOGINS](Case_details.md#audit-logins) |
| A1f | Per-user friends | PASS | [SUP-02](Case_details.md#sup-02) |
| A2 | System login list / Statistics → System logins | PASS | [AUDIT-LOGINS](Case_details.md#audit-logins), [UI-A2](Case_details.md#ui-a2) |
| A3 | Group list / Groups | PASS | [SUP-03](Case_details.md#sup-03) |
| A3a | Group ordering | PASS | [API-037](Case_details.md#api-037) |
| A3b | Group name filter | PASS | [SUP-03](Case_details.md#sup-03) |
| A3c | Group members | PASS | [UI-A3](Case_details.md#ui-a3) |
| A3d | Group admins | PASS | [UI-A3](Case_details.md#ui-a3) |
| A4 | Spam reports / Moderation | PASS | [UI-U10](Case_details.md#ui-u10) |
| A4a | Report ordering | PASS | [SUP-04](Case_details.md#sup-04) |
| A4b | Report date filter | PASS | [SUP-04](Case_details.md#sup-04) |
| A4c | Report username filter | PASS | [SUP-04](Case_details.md#sup-04) |
| A4d | Lock reported account | PASS | [API-030](Case_details.md#api-030) |
| A5 | New registrations / Statistics → New registrations | PASS | [UI-A5](Case_details.md#ui-a5) |
| A5a | Registration ordering | PASS | [UI-A5](Case_details.md#ui-a5) |
| A5b | Registration name filter | PASS | [UI-A5](Case_details.md#ui-a5) |
| A6 | Registration chart by selected year | PASS | [UI-A6-A9](Case_details.md#ui-a6-a9) |
| A7 | Direct and extended friend counts / Statistics → Friend counts | PASS | [UI-A7](Case_details.md#ui-a7) |
| A7a | Friend-count list ordering | PASS | [LAST-01](Case_details.md#last-01) |
| A7b | Friend-count name filter | PASS | [UI-A7](Case_details.md#ui-a7) |
| A7c | Direct-friend comparison | PASS | [SUP-06](Case_details.md#sup-06) |
| A8 | Users with activity in date interval / Statistics → User activity | PASS | [UI-A8](Case_details.md#ui-a8), [API-036](Case_details.md#api-036) |
| A8a | Active-user ordering | PASS | [SUP-07](Case_details.md#sup-07) |
| A8b | Active-user name filter | PASS | [SUP-07](Case_details.md#sup-07) |
| A8c | Activity comparisons | PASS | [SUP-07](Case_details.md#sup-07) |
| A9 | Opening-user chart by selected year | PASS | [UI-A6-A9](Case_details.md#ui-a6-a9), [CROSS-OPENING](Case_details.md#cross-opening) |
| U1 | Register / Register | PASS | [UI-U1](Case_details.md#ui-u1) |
| U2 | Update account / Profile | PASS | [UI-U2](Case_details.md#ui-u2) |
| U3 | Reset password / Forgot password | PASS | [MAIL-01](Case_details.md#mail-01) |
| U4 | Change password / Change password | PASS | [UI-U4](Case_details.md#ui-u4), [UI-U4-RESTART](Case_details.md#ui-u4-restart) |
| U5 | Login / Login | PASS | [REG-ACCOUNT-FEEDBACK](Case_details.md#reg-account-feedback), [API-001](Case_details.md#api-001) |
| U6 | Friends / Friends | PASS | [UI-U6-U8](Case_details.md#ui-u6-u8) |
| U6a | Name filter and online/offline | PASS | [UI-U6-U8](Case_details.md#ui-u6-u8), [OFF-01](Case_details.md#off-01), [OFF-02](Case_details.md#off-02) |
| U6b | Search name, request friendship | PASS | [UI-BLOCK](Case_details.md#ui-block) |
| U6c | Unfriend | PASS | [SUP-08](Case_details.md#sup-08) |
| U6d | Block and unfriend | PASS | [UI-BLOCK](Case_details.md#ui-block) |
| U7 | Request list / Friend requests | PASS | [UI-U7](Case_details.md#ui-u7) |
| U7a | Request name filter | PASS | [UI-U7](Case_details.md#ui-u7) |
| U7b | Accept/reject | PASS | [UI-U7](Case_details.md#ui-u7) |
| U8 | Online friends, filter, chat and group actions | PASS | [UI-U8-GROUP](Case_details.md#ui-u8-group), [UI-U6-U8](Case_details.md#ui-u6-u8) |
| U9 | Find by username or name; blocked visibility; chat/group | PASS | [UI-U9-SEARCH](Case_details.md#ui-u9-search), [UI-U9-GROUP](Case_details.md#ui-u9-group), [UI-BLOCK](Case_details.md#ui-block) |
| U10 | Report unwanted received chat / message report action | PASS | [UI-U10](Case_details.md#ui-u10) |
| U11 | Chat / Private chat | PASS | [UI-01](Case_details.md#ui-01), [OFF-02](Case_details.md#off-02), [API-020](Case_details.md#api-020), [UI-SEARCH-01](Case_details.md#ui-search-01), [LLM-01](Case_details.md#llm-01) |
| U11a | Online real-time response | PASS | [UI-01](Case_details.md#ui-01) |
| U11b | Offline delivery | PASS | [OFF-02](Case_details.md#off-02) |
| U11c | History | PASS | [API-016](Case_details.md#api-016), [OFF-02](Case_details.md#off-02) |
| U11d | Delete all history | PASS | [API-020](Case_details.md#api-020), [LAST-02](Case_details.md#last-02) |
| U11e | Delete one or several lines | PASS | [API-019](Case_details.md#api-019), [UI-HIDE-READABILITY](Case_details.md#ui-hide-readability) |
| U11f | Search one person's history and navigate to hit | PASS | [UI-SEARCH-01](Case_details.md#ui-search-01) |
| U11g | Search all people's histories and navigate | PASS | [UI-SEARCH-02](Case_details.md#ui-search-02) |
| U11h | LLM editing/suggestion | PASS | [LLM-01](Case_details.md#llm-01), [LLM-02](Case_details.md#llm-02) |
| U12 | Groups / Group management, Group chat | PASS | [ENC-01](Case_details.md#enc-01), [ENC-02](Case_details.md#enc-02), [API-024](Case_details.md#api-024) |
| U12a | Create with at least one username | PASS | [UI-U9-GROUP](Case_details.md#ui-u9-group), [API-022](Case_details.md#api-022) |
| U12b | Rename | PASS | [API-024](Case_details.md#api-024), [UI-A3](Case_details.md#ui-a3) |
| U12c | Add member | PASS | [API-024](Case_details.md#api-024) |
| U12d | Assign group admin | PASS | [GROUP-PROMOTED](Case_details.md#group-promoted) |
| U12e | Only admin removes member | PASS | [API-023](Case_details.md#api-023), [ENC-02](Case_details.md#enc-02) |
| U12f | Group chat | PASS | [ENC-01](Case_details.md#enc-01) |
| U12g | Group encryption | PASS | [ENC-01](Case_details.md#enc-01), [ENC-02](Case_details.md#enc-02), [REL-03](Case_details.md#rel-03) |

User coverage includes actual registration/profile/password forms, real recovery email, valid/invalid/locked authentication, friend/request discovery and processing, block/unblock, personal history operations, exact long-history search navigation, online/offline multi-process delivery, group roles/authorization, and real encrypted communication. Admin coverage includes actual profile CRUD/password/lock/unlock/delete, login history, renamed group/member/admin displays, report evidence and decision validation, and independently checked statistics/charts.

## 5. Organizational Entities

Production backend cases ENT-01–21, ENT-FIFO, LAST-04 and UI-ENT-01–05 executed creation/editing/rosters/enablement, Quick Connect, identity scope, per-entity duty, online eligibility, cross-entity workload, deterministic ties, queued/FIFO draining, concurrent reuse and distinct requests, text exchange, transfer/cache revocation, resolve/reopen, membership-removal/account-lock requeue, disabled-entity restrictions and durable data.

FIFO was checked observably: four queued threads were held while an entity was disabled, two equal-load responders were brought online, then re-enabling yielded alternating lower-ID/least-load assignments in original queue order. Six distinct simultaneous requesters produced six unique threads and the exact independently predicted global workload distribution. This was not a shared mock demo.

## 6. Cross-module, regression and database results

New registration was observed after Admin Refresh without losing filters. Logins matched every database username/full-name/instant and chronological order. Friend removal/reacceptance changed direct counts. First messages to a new peer/group changed distinct activity counts. A newly active user increased the monthly distinct-user chart once; repeated opening did not add another user. Actual client reports appeared with matching evidence in Admin. Group names/members/promotions and restriction/unlock enforcement agreed across modules.

[Regression.md](Regression.md) records every supplied functional finding, reproduction/expected/current behavior, retest status and evidence. Processed friend requests, exact search navigation, mandatory restriction/moderation decisions, restricted-account guidance, registration refresh and real LLM draft application passed. Functional message/search readability and calendar selection/readability passed rendered checks. Cosmetic icon flicker, decorative styling and general date-format preferences were excluded.

The original UI run used an external fixture derived from TEST_DATA.md. In the follow-up, a fresh isolated database ran the supplied installation, demo seed, original acceptance seed and historical statistics assertions for 2024, 2023 and 2025. Separate general regression scripts referenced in earlier reports were outside the newly supplied files. See [SQL case evidence](Case_details.md#sql-historical-suites).

Independent oracles covered 2023/2024/2025 monthly counts, 2024 registration boundaries, per-user openings 4/2/2/1, inactive exclusion, distinct two-hop friendship counts, duplicate paths, numeric filters, runtime distinct private/group activity and audit identity/notes/time. Candidate conventions follow the supplied matrix: UTC half-open intervals, case-insensitive literal substring names, distinct two-hop union excluding self, sent-only private peer/group activity and reported-user filtering. They are documented interpretations, not invented lecturer mandates.

## 7. Reliability and negative results

Client/backend restarts preserved counts, profile/history changes, encryption keys/history and entity definitions/rosters/assignments/messages. Offline B received all five numbered messages once in visual chronological order. Concurrent duplicate friend/group actions did not duplicate relationships; concurrent entity operations preserved unique assignment. Valid ordinary-member management payloads returned FORBIDDEN. Negative and unauthorized operations left consistent state. Final database checks found no reversed friendship pair, duplicate message sequence, duplicate requester/entity thread, null active assignee or self-assignment.

No application crash was observed in completed release workflows after environment/adapter setup. This is an observed scope statement, not an unlimited stability or performance guarantee. No unprovided latency threshold was imposed.

## 8. Defects, limitations and recommendation

No confirmed functional application defect remains from this execution; see [Defect_report.md](Defect_report.md). Initial failed harness attempts remain visible and are explained rather than counted as product failures.

- Java 17/Windows/PostgreSQL 19 were exercised. Other OS/JVM/DB versions and long-duration load were not tested.
- GUI driving used public control actions rather than physical keyboard/mouse for every step. The report does not claim exhaustive native input, accessibility or all viewport-size coverage.

The TCP follow-up exercised a disconnected and reconnected authenticated session against the same running backend. Its evidence is at the TCP API layer. See [TCP recovery](Case_details.md#net-transport).

Test-service restoration and cleanup state are recorded in [cleanup.json](evidence/cleanup.json). The disposable database/device data are retained under `testing/runtime/` for controlled reproduction; credentials and user-supplied secret input files are not part of evidence. [Reproduction instructions](scripts/README.md).
