# Organizational Entities frontend extension

## Launch and walkthrough

Set up the V2-19 schema and start the backend with the project instructions in the [root README](../../README.md) and [database guide](../../Database/scripts/README.md). Run the regular clients from the repository root in separate terminals.

```powershell
.\gradlew.bat :admin-client:run
.\gradlew.bat :user-client:run
```

Use an Admin account to open **People → Organizations** and add two active users as responders. Open two User Client sessions for the responders and one for the requester. Follow the same duty, Quick Connect, transfer and Resolve workflow below with the accounts in your database. Press **Refresh** in the admin editor to reload the directory and roster.

To preview the same screens using local demo accounts, start the development launcher.

```powershell
.\gradlew.bat :entity-demo:run
```

This development-only launcher opens the real admin client and three real user windows. Its buttons can open additional independent windows. Every window is labelled **Frontend demo — shared mock data**. Data exists only until the launcher exits; there is no database or inter-process communication.

1. In the **Admin** window, open **Users → Organizations**. Enter a name and unique identifier, optionally choose a local avatar and add a description, then **Save entity**.
2. Search/select **Mia Tran**, choose **Add responder**, then add **Noah Wilson**. The editor shows online state and per-entity duty. Select an entity to edit its profile, remove members or change its enabled checkbox and save.
3. In both responder windows, enable the entity's **On duty** checkbox in the sidebar. Choose the entity in the identity selector. The authenticated personal account remains unchanged.
4. In **Customer · Alex**, choose **+ New → Quick Connect to an organization**. Search for the entity and choose **Connect**. The existing composer **+** opens the same popup from any chat in personal scope.
5. Send a message. The first assignment chooses Mia when both responders have the same load. In Mia's entity inbox, open the conversation and reply through the existing composer.
6. Choose **Transfer**, select Noah and confirm. Mia loses access to the conversation immediately. Noah opens the same conversation with its complete shared message history and continues replying.
7. Alex sees replies attributed to the actual responder and the organizational account. Noah can **Resolve** the conversation. Alex can return to the same conversation from the chat list or Quick Connect. A new message from Alex reopens it with its original history and triggers assignment.

Fixture accounts use `DemoPass123!`: `relay.admin@example.com`, `alex.morgan@example.com`, `mia.tran@example.com`, `noah.wilson@example.com`. The launcher logs each window in through its own mock authentication service. These credentials have no meaning for production authentication.

## Architecture and behavior

`UserMain` and `AdminMain` use `RemoteEntityService` and the authenticated `ENTITY_*` requests. The User Client polls directory and inbox changes with its normal chat sync. Switching identity clears the previous message cache. Transfer removes the former responder's cached thread as soon as the server confirms it.

The demo owns one `MockDataStore`. Named context factories create separate authentication/session, identity scope and service instances over that store. Chat selection, drafts and navigation remain local to each window. Read/hidden-message state is still per personal account, as in Relay. Closing one window removes its listeners and presence registration; another window for that account stays online until its last session closes.

Organizational accounts reuse `UserAccount` profiles, with separate entity metadata and responder membership. They do not enter personal user directories or receive login credentials. Entity conversations extend `Conversation` and use `ChatService`/`InMemoryChatService`, the existing private-chat controller/FXML, conversation cells, message bubbles, message composer, search and history. `Message.senderId` remains the actual personal author; optional on-behalf-of metadata identifies the entity.

`EntityService` handles administration, discovery, duty, opening, transfer and resolution. The store owns one replaceable mock assignment policy (`MockEntityState`); controllers do not choose an assignee. Stable FIFO ordering selects an eligible active, online, on-duty responder with the lowest unresolved entity-conversation count across entities, breaking ties by user ID. There is no capacity limit. Consequently the first responder to come on duty can drain the queue before another comes on duty. Offline/off-duty responders keep existing work but receive no new assignments.

Transfers revalidate the target and update assignment and membership on the FX thread. They preserve the conversation ID and all message IDs and sequences. Removing a responder from the entity, locking their account, or deleting their account requeues unresolved assignments. Automatic assignment and transfers exclude the requester. The responder's chat list shows the requester and organization names. The requester's chat list shows the organization name. Disabling an entity removes it from discovery and blocks new sends, assignments and transfers while preserving history. Re-enabling resumes queued assignment. A resolved conversation stays readable. When the requester sends a new message, the conversation goes to the back of the queue with its history and gets a fresh assignment when someone is eligible.

The demo generates separate `/relay-demo/user` and `/relay-demo/admin` resource copies from the original client resource directories. Existing FXML loaders resolve these prefixes only when explicitly injected by the launcher. Account dialogs use the appropriate client stylesheet. There are no maintained duplicate layouts or themes.

Mock observable mutations run on the FX thread. The demo's account/profile adapter marshals calls from the existing account-task worker helpers back to FX. No real network, encryption, avatar upload, durable event log or server authorization is simulated.

## Backend integration

- Entity creation, profile/avatar update, enablement and unique identifier validation with admin authorization.
- Authorized responder membership, per-entity duty and authoritative presence/availability.
- Authorized entity discovery and represented-identity queries.
- Idempotent open-or-return conversation by requester and entity, including resolved conversations, with durable FIFO assignment.
- Scoped conversation listing, history/search/send, with authenticated personal author and on-behalf-of entity metadata.
- Atomic transfer and resolve with stale-assignment checks. A valid new message from the requester reopens a resolved conversation, clears the old assignment and queues the same conversation in the same transaction. Preserve conversation and message IDs and sequence numbers.
- Polling for membership, availability, assignment, profile changes, messages and resolution.

The server derives author identity from the authenticated session and validates the selected entity on each request. Organizational chat uses text messages. Message-specific spam reports for organizational chat require server support for organisational message IDs.

## Verification

The automated `DemoWorkflowTest` performs entity creation and responder selection through the admin editor, enables duty/switches identities through the user shells, connects through Quick Connect, sends through the existing chat controls, transfers through the selector, and continues using the same history. It also verifies separate client resource roots. `DemoPresenceTest` checks multiple windows of one user. Shared service tests cover assignment, authorization, scope invalidation, attribution, disabled entities, membership removal, identifier collisions and off-duty/failed-transfer behavior.

Run the full frontend verification:

```powershell
.\gradlew.bat :shared-client:build :user-client:build :admin-client:build :entity-demo:build --continue
```

Implementation verification uses the available local Gradle cache with `--offline`. All projects compile and assemble, the admin/demo builds pass, and new entity/service/FXML checks pass. The full run retains two failures observed before implementation:

- `RemoteChatServiceTest.encryptedGroupCreationAndMemberDataUseTheSharedCaches`: Windows `AccessDeniedException` opening `identity.lock` in a temporary device profile.
- `ChatWorkflowControllerTest.assistantUsesSelectedConversationAndRejectsBlankPrompt`: existing assertion that the assistant prompt contains a selected message.

These failures are outside the entity implementation. The complete suite is not claimed green. Individual results and the final review are recorded in the implementation plan's execution record.

The full run contained 218 tests: 210 passed, 2 failed and 6 were skipped. A subsequent focused command covering all admin checks, demo build/tests, entity workflow/UI tests, FXML smoke tests and user layout tests passed. Independent review findings concerning revoked search/report snapshots, report identity checks, discovery authorization, dialog modality and admin listener disposal were reproduced and fixed with regression tests.
