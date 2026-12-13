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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.stubbing.Answer;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DriveThruLibrarySynchronizer}: per-batch {@code ROLE_<codex-id>} expansion of the
 * session authentication, generation supersession, logout detachment, and notification lifecycle (ADR-023,
 * ADR-024). Background work runs on a {@link SyncTaskExecutor} so every assertion is deterministic.
 */
class DriveThruLibrarySynchronizerTest {

    private static final String CHANNEL = "channel-1";
    private static final String CONTEXT_KEY = HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;
    private static final ApiKeyFingerprint FINGERPRINT = ApiKeyFingerprint.of("secret-api-key");
    private static final ApiKeyFingerprint OTHER_FINGERPRINT = ApiKeyFingerprint.of("other-api-key");
    private static final Instant NOW = Instant.parse("2026-12-12T10:00:00Z");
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
    private final SecurityObservationRecorder recorder = new SecurityObservationRecorder();
    private final UUID generation = UUID.randomUUID();
    private final MockHttpSession session = new MockHttpSession();
    private DriveThruLibrarySynchronizer subject;

    @BeforeEach
    void setUp() {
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
                recorder.registry()).notifyCachedReady(CHANNEL);
        assertThat(events).isEmpty();

        subject.notifyCachedReady(CHANNEL);

        assertThat(events).containsExactly(UserNotificationRequested.success(CHANNEL,
                DriveThruLibrarySynchronizer.PUBLICATIONS_READY_TITLE,
                DriveThruLibrarySynchronizer.PUBLICATIONS_READY_MESSAGE, null));
    }

    @Test
    void startInitialSyncRequiresSessionIdentity() {
        DrivethruToken token = token(null);
        assertThatThrownBy(() -> subject.startInitialSync(null, CHANNEL, FINGERPRINT, token, generation))
                .isInstanceOf(NullPointerException.class).hasMessage("session");
        assertThatThrownBy(() -> subject.startInitialSync(session, CHANNEL, null, token, generation))
                .isInstanceOf(NullPointerException.class).hasMessage("fingerprint");
        assertThatThrownBy(() -> subject.startInitialSync(session, CHANNEL, FINGERPRINT, null, generation))
                .isInstanceOf(NullPointerException.class).hasMessage("sessionToken");
        assertThatThrownBy(() -> subject.startInitialSync(session, CHANNEL, FINGERPRINT, token, null))
                .isInstanceOf(NullPointerException.class).hasMessage("generationId");
        assertThat(events).isEmpty();
    }

    @Test
    void streamedBatchesProgressivelyExpandOwnershipAndCompleteGeneration() throws NoValidTokenException {
        activeSession();
        DrivethruToken sessionToken = token(null);
        List<List<String>> authoritiesPerBatch = new ArrayList<>();
        when(driveThruRPGService.streamOwnedProductBatches(any(), any())).thenAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT, UNKNOWN_PRODUCT), null));
            authoritiesPerBatch.add(names(sessionAuthentication().getAuthorities()));
            listener.onBatch(new DriveThruLibraryBatch(2, List.of(AYSLE_PRODUCT, CORE_PRODUCT), CUSTOMER_ID));
            authoritiesPerBatch.add(names(sessionAuthentication().getAuthorities()));
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT, AYSLE_PRODUCT), CUSTOMER_ID, NOW);
        });
        List<String> before = names(sessionAuthentication().getAuthorities());

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, sessionToken, generation);

        assertThat(before).containsExactly("ROLE_DRIVETHRU_USER");
        assertThat(authoritiesPerBatch).containsExactly(
                List.of("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook"),
                List.of("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-aysle"));
        assertThat(state().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(state().appliedBatches()).isEqualTo(2);
        DriveThruUserDetails details = (DriveThruUserDetails) sessionAuthentication().getPrincipal();
        assertThat(details.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(details.token()).isNotSameAs(sessionToken);
        ArgumentCaptor<DrivethruToken> workerToken = ArgumentCaptor.forClass(DrivethruToken.class);
        verify(driveThruRPGService).streamOwnedProductBatches(workerToken.capture(), any());
        assertThat(workerToken.getValue()).isNotSameAs(sessionToken);
        assertThat(workerToken.getValue().getSubject()).isEqualTo(sessionToken.getSubject());
        assertThat(events).containsExactly(
                UserNotificationRequested.info(CHANNEL,
                        DriveThruLibrarySynchronizer.SYNC_STARTED_TITLE, DriveThruLibrarySynchronizer.SYNC_STARTED_MESSAGE),
                UserNotificationRequested.success(CHANNEL,
                        DriveThruLibrarySynchronizer.SYNC_COMPLETE_TITLE, DriveThruLibrarySynchronizer.SYNC_COMPLETE_MESSAGE,
                        NotificationAction.reloadCurrentPage("Reload page")));
        assertThat(recorder.lastOutcome()).isEqualTo("success");
    }

    @Test
    void knownCustomerIdIsKeptAndEmptyBatchesSkipCatalog() throws NoValidTokenException {
        activeSession(CORE);
        when(driveThruRPGService.streamOwnedProductBatches(any(), any())).thenAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(), "batch-customer"));
            return DriveThruLibrarySnapshot.of(List.of(), "snapshot-customer", NOW);
        });

        subject.startInitialSync(session, null, FINGERPRINT, token("own-customer"), generation);

        DriveThruUserDetails details = (DriveThruUserDetails) sessionAuthentication().getPrincipal();
        assertThat(details.getCustomerId()).isEqualTo("own-customer");
        assertThat(names(sessionAuthentication().getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook");
        assertThat(state().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(state().appliedBatches()).isEqualTo(1);
        assertThat(events).isEmpty();
        verifyNoInteractions(catalogReferenceQuery);
    }

    @Test
    void missingCustomerIdStaysUnknownWhenUpstreamHasNone() throws NoValidTokenException {
        activeSession();
        when(driveThruRPGService.streamOwnedProductBatches(any(), any())).thenAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(NILE_PRODUCT), null));
            return DriveThruLibrarySnapshot.of(List.of(NILE_PRODUCT), null, NOW);
        });

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        DriveThruUserDetails details = (DriveThruUserDetails) sessionAuthentication().getPrincipal();
        assertThat(details.getCustomerId()).isNull();
        assertThat(details.ownedCodexIds()).containsExactly(NILE);
    }

    @Test
    void coordinatorReloadValidatesGenerationBeforeCommit() throws NoValidTokenException {
        activeSession();
        subject.setLibraryLoadCoordinator(coordinator);
        DrivethruToken sessionToken = token(CUSTOMER_ID);
        when(coordinator.reloadCoordinated(eq(FINGERPRINT), any(), any(), any())).thenAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(LISTENER_ARGUMENT);
            Runnable preCommitValidator = invocation.getArgument(VALIDATOR_ARGUMENT);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(AYSLE_PRODUCT), CUSTOMER_ID));
            preCommitValidator.run();
            return DriveThruLibrarySnapshot.of(List.of(AYSLE_PRODUCT), CUSTOMER_ID, NOW);
        });

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, sessionToken, generation);

        assertThat(names(sessionAuthentication().getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_sourcebook-aysle");
        assertThat(state().status()).isEqualTo(SyncStatus.COMPLETED);
        verify(driveThruRPGService, never()).streamOwnedProductBatches(any(), any());
    }

    @Test
    void coordinatorPreCommitValidatorDetachesSupersededGeneration() throws NoValidTokenException {
        activeSession();
        subject.setLibraryLoadCoordinator(coordinator);
        UUID newer = UUID.randomUUID();
        when(coordinator.reloadCoordinated(eq(FINGERPRINT), any(), any(), any())).thenAnswer(invocation -> {
            session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, DriveThruSessionSyncState.running(newer, NOW));
            Runnable preCommitValidator = invocation.getArgument(VALIDATOR_ARGUMENT);
            preCommitValidator.run();
            return DriveThruLibrarySnapshot.of(List.of(), null, NOW);
        });

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(state().syncGenerationId()).isEqualTo(newer);
        assertThat(state().status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(recorder.lastOutcome()).isEqualTo("superseded");
        assertThat(events).containsExactly(startedEvent());
    }

    @Test
    void inactiveGenerationNeverStartsStreaming() throws NoValidTokenException {
        Runnable[] inactiveSetups = {
            () -> session.setAttribute(DriveThruSessionSyncState.LOGGED_OUT_KEY, Boolean.TRUE),
            () -> session.removeAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR),
            () -> session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, OTHER_FINGERPRINT),
            () -> session.removeAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY),
            () -> session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                    DriveThruSessionSyncState.running(UUID.randomUUID(), NOW)),
        };

        for (Runnable inactive : inactiveSetups) {
            activeSession(CORE);
            session.removeAttribute(DriveThruSessionSyncState.LOGGED_OUT_KEY);
            inactive.run();

            subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

            assertThat(recorder.lastOutcome()).isEqualTo("superseded");
            assertThat(names(sessionAuthentication().getAuthorities()))
                    .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook");
        }
        verify(driveThruRPGService, never()).streamOwnedProductBatches(any(), any());
        assertThat(events).hasSize(inactiveSetups.length).allMatch(startedEvent()::equals);
    }

    @Test
    void newerGenerationDuringStreamingStopsBatchApplication() throws NoValidTokenException {
        activeSession();
        UUID newer = UUID.randomUUID();
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, DriveThruSessionSyncState.running(newer, NOW));
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), null));
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), null, NOW);
        });

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(names(sessionAuthentication().getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER");
        assertThat(state().syncGenerationId()).isEqualTo(newer);
        assertThat(state().appliedBatches()).isZero();
        assertThat(recorder.lastOutcome()).isEqualTo("superseded");
        assertThat(events).containsExactly(startedEvent());
    }

    @Test
    void generationSupersededAfterLastBatchIsNotCompleted() throws NoValidTokenException {
        activeSession();
        UUID newer = UUID.randomUUID();
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), null));
            session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, DriveThruSessionSyncState.running(newer, NOW));
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), null, NOW);
        });

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(state().status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(state().syncGenerationId()).isEqualTo(newer);
        assertThat(recorder.lastOutcome()).isEqualTo("superseded");
        assertThat(events).containsExactly(startedEvent());
    }

    @Test
    void batchRequiresDriveThruAuthenticationInSession() throws NoValidTokenException {
        ApiKeyAuthenticationToken forged = ApiKeyAuthenticationToken.unauthenticated("raw-key");
        forged.setAuthenticated(true);
        Object[] contexts = {
            null,
            new SecurityContextImpl(new TestingAuthenticationToken("u", null, "ROLE_core-rulebook")),
            new SecurityContextImpl(forged),
        };
        streamAnswer(invocation -> {
            LibraryBatchListener listener = invocation.getArgument(1);
            listener.onBatch(new DriveThruLibraryBatch(1, List.of(CORE_PRODUCT), null));
            return DriveThruLibrarySnapshot.of(List.of(CORE_PRODUCT), null, NOW);
        });

        for (Object context : contexts) {
            activeSession();
            session.setAttribute(CONTEXT_KEY, context);

            subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

            assertThat(session.getAttribute(CONTEXT_KEY)).isSameAs(context);
            assertThat(state().status()).isEqualTo(SyncStatus.RUNNING);
            assertThat(state().appliedBatches()).isZero();
            assertThat(recorder.lastOutcome()).isEqualTo("superseded");
        }
    }

    @Test
    void completionWithoutDriveThruAuthenticationOnlyMarksStateCompleted() throws NoValidTokenException {
        ApiKeyAuthenticationToken forged = ApiKeyAuthenticationToken.unauthenticated("raw-key");
        forged.setAuthenticated(true);
        Object[] contexts = {
            null,
            new SecurityContextImpl(new TestingAuthenticationToken("u", null, "ROLE_core-rulebook")),
            new SecurityContextImpl(forged),
        };
        streamAnswer(invocation -> DriveThruLibrarySnapshot.of(List.of(), CUSTOMER_ID, NOW));

        for (Object context : contexts) {
            activeSession();
            session.setAttribute(CONTEXT_KEY, context);

            subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

            assertThat(session.getAttribute(CONTEXT_KEY)).isSameAs(context);
            assertThat(state().status()).isEqualTo(SyncStatus.COMPLETED);
            assertThat(recorder.lastOutcome()).isEqualTo("success");
        }
    }

    @Test
    void expiredTokenRequiresReauthentication() throws NoValidTokenException {
        activeSession(CORE);
        when(driveThruRPGService.streamOwnedProductBatches(any(), any())).thenThrow(new NoValidTokenException());

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(state().status()).isEqualTo(SyncStatus.REAUTH_REQUIRED);
        assertThat(names(sessionAuthentication().getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook");
        assertThat(events).containsExactly(startedEvent(), UserNotificationRequested.error(CHANNEL,
                DriveThruLibrarySynchronizer.REAUTH_REQUIRED_TITLE, DriveThruLibrarySynchronizer.REAUTH_REQUIRED_MESSAGE,
                NotificationAction.navigateUrl("Sign in again", "/login")));
        UserNotificationRequested reauth = (UserNotificationRequested) events.get(1);
        assertThat(reauth.severity()).isEqualTo(NotificationSeverity.ERROR);
        assertThat(reauth.target()).isEqualTo(new NotificationTarget.SessionChannel(CHANNEL));
        assertThat(reauth.action().kind()).isEqualTo(NotificationActionKind.NAVIGATE_URL);
        assertThat(recorder.lastOutcome()).isEqualTo("reauth-required");
        assertThat(recorder.lastError()).hasMessage("DriveThruRPG library sync reauth-required").hasNoCause();
    }

    @Test
    void expiredTokenAfterLogoutIsIgnored() throws NoValidTokenException {
        activeSession();
        streamAnswer(invocation -> {
            session.setAttribute(DriveThruSessionSyncState.LOGGED_OUT_KEY, Boolean.TRUE);
            throw new NoValidTokenException();
        });

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(state().status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(events).containsExactly(startedEvent());
    }

    @Test
    void upstreamFailureMarksGenerationFailed() throws NoValidTokenException {
        activeSession();
        when(driveThruRPGService.streamOwnedProductBatches(any(), any()))
                .thenThrow(new IllegalArgumentException("upstream broke"));

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(state().status()).isEqualTo(SyncStatus.FAILED);
        assertThat(events).containsExactly(startedEvent(), failedEvent());
        assertThat(recorder.lastOutcome()).isEqualTo("error");
        assertThat(recorder.lastError()).hasMessage("DriveThruRPG library sync error").hasNoCause();
    }

    @Test
    void upstreamFailureAfterSupersessionOrInvalidationIsIgnored() throws NoValidTokenException {
        activeSession();
        UUID newer = UUID.randomUUID();
        streamAnswer(invocation -> {
            session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, DriveThruSessionSyncState.running(newer, NOW));
            throw new IllegalArgumentException("upstream broke");
        });

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(state().syncGenerationId()).isEqualTo(newer);
        assertThat(state().status()).isEqualTo(SyncStatus.RUNNING);

        activeSession();
        streamAnswer(invocation -> {
            session.invalidate();
            throw new IllegalArgumentException("upstream broke");
        });

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(session.isInvalid()).isTrue();
        assertThat(events).containsExactly(startedEvent(), startedEvent());
    }

    @Test
    void illegalStateDuringStreamingIsTreatedAsSupersession() throws NoValidTokenException {
        activeSession();
        when(driveThruRPGService.streamOwnedProductBatches(any(), any()))
                .thenThrow(new IllegalStateException("session gone"));

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(state().status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(recorder.lastOutcome()).isEqualTo("superseded");
        assertThat(events).containsExactly(startedEvent());
    }

    @Test
    void invalidatedSessionDetachesWorker() throws NoValidTokenException {
        activeSession();
        session.invalidate();

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(recorder.lastOutcome()).isEqualTo("superseded");
        verify(driveThruRPGService, never()).streamOwnedProductBatches(any(), any());
    }

    @Test
    void sessionInvalidatedDuringCatalogLookupDetachesWorker() throws NoValidTokenException {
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

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(recorder.lastOutcome()).isEqualTo("superseded");
        assertThat(events).containsExactly(startedEvent());
    }

    @Test
    void rejectedTaskMarksActiveGenerationFailed() {
        subject = synchronizer(task -> {
            throw new TaskRejectedException("executor saturated");
        });
        activeSession();

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(state().status()).isEqualTo(SyncStatus.FAILED);
        assertThat(events).containsExactly(startedEvent(), failedEvent());
        verifyNoInteractions(driveThruRPGService);
    }

    @Test
    void rejectedTaskForSupersededGenerationIsIgnored() {
        subject = synchronizer(task -> {
            throw new TaskRejectedException("executor saturated");
        });
        activeSession();
        UUID newer = UUID.randomUUID();
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, DriveThruSessionSyncState.running(newer, NOW));

        subject.startInitialSync(session, CHANNEL, FINGERPRINT, token(null), generation);

        assertThat(state().status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(state().syncGenerationId()).isEqualTo(newer);
        assertThat(events).containsExactly(startedEvent());
    }

    @Test
    void manualReloadRequiresStoredDriveThruSession() {
        GenerationAwareSecurityContextRepository repository = new GenerationAwareSecurityContextRepository();
        MockHttpServletResponse response = new MockHttpServletResponse();
        ApiKeyAuthenticationToken forged = ApiKeyAuthenticationToken.unauthenticated("raw-key");
        forged.setAuthenticated(true);
        Object[][] invalidSessions = {
            {null, new SecurityContextImpl(SecurityTestFixtures.authenticated(CORE))},
            {FINGERPRINT, "not-a-security-context"},
            {FINGERPRINT, new SecurityContextImpl(new TestingAuthenticationToken("u", null))},
            {FINGERPRINT, new SecurityContextImpl(forged)},
            {FINGERPRINT, new SecurityContextImpl(
                    ApiKeyAuthenticationToken.authenticated(new DriveThruUserDetails(null, List.of(CORE))))},
        };

        assertThat(subject.startManualReload(null, CHANNEL, repository, new MockHttpServletRequest(), response))
                .isFalse();
        for (Object[] attributes : invalidSessions) {
            MockHttpSession candidate = new MockHttpSession();
            candidate.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, attributes[0]);
            candidate.setAttribute(CONTEXT_KEY, attributes[1]);
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setSession(candidate);

            assertThat(subject.startManualReload(candidate, CHANNEL, repository, request, response)).isFalse();
            assertThat(candidate.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isNull();
        }
        assertThat(events).isEmpty();
        verifyNoInteractions(driveThruRPGService);
    }

    @Test
    void manualReloadStartsNewGenerationKeepingCurrentOwnership() throws NoValidTokenException {
        GenerationAwareSecurityContextRepository repository = new GenerationAwareSecurityContextRepository();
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

        boolean started = subject.startManualReload(session, CHANNEL, repository, request,
                new MockHttpServletResponse());
        SecurityContextHolder.clearContext();

        assertThat(started).isTrue();
        assertThat(authoritiesAtStreamStart).containsExactly(List.of("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook"));
        assertThat(names(sessionAuthentication().getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-nile");
        assertThat(state().syncGenerationId()).isNotEqualTo(generation);
        assertThat(state().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(events).containsExactly(startedEvent(), UserNotificationRequested.success(CHANNEL,
                DriveThruLibrarySynchronizer.SYNC_COMPLETE_TITLE, DriveThruLibrarySynchronizer.SYNC_COMPLETE_MESSAGE,
                NotificationAction.reloadCurrentPage("Reload page")));
    }

    private DriveThruLibrarySynchronizer synchronizer(final TaskExecutor executor) {
        return new DriveThruLibrarySynchronizer(
                driveThruRPGService, catalogReferenceQuery, executor, events::add, recorder.registry());
    }

    private void activeSession(final String... owned) {
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, DriveThruSessionSyncState.running(generation, NOW));
        session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(ApiKeyAuthenticationToken.authenticated(
                new DriveThruUserDetails(token(null), List.of(owned)))));
    }

    private void streamAnswer(final Answer<DriveThruLibrarySnapshot> answer) throws NoValidTokenException {
        doAnswer(answer).when(driveThruRPGService).streamOwnedProductBatches(any(), any());
    }

    private DriveThruSessionSyncState state() {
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

    private static CatalogPublicationReference reference(final String codexId) {
        return new CatalogPublicationReference(UUID.nameUUIDFromBytes(codexId.getBytes()), codexId, codexId);
    }
}
