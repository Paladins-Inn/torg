/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.profile;

import de.paladinsinn.torg.cen.web.CenFrame;
import de.paladinsinn.torg.cen.web.CenFrames;
import de.paladinsinn.torg.core.security.web.UserProfilePage;
import de.paladinsinn.torg.core.security.web.UserProfileTexts;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ErrorView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The frame of the profile pages (ADR-064, ADR-065): the links of the language bar always lead to a page that takes a
 * GET request.
 */
class ProfileLayoutTest {
    private static final UserProfilePage PAGE = new UserProfilePage("SYN Title", UserProfilePage.Kind.ERROR,
            new ErrorView("t", "m", null), UserProfileTexts.forLocale(Locale.GERMAN));

    private final CenFrames frames = mock(CenFrames.class);
    private final CenFrame frame = mock(CenFrame.class);

    @AfterEach
    void removeRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    private MockHttpServletRequest request(final String method, final String path, final boolean context) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/cen" + path);
        request.setContextPath("/cen");
        if (context) {
            StaticWebApplicationContext application = new StaticWebApplicationContext();
            application.registerBean(CenFrames.class, () -> frames);
            request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, application);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return request;
    }

    @Test
    void aPageHasTheFrameOfItsAddressAndFaction() {
        MockHttpServletRequest request = request("GET", "/user-profile/1", true);
        request.setParameter("faction", "syn-faction");
        when(frames.knownOrNull("syn-faction")).thenReturn("syn-faction");
        when(frames.frame(request, Locale.GERMAN, "SYN Title", "syn-faction", false)).thenReturn(frame);

        assertThat(ProfileLayout.frame(PAGE)).isSameAs(frame);
    }

    @ParameterizedTest
    @CsvSource({
        "/user-profile/1/edit, /user-profile/1/edit",
        "/user-profile/1/roles, /user-profile/1",
        "/user-profile/1/roles/reload, /user-profile/1",
        "/user-profile/1, /user-profile/1"
    })
    void aRefusedFormLeadsToThePageOfTheForm(final String action, final String page) {
        MockHttpServletRequest request = request("POST", action, true);
        when(frames.frame(request, Locale.GERMAN, "SYN Title", null, page, Map.of())).thenReturn(frame);

        assertThat(ProfileLayout.frame(PAGE)).isSameAs(frame);
    }

    @Test
    void theLayoutNeedsARequestOfTheApplication() {
        assertThatThrownBy(() -> ProfileLayout.frame(PAGE)).isInstanceOf(IllegalStateException.class);
        request("GET", "/user-profile", false);
        assertThatThrownBy(() -> ProfileLayout.frame(PAGE)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void onlyASignedInUserGetsTheCsrfTokenOfTheHtmxRequests() {
        CsrfToken token = new DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "syn");
        MockHttpServletRequest request = request("GET", "/user-profile/1", false);
        request.setAttribute(CsrfToken.class.getName(), token);

        assertThat(ProfileLayout.csrf()).as("a token would give a reader a session").isNull();
        request.setUserPrincipal(() -> "syn-user");
        assertThat(ProfileLayout.csrf()).isSameAs(token);
        RequestContextHolder.resetRequestAttributes();
        assertThatThrownBy(ProfileLayout::csrf).isInstanceOf(IllegalStateException.class);
    }
}
