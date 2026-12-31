/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.InvalidNoteToOperativesException;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.mcp.dto.BriefingMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.BriefingMcpWriteDto;
import de.paladinsinn.torg.dcis.mcp.dto.DebriefMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.DebriefMcpWriteDto;
import de.paladinsinn.torg.dcis.mcp.dto.McpPage;
import de.paladinsinn.torg.dcis.mcp.dto.NoteMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.NoteMcpWriteDto;
import de.paladinsinn.torg.dcis.mcp.dto.OperativeDebriefMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.ReportMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.ReportMcpWriteDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The mapper of the MCP DTOs carries no version, writes the success levels and periods as text, and applies the
 * fields of the tools to the domain objects.
 */
class DcisMcpMapperTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-000000000061");
    private static final UUID OPERATIVE = UUID.fromString("70000000-0000-4000-8000-000000000062");
    private static final OffsetDateTime DATE = OffsetDateTime.parse("2027-03-01T19:00:00+01:00");
    private static final LocalDate CED = LocalDate.parse("1998-05-01");

    private final DcisMcpMapper mapper = new DcisMcpMapperImpl();

    @Test
    void aBriefingKeepsItsFieldsAndParticipants() {
        ParticipantTile tile = new ParticipantTile(OPERATIVE, "SYN", "delphi-council", null, null, null, null,
                ParticipationStatus.CONFIRMED, false, false);
        Briefing briefing = Briefing.builder().id(ID).version(5).faction("delphi-council").location("Here")
                .deleted(DATE).maxOperatives(6).build();

        BriefingMcpDto dto = mapper.toBriefing(briefing, List.of(tile));

        assertThat(dto.id()).isEqualTo(ID);
        assertThat(dto.maxOperatives()).isEqualTo(6);
        assertThat(dto.deleted()).isEqualTo(DATE);
        assertThat(dto.participants()).containsExactly(tile);
    }

    @Test
    void aReportWritesItsSuccessAsSlug() {
        ReportMcpDto dto = mapper.toReport(Report.builder().id(ID).name("SYN").success(OutcomeLevel.GOOD).build(),
                List.of());

        assertThat(dto.success()).isEqualTo("good");
        assertThat(dto.deleted()).isNull();
    }

    @Test
    void aDebriefKeepsItsRatings() {
        Debrief debrief = Debrief.builder().id(ID).success(OutcomeLevel.SUCCESS).operativeDebrief(OperativeDebrief
                .builder().operative(OPERATIVE).success(OutcomeLevel.FAILED).description("SYN").build()).build();

        DebriefMcpDto dto = mapper.toDebrief(debrief);

        assertThat(dto.success()).isEqualTo("success");
        assertThat(dto.team()).containsExactly(new OperativeDebriefMcpDto(OPERATIVE, "failed", "SYN"));
    }

    @Test
    void theInternalNoteIsOnlyForTheManagers() {
        NoteToOperatives note = NoteToOperatives.builder().id(ID).name("SYN").internalNote("Secret")
                .faction("delphi-council").period(Period.ofMonths(2)).build();

        NoteMcpDto full = mapper.toNote(note, true);
        NoteMcpDto lean = mapper.toNote(note, false);

        assertThat(full.internalNote()).isEqualTo("Secret");
        assertThat(full.period()).isEqualTo("P2M");
        assertThat(full.factions()).containsExactly("delphi-council");
        assertThat(lean.internalNote()).isNull();
        assertThat(lean).usingRecursiveComparison().ignoringFields("internalNote").isEqualTo(full);
    }

    @Test
    void aPageKeepsItsNumbers() {
        McpPage<String> page = mapper.toPage(new Page<>(List.of(1, 2), 1, 2, 5), String::valueOf);

        assertThat(page).isEqualTo(new McpPage<>(List.of("1", "2"), 1, 2, 5, 3));
    }

    @Test
    void theTextsOfTheLevelsAndPeriodsAcceptMissingValues() {
        assertThat(mapper.slug(null)).isNull();
        assertThat(mapper.level(null)).isNull();
        assertThat(mapper.level(" ")).isNull();
        assertThat(mapper.level("outstanding")).isEqualTo(OutcomeLevel.OUTSTANDING);
        assertThat(mapper.text(null)).isNull();
    }

    @Test
    void theFieldsOfABriefingAreInUtcAndOptional() {
        Briefing full = mapper.briefing(new BriefingMcpWriteDto("delphi-council", ID, CED, DATE, "Europe/Berlin",
                "Here", 8, 2, "SYN entry")).build();
        Briefing empty = mapper.briefing(new BriefingMcpWriteDto(" ", null, null, null, null, null, null, null,
                null)).build();

        assertThat(full.getDate()).isAtSameInstantAs(DATE);
        assertThat(full.getDate().getOffset()).isEqualTo(ZoneOffset.UTC);
        assertThat(full.getTimeZone()).isEqualTo("Europe/Berlin");
        assertThat(full.getMaxOperatives()).isEqualTo(8);
        assertThat(full.getReservedPlaces()).isEqualTo(2);
        assertThat(empty.getFaction()).isNull();
        assertThat(empty.getDate()).isNull();
        assertThat(empty.getMaxOperatives()).isEqualTo(Briefing.builder().build().getMaxOperatives());
    }

    @Test
    void theFieldsOfAReportAreApplied() {
        Report report = mapper.report(new ReportMcpWriteDto("SYN", "ignored", ID, CED, DATE, "good", "/ctx/images/x",
                null), Report.builder().id(ID).build(), "delphi-council", "/ctx");

        assertThat(report.getId()).isEqualTo(ID);
        assertThat(report.getFaction()).isEqualTo("delphi-council");
        assertThat(report.getSuccess()).isEqualTo(OutcomeLevel.GOOD);
        assertThat(report.getImageUrl()).isEqualTo("/images/x");
    }

    @Test
    void theRatingsOfADebriefAreOptional() {
        Debrief rated = mapper.debrief(new DebriefMcpWriteDto(CED, "good", "SYN", List.of(
                new OperativeDebriefMcpDto(OPERATIVE, "failed", " ")), null));
        Debrief empty = mapper.debrief(new DebriefMcpWriteDto(null, null, null, null, null));

        assertThat(rated.getTeam()).extracting(OperativeDebrief::getDescription).containsOnlyNulls();
        assertThat(rated.getSuccess()).isEqualTo(OutcomeLevel.GOOD);
        assertThat(empty.getTeam()).isEmpty();
    }

    @Test
    void theFieldsOfANoteAreAppliedAndAMissingPeriodKeepsTheStoredOne() {
        NoteToOperatives base = NoteToOperatives.builder().id(ID).period(Period.ofDays(3)).build();

        NoteToOperatives changed = mapper.note(new NoteMcpWriteDto("SYN", List.of("delphi-council"), "Text", "Secret",
                CED, DATE, DATE, " P2W ", null, null), base, "");
        NoteToOperatives kept = mapper.note(new NoteMcpWriteDto("SYN", null, null, null, null, null, null, null,
                null, null), base, "");
        NoteToOperatives blank = mapper.note(new NoteMcpWriteDto("SYN", null, null, null, null, null, null, " ",
                null, null), base, "");

        assertThat(changed.getPeriod()).isEqualTo(Period.ofWeeks(2));
        assertThat(changed.getFactions()).containsExactly("delphi-council");
        assertThat(changed.getStart()).isAtSameInstantAs(DATE);
        assertThat(kept.getPeriod()).isEqualTo(Period.ofDays(3));
        assertThat(kept.getFactions()).isEmpty();
        assertThat(blank.getPeriod()).isEqualTo(Period.ofDays(3));
        assertThatThrownBy(() -> mapper.note(new NoteMcpWriteDto("SYN", null, null, null, null, null, null, "soon",
                null, null), base, "")).isInstanceOf(InvalidNoteToOperativesException.class);
    }
}
