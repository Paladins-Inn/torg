/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Session source for sessions kept in the servlet container: tracks the live sessions of this JVM through the
 * servlet session lifecycle and reads their attributes only when the counts are asked for. Only references are
 * held; session ids are never read.
 */
public class ContainerSessionSource implements ActiveSessionSource, HttpSessionListener {

    private final Set<HttpSession> sessions = ConcurrentHashMap.newKeySet();

    @Override
    public void sessionCreated(final HttpSessionEvent event) {
        sessions.add(event.getSession());
    }

    @Override
    public void sessionDestroyed(final HttpSessionEvent event) {
        sessions.remove(event.getSession());
    }

    @Override
    public SessionCounts counts() {
        SessionCounts counts = SessionCounts.EMPTY;
        for (final HttpSession session : sessions) {
            try {
                counts = counts.plus(SessionKind.of(
                        session.getAttribute(SessionKind.READER_CONTEXT_KEY),
                        session.getAttribute(SessionKind.EDITORIAL_CONTEXT_KEY)));
            } catch (final IllegalStateException invalidated) {
                // invalidated between the lifecycle event and now: not an active session
            }
        }
        return counts;
    }
}
