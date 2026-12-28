/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceFilter;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Driven port: the evidences of the consents to the naming of operatives (ADR-041). The adapter encrypts the email
 * address (ADR-009). Every change joins the transaction of the caller.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public interface NewsConsentEvidencePersistencePort {
    /**
     * Locks the user profile against a parallel closing until the end of the transaction.
     *
     * @param profile the id of the user profile.
     * @return {@code true} if the profile exists and its account is open.
     */
    boolean lockOpenProfile(UUID profile);

    /**
     * @param evidence the new evidence.
     */
    void add(NewsConsentEvidence evidence);

    /**
     * Stores the end of the consent of an operative in its evidence.
     *
     * @param operative the id of the operative.
     * @param ended     the time of the end or of the renewal.
     * @return the number of changed evidences.
     */
    int end(UUID operative, OffsetDateTime ended);

    /**
     * @param filter  the search.
     * @param request the requested page.
     * @return a page of the evidences, the latest consent first.
     */
    Page<NewsConsentEvidence> find(NewsConsentEvidenceFilter filter, PageRequest request);

    /**
     * Changes the hold of an evidence; an evidence that has the wanted state already stays as it is.
     *
     * @param id   the id of the evidence.
     * @param held the time since which the deletion is held; {@code null} lifts the hold.
     * @return {@code true} if the state changed.
     */
    boolean setHold(UUID id, OffsetDateTime held);

    /**
     * @param id the id of the evidence.
     * @return {@code true} if it exists.
     */
    boolean exists(UUID id);

    /**
     * @param profile     the id of the user profile that is deleted.
     * @param deleted     the time of the deletion.
     * @param deleteAfter the end of the retention.
     * @return the number of evidences of the profile.
     */
    int startRetention(UUID profile, OffsetDateTime deleted, OffsetDateTime deleteAfter);

    /**
     * @param now the time of the run.
     * @return the ids of the evidences whose retention is over and that nobody holds.
     */
    List<UUID> findDue(OffsetDateTime now);

    /**
     * Deletes an evidence if its retention is still over and nobody holds it.
     *
     * @param id  the id of the evidence.
     * @param now the time of the run.
     * @return {@code true} if it was deleted.
     */
    boolean deleteDue(UUID id, OffsetDateTime now);
}
