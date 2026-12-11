package com.example.shopapi.auth.services;

import com.example.shopapi.auth.dto.SecurityAuditEvent;
import com.example.shopapi.auth.dto.SessionMeta;
import com.example.shopapi.auth.entities.RefreshToken;
import com.example.shopapi.auth.enums.SecurityEventType;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.user.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class UserSessionService {

    private final RefreshTokenService refreshTokenService;
    private final UserRepository userRepository;
    private final SecurityAuditService auditService;
    private final JwtService jwtService;
    private final TokenBlacklistService tokenBlacklistService;
    private final CurrentUserService currentUserService;

    @Transactional
    public void logoutCurrentSession(
            String refreshToken,
            String authorizationHeader,
            SessionMeta meta
    ) {
        RefreshToken session = refreshTokenService.findByToken(refreshToken);
        User user = session.getUser();
        User currentUser = currentUserService.getCurrentUserEntity();

        if(!user.equals(currentUser)){
            log.warn("Not same user: ");

            throw new AccessDeniedException("Not same user");
        }

        refreshTokenService.revoke(session);

        String accessToken = jwtService.extractAccessToken(authorizationHeader);
        String accessJti = jwtService.extractJti(accessToken);

        tokenBlacklistService.revoke(accessJti);

        log.info("Logged out successfully");

        auditService.log(
                new SecurityAuditEvent(
                        user,
                        SecurityEventType.LOGOUT_CURRENT,
                        true,
                        session.getDeviceIdentity().getDeviceId(),
                        session.getJti(),
                        "Current session logout",
                        meta,
                        null,
                        ""
                )
        );
    }

    @Transactional
    public void logoutAllDevices(SessionMeta meta) {
        User user = currentUserService.getCurrentUserEntity();
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);

        refreshTokenService.revokeAllByUserId(user.getId());

        log.info("Logged out of all devices successfully");

        auditService.log(
                new SecurityAuditEvent(
                        user,
                        SecurityEventType.LOGOUT_ALL,
                        true,
                        null,
                        null,
                        "All devices logged out",
                        meta,
                        null,
                        ""
                )
        );
    }

    @Transactional
    public void logoutSession(String jti, SessionMeta meta) {
        User user = currentUserService.getCurrentUserEntity();
        RefreshToken session = getOwnedSession(user.getId(), jti);
        String deviceId = session.getDeviceIdentity().getDeviceId();

        refreshTokenService.revoke(session);
        tokenBlacklistService.revokeSession(jti);
        log.info("Logged out of session successfully");

        auditService.log(
                new SecurityAuditEvent(
                        user,
                        SecurityEventType.LOGOUT_SESSION,
                        true,
                        deviceId,
                        jti,
                        "Single session logout",
                        meta,
                        null,
                        ""
                )
        );
    }

    @Transactional
    public void logoutAllExcept(String currentJti, SessionMeta meta) {
        User user = currentUserService.getCurrentUserEntity();
        Long userId = user.getId();

        RefreshToken currentSession =
                getOwnedSession(
                        userId,
                        currentJti
                );

        List<String> otherSessionIds = refreshTokenService
                .getActiveSessions(userId)
                .stream()
                .map(RefreshToken::getJti)
                .filter(id -> !id.equals(currentJti))
                .toList();

        refreshTokenService.revokeAllExcept(userId, currentJti);
        otherSessionIds.forEach(tokenBlacklistService::revokeSession);

        log.info("Logged out of all sessions except current successfully");

        auditService.log(
                new SecurityAuditEvent(
                        user,
                        SecurityEventType.LOGOUT_ALL_EXCEPT,
                        true,
                        currentSession
                                .getDeviceIdentity()
                                .getDeviceId(),
                        currentJti,
                        "All sessions except current were logged out",
                        meta,
                        null,
                        ""
                )
        );
    }

    @Transactional
    public void trustSession(
            Long userId,
            String jti,
            SessionMeta meta
    ) {
        RefreshToken session = getOwnedSession(userId, jti);
        session.setTrusted(true);

        log.info("Device is trusted");

        auditService.log(
                new SecurityAuditEvent(
                        session.getUser(),
                        SecurityEventType.SESSION_TRUSTED,
                        true,
                        session.getDeviceIdentity().getDeviceId(),
                        jti,
                        "Device marked as trusted",
                        meta,
                        null,
                        ""
                )
        );
    }

    @Transactional
    public void untrustSession(
            Long userId,
            String jti,
            SessionMeta meta
    ) {
        RefreshToken session = getOwnedSession(userId, jti);
        session.setTrusted(false);

        log.info("Device is untrusted");

        auditService.log(
                new SecurityAuditEvent(
                        session.getUser(),
                        SecurityEventType.SESSION_UNTRUSTED,
                        true,
                        session.getDeviceIdentity().getDeviceId(),
                        jti,
                        "Device trust removed",
                        meta,
                        null,
                        ""
                )
        );
    }

    @Transactional
    public void updateSessionNickname(
            Long userId,
            String jti,
            String nickname,
            SessionMeta meta
    ) {
        RefreshToken session = getOwnedSession(userId, jti);
        session.setTrusted(true);
        session.setNickname(nickname);

        log.info("Session nickname is updated");

        auditService.log(
                new SecurityAuditEvent(
                        session.getUser(),
                        SecurityEventType.SESSION_RENAMED,
                        true,
                        session.getDeviceIdentity().getDeviceId(),
                        jti,
                        "Session nickname changed",
                        meta,
                        null,
                        ""
                )
        );
    }

    private RefreshToken getOwnedSession(
            Long userId,
            String jti
    ) {
        RefreshToken session = refreshTokenService.findByJti(jti);

        if (!session.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Access denied");
        }

        return session;
    }

    private User getUserOrThrow(
            Long userId
    ) {
        return userRepository.findById(userId)
                .orElseThrow(() ->
                        new UsernameNotFoundException(
                                "User not found"
                        ));
    }
}