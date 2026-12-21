# Security note

## 1. Detection

Every new event is checked as soon as it is stored. Each rule slides a time window over the events of
one IP address. When the events in the window reach the threshold, SecureWatch raises an alert and
links the events to it as evidence. Overlapping windows are merged, so one long attack is one alert.

| Rule | Default trigger (same IP) | Severity | MITRE ATT&CK |
|---|---|---|---|
| Brute-force login | 5 failed logins in 10 min | High | T1110.001 |
| Password spraying | 4 different accounts fail in 15 min | Critical | T1110.003 |
| Login after repeated failures | A success after 3 failures in 15 min | Critical | T1078 |
| Protected endpoint probing | 5 denied requests in 10 min | High | T1595.003 |
| Injection attack | 2 SQL injection or XSS payloads in 15 min | Critical | T1190 |
| Port scanning | 3 scans in 10 min | Medium | T1046 |
| Bulk data export | 3 exports in 30 min | Medium | T1567 |
| Rate-limit abuse | 4 limit violations in 10 min | Low | T1499 |

- Scanning the same events again never duplicates an alert.
- New events from an attack that is still running are added to its open alert.
- Events in a closed alert do not raise it again; enough fresh ones do.
- **SecureWatch monitors itself.** Its own failed logins and denied requests enter the same pipeline.

## 2. Protections

| Risk | Protection |
|---|---|
| Stolen password database | BCrypt, cost 12. Hashes are never returned by the API |
| Password guessing | 5 failures per username and IP, or 20 per IP, block sign-in for 15 minutes |
| Finding valid usernames | One error message, and equal hashing work for unknown users |
| Session theft by script | The JWT is in an `HttpOnly`, `SameSite=Strict` cookie, not in `localStorage` |
| Sessions that outlive their reason | Logout, password change, role change and disabling a user end sessions on the server |
| Cross-site request forgery | `SameSite=Strict`, plus a custom header on every change that other sites cannot send |
| Broken access control | All rules in one place (`SecurityConfig`), enforced by the server. The UI only hides links |
| SQL injection | JPA with bound parameters. Sort columns come from a fixed list |
| Cross-site scripting | React escapes output, and a strict Content-Security-Policy blocks inline scripts |
| Clickjacking | `frame-ancestors 'none'` and `X-Frame-Options: DENY` |
| Formulas hidden in CSV exports | Cells starting with `=`, `+`, `-` or `@` are neutralised |
| Lost updates | Event edits carry a version; a stale one is refused with 409 |
| Tampering with the audit trail | No edit or delete API. Every entry stores the SHA-256 of the one before it |

## 3. Testing

- **30 automated tests** (`mvn test`) run detection, and the API through the real security filters:
  tampered tokens, reuse of a signed-out session, analyst access to admin routes, missing CSRF header,
  brute-force blocking, injection text in search, stale updates, bad CSV rows and audit tampering.
- **Browser walkthrough** of the production build with an automated Chrome: every page, both roles,
  light and dark, desktop and phone width.
- **Live site checks** after deployment: login and cookie flags, role limits, the missing CSRF header, forged
  address headers, a simulated attack raising an alert, and the audit chain.
- **Dependency check** of the frontend with `npm audit`, repeated on every push by GitHub Actions.

OWASP ZAP and Burp Suite have not been run against the application yet.

## 4. Findings and fixes

Issues found while building, reviewing and testing the application:

| Found | Fix |
|---|---|
| `npm audit` reported React Router 6 as vulnerable (open redirect, ReDoS) | Upgraded to version 7. `npm audit` now reports 0 |
| Spring's bearer-token support turns off CSRF checks when a token is present, which is unsafe if the token is in a cookie | Replaced with a filter that always requires the custom header |
| An expired cookie would have made even the login page return 401 | The cookie is only read for API calls, and never for login |
| `X-Forwarded-For` can be forged to hide an attacker's address | Ignored by default; switched on only behind a trusted proxy |
| On the public demo, anyone could read other visitors' IP addresses in the audit trail | In demo mode the end of each address is removed before it is stored |
| On the live site every visitor appeared to come from the host's proxy, so one person's failed logins could have blocked everyone | The address is now read from the header the host itself sets. Tested on the live site: forged `X-Real-IP` and `X-Forwarded-For` headers are ignored |
| `%` and `_` in the search box acted as SQL wildcards | They are escaped and searched as plain text |

## 5. Known limits

- The audit hash chain reveals changes, but someone with full database access could rebuild all of it.
  Copying the latest hash to another system would close that gap.
- Two scans cannot overlap inside one server. Running several servers would need a shared lock.
- There is no multi-factor authentication.
- The demo passwords are public on purpose. Set your own for any real use (see the README).
