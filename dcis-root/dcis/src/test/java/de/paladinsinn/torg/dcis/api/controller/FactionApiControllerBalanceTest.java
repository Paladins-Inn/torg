/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.FactionDetailDto;
import de.paladinsinn.torg.dcis.api.mapper.FactionApiMapperImpl;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A faction without a booking has the XP balance {@code 0} in the representation (ADR-062).
 */
class FactionApiControllerBalanceTest {
    @Test
    void aFactionWithoutBookingHasTheBalanceZero() {
        FactionQuery query = mock(FactionQuery.class);
        FactionXpQuery xp = mock(FactionXpQuery.class);
        Faction faction = Faction.builder().id(UUID.fromString("00000000-0000-4000-8000-00000000f0a1"))
                .slug("syn-faction").name("SYN").cosm("core-earth").build();
        when(query.findBySlug("syn-faction")).thenReturn(Optional.of(faction));
        when(xp.balances()).thenReturn(Map.of(), Map.of("syn-faction", FactionXp.empty(faction.getId(), "syn-faction")
                .toBuilder().balance(7).build()));
        OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
        when(callers.from(null)).thenReturn(OperativeCaller.anonymous());
        FactionApiController controller = new FactionApiController(query, mock(FactionCommand.class),
                new FactionApiMapperImpl(), callers, TestLocalizer.create(), xp);

        FactionDetailDto without = controller.getBySlug("syn-faction", null);
        FactionDetailDto with = controller.getBySlug("syn-faction", null);

        assertThat(without.xp()).isZero();
        assertThat(with.xp()).isEqualTo(7);
    }
}
