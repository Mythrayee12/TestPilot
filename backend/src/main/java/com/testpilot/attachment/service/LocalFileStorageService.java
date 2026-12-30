package com.testpilot.attachment.service;

import com.testpilot.common.exception.ResourceNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

@Service
public class LocalFileStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalFileStorageService.class);

    private final Path rootDir;

    public LocalFileStorageService(@Value("${app.storage.local-dir:./uploads}") String localDir) {
        this.rootDir = Path.of(localDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.rootDir);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize attachment storage directory: " + this.rootDir, ex);
        }
    }

    @Override
    public void store(String storageKey, InputStream data) {
        Path target = resolveSafe(storageKey);
        try {
            Files.createDirectories(target.getParent());
            Files.copy(data, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store attachment file", ex);
        }
    }

    @Override
    public Resource load(String storageKey) {
        Path target = resolveSafe(storageKey);
        if (!Files.exists(target) || !Files.isReadable(target)) {
            throw new ResourceNotFoundException("Attachment file not found on storage");
        }
        return new FileSystemResource(target);
    }

    @Override
    public void delete(String storageKey) {
        Path target = resolveSafe(storageKey);
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            log.warn("Could not delete attachment file {}: {}", storageKey, ex.getMessage());
        }
    }

    private Path resolveSafe(String storageKey) {
        Path resolved = rootDir.resolve(storageKey).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new IllegalArgumentException("Invalid storage path");
        }
        return resolved;
    }
}
