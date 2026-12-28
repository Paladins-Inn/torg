/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A single operative. {@code owner} and {@code ownerName} are only present for the owner, ORGA, JUDGE, and ADMIN,
 * {@code notes} only for privileged users. Money and faction are never part of the API.
 *
 * @param id          the id.
 * @param name        the name.
 * @param cosm        the cosm.
 * @param occupation  the occupation, if set.
 * @param clearance   the clearance.
 * @param xp          the XP.
 * @param portraitUrl the portrait URL, if set.
 * @param retired     whether the operative has been retired.
 * @param description the public description, if set.
 * @param hired       when the operative was created.
 * @param modified    when the operative was last modified.
 * @param retiredAt   when the operative was retired, if so.
 * @param owner       the id of the user profile owning the operative; only for the owner, ORGA, JUDGE, and ADMIN, and
 *                    absent for an operative of the organisation.
 * @param ownerName   the name of the user profile owning the operative; only for the owner, ORGA, JUDGE, and ADMIN.
 * @param notes       the internal notes; only for privileged users.
 * @param newsConsent whether the handler consents to the naming in Core Earth News (ADR-041); only for the owner, ORGA,
 *                    JUDGE, and ADMIN.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OperativeDetailDto(
        UUID id,
        String name,
        CosmDto cosm,
        String occupation,
        ClearanceDto clearance,
        long xp,
        String portraitUrl,
        boolean retired,
        String description,
        OffsetDateTime hired,
        OffsetDateTime modified,
        OffsetDateTime retiredAt,
        UUID owner,
        String ownerName,
        String notes,
        Boolean newsConsent
) {
}
