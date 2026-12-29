/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.out.CampaignObjectsPort;
import de.paladinsinn.torg.dcis.data.mapper.BriefingEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.DebriefEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.DecisionPointEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.MissionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.NoteToOperativesEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.ReportEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.BriefingRepository;
import de.paladinsinn.torg.dcis.data.repository.DebriefRepository;
import de.paladinsinn.torg.dcis.data.repository.DecisionPointRepository;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * JPA implementation of the {@link CampaignObjectsPort}: the active data objects with a Core Earth Date (ADR-062).
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaCampaignObjectsAdapter implements CampaignObjectsPort {
    @NonNull
    private final MissionRepository missions;
    @NonNull
    private final MissionEntityMapper missionsMapper;
    @NonNull
    private final BriefingRepository briefings;
    @NonNull
    private final BriefingEntityMapper briefingsMapper;
    @NonNull
    private final DebriefRepository debriefs;
    @NonNull
    private final DebriefEntityMapper debriefsMapper;
    @NonNull
    private final NoteToOperativesRepository notes;
    @NonNull
    private final NoteToOperativesEntityMapper notesMapper;
    @NonNull
    private final ReportRepository reports;
    @NonNull
    private final ReportEntityMapper reportsMapper;
    @NonNull
    private final DecisionPointRepository decisionPoints;
    @NonNull
    private final DecisionPointEntityMapper decisionPointsMapper;

    @Override
    public List<Mission> missions() {
        return missions.findAllByDeletedIsNullOrderById().stream().map(missionsMapper::toDomain).toList();
    }

    @Override
    public List<Briefing> briefings() {
        return briefings.findAllByDeletedIsNullOrderById().stream().map(briefingsMapper::toDomain).toList();
    }

    @Override
    public List<Debrief> debriefs() {
        return debriefs.findAllByDeletedIsNullOrderById().stream().map(debriefsMapper::toDomain).toList();
    }

    @Override
    public List<NoteToOperatives> notes() {
        return notes.findAllByDeletedIsNullOrderById().stream().map(notesMapper::toDomain).toList();
    }

    @Override
    public List<Report> reports() {
        return reports.findAllByDeletedIsNullOrderById().stream().map(reportsMapper::toDomain).toList();
    }

    @Override
    public List<DecisionPoint> decisionPoints() {
        return decisionPoints.findAllByDeletedIsNullOrderById().stream().map(decisionPointsMapper::toDomain).toList();
    }
}
