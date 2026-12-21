package com.securewatch.auth;

import com.securewatch.audit.AuditAction;
import com.securewatch.audit.AuditService;
import com.securewatch.security.CurrentUser;
import com.securewatch.security.SessionService;
import com.securewatch.user.StrongPassword;
import com.securewatch.user.User;
import com.securewatch.user.UserController.UserView;
import com.securewatch.user.UserRepository;
import com.securewatch.user.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final LoginService loginService;
    private final SessionService sessions;
    private final UserService userService;
    private final UserRepository users;
    private final AuditService audit;

    public record LoginRequest(
            @NotBlank(message = "is required") @Size(max = 50, message = "is too long") String username,
            @NotBlank(message = "is required") @Size(max = 200, message = "is too long") String password) {}

    public record PasswordChange(@NotBlank(message = "is required") String currentPassword,
                                 @StrongPassword String newPassword) {}

    @PostMapping("/login")
    ResponseEntity<UserView> login(@Valid @RequestBody LoginRequest request) {
        return withNewSession(loginService.login(request.username(), request.password()));
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@AuthenticationPrincipal CurrentUser user) {
        audit.record(AuditAction.LOGOUT, user.username(), "Signed out");
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, sessions.end(user).toString()).build();
    }

    @GetMapping("/me")
    UserView me(@AuthenticationPrincipal CurrentUser user) {
        return UserView.of(users.findById(user.id()).orElseThrow());
    }

    /** Ends every other session of this user and gives the caller a fresh one. */
    @PutMapping("/password")
    ResponseEntity<UserView> changePassword(@Valid @RequestBody PasswordChange change,
                                            @AuthenticationPrincipal CurrentUser user) {
        return withNewSession(
                userService.changeOwnPassword(user.id(), change.currentPassword(), change.newPassword()));
    }

    private ResponseEntity<UserView> withNewSession(User user) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, sessions.start(user).toString())
                .body(UserView.of(user));
    }
}
