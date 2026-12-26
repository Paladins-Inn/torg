/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.domain.ApiKey;

import java.util.UUID;

/**
 * Driving port: creating, changing, and revoking the API keys of a user profile (ADR-061). Only the owner creates keys
 * and changes their details; only an admin changes the rate limit; the owner and an admin revoke them. Each change
 * writes an event into the history of the profile.
 */
public interface ApiKeyCommand {
    /**
     * Creates a key of the own, active profile without a rate limit.
     *
     * @param profileId the id of the profile.
     * @param details   the description, the roles, and the expiry.
     * @param caller    the owner.
     * @return the stored key and its secret in plain text.
     * @throws ProfileAccessDeniedException if the caller is not the owner or the profile is not active.
     * @throws ProfileNotFoundException     if the profile does not exist.
     * @throws InvalidApiKeyException       if the details violate the rules.
     */
    IssuedApiKey create(UUID profileId, ApiKeyDetails details, SecurityCaller caller);

    /**
     * Changes a key; new details follow the rules of {@link #create}, counted from the time of the change.
     *
     * @param profileId the id of the profile.
     * @param keyId     the id of the key.
     * @param change    the new details (owner only), the new rate limit (admin only), or both.
     * @param caller    the caller.
     * @return the changed key.
     * @throws ProfileAccessDeniedException if the caller may not make the change or the profile is not active.
     * @throws ApiKeyNotFoundException      if the profile has no key of the id.
     * @throws InvalidApiKeyException       if the change violates the rules.
     * @throws IllegalArgumentException     if the change changes nothing.
     */
    ApiKey update(UUID profileId, UUID keyId, ApiKeyChange change, SecurityCaller caller);

    /**
     * Revokes (deletes) a key; a request with it fails at once.
     *
     * @param profileId the id of the profile.
     * @param keyId     the id of the key.
     * @param caller    the owner or an admin.
     * @throws ProfileAccessDeniedException if the caller is neither the owner nor an admin.
     * @throws ApiKeyNotFoundException      if the profile has no key of the id.
     */
    void revoke(UUID profileId, UUID keyId, SecurityCaller caller);
}
