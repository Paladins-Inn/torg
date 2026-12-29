/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import java.util.UUID;

/**
 * An admin let the DCIS send the present state of the campaign and of all data objects with a Core Earth Date again
 * (ADR-062). The event stays inside the DCIS; nothing changes, so it carries no history.
 *
 * @param objects the number of the objects, with the campaign.
 * @param actor   the user profile of the admin; {@code null} if the caller has none.
 * @author klenkes74
 * @since 4.4.0
 */
public record CampaignObjectsRepeated(int objects, UUID actor) implements DcisEvent {
}
