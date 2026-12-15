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
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotificationRequested;
import de.paladinsinn.torg.codex.messaging.LocalClusterEventPublisher;
import io.micrometer.observation.ObservationRegistry;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

/**
 * Tests of {@link DriveThruLibrarySynchronizer} together with the in-process cluster delivery
 * ({@link LocalClusterEventPublisher}), the replica's {@link LibrarySyncRegistry} and the {@link LibrarySyncMergeFilter}
 * that takes the run over into the session in a request (ADR-023, amendment 2026-12-15): monotonic authority union,
 * immutable principal/authentication/context replacement, partial failure retention, empty libraries, supersession
 * by a newer epoch, sign-out without ending the run, token-copy isolation, and executor rejection.
 */
class DriveThruLibrarySynchronizerTest {

    private static final ApiKeyFingerprint FINGERPRINT = ApiKeyFingerprint.of("sync-unit-test-key");
    private static final String CHANNEL_ID = "channel-sync-test";
    private static final String OTHER_REPLICA = "pod-other";
    private static final int PRODUCT_AYSLE = 284210;
    private static final int PRODUCT_LIVING_LAND = 247246;
    private static final int TIMEOUT_SECONDS = 5;

    private final DriveThruRPGService driveThruService = mock(DriveThruRPGService.class);
    private final CatalogReferenceQuery referenceQuery = mock(CatalogReferenceQuery.class);
    private final GenerationAwareSecurityContextRepository contextRepository =
            new GenerationAwareSecurityContextRepository();
    private final LibrarySyncProperties properties =
            new LibrarySyncProperties(Duration.ofSeconds(10), null, null, null, "pod-test");
    private final LibrarySyncRegistry registry = new LibrarySyncRegistry(properties.registryTtl(), Clock.systemUTC());
    private final List<UserNotificationRequested> publishedEvents = Collections.synchronizedList(new ArrayList<>());
    private final List<Runnable> heartbeats = Collections.synchronizedList(new ArrayList<>());
    private final ApplicationEventPublisher eventPublisher = event -> {
        switch (event) {
            case UserNotificationRequested notification -> publishedEvents.add(notification);
            case LibrarySyncState state -> registry.apply(state);
            case LibrarySyncCancelRequested cancel -> registry.apply(cancel);
            case LibrarySyncInterrupted interrupted -> registry.apply(interrupted);
            default -> throw new IllegalArgumentException("unexpected event " + event);
        }
    };
    private final TaskScheduler scheduler = mock(TaskScheduler.class);

    @BeforeEach
    void captureHeartbeats() {
        doAnswer(invocation -> {
            heartbeats.add(invocation.getArgument(0));
            return mock(ScheduledFuture.class);
        }).when(scheduler).scheduleAtFixedRate(any(Runnable.class), any(Instant.class), any(Duration.class));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void streamsBatchesMonotonicallyReplacingImmutableAuthenticationAndCompletingCleanly() throws Exception {
        DriveThruLibrarySynchronizer synchronizer = synchronizer(Runnable::run);
        LibrarySyncMergeFilter mergeFilter = mergeFilter(synchronizer);

        when(referenceQuery.findPublicationsByProductIds(Set.of(PRODUCT_AYSLE))).thenReturn(List.of(
                new CatalogPublicationReference(UUID.randomUUID(), "Aysle Sourcebook", "sourcebook-aysle")));
        when(referenceQuery.findPublicationsByProductIds(Set.of(PRODUCT_LIVING_LAND))).thenReturn(List.of(
                new CatalogPublicationReference(UUID.randomUUID(), "Living Land", "sourcebook-living-land")));

        MockHttpSession session = new MockHttpSession();
        UUID generationId = UUID.randomUUID();
        DrivethruToken sourceToken = new DrivethruToken();
        sourceToken.setAccessToken("initial-jwt");
        sourceToken.setApplicationKey("raw-secret-must-be-stripped");
        Authentication initialAuth = seedFreeTierSession(session, sourceToken, generationId);

        List<Authentication> observedAuthentications = new ArrayList<>();
        when(driveThruService.streamOwnedProductBatches(any(), any())).thenAnswer(invocation -> {
            DrivethruToken workerToken = invocation.getArgument(0);
            LibraryBatchListener listener = invocation.getArgument(1);
            assertThat(workerToken).isNotSameAs(sourceToken);
            assertThat(workerToken.getApplicationKey()).isNull();

            workerToken.setAccessToken("renewed-worker-jwt");
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(PRODUCT_AYSLE), "424242"));
            heartbeat();
            SecurityContext afterBatchOne = request(mergeFilter, session);
            observedAuthentications.add(afterBatchOne.getAuthentication());
            assertThat(afterBatchOne.getAuthentication()).isNotSameAs(initialAuth);
            assertThat(principal(afterBatchOne).ownedCodexIds()).containsExactly("sourcebook-aysle");
            assertThat(afterBatchOne.getAuthentication().getAuthorities())
                    .extracting(Object::toString)
                    .contains("ROLE_DRIVETHRU_USER", "ROLE_sourcebook-aysle");
            int revisionAfterBatchOne = syncState(session).appliedBatches();
            assertThat(revisionAfterBatchOne).isPositive();

            listener.onBatch(new DriveThruLibraryBatch(2, List.of(PRODUCT_LIVING_LAND), "424242"));
            heartbeat();
            SecurityContext afterBatchTwo = request(mergeFilter, session);
            observedAuthentications.add(afterBatchTwo.getAuthentication());
            assertThat(afterBatchTwo.getAuthentication()).isNotSameAs(observedAuthentications.get(0));
            assertThat(principal(afterBatchTwo).ownedCodexIds())
                    .containsExactly("sourcebook-aysle", "sourcebook-living-land");
            assertThat(syncState(session).appliedBatches()).isGreaterThan(revisionAfterBatchOne);

            return DriveThruLibrarySnapshot.of(
                    List.of(PRODUCT_AYSLE, PRODUCT_LIVING_LAND), "424242", Instant.now());
        });

        synchronizer.startRun(generationId, CHANNEL_ID, FINGERPRINT, sourceToken.sessionCopy());
        SecurityContext completed = request(mergeFilter, session);

        assertThat(observedAuthentications).hasSize(2);
        assertThat(syncState(session).status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(principal(completed).getCustomerId()).isEqualTo("424242");
        assertThat(principal(completed).token().getAccessToken()).isEqualTo("renewed-worker-jwt");
        assertThat(principal(completed).token().getApplicationKey()).isNull();
        assertThat(publishedEvents).extracting(UserNotificationRequested::severity)
                .containsExactly(NotificationSeverity.INFO, NotificationSeverity.SUCCESS);
    }

    @Test
    void retainsAlreadyVerifiedBatchesOnPartialFailureAndHandlesEmptyLibrariesAndTaskRejection() throws Exception {
        DriveThruLibrarySynchronizer synchronizer = synchronizer(Runnable::run);
        LibrarySyncMergeFilter mergeFilter = mergeFilter(synchronizer);

        when(referenceQuery.findPublicationsByProductIds(Set.of(PRODUCT_AYSLE))).thenReturn(List.of(
                new CatalogPublicationReference(UUID.randomUUID(), "Aysle", "sourcebook-aysle")));
        when(driveThruService.streamOwnedProductBatches(any(), any())).thenAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(PRODUCT_AYSLE), "424242"));
            throw new AuthenticationServiceException("upstream 503 with secret-payload");
        });

        MockHttpSession partialSession = new MockHttpSession();
        UUID partialGen = UUID.randomUUID();
        DrivethruToken token = new DrivethruToken();
        seedFreeTierSession(partialSession, token, partialGen);

        synchronizer.startRun(partialGen, CHANNEL_ID, FINGERPRINT, token.sessionCopy());
        SecurityContext partial = request(mergeFilter, partialSession);

        assertThat(syncState(partialSession).status()).isEqualTo(SyncStatus.FAILED);
        assertThat(principal(partial).ownedCodexIds()).containsExactly("sourcebook-aysle");
        assertThat(publishedEvents).last().satisfies(err -> {
            assertThat(err.severity()).isEqualTo(NotificationSeverity.ERROR);
            assertThat(err.message()).doesNotContain("secret-payload");
        });

        // Empty library completes cleanly without any publication role
        publishedEvents.clear();
        reset(driveThruService);
        when(driveThruService.streamOwnedProductBatches(any(), any())).thenReturn(
                DriveThruLibrarySnapshot.of(List.of(), null, Instant.now()));
        MockHttpSession emptySession = new MockHttpSession();
        UUID emptyGen = UUID.randomUUID();
        seedFreeTierSession(emptySession, token, emptyGen);

        synchronizer.startRun(emptyGen, CHANNEL_ID, FINGERPRINT, token.sessionCopy());
        SecurityContext empty = request(mergeFilter, emptySession);

        assertThat(syncState(emptySession).status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(principal(empty).ownedCodexIds()).isEmpty();
        assertThat(publishedEvents).extracting(UserNotificationRequested::severity)
                .containsExactly(NotificationSeverity.INFO, NotificationSeverity.SUCCESS);

        // Executor rejection marks FAILED and emits sticky error toast without crashing login caller
        publishedEvents.clear();
        TaskExecutor rejectingExecutor = task -> {
            throw new TaskRejectedException("queue full");
        };
        DriveThruLibrarySynchronizer rejectingSync = synchronizer(rejectingExecutor);
        MockHttpSession rejectedSession = new MockHttpSession();
        UUID rejectedGen = UUID.randomUUID();
        seedFreeTierSession(rejectedSession, token, rejectedGen);

        rejectingSync.startRun(rejectedGen, CHANNEL_ID, FINGERPRINT, token.sessionCopy());
        request(mergeFilter(rejectingSync), rejectedSession);

        assertThat(syncState(rejectedSession).status()).isEqualTo(SyncStatus.FAILED);
        assertThat(publishedEvents).extracting(UserNotificationRequested::severity)
                .contains(NotificationSeverity.ERROR);
    }

    @Test
    void detachesCleanlyOnSupersessionOrLogoutAndMarksReauthRequiredWhenTokenUnrenewable() throws Exception {
        CountDownLatch inBatch = new CountDownLatch(1);
        CountDownLatch allowContinue = new CountDownLatch(1);
        CountDownLatch workerDone = new CountDownLatch(1);

        when(referenceQuery.findPublicationsByProductIds(Set.of(PRODUCT_AYSLE))).thenReturn(List.of(
                new CatalogPublicationReference(UUID.randomUUID(), "Aysle", "sourcebook-aysle")));
        try (var pool = Executors.newSingleThreadExecutor()) {
            TaskExecutor asyncExecutor = command -> pool.execute(() -> {
                try {
                    command.run();
                } finally {
                    workerDone.countDown();
                }
            });
            DriveThruLibrarySynchronizer synchronizer = synchronizer(asyncExecutor);

            when(driveThruService.streamOwnedProductBatches(any(), any())).thenAnswer(invocation -> {
                LibraryBatchListener listener = invocation.getArgument(1);
                inBatch.countDown();
                assertThat(allowContinue.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
                listener.onBatch(new DriveThruLibraryBatch(1, List.of(PRODUCT_AYSLE), "424242"));
                return DriveThruLibrarySnapshot.of(List.of(PRODUCT_AYSLE), "424242", Instant.now());
            });

            MockHttpSession session = new MockHttpSession();
            UUID staleGen = UUID.randomUUID();
            DrivethruToken token = new DrivethruToken();
            seedFreeTierSession(session, token, staleGen);

            synchronizer.startRun(staleGen, CHANNEL_ID, FINGERPRINT, token.sessionCopy());
            assertThat(inBatch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();

            // Another replica restarts the run with a newer epoch before this worker delivers Batch 1
            long newerEpoch = registry.find(staleGen).orElseThrow().epoch() + 1;
            eventPublisher.publishEvent(new LibrarySyncState(staleGen, FINGERPRINT, CHANNEL_ID, OTHER_REPLICA,
                    newerEpoch, SyncStatus.RUNNING, List.of(), null, Instant.now()));
            publishedEvents.clear();
            allowContinue.countDown();
            assertThat(workerDone.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();

            LibrarySyncRun claimed = registry.find(staleGen).orElseThrow();
            assertThat(claimed.owner()).isEqualTo(OTHER_REPLICA);
            assertThat(claimed.status()).isEqualTo(SyncStatus.RUNNING);
            assertThat(claimed.ownedCodexIds()).isEmpty();
            assertThat(principal(request(mergeFilter(synchronizer), session)).ownedCodexIds()).isEmpty();
            assertThat(publishedEvents).isEmpty();
        }

        // Sign-out never ends the run, and the signed-out session is never resurrected
        reset(driveThruService);
        DriveThruLibrarySynchronizer syncDirect = synchronizer(Runnable::run);
        MockHttpSession loggedOutSession = new MockHttpSession();
        UUID loggedOutGen = UUID.randomUUID();
        DrivethruToken loggedOutToken = new DrivethruToken();
        seedFreeTierSession(loggedOutSession, loggedOutToken, loggedOutGen);
        when(driveThruService.streamOwnedProductBatches(any(), any())).thenAnswer(invocation -> {
            MockHttpServletRequest logout = new MockHttpServletRequest();
            logout.setSession(loggedOutSession);
            contextRepository.markLoggedOut(logout);
            loggedOutSession.removeAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(PRODUCT_AYSLE), "424242"));
            return DriveThruLibrarySnapshot.of(List.of(PRODUCT_AYSLE), "424242", Instant.now());
        });

        syncDirect.startRun(loggedOutGen, CHANNEL_ID, FINGERPRINT, loggedOutToken.sessionCopy());
        MockHttpServletRequest late = new MockHttpServletRequest();
        late.setSession(loggedOutSession);
        mergeFilter(syncDirect).doFilter(late, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(registry.find(loggedOutGen).orElseThrow().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(loggedOutSession.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY))
                .isNull();
        assertThat(syncState(loggedOutSession)).isNull();

        // Unrenewable refresh-only token marks REAUTH_REQUIRED and keeps existing rights
        reset(driveThruService);
        when(driveThruService.streamOwnedProductBatches(any(), any())).thenThrow(new NoValidTokenException());
        MockHttpSession reauthSession = new MockHttpSession();
        UUID reauthGen = UUID.randomUUID();
        DrivethruToken token = new DrivethruToken();
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setSession(reauthSession);
        contextRepository.saveExplicitAuthentication(
                ApiKeyAuthenticationToken.authenticated(
                        new DriveThruUserDetails(token.sessionCopy(), List.of("sourcebook-aysle"))),
                DriveThruSessionSyncState.running(reauthGen, Instant.now()),
                FINGERPRINT,
                req,
                new MockHttpServletResponse());
        SecurityContextHolder.clearContext();

        syncDirect.startRun(reauthGen, CHANNEL_ID, FINGERPRINT, token.sessionCopy());
        SecurityContext afterReauth = request(mergeFilter(syncDirect), reauthSession);

        assertThat(syncState(reauthSession).status()).isEqualTo(SyncStatus.REAUTH_REQUIRED);
        assertThat(principal(afterReauth).ownedCodexIds()).containsExactly("sourcebook-aysle");
    }

    private DriveThruLibrarySynchronizer synchronizer(final TaskExecutor executor) {
        LibrarySyncSupport support = new LibrarySyncSupport(new LocalClusterEventPublisher(eventPublisher), registry,
                properties, scheduler, LibrarySyncMetrics.NONE, Clock.systemUTC());
        return new DriveThruLibrarySynchronizer(
                driveThruService, referenceQuery, executor, eventPublisher, ObservationRegistry.NOOP, support);
    }

    private LibrarySyncMergeFilter mergeFilter(final DriveThruLibrarySynchronizer synchronizer) {
        return new LibrarySyncMergeFilter(registry, synchronizer, contextRepository, properties, Clock.systemUTC());
    }

    private void heartbeat() {
        heartbeats.getLast().run();
    }

    /** A request of the session: the merge filter takes the run state over; returns the session's context. */
    private static SecurityContext request(final LibrarySyncMergeFilter filter, final MockHttpSession session)
            throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        SecurityContextHolder.clearContext();
        return currentContext(session);
    }

    private Authentication seedFreeTierSession(
            final MockHttpSession session,
            final DrivethruToken token,
            final UUID generationId) {
        Authentication auth = ApiKeyAuthenticationToken.authenticated(
                new DriveThruUserDetails(token.sessionCopy(), List.of()));
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setSession(session);
        contextRepository.saveExplicitAuthentication(
                auth,
                DriveThruSessionSyncState.running(generationId, Instant.now()),
                FINGERPRINT,
                req,
                new MockHttpServletResponse());
        SecurityContextHolder.clearContext();
        return auth;
    }

    private static SecurityContext currentContext(final MockHttpSession session) {
        return (SecurityContext) session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
    }

    private static DriveThruUserDetails principal(final SecurityContext context) {
        return (DriveThruUserDetails) context.getAuthentication().getPrincipal();
    }

    private static DriveThruSessionSyncState syncState(final MockHttpSession session) {
        return (DriveThruSessionSyncState) session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY);
    }
}
