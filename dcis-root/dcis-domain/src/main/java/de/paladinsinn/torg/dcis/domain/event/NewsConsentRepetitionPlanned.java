/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import java.util.UUID;

/**
 * An admin let the DCIS send the events of all consents to the naming of operatives again (ADR-041). The event stays
 * inside the DCIS; no consent changes, so it carries no history.
 *
 * @param operatives the number of operatives with a consent.
 * @param actor      the user profile of the admin; {@code null} if the caller has none.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsentRepetitionPlanned(int operatives, UUID actor) implements DcisEvent {
}
