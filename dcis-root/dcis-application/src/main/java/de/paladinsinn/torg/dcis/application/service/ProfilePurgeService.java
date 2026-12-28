/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ProfileReferencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentChange;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Prepares the DCIS for the purge of a closed user profile (ADR-064): it pseudonymizes the operatives of the profile,
 * deleted ones included, and removes their owner (ADR-041), it removes every other reference to the profile (ADR-053), and it removes the profile
 * as owner from the images that stay (ADR-042). The system acts, so the history entries of the pseudonymization have no
 * creator. Every step joins the transaction of the purge of the profile; a failure rolls the purge of that profile back.
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Slf4j
@RequiredArgsConstructor
public class ProfilePurgeService implements ProfilePurgeCommand {
    @NonNull
    private final OperativePersistencePort operatives;
    /** Deletes the uploaded portraits on behalf of the owner and releases the other images (ADR-041, ADR-042). */
    @NonNull
    private final TitleImages titleImages;
    /** The domain events of the pseudonymized operatives; the entry of the deletion comes from them (ADR-053). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final ProfileReferencePort references;
    @NonNull
    private final Clock clock;

    @Override
    public PurgedProfile pseudonymizeForPurge(final UUID profileId) {
        List<Operative> owned = operatives.findByOwner(profileId);
        for (Operative operative : owned) {
            // Only here the operative loses its owner (ADR-041).
            Operative result = operatives.save(operative.releaseToOrganisation(clock));
            // The closing of the account ended the consents already (ADR-041); a remaining one ends here at the latest.
            events.publish(NewsConsentHistory.withEnd(new OperativeEvent(DcisChange.UPDATED, result,
                    EventHistory.of(null, null, HistoryEntries.change(HistoryOwner.of(operative), HistoryAction.DELETED))),
                    operative, NewsConsentChange.ENDED_BY_DELETION));
            titleImages.dropReplaced(operative.getPortraitUrl(), null, operative.getOwner());
        }
        // Rewrites every history entry of the profile in this transaction, so the erasure is never lost (ADR-053).
        ReleasedReferences released = references.release(profileId, HistoryEntry.PSEUDONYMIZED_DATA,
                OffsetDateTime.now(clock));
        // After the operatives: their portraits are deleted on behalf of the owner, who must still own them.
        int images = titleImages.releaseOwner(profileId);
        log.info("DCIS data of a user profile pseudonymized for its purge. profile={}, operatives={}, history={},"
                        + " commanders={}, arbitrations={}, parties={}, blocks={}, images={}", profileId, owned.size(),
                released.historyEntries(), released.commanders(), released.arbitrations(), released.parties(),
                released.blocks(), images);
        return new PurgedProfile(owned.size(), released);
    }
}
