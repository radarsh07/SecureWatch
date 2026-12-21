package com.securewatch.auth;

import com.securewatch.audit.AuditAction;
import com.securewatch.audit.AuditLogRepository;
import com.securewatch.audit.AuditService;
import com.securewatch.common.ApiException;
import com.securewatch.common.Requests;
import com.securewatch.common.Severity;
import com.securewatch.config.AppProperties;
import com.securewatch.event.EventDtos.NewEvent;
import com.securewatch.event.EventService;
import com.securewatch.event.EventType;
import com.securewatch.user.User;
import com.securewatch.user.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class LoginService {

    private static final Logger log = LoggerFactory.getLogger(LoginService.class);

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final AuditService audit;
    private final AuditLogRepository auditLogs;
    private final EventService events;
    private final AppProperties.Login limits;
    /** Compared against when the username is unknown, so both cases take the same time. */
    private final String dummyHash;

    public LoginService(UserRepository users, PasswordEncoder passwords, AuditService audit,
                        AuditLogRepository auditLogs, EventService events, AppProperties properties) {
        this.users = users;
        this.passwords = passwords;
        this.audit = audit;
        this.auditLogs = auditLogs;
        this.events = events;
        this.limits = properties.login();
        this.dummyHash = passwords.encode("no-such-user");
    }

    public User login(String rawUsername, String password) {
        String username = rawUsername.trim().toLowerCase(Locale.ROOT);
        String ip = Requests.clientIp();
        if (isBlocked(username, ip)) {
            audit.record(AuditAction.LOGIN_BLOCKED, username, false, null, null, "Too many failed attempts");
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many failed attempts. Try again in "
                    + limits.window().toMinutes() + " minutes.");
        }

        User user = users.findByUsername(username).orElse(null);
        boolean passwordOk = passwords.matches(password, user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !passwordOk || !user.isEnabled()) {
            audit.record(AuditAction.LOGIN_FAILED, username, false, null, null, "Sign-in rejected");
            report(EventType.LOGIN_FAILED, Severity.MEDIUM, username, ip, "failed sign-in for '" + username + "'");
            // One message for every reason, so valid usernames cannot be discovered.
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Wrong username or password.");
        }

        user.setLastLoginAt(Instant.now());
        users.save(user);
        audit.record(AuditAction.LOGIN_SUCCESS, username, "Signed in");
        report(EventType.LOGIN_SUCCESS, Severity.LOW, username, ip, "'" + username + "' signed in");
        return user;
    }

    /** Counts failures per username and address, so an attacker cannot lock out the real user elsewhere. */
    private boolean isBlocked(String username, String ip) {
        Instant since = Instant.now().minus(limits.window());
        if (auditLogs.countByActionAndIpAddressAndCreatedAtAfter(AuditAction.LOGIN_FAILED, ip, since)
                >= limits.maxAttemptsPerIp()) {
            return true;
        }
        Instant lastSuccess = auditLogs.lastSuccessfulLogin(ip, username);
        Instant countFrom = lastSuccess != null && lastSuccess.isAfter(since) ? lastSuccess : since;
        return auditLogs.countByActionAndIpAddressAndActorAndCreatedAtAfter(
                AuditAction.LOGIN_FAILED, ip, username, countFrom) >= limits.maxAttempts();
    }

    /** SecureWatch's own sign-ins go through the same detection as every other event. */
    private void report(EventType type, Severity severity, String username, String ip, String what) {
        try {
            events.ingest(List.of(new NewEvent(null, ip, type, severity, username, "/api/auth/login",
                    "SecureWatch: " + what)));
        } catch (RuntimeException e) {
            log.error("Could not record a sign-in event", e); // must not decide whether the user gets in
        }
    }
}
