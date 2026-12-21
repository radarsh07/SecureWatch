package com.securewatch.alert;

import com.securewatch.alert.AlertDtos.AlertDetail;
import com.securewatch.alert.AlertDtos.AlertView;
import com.securewatch.alert.AlertDtos.NoteView;
import com.securewatch.alert.AlertDtos.StatusChange;
import com.securewatch.audit.AuditAction;
import com.securewatch.audit.AuditController.AuditView;
import com.securewatch.audit.AuditLogRepository;
import com.securewatch.audit.AuditService;
import com.securewatch.common.ApiException;
import com.securewatch.event.EventDtos.EventView;
import com.securewatch.event.SecurityEvent;
import com.securewatch.user.User;
import com.securewatch.user.UserRepository;
import java.util.Comparator;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AlertService {

    private static final int EVENTS_SHOWN = 100;

    private final AlertRepository alerts;
    private final AlertNoteRepository notes;
    private final UserRepository users;
    private final AuditLogRepository auditLogs;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public AlertDetail detail(long id) {
        Alert alert = find(id);
        return new AlertDetail(
                AlertView.of(alert),
                alert.getEvents().stream()
                        .sorted(Comparator.comparing(SecurityEvent::getEventTime).reversed())
                        .limit(EVENTS_SHOWN).map(EventView::of).toList(),
                notes.findByAlertIdOrderByIdAsc(id).stream().map(NoteView::of).toList(),
                auditLogs.findByTargetTypeAndTargetIdOrderByIdAsc("ALERT", String.valueOf(id)).stream()
                        .map(AuditView::of).toList());
    }

    public AlertDetail changeStatus(long id, StatusChange change, String actor) {
        Alert alert = find(id);
        AlertStatus before = alert.getStatus();
        if (before == change.status()) {
            throw ApiException.conflict("This alert already has that status.");
        }
        boolean hasNote = change.note() != null && !change.note().isBlank();
        if (!change.status().isActive() && !hasNote) {
            throw ApiException.badRequest("Add a short note explaining why this alert is being closed.");
        }
        alert.setStatus(change.status());
        alerts.saveAndFlush(alert);
        if (hasNote) {
            notes.save(new AlertNote(id, actor, change.note().trim()));
        }
        audit.record(AuditAction.ALERT_STATUS_CHANGED, actor, true, "ALERT", id, before + " → " + change.status());
        return detail(id);
    }

    public AlertDetail assign(long id, Long userId, String actor) {
        Alert alert = find(id);
        User assignee = userId == null ? null : users.findById(userId).filter(User::isEnabled)
                .orElseThrow(() -> ApiException.badRequest("Choose an active user."));
        if (!Objects.equals(alert.getAssignee() == null ? null : alert.getAssignee().getId(), userId)) {
            alert.setAssignee(assignee);
            alerts.saveAndFlush(alert);
            audit.record(AuditAction.ALERT_ASSIGNED, actor, true, "ALERT", id,
                    assignee == null ? "Assignment cleared" : "Assigned to " + assignee.getUsername());
        }
        return detail(id);
    }

    public AlertDetail addNote(long id, String body, String actor) {
        find(id);
        notes.save(new AlertNote(id, actor, body.trim()));
        audit.record(AuditAction.ALERT_NOTE_ADDED, actor, true, "ALERT", id, "Note added");
        return detail(id);
    }

    private Alert find(long id) {
        return alerts.findById(id).orElseThrow(() -> ApiException.notFound("Alert " + id));
    }
}
