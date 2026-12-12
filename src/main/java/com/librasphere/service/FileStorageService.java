package com.librasphere.service;

import com.librasphere.exception.FileStorageException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024;
    private static final Map<String, String> ALLOWED_CONTENT_TYPES = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp"
    );

    private final Path coversLocation;

    public FileStorageService(@Value("${app.upload.covers-dir:./uploads/covers}") String coversDir) {
        this.coversLocation = Paths.get(coversDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.coversLocation);
        } catch (IOException e) {
            throw new FileStorageException("Could not initialize cover upload directory.", e);
        }
    }

    public String storeCoverImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new FileStorageException("Please select an image file to upload.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new FileStorageException("Cover image exceeds maximum size of 5 MB.");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.containsKey(contentType.toLowerCase())) {
            throw new FileStorageException("Invalid file type. Only JPEG, PNG, and WebP images are allowed.");
        }
        validateImageSignature(file, contentType.toLowerCase());

        String extension = ALLOWED_CONTENT_TYPES.get(contentType.toLowerCase());
        String filename = UUID.randomUUID() + extension;
        Path target = this.coversLocation.resolve(filename).normalize();
        if (!target.startsWith(this.coversLocation)) {
            throw new FileStorageException("Invalid target file path.");
        }
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/covers/" + filename;
        } catch (IOException e) {
            throw new FileStorageException("Failed to store book cover image.", e);
        }
    }

    public Path getCoversLocation() {
        return coversLocation;
    }

    private void validateImageSignature(MultipartFile file, String contentType) {
        try (InputStream in = file.getInputStream()) {
            byte[] header = new byte[12];
            int read = in.read(header);
            if (read < 4) {
                throw new FileStorageException("Uploaded file is not a valid image.");
            }
            if ("image/png".equals(contentType)) {
                boolean isPng = (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G';
                if (!isPng) throw new FileStorageException("File content does not match PNG signature.");
            } else if ("image/jpeg".equals(contentType)) {
                boolean isJpg = (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8;
                if (!isJpg) throw new FileStorageException("File content does not match JPEG signature.");
            } else if ("image/webp".equals(contentType)) {
                boolean isRiff = read >= 12 && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                        && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
                if (!isRiff) throw new FileStorageException("File content does not match WebP signature.");
            }
        } catch (IOException e) {
            throw new FileStorageException("Unable to inspect uploaded image file.", e);
        }
    }
}
