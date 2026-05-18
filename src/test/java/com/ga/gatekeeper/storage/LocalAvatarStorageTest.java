package com.ga.gatekeeper.storage;

import com.ga.gatekeeper.config.AvatarStorageProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class LocalAvatarStorageTest {

    private static final String BACKEND_BASE_URL = "http://localhost:8085";

    @TempDir
    Path tempDir;

    private LocalAvatarStorage storage;
    private UUID userId;

    @BeforeEach
    void setUp() {
        AvatarStorageProperties properties = new AvatarStorageProperties();
        properties.getLocal().setRootPath(tempDir.toString());
        storage = new LocalAvatarStorage(properties, BACKEND_BASE_URL);
        userId = UUID.randomUUID();
    }

    @Test
    @DisplayName("Should store avatar and load it by user id")
    void shouldStoreAndLoadAvatar() throws IOException {
        byte[] content = new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47};

        StoredAvatar stored = storage.store(userId, content, "image/png");

        assertThat(stored.storageKey()).isEqualTo(userId + ".png");
        assertThat(stored.publicUrl()).isEqualTo(BACKEND_BASE_URL + "/api/users/" + userId + "/avatar");
        assertThat(storage.isManagedUrl(stored.publicUrl())).isTrue();
        assertThat(storage.resolveStorageKey(stored.publicUrl())).contains(stored.storageKey());

        Optional<Resource> loaded = storage.loadByUserId(userId);
        assertThat(loaded).isPresent();
        assertThat(loaded.get().getContentAsByteArray()).isEqualTo(content);
    }

    @Test
    @DisplayName("Should overwrite avatar when re-uploading for same user")
    void shouldOverwriteAvatarForSameUser() throws IOException {
        byte[] pngContent = new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47};
        byte[] jpegContent = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

        storage.store(userId, pngContent, "image/png");
        StoredAvatar replaced = storage.store(userId, jpegContent, "image/jpeg");

        assertThat(replaced.storageKey()).isEqualTo(userId + ".jpg");
        assertThat(Files.exists(tempDir.resolve(userId + ".png"))).isFalse();
        assertThat(Files.exists(tempDir.resolve(userId + ".jpg"))).isTrue();
        assertThat(storage.loadByUserId(userId)).isPresent();
        assertThat(storage.loadByUserId(userId).get().getContentAsByteArray()).isEqualTo(jpegContent);
    }

    @Test
    @DisplayName("Should delete avatar by storage key")
    void shouldDeleteAvatarByKey() throws IOException {
        StoredAvatar stored = storage.store(userId, new byte[] {1, 2, 3}, "image/png");

        storage.deleteByKey(stored.storageKey());

        assertThat(storage.loadByUserId(userId)).isEmpty();
        assertThat(Files.exists(tempDir.resolve(stored.storageKey()))).isFalse();
    }

    @Test
    @DisplayName("Should treat delete by missing key as idempotent")
    void shouldDeleteMissingKeyIdempotently() {
        storage.deleteByKey("missing.png");
    }

    @Test
    @DisplayName("Should not treat external avatar URLs as managed")
    void shouldRejectExternalAvatarUrls() {
        assertThat(storage.isManagedUrl("https://cdn.example.com/avatar.png")).isFalse();
        assertThat(storage.resolveStorageKey("https://cdn.example.com/avatar.png")).isEmpty();
    }
}
