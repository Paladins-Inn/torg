/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.security.DriveThruSessionSyncState;
import de.paladinsinn.security.SyncStatus;
import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.in.UserNotificationQuery;
import de.paladinsinn.torg.codex.application.port.out.UserNotificationStorePort;
import de.paladinsinn.torg.codex.application.service.UserNotificationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.util.WebUtils;

import java.time.Instant;
import java.util.*;

/**
 * Shared non-controller web support binding opaque session notification channels, assembling SSR
 * {@link ToastRegionViewModel}s, handling request-scoped authentication-failure toasts, and
 * executing SSE subscription and UUID acknowledgment protocols (T031, ADR-024).
 */
@RequiredArgsConstructor
public class WebNotificationSupport {

    public static final String CODEX_STREAM_ENDPOINT = "/notifications/stream";
    public static final String CODEX_ACK_ENDPOINT = "/notifications/ack";
    public static final String ADMIN_STREAM_ENDPOINT = "/admin/notifications/stream";
    public static final String ADMIN_ACK_ENDPOINT = "/admin/notifications/ack";

    private static final String REQUEST_TOASTS_ATTR = WebNotificationSupport.class.getName() + ".requestToasts";

    private final UserNotificationQuery notificationQuery;
    private final UserNotificationStorePort storePort;
    private final ToastViewModelMapper toastMapper;
    private final SseNotificationBroadcaster sseBroadcaster;

    /**
     * Resolves an existing session notification channel without creating an {@link HttpSession}.
     *
     * @param request current HTTP request
     * @return existing channel ID when present
     */
    public Optional<String> existingChannelId(final HttpServletRequest request) {
        if (request == null) {
            return Optional.empty();
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return Optional.empty();
        }
        try {
            synchronized (WebUtils.getSessionMutex(session)) {
                if (session.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR)
                        instanceof String channelId && !channelId.isBlank()) {
                    return Optional.of(channelId);
                }
                return Optional.empty();
            }
        } catch (IllegalStateException invalidated) {
            return Optional.empty();
        }
    }

    /**
     * Returns or creates the session's opaque notification channel ID, optionally registering it
     * as an authenticated user channel for broadcast delivery.
     *
     * @param request       current HTTP request
     * @param authenticated whether the session represents a signed-in user
     * @return opaque channel ID
     */
    public String getOrCreateChannelId(final HttpServletRequest request, final boolean authenticated) {
        HttpSession session = request.getSession(true);
        String channelId;
        synchronized (WebUtils.getSessionMutex(session)) {
            if (session.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR)
                    instanceof String existing && !existing.isBlank()) {
                channelId = existing;
            } else {
                channelId = UUID.randomUUID().toString();
                session.setAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR, channelId);
            }
        }
        if (authenticated) {
            storePort.registerAuthenticatedChannel(channelId);
        }
        return channelId;
    }

    /**
     * Attaches a transient request-scoped sticky error toast (e.g. login rejection) without
     * allocating an authenticated notification channel.
     *
     * @param request current HTTP request
     * @param title   toast heading
     * @param message toast body
     */
    public void addRequestErrorToast(
            final HttpServletRequest request,
            final String title,
            final String message) {
        addRequestToast(request, NotificationSeverity.ERROR, title, message);
    }

    /**
     * Attaches a transient request-scoped toast of any severity without allocating a notification channel, for
     * example the confirmation after a change that the page of the redirect shows. Success and info toasts
     * dismiss themselves; warnings and errors stay until the user closes them.
     *
     * @param request  current HTTP request
     * @param severity severity of the toast
     * @param title    toast heading
     * @param message  toast body
     */
    @SuppressWarnings("unchecked")
    public void addRequestToast(
            final HttpServletRequest request,
            final NotificationSeverity severity,
            final String title,
            final String message) {
        if (request == null) {
            return;
        }
        List<UserNotification> list = (List<UserNotification>) request.getAttribute(REQUEST_TOASTS_ATTR);
        if (list == null) {
            list = new ArrayList<>();
            request.setAttribute(REQUEST_TOASTS_ATTR, list);
        }
        list.add(new UserNotification(
                UUID.randomUUID(),
                severity,
                title,
                message,
                Instant.now(),
                null));
    }

    /**
     * Builds the SSR toast region for the reader layout without allocating sessions for anonymous
     * catalog views.
     *
     * @param request  current HTTP request
     * @param signedIn whether the caller is signed in
     * @return reader toast region view model
     */
    public ToastRegionViewModel buildReaderToastRegion(
            final HttpServletRequest request,
            final boolean signedIn) {
        Optional<String> channelOpt = signedIn && request != null
                ? Optional.of(getOrCreateChannelId(request, true))
                : existingChannelId(request);
        SyncIndicator indicator = signedIn ? SyncIndicator.forPage(currentSyncStatus(request)) : SyncIndicator.NONE;
        return buildRegion(request, channelOpt, CODEX_STREAM_ENDPOINT, CODEX_ACK_ENDPOINT, indicator);
    }

    /**
     * Builds the SSR toast region for the {@code /admin} layout.
     *
     * @param request current HTTP request
     * @return admin toast region view model
     */
    public ToastRegionViewModel buildAdminToastRegion(final HttpServletRequest request) {
        Optional<String> channelOpt = existingChannelId(request);
        return buildRegion(request, channelOpt, ADMIN_STREAM_ENDPOINT, ADMIN_ACK_ENDPOINT, SyncIndicator.NONE);
    }

    /**
     * Handles {@code GET .../notifications/stream}: returns {@code 204 No Content} without session
     * allocation when no channel exists, or opens an {@link SseEmitter} stream otherwise.
     *
     * <p>The return type is deliberately {@code ResponseEntity<SseEmitter>} and not {@code Object}:
     * when the stream ends (completion on logout/session invalidation or container timeout), Spring
     * re-dispatches the request with an empty async result and picks the return value handler from
     * the declared type. Only an emitter-typed declaration lets the SSE handler finish that
     * re-dispatch; with {@code Object} Spring falls back to a default view named after the request
     * path and logs a {@code NoResourceFoundException} for every closed stream.</p>
     *
     * @param request  current HTTP request
     * @param response current HTTP response
     * @param surface  UI layout surface
     * @return {@code 204} response without body or {@code 200} response carrying the {@link SseEmitter}
     */
    public ResponseEntity<SseEmitter> openStream(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final NotificationSurface surface) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
        Optional<String> channelOpt = existingChannelId(request);
        if (channelOpt.isEmpty()) {
            return ResponseEntity.noContent()
                    .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                    .build();
        }
        response.setHeader("X-Accel-Buffering", "no");
        return ResponseEntity.ok(sseBroadcaster.subscribe(channelOpt.get(), surface));
    }

    /**
     * Handles {@code POST .../notifications/ack}: validates up to 20 UUID parameters and
     * acknowledges matching IDs scoped strictly to the session's own channel.
     *
     * @param rawIds   submitted UUID strings
     * @param request  current HTTP request
     * @param response current HTTP response
     * @return {@code 204 No Content} or {@code 400 Bad Request}
     */
    public ResponseEntity<Void> acknowledge(
            final List<String> rawIds,
            final HttpServletRequest request,
            final HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
        if (rawIds == null || rawIds.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        if (rawIds.size() > UserNotificationService.MAX_PENDING_BATCH) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        Set<UUID> parsedIds = new LinkedHashSet<>(rawIds.size());
        for (String raw : rawIds) {
            if (raw == null || raw.isBlank()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
            }
            try {
                parsedIds.add(UUID.fromString(raw.strip()));
            } catch (IllegalArgumentException malformed) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
            }
        }
        existingChannelId(request)
                .ifPresent(channelId -> notificationQuery.acknowledge(channelId, parsedIds));
        return ResponseEntity.noContent().build();
    }

    @SuppressWarnings("unchecked")
    private ToastRegionViewModel buildRegion(
            final HttpServletRequest request,
            final Optional<String> channelOpt,
            final String streamUrl,
            final String ackUrl,
            final SyncIndicator syncIndicator) {
        List<ToastViewModel> combined = new ArrayList<>();
        if (request != null && request.getAttribute(REQUEST_TOASTS_ATTR) instanceof List<?> reqToasts) {
            for (Object item : reqToasts) {
                if (item instanceof UserNotification notification) {
                    combined.add(toastMapper.toViewModel(notification));
                }
            }
        }
        if (channelOpt.isPresent()) {
            List<UserNotification> pending = notificationQuery.pending(channelOpt.get());
            combined.addAll(toastMapper.toViewModels(pending));
            return new ToastRegionViewModel(combined, streamUrl, ackUrl, syncIndicator);
        }
        return new ToastRegionViewModel(combined, null, null, syncIndicator);
    }

    private static SyncStatus currentSyncStatus(final HttpServletRequest request) {
        HttpSession session = request == null ? null : request.getSession(false);
        if (session == null) {
            return null;
        }
        try {
            return session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY)
                    instanceof DriveThruSessionSyncState state ? state.status() : null;
        } catch (IllegalStateException invalidated) {
            return null;
        }
    }

}
