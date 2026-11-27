package com.restaurant.app.core.common;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpResolverTest {

    @Test
    void shouldUseRemoteAddrAndIgnoreSpoofedXForwardedForHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.42");
        request.addHeader("X-Forwarded-For", "203.0.113.99, 10.0.0.1");

        assertThat(ClientIpResolver.resolve(request)).isEqualTo("198.51.100.42");
    }

    @Test
    void shouldFallbackToLocalhostWhenRequestOrRemoteAddrIsMissing() {
        assertThat(ClientIpResolver.resolve(null)).isEqualTo("127.0.0.1");

        MockHttpServletRequest blankRequest = new MockHttpServletRequest();
        blankRequest.setRemoteAddr("  ");
        assertThat(ClientIpResolver.resolve(blankRequest)).isEqualTo("127.0.0.1");
    }
}
