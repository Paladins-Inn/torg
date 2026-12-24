/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The form of a new or a changed API key (ADR-061). The owner of the profile enters the description, the roles, and
 * the expiry; an admin enters the rate limit. An admin who does not own the key sees its details without inputs.
 *
 * @param frame              the layout data.
 * @param action             the target of the form.
 * @param cancelUrl          the API keys tab of the profile.
 * @param prefix             the prefix of a changed key; {@code null} for a new key.
 * @param editsDetails       whether the form offers the description, the roles, and the expiry: only to the owner.
 * @param description        the entered description.
 * @param roles              the roles that the owner holds, each with its choice.
 * @param keyRoles           the localized roles of a changed key, for an admin who does not own it.
 * @param expires            the entered expiry date ({@code yyyy-MM-dd}).
 * @param minDate            the first date the date field accepts: today in the zone of the user.
 * @param maxDate            the last date the date field accepts: the end of the maximum lifetime of a key without a
 *                           privileged role.
 * @param expiresHint        the hint of the expiry: zone and maximum lifetimes.
 * @param limitsRate         whether the form offers the rate limit: only to an admin.
 * @param rateLimit          the entered rate limit.
 * @param maxRateLimit       the highest rate limit.
 * @param errors             the translated errors of the form.
 * @param descriptionInvalid whether the description has an error.
 * @param rolesInvalid       whether the roles have an error.
 * @param expiresInvalid     whether the expiry has an error.
 * @param rateLimitInvalid   whether the rate limit has an error.
 */
public record ApiKeyFormView(
        Frame frame, String action, String cancelUrl, String prefix, boolean editsDetails, String description,
        List<RoleOption> roles, String keyRoles, String expires, String minDate, String maxDate, String expiresHint,
        boolean limitsRate, String rateLimit, int maxRateLimit, List<String> errors, boolean descriptionInvalid,
        boolean rolesInvalid, boolean expiresInvalid, boolean rateLimitInvalid) {
    /**
     * Normalizes the lists.
     *
     * @param frame              the layout data.
     * @param action             the target of the form.
     * @param cancelUrl          the API keys tab of the profile.
     * @param prefix             the prefix of a changed key.
     * @param editsDetails       whether the form offers the details.
     * @param description        the entered description.
     * @param roles              the roles that the owner holds.
     * @param keyRoles           the localized roles of a changed key.
     * @param expires            the entered expiry date.
     * @param minDate            the first date the date field accepts.
     * @param maxDate            the last date the date field accepts.
     * @param expiresHint        the hint of the expiry.
     * @param limitsRate         whether the form offers the rate limit.
     * @param rateLimit          the entered rate limit.
     * @param maxRateLimit       the highest rate limit.
     * @param errors             the errors.
     * @param descriptionInvalid whether the description has an error.
     * @param rolesInvalid       whether the roles have an error.
     * @param expiresInvalid     whether the expiry has an error.
     * @param rateLimitInvalid   whether the rate limit has an error.
     */
    public ApiKeyFormView {
        roles = roles == null ? List.of() : List.copyOf(roles);
        errors = errors == null ? List.of() : List.copyOf(errors);
    }

    /**
     * @return {@code true} for the form of a new key.
     */
    public boolean isNew() {
        return prefix == null;
    }

    /**
     * A role that the owner may give the key.
     *
     * @param value      the name of the role, the value of the checkbox.
     * @param label      the localized name of the role.
     * @param checked    whether the key has the role.
     * @param privileged whether the role shortens the maximum lifetime of the key.
     */
    public record RoleOption(String value, String label, boolean checked, boolean privileged) {
    }
}
