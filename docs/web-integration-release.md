# BankGuard local web integration

- Imported the v1.7 Java HTTP server, brand assets and PDF exporter into the
  Java 17 and SQLite project.
- Added local browser setup, separate administrator permissions and account
  administration through the existing account service.
- Added account-owned projects, task progress, assignment drafts and
  submissions, and an optional private portfolio. Sharing is opt-in by username
  and exposes a read-only project summary. Full PDFs are owner-only.
- Added SQLite migrations for account ownership, project work and membership.
  Existing unowned rows and their tasks stay in the authorised console workspace.
- Displayed existing GRC workflow records and decisions in the browser and
  connected supported actions to the secured backend services.
- Used the management snapshot for CRO dashboard totals and detailed priority
  findings and overdue actions. Monthly governance activity comes from
  available audit history.
- Extended branded reports with objectives, project work, evidence references,
  recommendations, outcomes, assignment responses and completion dates.

Use [the setup guide](../START_WEB_APP.md) to start the local application.
