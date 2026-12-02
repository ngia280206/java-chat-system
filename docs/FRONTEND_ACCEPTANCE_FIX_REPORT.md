# Frontend acceptance fixes and remaining work

Date: 2026-12-02  
Branch: `test/interaction-acceptance`

Based on [account acceptance results](account_acceptance/TEST_RESULT.md) and [relationship acceptance results](relation_acceptance/TEST_RESULT.md). This report records the subsequent frontend changes; it does not replace the original manual test evidence.

## Frontend changes completed

| Finding | Change | Files |
| --- | --- | --- |
| DEF-26-01: resolved requests appear in pending lists | Incoming and outgoing lists now retain only PENDING requests, even when the backend returns history. Existing request objects receive their final status before removal. No database history is deleted. | [RemoteSocialService.java](../Frontend/shared-client/src/main/java/com/chatsystem/shared/remote/RemoteSocialService.java) |
| DEF-26-02: intermittent chat/open-conversation flicker | Conversation sync compares metadata and timestamps by value before updating observable properties. It also skips sorting when order is unchanged, preventing unnecessary list invalidations on identical polls. Actual preview/time changes still publish. | [RemoteChatService.java](../Frontend/shared-client/src/main/java/com/chatsystem/shared/remote/RemoteChatService.java) |
| Friend action controls replaced during row updates | Friend cells reuse labels, row and action buttons. Presence/name updates preserve the controls; action handlers use the cell's current user after reuse and ignore empty cells. | [FriendCell.java](../Frontend/user-client/src/main/java/com/chatsystem/user/ui/cell/FriendCell.java) |

The redraw behavior was reproduced in automated tests and corrected. This removes a demonstrated source of visual instability, but the specific intermittent flicker reported during two-client testing still needs a visual retest. No animation defect or performance improvement is claimed.

No backend, database schema or trigger changes were made. Username and bio remain read-only because the current profile API does not support updating them. No dependencies were added.

## Verification performed

Regression coverage was added or updated in:

- [RemoteSocialServiceTest.java](../Frontend/shared-client/src/test/java/com/chatsystem/shared/remote/RemoteSocialServiceTest.java): excludes accepted/rejected/cancelled history from both pending lists, removes resolved requests, and checks stable snapshots plus real presence updates.
- [RemoteChatServiceTest.java](../Frontend/shared-client/src/test/java/com/chatsystem/shared/remote/RemoteChatServiceTest.java): unchanged conversation snapshots produce no list invalidations; changed previews still update the existing conversation.
- [FriendCellTest.java](../Frontend/user-client/src/test/java/com/chatsystem/user/ui/cell/FriendCellTest.java): controls remain stable through profile/presence updates; reused cells target the current user; empty cells do not dispatch actions.

The initial regression run reproduced four failures. After the fixes, the complete shared-client and User-client suites passed using JDK 17:

```powershell
$env:JAVA_HOME = 'C:/Program Files/Java/jdk-17'
$env:GRADLE_USER_HOME = Join-Path (Get-Location) 'Frontend/.gradle'
.\gradlew.bat :shared-client:test :user-client:test --offline --no-daemon --no-configuration-cache
```

Actual result: **BUILD SUCCESSFUL — 168 passed, 4 skipped, 0 failures, 0 errors** across 172 test cases. The skipped cases require live acceptance configuration. `git diff --check` also passed.

These results verify frontend/service regression behavior. They do not establish that live backend queries, mailbox delivery or the reported two-client visual symptom have been retested.

## Remaining changes and retests

| Area | Required work | Completion check |
| --- | --- | --- |
| Backend — pending requests | Add `AND fr.status = 'PENDING'` to both `findIncomingRequests()` and `findOutgoingRequests()` in [SocialRepository.java](../Backend/src/main/java/com/chatsystem/backend/repository/SocialRepository.java). The frontend filter is defensive; the API still returns resolved history. Preserve historical rows. | Backend tests should cover accepted, rejected and cancelled requests disappearing from both pending endpoints while new pending requests remain. Retest both clients. |
| Backend — locked-account feedback (OBS-01) | In [AuthService.java](../Backend/src/main/java/com/chatsystem/backend/service/AuthService.java), verify the password before returning a specific locked-account response. Keep generic errors for nonexistent accounts or incorrect passwords. The frontend already displays backend error messages. | Correct password + LOCKED gives an appropriate lock message; incorrect password does not reveal account existence/status; no locked session is issued. |
| Backend/product decision — username editing (LIM-01) | Confirm whether username changes are allowed. If allowed, support them in `UPDATE_PROFILE` with validation, uniqueness enforcement and returned updated account data; then enable the frontend field. | Save/reopen/relogin and cross-client identity checks. If usernames are intentionally immutable, document that policy instead of enabling an unsupported control. |
| Backend/product decision — bio editing (LIM-02) | Confirm whether bio belongs in scope. If required, define persistence and API support before enabling frontend editing. The present profile flow does not store/update bio. | Save/reopen verification once supported; otherwise retain the documented limitation. |
| Manual frontend retest | Leave both clients open through repeated sync cycles, hover/use chat launchers, change presence and exchange messages. Accept/decline/cancel separate friend requests and inspect both lists. | Confirm stable controls, normal live updates and no resolved requests presented as pending. This retest is **NOT EXECUTED** in this fix session. |
| Backend acceptance evidence | Record a direct blocked-account friend-request attempt for TC26-08. Existing test coverage is not a new manual API probe. | Capture actual rejection against an isolated test setup. **NOT EXECUTED** in this fix session. |

The previously resolved local database setup problem was not changed or reclassified as a product defect. Existing manual PASS results were not upgraded or rerun by these frontend fixes.
