/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ContainerSessionSourceTest {

    private final ContainerSessionSource source = new ContainerSessionSource();

    private HttpSession session(final Object reader, final Object editorial) {
        var session = mock(HttpSession.class);
        when(session.getAttribute(SessionKind.READER_CONTEXT_KEY)).thenReturn(reader);
        when(session.getAttribute(SessionKind.EDITORIAL_CONTEXT_KEY)).thenReturn(editorial);
        source.sessionCreated(new HttpSessionEvent(session));
        return session;
    }

    @Test
    void noSessionsGiveEmptyCounts() {
        assertThat(source.counts()).isEqualTo(SessionCounts.EMPTY);
    }

    @Test
    void countsSessionsPerKind() {
        session(null, null);
        session(SessionKindTest.reader(), null);
        session(null, SessionKindTest.editorial());
        session(SessionKindTest.reader(), SessionKindTest.editorial());

        assertThat(source.counts()).isEqualTo(new SessionCounts(4, 1, 2, 2));
    }

    @Test
    void destroyedSessionsAreNoLongerCounted() {
        var gone = session(null, null);
        session(null, null);

        source.sessionDestroyed(new HttpSessionEvent(gone));

        assertThat(source.counts().total()).isEqualTo(1);
    }

    @Test
    void invalidatedSessionsAreSkipped() {
        var invalid = mock(HttpSession.class);
        when(invalid.getAttribute(SessionKind.READER_CONTEXT_KEY)).thenThrow(new IllegalStateException("invalidated"));
        source.sessionCreated(new HttpSessionEvent(invalid));
        session(null, null);

        assertThat(source.counts()).isEqualTo(new SessionCounts(1, 1, 0, 0));
    }
}
