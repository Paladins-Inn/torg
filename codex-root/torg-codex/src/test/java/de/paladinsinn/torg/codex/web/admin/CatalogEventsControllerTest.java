/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.CatalogRepeatCommand;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The use case refuses a caller without the role, also if the security configuration let the request pass (ADR-025). */
class CatalogEventsControllerTest {
    @Test
    void aRefusedRepetitionShowsTheDeniedPage() {
        CatalogRepeatCommand repeats = mock(CatalogRepeatCommand.class);
        when(repeats.repeatAll()).thenThrow(EditorialCatalogException.denied("No."));
        EditorialChrome chromes = mock(EditorialChrome.class);
        var response = new MockHttpServletResponse();

        String view = new CatalogEventsController(repeats, chromes, new EditorialActionPages(chromes))
                .repeat(new ExtendedModelMap(), new MockHttpServletRequest(), response);

        assertThat(view).isEqualTo("admin/pages/catalogDenied");
        assertThat(response.getStatus()).isEqualTo(403);
    }
}
