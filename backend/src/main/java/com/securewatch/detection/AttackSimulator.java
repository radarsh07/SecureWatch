package com.securewatch.detection;

import com.securewatch.common.Severity;
import com.securewatch.event.EventDtos.NewEvent;
import com.securewatch.event.EventService;
import com.securewatch.event.EventType;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Writes realistic log events for a chosen attack so the detection can be demonstrated live.
 * It only adds rows to the event table; nothing is sent over the network.
 */
@Component
@RequiredArgsConstructor
public class AttackSimulator {

    private static final int SECONDS_BETWEEN_EVENTS = 12;

    private final EventService eventService;

    public enum Scenario { BRUTE_FORCE, PASSWORD_SPRAYING, ACCOUNT_TAKEOVER, ENDPOINT_PROBE, INJECTION }

    public record Result(String sourceIp, int events, List<Long> newAlertIds) {}

    private record Step(EventType type, Severity severity, String username, String endpoint, String description) {}

    public Result run(Scenario scenario) {
        List<Step> steps = steps(scenario);
        // 203.0.113.0/24 is reserved for documentation, so it never belongs to a real host.
        String ip = "203.0.113." + ThreadLocalRandom.current().nextInt(1, 255);
        Instant start = Instant.now().minusSeconds((long) steps.size() * SECONDS_BETWEEN_EVENTS);
        List<NewEvent> batch = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            batch.add(new NewEvent(start.plusSeconds((long) i * SECONDS_BETWEEN_EVENTS), ip, s.type(), s.severity(),
                    s.username(), s.endpoint(), "[Simulated] " + s.description()));
        }
        return new Result(ip, batch.size(), eventService.ingest(batch).newAlertIds());
    }

    private static List<Step> steps(Scenario scenario) {
        List<Step> steps = new ArrayList<>();
        switch (scenario) {
            case BRUTE_FORCE -> {
                for (int i = 1; i <= 8; i++) {
                    steps.add(failedLogin("admin", "attempt " + i));
                }
            }
            case PASSWORD_SPRAYING -> {
                for (String user : List.of("alice", "bob", "carol", "dave", "erin", "frank")) {
                    steps.add(failedLogin(user, "common password tried"));
                }
            }
            case ACCOUNT_TAKEOVER -> {
                for (int i = 1; i <= 4; i++) {
                    steps.add(failedLogin("finance.lead", "attempt " + i));
                }
                steps.add(new Step(EventType.LOGIN_SUCCESS, Severity.MEDIUM, "finance.lead", "/login",
                        "Successful login for 'finance.lead' after repeated failures"));
            }
            case ENDPOINT_PROBE -> {
                for (String path : List.of("/admin", "/api/users", "/actuator/env", "/.env", "/backup.zip",
                        "/api/admin/config", "/wp-admin")) {
                    steps.add(new Step(EventType.UNAUTHORIZED_ACCESS, Severity.MEDIUM, null, path,
                            "403 Forbidden on protected endpoint " + path));
                }
            }
            case INJECTION -> {
                steps.add(new Step(EventType.SQL_INJECTION, Severity.HIGH, null, "/api/products",
                        "SQL injection payload in parameter 'id': 1' OR '1'='1"));
                steps.add(new Step(EventType.SQL_INJECTION, Severity.HIGH, null, "/api/products",
                        "SQL injection payload in parameter 'id': UNION SELECT username, password"));
                steps.add(new Step(EventType.XSS_ATTEMPT, Severity.HIGH, null, "/search",
                        "Script tag in parameter 'q': <script>document.cookie</script>"));
            }
        }
        return steps;
    }

    private static Step failedLogin(String username, String detail) {
        return new Step(EventType.LOGIN_FAILED, Severity.MEDIUM, username, "/login",
                "Failed login for '" + username + "' (" + detail + ")");
    }
}
