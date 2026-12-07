# Organizational Entities Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans to implement task by task.

**Goal:** Demonstrate organizational account creation, assignment, replies and transfer in existing Relay screens.

**Architecture:** One explicit development launcher shares mock records across independent window contexts. Extend existing account/conversation/message models and InMemoryChatService; EntityService owns entity operations and assignment.

**Tech Stack:** Java 17, JavaFX 17, Gradle, JUnit 5.

**Spec:** `docs/superpowers/specs/2026-12-07-organizational-entities-design.md`

## Global constraints

- Preserve production launchers and remote service defaults.
- No database, persistence or inter-process synchronization.
- Reuse existing chat controllers, FXML, bubbles, search and history.
- Each window has its own authentication, selected identity and UI state.
- Transfers preserve conversation and message identifiers.

## Review focus

- Stale responder views lose history and write authorization after transfer.
- Closing one window does not sign out other windows of the same user.
- Client FXML/CSS paths must resolve correctly on the combined classpath.
- Disablement and membership removal revalidate already open views.
- Personal/group workflows remain unchanged without entity capability.

## Task 1: Shared domain and service

Files: shared model extensions; `EntityService`, `IdentityScope`, `InMemoryEntityService`; `MockDataStore`; `InMemoryChatService`; entity service tests.

Interfaces: entity service exposes observable entities/responders, CRUD, membership, duty, open/transfer/resolve and access/write checks. IdentityScope holds only selected entity ID. Existing ChatService remains the messaging API.

- [x] Write tests for queued FIFO/least-load assignment, transfer with stable history, attribution, scope isolation and authorization changes.
- [x] Run tests and observe missing-feature failure.
- [x] Implement backwards-compatible model extensions and focused service logic.
- [x] Run shared-client tests; no new failures (one pre-existing device-storage failure documented below).

## Task 2: Existing client integration

Files: application contexts, loaders/navigators, shell/chat controllers and FXML, MessageBubble, small entity administration and Quick Connect dialogs.

Interfaces: named demo factories accept shared mock store; production capability absent. UI consumes Task 1 interfaces without owning assignment decisions.

- [x] Extend workflow/FXML tests for entity controls and existing production defaults; run to observe missing capability.
- [x] Add demo context composition and optional resource prefixes.
- [x] Extend existing shell/chat and admin user-management entry using current styling and selection patterns.
- [x] Run user/admin tests and fix regressions; no new failures (one pre-existing assistant assertion documented below).

## Task 3: Development launcher and acceptance

Files: `Frontend/entity-demo`, root settings, generated prefixed resource configuration, integration tests, frontend documentation.

Interfaces: depends on existing clients, creates independent contexts and navigators over one store; copies original resources to separate prefixes.

- [x] Write combined-window test for shared assignment/history, independent state and resource routing; observe failure.
- [x] Implement explicit demo launcher, presence lifecycle and resource packaging.
- [x] Build all frontend projects and run tests, including FXML loading.
- [x] Record exact commands, results and backend integration requirements.
- [x] Obtain independent code review and address material findings.

## Execution record

Implementation authorized by user after design approval. Work in supplied checkout on `testing-admin`; no branch/push/merge operations requested. Execute inline to avoid overlapping edits to service/controller interfaces. Plan interfaces agree with approved design; no preflight conflicts.

All three tasks implemented. New checks were observed failing before their required implementation. The combined walkthrough confirms actual admin form creation, responder selection, duty/identity switching, Quick Connect, existing chat sends and transfer, and continued message history. Presence tests cover two windows of the same account; separate drafts and selection are also asserted. Production-context tests assert remote auth/chat/admin adapters and unavailable entity capability.

Independent review identified search/report snapshots retaining revoked content, missing report identity checks, application-modal entity dialogs, admin controller listener disposal, discovery authorization, and generic entity names in search bubbles. Fixed all findings. Regression tests reproduced search/report stale-cache failures, missing service scope/discovery APIs, incorrect modality and missing navigator disposal, then passed. No material findings were deferred. The production graph regression tests use the existing FX toolkit helper because remote context shutdown publishes observable changes on FX.

### Verification evidence

Commands run from the repository root with `JAVA_HOME=C:/Program Files/Java/jdk-17` and `GRADLE_USER_HOME=<repo>/Frontend/.gradle`:

```powershell
.\gradlew.bat :shared-client:build :user-client:build :admin-client:build :entity-demo:build --continue --offline
```

All four projects compiled and assembled. Full test counts: shared 135 (1 failure), user 54 (1 failure, 4 skipped), admin 27 (0 failures, 2 skipped), demo 2 (0 failures). Both failures were reproduced in the baseline before feature implementation:

- `RemoteChatServiceTest.encryptedGroupCreationAndMemberDataUseTheSharedCaches`: Windows temporary device-profile `identity.lock` access denied.
- `ChatWorkflowControllerTest.assistantUsesSelectedConversationAndRejectsBlankPrompt`: selected-message assistant prompt assertion at line 141.

Final focused verification passed:

```powershell
.\gradlew.bat :shared-client:assemble :user-client:assemble :admin-client:build :entity-demo:build :shared-client:test --tests '*EntityWorkflowTest' :user-client:test --tests '*EntityUiTest' --tests '*FxmlSmokeTest' --tests '*DesignLayoutTest' --offline
```

This includes all admin tests, the demo build/tests, entity service and user UI regression tests, existing FXML loading and user design layout tests. `git diff --check` passed. Local command logs and full-suite summary are under ignored `build/entity-verification/`. No application behavior was changed to bypass the two pre-existing failures; the full suite is not green. No commits, merges or pushes were performed.
