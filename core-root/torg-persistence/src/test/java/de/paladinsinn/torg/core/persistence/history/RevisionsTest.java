/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The parts of the revisions that need no database (ADR-066): a failing change log, and the actor of a revision. */
@ExtendWith(OutputCaptureExtension.class)
class RevisionsTest {
    private static final UUID ACTOR = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private final EntityManager entityManager = mock(EntityManager.class);

    @AfterEach
    void endTransaction() {
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    @Test
    void aFailingChangeLogNeverPreventsTheAction(final CapturedOutput output) {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        when(entityManager.getDelegate()).thenThrow(new IllegalStateException("SYN secret"));

        assertThat(new Revisions(entityManager).current().get()).isNull();

        assertThat(output).contains("No revision of the change log for the history."
                + " error=java.lang.IllegalStateException").doesNotContain("SYN secret");
    }

    @Test
    void withoutATransactionTheChangeLogIsNotAsked() {
        assertThat(new Revisions(entityManager).current().get()).isNull();
    }

    @Test
    void aRevisionNamesTheActorOnlyIfThereIsOne() {
        assertThat(actorWith(Map.of())).as("an application without torg-security").isNull();
        assertThat(actorWith(Map.of("actor", (ActingProfile) Optional::empty))).as("a job").isNull();
        assertThat(actorWith(Map.of("actor", (ActingProfile) () -> Optional.of(ACTOR)))).isEqualTo(ACTOR);
    }

    private static UUID actorWith(final Map<String, Object> beans) {
        TorgRevision revision = new TorgRevision();
        new RevisionActorListener(new StaticListableBeanFactory(beans).getBeanProvider(ActingProfile.class))
                .nameActor(revision);
        return revision.getActorProfileId();
    }

    @Test
    void theCollaboratorsAreRequired() {
        assertThatNullPointerException().isThrownBy(() -> new Revisions(null));
        assertThatNullPointerException().isThrownBy(() -> new ChangeLog(null));
        assertThatNullPointerException().isThrownBy(() -> new RevisionActorListener(null));
        assertThatNullPointerException().isThrownBy(() -> HistoryWriter.builder().revisions(null));
    }

    @Test
    void theIdentityOfARevisionIsItsNumber() {
        TorgRevision revision = new TorgRevision();
        revision.setId(7L);
        revision.setActorProfileId(ACTOR);
        TorgRevision same = new TorgRevision();
        same.setId(7L);

        assertThat(revision).isEqualTo(same).hasSameHashCodeAs(same);
        assertThat(revision.toString()).contains("id=7").doesNotContain(ACTOR.toString());
    }
}
