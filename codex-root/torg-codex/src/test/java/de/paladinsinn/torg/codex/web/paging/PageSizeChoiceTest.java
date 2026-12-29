/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.paging;

import de.paladinsinn.torg.core.application.paging.PageSize;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The page size that a reader of the Torg Codex chose: request, session, or the size of the list (ADR-054). */
class PageSizeChoiceTest {
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @Test
    void aChoiceInTheRequestIsStoredInTheSessionAndRepeatedInPageLinks() {
        request.setParameter("size", " ALL ");

        PageSizeChoice choice = PageSizeChoice.of(request, PageSize.LIST);

        assertThat(choice.size().value()).isEqualTo("all");
        assertThat(choice.explicit()).isTrue();
        assertThat(choice.linkParameter()).isEqualTo("&size=all");
        assertThat(request.getSession(false).getAttribute(PageSize.SESSION_ATTRIBUTE)).isEqualTo("all");
    }

    @Test
    void theSessionAppliesWithoutAParameterAndIsNotRepeated() {
        var session = new MockHttpSession();
        session.setAttribute(PageSize.SESSION_ATTRIBUTE, "50");
        request.setSession(session);

        PageSizeChoice choice = PageSizeChoice.of(request, PageSize.LIST);

        assertThat(choice.size().value()).isEqualTo("50");
        assertThat(choice.explicit()).isFalse();
        assertThat(choice.linkParameter()).isEmpty();
    }

    @Test
    void anInvalidParameterKeepsTheStoredChoiceAndCreatesNoSession() {
        request.setParameter("size", "17");

        assertThat(PageSizeChoice.of(request, PageSize.HISTORY).size()).isEqualTo(PageSize.HISTORY);
        assertThat(request.getSession(false)).isNull();

        var session = new MockHttpSession();
        session.setAttribute(PageSize.SESSION_ATTRIBUTE, "75");
        request.setSession(session);
        assertThat(PageSizeChoice.of(request, PageSize.HISTORY).size().value()).isEqualTo("75");
    }

    @Test
    void aStoredValueOfAnotherTypeOrAnUnknownValueFallsBack() {
        var session = new MockHttpSession();
        request.setSession(session);

        session.setAttribute(PageSize.SESSION_ATTRIBUTE, 50);
        assertThat(PageSizeChoice.of(request, PageSize.LIST).size()).isEqualTo(PageSize.LIST);
        session.setAttribute(PageSize.SESSION_ATTRIBUTE, "500");
        assertThat(PageSizeChoice.of(request, PageSize.LIST).size()).isEqualTo(PageSize.LIST);
    }

    @Test
    void theOptionsAreTheSharedSizesWithTheLabelAllForTheLastOne() {
        assertThat(PageSizeChoice.options()).containsExactly(
                Map.entry("10", "10"), Map.entry("25", "25"), Map.entry("50", "50"), Map.entry("75", "75"),
                Map.entry("100", "100"), Map.entry("150", "150"), Map.entry("all", "All"));
    }
}
