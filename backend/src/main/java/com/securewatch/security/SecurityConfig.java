package com.securewatch.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.securewatch.common.ApiError;
import com.securewatch.config.AppProperties;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** All access rules are in this one place. */
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String LOGIN = "/api/auth/login";
    private static final String CONTENT_SECURITY_POLICY = String.join("; ",
            "default-src 'self'", "img-src 'self' data:", "style-src 'self' 'unsafe-inline'", "object-src 'none'",
            "base-uri 'self'", "form-action 'self'", "frame-ancestors 'none'");

    private final ObjectMapper json;

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SessionService sessions,
                                            AccessDeniedRecorder deniedRecorder) throws Exception {
        http
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable) // replaced by RequireHeaderFilter
                .addFilterAt(new RequireHeaderFilter(json), CsrfFilter.class)
                .cors(Customizer.withDefaults())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, LOGIN).permitAll()
                        .requestMatchers("/api/docs/**", "/api/openapi/**", "/api/swagger-ui/**").permitAll()
                        // Admin only
                        .requestMatchers("/api/audit/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/events/import").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/detection/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/detection/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/users/assignees").authenticated()
                        .requestMatchers("/api/users/**").hasRole("ADMIN")
                        // Admin and analyst
                        .requestMatchers("/api/**").authenticated()
                        // Health check, the React files and their client-side routes
                        .requestMatchers(HttpMethod.GET, "/**").permitAll()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth
                        // The login call must work even if the browser still holds an expired cookie.
                        .bearerTokenResolver(request -> request.getRequestURI().startsWith("/api/")
                                && !request.getRequestURI().equals(LOGIN) ? SessionService.readCookie(request) : null)
                        .authenticationEntryPoint((request, response, e) ->
                                write(response, 401, "Please sign in."))
                        .jwt(jwt -> jwt.decoder(sessions.decoder())
                                .jwtAuthenticationConverter(sessions::authenticate)))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((request, response, x) -> write(response, 401, "Please sign in."))
                        .accessDeniedHandler((request, response, x) -> {
                            if (SecurityContextHolder.getContext().getAuthentication() != null
                                    && SecurityContextHolder.getContext().getAuthentication().getPrincipal()
                                    instanceof CurrentUser user) {
                                deniedRecorder.record(user, request);
                            }
                            write(response, 403, "Your role does not allow this.");
                        }))
                .headers(h -> h
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        .referrerPolicy(r -> r.policy(ReferrerPolicy.SAME_ORIGIN))
                        .permissionsPolicyHeader(p -> p.policy("camera=(), microphone=(), geolocation=()")));
        return http.build();
    }

    private void write(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), new ApiError(status, message));
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(AppProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.cors().allowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH"));
        cors.setAllowedHeaders(List.of("Content-Type", RequireHeaderFilter.HEADER));
        cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
