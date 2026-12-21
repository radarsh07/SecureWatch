package com.securewatch.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.securewatch.config.AppProperties;
import com.securewatch.user.User;
import com.securewatch.user.UserRepository;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseCookie;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Issues, reads and ends sessions. A session is a signed JWT kept in an HttpOnly cookie. */
@Service
public class SessionService {

    public static final String COOKIE = "securewatch_session";
    private static final Logger log = LoggerFactory.getLogger(SessionService.class);

    private final UserRepository users;
    private final RevokedTokenRepository revokedTokens;
    private final Duration ttl;
    private final boolean secureCookie;
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    public SessionService(UserRepository users, RevokedTokenRepository revokedTokens, AppProperties properties) {
        this.users = users;
        this.revokedTokens = revokedTokens;
        this.ttl = properties.jwt().ttl();
        this.secureCookie = properties.cookie().secure();
        SecretKey key = key(properties.jwt().secret());
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }

    private static SecretKey key(String secret) {
        byte[] bytes;
        if (secret == null || secret.isBlank()) {
            log.warn("JWT_SECRET is not set: using a random key, so sessions end when the server restarts.");
            bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
        } else {
            bytes = secret.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < 32) {
                throw new IllegalStateException("JWT_SECRET must be at least 32 characters long.");
            }
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    JwtDecoder decoder() {
        return decoder;
    }

    public ResponseCookie start(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .subject(user.getId().toString())
                .claim("ver", user.getTokenVersion())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .build();
        String token = encoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return cookie(token, ttl);
    }

    @Transactional
    public ResponseCookie end(CurrentUser user) {
        revokedTokens.save(new RevokedToken(user.tokenId(), user.tokenExpiresAt()));
        return cookie("", Duration.ZERO);
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE, value)
                .httpOnly(true).secure(secureCookie).sameSite("Strict").path("/").maxAge(maxAge).build();
    }

    static String readCookie(HttpServletRequest request) {
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (COOKIE.equals(cookie.getName()) && !cookie.getValue().isBlank()) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

    /**
     * Turns a verified token into the current user. The user is read from the database each time, so a
     * disabled account, changed role, new password or logout takes effect on the very next request.
     */
    AbstractAuthenticationToken authenticate(Jwt jwt) {
        User user = users.findById(Long.valueOf(jwt.getSubject()))
                .filter(User::isEnabled)
                .filter(u -> jwt.getClaim("ver") instanceof Number version && version.intValue() == u.getTokenVersion())
                .filter(u -> !revokedTokens.existsById(jwt.getId()))
                .orElseThrow(() -> new InvalidBearerTokenException("Session is no longer valid"));
        CurrentUser current = new CurrentUser(
                user.getId(), user.getUsername(), user.getRole(), jwt.getId(), jwt.getExpiresAt());
        return new UsernamePasswordAuthenticationToken(
                current, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())));
    }

    @Scheduled(fixedDelayString = "PT1H")
    @Transactional
    public void forgetExpiredTokens() {
        revokedTokens.deleteExpired(Instant.now());
    }
}
