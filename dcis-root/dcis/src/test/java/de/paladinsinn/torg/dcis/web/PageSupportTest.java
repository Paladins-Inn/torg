/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.InvalidMissionException;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.View;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The small helpers the page controllers of the missions, briefings, and debriefs share.
 */
class PageSupportTest {
    private final MessageLocalizer t = TestLocalizer.create();

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void blankValuesBecomeNull() {
        assertThat(PageSupport.blankToNull(null)).isNull();
        assertThat(PageSupport.blankToNull("")).isNull();
        assertThat(PageSupport.blankToNull("  ")).isNull();
        assertThat(PageSupport.blankToNull("value")).isEqualTo("value");
    }

    @Test
    void aRedirectAnswersWithSeeOther() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        String view = PageSupport.redirect(request, "/missions/42");

        assertThat(view).isEqualTo("redirect:/missions/42");
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
    }

    @Test
    void thePageNumberStartsAtOneAndIsClamped() {
        assertThat(PageSupport.pageRequest(1, 12)).isEqualTo(new PageRequest(0, 12));
        assertThat(PageSupport.pageRequest(4, 12)).isEqualTo(new PageRequest(3, 12));
        assertThat(PageSupport.pageRequest(0, 12)).isEqualTo(new PageRequest(0, 12));
        assertThat(PageSupport.pageRequest(-3, 5)).isEqualTo(new PageRequest(0, 5));
    }

    @Test
    void violationsAreTranslated() {
        InvalidMissionException invalid = new InvalidMissionException(List.of(
                Violation.of("name", Violation.REQUIRED)));

        assertThat(PageSupport.messages(invalid, t)).containsExactly("Name is required.");
    }

    @Test
    void aReturnPageOfThisApplicationIsKeptWithoutTheContextPath() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/dcis");

        assertThat(PageSupport.localPath(request, "/dcis/missions", "/operative")).isEqualTo("/missions");
        assertThat(PageSupport.localPath(request, "/dcis/missions/", "/operative")).isEqualTo("/missions/");
    }

    @Test
    void aReturnPageThatIsNoPathOfThisApplicationFallsBack() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/dcis");

        assertThat(PageSupport.localPath(request, null, "/operative")).isEqualTo("/operative");
        assertThat(PageSupport.localPath(request, "https://example.org/dcis/missions", "/operative"))
                .isEqualTo("/operative");
        assertThat(PageSupport.localPath(request, "/other/missions", "/operative")).isEqualTo("/operative");
        assertThat(PageSupport.localPath(request, "/dcis//example.org", "/operative")).isEqualTo("/operative");
        assertThat(PageSupport.localPath(request, "/dcis/missions\\evil", "/operative")).isEqualTo("/operative");
        assertThat(PageSupport.localPath(request, "/dcis/missions\r\nSet-Cookie: x=1", "/operative"))
                .isEqualTo("/operative");
        // The control character DELETE is no part of a local path either.
        assertThat(PageSupport.localPath(request, "/dcis/missions\u007f", "/operative")).isEqualTo("/operative");
    }

    @Test
    void withoutContextPathAPathOfTheRootIsKept() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThat(PageSupport.localPath(request, "/missions", "/operative")).isEqualTo("/missions");
        assertThat(PageSupport.localPath(request, "//example.org", "/operative")).isEqualTo("/operative");
    }
}
