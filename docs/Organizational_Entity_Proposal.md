# Feature Proposal: Organizational Entities

## 1. Overview

Introduce **Organizational Entities** to Relay: permanent, contactable identities representing a department, team, office, or organizational responsibility. Each entity is managed by a group of authorized employees who receive and respond to conversations on its behalf using their individual accounts.

Employees can contact an entity directly from the company directory. Relay routes the conversation to an available, on-duty representative, maintains its complete history, and allows another authorized representative to take over whenever necessary.

The feature extends Relay's internal communication model to support communication with both individuals and organizational responsibilities.

## 2. Objectives

- Provide a direct point of contact for departments and organizational roles.
- Maintain communication continuity across shifts, absences, personnel changes, and handovers.
- Distribute incoming requests among available representatives.
- Enable direct cross-department communication and authorized escalation to upper management.
- Preserve organizational knowledge and accountability through persistent conversation history.
- Reduce reliance on internal email for departmental inquiries, requests, and follow-ups.

## 3. Organizational Entity

An entity is an organization-managed identity with the following attributes:

| Attribute | Description |
| --- | --- |
| Name | Display name, such as IT Support or Executive Office. |
| Description | Responsibilities and purpose of the entity. |
| Profile image | Visual identity displayed in the directory and conversations. |
| Members | Employees authorized to represent the entity. |
| Supervisors | Employees authorized to oversee assignments and conversations within their scope. |
| Contact permissions | Employees or organizational groups permitted to contact the entity. |
| Availability | Availability derived from the duty status of its representatives. |
| Routing policy | The method used to assign incoming conversations. |
| Status | Whether the entity is active and available for new conversations. |

Each entity has a stable identity throughout changes to its assigned members. A single employee may represent multiple entities, with independent permissions and duty status for each.

## 4. Core Functionality

### 4.1 Entity Administration

The Admin Client provides a dedicated entity management section. Authorized administrators can create entities, configure their profiles, assign or remove representatives and supervisors, define contact permissions, and activate or deactivate entities. Changes to membership and permissions take effect across the clients through synchronization.

### 4.2 Entity Directory and Messaging

Entities appear alongside individual employees in the contact directory. A permitted employee can search for an entity, view its description and availability, and initiate a conversation through the standard chat interface.

Each employee-to-entity conversation has a stable conversation identifier and persistent message history. The entity remains the organizational contact throughout the conversation. Replies display the entity identity and, where appropriate, the name of the representative who authored them.

### 4.3 Duty Status and Conversation Routing

Representatives can manage their duty status for each assigned entity. Relay combines duty status and existing online presence to determine eligibility for automatic assignment.

The proposed initial routing policy selects an eligible representative with the fewest active assigned conversations, using a deterministic tie-breaker. The selected representative receives the conversation, including its authorized message history. When every representative is unavailable, the conversation enters the entity's pending queue for assignment when an eligible representative becomes available.

Each active conversation has one primary handler at a time. Subsequent messages continue to reach that handler while the assignment remains valid, providing continuity of service.

### 4.4 Shared Entity Inbox

Representatives have access to an entity inbox that displays conversations according to their assigned permissions. The inbox includes:

- Unassigned conversations awaiting a representative.
- Conversations currently assigned to the signed-in representative.
- Conversations awaiting a response or follow-up.
- Resolved conversations and their authorized history.

Representatives can claim eligible unassigned conversations, respond to assigned conversations, transfer responsibility, and mark conversations as resolved. Supervisors can review assignments and redistribute workload within their authorized scope.

### 4.5 Conversation Handover

A representative can transfer an assigned conversation to another eligible representative. When a handler becomes unavailable, Relay can return the conversation to the entity queue or reassign it according to the routing policy.

The receiving representative gains access to the conversation history permitted by the entity's access policy. The initiating employee continues using the same conversation. Relay records the previous handler, the new handler, the assignment time, and the transfer reason where provided.

### 4.6 Conversation Lifecycle

| State | Meaning |
| --- | --- |
| Unassigned | Awaiting assignment to an eligible representative. |
| Assigned | A representative is responsible for handling the conversation. |
| Waiting | An assigned conversation awaits information or a follow-up. |
| Resolved | The current request has been addressed. |

A new incoming message can reopen a resolved conversation and trigger routing. The original conversation history remains available according to the retention and access policies of the entity.

### 4.7 Direct Organizational Escalation

The company can establish dedicated entities for upper management, employee relations, ethics, and other escalation channels. Authorized employees can initiate conversations with these entities directly from the directory.

For example, an employee can contact the Executive Office with a suggestion, or Employee Relations with a workplace concern. The entity's designated representatives receive and handle the conversation according to its access and routing policies. Sensitive conversations are restricted to explicitly authorized participants and supervisors.

## 5. Example Workflow

An employee experiences a VPN connection problem and opens a conversation with **IT Support**.

1. Relay identifies the representatives who are online and on duty.
2. The conversation is assigned to an available technician based on current workload.
3. The technician receives the request and responds on behalf of IT Support.
4. At the end of the technician's shift, the conversation is transferred to another authorized technician.
5. The receiving technician reviews the complete authorized history and continues the investigation.
6. The employee receives the solution in the original conversation, and the technician marks the request as resolved.
7. The conversation and its assignment history remain available for future authorized reference.

## 6. Example Entities

| Entity | Assigned representatives | Purpose |
| --- | --- | --- |
| IT Support | IT technicians | Technical assistance and equipment requests. |
| Human Resources | HR staff | Employment inquiries, leave, and personnel matters. |
| Finance | Accounting and finance staff | Reimbursements, payments, and financial inquiries. |
| Warehouse | Warehouse personnel | Inventory inquiries and stock coordination. |
| Manager on Duty | Rotating managers | Time-sensitive operational decisions. |
| Executive Office | Authorized management representatives | Direct communication with upper management. |
| Employee Relations | Designated employee relations staff | Workplace concerns and confidential escalation. |
| Project Lead | Current project leadership | Project decisions and coordination. |

## 7. Permissions and Accountability

Each representative authenticates with an individual Relay account. Entity membership grants scoped authority to act on behalf of an entity.

| Role | Responsibilities and access |
| --- | --- |
| Employee | Discover and contact permitted entities, send messages, and review their own conversations. |
| Representative | Manage duty status, handle eligible assigned conversations, and perform authorized transfers. |
| Entity supervisor | Oversee authorized conversations, assignments, workload, and escalations. |
| Administrator | Manage entity configuration, membership, and access policies. |

The backend enforces entity membership, contact permissions, conversation access, and assignment authority. Administrative configuration permissions and sensitive conversation-reading permissions are separately scoped. Each response retains its actual author identity for accountability. Assignment changes, membership changes, and conversation lifecycle events are recorded in an audit history.

## 8. Integration with Relay

The feature extends the existing JavaFX clients, Java backend, PostgreSQL database, and client synchronization mechanism.

| Existing area | Proposed extension |
| --- | --- |
| Admin Client | Entity configuration and member management. |
| User Client | Entity directory entries, chat rendering, duty controls, and entity inbox. |
| Authentication and presence | Individual identity and eligibility for entity assignments. |
| Conversation service | Employee-to-entity conversations and persistent history. |
| Message service | Authenticated messages sent on behalf of an entity. |
| Synchronization | Assignment, duty status, conversation state, and message updates. |
| Database | Entity records, memberships, assignments, permissions, and audit events. |

The department owns the organizational conversation, while the assigned representative holds operational responsibility for handling it. Assignment changes are transactional to maintain a consistent primary handler across clients. Conversation access follows current authorization, and the design must account for Relay's existing message encryption and history visibility rules.

## 9. Initial Release Scope

The initial release consists of admin-managed entities, entity membership, directory discovery, employee-to-entity messaging, per-entity duty status, automatic assignment, a shared inbox, conversation transfer, resolution and reopening, and assignment audit history.

Acceptance can be demonstrated with one entity, two representatives, and one employee: the employee contacts the entity, an eligible representative receives the conversation, another representative takes over and continues with its history, and the employee receives a response in the same conversation. Additional tests cover unavailable representatives, concurrent claims, permission revocation, confidential escalation, and persistence after login.

## 10. Expected Value

Organizational Entities give Relay a focused role as an internal communication platform. Employees gain direct access to organizational responsibilities; departments gain a consistent communication channel and shared workload; management gains visibility into authorized service activity; and the organization retains communication continuity across personnel changes.

The central principle is **communicate with a responsibility, handled by the right available person**.
