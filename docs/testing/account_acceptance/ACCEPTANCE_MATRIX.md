# Lecturer requirement coverage review — issue #21

Authority: [C_Requirement.pdf](../C_Requirement.pdf), page 2 (Admin), page 3 (User), pages 4–5 (submission). Reviewed 2026-11-29 against the current checkout. Its extracted text is identical to `Final Project.pdf`; this was checked with PyMuPDF. Existing implementation/report descriptions are evidence of source coverage, not authority for changing a requirement.

**Every application case below is NOT EXECUTED.** A named screen means a mock path exists, not a passed requirement. PostgreSQL installation, seeds, reference assertions and database recreation have since passed; see [TEST_DATA.md](TEST_DATA.md) and [EXECUTION_LOG.txt](EXECUTION_LOG.txt) for actual database results. Do not mark #21 or later application acceptance issues complete from this matrix alone.

## Preparation and evidence rules

- Baseline: follow TEST_DATA.md; use A=Alex, B=Sophia, C=Marcus and relay.admin. The SQL fixture is not loaded by today's in-memory clients. Cross-client/persistence acceptance requires the eventual common backend and separate User processes. Reset before each independent mutation scenario, and before any statistical baseline comparison.
- Profile input P: username `qa_review`, full name `QA Review`, address `1 Acceptance Street`, birth date `2004-01-02`, gender `Other`, email `qa.review@example.com`. Create this disposable user through Admin for A1b; update the name/address to `QA Review Updated` / `2 Acceptance Street`, reopen and compare every field, then delete it. This input is not preseeded; empty profile columns in the seed do not prove field coverage.
- Existing pending requests: C→A and Sarah→B. Alex–Sophia are friends. The demo group contains A/B/C, A is its sole admin; the demo direct chat is A/B. Acceptance G1 contains Ada/Ben/Cora/Dan, admin Ada. Acceptance Empty contains Ben/Dan, admin Ben. Discover actual IDs by username/group name; do not hard-code generated IDs.
- Use marker `ACCEPT21-target` for history/search, plus `ACCEPT21-other` in a different private chat. Send enough messages after the target to move it outside the initial viewport. The seed's `Acceptance private` messages can support substring tests, but do not exercise long-history navigation, delivery, deletion or encryption by themselves.
- Lock, delete, role changes, blocking, password changes and new records mutate counts; record before/after evidence and reset. All statuses start ACTIVE; a baseline status dropdown showing only active accounts is not a lock/delete test. Online/offline state must come from real running clients, not seeded mock flags.
- Record case ID, build/commit, database/range/timezone, actions, expected/actual, screenshot or relevant log, and PASS/FAIL/BLOCKED. Capture raw SQL output separately. UI mock tests and old database test reports are not end-to-end evidence.

## Admin — page 2

All application rows: **NOT EXECUTED**. “SQL” refers to the executed independent `acceptance_statistics.sql` candidate reference; its database results do not establish screen behavior.

| ID | Requirement / screen | Inputs and expected acceptance result |
| --- | --- | --- |
| A1 | User management / Users, User details | Display username, full name, address, birth date, gender and email for P; compare all six fields after reopening. |
| A1a | User list filtering and ordering | Filter separately by full name `QA Review`, username `qa_review`, and ACTIVE/LOCKED/DELETED after controlled transitions; verify membership. Sort by full name and creation time with known distinct records; test combinations, clearing and no-match. Deletion visibility is an assumption below. |
| A1b | Add, update, delete | Create P; update its fields; reopen from another process/restart and verify persistence. Delete P; it must no longer be usable as an ordinary account. Hard vs soft deletion is unspecified; do not require physical removal of history. |
| A1c | Lock/unlock | Lock B via Admin; test B's login/use, then unlock and retest. Record server enforcement, not just a status badge. Active-session behavior is a project policy to confirm. |
| A1d | Update password | Set B's password to development value `ReviewPass456!`; old password rejected, new accepted after restart. Reset afterward. |
| A1e | Per-user login history | Login A twice, B once; A's history shows A's successful login timestamps only, including both new events. Compare raw history to the screen. |
| A1f | Per-user friends | A's baseline list contains B, excludes pending C. Accept C→A and verify C is added; reset. |
| A2 | System login list / Statistics → System logins | Show timestamp, username, full name for all users' logins, ordered by time. Check repeated A logins and B/C records interleaved; five fixed acceptance logins plus four demo logins are expected at baseline. |
| A3 | Group list / Groups | Show all four seeded groups, including the empty-message group; empty message history must not hide a group. |
| A3a | Group ordering | Sort by group name and creation time; compare the displayed order with actual saved names/timestamps. Runtime group timestamps must be captured, not assumed fixed. |
| A3b | Group name filter | `Acceptance` returns G1/G2/Empty, `G1` returns only G1, absent name returns none; clear restores all four. |
| A3c | Group members | G1 shows Ada, Ben, Cora, Dan, not Eva/Finn; compare after add/remove operation. |
| A3d | Group admins | G1 initially shows Ada only; demo group shows Alex only. Promote another member and verify the admin list changes; reset. |
| A4 | Spam reports / Moderation | Show all three seeded reports with correct reporter, reported sender, evidence and status; two pending, one dismissed. |
| A4a | Report ordering | Sort by report time and username. Use reported-account usernames for this provisional oracle (Sophia, Ben, Cora); whether lecturer intended reporter or reported username remains unspecified. Compare actual timestamps; do not assume a fixed chronological fixture date. |
| A4b | Report date filter | Select the captured creation day, an empty earlier day, and an exact boundary; include all and only reports within the chosen interval. Date/timezone policy below. |
| A4c | Report username filter | Under reported-user interpretation, `acc.ben` selects Ada's pending report, `acc.cora` selects the dismissed report; nonexistent username selects none. A case-ID/reason search alone does not satisfy this requirement. |
| A4d | Lock reported account | From Ada's pending report, lock Ben; Ben cannot authenticate under lock policy, Admin sees the changed account; unlock/reset. Dismissing a report alone is not a lock test. |
| A5 | New registrations / Statistics → New registrations | 2024 UTC candidate interval returns exactly Ben, Dan, Cora, Eva; exclude Ada before start and Finn exactly at exclusive end. SQL reference available. |
| A5a | Registration ordering | Name: Ben/Cora/Dan/Eva; oldest: Ben/Dan/Cora/Eva; newest reverse oldest. Test creation-time and name ordering separately. |
| A5b | Registration name filter | Within 2024, case-insensitive `COR` yields only Cora under candidate search policy; nonexistent name yields none. |
| A6 | Registration chart by selected year | Choose 2023, 2024, 2025; exactly 12 month categories, x=month, y=registration count. 2024 Jan/Mar/Dec=2/1/1; other months zero. 2023 Dec=1; 2025 Jan=1. Verify changing year changes data, not just caption. |
| A7 | Direct and extended friend counts / Statistics → Friend counts | Two separate columns. Ada 2/3, Ben 2/4, Cora 2/4, Dan 3/4, Eva 1/3, Finn 0/0 under distinct two-hop interpretation. Duplicate paths do not inflate counts; pending requests excluded. |
| A7a | Friend-count list ordering | Acceptance users: name Ada/Ben/Cora/Dan/Eva/Finn; oldest Ada/Ben/Dan/Cora/Eva/Finn; newest reverse oldest. |
| A7b | Friend-count name filter | `Cora` selects Cora and retains 2/4; nonexistent name gives no rows. |
| A7c | Direct-friend comparison | Against 2: equality Ada/Ben/Cora, less Eva/Finn, greater Dan. Apply name filter concurrently; extended count must not be substituted for direct count. |
| A8 | Users with activity in date interval / Statistics → User activity | 2024 candidate oracle lists Ada/Ben/Cora/Dan only, opening counts 4/2/2/1; no historical chats. Inactive Eva/Finn must not be displayed as active. For chat metrics use the captured runtime interval; lifetime controls alone do not prove date filtering. |
| A8a | Active-user ordering | 2024 name Ada/Ben/Cora/Dan; oldest Ada/Ben/Dan/Cora; newest Cora/Dan/Ben/Ada. Sort by user creation date, not last activity time. |
| A8b | Active-user name filter | In 2024 `Cora` gives Cora (2 opens); `Eva` gives no active row even though Eva has a login and a matching name. |
| A8c | Activity comparisons | On the active 2024 list, opens =2: Ben/Cora; <2: Dan; >2: Ada. People/groups =2 or >2: none; <2: all four active rows. Numeric activity semantics need confirmation below; zero rows outside the active set must stay excluded. |
| A9 | Opening-user chart by selected year | 12 months, x=month, y=distinct people with APP_OPEN. 2024 Jan/Mar/Dec=2/3/2, other months zero; Ada's repeated January opens count once. Message-only Dan in the runtime interval does not count without an opening in that interval. |

## User — page 3

All rows: **NOT EXECUTED**. A/B/C actions require separate processes sharing the same eventual backend; today's separate mock stores cannot satisfy delivery or consistency acceptance.

| ID | Requirement / screen | Inputs and expected acceptance result |
| --- | --- | --- |
| U1 | Register / Register | Register a new disposable identity; successful account can log in after restart and appears in Admin. Duplicate/invalid inputs are supplementary negative cases; exact password policy is not specified by the lecturer. |
| U2 | Update account / Profile | Change name and personal fields using P's example values, reopen/restart and verify persisted values and Admin view. Email mutability and validation rules must be confirmed rather than inferred from a read-only label. |
| U3 | Reset password / Forgot password | **Generate a random new password and send it to a controlled real test mailbox**; use the received password to log in and verify previous password no longer works. An OTP followed by a user-selected password does not satisfy the stated requirement. Example.com addresses cannot test this. |
| U4 | Change password / Change password | Change A from DemoPass123! to ReviewPass456!; old fails/new succeeds after restart; reset. |
| U5 | Login / Login | Correct credentials create the correct session; invalid credentials fail. Check account state and independent User/Admin identity; Admin authentication is a project acceptance condition beyond the lecturer's bare login item. |
| U6 | Friends / Friends | Baseline A sees B, not pending C; membership changes agree across both clients. |
| U6a | Name filter and online/offline | Filter `Sophia`; toggle B online then offline through real login/exit, observe accurate status; absent name yields none. Seeded online flags are not presence evidence. |
| U6b | Search name, request friendship | A finds C by full name and sends request on a reset state without C→A pending; C receives the request. Baseline pending request must first be resolved/cancelled or use another pair. |
| U6c | Unfriend | A unfriends B; both lists remove the edge; Admin direct counts update. |
| U6d | Block and unfriend | A blocks existing friend B; friendship removed; B cannot send A a new friend request while blocked. Unblock afterward does not automatically prove friendship restoration. |
| U7 | Request list / Friend requests | A sees incoming C→A; B sees Sarah→B; unrelated users do not see these as their own incoming requests. |
| U7a | Request name filter | A filters `Marcus` and finds C's request; absent name yields none. Test both incoming/outgoing lists if exposed, without making outgoing search a lecturer requirement. |
| U7b | Accept/reject | On separate resets A accepts C→A (one friendship, pending row resolved), then rejects it (no friendship). Repeat click must not add duplicates. |
| U8 | Online friends, filter, chat and group actions | With A/B friends and B online, filter B, start a private chat and create a group with B; offline B is absent from online-only list. Test all three actions, not just the online badge. |
| U9 | Find by username or name; blocked visibility; chat/group | Search B independently by `sophia.chen` and `Sophia Chen`, open chat and group creation. If B blocks A, A must not discover B. Hiding accounts A blocks is an additional current implementation policy, not a separately stated requirement. |
| U10 | Report unwanted received chat / message report action | B sends unwanted message to A; A reports that exact message; Admin sees reporter A and reported sender B with matching evidence. Reporting one's own message is a supplementary negative case. |
| U11 | Chat / Private chat | Test A/B with common history and marker messages; all subcases below are required independently. |
| U11a | Online real-time response | While B online, A sends ACCEPT21-target; B sees it without restarting/manual reload. Record observed delay; lecturer specifies no numerical latency threshold. |
| U11b | Offline delivery | Close B, send marker from A, reopen/login B; queued marker appears once in correct conversation. A successful mock send does not prove this. |
| U11c | History | Reopen conversation and restart client; correct participants, order and saved content remain available. |
| U11d | Delete all history | A deletes full visible A/B history, reopens and sees it cleared; confirm new messages still arrive. Whether deletion affects only A is a project assumption, not explicit in the PDF; record B's view separately. |
| U11e | Delete one or several lines | Delete one chosen message, then several chosen messages; only those entries disappear under agreed visibility policy. The lecturer does not require a batch-selection UI: repeated single deletion can be checked too. If project issue #28 expects batch selection, track that as a separate project criterion. |
| U11f | Search one person's history and navigate to hit | Search ACCEPT21-target in A/B; no hits from another chat. Open a result older than the viewport and land at its message/segment, not merely the conversation home. |
| U11g | Search all people's histories and navigate | Put ACCEPT21-target in A/B and A/C, search across private histories, get both; open each result at correct segment. Do not require group search merely because current mock includes groups. |
| U11h | LLM editing/suggestion | Use a real LLM to edit or suggest chat text (the lecturer says **or**), displaying usable results in composing flow. Testing both modes is extra coverage. Canned help/summary text is insufficient. Error/cancel/draft insertion checks are useful project criteria; no numerical model-quality threshold is given. |
| U12 | Groups / Group management, Group chat | Use A/B/C, with A group admin and B/C ordinary members; test all subcases. |
| U12a | Create with at least one username | Select B when creating; zero selected users rejected. Verify B can become a member and use group. Invitation vs immediate-add lifecycle is unspecified; document it and do not count a permanently creator-only group as multi-user success. |
| U12b | Rename | A renames group to `Acceptance Renamed`; B/C and Admin see saved name after reopen. Empty-name rejection is a supplementary validation check. |
| U12c | Add member | A adds/invites C; complete declared lifecycle; C appears in membership and can chat. A sent invitation alone is not completed membership evidence. |
| U12d | Assign group admin | A promotes B; B gains role/permissions and Admin group-admin list includes both. Reset between this and ordinary-member removal negative test. |
| U12e | Only admin removes member | While B ordinary, B cannot remove C, including through server call; A can remove C. Verify membership and permissions afterward. Last-admin/leave policies are additional project rules. |
| U12f | Group chat | A/B exchange messages in group, correct members see them and history remains after reopen; removed C cannot continue sending under agreed access policy. |
| U12g | Group encryption | Demonstrate an actual encrypted group: authorized members can read exchanged content and captured stored/transmitted payload is ciphertext rather than plaintext. Database encryption columns or an encrypted badge alone do not pass. Algorithm, key lifecycle and post-removal history policy need explicit project decisions; lecturer specifies no exact cryptographic protocol. |

## Repository gaps and unresolved rules

Static findings, not runtime failures:

- `Frontend/README.md`, application contexts and `shared-client/.../mock/service` show independent in-memory stores: no durable/shared backend, real presence/delivery, database authentication or cryptography. Backend contains a JDBC connection check only. Therefore all end-to-end cases remain unverified; mock paths cover screens, not lecturer acceptance.
- U3: `InMemoryAuthService`/Forgot Password use a mock OTP/user-chosen reset; random password email is absent. A real controlled mailbox is still needed. Do not redefine the requirement around the OTP implementation.
- U11h: `PredefinedAssistantService` returns fixed text, and `AiAssistantPopupController` displays a response without draft insertion. No actual LLM evidence exists.
- U12g: no frontend encryption implementation. SQL key/ciphertext structures and constraints are infrastructure only; the seed deliberately creates plaintext groups. No ciphertext, key rotation or member access acceptance is demonstrated.
- U11e: `ChatConversationController.hideSelected()` obtains a single selected item; deleting several entries and persistence are unverified. Batch selection is not established, but the PDF does not explicitly require it. U11f/g: `MessageSearchController.openResult()` navigates with conversation ID only; `ViewRequest` carries no message target, and chat presentation does not position a search hit. Source coverage is incomplete for navigation to the found segment.
- A8: `AnalyticsController.activity()` includes every user without an activity predicate. The lecturer explicitly asks for users with activity. The acceptance candidate excludes inactive rows; the all-users query remains diagnostic. Do not approve zero-activity rows because the current UI displays them.
- A1/U2: seed usernames contain dots, while mock Admin/profile editing rejects dots. Exercise editing personal fields while keeping the seeded username unchanged; do not rename seeded users merely to hide that validation mismatch. This is a source finding, not an executed failure.
- The PDF does **not** define timezone, inclusive date endpoints, name matching/ties, counted account roles/statuses, sent-only vs received chat participation, whether group peers count as people, which activity quantity A8c compares, or reporter vs reported username in A4. UTC/half-open SQL, case-insensitive literal names, all roles/statuses, sent-only private people/groups, per-metric comparisons and reported-user filtering are explicit **candidate project conventions**, not lecturer mandates. Confirm before final acceptance; show Eva (receive-only) and Dan (message-only in the runtime interval) to expose differing interpretations.
- Two-hop union excluding self is the candidate reading of “including friends of friends.” Distinct counts avoid duplicate paths; transitive reach beyond two hops is not assumed. Per-user history deletion, soft deletion, group invitations, recovery OTP, last-admin rules and member history after removal must not be silently promoted from implementation details into lecturer requirements.

Pages 4–5 also require git participation, both source subsystems and SQL scripts; V2 release with at least two JARs and external DB config; required team/task/contribution/design/user-guide/report sections; commit screenshots; YouTube/GitHub links; and the course self-assessment template. Those deliverables are **NOT VERIFIED** by a database fixture or this functional matrix. The self-assessment form and live email/LLM readiness in #21 remain unresolved. Application checks remain assigned to #24/#26/#28/#30/#32.
