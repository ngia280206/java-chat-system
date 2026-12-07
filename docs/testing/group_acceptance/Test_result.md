# V2-08 - Acceptance Test Result

## 1. Test information

| Item | Details |
| --- | --- |
| Project | RELAY Messenger (java-chat-system) |
| Task | V2-08 - Kiểm thử tìm tin, xóa lịch sử và quyền trong nhóm |
| Issue | [#28](https://github.com/ngia280206/java-chat-system/issues/28) |
| Related implementation | [V2-07 (#27)](https://github.com/ngia280206/java-chat-system/issues/27) |
| Reference | [V2-07 acceptance handover](https://github.com/ngia280206/java-chat-system/blob/main/docs/acceptance/V2-07.md) |
| Test type | Manual functional, integration, authorization and UI acceptance testing |
| Test environment | JavaFX user clients, Java backend and PostgreSQL; three test accounts and multiple device profiles |
| Build / commit | Not recorded in the supplied test results |
| Evidence | Tester-reported results; screenshots, SQL output and execution logs not attached to this report |

## 2. Objective and scope

Verify that message hiding and history clearing affect only the acting account, message search returns visible messages and navigates to the correct conversation, group administration respects member roles, and encrypted group messages remain accessible only to authorized members and devices as membership changes.

## 3. Test summary

| Test suite | Executed | Passed | Failed |
| --- | ---: | ---: | ---: |
| Message history | 4 | 4 | 0 |
| Message search | 4 | 4 | 0 |
| Group management | 5 | 5 | 0 |
| Group encryption | 3 | 3 | 0 |
| **Total** | **16** | **16** | **0** |

- Functional pass rate: **100% of the 16 reported executed test cases**.
- UI defects recorded: **3** (non-blocking in the original manual run; code corrections and automated checks are recorded in Section 8.1, manual visual retest pending).
- Additional verification cases not reported: **4** (TC28-17 through TC28-20).
- Overall status: **PASS for the executed functional scope, with UI defects and outstanding additional verification**.

## 4. Detailed test results

### 4.1. Message history

| ID | Test scenario | Expected result / reported outcome | Status |
| --- | --- | --- | --- |
| TC28-01 | Hide one message | The selected message is hidden from the acting account without removing it from other participants' histories. | PASS |
| TC28-02 | Hide multiple messages | All selected messages are hidden only for the acting account. Other participants retain their messages. | PASS |
| TC28-03 | Clear personal history | Existing history is cleared for the acting account only; other participants retain their history and subsequent messages remain available. | PASS |
| TC28-04 | Verify persistence after login | Hidden messages and cleared history remain hidden after logging in again. | PASS |

### 4.2. Message search

| ID | Test scenario | Expected result / reported outcome | Status |
| --- | --- | --- | --- |
| TC28-05 | Search one conversation | Matching visible messages are returned from the selected conversation. | PASS |
| TC28-06 | Search all conversations | Matching visible messages are returned across accessible conversations. | PASS |
| TC28-07 | Navigate to correct message | Opening a result navigates to the appropriate conversation and message context. | PASS |
| TC28-08 | Exclude hidden messages | Messages hidden by the acting account are excluded from its search results. | PASS |

### 4.3. Group management

| ID | Test scenario | Expected result / reported outcome | Status |
| --- | --- | --- | --- |
| TC28-09 | Create and rename group | A group can be created and its name updated successfully. | PASS |
| TC28-10 | Add member | An authorized admin can add a member to the group. | PASS |
| TC28-11 | Restrict ordinary member permissions | Ordinary members cannot perform restricted group-management actions through the tested workflow. | PASS |
| TC28-12 | Promote member to admin | An authorized admin can promote a member, enabling the corresponding management permissions. | PASS |
| TC28-13 | Admin removes member | An authorized admin can remove another member from the group. | PASS |

### 4.4. Group encryption

| ID | Test scenario | Expected result / reported outcome | Status |
| --- | --- | --- | --- |
| TC28-14 | Encrypted chat across devices | Authorized devices can exchange and read encrypted group messages. | PASS |
| TC28-15 | Verify database ciphertext | Group message records use ciphertext, nonce and key version instead of plaintext in the content column. | PASS |
| TC28-16 | Rotate keys and exclude removed member | Following removal, authorized remaining members can read new messages and the removed member is excluded from the new key version and new messages. | PASS |

The PASS statuses above reflect the tester's supplied checklist. Raw database records, individual device IDs and independent API traces were not supplied; this report does not claim to reproduce or independently verify them.

## 5. Defect report

The following findings concern application presentation and layout rather than local database or client configuration. They did not prevent the reported functional test cases from passing. Severity and priority below are suggested classifications; no performance impact has been established by measurement.

### BUG-V208-01 - Hide-message popup has inconsistent styling and poor text contrast

| Field | Details |
| --- | --- |
| Related cases | TC28-01, TC28-02 |
| Component | Chat - hide selected messages popup |
| Type | UI / visual accessibility |
| Severity | Low (minor) |
| Priority | Medium |
| Status | Fixed in code; automated UI checks passed; manual retest pending (Section 8.1) |

**Steps to reproduce**

1. Open a conversation containing messages.
2. Select one or more messages.
3. Click **Hide selected messages** and inspect the popup.

**Actual result:** The popup appears unstyled relative to the rest of the application. Its text color blends into the popup background, reducing readability.

**Expected result:** The popup should follow the application's visual theme, with clearly distinguishable foreground text, background and action buttons.

**Impact:** Reduced readability of a message-hiding action. The hiding functionality itself passed.

**Suggested fix:** Apply the same dialog stylesheet/theme as the main interface, explicitly set appropriate text and background colors, and verify contrast for labels and buttons.

### BUG-V208-02 - Message bubbles are clipped in search results

| Field | Details |
| --- | --- |
| Related cases | TC28-05, TC28-06, TC28-07 |
| Component | Search messages - Results in conversations panel |
| Type | UI / layout clipping |
| Severity | Medium (readability) |
| Priority | Medium |
| Status | Fixed in code; automated UI checks passed; manual retest pending (Section 8.1) |

**Steps to reproduce**

1. Open a conversation and select **Search**.
2. Enter a keyword that matches existing messages.
3. Inspect the message bubbles in the **Results in conversations** panel.

**Actual result:** The results panel cuts off portions of the message bubbles.

**Expected result:** Each result should fit within its available area, with its message content fully readable or accessible through appropriate scrolling or wrapping.

**Impact:** Search and result navigation remain functional, but the visual preview may be incomplete and harder to inspect.

**Suggested fix:** Review the results ListView and cell layout, available width, padding, clipping and preferred heights. Enable appropriate text wrapping and let cells resize to accommodate message content.

### BUG-V208-03 - Message bubble text overlaps adjacent content

| Field | Details |
| --- | --- |
| Related cases | Chat display and message-search presentation |
| Component | Message bubble layout |
| Type | UI / text overlap |
| Severity | Medium (readability) |
| Priority | Medium |
| Status | Fixed in code; automated UI checks passed; manual retest pending (Section 8.1) |

**Steps to reproduce**

1. Open a chat or message-result view with multiple message bubbles.
2. Inspect the text and spacing between adjacent message segments, including longer messages.

**Actual result:** Text in message bubbles can overlap other text or adjacent segments. Available spacing or bubble dimensions are insufficient in the observed layout.

**Expected result:** Text should wrap within its own bubble, and each bubble should expand to accommodate its contents with sufficient separation from adjacent elements.

**Impact:** Reduced readability and visual consistency. No messaging, encryption or history failure was reported as a result of the overlap.

**Suggested fix:** Increase vertical spacing and internal padding; remove inappropriate fixed-height constraints; calculate preferred heights from wrapped text; and test short, long and multiline messages in both chat and search views.

## 6. Acceptance criteria traceability

| Issue #28 acceptance criterion | Test coverage | Assessment |
| --- | --- | --- |
| Hide one, multiple or all messages without affecting other users' history | TC28-01 to TC28-04 | PASS (reported functional tests) |
| Search within one or multiple conversations and open the correct chat context | TC28-05 to TC28-08 | PASS (reported functional tests); UI readability defects remain |
| Test group role changes, member removal, ciphertext storage and reading rights before and after departure | TC28-09 to TC28-16 | PASS for tested role, removal and encryption workflows; voluntary departure and independent backend authorization verification remain unreported |

## 7. Outstanding verification

| ID | Additional case | Status |
| --- | --- | --- |
| TC28-17 | Voluntarily leave a group and verify subsequent access restrictions | NOT VERIFIED |
| TC28-18 | Find matching messages beyond the most recent 200 messages | NOT VERIFIED |
| TC28-19 | Direct backend rejection of unauthorized group-management operations | NOT VERIFIED |
| TC28-20 | Rejection of incorrect fingerprints and invalid or tampered encryption data | NOT VERIFIED |

These cases were included in the broader proposed acceptance checklist but no execution results were provided. In particular, a successful admin-removal test does not establish that voluntary departure works, and disabled or absent UI controls alone do not prove server-side authorization. No automated integration-test execution is claimed.

## 8. Recommended regression tests

After the UI defects are fixed, repeat the affected history-hiding and search workflows. Check popup contrast, message-bubble wrapping, spacing, long and multiline content, and the results panel at its supported window dimensions. Confirm that styling changes do not alter message visibility, search results or navigation.

## 8.1. Fix follow-up — 2026-12-05

| Defect | Problem found in the code | Correction |
| --- | --- | --- |
| BUG-V208-01 | The hide-message context menu had no dark-theme rules: the application's light label color could appear over JavaFX's default light popup. The **Hide selected messages** confirmation bar also had no dedicated surface or action styling. | Added explicit popup foreground/background and focused-item colors. Styled the confirmation bars in both private and group chats, with wrapping text and distinct Confirm/Cancel buttons. |
| BUG-V208-02 | Search results reused `directory-list`, whose CSS imposed 58px cells, too short for wrapped message bubbles. Bubble widths were calculated from the whole ListView rather than the cell space remaining after padding/scrollbars. | Search now uses message-list styling and a growing, scrollable results area. Message cells use content-based height; bubble widths follow actual cell content width. JavaFX's default cell-size value 24 restores computed height; it does not fix bubbles to 24px. |
| BUG-V208-03 | Wrapped labels and their containers could shrink below their preferred content height. Combined with constrained result-cell heights, longer text could be clipped or crowd sender/timestamp content and adjacent rows. | Wrapped sender/content labels, removed the 180px minimum-width floor, and preserved preferred text/bubble heights. Both incoming and outgoing bubbles keep their content separated. |

**Verification actually executed:** rendered JavaFX checks in `MessageBubbleLayoutTest` and `ChatWorkflowControllerTest` cover long/multiline and unbroken text, narrow-to-wide resizing, adjacent incoming/outgoing bubbles, the real search FXML, popup text contrast of at least 4.5:1, and both hide-selected confirmation bars. Existing hiding, clearing and search-navigation tests also passed.

```powershell
$env:JAVA_HOME = 'C:/Program Files/Java/jdk-17'
$env:GRADLE_USER_HOME = Join-Path (Get-Location) 'Frontend/.gradle'
.\gradlew.bat :shared-client:test :user-client:test --offline --no-daemon --no-configuration-cache
```

Result: **BUILD SUCCESSFUL — 174 passed, 4 skipped, 0 failures, 0 errors** (178 total). The final run used permission to create owner-restricted device-keystore test files; the restricted run had an AccessDeniedException there. A stale navigation assertion was aligned with the existing all-conversations search route, which legitimately has no initial conversation ID.

No backend, schema, trigger, encryption or history-visibility behavior was changed. The original 16 manual PASS results remain tester-reported; they were not rerun in this fix session. A manual visual retest on the deployed build and TC28-17–TC28-20 remain outstanding.

## 9. Conclusion

All 16 reported functional test cases passed. Message history isolation, search, group management and encrypted messaging behaved as expected in the executed scenarios. The three reported UI defects have code corrections and passing automated UI regression checks (Section 8.1); manual visual confirmation on the deployed build remains pending.

The original tested functional scope remains accepted; the UI corrections still require a manual acceptance retest. Full closure of the broader acceptance checklist should be subject to the outstanding verification in Section 7, and supporting screenshots, database output and test logs should be attached where available.
