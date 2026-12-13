# Functional regression results

TC28-17 and TC28-20 were removed from the planned acceptance scope. All five supplied prior acceptance reports and Organizational Entities documentation were reviewed. “Fixed” below means the original symptom was exercised against this release; it is not a source-code assertion. See each linked case for preconditions, reproduction, expected/actual outcome, status and evidence.

| Original issue | Reproduction / expected behavior | Current result | Scenarios |
|---|---|---|---|
| OBS-01; BUG-V210-01 | Generic locked-account login | Fixed in observed packaged behavior | [REG-ACCOUNT-FEEDBACK](Case_details.md#reg-account-feedback) |
| DEF-26-01 | Processed incoming/outgoing requests remain visible | Fixed in both independent clients for accept and decline | [UI-U7](Case_details.md#ui-u7) |
| Discovery / unavailable messaging actions | Name/username discovery and Chat/Create group actions | Correct in observed workflows | [UI-U9-SEARCH](Case_details.md#ui-u9-search), [UI-U9-GROUP](Case_details.md#ui-u9-group), [UI-U8-GROUP](Case_details.md#ui-u8-group), [UI-BLOCK](Case_details.md#ui-block) |
| Blocked-pair bypass | Prohibited raw friend requests | Rejected by backend; UI discovery also excluded | [API-014](Case_details.md#api-014), [UI-BLOCK](Case_details.md#ui-block) |
| Search navigation; TC28-18 | Exact hit outside initial 200-message page | Correct selected/visible exact message in both scopes | [UI-SEARCH-01](Case_details.md#ui-search-01), [UI-SEARCH-02](Case_details.md#ui-search-02) |
| BUG-V208-01 | Unreadable hide confirmation | Readable functional confirmation; action affects only acting user | [UI-HIDE-READABILITY](Case_details.md#ui-hide-readability) |
| BUG-V208-02/03 | Clipped/overlapping multiline message/search content | Readable expanded multiline content in observed rendered cases | [REG-SEARCH-READABILITY](Case_details.md#reg-search-readability), [UI-HIDE-READABILITY](Case_details.md#ui-hide-readability) |
| BUG-V210-02 | Direct restriction omits mandatory reason | Blank/whitespace disabled/rejected; valid decision persisted with actor/time | [REG-REASON](Case_details.md#reg-reason), [UI-ADMIN-MUTATE](Case_details.md#ui-admin-mutate), [AUDIT-MODERATION](Case_details.md#audit-moderation) |
| BUG-V210-03 | Suspend before a decision | Blank/whitespace disabled in UI and rejected at backend | [REG-SUSPEND](Case_details.md#reg-suspend), [API-028](Case_details.md#api-028) |
| BUG-V210-04 | Generic restricted-recipient send error | Specific explanation and zero rejected-send insertions | [REG-ACCOUNT-FEEDBACK](Case_details.md#reg-account-feedback) |
| BUG-V210-05 | Calendar required text unreadable | Readable dates; day 15 selected through actual popup | [REG-CALENDAR](Case_details.md#reg-calendar) |
| UX-V210-06 | New-registration data does not refresh | Refresh picked up newly registered matching account and retained filter | [UI-A5-REFRESH](Case_details.md#ui-a5-refresh) |
| BUG-V210-08 | LLM output unusable after Apply | Real plain-text outputs applied, remained editable and did not send | [LLM-01](Case_details.md#llm-01), [LLM-02](Case_details.md#llm-02) |
| TC28-19 | Unprobed ordinary-member backend authorization | Valid payloads reach authorization and return FORBIDDEN | [API-023](Case_details.md#api-023) |
| Encryption/persistence/assignment authorization | Previously reported functional paths | Authorized decryption, revocation, durable history and cache clearing verified | [ENC-01](Case_details.md#enc-01), [ENC-02](Case_details.md#enc-02), [REL-03](Case_details.md#rel-03), [REL-04](Case_details.md#rel-04), [UI-ENT-04](Case_details.md#ui-ent-04) |

DEF-26-02 icon flicker, UX-V210-07 date-format consistency and other purely decorative findings were excluded. Username/bio immutability from account LIM-01/02 is not redefined as a lecturer requirement; supported profile fields were updated while preserving dotted seed usernames. Historical demo/mock passes were not reused.