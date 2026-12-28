/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * The faction switch of the sidebar: it stores the faction and leads back to the page, or to the list of the type when
 * the page shows one object of the old faction.
 */
class OperativePagesFactionSwitchTest {
    private static final String ID = "00000000-0000-4000-8000-0000000000bb";

    private final FactionSelection selection = mock(FactionSelection.class);
    private final OperativePagesController controller = new OperativePagesController(mock(OperativeQuery.class),
            mock(OperativeCommand.class), mock(ImageFields.class), mock(OperativeCallerFactory.class), selection,
            mock(DcisViewMapper.class), mock(NewsConsentViewMapper.class), mock(MessageLocalizer.class));

    @Test
    void theSwitchOnAnObjectPageLeadsToTheListOfItsType() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThat(controller.selectFaction("other", "/missions/" + ID + "/edit", request))
                .isEqualTo("redirect:/missions");
        verify(selection).select(request, "other");
    }

    @Test
    void theSwitchOnAListOrAGlobalPageStaysOnThePageAndAForeignTargetLeadsToTheOperatives() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThat(controller.selectFaction("other", "/briefings/calendar", request))
                .isEqualTo("redirect:/briefings/calendar");
        assertThat(controller.selectFaction("other", "/user-profile/" + ID, request))
                .isEqualTo("redirect:/user-profile/" + ID);
        assertThat(controller.selectFaction("other", "https://example.org/operative/" + ID, request))
                .isEqualTo("redirect:/operative");
    }

    @Test
    void theContextPathIsKeptOutOfTheMapping() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/dcis");

        assertThat(controller.selectFaction("other", "/dcis/reports/" + ID + "/team", request))
                .isEqualTo("redirect:/reports");
    }

    @Test
    void aCrossSiteSwitchIsRejectedAndChangesNothing() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Sec-Fetch-Site", "cross-site");

        assertThatThrownBy(() -> controller.selectFaction("other", "/operative", request))
                .isInstanceOf(RejectedFormException.class);
        verify(selection, never()).select(request, "other");
    }
}
