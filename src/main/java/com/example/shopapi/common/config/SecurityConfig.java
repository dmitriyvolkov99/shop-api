package com.example.shopapi.common.config;

import com.example.shopapi.auth.filter.JwtAuthFilter;
import com.example.shopapi.auth.security.SecurityEndpoints;
import com.example.shopapi.user.UserActivityFilter;
import com.example.shopapi.auth.services.CustomUserDetailsService;
import com.example.shopapi.auth.security.JwtAccessDeniedHandler;
import com.example.shopapi.auth.security.JwtAuthenticationEntryPoint;
import com.example.shopapi.auth.filter.SessionMetadataFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final SessionMetadataFilter sessionMetadataFilter;
    private final JwtAuthenticationEntryPoint authenticationEntryPoint;
    private final JwtAccessDeniedHandler accessDeniedHandler;
    private final UserActivityFilter userActivityFilter;

    private static final String[] ADMIN_WRITE_PATHS = {
            "/api/brands/**",
            "/categories/**",
            "/api/promotions/**",
            "/api/promotion-campaigns/**"
    };

    private static final String[] PUBLIC_GET_PATHS = {
            "/products",
            "/products/{id}",
            "/products/{id}/similar",
            "/products/{id}/also-bought",
            "/products/trending",
            "/products/{productId}/reviews",
            "/products/{productId}/images",
            "/products/{productId}/variants/{variantId}/images",
            "/categories",
            "/categories/tree",
            "/categories/{id}",
            "/api/brands",
            "/api/brands/active",
            "/api/brands/{id}",
            "/uploads/**",
            "/products/{productId}/variants",
    };

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        return http
                .csrf(csrf -> csrf.disable())

                .cors(Customizer.withDefaults())

                .sessionManagement(sm -> sm
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                SecurityEndpoints.PUBLIC_PATHS.toArray(String[]::new)
                        )
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/products/recommended").authenticated()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS).permitAll()

                        .requestMatchers(HttpMethod.POST, ADMIN_WRITE_PATHS).hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, ADMIN_WRITE_PATHS).hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, ADMIN_WRITE_PATHS).hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, ADMIN_WRITE_PATHS).hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/users").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/users").hasRole("ADMIN")
                        .anyRequest()
                        .authenticated()
                )

                .addFilterBefore(
                        jwtAuthFilter,
                        UsernamePasswordAuthenticationFilter.class
                )
                .addFilterAfter(
                        sessionMetadataFilter,
                        JwtAuthFilter.class
                )
                .addFilterAfter(
                        userActivityFilter,
                        SessionMetadataFilter.class
                )
                .headers(headers -> headers

                        .frameOptions(frame -> frame.deny())
                        .contentTypeOptions(Customizer.withDefaults())

                        // HSTS
                        // ПОЛЕЗНО В PRODUCTION
//                        .httpStrictTransportSecurity(hsts ->
//                                hsts.requestMatcher(request ->
//                                        request.isSecure()
//                                )
//                        )

                        .contentSecurityPolicy(csp -> csp
                                .policyDirectives(
                                        "default-src 'self'; " +
                                        "object-src 'none'; " +
                                        "frame-ancestors 'none'; " +
                                        "base-uri 'self';"
                                )
                        )

                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)
                        )

                        .addHeaderWriter(
                                new StaticHeadersWriter(
                                        "Permissions-Policy",
                                        "camera=(), microphone=(), geolocation=()"
                                )
                        )
                )
                .build();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config
    ) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public AuthenticationProvider authenticationProvider(
            CustomUserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder
    ) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);

        return provider;
    }
}