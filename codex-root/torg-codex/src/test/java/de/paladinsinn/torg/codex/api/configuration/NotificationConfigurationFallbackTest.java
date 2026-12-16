/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.LibraryLoadCoordinator;
import de.paladinsinn.security.DriveThruLibrarySynchronizer;
import de.paladinsinn.security.LibrarySyncProperties;
import de.paladinsinn.security.LibrarySyncRegistry;
import de.paladinsinn.security.LibrarySyncSupport;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import de.paladinsinn.torg.codex.application.port.in.UserNotificationCommand;
import de.paladinsinn.torg.codex.application.port.in.UserNotificationRequested;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Fallbacks of the notification wiring (ADR-023, ADR-024): the event bridge ignores events without a target, and the
 * library synchronizer runs without observations and without the shared library cache when neither bean exists.
 */
class NotificationConfigurationFallbackTest {

    private final UserNotificationCommand command = mock(UserNotificationCommand.class);
    private final NotificationConfiguration.NotificationEventBridge bridge =
            new NotificationConfiguration.NotificationEventBridge(command);

    @Test
    void bridgeIgnoresAMissingEventAndAnEventWithoutTarget() {
        bridge.onNotificationRequested(null);
        bridge.onNotificationRequested(new UserNotificationRequested(null, null, "Title", "Message", null));

        verifyNoInteractions(command);
    }

    @Test
    void bridgeDispatchesAnEventWithTarget() {
        UserNotificationRequested event = UserNotificationRequested.info("channel-1", "Title", "Message");

        bridge.onNotificationRequested(event);

        verify(command).dispatch(event.target(), event.severity(), "Title", "Message", null);
    }

    @Test
    void synchronizerWithoutObservationRegistryAndCoordinatorUsesTheNoopRegistryAndNoCache() {
        DefaultListableBeanFactory noBeans = new DefaultListableBeanFactory();
        LibrarySyncProperties properties =
                new LibrarySyncProperties(Duration.ofSeconds(10), null, null, null, "pod-test");
        LibrarySyncSupport support = new LibrarySyncSupport(mock(ClusterEventPort.class),
                new LibrarySyncRegistry(properties.registryTtl(), Clock.systemUTC()), properties,
                mock(TaskScheduler.class), null, null);

        DriveThruLibrarySynchronizer synchronizer = new NotificationConfiguration().driveThruLibrarySynchronizer(
                mock(DriveThruRPGService.class), mock(CatalogReferenceQuery.class), new SyncTaskExecutor(),
                mock(ApplicationEventPublisher.class), noBeans.getBeanProvider(ObservationRegistry.class),
                noBeans.getBeanProvider(LibraryLoadCoordinator.class), support);

        assertThat(ReflectionTestUtils.getField(synchronizer, "observationRegistry")).isSameAs(ObservationRegistry.NOOP);
        assertThat(synchronizer.resolveCachedLibrary(ApiKeyFingerprint.of("reader-key"))).isEmpty();
    }
}
