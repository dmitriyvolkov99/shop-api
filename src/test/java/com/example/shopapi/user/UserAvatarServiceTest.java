package com.example.shopapi.user;

import com.example.shopapi.testconfig.IntegrationTest;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.user.repositories.UserRepository;
import com.example.shopapi.user.services.UserAvatarService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserAvatarServiceTest extends IntegrationTest {

    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired private UserAvatarService avatarService;
    @Autowired private UserRepository userRepository;

    @Test
    void should_upload_replace_and_delete_avatar() throws IOException {
        User user = createUser();

        avatarService.upload(user.getId(), png());
        String first = reload(user).getAvatarUrl();
        assertThat(first).startsWith("/uploads/");

        avatarService.upload(user.getId(), png());
        String second = reload(user).getAvatarUrl();
        assertThat(second).startsWith("/uploads/").isNotEqualTo(first);

        avatarService.delete(user.getId());
        assertThat(reload(user).getAvatarUrl()).isNull();
    }

    @Test
    void should_reject_non_image_file() {
        User user = createUser();

        MockMultipartFile fake = new MockMultipartFile(
                "file", "avatar.png", "image/png", "not an image".getBytes());

        assertThatThrownBy(() -> avatarService.upload(user.getId(), fake))
                .isInstanceOf(RuntimeException.class);
        assertThat(reload(user).getAvatarUrl()).isNull();
    }

    private User reload(User user) {
        return userRepository.findById(user.getId()).orElseThrow();
    }

    private User createUser() {
        int n = SEQ.incrementAndGet();
        User user = new User();
        user.setUsername("avatar_user_" + n);
        user.setEmail("avatar_user_" + n + "@test.com");
        user.setPassword("password");
        return userRepository.save(user);
    }

    private MockMultipartFile png() throws IOException {
        BufferedImage image = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return new MockMultipartFile("file", "avatar.png", "image/png", out.toByteArray());
    }
}