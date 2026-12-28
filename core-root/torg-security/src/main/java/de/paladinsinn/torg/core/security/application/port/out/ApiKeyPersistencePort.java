/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import de.paladinsinn.torg.core.security.domain.ApiKey;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: persistence of the API keys (ADR-061, ADR-064), tables {@code torg_api_key} and
 * {@code torg_api_key_role}.
 */
public interface ApiKeyPersistencePort {
    /**
     * @param profileId the id of the profile.
     * @return the keys of the profile, the newest first.
     */
    List<ApiKey> findByOwner(UUID profileId);

    /**
     * @param prefix the prefix of a key.
     * @return the keys with the prefix; normally one or none.
     */
    List<ApiKey> findByPrefix(String prefix);

    /**
     * @param id the id of the key.
     * @return the key, if it exists.
     */
    Optional<ApiKey> findById(UUID id);

    /**
     * Stores a new key.
     *
     * @param key the new key.
     * @return the stored key.
     */
    ApiKey create(ApiKey key);

    /**
     * Stores the changed description, roles, expiry, and rate limit; prefix, digest, owner, and last use stay.
     *
     * @param key the changed key.
     * @return the stored key; empty if the key no longer exists.
     */
    Optional<ApiKey> update(ApiKey key);

    /**
     * Deletes a key.
     *
     * @param key the key.
     */
    void delete(ApiKey key);

    /**
     * Records the last use; changes neither the version nor the time of the last change.
     *
     * @param id       the id of the key.
     * @param lastUsed the time of the use.
     */
    void recordUse(UUID id, Instant lastUsed);
}
