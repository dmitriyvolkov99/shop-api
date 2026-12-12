package com.example.shopapi.user;

import com.example.shopapi.testconfig.IntegrationTest;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.user.enums.UserRole;
import com.example.shopapi.user.repositories.UserRepository;
import com.example.shopapi.user.services.UserAccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserAccountServiceTest extends IntegrationTest {

    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired private UserAccountService accountService;
    @Autowired private UserRepository userRepository;

    @Test
    void should_block_user_and_invalidate_tokens() {
        User user = createUser(UserRole.USER);
        long versionBefore = user.getTokenVersion();

        accountService.block(user.getId());

        User reloaded = userRepository.findById(user.getId()).orElseThrow();
        assertThat(reloaded.isBlocked()).isTrue();
        assertThat(reloaded.getTokenVersion()).isEqualTo(versionBefore + 1);

        accountService.unblock(user.getId());
        assertThat(userRepository.findById(user.getId()).orElseThrow().isBlocked()).isFalse();
    }

    @Test
    void should_not_block_or_delete_admin() {
        User admin = createUser(UserRole.ADMIN);

        assertThatThrownBy(() -> accountService.block(admin.getId()))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> accountService.deleteAccount(admin.getId()))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void should_anonymize_user_instead_of_deleting_row() {
        User user = createUser(UserRole.USER);
        user.setFirstName("John");
        user.setPhone("+1234567890");
        userRepository.save(user);

        accountService.deleteAccount(user.getId());

        User reloaded = userRepository.findById(user.getId()).orElseThrow();
        assertThat(reloaded.getUsername()).isEqualTo("deleted_" + user.getId());
        assertThat(reloaded.getEmail()).endsWith("@deleted.invalid");
        assertThat(reloaded.getFirstName()).isNull();
        assertThat(reloaded.getPhone()).isNull();
        assertThat(reloaded.isBlocked()).isTrue();
    }

    private User createUser(UserRole role) {
        int n = SEQ.incrementAndGet();
        User user = new User();
        user.setUsername("acc_user_" + n);
        user.setEmail("acc_user_" + n + "@test.com");
        user.setPassword("password");
        user.setRole(role);
        return userRepository.save(user);
    }
}