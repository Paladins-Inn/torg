/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.domain.ApiKey;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;

import java.util.List;
import java.util.UUID;

/**
 * Driving port: the API keys of a user profile (ADR-061). The owner and the admin read them; a key never carries a
 * secret.
 */
public interface ApiKeyQuery {
    /**
     * @param profileId the id of the profile.
     * @param caller    the owner or an admin.
     * @return the keys of the profile, the newest first.
     * @throws ProfileAccessDeniedException if the caller is neither the owner nor an admin.
     */
    List<ApiKey> list(UUID profileId, SecurityCaller caller);

    /**
     * @param profileId the id of the profile.
     * @param keyId     the id of the key.
     * @param caller    the owner or an admin.
     * @return the key.
     * @throws ProfileAccessDeniedException if the caller is neither the owner nor an admin.
     * @throws ApiKeyNotFoundException      if the profile has no key of the id.
     */
    ApiKey get(UUID profileId, UUID keyId, SecurityCaller caller);

    /**
     * @return the configured maximum lifetimes, for example for the latest expiry in a form.
     */
    ApiKeyLifetime lifetime();
}
