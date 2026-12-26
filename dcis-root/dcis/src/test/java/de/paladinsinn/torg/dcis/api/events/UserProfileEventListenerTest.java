/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.core.security.domain.event.RoleChangeCause;
import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.domain.event.DcisEvent;
import de.paladinsinn.torg.dcis.domain.event.JudgeRoleLost;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The events of the shared user profiles of torg-security become {@link JudgeRoleLost} of the DCIS (ADR-060, ADR-064):
 * every path that takes the role {@code judge} (a change, a resignation, a reload, the synchronisation at a login, and
 * the role check of an API key) and the closing of a judge release the arbitrations; other changes publish nothing.
 */
class UserProfileEventListenerTest {
    private static final UUID PROFILE = UUID.fromString("90000000-0000-4000-8000-0000000000e1");
    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");

    private final List<DcisEvent> published = new ArrayList<>();
    private final DcisEventPort events = published::add;
    private final UserProfileEventListener listener = new UserProfileEventListener(events);

    @ParameterizedTest
    @EnumSource(RoleChangeCause.class)
    void everyPathThatTakesTheRoleJudgePublishesJudgeRoleLost(final RoleChangeCause cause) {
        listener.onRolesChanged(new UserProfileRolesChanged(PROFILE, Set.of("handler", "judge"), Set.of("handler"),
                cause, null, NOW));

        assertThat(published).containsExactly(new JudgeRoleLost(PROFILE));
    }

    @Test
    void otherRoleChangesPublishNothing() {
        listener.onRolesChanged(new UserProfileRolesChanged(PROFILE, Set.of("handler"), Set.of("handler", "judge"),
                RoleChangeCause.CHANGED, null, NOW));
        listener.onRolesChanged(new UserProfileRolesChanged(PROFILE, Set.of("orga", "judge"), Set.of("judge"),
                RoleChangeCause.RESIGNED, null, NOW));

        assertThat(published).isEmpty();
    }

    @Test
    void theClosingOfAJudgePublishesJudgeRoleLostAndOfOthersNothing() {
        listener.onClosed(new UserProfileClosed(PROFILE, Set.of("handler"), null, NOW));
        assertThat(published).isEmpty();

        listener.onClosed(new UserProfileClosed(PROFILE, Set.of("handler", "judge"), PROFILE, NOW));
        assertThat(published).containsExactly(new JudgeRoleLost(PROFILE));
    }

    @Test
    void theListenerNeedsThePortAndUsesTheRoleGroupOfTheJudges() {
        assertThatNullPointerException().isThrownBy(() -> new UserProfileEventListener(null));
        assertThat(UserProfileEventListener.JUDGE).isEqualTo("judge");
    }
}
