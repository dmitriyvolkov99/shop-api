package com.example.shopapi.common.ratelimit;

import com.example.shopapi.common.infrastructure.redis.ratelimit.RedisRateLimitService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

@Slf4j
@Component
@RequiredArgsConstructor
public class PublicApiRateLimitFilter extends OncePerRequestFilter {

    private static final long SEARCH_LIMIT = 30;
    private static final long CATALOG_LIMIT = 120;
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final RedisRateLimitService rateLimitService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"GET".equals(request.getMethod())) {
            return true;
        }

        String path = request.getRequestURI();

        return !(path.startsWith("/products")
                || path.startsWith("/categories")
                || path.startsWith("/api/brands"));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain
    ) throws ServletException, IOException {

        boolean search = StringUtils.hasText(request.getParameter("search"));

        String bucket = search ? "search" : "catalog";
        long limit = search ? SEARCH_LIMIT : CATALOG_LIMIT;

        String key = "ratelimit:public:" + bucket + ":" + request.getRemoteAddr();

        boolean allowed = true;

        try {
            allowed = rateLimitService.tryConsume(key, limit, WINDOW);
        } catch (RuntimeException e) {
            // Redis недоступен: лучше пропустить запрос, чем положить каталог
            log.warn("Rate limit check failed, request is allowed", e);
        }

        if (!allowed) {
            log.warn("Public rate limit exceeded, key={}", key);
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(WINDOW.toSeconds()));
            response.setContentType("application/json");
            response.getWriter().write(
                    "{\"status\":429,\"message\":\"Too many requests\"}"
            );
            return;
        }

        chain.doFilter(request, response);
    }
}