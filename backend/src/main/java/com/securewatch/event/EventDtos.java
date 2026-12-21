package com.securewatch.event;

import com.securewatch.common.Severity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class EventDtos {

    private EventDtos() {}

    public record EventView(Long id, Instant eventTime, String sourceIp, EventType eventType, Severity severity,
                            EventStatus status, String username, String endpoint, String description,
                            String notes, long version, Instant updatedAt) {
        public static EventView of(SecurityEvent e) {
            return new EventView(e.getId(), e.getEventTime(), e.getSourceIp(), e.getEventType(), e.getSeverity(),
                    e.getStatus(), e.getUsername(), e.getEndpoint(), e.getDescription(), e.getNotes(),
                    e.getVersion(), e.getUpdatedAt());
        }
    }

    /** eventTime may be left out, meaning "now". */
    public record NewEvent(@PastOrPresent(message = "cannot be in the future") Instant eventTime,
                           @NotBlank(message = "is required") @Size(max = 45, message = "is too long") String sourceIp,
                           @NotNull(message = "is required") EventType eventType,
                           @NotNull(message = "is required") Severity severity,
                           @Size(max = 100, message = "must be at most 100 characters") String username,
                           @Size(max = 255, message = "must be at most 255 characters") String endpoint,
                           @NotBlank(message = "is required")
                           @Size(max = 500, message = "must be at most 500 characters") String description) {}

    /** version is the one the editor loaded; a stale one is rejected instead of overwriting newer work. */
    public record EventUpdate(@NotNull(message = "is required") Severity severity,
                              @NotNull(message = "is required") EventStatus status,
                              @Size(max = 1000, message = "must be at most 1000 characters") String notes,
                              @NotNull(message = "is required") Long version) {}
}
