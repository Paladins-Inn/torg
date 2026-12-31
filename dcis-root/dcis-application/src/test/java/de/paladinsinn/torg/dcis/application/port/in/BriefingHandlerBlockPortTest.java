/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Briefing;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The rights and the read model of the handler blocks of a briefing (ADR-056).
 */
class BriefingHandlerBlockPortTest {
    private static final UUID COMMANDER = UUID.fromString("00000000-0000-4000-8000-000000000001");

    @Test
    void theCommanderAJudgeAndAnAdminManageTheHandlerBlocks() {
        Briefing briefing = Briefing.builder().id(UUID.randomUUID()).commander(COMMANDER).build();

        assertThat(BriefingVisibility.canBlockHandlers(briefing,
                new OperativeCaller("commander", Set.of("COMMANDER"), COMMANDER))).isTrue();
        assertThat(BriefingVisibility.canBlockHandlers(briefing,
                new OperativeCaller("judge", Set.of("JUDGE"), UUID.randomUUID()))).isTrue();
        assertThat(BriefingVisibility.canBlockHandlers(briefing,
                new OperativeCaller("admin", Set.of("ADMIN"), UUID.randomUUID()))).isTrue();
        assertThat(BriefingVisibility.canBlockHandlers(briefing,
                new OperativeCaller("orga", Set.of("ORGA"), UUID.randomUUID()))).isFalse();
        assertThat(BriefingVisibility.canBlockHandlers(briefing,
                new OperativeCaller("commander-b", Set.of("COMMANDER"), UUID.randomUUID()))).isFalse();
    }

    @Test
    void anEntryNeedsTheHandlerAndCopiesTheOperatives() {
        List<String> operatives = new ArrayList<>(List.of("SYN Operative"));
        HandlerEntry entry = new HandlerEntry(COMMANDER, null, operatives);
        operatives.add("SYN Other");

        assertThat(entry.operatives()).containsExactly("SYN Operative");
        assertThatNullPointerException().isThrownBy(() -> new HandlerEntry(null, "SYN", List.of()));
    }
}
