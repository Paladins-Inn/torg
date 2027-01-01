/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TileImageServiceTest {
    private static final UUID BRIEFING = UUID.randomUUID();
    private static final UUID MISSION = UUID.randomUUID();
    private static final UUID REPORT = UUID.randomUUID();
    private static final UUID NOTE = UUID.randomUUID();

    private final BriefingPersistencePort briefings = mock(BriefingPersistencePort.class);
    private final ReportPersistencePort reports = mock(ReportPersistencePort.class);
    private final MissionPersistencePort missions = mock(MissionPersistencePort.class);
    private final NoteToOperativesPersistencePort notes = mock(NoteToOperativesPersistencePort.class);
    private final TileImageService sut = new TileImageService(briefings, reports, missions, notes);

    private void briefingOfMission(final String image) {
        Briefing briefing = mock(Briefing.class);
        when(briefing.getId()).thenReturn(BRIEFING);
        when(briefing.getMission()).thenReturn(MISSION);
        when(briefings.findByIds(Set.of(BRIEFING))).thenReturn(List.of(briefing));
        Mission mission = mock(Mission.class);
        when(mission.getId()).thenReturn(MISSION);
        when(mission.getImageUrl()).thenReturn(image);
        // unpublished and deleted: the lookup does not ask for either
        when(mission.getDeleted()).thenReturn(OffsetDateTime.now());
        when(missions.findByIds(Set.of(MISSION))).thenReturn(List.of(mission));
    }

    private void report(final String image, final UUID note) {
        Report report = mock(Report.class);
        when(report.getId()).thenReturn(REPORT);
        when(report.getImageUrl()).thenReturn(image);
        when(report.getNote()).thenReturn(note);
        when(reports.findByIds(Set.of(REPORT))).thenReturn(List.of(report));
    }

    private void note(final String image) {
        NoteToOperatives note = mock(NoteToOperatives.class);
        when(note.getId()).thenReturn(NOTE);
        when(note.getImageUrl()).thenReturn(image);
        when(notes.findByIds(Set.of(NOTE))).thenReturn(List.of(note));
    }

    @Test
    void briefingShowsTheImageOfItsMissionEvenIfDeletedOrUnpublished() {
        briefingOfMission("/images/mission");

        assertThat(sut.briefingImages(List.of(BRIEFING))).isEqualTo(Map.of(BRIEFING, "/images/mission"));
    }

    @Test
    void briefingOfAMissionWithoutImageHasNone() {
        briefingOfMission(" ");

        assertThat(sut.briefingImages(List.of(BRIEFING))).isEmpty();
    }

    @Test
    void reportKeepsItsOwnImage() {
        report("/images/own", NOTE);
        note("/images/note");

        assertThat(sut.reportImages(List.of(REPORT))).isEqualTo(Map.of(REPORT, "/images/own"));
    }

    @Test
    void reportWithBlankImageTakesTheImageOfTheNote() {
        report(" ", NOTE);
        note("/images/note");

        assertThat(sut.reportImages(List.of(REPORT))).isEqualTo(Map.of(REPORT, "/images/note"));
    }

    @Test
    void reportWithoutNoteOrWithANoteWithoutImageHasNoImage() {
        report(null, null);
        assertThat(sut.reportImages(List.of(REPORT))).isEmpty();
        verifyNoInteractions(notes);

        report(null, NOTE);
        note(null);
        assertThat(sut.reportImages(List.of(REPORT))).isEmpty();
    }

    @Test
    void emptyIdsReadNothing() {
        assertThat(sut.briefingImages(List.of())).isEmpty();
        assertThat(sut.reportImages(List.of())).isEmpty();
        verifyNoInteractions(briefings, reports, missions, notes);
    }
}
