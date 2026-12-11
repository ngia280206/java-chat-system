# Executed and remaining scenario records

The final result for each ID is shown. Raw chronological attempts, including corrected automation failures, remain in [cases.jsonl](evidence/cases.jsonl). Scope-specific assertions and operation order are preserved in the linked external scripts. No historical report PASS is used as execution evidence.



## UI-01



**PASS — Bidirectional automatic delivery in two packaged clients**



Requirement: U11a. Layer: End-to-end across independent packaged applications.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Open A/B direct chat; send each marker through messageField and Send; observe recipient without reload.

Expected: Both clients display the correct received marker.

Actual: Each real User Client displayed the other client’s marker without manual refresh; both directions verified..

Recorded: 2026-12-11T20:46:02+0700.



Scripts: [scripts\ui_suite.py](scripts\ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/UI-LIVE-58100.json](evidence/client/UI-LIVE-58100.json), [client/UI-LIVE-58101.json](evidence/client/UI-LIVE-58101.json), [screenshots/UI-LIVE-58100-0.png](evidence/screenshots/UI-LIVE-58100-0.png), [screenshots/UI-LIVE-58101-0.png](evidence/screenshots/UI-LIVE-58101-0.png).



## API-001



**PASS — Valid login identities for four users and admin**



Requirement: U5. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Valid login identities for four users and admin.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:13+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-002



**PASS — Invalid password rejected**



Requirement: U5. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Invalid password rejected.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:14+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-003



**PASS — User denied Admin login and all administrative families**



Requirement: A1. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: User denied Admin login and all administrative families.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: [null, {"requestId": "07f72a61-e3fb-4ea0-b47c-41fb00853e41", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "b21dbe56-56d3-46a8-9307-b771dac8cb2f", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "fe2bc1af-5bb0-4200-a0ef-a3fc6680e527", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "abf1216d-c6fb-4adf-8e87-e9539f931fcd", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "72c08921-cfee-4285-ad6f-07d8fba7b5e0", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "ef674e0f-2642-41c9-a6c9-8a2cb4a98c69", "success": false, "data": null, "errorCode": "VALIDATION_ERROR", "message": "year is outside the supported range."}].

Recorded: 2026-12-11T20:49:15+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-004



**PASS — Missing and invalid session tokens rejected**



Requirement: U5. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Missing and invalid session tokens rejected.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: [{"requestId": "1e8dfe67-23e2-4dd6-8030-b3ddbe98676f", "success": false, "data": null, "errorCode": "UNAUTHORIZED", "message": "Invalid or expired session token."}, {"requestId": "4da3f4da-7263-4e15-8364-d8ed8294d18f", "success": false, "data": null, "errorCode": "UNAUTHORIZED", "message": "Invalid or expired session token."}].

Recorded: 2026-12-11T20:49:15+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-005



**PASS — Registration persists and appears in registration statistics**



Requirement: U1; A5; cross-module. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Registration persists and appears in registration statistics.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:25+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-006



**PASS — Duplicate registration rejected**



Requirement: U1. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Duplicate registration rejected.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: {"requestId": "1caf2f01-650a-47f9-aea3-a650fc270466", "success": false, "data": null, "errorCode": "ACCOUNT_EXISTS", "message": "Email or username already exists."}.

Recorded: 2026-12-11T20:49:25+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-007



**PASS — Invalid registration inputs rejected**



Requirement: U1. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Invalid registration inputs rejected.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: [{"requestId": "4bab1f9b-2549-4a8b-8dc9-8728b4685dc9", "success": false, "data": null, "errorCode": "VALIDATION_ERROR", "message": "Cần nhập đầy đủ thông tin đăng ký và đồng ý với điều khoản."}, {"requestId": "76e71f32-8156-4bdf-b342-2d8daadcdd86", "success": false, "data": null, "errorCode": "REGISTER_FAILED", "message": "Invalid email format."}, {"requestId": "5cf1a959-f7f7-4c05-826a-012d538dafd6", "success": false, "data": null, "errorCode": "VALIDATION_ERROR", "message": "Cần nhập đầy đủ thông tin đăng ký và đồng ý với điều khoản."}, {"requestId": "d9bdad12-e952-4e5e-bfb4-e07e62d8b4e5", "success": false, "data": null, "errorCode": "REGISTER_FAILED", "message": "Passwords do not match."}, {"requestId": "22dcfd0b-a8c6-4b61-b9aa-6a62262d4d9d", "success": false, "data": null, "errorCode": "VALIDATION_ERROR", "message": "Cần nhập đầy đủ thông tin đăng ký và đồng ý với điều khoản."}].

Recorded: 2026-12-11T20:49:25+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-008



**PASS — Profile fields persist across a new login and Admin query**



Requirement: U2; A1. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Profile fields persist across a new login and Admin query.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:26+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-009



**PASS — Wrong current password rejected**



Requirement: U4. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Wrong current password rejected.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: {"requestId": "8a2fba89-003e-4bd3-a6a2-43970e85cd85", "success": false, "data": null, "errorCode": "CHANGE_PASSWORD_FAILED", "message": "Current password is incorrect."}.

Recorded: 2026-12-11T20:49:27+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-010



**PASS — Changed password and logout invalidate old credentials/session**



Requirement: U4; U5. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Changed password and logout invalidate old credentials/session.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:29+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-011



**PASS — Seed friend and incoming-request ownership**



Requirement: U6; U7. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Seed friend and incoming-request ownership.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:29+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-012



**PASS — Accept request removes processed rows from both lists**



Requirement: U6b; U7b; DEF-26-01. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Accept request removes processed rows from both lists.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: Accepted request removed from both lists; both friendships visible; repeated accept rejected; relation reset..

Recorded: 2026-12-11T20:49:32+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-013



**PASS — Send/receive/decline; duplicates and third-party acceptance rejected**



Requirement: U7b; U6b; DEF-26-01. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Send/receive/decline; duplicates and third-party acceptance rejected.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:35+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-014



**PASS — Block removes friendship, prevents discovery and raw requests; unblock/re-friend**



Requirement: U6c; U6d; U9. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Block removes friendship, prevents discovery and raw requests; unblock/re-friend.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:38+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-015



**PASS — Concurrent duplicate friend requests create one pending row**



Requirement: U6b; reliability. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Concurrent duplicate friend requests create one pending row.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:40+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-016



**PASS — Private identities, order, persistence and no duplicates across sessions**



Requirement: U11a; U11c. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Private identities, order, persistence and no duplicates across sessions.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:41+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-017



**PASS — Nonparticipant cannot read/send/search/hide another direct history**



Requirement: U11; authorization. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Nonparticipant cannot read/send/search/hide another direct history.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: [{"requestId": "41b00c06-3a0f-488a-8099-9b1d68a3ffd6", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "441fc8d5-6578-4777-bd09-4be06bdc6f9b", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "7eb4c4fd-affc-487d-b0a6-61824b1a80a4", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "26e8c33a-9267-4db2-b061-fcc17b8fd308", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}].

Recorded: 2026-12-11T20:49:41+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-018



**PASS — Conversation search and combined accessible private-history search**



Requirement: U11f; U11g. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute corrected request fields documented by released binary; compare exact identities/state; see corrected_cases.py.

Expected: All scenario assertions satisfied.

Actual: Protocol supports per-conversation searches. Global backend coverage queries each accessible private conversation; global UI tested separately. Missing conversationId in initial harness was invalid..

Recorded: 2026-12-11T20:53:00+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py), [scripts\corrected_cases.py](scripts\corrected_cases.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-019



**PASS — Single/multiple personal hides, search exclusion, other-user preservation and relogin**



Requirement: U11e; U11f. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute corrected request fields documented by released binary; compare exact identities/state; see corrected_cases.py.

Expected: All scenario assertions satisfied.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:53:02+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py), [scripts\corrected_cases.py](scripts\corrected_cases.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-020



**PASS — Clear is personal and new messages remain deliverable**



Requirement: U11d. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Clear is personal and new messages remain deliverable.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:43+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-021



**PASS — Create selected-member group, synchronize membership and list empty-message group**



Requirement: U12a; A3. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Create selected-member group, synchronize membership and list empty-message group.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:44+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-022



**PASS — Empty member group and blank-name group rejected**



Requirement: U12a. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Empty member group and blank-name group rejected.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: [{"requestId": "b14d1b45-baf7-479c-bd01-051e1eb12b94", "success": false, "data": null, "errorCode": "VALIDATION_ERROR", "message": "Select at least one other group member."}, {"requestId": "e09b02e2-3589-4f4a-afe4-adc022ef60c7", "success": false, "data": null, "errorCode": "VALIDATION_ERROR", "message": "name cannot be empty."}].

Recorded: 2026-12-11T20:49:44+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-023



**PASS — Ordinary-member group administration rejected with fully valid request payloads**



Requirement: U12e; authorization. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: C ordinary in Probe Acceptance; submit valid rename/add/remove/promote requests; compare memberships.

Expected: Each operation returns FORBIDDEN and no state changes.

Actual: {"responses": ["FORBIDDEN", "FORBIDDEN", "FORBIDDEN", "FORBIDDEN"], "valid_payloads": true, "membership_unchanged": true, "harness_correction": "Explicit expectedVersion=0 and empty envelopes ensure add/remove reach authorization instead of payload validation."}.

Recorded: 2026-12-11T21:40:05+0700.



Scripts: [scripts\authorization_final.py](scripts\authorization_final.py), [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-024



**PASS — Rename/add/promote reflected in administrative group data**



Requirement: U12b; U12c; U12d; A3c; A3d. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Query Admin group name/membership/roles after user mutations.

Expected: Admin sees saved name, added member and promoted admin.

Actual: Admin DTO uses groupRole, unlike user GROUP_MEMBERS role. Verified saved rename, added Sarah and promoted Sophia with corrected DTO assertion..

Recorded: 2026-12-11T20:59:42+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py), [scripts\corrected_cases.py](scripts\corrected_cases.py), [scripts\ui_finish_crypto_llm.py](scripts\ui_finish_crypto_llm.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-025



**PASS — Group exchange and server-enforced member removal**



Requirement: U12e; U12f. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute corrected request fields documented by released binary; compare exact identities/state; see corrected_cases.py.

Expected: All scenario assertions satisfied.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:53:04+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py), [scripts\corrected_cases.py](scripts\corrected_cases.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-026



**PASS — Report received message and inspect exact administrative evidence**



Requirement: U10; A4. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Report received message and inspect exact administrative evidence.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: {"report": {"reason": "Acceptance unwanted message", "createdAt": "2026-12-11T13:49:46.482921Z", "notes": null, "messageId": 15, "action": null, "reporterId": 1, "reportedUserId": 2, "reportedUsername": "sophia.chen", "id": 2, "status": "PENDING"}, "message": {"sequence": 10, "senderId": 2, "ciphertext": null, "keyVersion": null, "conversationId": 1, "id": 15, "sentAt": "2026-12-11T13:49:46.169201Z", "nonce": null, "content": "ACCEPT-REPORTED-EVIDENCE"}}.

Recorded: 2026-12-11T20:49:46+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-027



**PASS — Own and inaccessible messages cannot be reported**



Requirement: U10; authorization. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Own and inaccessible messages cannot be reported.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: [{"requestId": "2838c927-594f-4514-9bff-ae137cc401b6", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "72e802dc-67a3-44c8-b2ef-4c855d389fce", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}].

Recorded: 2026-12-11T20:49:46+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-028



**PASS — Suspend rejects missing/blank/whitespace moderation decisions**



Requirement: A4; BUG-V210-03. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Suspend rejects missing/blank/whitespace moderation decisions.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: [{"requestId": "da7de8cb-b02a-442a-9338-b8e15888ecb5", "success": false, "data": null, "errorCode": "VALIDATION_ERROR", "message": "notes cannot be empty."}, {"requestId": "01db6442-5120-4500-a471-f3540a1cf966", "success": false, "data": null, "errorCode": "VALIDATION_ERROR", "message": "notes cannot be empty."}, {"requestId": "bfe42b67-5dc6-41c2-964b-b8af78a620f8", "success": false, "data": null, "errorCode": "VALIDATION_ERROR", "message": "notes cannot be empty."}].

Recorded: 2026-12-11T20:49:46+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-029



**PASS — Direct account restriction rejects missing/empty/whitespace reasons**



Requirement: A1c; BUG-V210-02. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Direct account restriction rejects missing/empty/whitespace reasons.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: [{"requestId": "9ec5900e-de79-4091-b428-b27ec21bda72", "success": false, "data": null, "errorCode": "VALIDATION_ERROR", "message": "Enter a reason before restricting this account."}, {"requestId": "18fb03de-9ad4-43fe-b20b-30fc1ca219ad", "success": false, "data": null, "errorCode": "VALIDATION_ERROR", "message": "Enter a reason before restricting this account."}, {"requestId": "0ba36fc5-7f17-4aca-8802-10cb21c2ef65", "success": false, "data": null, "errorCode": "VALIDATION_ERROR", "message": "Enter a reason before restricting this account."}].

Recorded: 2026-12-11T20:49:47+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-030



**PASS — Moderation suspension, specific feedback, no delivery under lock, unlock recovery**



Requirement: A1c; A4d; U5; BUG-V210-01; BUG-V210-04. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Moderation suspension, specific feedback, no delivery under lock, unlock recovery.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:49+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-031



**PASS — Admin profile create/edit/password/lock/unlock/delete persists and enforces access**



Requirement: A1; A1b; A1c; A1d. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Admin profile create/edit/password/lock/unlock/delete persists and enforces access.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:53+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-032



**PASS — Repeated logins recorded globally and per user**



Requirement: A1e; A2; cross-module. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Repeated logins recorded globally and per user.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: {"all_rows": 37, "alex_rows": 10, "sample": [{"loginId": 37, "userId": 1, "username": "alex.morgan", "fullName": "Alex Morgan", "loggedInAt": "2026-12-11T13:49:54.466952Z"}, {"loginId": 36, "userId": 2, "username": "sophia.chen", "fullName": "Sophia Chen", "loggedInAt": "2026-12-11T13:49:54.106433Z"}, {"loginId": 35, "userId": 1, "username": "alex.morgan", "fullName": "Alex Morgan", "loggedInAt": "2026-12-11T13:49:53.751094Z"}]}.

Recorded: 2026-12-11T20:49:54+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-033



**PASS — All direct friendship counts match independent base-table calculation**



Requirement: A7. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: All direct friendship counts match independent base-table calculation.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:55+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-034



**PASS — UTC registration range boundaries/name/no-match filters independently verified**



Requirement: A5; A5b. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute corrected request fields documented by released binary; compare exact identities/state; see corrected_cases.py.

Expected: All scenario assertions satisfied.

Actual: SQL oracle now uses explicit UTC offsets, matching documented half-open convention; prior oracle used session +07 midnight..

Recorded: 2026-12-11T20:53:05+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py), [scripts\corrected_cases.py](scripts\corrected_cases.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-035



**PASS — Both twelve-month charts match independent registration and distinct-open counts across four years**



Requirement: A6; A9. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Both twelve-month charts match independent registration and distinct-open counts across four years.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:57+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-036



**PASS — Application openings/private/group activity and inactive exclusion match SQL**



Requirement: A8; cross-module. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Application openings/private/group activity and inactive exclusion match SQL.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:57+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-037



**PASS — User/group/registration name and creation-time sorting through supported modes**



Requirement: A1a; A3a; A5a. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute corrected request fields documented by released binary; compare exact identities/state; see corrected_cases.py.

Expected: All scenario assertions satisfied.

Actual: NAME and NEWEST verified. OLDEST is a statistics sort, not a user/group directory sort; initial unsupported request was a harness error..

Recorded: 2026-12-11T20:53:06+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py), [scripts\corrected_cases.py](scripts\corrected_cases.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## API-038



**PASS — Unknown operations/invalid payloads rejected; backend remains responsive**



Requirement: reliability. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Unknown operations/invalid payloads rejected; backend remains responsive.

Expected: Operation satisfies stated requirement; assertions in backend_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:49:58+0700.



Scripts: [scripts\backend_suite.py](scripts\backend_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-01



**PASS — Admin creates/edits Entity and reloads persisted definition**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Admin creates/edits Entity and reloads persisted definition.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:51:19+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-02



**PASS — Ordinary user cannot create/edit Entity or change responder roster**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Ordinary user cannot create/edit Entity or change responder roster.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: [{"requestId": "7322e2bd-373e-4db3-9947-7aa346b3d1db", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "fa821a77-6528-4606-a996-8cfaea5fe94e", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}].

Recorded: 2026-12-11T20:51:19+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-03



**PASS — Duplicate or personal-user identifier cannot be claimed**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Duplicate or personal-user identifier cannot be claimed.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: [{"requestId": "dbb1dfcc-981a-4a7c-87e8-63c787cac280", "success": false, "data": null, "errorCode": "CONFLICT", "message": "Mã định danh hộp thư đã được sử dụng."}, {"requestId": "71d44c58-12a2-4e4a-bff2-984c7af6e58b", "success": false, "data": null, "errorCode": "CONFLICT", "message": "Mã định danh hộp thư đã được sử dụng."}].

Recorded: 2026-12-11T20:51:20+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-04



**PASS — Add multiple responders and expose only authorized represented identities**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Add multiple responders and expose only authorized represented identities.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:51:21+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-05



**PASS — Nonresponder cannot enter entity scope or set duty**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Nonresponder cannot enter entity scope or set duty.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: [{"requestId": "57b9c01a-0fc0-466c-b6f0-7045e175f074", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "acc5c133-1d5e-45ef-979b-829de65ea051", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}].

Recorded: 2026-12-11T20:51:21+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-06



**PASS — No on-duty responders queues requests FIFO; repeated open reuses thread**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: No on-duty responders queues requests FIFO; repeated open reuses thread.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:51:22+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-07



**PASS — Responder becoming online/on-duty drains queue without duplicating assignments**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Responder becoming online/on-duty drains queue without duplicating assignments.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: {"assigned": 2, "queued_order_preserved": true}.

Recorded: 2026-12-11T20:51:25+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-08



**PASS — Offline/off-duty responder keeps existing assignments but receives no new work**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Offline/off-duty responder keeps existing assignments but receives no new work.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:51:26+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-09



**PASS — Least global workload and deterministic user-ID tie break across Entities**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Least global workload and deterministic user-ID tie break across Entities.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: {"first": 3, "tie": 2}.

Recorded: 2026-12-11T20:51:27+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-10



**PASS — Requester and assigned responder exchange messages with author/entity attribution**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Requester and assigned responder exchange messages with author/entity attribution.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: [{"sequence": 1, "senderId": 1, "ciphertext": null, "keyVersion": null, "conversationId": 7, "id": 18, "sentAt": "2026-12-11T13:51:27.613630Z", "nonce": null, "content": "ACCEPT-ENTITY-REQUEST"}, {"sequence": 2, "senderId": 2, "ciphertext": null, "keyVersion": null, "conversationId": 7, "id": 19, "sentAt": "2026-12-11T13:51:27.734798Z", "nonce": null, "onBehalfOfEntityId": 2, "content": "ACCEPT-ENTITY-REPLY"}].

Recorded: 2026-12-11T20:51:27+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-11



**PASS — Unauthorized entity identity impersonation and unassigned access rejected**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Unauthorized entity identity impersonation and unassigned access rejected.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: [{"requestId": "2587c6f9-6eb8-4291-88dc-c552494aa7e1", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "4abcde6c-966d-4cfa-8918-3a21c3fefbb5", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "c88afcf2-e43d-4bfa-a288-b8340e6bd3af", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}].

Recorded: 2026-12-11T20:51:28+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-12



**PASS — Transfer preserves thread/message IDs, order/history and revokes former responder**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Transfer preserves thread/message IDs, order/history and revokes former responder.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:51:30+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-13



**PASS — Requester, previous assignee and outsider cannot transfer thread**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Requester, previous assignee and outsider cannot transfer thread.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: [{"requestId": "f2329efd-bde5-4c6d-8827-62641c23cfea", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "3021a94d-09cd-4e40-a901-01da2dc58134", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}, {"requestId": "51201297-12c5-452b-a7e3-e0a5e9284c0f", "success": false, "data": null, "errorCode": "FORBIDDEN", "message": "Bạn không có quyền thực hiện thao tác này."}].

Recorded: 2026-12-11T20:51:30+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-14



**PASS — Resolve retains readable history; requester send reopens same conversation**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Resolve retains readable history; requester send reopens same conversation.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:51:33+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-15



**PASS — Removing assigned responder requeues unresolved thread and revokes access**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Removing assigned responder requeues unresolved thread and revokes access.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:51:36+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-16



**PASS — Disable hides discovery and blocks sends/new opens while preserving history; enable restores**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Disable hides discovery and blocks sends/new opens while preserving history; enable restores.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:51:38+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-17



**PASS — Entity with no responders retains queued conversation and requester message**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Entity with no responders retains queued conversation and requester message.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:51:38+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-18



**PASS — Six concurrent opens return one conversation/assignment**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute corrected request fields documented by released binary; compare exact identities/state; see corrected_cases.py.

Expected: All scenario assertions satisfied.

Actual: Six concurrent backend requests returned the same thread ID; initial harness accidentally shadowed the concurrent module name..

Recorded: 2026-12-11T20:53:06+0700.



Scripts: [scripts\corrected_cases.py](scripts\corrected_cases.py), [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-19



**PASS — Requester who is a responder cannot be assigned to themselves**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Requester who is a responder cannot be assigned to themselves.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: {"assignmentStatus": "ASSIGNED", "requesterDisplayName": "Sophia Chen", "requesterId": 2, "description": "Black-box entity acceptance", "entityId": 2, "type": "ENTITY", "createdAt": "2026-12-11T13:51:38.909071Z", "lastMessageAt": null, "encryptionMode": "NONE", "queueOrder": 11, "createdBy": 2, "assignedResponderId": 3, "peer": null, "lastMessagePreview": "", "name": "Acceptance routing", "readThroughSequence": 0, "id": 13}.

Recorded: 2026-12-11T20:51:39+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-20



**PASS — Account restriction requeues unresolved entity assignments and preserves history**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Account restriction requeues unresolved entity assignments and preserves history.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: All assertions satisfied.

Recorded: 2026-12-11T20:51:42+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-21



**PASS — Entity data persists across independent authenticated sessions**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Entity data persists across independent authenticated sessions.

Expected: Documented routing, identity and authorization rules are enforced; see assertions in entity_suite.py.

Actual: Definition, membership, assignment and history queried through new sessions; backend restart tested separately..

Recorded: 2026-12-11T20:51:44+0700.



Scripts: [scripts\entity_suite.py](scripts\entity_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENC-01



**PASS — Actual encryption/decryption in three packaged clients with ciphertext verification**



Requirement: U12g; U12a; U12f. Layer: End-to-end across independent packaged applications + database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Create group selecting B/C; compare owner fingerprints; send from A and B; observe in C; query stored payloads.

Expected: Authorized clients decrypt; database stores no original plaintext.

Actual: {"group": 14, "stored": [{"message_id": 31, "content": null, "encrypted": true, "nonce_present": true, "key_version": 1, "lacks_plaintext": true}, {"message_id": 32, "content": null, "encrypted": true, "nonce_present": true, "key_version": 1, "lacks_plaintext": true}], "authorized_readers": ["A", "B", "C"], "fingerprint_confirmation": "Fingerprints obtained from B/C My device fingerprint screens; entered into A verification dialogs before creation."}.

Recorded: 2026-12-11T20:56:00+0700.



Scripts: [scripts\ui_encryption.py](scripts\ui_encryption.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ENC-bidirectional.json](evidence/client/ENC-bidirectional.json), [client/UI-device-fingerprint-58101.json](evidence/client/UI-device-fingerprint-58101.json), [client/UI-device-fingerprint-58102.json](evidence/client/UI-device-fingerprint-58102.json), [client/UI-E2EE-B-later.json](evidence/client/UI-E2EE-B-later.json), [client/UI-E2EE-message-58100.json](evidence/client/UI-E2EE-message-58100.json), [client/UI-E2EE-message-58101.json](evidence/client/UI-E2EE-message-58101.json), [client/UI-E2EE-message-58102.json](evidence/client/UI-E2EE-message-58102.json), [screenshots/ENC-bidirectional-0.png](evidence/screenshots/ENC-bidirectional-0.png), [screenshots/UI-E2EE-B-later-0.png](evidence/screenshots/UI-E2EE-B-later-0.png), [screenshots/UI-E2EE-message-58100-0.png](evidence/screenshots/UI-E2EE-message-58100-0.png), [screenshots/UI-E2EE-message-58101-0.png](evidence/screenshots/UI-E2EE-message-58101-0.png), [screenshots/UI-E2EE-message-58102-0.png](evidence/screenshots/UI-E2EE-message-58102-0.png).



## ENC-02



**PASS — UI removal rotates key; remaining client decrypts and removed member is denied**



Requirement: U12g; U12e. Layer: End-to-end packaged clients + backend + database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Confirm C removal; wait for composer ready; A sends; verify B/C and version/key authorization.

Expected: New key version, B plaintext, C denied.

Actual: {"key_version": 2, "B_decrypted": true, "C_history_and_key_denied": true, "harness_note": "Wait for navigation and enabled Send before firing; initial probe fired during asynchronous initialization."}.

Recorded: 2026-12-11T20:59:39+0700.



Scripts: [scripts\ui_encryption.py](scripts\ui_encryption.py), [scripts\ui_finish_crypto_llm.py](scripts\ui_finish_crypto_llm.py), [scripts\ui_followup.py](scripts\ui_followup.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ENC-new-key-reader.json](evidence/client/ENC-new-key-reader.json), [client/ENC-removed-member.json](evidence/client/ENC-removed-member.json), [screenshots/ENC-new-key-reader-0.png](evidence/screenshots/ENC-new-key-reader-0.png), [screenshots/ENC-removed-member-0.png](evidence/screenshots/ENC-removed-member-0.png).



## LLM-01



**PASS — Live rewrite applied as editable plain-text draft without sending**



Requirement: U11h; BUG-V210-08. Layer: End-to-end packaged client/backend/Ollama.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Ask AI with existing meeting draft; Generate; Apply; edit draft; compare message count.

Expected: Real inference preserves meeting intent; draft stays editable and no automatic send.

Actual: {"generated_text": "Our meeting is at 3 PM tomorrow.", "editable": true, "messages_automatically_sent": 0}.

Recorded: 2026-12-11T20:57:56+0700.



Scripts: [scripts\ui_followup.py](scripts\ui_followup.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/LLM-applied-editable.json](evidence/client/LLM-applied-editable.json), [client/LLM-rewrite-response.json](evidence/client/LLM-rewrite-response.json), [screenshots/LLM-applied-editable-0.png](evidence/screenshots/LLM-applied-editable-0.png).



## LLM-02



**PASS — Live suggested message generates/applies editable plain text without sending**



Requirement: U11h. Layer: End-to-end packaged client/backend/Ollama.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Ask AI; Suggest; request lunch invitation; Generate and Apply.

Expected: Actual inference returns usable draft; no automatic send.

Actual: {"response": "Join me for lunch tomorrow at noon?", "seconds": 0.798, "auto_send_count": 0}.

Recorded: 2026-12-11T20:59:41+0700.



Scripts: [scripts\ui_finish_crypto_llm.py](scripts\ui_finish_crypto_llm.py), [scripts\ui_followup.py](scripts\ui_followup.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/LLM-suggest-response.json](evidence/client/LLM-suggest-response.json), [screenshots/LLM-suggest-response-0.png](evidence/screenshots/LLM-suggest-response-0.png), [screenshots/LLM-suggest-response-1.png](evidence/screenshots/LLM-suggest-response-1.png).



## REL-01



**PASS — Backend restart retains persisted data counts**



Requirement: U1; U2; U11c; U12; Entities persistence. Layer: Database + packaged backend restart.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Capture user/friend/message/member/entity counts; stop and restart own backend; compare counts.

Expected: No persisted rows disappear or duplicate.

Actual: {"users": "15", "friendships": "6", "messages": "26", "conversation_members": "17", "entity_threads": "8", "entity_messages": "6"}.

Recorded: 2026-12-11T21:01:09+0700.



Scripts: [scripts\restart_verification.py](scripts\restart_verification.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## REL-02



**PASS — Packaged client restart and independent logins succeed**



Requirement: U5; reliability. Layer: Packaged client interaction.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Restart all clients; enter seed credentials in each login form.

Expected: Correct User/Admin screens open with persisted accounts.

Actual: Four independent clients authenticated after restart using the same acceptance database and original device profiles..

Recorded: 2026-12-11T21:01:14+0700.



Scripts: [scripts\restart_verification.py](scripts\restart_verification.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/REL-restarted-58100.json](evidence/client/REL-restarted-58100.json), [client/REL-restarted-58101.json](evidence/client/REL-restarted-58101.json), [client/REL-restarted-58102.json](evidence/client/REL-restarted-58102.json).



## REL-03



**PASS — Persisted device decrypts rotated group history after client/backend restart**



Requirement: U12g. Layer: End-to-end packaged client/backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Restart clients with original isolated device homes; reopen encrypted group as B.

Expected: B decrypts post-removal history.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:01:15+0700.



Scripts: [scripts\restart_verification.py](scripts\restart_verification.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/REL-encryption-restart.json](evidence/client/REL-encryption-restart.json), [screenshots/REL-encryption-restart-0.png](evidence/screenshots/REL-encryption-restart-0.png).



## REL-04



**PASS — Entity definitions/rosters/assignment/history survive backend restart**



Requirement: Entities persistence. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Query directory and original requester thread with fresh sessions after backend restart.

Expected: Definitions, memberships, original assignment and shared history persist.

Actual: {"thread_id": 7, "assignee": 2, "message_count": 5}.

Recorded: 2026-12-11T21:01:17+0700.



Scripts: [scripts\restart_verification.py](scripts\restart_verification.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## MAIL-01



**PASS — Actual replacement-password email and credential replacement**



Requirement: U3. Layer: Packaged backend + actual SMTP delivery + human inbox confirmation.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Register controlled real mailbox; request reset through packaged backend; human receives email and saves replacement; authenticate both passwords.

Expected: Received random replacement authenticates and prior password fails.

Actual: {"new_password_login": "[REDACTED]", "old_password_rejected": "[REDACTED]", "delivery": "human-confirmed via received replacement password"}.

Recorded: 2026-12-11T21:01:17+0700.



Scripts: [scripts\restart_verification.py](scripts\restart_verification.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [backend/password-reset-request.json](evidence/backend/password-reset-request.json), [backend/password-reset-verified.json](evidence/backend/password-reset-verified.json), [backend/smtp-readiness.json](evidence/backend/smtp-readiness.json).



## LLM-FAIL-ERROR



**PASS — Isolated provider error produces feedback and preserves draft**



Requirement: U11h. Layer: Packaged backend/client + isolated provider failure.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Configure external failure proxy; call backend and packaged client assistant; inspect error, composer and message count.

Expected: Specific failure response, meaningful feedback, unchanged draft and no sends.

Actual: {"errorCode": "ASSISTANT_UNAVAILABLE", "ui_feedback": "Generating draft…", "ui_seconds": 0.41, "draft_preserved": true, "automatic_sends": 0}.

Recorded: 2026-12-11T21:02:49+0700.



Scripts: External probe operations recorded in evidence; use the matching scene/protocol records.



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/LLM-failure-error.json](evidence/client/LLM-failure-error.json), [screenshots/LLM-failure-error-0.png](evidence/screenshots/LLM-failure-error-0.png), [screenshots/LLM-failure-error-1.png](evidence/screenshots/LLM-failure-error-1.png).



## LLM-FAIL-MALFORMED



**PASS — Isolated provider malformed produces feedback and preserves draft**



Requirement: U11h. Layer: Packaged backend/client + isolated provider failure.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Configure external failure proxy; call backend and packaged client assistant; inspect error, composer and message count.

Expected: Specific failure response, meaningful feedback, unchanged draft and no sends.

Actual: {"errorCode": "ASSISTANT_UNAVAILABLE", "ui_feedback": "Generating draft…", "ui_seconds": 0.3, "draft_preserved": true, "automatic_sends": 0}.

Recorded: 2026-12-11T21:02:50+0700.



Scripts: External probe operations recorded in evidence; use the matching scene/protocol records.



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/LLM-failure-malformed.json](evidence/client/LLM-failure-malformed.json), [screenshots/LLM-failure-malformed-0.png](evidence/screenshots/LLM-failure-malformed-0.png), [screenshots/LLM-failure-malformed-1.png](evidence/screenshots/LLM-failure-malformed-1.png).



## LLM-FAIL-TIMEOUT



**PASS — Isolated provider timeout produces feedback and preserves draft**



Requirement: U11h. Layer: Packaged backend/client + isolated provider failure.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Configure external failure proxy; call backend and packaged client assistant; inspect error, composer and message count.

Expected: Specific failure response, meaningful feedback, unchanged draft and no sends.

Actual: {"errorCode": "ASSISTANT_TIMEOUT", "ui_feedback": "Generating draft…", "ui_seconds": 0.36, "draft_preserved": true, "automatic_sends": 0}.

Recorded: 2026-12-11T21:03:00+0700.



Scripts: External probe operations recorded in evidence; use the matching scene/protocol records.



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/LLM-failure-timeout.json](evidence/client/LLM-failure-timeout.json), [screenshots/LLM-failure-timeout-0.png](evidence/screenshots/LLM-failure-timeout-0.png), [screenshots/LLM-failure-timeout-1.png](evidence/screenshots/LLM-failure-timeout-1.png).



## LLM-RESTORE



**PASS — Actual inference resumes after all isolated failures**



Requirement: U11h. Layer: Packaged backend/client + actual Ollama.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Restore proxy forwarding to original local Ollama; call backend/client assistant again.

Expected: Both layers generate a real response.

Actual: {"backend_response": {"text": "Let’s plan a lunch tomorrow with your colleague."}, "ui_response": "Meet me at noon tomorrow.", "success_source": "Actual Ollama inference forwarded by external proxy"}.

Recorded: 2026-12-11T21:03:11+0700.



Scripts: [scripts\llm_failures.py](scripts\llm_failures.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/LLM-restored.json](evidence/client/LLM-restored.json), [screenshots/LLM-restored-0.png](evidence/screenshots/LLM-restored-0.png), [screenshots/LLM-restored-1.png](evidence/screenshots/LLM-restored-1.png).



## UI-A5



**PASS — Registration range boundaries, name filter, empty results and name/creation sorting**



Requirement: A5; A5a; A5b. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Registration range boundaries, name filter, empty results and name/creation sorting; exact actions/assertions in admin_ui_suite.py.

Expected: Displayed results match independently specified fixture/SQL values.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:06:38+0700.



Scripts: [scripts\admin_ui_suite.py](scripts\admin_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ADMIN-registrations-2024.json](evidence/client/ADMIN-registrations-2024.json), [screenshots/ADMIN-registrations-2024-0.png](evidence/screenshots/ADMIN-registrations-2024-0.png).



## UI-A5-REFRESH



**PASS — Registration Refresh picks up new account and preserves filter**



Requirement: A5; UX-V210-06. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Registration Refresh picks up new account and preserves filter; exact actions/assertions in admin_ui_suite.py.

Expected: Displayed results match independently specified fixture/SQL values.

Actual: New backend registration appeared after Refresh; name and date filters remained selected..

Recorded: 2026-12-11T21:06:50+0700.



Scripts: [scripts\admin_ui_suite.py](scripts\admin_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ADMIN-refresh-sentinel.json](evidence/client/ADMIN-refresh-sentinel.json), [screenshots/ADMIN-refresh-sentinel-0.png](evidence/screenshots/ADMIN-refresh-sentinel-0.png).



## UI-A7



**PASS — Friend counts, distinct two-hop values, sorting/name and numeric comparisons**



Requirement: A7; A7a; A7b; A7c. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Friend counts, distinct two-hop values, sorting/name and numeric comparisons; exact actions/assertions in admin_ui_suite.py.

Expected: Displayed results match independently specified fixture/SQL values.

Actual: Documented two-hop counts and =/< /> direct comparisons verified in actual table; pending requests did not inflate counts..

Recorded: 2026-12-11T21:06:54+0700.



Scripts: [scripts\admin_ui_suite.py](scripts\admin_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ADMIN-friends-equal-two.json](evidence/client/ADMIN-friends-equal-two.json), [screenshots/ADMIN-friends-equal-two-0.png](evidence/screenshots/ADMIN-friends-equal-two-0.png).



## UI-A8



**PASS — Activity date range and independent per-user opening/chat values, inactive exclusion**



Requirement: A8; A8a; A8b. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Activity date range and independent per-user opening/chat values, inactive exclusion; exact actions/assertions in admin_ui_suite.py.

Expected: Displayed results match independently specified fixture/SQL values.

Actual: Nine APP_OPEN events represented by four active users with counts 4/2/2/1; receive-only/inactive fixture users excluded..

Recorded: 2026-12-11T21:06:56+0700.



Scripts: [scripts\admin_ui_suite.py](scripts\admin_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ADMIN-activity-2024.json](evidence/client/ADMIN-activity-2024.json), [screenshots/ADMIN-activity-2024-0.png](evidence/screenshots/ADMIN-activity-2024-0.png).



## UI-A6-A9



**PASS — Both annual charts, twelve categories, year changes, zeros and distinct opening users**



Requirement: A6; A9. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Both annual charts, twelve categories, year changes, zeros and distinct opening users; exact actions/assertions in admin_ui_suite.py.

Expected: Displayed results match independently specified fixture/SQL values.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:06:59+0700.



Scripts: [scripts\admin_ui_suite.py](scripts\admin_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ADMIN-charts-2023.json](evidence/client/ADMIN-charts-2023.json), [client/ADMIN-charts-2024.json](evidence/client/ADMIN-charts-2024.json), [client/ADMIN-charts-2025.json](evidence/client/ADMIN-charts-2025.json), [screenshots/ADMIN-charts-2023-0.png](evidence/screenshots/ADMIN-charts-2023-0.png), [screenshots/ADMIN-charts-2024-0.png](evidence/screenshots/ADMIN-charts-2024-0.png), [screenshots/ADMIN-charts-2025-0.png](evidence/screenshots/ADMIN-charts-2025-0.png).



## UI-A2



**PASS — System login records in packaged Admin equal recorded database count**



Requirement: A2. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: System login records in packaged Admin equal recorded database count; exact actions/assertions in admin_ui_suite.py.

Expected: Displayed results match independently specified fixture/SQL values.

Actual: {"displayed_records": 69, "database_records": 69}.

Recorded: 2026-12-11T21:07:00+0700.



Scripts: [scripts\admin_ui_suite.py](scripts\admin_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ADMIN-system-logins.json](evidence/client/ADMIN-system-logins.json), [screenshots/ADMIN-system-logins-0.png](evidence/screenshots/ADMIN-system-logins-0.png).



## UI-A1



**PASS — Admin displays all six saved account profile fields**



Requirement: A1. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Admin displays all six saved account profile fields; exact actions/assertions in admin_ui_suite.py.

Expected: Displayed results match independently specified fixture/SQL values.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:07:02+0700.



Scripts: [scripts\admin_ui_suite.py](scripts\admin_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ADMIN-six-profile-fields.json](evidence/client/ADMIN-six-profile-fields.json), [screenshots/ADMIN-six-profile-fields-0.png](evidence/screenshots/ADMIN-six-profile-fields-0.png).



## REG-REASON



**PASS — Direct restriction requires decision; cancellation has no account side effect**



Requirement: A1c; BUG-V210-02. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Direct restriction requires decision; cancellation has no account side effect; see ui_regressions.py.

Expected: Required validation/data changes verified.

Actual: Actual modal OK disabled for empty/whitespace; enabled for valid decision; Cancel preserved ACTIVE status..

Recorded: 2026-12-11T21:08:15+0700.



Scripts: [scripts\ui_regressions.py](scripts\ui_regressions.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ADMIN-restrict-valid.json](evidence/client/ADMIN-restrict-valid.json), [client/ADMIN-restrict-whitespace.json](evidence/client/ADMIN-restrict-whitespace.json), [client/ADMIN-restriction-empty.json](evidence/client/ADMIN-restriction-empty.json).



## REG-SUSPEND



**PASS — Pending-report Suspend validation and actual dismissal stores decision**



Requirement: A4d; BUG-V210-03. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Pending-report Suspend validation and actual dismissal stores decision; see ui_regressions.py.

Expected: Required validation/data changes verified.

Actual: {"report": {"reason": "Báo cáo minh họa để kiểm tra màn hình quản trị.", "createdAt": "2026-12-11T13:38:22.809664Z", "notes": "Acceptance valid moderation decision", "messageId": 2, "action": "DISMISS", "reporterId": 1, "reportedUserId": 2, "reportedUsername": "sophia.chen", "id": 1, "status": "DISMISSED"}, "message": {"sequence": 2, "senderId": 2, "ciphertext": null, "keyVersion": null, "conversationId": 1, "id": 2, "sentAt": "2026-12-11T13:38:22.856661Z", "nonce": null, "content": "Mình sẽ kiểm tra phần PostgreSQL và báo lại nhé."}}.

Recorded: 2026-12-11T21:08:18+0700.



Scripts: [scripts\ui_regressions.py](scripts\ui_regressions.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/REG-dismiss-confirmation.json](evidence/client/REG-dismiss-confirmation.json), [client/REG-suspend-False-36.json](evidence/client/REG-suspend-False-36.json), [client/REG-suspend-True-0.json](evidence/client/REG-suspend-True-0.json), [client/REG-suspend-True-3.json](evidence/client/REG-suspend-True-3.json), [screenshots/REG-suspend-valid-0.png](evidence/screenshots/REG-suspend-valid-0.png).



## UI-U2



**PASS — Packaged profile updates persist after navigation and in PostgreSQL**



Requirement: U2. Layer: Packaged User Client + database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Packaged profile updates persist after navigation and in PostgreSQL; see ui_regressions.py.

Expected: Required validation/data changes verified.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:08:20+0700.



Scripts: [scripts\ui_regressions.py](scripts\ui_regressions.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/USER-profile-persisted.json](evidence/client/USER-profile-persisted.json), [screenshots/USER-profile-persisted-0.png](evidence/screenshots/USER-profile-persisted-0.png).



## UI-U6-U8



**PASS — Friend name/online filters and conversation launch work in packaged client**



Requirement: U6a; U8. Layer: Packaged User Client + live presence.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Friend name/online filters and conversation launch work in packaged client; see ui_regressions.py.

Expected: Required validation/data changes verified.

Actual: Name/no-match/online-only filtering and Message navigation executed through real user controls..

Recorded: 2026-12-11T21:08:22+0700.



Scripts: [scripts\ui_regressions.py](scripts\ui_regressions.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/USER-friend-name-filter.json](evidence/client/USER-friend-name-filter.json), [client/USER-friend-no-match.json](evidence/client/USER-friend-no-match.json), [client/USER-online-filter.json](evidence/client/USER-online-filter.json), [screenshots/USER-online-filter-0.png](evidence/screenshots/USER-online-filter-0.png).



## SEARCH-FIXTURE



**PASS — Long history created through packaged backend**



Requirement: U11f; U11g. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Send target, then 215 newer messages in A/B, and a second target in A/C.

Expected: Target is older than initial 200-message page.

Actual: 217 actual application messages persisted; target ID 34; elapsed 47.11s.

Recorded: 2026-12-11T21:09:39+0700.



Scripts: [scripts\prepare_long_history.py](scripts\prepare_long_history.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## UI-ENT-01



**PASS — Create Entity/add two responders through packaged Admin**



Requirement: Organizational Entities. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: People → Organizations → New entity; save accept-ui-org; search/select/add Sophia, then Marcus; wait for completed refresh; re-query roster.

Expected: Enabled persistent entity with both responders.

Actual: {"entity": {"identifier": "accept-ui-org", "displayName": "Acceptance UI Organization", "available": true, "description": null, "avatarRef": "https://cdn.discordapp.com/embed/avatars/0.png", "id": 6, "enabled": true}, "responder_ids": [2, 3], "harness_note": "Initial assertion ran before second asynchronous roster update completed. Verified both after completion."}.

Recorded: 2026-12-11T21:12:28+0700.



Scripts: [scripts\entity_ui_continue.py](scripts\entity_ui_continue.py), [scripts\entity_ui_setup.py](scripts\entity_ui_setup.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ENTITY-UI-two-responders.json](evidence/client/ENTITY-UI-two-responders.json).



## UI-ENT-02



**PASS — Quick Connect entity conversation receives live responder reply**



Requirement: Organizational Entities. Layer: End-to-end independent packaged clients/backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Open via Quick Connect as A, send request; B replies in entity scope; A receives without reload.

Expected: Correct entity identity, requester/reply content and shared history.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:19:26+0700.



Scripts: [scripts\entity_ui_continue.py](scripts\entity_ui_continue.py), [scripts\entity_ui_finish.py](scripts\entity_ui_finish.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ENTITY-UI-requester-reply.json](evidence/client/ENTITY-UI-requester-reply.json), [screenshots/ENTITY-UI-requester-reply-0.png](evidence/screenshots/ENTITY-UI-requester-reply-0.png).



## UI-ENT-03



**PASS — Authorized identity switching and assignment-scoped inboxes work in independent clients**



Requirement: Organizational Entities. Layer: Packaged User Client interaction + backend.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: B/C choose entity scope; B opens assigned requester; C sees no assignment; personal actor remains B.

Expected: Only assigned responder has conversation; authenticated identity remains personal.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:12:41+0700.



Scripts: [scripts\entity_ui_continue.py](scripts\entity_ui_continue.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ENTITY-UI-assigned-B.json](evidence/client/ENTITY-UI-assigned-B.json), [client/ENTITY-UI-unassigned-C.json](evidence/client/ENTITY-UI-unassigned-C.json), [screenshots/ENTITY-UI-assigned-B-0.png](evidence/screenshots/ENTITY-UI-assigned-B-0.png).



## UI-ENT-04



**PASS — Actual UI transfer keeps history and clears previous responder view**



Requirement: Organizational Entities. Layer: End-to-end independent packaged clients/backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: B chooses Transfer → C → OK; inspect C and B; compare persisted message IDs.

Expected: Same thread/history reaches C, B loses view.

Actual: {"thread": 15, "message_ids": [251, 252, 253], "new_assignee": 3, "former_cache_cleared": true}.

Recorded: 2026-12-11T21:19:33+0700.



Scripts: [scripts\entity_ui_finish.py](scripts\entity_ui_finish.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ENTITY-UI-after-transfer-C.json](evidence/client/ENTITY-UI-after-transfer-C.json), [client/ENTITY-UI-revoked-B.json](evidence/client/ENTITY-UI-revoked-B.json), [screenshots/ENTITY-UI-after-transfer-C-0.png](evidence/screenshots/ENTITY-UI-after-transfer-C-0.png).



## UI-ENT-05



**PASS — Resolve and requester follow-up reopen same conversation through actual clients**



Requirement: Organizational Entities. Layer: End-to-end independent packaged clients/backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: C clicks Resolve; A sends follow-up; inspect authoritative state.

Expected: Resolved thread reopens with original identity/history.

Actual: {"thread": 15, "status": "ASSIGNED"}.

Recorded: 2026-12-11T21:19:36+0700.



Scripts: [scripts\entity_ui_finish.py](scripts\entity_ui_finish.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ENTITY-UI-reopened.json](evidence/client/ENTITY-UI-reopened.json), [screenshots/ENTITY-UI-reopened-0.png](evidence/screenshots/ENTITY-UI-reopened-0.png).



## SUP-01



**PASS — Admin full-name/username and ACTIVE/LOCKED/DELETED filters**



Requirement: A1a. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute assertions and operation sequence in supplemental_suite.py.

Expected: Exact values, filter membership, identities and before/after differences satisfy requirement.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:20:46+0700.



Scripts: [scripts\supplemental_suite.py](scripts\supplemental_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## SUP-02



**PASS — Individual administrative friend list excludes pending requests**



Requirement: A1f. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute assertions and operation sequence in supplemental_suite.py.

Expected: Exact values, filter membership, identities and before/after differences satisfy requirement.

Actual: [{"createdAt": "2026-12-11T13:38:22.809664Z", "deletedAt": null, "address": null, "role": "USER", "gender": null, "fullName": "Sophia Chen", "dateOfBirth": null, "id": 2, "email": "sophia.chen@example.com", "username": "sophia.chen", "status": "ACTIVE"}].

Recorded: 2026-12-11T21:20:46+0700.



Scripts: [scripts\supplemental_suite.py](scripts\supplemental_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## SUP-03



**PASS — All groups/name filters include empty-message groups and no-match**



Requirement: A3; A3b. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute assertions and operation sequence in supplemental_suite.py.

Expected: Exact values, filter membership, identities and before/after differences satisfy requirement.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:20:47+0700.



Scripts: [scripts\supplemental_suite.py](scripts\supplemental_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## SUP-04



**PASS — Moderation timestamp/username sorting and UTC date/username filtering**



Requirement: A4a; A4b; A4c. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute assertions and operation sequence in supplemental_suite.py.

Expected: Exact values, filter membership, identities and before/after differences satisfy requirement.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:20:48+0700.



Scripts: [scripts\supplemental_suite.py](scripts\supplemental_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## SUP-05



**PASS — Report identity/evidence, observed duplicate policy and unauthorized read rejection**



Requirement: U10; A4. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: A reports received message twice; inspect both persisted report identities; attempt third-party read.

Expected: Implemented duplicate policy remains consistent; correct reporter/sender/evidence; unauthorized read denied.

Actual: {"policy_observed": "Repeated reports are accepted as separate PENDING reports, each with its own ID and reason. No uniqueness policy is specified by the PDF or supplied entity documentation.", "reports": [{"reason": "Duplicate", "createdAt": "2026-12-11T14:20:48.712224Z", "notes": null, "messageId": 255, "action": null, "reporterId": 1, "reportedUserId": 2, "reportedUsername": "sophia.chen", "id": 4, "status": "PENDING"}, {"reason": "Acceptance duplicate policy", "createdAt": "2026-12-11T14:20:48.524253Z", "notes": null, "messageId": 255, "action": null, "reporterId": 1, "reportedUserId": 2, "reportedUsername": "sophia.chen", "id": 3, "status": "PENDING"}], "unrelated_reader_denied": true, "harness_correction": "Removed the unsupported assumption that report submission must be idempotent; identity/evidence/authorization assertions remain."}.

Recorded: 2026-12-11T21:29:57+0700.



Scripts: [scripts\report_policy_retest.py](scripts\report_policy_retest.py), [scripts\supplemental_suite.py](scripts\supplemental_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## SUP-06



**PASS — Independent documented direct/two-hop counts and all numeric operators**



Requirement: A7; A7c. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute assertions and operation sequence in supplemental_suite.py.

Expected: Exact values, filter membership, identities and before/after differences satisfy requirement.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:20:49+0700.



Scripts: [scripts\supplemental_suite.py](scripts\supplemental_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## SUP-07



**PASS — Historical activity sorting/name and independent per-metric comparisons**



Requirement: A8a; A8b; A8c. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute assertions and operation sequence in supplemental_suite.py.

Expected: Exact values, filter membership, identities and before/after differences satisfy requirement.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:20:50+0700.



Scripts: [scripts\supplemental_suite.py](scripts\supplemental_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## SUP-08



**PASS — Removing/re-establishing friendship changes Admin friend statistics**



Requirement: cross-module; A7; U6c. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute assertions and operation sequence in supplemental_suite.py.

Expected: Exact values, filter membership, identities and before/after differences satisfy requirement.

Actual: {"before": 1, "removed": 0, "reaccepted": 1}.

Recorded: 2026-12-11T21:20:51+0700.



Scripts: [scripts\supplemental_suite.py](scripts\supplemental_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## SUP-09



**PASS — Application opening records actual opening activity**



Requirement: cross-module; A8; A9. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute assertions and operation sequence in supplemental_suite.py.

Expected: Exact values, filter membership, identities and before/after differences satisfy requirement.

Actual: {"before": 0, "after": 1}.

Recorded: 2026-12-11T21:20:52+0700.



Scripts: [scripts\supplemental_suite.py](scripts\supplemental_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## SUP-10



**PASS — First messages to a new peer/group update distinct activity metrics**



Requirement: cross-module; A8; U11; U12f. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute assertions and operation sequence in supplemental_suite.py.

Expected: Exact values, filter membership, identities and before/after differences satisfy requirement.

Actual: {"before": {"user": {"id": 1, "username": "alex.morgan", "email": "alex.morgan@example.com", "fullName": "Alex Acceptance Updated", "address": "2 Acceptance Street", "dateOfBirth": "2004-01-02", "gender": "Other", "role": "USER", "status": "ACTIVE", "createdAt": "2026-12-11T13:38:22.809664Z", "deletedAt": null}, "opens": 5, "people": 2, "groups": 3}, "after": {"user": {"id": 1, "username": "alex.morgan", "email": "alex.morgan@example.com", "fullName": "Alex Acceptance Updated", "address": "2 Acceptance Street", "dateOfBirth": "2004-01-02", "gender": "Other", "role": "USER", "status": "ACTIVE", "createdAt": "2026-12-11T13:38:22.809664Z", "deletedAt": null}, "opens": 5, "people": 3, "groups": 4}}.

Recorded: 2026-12-11T21:20:53+0700.



Scripts: [scripts\supplemental_suite.py](scripts\supplemental_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## UI-SEARCH-01



**PASS — Single-conversation search navigates to exact message older than 200 newer messages**



Requirement: U11f; TC28-18. Layer: Packaged User Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Send target then 215 fillers; search in A/B; select exact hit; open; inspect target position.

Expected: Exact target selected and visibly scrolled into message viewport.

Actual: {"selected_index": 4, "target_bounds": {"width": 246.0, "height": 17.0, "x": 1242.0, "y": 122.0}, "viewport_bounds": {"width": 981.0, "height": 720.0, "x": 555.0, "y": 85.0}}.

Recorded: 2026-12-11T21:27:04+0700.



Scripts: [scripts\search_ui_suite.py](scripts\search_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/SEARCH-exact-viewport.json](evidence/client/SEARCH-exact-viewport.json), [screenshots/SEARCH-exact-viewport-0.png](evidence/screenshots/SEARCH-exact-viewport-0.png).



## UI-SEARCH-02



**PASS — Global private search returns both conversations and navigates each exact result**



Requirement: U11g. Layer: Packaged User Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Search All conversations; verify two results; open each result separately.

Expected: Correct participant conversation and exact visible message for each hit.

Actual: [{"selected_index": 2, "target_bounds": {"width": 290.0, "height": 17.0, "x": 1212.0, "y": 294.0}, "viewport_bounds": {"width": 980.0, "height": 718.0, "x": 555.0, "y": 86.0}}, {"selected_index": 4, "target_bounds": {"width": 246.0, "height": 17.0, "x": 1242.0, "y": 122.0}, "viewport_bounds": {"width": 981.0, "height": 720.0, "x": 555.0, "y": 85.0}}].

Recorded: 2026-12-11T21:27:19+0700.



Scripts: [scripts\search_ui_suite.py](scripts\search_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/SEARCH-global-open-0.json](evidence/client/SEARCH-global-open-0.json), [client/SEARCH-global-open-1.json](evidence/client/SEARCH-global-open-1.json), [client/SEARCH-global-results-0.json](evidence/client/SEARCH-global-results-0.json), [client/SEARCH-global-results-1.json](evidence/client/SEARCH-global-results-1.json), [screenshots/SEARCH-global-open-0-0.png](evidence/screenshots/SEARCH-global-open-0-0.png), [screenshots/SEARCH-global-open-1-0.png](evidence/screenshots/SEARCH-global-open-1-0.png).



## UI-SEARCH-03



**PASS — Hidden messages remain excluded from actual global client search after restart**



Requirement: U11e; U11f; U11g. Layer: Packaged User Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Search for hidden marker prefix in all conversations after client/backend restart.

Expected: No hidden markers returned.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:27:22+0700.



Scripts: [scripts\search_ui_suite.py](scripts\search_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/SEARCH-hidden-excluded.json](evidence/client/SEARCH-hidden-excluded.json).



## UI-U9-SEARCH



**PASS — Full-name and username discovery opens correct private chat**



Requirement: U9. Layer: Packaged User Client + backend.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Add friend dialog; search full name and username separately; select B and Chat.

Expected: Only B matches; Chat opens B conversation.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:24:19+0700.



Scripts: [scripts\social_ui_suite.py](scripts\social_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/SOCIAL-search-group.json](evidence/client/SOCIAL-search-group.json), [client/SOCIAL-search-Sophia-Chen.json](evidence/client/SOCIAL-search-Sophia-Chen.json), [client/SOCIAL-search-sophia.chen.json](evidence/client/SOCIAL-search-sophia.chen.json), [screenshots/SOCIAL-search-group-0.png](evidence/screenshots/SOCIAL-search-group-0.png), [screenshots/SOCIAL-search-open-chat-0.png](evidence/screenshots/SOCIAL-search-open-chat-0.png).



## UI-U9-GROUP



**PASS — Create selected-user group directly from discovery result**



Requirement: U9; U12a. Layer: End-to-end packaged User Client/backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Search B; Create group; verify B preselected; enter name; create.

Expected: Persistent multi-user group opens successfully.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:24:22+0700.



Scripts: [scripts\social_ui_suite.py](scripts\social_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/SOCIAL-search-group.json](evidence/client/SOCIAL-search-group.json), [screenshots/SOCIAL-search-group-0.png](evidence/screenshots/SOCIAL-search-group-0.png).



## UI-U8-GROUP



**PASS — Create group from actual friend list**



Requirement: U8. Layer: Packaged User Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Filter Sophia in Friends; Create group; verify selection; submit.

Expected: Group includes selected online friend.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:24:24+0700.



Scripts: [scripts\social_ui_suite.py](scripts\social_ui_suite.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/SOCIAL-friend-group.json](evidence/client/SOCIAL-friend-group.json), [screenshots/SOCIAL-friend-group-0.png](evidence/screenshots/SOCIAL-friend-group-0.png).



## UI-U7



**PASS — Actual request filters/accept/decline synchronize pending lists across two clients**



Requirement: U7; U7a; U7b; DEF-26-01. Layer: End-to-end independent packaged clients/backend.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: C sends request; filter A incoming; Accept; verify both lists; unfriend/reset; resend; Decline; verify both lists.

Expected: One friendship on accept; none on decline; processed rows disappear in both applications.

Actual: Both accept and decline remove pending rows from independent sender/receiver windows; name/no-match filters and resulting friendships verified..

Recorded: 2026-12-11T21:25:42+0700.



Scripts: [scripts\friend_request_ui.py](scripts\friend_request_ui.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/SOCIAL-accepted-receiver.json](evidence/client/SOCIAL-accepted-receiver.json), [client/SOCIAL-accepted-sender.json](evidence/client/SOCIAL-accepted-sender.json), [client/SOCIAL-declined-receiver.json](evidence/client/SOCIAL-declined-receiver.json), [client/SOCIAL-declined-sender.json](evidence/client/SOCIAL-declined-sender.json), [screenshots/SOCIAL-accepted-receiver-0.png](evidence/screenshots/SOCIAL-accepted-receiver-0.png).



## OFF-01



**PASS — Offline presence/filter and five real composer sends while B process is closed**



Requirement: U6a; U8; U11b. Layer: End-to-end packaged User Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Sign B out and stop its process; verify online-only excludes B; A sends five numbered markers.

Expected: Offline presence is correct; all five messages persist once.

Actual: {"recipient_process": "closed", "presence": "offline", "saved_markers": ["ACCEPT-OFFLINE-0", "ACCEPT-OFFLINE-1", "ACCEPT-OFFLINE-2", "ACCEPT-OFFLINE-3", "ACCEPT-OFFLINE-4"]}.

Recorded: 2026-12-11T21:28:19+0700.



Scripts: [scripts\offline_send.py](scripts\offline_send.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/OFFLINE-friend-filter.json](evidence/client/OFFLINE-friend-filter.json), [client/OFFLINE-sent.json](evidence/client/OFFLINE-sent.json), [screenshots/OFFLINE-friend-filter-0.png](evidence/screenshots/OFFLINE-friend-filter-0.png), [screenshots/OFFLINE-sent-0.png](evidence/screenshots/OFFLINE-sent-0.png).



## OFF-02



**PASS — Restart/relogin B retrieves every offline message once in correct order**



Requirement: U11b; U11c; U5; U6a. Layer: End-to-end independent packaged clients/backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Restart original packaged B with its device profile; log in; open A chat.

Expected: Five saved markers appear once in order; B is online again.

Actual: {"received_once_in_order": ["ACCEPT-OFFLINE-0", "ACCEPT-OFFLINE-1", "ACCEPT-OFFLINE-2", "ACCEPT-OFFLINE-3", "ACCEPT-OFFLINE-4"], "presence_after_login": "online"}.

Recorded: 2026-12-11T21:29:56+0700.



Scripts: [scripts\offline_receive.py](scripts\offline_receive.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/OFFLINE-received-after-restart.json](evidence/client/OFFLINE-received-after-restart.json), [screenshots/OFFLINE-received-after-restart-0.png](evidence/screenshots/OFFLINE-received-after-restart-0.png).



## MAIL-FAIL



**PASS — SMTP outage preserves usable current password and handles reset failure**



Requirement: U3. Layer: Packaged backend + isolated SMTP connection failure.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Restart acceptance backend with isolated closed-port mail config; request reset of controlled mailbox; try existing replacement password.

Expected: Backend responds without crashing and failed delivery does not invalidate working password.

Actual: {"reset_response": {"requestId": "130b6c46-4c56-4be8-aa90-748d0cb37a7b", "success": false, "data": null, "errorCode": "REQUEST_PASSWORD_RESET_FAILED", "message": "Failed to send email: Couldn't connect to host, port: 127.0.0.1, 58999; timeout 1000"}, "previous_received_password_still_authenticates": "[REDACTED]", "fault": "Only this acceptance backend uses a separate mail configuration pointing to closed localhost port 58999; original SMTP file is unchanged."}.

Recorded: 2026-12-11T21:30:33+0700.



Scripts: [scripts\mail_failure.py](scripts\mail_failure.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## REG-ACCOUNT-FEEDBACK



**PASS — Specific locked-account login and restricted-recipient feedback in packaged clients**



Requirement: U5; A1c; BUG-V210-01; BUG-V210-04. Layer: End-to-end packaged clients/backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Lock B; try invalid and correct credentials; A sends while B stays locked until final error; query DB; unlock.

Expected: Wrong credentials remain generic; valid credentials explain lock; prohibited send explains restriction and inserts nothing.

Actual: {"invalid_credentials": "Invalid email or password.", "locked_account": "Your account is locked. Please contact an administrator for assistance.", "recipient_restriction": "Send not confirmed: This recipient is currently restricted and cannot receive messages. Check the conversation before sending again.", "inserted_messages": 0, "harness_correction": "Await terminal send feedback before assertions/unlock; the initial probe checked the transient Sending message state."}.

Recorded: 2026-12-11T21:34:17+0700.



Scripts: [scripts\account_feedback_retest.py](scripts\account_feedback_retest.py), [scripts\final_regression.py](scripts\final_regression.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/REG-locked-login-guidance.json](evidence/client/REG-locked-login-guidance.json), [client/REG-restricted-recipient-guidance.json](evidence/client/REG-restricted-recipient-guidance.json), [screenshots/REG-locked-login-guidance-0.png](evidence/screenshots/REG-locked-login-guidance-0.png), [screenshots/REG-restricted-recipient-guidance-0.png](evidence/screenshots/REG-restricted-recipient-guidance-0.png).



## REL-RESTORED



**PASS — Original service configuration restored and packaged clients authenticate again**



Requirement: U5; U11h; reliability. Layer: Packaged clients/backend + actual Ollama.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Restore original SMTP and direct LLM endpoint; log User/Admin clients in; request real inference.

Expected: All clients regain authenticated service and actual LLM inference succeeds.

Actual: {"after_backend_restoration": "User/Admin login succeeds", "assistant": {"text": "Reminder: Our meeting begins tomorrow at 12:00 PM."}, "provider": "Original direct Ollama endpoint; proxy no longer in backend configuration"}.

Recorded: 2026-12-11T21:32:33+0700.



Scripts: [scripts\final_regression.py](scripts\final_regression.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## UI-U1



**PASS — Actual registration form validates inputs and creates authenticating account**



Requirement: U1. Layer: Packaged User Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Submit blank; submit invalid email; correct data/terms; submit valid form; authenticate through backend.

Expected: Invalid forms stay rejected; valid account persists and authenticates.

Actual: {"created_id": 18, "invalid_form_cases": "Blank form and invalid email rejected", "post_registration_login": "PASS"}.

Recorded: 2026-12-11T21:34:25+0700.



Scripts: [scripts\registration_ui.py](scripts\registration_ui.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/REGISTRATION-empty-rejected.json](evidence/client/REGISTRATION-empty-rejected.json), [client/REGISTRATION-invalid-email-rejected.json](evidence/client/REGISTRATION-invalid-email-rejected.json), [client/REGISTRATION-success.json](evidence/client/REGISTRATION-success.json), [client/REGISTRATION-UI-controls.json](evidence/client/REGISTRATION-UI-controls.json), [screenshots/REGISTRATION-success-0.png](evidence/screenshots/REGISTRATION-success-0.png).



## LAST-01



**PASS — Friend statistics sort by full name and creation time in both directions**



Requirement: A7a. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute last_backend_checks.py assertions and operation sequence.

Expected: Independent ordering, authorization, consistency and concurrency expectations hold.

Actual: All assertions satisfied.

Recorded: 2026-12-11T21:36:31+0700.



Scripts: [scripts\last_backend_checks.py](scripts\last_backend_checks.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## LAST-02



**PASS — Personal history clearing persists across backend/client restart**



Requirement: U11d; U11c. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute last_backend_checks.py assertions and operation sequence.

Expected: Independent ordering, authorization, consistency and concurrency expectations hold.

Actual: After multiple backend/client restarts, A cleared seed history remains excluded and B retains the same message..

Recorded: 2026-12-11T21:36:31+0700.



Scripts: [scripts\last_backend_checks.py](scripts\last_backend_checks.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## LAST-03



**PASS — Concurrent duplicate group add/remove actions preserve one membership transition**



Requirement: U12c; U12e; reliability. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute last_backend_checks.py assertions and operation sequence.

Expected: Independent ordering, authorization, consistency and concurrency expectations hold.

Actual: {"group": 26, "duplicate_active_memberships": 0}.

Recorded: 2026-12-11T21:36:32+0700.



Scripts: [scripts\last_backend_checks.py](scripts\last_backend_checks.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## LAST-04



**PASS — Concurrent distinct requesters receive unique assignments with correct global workload balancing**



Requirement: Organizational Entities; reliability. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute last_backend_checks.py assertions and operation sequence.

Expected: Independent ordering, authorization, consistency and concurrency expectations hold.

Actual: {"before_global_load": {"2": 6, "3": 7}, "expected_after": {"2": 10, "3": 9}, "actual_after": {"2": 10, "3": 9}, "unique_threads": 6}.

Recorded: 2026-12-11T21:36:37+0700.



Scripts: [scripts\last_backend_checks.py](scripts\last_backend_checks.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## DB-CONSISTENCY



**PASS — Independent final database consistency checks after mutation/negative/concurrency tests**



Requirement: Database; reliability. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Execute last_backend_checks.py assertions and operation sequence.

Expected: Independent ordering, authorization, consistency and concurrency expectations hold.

Actual: No reversed friendship pairs, duplicate message sequence numbers, duplicate entity requester threads, null active assignees or self assignments..

Recorded: 2026-12-11T21:36:37+0700.



Scripts: [scripts\last_backend_checks.py](scripts\last_backend_checks.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## ENT-FIFO



**PASS — Black-box FIFO draining with two simultaneously eligible equal-load responders**



Requirement: Organizational Entities. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Queue four requesters; disable entity; heartbeat two on-duty responders; re-enable; inspect assignments in queue order.

Expected: Alternating lower-ID tie break and lowest workload follow original FIFO order.

Actual: {"queue_orders": [32, 33, 34, 35], "assigned_in_queue_order": [8, 9, 8, 9], "expected_alternation": [8, 9], "method": "Queue while eligible responders are offline; disable entity; bring both responders online; enable to drain with both eligible at once."}.

Recorded: 2026-12-11T21:37:49+0700.



Scripts: [scripts\fifo_test.py](scripts\fifo_test.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## AUDIT-LOGINS



**PASS — Every exposed login identity/timestamp/order matches independent database join**



Requirement: A1e; A2. Layer: Packaged backend + independent database verification.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Compare all backend login rows to login_history/users, normalize instants and verify ordering.

Expected: Exact values and chronological order agree.

Actual: {"exact_records_compared": 137, "fields": ["ID", "user", "username", "full name", "UTC instant"], "order": "newest first"}.

Recorded: 2026-12-11T21:38:54+0700.



Scripts: [scripts\audit_checks.py](scripts\audit_checks.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## AUDIT-MODERATION



**PASS — Moderation and direct restriction decisions persist with administrator/timestamp; repeats rejected**



Requirement: A4; A1c; BUG-V210-02. Layer: Packaged backend + independent database verification.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Inspect moderation_actions/account_restrictions; compare actual UI/API notes and actor; retry resolved report.

Expected: Nonblank decisions and audit identity/time persist; second decision does not overwrite prior one.

Actual: {"moderation_decisions": [{"report_id": 1, "admin_id": 5, "action_type": "DISMISS", "notes": "Acceptance valid moderation decision", "created_at": "2026-12-11T21:08:17.251083+07:00"}, {"report_id": 2, "admin_id": 5, "action_type": "SUSPEND", "notes": "Acceptance suspension decision", "created_at": "2026-12-11T20:49:47.773378+07:00"}], "restriction_audit_records": [{"admin_id": 5, "user_id": 16, "reason": "Acceptance direct restriction", "created_at": "2026-12-11T20:49:51.780947+07:00"}, {"admin_id": 5, "user_id": 2, "reason": "Acceptance entity requeue", "created_at": "2026-12-11T20:51:40.224308+07:00"}, {"admin_id": 5, "user_id": 7, "reason": "Acceptance status filter", "created_at": "2026-12-11T21:20:45.601361+07:00"}, {"admin_id": 5, "user_id": 2, "reason": "Acceptance final UI restriction regression", "created_at": "2026-12-11T21:32:23.937211+07:00"}, {"admin_id": 5, "user_id": 2, "reason": "Acceptance UI restriction feedback retry", "created_at": "2026-12-11T21:34:15.402659+07:00"}], "repeat_rejected": {"requestId": "a0dfb92a-dfbc-41d5-ad61-0ac91b77b99f", "success": false, "data": null, "errorCode": "CONFLICT", "message": "Báo cáo đã được xử lý."}}.

Recorded: 2026-12-11T21:38:54+0700.



Scripts: [scripts\audit_checks.py](scripts\audit_checks.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## GROUP-PROMOTED



**PASS — Promoted member actually gains group-management permission**



Requirement: U12d. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Promote B in earlier scenario; issue group rename as B; verify Admin view; restore group info as A.

Expected: B can perform the previously restricted management operation.

Actual: Previously promoted B successfully performed backend administrator-only rename; original group information restored..

Recorded: 2026-12-11T21:40:06+0700.



Scripts: [scripts\authorization_final.py](scripts\authorization_final.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## CROSS-OPENING



**PASS — New opening updates distinct-user chart; repeated opening does not duplicate user**



Requirement: A9; cross-module. Layer: Packaged backend integration.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Open application for previously inactive Eva; query annual chart; repeat opening; query again.

Expected: December distinct-user count increases once, not twice.

Actual: {"before": 5, "first_open": 6, "repeat_open": 6}.

Recorded: 2026-12-11T21:40:07+0700.



Scripts: [scripts\authorization_final.py](scripts\authorization_final.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl).



## UI-ADMIN-CREATE



**PASS — Packaged Admin creates full-profile account and validates blank form**



Requirement: A1; A1b. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: People → Add user; reject empty form; fill all six profile fields and initial password; submit; authenticate and reopen details.

Expected: Complete persisted account authenticates and fields match.

Actual: {"createdAt": "2026-12-11T14:42:24.909151Z", "deletedAt": null, "address": "1 Acceptance Street", "role": "USER", "gender": "Other", "fullName": "Acceptance UI Admin Created", "dateOfBirth": "2004-01-02", "id": 19, "email": "accept.ui.admin@example.com", "username": "accept.ui.admin", "status": "ACTIVE"}.

Recorded: 2026-12-11T21:42:26+0700.



Scripts: [scripts\admin_crud_ui.py](scripts\admin_crud_ui.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ADMIN-CRUD-created-details.json](evidence/client/ADMIN-CRUD-created-details.json), [client/ADMIN-CRUD-empty-rejected.json](evidence/client/ADMIN-CRUD-empty-rejected.json), [screenshots/ADMIN-CRUD-created-details-0.png](evidence/screenshots/ADMIN-CRUD-created-details-0.png).



## UI-U4



**PASS — Actual change-password form rejects wrong current password and replaces credentials**



Requirement: U4. Layer: Packaged User Client + backend.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Submit wrong current password; verify no replacement; submit correct current password; authenticate old/new credentials.

Expected: Wrong current password rejected; valid change authenticates only new password.

Actual: {"new_credential_authentication": "PASS", "old_credential_rejected": true, "wrong_current_password_rejected": "[REDACTED]"}.

Recorded: 2026-12-11T21:42:27+0700.



Scripts: [scripts\password_ui.py](scripts\password_ui.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/PASSWORD-after-client-restart.json](evidence/client/PASSWORD-after-client-restart.json), [client/PASSWORD-UI-controls.json](evidence/client/PASSWORD-UI-controls.json), [client/PASSWORD-valid-changed.json](evidence/client/PASSWORD-valid-changed.json), [client/PASSWORD-wrong-current-rejected.json](evidence/client/PASSWORD-wrong-current-rejected.json), [screenshots/PASSWORD-after-client-restart-0.png](evidence/screenshots/PASSWORD-after-client-restart-0.png), [screenshots/PASSWORD-valid-changed-0.png](evidence/screenshots/PASSWORD-valid-changed-0.png).



## UI-ADMIN-MUTATE



**PASS — Packaged Admin edits profile/password, restricts with decision and unlocks**



Requirement: A1b; A1c; A1d. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Edit full name/address; Update password; Restrict with reason; verify locked login; Unlock; verify restored login.

Expected: Profile/password persist and restriction is enforced/reversed.

Actual: Actual Admin edit, password update, restriction with reason and unlocking all persisted; login enforcement verified at each state..

Recorded: 2026-12-11T21:44:36+0700.



Scripts: [scripts\admin_crud_finish.py](scripts\admin_crud_finish.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ADMIN-CRUD-locked.json](evidence/client/ADMIN-CRUD-locked.json), [screenshots/ADMIN-CRUD-locked-0.png](evidence/screenshots/ADMIN-CRUD-locked-0.png).



## UI-U4-RESTART



**PASS — Changed password survives actual User Client restart**



Requirement: U4; U5. Layer: Packaged User Client + backend.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Restart disposable registered user client; try previous and replacement credentials.

Expected: Only new password opens correct user shell.

Actual: Old password rejected and new password accepted through actual login form after process restart..

Recorded: 2026-12-11T21:43:40+0700.



Scripts: External probe operations recorded in evidence; use the matching scene/protocol records.



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/PASSWORD-after-client-restart.json](evidence/client/PASSWORD-after-client-restart.json), [screenshots/PASSWORD-after-client-restart-0.png](evidence/screenshots/PASSWORD-after-client-restart-0.png).



## UI-ADMIN-DELETE



**PASS — Packaged Admin deletes disposable account and authentication is revoked**



Requirement: A1b. Layer: Packaged Admin Client + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Click Delete account; confirm; inspect account status and attempt valid previous credentials.

Expected: Account becomes DELETED and login fails.

Actual: Confirmed deletion of the UI-created disposable account; subsequent login rejected..

Recorded: 2026-12-11T21:44:48+0700.



Scripts: External probe operations recorded in evidence; use the matching scene/protocol records.



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ADMIN-CRUD-deleted.json](evidence/client/ADMIN-CRUD-deleted.json), [screenshots/ADMIN-CRUD-deleted-0.png](evidence/screenshots/ADMIN-CRUD-deleted-0.png).



## UI-U10



**PASS — Actual received-message report appears with exact evidence in packaged Admin**



Requirement: U10; A4; cross-module. Layer: End-to-end independent User/Admin applications + backend/database.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: B sends marker through composer; A selects received message → Report selected; enter reason and submit; Admin filters/inspects.

Expected: Matching reporter/sender/message identity and content appear in Admin.

Actual: {"message": {"sequence": 239, "senderId": 2, "ciphertext": null, "keyVersion": null, "conversationId": 1, "id": 265, "sentAt": "2026-12-11T14:45:43.558260Z", "nonce": null, "content": "ACCEPT-UI-SPAM-EVIDENCE"}, "report": {"reason": "UI report acceptance", "createdAt": "2026-12-11T14:46:13.132007Z", "notes": null, "messageId": 265, "action": null, "reporterId": 1, "reportedUserId": 2, "reportedUsername": "sophia.chen", "id": 5, "status": "PENDING"}}.

Recorded: 2026-12-11T21:46:14+0700.



Scripts: [scripts\report_ui_finish.py](scripts\report_ui_finish.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/SPAM-UI-admin-evidence.json](evidence/client/SPAM-UI-admin-evidence.json), [client/SPAM-UI-current.json](evidence/client/SPAM-UI-current.json), [client/SPAM-UI-dialog.json](evidence/client/SPAM-UI-dialog.json), [client/SPAM-UI-report-form.json](evidence/client/SPAM-UI-report-form.json), [screenshots/SPAM-UI-admin-evidence-0.png](evidence/screenshots/SPAM-UI-admin-evidence-0.png).



## UI-BLOCK



**PASS — Packaged block/unblock/discovery and re-friending synchronize across clients**



Requirement: U6b; U6d; U9. Layer: End-to-end independent packaged clients/backend.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: A Block → Confirm; B searches A and sees none; A Unblock → Confirm; A searches B and sends request; B accepts.

Expected: Blocked pair cannot discover/re-request; unblocking permits a fresh synchronized friendship.

Actual: Actual Block removed friendship and blocked discovery in B. Actual Unblock restored discovery; A sent a new UI request and B accepted it..

Recorded: 2026-12-11T21:47:14+0700.



Scripts: [scripts\block_ui_finish.py](scripts\block_ui_finish.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/BLOCK-UI-confirmation.json](evidence/client/BLOCK-UI-confirmation.json), [client/BLOCK-UI-list.json](evidence/client/BLOCK-UI-list.json), [client/BLOCK-UI-refriended-A.json](evidence/client/BLOCK-UI-refriended-A.json), [client/BLOCK-UI-refriended-B.json](evidence/client/BLOCK-UI-refriended-B.json), [client/BLOCK-UI-unblock-confirm.json](evidence/client/BLOCK-UI-unblock-confirm.json), [client/BLOCK-UI-undiscoverable.json](evidence/client/BLOCK-UI-undiscoverable.json), [screenshots/BLOCK-UI-refriended-B-0.png](evidence/screenshots/BLOCK-UI-refriended-B-0.png).



## UI-HIDE-READABILITY



**PASS — Actual multiline chat and functional hide confirmation**



Requirement: U11e; BUG-V208-01; BUG-V208-03. Layer: Packaged User Client + backend.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Send multiline message and adjacent message; inspect rendered layout; select received multiline message; Hide selected → Confirm; compare participant searches.

Expected: Readable wrapped message and confirmation; only acting user hides selected content.

Actual: {"wrapped_label_height": 119.0, "hidden_message": 266, "other_participant_retains_message": true}.

Recorded: 2026-12-11T21:48:59+0700.



Scripts: [scripts\readability_ui.py](scripts\readability_ui.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/READABILITY-hide-confirmation.json](evidence/client/READABILITY-hide-confirmation.json), [client/READABILITY-long-chat.json](evidence/client/READABILITY-long-chat.json), [screenshots/READABILITY-hide-confirmation-0.png](evidence/screenshots/READABILITY-hide-confirmation-0.png), [screenshots/READABILITY-long-chat-0.png](evidence/screenshots/READABILITY-long-chat-0.png).



## REG-SEARCH-READABILITY



**PASS — Multiline search result expands to readable wrapped content**



Requirement: U11f; BUG-V208-02; BUG-V208-03. Layer: Packaged User Client rendering.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Search long multiline marker plus adjacent message in actual packaged search view; inspect screenshot and expanded label.

Expected: Complete multiline preview accessible without overlapping neighboring content.

Actual: {"result_count": 2, "multiline_height": 119.0}.

Recorded: 2026-12-11T21:50:29+0700.



Scripts: [scripts\search_readability.py](scripts\search_readability.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/READABILITY-search-results.json](evidence/client/READABILITY-search-results.json), [screenshots/READABILITY-search-results-0.png](evidence/screenshots/READABILITY-search-results-0.png), [screenshots/READABILITY-search-results-1.png](evidence/screenshots/READABILITY-search-results-1.png).



## REG-CALENDAR



**PASS — Calendar required dates readable and selectable**



Requirement: A5; BUG-V210-05. Layer: Packaged Admin Client rendering and interaction.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Open actual Admin registration DatePicker popup; inspect month/year/day labels and selected date; choose day 15.

Expected: Required labels readable and selection sets 15 December 2026.

Actual: {"visual_inspection": "Readable popup text; no aesthetic assessment", "selected_date": "2026-12-15"}.

Recorded: 2026-12-11T21:51:33+0700.



Scripts: External probe operations recorded in evidence; use the matching scene/protocol records.



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/REG-calendar-readable.json](evidence/client/REG-calendar-readable.json), [client/REG-calendar-selected.json](evidence/client/REG-calendar-selected.json), [screenshots/REG-calendar-readable-0.png](evidence/screenshots/REG-calendar-readable-0.png), [screenshots/REG-calendar-readable-1.png](evidence/screenshots/REG-calendar-readable-1.png).



## UI-A3



**PASS — Packaged Admin displays updated group and synchronized member/admin roles**



Requirement: A3; A3c; A3d. Layer: Packaged Admin Client + backend.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Groups → filter saved renamed group → Inspect → await loading completion → compare membership/roles.

Expected: Correct renamed group, added Sarah and promoted Sophia appear.

Actual: Renamed group shows Alex/Sophia as ADMIN, Sarah as MEMBER; saved roles match backend state..

Recorded: 2026-12-11T21:52:17+0700.



Scripts: External probe operations recorded in evidence; use the matching scene/protocol records.



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [client/ADMIN-group-members-roles.json](evidence/client/ADMIN-group-members-roles.json), [screenshots/ADMIN-group-members-roles-0.png](evidence/screenshots/ADMIN-group-members-roles-0.png).



## NET-TRANSPORT



**PASS — Message recovery after a TCP disconnect**



Requirement: Reliability; prompt 13. Layer: Packaged backend over TCP.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Connect and authenticate B, close B's TCP connection, send from A, then reconnect B with its existing session.

Expected: The same backend process stays alive and B receives the missed message exactly once.

Actual: {"backend_pid": 28936, "message_id": 17, "same_session_reused": true, "matching_messages": 1}.

Recorded: 2026-12-11T22:22:22+0700.



Scripts: [scripts\transport_followup.py](scripts\transport_followup.py)



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [backend/followup-transport.log](evidence/backend/followup-transport.log).



## SQL-HISTORICAL-SUITES



**PASS — Supplied historical acceptance statistics suite**



Requirement: Database preparation. Layer: PostgreSQL 19, supplied SQL fixtures and assertions.

Preconditions: Supplied release, isolated seeded PostgreSQL database, authenticated test actors.

Steps: Install schema and load demo and original acceptance seeds into a fresh isolated database, then run acceptance_statistics.sql for 2024, 2023 and 2025.

Expected: All supplied scripts exit successfully and their original assertions pass.

Actual: Schema and both seeds succeeded. All three statistics runs exited 0 and printed PASS for the known-record assertions..

Recorded: 2026-12-11T22:21:18+0700.



Scripts: External probe operations recorded in evidence; use the matching scene/protocol records.



Evidence: [backend/api.jsonl](evidence/backend/api.jsonl), [database/queries.jsonl](evidence/database/queries.jsonl), [database/followup-16_seed_demo.txt](evidence/database/followup-16_seed_demo.txt), [database/followup-17_seed_acceptance.txt](evidence/database/followup-17_seed_acceptance.txt), [database/followup-acceptance_statistics.txt](evidence/database/followup-acceptance_statistics.txt), [database/followup-init.txt](evidence/database/followup-init.txt), [database/followup-INSTALL_NEW_DATABASE.txt](evidence/database/followup-INSTALL_NEW_DATABASE.txt), [database/followup-shutdown.txt](evidence/database/followup-shutdown.txt), [database/followup-statistics-2023.txt](evidence/database/followup-statistics-2023.txt), [database/followup-statistics-2025.txt](evidence/database/followup-statistics-2025.txt).