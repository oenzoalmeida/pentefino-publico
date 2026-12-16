package com.pentefino.auth;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class LoginRateLimitFilterTest {
    @Test
    void returns429AndRetryAfterAfterLimit() throws Exception {
        var filter = new LoginRateLimitFilter(1, 60);
        var chain = mock(FilterChain.class);
        var request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        var first = new MockHttpServletResponse();
        filter.doFilter(request, first, chain);
        var second = new MockHttpServletResponse();
        filter.doFilter(request, second, chain);

        assertThat(second.getStatus()).isEqualTo(429);
        assertThat(second.getHeader("Retry-After")).isNotBlank();
        verify(chain, times(1)).doFilter(any(), any());
    }

    @Test
    void forgedFirstXffEntriesDoNotBypassLimit() throws Exception {
        // Atrás do Caddy, o bucket é o ÚLTIMO item do XFF (anexado pelo proxy);
        // variar os itens anteriores não pode abrir cota nova para o mesmo cliente.
        var filter = new LoginRateLimitFilter(1, 60);
        var chain = mock(FilterChain.class);

        var first = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        first.addHeader("X-Forwarded-For", "1.1.1.1, 203.0.113.50");
        filter.doFilter(first, new MockHttpServletResponse(), chain);

        var spoofed = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        spoofed.addHeader("X-Forwarded-For", "2.2.2.2, 203.0.113.50");
        var res = new MockHttpServletResponse();
        filter.doFilter(spoofed, res, chain);

        assertThat(res.getStatus()).isEqualTo(429);
        verify(chain, times(1)).doFilter(any(), any());
    }

    @Test
    void differentRealClientsBehindProxyHaveSeparateQuotas() throws Exception {
        var filter = new LoginRateLimitFilter(1, 60);
        var chain = mock(FilterChain.class);

        var first = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        first.addHeader("X-Forwarded-For", "9.9.9.9, 203.0.113.51");
        filter.doFilter(first, new MockHttpServletResponse(), chain);

        var other = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        other.addHeader("X-Forwarded-For", "9.9.9.9, 203.0.113.52");
        var res = new MockHttpServletResponse();
        filter.doFilter(other, res, chain);

        assertThat(res.getStatus()).isEqualTo(200);
        verify(chain, times(2)).doFilter(any(), any());
    }
}
