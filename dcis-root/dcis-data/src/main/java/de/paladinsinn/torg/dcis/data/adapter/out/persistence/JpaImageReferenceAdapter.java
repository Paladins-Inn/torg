/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

/**
 * JPA implementation of the {@link ImageReferencePort}: an image url is in use while an operative has it as portrait or
 * a mission, a report, or a note to operatives has it as title image (ADR-042).
 */
@RequiredArgsConstructor
public class JpaImageReferenceAdapter implements ImageReferencePort {
    @NonNull
    private final OperativeRepository operatives;
    @NonNull
    private final MissionRepository missions;
    @NonNull
    private final ReportRepository reports;
    @NonNull
    private final NoteToOperativesRepository notes;

    @Override
    @Transactional(readOnly = true)
    public boolean isReferenced(final String url) {
        return url != null && (operatives.existsByPortraitUrl(url) || missions.existsByImageUrl(url)
                || reports.existsByImageUrl(url) || notes.existsByImageUrl(url));
    }
}
