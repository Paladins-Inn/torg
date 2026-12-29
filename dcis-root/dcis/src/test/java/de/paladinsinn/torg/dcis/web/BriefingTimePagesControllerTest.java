/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.in.BriefingCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.BriefingFormInput;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The date and time of a briefing in the briefing form (ADR-044): date, hour, minute in the 5-minute raster, and zone
 * become a UTC timestamp plus the zone of the commander; the missions of a new briefing follow date and zone. The user
 * of these tests lives in Europe/Berlin.
 */
class BriefingTimePagesControllerTest {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final UUID ALICE = UUID.fromString("90000000-0000-4000-8000-000000000003");
    private static final String FACTION = "delphi-council";

    private final BriefingQuery briefings = mock(BriefingQuery.class);
    private final BriefingCommand command = mock(BriefingCommand.class);
    private final MissionQuery missions = mock(MissionQuery.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final BriefingViewMapper mapper = mock(BriefingViewMapper.class);
    private final Authentication authentication = mock(Authentication.class);
    private final OperativeCaller commander = new OperativeCaller("alice", Set.of("COMMANDER"), ALICE);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ConcurrentModel model = new ConcurrentModel();
    private final UUID missionId = UUID.randomUUID();
    private final UUID briefingId = UUID.randomUUID();
    private BriefingPagesController controller;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        Clock clock = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
        UserTime time = new UserTime(r -> BERLIN, new TorgI18nProperties(), clock).withZone(BERLIN, Locale.UK);
        FormDates dates = new FormDates(time);
        controller = new BriefingPagesController(briefings, command, missions, mock(DebriefQuery.class),
                mock(OperativeQuery.class), callers, selection, views, mapper, dates, new CalendarMonths(dates, clock),
                TestLocalizer.create());
        when(selection.current(request)).thenReturn(FACTION);
        when(views.frame(any(), any(), any())).thenReturn(mock(Frame.class));
        when(callers.from(authentication)).thenReturn(commander);
        when(command.create(any(), any(), any())).thenReturn(Briefing.builder().id(briefingId).build());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static BriefingFormInput input(final UUID mission, final String date, final String hour,
                                           final String minute, final String zone) {
        return new BriefingFormInput(mission == null ? null : mission.toString(), FACTION, date, "Table", "5", "0",
                null, null, hour, minute, zone, null);
    }

    @SuppressWarnings("unchecked")
    private List<String> errors() {
        ArgumentCaptor<List<String>> errors = ArgumentCaptor.forClass(List.class);
        verify(mapper).briefingForm(any(), isNull(), any(), anyList(), isNull(), errors.capture());
        return errors.getValue();
    }

    @Test
    void theDateHourMinuteAndZoneBecomeAUtcTimestampAndTheZoneOfTheCommander() {
        controller.create(input(missionId, "2027-03-28", "19", "05", "America/New_York"), authentication, request,
                response, model);

        ArgumentCaptor<Briefing> saved = ArgumentCaptor.forClass(Briefing.class);
        verify(command).create(saved.capture(), any(), eq(commander));
        // 19:05 in New York on 28 March 2027 (daylight saving time, UTC-4) is 23:05 UTC.
        assertThat(saved.getValue().getDate()).isEqualTo(OffsetDateTime.parse("2027-03-28T23:05:00Z"));
        assertThat(saved.getValue().getTimeZone()).isEqualTo("America/New_York");
    }

    @Test
    void aMinuteOutsideTheRasterAndAnUnknownZoneAreRefusedAtOnce() {
        controller.create(input(missionId, "2027-03-28", "19", "07", "Mars/Base"), authentication, request,
                response, model);

        verify(command, never()).create(any(), any(), any());
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(errors()).containsExactly(
                "Play date: Choose a minute in steps of five minutes: 00, 05, and so on up to 55.",
                "Play date: Choose a time zone from the list.");
    }

    @Test
    void aFormWithoutDateHourAndMinuteLeavesTheDateToTheUseCase() {
        controller.create(input(missionId, " ", "", null, "Europe/Berlin"), authentication, request, response,
                model);

        ArgumentCaptor<Briefing> saved = ArgumentCaptor.forClass(Briefing.class);
        verify(command).create(saved.capture(), any(), eq(commander));
        assertThat(saved.getValue().getDate()).isNull();
        assertThat(saved.getValue().getTimeZone()).isEqualTo("UTC");
    }

    @Test
    void anHourOrAMinuteWithoutDateIsRefused() {
        controller.create(input(missionId, "", "19", null, "Europe/Berlin"), authentication, request, response, model);
        controller.create(input(missionId, null, " ", "05", "Europe/Berlin"), authentication, request,
                new MockHttpServletResponse(), new ConcurrentModel());

        verify(command, never()).create(any(), any(), any());
        assertThat(response.getStatus()).isEqualTo(422);
    }

    @Test
    void aDateWithoutHourIsRefused() {
        controller.create(input(missionId, "2027-03-28", null, "00", "Europe/Berlin"), authentication, request,
                response, model);

        assertThat(errors()).containsExactly("Play date: Choose an hour.");
    }

    @Test
    void theEditOfABriefingTakesTheNewZone() {
        Briefing stored = Briefing.builder().id(briefingId).mission(missionId).faction(FACTION).commander(ALICE)
                .date(OffsetDateTime.parse("2027-01-10T18:00:00Z")).timeZone("Europe/Berlin").build();
        when(briefings.findByIdForRequest(eq(briefingId), any(), anyBoolean(), any())).thenReturn(Optional.of(stored));

        controller.edit(briefingId, new BriefingFormInput(null, FACTION, "2027-01-10", "Table", "5", "0", null, 1,
                "08", "30", "Asia/Tokyo", null), authentication, request, response, model);

        ArgumentCaptor<Briefing> saved = ArgumentCaptor.forClass(Briefing.class);
        verify(command).update(isNull(), eq(briefingId), saved.capture(), any(), eq(commander));
        assertThat(saved.getValue().getDate()).isEqualTo(OffsetDateTime.parse("2027-01-09T23:30:00Z"));
        assertThat(saved.getValue().getTimeZone()).isEqualTo("Asia/Tokyo");
    }

    @Test
    void theMissionsFollowDateHourMinuteAndZone() {
        controller.missionOptions("2027-01-10", "20", "00", "Asia/Tokyo", null, authentication, request, model);
        verify(missions).selectableForBriefing(FACTION, OffsetDateTime.parse("2027-01-10T11:00:00Z"), commander);
    }

    @Test
    void theMissionsOfADateWithoutHourMinuteAndZoneUseMidnightInTheZoneOfTheUser() {
        controller.missionOptions("2027-01-10", null, null, null, null, authentication, request, model);
        verify(missions).selectableForBriefing(FACTION, OffsetDateTime.parse("2027-01-09T23:00:00Z"), commander);
    }

    @Test
    void theMissionsOfAMissingOrMalformedDateAreThoseOfNow() {
        controller.missionOptions(" ", "20", "00", "Asia/Tokyo", null, authentication, request, model);
        controller.missionOptions("someday", "20", "00", "Asia/Tokyo", null, authentication, request, model);
        controller.missionOptions("2027-01-10", "20", "00", null, null, authentication, request, model);

        verify(missions, org.mockito.Mockito.times(2)).selectableForBriefing(FACTION, null, commander);
        // Without zone the zone of the user applies: 20:00 in Berlin is 19:00 UTC.
        verify(missions).selectableForBriefing(FACTION, OffsetDateTime.parse("2027-01-10T19:00:00Z"), commander);
    }

    @Test
    void aRefusedFormOffersTheMissionsOfTheSubmittedDate() {
        controller.create(input(null, "2027-01-10", "20", "00", "Asia/Tokyo"), authentication, request, response,
                model);

        verify(missions).selectableForBriefing(FACTION, OffsetDateTime.parse("2027-01-10T11:00:00Z"), commander);
    }
}
