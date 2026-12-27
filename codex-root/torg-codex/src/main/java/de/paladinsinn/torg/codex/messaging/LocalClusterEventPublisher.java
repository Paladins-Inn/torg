/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Objects;

/**
 * Delivers cluster events in-process only, as Spring events (ADR-003). Used without the
 * profile {@code messaging}: local development, tests and deployments with a single replica.
 *
 * <p><b>Not wired any more</b> since the move of the cluster events to {@code torg-events} (ADR-003). The class is
 * removed with the transition code of the former format in the next release; its test goes with it after approval.</p>
 */
@RequiredArgsConstructor
@Deprecated(forRemoval = true)
public class LocalClusterEventPublisher implements ClusterEventPort {

    @NonNull
    private final ApplicationEventPublisher publisher;

    @Override
    public void publish(final ClusterEvent event) {
        publisher.publishEvent(Objects.requireNonNull(event, "event"));
    }
}
