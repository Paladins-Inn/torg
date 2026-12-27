/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import de.paladinsinn.torg.core.security.application.port.out.UserProfilePurgeHook;
import de.paladinsinn.torg.dcis.application.port.out.FormerProfilePort;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.UUID;

/**
 * The purge hook for the former tables of the DCIS (ADR-064): the copy of a purged profile goes in the transaction of
 * the purge, so the purge leaves no user name and no email address behind. The release that drops the former tables
 * removes this hook.
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Slf4j
@RequiredArgsConstructor
public class FormerProfilePurgeHook implements UserProfilePurgeHook {
    @NonNull
    private final FormerProfilePort formerProfiles;

    @Override
    public void beforePurge(final UUID profileId) {
        int deleted = formerProfiles.delete(profileId);
        log.info("Former copy of a user profile deleted for its purge. profile={}, copies={}", profileId, deleted);
    }
}
