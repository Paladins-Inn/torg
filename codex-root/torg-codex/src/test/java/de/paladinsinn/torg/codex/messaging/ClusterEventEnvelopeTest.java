/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.security.LibrarySyncState;
import de.paladinsinn.security.SyncStatus;
import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.codex.web.notification.NotificationChannelCleared;
import de.paladinsinn.torg.codex.web.notification.NotificationChannelRegistered;
import de.paladinsinn.torg.codex.web.notification.NotificationEnqueued;
import de.paladinsinn.torg.codex.web.notification.NotificationsAcknowledged;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeScanner;
import de.paladinsinn.torg.core.events.registry.EventTypeDescriptor;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/** The envelopes of the cluster events follow the event catalogue and keep the JSON of the former adapter. */
class ClusterEventEnvelopeTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    private static List<ClusterEvent> samples() {
        UserNotification notification = new UserNotification(UUID.randomUUID(), NotificationSeverity.INFO,
                "Library", "Loaded.", ClusterEventSamples.NOW, null);
        return List.of(ClusterEventSamples.state(), ClusterEventSamples.cancelRequested(),
                ClusterEventSamples.interrupted(), new NotificationEnqueued("channel-1", notification),
                new NotificationsAcknowledged("channel-1", Set.of(notification.id())),
                new NotificationChannelRegistered("channel-1"), new NotificationChannelCleared("channel-1"));
    }

    @Test
    void wrapsEveryCatalogueEventAndKeepsItsJson() {
        for (ClusterEvent event : samples()) {
            ClusterEventEnvelope envelope = ClusterEventEnvelope.wrap(event);

            assertThat(envelope.event()).isSameAs(event);
            assertThat(envelope.getClass().getSimpleName()).isEqualTo(event.getClass().getSimpleName() + "V1");
            byte[] json = mapper.writeValueAsBytes(envelope);
            assertThat(new String(json)).isEqualTo(new String(mapper.writeValueAsBytes(event)));
            assertThat(mapper.readValue(json, envelope.getClass())).isEqualTo(envelope);
        }
    }

    @Test
    void theProfileOfALibrarySyncStateIsAnAdditionThatOlderReplicasIgnore() {
        LibrarySyncState sample = ClusterEventSamples.state();
        UUID profile = UUID.randomUUID();
        LibrarySyncState state = new LibrarySyncState(sample.runId(), sample.fingerprint(), sample.channelId(),
                sample.owner(), sample.epoch(), sample.status(), sample.ownedCodexIds(), sample.customerId(),
                sample.sentAt(), profile);

        byte[] json = mapper.writeValueAsBytes(ClusterEventEnvelope.wrap(state));
        assertThat(new String(json)).contains("\"profileId\":\"" + profile + "\"");
        assertThat(mapper.readValue(json, LibrarySyncStateV1.class).event()).isEqualTo(state);

        // A replica of the previous release reads the state without the new field.
        PreviousLibrarySyncState previous = mapper.readValue(json, PreviousLibrarySyncState.class);
        assertThat(previous.runId()).isEqualTo(state.runId());
        assertThat(previous.ownedCodexIds()).isEqualTo(state.ownedCodexIds());

        // A state of a replica of the previous release names no profile.
        byte[] old = mapper.writeValueAsBytes(new PreviousLibrarySyncState(state.runId(), state.fingerprint(),
                state.channelId(), state.owner(), state.epoch(), state.status(), state.ownedCodexIds(),
                state.customerId(), state.sentAt()));
        assertThat(new String(old)).doesNotContain("profileId");
        assertThat(mapper.readValue(old, LibrarySyncStateV1.class).event()).isEqualTo(sample)
                .extracting(LibrarySyncState::profileId).isNull();
    }

    /** The shape of {@link LibrarySyncState} in the previous release, without the profile. */
    private record PreviousLibrarySyncState(UUID runId, ApiKeyFingerprint fingerprint, String channelId, String owner,
                                            long epoch, SyncStatus status, List<String> ownedCodexIds,
                                            String customerId, Instant sentAt) {
    }

    @Test
    void rejectsEventsOutsideOfTheCatalogueAndNull() {
        ClusterEvent foreign = new ClusterEvent() {
        };

        assertThatIllegalArgumentException().isThrownBy(() -> ClusterEventEnvelope.wrap(foreign))
                .withMessageContaining("no cluster event of the event catalogue");
        assertThatNullPointerException().isThrownBy(() -> new LibrarySyncStateV1(null)).withMessage("event");
        assertThatNullPointerException().isThrownBy(() -> new LibrarySyncCancelRequestedV1(null));
        assertThatNullPointerException().isThrownBy(() -> new LibrarySyncInterruptedV1(null));
        assertThatNullPointerException().isThrownBy(() -> new NotificationEnqueuedV1(null));
        assertThatNullPointerException().isThrownBy(() -> new NotificationsAcknowledgedV1(null));
        assertThatNullPointerException().isThrownBy(() -> new NotificationChannelRegisteredV1(null));
        assertThatNullPointerException().isThrownBy(() -> new NotificationChannelClearedV1(null));
    }

    @Test
    void typesAndRoutingKeysMatchTheEventCatalogue() {
        CloudEventTypeRegistry registry = new CloudEventTypeRegistry(CloudEventTypeScanner.scan(
                List.of("de.paladinsinn.torg.codex.messaging"), getClass().getClassLoader()));

        Map<String, String> routingKeys = registry.all().stream()
                .collect(Collectors.toMap(EventTypeDescriptor::type, EventTypeDescriptor::routingKey));
        assertThat(routingKeys).containsExactlyInAnyOrderEntriesOf(Map.of(
                "de.paladinsinn.torg.codex.cluster.library-sync-state.v1",
                "torg-codex.cluster.library-sync-state",
                "de.paladinsinn.torg.codex.cluster.library-sync-cancel-requested.v1",
                "torg-codex.cluster.library-sync-cancel-requested",
                "de.paladinsinn.torg.codex.cluster.library-sync-interrupted.v1",
                "torg-codex.cluster.library-sync-interrupted",
                "de.paladinsinn.torg.codex.cluster.notification-enqueued.v1",
                "torg-codex.cluster.notification-enqueued",
                "de.paladinsinn.torg.codex.cluster.notifications-acknowledged.v1",
                "torg-codex.cluster.notifications-acknowledged",
                "de.paladinsinn.torg.codex.cluster.notification-channel-registered.v1",
                "torg-codex.cluster.notification-channel-registered",
                "de.paladinsinn.torg.codex.cluster.notification-channel-cleared.v1",
                "torg-codex.cluster.notification-channel-cleared"));
        for (ClusterEvent event : samples()) {
            assertThat(registry.byClass(ClusterEventEnvelope.wrap(event).getClass())).isPresent();
        }
    }
}
