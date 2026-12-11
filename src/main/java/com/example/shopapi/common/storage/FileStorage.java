package com.example.shopapi.common.storage;

import org.springframework.web.multipart.MultipartFile;

public interface FileStorage {

    String save(MultipartFile file, String directory, String extension);

    void delete(String publicPath);

    void deleteAfterCommit(String publicPath);
}