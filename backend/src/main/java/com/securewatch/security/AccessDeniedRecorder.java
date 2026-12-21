package com.securewatch.security;

import com.securewatch.audit.AuditAction;
import com.securewatch.audit.AuditService;
import com.securewatch.common.Requests;
import com.securewatch.common.Severity;
import com.securewatch.event.EventDtos.NewEvent;
import com.securewatch.event.EventService;
import com.securewatch.event.EventType;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** SecureWatch watches itself: a user reaching for something their role forbids becomes a security event. */
@Component
public class AccessDeniedRecorder {

    private static final Logger log = LoggerFactory.getLogger(AccessDeniedRecorder.class);

    private final AuditService audit;
    private final EventService events;

    public AccessDeniedRecorder(AuditService audit, EventService events) {
        this.audit = audit;
        this.events = events;
    }

    void record(CurrentUser user, HttpServletRequest request) {
        String target = request.getMethod() + " " + request.getRequestURI();
        try {
            audit.record(AuditAction.ACCESS_DENIED, user.username(), false, null, null, Requests.clip(target, 200));
            events.ingest(List.of(new NewEvent(null, request.getRemoteAddr(), EventType.UNAUTHORIZED_ACCESS,
                    Severity.MEDIUM, user.username(), request.getRequestURI(),
                    "SecureWatch: '" + user.username() + "' was denied " + Requests.clip(target, 200))));
        } catch (RuntimeException e) {
            log.error("Could not record a denied request", e); // the caller must still get the 403
        }
    }
}
