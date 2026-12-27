/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The rules of the owner (who sees it, who assigns a new one) and of the manual history entries of a frozen operative
 * (ADR-041).
 */
class OperativeVisibilityOwnerTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T08:00:00Z"), ZoneOffset.UTC);
    private static final UUID OWNER_ID = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
    private static final OperativeCaller OWNER = new OperativeCaller("syn-owner", Set.of("HANDLER"), OWNER_ID);
    private static final OperativeCaller OTHER = new OperativeCaller("syn-other", Set.of("HANDLER"),
            UUID.fromString("00000000-0000-4000-8000-0000000000b2"));
    private static final OperativeCaller ORGA = new OperativeCaller("syn-orga", Set.of("ORGA"));
    private static final OperativeCaller JUDGE = new OperativeCaller("syn-judge", Set.of("JUDGE"));
    private static final OperativeCaller ADMIN = new OperativeCaller("syn-admin", Set.of("ADMIN"));
    private static final OperativeCaller COMMANDER = new OperativeCaller("syn-commander", Set.of("COMMANDER"));
    private static final Operative OPERATIVE = Operative.newFor(OWNER_ID, CLOCK);

    @Test
    void theOwnerOrgaJudgesAndAdminsSeeTheOwner() {
        for (OperativeCaller caller : new OperativeCaller[] {OWNER, ORGA, JUDGE, ADMIN}) {
            assertThat(OperativeVisibility.canSeeOwner(OPERATIVE, caller)).as(caller.logId()).isTrue();
        }
        for (OperativeCaller caller : new OperativeCaller[] {OTHER, COMMANDER, OperativeCaller.anonymous()}) {
            assertThat(OperativeVisibility.canSeeOwner(OPERATIVE, caller)).as(caller.logId()).isFalse();
        }
        // A judge may see the owner without being allowed to edit the operative.
        assertThat(OperativeVisibility.canEdit(OPERATIVE, JUDGE)).isFalse();
    }

    @Test
    void orgaJudgesAndAdminsAssignEveryOperativeAndNoPlayerDoes() {
        for (Operative operative : new Operative[] {OPERATIVE, OPERATIVE.retire(CLOCK), OPERATIVE.pseudonymize(CLOCK),
                OPERATIVE.releaseToOrganisation(CLOCK), OPERATIVE.releaseToOrganisation(CLOCK).reactivate(CLOCK)}) {
            for (OperativeCaller caller : new OperativeCaller[] {ORGA, JUDGE, ADMIN}) {
                assertThat(OperativeVisibility.canAssignOwner(operative, caller)).as(caller.name()).isTrue();
            }
            for (OperativeCaller caller : new OperativeCaller[] {OWNER, OTHER, COMMANDER,
                    OperativeCaller.anonymous()}) {
                assertThat(OperativeVisibility.canAssignOwner(operative, caller)).as(caller.name()).isFalse();
            }
        }
    }

    @Test
    void aFrozenOperativeTakesManualEntriesOfAdminsJudgesAndOrgaOnly() {
        Operative frozen = OPERATIVE.pseudonymize(CLOCK);

        for (OperativeCaller caller : new OperativeCaller[] {ORGA, JUDGE, ADMIN}) {
            assertThat(OperativeVisibility.canAddHistory(frozen, caller)).as(caller.logId()).isTrue();
        }
        for (OperativeCaller caller : new OperativeCaller[] {OWNER, OTHER, COMMANDER}) {
            assertThat(OperativeVisibility.canAddHistory(frozen, caller)).as(caller.logId()).isFalse();
        }
        // Every other state leaves the decision to the history (ADR-053).
        for (OperativeCaller caller : new OperativeCaller[] {OWNER, OTHER, COMMANDER, ORGA}) {
            assertThat(OperativeVisibility.canAddHistory(OPERATIVE, caller)).isTrue();
            assertThat(OperativeVisibility.canAddHistory(frozen.reactivate(CLOCK), caller)).isTrue();
            assertThat(OperativeVisibility.canAddHistory(OPERATIVE.retire(CLOCK), caller)).isTrue();
        }
    }
}
