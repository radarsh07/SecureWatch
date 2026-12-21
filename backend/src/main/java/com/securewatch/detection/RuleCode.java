package com.securewatch.detection;

import static com.securewatch.event.EventType.DATA_EXPORT;
import static com.securewatch.event.EventType.LOGIN_FAILED;
import static com.securewatch.event.EventType.LOGIN_SUCCESS;
import static com.securewatch.event.EventType.PORT_SCAN;
import static com.securewatch.event.EventType.RATE_LIMIT_EXCEEDED;
import static com.securewatch.event.EventType.SQL_INJECTION;
import static com.securewatch.event.EventType.UNAUTHORIZED_ACCESS;
import static com.securewatch.event.EventType.XSS_ATTEMPT;

import com.securewatch.event.EventType;
import java.util.Set;
import lombok.Getter;

/**
 * What each rule looks for. Threshold, time window, severity and on/off live in the
 * detection_rules table so an admin can tune them without a new release.
 */
@Getter
public enum RuleCode {
    BRUTE_FORCE_LOGIN("Brute-force login",
            "Repeated failed logins from one IP address.",
            "T1110.001", "Password Guessing", Mode.COUNT, LOGIN_FAILED),
    PASSWORD_SPRAYING("Password spraying",
            "One IP address fails to log in to several different accounts.",
            "T1110.003", "Password Spraying", Mode.DISTINCT_USERS, LOGIN_FAILED),
    LOGIN_AFTER_FAILURES("Login after repeated failures",
            "A login succeeds right after several failures from the same IP address. The account may be compromised.",
            "T1078", "Valid Accounts", Mode.SUCCESS_AFTER_FAILURES, LOGIN_FAILED, LOGIN_SUCCESS),
    PROTECTED_ENDPOINT_PROBE("Protected endpoint probing",
            "Repeated denied requests to protected endpoints from one IP address.",
            "T1595.003", "Wordlist Scanning", Mode.COUNT, UNAUTHORIZED_ACCESS),
    INJECTION_ATTACK("Injection attack",
            "Repeated SQL injection or cross-site scripting payloads from one IP address.",
            "T1190", "Exploit Public-Facing Application", Mode.COUNT, SQL_INJECTION, XSS_ATTEMPT),
    PORT_SCAN_ACTIVITY("Port scanning",
            "Repeated port scans from one IP address.",
            "T1046", "Network Service Discovery", Mode.COUNT, PORT_SCAN),
    BULK_DATA_EXPORT("Bulk data export",
            "Several data exports from one IP address in a short time.",
            "T1567", "Exfiltration Over Web Service", Mode.COUNT, DATA_EXPORT),
    RATE_LIMIT_ABUSE("Rate-limit abuse",
            "One IP address keeps exceeding the request rate limit.",
            "T1499", "Endpoint Denial of Service", Mode.COUNT, RATE_LIMIT_EXCEEDED);

    enum Mode { COUNT, DISTINCT_USERS, SUCCESS_AFTER_FAILURES }

    private final String title;
    private final String description;
    /** MITRE ATT&CK technique this rule maps to. */
    private final String mitreId;
    private final String mitreName;
    private final Mode mode;
    private final Set<EventType> eventTypes;

    RuleCode(String title, String description, String mitreId, String mitreName, Mode mode, EventType... types) {
        this.title = title;
        this.description = description;
        this.mitreId = mitreId;
        this.mitreName = mitreName;
        this.mode = mode;
        this.eventTypes = Set.of(types);
    }
}
