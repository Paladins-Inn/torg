/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.DeferredSecurityContext;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpRequestResponseHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.util.WebUtils;

import java.time.Instant;
import java.util.UUID;

import static de.paladinsinn.security.SecurityTestFixtures.AYSLE;
import static de.paladinsinn.security.SecurityTestFixtures.CORE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link GenerationAwareSecurityContextRepository}: request-end saves never overwrite newer
 * background batches, newer sign-ins, or logged-out sessions.
 */
class GenerationAwareSecurityContextRepositoryTest {

    private static final String CONTEXT_KEY = HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;
    private static final String LOADED_REVISION_ATTR =
            GenerationAwareSecurityContextRepository.class.getName() + ".loadedRevision";
    private static final ApiKeyFingerprint FINGERPRINT = ApiKeyFingerprint.of("first-key");
    private static final ApiKeyFingerprint OTHER_FINGERPRINT = ApiKeyFingerprint.of("second-key");
    private static final Instant STARTED = Instant.parse("2026-12-12T10:00:00Z");

    private final GenerationAwareSecurityContextRepository subject = new GenerationAwareSecurityContextRepository();
    private final MockHttpSession session = new MockHttpSession();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void saveExplicitAuthenticationStoresFingerprintStateAndContext() {
        MockHttpServletRequest request = requestWithSession();
        session.setAttribute(DriveThruSessionSyncState.LOGGED_OUT_KEY, Boolean.TRUE);
        DriveThruSessionSyncState running = DriveThruSessionSyncState.running(UUID.randomUUID(), STARTED);
        Authentication owner = SecurityTestFixtures.authenticated(CORE);

        subject.saveExplicitAuthentication(owner, running, FINGERPRINT, request, response);

        assertThat(session.getAttribute(DriveThruSessionSyncState.LOGGED_OUT_KEY)).isNull();
        assertThat(session.getAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR)).isEqualTo(FINGERPRINT);
        assertThat(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isEqualTo(running);
        assertThat(storedAuthentication()).isSameAs(owner);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(owner);
        assertThat(request.getAttribute(LOADED_REVISION_ATTR)).isNotNull();
        assertThat(subject.containsContext(request)).isTrue();
    }

    /** An OpenID Connect sign-in replaces the DriveThruRPG sign-in of the session (ADR-064). */
    @Test
    void saveSignInReplacesTheDriveThruSignInAndIsNotStale() {
        MockHttpServletRequest request = requestWithSession();
        session.setAttribute(DriveThruSessionSyncState.LOGGED_OUT_KEY, Boolean.TRUE);
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                DriveThruSessionSyncState.running(UUID.randomUUID(), STARTED));
        Authentication oidc = SecurityTestFixtures.authenticated(CORE);

        subject.saveSignIn(oidc, request, response);

        assertThat(session.getAttribute(DriveThruSessionSyncState.LOGGED_OUT_KEY)).isNull();
        assertThat(session.getAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR)).isNull();
        assertThat(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isNull();
        assertThat(storedAuthentication()).isSameAs(oidc);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(oidc);

        SecurityContext later = SecurityContextHolder.createEmptyContext();
        later.setAuthentication(oidc);
        subject.saveContext(later, request, response);
        assertThat(session.getAttribute(CONTEXT_KEY)).isSameAs(later);
    }

    @Test
    void saveSignInCreatesTheSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        Authentication oidc = SecurityTestFixtures.authenticated(CORE);

        subject.saveSignIn(oidc, request, response);

        assertThat(request.getSession(false)).isNotNull();
        assertThat(subject.containsContext(request)).isTrue();
    }

    @Test
    void saveExplicitAuthenticationWithoutSyncStateRemovesPreviousStateAndCreatesSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        Authentication owner = SecurityTestFixtures.authenticated(CORE);

        subject.saveExplicitAuthentication(owner, null, FINGERPRINT, request, response);
        MockHttpSession created = (MockHttpSession) request.getSession(false);

        assertThat(created).isNotNull();
        assertThat(created.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isNull();
        assertThat(((SecurityContext) created.getAttribute(CONTEXT_KEY)).getAuthentication()).isSameAs(owner);

        Authentication newer = SecurityTestFixtures.authenticated(CORE, AYSLE);
        subject.saveContext(contextOf(newer), request, response);

        assertThat(((SecurityContext) created.getAttribute(CONTEXT_KEY)).getAuthentication()).isSameAs(newer);
    }

    @Test
    void requestEndSaveIsSkippedAfterBackgroundBatchApplied() {
        MockHttpServletRequest request = requestWithSession();
        DriveThruSessionSyncState running = DriveThruSessionSyncState.running(UUID.randomUUID(), STARTED);
        Authentication initial = SecurityTestFixtures.authenticated();
        subject.saveExplicitAuthentication(initial, running, FINGERPRINT, request, response);
        Authentication batchResult = SecurityTestFixtures.authenticated(CORE);
        session.setAttribute(CONTEXT_KEY, contextOf(batchResult));
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, running.withBatchApplied());

        subject.saveContext(contextOf(initial), request, response);

        assertThat(storedAuthentication()).isSameAs(batchResult);
    }

    @Test
    void requestEndSaveProceedsWhileRevisionIsCurrent() {
        MockHttpServletRequest request = requestWithSession();
        DriveThruSessionSyncState running = DriveThruSessionSyncState.running(UUID.randomUUID(), STARTED);
        subject.saveExplicitAuthentication(SecurityTestFixtures.authenticated(), running, FINGERPRINT, request, response);
        Authentication sameRevision = SecurityTestFixtures.authenticated(CORE);

        subject.saveContext(contextOf(sameRevision), request, response);

        assertThat(storedAuthentication()).isSameAs(sameRevision);
    }

    @Test
    void requestEndSaveIsSkippedAfterNewerGenerationOrKeyOrSyncReset() {
        DriveThruSessionSyncState first = DriveThruSessionSyncState.running(UUID.randomUUID(), STARTED);
        DriveThruSessionSyncState second = DriveThruSessionSyncState.running(UUID.randomUUID(), STARTED);
        Authentication stale = SecurityTestFixtures.authenticated(AYSLE);

        MockHttpServletRequest newerGeneration = loadedRequest(first, FINGERPRINT);
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, second);
        subject.saveContext(contextOf(stale), newerGeneration, response);
        assertThat(session.getAttribute(CONTEXT_KEY)).isNull();

        MockHttpServletRequest newerKey = loadedRequest(first, FINGERPRINT);
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, OTHER_FINGERPRINT);
        subject.saveContext(contextOf(stale), newerKey, response);
        assertThat(session.getAttribute(CONTEXT_KEY)).isNull();

        MockHttpServletRequest syncReset = loadedRequest(first, FINGERPRINT);
        session.removeAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY);
        subject.saveContext(contextOf(stale), syncReset, response);
        assertThat(session.getAttribute(CONTEXT_KEY)).isNull();
    }

    @Test
    void requestEndSaveProceedsForSynchronousHeaderSession() {
        MockHttpServletRequest request = loadedRequest(null, FINGERPRINT);
        Authentication owner = SecurityTestFixtures.authenticated(CORE);

        subject.saveContext(contextOf(owner), request, response);

        assertThat(storedAuthentication()).isSameAs(owner);
    }

    @Test
    void requestWithoutLoadedRevisionMayOnlySaveIntoPlainSession() {
        MockHttpServletRequest plain = requestWithSession();
        Authentication owner = SecurityTestFixtures.authenticated(CORE);
        subject.saveContext(contextOf(owner), plain, response);
        assertThat(storedAuthentication()).isSameAs(owner);

        session.removeAttribute(CONTEXT_KEY);
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                DriveThruSessionSyncState.running(UUID.randomUUID(), STARTED));
        subject.saveContext(contextOf(owner), requestWithSession(), response);
        assertThat(session.getAttribute(CONTEXT_KEY)).isNull();

        session.removeAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY);
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);
        subject.saveContext(contextOf(owner), requestWithSession(), response);
        assertThat(session.getAttribute(CONTEXT_KEY)).isNull();
    }

    @Test
    void saveContextWithoutSessionNeverCreatesOne() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        subject.saveContext(contextOf(SecurityTestFixtures.authenticated(CORE)), request, response);

        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void loggedOutSessionIsNeverResurrected() {
        MockHttpServletRequest request = requestWithSession();
        subject.saveExplicitAuthentication(SecurityTestFixtures.authenticated(CORE),
                DriveThruSessionSyncState.running(UUID.randomUUID(), STARTED), FINGERPRINT, request, response);
        session.removeAttribute(CONTEXT_KEY);

        subject.markLoggedOut(request);

        assertThat(session.getAttribute(DriveThruSessionSyncState.LOGGED_OUT_KEY)).isEqualTo(Boolean.TRUE);
        assertThat(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)).isNull();
        assertThat(session.getAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR)).isNull();

        subject.saveContext(contextOf(SecurityTestFixtures.authenticated(CORE)), request, response);

        assertThat(session.getAttribute(CONTEXT_KEY)).isNull();
    }

    @Test
    void markLoggedOutWithoutSessionIsNoOp() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        subject.markLoggedOut(request);

        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void invalidatedSessionsAreToleratedEverywhere() {
        MockHttpSession invalidated = new MockHttpSession();
        invalidated.invalidate();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getSession(false)).thenReturn(invalidated);

        subject.markLoggedOut(request);
        subject.saveContext(contextOf(SecurityTestFixtures.authenticated(CORE)), request, response);

        assertThat(invalidated.isInvalid()).isTrue();
        verify(request, never()).setAttribute(eq(LOADED_REVISION_ATTR), any());
    }

    @Test
    void revisionCaptureToleratesSessionInvalidatedWhileLoading() {
        HttpSession racing = mock(HttpSession.class);
        when(racing.getAttribute(WebUtils.SESSION_MUTEX_ATTRIBUTE)).thenThrow(new IllegalStateException("invalidated"));
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getSession(false)).thenReturn(racing);

        DeferredSecurityContext deferred = subject.loadDeferredContext(request);

        assertThat(deferred.get().getAuthentication()).isNull();
        verify(request, never()).setAttribute(eq(LOADED_REVISION_ATTR), any());
    }

    @Test
    void deferredLoadCapturesRevisionOnceAndDelegatesGeneratedFlag() {
        MockHttpServletRequest request = requestWithSession();
        Authentication owner = SecurityTestFixtures.authenticated(CORE);
        session.setAttribute(CONTEXT_KEY, contextOf(owner));
        DriveThruSessionSyncState running = DriveThruSessionSyncState.running(UUID.randomUUID(), STARTED);
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, running);
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, FINGERPRINT);

        DeferredSecurityContext deferred = subject.loadDeferredContext(request);

        assertThat(deferred.isGenerated()).isFalse();
        assertThat(deferred.get().getAuthentication()).isSameAs(owner);
        Object captured = request.getAttribute(LOADED_REVISION_ATTR);
        assertThat(captured).isNotNull();
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, running.withBatchApplied());
        assertThat(deferred.get().getAuthentication()).isSameAs(owner);
        assertThat(request.getAttribute(LOADED_REVISION_ATTR)).isSameAs(captured);
        subject.loadDeferredContext(request).get();
        assertThat(request.getAttribute(LOADED_REVISION_ATTR)).isSameAs(captured);

        Authentication stale = SecurityTestFixtures.authenticated();
        subject.saveContext(contextOf(stale), request, response);
        assertThat(storedAuthentication()).isSameAs(owner);
    }

    @Test
    void deferredLoadWithoutSessionCapturesNothing() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        DeferredSecurityContext deferred = subject.loadDeferredContext(request);

        assertThat(deferred.isGenerated()).isTrue();
        assertThat(deferred.get().getAuthentication()).isNull();
        assertThat(request.getAttribute(LOADED_REVISION_ATTR)).isNull();
    }

    @Test
    @SuppressWarnings("deprecation")
    void legacyLoadContextCapturesRevision() {
        MockHttpServletRequest request = requestWithSession();
        Authentication owner = SecurityTestFixtures.authenticated(CORE);
        session.setAttribute(CONTEXT_KEY, contextOf(owner));

        SecurityContext loaded = subject.loadContext(new HttpRequestResponseHolder(request, response));

        assertThat(loaded.getAuthentication()).isSameAs(owner);
        assertThat(request.getAttribute(LOADED_REVISION_ATTR)).isNotNull();
        assertThat(subject.containsContext(request)).isTrue();
        assertThat(subject.containsContext(new MockHttpServletRequest())).isFalse();
    }

    private MockHttpServletRequest requestWithSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        return request;
    }

    private MockHttpServletRequest loadedRequest(final DriveThruSessionSyncState state, final ApiKeyFingerprint fp) {
        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY, state);
        session.setAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR, fp);
        MockHttpServletRequest request = requestWithSession();
        subject.loadDeferredContext(request).get();
        return request;
    }

    private Authentication storedAuthentication() {
        return ((SecurityContext) session.getAttribute(CONTEXT_KEY)).getAuthentication();
    }

    private static SecurityContext contextOf(final Authentication authentication) {
        return new SecurityContextImpl(authentication);
    }
}
