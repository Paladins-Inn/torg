/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.NotificationAction;
import de.paladinsinn.torg.codex.application.port.in.NotificationActionKind;
import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.out.UserNotificationStorePort;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Defensive input handling of the notification service: empty recipients and batches, invalid channels and actions.
 */
class UserNotificationServiceCoverageTest {

    private final UserNotificationStorePort store = mock(UserNotificationStorePort.class);
    private final UserNotificationService service = new UserNotificationService(store);

    @Test
    void theSystemClockStampsSessionNotifications() {
        Instant before = Instant.now();

        UserNotification sent = service.notifySession(" channel ", NotificationSeverity.INFO, "Title", "Message", null);

        assertThat(sent.createdAt()).isAfterOrEqualTo(before);
        verify(store).enqueue("channel", sent);
    }

    @Test
    void noOrOnlyBlankAuthenticatedChannelsReceiveNothing() {
        when(store.authenticatedChannels()).thenReturn(null);
        assertThat(service.notifyAllAuthenticated(NotificationSeverity.INFO, "T", "M", null)).isEmpty();

        when(store.authenticatedChannels()).thenReturn(Set.of());
        assertThat(service.notifyAllAuthenticated(NotificationSeverity.INFO, "T", "M", null)).isEmpty();

        when(store.authenticatedChannels()).thenReturn(new HashSet<>(Arrays.asList(null, " ", "b", "a")));
        assertThat(service.notifyAllAuthenticated(NotificationSeverity.INFO, "T", "M", null)).hasSize(2);
        verify(store).enqueue(eq("a"), any());
        verify(store).enqueue(eq("b"), any());
        verify(store, never()).enqueue(eq(" "), any());
    }

    @Test
    void pendingIgnoresMissingChannelsAndCapsOversizedBatches() {
        assertThat(service.pending(null)).isEmpty();
        assertThat(service.pending(" ")).isEmpty();
        verifyNoInteractions(store);
        when(store.pending("unknown", UserNotificationService.MAX_PENDING_BATCH)).thenReturn(null);
        assertThat(service.pending("unknown")).isEmpty();

        List<UserNotification> backlog = new ArrayList<>();
        IntStream.range(0, UserNotificationService.MAX_PENDING_BATCH + 3).forEach(i -> backlog.add(
                new UserNotification(id("n" + i), NotificationSeverity.INFO, "T", "M", Instant.EPOCH, null)));
        when(store.pending(anyString(), anyInt())).thenReturn(backlog);

        assertThat(service.pending("channel")).containsExactlyElementsOf(
                backlog.subList(0, UserNotificationService.MAX_PENDING_BATCH));
    }

    @Test
    void acknowledgementsWithoutChannelOrUsableIdsAreIgnored() {
        UUID notification = id("ack");
        service.acknowledge(null, Set.of(notification));
        service.acknowledge(" ", Set.of(notification));
        service.acknowledge("channel", null);
        service.acknowledge("channel", Set.of());
        service.acknowledge("channel", new HashSet<>(Arrays.asList((UUID) null)));

        verifyNoInteractions(store);
    }

    @Test
    void actionsNeedAKindAndNavigationsAnInternalTarget() {
        assertThatThrownBy(() -> service.notifySession("c", NotificationSeverity.INFO, "T", "M",
                new NotificationAction("Go", null, null))).hasMessageContaining("action.kind");
        assertThatThrownBy(() -> service.notifySession("c", NotificationSeverity.INFO, "T", "M",
                NotificationAction.navigateUrl("Go", null))).hasMessageContaining("requires a targetPath");
        assertThatThrownBy(() -> service.notifySession("c", NotificationSeverity.INFO, "T", "M",
                NotificationAction.navigateUrl("Go", "  "))).hasMessageContaining("requires a targetPath");
        assertThatThrownBy(() -> service.notifySession("c", NotificationSeverity.INFO, "T", "M",
                NotificationAction.navigateUrl("Go", "/redirect?to=https://example.org")))
                .hasMessageContaining("Invalid internal navigation");
        assertThat(service.notifySession("c", NotificationSeverity.INFO, "T", "M",
                new NotificationAction("Go", NotificationActionKind.NAVIGATE_URL, " /library ")).action().targetPath())
                .isEqualTo("/library");
    }

    @Test
    void channelsWithControlCharactersAreRejected() {
        assertThatThrownBy(() -> service.notifySession("a\u0001b", NotificationSeverity.INFO, "T", "M", null))
                .hasMessageContaining("control characters");
        verifyNoInteractions(store);
    }
}
