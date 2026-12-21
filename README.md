# SecureWatch

A security monitoring web application. It collects security events, finds suspicious patterns in them,
raises alerts, and lets an administrator or security analyst investigate each one to a decision.

Built for the TARS Technologies practical assignment.

**Live demo: https://securewatch-production.up.railway.app** (demo accounts below; the first visit may
take a moment while the free server wakes up)

**Java 17 · Spring Boot 3.5 · React 18 · MySQL 8**

![Dashboard](docs/screenshots/02-dashboard.png)

## Features

| Required | In SecureWatch |
|---|---|
| **Authentication** | BCrypt password hashes, HttpOnly session cookie, Admin and Security Analyst roles, blocking after repeated failures |
| **Dashboard** | Total events, alerts by severity and status, recent activity, clickable timeline, busiest source addresses |
| **Event management** | View, search, filter, sort and update events; add one by hand |
| **Detection** | Eight rules, including repeated failed logins and repeated access to protected endpoints |
| **Audit trail** | Logins, alert changes and every other important action, with who, when and from where |

**Added on top**

- **Attack simulator**: create a brute-force, spraying, takeover, probing or injection attack and watch the alert appear
- **Alert workflow**: assign, investigate, add notes, resolve with a reason, reopen
- **IP investigation page** with a risk score, accounts touched and related alerts
- **Tamper-evident audit trail**: a hash chain shows if anyone changed the log in the database
- **Self-monitoring**: failed logins to SecureWatch itself become security events
- Editable rules mapped to MITRE ATT&CK, CSV import and export, user management
- Live threat radar: every active alert is a dot you can open, and more severe alerts sit closer to the centre
- Dark and light themes, phone layout, live updates, API docs at `/api/docs`

## Run it

### Option A: Docker

```
docker compose up --build
```

Open http://localhost:8080.

### Option B: without Docker

You need **Java 17+**, **Node.js 20.19+ or 22+** and a running **MySQL 8**.

1. Start the backend (Windows PowerShell). It creates the database, tables and sample data by itself.

   ```powershell
   cd backend
   $env:DB_USERNAME = "root"
   $env:DB_PASSWORD = "your-mysql-password"
   .\mvnw.cmd spring-boot:run
   ```

   On macOS or Linux: `DB_USERNAME=root DB_PASSWORD=your-mysql-password sh mvnw spring-boot:run`

2. Start the frontend in a second terminal.

   ```
   cd frontend
   npm install
   npm run dev
   ```

3. Open http://localhost:5173.

### Demo accounts

| Role | Name | Username | Password |
|---|---|---|---|
| Admin | Adarsh Ray | `admin` | `Admin@12345` |
| Security Analyst | Rohit Sharma | `analyst` | `Analyst@12345` |

| | Admin | Analyst |
|---|---|---|
| Dashboard, events, alerts, IP investigation, CSV export | Yes | Yes |
| View detection rules | Yes | Yes |
| Edit rules, scan, simulate attacks, import CSV | Yes | No |
| Audit trail and user management | Yes | No |

### Try this first

1. Sign in as admin and open **Detection**. Select **Account takeover**.
2. Follow the link to the new alert. Select **Start investigating**, add a note, then **Resolve**.
3. Open **Audit trail** to see each step recorded, and select **Verify integrity**.

## Tests

```
cd backend
.\mvnw.cmd test
```

30 tests, using an in-memory database, so MySQL is not needed. GitHub Actions runs them on every push and
also starts the full Docker setup with MySQL.

## Project structure

```
backend/     Spring Boot API
  src/main/java/com/securewatch/
    auth/ security/    login, sessions, access rules
    event/             events, search, CSV
    detection/         rules, sliding-window detector, attack simulator
    alert/             alert workflow
    audit/             hash-chained audit trail
    dashboard/ user/   statistics, IP profiles, accounts
frontend/    React app (Vite)
database/    schema and sample events
docs/        security note, screenshots, Postman collection
```

In production the React build is packed into the Spring Boot jar, so one server hosts everything.

## Configuration

Everything is set with environment variables.

| Variable | Default | Meaning |
|---|---|---|
| `DB_URL` | local MySQL, database `securewatch` | JDBC address |
| `DB_USERNAME`, `DB_PASSWORD` | `root`, empty | MySQL login |
| `JWT_SECRET` | random at each start | Signs sessions; at least 32 characters. Set it in production |
| `COOKIE_SECURE` | `false` | Set to `true` when served over HTTPS |
| `FORWARD_HEADERS` | `none` | Set to `native` behind a trusted reverse proxy, to see real client addresses |
| `SERVER_TOMCAT_REMOTEIP_REMOTE_IP_HEADER` | `X-Forwarded-For` | Header that holds the client address when `FORWARD_HEADERS` is `native`. Use `X-Real-IP` on Railway |
| `SEED_DEMO_DATA` | `true` | Create demo users and sample events in an empty database |
| `SEED_ADMIN_PASSWORD`, `SEED_ANALYST_PASSWORD` | as above | Passwords for the demo users |
| `DEMO_MODE` | `false` | For a public demo: locks the demo accounts and shortens visitors' IP addresses |

## More

- [Security note](docs/SECURITY_NOTE.md): detection, protections, testing, findings and fixes
- [Database](database/README.md): schema and sample data
- [Postman collection](docs/SecureWatch.postman_collection.json)
- [Deployment guide](docs/DEPLOYMENT.md)

## Screenshots

![The whole dashboard](docs/screenshots/11-dashboard-dark.png)

| | |
|---|---|
| ![Sign in](docs/screenshots/01-sign-in.png) Sign in | ![Events](docs/screenshots/03-events.png) Events |
| ![Event review](docs/screenshots/04-event-review.png) Reviewing an event | ![Alerts](docs/screenshots/05-alerts.png) Alerts |
| ![Alert](docs/screenshots/06-alert-detail.png) Investigating an alert | ![Detection](docs/screenshots/07-detection.png) Detection rules and simulator |
| ![IP](docs/screenshots/08-ip-profile.png) IP investigation | ![Audit](docs/screenshots/09-audit.png) Audit trail |
| ![Users](docs/screenshots/10-users.png) Users | ![Light](docs/screenshots/11-dashboard-light.png) Light theme, as analyst |

<img src="docs/screenshots/12-mobile.png" alt="Phone layout" width="280">
