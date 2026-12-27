/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.domain.event.RoleChangeCause;
import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileCreated;
import de.paladinsinn.torg.core.security.domain.event.UserProfileDeleted;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import de.paladinsinn.torg.core.security.domain.event.UserProfileLocked;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRenamed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** A replica forgets the state of a profile whose state or roles changed (ADR-064). All data is synthetic. */
class ProfileChangeListenerTest {
    private static final UUID ID = UUID.fromString("0d000000-0000-4000-8000-000000000001");

    private final List<UUID> forgotten = new ArrayList<>();
    private final ProfileChangeListener listener = new ProfileChangeListener(List.of(forgotten::add, forgotten::add));

    private List<UUID> after(final UserProfileEvent event) {
        forgotten.clear();
        listener.onChange(event);
        return List.copyOf(forgotten);
    }

    @Test
    void everyMemoryForgetsAProfileWhoseStateOrRolesChanged() {
        assertThat(after(new UserProfileLocked(ID, null, MovingClock.START))).containsExactly(ID, ID);
        assertThat(after(new UserProfileClosed(ID, Set.of(), null, MovingClock.START))).containsExactly(ID, ID);
        assertThat(after(new UserProfileDeleted(ID, MovingClock.START))).containsExactly(ID, ID);
        assertThat(after(new UserProfileRolesChanged(ID, Set.of("admin"), Set.of(), RoleChangeCause.CHANGED, null,
                MovingClock.START))).containsExactly(ID, ID);
    }

    @Test
    void otherChangesForgetNothing() {
        assertThat(after(new UserProfileCreated(ID, "SYN", MovingClock.START))).isEmpty();
        assertThat(after(new UserProfileRenamed(ID, "SYN", null, MovingClock.START))).isEmpty();
    }

    @Test
    void aMemoryForgetsOnlyAfterTheCommit() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThat(after(new UserProfileLocked(ID, null, MovingClock.START))).as("not committed yet").isEmpty();
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            assertThat(forgotten).containsExactly(ID, ID);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
