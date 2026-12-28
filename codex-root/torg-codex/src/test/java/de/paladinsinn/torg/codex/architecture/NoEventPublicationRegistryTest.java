/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.architecture;

import org.junit.jupiter.api.Test;
import org.springframework.util.ClassUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The shared application parent brings no event publication registry of Spring Modulith (ADR-039): nothing uses it, its
 * table does not exist, and its bean {@code eventPublicationRegistry} fails at the shutdown of the application.
 */
class NoEventPublicationRegistryTest {
    @Test
    void theRegistryIsNotOnTheClassPath() {
        assertThat(ClassUtils.isPresent("org.springframework.modulith.events.core.EventPublicationRegistry", null))
                .isFalse();
        assertThat(ClassUtils.isPresent("org.springframework.modulith.events.jpa.JpaEventPublicationRepository", null))
                .isFalse();
    }
}
