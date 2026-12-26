/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.DriveThruLibraryBatch;
import de.paladinsinn.drivethru.DriveThruLibrarySnapshot;
import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.LibraryBatchListener;
import de.paladinsinn.drivethru.LibraryLoadCoordinator;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import de.paladinsinn.torg.codex.application.port.in.NotificationAction;
import de.paladinsinn.torg.codex.application.port.in.NotificationActionKind;
import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.NotificationTarget;
import de.paladinsinn.torg.codex.application.port.in.UserNotificationRequested;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.stubbing.Answer;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;

import static de.paladinsinn.security.SecurityTestFixtures.AYSLE;
import static de.paladinsinn.security.SecurityTestFixtures.CORE;
import static de.paladinsinn.security.SecurityTestFixtures.CUSTOMER_ID;
import static de.paladinsinn.security.SecurityTestFixtures.NILE;
import static de.paladinsinn.security.SecurityTestFixtures.names;
import static de.paladinsinn.security.SecurityTestFixtures.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DriveThruLibrarySynchronizer} with the distributed library sync (ADR-023,
 * ADR-024): the worker never touches an {@code HttpSession}; it reports its run as
 * {@link LibrarySyncState} cluster events (the start, heartbeats with every codex id found so far, exactly one final
 * state), stops on cancel requests and silently on newer epochs. Sessions take the state over in a request through
 * {@link LibrarySyncMergeFilter}, which several tests run to prove the effect on the session. The worker runs on a
 * {@link SyncTaskExecutor} and the tests fire the heartbeat captured from the scheduler, so every assertion is
 * deterministic.
 */
class DriveThruLibrarySynchronizerTest {

    private static final String CHANNEL = "channel-1";
    private static final String REPLICA = "pod-b";
    private static final String SMALLER_REPLICA = "pod-a";
    private static final String CONTEXT_KEY = HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;
    private static final ApiKeyFingerprint FINGERPRINT = ApiKeyFingerprint.of("secret-api-key");
    private static final ApiKeyFingerprint OTHER_FINGERPRINT = ApiKeyFingerprint.of("other-api-key");
    private static final Instant NOW = Instant.parse("2026-12-12T10:00:00Z");
    private static final long NOW_MILLIS = NOW.toEpochMilli();
    private static final Duration HEARTBEAT = Duration.ofSeconds(10);
    private static final Duration SHORT_HEARTBEAT = Duration.ofMillis(5);
    private static final Duration SHORT_STALE = Duration.ofMillis(20);
    private static final long EPOCH_AHEAD_MILLIS = 5_000L;
    private static final long RESTART_WAIT_NANOS = Duration.ofSeconds(5).toNanos();
    private static final long PARK_NANOS = Duration.ofMillis(5).toNanos();
    private static final int CORE_PRODUCT = 101;
    private static final int AYSLE_PRODUCT = 202;
    private static final int NILE_PRODUCT = 303;
    private static final int UNKNOWN_PRODUCT = 404;
    private static final int LISTENER_ARGUMENT = 2;
    private static final int VALIDATOR_ARGUMENT = 3;
    private static final Map<Integer, String> CATALOG = Map.of(
            CORE_PRODUCT, CORE, AYSLE_PRODUCT, AYSLE, NILE_PRODUCT, NILE);

    private final DriveThruRPGService driveThruRPGService = mock(DriveThruRPGService.class);
    private final CatalogReferenceQuery catalogReferenceQuery = mock(CatalogReferenceQuery.class);
    private final LibraryLoadCoordinator coordinator = mock(LibraryLoadCoordinator.class);
    private final List<Object> events = new ArrayList<>();
    private final List<ClusterEvent> clusterEvents = new ArrayList<>();
    private final List<Runnable> heartbeats = new ArrayList<>();
    private final SecurityObservationRecorder recorder = new SecurityObservationRecorder();
    private final LibrarySyncRegistryTest.MutableClock clock = new LibrarySyncRegistryTest.MutableClock(NOW);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final ScheduledFuture<?> heartbeatFuture = mock(ScheduledFuture.class);
    private final LibrarySyncMetrics metrics = mock(LibrarySyncMetrics.class);
    private final UUID generation = UUID.randomUUID();
    private final MockHttpSession session = new MockHttpSession();
    private final GenerationAwareSecurityContextRepository contextRepository =
            new GenerationAwareSecurityContextRepository();
    private LibrarySyncProperties properties = new LibrarySyncProperties(HEARTBEAT, null, null, null, REPLICA);
    private LibrarySyncRegistry registry;
    private boolean deliverToRegistry = true;
    private RuntimeException publishFailure;
    private DriveThruLibrarySynchronizer subject;

    @BeforeEach
    void setUp() {
        registry = spy(new LibrarySyncRegistry(properties.registryTtl(), clock));
        doAnswer(invocation -> {
            heartbeats.add(invocation.getArgument(0));
            return heartbeatFuture;
        }).when(scheduler).scheduleAtFixedRate(any(Runnable.class), any(Instant.class), any(Duration.class));
        subject = synchronizer(new SyncTaskExecutor());
        when(catalogReferenceQuery.findPublicationsByProductIds(anySet())).thenAnswer(invocation -> {
            Set<Integer> ids = invocation.getArgument(0);
            List<CatalogPublicationReference> references = new ArrayList<>();
            ids.stream().sorted().filter(CATALOG::containsKey).forEach(id -> {
                references.add(reference(CATALOG.get(id)));
                references.add(reference(CATALOG.get(id)));
            });
            return references;
        });
    }

    @AfterEach
    void verifyNoSecurityContextLeak() {
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        SecurityContextHolder.clearContext();
    }

    @Test
    void constructorRequiresCollaboratorsAndDefaultsTheObservationRegistry() throws NoValidTokenException {
        LibrarySyncSupport support = support();
        TaskExecutor executor = new SyncTaskExecutor();
        assertThatThrownBy(() -> new DriveThruLibrarySynchronizer(null, catalogReferenceQuery, executor,
                events::add, recorder.registry(), support)).hasMessage("driveThruRPGService");
        assertThatThrownBy(() -> new DriveThruLibrarySynchronizer(driveThruRPGService, null, executor,
                events::add, recorder.registry(), support)).hasMessage("catalogReferenceQuery");
        assertThatThrownBy(() -> new DriveThruLibrarySynchronizer(driveThruRPGService, catalogReferenceQuery, null,
                events::add, recorder.registry(), support)).hasMessage("syncExecutor");
        assertThatThrownBy(() -> new DriveThruLibrarySynchronizer(driveThruRPGService, catalogReferenceQuery,
                executor, events::add, recorder.registry(), null)).hasMessage("support");

        streamAnswer(invocation -> DriveThruLibrarySnapshot.of(List.of(), null, NOW));
        new DriveThruLibrarySynchronizer(driveThruRPGService, catalogReferenceQuery, executor, events::add, null,
                support).startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(lastState().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(recorder.stopped()).isEmpty();
    }

    @Test
    void cachedLibraryIsResolvedOnlyWithCoordinatorAndFingerprint() {
        assertThat(subject.resolveCachedLibrary(FINGERPRINT)).isEmpty();

        subject.setLibraryLoadCoordinator(coordinator);
        when(coordinator.findCached(FINGERPRINT)).thenReturn(Optional.of(
                DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT, AYSLE_PRODUCT, UNKNOWN_PRODUCT), CUSTOMER_ID, NOW)));
        when(coordinator.findCached(OTHER_FINGERPRINT)).thenReturn(Optional.empty());

        assertThat(subject.resolveCachedLibrary(null)).isEmpty();
        assertThat(subject.resolveCachedLibrary(OTHER_FINGERPRINT)).isEmpty();
        assertThat(subject.resolveCachedLibrary(FINGERPRINT)).contains(
                new DriveThruLibrarySynchronizer.CachedLibraryResolution(List.of(CORE, AYSLE), CUSTOMER_ID));
    }

    @Test
    void emptyCachedLibraryResolvesWithoutCatalogLookup() {
        subject.setLibraryLoadCoordinator(coordinator);
        when(coordinator.findCached(FINGERPRINT)).thenReturn(Optional.of(DriveThruLibrarySnapshot.of(List.of(), null, NOW)));

        assertThat(subject.resolveCachedLibrary(FINGERPRINT))
                .contains(new DriveThruLibrarySynchronizer.CachedLibraryResolution(List.of(), null));
        verifyNoInteractions(catalogReferenceQuery);
    }

    @Test
    void cachedReadyNotificationRequiresChannelAndPublisher() {
        subject.notifyCachedReady(null);
        subject.notifyCachedReady("  ");
        new DriveThruLibrarySynchronizer(driveThruRPGService, catalogReferenceQuery, new SyncTaskExecutor(), null,
                recorder.registry(), support()).notifyCachedReady(CHANNEL);
        assertThat(events).isEmpty();

        subject.notifyCachedReady(CHANNEL);

        assertThat(events).containsExactly(UserNotificationRequested.success(CHANNEL,
                DriveThruLibrarySynchronizer.PUBLICATIONS_READY_TITLE,
                DriveThruLibrarySynchronizer.PUBLICATIONS_READY_MESSAGE, null));
    }

    @Test
    void storedKeyFailureToastNamesNeitherTheKeyNorTheFailure() {
        subject.notifyStoredKeyFailed(null, true);
        assertThat(events).isEmpty();

        subject.notifyStoredKeyFailed(CHANNEL, true);
        subject.notifyStoredKeyFailed(CHANNEL, false);

        assertThat(events).containsExactly(
                UserNotificationRequested.error(CHANNEL, DriveThruLibrarySynchronizer.STORED_KEY_FAILED_TITLE,
                        DriveThruLibrarySynchronizer.STORED_KEY_REJECTED_MESSAGE, null),
                UserNotificationRequested.error(CHANNEL, DriveThruLibrarySynchronizer.STORED_KEY_FAILED_TITLE,
                        DriveThruLibrarySynchronizer.STORED_KEY_UNAVAILABLE_MESSAGE, null));
    }

    @Test
    void manualReloadAndCancelKeepTheKindOfAnotherReaderSignIn() {
        List<Runnable> queued = new ArrayList<>();
        subject = synchronizer(queued::add);
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);
        session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(new TestReaderAuthentication(
                new DriveThruUserDetails(token(null), List.of(CORE)))));
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                DriveThruSessionSyncState.idle(generation, NOW).withStatus(SyncStatus.COMPLETED));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);

        assertThat(subject.startManualReload(session, CHANNEL, contextRepository, request,
                new MockHttpServletResponse())).isTrue();
        SecurityContextHolder.clearContext();

        assertThat(sessionAuthentication()).isInstanceOf(TestReaderAuthentication.class);
        assertThat(names(sessionAuthentication().getAuthorities())).containsExactly("SSO", "ROLE_core-rulebook");
        assertThat(sessionState().status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(queued).hasSize(1);

        assertThat(subject.cancelFromSession(session, CHANNEL, contextRepository, request,
                new MockHttpServletResponse())).isTrue();
        SecurityContextHolder.clearContext();

        assertThat(sessionAuthentication()).isInstanceOf(TestReaderAuthentication.class);
        assertThat(names(sessionAuthentication().getAuthorities())).containsExactly("SSO");
        assertThat(sessionState().status()).isEqualTo(SyncStatus.CANCELLED);
    }

    @Test
    void startInitialSyncRequiresSessionIdentity() {
        DrivethruToken token = token(null);
        assertThatThrownBy(() -> subject.startRun(null, CHANNEL, FINGERPRINT, token))
                .isInstanceOf(NullPointerException.class).hasMessage("runId");
        assertThatThrownBy(() -> subject.startRun(generation, CHANNEL, null, token))
                .isInstanceOf(NullPointerException.class).hasMessage("fingerprint");
        assertThatThrownBy(() -> subject.startRun(generation, CHANNEL, FINGERPRINT, null))
                .isInstanceOf(NullPointerException.class).hasMessage("sessionToken");
        assertThat(events).isEmpty();
        assertThat(clusterEvents).isEmpty();
    }

    @Test
    void streamedBatchesProgressivelyExpandOwnershipAndCompleteGeneration() throws NoValidTokenException {
        DrivethruToken sessionToken = token(null);
        List<List<String>> publishedPerBatch = new ArrayList<>();
        when(driveThruRPGService.streamOwnedProductBatches(any(), any())).thenAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT, UNKNOWN_PRODUCT), null));
            heartbeat();
            publishedPerBatch.add(lastState().ownedCodexIds());
            listener.onBatch(new DriveThruLibraryBatch(2, List.of(AYSLE_PRODUCT, CORE_PRODUCT), CUSTOMER_ID));
            heartbeat();
            publishedPerBatch.add(lastState().ownedCodexIds());
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT, AYSLE_PRODUCT), CUSTOMER_ID, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, sessionToken);

        LibrarySyncState started = states().getFirst();
        assertThat(started.status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(started.ownedCodexIds()).isEmpty();
        assertThat(started.owner()).isEqualTo(REPLICA);
        assertThat(started.epoch()).isEqualTo(NOW_MILLIS);
        assertThat(started.channelId()).isEqualTo(CHANNEL);
        assertThat(started.fingerprint()).isEqualTo(FINGERPRINT);
        assertThat(publishedPerBatch).containsExactly(List.of(CORE), List.of(CORE, AYSLE));
        assertThat(states()).extracting(LibrarySyncState::customerId)
                .containsExactly(null, null, CUSTOMER_ID, CUSTOMER_ID);
        LibrarySyncState completed = lastState();
        assertThat(completed.status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(completed.ownedCodexIds()).containsExactly(CORE, AYSLE);
        assertThat(completed.customerId()).isEqualTo(CUSTOMER_ID);
        assertThat(run().status()).isEqualTo(SyncStatus.COMPLETED);
        ArgumentCaptor<DrivethruToken> workerToken = ArgumentCaptor.forClass(DrivethruToken.class);
        verify(driveThruRPGService).streamOwnedProductBatches(workerToken.capture(), any());
        assertThat(workerToken.getValue()).isNotSameAs(sessionToken);
        assertThat(workerToken.getValue().getSubject()).isEqualTo(sessionToken.getSubject());
        verify(scheduler).scheduleAtFixedRate(any(Runnable.class), eq(NOW.plus(HEARTBEAT)), eq(HEARTBEAT));
        verify(heartbeatFuture).cancel(false);
        InOrder order = inOrder(metrics);
        order.verify(metrics).workerStarted();
        order.verify(metrics).ended(LibrarySyncMetrics.SUCCESS);
        order.verify(metrics).workerStopped();
        assertThat(events).containsExactly(
                startedEvent(),
                UserNotificationRequested.success(CHANNEL,
                        DriveThruLibrarySynchronizer.SYNC_COMPLETE_TITLE, DriveThruLibrarySynchronizer.SYNC_COMPLETE_MESSAGE,
                        NotificationAction.reloadCurrentPage("Reload page")));
        assertThat(recorder.lastOutcome()).isEqualTo("success");
    }

    @Test
    void mergedSessionTakesOverEveryPublishedBatchAndTheCompletion() throws NoValidTokenException, ServletException,
            IOException {
        activeSession();
        LibrarySyncMergeFilter filter = mergeFilter();
        List<List<String>> sessionPerBatch = new ArrayList<>();
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), null));
            sessionPerBatch.add(names(requestAuthentication(filter).getAuthorities()));
            heartbeat();
            sessionPerBatch.add(names(requestAuthentication(filter).getAuthorities()));
            listener.onBatch(new DriveThruLibraryBatch(2, List.of(AYSLE_PRODUCT), CUSTOMER_ID));
            heartbeat();
            sessionPerBatch.add(names(requestAuthentication(filter).getAuthorities()));
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT, AYSLE_PRODUCT), CUSTOMER_ID, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));
        Authentication completed = requestAuthentication(filter);

        assertThat(sessionPerBatch).containsExactly(
                List.of("ROLE_DRIVETHRU_USER"),
                List.of("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook"),
                List.of("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-aysle"));
        assertThat(names(completed.getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-aysle");
        assertThat(((DriveThruUserDetails) completed.getPrincipal()).getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(sessionState().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(sessionState().syncGenerationId()).isEqualTo(generation);
    }

    @Test
    void knownCustomerIdIsKeptAndEmptyBatchesSkipCatalog() throws NoValidTokenException {
        when(driveThruRPGService.streamOwnedProductBatches(any(), any())).thenAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(), "batch-customer"));
            return DriveThruLibrarySnapshot.of(List.of(), "snapshot-customer", NOW);
        });

        subject.startRun(generation, null, FINGERPRINT, token("own-customer"));

        assertThat(states()).extracting(LibrarySyncState::customerId).containsOnly("own-customer");
        assertThat(lastState().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(lastState().ownedCodexIds()).isEmpty();
        assertThat(lastState().channelId()).isNull();
        assertThat(events).isEmpty();
        verifyNoInteractions(catalogReferenceQuery);
    }

    @Test
    void missingCustomerIdStaysUnknownWhenUpstreamHasNone() throws NoValidTokenException {
        when(driveThruRPGService.streamOwnedProductBatches(any(), any())).thenAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(NILE_PRODUCT), null));
            return DriveThruLibrarySnapshot.of(List.of(NILE_PRODUCT), null, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(lastState().customerId()).isNull();
        assertThat(lastState().ownedCodexIds()).containsExactly(NILE);
    }

    @Test
    void coordinatorReloadValidatesGenerationBeforeCommit() throws NoValidTokenException {
        subject.setLibraryLoadCoordinator(coordinator);
        DrivethruToken sessionToken = token(CUSTOMER_ID);
        when(coordinator.reloadCoordinated(eq(FINGERPRINT), any(), any(), any())).thenAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(LISTENER_ARGUMENT);
            Runnable preCommitValidator = invocation.getArgument(VALIDATOR_ARGUMENT);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(AYSLE_PRODUCT), CUSTOMER_ID));
            preCommitValidator.run();
            return DriveThruLibrarySnapshot.of(List.of(AYSLE_PRODUCT), CUSTOMER_ID, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, sessionToken);

        assertThat(lastState().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(lastState().ownedCodexIds()).containsExactly(AYSLE);
        verify(driveThruRPGService, never()).streamOwnedProductBatches(any(), any());
    }

    @Test
    void coordinatorPreCommitValidatorDetachesSupersededGeneration() throws NoValidTokenException {
        subject.setLibraryLoadCoordinator(coordinator);
        when(coordinator.reloadCoordinated(eq(FINGERPRINT), any(), any(), any())).thenAnswer(invocation -> {
            takeOver(generation, NOW_MILLIS + 1, SMALLER_REPLICA);
            Runnable preCommitValidator = invocation.getArgument(VALIDATOR_ARGUMENT);
            preCommitValidator.run();
            return DriveThruLibrarySnapshot.of(List.of(), null, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(run().owner()).isEqualTo(SMALLER_REPLICA);
        assertThat(run().status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(states()).extracting(LibrarySyncState::owner).containsExactly(REPLICA, SMALLER_REPLICA);
        assertThat(recorder.lastOutcome()).isEqualTo("superseded");
        assertThat(events).containsExactly(startedEvent());
        verify(metrics, never()).ended(any());
        verify(metrics).workerStopped();
    }

    @Test
    void inactiveGenerationNeverStartsStreaming() throws NoValidTokenException {
        List<Runnable> queued = new ArrayList<>();
        subject = synchronizer(queued::add);
        List<UUID> runIds = List.of(UUID.randomUUID(), UUID.randomUUID());
        subject.startRun(runIds.get(0), CHANNEL, FINGERPRINT, token(null));
        takeOver(runIds.get(0), NOW_MILLIS + 1, REPLICA);
        queued.removeFirst().run();
        assertThat(recorder.lastOutcome()).as("newer epoch").isEqualTo("superseded");

        subject.startRun(runIds.get(1), CHANNEL, FINGERPRINT, token(null));
        takeOver(runIds.get(1), NOW_MILLIS, SMALLER_REPLICA);
        queued.removeFirst().run();
        assertThat(recorder.lastOutcome()).as("same epoch, smaller replica id").isEqualTo("superseded");

        verify(driveThruRPGService, never()).streamOwnedProductBatches(any(), any());
        verify(metrics, never()).ended(any());
        assertThat(events).hasSize(runIds.size()).allMatch(startedEvent()::equals);
    }

    @Test
    void cancelRequestedBeforeTheWorkerStartsIsConfirmedWithoutStreaming() throws NoValidTokenException {
        List<Runnable> queued = new ArrayList<>();
        subject = synchronizer(queued::add);
        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));
        subject.cancelRun(generation, FINGERPRINT, CHANNEL);

        queued.removeFirst().run();

        assertThat(run().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(lastState().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(recorder.lastOutcome()).isEqualTo("cancelled");
        verify(metrics).ended(LibrarySyncMetrics.CANCELLED);
        verify(driveThruRPGService, never()).streamOwnedProductBatches(any(), any());
        assertThat(events).containsExactly(startedEvent(), cancelRequestedEvent(), cancelledEvent());
    }

    @Test
    void newerGenerationDuringStreamingStopsBatchApplication() throws NoValidTokenException {
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            takeOver(generation, NOW_MILLIS + 1, SMALLER_REPLICA);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), null));
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), null, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(run().owner()).isEqualTo(SMALLER_REPLICA);
        assertThat(run().ownedCodexIds()).isEmpty();
        assertThat(states()).noneMatch(state -> state.ownedCodexIds().contains(CORE));
        assertThat(recorder.lastOutcome()).isEqualTo("superseded");
        assertThat(events).containsExactly(startedEvent());
    }

    @Test
    void generationSupersededAfterLastBatchIsNotCompleted() throws NoValidTokenException {
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), null));
            takeOver(generation, NOW_MILLIS, SMALLER_REPLICA);
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), null, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(run().status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(run().owner()).isEqualTo(SMALLER_REPLICA);
        assertThat(states()).noneMatch(state -> state.status() == SyncStatus.COMPLETED);
        assertThat(recorder.lastOutcome()).isEqualTo("superseded");
        assertThat(events).containsExactly(startedEvent());
    }

    @Test
    void batchRequiresDriveThruAuthenticationInSession() throws NoValidTokenException, ServletException,
            IOException {
        LibrarySyncMergeFilter filter = mergeFilter();
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), null));
            heartbeat();
            request(filter);
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), null, NOW);
        });

        for (Object context : foreignContexts()) {
            UUID runId = UUID.randomUUID();
            activeSession(runId);
            session.setAttribute(CONTEXT_KEY, context);

            subject.startRun(runId, CHANNEL, FINGERPRINT, token(null));

            assertThat(session.getAttribute(CONTEXT_KEY)).isSameAs(context);
            assertThat(sessionState().status()).isEqualTo(SyncStatus.RUNNING);
            assertThat(sessionState().appliedBatches()).isZero();
            assertThat(registry.find(runId).orElseThrow().ownedCodexIds()).containsExactly(CORE);
        }
    }

    @Test
    void completionWithoutDriveThruAuthenticationLeavesTheSessionUntouched() throws NoValidTokenException,
            ServletException, IOException {
        streamAnswer(invocation -> DriveThruLibrarySnapshot.of(List.of(), CUSTOMER_ID, NOW));
        LibrarySyncMergeFilter filter = mergeFilter();

        for (Object context : foreignContexts()) {
            UUID runId = UUID.randomUUID();
            activeSession(runId);
            session.setAttribute(CONTEXT_KEY, context);

            subject.startRun(runId, CHANNEL, FINGERPRINT, token(null));
            request(filter);

            assertThat(session.getAttribute(CONTEXT_KEY)).isSameAs(context);
            assertThat(sessionState().status()).isEqualTo(SyncStatus.RUNNING);
            assertThat(registry.find(runId).orElseThrow().status()).isEqualTo(SyncStatus.COMPLETED);
            assertThat(recorder.lastOutcome()).isEqualTo("success");
        }
    }

    @Test
    void expiredTokenRequiresReauthentication() throws NoValidTokenException {
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), null));
            throw new NoValidTokenException();
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(lastState().status()).isEqualTo(SyncStatus.REAUTH_REQUIRED);
        assertThat(lastState().ownedCodexIds()).as("publications found so far stay").containsExactly(CORE);
        assertThat(run().status()).isEqualTo(SyncStatus.REAUTH_REQUIRED);
        assertThat(events).containsExactly(startedEvent(), UserNotificationRequested.error(CHANNEL,
                DriveThruLibrarySynchronizer.REAUTH_REQUIRED_TITLE, DriveThruLibrarySynchronizer.REAUTH_REQUIRED_MESSAGE,
                NotificationAction.navigateUrl("Sign in again", "/login")));
        UserNotificationRequested reauth = (UserNotificationRequested) events.get(1);
        assertThat(reauth.severity()).isEqualTo(NotificationSeverity.ERROR);
        assertThat(reauth.target()).isEqualTo(new NotificationTarget.SessionChannel(CHANNEL));
        assertThat(reauth.action().kind()).isEqualTo(NotificationActionKind.NAVIGATE_URL);
        assertThat(recorder.lastOutcome()).isEqualTo("reauth-required");
        assertThat(recorder.lastError()).hasMessage("DriveThruRPG library sync reauth-required").hasNoCause();
        verify(metrics).ended(LibrarySyncMetrics.REAUTH_REQUIRED);
    }

    @Test
    void expiredTokenAfterLogoutIsIgnored() throws NoValidTokenException, ServletException, IOException {
        activeSession(CORE);
        streamAnswer(invocation -> {
            MockHttpServletRequest logout = new MockHttpServletRequest();
            logout.setSession(session);
            contextRepository.markLoggedOut(logout);
            session.removeAttribute(CONTEXT_KEY);
            throw new NoValidTokenException();
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));
        request(mergeFilter());

        assertThat(run().status())
                .as("sign-out never ends a run (ADR-023)")
                .isEqualTo(SyncStatus.REAUTH_REQUIRED);
        assertThat(session.getAttribute(CONTEXT_KEY)).as("the signed-out session is not resurrected").isNull();
        assertThat(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isNull();
        assertThat(session.getAttribute(DriveThruSessionSyncState.LOGGED_OUT_KEY)).isEqualTo(Boolean.TRUE);
    }

    @Test
    void upstreamFailureMarksGenerationFailed() throws NoValidTokenException {
        when(driveThruRPGService.streamOwnedProductBatches(any(), any()))
                .thenThrow(new IllegalArgumentException("upstream broke"));

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(lastState().status()).isEqualTo(SyncStatus.FAILED);
        assertThat(run().status()).isEqualTo(SyncStatus.FAILED);
        assertThat(events).containsExactly(startedEvent(), failedEvent());
        assertThat(recorder.lastOutcome()).isEqualTo("error");
        assertThat(recorder.lastError()).hasMessage("DriveThruRPG library sync error").hasNoCause();
        verify(metrics).ended(LibrarySyncMetrics.FAILED);
        verify(heartbeatFuture).cancel(false);
        verify(metrics).workerStopped();
    }

    @Test
    void incompleteLibraryCompletesWithWhatWasFoundAndAsksToSignInAgain() throws NoValidTokenException {
        // ADR-023: pages DriveThruRPG did not deliver end the run as completed, not as failed.
        when(driveThruRPGService.streamOwnedProductBatches(any(), any())).thenAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), CUSTOMER_ID));
            heartbeat();
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), CUSTOMER_ID, NOW, false);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        LibrarySyncState completed = lastState();
        assertThat(completed.status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(completed.ownedCodexIds()).containsExactly(CORE);
        assertThat(run().status()).isEqualTo(SyncStatus.COMPLETED);
        verify(metrics).ended(LibrarySyncMetrics.INCOMPLETE);
        verify(metrics, never()).ended(LibrarySyncMetrics.SUCCESS);
        verify(heartbeatFuture).cancel(false);
        assertThat(events).containsExactly(startedEvent(), UserNotificationRequested.warning(CHANNEL,
                DriveThruLibrarySynchronizer.SYNC_INCOMPLETE_TITLE, DriveThruLibrarySynchronizer.SYNC_INCOMPLETE_MESSAGE,
                NotificationAction.reloadCurrentPage("Reload page")));
        assertThat(recorder.lastOutcome()).isEqualTo("incomplete");
    }

    @Test
    void upstreamFailureAfterSupersessionOrInvalidationIsIgnored() throws NoValidTokenException {
        streamAnswer(invocation -> {
            takeOver(generation, NOW_MILLIS + 1, SMALLER_REPLICA);
            throw new IllegalArgumentException("upstream broke");
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(run().owner()).isEqualTo(SMALLER_REPLICA);
        assertThat(run().status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(states()).noneMatch(state -> state.status() == SyncStatus.FAILED);
        assertThat(recorder.lastOutcome()).isEqualTo("superseded");

        UUID cancelled = UUID.randomUUID();
        streamAnswer(invocation -> {
            subject.cancelRun(cancelled, FINGERPRINT, CHANNEL);
            throw new IllegalArgumentException("upstream broke");
        });

        subject.startRun(cancelled, CHANNEL, FINGERPRINT, token(null));

        assertThat(registry.find(cancelled).orElseThrow().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(recorder.lastOutcome()).isEqualTo("cancelled");
        assertThat(events).containsExactly(startedEvent(), startedEvent(), cancelRequestedEvent(), cancelledEvent());
        verify(metrics, never()).ended(LibrarySyncMetrics.FAILED);
        verify(metrics).ended(LibrarySyncMetrics.CANCELLED);
    }

    @Test
    void expiredTokenOfASupersededOrCancelledRunIsNoReauthentication() throws NoValidTokenException {
        streamAnswer(invocation -> {
            takeOver(generation, NOW_MILLIS + 1, SMALLER_REPLICA);
            throw new NoValidTokenException();
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(recorder.lastOutcome()).isEqualTo("superseded");

        UUID cancelled = UUID.randomUUID();
        streamAnswer(invocation -> {
            subject.cancelRun(cancelled, FINGERPRINT, CHANNEL);
            throw new NoValidTokenException();
        });

        subject.startRun(cancelled, CHANNEL, FINGERPRINT, token(null));

        assertThat(registry.find(cancelled).orElseThrow().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(recorder.lastOutcome()).isEqualTo("cancelled");
        assertThat(states()).noneMatch(state -> state.status() == SyncStatus.REAUTH_REQUIRED);
        verify(metrics, never()).ended(LibrarySyncMetrics.REAUTH_REQUIRED);
    }

    @Test
    void illegalStateDuringStreamingIsAnOrdinaryFailure() throws NoValidTokenException {
        when(driveThruRPGService.streamOwnedProductBatches(any(), any()))
                .thenThrow(new IllegalStateException("session gone"));

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(run().status())
                .as("the worker holds no session, so an IllegalStateException is an ordinary failure")
                .isEqualTo(SyncStatus.FAILED);
        assertThat(recorder.lastOutcome()).isEqualTo("error");
        assertThat(events).containsExactly(startedEvent(), failedEvent());
    }

    @Test
    void invalidatedSessionNeverStopsTheRun() throws NoValidTokenException, ServletException, IOException {
        activeSession();
        session.invalidate();
        streamAnswer(invocation -> DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), null, NOW));

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(run().status())
                .as("an invalidated session never stops the run (ADR-023)")
                .isEqualTo(SyncStatus.COMPLETED);
        MockHttpServletRequest late = new MockHttpServletRequest();
        late.setSession(session);
        mergeFilter().doFilter(late, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(late.getSession(false)).isNull();
    }

    @Test
    void sessionInvalidatedDuringCatalogLookupNeverStopsTheRun() throws NoValidTokenException {
        activeSession();
        when(catalogReferenceQuery.findPublicationsByProductIds(anySet())).thenAnswer(invocation -> {
            session.invalidate();
            return List.of(reference(CORE));
        });
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), null));
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), null, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(session.isInvalid()).isTrue();
        assertThat(lastState().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(lastState().ownedCodexIds()).containsExactly(CORE);
        assertThat(recorder.lastOutcome()).isEqualTo("success");
    }

    @Test
    void rejectedTaskMarksActiveGenerationFailed() {
        subject = synchronizer(task -> {
            throw new TaskRejectedException("executor saturated");
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(lastState().status()).isEqualTo(SyncStatus.FAILED);
        assertThat(run().status()).isEqualTo(SyncStatus.FAILED);
        assertThat(events).containsExactly(startedEvent(), failedEvent());
        verify(metrics).ended(LibrarySyncMetrics.REJECTED);
        verify(metrics, never()).workerStarted();
        verifyNoInteractions(driveThruRPGService);
    }

    @Test
    void rejectionReportedAfterTheWorkerEndedIsIgnored() throws NoValidTokenException {
        subject = synchronizer(task -> {
            task.run();
            throw new TaskRejectedException("rejection reported after the worker ended");
        });
        streamAnswer(invocation -> DriveThruLibrarySnapshot.of(List.of(), null, NOW));

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(states()).extracting(LibrarySyncState::status)
                .containsExactly(SyncStatus.RUNNING, SyncStatus.COMPLETED);
        verify(metrics, never()).ended(LibrarySyncMetrics.REJECTED);
        assertThat(events).doesNotContain(failedEvent());
    }

    @Test
    void manualReloadRequiresStoredDriveThruSession() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertThat(subject.startManualReload(null, CHANNEL, contextRepository, new MockHttpServletRequest(),
                response)).isFalse();
        for (Object[] attributes : invalidSessionAttributes()) {
            MockHttpSession candidate = new MockHttpSession();
            candidate.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, attributes[0]);
            candidate.setAttribute(CONTEXT_KEY, attributes[1]);
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setSession(candidate);

            assertThat(subject.startManualReload(candidate, CHANNEL, contextRepository, request, response)).isFalse();
            assertThat(candidate.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isNull();
        }
        assertThat(events).isEmpty();
        assertThat(clusterEvents).isEmpty();
        verifyNoInteractions(driveThruRPGService);
    }

    @Test
    void manualReloadStartsNewGenerationKeepingCurrentOwnership() throws NoValidTokenException, ServletException,
            IOException {
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);
        session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(SecurityTestFixtures.authenticated(CORE)));
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                DriveThruSessionSyncState.idle(generation, NOW).withStatus(SyncStatus.COMPLETED));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        List<List<String>> authoritiesAtStreamStart = new ArrayList<>();
        streamAnswer(invocation -> {
            authoritiesAtStreamStart.add(names(sessionAuthentication().getAuthorities()));
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(NILE_PRODUCT), null));
            return DriveThruLibrarySnapshot.of(List.of(NILE_PRODUCT), null, NOW);
        });

        boolean started = subject.startManualReload(session, CHANNEL, contextRepository, request,
                new MockHttpServletResponse());
        SecurityContextHolder.clearContext();
        UUID reloadRun = sessionState().syncGenerationId();
        Authentication merged = requestAuthentication(mergeFilter());

        assertThat(started).isTrue();
        assertThat(reloadRun).isNotEqualTo(generation);
        assertThat(authoritiesAtStreamStart).containsExactly(List.of("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook"));
        assertThat(registry.find(reloadRun).orElseThrow().ownedCodexIds()).containsExactly(NILE);
        assertThat(names(merged.getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-nile");
        assertThat(((DriveThruUserDetails) merged.getPrincipal()).token().getApplicationKey()).isNull();
        assertThat(sessionState().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(events).containsExactly(startedEvent(), UserNotificationRequested.success(CHANNEL,
                DriveThruLibrarySynchronizer.SYNC_COMPLETE_TITLE, DriveThruLibrarySynchronizer.SYNC_COMPLETE_MESSAGE,
                NotificationAction.reloadCurrentPage("Reload page")));
    }

    @Test
    void manualReloadWhileTheRunIsStillActiveOnlyReportsThatItRuns() {
        for (SyncStatus active : List.of(SyncStatus.RUNNING, SyncStatus.INTERRUPTED)) {
            activeSession(CORE);
            session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                    DriveThruSessionSyncState.running(generation, NOW).withStatus(active));
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setSession(session);

            assertThat(subject.startManualReload(session, CHANNEL, contextRepository, request,
                    new MockHttpServletResponse())).isTrue();

            assertThat(sessionState().syncGenerationId()).isEqualTo(generation);
            assertThat(sessionState().status()).isEqualTo(active);
        }
        assertThat(clusterEvents).isEmpty();
        assertThat(events).hasSize(2).containsOnly(UserNotificationRequested.info(CHANNEL,
                DriveThruLibrarySynchronizer.SYNC_ALREADY_RUNNING_TITLE,
                DriveThruLibrarySynchronizer.SYNC_ALREADY_RUNNING_MESSAGE));
        verifyNoInteractions(driveThruRPGService);
    }

    @Test
    void isActiveRunAcceptsOnlyRunningOrInterruptedSessionStates() {
        assertThat(subject.isActiveRun(null)).isFalse();
        assertThat(subject.isActiveRun("RUNNING")).isFalse();
        assertThat(subject.isActiveRun(DriveThruSessionSyncState.idle(generation, NOW))).isFalse();
        assertThat(subject.isActiveRun(DriveThruSessionSyncState.running(generation, NOW))).isTrue();
        assertThat(subject.isActiveRun(DriveThruSessionSyncState.running(generation, NOW)
                .withStatus(SyncStatus.INTERRUPTED))).isTrue();
    }

    @Test
    void cancelFromSessionRequiresStoredDriveThruSession() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertThat(subject.cancelFromSession(null, CHANNEL, contextRepository, new MockHttpServletRequest(),
                response)).isFalse();
        for (Object[] attributes : invalidSessionAttributes()) {
            MockHttpSession candidate = new MockHttpSession();
            candidate.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, attributes[0]);
            candidate.setAttribute(CONTEXT_KEY, attributes[1]);
            candidate.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                    DriveThruSessionSyncState.running(generation, NOW));
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setSession(candidate);

            assertThat(subject.cancelFromSession(candidate, CHANNEL, contextRepository, request, response)).isFalse();
            assertThat(((DriveThruSessionSyncState) candidate.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY))
                    .status()).isEqualTo(SyncStatus.RUNNING);
        }
        assertThat(events).isEmpty();
        assertThat(clusterEvents).isEmpty();
    }

    @Test
    void cancelFromSessionWithoutActiveRunChangesNothing() {
        Object[] inactiveStates = {
            null,
            "RUNNING",
            DriveThruSessionSyncState.running(generation, NOW).withStatus(SyncStatus.COMPLETED),
            DriveThruSessionSyncState.idle(generation, NOW),
        };
        for (Object state : inactiveStates) {
            activeSession(CORE);
            session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, state);
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setSession(session);

            assertThat(subject.cancelFromSession(session, CHANNEL, contextRepository, request,
                    new MockHttpServletResponse())).isTrue();

            assertThat(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isSameAs(state);
            assertThat(names(sessionAuthentication().getAuthorities())).contains("ROLE_core-rulebook");
        }
        assertThat(events).isEmpty();
        assertThat(clusterEvents).isEmpty();
    }

    @Test
    void cancelFromSessionRemovesEveryRoleAtOnceAndTheWorkerConfirmsWithItsNextHeartbeat() throws
            NoValidTokenException, ServletException, IOException {
        List<Runnable> queued = new ArrayList<>();
        subject = synchronizer(queued::add);
        activeSession(CORE);
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(AYSLE_PRODUCT), null));
            MockHttpServletRequest cancel = new MockHttpServletRequest();
            cancel.setSession(session);
            assertThat(subject.cancelFromSession(session, CHANNEL, contextRepository, cancel,
                    new MockHttpServletResponse())).isTrue();
            SecurityContextHolder.clearContext();
            assertThat(names(sessionAuthentication().getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER");
            assertThat(sessionState().status()).isEqualTo(SyncStatus.CANCELLED);
            assertThat(run().status()).isEqualTo(SyncStatus.CANCEL_REQUESTED);
            heartbeat();
            assertThat(run().status()).isEqualTo(SyncStatus.CANCELLED);
            listener.onBatch(new DriveThruLibraryBatch(2, List.of(NILE_PRODUCT), null));
            return DriveThruLibrarySnapshot.of(List.of(AYSLE_PRODUCT, NILE_PRODUCT), null, NOW);
        });
        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        queued.removeFirst().run();
        Authentication afterCancel = requestAuthentication(mergeFilter());

        assertThat(names(afterCancel.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER");
        assertThat(run().ownedCodexIds()).isEmpty();
        assertThat(states()).extracting(LibrarySyncState::status)
                .containsExactly(SyncStatus.RUNNING, SyncStatus.CANCELLED);
        assertThat(lastState().ownedCodexIds()).isEmpty();
        assertThat(clusterEvents).filteredOn(LibrarySyncCancelRequested.class::isInstance).singleElement()
                .isEqualTo(new LibrarySyncCancelRequested(generation, FINGERPRINT, NOW));
        assertThat(recorder.lastOutcome()).isEqualTo("cancelled");
        verify(metrics).ended(LibrarySyncMetrics.CANCELLED);
        verify(catalogReferenceQuery, never()).findPublicationsByProductIds(Set.of(NILE_PRODUCT));
        assertThat(events).containsExactly(startedEvent(), cancelRequestedEvent(), cancelledEvent());
    }

    @Test
    void cancelOfAnInterruptedRunEndsItAtOnce() {
        activeSession(CORE);
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                DriveThruSessionSyncState.running(generation, NOW).withStatus(SyncStatus.INTERRUPTED));
        publish(new LibrarySyncState(generation, FINGERPRINT, CHANNEL, REPLICA, NOW_MILLIS,
                SyncStatus.RUNNING, List.of(CORE), null, NOW));
        publish(new LibrarySyncInterrupted(generation, NOW_MILLIS, REPLICA, NOW));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);

        assertThat(subject.cancelFromSession(session, null, contextRepository, request,
                new MockHttpServletResponse())).isTrue();
        SecurityContextHolder.clearContext();

        assertThat(run().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(sessionState().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(names(sessionAuthentication().getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER");
        assertThat(events).isEmpty();
        verify(metrics).ended(LibrarySyncMetrics.CANCELLED);
    }

    @Test
    void cancelOfAnInterruptedRunIsReportedByTheCancellingRequest() {
        publish(new LibrarySyncState(generation, FINGERPRINT, CHANNEL, REPLICA, NOW_MILLIS,
                SyncStatus.RUNNING, List.of(CORE), null, NOW));
        publish(new LibrarySyncInterrupted(generation, NOW_MILLIS, REPLICA, NOW));

        subject.cancelRun(generation, FINGERPRINT, CHANNEL);

        assertThat(run().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(events).containsExactly(cancelledEvent());
        verify(metrics).ended(LibrarySyncMetrics.CANCELLED);
    }

    @Test
    void cancelRequestSeenAtTheNextBatchStopsTheWorker() throws NoValidTokenException {
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), null));
            subject.cancelRun(generation, FINGERPRINT, CHANNEL);
            listener.onBatch(new DriveThruLibraryBatch(2, List.of(AYSLE_PRODUCT), null));
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT, AYSLE_PRODUCT), null, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(run().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(run().ownedCodexIds()).isEmpty();
        assertThat(lastState().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(lastState().ownedCodexIds()).isEmpty();
        verify(catalogReferenceQuery, never()).findPublicationsByProductIds(Set.of(AYSLE_PRODUCT));
        assertThat(recorder.lastOutcome()).isEqualTo("cancelled");
        assertThat(events).containsExactly(startedEvent(), cancelRequestedEvent(), cancelledEvent());
    }

    @Test
    void cancelledRunInTheRegistryStopsTheWorkerAtItsNextBatch() throws NoValidTokenException {
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            publish(new LibrarySyncCancelRequested(generation, FINGERPRINT, NOW));
            publish(new LibrarySyncInterrupted(generation, NOW_MILLIS, SMALLER_REPLICA, NOW));
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), null));
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), null, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(run().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(lastState().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(recorder.lastOutcome()).isEqualTo("cancelled");
        verify(metrics).ended(LibrarySyncMetrics.CANCELLED);
    }

    @Test
    void heartbeatReportsTheCompleteStateAndConfirmsCancelRequestsAtOnce() throws NoValidTokenException {
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), CUSTOMER_ID));
            clock.advance(HEARTBEAT);
            heartbeat();
            LibrarySyncState beat = lastState();
            assertThat(beat.status()).isEqualTo(SyncStatus.RUNNING);
            assertThat(beat.ownedCodexIds()).containsExactly(CORE);
            assertThat(beat.customerId()).isEqualTo(CUSTOMER_ID);
            assertThat(beat.sentAt()).isEqualTo(NOW.plus(HEARTBEAT));
            assertThat(run().lastSeen()).isEqualTo(NOW.plus(HEARTBEAT));
            subject.cancelRun(generation, FINGERPRINT, null);
            heartbeat();
            assertThat(run().status()).isEqualTo(SyncStatus.CANCELLED);
            heartbeat();
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), CUSTOMER_ID, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(states()).extracting(LibrarySyncState::status)
                .containsExactly(SyncStatus.RUNNING, SyncStatus.RUNNING, SyncStatus.CANCELLED);
        verify(metrics).ended(LibrarySyncMetrics.CANCELLED);
        assertThat(events).containsExactly(startedEvent(), cancelledEvent());
    }

    @Test
    void heartbeatConfirmsACancelledRunAndSurvivesPublishFailures() throws NoValidTokenException {
        streamAnswer(invocation -> {
            publishFailure = new IllegalStateException("broker unavailable");
            heartbeat();
            publishFailure = null;
            publish(new LibrarySyncCancelRequested(generation, FINGERPRINT, NOW));
            publish(new LibrarySyncInterrupted(generation, NOW_MILLIS, SMALLER_REPLICA, NOW));
            heartbeat();
            return DriveThruLibrarySnapshot.of(List.of(), null, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(states()).extracting(LibrarySyncState::status)
                .containsExactly(SyncStatus.RUNNING, SyncStatus.CANCELLED);
        assertThat(recorder.lastOutcome()).isEqualTo("cancelled");
        verify(metrics).ended(LibrarySyncMetrics.CANCELLED);
    }

    @Test
    void workerProceedsWhileItsOwnStartHasNotReachedTheRegistry() throws NoValidTokenException {
        deliverToRegistry = false;
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), null));
            heartbeat();
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), null, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(registry.find(generation)).isEmpty();
        assertThat(states()).extracting(LibrarySyncState::status)
                .containsExactly(SyncStatus.RUNNING, SyncStatus.RUNNING, SyncStatus.COMPLETED);
        assertThat(recorder.lastOutcome()).isEqualTo("success");
    }

    @Test
    void cancelConfirmedByTheHeartbeatBetweenTheLastCheckAndCompletionIsNotCompleted()
            throws NoValidTokenException {
        AtomicBoolean race = raceOnNextFind(generation);
        streamAnswer(invocation -> {
            race.set(true);
            return DriveThruLibrarySnapshot.of(List.of(), null, NOW);
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        assertThat(states()).extracting(LibrarySyncState::status)
                .containsExactly(SyncStatus.RUNNING, SyncStatus.CANCELLED);
        verify(metrics, never()).ended(LibrarySyncMetrics.SUCCESS);
        assertThat(events).containsExactly(startedEvent(), cancelRequestedEvent(), cancelledEvent());
        assertThat(recorder.lastOutcome()).as("the cancel won the race").isEqualTo("cancelled");
    }

    @Test
    void cancelConfirmedByTheHeartbeatWhileAFailureIsHandledIsNoFailure() throws NoValidTokenException {
        AtomicBoolean race = raceOnNextFind(generation);
        streamAnswer(invocation -> {
            race.set(true);
            throw new NoValidTokenException();
        });

        subject.startRun(generation, CHANNEL, FINGERPRINT, token(null));

        UUID failing = UUID.randomUUID();
        AtomicBoolean secondRace = raceOnNextFind(failing);
        streamAnswer(invocation -> {
            secondRace.set(true);
            throw new IllegalArgumentException("upstream broke");
        });

        subject.startRun(failing, CHANNEL, FINGERPRINT, token(null));

        assertThat(states()).extracting(LibrarySyncState::status).containsExactly(
                SyncStatus.RUNNING, SyncStatus.CANCELLED, SyncStatus.RUNNING, SyncStatus.CANCELLED);
        verify(metrics, never()).ended(LibrarySyncMetrics.REAUTH_REQUIRED);
        verify(metrics, never()).ended(LibrarySyncMetrics.FAILED);
        assertThat(events).doesNotContain(failedEvent()).noneMatch(event ->
                ((UserNotificationRequested) event).title().equals(DriveThruLibrarySynchronizer.REAUTH_REQUIRED_TITLE));
    }

    @Test
    void restartClaimsTheRunWithANewerEpochOncePerStaleTimeout() throws NoValidTokenException {
        List<Runnable> queued = new ArrayList<>();
        subject = synchronizer(queued::add);
        long knownEpoch = NOW_MILLIS + EPOCH_AHEAD_MILLIS;
        publish(new LibrarySyncState(generation, FINGERPRINT, CHANNEL, SMALLER_REPLICA, knownEpoch,
                SyncStatus.RUNNING, List.of(CORE), null, NOW));
        publish(new LibrarySyncInterrupted(generation, knownEpoch, SMALLER_REPLICA, NOW));
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(AYSLE_PRODUCT), null));
            return DriveThruLibrarySnapshot.of(List.of(AYSLE_PRODUCT), null, NOW);
        });

        assertThat(subject.restartRun(generation, CHANNEL, FINGERPRINT, token(null))).isTrue();
        assertThat(subject.restartRun(generation, CHANNEL, FINGERPRINT, token(null))).isFalse();

        LibrarySyncState restarted = lastState();
        assertThat(restarted.epoch()).isEqualTo(knownEpoch + 1);
        assertThat(restarted.owner()).isEqualTo(REPLICA);
        assertThat(run().status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(run().ownedCodexIds()).as("codex ids found so far stay").containsExactly(CORE);
        assertThat(queued).hasSize(1);
        queued.removeFirst().run();

        assertThat(run().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(run().ownedCodexIds()).containsExactly(CORE, AYSLE);
        verify(metrics).restarted();
        assertThat(events).containsExactly(restartedEvent(), UserNotificationRequested.success(CHANNEL,
                DriveThruLibrarySynchronizer.SYNC_COMPLETE_TITLE, DriveThruLibrarySynchronizer.SYNC_COMPLETE_MESSAGE,
                NotificationAction.reloadCurrentPage("Reload page")));
    }

    @Test
    void restartOfAnUnknownRunUsesTheCurrentTimeAsEpochAndMayRepeatAfterTheStaleTimeout() {
        properties = new LibrarySyncProperties(SHORT_HEARTBEAT, SHORT_STALE, null, null, REPLICA);
        List<Runnable> queued = new ArrayList<>();
        subject = synchronizer(queued::add);

        assertThat(subject.restartRun(generation, null, FINGERPRINT, token(null))).isTrue();
        assertThat(lastState().epoch()).isEqualTo(NOW_MILLIS);
        long deadline = System.nanoTime() + RESTART_WAIT_NANOS;
        boolean repeated = false;
        while (!repeated && System.nanoTime() < deadline) {
            LockSupport.parkNanos(PARK_NANOS);
            repeated = subject.restartRun(generation, null, FINGERPRINT, token(null));
        }

        assertThat(repeated).isTrue();
        assertThat(queued).hasSize(2);
        assertThat(events).isEmpty();
    }

    @Test
    void restartOfARunThatEndedMeanwhileRunsWithoutBeingStopped() throws NoValidTokenException {
        publish(new LibrarySyncState(generation, FINGERPRINT, CHANNEL, SMALLER_REPLICA, NOW_MILLIS - 1,
                SyncStatus.COMPLETED, List.of(CORE), null, NOW));
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(AYSLE_PRODUCT), null));
            return DriveThruLibrarySnapshot.of(List.of(AYSLE_PRODUCT), null, NOW);
        });

        assertThat(subject.restartRun(generation, CHANNEL, FINGERPRINT, token(null))).isTrue();

        assertThat(run().owner()).as("the ended run keeps its state").isEqualTo(SMALLER_REPLICA);
        assertThat(lastState().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(lastState().epoch()).isEqualTo(NOW_MILLIS);
        assertThat(recorder.lastOutcome()).isEqualTo("success");
    }

    @Test
    void latestTokenHandsOverTheWorkersRenewedKeyFreeToken() throws NoValidTokenException {
        DrivethruToken sessionToken = token(null);
        sessionToken.setApplicationKey("raw-key-must-not-travel");
        streamAnswer(invocation -> {
            DrivethruToken workerToken = invocation.getArgument(0);
            workerToken.setAccessToken("renewed-worker-jwt");
            return DriveThruLibrarySnapshot.of(List.of(), null, NOW);
        });

        assertThat(subject.latestToken(null)).isEmpty();
        assertThat(subject.latestToken(generation)).isEmpty();

        subject.startRun(generation, CHANNEL, FINGERPRINT, sessionToken);

        DrivethruToken latest = subject.latestToken(generation).orElseThrow();
        assertThat(latest.getAccessToken()).isEqualTo("renewed-worker-jwt");
        assertThat(latest.getApplicationKey()).isNull();
        assertThat(latest).isNotSameAs(subject.latestToken(generation).orElseThrow());
    }

    @Test
    void cancelRunAnnouncesTheRequestToEveryReplica() {
        subject.cancelRun(generation, FINGERPRINT, CHANNEL);
        subject.cancelRun(generation, FINGERPRINT, null);

        assertThat(clusterEvents).containsExactly(
                new LibrarySyncCancelRequested(generation, FINGERPRINT, NOW),
                new LibrarySyncCancelRequested(generation, FINGERPRINT, NOW));
        assertThat(run().status()).isEqualTo(SyncStatus.CANCEL_REQUESTED);
        assertThat(events).containsExactly(cancelRequestedEvent());
        verify(metrics, never()).ended(any());
    }

    private DriveThruLibrarySynchronizer synchronizer(final TaskExecutor executor) {
        return new DriveThruLibrarySynchronizer(
                driveThruRPGService, catalogReferenceQuery, executor, events::add, recorder.registry(), support());
    }

    private LibrarySyncSupport support() {
        ClusterEventPort port = this::publish;
        return new LibrarySyncSupport(port, registry, properties, scheduler, metrics, clock);
    }

    /** In-process cluster delivery: every event reaches this replica's registry at once, like without messaging. */
    private void publish(final ClusterEvent event) {
        if (publishFailure != null) {
            throw publishFailure;
        }
        clusterEvents.add(event);
        if (!deliverToRegistry) {
            return;
        }
        switch (event) {
            case LibrarySyncState state -> registry.apply(state);
            case LibrarySyncCancelRequested cancel -> registry.apply(cancel);
            case LibrarySyncInterrupted interrupted -> registry.apply(interrupted);
            default -> throw new IllegalArgumentException("unexpected cluster event " + event);
        }
    }

    /** Another replica claims the run (restart with a newer epoch, or the same epoch from a smaller replica id). */
    private void takeOver(final UUID runId, final long epoch, final String owner) {
        publish(new LibrarySyncState(runId, FINGERPRINT, CHANNEL, owner, epoch, SyncStatus.RUNNING, List.of(), null,
                NOW));
    }

    /**
     * Simulates the race between the worker and its heartbeat: once armed, the worker's next registry read returns
     * what it saw just before the reader's cancel request arrived, while the heartbeat confirms that request.
     */
    private AtomicBoolean raceOnNextFind(final UUID runId) {
        AtomicBoolean armed = new AtomicBoolean();
        doAnswer(invocation -> {
            if (armed.compareAndSet(true, false)) {
                subject.cancelRun(runId, FINGERPRINT, CHANNEL);
                heartbeat();
                return Optional.empty();
            }
            return invocation.callRealMethod();
        }).when(registry).find(runId);
        return armed;
    }

    private void heartbeat() {
        heartbeats.getLast().run();
    }

    private LibrarySyncMergeFilter mergeFilter() {
        return new LibrarySyncMergeFilter(registry, subject, contextRepository, properties, clock);
    }

    /** Performs a request with the session through the merge filter. */
    private void request(final LibrarySyncMergeFilter filter) throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        SecurityContextHolder.clearContext();
    }

    private Authentication requestAuthentication(final LibrarySyncMergeFilter filter) throws ServletException,
            IOException {
        request(filter);
        return sessionAuthentication();
    }

    private void activeSession(final String... owned) {
        activeSession(generation, owned);
    }

    private void activeSession(final UUID runId, final String... owned) {
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, DriveThruSessionSyncState.running(runId, NOW));
        session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(ApiKeyAuthenticationToken.authenticated(
                new DriveThruUserDetails(token(null), List.of(owned)))));
    }

    private static Object[] foreignContexts() {
        ApiKeyAuthenticationToken forged = ApiKeyAuthenticationToken.unauthenticated("raw-key");
        forged.setAuthenticated(true);
        return new Object[] {
            null,
            new SecurityContextImpl(new TestingAuthenticationToken("u", null, "ROLE_core-rulebook")),
            new SecurityContextImpl(forged),
        };
    }

    private static Object[][] invalidSessionAttributes() {
        ApiKeyAuthenticationToken forged = ApiKeyAuthenticationToken.unauthenticated("raw-key");
        forged.setAuthenticated(true);
        return new Object[][] {
            {null, new SecurityContextImpl(SecurityTestFixtures.authenticated(CORE))},
            {FINGERPRINT, "not-a-security-context"},
            {FINGERPRINT, new SecurityContextImpl(new TestingAuthenticationToken("u", null))},
            {FINGERPRINT, new SecurityContextImpl(forged)},
            {FINGERPRINT, new SecurityContextImpl(
                    ApiKeyAuthenticationToken.authenticated(new DriveThruUserDetails(null, List.of(CORE))))},
        };
    }

    private void streamAnswer(final Answer<DriveThruLibrarySnapshot> answer) throws NoValidTokenException {
        doAnswer(answer).when(driveThruRPGService).streamOwnedProductBatches(any(), any());
    }

    private List<LibrarySyncState> states() {
        return clusterEvents.stream()
                .filter(LibrarySyncState.class::isInstance)
                .map(LibrarySyncState.class::cast)
                .toList();
    }

    private LibrarySyncState lastState() {
        return states().getLast();
    }

    private LibrarySyncRun run() {
        return registry.find(generation).orElseThrow();
    }

    private DriveThruSessionSyncState sessionState() {
        return (DriveThruSessionSyncState) session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY);
    }

    private Authentication sessionAuthentication() {
        return ((SecurityContext) session.getAttribute(CONTEXT_KEY)).getAuthentication();
    }

    private static UserNotificationRequested startedEvent() {
        return UserNotificationRequested.info(CHANNEL,
                DriveThruLibrarySynchronizer.SYNC_STARTED_TITLE, DriveThruLibrarySynchronizer.SYNC_STARTED_MESSAGE);
    }

    private static UserNotificationRequested failedEvent() {
        return UserNotificationRequested.error(CHANNEL,
                DriveThruLibrarySynchronizer.SYNC_FAILED_TITLE, DriveThruLibrarySynchronizer.SYNC_FAILED_MESSAGE, null);
    }

    private static UserNotificationRequested restartedEvent() {
        return UserNotificationRequested.warning(CHANNEL, DriveThruLibrarySynchronizer.SYNC_RESTARTED_TITLE,
                DriveThruLibrarySynchronizer.SYNC_RESTARTED_MESSAGE, null);
    }

    private static UserNotificationRequested cancelRequestedEvent() {
        return UserNotificationRequested.info(CHANNEL, DriveThruLibrarySynchronizer.SYNC_CANCEL_REQUESTED_TITLE,
                DriveThruLibrarySynchronizer.SYNC_CANCEL_REQUESTED_MESSAGE);
    }

    private static UserNotificationRequested cancelledEvent() {
        return UserNotificationRequested.info(CHANNEL, DriveThruLibrarySynchronizer.SYNC_CANCELLED_TITLE,
                DriveThruLibrarySynchronizer.SYNC_CANCELLED_MESSAGE);
    }

    private static CatalogPublicationReference reference(final String codexId) {
        return new CatalogPublicationReference(UUID.nameUUIDFromBytes(codexId.getBytes()), codexId, codexId);
    }
}
