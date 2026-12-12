package com.example.shopapi.common.ratelimit;

import com.example.shopapi.common.infrastructure.redis.ratelimit.RedisRateLimitService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PublicApiRateLimitFilterTest {

    private final RedisRateLimitService service = mock(RedisRateLimitService.class);
    private final PublicApiRateLimitFilter filter = new PublicApiRateLimitFilter(service);

    @Test
    void should_pass_request_when_allowed() throws Exception {
        when(service.tryConsume(anyString(), anyLong(), any(Duration.class))).thenReturn(true);

        MockHttpServletResponse response = run("GET", "/products");

        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void should_return_429_when_limit_exceeded() throws Exception {
        when(service.tryConsume(anyString(), anyLong(), any(Duration.class))).thenReturn(false);

        MockHttpServletResponse response = run("GET", "/products");

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isEqualTo("60");
    }

    @Test
    void should_use_stricter_limit_for_search() throws Exception {
        when(service.tryConsume(anyString(), anyLong(), any(Duration.class))).thenReturn(true);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/products");
        request.setParameter("search", "phone");
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        verify(service).tryConsume(contains("search"), eq(30L), any(Duration.class));
    }

    @Test
    void should_skip_non_catalog_requests() throws Exception {
        run("POST", "/products");
        run("GET", "/orders");

        verify(service, never()).tryConsume(anyString(), anyLong(), any(Duration.class));
    }

    @Test
    void should_allow_request_when_redis_fails() throws Exception {
        when(service.tryConsume(anyString(), anyLong(), any(Duration.class)))
                .thenThrow(new IllegalStateException("redis down"));

        MockHttpServletResponse response = run("GET", "/categories");

        assertThat(response.getStatus()).isEqualTo(200);
    }

    private MockHttpServletResponse run(String method, String uri) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest(method, uri), response, new MockFilterChain());
        return response;
    }
}