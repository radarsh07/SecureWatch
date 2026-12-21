package com.securewatch.config;

import com.securewatch.alert.Alert;
import com.securewatch.alert.AlertDtos.StatusChange;
import com.securewatch.alert.AlertRepository;
import com.securewatch.alert.AlertService;
import com.securewatch.alert.AlertStatus;
import com.securewatch.common.Severity;
import com.securewatch.event.EventCsv;
import com.securewatch.event.EventDtos.NewEvent;
import com.securewatch.event.EventRepository;
import com.securewatch.event.EventService;
import com.securewatch.user.Role;
import com.securewatch.user.User;
import com.securewatch.user.UserRepository;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Fills an empty database with demo users, sample events and the alerts found in them. */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "securewatch.seed.enabled", havingValue = "true")
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    static final String SAMPLE_FILE = "sample-data/security-events.csv";

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final EventRepository events;
    private final EventService eventService;
    private final AlertRepository alerts;
    private final AlertService alertService;
    private final AppProperties properties;

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (users.count() == 0) {
            addUser("admin", "Adarsh Ray", Role.ADMIN, properties.seed().adminPassword());
            addUser("analyst", "Rohit Sharma", Role.ANALYST, properties.seed().analystPassword());
        }
        if (events.count() == 0) {
            seedEvents();
        }
    }

    private void addUser(String username, String fullName, Role role, String password) {
        User user = new User();
        user.setUsername(username);
        user.setFullName(fullName);
        user.setRole(role);
        user.setPasswordHash(passwords.encode(password));
        user.setDemoAccount(true);
        users.save(user);
    }

    private void seedEvents() throws IOException {
        EventCsv.Parsed sample;
        try (var reader = new InputStreamReader(
                new ClassPathResource(SAMPLE_FILE).getInputStream(), StandardCharsets.UTF_8)) {
            sample = EventCsv.read(reader);
        }
        if (!sample.errors().isEmpty()) {
            throw new IllegalStateException("Bad sample data: " + sample.errors().get(0));
        }
        // Move the whole file so its last event happened a moment ago; the dashboard then never looks stale.
        Instant latest = sample.events().stream().map(NewEvent::eventTime).max(Instant::compareTo).orElseThrow();
        Duration shift = Duration.between(latest, Instant.now().minus(Duration.ofMinutes(2)));
        List<NewEvent> shifted = sample.events().stream().map(e -> new NewEvent(e.eventTime().plus(shift),
                e.sourceIp(), e.eventType(), e.severity(), e.username(), e.endpoint(), e.description())).toList();
        int alertCount = eventService.ingest(shifted).newAlertIds().size();
        triageOldAlerts();
        log.info("Seeded {} sample events, which raised {} alerts.", shifted.size(), alertCount);
    }

    /** Gives the older alerts a realistic history, so every status is represented. */
    private void triageOldAlerts() {
        Long analyst = users.findByUsername("analyst").map(User::getId).orElse(null);
        Instant cutoff = Instant.now().minus(Duration.ofHours(30));
        List<Alert> old = alerts.findAll().stream().filter(a -> a.getLastSeen().isBefore(cutoff))
                .sorted(Comparator.comparing(Alert::getLastSeen)).toList();
        int index = 0;
        for (Alert alert : old) {
            alertService.assign(alert.getId(), analyst, "analyst");
            if (alert.getSeverity() == Severity.LOW) {
                close(alert, AlertStatus.FALSE_POSITIVE, "Matches the scheduled load test. No action needed.");
            } else if (index++ % 3 == 2) {
                alertService.changeStatus(alert.getId(),
                        new StatusChange(AlertStatus.INVESTIGATING, "Checking server logs for the same address."),
                        "analyst");
            } else {
                close(alert, AlertStatus.RESOLVED, "Address blocked at the firewall. No sign of a successful breach.");
            }
        }
    }

    private void close(Alert alert, AlertStatus status, String note) {
        alertService.changeStatus(alert.getId(), new StatusChange(status, note), "analyst");
    }
}
