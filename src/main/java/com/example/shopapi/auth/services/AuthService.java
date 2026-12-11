package com.example.shopapi.auth.services;

import com.example.shopapi.auth.dto.AuthResponse;
import com.example.shopapi.auth.entities.DeviceInfo;
import com.example.shopapi.auth.dto.LoginRequest;
import com.example.shopapi.auth.dto.RegisterRequest;
import com.example.shopapi.auth.dto.RiskResult;
import com.example.shopapi.auth.dto.SecurityAuditEvent;
import com.example.shopapi.auth.dto.SessionMeta;
import com.example.shopapi.auth.entities.RefreshToken;
import com.example.shopapi.common.exception.runtime.UnauthorizedException;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.auth.enums.RiskLevel;
import com.example.shopapi.auth.enums.SecurityDecision;
import com.example.shopapi.auth.enums.SecurityEventType;
import com.example.shopapi.user.enums.UserRole;
import com.example.shopapi.common.exception.runtime.BadRequestException;
import com.example.shopapi.common.exception.conflict.ConflictException;
import com.example.shopapi.user.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mail.MailException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authManager;
    private final RefreshTokenService refreshTokenService;
    private final SecurityAuditService auditService;
    private final SessionLimitService sessionLimitService;
    private final UserAgentParser userAgentParser;
    private final RiskEngine riskEngine;
    private final EmailVerificationService emailVerificationService;
    private final MailService mailService;
    private final AuthLinkBuilder authLinkBuilder;

    private AuthResponse createSession(
            User user,
            String deviceId,
            String familyId,
            SessionMeta meta,
            RiskLevel riskLevel,
            SecurityEventType eventType,
            String auditMessage
    ) {
        String refreshToken =
                jwtService.generateRefreshToken(
                        user,
                        deviceId,
                        familyId
                );
        String jti = jwtService.extractJti(refreshToken);
        String accessToken = jwtService.generateAccessToken(user, jti);

        sessionLimitService.enforce(user, meta);

        DeviceInfo deviceInfo = userAgentParser.parse(meta.userAgent());

        refreshTokenService.createSession(
                user,
                refreshToken,
                deviceId,
                meta.userAgent(),
                deviceInfo,
                meta.ip(),
                meta.country(),
                jti,
                familyId
        );

        auditService.log(
                new SecurityAuditEvent(
                        user,
                        eventType,
                        true,
                        deviceId,
                        jti,
                        auditMessage,
                        meta,
                        riskLevel,
                        ""
                )
        );

        return new AuthResponse(
                accessToken,
                refreshToken,
                deviceId
        );
    }

    private AuthResponse createSession(
            User user,
            SessionMeta meta,
            RiskLevel riskLevel,
            SecurityEventType eventType,
            String auditMessage
    ) {
        return createSession(
                user,
                UUID.randomUUID().toString(),
                UUID.randomUUID().toString(),
                meta,
                riskLevel,
                eventType,
                auditMessage
        );
    }


    private User createUser(RegisterRequest request){
        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(UserRole.USER);
        user = userRepository.save(user);

        return user;
    }


    public void register(RegisterRequest request, SessionMeta meta, RiskLevel riskLevel) {
        if (userRepository.existsByUsername(request.username())) {
            throw new ConflictException("Username already exists");
        }

        if (userRepository.existsByEmail(request.email())) {
            throw new ConflictException("Email already exists");
        }

        User user;
        try {
            user = createUser(request);
        } catch (DataIntegrityViolationException ex) {
            // параллельная регистрация с теми же данными
            throw new ConflictException("Username or email already exists");
        }

        String verificationToken = emailVerificationService.createToken(user);

        try {
            mailService.send(
                    user.getEmail(),
                    "Verify your email",
                    """
                    Welcome!
                    Please verify your email:
                    %s
                    """.formatted(authLinkBuilder.verifyEmail(verificationToken))
            );
        } catch (MailException ex) {
            // пользователь сможет запросить письмо повторно через /auth/resend-verification
            log.error("Verification email was not sent: userId={}", user.getId(), ex);
        }

        auditService.log(
                new SecurityAuditEvent(
                        user,
                        SecurityEventType.REGISTER,
                        true,
                        null,
                        null,
                        "User registered",
                        meta,
                        riskLevel,
                        ""
                )
        );
        log.info("Successful register: userId={}, ip={}", user.getId(), meta.ip());
    }

    public AuthResponse login(
            LoginRequest request,
            SessionMeta meta
    ) {
        try{
            authManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.username(),
                            request.password()
                    )
            );
        }catch(AuthenticationException ex){
            log.warn(
                    "Login failed: invalid credentials, username={}, ip={}",
                    request.username(),
                    meta.ip()
            );

            userRepository.findByUsername(request.username())
                    .ifPresent(user ->
                            auditService.log(
                                    new SecurityAuditEvent(
                                            user,
                                            SecurityEventType.LOGIN_FAILED,
                                            false,
                                            null,
                                            null,
                                            "Invalid credentials",
                                            meta,
                                            RiskLevel.LOW,
                                            "BAD_CREDENTIALS"
                                    )
                            )
                    );



            throw new UnauthorizedException("Invalid username or password");
        }

        User user = userRepository.findByUsername(request.username())
                .orElseThrow();

        if (!user.isEmailVerified()) {
            log.warn(
                    "Login blocked: email not verified, userId={}, username={}, ip={}",
                    user.getId(),
                    user.getUsername(),
                    meta.ip()
            );

            auditService.log(
                    new SecurityAuditEvent(
                            user,
                            SecurityEventType.LOGIN_FAILED,
                            false,
                            null,
                            null,
                            "Login blocked: email not verified",
                            meta,
                            RiskLevel.LOW,
                            "EMAIL_NOT_VERIFIED"
                    )
            );

            throw new BadRequestException(
                    "Email verification required"
            );
        }

        List<RefreshToken> sessions =
                refreshTokenService.getSessionHistory(user.getId());

        RiskResult risk =
                riskEngine.evaluateLogin(
                        user,
                        sessions,
                        meta
                );

        if (risk.decision() == SecurityDecision.BLOCK) {
            log.warn(
                    "Suspicious login blocked: userId={}, username={}, riskLevel={}, ip={}",
                    user.getId(),
                    user.getUsername(),
                    risk.level(),
                    meta.ip()
            );

            auditService.log(
                    new SecurityAuditEvent(
                            user,
                            SecurityEventType.LOGIN_FAILED,
                            false,
                            null,
                            null,
                            "Suspicious login blocked",
                            meta,
                            risk.level(),
                            "BLOCKED"
                    )
            );

            throw new BadRequestException(
                    "Suspicious login detected"
            );
        }

        if (risk.decision() == SecurityDecision.STEP_UP_AUTH) {
            // TODO: подтверждение по email/TOTP ещё не реализовано,
            // поэтому вход разрешён, а риск пишется в аудит через createSession.
            log.warn(
                    "Medium-risk login allowed: userId={}, ip={}",
                    user.getId(),
                    meta.ip()
            );

//            log.warn(
//                    "Step-up authentication required: userId={}, username={}, riskLevel={}, ip={}",
//                    user.getId(),
//                    user.getUsername(),
//                    risk.level(),
//                    meta.ip()
//            );
//
//            auditService.log(
//                    new SecurityAuditEvent(
//                            user,
//                            SecurityEventType.LOGIN_FAILED,
//                            false,
//                            null,
//                            null,
//                            "Step-up authentication required",
//                            meta,
//                            risk.level(),
//                            "STEP_UP_REQUIRED"
//                    )
//            );
//
//            throw new BadRequestException(
//                    "Step-up authentication required"
//            );
        }

        LocalDateTime now = LocalDateTime.now();

        user.setLastLoginAt(now);
        user.setLastActivityAt(now);

        userRepository.save(user);

        log.info(
                "Successful login: userId={}, username={}, ip={}",
                user.getId(),
                user.getUsername(),
                meta.ip()
        );

        return createSession(
                user,
                meta,
                risk.level(),
                SecurityEventType.LOGIN,
                "Successful login"
        );
    }


    public AuthResponse rotateRefreshSession(
            RefreshToken session,
            SessionMeta meta,
            RiskLevel risk
    ) {
        String deviceId = session.getDeviceIdentity().getDeviceId();
        String familyId = session.getFamilyId();

        User user = session.getUser();

        refreshTokenService.revoke(session);

        log.info("Session revoked successfully");

        return createSession(
                user,
                deviceId,
                familyId,
                meta,
                risk,
                SecurityEventType.REFRESH,
                "Refresh token rotated"
        );
    }

}