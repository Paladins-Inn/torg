/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.message;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class ActionToastsTest {
    private final List<UserToastRequested> published = new ArrayList<>();

    @Test
    void theCodeOfTheEventAsksForASuccess() {
        ActionToasts.publish(published::add, () -> Optional.of("briefing-saved"));
        ActionToasts.publish(published::add, Optional::empty);

        assertThat(published).containsExactly(
                UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "briefing-saved"));
    }

    @Test
    void aFailureNeverReachesTheTransactionOfTheAction() {
        assertThatCode(() -> {
            ActionToasts.publish(published::add, () -> Optional.of("No code"));
            ActionToasts.publish(published::add, () -> {
                throw new IllegalStateException("broken");
            });
        }).doesNotThrowAnyException();
        assertThat(published).isEmpty();
    }
}
