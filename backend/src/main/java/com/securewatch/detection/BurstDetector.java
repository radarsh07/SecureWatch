package com.securewatch.detection;

import com.securewatch.event.EventType;
import com.securewatch.event.SecurityEvent;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Sliding-window pattern matching. Pure logic with no database access, so it is easy to test.
 *
 * <p>A window of the rule's length moves over the events of one IP address. Whenever the events inside
 * it meet the rule, they form a burst; overlapping windows are merged, so one long attack gives one
 * burst rather than dozens.
 */
final class BurstDetector {

    private BurstDetector() {}

    /** @param events events of a single IP address, oldest first, only of the rule's event types */
    static List<List<SecurityEvent>> find(RuleCode.Mode mode, int threshold, Duration window,
                                          List<SecurityEvent> events) {
        List<int[]> ranges = new ArrayList<>();
        int left = 0;
        for (int right = 0; right < events.size(); right++) {
            while (Duration.between(events.get(left).getEventTime(), events.get(right).getEventTime())
                    .compareTo(window) > 0) {
                left++;
            }
            if (matches(mode, threshold, events.subList(left, right + 1))) {
                int[] last = ranges.isEmpty() ? null : ranges.get(ranges.size() - 1);
                if (last != null && left <= last[1]) {
                    last[1] = right;
                } else {
                    ranges.add(new int[] {left, right});
                }
            }
        }
        return ranges.stream().map(r -> List.copyOf(events.subList(r[0], r[1] + 1))).toList();
    }

    private static boolean matches(RuleCode.Mode mode, int threshold, List<SecurityEvent> window) {
        return switch (mode) {
            case COUNT -> window.size() >= threshold;
            case DISTINCT_USERS -> window.stream().map(SecurityEvent::getUsername)
                    .filter(Objects::nonNull).map(String::toLowerCase).distinct().count() >= threshold;
            case SUCCESS_AFTER_FAILURES ->
                    window.get(window.size() - 1).getEventType() == EventType.LOGIN_SUCCESS
                    && window.stream().filter(e -> e.getEventType() == EventType.LOGIN_FAILED).count() >= threshold;
        };
    }
}
