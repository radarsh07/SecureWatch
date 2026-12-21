package com.securewatch.alert;

import com.securewatch.audit.AuditController.AuditView;
import com.securewatch.common.Severity;
import com.securewatch.detection.RuleCode;
import com.securewatch.event.EventDtos.EventView;
import com.securewatch.user.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class AlertDtos {

    private AlertDtos() {}

    public record Person(Long id, String username, String fullName) {
        public static Person of(User u) {
            return u == null ? null : new Person(u.getId(), u.getUsername(), u.getFullName());
        }
    }

    public record AlertView(Long id, RuleCode ruleCode, String ruleTitle, String mitreId, String mitreName,
                            String title, String description, Severity severity, AlertStatus status, String sourceIp,
                            int eventCount, Instant firstSeen, Instant lastSeen, Person assignee, Instant createdAt) {
        public static AlertView of(Alert a) {
            RuleCode rule = a.getRuleCode();
            return new AlertView(a.getId(), rule, rule.getTitle(), rule.getMitreId(), rule.getMitreName(),
                    a.getTitle(), a.getDescription(), a.getSeverity(), a.getStatus(), a.getSourceIp(),
                    a.getEventCount(), a.getFirstSeen(), a.getLastSeen(), Person.of(a.getAssignee()), a.getCreatedAt());
        }
    }

    public record NoteView(Long id, String author, String body, Instant createdAt) {
        static NoteView of(AlertNote n) {
            return new NoteView(n.getId(), n.getAuthor(), n.getBody(), n.getCreatedAt());
        }
    }

    /** events holds the latest ones only; eventCount in the alert is the full number. */
    public record AlertDetail(AlertView alert, List<EventView> events, List<NoteView> notes, List<AuditView> history) {}

    public record StatusChange(@NotNull(message = "is required") AlertStatus status,
                               @Size(max = 1000, message = "must be at most 1000 characters") String note) {}

    /** A null userId clears the assignment. */
    public record Assignment(Long userId) {}

    public record NewNote(@NotBlank(message = "is required")
                          @Size(max = 1000, message = "must be at most 1000 characters") String body) {}
}
