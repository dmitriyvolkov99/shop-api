package com.example.shopapi.auth.services;

import com.example.shopapi.common.config.AppProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
public class AuthLinkBuilder {

    private final AppProperties appProperties;

    public String verifyEmail(String token) {
        return appProperties.getFrontendUrl()
                + "/verify-email?token="
                + URLEncoder.encode(token, StandardCharsets.UTF_8);
    }

    public String resetPassword(String token) {
        return appProperties.getFrontendUrl()
                + "/reset-password?token="
                + URLEncoder.encode(token, StandardCharsets.UTF_8);
    }
}