/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import de.paladinsinn.torg.core.security.application.port.out.UserProfilePurgeHook;
import de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.UUID;

/**
 * The purge hook of the DCIS (ADR-064): before {@code torg-security} deletes a closed profile, the DCIS pseudonymizes
 * its operatives and releases every other reference to it and its images (ADR-041, ADR-042, ADR-053), in the
 * transaction of the purge.
 *
 * @author klenkes74
 * @since 4.1.0
 */
@RequiredArgsConstructor
public class DcisProfilePurgeHook implements UserProfilePurgeHook {
    @NonNull
    private final ProfilePurgeCommand command;

    @Override
    public void beforePurge(final UUID profileId) {
        command.pseudonymizeForPurge(profileId);
    }
}
