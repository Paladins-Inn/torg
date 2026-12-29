/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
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
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.sql.Date;
import java.time.LocalDate;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.CLOCK;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.briefing;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.debrief;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.mission;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.note;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.report;
import static org.assertj.core.api.Assertions.assertThat;

/** The Core Earth Date (CED) in PostgreSQL (ADR-062): stored as a day, the order of the lists, and the active objects. */
class CampaignObjectsPersistenceIT extends DcisPersistenceTestSupport {
    private static final LocalDate DAY = LocalDate.of(2018, 3, 10);

    @Autowired
    private MissionRepository missionRepository;
    @Autowired
    private MissionEntityMapper missionMapper;
    @Autowired
    private BriefingRepository briefingRepository;
    @Autowired
    private BriefingEntityMapper briefingMapper;
    @Autowired
    private DebriefRepository debriefRepository;
    @Autowired
    private DebriefEntityMapper debriefMapper;
    @Autowired
    private NoteToOperativesRepository noteRepository;
    @Autowired
    private NoteToOperativesEntityMapper noteMapper;
    @Autowired
    private ReportRepository reportRepository;
    @Autowired
    private ReportEntityMapper reportMapper;
    @Autowired
    private DecisionPointRepository pointRepository;
    @Autowired
    private DecisionPointEntityMapper pointMapper;
    @Autowired
    private JpaMissionPersistenceAdapter missions;
    @Autowired
    private JpaBriefingPersistenceAdapter briefings;
    @Autowired
    private JpaDebriefPersistenceAdapter debriefs;
    @Autowired
    private JpaReportPersistenceAdapter reports;
    @Autowired
    private JpaNoteToOperativesPersistenceAdapter notes;

    @Test
    void everyActiveObjectIsListedWithItsCed() {
        JpaCampaignObjectsAdapter objects = new JpaCampaignObjectsAdapter(missionRepository, missionMapper,
                briefingRepository, briefingMapper, debriefRepository, debriefMapper, noteRepository, noteMapper,
                reportRepository, reportMapper, pointRepository, pointMapper);
        Mission mission = missions.save(mission("SYN Active", BASE, true, ALPHA).withCedOr(DAY));
        missions.save(mission("SYN Deleted", BASE, true, ALPHA).withCedOr(DAY).delete(CLOCK));
        Briefing briefing = briefings.save(briefing(mission.getId(), ALPHA, COMMANDER, BASE).withCedOr(DAY));
        debriefs.save(debrief(briefing.getId(), BASE).withCedOr(DAY));
        notes.save(note("SYN Note", BASE, ALPHA).withCedOr(DAY));
        reports.save(report("SYN Report", ALPHA, COMMANDER, null, BASE).withCedOr(DAY));
        DecisionPoint point = DecisionPoint.builder().id(UUID.randomUUID()).created(BASE).name("SYN Point")
                .shortDescription("Made up.").earliestStart(BASE).target(BASE).faction(ALPHA).ced(DAY).build();
        try {
            pointRepository.saveAndFlush(pointMapper.toEntity(point));

            assertThat(objects.missions()).singleElement().satisfies(it -> {
                assertThat(it).isEqualTo(mission);
                assertThat(it.getCed()).isEqualTo(DAY);
            });
            assertThat(objects.briefings()).singleElement().satisfies(it -> assertThat(it.getCed()).isEqualTo(DAY));
            assertThat(objects.debriefs()).singleElement().satisfies(it -> assertThat(it.getCed()).isEqualTo(DAY));
            assertThat(objects.notes()).singleElement().satisfies(it -> assertThat(it.getCed()).isEqualTo(DAY));
            assertThat(objects.reports()).singleElement().satisfies(it -> assertThat(it.getCed()).isEqualTo(DAY));
            assertThat(objects.decisionPoints()).singleElement().satisfies(it -> assertThat(it.getCed()).isEqualTo(DAY));
        } finally {
            pointRepository.deleteById(point.getId());
        }
    }

    @Test
    void theListsStandInTheOrderOfTheCedAndThenOfTheRealDate() {
        missions.save(mission("SYN early CED", BASE.plusDays(9), true, ALPHA).withCedOr(DAY));
        missions.save(mission("SYN late CED, early start", BASE, true, ALPHA).withCedOr(DAY.plusDays(1)));
        missions.save(mission("SYN late CED, late start", BASE.plusDays(1), true, ALPHA).withCedOr(DAY.plusDays(1)));
        missions.save(mission("SYN without CED", BASE.plusDays(20), true, ALPHA));

        assertThat(missions.search(ALPHA, MissionFilter.all(), false, new PageRequest(0, 10)).content())
                .extracting(Mission::getName).containsExactly("SYN late CED, late start", "SYN late CED, early start",
                        "SYN early CED", "SYN without CED");
    }

    @Test
    void theDriverMayGiveBothTypesOfADay() {
        assertThat(JpaDecisionPointAssignmentAdapter.day(Date.valueOf(DAY))).isEqualTo(DAY);
        assertThat(JpaDecisionPointAssignmentAdapter.day(DAY)).isEqualTo(DAY);
        assertThat(JpaDecisionPointAssignmentAdapter.day(null)).isNull();
    }
}
