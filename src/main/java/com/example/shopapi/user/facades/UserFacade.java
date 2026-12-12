package com.example.shopapi.user.facades;

import com.example.shopapi.auth.services.AuthLinkBuilder;
import com.example.shopapi.auth.services.AuthorizationService;
import com.example.shopapi.auth.services.CurrentUserService;
import com.example.shopapi.auth.services.EmailVerificationService;
import com.example.shopapi.auth.services.MailService;
import com.example.shopapi.user.UserFilter;
import com.example.shopapi.user.dto.UpdateUserProfileRequest;
import com.example.shopapi.user.dto.UserCreateRequest;
import com.example.shopapi.user.dto.UserProfileResponse;
import com.example.shopapi.user.dto.UserResponse;
import com.example.shopapi.user.dto.UserUpdateRequest;
import com.example.shopapi.user.services.UserAccountService;
import com.example.shopapi.user.services.UserAvatarService;
import com.example.shopapi.user.services.UserProfileService;
import com.example.shopapi.user.services.UserService;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.user.mappers.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserFacade {

    private final UserService userService;
    private final UserMapper userMapper;
    private final AuthorizationService authorizationService;
    private final CurrentUserService currentUserService;
    private final UserProfileService userProfileService;

    private final EmailVerificationService emailVerificationService;
    private final MailService mailService;
    private final AuthLinkBuilder authLinkBuilder;
    private final UserAccountService userAccountService;
    private final UserAvatarService userAvatarService;

    public UserResponse create(UserCreateRequest request) {
        User user = userService.create(request);

        log.info("User is created");

        return userMapper.toResponse(user);
    }

    public UserResponse get(Long id) {
        User user = userService.getUser(id);
        authorizationService.requireUserAccess(user);

        return userMapper.toResponse(user);
    }

    public Page<UserResponse> getUsers(
            UserFilter filter,
            Pageable pageable
    ) {
        return userService.getUsers(filter, pageable)
                .map(userMapper::toResponse);
    }

    public UserResponse update(
            Long id,
            UserUpdateRequest request
    ) {
        User user = userService.getUser(id);
        authorizationService.requireUserAccess(user);

        String oldEmail = user.getEmail();

        User updated = userService.update(user, request);
        log.info("User is updated");

        if (!oldEmail.equalsIgnoreCase(updated.getEmail())) {
            sendVerificationEmail(updated);
        }

        return userMapper.toResponse(updated);
    }

    private void sendVerificationEmail(User user) {
        try {
            String token = emailVerificationService.recreateToken(user);

            mailService.send(
                    user.getEmail(),
                    "Verify your email",
                    "Please verify your new email:\n"
                            + authLinkBuilder.verifyEmail(token)
            );
        } catch (MailException e) {
            log.warn("Verification email was not sent for userId={}", user.getId(), e);
        }
    }

    public void delete(Long id) {
        authorizationService.requireOwner(id);
        userAccountService.deleteAccount(id);
        log.info("User is deleted");
    }

    public void block(Long id) {
        authorizationService.requireAdmin();
        userAccountService.block(id);
    }

    public void unblock(Long id) {
        authorizationService.requireAdmin();
        userAccountService.unblock(id);
    }

    public UserProfileResponse getMyProfile() {
        Long userId = currentUserService.getCurrentUserId();

        return userProfileService.getMyProfile(userId);
    }

    public UserProfileResponse updateMyProfile(UpdateUserProfileRequest request) {
        Long userId = currentUserService.getCurrentUserId();

        log.info("User profile is updated");

        return userProfileService.updateMyProfile(userId, request);
    }

    public UserProfileResponse uploadAvatar(MultipartFile file) {
        Long userId = currentUserService.getCurrentUserId();
        userAvatarService.upload(userId, file);
        log.info("User avatar is updated");
        return userProfileService.getMyProfile(userId);
    }

    public void deleteAvatar() {
        Long userId = currentUserService.getCurrentUserId();
        userAvatarService.delete(userId);
        log.info("User avatar is deleted");
    }
}