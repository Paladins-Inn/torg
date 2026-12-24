/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import java.util.Objects;
import java.util.UUID;

/**
 * A user profile lost the role {@code JUDGE} (ADR-056, ADR-060): by resignation, by a change of an admin or an orga,
 * by a reload of the roles, or by the synchronisation with the identity provider. The arbitrations of the judge lose
 * the judge and get a new one by the automatic assignment.
 *
 * @param judge the id of the user profile of the former judge.
 * @author klenkes74
 * @since 2.2.0
 */
public record JudgeRoleLost(UUID judge) implements DcisEvent {
    /**
     * @param judge the id of the user profile of the former judge.
     */
    public JudgeRoleLost {
        Objects.requireNonNull(judge, "judge");
    }
}
