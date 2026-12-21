package com.securewatch.detection;

import com.securewatch.alert.Alert;
import com.securewatch.alert.AlertRepository;
import com.securewatch.alert.AlertStatus;
import com.securewatch.audit.AuditAction;
import com.securewatch.audit.AuditService;
import com.securewatch.event.EventRepository;
import com.securewatch.event.SecurityEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Turns suspicious bursts of events into alerts. Scanning the same events twice never duplicates an alert. */
@Service
public class DetectionService {

    private static final Duration FULL_SCAN = Duration.ofDays(30);

    private final DetectionRuleRepository rules;
    private final EventRepository events;
    private final AlertRepository alerts;
    private final AuditService audit;
    private final TransactionTemplate transaction;

    public DetectionService(DetectionRuleRepository rules, EventRepository events, AlertRepository alerts,
                            AuditService audit, PlatformTransactionManager transactionManager) {
        this.rules = rules;
        this.events = events;
        this.alerts = alerts;
        this.audit = audit;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /** Scans every address over the last 30 days. */
    public List<Long> scanAll() {
        Instant now = Instant.now();
        return scan(null, now.minus(FULL_SCAN), now);
    }

    /**
     * Scans the given addresses (all when null) and returns the ids of newly created alerts.
     * One scan runs at a time, and commits before the next starts, so two scans cannot both
     * create an alert for the same burst.
     */
    public synchronized List<Long> scan(Collection<String> ips, Instant from, Instant to) {
        return transaction.execute(status -> {
            List<Long> created = new ArrayList<>();
            for (DetectionRule rule : rules.findAll()) {
                if (rule.isEnabled()) {
                    eventsByIp(rule, ips, from, to).forEach((ip, list) -> created.addAll(apply(rule, ip, list)));
                }
            }
            return created;
        });
    }

    private Map<String, List<SecurityEvent>> eventsByIp(DetectionRule rule, Collection<String> ips,
                                                        Instant from, Instant to) {
        var types = rule.getCode().getEventTypes();
        List<SecurityEvent> found = ips == null
                ? events.findByEventTypeInAndEventTimeBetweenOrderByEventTimeAscIdAsc(types, from, to)
                : events.findBySourceIpInAndEventTypeInAndEventTimeBetweenOrderByEventTimeAscIdAsc(
                        ips, types, from, to);
        return found.stream().collect(
                Collectors.groupingBy(SecurityEvent::getSourceIp, LinkedHashMap::new, Collectors.toList()));
    }

    private List<Long> apply(DetectionRule rule, String ip, List<SecurityEvent> list) {
        List<Long> created = new ArrayList<>();
        for (List<SecurityEvent> burst : findBursts(rule, list)) {
            List<Alert> related = alerts.findByRuleAndEvents(rule.getCode(), burst);
            Optional<Alert> active = related.stream().filter(a -> a.getStatus().isActive()).findFirst();
            if (active.isPresent()) {
                extend(active.get(), burst);
                continue;
            }
            // Events an analyst already closed must not raise the alarm again; only fresh ones count.
            Set<Long> handled = related.stream().flatMap(a -> a.getEvents().stream())
                    .map(SecurityEvent::getId).collect(Collectors.toSet());
            List<SecurityEvent> fresh = burst.stream().filter(e -> !handled.contains(e.getId())).toList();
            for (List<SecurityEvent> freshBurst : handled.isEmpty() ? List.of(burst) : findBursts(rule, fresh)) {
                created.add(raise(rule, ip, freshBurst));
            }
        }
        return created;
    }

    private static List<List<SecurityEvent>> findBursts(DetectionRule rule, List<SecurityEvent> list) {
        return BurstDetector.find(rule.getCode().getMode(), rule.getThreshold(),
                Duration.ofMinutes(rule.getWindowMinutes()), list);
    }

    private static void extend(Alert alert, List<SecurityEvent> burst) {
        if (alert.getEvents().addAll(burst)) {
            refresh(alert);
        }
    }

    private Long raise(DetectionRule rule, String ip, List<SecurityEvent> burst) {
        Alert alert = new Alert();
        alert.setRuleCode(rule.getCode());
        alert.setTitle(rule.getCode().getTitle() + " from " + ip);
        alert.setSeverity(rule.getSeverity());
        alert.setStatus(AlertStatus.OPEN);
        alert.setSourceIp(ip);
        alert.getEvents().addAll(burst);
        refresh(alert);
        alerts.saveAndFlush(alert);
        audit.record(AuditAction.ALERT_CREATED, AuditService.SYSTEM, true, "ALERT", alert.getId(),
                alert.getSeverity() + ": " + alert.getTitle());
        return alert.getId();
    }

    /** Recalculates the summary fields from the linked events. */
    private static void refresh(Alert alert) {
        Set<SecurityEvent> linked = alert.getEvents();
        alert.setEventCount(linked.size());
        alert.setFirstSeen(linked.stream().map(SecurityEvent::getEventTime).min(Instant::compareTo).orElseThrow());
        alert.setLastSeen(linked.stream().map(SecurityEvent::getEventTime).max(Instant::compareTo).orElseThrow());
        long minutes = Math.max(1, Duration.between(alert.getFirstSeen(), alert.getLastSeen()).toMinutes());
        long accounts = linked.stream().map(SecurityEvent::getUsername).filter(Objects::nonNull).distinct().count();
        long endpoints = linked.stream().map(SecurityEvent::getEndpoint).filter(Objects::nonNull).distinct().count();
        String scope = accounts > 0 ? ", " + plural(accounts, "account") + " involved"
                : endpoints > 0 ? ", " + plural(endpoints, "endpoint") + " targeted" : "";
        alert.setDescription(plural(linked.size(), "matching event") + " within " + plural(minutes, "minute")
                + scope + ". " + alert.getRuleCode().getDescription());
    }

    private static String plural(long count, String noun) {
        return count + " " + noun + (count == 1 ? "" : "s");
    }
}
