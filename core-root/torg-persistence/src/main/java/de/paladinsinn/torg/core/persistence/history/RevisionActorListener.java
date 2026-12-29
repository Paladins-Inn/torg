/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import jakarta.persistence.PrePersist;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;

/**
 * Writes the user profile that acts into a new revision (ADR-066). Hibernate gets the listener from Spring, with its
 * collaborator. Envers stores the revision in the thread of the action, before the commit.
 */
@RequiredArgsConstructor
public class RevisionActorListener {
    @NonNull
    private final ObjectProvider<ActingProfile> actors;

    /**
     * @param revision the new revision.
     */
    @PrePersist
    public void nameActor(final TorgRevision revision) {
        actors.ifAvailable(actor -> actor.current().ifPresent(revision::setActorProfileId));
    }
}
