-- SecureWatch schema. All timestamps are stored in UTC.

CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL,
    full_name     VARCHAR(100) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    demo_account  BOOLEAN      NOT NULL DEFAULT FALSE,
    token_version INT          NOT NULL DEFAULT 0,
    last_login_at DATETIME(6)  NULL,
    created_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uk_users_username UNIQUE (username)
);

-- Tokens that were logged out before they expired.
CREATE TABLE revoked_tokens (
    jti        VARCHAR(36) NOT NULL PRIMARY KEY,
    expires_at DATETIME(6) NOT NULL
);

CREATE TABLE security_events (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    event_time  DATETIME(6)  NOT NULL,
    source_ip   VARCHAR(45)  NOT NULL,
    event_type  VARCHAR(40)  NOT NULL,
    severity    VARCHAR(10)  NOT NULL,
    status      VARCHAR(20)  NOT NULL,
    username    VARCHAR(100) NULL,
    endpoint    VARCHAR(255) NULL,
    description VARCHAR(500) NOT NULL,
    notes       VARCHAR(1000) NULL,
    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL
);
CREATE INDEX idx_events_time ON security_events (event_time);
CREATE INDEX idx_events_ip_time ON security_events (source_ip, event_time);
CREATE INDEX idx_events_type_time ON security_events (event_type, event_time);
CREATE INDEX idx_events_severity ON security_events (severity);

CREATE TABLE detection_rules (
    code           VARCHAR(40)  NOT NULL PRIMARY KEY,
    threshold      INT          NOT NULL,
    window_minutes INT          NOT NULL,
    severity       VARCHAR(10)  NOT NULL,
    enabled        BOOLEAN      NOT NULL DEFAULT TRUE,
    updated_at     DATETIME(6)  NOT NULL
);

CREATE TABLE alerts (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    rule_code      VARCHAR(40)  NOT NULL,
    title          VARCHAR(200) NOT NULL,
    description    VARCHAR(500) NOT NULL,
    severity       VARCHAR(10)  NOT NULL,
    status         VARCHAR(20)  NOT NULL,
    source_ip      VARCHAR(45)  NOT NULL,
    event_count    INT          NOT NULL,
    first_seen     DATETIME(6)  NOT NULL,
    last_seen      DATETIME(6)  NOT NULL,
    assignee_id    BIGINT       NULL,
    version        BIGINT       NOT NULL DEFAULT 0,
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    CONSTRAINT fk_alerts_rule FOREIGN KEY (rule_code) REFERENCES detection_rules (code),
    CONSTRAINT fk_alerts_assignee FOREIGN KEY (assignee_id) REFERENCES users (id)
);
CREATE INDEX idx_alerts_status_severity ON alerts (status, severity);
CREATE INDEX idx_alerts_ip ON alerts (source_ip);

-- The events that caused each alert.
CREATE TABLE alert_events (
    alert_id BIGINT NOT NULL,
    event_id BIGINT NOT NULL,
    PRIMARY KEY (alert_id, event_id),
    CONSTRAINT fk_alert_events_alert FOREIGN KEY (alert_id) REFERENCES alerts (id) ON DELETE CASCADE,
    CONSTRAINT fk_alert_events_event FOREIGN KEY (event_id) REFERENCES security_events (id) ON DELETE CASCADE
);

CREATE TABLE alert_notes (
    id         BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    alert_id   BIGINT        NOT NULL,
    author     VARCHAR(50)   NOT NULL,
    body       VARCHAR(1000) NOT NULL,
    created_at DATETIME(6)   NOT NULL,
    CONSTRAINT fk_alert_notes_alert FOREIGN KEY (alert_id) REFERENCES alerts (id) ON DELETE CASCADE
);

-- Append-only. Every row stores the hash of the row before it, so an edited
-- or deleted row breaks the chain and is reported by the integrity check.
CREATE TABLE audit_logs (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    created_at  DATETIME(6)  NOT NULL,
    action      VARCHAR(40)  NOT NULL,
    actor       VARCHAR(100) NOT NULL,
    success     BOOLEAN      NOT NULL,
    target_type VARCHAR(30)  NULL,
    target_id   VARCHAR(50)  NULL,
    details     VARCHAR(500) NULL,
    ip_address  VARCHAR(45)  NULL,
    prev_hash   CHAR(64)     NOT NULL,
    hash        CHAR(64)     NOT NULL
);
CREATE INDEX idx_audit_time ON audit_logs (created_at);
CREATE INDEX idx_audit_action_ip ON audit_logs (action, ip_address, created_at);
CREATE INDEX idx_audit_target ON audit_logs (target_type, target_id);

-- Single row, locked while an audit entry is appended.
CREATE TABLE audit_chain (
    id        INT      NOT NULL PRIMARY KEY,
    last_id   BIGINT   NOT NULL,
    last_hash CHAR(64) NOT NULL
);
INSERT INTO audit_chain (id, last_id, last_hash)
VALUES (1, 0, '0000000000000000000000000000000000000000000000000000000000000000');

INSERT INTO detection_rules (code, threshold, window_minutes, severity, enabled, updated_at) VALUES
    ('BRUTE_FORCE_LOGIN',        5, 10, 'HIGH',     TRUE, CURRENT_TIMESTAMP),
    ('PASSWORD_SPRAYING',        4, 15, 'CRITICAL', TRUE, CURRENT_TIMESTAMP),
    ('LOGIN_AFTER_FAILURES',     3, 15, 'CRITICAL', TRUE, CURRENT_TIMESTAMP),
    ('PROTECTED_ENDPOINT_PROBE', 5, 10, 'HIGH',     TRUE, CURRENT_TIMESTAMP),
    ('INJECTION_ATTACK',         2, 15, 'CRITICAL', TRUE, CURRENT_TIMESTAMP),
    ('PORT_SCAN_ACTIVITY',       3, 10, 'MEDIUM',   TRUE, CURRENT_TIMESTAMP),
    ('BULK_DATA_EXPORT',         3, 30, 'MEDIUM',   TRUE, CURRENT_TIMESTAMP),
    ('RATE_LIMIT_ABUSE',         4, 10, 'LOW',      TRUE, CURRENT_TIMESTAMP);
