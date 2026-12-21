# Database

| File | What it is |
|---|---|
| `schema.sql` | The full MySQL schema and the eight default detection rules |
| `sample-events.csv` | 228 sample security events covering seven days, including scripted attacks |

**You do not need to run anything by hand.** On first start the application creates the
`securewatch` database, builds the tables with Flyway
(`backend/src/main/resources/db/migration`), adds two demo users, loads the sample events and
runs detection over them. The event times are shifted so the newest one is always recent.

`schema.sql` is a copy of the Flyway migration for reading. If you run it by hand, Flyway will
refuse to start on a database it did not create, so let the application create the tables.

You can also load `sample-events.csv` from **Events > Import CSV** (admin only). Columns:

`event_time` (UTC, `2026-12-20T10:15:00Z`), `source_ip`, `event_type`, `severity`, `username`
(optional), `endpoint` (optional), `description`

## Tables

| Table | Purpose |
|---|---|
| `users` | Accounts, BCrypt password hashes, roles |
| `revoked_tokens` | Sessions that were signed out before they expired |
| `security_events` | Every event: time, source IP, type, severity, description, review status |
| `detection_rules` | Threshold, time window, severity and on/off for each rule |
| `alerts`, `alert_events`, `alert_notes` | Alerts, the events that prove them, and analyst notes |
| `audit_logs`, `audit_chain` | Append-only audit trail protected by a hash chain |
