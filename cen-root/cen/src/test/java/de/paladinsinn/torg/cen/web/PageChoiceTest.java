/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/** The page size of a list: the address, then the session of a signed-in user, then the one of the list (ADR-054). */
class PageChoiceTest {
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    private PageChoice choice() {
        return PageChoice.of(request, PageSize.LIST);
    }

    @Test
    void aReaderHasNoSessionAndTheChoiceStandsInTheAddress() {
        assertThat(choice()).isEqualTo(new PageChoice(PageSize.LIST, false));
        assertThat(choice().parameter()).isNull();
        request.setParameter("size", "50");
        assertThat(choice()).isEqualTo(new PageChoice(new PageSize("50"), true));
        assertThat(choice().parameter()).isEqualTo("50");
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void theSessionOfASignedInUserKeepsTheLastValidChoice() {
        request.setUserPrincipal(() -> "syn-user");
        assertThat(choice()).isEqualTo(new PageChoice(PageSize.LIST, false));
        request.setParameter("size", "all");
        assertThat(choice().size().isAll()).isTrue();
        request.setParameter("size", "51");
        assertThat(choice()).isEqualTo(new PageChoice(new PageSize("all"), false));
        assertThat(request.getSession().getAttribute(PageSize.SESSION_ATTRIBUTE)).isEqualTo("all");
    }

    @Test
    void anUnknownValueOfTheSessionCountsAsNone() {
        request.setUserPrincipal(() -> "syn-user");
        request.getSession().setAttribute(PageSize.SESSION_ATTRIBUTE, "24");
        assertThat(choice().size()).isEqualTo(PageSize.LIST);
    }
}
