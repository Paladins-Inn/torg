/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import java.util.Objects;
import java.util.UUID;

/**
 * An admin held the deletion of an evidence of a consent, or lifted the hold (ADR-041). The event stays inside the DCIS
 * and holds no data of the evidence.
 *
 * @param evidence the id of the evidence.
 * @param held     whether the deletion is held now.
 * @param actor    the user profile of the admin; {@code null} if the caller has none.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsentHoldChanged(UUID evidence, boolean held, UUID actor) implements DcisEvent {
    /**
     * Validates the event.
     *
     * @param evidence the id of the evidence.
     * @param held     whether the deletion is held now.
     * @param actor    the user profile of the admin.
     */
    public NewsConsentHoldChanged {
        Objects.requireNonNull(evidence, "evidence");
    }
}
