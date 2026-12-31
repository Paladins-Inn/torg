/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.DriveThruLibrarySnapshot;
import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.LibraryLoadCoordinator;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.stream.Collectors;

/**
 * The DriveThruRPG libraries of the MCP callers with a user profile (ADR-070): a caller with a profile API key or a
 * bearer token owns the publications of the DriveThruRPG key that its active user profile stores.
 *
 * <p>A cached library answers at once. Without one, the first request starts the load in the background and answers
 * {@link State#LOADING}, so the caller reads the free tier until the library is there. A failed load answers
 * {@link State#UNAVAILABLE} for {@link #RETRY_AFTER_FAILURE} before the next attempt. The background load needs no
 * security context: it runs on a thread of its own executor and never sees the context of the request. The key never
 * reaches a log, a result, or the context.</p>
 */
@Slf4j
public class CodexMcpLibraries implements DisposableBean {
    /** The time after a failed load in which no new load starts. */
    static final Duration RETRY_AFTER_FAILURE = Duration.ofMinutes(5);
    /** Number of remembered failures from which expired ones are removed. */
    static final int PRUNE_AT = 1000;

    /** The state of the library of a caller. */
    public enum State {
        /** The caller reads the free tier: no profile, no stored key, or anonymous. */
        FREE("free"),
        /** The caller owns the publications of its library. */
        OWNED("owned"),
        /** The library loads in the background; the caller reads the free tier meanwhile. */
        LOADING("loading"),
        /** The last load failed; the caller reads the free tier until the next attempt. */
        UNAVAILABLE("unavailable");

        private final String tag;

        State(final String tag) {
            this.tag = tag;
        }

        /**
         * @return the value of the state in the results of the tools.
         */
        public String tag() {
            return tag;
        }
    }

    /**
     * The resolved library of a caller.
     *
     * @param state    the state of the library.
     * @param codexIds the owned codex ids; empty unless {@link State#OWNED}.
     */
    public record Resolution(State state, Set<String> codexIds) {
        /**
         * Copies the ids.
         */
        public Resolution {
            Objects.requireNonNull(state, "state");
            codexIds = Set.copyOf(codexIds);
        }
    }

    private final DriveThruRPGService driveThru;
    private final LibraryLoadCoordinator coordinator;
    private final CatalogReferenceQuery references;
    private final ExecutorService executor;
    private final Clock clock;
    private final Set<ApiKeyFingerprint> loading = ConcurrentHashMap.newKeySet();
    private final Map<ApiKeyFingerprint, Instant> failures = new ConcurrentHashMap<>();

    /**
     * @param driveThru   the client of DriveThruRPG, which exchanges the key for a token.
     * @param coordinator the coordinated cache of the libraries.
     * @param references  the publications of the product ids.
     * @param executor    the executor of the background loads; closed with the bean.
     * @param clock       the clock of the failures.
     */
    public CodexMcpLibraries(final DriveThruRPGService driveThru, final LibraryLoadCoordinator coordinator,
                             final CatalogReferenceQuery references, final ExecutorService executor,
                             final Clock clock) {
        this.driveThru = Objects.requireNonNull(driveThru, "driveThru");
        this.coordinator = Objects.requireNonNull(coordinator, "coordinator");
        this.references = Objects.requireNonNull(references, "references");
        this.executor = Objects.requireNonNull(executor, "executor");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Resolves the library of a stored key.
     *
     * @param key the DriveThruRPG key of the user profile.
     * @return the owned publications, or the state of the load.
     */
    public Resolution resolve(final String key) {
        ApiKeyFingerprint fingerprint = ApiKeyFingerprint.of(key);
        Optional<DriveThruLibrarySnapshot> cached = coordinator.findCached(fingerprint);
        if (cached.isPresent()) {
            failures.remove(fingerprint);
            return new Resolution(State.OWNED, codexIds(cached.get()));
        }
        Instant failed = failures.get(fingerprint);
        if (failed != null && clock.instant().isBefore(failed.plus(RETRY_AFTER_FAILURE))) {
            return new Resolution(State.UNAVAILABLE, Set.of());
        }
        if (loading.add(fingerprint)) {
            try {
                executor.execute(() -> load(fingerprint, key));
            } catch (RejectedExecutionException rejected) {
                loading.remove(fingerprint);
                log.atWarn().addKeyValue("event.action", "mcp-library-load")
                        .log("The background load of a library was refused.");
                return new Resolution(State.UNAVAILABLE, Set.of());
            }
        }
        return new Resolution(State.LOADING, Set.of());
    }

    /**
     * Loads a library into the cache.
     *
     * @param fingerprint the fingerprint of the key.
     * @param key         the key.
     */
    void load(final ApiKeyFingerprint fingerprint, final String key) {
        try {
            coordinator.loadCoordinated(fingerprint, driveThru.getToken(key));
            failures.remove(fingerprint);
            log.atInfo().addKeyValue("event.action", "mcp-library-load").addKeyValue("event.outcome", "success")
                    .log("The library of an MCP caller was loaded.");
        } catch (NoValidTokenException | RuntimeException failure) {
            Instant now = clock.instant();
            if (failures.size() >= PRUNE_AT) {
                failures.values().removeIf(at -> !now.isBefore(at.plus(RETRY_AFTER_FAILURE)));
            }
            failures.put(fingerprint, now);
            // Never the message of the failure: it may contain the credential.
            log.atWarn().addKeyValue("event.action", "mcp-library-load").addKeyValue("event.outcome", "failure")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("The library of an MCP caller could not be loaded.");
        } finally {
            loading.remove(fingerprint);
        }
    }

    private Set<String> codexIds(final DriveThruLibrarySnapshot snapshot) {
        if (snapshot.productIds().isEmpty()) {
            return Set.of();
        }
        return references.findPublicationsByProductIds(Set.copyOf(snapshot.productIds())).stream()
                .map(CatalogPublicationReference::codexId).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public void destroy() {
        executor.shutdownNow();
    }
}
