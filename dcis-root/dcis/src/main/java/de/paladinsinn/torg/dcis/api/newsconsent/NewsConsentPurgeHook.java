/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.newsconsent;

import de.paladinsinn.torg.core.security.application.port.out.UserProfilePurgeHook;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceCommand;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.UUID;

/**
 * The purge hook that starts the retention of the evidences of the consents of a user profile (ADR-041, ADR-064), in
 * the transaction of the purge. The evidences outlive the profile.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@RequiredArgsConstructor
public class NewsConsentPurgeHook implements UserProfilePurgeHook {
    @NonNull
    private final NewsConsentEvidenceCommand evidences;

    @Override
    public void beforePurge(final UUID profileId) {
        evidences.startRetention(profileId);
    }
}
