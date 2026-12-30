package com.testpilot.attachment.service;

import java.io.InputStream;
import org.springframework.core.io.Resource;

/**
 * Storage abstraction so local Docker volume storage can be swapped for S3 / R2 / MinIO later
 * without changing controllers, services, or the database schema.
 */
public interface StorageService {

    void store(String storageKey, InputStream data);

    Resource load(String storageKey);

    void delete(String storageKey);
}
