/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.security.DriveThruLibrarySynchronizer;
import de.paladinsinn.security.GenerationAwareSecurityContextRepository;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.codex.web.codex.model.AuthPageViewModel;
import de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel;
import de.paladinsinn.torg.codex.web.notification.CsrfViewModel;
import de.paladinsinn.torg.codex.web.notification.SyncIndicator;
import de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel;
import de.paladinsinn.torg.codex.web.notification.ToastViewModel;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests of the login, logout, and library reload paths of {@link CodexAuthController} that the browser tests do
 * not reach: rejected or blank keys with and without the notification support, the logout page of a signed-in
 * reader, the reload without optional collaborators, and the referer check of the redirect after a reload.
 */
class CodexAuthControllerPathsTest {

    private static final String LOGIN_VIEW = "codex/pages/login";
    private static final String LOGOUT_VIEW = "codex/pages/logout";
    private static final String NO_STORE = "private, no-store";
    private static final String CHANNEL = "channel-paths";
    private static final CsrfToken CSRF_TOKEN = new DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "token-1");

    private final ApiKeySessionAuthentication sessionAuthentication = mock(ApiKeySessionAuthentication.class);
    private final CodexViewMapper viewMapper = mock(CodexViewMapper.class);
    private final WebNotificationSupport notificationSupport = mock(WebNotificationSupport.class);
    private final DriveThruLibrarySynchronizer synchronizer = mock(DriveThruLibrarySynchronizer.class);
    private final Authentication reader = new TestingAuthenticationToken("reader", null, "ROLE_DRIVETHRU_USER");
    private final NavContextViewModel nav = NavContextViewModel.create(null, true);
    private final ToastRegionViewModel region =
            new ToastRegionViewModel(List.of(mock(ToastViewModel.class)), "/stream", "/ack", SyncIndicator.NONE);
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ExtendedModelMap model = new ExtendedModelMap();
    private CodexAuthController controller;

    @BeforeEach
    void setUp() {
        controller = new CodexAuthController(sessionAuthentication, viewMapper);
        when(viewMapper.isSignedIn(reader)).thenReturn(true);
        when(viewMapper.toNavContext(isNull(), any())).thenReturn(nav);
        when(sessionAuthentication.getContextRepository()).thenReturn(new GenerationAwareSecurityContextRepository());
        when(notificationSupport.getOrCreateChannelId(any(), eq(true))).thenReturn(CHANNEL);
        when(notificationSupport.buildReaderToastRegion(any(), anyBoolean())).thenReturn(region);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void blankKeyIsRejectedWithoutNotificationSupport(final String apiKey) {
        String view = controller.performLogin(apiKey, null, new MockHttpServletRequest(), response, model);

        assertThat(view).isEqualTo(LOGIN_VIEW);
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo(NO_STORE);
        AuthPageViewModel page = page();
        assertThat(page.errorMessage()).startsWith("Invalid DriveThruRPG API key");
        assertThat(page.signedOutBanner()).isFalse();
        assertThat(page.nav().toastRegion()).isEqualTo(ToastRegionViewModel.empty());
        verifyNoInteractions(sessionAuthentication);
    }

    @Test
    void missingKeyIsRejectedWithAnErrorToast() {
        controller.setNotificationSupport(notificationSupport);
        MockHttpServletRequest request = new MockHttpServletRequest();

        String view = controller.performLogin(null, null, request, response, model);

        assertThat(view).isEqualTo(LOGIN_VIEW);
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(page().nav().toastRegion()).isEqualTo(region);
        verify(notificationSupport).addRequestErrorToast(eq(request), eq("Authentication Failed"),
                any(String.class));
        verifyNoInteractions(sessionAuthentication);
    }

    @Test
    void unavailableServiceWithoutNotificationSupportAnswersTheLoginPageWith503() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        when(sessionAuthentication.authenticateInteractive(eq("key"), isNull(), eq(request), eq(response)))
                .thenThrow(new AuthenticationServiceException("down"));

        String view = controller.performLogin("key", null, request, response, model);

        assertThat(view).isEqualTo(LOGIN_VIEW);
        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(page().errorMessage()).startsWith("DriveThruRPG is temporarily unavailable");
    }

    @Test
    void rejectedKeyWithoutNotificationSupportAnswersTheLoginPageWith401() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        when(sessionAuthentication.authenticateInteractive(eq("wrong"), isNull(), eq(request), eq(response)))
                .thenThrow(new BadCredentialsException("wrong"));

        String view = controller.performLogin("wrong", null, request, response, model);

        assertThat(view).isEqualTo(LOGIN_VIEW);
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(page().errorMessage()).startsWith("Invalid DriveThruRPG API key");
    }

    @Test
    void successfulLoginWithoutNotificationSupportRedirectsHome() {
        assertThat(controller.performLogin("key", null, new MockHttpServletRequest(), response, model))
                .isEqualTo("redirect:/");
    }

    @Test
    void loginPageWithoutNavigationKeepsTheCsrfTokenOfTheRequest() {
        when(viewMapper.toNavContext(isNull(), any())).thenReturn(null);
        MockHttpServletRequest request = csrfRequest();

        String view = controller.login("", null, request, response, model);

        assertThat(view).isEqualTo(LOGIN_VIEW);
        AuthPageViewModel page = page();
        assertThat(page.nav()).isNull();
        assertThat(page.signedOutBanner()).isTrue();
        assertThat(page.csrf()).isEqualTo(new CsrfViewModel("_csrf", "X-CSRF-TOKEN", "token-1"));
    }

    @Test
    void logoutPageOfASignedInReaderCarriesTheCsrfToken() {
        String view = controller.logoutPage(reader, csrfRequest(), response, model);

        assertThat(view).isEqualTo(LOGOUT_VIEW);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo(NO_STORE);
        CsrfViewModel expected = new CsrfViewModel("_csrf", "X-CSRF-TOKEN", "token-1");
        assertThat(page().csrf()).isEqualTo(expected);
        assertThat(page().nav().csrf()).isEqualTo(expected);
    }

    @Test
    void logoutPageOfASignedInReaderWithoutCsrfProtectionKeepsTheNavigation() {
        controller.logoutPage(reader, new MockHttpServletRequest(), response, model);

        assertThat(page().csrf()).isNull();
        assertThat(page().nav()).isSameAs(nav);
    }

    @Test
    void logoutPageWithoutNavigationHasNoNavigation() {
        when(viewMapper.toNavContext(isNull(), any())).thenReturn(null);

        controller.logoutPage(reader, csrfRequest(), response, model);

        assertThat(page().nav()).isNull();
        assertThat(page().csrf()).isNotNull();
    }

    @Test
    void anonymousLogoutPageHasNoCsrfToken() {
        controller.logoutPage(null, csrfRequest(), response, model);

        assertThat(page().csrf()).isNull();
        assertThat(page().nav()).isSameAs(nav);
    }

    @Test
    void reloadWithoutSessionOrSynchronizerRedirectsToTheLogin() {
        assertThat(controller.reloadLibrary(reader, sessionRequest(), response, model)).isEqualTo("redirect:/login");

        controller.setSynchronizer(synchronizer);
        assertThat(controller.reloadLibrary(reader, new MockHttpServletRequest(), response, model))
                .isEqualTo("redirect:/login");
        verifyNoInteractions(synchronizer);
    }

    @Test
    void reloadThatDoesNotStartRedirectsToTheLogin() {
        controller.setSynchronizer(synchronizer);
        when(synchronizer.startManualReload(any(), any(), any(), any(), any())).thenReturn(false);

        assertThat(controller.reloadLibrary(reader, sessionRequest(), response, model)).isEqualTo("redirect:/login");
    }

    @Test
    void reloadWithoutNotificationSupportStartsWithoutChannelAndAnswersHtmxWithoutToasts() {
        controller.setSynchronizer(synchronizer);
        when(synchronizer.startManualReload(any(), isNull(), any(), any(), any())).thenReturn(true);
        MockHttpServletRequest htmx = sessionRequest();
        htmx.addHeader("HX-Request", "true");

        String view = controller.reloadLibrary(reader, htmx, response, model);

        assertThat(view).isEqualTo("codex/fragments/toasts");
        assertThat(model.getAttribute("toasts")).isEqualTo(List.of());
        verify(synchronizer).startManualReload(any(), isNull(), any(), eq(htmx), eq(response));
    }

    @Test
    void reloadWithNotificationSupportStartsOnTheChannelAndRedirectsHomeWithoutReferer() {
        controller.setSynchronizer(synchronizer);
        controller.setNotificationSupport(notificationSupport);
        when(synchronizer.startManualReload(any(), eq(CHANNEL), any(), any(), any())).thenReturn(true);

        assertThat(controller.reloadLibrary(reader, sessionRequest(), response, model)).isEqualTo("redirect:/");
        verify(notificationSupport, never()).buildReaderToastRegion(any(), anyBoolean());
    }

    @ParameterizedTest(name = "[{index}] referer \"{0}\" → {1}")
    @CsvSource(delimiter = '|', value = {
            "'   '                                   | /",
            "https://localhost/spells                | /",
            "http://evil.example/spells              | /",
            "http://LOCALHOST/spells?q=fire          | /spells?q=fire",
            "http://localhost:8443/spells            | /",
            "http://localhost:80/spells              | /spells",
            "/spells?                                | /spells",
            "/spells?cosm=aysle                      | /spells?cosm=aysle",
            "http://localhost                        | /",
            "spells/fireball                         | /",
            "http://localhost//evil.example/x        | /",
            "/login                                  | /",
            "/logout                                 | /",
            "http://localhost/spells with space      | /",
    })
    void reloadRedirectsOnlyToSafeRefererPathsOfThisServer(final String referer, final String target) {
        controller.setSynchronizer(synchronizer);
        when(synchronizer.startManualReload(any(), any(), any(), any(), any())).thenReturn(true);
        MockHttpServletRequest request = sessionRequest();
        request.addHeader(HttpHeaders.REFERER, referer);

        assertThat(controller.reloadLibrary(reader, request, response, model)).isEqualTo("redirect:" + target);
    }

    @ParameterizedTest(name = "[{index}] referer \"{0}\" → /")
    @ValueSource(strings = {
            "/spells\\fireball",
            "http://localhost/spells\\fireball",
            "/spells\u0007",
            "/spells?q=fire\u0000",
            "/spel\tls",
            "/spells\u0085fire",
            "/spells?q=\u009f",
    })
    void reloadRedirectsHomeForReferersWithBackslashesOrControlCharacters(final String referer) {
        controller.setSynchronizer(synchronizer);
        when(synchronizer.startManualReload(any(), any(), any(), any(), any())).thenReturn(true);
        MockHttpServletRequest request = sessionRequest();
        request.addHeader(HttpHeaders.REFERER, referer);

        assertThat(controller.reloadLibrary(reader, request, response, model)).isEqualTo("redirect:/");
    }

    @Test
    void reloadIgnoresWhitespaceAroundTheReferer() {
        controller.setSynchronizer(synchronizer);
        when(synchronizer.startManualReload(any(), any(), any(), any(), any())).thenReturn(true);
        MockHttpServletRequest request = sessionRequest();
        request.addHeader(HttpHeaders.REFERER, "\t /spells?cosm=aysle \n");

        assertThat(controller.reloadLibrary(reader, request, response, model))
                .isEqualTo("redirect:/spells?cosm=aysle");
    }

    @Test
    void reloadRedirectsHomeForAnOpaqueRefererOfTheSameScheme() {
        controller.setSynchronizer(synchronizer);
        when(synchronizer.startManualReload(any(), any(), any(), any(), any())).thenReturn(true);
        MockHttpServletRequest request = sessionRequest();
        request.setScheme("mailto");
        request.addHeader(HttpHeaders.REFERER, "mailto:reader@example.org");

        assertThat(controller.reloadLibrary(reader, request, response, model)).isEqualTo("redirect:/");
    }

    private AuthPageViewModel page() {
        return (AuthPageViewModel) model.getAttribute("model");
    }

    private static MockHttpServletRequest csrfRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(CsrfToken.class.getName(), CSRF_TOKEN);
        return request;
    }

    private static MockHttpServletRequest sessionRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(new MockHttpSession());
        return request;
    }
}
