package com.omnigrade.service;

import com.omnigrade.exception.ApiException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class LocalStorageService {

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/png", "image/jpeg", "image/webp", "application/pdf");

    private final Path rootDir;
    private final long maxBytes;

    public LocalStorageService(
            @Value("${omnigrade.storage.local-path}") String localPath,
            @Value("${omnigrade.storage.max-file-size-mb}") long maxFileSizeMb) {
        this.rootDir = Path.of(localPath).toAbsolutePath().normalize();
        this.maxBytes = maxFileSizeMb * 1024L * 1024L;
    }

    public String store(UUID submissionId, MultipartFile file) {
        if (file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Uploaded file is empty");
        }
        if (file.getSize() > maxBytes) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FILE_TOO_LARGE", "File exceeds maximum allowed size");
        }
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
        if (!ALLOWED_TYPES.contains(contentType)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "UNSUPPORTED_FILE_TYPE",
                    "Only PNG, JPEG, WEBP, and PDF files are supported");
        }

        String original = file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload";
        String safeName = original.replaceAll("[^a-zA-Z0-9._-]", "_");
        Path subDir = rootDir.resolve(submissionId.toString()).normalize();
        Path target = subDir.resolve(UUID.randomUUID() + "_" + safeName).normalize();
        if (!target.startsWith(subDir)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PATH", "Invalid filename");
        }

        try {
            Files.createDirectories(subDir);
            file.transferTo(target);
        } catch (IOException exc) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_ERROR", "Failed to store file");
        }
        return rootDir.relativize(target).toString().replace("\\", "/");
    }

    public Resource loadAsResource(String relativePath) {
        Path resolved = rootDir.resolve(relativePath).normalize();
        if (!resolved.startsWith(rootDir) || !Files.exists(resolved)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "FILE_NOT_FOUND", "Stored file not found");
        }
        return new PathResource(resolved);
    }

    public byte[] readBytes(String relativePath) {
        Path resolved = rootDir.resolve(relativePath).normalize();
        if (!resolved.startsWith(rootDir) || !Files.exists(resolved)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "FILE_NOT_FOUND", "Stored file not found");
        }
        try {
            return Files.readAllBytes(resolved);
        } catch (IOException exc) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_ERROR", "Failed to read stored file");
        }
    }
}
