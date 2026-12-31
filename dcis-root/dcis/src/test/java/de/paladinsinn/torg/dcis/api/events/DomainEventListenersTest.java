/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileCreated;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRenamed;
import de.paladinsinn.torg.dcis.api.configuration.ArbitrationConfiguration;
import de.paladinsinn.torg.dcis.api.configuration.DomainEventConfiguration;
import de.paladinsinn.torg.core.events.api.EventSender;
import de.paladinsinn.torg.core.events.publisher.RemoteEventScope;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData;
import de.paladinsinn.torg.dcis.api.events.cloud.FactionCreatedV1;
import de.paladinsinn.torg.dcis.api.events.cloud.FactionDeletedV1;
import de.paladinsinn.torg.dcis.api.events.cloud.FactionUpdatedV1;
import de.paladinsinn.torg.dcis.api.events.cloud.MissionPublishedV1;
import de.paladinsinn.torg.dcis.api.events.cloud.UserProfileCreatedV1;
import de.paladinsinn.torg.dcis.api.events.cloud.UserProfileUpdatedV1;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.service.HistoryRecorder;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.FactionEvent;
import de.paladinsinn.torg.dcis.domain.event.MissionEvent;
import de.paladinsinn.torg.dcis.domain.event.UserProfileDataEvent;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * The listeners of the domain events with history (ADR-003, ADR-053): the history follows the change without preventing
 * it, only a legal entry stops it, and only the events of the catalogue are published.
 */
class DomainEventListenersTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-0000000000d1");
    private static final UUID ACTOR = UUID.fromString("90000000-0000-4000-8000-0000000000d2");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-27T10:15:30Z"), ZoneOffset.UTC);

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

    /** A writer without a database: it repeats without waiting. */
    private HistoryWriter writer() {
        return HistoryWriter.builder().transactions(TransactionOperations.withoutTransaction()).meters(meters)
                .toasts(toast -> { }).currentUser(profile -> false).executor(Runnable::run).pause(duration -> true)
                .nanoTime(() -> 0).build();
    }

    @Test
    void theHistoryListenerNeedsTheRecorderAndTheWriterAndCountsEveryKind() {
        HistoryRecorder recorder = mock(HistoryRecorder.class);
        assertThatNullPointerException().isThrownBy(() -> new HistoryEventListener(null, writer()));
        assertThatNullPointerException().isThrownBy(() -> new HistoryEventListener(recorder, null));

        assertThat(new HistoryEventListener(recorder, writer())).isNotNull();

        assertThat(meters.find(HistoryWriter.MISSING).counters()).extracting(counter -> counter.getId()
                .getTag(HistoryWriter.KIND)).hasSize(HistoryOwnerType.values().length)
                .contains("operative", "note-to-operative", "user-profile");
    }

    @Test
    void aLegalEntryNeedsTheTransactionOfItsChangeAndStopsItWithoutOne() {
        HistoryPersistencePort history = mock(HistoryPersistencePort.class);
        HistoryRecorder recorder = new HistoryRecorder(history, entry -> entry, (key, arguments) -> key, CLOCK);
        HistoryEventListener listener = new HistoryEventListener(recorder, writer());
        MissionEvent legal = new MissionEvent(DcisChange.UPDATED, Mission.builder().id(ID).build(), EventHistory.of(ACTOR,
                null, EventHistoryEntry.of(HistoryOwnerType.MISSION, ID, HistoryType.PRIVATE, "syn", false).asLegal()));

        assertThatThrownBy(() -> listener.on(legal)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(history);

        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            listener.on(legal);
            verify(history).append(any());
            when(history.append(any())).thenThrow(new IllegalStateException("synthetic failure"));
            assertThatThrownBy(() -> listener.on(legal)).isInstanceOf(LegalEntryNotWrittenException.class);
        } finally {
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    @Test
    void theCloudEventPublisherPublishesOnlyTheEventsOfTheCatalogue() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        CloudEventPublisher cloud = new CloudEventPublisher(publisher);

        cloud.on(new UserProfileDataEvent(DcisChange.UPDATED, UserProfile.builder().id(ID).build(), history()));
        cloud.on(missionEvent(DcisChange.NOTED));
        verifyNoInteractions(publisher);

        cloud.on(missionEvent(DcisChange.PUBLISHED));
        ArgumentCaptor<Object> published = ArgumentCaptor.forClass(Object.class);
        verify(publisher).publishEvent(published.capture());
        assertThat(published.getValue()).isInstanceOf(MissionPublishedV1.class);
        assertThatNullPointerException().isThrownBy(() -> new CloudEventPublisher(null));
    }

    @Test
    void aChangeOutsideTheRemoteScopeIsPublishedAndNeverSentDirectly() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        EventSender sender = mock(EventSender.class);
        CloudEventPublisher cloud = new CloudEventPublisher(publisher, sender);

        cloud.on(factionEvent(DcisChange.UPDATED));

        verify(publisher).publishEvent(any(FactionUpdatedV1.class));
        verifyNoInteractions(sender);
        assertThatNullPointerException().isThrownBy(() -> new CloudEventPublisher(publisher, null));
        assertThatNullPointerException().isThrownBy(() -> new CloudEventPublisher(null, sender));
    }

    @Test
    void aChangeCausedByAReceivedEventIsSentDirectlyAtOnceWithoutATransaction() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        EventSender sender = mock(EventSender.class);
        CloudEventPublisher cloud = new CloudEventPublisher(publisher, sender);

        RemoteEventScope.run(() -> {
            cloud.on(factionEvent(DcisChange.CREATED));
            cloud.on(factionEvent(DcisChange.NOTED));
        });

        verify(sender).send(any(FactionCreatedV1.class));
        verifyNoMoreInteractions(sender);
        verifyNoInteractions(publisher);
    }

    @Test
    void aChangeCausedByAReceivedEventIsSentOnceAfterTheCommitAndDroppedOnARollback() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        EventSender sender = mock(EventSender.class);
        CloudEventPublisher cloud = new CloudEventPublisher(publisher, sender);

        TransactionSynchronizationManager.initSynchronization();
        try {
            RemoteEventScope.run(() -> cloud.on(factionEvent(DcisChange.DELETED)));
            verifyNoInteractions(sender);
            List<TransactionSynchronization> committed = TransactionSynchronizationManager.getSynchronizations();
            assertThat(committed).hasSize(1);
            committed.forEach(TransactionSynchronization::afterCommit);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        verify(sender).send(any(FactionDeletedV1.class));

        TransactionSynchronizationManager.initSynchronization();
        try {
            RemoteEventScope.run(() -> cloud.on(factionEvent(DcisChange.UPDATED)));
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        verifyNoMoreInteractions(sender);
        verifyNoInteractions(publisher);
    }

    @Test
    void withoutASenderAChangeCausedByAReceivedEventIsPublishedLocally() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        CloudEventPublisher cloud = new CloudEventPublisher(publisher);

        RemoteEventScope.run(() -> cloud.onUserProfile(new UserProfileCreated(ID, "SYN Player", CLOCK.instant())));

        verify(publisher).publishEvent(new UserProfileCreatedV1(new EventData.UserProfileData(ID, "SYN Player")));
    }

    @Test
    void theWiringSendsAChangeCausedByAReceivedEventWithTheSenderOfTorgEvents() {
        List<Object> sent = new ArrayList<>();
        List<Object> local = new ArrayList<>();
        Received received = new Received();
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(HistoryPersistencePort.class, () -> mock(HistoryPersistencePort.class));
            context.registerBean(ProfileHistoryPersistencePort.class, () -> mock(ProfileHistoryPersistencePort.class));
            context.registerBean("dcisClock", Clock.class, () -> CLOCK);
            context.registerBean(HistoryWriter.class, this::writer);
            context.registerBean(EventSender.class, () -> sent::add);
            context.registerBean(Received.class, () -> received);
            context.register(ArbitrationConfiguration.class, DomainEventConfiguration.class);
            context.addApplicationListener((ApplicationEvent event) -> {
                if (event instanceof PayloadApplicationEvent<?> payload
                        && payload.getPayload() instanceof FactionUpdatedV1 faction) {
                    local.add(faction);
                }
            });
            context.refresh();

            DcisEventPort events = context.getBean(DcisEventPort.class);
            RemoteEventScope.run(() -> events.publish(factionEvent(DcisChange.UPDATED)));
            events.publish(missionEvent(DcisChange.PUBLISHED));
        }

        assertThat(sent).singleElement().isInstanceOf(FactionUpdatedV1.class);
        assertThat(local).as("never published a second time").isEmpty();
        assertThat(received.events).singleElement().isInstanceOf(MissionPublishedV1.class);
    }

    private static FactionEvent factionEvent(final DcisChange change) {
        return new FactionEvent(change, Faction.builder().id(ID).slug("syn-faction").name("SYN Faction").build(),
                EventHistory.of(null, null));
    }

    @Test
    void theCloudEventPublisherPublishesTheLifecycleOfTheUserProfilesButNotTheirRoles() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        CloudEventPublisher cloud = new CloudEventPublisher(publisher);
        UUID profile = UUID.fromString("90000000-0000-4000-8000-0000000000a9");

        cloud.onUserProfile(new UserProfileClosed(profile, java.util.Set.of(), null, CLOCK.instant()));
        verifyNoInteractions(publisher);

        cloud.onUserProfile(new UserProfileRenamed(profile, "SYN Renamed", profile, CLOCK.instant()));
        verify(publisher).publishEvent(new UserProfileUpdatedV1(new EventData.UserProfileData(profile,
                "SYN Renamed")));
    }

    @Test
    void theWiringPublishesTheCatalogueEventOfASharedProfileEvent() {
        UUID profile = UUID.fromString("90000000-0000-4000-8000-0000000000aa");
        ReceivedProfiles received = new ReceivedProfiles();
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(HistoryPersistencePort.class, () -> mock(HistoryPersistencePort.class));
            context.registerBean(ProfileHistoryPersistencePort.class, () -> mock(ProfileHistoryPersistencePort.class));
            context.registerBean("dcisClock", Clock.class, () -> CLOCK);
            context.registerBean(HistoryWriter.class, this::writer);
            context.registerBean(ReceivedProfiles.class, () -> received);
            context.register(ArbitrationConfiguration.class, DomainEventConfiguration.class);
            context.refresh();

            context.publishEvent(new UserProfileCreated(profile, "SYN Player", CLOCK.instant()));
        }

        assertThat(received.events).containsExactly(
                new UserProfileCreatedV1(new EventData.UserProfileData(profile, "SYN Player")));
    }

    @Test
    void theWiringWritesTheHistorySynchronouslyAndPublishesTheCatalogueEvent() {
        HistoryPersistencePort history = mock(HistoryPersistencePort.class);
        ProfileHistoryPersistencePort profiles = mock(ProfileHistoryPersistencePort.class);
        Thread publishing = Thread.currentThread();
        List<Thread> threads = new ArrayList<>();
        when(history.append(any())).thenAnswer(call -> {
            threads.add(Thread.currentThread());
            return call.getArgument(0);
        });
        Received received = new Received();
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(HistoryPersistencePort.class, () -> history);
            context.registerBean(ProfileHistoryPersistencePort.class, () -> profiles);
            context.registerBean("dcisClock", Clock.class, () -> CLOCK);
            context.registerBean(HistoryWriter.class, this::writer);
            context.registerBean(Received.class, () -> received);
            context.register(ArbitrationConfiguration.class, DomainEventConfiguration.class);
            context.refresh();

            context.getBean(DcisEventPort.class).publish(missionEvent(DcisChange.PUBLISHED));
            context.getBean(DcisEventPort.class).publish(new MissionEvent(DcisChange.UPDATED,
                    Mission.builder().id(ID).build(), EventHistory.of(ACTOR, null, EventHistoryEntry.of(
                            HistoryOwnerType.USER_PROFILE, ACTOR, HistoryType.PRIVATE, "history.owner.mission",
                            false))));
        }

        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(history).append(entry.capture());
        assertThat(entry.getValue().getData()).isEqualTo("Modified mission");
        assertThat(entry.getValue().getCreator()).isEqualTo(ACTOR);
        assertThat(threads).containsExactly(publishing);
        ArgumentCaptor<ProfileHistoryEvent> profile = ArgumentCaptor.forClass(ProfileHistoryEvent.class);
        verify(profiles).append(profile.capture());
        assertThat(profile.getValue().data()).isEqualTo("mission");
        assertThat(received.events).hasSize(2).first().isInstanceOf(MissionPublishedV1.class);
    }

    @Test
    void aFailingHistoryEntryNeverFailsTheUseCaseAndIsCounted() {
        HistoryPersistencePort history = mock(HistoryPersistencePort.class);
        when(history.append(any())).thenThrow(new IllegalStateException("synthetic failure"));
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(HistoryPersistencePort.class, () -> history);
            context.registerBean(ProfileHistoryPersistencePort.class, () -> mock(ProfileHistoryPersistencePort.class));
            context.registerBean("dcisClock", Clock.class, () -> CLOCK);
            context.registerBean(HistoryWriter.class, this::writer);
            context.register(ArbitrationConfiguration.class, DomainEventConfiguration.class);
            context.refresh();

            DcisEventPort events = context.getBean(DcisEventPort.class);
            assertThatCode(() -> events.publish(missionEvent(DcisChange.CREATED))).doesNotThrowAnyException();
        }
        assertThat(meters.counter(HistoryWriter.MISSING, HistoryWriter.KIND, "mission").count()).isEqualTo(1);
        verify(history, times(3)).append(any());
    }

    private static MissionEvent missionEvent(final DcisChange change) {
        return new MissionEvent(change, Mission.builder().id(ID).name("Syn Mission").build(), history());
    }

    private static EventHistory history() {
        return EventHistory.of(ACTOR, null, EventHistoryEntry.of(HistoryOwnerType.MISSION, ID, HistoryType.PUBLIC,
                "history.default.modified", true, HistoryOwnerType.MISSION));
    }

    /** Collects the published events of the user profiles. */
    static class ReceivedProfiles {
        private final List<Object> events = new ArrayList<>();

        @EventListener
        public void on(final UserProfileCreatedV1 event) {
            events.add(event);
        }
    }

    /** Collects the published events of the catalogue. */
    static class Received {
        private final List<Object> events = new ArrayList<>();

        @EventListener
        public void on(final MissionPublishedV1 event) {
            events.add(event);
        }

        @EventListener
        public void on(final de.paladinsinn.torg.dcis.api.events.cloud.MissionUpdatedV1 event) {
            events.add(event);
        }
    }
}
