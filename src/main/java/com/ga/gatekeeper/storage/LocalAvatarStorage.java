package com.ga.gatekeeper.storage;

import com.ga.gatekeeper.config.AvatarStorageProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

@Component
@Primary
@ConditionalOnProperty(name = "app.avatar.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalAvatarStorage implements AvatarStorage {

    private static final String AVATAR_PATH_SUFFIX = "/avatar";
    private static final String USERS_PATH_SEGMENT = "/api/users/";

    private final AvatarStorageProperties properties;
    private final String backendBaseUrl;

    public LocalAvatarStorage(
            AvatarStorageProperties properties,
            @Value("${app.backend.base-url}") String backendBaseUrl) {
        this.properties = properties;
        this.backendBaseUrl = backendBaseUrl;
    }

    @Override
    public StoredAvatar store(UUID userId, byte[] content, String contentType) {
        String extension = extensionForContentType(contentType);
        String storageKey = userId + "." + extension;
        Path rootPath = resolveRootPath();

        try {
            Files.createDirectories(rootPath);
            deleteExistingAvatars(userId, rootPath);
            Path target = rootPath.resolve(storageKey);
            Files.write(target, content, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to store avatar for user " + userId, ex);
        }

        return new StoredAvatar(storageKey, buildPublicUrl(userId));
    }

    @Override
    public void deleteByKey(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }

        Path target = resolveRootPath().resolve(storageKey);
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to delete avatar " + storageKey, ex);
        }
    }

    @Override
    public Optional<Resource> loadByUserId(UUID userId) {
        return findAvatarPath(userId).map(FileSystemResource::new);
    }

    @Override
    public boolean isManagedUrl(String avatarUrl) {
        if (avatarUrl == null || avatarUrl.isBlank()) {
            return false;
        }

        String normalizedBaseUrl = normalizedBaseUrl();
        if (normalizedBaseUrl.isBlank()) {
            return false;
        }

        String expectedPrefix = normalizedBaseUrl + USERS_PATH_SEGMENT;
        if (!avatarUrl.startsWith(expectedPrefix) || !avatarUrl.endsWith(AVATAR_PATH_SUFFIX)) {
            return false;
        }

        return parseUserIdFromManagedUrl(avatarUrl).isPresent();
    }

    @Override
    public Optional<String> resolveStorageKey(String avatarUrl) {
        if (!isManagedUrl(avatarUrl)) {
            return Optional.empty();
        }

        return parseUserIdFromManagedUrl(avatarUrl)
                .flatMap(this::findAvatarPath)
                .map(path -> path.getFileName().toString());
    }

    private Path resolveRootPath() {
        return Path.of(properties.getLocal().getRootPath()).toAbsolutePath().normalize();
    }

    private String buildPublicUrl(UUID userId) {
        return normalizedBaseUrl() + USERS_PATH_SEGMENT + userId + AVATAR_PATH_SUFFIX;
    }

    private String normalizedBaseUrl() {
        if (backendBaseUrl == null) {
            return "";
        }
        return backendBaseUrl.endsWith("/")
                ? backendBaseUrl.substring(0, backendBaseUrl.length() - 1)
                : backendBaseUrl;
    }

    private Optional<UUID> parseUserIdFromManagedUrl(String avatarUrl) {
        int usersIndex = avatarUrl.indexOf(USERS_PATH_SEGMENT);
        if (usersIndex < 0) {
            return Optional.empty();
        }

        String afterUsers = avatarUrl.substring(usersIndex + USERS_PATH_SEGMENT.length());
        if (!afterUsers.endsWith(AVATAR_PATH_SUFFIX)) {
            return Optional.empty();
        }

        String userIdValue = afterUsers.substring(0, afterUsers.length() - AVATAR_PATH_SUFFIX.length());
        if (userIdValue.contains("/")) {
            return Optional.empty();
        }

        try {
            return Optional.of(UUID.fromString(userIdValue));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private Optional<Path> findAvatarPath(UUID userId) {
        Path rootPath = resolveRootPath();
        if (!Files.isDirectory(rootPath)) {
            return Optional.empty();
        }

        String prefix = userId + ".";
        try (Stream<Path> files = Files.list(rootPath)) {
            return files
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().startsWith(prefix))
                    .findFirst();
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to list avatars for user " + userId, ex);
        }
    }

    private void deleteExistingAvatars(UUID userId, Path rootPath) throws IOException {
        if (!Files.isDirectory(rootPath)) {
            return;
        }

        String prefix = userId + ".";
        try (Stream<Path> files = Files.list(rootPath)) {
            files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().startsWith(prefix))
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ex) {
                            throw new UncheckedIOException("Failed to delete existing avatar " + path, ex);
                        }
                    });
        }
    }

    private static String extensionForContentType(String contentType) {
        return switch (contentType) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            case "image/gif" -> "gif";
            default -> throw new IllegalArgumentException("Unsupported avatar content type: " + contentType);
        };
    }
}
