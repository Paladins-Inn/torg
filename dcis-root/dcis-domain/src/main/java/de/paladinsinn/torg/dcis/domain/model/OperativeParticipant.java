/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.util.UUID;

/**
 * The registration of an operative for a briefing: the operative and the status of its participation. A briefing
 * holds at most one registration per operative, so two registrations are equal when they name the same operative.
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "operative")
@ToString
public final class OperativeParticipant {
    /** The id of the operative. */
    private final UUID operative;
    /** The status of the participation. */
    @Builder.Default
    private final ParticipationStatus status = ParticipationStatus.TENTATIVE;

    /**
     * @param operative the id of the operative.
     * @return a new, tentative registration of the operative.
     */
    public static OperativeParticipant tentative(final UUID operative) {
        return OperativeParticipant.builder().operative(operative).build();
    }

    /**
     * @param status the new status.
     * @return a copy of this registration with the status.
     */
    public OperativeParticipant withStatus(final ParticipationStatus status) {
        return toBuilder().status(status).build();
    }
}
