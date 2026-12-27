/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.domain.event.UserProfileCreated;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRenamed;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Forgets the remembered state of a profile in this replica as soon as a change is committed that locks, closes, or
 * deletes the profile or changes its roles (ADR-064). The next request reads the profile again, or fails closed if it
 * cannot. The other replicas follow with the maximum age.
 */
public class ProfileChangeListener {
    private final List<Consumer<UUID>> memories;

    /**
     * @param memories forget a profile, for example {@link ProfileSessionState#forget(UUID)}.
     */
    public ProfileChangeListener(final List<Consumer<UUID>> memories) {
        this.memories = List.copyOf(memories);
    }

    /**
     * A plain listener that waits for the commit itself: Spring Modulith would store the event of a transactional listener
     * in a table of its own, which the applications do not have.
     *
     * @param event a stored change of a profile; without a transaction, it counts at once.
     */
    @EventListener
    public void onChange(final UserProfileEvent event) {
        // Neither the creation nor a new name changes the state or the roles.
        if (event instanceof UserProfileCreated || event instanceof UserProfileRenamed) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            forget(event.profileId());
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                forget(event.profileId());
            }
        });
    }

    private void forget(final UUID profileId) {
        memories.forEach(memory -> memory.accept(profileId));
    }
}
