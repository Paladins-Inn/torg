/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.security.DriveThruSessionSyncState;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionBindingEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class LibrarySyncStatusSessionListenerTest {

    private static final String KEY = DriveThruSessionSyncState.SYNC_STATE_KEY;
    private static final String CHANNEL = "channel-1";

    private SseNotificationBroadcaster broadcaster;
    private LibrarySyncStatusSessionListener listener;
    private MockHttpSession session;
    private DriveThruSessionSyncState running;

    @BeforeEach
    void setUp() {
        broadcaster = mock(SseNotificationBroadcaster.class);
        listener = new LibrarySyncStatusSessionListener(broadcaster);
        session = new MockHttpSession();
        session.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, CHANNEL);
        running = DriveThruSessionSyncState.running(UUID.randomUUID(), Instant.now());
    }

    @Test
    void addedRunningStateIsPushed() {
        listener.attributeAdded(new HttpSessionBindingEvent(session, KEY, running));

        verify(broadcaster).pushSyncStatus(CHANNEL, SyncIndicator.RUNNING);
    }

    @Test
    void replacedStateWithNewStatusIsPushedAsLiveChange() {
        DriveThruSessionSyncState completed = running.withStatus(de.paladinsinn.security.SyncStatus.COMPLETED);
        session.setAttribute(KEY, completed);

        listener.attributeReplaced(new HttpSessionBindingEvent(session, KEY, running));

        verify(broadcaster).pushSyncStatus(CHANNEL, SyncIndicator.UPDATED);
    }

    @Test
    void batchProgressWithUnchangedStatusIsNotPushed() {
        session.setAttribute(KEY, running.withBatchApplied());

        listener.attributeReplaced(new HttpSessionBindingEvent(session, KEY, running));

        verify(broadcaster, never()).pushSyncStatus(anyString(), any());
    }

    @Test
    void otherAttributesMissingEventsAndForeignValuesAreIgnored() {
        listener.attributeAdded(new HttpSessionBindingEvent(session, "other", running));
        listener.attributeReplaced(new HttpSessionBindingEvent(session, "other", running));
        listener.attributeAdded(null);
        listener.attributeReplaced(null);
        HttpSessionBindingEvent sessionless = mock(HttpSessionBindingEvent.class);
        when(sessionless.getName()).thenReturn(KEY);
        listener.attributeAdded(sessionless);
        listener.attributeAdded(new HttpSessionBindingEvent(session, KEY, "not a sync state"));
        session.removeAttribute(KEY);
        listener.attributeReplaced(new HttpSessionBindingEvent(session, KEY, running));

        verify(broadcaster, never()).pushSyncStatus(anyString(), any());
    }

    @Test
    void sessionsWithoutUsableChannelAreIgnored() {
        session.removeAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR);
        listener.attributeAdded(new HttpSessionBindingEvent(session, KEY, running));
        session.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, " ");
        listener.attributeAdded(new HttpSessionBindingEvent(session, KEY, running));

        verify(broadcaster, never()).pushSyncStatus(anyString(), any());
    }

    @Test
    void invalidatedSessionsAreIgnored() {
        HttpSession invalidated = mock(HttpSession.class);
        when(invalidated.getAttribute(anyString())).thenThrow(new IllegalStateException("invalidated"));

        listener.attributeReplaced(new HttpSessionBindingEvent(invalidated, KEY, running));
        listener.attributeAdded(new HttpSessionBindingEvent(invalidated, KEY, running));

        verify(broadcaster, never()).pushSyncStatus(anyString(), any());
    }
}
