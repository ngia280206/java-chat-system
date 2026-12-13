# RELAY Release

This guide explains how to set up and run the **RELAY** release package (Backend, User Client, and Admin Client) on a completely fresh Windows computer. [`release/COMMIT.txt`](release/COMMIT.txt) records the commit hash used to build this release.

---

## 1. Prerequisites

To run the application, the system must have:

1. **Java 17 (JDK 17)**
   - Download and install **Eclipse Temurin JDK 17** (or Oracle JDK 17) for Windows x64.
   - During installation, ensure `Add to PATH` and `Set JAVA_HOME` are enabled.
   - Verify in PowerShell:
     ```powershell
     java -version
     ```
     You should see version `17.x.x`.

2. **PostgreSQL 16 or newer**
   - Download and install **PostgreSQL** (16+) for Windows from [postgresql.org](https://www.postgresql.org/download/windows/).
   - Keep the default port **`5432`**, remember the password you set for the **`postgres`** superuser, and make sure **Command Line Tools (`psql`)** are included in the installation.
   - Ensure the PostgreSQL Windows service is running.

---

## 2. Extract the Release Package

1. Extract the release archive to a folder (for example, `C:\relay-release`).
2. From this workspace, open **PowerShell** and enter the bundled release folder. If you extracted the release separately, enter the folder containing `RUN.md`, `backend`, `user-client`, `admin-client`, `config`, and `sql` instead. Run the remaining commands from that folder.
   ```powershell
   Set-Location .\release
   ```

---

## 3. Database Setup

Run the following commands in PowerShell from the release root folder (you will be prompted for your `postgres` password):

1. Create the empty database `relay_acceptance`:
   ```powershell
   $env:PGCLIENTENCODING = 'UTF8'
   psql -h localhost -U postgres -c "CREATE DATABASE relay_acceptance;"
   ```
2. Initialize the database schema:
   ```powershell
   psql -h localhost -U postgres -d relay_acceptance -v ON_ERROR_STOP=1 -f .\sql\INSTALL_NEW_DATABASE.sql
   ```
3. Load the demo seed data **once**:
   ```powershell
   psql -h localhost -U postgres -d relay_acceptance -v ON_ERROR_STOP=1 -f .\sql\16_seed_demo.sql
   ```
   > **Note:** If PowerShell says `psql` is not recognized, replace `psql` with the full path to your PostgreSQL installation, for example:
   > `& "C:\Program Files\PostgreSQL\16\bin\psql.exe"` (adjust `16` to match your installed PostgreSQL version).

---

### Historical statistics fixture

To reproduce the historical dashboard data, load the acceptance seed immediately after the demo seed and **before signing in or starting the clients**. The acceptance seed checks for a fresh demo baseline in the local `relay_acceptance` database. If you already used the database, use a fresh isolated instance for this verification. Stop after any SQL command reports an error.

```powershell
psql -X -h localhost -U postgres -d relay_acceptance -v ON_ERROR_STOP=1 -f .\sql\17_seed_acceptance.sql
psql -X -h localhost -U postgres -d relay_acceptance -v ON_ERROR_STOP=1 -f .\sql\acceptance_statistics.sql
```

The statistics script prints a PASS notice when the known-record assertions succeed. In Admin **Statistics → Annual charts**, load 2024 to see the historical registrations and distinct application openings. Use the 2024 date range in **New registrations** and **User activity**.

## 4. Create Local Configuration Files

Create any missing local configuration files from the examples:

```powershell
foreach ($name in 'database', 'mail', 'client') {
    $configPath = ".\config\$name.properties"
    if (-not (Test-Path -LiteralPath $configPath)) {
        Copy-Item -LiteralPath "$configPath.example" -Destination $configPath
    }
}
```

Edit the copied files as needed:

- **`config\database.properties`**:
  - Set `db.url=jdbc:postgresql://localhost:5432/relay_acceptance`
  - Set `db.username` and `db.password` to your PostgreSQL account credentials (with access to the `chat` schema).
- **`config\mail.properties`**:
  - Leave the default sample values if you are only logging in with the seeded demo accounts.
  - For password recovery, set `mail.smtp.host`, `mail.smtp.port`, `mail.username`, `mail.password`, and `mail.from` for your provider. The template uses authenticated SMTP with STARTTLS on port 587. Use the provider's settings and an app password if required. Keep this file private.
- **`config\client.properties`**:
  - For the local walkthrough, set `host=127.0.0.1`, `port=8080`, and `tls=false`. All client windows must point to the same backend.

---

## 5. Run the Application

Open separate PowerShell windows in the release folder for the Backend, Admin Client, and each User Client. Use three User Client windows for the full walkthrough.

### Terminal 1 — Backend

For **Ask AI**, install Ollama, start it, and download the model before starting the backend. Verify that the local provider lists it.

```powershell
ollama pull qwen2.5:1.5b
Invoke-RestMethod http://localhost:11434/api/tags
```

Start the backend from the same terminal. The LLM environment variables must be set in the terminal that launches it.

```powershell
$env:CHAT_DB_CONFIG = (Resolve-Path .\config\database.properties).Path
$env:CHAT_MAIL_CONFIG = (Resolve-Path .\config\mail.properties).Path
$env:CHAT_SERVER_PORT = '8080'
$env:LLM_API_URL = 'http://localhost:11434/v1/chat/completions'
$env:LLM_API_KEY = 'ollama'
$env:LLM_MODEL = 'qwen2.5:1.5b'
.\backend\bin\backend.bat
```

Wait until you see `Backend listening on port 8080`.

> **Port conflict?** If port `8080` is already in use, set `$env:CHAT_SERVER_PORT = '8081'` and update `port=8081` in `config\client.properties`.

### User Client terminals

Repeat this command in three terminals and sign in with a different seed account in each.

```powershell
$env:CHAT_CLIENT_CONFIG = (Resolve-Path .\config\client.properties).Path
java --module-path .\user-client\lib --add-modules 'javafx.controls,javafx.fxml' -cp '.\user-client\lib\*' com.chatsystem.user.UserMain
```

### Admin Client terminal

```powershell
$env:CHAT_CLIENT_CONFIG = (Resolve-Path .\config\client.properties).Path
java --module-path .\admin-client\lib --add-modules 'javafx.controls,javafx.fxml' -cp '.\admin-client\lib\*' com.chatsystem.admin.AdminMain
```

---

## 6. Verify Login

Use the following seeded demo accounts to verify that everything works:

| Application | Demo Email | Demo Password |
| --- | --- | --- |
| **User Client** | `alex.morgan@example.com` | `DemoPass123!` |
| **User Client** | `sophia.chen@example.com` | `DemoPass123!` |
| **User Client** | `marcus.johnson@example.com` | `DemoPass123!` |
| **Admin Client** | `admin@relay.example` | `DemoPass123!` |

## 7. Exercise the features

Use the seed accounts above for the main demo. Create a disposable user for password updates, account restriction, and deletion.

| Feature | Walkthrough |
| --- | --- |
| Accounts | In User Client, create an account, sign in, edit details under **My profile**, and change its password under **Settings**. In Admin **People**, inspect login history and friends, edit the disposable account, update its password, restrict it with a reason, unlock it, and delete it when finished. |
| Password recovery | Register a disposable account with a real inbox you control. Sign out, choose **Forgot password?**, and request a replacement. Check the inbox and sign in with the received password. Seeded addresses are for local login. |
| Contacts and presence | Open **Friends**, search a name or username, and send a request to another signed-in user. Accept or decline in **Requests**. Use **Online only**, then sign the other user out and observe the change. Try unfriend, block, and unblock on disposable relationships. |
| Direct messages and search | Open **Message** from a friend row or **Chat** from discovery. Exchange messages, sign the recipient out, send again, and reopen the chat after login. Use **Search** and **All conversations**, open a result, then try **Hide selected messages** or **Clear history** and compare both users’ histories. |
| Groups | In **Groups**, create a group with selected users. Open **Manage group** to edit the name, add or remove members, and change roles. In Admin **Groups**, inspect the group roster and roles. |
| Encrypted groups | Have all intended members sign in first so their devices are registered. Each member opens **Groups → My device fingerprint** and shares the fingerprint through a separate trusted channel. Enter the matching values if prompted during group creation or membership changes. Send from one account and read from another. Remove a member and compare what remaining and removed users can access. Keep the same Windows user profile to reuse the device’s keys. |
| Spam and moderation | Select a received message and choose **Report selected**. In Admin **Warnings**, inspect the message, enter a decision, and dismiss or suspend the report. Unlock the suspended account from **People** to restore access. |
| AI assistant | Open a chat, enter a draft, choose **Ask AI**, then use **Rewrite** or **Suggest** and **Generate**. Choose **Apply to draft** and edit or send it yourself. If generation fails, check that Ollama is running, the model is installed, and the backend terminal received the LLM variables. |
| Admin statistics | In **Statistics**, open **New registrations**, **Friend counts**, **User activity**, **Annual charts**, and **System logins**. Try the date, name, and numeric filters where available. In **New registrations**, select **Refresh** after creating a test user. |

### Organizational Entities

1. In Admin **People → Organizations**, create an enabled entity with a unique identifier. Add Sophia and Marcus as responders.
2. In each responder’s User Client, turn on **On duty** for the entity and select the entity in the identity switcher. Keep both responders signed in for transfer.
3. As Alex in the personal identity, open **Chats → New → Quick Connect to an organization**, select the entity, and send a message.
4. Open the conversation in the assigned responder’s entity inbox and reply. Choose **Transfer**, select the other eligible responder, and confirm. The recipient of the transfer can open the conversation and read its history.
5. Choose **Resolve** as the assigned responder. Send a follow-up from Alex to reopen the existing conversation. To observe queueing, use a new requester while all responders are off duty, then put a responder on duty.

For the packaged release’s compact launch guide, see [RUN.md](release/RUN.md). For the verified scenarios and results, see [Test_result.md](testing/Test_result.md).
