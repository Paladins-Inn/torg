/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.token.DrivethruToken;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link LibrarySyncMergeFilter} (ADR-023): a request takes a newer revision of
 * its library sync run over into the session (publication roles united, none once cancelled, customer id and the
 * worker's renewed token handed over), restarts interrupted runs and runs a warm registry does not know although they
 * are older than the stale timeout, and leaves every other request untouched.
 */
class LibrarySyncMergeFilterTest {

    private static final String CONTEXT_KEY = HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;
    private static final String CHANNEL = "channel-1";
    private static final String REPLICA = "pod-a";
    private static final ApiKeyFingerprint FINGERPRINT = ApiKeyFingerprint.of("merge-key");
    private static final ApiKeyFingerprint OTHER_FINGERPRINT = ApiKeyFingerprint.of("other-merge-key");
    private static final Instant START = Instant.parse("2026-12-15T10:00:00Z");
    private static final long EPOCH = START.toEpochMilli();
    private static final LibrarySyncProperties PROPERTIES = LibrarySyncProperties.defaults();
    private static final Duration PAST_STALE = PROPERTIES.staleTimeout().plusSeconds(1);
    private static final int MERGED_REVISION = 2;
    private static final int AHEAD_OF_REGISTRY = 5;

    private final LibrarySyncRegistryTest.MutableClock clock = new LibrarySyncRegistryTest.MutableClock(START);
    private final DriveThruLibrarySynchronizer synchronizer = mock(DriveThruLibrarySynchronizer.class);
    private final GenerationAwareSecurityContextRepository contextRepository =
            new GenerationAwareSecurityContextRepository();
    private final UUID runId = UUID.randomUUID();
    private final MockHttpSession session = new MockHttpSession();
    private LibrarySyncRegistry registry;
    private LibrarySyncMergeFilter filter;
    private MockFilterChain chain;

    @BeforeEach
    void setUp() {
        registry = new LibrarySyncRegistry(PROPERTIES.registryTtl(), clock);
        filter = new LibrarySyncMergeFilter(registry, synchronizer, contextRepository, PROPERTIES, clock);
        when(synchronizer.latestToken(any())).thenReturn(Optional.empty());
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void constructorRequiresEveryCollaborator() {
        assertThatThrownBy(() -> new LibrarySyncMergeFilter(null, synchronizer, contextRepository, PROPERTIES, clock))
                .hasMessage("registry is marked non-null but is null");
        assertThatThrownBy(() -> new LibrarySyncMergeFilter(registry, null, contextRepository, PROPERTIES, clock))
                .hasMessage("synchronizer is marked non-null but is null");
        assertThatThrownBy(() -> new LibrarySyncMergeFilter(registry, synchronizer, null, PROPERTIES, clock))
                .hasMessage("contextRepository is marked non-null but is null");
        assertThatThrownBy(() -> new LibrarySyncMergeFilter(registry, synchronizer, contextRepository, null, clock))
                .hasMessage("properties is marked non-null but is null");
        assertThatThrownBy(() -> new LibrarySyncMergeFilter(registry, synchronizer, contextRepository, PROPERTIES,
                null)).hasMessage("clock is marked non-null but is null");
    }

    @Test
    void requestWithoutSessionPassesUnchanged() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(request.getSession(false)).isNull();
        verifyNoInteractions(synchronizer);
    }

    @Test
    void sessionsWithoutAnActiveDriveThruRunPassUnchanged() throws ServletException, IOException {
        running(List.of(AYSLE), null);
        ApiKeyAuthenticationToken forged = ApiKeyAuthenticationToken.unauthenticated("raw-key");
        forged.setAuthenticated(true);
        Object[][] sessions = {
            {null, FINGERPRINT, context(CORE)},
            {"RUNNING", FINGERPRINT, context(CORE)},
            {DriveThruSessionSyncState.running(runId, START).withStatus(SyncStatus.COMPLETED), FINGERPRINT,
                context(CORE)},
            {DriveThruSessionSyncState.idle(runId, START), FINGERPRINT, context(CORE)},
            {DriveThruSessionSyncState.running(runId, START), null, context(CORE)},
            {DriveThruSessionSyncState.running(runId, START), FINGERPRINT, "not-a-context"},
            {DriveThruSessionSyncState.running(runId, START), FINGERPRINT,
                new SecurityContextImpl(new TestingAuthenticationToken("u", null, "ROLE_core-rulebook"))},
            {DriveThruSessionSyncState.running(runId, START), FINGERPRINT, new SecurityContextImpl(forged)},
            {DriveThruSessionSyncState.running(runId, START), FINGERPRINT, new SecurityContextImpl(
                ApiKeyAuthenticationToken.authenticated(new DriveThruUserDetails(null, List.of(CORE))))},
        };

        for (Object[] attributes : sessions) {
            MockHttpSession candidate = new MockHttpSession();
            candidate.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, attributes[0]);
            candidate.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, attributes[1]);
            candidate.setAttribute(CONTEXT_KEY, attributes[2]);

            doFilter(candidate);

            assertThat(candidate.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isSameAs(attributes[0]);
            assertThat(candidate.getAttribute(CONTEXT_KEY)).isSameAs(attributes[2]);
            assertThat(chain.getRequest()).isNotNull();
        }
        verifyNoInteractions(synchronizer);
    }

    @Test
    void newerRevisionUnitesTheRolesAndTakesTheStatusOver() throws ServletException, IOException {
        activeSession(CORE);
        running(List.of(AYSLE), null);
        running(List.of(NILE), null);

        doFilter(session);

        assertThat(names(sessionAuthentication().getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-aysle",
                        "ROLE_sourcebook-nile");
        assertThat(sessionState()).isEqualTo(new DriveThruSessionSyncState(runId, SyncStatus.RUNNING, START,
                MERGED_REVISION));
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(sessionAuthentication());

        registry.apply(state(SyncStatus.COMPLETED, List.of(), null));
        doFilter(session);

        assertThat(sessionState().status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(names(sessionAuthentication().getAuthorities())).hasSize(4);
        verify(synchronizer, never()).restartRun(any(), any(), any(), any());
    }

    @Test
    void sameRevisionAndStatusLeaveTheSessionAlone() throws ServletException, IOException {
        activeSession(CORE);
        running(List.of(AYSLE), null);
        doFilter(session);
        Object mergedContext = session.getAttribute(CONTEXT_KEY);

        doFilter(session);

        assertThat(session.getAttribute(CONTEXT_KEY)).isSameAs(mergedContext);
        verify(synchronizer, never()).restartRun(any(), any(), any(), any());
    }

    @Test
    void changedStatusIsTakenOverEvenWithoutANewerRevision() throws ServletException, IOException {
        activeSession(CORE);
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                new DriveThruSessionSyncState(runId, SyncStatus.RUNNING, START, AHEAD_OF_REGISTRY));
        registry.apply(state(SyncStatus.FAILED, List.of(AYSLE), null));

        doFilter(session);

        assertThat(sessionState().status()).isEqualTo(SyncStatus.FAILED);
        assertThat(sessionState().appliedBatches()).isEqualTo(1);
        assertThat(names(sessionAuthentication().getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-aysle");
    }

    @Test
    void cancelledOrCancelRequestedRunsLeaveNoPublicationRole() throws ServletException, IOException {
        activeSession(CORE, AYSLE);
        running(List.of(NILE), null);
        registry.apply(new LibrarySyncCancelRequested(runId, FINGERPRINT, START));

        doFilter(session);

        assertThat(sessionState().status()).isEqualTo(SyncStatus.CANCEL_REQUESTED);
        assertThat(names(sessionAuthentication().getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER");

        UUID cancelledRun = UUID.randomUUID();
        activeSession(cancelledRun, CORE);
        registry.apply(new LibrarySyncState(cancelledRun, FINGERPRINT, CHANNEL, REPLICA, EPOCH,
                SyncStatus.CANCELLED, List.of(NILE), null, START));

        doFilter(session);

        assertThat(sessionState().status()).isEqualTo(SyncStatus.CANCELLED);
        assertThat(names(sessionAuthentication().getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER");
    }

    @Test
    void runOfAnotherKeyIsNeverMerged() throws ServletException, IOException {
        activeSession(CORE);
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, OTHER_FINGERPRINT);
        Object context = session.getAttribute(CONTEXT_KEY);
        Object state = session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY);
        running(List.of(AYSLE), null);

        doFilter(session);

        assertThat(session.getAttribute(CONTEXT_KEY)).isSameAs(context);
        assertThat(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isSameAs(state);
    }

    @Test
    void customerIdOfTheRunFillsOnlyAMissingOne() throws ServletException, IOException {
        activeSession(CORE);
        running(List.of(), CUSTOMER_ID);

        doFilter(session);

        assertThat(principal().getCustomerId()).isEqualTo(CUSTOMER_ID);

        UUID knownCustomerRun = UUID.randomUUID();
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                DriveThruSessionSyncState.running(knownCustomerRun, START));
        session.setAttribute(CONTEXT_KEY, context(token("own-customer"), CORE));
        registry.apply(new LibrarySyncState(knownCustomerRun, FINGERPRINT, CHANNEL, REPLICA, EPOCH,
                SyncStatus.RUNNING, List.of(AYSLE), CUSTOMER_ID, START));

        doFilter(session);

        assertThat(principal().getCustomerId()).isEqualTo("own-customer");

        UUID unknownCustomerRun = UUID.randomUUID();
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                DriveThruSessionSyncState.running(unknownCustomerRun, START));
        session.setAttribute(CONTEXT_KEY, context(token(null), CORE));
        registry.apply(new LibrarySyncState(unknownCustomerRun, FINGERPRINT, CHANNEL, REPLICA, EPOCH,
                SyncStatus.RUNNING, List.of(AYSLE), null, START));

        doFilter(session);

        assertThat(principal().getCustomerId()).isNull();
        assertThat(principal().ownedCodexIds()).containsExactly(CORE, AYSLE);
    }

    @Test
    void workersRenewedTokenIsHandedOverToTheSession() throws ServletException, IOException {
        activeSession(CORE);
        DrivethruToken renewed = token(null);
        renewed.setAccessToken("renewed-access");
        when(synchronizer.latestToken(runId)).thenReturn(Optional.of(renewed));
        running(List.of(AYSLE), CUSTOMER_ID);

        doFilter(session);

        assertThat(principal().token().getAccessToken()).isEqualTo("renewed-access");
        assertThat(principal().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(renewed.getCustomerId()).as("the handed-over token is copied, never changed").isNull();
    }

    @Test
    void interruptedRunIsRestartedKeepingWhatThisRequestMerged() throws ServletException, IOException {
        activeSession(CORE);
        session.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, CHANNEL);
        running(List.of(AYSLE), null);
        registry.apply(new LibrarySyncInterrupted(runId, EPOCH, REPLICA, START));
        when(synchronizer.restartRun(eq(runId), eq(CHANNEL), eq(FINGERPRINT), any())).thenReturn(true);

        doFilter(session);

        assertThat(sessionState()).isEqualTo(new DriveThruSessionSyncState(runId, SyncStatus.RUNNING, START,
                MERGED_REVISION));
        assertThat(names(sessionAuthentication().getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-aysle");
        verify(synchronizer).restartRun(eq(runId), eq(CHANNEL), eq(FINGERPRINT), any());
    }

    @Test
    void interruptedRunAlreadyRestartedOnThisReplicaKeepsTheInterruptedState() throws ServletException,
            IOException {
        activeSession(CORE);
        session.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, 1);
        running(List.of(), null);
        registry.apply(new LibrarySyncInterrupted(runId, EPOCH, REPLICA, START));

        doFilter(session);

        assertThat(sessionState().status()).isEqualTo(SyncStatus.INTERRUPTED);
        verify(synchronizer).restartRun(eq(runId), isNull(), eq(FINGERPRINT), any());
    }

    @Test
    void interruptedSessionStateIsRestartedAgainWithoutANewRevision() throws ServletException, IOException {
        activeSession(CORE);
        running(List.of(), null);
        registry.apply(new LibrarySyncInterrupted(runId, EPOCH, REPLICA, START));
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                new DriveThruSessionSyncState(runId, SyncStatus.INTERRUPTED, START, MERGED_REVISION));
        Object context = session.getAttribute(CONTEXT_KEY);
        when(synchronizer.restartRun(eq(runId), isNull(), eq(FINGERPRINT), any())).thenReturn(true);

        doFilter(session);

        assertThat(sessionState()).isEqualTo(new DriveThruSessionSyncState(runId, SyncStatus.RUNNING, START,
                MERGED_REVISION));
        assertThat(sessionAuthentication().getPrincipal())
                .isSameAs(((SecurityContext) context).getAuthentication().getPrincipal());
    }

    @Test
    void unknownRunOfAWarmRegistryOlderThanTheStaleTimeoutIsRestarted() throws ServletException, IOException {
        activeSession(CORE);
        session.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, CHANNEL);
        clock.advance(PAST_STALE);
        when(synchronizer.restartRun(eq(runId), eq(CHANNEL), eq(FINGERPRINT), any())).thenReturn(true);

        doFilter(session);

        assertThat(sessionState()).isEqualTo(DriveThruSessionSyncState.running(runId, START));
        assertThat(names(sessionAuthentication().getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook");
        verify(synchronizer).restartRun(eq(runId), eq(CHANNEL), eq(FINGERPRINT), any());
    }

    @Test
    void unknownRunOfAColdRegistryOrAYoungRunIsLeftAlone() throws ServletException, IOException {
        activeSession(CORE);
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                DriveThruSessionSyncState.running(runId, START.minus(PAST_STALE)));
        Object state = session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY);

        doFilter(session);

        assertThat(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).as("cold registry").isSameAs(state);

        clock.advance(PAST_STALE);
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                DriveThruSessionSyncState.running(runId, clock.instant()));
        state = session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY);

        doFilter(session);

        assertThat(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).as("young run").isSameAs(state);
        verify(synchronizer, never()).restartRun(any(), any(), any(), any());
    }

    @Test
    void unknownRunWhoseRestartWasAlreadyStartedHereStaysAsItIs() throws ServletException, IOException {
        activeSession(CORE);
        clock.advance(PAST_STALE);
        Object state = session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY);

        doFilter(session);

        assertThat(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isSameAs(state);
        verify(synchronizer).restartRun(eq(runId), isNull(), eq(FINGERPRINT), any());
    }

    @Test
    void anotherReaderSignInKeepsItsKindAndGainsTheMergedOwnership() throws ServletException, IOException {
        activeSession(CORE);
        session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(new TestReaderAuthentication(
                new DriveThruUserDetails(token(null), List.of(CORE)))));
        List<String> before = names(sessionAuthentication().getAuthorities());
        running(List.of(AYSLE), null);

        doFilter(session);

        assertThat(sessionAuthentication()).isInstanceOf(TestReaderAuthentication.class);
        assertThat(before).as("before the merge").containsExactly("SSO", "ROLE_core-rulebook");
        assertThat(names(sessionAuthentication().getAuthorities())).as("after the merge (censoring input differs)")
                .containsExactly("SSO", "ROLE_core-rulebook", "ROLE_sourcebook-aysle");
    }

    @Test
    void anotherReaderSignInKeepsItsKindWhenTheRunRestarts() throws ServletException, IOException {
        activeSession(CORE);
        session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(new TestReaderAuthentication(
                new DriveThruUserDetails(token(null), List.of(CORE)))));
        running(List.of(), null);
        registry.apply(new LibrarySyncInterrupted(runId, EPOCH, REPLICA, START));
        when(synchronizer.restartRun(eq(runId), isNull(), eq(FINGERPRINT), any())).thenReturn(true);

        doFilter(session);

        assertThat(sessionState().status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(sessionAuthentication()).isInstanceOf(TestReaderAuthentication.class);
        assertThat(names(sessionAuthentication().getAuthorities())).containsExactly("SSO", "ROLE_core-rulebook");
    }

    @Test
    void sessionInvalidatedDuringTheMergeIsSkipped() throws ServletException, IOException {
        HttpSession invalidated = mock(HttpSession.class);
        when(invalidated.getAttribute(anyString())).thenThrow(new IllegalStateException("session invalidated"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(invalidated);
        chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
        verifyNoInteractions(synchronizer);
    }

    private void doFilter(final HttpSession target) throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(target);
        chain = new MockFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);
    }

    private void running(final List<String> codexIds, final String customerId) {
        registry.apply(state(SyncStatus.RUNNING, codexIds, customerId));
    }

    private LibrarySyncState state(final SyncStatus status, final List<String> codexIds, final String customerId) {
        return new LibrarySyncState(runId, FINGERPRINT, CHANNEL, REPLICA, EPOCH, status, codexIds, customerId,
                clock.instant());
    }

    private void activeSession(final String... owned) {
        activeSession(runId, owned);
    }

    private void activeSession(final UUID run, final String... owned) {
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, DriveThruSessionSyncState.running(run, START));
        session.setAttribute(CONTEXT_KEY, context(owned));
    }

    private static SecurityContext context(final String... owned) {
        return context(token(null), owned);
    }

    private static SecurityContext context(final DrivethruToken token, final String... owned) {
        return new SecurityContextImpl(ApiKeyAuthenticationToken.authenticated(
                new DriveThruUserDetails(token, List.of(owned))));
    }

    private DriveThruSessionSyncState sessionState() {
        return (DriveThruSessionSyncState) session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY);
    }

    private Authentication sessionAuthentication() {
        return ((SecurityContext) session.getAttribute(CONTEXT_KEY)).getAuthentication();
    }

    private DriveThruUserDetails principal() {
        return (DriveThruUserDetails) sessionAuthentication().getPrincipal();
    }
}
