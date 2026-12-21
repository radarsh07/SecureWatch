package com.securewatch.event;

import com.securewatch.audit.AuditAction;
import com.securewatch.audit.AuditService;
import com.securewatch.common.ApiException;
import com.securewatch.common.IpAddresses;
import com.securewatch.common.Requests;
import com.securewatch.detection.DetectionService;
import com.securewatch.event.EventDtos.EventUpdate;
import com.securewatch.event.EventDtos.EventView;
import com.securewatch.event.EventDtos.NewEvent;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EventService {

    /** Context loaded around new events, so an attack that is still going on extends its alert. */
    private static final Duration CONTEXT = Duration.ofHours(24);

    private final EventRepository events;
    private final DetectionService detection;
    private final AuditService audit;

    public record IngestResult(List<SecurityEvent> events, List<Long> newAlertIds) {}

    /** Stores the events, then runs detection for the addresses involved. */
    public IngestResult ingest(List<NewEvent> batch) {
        if (batch.isEmpty()) {
            return new IngestResult(List.of(), List.of());
        }
        List<SecurityEvent> saved = events.saveAll(batch.stream().map(EventService::toEntity).toList());
        Instant first = saved.stream().map(SecurityEvent::getEventTime).min(Instant::compareTo).orElseThrow();
        Instant last = saved.stream().map(SecurityEvent::getEventTime).max(Instant::compareTo).orElseThrow();
        List<Long> alertIds = detection.scan(
                saved.stream().map(SecurityEvent::getSourceIp).collect(Collectors.toSet()),
                first.minus(CONTEXT), last.plus(CONTEXT));
        return new IngestResult(saved, alertIds);
    }

    @Transactional
    public EventView update(long id, EventUpdate change, String actor) {
        SecurityEvent event = events.findById(id).orElseThrow(() -> ApiException.notFound("Event " + id));
        if (event.getVersion() != change.version()) {
            throw ApiException.conflict("Someone else changed this event. Reload it and try again.");
        }
        String notes = blankToNull(change.notes());

        List<String> changes = new ArrayList<>();
        if (event.getSeverity() != change.severity()) {
            changes.add("severity " + event.getSeverity() + " → " + change.severity());
        }
        if (event.getStatus() != change.status()) {
            changes.add("status " + event.getStatus() + " → " + change.status());
        }
        if (!Objects.equals(event.getNotes(), notes)) {
            changes.add("notes edited");
        }
        if (!changes.isEmpty()) {
            event.setSeverity(change.severity());
            event.setStatus(change.status());
            event.setNotes(notes);
            events.saveAndFlush(event);
            audit.record(AuditAction.EVENT_UPDATED, actor, true, "EVENT", id, String.join(", ", changes));
        }
        return EventView.of(event);
    }

    private static SecurityEvent toEntity(NewEvent input) {
        SecurityEvent event = new SecurityEvent();
        event.setEventTime((input.eventTime() == null ? Instant.now() : input.eventTime())
                .truncatedTo(ChronoUnit.MICROS));
        event.setSourceIp(IpAddresses.normalize(input.sourceIp())
                .orElseThrow(() -> ApiException.badRequest("Source IP must be a valid IPv4 or IPv6 address.")));
        event.setEventType(input.eventType());
        event.setSeverity(input.severity());
        event.setUsername(blankToNull(Requests.clip(input.username(), 100)));
        event.setEndpoint(blankToNull(Requests.clip(input.endpoint(), 255)));
        event.setDescription(Requests.clip(input.description().trim(), 500));
        return event;
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
