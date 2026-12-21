package com.securewatch.user;

import com.securewatch.alert.AlertDtos.Person;
import com.securewatch.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin only, except the list of possible assignees (see SecurityConfig). */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository users;
    private final UserService service;

    public record UserView(Long id, String username, String fullName, Role role, boolean enabled,
                           boolean demoAccount, Instant lastLoginAt, Instant createdAt) {
        public static UserView of(User u) {
            return new UserView(u.getId(), u.getUsername(), u.getFullName(), u.getRole(), u.isEnabled(),
                    u.isDemoAccount(), u.getLastLoginAt(), u.getCreatedAt());
        }
    }

    public record NewUser(
            @NotNull(message = "is required") @Pattern(regexp = "[A-Za-z0-9._-]{3,50}",
                    message = "needs 3 to 50 letters, numbers, dots, dashes or underscores") String username,
            @NotBlank(message = "is required") @Size(max = 100, message = "is too long") String fullName,
            @NotNull(message = "is required") Role role,
            @StrongPassword String password) {}

    public record UserUpdate(
            @NotBlank(message = "is required") @Size(max = 100, message = "is too long") String fullName,
            @NotNull(message = "is required") Role role,
            @NotNull(message = "is required") Boolean enabled) {}

    public record PasswordReset(@StrongPassword String password) {}

    @GetMapping
    List<UserView> list() {
        return users.findAllByOrderByFullName().stream().map(UserView::of).toList();
    }

    @GetMapping("/assignees")
    List<Person> assignees() {
        return users.findByEnabledTrueOrderByFullName().stream().map(Person::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    UserView create(@Valid @RequestBody NewUser input, @AuthenticationPrincipal CurrentUser admin) {
        return UserView.of(service.create(input.username(), input.fullName(), input.role(), input.password(),
                admin.username()));
    }

    @PatchMapping("/{id}")
    UserView update(@PathVariable long id, @Valid @RequestBody UserUpdate change,
                    @AuthenticationPrincipal CurrentUser admin) {
        return UserView.of(service.update(id, change.fullName(), change.role(), change.enabled(), admin));
    }

    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetPassword(@PathVariable long id, @Valid @RequestBody PasswordReset reset,
                       @AuthenticationPrincipal CurrentUser admin) {
        service.resetPassword(id, reset.password(), admin.username());
    }
}
