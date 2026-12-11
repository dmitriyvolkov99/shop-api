package com.example.shopapi.common.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class LocalFileStorageTest {

    @TempDir
    Path tempDir;

    @Test
    void should_save_file_and_return_public_path() throws Exception {
        LocalFileStorage storage = new LocalFileStorage(tempDir.toString());

        MockMultipartFile file = new MockMultipartFile(
                "file", "photo.png", "image/png", new byte[]{1, 2, 3}
        );

        String path = storage.save(file, "images", "png");

        assertThat(path).startsWith("/uploads/images/").endsWith(".png");

        Path saved = tempDir.resolve(path.substring("/uploads/".length()));
        assertThat(saved).exists();
        assertThat(Files.readAllBytes(saved)).containsExactly(1, 2, 3);
    }

    @Test
    void should_delete_saved_file() {
        LocalFileStorage storage = new LocalFileStorage(tempDir.toString());

        MockMultipartFile file = new MockMultipartFile(
                "file", "photo.png", "image/png", new byte[]{1}
        );

        String path = storage.save(file, "images", "png");
        Path saved = tempDir.resolve(path.substring("/uploads/".length()));

        storage.delete(path);

        assertThat(saved).doesNotExist();
    }

    @Test
    void should_not_delete_files_outside_storage_root() throws Exception {
        Path root = tempDir.resolve("root");
        Files.createDirectories(root);
        Path outside = tempDir.resolve("secret.txt");
        Files.writeString(outside, "secret");

        LocalFileStorage storage = new LocalFileStorage(root.toString());

        storage.delete("/uploads/../secret.txt");

        assertThat(outside).exists();
    }
}