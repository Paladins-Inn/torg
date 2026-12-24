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
 * One party of an arbitration: a user profile and its role in the arbitration (ADR-060). An arbitration holds every
 * user profile at most once, so two parties are equal when they name the same profile.
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "profile")
@ToString(of = {"profile", "role"})
public class ArbitrationParty {
    /** The id of the user profile of the party. */
    private final UUID profile;
    /**
     * The name of the user profile, for display only; filled when the arbitration is read and never stored with the
     * arbitration. {@code null} if the name is unknown.
     */
    private final String name;
    /** The role of the party in the arbitration. */
    private final ArbitrationPartyRole role;

    /**
     * @param profile the id of the user profile.
     * @param role    the role in the arbitration.
     * @return the party without a display name.
     */
    public static ArbitrationParty of(final UUID profile, final ArbitrationPartyRole role) {
        return new ArbitrationParty(profile, null, role);
    }

    /**
     * @return this party without the display name, as it is stored.
     */
    public ArbitrationParty withoutName() {
        return toBuilder().name(null).build();
    }
}
