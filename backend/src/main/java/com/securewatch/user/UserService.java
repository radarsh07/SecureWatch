package com.securewatch.user;

import com.securewatch.audit.AuditAction;
import com.securewatch.audit.AuditService;
import com.securewatch.common.ApiException;
import com.securewatch.config.AppProperties;
import com.securewatch.security.CurrentUser;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final AuditService audit;
    private final AppProperties properties;

    public User create(String username, String fullName, Role role, String password, String actor) {
        String name = username.trim().toLowerCase(Locale.ROOT);
        if (users.existsByUsername(name)) {
            throw ApiException.conflict("That username is already taken.");
        }
        User user = new User();
        user.setUsername(name);
        user.setFullName(fullName.trim());
        user.setRole(role);
        user.setPasswordHash(passwords.encode(password));
        users.saveAndFlush(user);
        audit.record(AuditAction.USER_CREATED, actor, true, "USER", user.getId(), name + " as " + role);
        return user;
    }

    public User update(long id, String fullName, Role role, boolean enabled, CurrentUser actor) {
        User user = find(id);
        requireEditable(user);
        if (user.getId().equals(actor.id()) && (role != user.getRole() || !enabled)) {
            throw ApiException.badRequest("You cannot change your own role or disable your own account.");
        }
        List<String> changes = new ArrayList<>();
        if (!user.getFullName().equals(fullName.trim())) {
            changes.add("name changed");
        }
        if (user.getRole() != role) {
            changes.add("role " + user.getRole() + " → " + role);
        }
        if (user.isEnabled() != enabled) {
            changes.add(enabled ? "enabled" : "disabled");
        }
        if (changes.isEmpty()) {
            return user;
        }
        if (user.getRole() != role || user.isEnabled() != enabled) {
            user.endAllSessions();
        }
        user.setFullName(fullName.trim());
        user.setRole(role);
        user.setEnabled(enabled);
        audit.record(AuditAction.USER_UPDATED, actor.username(), true, "USER", id,
                user.getUsername() + ": " + String.join(", ", changes));
        return user;
    }

    public void resetPassword(long id, String password, String actor) {
        User user = find(id);
        requireEditable(user);
        setPassword(user, password);
        audit.record(AuditAction.USER_PASSWORD_RESET, actor, true, "USER", id, user.getUsername());
    }

    public User changeOwnPassword(long id, String current, String next) {
        User user = find(id);
        requireEditable(user);
        if (!passwords.matches(current, user.getPasswordHash())) {
            throw ApiException.badRequest("Your current password is not correct.");
        }
        setPassword(user, next);
        audit.record(AuditAction.PASSWORD_CHANGED, user.getUsername(), "Own password changed");
        return user;
    }

    private void setPassword(User user, String password) {
        user.setPasswordHash(passwords.encode(password));
        user.endAllSessions();
    }

    /** On a public demo everyone shares these accounts, so nobody may lock the others out. */
    private void requireEditable(User user) {
        if (properties.demoMode() && user.isDemoAccount()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "The shared demo accounts cannot be changed on this site.");
        }
    }

    private User find(long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User " + id));
    }
}
