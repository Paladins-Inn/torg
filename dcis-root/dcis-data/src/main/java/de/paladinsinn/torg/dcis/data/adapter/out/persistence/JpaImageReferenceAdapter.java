/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.data.repository.DecisionPointRepository;
import de.paladinsinn.torg.dcis.data.repository.FactionRepository;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.ImageUrlPolicy;
import lombok.NonNull;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link ImageReferencePort}: an image url is in use while an operative has it as portrait or
 * a mission, a report, or a note to operatives has it as title image, or a faction has the uploaded image as logo,
 * favicon, or symbol image, or a decision point has its id as image (ADR-042, ADR-062).
 */
@Transactional(readOnly = true)
public class JpaImageReferenceAdapter implements ImageReferencePort {
    private static final String UPLOADED = "/images/";

    @NonNull
    private final OperativeRepository operatives;
    @NonNull
    private final MissionRepository missions;
    @NonNull
    private final ReportRepository reports;
    @NonNull
    private final NoteToOperativesRepository notes;
    /** The factions and their images; {@code null} if the factions are not checked. */
    private final FactionRepository factions;
    /** The decision points, which store the id of their image; {@code null} if they are not checked (ADR-062). */
    private final DecisionPointRepository decisionPoints;

    /**
     * Creates the adapter without the faction images.
     *
     * @param operatives the operatives.
     * @param missions   the missions.
     * @param reports    the reports.
     * @param notes      the notes to operatives.
     */
    public JpaImageReferenceAdapter(final OperativeRepository operatives,
                                    final MissionRepository missions, final ReportRepository reports,
                                    final NoteToOperativesRepository notes) {
        this(operatives, missions, reports, notes, null);
    }

    /**
     * Creates the adapter.
     *
     * @param operatives the operatives.
     * @param missions   the missions.
     * @param reports    the reports.
     * @param notes      the notes to operatives.
     * @param factions   the factions, whose logo, favicon, and symbol image are images of the image function;
     *                   {@code null} to leave them out.
     */
    public JpaImageReferenceAdapter(final OperativeRepository operatives,
                                    final MissionRepository missions, final ReportRepository reports,
                                    final NoteToOperativesRepository notes, final FactionRepository factions) {
        this(operatives, missions, reports, notes, factions, null);
    }

    /**
     * Creates the adapter with the decision points (ADR-062).
     *
     * @param operatives     the operatives.
     * @param missions       the missions.
     * @param reports        the reports.
     * @param notes          the notes to operatives.
     * @param factions       the factions, whose logo, favicon, and symbol image are images of the image function;
     *                       {@code null} to leave them out.
     * @param decisionPoints the decision points, which store the id of their image; {@code null} to leave them out.
     */
    public JpaImageReferenceAdapter(@NonNull final OperativeRepository operatives,
                                    @NonNull final MissionRepository missions, @NonNull final ReportRepository reports,
                                    @NonNull final NoteToOperativesRepository notes, final FactionRepository factions,
                                    final DecisionPointRepository decisionPoints) {
        this.operatives = operatives;
        this.missions = missions;
        this.reports = reports;
        this.notes = notes;
        this.factions = factions;
        this.decisionPoints = decisionPoints;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isReferenced(final String url) {
        if (url == null) {
            return false;
        }
        // Compare the canonical form, and ignore the case for rows that hold another spelling of the same image.
        String canonical = ImageUrlPolicy.canonical(url);
        return operatives.existsByPortraitUrlIgnoreCase(canonical) || isReferencedByOthers(canonical);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isReferencedElsewhere(final String url, final UUID operative) {
        if (url == null) {
            return false;
        }
        String canonical = ImageUrlPolicy.canonical(url);
        return operatives.existsByPortraitUrlIgnoreCaseAndIdNot(canonical, operative)
                || isReferencedByOthers(canonical);
    }

    /** Whether a data object other than an operative uses the image. */
    private boolean isReferencedByOthers(final String canonical) {
        return missions.existsByImageUrlIgnoreCase(canonical)
                || reports.existsByImageUrlIgnoreCase(canonical) || notes.existsByImageUrlIgnoreCase(canonical)
                || factions != null && imageId(canonical).map(factions::usesImage).orElse(false)
                || decisionPoints != null && imageId(canonical).map(decisionPoints::existsByImage).orElse(false);
    }

    private static Optional<UUID> imageId(final String canonical) {
        if (!canonical.startsWith(UPLOADED)) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(canonical.substring(UPLOADED.length())));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
