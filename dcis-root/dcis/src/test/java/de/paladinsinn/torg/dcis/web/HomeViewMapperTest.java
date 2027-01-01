/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.BriefingTeaser;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.NoteTeaser;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.BriefingTileView;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.CalendarSectionView;
import de.paladinsinn.torg.dcis.web.model.CalendarView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.HomeBriefingsView;
import de.paladinsinn.torg.dcis.web.model.Link;
import de.paladinsinn.torg.dcis.web.model.NoteTile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The view models of the home page with generated teasers: the tiles of the notes and the briefings, the paging of the
 * list, and the calendar. The tests check counts and the URLs of the switch, not single entries.
 */
class HomeViewMapperTest {
    private static final OffsetDateTime START = OffsetDateTime.of(2027, 1, 5, 18, 0, 0, 0, ZoneOffset.UTC);

    private final MessageLocalizer t = TestLocalizer.create();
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
    private HomeViewMapper mapper;
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        BriefingViewMapper briefings = new BriefingViewMapper(t, new Factions(catalog, "delphi-council"),
                mock(HistoryQuery.class), new FormDates(new TorgI18nProperties()), new TileViewMapper(t), mock(TileImageQuery.class));
        mapper = new HomeViewMapper(t, briefings, mock(TileImageQuery.class));
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), false, false,
                null, null, "/ctx/", List.of());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void theNotesBecomeTilesThatLinkTheirDetailPages() {
        List<NoteTeaser> teasers = new ArrayList<>();
        IntStream.range(0, 7).forEach(index -> teasers.add(new NoteTeaser(UUID.randomUUID(), "SYN Note " + index,
                START, START.plusMonths(1), index % 2 == 0 ? "/images/n" + index : null, null)));

        List<NoteTile> tiles = mapper.notes(frame, teasers);

        assertThat(tiles).hasSize(7);
        assertThat(tiles).filteredOn(tile -> tile.url().startsWith("/ctx/notes-to-operatives/")).hasSize(7);
        assertThat(tiles).filteredOn(tile -> tile.imageSrc() != null).hasSize(4);
        assertThat(tiles).allSatisfy(tile -> {
            assertThat(tile.published()).isNull();
            assertThat(tile.factions()).isEmpty();
            assertThat(tile.deleted()).isFalse();
            assertThat(tile.validity()).contains(" – ");
        });
    }

    @Test
    void theBriefingsBecomeAPagedListWithTheSwitchToTheCalendar() {
        List<BriefingTeaser> teasers = new ArrayList<>();
        IntStream.range(0, 12).forEach(index -> teasers.add(new BriefingTeaser(UUID.randomUUID(),
                index % 3 == 0 ? null : "SYN Mission", START.plusDays(index), index % 2 == 0 ? null : "SYN table",
                1 + index % 4, null)));

        HomeBriefingsView view = mapper.briefingList(frame, new Page<>(teasers, 1, 12, 30));

        assertThat(view.id()).isEqualTo("dcis-home-briefings");
        assertThat(view.t()).isSameAs(t);
        assertThat(view.listUrl()).isEqualTo("/ctx/");
        assertThat(view.calendarUrl()).isEqualTo("/ctx/?view=calendar");
        assertThat(view.tiles()).hasSize(12);
        assertThat(view.tiles()).filteredOn(tile -> tile.name().equals(t.text("briefing.mission.unknown")))
                .hasSize(4);
        // an anonymous visitor gets no location from the use case; the tile shows none
        assertThat(view.tiles()).filteredOn(tile -> tile.location() == null).hasSize(6);
        assertThat(view.tiles()).extracting(BriefingTileView::openPlaces).doesNotContainNull();
        assertThat(view.tiles()).allSatisfy(tile -> {
            assertThat(tile.url()).startsWith("/ctx/briefings/");
            assertThat(tile.commander()).isNull();
            assertThat(tile.factionLabel()).isEqualTo(t.label("faction", "delphi-council"));
        });
        assertThat(view.paging().page()).isEqualTo(2);
        assertThat(view.paging().pages()).isEqualTo(3);
        assertThat(view.paging().nextUrl()).isEqualTo("/ctx/?page=3");
        assertThat(view.paging().previousUrl()).isEqualTo("/ctx/?page=1");
    }

    @Test
    void theCalendarShowsTheBriefingsOfTheMonthOnly() {
        List<BriefingTeaser> teasers = new ArrayList<>();
        IntStream.range(0, 40).forEach(index -> teasers.add(new BriefingTeaser(UUID.randomUUID(),
                index % 5 == 0 ? null : "SYN Mission", START.plusDays(index), null, 2, null)));

        CalendarSectionView section = mapper.briefingCalendar(frame, YearMonth.of(2027, 1), LocalDate.of(2026, 12, 21),
                teasers);

        assertThat(section.id()).isEqualTo("dcis-home-briefings");
        assertThat(section.listUrl()).isEqualTo("/ctx/");
        assertThat(section.calendarUrl()).isEqualTo("/ctx/?view=calendar");
        CalendarView calendar = section.calendar();
        assertThat(calendar.nextUrl()).isEqualTo("/ctx/?view=calendar&month=2027-02");
        List<Link> entries = calendar.weeks().stream().flatMap(week -> week.days().stream())
                .flatMap(day -> day.entries().stream()).toList();
        // 5 to 31 January: 27 of the 40 briefings lie in the month
        assertThat(entries).hasSize(27);
        assertThat(entries).filteredOn(entry -> entry.url().startsWith("/ctx/briefings/")).hasSize(27);
        assertThat(entries).filteredOn(entry -> entry.label().equals(t.text("briefing.mission.unknown")))
                .hasSize(6);
    }
}
