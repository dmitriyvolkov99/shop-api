package com.example.shopapi.user.controllers;

import com.example.shopapi.auth.services.CurrentUserService;
import com.example.shopapi.common.exception.runtime.BadRequestException;
import com.example.shopapi.user.CustomUserPrincipal;
import com.example.shopapi.user.dto.MeResponse;
import com.example.shopapi.user.dto.UpdateUserProfileRequest;
import com.example.shopapi.user.dto.UserCreateRequest;
import com.example.shopapi.user.dto.UserProfileResponse;
import com.example.shopapi.user.dto.UserResponse;
import com.example.shopapi.user.dto.UserUpdateRequest;
import com.example.shopapi.user.facades.UserFacade;
import com.example.shopapi.user.UserFilter;
import com.example.shopapi.user.enums.UserRole;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Set;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private static final int MAX_PAGE_SIZE = 50;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "username", "email", "role");

    private final UserFacade userFacade;
    private final CurrentUserService currentUserService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse create(@Valid @RequestBody UserCreateRequest request) {
        return userFacade.create(request);
    }

    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id) {
        return userFacade.get(id);
    }

    @GetMapping
    public Page<UserResponse> getUsers(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) UserRole role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id") String sortBy
    ) {
        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new BadRequestException("Unsupported sort field: " + sortBy);
        }

        UserFilter filter = new UserFilter();
        filter.setUsername(username);
        filter.setEmail(email);
        filter.setRole(role);

        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(sortBy)
        );

        return userFacade.getUsers(filter, pageable);
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request) {
        return userFacade.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        userFacade.delete(id);
    }

    @GetMapping("/me")
    public MeResponse me() {
        CustomUserPrincipal user = currentUserService.getCurrentUser();

        return new MeResponse(
                user.getUserId(),
                user.getUsername(),
                user.getRole()
        );
    }

    @GetMapping("/me/profile")
    public UserProfileResponse myProfile() {
        return userFacade.getMyProfile();
    }

    @PutMapping("/me/profile")
    public UserProfileResponse updateProfile(@Valid @RequestBody UpdateUserProfileRequest request) {
        return userFacade.updateMyProfile(request);
    }

    @PatchMapping("/{id}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void block(@PathVariable Long id) {
        userFacade.block(id);
    }

    @PatchMapping("/{id}/unblock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void unblock(@PathVariable Long id) {
        userFacade.unblock(id);
    }

    @PostMapping(
            value = "/me/avatar",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public UserProfileResponse uploadAvatar(
            @RequestPart("file") MultipartFile file
    ) {
        return userFacade.uploadAvatar(file);
    }

    @DeleteMapping("/me/avatar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAvatar() {
        userFacade.deleteAvatar();
    }
}