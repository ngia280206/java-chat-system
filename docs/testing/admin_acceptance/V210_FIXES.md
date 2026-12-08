# V2-10 acceptance remediation — 08/12/2026

Scope: all eight findings in `Test_result.md`, plus the supplied sidebar and date-picker screenshots.

| Finding | Change |
| --- | --- |
| BUG-V210-01 | Validate credentials before returning specific locked-account guidance; preserve invalid-credentials privacy. |
| BUG-V210-02 | Require a nonblank direct restriction decision in the admin form and backend; record administrator, decision and timestamp without creating a spam report. |
| BUG-V210-03 | Disable/fade Suspend while the decision is blank or the report is resolved; show inline validation. |
| BUG-V210-04 | Explain restricted-recipient delivery rejection near the existing composer; preserve enforcement and unsent draft. |
| BUG-V210-05 | Style weekday/week-number headings, month/year, neighboring dates and calendar selection/focus states in the shared theme. |
| UX-V210-06 | Registration Refresh reuses the current query, date range and ordering, with loading/error feedback. |
| UX-V210-07 | Shared strict `dd/MM/uuuu` presentation/parser across both clients. UTC statistics boundaries and API timestamps remain unchanged. Chat shows a compact dated timestamp with an exact timestamp tooltip. |
| BUG-V210-08 | Both assistant modes request single-line plain text for the existing composer, avoiding unwanted Markdown without stripping meaningful punctuation. Apply remains explicit and editable. |
| Sidebar | Rename personal identity to **Personnel** and remove the spacer above the selector. |
| Date-picker seam | Square the inner editor/button edges and retain rounding only around the outside of the control. |

Verification results and database rollout instructions are recorded after the final combined checks.
