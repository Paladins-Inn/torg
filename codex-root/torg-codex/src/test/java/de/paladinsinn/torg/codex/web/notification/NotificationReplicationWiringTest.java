/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.security.LibrarySyncState;
import de.paladinsinn.security.SyncStatus;
import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import de.paladinsinn.torg.codex.application.port.out.UserNotificationStorePort;
import jakarta.servlet.http.HttpSessionAttributeListener;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Wiring of the notifications across replicas (ADR-024, amendment 2026-12-15): the replicating store with its
 * {@code torg.codex.notifications.ttl} default, cluster events received from other replicas and the live library
 * sync indicator driven by the run registry.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class NotificationReplicationWiringTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private Environment environment;

    @Autowired
    private UserNotificationStorePort storePort;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private ClusterEventPort clusterEvents;

    @Autowired
    private WebNotificationSupport notificationSupport;

    @Autowired
    private SseNotificationBroadcaster broadcaster;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Test
    void storeIsReplicatedAndNotificationsExpireAfterTheDefaultHour() {
        String channelId = "ttl-" + UUID.randomUUID();
        UserNotification fresh = notification(Instant.now().minus(Duration.ofMinutes(59)));
        UserNotification stale = notification(Instant.now().minus(Duration.ofMinutes(61)));

        storePort.enqueue(channelId, fresh);
        storePort.enqueue(channelId, stale);

        assertThat(storePort).isInstanceOf(ReplicatingUserNotificationStore.class);
        assertThat(environment.getProperty("torg.codex.notifications.ttl", Duration.class))
                .isEqualTo(Duration.ofHours(1));
        assertThat(storePort.pending(channelId, 20)).containsExactly(fresh);
        storePort.clear(channelId);
    }

    @Test
    void clusterEventsFromOtherReplicasReachThisReplica() {
        String channelId = "remote-" + UUID.randomUUID();
        UserNotification notification = notification(Instant.now());

        eventPublisher.publishEvent(new NotificationEnqueued(channelId, notification));
        eventPublisher.publishEvent(new NotificationEnqueued(channelId, notification));
        eventPublisher.publishEvent(new NotificationChannelRegistered(channelId));
        assertThat(storePort.pending(channelId, 20)).containsExactly(notification);
        assertThat(storePort.authenticatedChannels()).contains(channelId);

        eventPublisher.publishEvent(new NotificationsAcknowledged(channelId, Set.of(notification.id())));
        assertThat(storePort.pending(channelId, 20)).isEmpty();

        eventPublisher.publishEvent(new NotificationChannelCleared(channelId));
        eventPublisher.publishEvent(new NotificationEnqueued(channelId, notification(Instant.now())));
        assertThat(storePort.pending(channelId, 20)).isEmpty();
        assertThat(storePort.authenticatedChannels()).doesNotContain(channelId);
    }

    @Test
    void librarySyncStatusChangesArePushedLiveWithoutSessionAttributeListener() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MockHttpServletRequest seed = new MockHttpServletRequest();
        seed.setSession(session);
        String channelId = notificationSupport.getOrCreateChannelId(seed, true);
        MockMvc reader = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
        MvcResult stream = reader.perform(get(WebNotificationSupport.CODEX_STREAM_ENDPOINT)
                .session(session).accept(MediaType.TEXT_EVENT_STREAM)).andReturn();
        UUID runId = UUID.randomUUID();

        clusterEvents.publish(state(runId, channelId, SyncStatus.RUNNING));
        clusterEvents.publish(state(runId, channelId, SyncStatus.COMPLETED));

        assertThat(stream.getResponse().getContentAsString())
                .contains("event:" + SseNotificationBroadcaster.SYNC_STATUS_EVENT)
                .contains("data-sync-state=\"running\"", "data-sync-state=\"updated\"");
        assertThat(context.getBeansOfType(LibrarySyncStatusListener.class)).hasSize(1);
        assertThat(context.getBeansOfType(HttpSessionAttributeListener.class).values())
                .noneMatch(listener -> listener.getClass().getPackageName().equals(getClass().getPackageName()));
        broadcaster.closeChannel(channelId);
        storePort.clear(channelId);
    }

    private static UserNotification notification(final Instant createdAt) {
        return new UserNotification(UUID.randomUUID(), NotificationSeverity.INFO, "Title", "Message", createdAt, null);
    }

    private static LibrarySyncState state(final UUID runId, final String channelId, final SyncStatus status) {
        return new LibrarySyncState(runId, ApiKeyFingerprint.of("wiring-key-" + runId), channelId, "replica-a", 1L,
                status, List.of(), null, Instant.now());
    }
}
