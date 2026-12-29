/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.CosmPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Cosm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The DCIS takes over the cosms of the Torg Codex (ADR-003, ADR-043). All data is synthetic. */
class CodexCosmServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T10:00:00Z"), ZoneOffset.UTC);
    private static final UUID ID = new UUID(2, 1);

    private final CosmPersistencePort persistence = mock(CosmPersistencePort.class);
    private final Map<UUID, Cosm> stored = new HashMap<>();
    private final CodexCosmService service = new CodexCosmService(persistence, CLOCK);

    @BeforeEach
    void setUp() {
        when(persistence.findById(any())).thenAnswer(call -> Optional.ofNullable(stored.get(call.<UUID>getArgument(0))));
        when(persistence.findBySlug(anyString())).thenAnswer(call -> stored.values().stream()
                .filter(cosm -> cosm.slug().equals(call.getArgument(0))).findFirst());
        when(persistence.save(any())).thenAnswer(call -> {
            Cosm cosm = call.getArgument(0);
            stored.put(cosm.id(), cosm);
            return cosm;
        });
    }

    private static Cosm cosm(final String slug, final String name, final long revision) {
        return new Cosm(ID, slug, name, null, revision);
    }

    @Test
    void aCosmIsCreatedRenamedDeletedAndRestored() {
        service.takeOver(cosm("syn", "SYN", 1), false);
        assertThat(stored).containsEntry(ID, cosm("syn", "SYN", 1));

        service.takeOver(cosm("other-slug", "SYN II", 2), false);
        assertThat(stored.get(ID)).as("the slug never changes").isEqualTo(cosm("syn", "SYN II", 2));

        service.takeOver(cosm("syn", "SYN II", 3), true);
        assertThat(stored.get(ID).deleted()).isEqualTo(OffsetDateTime.now(CLOCK));
        service.takeOver(cosm("syn", "SYN II", 3), true);
        verify(persistence, times(3)).save(any());

        service.takeOver(cosm("syn", "SYN II", 4), false);
        assertThat(stored.get(ID).isDeleted()).isFalse();
    }

    @Test
    void anOlderRevisionIsIgnoredAndTheInitialStockAcceptsEveryOne() {
        stored.put(ID, new Cosm(ID, "syn", "Stock", null, null));

        service.takeOver(cosm("syn", "SYN", 0), false);
        assertThat(stored.get(ID).name()).isEqualTo("SYN");
        service.takeOver(cosm("syn", "Newer", 5), false);
        service.takeOver(cosm("syn", "Older", 4), false);
        assertThat(stored.get(ID).name()).isEqualTo("Newer");
    }

    @Test
    void aSlugOfAnotherCosmAndInvalidDataAreRefused() {
        stored.put(new UUID(9, 9), new Cosm(new UUID(9, 9), "syn", "Other", null, null));
        service.takeOver(cosm("syn", "SYN", 1), false);
        assertThat(stored).doesNotContainKey(ID);

        service.takeOver(cosm("No Slug", "SYN", 1), false);
        service.takeOver(cosm("syn-two", " ", 1), false);
        service.takeOver(cosm("syn-two", "x".repeat(101), 1), false);
        assertThat(stored).doesNotContainKey(ID);
    }
}
