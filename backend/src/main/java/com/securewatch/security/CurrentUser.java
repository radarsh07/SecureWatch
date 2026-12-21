package com.securewatch.security;

import com.securewatch.user.Role;
import java.time.Instant;

/** The signed-in user, available in controllers through @AuthenticationPrincipal. */
public record CurrentUser(Long id, String username, Role role, String tokenId, Instant tokenExpiresAt) {}
