package com.example.shopapi.product.services;

import com.example.shopapi.common.storage.FileStorage;
import com.example.shopapi.product.dto.ImageMetadata;
import com.example.shopapi.common.exception.runtime.BadRequestException;
import com.example.shopapi.auth.security.ImageValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ImageUploadService {

    private static final String IMAGES_DIR = "images";
    private static final int MAX_DIMENSION = 8000;
    private static final int MAX_FILE_NAME_LENGTH = 100;

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png"
    );

    private final ImageValidator imageValidator;
    private final FileStorage fileStorage;

    public ImageMetadata process(MultipartFile file) {
        imageValidator.validate(file);

        try {
            BufferedImage image = ImageIO.read(file.getInputStream());

            if (image == null
                    || image.getWidth() > MAX_DIMENSION
                    || image.getHeight() > MAX_DIMENSION) {
                throw new BadRequestException("Image dimensions are too large");
            }

            String storagePath = fileStorage.save(
                    file,
                    IMAGES_DIR,
                    EXTENSIONS.get(file.getContentType())
            );

            return new ImageMetadata(
                    sanitizeFileName(file.getOriginalFilename()),
                    file.getContentType(),
                    file.getSize(),
                    storagePath,
                    image.getWidth(),
                    image.getHeight()
            );
        } catch (IOException e) {
            throw new BadRequestException("Image processing failed");
        }
    }

    private String sanitizeFileName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return "image";
        }

        String cleaned = originalName.replaceAll("[^A-Za-z0-9._-]", "_");

        return cleaned.length() > MAX_FILE_NAME_LENGTH
                ? cleaned.substring(0, MAX_FILE_NAME_LENGTH)
                : cleaned;
    }
}