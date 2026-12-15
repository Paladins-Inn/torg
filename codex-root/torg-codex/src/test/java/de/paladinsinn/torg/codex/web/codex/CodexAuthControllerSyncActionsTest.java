/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.security.DriveThruLibrarySynchronizer;
import de.paladinsinn.security.GenerationAwareSecurityContextRepository;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.codex.web.notification.SyncIndicator;
import de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel;
import de.paladinsinn.torg.codex.web.notification.ToastViewModel;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests of the library sync actions of {@link CodexAuthController} (ADR-023, amendment 2026-12-15):
 * {@code POST /library/sync/cancel} cancels the session's running sync, {@code POST /library/sync/resume} answers the
 * browser's automatic resume (the restart itself happens in the merge filter). Both need a signed-in session and
 * answer htmx with the toast fragment, plain forms with a redirect to a safe referer.
 */
class CodexAuthControllerSyncActionsTest {

    private static final String CHANNEL = "channel-actions";
    private static final String TOASTS = "codex/fragments/toasts";
    private static final String NO_STORE = "private, no-store";

    private final ApiKeySessionAuthentication sessionAuthentication = mock(ApiKeySessionAuthentication.class);
    private final CodexViewMapper viewMapper = mock(CodexViewMapper.class);
    private final WebNotificationSupport notificationSupport = mock(WebNotificationSupport.class);
    private final DriveThruLibrarySynchronizer synchronizer = mock(DriveThruLibrarySynchronizer.class);
    private final GenerationAwareSecurityContextRepository contextRepository =
            new GenerationAwareSecurityContextRepository();
    private final Authentication reader = new TestingAuthenticationToken("reader", null, "ROLE_DRIVETHRU_USER");
    private final List<ToastViewModel> pendingToasts = List.of(mock(ToastViewModel.class));
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ExtendedModelMap model = new ExtendedModelMap();
    private CodexAuthController controller;

    @BeforeEach
    void setUp() {
        controller = new CodexAuthController(sessionAuthentication, viewMapper);
        controller.setNotificationSupport(notificationSupport);
        controller.setSynchronizer(synchronizer);
        when(viewMapper.isSignedIn(reader)).thenReturn(true);
        when(sessionAuthentication.getContextRepository()).thenReturn(contextRepository);
        when(notificationSupport.getOrCreateChannelId(any(), eq(true))).thenReturn(CHANNEL);
        when(notificationSupport.buildReaderToastRegion(any(), eq(true)))
                .thenReturn(new ToastRegionViewModel(pendingToasts, null, null, SyncIndicator.NONE));
    }

    @Test
    void cancelWithoutSignedInSessionRedirectsToTheLogin() {
        MockHttpServletRequest anonymous = request(true, false);
        MockHttpServletRequest withoutSession = request(false, false);

        assertThat(controller.cancelLibrarySync(null, anonymous, response, model)).isEqualTo("redirect:/login");
        assertThat(controller.cancelLibrarySync(reader, withoutSession, response, model)).isEqualTo("redirect:/login");
        assertThat(controller.cancelLibrarySync(reader, request(false, true), new MockHttpServletResponse(), model))
                .isNull();
        controller.setSynchronizer(null);
        assertThat(controller.cancelLibrarySync(reader, request(true, false), response, model))
                .isEqualTo("redirect:/login");

        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo(NO_STORE);
        verify(synchronizer, never()).cancelFromSession(any(), any(), any(), any(), any());
    }

    @Test
    void cancelOfASessionWithoutDriveThruSignInRedirectsToTheLogin() {
        MockHttpServletRequest htmx = request(true, true);
        when(synchronizer.cancelFromSession(any(), any(), any(), any(), any())).thenReturn(false);

        assertThat(controller.cancelLibrarySync(reader, htmx, response, model)).isNull();

        assertThat(response.getHeader("HX-Redirect")).isEqualTo("/login");
    }

    @Test
    void htmxCancelAnswersWithThePendingToasts() {
        MockHttpServletRequest htmx = request(true, true);
        when(synchronizer.cancelFromSession(any(), eq(CHANNEL), eq(contextRepository), eq(htmx), eq(response)))
                .thenReturn(true);

        assertThat(controller.cancelLibrarySync(reader, htmx, response, model)).isEqualTo(TOASTS);

        assertThat(model.get("toasts")).isEqualTo(pendingToasts);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo(NO_STORE);
        verify(synchronizer).cancelFromSession(htmx.getSession(false), CHANNEL, contextRepository, htmx, response);
    }

    @Test
    void formCancelRedirectsBackToASafeReferer() {
        MockHttpServletRequest form = request(true, false);
        form.addHeader(HttpHeaders.REFERER, "http://localhost/spells?cosm=aysle");
        MockHttpServletRequest external = request(true, false);
        external.addHeader(HttpHeaders.REFERER, "https://evil.example/phish");
        when(synchronizer.cancelFromSession(any(), any(), any(), any(), any())).thenReturn(true);

        assertThat(controller.cancelLibrarySync(reader, form, response, model)).isEqualTo("redirect:/spells?cosm=aysle");
        assertThat(controller.cancelLibrarySync(reader, external, response, model)).isEqualTo("redirect:/");
    }

    @Test
    void cancelWithoutNotificationSupportUsesNoChannelAndNoToasts() {
        controller.setNotificationSupport(null);
        MockHttpServletRequest htmx = request(true, true);
        when(synchronizer.cancelFromSession(any(), isNull(), any(), any(), any())).thenReturn(true);

        assertThat(controller.cancelLibrarySync(reader, htmx, response, model)).isEqualTo(TOASTS);

        assertThat(model.get("toasts")).isEqualTo(List.of());
    }

    @Test
    void resumeNeedsASignedInSession() {
        assertThat(controller.resumeLibrarySync(null, request(true, false), response, model))
                .isEqualTo("redirect:/login");
        assertThat(controller.resumeLibrarySync(reader, request(false, false), response, model))
                .isEqualTo("redirect:/login");
        MockHttpServletResponse htmxResponse = new MockHttpServletResponse();
        assertThat(controller.resumeLibrarySync(reader, request(false, true), htmxResponse, model)).isNull();
        assertThat(htmxResponse.getHeader("HX-Redirect")).isEqualTo("/login");
    }

    @Test
    void resumeAnswersWithThePendingToastsOrARedirect() {
        MockHttpServletRequest form = request(true, false);
        form.addHeader(HttpHeaders.REFERER, "http://localhost/spells");

        assertThat(controller.resumeLibrarySync(reader, request(true, true), response, model)).isEqualTo(TOASTS);
        assertThat(model.get("toasts")).isEqualTo(pendingToasts);
        assertThat(controller.resumeLibrarySync(reader, form, response, model)).isEqualTo("redirect:/spells");
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo(NO_STORE);
        verify(synchronizer, never()).cancelFromSession(any(), any(), any(), any(), any());
    }

    private static MockHttpServletRequest request(final boolean withSession, final boolean htmx) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/library/sync/cancel");
        if (withSession) {
            request.setSession(new MockHttpSession());
        }
        if (htmx) {
            request.addHeader("HX-Request", "true");
        }
        return request;
    }
}
