package com.ga.gatekeeper.storage;

import org.springframework.core.io.Resource;

import java.util.Optional;
import java.util.UUID;

public interface AvatarStorage {

    StoredAvatar store(UUID userId, byte[] content, String contentType);

    void deleteByKey(String storageKey);

    Optional<Resource> loadByUserId(UUID userId);

    boolean isManagedUrl(String avatarUrl);

    Optional<String> resolveStorageKey(String avatarUrl);
}
