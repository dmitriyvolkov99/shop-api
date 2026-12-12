package com.example.shopapi.user.services;

import com.example.shopapi.auth.services.RefreshTokenService;
import com.example.shopapi.common.exception.conflict.ConflictException;
import com.example.shopapi.common.exception.notFound.UserNotFoundException;
import com.example.shopapi.searchHistory.SearchHistoryService;
import com.example.shopapi.recentlyViewed.RecentlyViewedRepository;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.user.enums.UserRole;
import com.example.shopapi.user.repositories.UserRepository;
import com.example.shopapi.wishlist.WishlistItem;
import com.example.shopapi.wishlist.WishlistRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

// ConflictException: возьми импорт из UserValidator

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class UserAccountService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final WishlistRepository wishlistRepository;
    private final SearchHistoryService searchHistoryService;
    private final RecentlyViewedRepository recentlyViewedRepository;

    public void block(Long id) {
        User user = load(id);
        requireNotAdmin(user, "Admin accounts can't be blocked");

        if (user.isBlocked()) {
            return;
        }

        user.setBlocked(true);
        revokeAccess(user);
        log.info("User is blocked, userId={}", id);
    }

    public void unblock(Long id) {
        User user = load(id);
        user.setBlocked(false);
        log.info("User is unblocked, userId={}", id);
    }

    /**
     * Мягкое удаление: личные данные стираются, заказы и отзывы остаются.
     */
    public void deleteAccount(Long id) {
        User user = load(id);
        requireNotAdmin(user, "Admin accounts can't be deleted");

        List<WishlistItem> wishlist = wishlistRepository.findByUserId(id);
        wishlist.forEach(item -> item.getProduct().decreaseWishlist());
        wishlistRepository.deleteAll(wishlist);

        searchHistoryService.clear(user);
        recentlyViewedRepository.deleteByUserId(id);
        user.getAddresses().clear();

        user.setUsername("deleted_" + id);
        user.setEmail("deleted_" + id + "@deleted.invalid");
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setEmailVerified(false);
        user.setFirstName(null);
        user.setLastName(null);
        user.setPhone(null);
        user.setAvatarUrl(null);
        user.setBlocked(true);

        revokeAccess(user);
        log.info("User account is deleted, userId={}", id);
    }

    private void revokeAccess(User user) {
        user.setTokenVersion(user.getTokenVersion() + 1);
        refreshTokenService.revokeAllByUserId(user.getId());
    }

    private void requireNotAdmin(User user, String message) {
        if (user.getRole() == UserRole.ADMIN) {
            throw new ConflictException(message);
        }
    }

    private User load(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
    }
}