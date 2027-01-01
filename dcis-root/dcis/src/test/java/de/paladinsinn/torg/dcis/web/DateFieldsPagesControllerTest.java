/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.MissionCommand;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesCommand;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.ReportCommand;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.MissionFormInput;
import de.paladinsinn.torg.dcis.web.model.NoteFormInput;
import de.paladinsinn.torg.dcis.web.model.ReportFormInput;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ExtendedModelMap;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.HOME;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.ORGA;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.note;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.report;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The date fields of missions, notes to operatives, and reports in the time zone of the user (ADR-044): a date is
 * 00:00 of the day, the end of a filter 23:59:59; and the period picker of missions. The user of these tests lives in
 * Europe/Berlin, so 1 January 2027 at 00:00 is 2026-12-31T23:00Z.
 */
class DateFieldsPagesControllerTest {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final OffsetDateTime NEW_YEAR = OffsetDateTime.parse("2026-12-31T23:00:00Z");

    private final MessageLocalizer t = ReportsWebFixtures.localizer();
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final Authentication authentication = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ExtendedModelMap model = new ExtendedModelMap();
    private UserTime time;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        time = new UserTime(r -> BERLIN, new TorgI18nProperties(),
                Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC)).withZone(BERLIN, Locale.UK);
        when(selection.current(request)).thenReturn(HOME);
        when(views.frame(any(), any(), any())).thenReturn(ReportsWebFixtures.frame(t, true));
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    // ---- missions ----

    private final MissionCommand missionCommand = mock(MissionCommand.class);
    private final BriefingViewMapper missionMapper = mock(BriefingViewMapper.class);

    private MissionPagesController missions() {
        when(callers.from(authentication)).thenReturn(new OperativeCaller("orga", Set.of("ORGA")));
        when(missionCommand.create(any(), any(), any())).thenReturn(Mission.builder().id(UUID.randomUUID()).build());
        FormDates dates = new FormDates(time);
        return new MissionPagesController(mock(MissionQuery.class), missionCommand, mock(BriefingQuery.class),
                callers, selection, views, missionMapper, mock(TileViewMapper.class), dates, t,
                new ImageFields(mock(ImageCommand.class), t), new CalendarMonths(dates, Clock.systemUTC()));
    }

    private static MissionFormInput mission(final String start, final String months, final String weeks,
                                            final String days) {
        return new MissionFormInput("SYN Mission", null, start, null, true, null, null, null, null, List.of(HOME),
                null, null, null, null, null, null, months, weeks, days, null);
    }

    private Mission createdMission() {
        ArgumentCaptor<Mission> created = ArgumentCaptor.forClass(Mission.class);
        verify(missionCommand).create(created.capture(), any(), any());
        return created.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<String> missionErrors() {
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(missionMapper).missionForm(any(), any(), anyBoolean(), any(), any(), errors.capture());
        return errors.getValue();
    }

    @Test
    void theStartOfAMissionIsMidnightOfTheDayAndThePickerGivesThePeriod() {
        missions().create(mission("2027-01-01", "1", "2", "3"), authentication, request, response, model);

        Mission created = createdMission();
        assertThat(created.getStart()).isEqualTo(NEW_YEAR);
        assertThat(created.getPeriod()).isEqualTo(Period.of(0, 1, 17));
    }

    @Test
    void blankPickerFieldsCountAsZero() {
        missions().create(mission("2027-01-01", "", "2", null), authentication, request, response, model);

        assertThat(createdMission().getPeriod()).isEqualTo(Period.ofDays(14));
    }

    @Test
    void anInvalidStartAndAnEmptyPeriodAreRefused() {
        missions().create(mission("first of May", "0", "0", "0"), authentication, request, response, model);

        verify(missionCommand, never()).create(any(), any(), any());
        assertThat(missionErrors()).containsExactly("Start is required.",
                "Period: Enter a period of at least one day.");
    }

    @Test
    void aMalformedPickerFieldIsRefused() {
        missions().create(mission("2027-01-01", "-1", "0", "1"), authentication, request, response, model);

        assertThat(missionErrors()).containsExactly("Period: Enter the months as a whole number of 0 or more.");
    }

    @Test
    void anOlderCallerWithoutThePickerSendsTheIsoPeriod() {
        missions().create(new MissionFormInput("SYN Mission", null, "2027-01-01", "P3M", true, null, null, null,
                null, List.of(HOME), null), authentication, request, response, model);

        assertThat(createdMission().getPeriod()).isEqualTo(Period.ofMonths(3));
    }

    @Test
    void aMissionWithoutStartLeavesTheStartToTheUseCase() {
        missions().create(mission(" ", "1", null, null), authentication, request, response, model);

        assertThat(createdMission().getStart()).isNull();
    }

    // ---- notes to operatives ----

    private final NoteToOperativesCommand noteCommand = mock(NoteToOperativesCommand.class);
    private final NoteToOperativesQuery noteSearch = mock(NoteToOperativesQuery.class);

    private NotePagesController notes() {
        when(callers.from(authentication)).thenReturn(ORGA);
        when(noteCommand.create(any(), any(), any())).thenReturn(note());
        when(noteSearch.newNote(HOME)).thenReturn(note().toBuilder().id(null).version(null).build());
        var noteMapper = new NoteViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.history(), time);
        var reportMapper = new ReportViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.history(),
                noteMapper, new TileViewMapper(t), time, mock(TileImageQuery.class));
        return new NotePagesController(noteSearch, noteCommand, callers, selection, views,
                noteMapper, reportMapper, t, new ImageFields(mock(ImageCommand.class), t));
    }

    @Test
    void thePublishDateAndTheStartOfANoteAreMidnightOfTheirDays() {
        notes().create(new NoteFormInput("Rumour", List.of(HOME), "Heard", null, "2027-01-01", "2027-01-02", "P1W",
                null, null), authentication, request, response, model);

        ArgumentCaptor<NoteToOperatives> created = ArgumentCaptor.forClass(NoteToOperatives.class);
        verify(noteCommand).create(created.capture(), any(), eq(ORGA));
        assertThat(created.getValue().getPublishDate()).isEqualTo(NEW_YEAR);
        assertThat(created.getValue().getStart()).isEqualTo(NEW_YEAR.plusDays(1));
    }

    @Test
    void aMalformedDateOfANoteIsRefused() {
        notes().create(new NoteFormInput("Rumour", List.of(HOME), "Heard", null, "2027-01-01T10:30", "", "P1W",
                null, null), authentication, request, response, model);

        verify(noteCommand, never()).create(any(), any(), any());
        assertThat(response.getStatus()).isEqualTo(422);
    }

    @Test
    void theNoteFormShowsTheDaysInTheZoneOfTheUser() {
        var mapper = new NoteViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.history(), time);
        NoteToOperatives stored = note().toBuilder().publishDate(NEW_YEAR).start(NEW_YEAR.plusDays(1)).build();

        var view = mapper.form(ReportsWebFixtures.frame(t, true), stored, null, null, List.of());

        assertThat(view.publishDate()).isEqualTo("2027-01-01");
        assertThat(view.start()).isEqualTo("2027-01-02");
        assertThat(mapper.time()).isSameAs(time);
    }

    // ---- reports ----

    private final ReportQuery reportQuery = mock(ReportQuery.class);
    private final ReportCommand reportCommand = mock(ReportCommand.class);
    private final NoteToOperativesQuery noteQuery = mock(NoteToOperativesQuery.class);
    private ReportViewMapper reportMapper;

    private ReportPagesController reports() {
        when(callers.from(authentication)).thenReturn(COMMANDER);
        when(reportCommand.create(any(), any(), any())).thenReturn(report());
        when(reportQuery.search(any(), any(), any(), any())).thenReturn(
                new de.paladinsinn.torg.dcis.application.port.Page<>(List.of(), 0, 12, 0));
        var noteMapper = new NoteViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.history(), time);
        reportMapper = new ReportViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.history(),
                noteMapper, new TileViewMapper(t), time, mock(TileImageQuery.class));
        return new ReportPagesController(reportQuery, reportCommand, noteQuery, mock(OperativeQuery.class),
                new CommanderFilter(mock(UserProfileQuery.class)), mock(ActivityQuery.class), callers, selection,
                views, reportMapper, t, new ImageFields(mock(ImageCommand.class), t),
                noteMapper);
    }

    @Test
    void theDateOfAReportIsMidnightOfTheDay() {
        reports().create(HOME, new ReportFormInput("Raid", HOME, null, "2027-01-01", "GOOD", null, null),
                authentication, request, response, model);

        ArgumentCaptor<Report> created = ArgumentCaptor.forClass(Report.class);
        verify(reportCommand).create(created.capture(), any(), eq(COMMANDER));
        assertThat(created.getValue().getDate()).isEqualTo(NEW_YEAR);
    }

    @Test
    void aMissingDateOfAReportIsRefused() {
        reports().create(HOME, new ReportFormInput("Raid", HOME, null, " ", "GOOD", null, null), authentication,
                request, response, model);

        verify(reportCommand, never()).create(any(), any(), any());
    }

    @Test
    void theFilterRunsFromMidnightOfTheFirstDayToTheEndOfTheLastDay() {
        reports().list(null, "2027-01-01", "2027-01-02", false, 1, null, authentication, request, response, model);

        ArgumentCaptor<ReportFilter> filter = ArgumentCaptor.forClass(ReportFilter.class);
        verify(reportQuery).search(eq(HOME), filter.capture(), any(PageRequest.class), eq(COMMANDER));
        assertThat(filter.getValue().from()).isEqualTo(NEW_YEAR);
        assertThat(filter.getValue().to()).isEqualTo(OffsetDateTime.parse("2027-01-02T22:59:59Z"));
    }

    @Test
    void aMalformedFilterDayIsNoBound() {
        reports().list(null, "soon", "", false, 1, null, authentication, request, response, model);

        ArgumentCaptor<ReportFilter> filter = ArgumentCaptor.forClass(ReportFilter.class);
        verify(reportQuery).search(eq(HOME), filter.capture(), any(PageRequest.class), eq(COMMANDER));
        assertThat(filter.getValue().from()).isNull();
        assertThat(filter.getValue().to()).isNull();
    }

    @Test
    void theNotesOfAReportFollowTheDayInTheZoneOfTheUser() {
        ReportPagesController controller = reports();

        controller.noteOptions("2027-01-01", null, null, authentication, request, model);
        controller.noteOptions("", null, null, authentication, request, model);

        verify(noteQuery).selectableForReport(HOME, NEW_YEAR, COMMANDER);
        verify(noteQuery).selectableForReport(HOME, null, COMMANDER);
    }

    @Test
    void theReportFormStartsWithTodayAndTheFilterShowsItsDays() {
        reports();

        assertThat(reportMapper.defaults(HOME).date()).isEqualTo("2026-12-24");
        var list = reportMapper.list(ReportsWebFixtures.frame(t, true), new ReportFilter(null, NEW_YEAR,
                OffsetDateTime.parse("2027-01-02T22:59:59Z"), false), List.of(), COMMANDER,
                new de.paladinsinn.torg.dcis.application.port.Page<>(List.of(), 0, 12, 0));
        assertThat(list.from()).isEqualTo("2027-01-01");
        assertThat(list.to()).isEqualTo("2027-01-02");
        assertThat(reportMapper.time()).isSameAs(time);
        var open = reportMapper.list(ReportsWebFixtures.frame(t, true), new ReportFilter(null, null, null, false),
                List.of(), COMMANDER, new de.paladinsinn.torg.dcis.application.port.Page<>(List.of(), 0, 12, 0));
        assertThat(open.from()).isNull();
        assertThat(open.to()).isNull();
    }
}
