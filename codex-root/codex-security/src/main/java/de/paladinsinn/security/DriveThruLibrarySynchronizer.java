/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.DriveThruLibraryBatch;
import de.paladinsinn.drivethru.DriveThruLibrarySnapshot;
import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.LibraryLoadCoordinator;
import de.paladinsinn.drivethru.SupersededSyncException;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import de.paladinsinn.torg.codex.application.port.in.NotificationAction;
import de.paladinsinn.torg.codex.application.port.in.UserNotificationRequested;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.web.util.WebUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Loads a reader's DriveThruRPG library in the background and spreads the result to every replica (FR-003, FR-004,
 * FR-006, FR-007, FR-009, FR-018, ADR-023, ADR-024).
 *
 * <p>The worker never touches an {@code HttpSession}. It reports its state as {@link LibrarySyncState} cluster
 * events: once at the start, every heartbeat interval with the complete set of codex ids found so far, and at once on
 * every status change. The session of the reader takes the state over in its next request
 * ({@link LibrarySyncMergeFilter}). A run ends only by completion, failure, an expired token or the reader's cancel
 * request; a newer epoch (a restart on another replica) makes it stop silently.</p>
 */
@Slf4j
public class DriveThruLibrarySynchronizer {

    public static final String SYNC_STARTED_TITLE = "Library Sync Started";
    public static final String SYNC_STARTED_MESSAGE =
            "You are signed in. Loading your purchased publications from DriveThruRPG in the background—"
            + "this could take several minutes until all publications become available.";
    public static final String SYNC_COMPLETE_TITLE = "Library Sync Complete";
    public static final String SYNC_COMPLETE_MESSAGE =
            "All purchased DriveThruRPG publications have been loaded and are now available.";
    public static final String SYNC_INCOMPLETE_TITLE = "Library Partly Loaded";
    public static final String SYNC_INCOMPLETE_MESSAGE =
            "Not all of your library could be loaded from DriveThruRPG, so some permissions may be missing. "
            + "Please sign in again in a few minutes.";
    public static final String SYNC_FAILED_TITLE = "Library Sync Failed";
    public static final String SYNC_FAILED_MESSAGE =
            "Could not finish loading your DriveThruRPG library. Use Reload Library to retry.";
    public static final String REAUTH_REQUIRED_TITLE = "Sign-in Required";
    public static final String REAUTH_REQUIRED_MESSAGE =
            "Your DriveThruRPG session has expired. Please sign in again to reload your library.";
    public static final String PUBLICATIONS_READY_TITLE = "Publications Ready";
    public static final String PUBLICATIONS_READY_MESSAGE =
            "You are signed in and your DriveThruRPG publications are unlocked.";
    public static final String SYNC_RESTARTED_TITLE = "Library Sync Restarted";
    public static final String SYNC_RESTARTED_MESSAGE =
            "Loading your DriveThruRPG library was interrupted and is restarting now. Publications already unlocked "
            + "stay available.";
    public static final String SYNC_CANCEL_REQUESTED_TITLE = "Cancelling Library Sync";
    public static final String SYNC_CANCEL_REQUESTED_MESSAGE =
            "Your library sync is being cancelled. The publications it unlocked have been removed again.";
    public static final String SYNC_CANCELLED_TITLE = "Library Sync Cancelled";
    public static final String SYNC_CANCELLED_MESSAGE =
            "The library sync was cancelled. Use Reload Library to load your publications again.";
    public static final String SYNC_ALREADY_RUNNING_TITLE = "Library Sync Running";
    public static final String SYNC_ALREADY_RUNNING_MESSAGE =
            "Your DriveThruRPG library is already being loaded.";
    public static final String STORED_KEY_FAILED_TITLE = "Library Not Loaded";
    public static final String STORED_KEY_REJECTED_MESSAGE =
            "DriveThruRPG rejected the API key in your profile, so you are signed in without your purchased "
            + "publications. Please check the key in your profile.";
    public static final String STORED_KEY_UNAVAILABLE_MESSAGE =
            "DriveThruRPG is temporarily unavailable, so you are signed in without your purchased publications. "
            + "Please sign in again later to load them.";

    /**
     * Resolved publication codex IDs and customer ID derived from a cached library snapshot.
     *
     * @param ownedCodexIds resolved catalog publication codex IDs
     * @param customerId    cached upstream customer ID, or {@code null}
     */
    public record CachedLibraryResolution(List<String> ownedCodexIds, String customerId) {
    }

    private final DriveThruRPGService driveThruRPGService;
    private final CatalogReferenceQuery catalogReferenceQuery;
    private final TaskExecutor syncExecutor;
    private final ApplicationEventPublisher eventPublisher;
    private final ObservationRegistry observationRegistry;
    private final LibrarySyncSupport support;
    private final Cache<UUID, DrivethruToken> latestTokens;
    private final Cache<UUID, Instant> restartsStarted;

    @Setter
    private LibraryLoadCoordinator libraryLoadCoordinator;

    /**
     * Creates the synchronizer.
     *
     * <p>Explicit constructor: it defaults the observation registry and builds the caches from the support properties.
     *
     * @param driveThruRPGService   DriveThruRPG HTTP service
     * @param catalogReferenceQuery publication lookup
     * @param syncExecutor          bounded worker executor
     * @param eventPublisher        Spring event publisher for the reader notifications
     * @param observationRegistry   observation registry
     * @param support               cluster events, registry, timing, heartbeat scheduler, metrics and clock
     */
    public DriveThruLibrarySynchronizer(
            final DriveThruRPGService driveThruRPGService,
            final CatalogReferenceQuery catalogReferenceQuery,
            final TaskExecutor syncExecutor,
            final ApplicationEventPublisher eventPublisher,
            final ObservationRegistry observationRegistry,
            final LibrarySyncSupport support) {
        this.driveThruRPGService = Objects.requireNonNull(driveThruRPGService, "driveThruRPGService");
        this.catalogReferenceQuery = Objects.requireNonNull(catalogReferenceQuery, "catalogReferenceQuery");
        this.syncExecutor = Objects.requireNonNull(syncExecutor, "syncExecutor");
        this.eventPublisher = eventPublisher;
        this.observationRegistry = observationRegistry != null ? observationRegistry : ObservationRegistry.NOOP;
        this.support = Objects.requireNonNull(support, "support");
        this.latestTokens = Caffeine.newBuilder().expireAfterWrite(support.properties().registryTtl()).build();
        this.restartsStarted = Caffeine.newBuilder().expireAfterWrite(support.properties().staleTimeout()).build();
    }

    /**
     * Probes the shared 12-hour library cache for {@code fingerprint} and resolves owned
     * publications in a single bulk query on a cache hit.
     *
     * @param fingerprint normalized API-key fingerprint
     * @return resolved publications when cached, or empty on cache miss
     */
    public Optional<CachedLibraryResolution> resolveCachedLibrary(final ApiKeyFingerprint fingerprint) {
        if (libraryLoadCoordinator == null || fingerprint == null) {
            return Optional.empty();
        }
        return libraryLoadCoordinator.findCached(fingerprint).map(snapshot ->
                new CachedLibraryResolution(resolve(snapshot.productIds()), snapshot.customerId()));
    }

    /**
     * Publishes the single ready confirmation toast for a cache-hit login (FR-006).
     *
     * @param channelId opaque session notification channel ID
     */
    public void notifyCachedReady(final String channelId) {
        publishIfPresent(channelId, UserNotificationRequested.success(
                channelId, PUBLICATIONS_READY_TITLE, PUBLICATIONS_READY_MESSAGE, null));
    }

    /**
     * Publishes the sticky error toast after the DriveThruRPG key of the user profile could not be used at an OpenID
     * Connect sign-in (ADR-064). The toast names neither the key nor the failure.
     *
     * @param channelId opaque session notification channel ID
     * @param rejected  {@code true} if DriveThruRPG rejected the key, {@code false} if it was unavailable
     */
    public void notifyStoredKeyFailed(final String channelId, final boolean rejected) {
        publishIfPresent(channelId, UserNotificationRequested.error(channelId, STORED_KEY_FAILED_TITLE,
                rejected ? STORED_KEY_REJECTED_MESSAGE : STORED_KEY_UNAVAILABLE_MESSAGE, null));
    }

    /**
     * Starts a forced manual library reload with the session's key-free token (FR-018). A run that is still active
     * for the same key is never replaced; the reader is told it is running.
     *
     * @param session           active HTTP session
     * @param channelId         session notification channel ID
     * @param contextRepository generation-aware security context repository
     * @param request           current HTTP request
     * @param response          current HTTP response
     * @return {@code true} if the session holds a DriveThruRPG reader sign-in, with the key or with the key of the
     *         profile (reload started or already running)
     */
    public boolean startManualReload(
            final HttpSession session,
            final String channelId,
            final GenerationAwareSecurityContextRepository contextRepository,
            final HttpServletRequest request,
            final HttpServletResponse response) {
        if (session == null) {
            return false;
        }
        final ApiKeyFingerprint fingerprint;
        final DrivethruToken sessionToken;
        final UUID runId = UUID.randomUUID();
        synchronized (WebUtils.getSessionMutex(session)) {
            Optional<DriveThruReaderAuthentication> reader = DriveThruReaderAuthentication.stored(session);
            if (!(session.getAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR)
                    instanceof ApiKeyFingerprint storedFp)
                    || reader.isEmpty()) {
                return false;
            }
            DriveThruUserDetails details = reader.get().readerDetails();
            if (isActiveRun(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY))) {
                publishIfPresent(channelId, UserNotificationRequested.info(
                        channelId, SYNC_ALREADY_RUNNING_TITLE, SYNC_ALREADY_RUNNING_MESSAGE));
                return true;
            }
            fingerprint = storedFp;
            sessionToken = details.token().sessionCopy();
            contextRepository.saveExplicitAuthentication(
                    reader.get().withReaderDetails(new DriveThruUserDetails(sessionToken, details.ownedCodexIds())),
                    DriveThruSessionSyncState.running(runId, support.clock().instant()),
                    fingerprint,
                    request,
                    response);
        }
        startRun(runId, channelId, fingerprint, sessionToken);
        return true;
    }

    /**
     * Cancels the active run of the session at the reader's request: the session loses every publication role at
     * once and its run counts as cancelled; the worker stops at its next heartbeat (ADR-023).
     *
     * @param session           active HTTP session
     * @param channelId         session notification channel ID
     * @param contextRepository generation-aware security context repository
     * @param request           current HTTP request
     * @param response          current HTTP response
     * @return {@code true} if the session holds a DriveThruRPG reader sign-in, with the key or with the key of the
     *         profile (cancelled, or nothing was running)
     */
    public boolean cancelFromSession(
            final HttpSession session,
            final String channelId,
            final GenerationAwareSecurityContextRepository contextRepository,
            final HttpServletRequest request,
            final HttpServletResponse response) {
        if (session == null) {
            return false;
        }
        final DriveThruSessionSyncState state;
        final ApiKeyFingerprint fingerprint;
        synchronized (WebUtils.getSessionMutex(session)) {
            Optional<DriveThruReaderAuthentication> reader = DriveThruReaderAuthentication.stored(session);
            if (!(session.getAttribute(ApiKeySessionAuthentication.KEY_FINGERPRINT_ATTR)
                    instanceof ApiKeyFingerprint storedFp)
                    || reader.isEmpty()) {
                return false;
            }
            if (!(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)
                    instanceof DriveThruSessionSyncState current) || !current.status().isActive()) {
                return true;
            }
            state = current;
            fingerprint = storedFp;
            contextRepository.saveExplicitAuthentication(
                    reader.get().withReaderDetails(
                            new DriveThruUserDetails(reader.get().readerDetails().token(), List.of())),
                    state.withStatus(SyncStatus.CANCELLED),
                    fingerprint,
                    request,
                    response);
        }
        cancelRun(state.syncGenerationId(), fingerprint, channelId);
        return true;
    }

    /**
     * Tells whether a session sync state belongs to a run that is still loading or waiting for its restart.
     *
     * @param syncState session attribute value
     * @return {@code true} for a running or interrupted run
     */
    public boolean isActiveRun(final Object syncState) {
        return syncState instanceof DriveThruSessionSyncState state && state.status().isActive();
    }

    /**
     * Starts a run: announces it to every replica and hands it to a worker.
     *
     * @param runId        sync run id stored in the session
     * @param channelId    session notification channel, or {@code null}
     * @param fingerprint  API-key fingerprint
     * @param sessionToken key-free session token
     */
    public void startRun(final UUID runId, final String channelId, final ApiKeyFingerprint fingerprint,
                         final DrivethruToken sessionToken) {
        startRun(runId, channelId, fingerprint, sessionToken, null);
    }

    /**
     * Starts a run for a user profile: like {@link #startRun(UUID, String, ApiKeyFingerprint, DrivethruToken)}, and a
     * failure of the run also publishes {@link LibrarySyncFailedForProfile}, so the user learns about it by the
     * preferred notification channel of the profile (ADR-055). The state of the run names the profile, so a restart on
     * another replica still tells it.
     *
     * @param runId        sync run id stored in the session
     * @param channelId    session notification channel, or {@code null}
     * @param fingerprint  API-key fingerprint
     * @param sessionToken key-free session token
     * @param profileId    the user profile of an OpenID Connect sign-in; {@code null} for a DriveThruRPG sign-in
     */
    public void startRun(final UUID runId, final String channelId, final ApiKeyFingerprint fingerprint,
                         final DrivethruToken sessionToken, final UUID profileId) {
        Run run = newRun(runId, channelId, fingerprint, sessionToken, support.clock().millis(), profileId);
        publishState(run, SyncStatus.RUNNING);
        publishIfPresent(channelId, UserNotificationRequested.info(channelId, SYNC_STARTED_TITLE, SYNC_STARTED_MESSAGE));
        submit(run);
    }

    /**
     * Restarts a run that went silent (interrupted, or unknown after this replica listened for the stale timeout),
     * in the request of its session. The restart claims the run with a newer epoch; the codex ids found so far stay.
     *
     * @param runId        sync run id stored in the session
     * @param channelId    session notification channel, or {@code null}
     * @param fingerprint  API-key fingerprint
     * @param sessionToken key-free session token
     * @return {@code true} if this call restarted the run, {@code false} if this replica already restarted it within
     *         the stale timeout
     */
    public boolean restartRun(final UUID runId, final String channelId, final ApiKeyFingerprint fingerprint,
                              final DrivethruToken sessionToken) {
        Instant now = support.clock().instant();
        if (restartsStarted.asMap().putIfAbsent(runId, now) != null) {
            return false;
        }
        long epoch = Math.max(support.clock().millis(),
                support.registry().find(runId).map(known -> known.epoch() + 1).orElse(0L));
        // The profile comes from the state of the run, so a failure after the restart still reaches it (ADR-055).
        UUID profileId = support.registry().find(runId).map(LibrarySyncRun::profileId).orElse(null);
        Run run = newRun(runId, channelId, fingerprint, sessionToken, epoch, profileId);
        support.metrics().restarted();
        publishState(run, SyncStatus.RUNNING);
        publishIfPresent(channelId, UserNotificationRequested.warning(
                channelId, SYNC_RESTARTED_TITLE, SYNC_RESTARTED_MESSAGE, null));
        log.atInfo()
                .addKeyValue("event.action", "drivethru-sync-restarted")
                .log("DriveThruRPG library sync restarted after it went silent.");
        submit(run);
        return true;
    }

    /**
     * Asks the worker of a run to stop; the worker confirms with its next heartbeat. An interrupted run has no worker
     * left: every replica ends it at once when the request arrives, so this request reports the cancellation itself.
     * The caller removes the publication roles from the session.
     *
     * @param runId       sync run id stored in the session
     * @param fingerprint API-key fingerprint
     * @param channelId   session notification channel, or {@code null}
     */
    public void cancelRun(final UUID runId, final ApiKeyFingerprint fingerprint, final String channelId) {
        boolean interrupted = support.registry().find(runId)
                .filter(known -> known.status() == SyncStatus.INTERRUPTED)
                .isPresent();
        support.clusterEvents().publish(new LibrarySyncCancelRequested(runId, fingerprint,
                support.clock().instant()));
        if (interrupted) {
            support.metrics().ended(LibrarySyncMetrics.CANCELLED);
            log.atInfo()
                    .addKeyValue("event.action", "drivethru-sync-cancelled")
                    .log("DriveThruRPG library sync cancelled by the reader while it waited for its restart.");
            publishIfPresent(channelId, UserNotificationRequested.info(
                    channelId, SYNC_CANCELLED_TITLE, SYNC_CANCELLED_MESSAGE));
            return;
        }
        publishIfPresent(channelId, UserNotificationRequested.info(
                channelId, SYNC_CANCEL_REQUESTED_TITLE, SYNC_CANCEL_REQUESTED_MESSAGE));
        log.atInfo()
                .addKeyValue("event.action", "drivethru-sync-cancel-requested")
                .log("DriveThruRPG library sync cancel requested by the reader.");
    }

    /**
     * Returns the newest key-free token of a run whose worker ran on this replica (the worker may have renewed it).
     *
     * @param runId sync run id
     * @return the token, or empty when the worker ran elsewhere or the run is unknown here
     */
    public Optional<DrivethruToken> latestToken(final UUID runId) {
        return runId == null ? Optional.empty()
                : Optional.ofNullable(latestTokens.getIfPresent(runId)).map(DrivethruToken::sessionCopy);
    }

    private Run newRun(final UUID runId, final String channelId, final ApiKeyFingerprint fingerprint,
                       final DrivethruToken sessionToken, final long epoch, final UUID profileId) {
        return new Run(Objects.requireNonNull(runId, "runId"), channelId,
                Objects.requireNonNull(fingerprint, "fingerprint"),
                Objects.requireNonNull(sessionToken, "sessionToken").sessionCopy(), epoch,
                support.properties().replicaId(), profileId);
    }

    private void submit(final Run run) {
        try {
            syncExecutor.execute(() -> work(run));
        } catch (TaskRejectedException rejected) {
            log.atWarn()
                    .addKeyValue("event.action", "drivethru-sync-rejected")
                    .addKeyValue("exceptionClass", rejected.getClass().getName())
                    .log("DriveThruRPG background library synchronization executor rejected task.");
            if (finish(run, SyncStatus.FAILED)) {
                support.metrics().ended(LibrarySyncMetrics.REJECTED);
                publishIfPresent(run.channelId(), UserNotificationRequested.error(
                        run.channelId(), SYNC_FAILED_TITLE, SYNC_FAILED_MESSAGE, null));
                publishProfileFailure(run, false);
            }
        }
    }

    private void work(final Run run) {
        support.metrics().workerStarted();
        Duration interval = support.properties().heartbeatInterval();
        ScheduledFuture<?> heartbeat = support.scheduler().scheduleAtFixedRate(
                () -> heartbeat(run), support.clock().instant().plus(interval), interval);
        Observation observation = Observation.createNotStarted("drivethru.library.sync", observationRegistry)
                .contextualName("drivethru library sync")
                .start();
        try (Observation.Scope ignored = observation.openScope()) {
            ensureActive(run);
            DriveThruLibrarySnapshot snapshot = libraryLoadCoordinator != null
                    ? libraryLoadCoordinator.reloadCoordinated(run.fingerprint(), run.token(),
                            batch -> applyBatch(run, batch), () -> ensureActive(run))
                    : driveThruRPGService.streamOwnedProductBatches(run.token(), batch -> applyBatch(run, batch));
            run.customerId(snapshot.customerId());
            ensureActive(run);
            // The heartbeat may confirm a cancel request between the last check and the completion.
            String outcome = snapshot.complete() ? "success" : "incomplete";
            observation.lowCardinalityKeyValue("outcome", complete(run, snapshot) ? outcome : "cancelled");
        } catch (RunCancelledException cancelled) {
            observation.lowCardinalityKeyValue("outcome", "cancelled");
            confirmCancel(run);
        } catch (SupersededSyncException superseded) {
            observation.lowCardinalityKeyValue("outcome", "superseded");
            log.atDebug()
                    .addKeyValue("event.action", "drivethru-sync-superseded")
                    .log("DriveThruRPG background library sync stopped: a newer epoch took the run over.");
        } catch (NoValidTokenException unrenewable) {
            if (stoppedBeforeFailure(run, observation)) {
                return;
            }
            observation.lowCardinalityKeyValue("outcome", "reauth-required");
            observation.error(new IllegalStateException("DriveThruRPG library sync reauth-required"));
            if (finish(run, SyncStatus.REAUTH_REQUIRED)) {
                support.metrics().ended(LibrarySyncMetrics.REAUTH_REQUIRED);
                log.atInfo()
                        .addKeyValue("event.action", "drivethru-sync-reauth-required")
                        .log("DriveThruRPG session token expired during background synchronization; "
                                + "re-sign-in required.");
                publishIfPresent(run.channelId(), UserNotificationRequested.error(run.channelId(),
                        REAUTH_REQUIRED_TITLE, REAUTH_REQUIRED_MESSAGE,
                        NotificationAction.navigateUrl("Sign in again", "/login")));
                publishProfileFailure(run, true);
            }
        } catch (RuntimeException failure) {
            if (stoppedBeforeFailure(run, observation)) {
                return;
            }
            observation.lowCardinalityKeyValue("outcome", "error");
            observation.error(new IllegalStateException("DriveThruRPG library sync error"));
            if (finish(run, SyncStatus.FAILED)) {
                support.metrics().ended(LibrarySyncMetrics.FAILED);
                log.atWarn()
                        .addKeyValue("event.action", "drivethru-sync-failed")
                        .addKeyValue("exceptionClass", failure.getClass().getName())
                        .log("DriveThruRPG background library synchronization failed.");
                publishIfPresent(run.channelId(), UserNotificationRequested.error(
                        run.channelId(), SYNC_FAILED_TITLE, SYNC_FAILED_MESSAGE, null));
                publishProfileFailure(run, false);
            }
        } finally {
            heartbeat.cancel(false);
            observation.stop();
            support.metrics().workerStopped();
        }
    }

    /**
     * A run the reader cancelled or a newer epoch took over stops without reporting a failure that happened in the
     * meantime: the cancel is confirmed, a superseded run stays silent.
     *
     * @return {@code true} when the failure must not be reported
     */
    private boolean stoppedBeforeFailure(final Run run, final Observation observation) {
        try {
            ensureActive(run);
            return false;
        } catch (RunCancelledException cancelled) {
            observation.lowCardinalityKeyValue("outcome", "cancelled");
            confirmCancel(run);
            return true;
        } catch (SupersededSyncException superseded) {
            observation.lowCardinalityKeyValue("outcome", "superseded");
            return true;
        }
    }

    private boolean complete(final Run run, final DriveThruLibrarySnapshot snapshot) {
        if (!finish(run, SyncStatus.COMPLETED)) {
            return false;
        }
        if (!snapshot.complete()) {
            // The run keeps what it found; the reader learns that a later sign-in loads the rest (ADR-023).
            // The incomplete snapshot is not cached.
            support.metrics().ended(LibrarySyncMetrics.INCOMPLETE);
            log.atWarn()
                    .addKeyValue("event.action", "drivethru-sync-incomplete")
                    .addKeyValue("productCount", snapshot.productIds().size())
                    .log("DriveThruRPG background library synchronization completed without some library pages.");
            publishIfPresent(run.channelId(), UserNotificationRequested.warning(
                    run.channelId(),
                    SYNC_INCOMPLETE_TITLE,
                    SYNC_INCOMPLETE_MESSAGE,
                    NotificationAction.reloadCurrentPage("Reload page")));
            return true;
        }
        support.metrics().ended(LibrarySyncMetrics.SUCCESS);
        log.atInfo()
                .addKeyValue("event.action", "drivethru-sync-completed")
                .addKeyValue("productCount", snapshot.productIds().size())
                .log("DriveThruRPG background library synchronization completed.");
        publishIfPresent(run.channelId(), UserNotificationRequested.success(
                run.channelId(),
                SYNC_COMPLETE_TITLE,
                SYNC_COMPLETE_MESSAGE,
                NotificationAction.reloadCurrentPage("Reload page")));
        return true;
    }

    /**
     * Heartbeat task: confirms a cancel request at once (also while the worker waits for DriveThruRPG) and otherwise
     * reports the running state. Never throws, so the schedule keeps running.
     */
    void heartbeat(final Run run) {
        try {
            if (run.finished()) {
                return;
            }
            Optional<LibrarySyncRun> known = support.registry().find(run.runId());
            if (known.filter(current -> current.status() == SyncStatus.CANCEL_REQUESTED
                    || current.status() == SyncStatus.CANCELLED).isPresent()) {
                run.cancel();
                confirmCancel(run);
                return;
            }
            publishState(run, SyncStatus.RUNNING);
        } catch (RuntimeException failure) {
            log.atWarn()
                    .addKeyValue("event.action", "drivethru-sync-heartbeat-failed")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("DriveThruRPG library sync heartbeat could not be sent.");
        }
    }

    private void confirmCancel(final Run run) {
        if (finish(run, SyncStatus.CANCELLED)) {
            support.metrics().ended(LibrarySyncMetrics.CANCELLED);
            log.atInfo()
                    .addKeyValue("event.action", "drivethru-sync-cancelled")
                    .log("DriveThruRPG library sync cancelled by the reader.");
            publishIfPresent(run.channelId(), UserNotificationRequested.info(
                    run.channelId(), SYNC_CANCELLED_TITLE, SYNC_CANCELLED_MESSAGE));
        }
    }

    private void applyBatch(final Run run, final DriveThruLibraryBatch batch) {
        ensureActive(run);
        run.addCodexIds(resolve(batch.productIds()));
        run.customerId(batch.customerId());
    }

    /**
     * Stops the worker when the reader cancelled the run or a newer epoch took it over.
     */
    private void ensureActive(final Run run) {
        if (run.cancelRequested()) {
            throw new RunCancelledException();
        }
        Optional<LibrarySyncRun> known = support.registry().find(run.runId());
        if (known.isEmpty()) {
            return;
        }
        LibrarySyncRun current = known.get();
        if (current.status() == SyncStatus.CANCEL_REQUESTED || current.status() == SyncStatus.CANCELLED) {
            throw new RunCancelledException();
        }
        if (current.epoch() > run.epoch()
                || (current.epoch() == run.epoch() && !current.owner().equals(run.owner()))) {
            throw new SupersededSyncException("Library sync run taken over by a newer epoch.");
        }
    }

    /** Publishes the final state once; returns {@code false} when the run had already finished. */
    private boolean finish(final Run run, final SyncStatus status) {
        if (!run.markFinished()) {
            return false;
        }
        publishState(run, status);
        return true;
    }

    private void publishState(final Run run, final SyncStatus status) {
        latestTokens.put(run.runId(), run.token().sessionCopy());
        List<String> codexIds = status == SyncStatus.CANCELLED ? List.of() : run.codexIds();
        support.clusterEvents().publish(new LibrarySyncState(run.runId(), run.fingerprint(), run.channelId(),
                run.owner(), run.epoch(), status, codexIds, run.customerId(), support.clock().instant(),
                run.profileId()));
    }

    private List<String> resolve(final List<Integer> productIds) {
        return productIds.isEmpty()
                ? List.of()
                : catalogReferenceQuery.findPublicationsByProductIds(Set.copyOf(productIds)).stream()
                        .map(CatalogPublicationReference::codexId)
                        .distinct()
                        .toList();
    }

    private void publishIfPresent(final String channelId, final UserNotificationRequested event) {
        if (channelId != null && !channelId.isBlank() && eventPublisher != null) {
            eventPublisher.publishEvent(event);
        }
    }

    /**
     * Tells the user profile of the run that the run failed (ADR-055); a run without a profile tells nobody beyond the
     * session.
     */
    private void publishProfileFailure(final Run run, final boolean reauthRequired) {
        if (run.profileId() != null && eventPublisher != null) {
            eventPublisher.publishEvent(new LibrarySyncFailedForProfile(run.profileId(), run.runId(), reauthRequired));
        }
    }

    /** Thrown inside the worker when the reader cancelled the run. */
    private static class RunCancelledException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        // Explicit constructor: it only passes a fixed message to super(...) without a stack trace; Lombok has no feature for that.
        RunCancelledException() {
            super("Library sync cancelled by the reader.", null, false, false);
        }
    }

    /**
     * A run executed by a worker on this replica: its identity, the token it uses and what it found so far.
     */
    static class Run {
        private final UUID runId;
        private final String channelId;
        private final ApiKeyFingerprint fingerprint;
        private final DrivethruToken token;
        private final long epoch;
        private final String owner;
        /** The user profile of an OpenID Connect sign-in; {@code null} for a DriveThruRPG sign-in. */
        private final UUID profileId;
        private final Set<String> codexIds = new LinkedHashSet<>();
        private final AtomicBoolean finished = new AtomicBoolean();
        private final AtomicBoolean cancelRequested = new AtomicBoolean();
        private volatile String customerId;

        // Explicit constructor: it derives the customer ID from the token, which Lombok cannot express.
        @SuppressWarnings("java:S107") // the identity of the run
        Run(final UUID runId, final String channelId, final ApiKeyFingerprint fingerprint,
            final DrivethruToken token, final long epoch, final String owner, final UUID profileId) {
            this.profileId = profileId;
            this.runId = runId;
            this.channelId = channelId;
            this.fingerprint = fingerprint;
            this.token = token;
            this.epoch = epoch;
            this.owner = owner;
            this.customerId = token.getCustomerId();
        }

        UUID runId() {
            return runId;
        }

        String channelId() {
            return channelId;
        }

        ApiKeyFingerprint fingerprint() {
            return fingerprint;
        }

        DrivethruToken token() {
            return token;
        }

        long epoch() {
            return epoch;
        }

        String owner() {
            return owner;
        }

        UUID profileId() {
            return profileId;
        }

        String customerId() {
            return customerId;
        }

        void customerId(final String found) {
            if (customerId == null && found != null) {
                customerId = found;
            }
        }

        synchronized void addCodexIds(final List<String> found) {
            codexIds.addAll(found);
        }

        synchronized List<String> codexIds() {
            return List.copyOf(codexIds);
        }

        boolean finished() {
            return finished.get();
        }

        boolean markFinished() {
            return finished.compareAndSet(false, true);
        }

        boolean cancelRequested() {
            return cancelRequested.get();
        }

        void cancel() {
            cancelRequested.set(true);
        }
    }
}
