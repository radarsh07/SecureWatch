package com.securewatch.detection;

import static org.assertj.core.api.Assertions.assertThat;

import com.securewatch.event.EventType;
import com.securewatch.event.SecurityEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BurstDetectorTest {

    private static final Instant START = Instant.parse("2026-12-20T10:00:00Z");
    private static final Duration TEN_MINUTES = Duration.ofMinutes(10);

    private static SecurityEvent event(int minute, EventType type, String username) {
        SecurityEvent event = new SecurityEvent();
        event.setEventTime(START.plus(Duration.ofMinutes(minute)));
        event.setEventType(type);
        event.setUsername(username);
        return event;
    }

    private static List<SecurityEvent> failures(int... minutes) {
        List<SecurityEvent> events = new ArrayList<>();
        for (int minute : minutes) {
            events.add(event(minute, EventType.LOGIN_FAILED, "admin"));
        }
        return events;
    }

    @Test
    void staysQuietBelowTheThreshold() {
        assertThat(BurstDetector.find(RuleCode.Mode.COUNT, 5, TEN_MINUTES, failures(0, 1, 2, 3))).isEmpty();
    }

    @Test
    void staysQuietWhenEventsAreSpreadOut() {
        assertThat(BurstDetector.find(RuleCode.Mode.COUNT, 5, TEN_MINUTES, failures(0, 5, 10, 15, 20, 25))).isEmpty();
    }

    @Test
    void firesExactlyAtTheThresholdAndWindowEdge() {
        assertThat(BurstDetector.find(RuleCode.Mode.COUNT, 5, TEN_MINUTES, failures(0, 2, 4, 6, 10)))
                .singleElement().satisfies(burst -> assertThat(burst).hasSize(5));
    }

    @Test
    void reportsOneLongAttackAsOneBurst() {
        assertThat(BurstDetector.find(RuleCode.Mode.COUNT, 3, TEN_MINUTES, failures(0, 4, 8, 12, 16, 20, 24)))
                .singleElement().satisfies(burst -> assertThat(burst).hasSize(7));
    }

    @Test
    void separatesAttacksThatAreFarApart() {
        assertThat(BurstDetector.find(RuleCode.Mode.COUNT, 3, TEN_MINUTES, failures(0, 1, 2, 60, 61, 62))).hasSize(2);
    }

    @Test
    void sprayingNeedsDifferentAccounts() {
        List<SecurityEvent> events = List.of(
                event(0, EventType.LOGIN_FAILED, "alice"), event(1, EventType.LOGIN_FAILED, "bob"),
                event(2, EventType.LOGIN_FAILED, "Alice"), event(3, EventType.LOGIN_FAILED, "carol"));
        assertThat(BurstDetector.find(RuleCode.Mode.DISTINCT_USERS, 3, TEN_MINUTES, events)).hasSize(1);
        assertThat(BurstDetector.find(RuleCode.Mode.DISTINCT_USERS, 4, TEN_MINUTES, events)).isEmpty();
    }

    @Test
    void takeoverNeedsTheSuccessAfterTheFailures() {
        List<SecurityEvent> events = new ArrayList<>(failures(1, 2, 3));
        events.add(event(4, EventType.LOGIN_SUCCESS, "admin"));
        assertThat(BurstDetector.find(RuleCode.Mode.SUCCESS_AFTER_FAILURES, 3, TEN_MINUTES, events)).hasSize(1);

        List<SecurityEvent> successFirst = new ArrayList<>();
        successFirst.add(event(0, EventType.LOGIN_SUCCESS, "admin"));
        successFirst.addAll(failures(1, 2, 3));
        assertThat(BurstDetector.find(RuleCode.Mode.SUCCESS_AFTER_FAILURES, 3, TEN_MINUTES, successFirst)).isEmpty();
    }
}
