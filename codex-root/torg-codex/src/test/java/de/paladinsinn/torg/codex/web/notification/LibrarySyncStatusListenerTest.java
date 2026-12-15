/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.security.LibrarySyncRegistry;
import de.paladinsinn.security.LibrarySyncRun;
import de.paladinsinn.security.LibrarySyncRunChanged;
import de.paladinsinn.security.LibrarySyncState;
import de.paladinsinn.security.SyncStatus;
import de.paladinsinn.torg.codex.application.port.in.UserNotificationQuery;
import gg.jte.TemplateEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Live library sync status pushes on status changes of this replica's run registry (ADR-024 decision 5,
 * amendment 2026-12-15). Successor of the former session attribute listener test: the change now arrives as a
 * {@link LibrarySyncRunChanged} instead of a session attribute event.
 */
class LibrarySyncStatusListenerTest {

    private static final String CHANNEL = "channel-1";
    private static final ApiKeyFingerprint KEY = ApiKeyFingerprint.of("reader-key");
    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    private SseNotificationBroadcaster broadcaster;
    private LibrarySyncStatusListener listener;

    @BeforeEach
    void setUp() {
        broadcaster = mock(SseNotificationBroadcaster.class);
        listener = new LibrarySyncStatusListener(broadcaster);
    }

    @Test
    void constructorRequiresTheBroadcaster() {
        assertThatThrownBy(() -> new LibrarySyncStatusListener(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void newRunningRunIsPushed() {
        listener.onRunChanged(change(run(CHANNEL, SyncStatus.RUNNING), null));

        verify(broadcaster).pushSyncStatus(CHANNEL, SyncIndicator.RUNNING);
    }

    @Test
    void changedStatusIsPushedAsLiveChange() {
        listener.onRunChanged(change(run(CHANNEL, SyncStatus.COMPLETED), SyncStatus.RUNNING));

        verify(broadcaster).pushSyncStatus(CHANNEL, SyncIndicator.UPDATED);
    }

    @ParameterizedTest
    @CsvSource({
            "RUNNING, FAILED, FAILED",
            "RUNNING, REAUTH_REQUIRED, REAUTH_REQUIRED",
            "RUNNING, INTERRUPTED, INTERRUPTED",
            "INTERRUPTED, RUNNING, RUNNING",
            "RUNNING, CANCEL_REQUESTED, CANCELLING",
            "CANCEL_REQUESTED, CANCELLED, NONE"
    })
    void everyStatusChangeIsPushedWithItsLiveIndicator(
            final SyncStatus previous, final SyncStatus current, final SyncIndicator expected) {
        listener.onRunChanged(change(run(CHANNEL, current), previous));

        verify(broadcaster).pushSyncStatus(CHANNEL, expected);
    }

    @Test
    void batchProgressWithUnchangedStatusIsNotPushed() {
        listener.onRunChanged(change(run(CHANNEL, SyncStatus.RUNNING), SyncStatus.RUNNING));

        verify(broadcaster, never()).pushSyncStatus(anyString(), any());
    }

    @Test
    void missingEventsAreIgnored() {
        listener.onRunChanged(null);

        verifyNoInteractions(broadcaster);
    }

    @Test
    void runsWithoutUsableChannelAreIgnored() {
        listener.onRunChanged(change(run(null, SyncStatus.RUNNING), null));
        listener.onRunChanged(change(run(" ", SyncStatus.RUNNING), null));

        verifyNoInteractions(broadcaster);
    }

    @Test
    void signedOutSessionsAreIgnored() {
        TemplateEngine templateEngine = mock(TemplateEngine.class);
        SseNotificationBroadcaster realBroadcaster = new SseNotificationBroadcaster(
                mock(UserNotificationQuery.class), mock(ToastViewModelMapper.class), templateEngine, Duration.ofMinutes(1));
        realBroadcaster.closeChannel(CHANNEL);

        new LibrarySyncStatusListener(realBroadcaster)
                .onRunChanged(change(run(CHANNEL, SyncStatus.COMPLETED), SyncStatus.RUNNING));

        verifyNoInteractions(templateEngine);
    }

    @Test
    void registryChangesDriveThePushes() {
        LibrarySyncRegistry registry = new LibrarySyncRegistry(Duration.ofHours(2),
                Clock.fixed(NOW, ZoneOffset.UTC), listener::onRunChanged);
        UUID runId = UUID.randomUUID();

        registry.apply(state(runId, SyncStatus.RUNNING, List.of("core-rulebook")));
        registry.apply(state(runId, SyncStatus.RUNNING, List.of("core-rulebook", "nile-empire")));
        registry.apply(state(runId, SyncStatus.COMPLETED, List.of("core-rulebook", "nile-empire")));

        verify(broadcaster).pushSyncStatus(CHANNEL, SyncIndicator.RUNNING);
        verify(broadcaster).pushSyncStatus(CHANNEL, SyncIndicator.UPDATED);
        verify(broadcaster, never()).pushSyncStatus(CHANNEL, SyncIndicator.NONE);
    }

    private static LibrarySyncRunChanged change(final LibrarySyncRun run, final SyncStatus previous) {
        return new LibrarySyncRunChanged(run, previous, "cause");
    }

    private static LibrarySyncRun run(final String channelId, final SyncStatus status) {
        return new LibrarySyncRun(UUID.randomUUID(), KEY, channelId, "replica-a", 1L, status, List.of(), null, NOW, 1L);
    }

    private static LibrarySyncState state(final UUID runId, final SyncStatus status, final List<String> ids) {
        return new LibrarySyncState(runId, KEY, CHANNEL, "replica-a", 1L, status, ids, null, NOW);
    }
}
