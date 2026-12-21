package com.securewatch.config;

import com.securewatch.common.IpAddresses;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * On a public demo everyone can open the audit trail, so visitors' full addresses must not appear there.
 * The end of each address is removed before any other code sees it. Off unless DEMO_MODE is true.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnProperty(name = "securewatch.demo-mode", havingValue = "true")
class DemoPrivacyFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String masked = mask(request.getRemoteAddr());
        chain.doFilter(new HttpServletRequestWrapper(request) {
            @Override
            public String getRemoteAddr() {
                return masked;
            }
        }, response);
    }

    /** 198.51.100.23 becomes 198.51.100.0; an IPv6 address keeps its first three groups. */
    static String mask(String address) {
        String ip = IpAddresses.normalize(address).orElse("0.0.0.0");
        if (!ip.contains(":")) {
            return ip.substring(0, ip.lastIndexOf('.')) + ".0";
        }
        String[] groups = ip.split(":");
        return String.join(":", groups[0], groups[1], groups[2], "0", "0", "0", "0", "0");
    }
}
