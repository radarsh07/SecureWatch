package com.securewatch.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class DemoPrivacyFilterTest {

    @Test
    void removesTheEndOfAnAddress() {
        assertThat(DemoPrivacyFilter.mask("198.51.100.23")).isEqualTo("198.51.100.0");
        assertThat(DemoPrivacyFilter.mask("2001:db8:85a3::8a2e:370:7334")).isEqualTo("2001:db8:85a3:0:0:0:0:0");
        assertThat(DemoPrivacyFilter.mask("unknown")).isEqualTo("0.0.0.0");
    }

    @Test
    void laterCodeOnlySeesTheShortenedAddress() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.23");
        MockFilterChain chain = new MockFilterChain();
        new DemoPrivacyFilter().doFilter(request, new MockHttpServletResponse(), chain);
        assertThat(chain.getRequest().getRemoteAddr()).isEqualTo("198.51.100.0");
    }
}
