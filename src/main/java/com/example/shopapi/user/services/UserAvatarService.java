package com.example.shopapi.user.services;

import com.example.shopapi.common.exception.notFound.UserNotFoundException;
import com.example.shopapi.common.storage.FileStorage;
import com.example.shopapi.product.dto.ImageMetadata;
import com.example.shopapi.product.services.ImageUploadService;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.user.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

// Импорты ImageMetadata и FileStorage: возьми из ImageUploadService

@Service
@RequiredArgsConstructor
@Transactional
public class UserAvatarService {

    private static final String UPLOADS_PREFIX = "/uploads/";

    private final UserRepository userRepository;
    private final ImageUploadService imageUploadService;
    private final FileStorage fileStorage;

    public void upload(Long userId, MultipartFile file) {
        User user = load(userId);

        ImageMetadata metadata = imageUploadService.process(file);

        removeOldFile(user.getAvatarUrl());
        user.setAvatarUrl(metadata.storagePath());
    }

    public void delete(Long userId) {
        User user = load(userId);

        removeOldFile(user.getAvatarUrl());
        user.setAvatarUrl(null);
    }

    private void removeOldFile(String url) {
        // Внешние ссылки (если остались от старой версии) не трогаем
        if (url != null && url.startsWith(UPLOADS_PREFIX)) {
            fileStorage.deleteAfterCommit(url);
        }
    }

    private User load(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
    }
}