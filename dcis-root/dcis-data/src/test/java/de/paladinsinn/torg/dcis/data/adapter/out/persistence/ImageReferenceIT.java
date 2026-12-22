/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Report;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.CLOCK;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.mission;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.note;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.report;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The queries of {@link JpaImageReferenceAdapter} against PostgreSQL (ADR-042): every kind of data object counts as a
 * user of an image url, deleted ones included, and every spelling of the case of an uploaded image is the same image.
 * All urls are synthetic.
 */
class ImageReferenceIT extends DcisPersistenceTestSupport {
    private static final String PORTRAIT = "/images/0000000a-000b-400c-800d-00000000000e";
    private static final String MISSION = "/images/0000000a-000b-400c-800d-00000000000f";
    private static final String REPORT = "/images/0000000a-000b-400c-800d-000000000010";
    private static final String NOTE = "/images/0000000a-000b-400c-800d-000000000011";

    @Autowired
    private OperativeRepository operativeRepository;
    @Autowired
    private MissionRepository missionRepository;
    @Autowired
    private ReportRepository reportRepository;
    @Autowired
    private NoteToOperativesRepository noteRepository;
    @Autowired
    private JpaOperativePersistenceAdapter operatives;
    @Autowired
    private JpaMissionPersistenceAdapter missions;
    @Autowired
    private JpaReportPersistenceAdapter reports;
    @Autowired
    private JpaNoteToOperativesPersistenceAdapter notes;

    private JpaImageReferenceAdapter adapter;

    @BeforeEach
    void createAdapter() {
        adapter = new JpaImageReferenceAdapter(operativeRepository, missionRepository, reportRepository,
                noteRepository);
    }

    @Test
    void eachKindOfDataObjectUsesItsImageInEverySpellingOfTheCase() {
        operatives.save(Operative.newFor(ALPHA, PLAYER_A, CLOCK).toBuilder().name("Syn-Img")
                .portraitUrl(PORTRAIT).build());
        Mission mission = mission("Syn Mission", BASE, true, ALPHA).toBuilder().imageUrl(MISSION).build();
        missions.save(mission, entry(HistoryOwnerType.MISSION, mission.getId(), ORGA, "Created mission"));
        NoteToOperatives note = note("Syn Note", BASE, ALPHA).toBuilder().imageUrl(NOTE).build();
        notes.save(note, entry(HistoryOwnerType.NOTE_TO_OPERATIVE, note.getId(), ORGA, "Created note"));
        Report report = report("Syn Report", ALPHA, COMMANDER, null, BASE).toBuilder().imageUrl(REPORT).build();
        reports.save(report, entry(HistoryOwnerType.REPORT, report.getId(), COMMANDER, "Created report"));

        for (String url : new String[]{PORTRAIT, MISSION, REPORT, NOTE}) {
            assertThat(adapter.isReferenced(url)).as(url).isTrue();
            assertThat(adapter.isReferenced(url.toUpperCase(java.util.Locale.ROOT).replace("/IMAGES/", "/images/")))
                    .as("the upper-case spelling of %s", url).isTrue();
        }
        assertThat(adapter.isReferenced("/images/" + UUID.randomUUID())).isFalse();
    }

    @Test
    void aRowWithAnOlderSpellingStillCountsAndDeletedObjectsCountToo() {
        Mission mission = mission("Syn Mission", BASE, true, ALPHA).toBuilder().imageUrl(MISSION).build();
        missions.save(mission, entry(HistoryOwnerType.MISSION, mission.getId(), ORGA, "Created mission"));
        // A row written before the canonical form, with an upper-case UUID.
        jdbc.update("UPDATE dcis_mission SET image_url = upper(image_url), deleted = now() WHERE id = ?",
                mission.getId());

        assertThat(adapter.isReferenced(MISSION)).isTrue();
    }
}
