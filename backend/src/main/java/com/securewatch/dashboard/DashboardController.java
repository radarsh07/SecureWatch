package com.securewatch.dashboard;

import com.securewatch.alert.Alert;
import com.securewatch.alert.AlertDtos.AlertView;
import com.securewatch.alert.AlertRepository;
import com.securewatch.alert.AlertStatus;
import com.securewatch.common.ApiException;
import com.securewatch.common.IpAddresses;
import com.securewatch.common.Severity;
import com.securewatch.event.EventDtos.EventView;
import com.securewatch.event.EventRepository;
import com.securewatch.event.EventRepository.IpSpan;
import com.securewatch.event.EventStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardController {

    private final EventRepository events;
    private final AlertRepository alerts;

    public record Bucket(Instant from, Instant to, Map<Severity, Integer> counts) {}

    public record Count(String name, long total) {}

    public record Dashboard(long totalEvents, long eventsInRange, long eventsInPreviousRange, long newEvents,
                            long totalAlerts, long activeAlerts,
                            Map<Severity, Long> activeAlertsBySeverity, Map<Severity, Long> alertsBySeverity,
                            Map<AlertStatus, Long> alertsByStatus,
                            List<Bucket> timeline, List<Count> topSources, List<Count> eventTypes,
                            List<EventView> recentEvents, List<AlertView> urgentAlerts) {}

    public record IpProfile(String ip, int riskScore, long totalEvents, Instant firstSeen, Instant lastSeen,
                            List<Count> eventTypes, List<String> usernames, List<AlertView> alerts) {}

    /** How the time range is cut into columns. */
    enum Range {
        DAY(24, 1), WEEK(28, 6), MONTH(30, 24);

        final int buckets;
        final Duration step;

        Range(int buckets, int hours) {
            this.buckets = buckets;
            this.step = Duration.ofHours(hours);
        }
    }

    @GetMapping("/dashboard")
    public Dashboard dashboard(@RequestParam(defaultValue = "DAY") Range range) {
        Instant now = Instant.now();
        Instant from = now.minus(range.step.multipliedBy(range.buckets));
        Instant previousFrom = from.minus(Duration.between(from, now));

        Map<Severity, Long> activeBySeverity = zeros(Severity.class);
        Map<Severity, Long> bySeverity = zeros(Severity.class);
        Map<AlertStatus, Long> byStatus = zeros(AlertStatus.class);
        for (AlertRepository.Tally tally : alerts.tally()) {
            bySeverity.merge(tally.getSeverity(), tally.getTotal(), Long::sum);
            byStatus.merge(tally.getStatus(), tally.getTotal(), Long::sum);
            if (tally.getStatus().isActive()) {
                activeBySeverity.merge(tally.getSeverity(), tally.getTotal(), Long::sum);
            }
        }

        return new Dashboard(
                events.count(), events.countByEventTimeAfter(from), events.countByEventTimeBetween(previousFrom, from),
                events.countByStatus(EventStatus.NEW),
                sum(bySeverity), sum(activeBySeverity), activeBySeverity, bySeverity, byStatus,
                timeline(range, from),
                events.topSources(from, PageRequest.of(0, 6)).stream()
                        .map(c -> new Count(c.getName(), c.getTotal())).toList(),
                events.countByType(from).stream().map(c -> new Count(c.getName().name(), c.getTotal())).toList(),
                events.findTop8ByOrderByEventTimeDescIdDesc().stream().map(EventView::of).toList(),
                alerts.mostUrgent(PageRequest.of(0, 5)).stream().map(AlertView::of).toList());
    }

    private List<Bucket> timeline(Range range, Instant from) {
        List<Map<Severity, Integer>> counts = new ArrayList<>();
        for (int i = 0; i < range.buckets; i++) {
            Map<Severity, Integer> empty = new EnumMap<>(Severity.class);
            for (Severity severity : Severity.values()) {
                empty.put(severity, 0);
            }
            counts.add(empty);
        }
        for (EventRepository.TimePoint point : events.timePointsSince(from)) {
            long index = Duration.between(from, point.getEventTime()).toMillis() / range.step.toMillis();
            counts.get((int) Math.min(index, range.buckets - 1L)).merge(point.getSeverity(), 1, Integer::sum);
        }
        List<Bucket> buckets = new ArrayList<>();
        for (int i = 0; i < range.buckets; i++) {
            Instant start = from.plus(range.step.multipliedBy(i));
            buckets.add(new Bucket(start, start.plus(range.step), counts.get(i)));
        }
        return buckets;
    }

    /** Everything known about one address, for investigations. */
    @GetMapping("/ips/{ip}")
    public IpProfile ip(@PathVariable String ip) {
        String address = IpAddresses.normalize(ip)
                .orElseThrow(() -> ApiException.badRequest("That is not a valid IP address."));
        IpSpan span = events.spanForIp(address);
        if (span.getTotal() == 0) {
            throw ApiException.notFound("Activity from " + address);
        }
        List<Alert> found = alerts.findBySourceIpOrderByLastSeenDesc(address);
        return new IpProfile(address, riskScore(found), span.getTotal(), span.getFirstSeen(), span.getLastSeen(),
                events.countByTypeForIp(address).stream()
                        .map(c -> new Count(c.getName().name(), c.getTotal())).toList(),
                events.usernamesForIp(address, PageRequest.of(0, 20)),
                found.stream().map(AlertView::of).toList());
    }

    /** 0 to 100: the sum of the active alerts' weights. Closed alerts no longer count. */
    private static int riskScore(List<Alert> found) {
        int score = found.stream().filter(a -> a.getStatus().isActive()).mapToInt(a -> switch (a.getSeverity()) {
            case CRITICAL -> 60;
            case HIGH -> 35;
            case MEDIUM -> 15;
            case LOW -> 5;
        }).sum();
        return Math.min(score, 100);
    }

    private static <E extends Enum<E>> Map<E, Long> zeros(Class<E> type) {
        Map<E, Long> map = new EnumMap<>(type);
        for (E value : type.getEnumConstants()) {
            map.put(value, 0L);
        }
        return map;
    }

    private static long sum(Map<?, Long> map) {
        return map.values().stream().mapToLong(Long::longValue).sum();
    }
}
