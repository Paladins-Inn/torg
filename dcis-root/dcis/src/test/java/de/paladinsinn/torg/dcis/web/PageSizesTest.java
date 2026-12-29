/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.paging.PageSizeSelector;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.web.model.PageSizeChoice;
import de.paladinsinn.torg.dcis.web.model.Paging;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The one place that decides the page size of the lists: the request parameter, the session of signed-in readers
 * only, and the default of the list (ADR-054).
 */
class PageSizesTest {
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/dcis/missions");

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
    }

    private void signIn() {
        request.setUserPrincipal(() -> "syn-user");
    }

    @Test
    void aListWithoutAChoiceKeepsItsDefault() {
        assertThat(PageSizes.resolve(request)).isEqualTo(PageSizeChoice.NONE);
        assertThat(PageSizes.pageRequest(request, 1, PageSize.LIST)).isEqualTo(new PageRequest(0, 25));
        assertThat(PageSizes.pageRequest(request, 3, PageSize.HISTORY)).isEqualTo(new PageRequest(2, 10));
        assertThat(PageSizes.pageRequest(request, 0, PageSize.LIST)).isEqualTo(new PageRequest(0, 25));
    }

    @ParameterizedTest
    @ValueSource(strings = {"10", "25", "50", "75", "100", "150"})
    void everySelectableValueIsTheLimitOfThePage(final String value) {
        request.setParameter("size", value);

        assertThat(PageSizes.pageRequest(request, 2, PageSize.LIST)).isEqualTo(new PageRequest(1, Integer.parseInt(value)));
        assertThat(PageSizes.resolve(request)).isEqualTo(new PageSizeChoice(new PageSize(value), true));
    }

    @Test
    void allIsCutAtTheLargestPage() {
        request.setParameter("size", "all");

        assertThat(PageSizes.pageRequest(request, 1, PageSize.LIST)).isEqualTo(new PageRequest(0, PageSize.MAX_LIMIT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "12", "-5", "250", "many", "1000"})
    void anInvalidValueFallsBackToTheDefault(final String value) {
        request.setParameter("size", value);

        assertThat(PageSizes.resolve(request)).isEqualTo(PageSizeChoice.NONE);
        assertThat(PageSizes.pageRequest(request, 1, PageSize.LIST).size()).isEqualTo(25);
    }

    @Test
    void anAnonymousReaderGetsNoSession() {
        request.setParameter("size", "50");

        PageSizeChoice choice = PageSizes.resolve(request);

        assertThat(choice).isEqualTo(new PageSizeChoice(new PageSize("50"), true));
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void anAnonymousReaderDoesNotUseAStoredChoice() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(PageSize.SESSION_ATTRIBUTE, "100");
        request.setSession(session);

        assertThat(PageSizes.resolve(request)).isEqualTo(PageSizeChoice.NONE);
    }

    @Test
    void aSignedInReaderKeepsTheChoiceInTheSession() {
        signIn();
        request.setParameter("size", "75");
        PageSizes.resolve(request);

        MockHttpServletRequest next = new MockHttpServletRequest("GET", "/dcis/briefings");
        next.setSession(request.getSession(false));
        next.setUserPrincipal(() -> "syn-user");

        PageSizeChoice choice = PageSizes.resolve(next);

        assertThat(choice).isEqualTo(new PageSizeChoice(new PageSize("75"), false));
        assertThat(PageSizes.pageRequest(next, 1, PageSize.HISTORY).size()).isEqualTo(75);
    }

    @Test
    void theRequestWinsOverTheSession() {
        signIn();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(PageSize.SESSION_ATTRIBUTE, "100");
        request.setSession(session);
        request.setParameter("size", "10");

        assertThat(PageSizes.resolve(request)).isEqualTo(new PageSizeChoice(new PageSize("10"), true));
        assertThat(session.getAttribute(PageSize.SESSION_ATTRIBUTE)).isEqualTo("10");
    }

    @Test
    void anInvalidRequestValueKeepsTheStoredChoice() {
        signIn();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(PageSize.SESSION_ATTRIBUTE, "100");
        request.setSession(session);
        request.setParameter("size", "7");

        assertThat(PageSizes.resolve(request)).isEqualTo(new PageSizeChoice(new PageSize("100"), false));
        assertThat(session.getAttribute(PageSize.SESSION_ATTRIBUTE)).isEqualTo("100");
    }

    @Test
    void aSignedInReaderWithoutASessionAndWithoutAChoiceGetsNoSession() {
        signIn();

        assertThat(PageSizes.resolve(request)).isEqualTo(PageSizeChoice.NONE);
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void anInvalidStoredValueIsIgnored() {
        signIn();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(PageSize.SESSION_ATTRIBUTE, "7");
        request.setSession(session);

        assertThat(PageSizes.resolve(request)).isEqualTo(PageSizeChoice.NONE);
    }

    @Test
    void theMappersWithoutAResolvedRequestBuildThePlainPaging() {
        Page<String> page = new Page<>(List.of(), 0, 25, 60);

        assertThat(PageSizes.paging(page, number -> "/x?page=" + number).offersSizes()).isFalse();
        assertThat(PageSizes.paging(1, 3, 60, 25, number -> "/x?page=" + number).offersSizes()).isFalse();
        assertThat(PageSizes.carry("/x?page=2")).isEqualTo("/x?page=2");
    }

    @Test
    void theMappersOfAResolvedRequestBuildThePagingWithTheSelector() {
        request.setParameter("size", "50");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        PageSizes.resolve(request);

        Paging paging = PageSizes.paging(new Page<>(List.of(), 0, 50, 120), number -> "/x?q=a&page=" + number);
        Paging counted = PageSizes.paging(1, 3, 120, 50, number -> "/y?page=" + number);

        assertThat(paging.offersSizes()).isTrue();
        assertThat(paging.sizes().size().value()).isEqualTo("50");
        assertThat(paging.nextUrl()).isEqualTo("/x?q=a&page=2&size=50");
        assertThat(counted.sizeAction()).isEqualTo("/y");
        assertThat(PageSizes.carry("/z")).isEqualTo("/z?size=50");
    }

    @Test
    void aHistoryGetsTheSelectorOfTheResolvedRequest() {
        assertThat(PageSizes.selector(new Page<>(List.of(), 0, 10, 40), Map.of())).isNull();

        request.setParameter("size", "10");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        PageSizes.resolve(request);

        PageSizeSelector selector = PageSizes.selector(new Page<>(List.of(), 0, 10, 40), Map.of("type", "note"));

        assertThat(selector.size()).isEqualTo(PageSize.HISTORY);
        assertThat(selector.requested()).isTrue();
        assertThat(selector.total()).isEqualTo(40);
        assertThat(selector.state()).containsEntry("type", "note");
        assertThat(PageSizes.selector(new Page<>(List.of(), 0, 12, 40), Map.of())).isNull();
    }

    @Test
    void aRequestContextWithoutAChoiceBuildsThePlainPaging() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(PageSizes.paging(new Page<>(List.of(), 0, 25, 60), number -> "/x?page=" + number).offersSizes())
                .isFalse();
    }
}
