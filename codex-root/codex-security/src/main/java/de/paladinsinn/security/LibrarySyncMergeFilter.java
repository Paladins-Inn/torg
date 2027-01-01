/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.token.DrivethruToken;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

/**
 * Takes the library sync state into the session of the request (ADR-023).
 *
 * <p>Runs in the reader security chain and in the browser chain of the admin surfaces, each time after the security
 * context holder filter. For a session whose run is still active it compares the session's revision with this
 * replica's copy of the run; a newer revision becomes the session's security context (publication roles united with
 * the ones the session already had, none once the run was cancelled) and is saved with the regular session handling,
 * always in the request thread. An interrupted run, or one this replica does not know although it listened for the
 * stale timeout, is restarted here with the session's token. Requests without such a session pass unchanged.</p>
 *
 * <p>The session's sign-in is a {@link DriveThruReaderAuthentication}: the sign-in with the DriveThruRPG key or an
 * OpenID Connect sign-in with the key of the user profile (ADR-064). The merge keeps the kind of the sign-in and
 * changes only its reader details.</p>
 */
@RequiredArgsConstructor
public class LibrarySyncMergeFilter extends OncePerRequestFilter {

    @NonNull
    private final LibrarySyncRegistry registry;
    @NonNull
    private final DriveThruLibrarySynchronizer synchronizer;
    @NonNull
    private final GenerationAwareSecurityContextRepository contextRepository;
    @NonNull
    private final LibrarySyncProperties properties;
    @NonNull
    private final Clock clock;

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
                                    final FilterChain filterChain) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            try {
                merge(session, request, response);
            } catch (IllegalStateException invalidated) {
                // Session invalidated concurrently (sign-out): nothing to merge.
            }
        }
        filterChain.doFilter(request, response);
    }

    private void merge(final HttpSession session, final HttpServletRequest request,
                       final HttpServletResponse response) {
        if (!(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY) instanceof DriveThruSessionSyncState state)
                || !state.status().isActive()
                || !(session.getAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR)
                        instanceof ApiKeyFingerprint fingerprint)) {
            return;
        }
        Optional<DriveThruReaderAuthentication> reader = DriveThruReaderAuthentication.stored(session);
        if (reader.isEmpty()) {
            return;
        }
        DriveThruReaderAuthentication authentication = reader.get();
        DriveThruUserDetails details = authentication.readerDetails();
        Optional<LibrarySyncRun> known = registry.find(state.syncGenerationId());
        if (known.isEmpty()) {
            if (registry.isWarm(properties.staleTimeout())
                    && state.startedAt().isBefore(clock.instant().minus(properties.staleTimeout()))) {
                restart(session, state, fingerprint, authentication, details, request, response);
            }
            return;
        }
        LibrarySyncRun run = known.get();
        if (!run.fingerprint().equals(fingerprint)) {
            return;
        }
        DriveThruSessionSyncState merged = state;
        DriveThruUserDetails mergedDetails = details;
        if (run.revision() > state.appliedBatches() || run.status() != state.status()) {
            merged = new DriveThruSessionSyncState(state.syncGenerationId(), run.status(), state.startedAt(),
                    revisionOf(run));
            mergedDetails = save(authentication, details, run, merged, fingerprint, request, response);
        }
        if (run.status() == SyncStatus.INTERRUPTED) {
            // The restart keeps what this request has just merged.
            restart(session, merged, fingerprint, authentication, mergedDetails, request, response);
        }
    }

    private void restart(final HttpSession session, final DriveThruSessionSyncState state,
                         final ApiKeyFingerprint fingerprint, final DriveThruReaderAuthentication authentication,
                         final DriveThruUserDetails details, final HttpServletRequest request,
                         final HttpServletResponse response) {
        String channelId = session.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR)
                instanceof String channel ? channel : null;
        if (synchronizer.restartRun(state.syncGenerationId(), channelId, fingerprint, details.token())) {
            contextRepository.saveExplicitAuthentication(
                    authentication.withReaderDetails(details),
                    new DriveThruSessionSyncState(state.syncGenerationId(), SyncStatus.RUNNING, state.startedAt(),
                            state.appliedBatches()),
                    fingerprint, request, response);
        }
    }

    private DriveThruUserDetails save(final DriveThruReaderAuthentication authentication,
                                      final DriveThruUserDetails details, final LibrarySyncRun run,
                                      final DriveThruSessionSyncState newState, final ApiKeyFingerprint fingerprint,
                                      final HttpServletRequest request, final HttpServletResponse response) {
        List<String> owned = run.status() == SyncStatus.CANCELLED || run.status() == SyncStatus.CANCEL_REQUESTED
                ? List.of()
                : union(details.ownedCodexIds(), run.ownedCodexIds());
        DrivethruToken token = synchronizer.latestToken(run.runId()).orElse(details.token());
        if (token.getCustomerId() == null && run.customerId() != null) {
            token = token.sessionCopy();
            token.setCustomerId(run.customerId());
        }
        DriveThruUserDetails merged = new DriveThruUserDetails(token, owned);
        contextRepository.saveExplicitAuthentication(
                authentication.withReaderDetails(merged), newState, fingerprint, request, response);
        return merged;
    }

    private static int revisionOf(final LibrarySyncRun run) {
        return (int) Math.min(run.revision(), Integer.MAX_VALUE);
    }

    private static List<String> union(final List<String> first, final List<String> second) {
        LinkedHashSet<String> ids = new LinkedHashSet<>(first);
        ids.addAll(second);
        return List.copyOf(ids);
    }
}
