/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import java.util.Map;
import java.util.UUID;
import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.BriefingTeaser;
import de.paladinsinn.torg.dcis.application.port.in.NoteTeaser;
import de.paladinsinn.torg.dcis.web.model.BriefingTileView;
import de.paladinsinn.torg.dcis.web.model.CalendarSectionView;
import de.paladinsinn.torg.dcis.web.model.CalendarView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.HomeBriefingsView;
import de.paladinsinn.torg.dcis.web.model.NoteTile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Builds the view models of the home page: the teasers of the bulletin board as tiles, and the briefings with open
 * places as list or as calendar. The tiles look like the tiles of the other lists; the links lead to the detail pages,
 * which need a login.
 */
@Component
public class HomeViewMapper {
    /** The HTML id of the briefings with open places, target of the switch, the month navigation, and the paging. */
    static final String BRIEFINGS_ID = "dcis-home-briefings";

    private final MessageLocalizer t;
    private final BriefingViewMapper briefings;
    private final TileImageQuery tileImages;
    /** The time functions in the zone of the user; the period of a note shows dates without time and zone. */
    private final UserTime time;

    /**
     * @param t         the localizer.
     * @param briefings the mapper of the briefings.
     * @param time      the time functions in the zone of the user.
     */
    @Autowired
    public HomeViewMapper(final MessageLocalizer t, final BriefingViewMapper briefings, final UserTime time,
                          final TileImageQuery tileImages) {
        this.tileImages = tileImages;
        this.t = t;
        this.briefings = briefings;
        this.time = time;
    }

    // Explicit constructor: it keeps the configured default zone torg.i18n.time-zone (tests, older callers).
    public HomeViewMapper(final MessageLocalizer t, final BriefingViewMapper briefings,
                          final TileImageQuery tileImages) {
        this(t, briefings, FormDates.configured(new TorgI18nProperties()), tileImages);
    }

    /**
     * @param frame   the layout data.
     * @param teasers the active notes to operatives.
     * @return the tiles of the notes.
     */
    public List<NoteTile> notes(final Frame frame, final List<NoteTeaser> teasers) {
        return teasers.stream()
                .map(note -> new NoteTile(frame.url(Frame.NOTES_TO_OPERATIVES) + "/" + note.id(), note.name(),
                        List.of(), null, time.date(note.start()) + " – " + time.date(note.end()), false,
                        frame.image(note.imageUrl()), Ceds.label(time, note.ced())))
                .toList();
    }

    /**
     * @param frame the layout data.
     * @param page  the briefings with open places (zero based page).
     * @return the list of the briefings with the switch to the calendar and the paging.
     */
    public HomeBriefingsView briefingList(final Frame frame, final Page<BriefingTeaser> page) {
        String url = frame.homeUrl();
        return new HomeBriefingsView(BRIEFINGS_ID, t, url, url + BriefingViewMapper.CALENDAR_VIEW,
                tiles(frame, page.content()),
                PageSizes.paging(page, number -> url + "?page=" + number));
    }

    /**
     * @param frame   the layout data.
     * @param month   the shown month.
     * @param today   today.
     * @param teasers the briefings with open places from the start of the month on; later ones are left out.
     * @return the calendar of the briefings with the switch to the list.
     */
    public CalendarSectionView briefingCalendar(final Frame frame, final YearMonth month, final LocalDate today,
                                                final List<BriefingTeaser> teasers) {
        String url = frame.homeUrl();
        CalendarView calendar = briefings.calendar(frame, month, today, teasers.stream()
                .map(teaser -> new CalendarView.Entry(teaser.date(), missionName(teaser),
                        frame.briefingUrl(teaser.id())))
                .toList(), url + BriefingViewMapper.CALENDAR_VIEW);
        return briefings.calendarSection(BRIEFINGS_ID, url, calendar);
    }

    private List<BriefingTileView> tiles(final Frame frame, final List<BriefingTeaser> teasers) {
        Map<UUID, String> images = tileImages.briefingImages(teasers.stream().map(BriefingTeaser::id).toList());
        return teasers.stream()
                .map(teaser -> tile(frame, teaser).withImage(frame.image(images.get(teaser.id()))))
                .toList();
    }

    private BriefingTileView tile(final Frame frame, final BriefingTeaser teaser) {
        return new BriefingTileView(frame.briefingUrl(teaser.id()), missionName(teaser), t.date(teaser.date()),
                teaser.location(), null, null, t.label("faction", frame.faction()), false, teaser.openPlaces(), Ceds.label(time, teaser.ced()));
    }

    private String missionName(final BriefingTeaser teaser) {
        return teaser.missionName() == null ? t.text("briefing.mission.unknown") : teaser.missionName();
    }
}
