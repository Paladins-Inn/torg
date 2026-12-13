/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.web.notification.NotificationSurface;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * Administrative-surface inbound controller exposing the session-derived SSE toast stream and
 * CSRF-protected notification acknowledgment endpoint using isolated admin templates (US2, FR-005,
 * FR-019, ADR-020, ADR-024).
 */
@Controller
@RequiredArgsConstructor
public class AdminNotificationController {

    private final WebNotificationSupport notificationSupport;

    @GetMapping(path = WebNotificationSupport.ADMIN_STREAM_ENDPOINT, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> streamToasts(
            final HttpServletRequest request,
            final HttpServletResponse response) {
        return notificationSupport.openStream(request, response, NotificationSurface.ADMIN);
    }

    @PostMapping(WebNotificationSupport.ADMIN_ACK_ENDPOINT)
    public ResponseEntity<Void> acknowledgeToasts(
            @RequestParam(name = "id", required = false) final List<String> ids,
            final HttpServletRequest request,
            final HttpServletResponse response) {
        return notificationSupport.acknowledge(ids, request, response);
    }
}
