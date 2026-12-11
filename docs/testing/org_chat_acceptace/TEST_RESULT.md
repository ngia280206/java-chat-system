# Organizational Entities — Test Checklist and Results

- **Project:** RELAY Messenger (`java-chat-system`)
- **Feature:** Organizational Entities / Multi-Responder Accounts
- **Test type:** Functional, UI, routing, authorization, and regression acceptance testing
- **Result:** **PASS**

## 1. Feature summary

An Organizational Entity is a persistent contact identity representing a department, team, office, or organizational responsibility. Multiple authorized employees can represent the same entity through their own personal accounts.

A user can contact an entity through Quick Connect. Relay creates or reuses the user's conversation with that entity and assigns it to an eligible responder. Responders can reply on behalf of the entity, transfer responsibility while preserving conversation history, and resolve conversations. The entity remains the contact identity throughout the conversation.

## 2. Test actors

| Role | Test identity | Purpose |
| --- | --- | --- |
| Administrator | Relay Admin | Create and configure entities; assign responders |
| Requester | Alex Morgan | Discover an entity and initiate a conversation |
| Responder 1 | Mia Tran | Receive and handle an assigned conversation |
| Responder 2 | Noah Wilson | Take over a conversation and continue its history |

These are demonstration identities. Credentials are intentionally omitted.

## 3. Test summary

| Test area | Checks | Passed | Failed |
| --- | ---: | ---: | ---: |
| Entity administration | 5 | 5 | 0 |
| Discovery and identity | 4 | 4 | 0 |
| Availability and routing | 4 | 4 | 0 |
| Messaging and handover | 4 | 4 | 0 |
| Authorization and lifecycle | 3 | 3 | 0 |
| Demo and application integration | 2 | 2 | 0 |
| **Total** | **22** | **22** | **0** |

**Reported pass rate: 100%.**

All 22 checks below are marked PASS based on the tester's confirmation that the implemented feature was exercised and is working.

## 4. Detailed test checklist

### 4.1. Entity administration

- [x] **TC-ENT-01 — Open entity management:** Administrator can navigate to the Organizations/Entities management view.
- [x] **TC-ENT-02 — Create and edit entity:** Administrator can create an entity with a name, unique identifier, description and optional avatar, then edit its profile.
- [x] **TC-ENT-03 — Validate entity identity:** Required fields and unique entity identifiers are validated; an entity identifier cannot be claimed as a personal user's identifier.
- [x] **TC-ENT-04 — Assign multiple responders:** Administrator can search for existing personal users and add multiple responders to one entity.
- [x] **TC-ENT-05 — Remove responder and configure entity:** Administrator can remove a responder, update entity membership and enable or disable an entity.

### 4.2. Discovery and identity

- [x] **TC-ENT-06 — Quick Connect from chat:** The `+` button opens the organizational entity picker.
- [x] **TC-ENT-07 — Search and discover entities:** Users can search the directory and see enabled entities they are permitted to contact, including availability information.
- [x] **TC-ENT-08 — Open or reuse entity conversation:** Selecting an entity opens the existing conversation or creates one when no conversation exists. Repeated selection does not create unnecessary duplicate conversations.
- [x] **TC-ENT-09 — Switch identity:** An authorized responder can switch between their personal identity and an entity they represent. The authenticated personal account remains unchanged, and each window retains its own identity scope and UI state.

### 4.3. Availability and routing

- [x] **TC-ENT-10 — Per-entity duty status:** Responders can independently enable or disable their on-duty status for each entity. Online presence and duty status are treated separately.
- [x] **TC-ENT-11 — Automatic assignment:** New conversations are assigned only to eligible active, online, authorized and on-duty responders. The scheduler prefers the responder with the lowest active assigned conversation count and uses a deterministic tie-breaker.
- [x] **TC-ENT-12 — FIFO queue:** Conversations without an eligible responder remain queued in arrival order. When a responder becomes eligible, queued work is assigned.
- [x] **TC-ENT-13 — Existing assignment continuity:** Going offline or off duty prevents new assignments but does not silently transfer an already assigned conversation.

### 4.4. Messaging and handover

- [x] **TC-ENT-14 — Reply on behalf of entity:** A responder can send messages through the existing chat composer while acting as an entity. The message identifies the actual personal author and the entity represented.
- [x] **TC-ENT-15 — Transfer conversation:** An authorized responder can transfer a conversation to another eligible responder. The conversation ID, message IDs, message sequence and history remain unchanged.
- [x] **TC-ENT-16 — Revoke previous responder access:** After a successful transfer, the former responder loses access to the transferred conversation and stale cached message content is cleared. The replacement responder receives the authorized conversation history.
- [x] **TC-ENT-17 — Resolve and reopen:** A responder can resolve a conversation. The requester can later send a follow-up to reopen the same conversation, preserve its history and return it to the assignment queue.

### 4.5. Authorization and lifecycle

- [x] **TC-ENT-18 — Requeue unavailable responder:** When an assigned responder is locked, deleted or removed from the entity, unresolved assigned conversations are returned to the queue with their history preserved.
- [x] **TC-ENT-19 — Enforce identity scope and permissions:** Requesters cannot be assigned as their own responders or transfer conversations to themselves. Non-members and unauthorized identities cannot access or manage entity conversations. Membership changes and entity disablement are enforced against already-open views and subsequent operations.
- [x] **TC-ENT-20 — Disabled entity behavior:** A disabled entity is removed from discovery and cannot accept new messages, assignments or transfers. Existing history remains preserved; re-enabling the entity restores eligible queued assignment.

## 5. Implementation and verification references

The repository contains implementation and verification coverage for the feature:

| Area | Repository reference |
| --- | --- |
| Feature behavior and usage | [`Frontend/docs/ORGANIZATIONAL_ENTITIES.md`](https://github.com/ngia280206/java-chat-system/blob/main/Frontend/docs/ORGANIZATIONAL_ENTITIES.md) |
| Approved design | [`docs/superpowers/specs/2026-12-07-organizational-entities-design.md`](https://github.com/ngia280206/java-chat-system/blob/main/docs/superpowers/specs/2026-12-07-organizational-entities-design.md) |
| Implementation plan | [`docs/superpowers/plans/2026-12-07-organizational-entities.md`](https://github.com/ngia280206/java-chat-system/blob/main/docs/superpowers/plans/2026-12-07-organizational-entities.md) |
| Entity backend service | [`EntityService.java`](https://github.com/ngia280206/java-chat-system/blob/main/Backend/src/main/java/com/chatsystem/backend/service/EntityService.java) |
| Entity API handler | [`EntityHandler.java`](https://github.com/ngia280206/java-chat-system/blob/main/Backend/src/main/java/com/chatsystem/backend/handler/EntityHandler.java) |
| Entity database migration | [`19_organizational_entities.sql`](https://github.com/ngia280206/java-chat-system/blob/main/Database/scripts/19_organizational_entities.sql) |
| Shared mock workflow tests | [`EntityWorkflowTest.java`](https://github.com/ngia280206/java-chat-system/blob/main/Frontend/shared-client/src/test/java/com/chatsystem/shared/mock/service/EntityWorkflowTest.java) |
| Backend API integration tests | [`EntityApiIntegrationTest.java`](https://github.com/ngia280206/java-chat-system/blob/main/Backend/src/test/java/com/chatsystem/backend/repository/EntityApiIntegrationTest.java) |
| Backend repository tests | [`EntityRepositoryIntegrationTest.java`](https://github.com/ngia280206/java-chat-system/blob/main/Backend/src/test/java/com/chatsystem/backend/repository/EntityRepositoryIntegrationTest.java) |
| Combined demo workflow | [`DemoWorkflowTest.java`](https://github.com/ngia280206/java-chat-system/blob/main/Frontend/entity-demo/src/test/java/com/chatsystem/demo/DemoWorkflowTest.java) |
| User Client UI tests | [`EntityUiTest.java`](https://github.com/ngia280206/java-chat-system/blob/main/Frontend/user-client/src/test/java/com/chatsystem/user/EntityUiTest.java) |
| Admin Client UI tests | [`EntityAdminUiTest.java`](https://github.com/ngia280206/java-chat-system/blob/main/Frontend/admin-client/src/test/java/com/chatsystem/admin/EntityAdminUiTest.java) |

The repository's implementation notes describe the shared mock demo and the remote backend integration as separate execution paths. The demo uses one shared in-memory store and resets when the launcher exits. Production launchers use remote services and the database migration.

