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
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Takes the library sync state into the session of the request (ADR-023, amendment 2026-12-15).
 *
 * <p>Runs in the reader security chain after the security context holder filter. For a session whose run is still
 * active it compares the session's revision with this replica's copy of the run; a newer revision becomes the
 * session's security context (publication roles united with the ones the session already had, none once the run
 * was cancelled) and is saved with the regular session handling, always in the request thread. An interrupted run,
 * or one this replica does not know although it listened for the stale timeout, is restarted here with the session's
 * token. Requests without such a session pass unchanged.</p>
 */
public class LibrarySyncMergeFilter extends OncePerRequestFilter {

    private final LibrarySyncRegistry registry;
    private final DriveThruLibrarySynchronizer synchronizer;
    private final GenerationAwareSecurityContextRepository contextRepository;
    private final LibrarySyncProperties properties;
    private final Clock clock;

    /**
     * Creates the filter.
     *
     * @param registry          this replica's copy of the runs
     * @param synchronizer      restarts silent runs and hands over renewed tokens
     * @param contextRepository saves the merged security context with the session's sync state
     * @param properties        stale timeout
     * @param clock             clock for the restart decision
     */
    public LibrarySyncMergeFilter(final LibrarySyncRegistry registry,
                                  final DriveThruLibrarySynchronizer synchronizer,
                                  final GenerationAwareSecurityContextRepository contextRepository,
                                  final LibrarySyncProperties properties, final Clock clock) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.synchronizer = Objects.requireNonNull(synchronizer, "synchronizer");
        this.contextRepository = Objects.requireNonNull(contextRepository, "contextRepository");
        this.properties = Objects.requireNonNull(properties, "properties");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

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
                        instanceof ApiKeyFingerprint fingerprint)
                || !(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)
                        instanceof SecurityContext context)
                || !(context.getAuthentication() instanceof ApiKeyAuthenticationToken authentication)
                || !(authentication.getPrincipal() instanceof DriveThruUserDetails details)
                || details.token() == null) {
            return;
        }
        Optional<LibrarySyncRun> known = registry.find(state.syncGenerationId());
        if (known.isEmpty()) {
            if (registry.isWarm(properties.staleTimeout())
                    && state.startedAt().isBefore(clock.instant().minus(properties.staleTimeout()))) {
                restart(session, state, fingerprint, details, request, response);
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
            mergedDetails = save(details, run, merged, fingerprint, request, response);
        }
        if (run.status() == SyncStatus.INTERRUPTED) {
            // The restart keeps what this request has just merged.
            restart(session, merged, fingerprint, mergedDetails, request, response);
        }
    }

    private void restart(final HttpSession session, final DriveThruSessionSyncState state,
                         final ApiKeyFingerprint fingerprint, final DriveThruUserDetails details,
                         final HttpServletRequest request, final HttpServletResponse response) {
        String channelId = session.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR)
                instanceof String channel ? channel : null;
        if (synchronizer.restartRun(state.syncGenerationId(), channelId, fingerprint, details.token())) {
            contextRepository.saveExplicitAuthentication(
                    ApiKeyAuthenticationToken.authenticated(details),
                    new DriveThruSessionSyncState(state.syncGenerationId(), SyncStatus.RUNNING, state.startedAt(),
                            state.appliedBatches()),
                    fingerprint, request, response);
        }
    }

    private DriveThruUserDetails save(final DriveThruUserDetails details, final LibrarySyncRun run,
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
                ApiKeyAuthenticationToken.authenticated(merged), newState, fingerprint, request, response);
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
