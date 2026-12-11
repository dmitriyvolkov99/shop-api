package com.example.shopapi.common.storage;

import com.example.shopapi.common.exception.runtime.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Slf4j
@Component
public class LocalFileStorage implements FileStorage {

    private static final String PUBLIC_PREFIX = "/uploads/";

    private final Path root;

    public LocalFileStorage(
            @Value("${app.storage.upload-dir}") String uploadDir
    ) {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public String save(
            MultipartFile file,
            String directory,
            String extension
    ) {
        String name = UUID.randomUUID() + "." + extension;
        Path targetDir = root.resolve(directory).normalize();
        Path target = targetDir.resolve(name).normalize();

        if (!target.startsWith(root)) {
            throw new BadRequestException("Invalid storage path");
        }

        try {
            Files.createDirectories(targetDir);

            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not store file", e);
        }

        String publicPath = PUBLIC_PREFIX + directory + "/" + name;
        deleteOnRollback(publicPath);
        return publicPath;
    }

    private void deleteOnRollback(String publicPath) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status != STATUS_COMMITTED) {
                            delete(publicPath);
                        }
                    }
                }
        );
    }

    @Override
    public void delete(String publicPath) {
        if (publicPath == null || !publicPath.startsWith(PUBLIC_PREFIX)) {
            return;
        }

        Path target = root
                .resolve(publicPath.substring(PUBLIC_PREFIX.length()))
                .normalize();

        if (!target.startsWith(root)) {
            return;
        }

        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            log.warn("Could not delete file {}", publicPath, e);
        }
    }

    @Override
    public void deleteAfterCommit(String publicPath) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            delete(publicPath);
                        }
                    }
            );
        } else {
            delete(publicPath);
        }
    }
}