/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.UUID;

/**
 * An operative in a list. Money and faction are never part of the API.
 *
 * @param id          the id.
 * @param name        the name.
 * @param cosm        the cosm.
 * @param occupation  the occupation, if set.
 * @param clearance   the clearance.
 * @param xp          the XP.
 * @param portraitUrl the portrait URL, if set.
 * @param retired     whether the operative has been retired.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OperativeSummaryDto(
        UUID id,
        String name,
        CosmDto cosm,
        String occupation,
        ClearanceDto clearance,
        long xp,
        String portraitUrl,
        boolean retired
) {
}
