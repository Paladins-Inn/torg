/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.DebriefCommand;
import de.paladinsinn.torg.dcis.application.port.in.DebriefFilter;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.MissionCommand;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesCommand;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ReportCommand;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DebriefPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The application context provides the use cases of the campaign objects: missions, briefings, debriefs, reports, notes
 * to operatives, and the activities of an operative or a commander. Each query port and its command port are the same
 * service, and the persistence adapters are transactional proxies. The test uses the default context of the
 * integration tests (ADR-050) and reads through every query once, so the JPA queries run against the real schema.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisCampaignWiringIT {
    private static final String FACTION = "delphi-council";
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"));
    private static final PageRequest FIRST_PAGE = new PageRequest(0, 10);

    @Autowired
    private MissionQuery missionQuery;
    @Autowired
    private MissionCommand missionCommand;
    @Autowired
    private BriefingQuery briefingQuery;
    @Autowired
    private BriefingCommand briefingCommand;
    @Autowired
    private DebriefQuery debriefQuery;
    @Autowired
    private DebriefCommand debriefCommand;
    @Autowired
    private ReportQuery reportQuery;
    @Autowired
    private ReportCommand reportCommand;
    @Autowired
    private NoteToOperativesQuery noteQuery;
    @Autowired
    private NoteToOperativesCommand noteCommand;
    @Autowired
    private ActivityQuery activityQuery;

    @Autowired
    private MissionPersistencePort missions;
    @Autowired
    private BriefingPersistencePort briefings;
    @Autowired
    private DebriefPersistencePort debriefs;
    @Autowired
    private ReportPersistencePort reports;
    @Autowired
    private NoteToOperativesPersistencePort notes;

    @Test
    void eachQueryAndItsCommandAreOneService() {
        assertThat(missionQuery).isSameAs(missionCommand);
        assertThat(briefingQuery).isSameAs(briefingCommand);
        assertThat(debriefQuery).isSameAs(debriefCommand);
        assertThat(reportQuery).isSameAs(reportCommand);
        assertThat(noteQuery).isSameAs(noteCommand);
        assertThat(activityQuery).isNotNull();
    }

    @Test
    void thePersistenceAdaptersAreTransactionalProxies() {
        assertThat(List.of(missions, briefings, debriefs, reports, notes))
                .allMatch(AopUtils::isAopProxy);
    }

    @Test
    void theQueriesReadFromTheDatabase() {
        assertThat(missionQuery.search(FACTION, MissionFilter.all(), FIRST_PAGE, ORGA).content()).isNotNull();
        assertThat(briefingQuery.search(FACTION, BriefingFilter.all(), FIRST_PAGE, ORGA).content()).isNotNull();
        assertThat(debriefQuery.search(FACTION, DebriefFilter.all(), FIRST_PAGE, ORGA).content()).isNotNull();
        assertThat(reportQuery.search(FACTION, ReportFilter.all(), FIRST_PAGE, ORGA).content()).isNotNull();
        assertThat(noteQuery.search(FACTION, NoteToOperativesFilter.all(), FIRST_PAGE, ORGA).content()).isNotNull();
        assertThat(activityQuery.activitiesOfCommander(FACTION,
                UUID.fromString("90000000-0000-4000-8000-0000000000ff"), FIRST_PAGE, ORGA)
                .content()).isEmpty();
    }
}
