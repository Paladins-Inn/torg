/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * A single user profile (ADR-056). The fields that the caller may not see are absent.
 *
 * @param id              the id.
 * @param name            the name of the profile.
 * @param userName        the user name of the login; unique among the user profiles.
 * @param publiclyVisible whether everyone may see the profile.
 * @param roles           the roles in the order of {@code UserRole}; always with {@code HANDLER}.
 * @param created         when the profile was created.
 * @param modified        when the profile was last modified.
 * @param deleted         whether the profile is deactivated.
 * @param deletedAt       when the profile was deactivated; only present for deactivated profiles.
 * @param email           the email address; only present for the owner and {@code ADMIN}.
 * @param discordId       the Discord ID; only present for the owner and {@code ADMIN}.
 * @param issuer          the OpenID Connect issuer; only present for {@code ADMIN}.
 * @param subject         the OpenID Connect subject; only present for {@code ADMIN}.
 * @param blacklist       the blocked profiles, ordered by name; only present for the owner, {@code JUDGE}, and
 *                        {@code ADMIN}.
 * @param commanderFactions the slugs of the factions for which a commander runs missions and notes to operatives,
 *                        sorted; empty for a profile without the role {@code COMMANDER}.
 * @param timeZone        the IANA id of the time zone in which the web UI shows times to the user (ADR-044); only
 *                        present for the owner, {@code JUDGE}, and {@code ADMIN}. The timestamps of the REST API are
 *                        always UTC.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserProfileDetailDto(
        UUID id,
        String name,
        String userName,
        boolean publiclyVisible,
        List<String> roles,
        OffsetDateTime created,
        OffsetDateTime modified,
        boolean deleted,
        OffsetDateTime deletedAt,
        String email,
        String discordId,
        String issuer,
        String subject,
        List<BlacklistedProfileDto> blacklist,
        List<String> commanderFactions,
        String timeZone
) {
}
