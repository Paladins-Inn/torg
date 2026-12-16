/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.torg.codex.application.port.out.UserNotificationStorePort;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link NotificationSessionListener} closes the SSE streams and clears the pending notifications of a destroyed
 * or signed-out session, and ignores sessions without a usable notification channel (ADR-024).
 */
class NotificationSessionListenerTest {

    private final UserNotificationStorePort storePort = mock(UserNotificationStorePort.class);
    private final SseNotificationBroadcaster broadcaster = mock(SseNotificationBroadcaster.class);
    private final NotificationSessionListener listener = new NotificationSessionListener(storePort, broadcaster);

    @Test
    void destroyedSessionWithChannelIsCleanedUp() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, "channel-1");

        listener.sessionDestroyed(new HttpSessionEvent(session));

        verify(broadcaster).closeChannel("channel-1");
        verify(storePort).clear("channel-1");
    }

    @Test
    void eventsWithoutSessionAreIgnored() {
        HttpSessionEvent withoutSession = mock(HttpSessionEvent.class);
        when(withoutSession.getSession()).thenReturn(null);

        listener.sessionDestroyed(null);
        listener.sessionDestroyed(withoutSession);
        listener.cleanupSession(null);

        verifyNoInteractions(storePort, broadcaster);
    }

    @Test
    void sessionsWithoutUsableChannelAreIgnored() {
        MockHttpSession withoutChannel = new MockHttpSession();
        MockHttpSession foreignValue = new MockHttpSession();
        foreignValue.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, 42);
        MockHttpSession blankChannel = new MockHttpSession();
        blankChannel.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, "  ");

        listener.cleanupSession(withoutChannel);
        listener.cleanupSession(foreignValue);
        listener.cleanupSession(blankChannel);

        verifyNoInteractions(storePort, broadcaster);
    }

    @Test
    void alreadyInvalidatedSessionIsIgnored() {
        HttpSession invalidated = mock(HttpSession.class);
        when(invalidated.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR))
                .thenThrow(new IllegalStateException("session already invalidated"));

        assertThatCode(() -> listener.cleanupSession(invalidated)).doesNotThrowAnyException();

        verifyNoInteractions(storePort, broadcaster);
    }
}
