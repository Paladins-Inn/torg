/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.ConflictException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Guard;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Membership;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.MissingRecordException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.RejectedWriteException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.RelatedConflictException;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.Relations;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort.StaleRevisionException;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifies the value types and failure signals of {@link EditorialCatalogWritePort}. */
class EditorialCatalogWritePortTest {

    private static final long REVISION = 4L;

    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();

    @Test
    void membershipsDeduplicateAdditionsInSubmissionOrder() {
        var add = new ArrayList<>(List.of(second, first, second));
        var remove = new HashSet<>(Set.of(first));
        var membership = new Membership(add, remove);
        add.clear();
        remove.clear();

        assertThat(membership.add()).containsExactly(second, first);
        assertThat(membership.remove()).containsExactly(first);
        assertThatThrownBy(() -> membership.add().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> membership.remove().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void relationsAreImmutableAndNoneIsEmpty() {
        assertThat(Relations.NONE.memberships()).isEmpty();
        assertThat(Relations.NONE.guards()).isEmpty();

        var memberships = new HashMap<>(Map.of("perks", new Membership(List.of(first), Set.of())));
        var guards = new ArrayList<>(List.of(new Guard(CatalogArea.PERK_GROUP, second, REVISION)));
        var relations = new Relations(memberships, guards);
        memberships.clear();
        guards.clear();

        assertThat(relations.memberships()).containsOnlyKeys("perks");
        assertThat(relations.guards()).singleElement().satisfies(guard -> {
            assertThat(guard.area()).isEqualTo(CatalogArea.PERK_GROUP);
            assertThat(guard.id()).isEqualTo(second);
            assertThat(guard.expectedRevision()).isEqualTo(REVISION);
        });
    }

    @Test
    void conflictsNameTheTakenField() {
        var conflict = new ConflictException("slug");

        assertThat(conflict.field()).isEqualTo("slug");
        assertThat(conflict).hasMessage("Editorial uniqueness conflict").hasNoCause();
        assertThat(conflict.getStackTrace()).isEmpty();
    }

    @Test
    void failureSignalsCarryFixedMessagesWithoutStackTraces() {
        List<RuntimeException> signals = List.of(new RelatedConflictException(), new StaleRevisionException(),
                new MissingRecordException(), new RejectedWriteException());

        assertThat(signals).extracting(Throwable::getMessage).containsExactly("Related editorial record changed",
                "Stale editorial revision", "Missing editorial record", "Rejected editorial write");
        assertThat(signals).allSatisfy(signal -> assertThat(signal.getStackTrace()).isEmpty());
    }
}
