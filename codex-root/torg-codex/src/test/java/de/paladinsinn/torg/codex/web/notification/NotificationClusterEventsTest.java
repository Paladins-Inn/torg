/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.NotificationAction;
import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Cluster events of the replicated notification store (ADR-024, amendment 2026-12-15): plain records that travel
 * as JSON over the broker.
 */
class NotificationClusterEventsTest {

    private static final String CHANNEL = "channel-1";

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void eventsRequireChannelAndPayload() {
        UserNotification notification = notification(null);
        assertThatThrownBy(() -> new NotificationEnqueued(null, notification)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new NotificationEnqueued(CHANNEL, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new NotificationsAcknowledged(null, Set.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new NotificationsAcknowledged(CHANNEL, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new NotificationChannelRegistered(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new NotificationChannelCleared(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void acknowledgedIdsAreAnImmutableCopy() {
        UUID id = UUID.randomUUID();
        Set<UUID> ids = new HashSet<>(Set.of(id));

        NotificationsAcknowledged event = new NotificationsAcknowledged(CHANNEL, ids);
        ids.add(UUID.randomUUID());

        assertThat(event.notificationIds()).containsExactly(id);
        assertThatThrownBy(() -> event.notificationIds().add(UUID.randomUUID()))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void eventsSurviveTheJsonRoundTrip() {
        List<ClusterEvent> events = List.of(
                new NotificationEnqueued(CHANNEL, notification(NotificationAction.reloadCurrentPage("Reload"))),
                new NotificationEnqueued(CHANNEL, notification(NotificationAction.navigateUrl("Open", "/library"))),
                new NotificationEnqueued(CHANNEL, notification(null)),
                new NotificationsAcknowledged(CHANNEL, Set.of(UUID.randomUUID(), UUID.randomUUID())),
                new NotificationChannelRegistered(CHANNEL),
                new NotificationChannelCleared(CHANNEL));

        for (ClusterEvent event : events) {
            String json = mapper.writeValueAsString(event);

            assertThat(mapper.readValue(json, event.getClass())).isEqualTo(event);
        }
    }

    private static UserNotification notification(final NotificationAction action) {
        return new UserNotification(UUID.randomUUID(), NotificationSeverity.SUCCESS, "Library Sync Complete",
                "All books ready", Instant.parse("2026-12-15T10:00:00.123Z"), action);
    }
}
