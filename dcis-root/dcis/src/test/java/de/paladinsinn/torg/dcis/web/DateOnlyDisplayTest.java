/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.NoteTeaser;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Days of reports and notes to operatives are shown as dates only, without time and zone, in the zone of the user
 * (ADR-044); briefings keep date, time, and zone.
 */
class DateOnlyDisplayTest {
    private static final OffsetDateTime EVENING = OffsetDateTime.of(2026, 3, 14, 23, 30, 0, 0, ZoneOffset.UTC);
    private static final UUID ID = UUID.fromString("a3f10000-0000-4000-8000-000000000001");

    private final MessageLocalizer t = TestLocalizer.create();
    private final UserTime berlin = new UserTime(request -> ZoneId.of("Europe/Berlin"), new TorgI18nProperties(),
            Clock.systemUTC()).withZone(ZoneId.of("Europe/Berlin"), Locale.UK);
    private final Frame frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(),
            true, false, "user", null, "/ctx/briefings", List.of());

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void aReportTileShowsTheDateOnlyInTheZoneOfTheUser() {
        TileViewMapper mapper = new TileViewMapper(t, berlin);

        var report = mapper.activity(frame, new Activity(ActivityType.REPORT, ID, "Invented", "delphi-council",
                EVENING, null, null, false, null, null, null));

        // 23:30 UTC is already the next day in Berlin.
        assertThat(report.date()).isEqualTo("15 Mar 2026");
    }

    @Test
    void aBriefingTileKeepsDateTimeAndZone() {
        TileViewMapper mapper = new TileViewMapper(t, berlin);

        var briefing = mapper.activity(frame, new Activity(ActivityType.BRIEFING, ID, "Invented", "delphi-council",
                EVENING, null, null, false, null, null, null));

        assertThat(briefing.date()).isEqualTo(t.date(EVENING));
    }

    @Test
    void theTeaserOfANoteShowsTheDatesOnly() {
        HomeViewMapper mapper = new HomeViewMapper(t, mock(BriefingViewMapper.class), berlin, mock(TileImageQuery.class));

        var tiles = mapper.notes(frame, List.of(new NoteTeaser(ID, "SYN Note", EVENING, EVENING.plusDays(30), null, null)));

        assertThat(tiles.get(0).validity()).isEqualTo("15 Mar 2026 – 14 Apr 2026");
    }

    @Test
    void aNoteTileShowsPublishDateAndValidityAsDatesOnly() {
        NoteViewMapper mapper = new NoteViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.history(),
                berlin);
        NoteToOperatives note = ReportsWebFixtures.note().toBuilder().publishDate(EVENING).start(EVENING)
                .period(java.time.Period.ofDays(2)).build();

        var tile = mapper.tile(frame, note);

        assertThat(tile.published()).isEqualTo("15 Mar 2026");
        assertThat(tile.validity()).startsWith("15 Mar 2026 – ").doesNotContain(":");
    }
}
