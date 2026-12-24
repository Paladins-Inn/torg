/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.domain.event.JudgeRoleLost;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * The rights on arbitrations and the types of the arbitration ports (ADR-060).
 */
class ArbitrationPortsTest {
    private static final UUID PARTY = UUID.fromString("00000000-0000-4000-8000-000000000d01");
    private static final UUID JUDGE = UUID.fromString("00000000-0000-4000-8000-000000000d02");
    private static final UUID STARTER = UUID.fromString("00000000-0000-4000-8000-000000000d03");
    private static final UUID OTHER = UUID.fromString("00000000-0000-4000-8000-000000000d04");

    private static final Arbitration ARBITRATION = Arbitration.builder().id(UUID.randomUUID()).judge(JUDGE)
            .startedBy(STARTER).party(ArbitrationParty.of(PARTY, ArbitrationPartyRole.CLAIMANT)).build();

    private static OperativeCaller caller(final UUID profile, final String... roles) {
        return new OperativeCaller("syn-" + profile, Set.of(roles), profile);
    }

    @Test
    void managersPartiesAndTheStarterRead() {
        assertThat(ArbitrationVisibility.canRead(ARBITRATION, caller(OTHER, "JUDGE"))).isTrue();
        assertThat(ArbitrationVisibility.canRead(ARBITRATION, caller(OTHER, "ADMIN"))).isTrue();
        assertThat(ArbitrationVisibility.canRead(ARBITRATION, caller(PARTY, "HANDLER"))).isTrue();
        assertThat(ArbitrationVisibility.canRead(ARBITRATION, caller(STARTER, "ORGA"))).isTrue();
        assertThat(ArbitrationVisibility.canRead(ARBITRATION, caller(OTHER, "ORGA"))).isFalse();
        assertThat(ArbitrationVisibility.canRead(ARBITRATION, OperativeCaller.anonymous())).isFalse();
    }

    @Test
    void thePrecedingJudgeAndAdminsEdit() {
        assertThat(ArbitrationVisibility.canEdit(ARBITRATION, caller(JUDGE, "JUDGE"))).isTrue();
        assertThat(ArbitrationVisibility.canEdit(ARBITRATION, caller(OTHER, "ADMIN"))).isTrue();
        assertThat(ArbitrationVisibility.canEdit(ARBITRATION, caller(OTHER, "JUDGE"))).isFalse();
        assertThat(ArbitrationVisibility.canEdit(ARBITRATION, caller(JUDGE, "HANDLER"))).isFalse();
        assertThat(ArbitrationVisibility.canEdit(ARBITRATION, OperativeCaller.anonymous())).isFalse();
    }

    @Test
    void onlyAdminsDeleteAndAssignAndJudgesAndAdminsManageTheBlocklist() {
        assertThat(ArbitrationVisibility.canDeleteOrAssign(caller(OTHER, "ADMIN"))).isTrue();
        assertThat(ArbitrationVisibility.canDeleteOrAssign(caller(JUDGE, "JUDGE"))).isFalse();
        assertThat(ArbitrationVisibility.canDeleteOrAssign(OperativeCaller.anonymous())).isFalse();
        assertThat(ArbitrationVisibility.canManageBlocklist(caller(OTHER, "JUDGE"))).isTrue();
        assertThat(ArbitrationVisibility.canManageBlocklist(caller(OTHER, "ORGA"))).isFalse();
        assertThat(ArbitrationVisibility.readsAll(new OperativeCaller("", Set.of("ADMIN")))).isFalse();
        assertThat(ArbitrationVisibility.isAdmin(new OperativeCaller("", Set.of("ADMIN")))).isFalse();
    }

    @Test
    void theExceptionsNameTheirObjectAndTheFilterDefaultsToActive() {
        UUID id = UUID.randomUUID();
        assertThat(new ArbitrationNotFoundException(id)).hasMessageContaining(id.toString());
        assertThat(new ArbitrationJudgeConflictException(id)).hasMessageContaining(id.toString());
        assertThat(new ArbitrationSubjectNotFoundException(ArbitrationSubjectType.REPORT, id))
                .hasMessageContaining("REPORT").hasMessageContaining(id.toString());
        InvalidArbitrationException invalid = new InvalidArbitrationException(
                List.of(Violation.of("name", Violation.REQUIRED)));
        assertThat(invalid.violationCodes()).containsExactly(Violation.of("name", Violation.REQUIRED));
        assertThat(ArbitrationFilter.active()).isEqualTo(new ArbitrationFilter(false, false));
    }

    @Test
    void theArbitrationOwnsItsHistoryWithoutController() {
        HistoryOwner owner = HistoryOwner.of(ARBITRATION);

        assertThat(owner.type()).isEqualTo(HistoryOwnerType.ARBITRATION);
        assertThat(owner.id()).isEqualTo(ARBITRATION.getId());
        assertThat(owner.controller()).isNull();
        assertThat(HistoryAction.JUDGE_ASSIGNED.key()).isEqualTo("history.default.judge_assigned");
    }

    @Test
    void theEmptyEventPortPublishesNothing() {
        assertThatCode(() -> DcisEventPort.NONE.publish(new JudgeRoleLost(JUDGE))).doesNotThrowAnyException();
    }
}
