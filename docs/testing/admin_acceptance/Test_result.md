# V2-10 Acceptance Test Results

**Project:** RELAY Messenger (`ngia280206/java-chat-system`)  
**Issue:** [#30 — V2-10: Kiểm thử liên phân hệ, số liệu quản trị và LLM](https://github.com/ngia280206/java-chat-system/issues/30)  
**Related issues:** #21 (V2-02), #29 (V2-09)  
**Test method:** Manual acceptance testing of User Client, Admin Client, backend and LLM integration.  
**Result:** PASS for all 15 reported test cases, with usability and presentation findings.

## 1. Test summary

| Test suite | Passed | Failed | Total |
| --- | ---: | ---: | ---: |
| Moderation | 4 | 0 | 4 |
| Admin statistics | 7 | 0 | 7 |
| LLM assistant | 4 | 0 | 4 |
| **Total** | **15** | **0** | **15** |

**Pass rate:** 100% of executed and reported cases. This does not imply that every UX requirement or untested edge case is satisfied.

## 2. Detailed test results

### 2.1. Moderation

| ID | Test case | Reported result | Status |
| --- | --- | --- | --- |
| TC30-01 | User submits report | Report submission succeeded. | PASS |
| TC30-02 | Admin filters report | Admin report filtering worked. | PASS |
| TC30-03 | Admin suspends reported account | Suspension worked; feedback and decision-entry improvements remain. | PASS |
| TC30-04 | Unlock account and verify login | Account unlocking and subsequent login worked. | PASS |

### 2.2. Admin statistics

| ID | Test case | Reported result | Status |
| --- | --- | --- | --- |
| TC30-05 | User directory filters and sorting | Filtering and sorting worked. | PASS |
| TC30-06 | Moderation filters and sorting | Filtering and sorting worked. | PASS |
| TC30-07 | Dashboard activity indicators | Dashboard activity indicators passed the manual check. | PASS |
| TC30-08 | Registration statistics | Registration statistics passed; a manual refresh control is requested. | PASS |
| TC30-09 | Friend counts | Friend-count statistics passed the manual check. | PASS |
| TC30-10 | User activity statistics | User activity statistics passed the manual check. | PASS |
| TC30-11 | Both annual charts | Both annual charts passed the manual check. | PASS |

### 2.3. LLM assistant

| ID | Test case | Reported result | Status |
| --- | --- | --- | --- |
| TC30-12 | Rewrite draft | Draft rewriting worked. | PASS |
| TC30-13 | Suggest message | Message suggestion worked. | PASS |
| TC30-14 | Apply result to draft | Applying generated text worked, but formatting was not preserved as expected. | PASS |
| TC30-15 | Simulate service failure | Service-failure handling passed. | PASS |

## 3. Findings and recommended improvements

The following findings were reported during acceptance testing. Suggested severities are triage recommendations, not measured impacts or confirmed root causes. Functional PASS results above are retained as reported; the findings remain open for follow-up.

| ID | Area | Finding | Suggested severity |
| --- | --- | --- | --- |
| BUG-V210-01 | User authentication | Locked-account login does not provide sufficiently specific guidance. | Medium |
| BUG-V210-02 | Admin user directory | Direct account restriction should require a written decision before confirmation. | Medium |
| BUG-V210-03 | Admin moderation | Suspend should be disabled until a moderation decision is entered, with visible validation. | Medium |
| BUG-V210-04 | User chat | Sending to a restricted account produces a generic invalid-action error instead of a clear explanation. | Medium |
| BUG-V210-05 | Admin calendar | Calendar text is difficult or impossible to read under the current theme. | Medium |
| UX-V210-06 | Registration statistics | Add an explicit refresh/update control. | Low |
| UX-V210-07 | User and Admin clients | Standardize displayed dates to DD/MM/YYYY. | Low |
| BUG-V210-08 | LLM draft assistant | Generated formatting is not preserved in the composer; request plain-text output instead of Markdown. | Medium |

### BUG-V210-01 — Locked-account login feedback

- **Reproduction:** Suspend or restrict a test account in Admin Client, then attempt to log in as that user.
- **Actual:** The locked-account login attempt does not clearly tell the user that the account is restricted and whom to contact.
- **Expected:** Login remains denied and the UI provides a clear restriction notice, with instructions to contact an administrator. For example: “Your account is locked. Please contact an administrator for assistance.” Avoid revealing account status to unauthenticated parties who have not supplied valid credentials.
- **Recommendation:** Map an authenticated locked-account outcome to a specific, user-friendly message. Preserve normal invalid-credentials handling.
- **Retest:** Confirm the notice for a locked account, rejection with incorrect credentials and successful login after unlocking.

### BUG-V210-02 — Require a decision when restricting a user directly

- **Reproduction:** In Admin Client, open Users/People, select a user and choose Restrict user.
- **Actual:** The direct restriction workflow does not require the administrator to enter a written decision before applying the restriction.
- **Expected:** Prompt for a reason or moderation decision and disallow confirmation when it is empty or whitespace-only. Cancel must leave the account unchanged.
- **Recommendation:** Add a mandatory reason field to the direct restriction dialog, validate it on the client and server, and persist the reason with the responsible administrator and timestamp in the appropriate audit record. Direct restriction need not create a fabricated spam report.
- **Retest:** Empty reason, whitespace-only reason, cancellation and valid reason; verify that only the valid confirmed action locks the account.

### BUG-V210-03 — Suspend button validation and visual feedback

- **Reproduction:** Open a pending report in Admin Moderation and leave the moderation note/decision field blank.
- **Actual:** The Suspend control should give clearer advance feedback that a decision is mandatory.
- **Expected:** Suspend is visibly faded and disabled until non-blank decision text is entered. Display an inline red validation message, such as “Enter a moderation decision before suspending this account.” Enable the action once the input is valid.
- **Recommendation:** Bind the enabled state to trimmed note content and pending-report status. Preserve backend validation and confirmation; use a readable validation message in addition to color.
- **Retest:** Blank, whitespace-only and valid notes; resolved report; cancellation; successful suspension with a valid note.

### BUG-V210-04 — Clear feedback when messaging a restricted account

- **Reproduction:** Suspend User B in Admin Client, then attempt to send B a message from User A's existing private conversation.
- **Actual:** The chat displays a generic invalid-action message instead of explaining that the recipient is restricted.
- **Expected:** The attempted send is rejected where account restrictions prohibit delivery, with an explanatory line in the chat, e.g. “This recipient is currently restricted and cannot receive messages.” Do not disclose the moderation reason or other private information.
- **Recommendation:** Return or map a specific permitted recipient-unavailable outcome and display it near the composer rather than a generic error. Do not bypass server enforcement.
- **Retest:** Send while restricted; confirm no message is falsely shown as delivered; unlock the recipient and verify that messaging works again.

### BUG-V210-05 — Calendar theme contrast

- **Reproduction:** Open an Admin date filter and expand its calendar/date picker under the current theme.
- **Actual:** Calendar text blends into the background, making dates difficult or impossible to read.
- **Expected:** Month/year labels, date numbers and selected/hover states remain legible.
- **Recommendation:** Adjust JavaFX date-picker popup text and background colors, including selected, disabled and adjacent-month cells, while maintaining consistent theme styling.
- **Retest:** Open date filters in registration, moderation and activity screens; check calendar readability and date selection.

### UX-V210-06 — Refresh new registrations

- **Reproduction:** Open Statistics → New registrations and check the list while new registrations may occur in another client.
- **Actual:** An explicit update/refresh button is requested for the registration list.
- **Expected:** A Refresh button reloads current registration data from the backend without requiring navigation away or a filter change.
- **Recommendation:** Reuse the existing registration query, preserve the selected date range, name filter and sort order, and show loading/error feedback.
- **Retest:** Create an eligible test account, refresh with a matching date range, verify the new row appears and filters remain unchanged.

### UX-V210-07 — Consistent date display

- **Reproduction:** Compare dates shown in User Client and Admin Client, including date filters, chat history and administrator lists.
- **Actual:** The tester requests consistent date formatting across both clients.
- **Expected:** Display calendar dates as `DD/MM/YYYY` (for example, `07/12/2026`). Where timestamps are necessary, retain time and any relevant timezone information.
- **Recommendation:** Use a shared Java date formatter with pattern `dd/MM/yyyy` (or `dd/MM/uuuu`) and consistent date-picker parsing. Keep UTC statistics boundaries, database timestamps and API representations unchanged.
- **Retest:** Check both clients, date-picker input/output and dates where day and month could be confused (e.g. `04/12/2026`).

### BUG-V210-08 — Plain-text LLM output and draft formatting

- **Reproduction:** Open Ask AI, generate a rewrite or suggestion that contains Markdown or multiple lines, and click Apply to draft.
- **Actual:** The formatting of the AI-generated suggestion is not preserved as expected in the chat composer.
- **Expected:** The assistant returns chat-ready plain text rather than Markdown headings, bullets, code fences or emphasis markup unless such characters are explicitly part of the requested message. Applying the result preserves intended readable text, with no unintended formatting loss or automatic sending.
- **Recommendation:** Update the system instructions for both REWRITE and SUGGEST to request plain-text chat messages and avoid Markdown. If the composer is single-line, explicitly request a single-line result or support multiline input if line breaks are required. Do not indiscriminately strip meaningful punctuation. Keep the result editable before sending.
- **Retest:** Generate and apply both modes with prompts likely to produce lists or multiple lines; verify readable plain text, preserved meaning, editable draft and no automatic send. Repeat service-failure handling to ensure the original draft remains intact.

## 4. Evidence and limitations

- Results are based on the tester's reported PASS statuses and observations; no independent execution was performed for this report.
- Screenshots, raw SQL reference output, exact tested commit, execution timestamps and LLM provider/model were not supplied with the final results. Attach these if available; do not infer their values.
- The earlier fixture-total and character-encoding setup errors are not recorded as product defects. The final reported statistical tests passed; the precise resolution of those setup errors was not independently verified.
- The suggested improvements are not yet implemented or retested. No performance impact was measured or claimed.

## 5. Conclusion

All 15 executed V2-10 test cases were reported as PASS, covering the issue's three acceptance areas: cross-module moderation, administrative statistics and LLM draft assistance, including simulated service failure.

Eight follow-up findings remain: six defects and two usability enhancements. They concern moderation feedback and validation, restricted-recipient messaging, calendar readability, registration refresh, date consistency and LLM output formatting. Prioritize explicit moderation decisions, readable error messages and calendar contrast before final delivery.

**Functional acceptance:** PASS based on reported results.  
**Follow-up:** Address and retest the findings before final release sign-off.

## 6. Developer retest — 08/12/2026

| Finding | Retest result |
| --- | --- |
| BUG-V210-01 and 04 | The socket API returned `ACCOUNT_LOCKED` only for valid credentials and `RECIPIENT_RESTRICTED` when a member sent to a locked recipient. The rejected send inserted zero messages. Login and delivery succeeded after unlock. |
| BUG-V210-02 | The JavaFX restriction dialog rejected empty and whitespace-only input. Cancel left the account active. The API rejected a missing reason and PostgreSQL stored the confirmed reason with the acting admin, target and timestamp. |
| BUG-V210-03 | On a pending report, Suspend stayed disabled with an inline hint for blank notes and became available for a written decision. A resolved report kept Suspend disabled. The API rejected blank notes and accepted the valid suspension. |
| BUG-V210-05 | The calendar popup in Registrations, Activity and Moderation passed the contrast check. Measured ratios were 14.04:1 for the header, 10.81:1 for an ordinary day and 6.26:1 for selected and hovered days. |
| UX-V210-06 and 07 | Refresh picked up a newly created matching user and retained the search filter. The visible registration timestamp included the date, time and UTC. All three date pickers displayed and parsed `04/12/2026` as 4 December. |
| BUG-V210-08 | REWRITE and SUGGEST returned readable single-line drafts from a local HTTP provider fixture that supplied Markdown and line breaks. JavaFX Apply kept the draft editable and sent zero messages. A provider HTTP 503 produced `ASSISTANT_UNAVAILABLE`. Live model output remains provider-dependent. |

Retested with an isolated PostgreSQL 19 database, the backend socket API and both JavaFX clients. The new-install and upgrade scripts produced 25 tables. The two SQL regression suites passed 61 and 65 checks respectively.
