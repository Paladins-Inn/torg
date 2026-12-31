/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.DriveThruLibrarySnapshot;
import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.LibraryLoadCoordinator;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import de.paladinsinn.torg.codex.api.security.CodexMcpLibraries.Resolution;
import de.paladinsinn.torg.codex.api.security.CodexMcpLibraries.State;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The libraries of the stored keys of the MCP profile callers: a cached library answers at once, a missing one loads
 * in the background while the caller reads the free tier, and a failed load waits before the next attempt. The key
 * never reaches the log.
 */
@ExtendWith(OutputCaptureExtension.class)
class CodexMcpLibrariesTest {
    private static final String KEY = "synthetic-drivethru-key-for-the-mcp-tests";
    private static final ApiKeyFingerprint FINGERPRINT = ApiKeyFingerprint.of(KEY);
    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private final DriveThruRPGService driveThru = mock(DriveThruRPGService.class);
    private final LibraryLoadCoordinator coordinator = mock(LibraryLoadCoordinator.class);
    private final CatalogReferenceQuery references = mock(CatalogReferenceQuery.class);
    private final ExecutorService executor = mock(ExecutorService.class);
    private final List<Runnable> queued = new ArrayList<>();
    private final MutableClock clock = new MutableClock();
    private final CodexMcpLibraries libraries = new CodexMcpLibraries(driveThru, coordinator, references, executor,
            clock);

    CodexMcpLibrariesTest() {
        doAnswer(call -> queued.add(call.getArgument(0))).when(executor).execute(any());
    }

    @Test
    void aCachedLibraryIsOwnedAtOnce() {
        when(coordinator.findCached(FINGERPRINT)).thenReturn(Optional.of(snapshot(216248)))
                .thenReturn(Optional.of(snapshot()));
        when(references.findPublicationsByProductIds(Set.of(216248)))
                .thenReturn(List.of(new CatalogPublicationReference(UUID.randomUUID(), "Owned", "owned")));

        assertThat(libraries.resolve(KEY)).isEqualTo(new Resolution(State.OWNED, Set.of("owned")));
        assertThat(libraries.resolve(KEY)).isEqualTo(new Resolution(State.OWNED, Set.of()));
        assertThat(queued).isEmpty();
    }

    @Test
    void aMissingLibraryLoadsOnceInTheBackground(final CapturedOutput output) throws Exception {
        when(coordinator.findCached(FINGERPRINT)).thenReturn(Optional.empty());
        DrivethruToken token = new DrivethruToken();
        when(driveThru.getToken(KEY)).thenReturn(token);

        assertThat(libraries.resolve(KEY).state()).isEqualTo(State.LOADING);
        assertThat(libraries.resolve(KEY).state()).isEqualTo(State.LOADING);
        assertThat(queued).hasSize(1);
        queued.getFirst().run();

        verify(coordinator).loadCoordinated(eq(FINGERPRINT), eq(token));
        assertThat(libraries.resolve(KEY).state()).isEqualTo(State.LOADING);
        assertThat(queued).hasSize(2);
        assertThat(output.getAll()).doesNotContain(KEY);
    }

    @Test
    void aFailedLoadWaitsBeforeTheNextAttempt(final CapturedOutput output) throws Exception {
        when(coordinator.findCached(FINGERPRINT)).thenReturn(Optional.empty());
        when(driveThru.getToken(KEY)).thenThrow(new NoValidTokenException(KEY));

        libraries.resolve(KEY);
        queued.getFirst().run();

        assertThat(libraries.resolve(KEY).state()).isEqualTo(State.UNAVAILABLE);
        clock.now = NOW.plus(CodexMcpLibraries.RETRY_AFTER_FAILURE);
        assertThat(libraries.resolve(KEY).state()).isEqualTo(State.LOADING);
        assertThat(queued).hasSize(2);
        assertThat(output.getAll()).contains("mcp-library-load").doesNotContain(KEY);
    }

    @Test
    void aCachedLibraryEndsAnEarlierFailure() throws Exception {
        when(coordinator.findCached(FINGERPRINT)).thenReturn(Optional.empty(), Optional.empty(),
                Optional.of(snapshot()), Optional.empty());
        doThrow(new IllegalStateException("upstream")).when(coordinator).loadCoordinated(any(), any());
        when(driveThru.getToken(KEY)).thenReturn(new DrivethruToken());

        libraries.resolve(KEY);
        queued.getFirst().run();
        assertThat(libraries.resolve(KEY).state()).isEqualTo(State.UNAVAILABLE);
        assertThat(libraries.resolve(KEY).state()).isEqualTo(State.OWNED);
        assertThat(libraries.resolve(KEY).state()).isEqualTo(State.LOADING);
    }

    @Test
    void manyFailuresArePruned() throws Exception {
        when(coordinator.findCached(any())).thenReturn(Optional.empty());
        when(driveThru.getToken(any())).thenThrow(new NoValidTokenException("x"));
        for (int i = 0; i < CodexMcpLibraries.PRUNE_AT - 1; i++) {
            libraries.load(ApiKeyFingerprint.of("key-" + i), "key-" + i);
        }
        clock.now = NOW.plus(CodexMcpLibraries.RETRY_AFTER_FAILURE);
        libraries.load(ApiKeyFingerprint.of("fresh"), "fresh");
        libraries.load(FINGERPRINT, KEY);

        assertThat(libraries.resolve("key-1").state()).as("expired and pruned").isEqualTo(State.LOADING);
        assertThat(libraries.resolve("fresh").state()).as("recent and kept").isEqualTo(State.UNAVAILABLE);
        assertThat(libraries.resolve(KEY).state()).isEqualTo(State.UNAVAILABLE);
    }

    @Test
    void aRefusedLoadIsUnavailableAndRetried() {
        when(coordinator.findCached(FINGERPRINT)).thenReturn(Optional.empty());
        doThrow(new RejectedExecutionException()).doAnswer(call -> queued.add(call.getArgument(0)))
                .when(executor).execute(any());

        assertThat(libraries.resolve(KEY).state()).isEqualTo(State.UNAVAILABLE);
        assertThat(libraries.resolve(KEY).state()).isEqualTo(State.LOADING);
    }

    @Test
    void theExecutorStopsWithTheBean() {
        libraries.destroy();

        verify(executor).shutdownNow();
    }

    @Test
    void theStatesHaveTheirTags() {
        assertThat(State.FREE.tag()).isEqualTo("free");
        assertThat(State.OWNED.tag()).isEqualTo("owned");
        assertThat(State.LOADING.tag()).isEqualTo("loading");
        assertThat(State.UNAVAILABLE.tag()).isEqualTo("unavailable");
    }

    private static DriveThruLibrarySnapshot snapshot(final Integer... productIds) {
        return new DriveThruLibrarySnapshot(List.of(productIds), null, NOW);
    }

    /** A clock that the test moves. */
    private static final class MutableClock extends Clock {
        private Instant now = NOW;

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
