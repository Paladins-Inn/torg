/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.in.UserNotificationQuery;
import de.paladinsinn.torg.codex.application.port.out.UserNotificationStorePort;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Edge cases of {@link WebNotificationSupport}: blank or unreadable session channels, request-scoped error
 * toasts, and empty or malformed acknowledgements (ADR-024).
 */
class WebNotificationSupportTest {

    private static final String REQUEST_TOASTS_ATTR = WebNotificationSupport.class.getName() + ".requestToasts";

    private final UserNotificationQuery notificationQuery = mock(UserNotificationQuery.class);
    private final UserNotificationStorePort storePort = mock(UserNotificationStorePort.class);
    private final ToastViewModelMapper toastMapper = mock(ToastViewModelMapper.class);
    private final SseNotificationBroadcaster broadcaster = mock(SseNotificationBroadcaster.class);
    private final WebNotificationSupport support =
            new WebNotificationSupport(notificationQuery, storePort, toastMapper, broadcaster);

    @Test
    void blankChannelIsNoChannel() {
        MockHttpServletRequest request = requestWithChannel("   ");

        assertThat(support.existingChannelId(request)).isEmpty();
    }

    @Test
    void invalidatedSessionHasNoChannel() {
        HttpSession invalidated = mock(HttpSession.class);
        when(invalidated.getAttribute(anyString())).thenThrow(new IllegalStateException("session invalidated"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(invalidated);

        assertThat(support.existingChannelId(request)).isEmpty();
    }

    @Test
    void blankChannelIsReplacedByANewAnonymousChannel() {
        MockHttpServletRequest request = requestWithChannel(" ");

        String channelId = support.getOrCreateChannelId(request, false);

        assertThat(UUID.fromString(channelId)).isNotNull();
        assertThat(request.getSession().getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR))
                .isEqualTo(channelId);
        verifyNoInteractions(storePort);
    }

    @Test
    void requestErrorToastsAccumulateAndIgnoreMissingRequests() {
        support.addRequestErrorToast(null, "ignored", "ignored");
        MockHttpServletRequest request = new MockHttpServletRequest();
        when(toastMapper.toViewModel(any())).thenReturn(new ToastViewModel(null, null, null));

        support.addRequestErrorToast(request, "Sign-in failed", "The API key was rejected.");
        support.addRequestErrorToast(request, "Sign-in failed", "Please try again.");
        ToastRegionViewModel region = support.buildAdminToastRegion(request);

        ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
        verify(toastMapper, times(2)).toViewModel(captor.capture());
        assertThat(captor.getAllValues()).extracting(UserNotification::severity, UserNotification::message)
                .containsExactly(
                        tuple(NotificationSeverity.ERROR, "The API key was rejected."),
                        tuple(NotificationSeverity.ERROR, "Please try again."));
        assertThat(region.initialToasts()).hasSize(2);
        assertThat(region.streamEndpoint()).isNull();
        assertThat(request.getSession(false)).as("no session for request toasts").isNull();
    }

    @Test
    void foreignEntriesInTheRequestToastListAreSkipped() {
        UserNotification notification = new UserNotification(UUID.randomUUID(), NotificationSeverity.ERROR,
                "Sign-in failed", "The API key was rejected.", Instant.parse("2026-12-16T10:00:00Z"), null);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(REQUEST_TOASTS_ATTR, new ArrayList<>(List.of("not a notification", notification)));
        when(toastMapper.toViewModel(notification)).thenReturn(new ToastViewModel(null, null, null));

        ToastRegionViewModel region = support.buildAdminToastRegion(request);

        assertThat(region.initialToasts()).hasSize(1);
        verify(toastMapper).toViewModel(notification);
    }

    @Test
    void emptyAcknowledgementIsAcceptedWithoutWork() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<Void> withoutIds = support.acknowledge(null, new MockHttpServletRequest(), response);
        ResponseEntity<Void> emptyIds = support.acknowledge(List.of(), new MockHttpServletRequest(), response);

        assertThat(withoutIds.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(emptyIds.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-store");
        verifyNoInteractions(notificationQuery);
    }

    @Test
    void missingOrBlankIdsAreRejected() {
        MockHttpServletRequest request = requestWithChannel("channel-1");
        String valid = UUID.randomUUID().toString();

        ResponseEntity<Void> missing = support.acknowledge(Arrays.asList(valid, null), request,
                new MockHttpServletResponse());
        ResponseEntity<Void> blank = support.acknowledge(List.of(valid, "  "), request,
                new MockHttpServletResponse());

        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(blank.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(notificationQuery, never()).acknowledge(anyString(), any());
    }

    private static MockHttpServletRequest requestWithChannel(final String channelId) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, channelId);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        return request;
    }
}
