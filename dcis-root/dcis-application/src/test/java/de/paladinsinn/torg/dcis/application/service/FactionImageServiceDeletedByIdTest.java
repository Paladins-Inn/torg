/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.out.FactionImageStorePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.RemoteImagePort;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.FactionImagePolicy;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A deleted faction that the store finds by its id is not found for an image change (ADR-043).
 */
class FactionImageServiceDeletedByIdTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
    private static final UUID FACTION = UUID.fromString("5e000000-0000-4000-8000-0000000000e1");

    @Test
    void aDeletedFactionFoundByIdIsNotFound() {
        FactionPersistencePort persistence = mock(FactionPersistencePort.class);
        Faction deleted = Faction.builder().id(FACTION).slug("invented-order").name("SYN order").cosm("core-earth")
                .cosmId(Faction.DEFAULT_COSM_ID).created(OffsetDateTime.now(CLOCK).minusDays(1))
                .modified(OffsetDateTime.now(CLOCK).minusDays(1)).build().delete(CLOCK);
        when(persistence.findById(FACTION)).thenReturn(Optional.of(deleted));
        FactionImageService service = new FactionImageService(persistence, mock(FactionImageStorePort.class),
                mock(RemoteImagePort.class), mock(ImageReferencePort.class), new ImagePolicy(1024),
                new FactionImagePolicy(), new HistoryService(mock(HistoryPersistencePort.class),
                (key, arguments) -> key, CLOCK), CLOCK);
        List<FactionImageChange> changes = List.of(FactionImageChange.remove(FactionImageKind.LOGO));

        assertThatThrownBy(() -> service.changeImages(FACTION, changes, null, ServiceFixtures.ORGA))
                .isInstanceOf(FactionNotFoundException.class);
    }
}
