# Admin password reset plan

Add password reset to **Admin → People → User details** for [issue #60](https://github.com/ngia280206/java-chat-system/issues/60).

1. Place **Reset password** between **Update password** and **Restrict user**. Match the **Update password** button style and enable reset only for active users.
2. Ask the admin to confirm the reset with the selected user's name and email. Canceling leaves the account untouched. After confirmation, call `AuthService.beginPasswordReset` once with that email and disable the reset button until the request completes.
3. Show whether the request succeeded or failed. The reset flow leaves password generation and email delivery to the backend. Keep the existing manual **Update password** flow available.
4. Verify placement, account eligibility, cancellation, duplicate-click protection, and success and failure feedback. With a configured backend and a test account whose mailbox is accessible, confirm that the reset email arrives and that **Update password** still works.

## Sidebar update

1. Remove **Settings** and **Help & support** from the Admin sidebar and remove **Help & support** from the User sidebar. Remove the corresponding FXML controls and controller references.
2. Update `AdminNavigatorTest` and `UserNavigatorTest` to check the rendered sidebars. Verify that both shells open, the sidebar items have no empty space where the controls were removed, and the User **Settings** button still opens its screen.

## Verification

The Admin and shared-client test suites passed. A separate end-to-end check used the Admin UI, a disposable PostgreSQL database, and a local SMTP mailbox. The test covered cancellation, one email after confirmation, a disabled reset button while SMTP was pending, and a visible error when SMTP rejected delivery. The test account could sign in with the emailed password and then with a password set through **Update password**. Reset was disabled for locked and deleted accounts.
