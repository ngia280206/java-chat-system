# Organizational Entities — proposed frontend design

Date: 2026-12-07  
Status: Approved by the user and implemented. See `Frontend/docs/ORGANIZATIONAL_ENTITIES.md` for usage, verification and integration requirements.

## Intent and agreed constraints

Extend Relay with virtual organizational accounts that multiple authorized personal users can represent. Demonstrate administration, discovery, assignment, replying, transfer and continued history using the existing JavaFX applications.

The user selected a shared, multi-window demo in one JVM. Its mock data is shared, but each window owns its authentication session, active identity, navigation, selection, drafts and UI state. The launcher is exclusively for frontend development and testing. Production launchers, default application contexts, remote services and existing personal/group behavior remain unchanged.

No database, disk persistence, inter-process synchronization, new transport or duplicate chat implementation is proposed. All demo state resets when the launcher exits. The behavioral defaults below are proposed implementation choices for review, rather than additional user requirements.

## Approaches considered

| Approach | Tradeoff | Decision |
| --- | --- | --- |
| Shared mock data, separate windows and service instances in one JVM | Small composition layer; observable updates reach every window without transport | Selected by the user |
| Separate demo processes with shared storage | Requires persistence and synchronization unrelated to the frontend extension | Rejected |
| Separate entity inbox, message models and chat controller stack | Duplicates Relay's chat behavior and maintenance | Rejected; extend existing components |

## Existing components to reuse

| Existing component | Proposed use |
| --- | --- |
| `UserAccount`, `Conversation`, `ConversationMember`, `Message` in `shared-client` | Account identity, conversation/history, per-person membership and read state, actual message author |
| `ChatService` and `InMemoryChatService` | Existing list, selection, send, history, unread and search operations; extend mock authorization and scope |
| `MockDataStore`, `MockFixtures`, in-memory auth/social/profile/admin services | Shared demo records and independent session-aware services |
| `UserApplicationContext`, `AdminApplicationContext` | Explicit demo factories accepting shared data; retain existing remote constructors |
| `UserShellController`, `user-shell.fxml` | Active identity selector and entity duty control within the existing shell |
| `ChatHomeController`, `ChatConversationController`, `ChatPrivateController` | Existing inbox and conversation workflow; entity conversations use the private-chat route |
| `chat-private.fxml`, `chat-group.fxml` | Repurpose the composer `+` for Quick Connect; add conditional entity header/actions to private chat |
| `ConversationCell`, `MessageBubble`, `MessageSearchController` | Existing conversation rows, text bubbles and scoped message search |
| `NewConversationDialogController`, `new-conversation.fxml` | Search/filter/selection pattern for a small Quick Connect popup |
| `UsersController`, `users.fxml`, `AdminAccountDialogs` | Admin navigation entry and existing editor/validation styling for entity management |
| `GroupDetailsController`, `AdminMemberCell`, `InviteMembersDialogController` | Membership list, directory selection and add/remove interaction patterns |
| Both navigators and `FxmlViewLoader` classes | Explicit controller injection, routes, dialogs and existing themes |
| `ValidationResult`, `ValidationError`, service task helpers | Validation and error presentation through current mechanisms |
| Existing FXML smoke, layout and workflow tests | Extend coverage of the same screens and service contracts |

Reuse the member-selection and editor patterns without treating an entity as an actual group. `AdminMemberCell` currently expects conversation membership, so reuse its presentation where practical without fabricating group records or roles. A small entity editor and responder-selection dialog are justified; a second chat screen or messaging service is not.

Repository findings: default contexts now use remote authentication/chat/admin services despite the older mock-only description in `Frontend/README.md`. `settings.gradle` lives at the repository root. The implementation documentation must describe the current launch paths accurately.

## Minimum model extensions

### Account and entity metadata

Extend `UserAccount` with an account kind (personal or organizational) and optional avatar reference, preserving existing constructor defaults as personal. Reuse display name, username/identifier and bio/description. An entity has an immutable account ID, a nonblank name, a unique case-insensitive identifier, an optional avatar and description, and an enabled flag in its entity metadata.

Add one small `OrganizationalEntity` metadata model keyed by account ID and an authorized-responder relation keyed by entity ID and personal user ID. Duty is per relation. Entity availability is derived from eligible responders, not stored independently or equated with account ACTIVE status.

Entity accounts cannot authenticate and have no mock passwords or reset flow. Existing personal-user pickers, social operations and personal account editors exclude organizational accounts. Entity identifiers share the account identifier namespace. Do not invent routable email addresses for entities; personal email validation continues to apply only to personal accounts. Keep entities in an explicit entity collection/account lookup without silently adding them to existing personal-user list results.

For this local demo, avatar selection uses a local image file with an initials fallback. The file reference is session-local; uploading and durable avatar storage are backend work.

### Conversation and message extensions

Add an entity conversation type and optional entity metadata on `Conversation`: entity account ID, requesting personal user ID, assigned responder ID, status (`QUEUED`, `ASSIGNED`, `RESOLVED`) and stable queue order. Existing constructors retain their current meaning. Transfer changes assignment and access membership, never the conversation ID, messages or sequence numbers.

Retain `Message.senderId` as the authenticated personal author. Add optional on-behalf-of entity ID, defaulting to absent. The service derives this value from authorized identity scope; controllers cannot supply an arbitrary author. `MessageBubble` renders “Mia Tran · Support” for entity replies, including an actual name for the current responder's own messages. Personal/group rendering keeps its existing behavior. Preserve optional attribution when a message is copied/decrypted.

Reuse `ConversationMember` for requester/current responder read and personal visibility state. On assignment, ensure the responder has a membership; on transfer, deactivate the outgoing responder's access membership and activate the replacement's. A newly assigned responder starts with access to the existing full history. Reassignment to a former responder retains that person's own prior hide/clear choices. Never clear shared messages during assignment, transfer or resolution.

## Service boundary and identity scope

Introduce one focused `EntityService` interface, with an in-memory implementation and an unavailable capability for normal production contexts until backend support exists. Its responsibilities are entity CRUD/enablement, responder membership and availability, duty, discovery, opening an entity conversation, transfer and resolution. It returns existing validation results and observable read-only views.

The shared store owns entity records and assignment state. Each window receives its own session-bound entity service facade. All mutations validate the authenticated actor: admin role for account/membership management; assigned responder and selected entity identity for replies, transfer and resolve; requester for opening/sending customer messages. Validate at operation time, including after membership removal, disablement and transfer.

Add a small per-user-window identity state: personal, or one represented enabled entity. It never replaces `UserSession.currentUser`, changes authentication, or logs in as a virtual account. Duty remains shared entity/user business state; active identity remains window-local presentation state.

Extend `InMemoryChatService` with an optional entity/identity collaborator. Its existing constructor preserves current personal/group behavior. With that collaborator:

- Personal scope shows ordinary conversations plus entity conversations requested by that personal user.
- Entity scope shows conversations assigned to that responder for the selected entity, including resolved history.
- Scope governs lists, unread counts, selection, history, search and writes consistently. Direct ID access must obey the same rule.
- Selection clears when scope or authorization changes. An open conversation that is transferred away cannot continue exposing cached messages or accept another send.
- Existing message validation, history ordering and per-person hide/clear behavior remain in the existing chat/store path.

Do not wrap or replace remote chat with a competing entity chat stack. Production contexts expose no enabled entity capability, hide entity-only controls, and keep the existing unavailable `+` behavior until a real integration is available. The demonstration explicitly enables Quick Connect and identity switching.

## Simple, replaceable assignment policy

Assignment lives entirely in the mock entity service. Run shared-store mutations on the JavaFX application thread so observable updates and assignment commands are serialized; no worker scheduler is needed.

1. First contact creates a queued record. Quick Connect returns the existing conversation for the requester and entity, including a resolved conversation. A new message from the requester reopens it at the back of the queue.
2. Process pending conversations in stable FIFO enqueue order. An entity without eligible responders does not block assignment for other entities.
3. Eligible responders are authorized, active personal users, online in the demo, and on duty for that enabled entity.
4. Choose the eligible responder with the fewest currently assigned unresolved entity conversations across entities. Break ties by personal user ID. There is no capacity ceiling in this demo.
5. Attempt assignment on open, duty/presence changes, membership/enablement changes and resolution. No random delays or controller-side routing.

Online presence is shared account state derived by the demo coordinator from open authenticated user windows, rather than trusting seeded fixture presence. Closing/signing out the last window for a user makes them offline; multiple windows for the same user are counted. Signing in does not implicitly turn duty on. Going offline/off duty prevents new assignments but does not silently transfer an existing conversation.

Transfer offers another eligible responder in the same entity. The assigned responder selects a target; the service revalidates eligibility and changes assignment atomically before notifying views. A failed transfer leaves the current assignment untouched. Resolution releases its active-load contribution and preserves history. The requester's next valid message clears the prior assignment and queues the same conversation for reassignment.

Removing an assigned responder from entity membership requeues their unresolved conversations at the tail in their previous queue order. Disabling an entity hides it from discovery, rejects new messages/assignments/transfers, and keeps existing history and assignments. Re-enabling resumes queued assignment. A member removed while viewing an entity falls back to personal scope. An inactive personal account cannot act through an entity.

## User and admin UI changes

Admin: add an entity entry within existing user-management navigation. Use the current list/search styling and account-editor dialog pattern to create/edit name, identifier, avatar and description, toggle enabled state, and manage responders selected from existing personal users. Show each responder's online/offline state and per-entity duty. Keep entity management distinct from editing a personal user's password or status.

Quick Connect: the existing composer `+` opens a searchable popup listing enabled accessible entities, names, descriptions, avatars and derived availability. For the demo, all active personal users can discover enabled entities. Offline entities remain discoverable with “No responders available”; opening one queues the request. Selection uses existing navigation into `chat-private.fxml`. The popup is available in personal scope; entity responders switch to personal identity to start a customer request. Also expose the same action from the existing new-conversation dialog so first contact works from an empty inbox.

Identity: add a compact selector to the current shell showing personal identity and represented enabled entities. Provide a per-entity on/off duty control. Switching identity reuses the same conversation list and chat route, clears the old selection/composer, and does not change any other window's state.

Entity chat: extend the existing header with entity avatar/name, availability, assignment status and actual assigned responder. Show transfer and resolve only to the current assigned responder in entity scope. Existing composer, bubbles, navigation, search and history remain. Requesters can send to queued conversations or send to reopen a resolved conversation. Disabled entities and the responder's view of a resolved conversation display a read-only state. Service checks remain authoritative when a visible control becomes stale.

## Isolated demo composition

Add a small `Frontend/entity-demo` development application project depending on both clients and `shared-client`, with an explicit Gradle run task. It owns one `MockDataStore` and starts an admin stage, a customer stage and two responder stages using the existing navigators and screens. Seed suitable personal accounts and one demo admin role only in the demo fixtures. Leave entity creation to the admin walkthrough.

Add named demo factories to both application contexts accepting the shared store and creating independent auth/session, service instances and identity state. Default constructors and `UserMain`/`AdminMain` retain the current remote graph; neither depends on the demo project. The launcher may authenticate its documented fixture users through mock auth; it must not inject a shared `UserSession` or bypass role checks. Every stage title and the launcher identify “Frontend demo — shared mock data”.

Both clients currently expose `/fxml/...` and `/css/dark.css`, including overlapping paths such as login and group details. Combining their runtime classpaths without addressing this would load the wrong resources. The demo build will package copies of the existing resources under distinct user/admin demo prefixes. Add an optional resource resolver to existing loaders/navigators, defaulting to current production lookup. Pass the admin resolver through its account-dialog styling path as well. Generate the copies from original resources; do not maintain duplicate FXML/CSS source trees. Controllers and navigators remain the real client implementations.

Each stage owns and closes its context and listeners. Add disposal where needed for mock services listening to a shared store, since that store outlives individual windows. Closing one window leaves the others working; closing all windows releases the shared demo graph. No global singleton sessions, global selected identity or production-mode system property is needed.

## Backend integration contract

Future integration supplies an `EntityService` adapter and compatible extensions to existing account/chat responses. Required server operations are:

| Operation | Required behavior |
| --- | --- |
| List/search entities and represented memberships | Filter by server-authorized discovery/access; return availability, enabled state and profile/avatar |
| Create/update/enable entity | Admin authorization, identifier uniqueness, avatar upload/reference |
| Add/remove responders; update duty | Validate personal users, expose membership/presence, handle current assignments |
| Open entity conversation | Idempotent lookup by requester and entity, including resolved history, or create on first contact |
| List/load/search/send entity conversation | Enforce identity scope and access; preserve actual author and on-behalf-of account |
| Transfer/resolve | Atomic authorization and assignment checks; stable conversation ID/history; reject stale requests |
| Subscription/sync events | Entity edits, membership/duty/presence, availability, assignment, messages and resolution |

The server owns assignment, presence and concurrency. It must not trust a caller-supplied responder/author ID or accept mock decisions as authoritative. Use the current remote authentication and sync architecture when backend support arrives. Entity message encryption/key access needs an explicit server/client design before production support; this demo uses mock plaintext and does not alter existing encrypted group behavior.

## Verification and acceptance for implementation

Run relevant Gradle checks from the repository root with JDK 17. Verify shared/user/admin builds and tests, then the demo build and focused demo tests. Existing remote tests and personal/group workflow tests must continue passing. Exact commands and results belong in the implementation report, not as unverified success claims here.

Extend service tests for FIFO ordering, least-load/tie behavior, unavailable responders, per-entity duty, transfer failure and success, resolution, disable/re-enable, membership revocation and actual-author attribution. Verify the same conversation ID and prior message IDs/sequences after transfer.

Extend existing FXML smoke/layout tests for the modified shell, private/group chat and entity administration/Quick Connect views. Add a combined-classpath demo smoke test proving admin and user layouts/styles resolve correctly. Verify two windows cannot change each other's selection, identity, drafts or authentication, while messages and assignments propagate through shared data. Verify the old responder's cached view and send access are invalidated by transfer.

Perform the requested walkthrough: admin creates an entity and adds both responders; responders go on duty; customer discovers it and sends; the chosen responder receives and replies in the existing chat; that responder transfers to the second; the second sees the same conversation and existing history and replies. Confirm the customer sees both actual responder names. Also verify the existing production launchers still construct the remote graph and never load demo fixtures/capabilities as a fallback.

## Implementation discretion and review boundary

The builder may choose exact class/method names, compact control placement and small extraction of reusable editor/selection presentation. Preserve existing constructor compatibility, navigation conventions and CSS. Avoid broad account/group refactors or a generic dependency-injection framework.

This document is the review artifact requested by the user. Approval covers the proposed behavioral defaults and architecture; implementation planning and product code follow approval. No application changes, builds or runtime verification have been performed for this design-only step.
