/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import de.paladinsinn.torg.codex.application.port.out.FormerIdentityPort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePurgeHook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * The purge hook of the Torg Codex (ADR-064): the former editorial identity of a purged user profile goes in the
 * transaction of the purge, so the purge leaves no display name behind. The release that drops
 * {@code torg_editorial_identity} removes this hook.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FormerIdentityPurgeHook implements UserProfilePurgeHook {
    private final FormerIdentityPort formerIdentities;

    @Override
    public void beforePurge(final UUID profileId) {
        int deleted = formerIdentities.delete(profileId);
        log.info("Former editorial identity of a user profile deleted for its purge. profile={}, identities={}",
                profileId, deleted);
    }
}
