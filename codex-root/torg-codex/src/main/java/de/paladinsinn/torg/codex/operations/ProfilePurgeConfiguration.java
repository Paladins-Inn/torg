/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import de.paladinsinn.torg.codex.application.port.out.FormerIdentityPort;
import de.paladinsinn.torg.core.security.application.port.out.ProfilePurgeCleanup;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the step of the Torg Codex at the end of a run of the scheduled purge of closed user profiles (ADR-064). The
 * scheduled job itself comes from {@code torg-security}; {@code torg.codex.profile-purge.*} configures it.
 */
@Configuration(proxyBeanMethods = false)
public class ProfilePurgeConfiguration {
    /**
     * The former identities whose profile an earlier version purged. The release that drops
     * {@code torg_editorial_identity} removes this step.
     *
     * @param formerIdentities the former editorial identities.
     * @return the step.
     */
    @Bean
    ProfilePurgeCleanup formerIdentityCleanup(final FormerIdentityPort formerIdentities) {
        return new ProfilePurgeCleanup("former-identities", formerIdentities::deleteExpired);
    }
}
