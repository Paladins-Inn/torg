/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.ApiKey;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: persistence of the API keys of the user profiles (ADR-061).
 */
public interface ApiKeyPersistencePort {
    /**
     * @param profileId the id of the user profile.
     * @return the keys of the profile, the newest first.
     */
    List<ApiKey> findByOwner(UUID profileId);

    /**
     * @param prefix the prefix {@code dcis_<id>} of a key.
     * @return the keys with the prefix; normally one or none.
     */
    List<ApiKey> findByPrefix(String prefix);

    /**
     * @param id the id of the key.
     * @return the key, if it exists.
     */
    Optional<ApiKey> findById(UUID id);

    /**
     * Stores a new key and its history entry in one transaction: both are stored, or neither (ADR-053).
     *
     * @param key   the new key.
     * @param entry the history entry of the user profile.
     * @return the stored key.
     */
    ApiKey create(ApiKey key, HistoryEntry entry);

    /**
     * Stores the changed description, roles, expiry, and rate limit of a key and its history entry in one transaction
     * (ADR-053). The prefix, the digest, the owner, and the time of the last use stay.
     *
     * @param key   the changed key.
     * @param entry the history entry of the user profile.
     * @return the stored key; empty if the key no longer exists, for example because it was revoked meanwhile.
     */
    Optional<ApiKey> update(ApiKey key, HistoryEntry entry);

    /**
     * Deletes a key and stores its history entry in one transaction (ADR-053).
     *
     * @param key   the key to delete.
     * @param entry the history entry of the user profile.
     */
    void delete(ApiKey key, HistoryEntry entry);

    /**
     * Records the last use of a key; changes neither the version nor the time of the last change of the key.
     *
     * @param id       the id of the key.
     * @param lastUsed the time of the use.
     */
    void recordUse(UUID id, OffsetDateTime lastUsed);
}
