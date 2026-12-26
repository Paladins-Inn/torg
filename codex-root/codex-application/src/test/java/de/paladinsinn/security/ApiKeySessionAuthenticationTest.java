/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.security.SecurityTestFixtures.AYSLE;
import static de.paladinsinn.security.SecurityTestFixtures.CORE;
import static de.paladinsinn.security.SecurityTestFixtures.CUSTOMER_ID;
import static de.paladinsinn.security.SecurityTestFixtures.names;
import static de.paladinsinn.security.SecurityTestFixtures.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link ApiKeySessionAuthentication}: token-first interactive sign-in, synchronous
 * session reuse, header requests sharing a browser session, and session cleanup (ADR-023).
 */
class ApiKeySessionAuthenticationTest {

    private static final String API_KEY = "secret-api-key";
    private static final String OTHER_KEY = "other-api-key";
    private static final String CHANNEL = "channel-1";
    private static final String CONTEXT_KEY = HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;
    private static final ApiKeyFingerprint FINGERPRINT = ApiKeyFingerprint.of(API_KEY);
    private static final ApiKeyFingerprint OTHER_FINGERPRINT = ApiKeyFingerprint.of(OTHER_KEY);

    private final AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
    private final DriveThruRPGService driveThruRPGService = mock(DriveThruRPGService.class);
    private final DriveThruLibrarySynchronizer synchronizer = mock(DriveThruLibrarySynchronizer.class);
    private final HttpSessionCsrfTokenRepository csrfTokenRepository = new HttpSessionCsrfTokenRepository();
    private final GenerationAwareSecurityContextRepository contextRepository =
            new GenerationAwareSecurityContextRepository();
    private final SecurityObservationRecorder recorder = new SecurityObservationRecorder();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private MockHttpSession session;
    private MockHttpServletRequest request;
    private ApiKeySessionAuthentication subject;

    @BeforeEach
    void setUp() {
        subject = new ApiKeySessionAuthentication(authenticationManager, csrfTokenRepository, contextRepository);
        subject.setObservationRegistry(recorder.registry());
        session = new MockHttpSession();
        request = new MockHttpServletRequest();
        request.setSession(session);
        request.setRequestedSessionId(session.getId());
        request.setRequestedSessionIdValid(true);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void constructorsRequireCollaborators() {
        assertThatThrownBy(() -> new ApiKeySessionAuthentication(null, csrfTokenRepository, contextRepository))
                .isInstanceOf(NullPointerException.class).hasMessage("authenticationManager");
        assertThatThrownBy(() -> new ApiKeySessionAuthentication(authenticationManager, null, contextRepository))
                .isInstanceOf(NullPointerException.class).hasMessage("csrfTokenRepository");
        assertThatThrownBy(() -> new ApiKeySessionAuthentication(authenticationManager, csrfTokenRepository, null))
                .isInstanceOf(NullPointerException.class).hasMessage("contextRepository");
        assertThat(subject.getContextRepository()).isSameAs(contextRepository);
    }

    @Test
    void interactiveLoginFallsBackToSynchronousLoginWithoutAsyncCollaborators() {
        when(authenticationManager.authenticate(any())).thenReturn(SecurityTestFixtures.authenticated(CORE));

        Authentication withoutService = subject.authenticateInteractive(API_KEY, CHANNEL, request, response);
        subject.setDriveThruRPGService(driveThruRPGService);
        session.removeAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR);
        Authentication withoutSynchronizer = subject.authenticateInteractive(API_KEY, CHANNEL, request, response);

        assertThat(names(withoutService.getAuthorities())).contains("ROLE_core-rulebook");
        assertThat(names(withoutSynchronizer.getAuthorities())).contains("ROLE_core-rulebook");
        verify(authenticationManager, times(2)).authenticate(any());
        verifyNoInteractions(driveThruRPGService, synchronizer);
        assertThat(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isNull();
    }

    @Test
    void cacheHitGrantsFullOwnershipImmediatelyAndRotatesSessionAndCsrf() throws NoValidTokenException {
        enableInteractive();
        DrivethruToken upstream = token(null);
        upstream.setApplicationKey(API_KEY);
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(upstream);
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.of(
                new DriveThruLibrarySynchronizer.CachedLibraryResolution(List.of(CORE, AYSLE), CUSTOMER_ID)));
        CsrfToken csrfBefore = csrfTokenRepository.generateToken(request);
        csrfTokenRepository.saveToken(csrfBefore, request, response);
        String sessionIdBefore = session.getId();

        Authentication result = subject.authenticateInteractive("  " + API_KEY + "  ", CHANNEL, request, response);

        assertThat(names(result.getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-aysle");
        DriveThruUserDetails details = (DriveThruUserDetails) result.getPrincipal();
        assertThat(details.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(details.token()).isNotSameAs(upstream);
        assertThat(details.token().getApplicationKey()).isNull();
        assertThat(session.getId()).isNotEqualTo(sessionIdBefore);
        assertThat(csrfTokenRepository.loadToken(request)).isNull();
        CsrfToken rotated = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        assertThat(rotated.getToken()).isNotEqualTo(csrfBefore.getToken());
        assertThat(syncState().status()).isEqualTo(SyncStatus.IDLE);
        assertThat(session.getAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR)).isEqualTo(FINGERPRINT);
        assertThat(session.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR)).isEqualTo(CHANNEL);
        assertThat(storedAuthentication()).isSameAs(result);
        assertThat(recorder.lastOutcome()).isEqualTo("success");
        verify(synchronizer).notifyCachedReady(CHANNEL);
        verify(synchronizer, never()).startRun(any(), any(), any(), any());
    }

    @Test
    void cacheHitNeverOverwritesKnownCustomerIdAndToleratesMissingCachedCustomer() throws NoValidTokenException {
        enableInteractive();
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(token("own-customer"));
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.of(
                new DriveThruLibrarySynchronizer.CachedLibraryResolution(List.of(CORE), "cached-customer")));

        Authentication known = subject.authenticateInteractive(API_KEY, CHANNEL, request, response);

        when(driveThruRPGService.getToken(API_KEY)).thenReturn(token(null));
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.of(
                new DriveThruLibrarySynchronizer.CachedLibraryResolution(List.of(CORE), null)));

        Authentication unknown = subject.authenticateInteractive(API_KEY, CHANNEL, request, response);

        assertThat(((DriveThruUserDetails) known.getPrincipal()).getCustomerId()).isEqualTo("own-customer");
        assertThat(((DriveThruUserDetails) unknown.getPrincipal()).getCustomerId()).isNull();
    }

    @Test
    void cacheMissStartsBackgroundSyncWithFreeTierOnlyAndGeneratedChannel() throws NoValidTokenException {
        enableInteractive();
        DrivethruToken upstream = token(CUSTOMER_ID);
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(upstream);
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.empty());

        Authentication result = subject.authenticateInteractive(API_KEY, null, request, response);

        assertThat(names(result.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER");
        DriveThruSessionSyncState state = syncState();
        assertThat(state.status()).isEqualTo(SyncStatus.RUNNING);
        Object channel = session.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR);
        assertThat(channel).isInstanceOfSatisfying(String.class, id -> assertThat(UUID.fromString(id)).isNotNull());
        ArgumentCaptor<DrivethruToken> sessionToken = ArgumentCaptor.forClass(DrivethruToken.class);
        verify(synchronizer).startRun(
                eq(state.syncGenerationId()), eq((String) channel), eq(FINGERPRINT), sessionToken.capture());
        assertThat(sessionToken.getValue()).isSameAs(((DriveThruUserDetails) result.getPrincipal()).token());
        assertThat(sessionToken.getValue()).isNotSameAs(upstream);
        verify(synchronizer, never()).notifyCachedReady(anyString());
    }

    @Test
    void cacheMissKeepsPartialOwnershipAndChannelOfSameKey() throws NoValidTokenException {
        enableInteractive();
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(token(CUSTOMER_ID));
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.empty());
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);
        session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(SecurityTestFixtures.authenticated(CORE)));
        session.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, "existing-channel");

        Authentication result = subject.authenticateInteractive(API_KEY, "   ", request, response);

        assertThat(names(result.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook");
        verify(synchronizer).startRun(any(), eq("existing-channel"), eq(FINGERPRINT), any());
    }

    @Test
    void cacheMissDiscardsOwnershipThatDoesNotBelongToTheSameKey() throws NoValidTokenException {
        enableInteractive();
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(token(CUSTOMER_ID));
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.empty());
        ApiKeyAuthenticationToken forged = ApiKeyAuthenticationToken.unauthenticated(API_KEY);
        forged.setAuthenticated(true);
        Object[][] sessions = {
            {null, new SecurityContextImpl(SecurityTestFixtures.authenticated(CORE))},
            {OTHER_FINGERPRINT, new SecurityContextImpl(SecurityTestFixtures.authenticated(CORE))},
            {FINGERPRINT, null},
            {FINGERPRINT, new SecurityContextImpl(new TestingAuthenticationToken("u", null, "ROLE_core-rulebook"))},
            {FINGERPRINT, new SecurityContextImpl(forged)},
        };

        for (Object[] attributes : sessions) {
            MockHttpServletRequest fresh = new MockHttpServletRequest();
            MockHttpSession freshSession = new MockHttpSession();
            freshSession.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, attributes[0]);
            freshSession.setAttribute(CONTEXT_KEY, attributes[1]);
            freshSession.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, "");
            fresh.setSession(freshSession);

            Authentication result = subject.authenticateInteractive(API_KEY, null, fresh, response);

            assertThat(names(result.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER");
            assertThat(freshSession.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR))
                    .asString().isNotBlank();
        }
    }

    @Test
    void cacheMissWithTheSameKeyAttachesToTheStillActiveRun() throws NoValidTokenException {
        enableInteractive();
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(token(CUSTOMER_ID));
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.empty());
        DriveThruSessionSyncState running = state(SyncStatus.RUNNING);
        when(synchronizer.isActiveRun(running)).thenReturn(true);
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);
        session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(SecurityTestFixtures.authenticated(CORE)));
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, running);
        session.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, "existing-channel");
        String sessionIdBefore = session.getId();

        Authentication result = subject.authenticateInteractive(API_KEY, null, request, response);

        assertThat(names(result.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook");
        assertThat(syncState()).as("the run continues (ADR-023)").isSameAs(running);
        assertThat(storedAuthentication()).isSameAs(result);
        assertThat(session.getId()).isNotEqualTo(sessionIdBefore);
        verify(synchronizer, never()).startRun(any(), any(), any(), any());
        verify(synchronizer, never()).notifyCachedReady(anyString());
    }

    @Test
    void cacheMissStartsANewRunWhenTheActiveRunBelongsToAnotherKeyOrHasEnded() throws NoValidTokenException {
        enableInteractive();
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(token(CUSTOMER_ID));
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.empty());
        DriveThruSessionSyncState otherKeyRun = state(SyncStatus.RUNNING);
        DriveThruSessionSyncState endedRun = state(SyncStatus.COMPLETED);
        when(synchronizer.isActiveRun(otherKeyRun)).thenReturn(true);
        Object[][] sessions = {
            {OTHER_FINGERPRINT, otherKeyRun},
            {FINGERPRINT, endedRun},
        };

        for (Object[] attributes : sessions) {
            MockHttpServletRequest fresh = new MockHttpServletRequest();
            MockHttpSession freshSession = new MockHttpSession();
            freshSession.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, attributes[0]);
            freshSession.setAttribute(CONTEXT_KEY, new SecurityContextImpl(SecurityTestFixtures.authenticated()));
            freshSession.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, attributes[1]);
            fresh.setSession(freshSession);

            subject.authenticateInteractive(API_KEY, CHANNEL, fresh, response);

            DriveThruSessionSyncState started = (DriveThruSessionSyncState) freshSession.getAttribute(
                    DriveThruSessionSyncState.SYNC_STATE_KEY);
            assertThat(started).isNotSameAs(attributes[1]);
            assertThat(started.status()).isEqualTo(SyncStatus.RUNNING);
            verify(synchronizer).startRun(eq(started.syncGenerationId()), eq(CHANNEL), eq(FINGERPRINT), any());
        }
    }

    @Test
    void invalidKeyIsRejectedBeforeAnySessionIsCreated() throws NoValidTokenException {
        enableInteractive();
        MockHttpServletRequest sessionless = new MockHttpServletRequest();
        when(driveThruRPGService.getToken(API_KEY)).thenThrow(new NoValidTokenException(API_KEY));

        assertThatThrownBy(() -> subject.authenticateInteractive(API_KEY, CHANNEL, sessionless, response))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid DriveThruRPG API key.");

        assertThat(sessionless.getSession(false)).isNull();
        assertThat(recorder.lastOutcome()).isEqualTo("rejected");
        assertThat(recorder.lastError().getMessage()).doesNotContain(API_KEY);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(synchronizer);
    }

    @Test
    void upstreamRuntimeFailuresAreRethrownWithSanitizedOutcome() throws NoValidTokenException {
        enableInteractive();
        BadCredentialsException rejected = new BadCredentialsException("bad");
        IllegalArgumentException broken = new IllegalArgumentException("broken " + API_KEY);
        when(driveThruRPGService.getToken(API_KEY)).thenThrow(rejected).thenThrow(broken);

        assertThatThrownBy(() -> subject.authenticateInteractive(API_KEY, CHANNEL, request, response))
                .isSameAs(rejected);
        assertThat(recorder.lastOutcome()).isEqualTo("rejected");

        assertThatThrownBy(() -> subject.authenticateInteractive(API_KEY, CHANNEL, request, response))
                .isSameAs(broken);
        assertThat(recorder.lastOutcome()).isEqualTo("error");
        assertThat(recorder.lastError()).hasMessage("DriveThruRPG authentication error").hasNoCause();
    }

    @Test
    void missingObservationRegistryFallsBackToNoop() throws NoValidTokenException {
        enableInteractive();
        subject.setObservationRegistry(null);
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(token(CUSTOMER_ID));
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.empty());

        Authentication result = subject.authenticateInteractive(API_KEY, CHANNEL, request, response);

        assertThat(result.isAuthenticated()).isTrue();
        assertThat(recorder.stopped()).isEmpty();
    }

    @Test
    void synchronousLoginStoresSanitizedResultAndReusesItForSameKey() {
        DrivethruToken upstream = token(CUSTOMER_ID);
        upstream.setApplicationKey(API_KEY);
        ApiKeyAuthenticationToken resolved =
                ApiKeyAuthenticationToken.authenticated(new DriveThruUserDetails(upstream, List.of(CORE)));
        when(authenticationManager.authenticate(argThat(raw(API_KEY)))).thenReturn(resolved);
        String sessionIdBefore = session.getId();

        Authentication first = subject.authenticate(" " + API_KEY + " ", request, response);
        SecurityContextHolder.clearContext();
        Authentication second = subject.authenticate(API_KEY, request, response);

        assertThat(first).isNotSameAs(resolved);
        assertThat(((DriveThruUserDetails) first.getPrincipal()).token().getApplicationKey()).isNull();
        assertThat(names(first.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook");
        assertThat(second).isSameAs(first);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(first);
        assertThat(session.getId()).isNotEqualTo(sessionIdBefore);
        assertThat(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isNull();
        verify(authenticationManager, times(1)).authenticate(any());
    }

    @Test
    void synchronousLoginReauthenticatesWhenSessionResultIsNotReusable() {
        when(authenticationManager.authenticate(any())).thenReturn(SecurityTestFixtures.authenticated(AYSLE));
        ApiKeyAuthenticationToken forged = ApiKeyAuthenticationToken.unauthenticated(API_KEY);
        forged.setAuthenticated(true);
        ApiKeyAuthenticationToken unauthenticated = ApiKeyAuthenticationToken.unauthenticated(API_KEY);
        Object[][] sessions = {
            {null, SecurityTestFixtures.authenticated(CORE), null},
            {OTHER_FINGERPRINT, SecurityTestFixtures.authenticated(CORE), null},
            {FINGERPRINT, null, null},
            {FINGERPRINT, new TestingAuthenticationToken("u", null, "ROLE_core-rulebook"), null},
            {FINGERPRINT, unauthenticated, null},
            {FINGERPRINT, SecurityTestFixtures.authenticated(CORE), state(SyncStatus.RUNNING)},
            {FINGERPRINT, SecurityTestFixtures.authenticated(CORE), state(SyncStatus.FAILED)},
            {FINGERPRINT, SecurityTestFixtures.authenticated(CORE), state(SyncStatus.REAUTH_REQUIRED)},
        };

        for (Object[] attributes : sessions) {
            MockHttpServletRequest fresh = requestWith(attributes);

            Authentication result = subject.authenticate(API_KEY, fresh, response);

            assertThat(names(result.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER", "ROLE_sourcebook-aysle");
        }
        assertThat(forged.isAuthenticated()).isTrue();
        verify(authenticationManager, times(sessions.length)).authenticate(any());
    }

    @Test
    void completedIdleOrStatelessSessionResultsAreReused() {
        ApiKeyAuthenticationToken stored = SecurityTestFixtures.authenticated(CORE, AYSLE);
        Object[][] sessions = {
            {FINGERPRINT, stored, state(SyncStatus.COMPLETED)},
            {FINGERPRINT, stored, state(SyncStatus.IDLE)},
            {FINGERPRINT, stored, null},
        };

        for (Object[] attributes : sessions) {
            assertThat(subject.authenticate(API_KEY, requestWith(attributes), response)).isSameAs(stored);
            assertThat(subject.authenticateHeaderWithExistingSession(API_KEY, requestWith(attributes)))
                    .isSameAs(stored);
            assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(stored);
        }
        verifyNoInteractions(authenticationManager);
    }

    @Test
    void headerRequestWithoutSessionResolvesStatelessly() {
        MockHttpServletRequest sessionless = new MockHttpServletRequest();
        ApiKeyAuthenticationToken resolved = SecurityTestFixtures.authenticated(CORE);
        when(authenticationManager.authenticate(argThat(raw(API_KEY)))).thenReturn(resolved);

        Authentication result = subject.authenticateHeaderWithExistingSession(API_KEY, sessionless);

        assertThat(names(result.getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(result);
        assertThat(sessionless.getSession(false)).isNull();
    }

    @Test
    void headerRequestNeverClobbersRunningBrowserSession() {
        ApiKeyAuthenticationToken browser = SecurityTestFixtures.authenticated();
        MockHttpServletRequest shared = requestWith(new Object[] {FINGERPRINT, browser, state(SyncStatus.RUNNING)});
        when(authenticationManager.authenticate(any())).thenReturn(SecurityTestFixtures.authenticated(CORE, AYSLE));

        Authentication result = subject.authenticateHeaderWithExistingSession(API_KEY, shared);

        assertThat(names(result.getAuthorities()))
                .containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook", "ROLE_sourcebook-aysle");
        SecurityContext stored = (SecurityContext) shared.getSession(false).getAttribute(CONTEXT_KEY);
        assertThat(stored.getAuthentication()).isSameAs(browser);
        assertThat(names(stored.getAuthentication().getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER");
    }

    @Test
    void currentFingerprintReadsOnlyStoredDigest() {
        assertThat(subject.currentFingerprint(null)).isEmpty();
        assertThat(subject.currentFingerprint(session)).isEmpty();

        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);

        assertThat(subject.currentFingerprint(session)).contains(FINGERPRINT);
    }

    @Test
    void clearRemovesHeaderLoginFromSessionWithoutActiveSync() {
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);
        session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(SecurityTestFixtures.authenticated(CORE)));
        SecurityContextHolder.getContext().setAuthentication(SecurityTestFixtures.authenticated(CORE));

        subject.clear(request, response);

        assertThat(session.getAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR)).isNull();
        assertThat(session.getAttribute(CONTEXT_KEY)).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void clearKeepsInteractiveSessionWithSyncState() {
        ApiKeyAuthenticationToken browser = SecurityTestFixtures.authenticated(CORE);
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);
        session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(browser));
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, state(SyncStatus.RUNNING));
        SecurityContextHolder.getContext().setAuthentication(browser);

        subject.clear(request, response);

        assertThat(session.getAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR)).isEqualTo(FINGERPRINT);
        assertThat(((SecurityContext) session.getAttribute(CONTEXT_KEY)).getAuthentication()).isSameAs(browser);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void clearWithoutSessionOnlyClearsThreadContext() {
        MockHttpServletRequest sessionless = new MockHttpServletRequest();
        SecurityContextHolder.getContext().setAuthentication(SecurityTestFixtures.authenticated(CORE));

        subject.clear(sessionless, response);

        assertThat(sessionless.getSession(false)).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void sanitizeForSessionOnlyRewritesApiKeyTokensWithCopyableDetails() {
        TestingAuthenticationToken foreign = new TestingAuthenticationToken("u", null);
        ApiKeyAuthenticationToken rawKey = ApiKeyAuthenticationToken.unauthenticated(API_KEY);
        ApiKeyAuthenticationToken tokenless =
                ApiKeyAuthenticationToken.authenticated(new DriveThruUserDetails(null, List.of(CORE)));
        ApiKeyAuthenticationToken uncopyable = ApiKeyAuthenticationToken.authenticated(
                new DriveThruUserDetails(mock(DrivethruToken.class), List.of(CORE)));
        DrivethruToken upstream = token(CUSTOMER_ID);
        upstream.setApplicationKey(API_KEY);
        ApiKeyAuthenticationToken copyable =
                ApiKeyAuthenticationToken.authenticated(new DriveThruUserDetails(upstream, List.of(CORE)));

        assertThat(ApiKeySessionAuthentication.sanitizeForSession(foreign)).isSameAs(foreign);
        assertThat(ApiKeySessionAuthentication.sanitizeForSession(rawKey)).isSameAs(rawKey);
        assertThat(ApiKeySessionAuthentication.sanitizeForSession(tokenless)).isSameAs(tokenless);
        assertThat(ApiKeySessionAuthentication.sanitizeForSession(uncopyable)).isSameAs(uncopyable);
        Authentication sanitized = ApiKeySessionAuthentication.sanitizeForSession(copyable);
        assertThat(sanitized).isNotSameAs(copyable);
        assertThat(((DriveThruUserDetails) sanitized.getPrincipal()).token().getApplicationKey()).isNull();
        assertThat(sanitized.getAuthorities()).isEqualTo(copyable.getAuthorities());
    }

    @Test
    void storedKeyWithoutAsyncCollaboratorsKeepsTheSignInWithoutOwnership() {
        Authentication signIn = new TestingAuthenticationToken("sso-user", null, "SSO");
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);

        assertThat(subject.authenticateStoredKey(API_KEY, CHANNEL, signIn, TestReaderAuthentication::new, request,
                response)).isSameAs(signIn);
        subject.setDriveThruRPGService(driveThruRPGService);
        assertThat(subject.authenticateStoredKey(API_KEY, CHANNEL, signIn, TestReaderAuthentication::new, request,
                response)).isSameAs(signIn);

        assertThat(storedAuthentication()).isSameAs(signIn);
        assertThat(session.getAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR)).isNull();
        verifyNoInteractions(driveThruRPGService, synchronizer, authenticationManager);
    }

    @Test
    void storedKeyCacheMissStartsTheRunLikeTheKeySignInWithoutRotatingTheSession() throws NoValidTokenException {
        enableInteractive();
        DrivethruToken upstream = token(CUSTOMER_ID);
        upstream.setApplicationKey(API_KEY);
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(upstream);
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.empty());
        String sessionIdBefore = session.getId();
        Authentication signIn = new TestingAuthenticationToken("sso-user", null, "SSO");

        Authentication result = subject.authenticateStoredKey(" " + API_KEY + " ", CHANNEL, signIn,
                TestReaderAuthentication::new, request, response);

        assertThat(result).isInstanceOf(TestReaderAuthentication.class);
        assertThat(names(result.getAuthorities())).containsExactly("SSO");
        DriveThruUserDetails details = ((DriveThruReaderAuthentication) result).readerDetails();
        assertThat(details.token()).isNotSameAs(upstream);
        assertThat(details.token().getApplicationKey()).as("the key never reaches the session").isNull();
        assertThat(session.getId()).as("the OIDC sign-in rotated the session already").isEqualTo(sessionIdBefore);
        assertThat(session.getAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR)).isEqualTo(FINGERPRINT);
        assertThat(session.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR)).isEqualTo(CHANNEL);
        assertThat(storedAuthentication()).isSameAs(result);
        assertThat(syncState().status()).isEqualTo(SyncStatus.RUNNING);
        verify(synchronizer).startRun(eq(syncState().syncGenerationId()), eq(CHANNEL), eq(FINGERPRINT),
                eq(details.token()));
        verify(synchronizer, never()).notifyStoredKeyFailed(any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    void storedKeyCacheHitGrantsTheCachedOwnershipAtOnce() throws NoValidTokenException {
        enableInteractive();
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(token(null));
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.of(
                new DriveThruLibrarySynchronizer.CachedLibraryResolution(List.of(CORE, AYSLE), CUSTOMER_ID)));

        Authentication result = subject.authenticateStoredKey(API_KEY, CHANNEL,
                new TestingAuthenticationToken("sso-user", null, "SSO"), TestReaderAuthentication::new, request,
                response);

        assertThat(names(result.getAuthorities()))
                .containsExactly("SSO", "ROLE_core-rulebook", "ROLE_sourcebook-aysle");
        assertThat(syncState().status()).isEqualTo(SyncStatus.IDLE);
        verify(synchronizer).notifyCachedReady(CHANNEL);
        verify(synchronizer, never()).startRun(any(), any(), any(), any());
    }

    @Test
    void storedKeyOfTheSameReaderSignInKeepsItsPartialOwnership() throws NoValidTokenException {
        enableInteractive();
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(token(null));
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.empty());
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);
        session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(new TestReaderAuthentication(
                new DriveThruUserDetails(token(null), List.of(AYSLE)))));

        Authentication result = subject.authenticateStoredKey(API_KEY, CHANNEL,
                new TestingAuthenticationToken("sso-user", null, "SSO"), TestReaderAuthentication::new, request,
                response);

        assertThat(names(result.getAuthorities())).containsExactly("SSO", "ROLE_sourcebook-aysle");
    }

    @Test
    void storedKeyFailuresNeverFailTheSignInAndTellTheReader() throws NoValidTokenException {
        enableInteractive();
        Authentication signIn = new TestingAuthenticationToken("sso-user", null, "SSO");
        when(driveThruRPGService.getToken(API_KEY))
                .thenThrow(new NoValidTokenException(API_KEY))
                .thenThrow(new org.springframework.security.authentication.AuthenticationServiceException("down"))
                .thenThrow(new IllegalStateException("broken " + API_KEY));
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, OTHER_FINGERPRINT);
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, state(SyncStatus.COMPLETED));

        Authentication rejected = subject.authenticateStoredKey(API_KEY, null, signIn,
                TestReaderAuthentication::new, request, response);
        String channel = (String) session.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR);
        Authentication unavailable = subject.authenticateStoredKey(API_KEY, CHANNEL, signIn,
                TestReaderAuthentication::new, request, response);
        Authentication broken = subject.authenticateStoredKey(API_KEY, CHANNEL, signIn,
                TestReaderAuthentication::new, request, response);

        assertThat(List.of(rejected, unavailable, broken)).containsOnly(signIn);
        assertThat(storedAuthentication()).isSameAs(signIn);
        assertThat(session.getAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR)).isNull();
        assertThat(syncState()).isNull();
        assertThat(channel).isNotBlank();
        assertThat(recorder.lastError().getMessage()).doesNotContain(API_KEY);
        verify(synchronizer).notifyStoredKeyFailed(channel, true);
        verify(synchronizer, times(2)).notifyStoredKeyFailed(CHANNEL, false);
        verify(synchronizer, never()).startRun(any(), any(), any(), any());
    }

    private void enableInteractive() {
        subject.setDriveThruRPGService(driveThruRPGService);
        subject.setSynchronizer(synchronizer);
    }

    private DriveThruSessionSyncState syncState() {
        return (DriveThruSessionSyncState) session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY);
    }

    private Authentication storedAuthentication() {
        return ((SecurityContext) session.getAttribute(CONTEXT_KEY)).getAuthentication();
    }

    private static DriveThruSessionSyncState state(final SyncStatus status) {
        return DriveThruSessionSyncState.running(UUID.randomUUID(), java.time.Instant.EPOCH).withStatus(status);
    }

    private static MockHttpServletRequest requestWith(final Object[] attributes) {
        MockHttpSession freshSession = new MockHttpSession();
        freshSession.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, attributes[0]);
        if (attributes[1] != null) {
            freshSession.setAttribute(CONTEXT_KEY, new SecurityContextImpl((Authentication) attributes[1]));
        }
        freshSession.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, attributes[2]);
        MockHttpServletRequest fresh = new MockHttpServletRequest();
        fresh.setSession(freshSession);
        return fresh;
    }

    private static org.mockito.ArgumentMatcher<Authentication> raw(final String key) {
        return authentication -> authentication instanceof ApiKeyAuthenticationToken token
                && !token.isAuthenticated()
                && key.equals(token.getPrincipal());
    }
}
