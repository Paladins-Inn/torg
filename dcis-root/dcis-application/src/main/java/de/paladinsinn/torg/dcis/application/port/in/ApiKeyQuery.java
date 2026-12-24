/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.ApiKey;
import de.paladinsinn.torg.dcis.domain.model.ApiKeyLifetime;

import java.util.List;
import java.util.UUID;

/**
 * Driving port: the API keys of a user profile (ADR-061). The owner of the profile, {@code JUDGE}, and {@code ADMIN}
 * read its keys; the keys never carry a secret, only the prefix and the digest.
 */
public interface ApiKeyQuery {
    /**
     * @param profileId the id of the user profile.
     * @param caller    the caller: the owner of the profile, a judge, or an admin.
     * @return the keys of the profile, the newest first.
     * @throws OperativeAccessDeniedException if the caller is neither the owner of the profile nor judge or admin.
     */
    List<ApiKey> list(UUID profileId, OperativeCaller caller);

    /**
     * @param profileId the id of the user profile.
     * @param keyId     the id of the key.
     * @param caller    the caller: the owner of the profile, a judge, or an admin.
     * @return the key.
     * @throws OperativeAccessDeniedException if the caller is neither the owner of the profile nor judge or admin.
     * @throws ApiKeyNotFoundException        if the profile has no key of the id.
     */
    ApiKey get(UUID profileId, UUID keyId, OperativeCaller caller);

    /**
     * @return the configured maximum lifetimes of the keys, for example to offer the latest expiry in a form.
     */
    ApiKeyLifetime lifetime();
}
