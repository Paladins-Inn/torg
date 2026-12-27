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

class OperativeVisibilityTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-12T10:15:30Z"), ZoneOffset.UTC);
    private static final UUID OWNER_PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    private static final Operative OPERATIVE = Operative.builder().owner(OWNER_PROFILE).name("Quin").build();
    private static final OperativeCaller OWNER = new OperativeCaller("tester42", Set.of("PLAYER"), OWNER_PROFILE);
    private static final OperativeCaller OTHER =
            new OperativeCaller("other", Set.of("PLAYER"), UUID.fromString("00000000-0000-4000-8000-0000000000b2"));
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"));

    @Test
    void ownersAndPrivilegedCallersCanEditAndSeeTheOwner() {
        for (OperativeCaller caller : new OperativeCaller[] {OWNER, ORGA}) {
            assertThat(OperativeVisibility.canEdit(OPERATIVE, caller)).isTrue();
            assertThat(OperativeVisibility.canSeeOwner(OPERATIVE, caller)).isTrue();
        }
        for (OperativeCaller caller : new OperativeCaller[] {OTHER, OperativeCaller.anonymous()}) {
            assertThat(OperativeVisibility.canEdit(OPERATIVE, caller)).isFalse();
            assertThat(OperativeVisibility.canSeeOwner(OPERATIVE, caller)).isFalse();
        }
    }

    @Test
    void ownersJudgesAndAdminsDeleteAndReactivateButOrgaDoesNot() {
        OperativeCaller admin = new OperativeCaller("admin", Set.of("ADMIN"));
        OperativeCaller judge = new OperativeCaller("judge", Set.of("JUDGE"));
        Operative ownerless = OPERATIVE.toBuilder().id(UUID.randomUUID()).build().releaseToOrganisation(CLOCK);

        for (OperativeCaller caller : new OperativeCaller[] {OWNER, judge, admin}) {
            assertThat(OperativeVisibility.canDelete(OPERATIVE, caller)).isTrue();
            assertThat(OperativeVisibility.canReactivate(OPERATIVE, caller)).isTrue();
        }
        for (OperativeCaller caller : new OperativeCaller[] {ORGA, OTHER, OperativeCaller.anonymous()}) {
            assertThat(OperativeVisibility.canDelete(OPERATIVE, caller)).isFalse();
            assertThat(OperativeVisibility.canReactivate(OPERATIVE, caller)).isFalse();
        }
        // The owner of a deleted operative keeps the right; nobody owns one of the organisation: only JUDGE and ADMIN.
        assertThat(OperativeVisibility.canReactivate(
                OPERATIVE.toBuilder().id(UUID.randomUUID()).build().pseudonymize(CLOCK), OWNER)).isTrue();
        assertThat(OperativeVisibility.canReactivate(ownerless, judge)).isTrue();
        assertThat(OperativeVisibility.canReactivate(ownerless, OWNER)).isFalse();
        assertThat(OperativeVisibility.canDelete(ownerless, ORGA)).isFalse();
    }

    @Test
    void ownersAndPrivilegedCallersRetireButJudgesDoNot() {
        assertThat(OperativeVisibility.canRetire(OPERATIVE, OWNER)).isTrue();
        assertThat(OperativeVisibility.canRetire(OPERATIVE, ORGA)).isTrue();
        assertThat(OperativeVisibility.canRetire(OPERATIVE, new OperativeCaller("judge", Set.of("JUDGE")))).isFalse();
        assertThat(OperativeVisibility.canRetire(OPERATIVE, OTHER)).isFalse();
    }

    @Test
    void onlyPrivilegedCallersSeeNotesAndEditXp() {
        assertThat(OperativeVisibility.canSeeNotes(OPERATIVE, ORGA)).isTrue();
        assertThat(OperativeVisibility.canEditXpAndNotes(OPERATIVE, ORGA)).isTrue();
        assertThat(OperativeVisibility.canSeeNotes(OPERATIVE, OWNER)).isFalse();
        assertThat(OperativeVisibility.canEditXpAndNotes(OPERATIVE, OWNER)).isFalse();
    }
}
