# V2-06 — Test Result: Friends and Two-Client Messaging

## 1. Scope and test approach

The test covered the three acceptance areas in issue #26:

1. Run two user clients and verify user search, online-only friend filtering, friend requests, and removing friends.
2. Block an account and verify that the blocked account is excluded from discovery and cannot bypass the restriction by sending a friend request.
3. Send messages while both clients are online, send messages while Client B is closed, and verify that Client B can retrieve the messages after signing in again.

The two test accounts were:

| Client | Account |
|---|---|
| A | Alex Morgan (`alex.morgan@example.com`) |
| B | Sarah Connor (`sarah.connor@example.com`) |

Passwords and local database credentials are intentionally omitted from this report.

## 2. Functional test results

| ID | Test case | Expected result | Result |
|---|---|---|---|
| TC26-01 | Search for a user by full name and username | The intended account is returned and can be selected | **PASS** |
| TC26-02 | A sends a friend request and B receives it | The request appears in B's incoming requests | **PASS** |
| TC26-03 | B accepts A's request | Both clients show the friendship | **PASS** |
| TC26-04 | Enable `Online only` on A | Only currently online friends remain in the list; disabling the filter restores offline friends | **PASS** |
| TC26-05 | A removes B as a friend | The friendship is removed from both clients | **PASS** |
| TC26-06 | A blocks B | The block is saved and the friendship is no longer available | **PASS** |
| TC26-07 | B searches for A while blocked | A is excluded from B's discoverable users | **PASS** |
| TC26-08 | Attempt a friend request from the blocked account directly against the backend | The backend rejects the request; hiding the account in the UI is not sufficient by itself | **COVERED BY EXISTING BACKEND TESTS; NOT RE-PROBED MANUALLY** |
| TC26-09 | A unblocks B and sends a new request; B accepts | The accounts can become friends again | **PASS** |
| TC26-10 | A and B exchange messages while online | Messages appear on the other client without restarting or manually refreshing it | **PASS** |
| TC26-11 | Close Client B | B changes to offline for Client A | **PASS** |
| TC26-12 | A sends messages while B is closed | Messages are accepted and persisted by the backend | **PASS** |
| TC26-13 | Reopen Client B and sign in again | B can retrieve the messages sent while offline, in the correct order and without duplicates | **PASS** |

**Result qualification:** The tester's final confirmation was that the workflows work after correcting the local setup. TC26-08 is kept distinct because the normal UI correctly hides blocked users and therefore does not provide a manual route to attempt the forbidden request. The repository contains backend coverage for this rule in `SocialRepositoryIntegrationTest.blockCancelsRequestsRemovesFriendshipAndFiltersBothDirections`; the V2-05 acceptance report also records backend rejection for blocked pairs. This report does not claim that a separate raw API request was executed during this V2-06 manual session.

## 3. Product issues found

### DEF-26-01 — Resolved friend requests remain visible in request lists

- **Severity:** Medium — incorrect pending-request presentation and confusing relationship state
- **Area:** Backend social repository / incoming and outgoing friend-request lists
- **Reproduction:** Send a friend request, then accept or decline it. Inspect the request lists on both the sender and receiver clients.
- **Expected:** Once a request is accepted, declined, or cancelled, it is removed from both users' *pending request* lists. The historical database row may remain for audit/history purposes; it should not be presented as pending.
- **Observed:** The request list can continue to show previously resolved requests. The supplied screenshot shows repeated rows for Sarah Connor in Incoming requests.
- **Source-level cause:** `SocialRepository.findIncomingRequests()` filters only by `receiver_id`, and `findOutgoingRequests()` filters only by `sender_id`. Neither query restricts results to `status = 'PENDING'`. The remote client then renders the returned rows as incoming/outgoing requests.
- **Suggested correction:** Add `AND fr.status = 'PENDING'` to both queries. Keep completed request records in the database; do not physically delete them merely to hide them from the pending UI.
- **Retest:** Accept and decline separate requests. Verify that neither sender nor receiver sees the resolved request in their pending list, while a new pending request still appears normally.
- **Evidence:** [`evidence/TC26-friend-request-list.webp`](evidence/TC26-friend-request-list.webp)

Relevant source: [SocialRepository.java](https://github.com/ngia280206/java-chat-system/blob/main/Backend/src/main/java/com/chatsystem/backend/repository/SocialRepository.java).

### DEF-26-02 — Chat/open-conversation launcher icon intermittently flickers

- **Severity:** Low — cosmetic/UI polish
- **Area:** Chat launcher / open-conversation icon
- **Observed:** The icon intermittently blinks or flickers while the application is open.
- **Impact:** Visual instability only. No associated message loss, functional failure, or performance degradation was observed/reported during testing.
- **Suggested investigation:** Check whether the icon animation or visual state is being restarted by periodic UI refreshes, repeated node updates, or state rebinding. Avoid restarting an unchanged animation on every sync cycle.
- **Retest:** Leave both clients open and allow normal background synchronization to run. Confirm the icon remains visually stable while presence and message updates continue.

No performance regression is claimed for this issue. It is recorded as an aesthetic defect only.

## 4. Local setup issue — resolved, not a product defect

During the initial attempt to start a direct conversation, the New conversation dialog displayed the generic message `Không thể xử lý yêu cầu. Vui lòng thử lại.` The initial screenshot is retained as evidence: [`evidence/TC26-direct-open-setup-error.webp`](evidence/TC26-direct-open-setup-error.webp).

The issue stopped reproducing after the local setup was corrected, and the tester subsequently confirmed that messaging workflows worked. It is therefore classified as a resolved environment/setup issue rather than an outstanding product defect.

The suspected cause during troubleshooting was a mismatch between the local database schema and the V2-05 code, particularly the additive `conversations.description` migration (`Database/scripts/18_conversation_description.sql`). The exact database exception from the initial failure was not captured, so this suspected cause is not presented as conclusively proven.

## 5. Evidence and limitations

| Evidence | What it supports |
|---|---|
| `evidence/TC26-friend-request-list.webp` | Repeated incoming request rows observed in the UI |
| `evidence/TC26-direct-open-setup-error.webp` | Initial direct-conversation failure before the local setup was corrected |
| Tester confirmation in the issue #26 work session | Online-only filtering and the messaging workflows work after setup correction |

The screenshots supplied during testing do not include a final successful online/offline message exchange. The successful messaging outcomes are recorded from the tester's final confirmation, not from newly generated screenshots attached to this report. The blocked-request backend bypass test is supported by existing repository coverage but was not independently invoked through a raw API call in this manual session.

Other visual polish concerns were described generally, but no additional reproducible symptoms were specified. They are not expanded into separate defects without concrete reproduction steps. No performance-related defect was reported.

## 6. Conclusion

The core friend-management, presence, and messaging workflows required by V2-06 are working after the local environment was corrected. The online-only filter works, blocking hides the blocked account from discovery, and online/offline messaging is reported to work across the two clients.

Two non-setup product issues remain documented:

1. **DEF-26-01:** Incoming and outgoing request lists include resolved requests because the backend queries do not filter for pending status.
2. **DEF-26-02:** The chat/open-conversation launcher icon intermittently flickers; this is cosmetic and has no observed performance correlation.

TC26-08 has existing backend test coverage but should be considered fully re-verified for this issue only after a direct blocked-request API attempt is recorded. The two UI defects should be fixed or explicitly accepted as known limitations before closing the issue.
