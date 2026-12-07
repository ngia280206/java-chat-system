# RELAY interactive JavaFX frontends

This Gradle multi-project contains the Java 17 / JavaFX 17.0.2 admin and user applications. Their normal launchers use the existing remote service architecture. A separate development launcher demonstrates Organizational Entities using shared, process-local mock data and independent window sessions.

## Run

From the repository root with JDK 17 selected:

```powershell
.\gradlew.bat :user-client:run
.\gradlew.bat :admin-client:run
.\gradlew.bat :entity-demo:run
.\gradlew.bat clean test
```

Explicit entity-demo fixture credentials (not production credentials):

- Email: `alex.morgan@example.com`
- Password: `DemoPass123!`
- Password-reset code: `123456`

The login window is fixed at 1240×780. Successful login opens the fixed 1540×930 user shell. The admin application opens a fixed 1480×920 shell after administrator authentication. The entity demo opens the existing admin/customer/two-responder windows with separate fixture logins.

See [Organizational Entities](docs/ORGANIZATIONAL_ENTITIES.md) for the walkthrough, architectural boundaries, verification results and future backend operations. Entity controls are enabled only by explicit demo contexts; production launchers retain their current behavior.

## UI design verification

The User and Admin layouts follow the references in `docs/UI_design/Screenshot` while displaying live demo data. `DesignLayoutTest` checks page insets, sidebar styling, chat rail/composer placement, and dashboard card sizes. The workflow suite also checks that changing the dashboard date range updates the chart.

To render review screenshots into each client's `build/ui-snapshots` directory:

```powershell
$env:RELAY_CAPTURE = 'true'
.\gradlew.bat :user-client:test :admin-client:test --tests '*DesignLayoutTest' --rerun-tasks
Remove-Item Env:RELAY_CAPTURE
```

## Structure and backend replacement

- `shared-client` owns observable domain state, operation-focused service interfaces, deterministic fixtures, and in-memory service implementations.
- `user-client` and `admin-client` own their FXML, CSS, navigation, controllers, and application contexts.
- Controllers depend on service interfaces rather than the fixture store. Existing remote adapters provide backend integration and asynchronous task helpers. Organizational Entities currently have an explicit mock adapter; future backend integration can implement that service boundary while preserving the same screens.

All defined functionality is interactive. Undefined controls remain visible but disabled with a specific tooltip on a hoverable wrapper. Approved missing workflow inputs use only the minimal dialogs documented in [`INTERACTIVE_UI_DEMO.md`](../docs/INTERACTIVE_UI_DEMO.md).

## Version 1 review additions

See [V1_IMPLEMENTATION_REPORT.md](V1_IMPLEMENTATION_REPORT.md) for a checklist of the added administrator screens, social controls, UI fixes and validation limits. A proposed database schema is in [database/schema_v1.sql](database/schema_v1.sql). The database is design-only and not connected to the local clients.

## Known limitations

- In the explicit mock demo, state, remembered email, registrations, password changes, messages, and moderation changes reset when the launcher exits.
- Attachments, calls, public-profile preview, personal avatar selection, theme switching, help/support, and admin settings remain unavailable. Organizational entity avatars support local images in the demo.
- Admin moderation search accepts a numeric case ID such as `501`, not the displayed `WR-501` prefix.
- If an entity is removed while its detail route is open, some admin detail views show an unavailable state without a dedicated recovery action.
- OpenJFX can print harmless cache warnings under `C:\.openjfx` on this Windows environment.
