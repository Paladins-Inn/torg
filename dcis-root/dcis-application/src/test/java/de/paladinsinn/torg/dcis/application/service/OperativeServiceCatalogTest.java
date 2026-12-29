/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.OperativeProfilePolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A withdrawn faction and a deleted cosm (ADR-043): nobody chooses them, but an operative that has them keeps them. */
class OperativeServiceCatalogTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T08:00:00Z"), ZoneOffset.UTC);
    private static final UUID OWNER_ID = new UUID(1, 1);
    private static final OperativeCaller OWNER = new OperativeCaller("syn-owner", Set.of("HANDLER"), OWNER_ID);
    private static final CatalogReferencePort CATALOG = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of("syn-alpha", "syn-withdrawn");
        }

        @Override
        public List<String> withdrawnFactions() {
            return List.of("syn-withdrawn");
        }

        @Override
        public List<String> cosms() {
            return List.of(Operative.CORE_EARTH);
        }
    };

    private final OperativePersistencePort persistence = mock(OperativePersistencePort.class);
    private final OperativeService service = new OperativeService(persistence, CATALOG, mock(TitleImages.class),
            new OperativeNamingPolicy(), new OperativeProfilePolicy(),
            new HistoryService(mock(HistoryPersistencePort.class), (key, arguments) -> key, CLOCK), event -> { }, CLOCK);

    @BeforeEach
    void setUp() {
        when(persistence.save(any(Operative.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static Operative operative(final String faction, final String cosm) {
        return Operative.newFor(faction, OWNER_ID, CLOCK).toBuilder().name("Syn Runner").cosm(cosm).build();
    }

    @Test
    void aNewOperativeCannotJoinAWithdrawnFactionButItsOperativesStay() {
        Operative operative = operative("syn-withdrawn", Operative.CORE_EARTH);

        assertThatThrownBy(() -> service.save("syn-withdrawn", operative, null, OWNER))
                .isInstanceOf(UnknownFactionException.class);

        when(persistence.findById(operative.getId())).thenReturn(Optional.of(operative));
        assertThat(service.save("syn-withdrawn", operative.toBuilder().name("Syn Renamed").build(), null, OWNER).getName())
                .isEqualTo("Syn Renamed");
    }

    @Test
    void anOperativeKeepsADeletedCosmButNobodyChoosesIt() {
        Operative operative = operative("syn-alpha", "syn-deleted");

        assertThatThrownBy(() -> service.save("syn-alpha", operative, null, OWNER))
                .isInstanceOf(InvalidOperativeException.class);

        when(persistence.findById(operative.getId())).thenReturn(Optional.of(operative));
        assertThat(service.save("syn-alpha", operative, null, OWNER).getCosm()).isEqualTo("syn-deleted");
        assertThatThrownBy(() -> service.save("syn-alpha", operative.toBuilder().cosm("syn-other").build(), null, OWNER))
                .isInstanceOf(InvalidOperativeException.class);
    }
}
