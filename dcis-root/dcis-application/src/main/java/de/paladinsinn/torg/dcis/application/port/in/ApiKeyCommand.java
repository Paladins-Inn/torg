/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.ApiKey;

import java.util.UUID;

/**
 * Driving port: creating, changing, and revoking the API keys of a user profile (ADR-061). Only the owner of the
 * profile creates its keys and changes their description, roles, and expiry; only {@code ADMIN} changes the rate
 * limit; the owner, {@code JUDGE}, and {@code ADMIN} revoke them. Each change writes a {@code private} entry into the
 * history of the profile (ADR-053).
 */
public interface ApiKeyCommand {
    /** The violation code of an expiry beyond the maximum lifetime of the roles; the argument is the maximum. */
    String EXPIRY_TOO_LATE = "violation.api-key-expiry-too-late";
    /** The violation code of a rate limit out of range; the argument is the highest rate limit. */
    String RATE_LIMIT_RANGE = "violation.api-key-rate-limit";

    /**
     * Creates a key of the own, active profile without a rate limit.
     *
     * @param profileId the id of the user profile.
     * @param details   the description, the roles (a subset of the current roles of the profile), and the expiry
     *                  (required, in the future, and at most the maximum lifetime of the roles from now).
     * @param caller    the caller; only the owner of the profile.
     * @return the stored key and its secret in plain text, which the DCIS never shows again.
     * @throws OperativeAccessDeniedException if the caller is not the owner of the profile or the profile is
     *                                        deactivated.
     * @throws UserProfileNotFoundException   if the profile does not exist.
     * @throws InvalidApiKeyException         if the details violate the rules.
     */
    IssuedApiKey create(UUID profileId, ApiKeyDetails details, OperativeCaller caller);

    /**
     * Changes a key of a profile. New details follow the rules of {@link #create}, with the maximum lifetime counted
     * from the time of the change; so the owner also extends a key.
     *
     * @param profileId the id of the user profile.
     * @param keyId     the id of the key.
     * @param change    the new details (owner only), the new rate limit ({@code ADMIN} only), or both.
     * @param caller    the caller.
     * @return the changed key.
     * @throws OperativeAccessDeniedException if the caller changes details without owning the profile, changes the
     *                                        rate limit without the role {@code ADMIN}, or if the profile is
     *                                        deactivated.
     * @throws ApiKeyNotFoundException        if the profile has no key of the id.
     * @throws UserProfileNotFoundException   if the profile does not exist.
     * @throws InvalidApiKeyException         if the change violates the rules.
     * @throws IllegalArgumentException       if the change changes nothing.
     */
    ApiKey update(UUID profileId, UUID keyId, ApiKeyChange change, OperativeCaller caller);

    /**
     * Revokes (deletes) a key of a profile. A request with the key fails at once afterwards.
     *
     * @param profileId the id of the user profile.
     * @param keyId     the id of the key.
     * @param caller    the caller: the owner of the profile, a judge, or an admin.
     * @throws OperativeAccessDeniedException if the caller is neither the owner of the profile nor judge or admin.
     * @throws ApiKeyNotFoundException        if the profile has no key of the id.
     */
    void revoke(UUID profileId, UUID keyId, OperativeCaller caller);
}
