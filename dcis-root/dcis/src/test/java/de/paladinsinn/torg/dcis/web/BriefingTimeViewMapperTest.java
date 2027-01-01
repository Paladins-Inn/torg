/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.BriefingDetailView;
import de.paladinsinn.torg.dcis.web.model.BriefingFormInput;
import de.paladinsinn.torg.dcis.web.model.BriefingFormView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.MissionFormInput;
import de.paladinsinn.torg.dcis.web.model.MissionFormView;
import de.paladinsinn.torg.dcis.web.model.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The date and time inputs of the briefing and mission forms in the time zone of the user (ADR-044): the briefing form
 * with date, hour, minute, and zone, the zone of the commander on the detail page, and the period picker of the
 * mission form. The user of these tests lives in Europe/Berlin.
 */
class BriefingTimeViewMapperTest {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final UUID MISSION_ID = UUID.fromString("a3f10000-0000-4000-8000-0000000000a1");
    private static final UUID BRIEFING_ID = UUID.fromString("a3f10000-0000-4000-8000-0000000000b1");
    private static final UUID CMD = UUID.fromString("90000000-0000-4000-8000-000000000003");
    /** 18:32 UTC: 19:32 in Berlin, shown as 19:30 in the 5-minute raster. */
    private static final OffsetDateTime DATE = OffsetDateTime.of(2026, 3, 14, 18, 32, 0, 0, ZoneOffset.UTC);
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"));
    private static final OperativeCaller COMMANDER = new OperativeCaller("cmd", Set.of("COMMANDER"), CMD);

    private final MessageLocalizer t = TestLocalizer.create();
    private final HistoryQuery history = mock(HistoryQuery.class);
    private final CatalogReferencePort catalog = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of("delphi-council");
        }

        @Override
        public List<String> cosms() {
            return List.of("core-earth");
        }

        @Override
        public Map<String, UUID> cosmIds() {
            return Map.of();
        }
    };
    private BriefingViewMapper mapper;
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        when(history.defaultText(any(), any())).thenReturn("entry");
        UserTime time = new UserTime(request -> BERLIN, new TorgI18nProperties(),
                Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC)).withZone(BERLIN, Locale.UK);
        mapper = new BriefingViewMapper(t, new Factions(catalog, "delphi-council"), history, new FormDates(time),
                new TileViewMapper(t), mock(TileImageQuery.class));
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "user", null, "/ctx/briefings", List.of());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Briefing.BriefingBuilder briefing() {
        return Briefing.builder().id(BRIEFING_ID).version(2).mission(MISSION_ID).faction("delphi-council")
                .commander(CMD).commanderName("cmd").date(DATE).location("Invented Place");
    }

    private static Mission.MissionBuilder mission() {
        return Mission.builder().id(MISSION_ID).version(3).name("Invented Mission").faction("delphi-council")
                .start(OffsetDateTime.of(2026, 12, 31, 23, 0, 0, 0, ZoneOffset.UTC)).published(true);
    }

    private static String selected(final List<Option> options) {
        return options.stream().filter(Option::selected).map(Option::value).findFirst().orElse(null);
    }

    @Test
    void aNewBriefingStartsInTheZoneOfTheUserWithoutHourAndMinute() {
        BriefingFormView view = mapper.briefingForm(frame, null, null, List.of(), null, List.of());

        assertThat(view.date()).isNullOrEmpty();
        assertThat(view.hours()).hasSize(25).first().satisfies(option -> {
            assertThat(option.value()).isEmpty();
            assertThat(option.selected()).isTrue();
        });
        assertThat(view.hours()).extracting(Option::value).contains("00", "23");
        assertThat(view.minutes()).hasSize(13).extracting(Option::value).contains("00", "05", "55")
                .doesNotContain("01");
        assertThat(selected(view.zones())).isEqualTo("Europe/Berlin");
        assertThat(view.zones()).extracting(Option::value).contains("UTC", "America/New_York");
    }

    @Test
    void aStoredBriefingShowsItsDateInTheZoneOfTheCommanderInTheRaster() {
        BriefingFormView view = mapper.briefingForm(frame, briefing().timeZone("Asia/Tokyo").build(), null,
                List.of(), "Invented Mission", List.of());

        // 18:32 UTC is 03:32 on the next day in Tokyo; the minute select shows 30.
        assertThat(view.date()).isEqualTo("2026-03-15");
        assertThat(selected(view.hours())).isEqualTo("03");
        assertThat(selected(view.minutes())).isEqualTo("30");
        assertThat(view.hours()).extracting(Option::value).doesNotContain("");
        assertThat(selected(view.zones())).isEqualTo("Asia/Tokyo");
    }

    @Test
    void aStoredBriefingWithAnUnknownZoneShowsUtc() {
        BriefingFormView view = mapper.briefingForm(frame, briefing().timeZone("Mars/Base").build(), null,
                List.of(), "Invented Mission", List.of());

        assertThat(selected(view.hours())).isEqualTo("18");
    }

    @Test
    void aRefusedFormKeepsTheSubmittedFieldsAndABlankZoneFallsBackToTheUser() {
        BriefingFormInput input = new BriefingFormInput(MISSION_ID.toString(), "delphi-council", "2027-01-05",
                "Elsewhere", "5", "0", "entry", "20", "15", "America/New_York", null);
        BriefingFormInput blankZone = new BriefingFormInput(MISSION_ID.toString(), "delphi-council", "2027-01-05",
                "Elsewhere", "5", "0", "entry", "20", "15", " ", null);

        BriefingFormView view = mapper.briefingForm(frame, null, input, List.of(), null, List.of("error"));

        assertThat(view.date()).isEqualTo("2027-01-05");
        assertThat(selected(view.hours())).isEqualTo("20");
        assertThat(selected(view.minutes())).isEqualTo("15");
        assertThat(selected(view.zones())).isEqualTo("America/New_York");
        assertThat(selected(mapper.briefingForm(frame, null, blankZone, List.of(), null, List.of()).zones()))
                .isEqualTo("Europe/Berlin");
    }

    @Test
    void theDetailShowsTheDateInTheZoneOfTheReaderAndTheZoneOfTheCommanderIfItDiffers() {
        BriefingDetailView tokyo = mapper.briefingDetail(frame, briefing().timeZone("Asia/Tokyo").build(),
                "Invented Mission", List.of(), List.of(), Set.of(), List.of(), Optional.empty(), COMMANDER,
                List.of());
        BriefingDetailView berlin = mapper.briefingDetail(frame, briefing().timeZone("Europe/Berlin").build(),
                "Invented Mission", List.of(), List.of(), Set.of(), List.of(), Optional.empty(), COMMANDER,
                List.of());
        BriefingDetailView undated = mapper.briefingDetail(frame, briefing().date(null).timeZone("Asia/Tokyo")
                .build(), "Invented Mission", List.of(), List.of(), Set.of(), List.of(), Optional.empty(), COMMANDER,
                List.of());

        assertThat(tokyo.commanderDate()).contains("15 Mar 2026").contains("03:32").contains("(Asia/Tokyo)");
        assertThat(berlin.commanderDate()).isNull();
        assertThat(undated.commanderDate()).isNull();
    }

    @Test
    void aStoredMissionShowsItsStartAsDateOfTheUserAndItsPeriodInMonthsWeeksAndDays() {
        MissionFormView view = mapper.missionForm(frame, mission().period(Period.of(1, 2, 10)).build(), false, null,
                ORGA, List.of());

        // 23:00 UTC on 31 December is 1 January in Berlin.
        assertThat(view.start()).isEqualTo("2027-01-01");
        assertThat(view.period().months()).isEqualTo("14");
        assertThat(view.period().weeks()).isEqualTo("1");
        assertThat(view.period().days()).isEqualTo("3");
        assertThat(view.period().endsOn()).isEqualTo("The mission ends on 11 Mar 2028 at 00:00.");
    }

    @Test
    void aMissionWithoutPeriodShowsEmptyFieldsAndAnUnknownEnd() {
        MissionFormView view = mapper.missionForm(frame, mission().period(null).build(), true, null, ORGA,
                List.of());

        assertThat(view.period().months()).isEmpty();
        assertThat(view.period().weeks()).isEmpty();
        assertThat(view.period().days()).isEmpty();
        assertThat(view.period().endsOn()).isEqualTo(t.text("mission.period.ends.unknown"));
    }

    @Test
    void aRefusedFormKeepsThePickedFieldsAndShowsTheEndOfAValidPeriod() {
        MissionFormView valid = mapper.missionForm(frame, mission().build(), false, picked("2027-01-31", "1", "",
                null), ORGA, List.of());
        MissionFormView invalid = mapper.missionForm(frame, mission().build(), false, picked("2027-01-31", "x",
                "0", "0"), ORGA, List.of());

        // 31 January plus one month is the last day of February, like LocalDate#plus.
        assertThat(valid.period().months()).isEqualTo("1");
        assertThat(valid.period().weeks()).isEmpty();
        assertThat(valid.period().days()).isEmpty();
        assertThat(valid.period().endsOn()).isEqualTo("The mission ends on 28 Feb 2027 at 00:00.");
        assertThat(invalid.period().months()).isEqualTo("x");
        assertThat(invalid.period().endsOn()).isEqualTo(t.text("mission.period.ends.unknown"));
    }

    @Test
    void aRefusedPickerNamesTheErrorAtEachFieldThatCausedIt() {
        MissionFormView fields = mapper.missionForm(frame, mission().build(), false, picked("2027-01-31", "x",
                "-1", "y"), ORGA, List.of());
        MissionFormView zero = mapper.missionForm(frame, mission().build(), false, picked("2027-01-31", "0",
                "0", "0"), ORGA, List.of());

        // A11Y-16: each field carries its own error text; a sum of zero belongs to the period as a whole.
        assertThat(fields.period().monthsError()).isEqualTo("Enter the months as a whole number of 0 or more.");
        assertThat(fields.period().weeksError()).isEqualTo("Enter the weeks as a whole number of 0 or more.");
        assertThat(fields.period().daysError()).isEqualTo("Enter the days as a whole number of 0 or more.");
        assertThat(fields.period().periodError()).isNull();
        assertThat(zero.period().monthsError()).isNull();
        assertThat(zero.period().periodError()).isEqualTo("Enter a period of at least one day.");
    }

    @Test
    void aFormThatWasNotSentShowsNoPeriodErrors() {
        MissionFormView view = mapper.missionForm(frame, mission().period(null).build(), true, null, ORGA,
                List.of());
        MissionFormView iso = mapper.missionForm(frame, mission().build(), false, new MissionFormInput("Changed",
                null, "2027-02-01", "soon", false, null, null, null, null, null, null), ORGA, List.of());

        assertThat(view.period().errorFields("Period: ")).isEmpty();
        assertThat(iso.period().errorFields("Period: ")).isEmpty();
    }

    @Test
    void anOlderCallerWithAnIsoPeriodGetsThePickerFields() {
        MissionFormInput iso = new MissionFormInput("Changed", null, "2027-02-01", "P2W", false, null, null, null,
                null, null, null);
        MissionFormInput malformed = new MissionFormInput("Changed", null, "2027-02-01", "soon", false, null, null,
                null, null, null, null);

        MissionFormView view = mapper.missionForm(frame, mission().build(), false, iso, ORGA, List.of());

        assertThat(view.period().months()).isEqualTo("0");
        assertThat(view.period().weeks()).isEqualTo("2");
        assertThat(view.period().days()).isEqualTo("0");
        assertThat(view.period().endsOn()).isEqualTo("The mission ends on 15 Feb 2027 at 00:00.");
        assertThat(mapper.missionForm(frame, mission().build(), false, malformed, ORGA, List.of()).period().months())
                .isEmpty();
    }

    @Test
    void theEndIsUnknownForAMissingOrMalformedStartOrAnEmptyOrNegativePeriod() {
        assertThat(mapper.endsOn(null, Period.ofDays(1))).isEqualTo(t.text("mission.period.ends.unknown"));
        assertThat(mapper.endsOn("2027-01-01", null)).isEqualTo(t.text("mission.period.ends.unknown"));
        assertThat(mapper.endsOn("2027-01-01", Period.ZERO)).isEqualTo(t.text("mission.period.ends.unknown"));
        assertThat(mapper.endsOn("2027-01-01", Period.ofDays(-1))).isEqualTo(t.text("mission.period.ends.unknown"));
        assertThat(mapper.endsOn("first of May", Period.ofDays(1))).isEqualTo(t.text("mission.period.ends.unknown"));
        assertThat(mapper.endsOn(" 2027-01-01 ", Period.ofDays(1))).isEqualTo("The mission ends on 2 Jan 2027 at 00:00.");
    }

    private static MissionFormInput picked(final String start, final String months, final String weeks,
                                           final String days) {
        return new MissionFormInput("Changed", null, start, null, false, null, null, null, null, null, null, null, null, null,
                null, null, months, weeks, days, null);
    }

    @Test
    void aBlankHourOrMinuteOfAFormLeavesTheChoiceFirst() {
        BriefingFormInput input = new BriefingFormInput(MISSION_ID.toString(), "delphi-council", "2027-01-05",
                "Elsewhere", "5", "0", "entry", " ", "", "UTC", null);

        BriefingFormView view = mapper.briefingForm(frame, null, input, List.of(), null, List.of());

        assertThat(selected(view.hours())).isEmpty();
        assertThat(selected(view.minutes())).isEmpty();
    }

    @Test
    void theIsoPeriodOfAnOlderFormIsReadOrIgnored() {
        for (String period : new String[]{null, " ", "not a period", "P1M"}) {
            MissionFormInput input = new MissionFormInput("SYN", null, null, period, false, null, null, null, null,
                    List.of(), null, null, null, null, null, null, null, null, null, null);

            MissionFormView view = mapper.missionForm(frame, mission().build(), false, input, ORGA, List.of());

            assertThat(view.period().months()).isEqualTo("P1M".equals(period) ? "1" : "");
        }
    }
}
