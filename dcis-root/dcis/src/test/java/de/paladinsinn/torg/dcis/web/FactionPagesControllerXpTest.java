/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A request without balance field is refused like a balance that is no number (ADR-062).
 */
class FactionPagesControllerXpTest {
    @Test
    void aMissingBalanceIsNoNumber() {
        FactionQuery query = mock(FactionQuery.class);
        FactionXpCommand xpCommand = mock(FactionXpCommand.class);
        OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
        Authentication auth = mock(Authentication.class);
        when(callers.from(auth)).thenReturn(OperativeCaller.anonymous());
        when(query.findBySlug("syn-faction")).thenReturn(Optional.of(
                Faction.builder().slug("syn-faction").name("SYN").cosm("core-earth").build()));
        MessageLocalizer t = TestLocalizer.create();
        FactionPagesController controller = new FactionPagesController(query, mock(FactionCommand.class), callers,
                mock(FactionSelection.class), mock(DcisViewMapper.class), mock(FactionViewMapper.class), t,
                mock(FactionImageViewMapper.class), mock(FactionXpQuery.class), xpCommand);
        MockHttpServletResponse response = new MockHttpServletResponse();
        ConcurrentModel model = new ConcurrentModel();

        controller.changeXp("syn-faction", null, null, null, auth, new MockHttpServletRequest(), response, model);

        verify(xpCommand, never()).change(any(), org.mockito.ArgumentMatchers.anyInt(), any(), any(), any());
        assertThat(response.getStatus()).isEqualTo(422);
    }
}
