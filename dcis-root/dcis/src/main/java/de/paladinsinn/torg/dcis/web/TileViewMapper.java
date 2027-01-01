/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.web.model.ActivityView;
import de.paladinsinn.torg.dcis.web.model.BriefingTileView;
import de.paladinsinn.torg.dcis.web.model.CosmBadge;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.ParticipantView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.UUID;

/**
 * Builds the tiles that several pages share: the participant tile with portrait and the briefing and activity tiles.
 * Briefings and reports of the other pages use the same mapper, so all tiles look alike.
 */
@Component
public class TileViewMapper {
    private final MessageLocalizer t;
    /** The time functions in the zone of the user; reports show their date without time and zone. */
    private final UserTime time;
    /** The names of the cosms without a translation; {@code null} for the translations only. */
    private Factions factions;

    /**
     * @param t    the localizer.
     * @param time the time functions in the zone of the user.
     */
    @Autowired
    public TileViewMapper(final MessageLocalizer t, final UserTime time) {
        this.t = t;
        this.time = time;
    }

    // Explicit constructor: it keeps the configured default zone torg.i18n.time-zone (tests, older callers).
    public TileViewMapper(final MessageLocalizer t) {
        this(t, FormDates.configured(new TorgI18nProperties()));
    }

    /**
     * @param catalog the factions and cosms with the names of the Torg Codex (ADR-043).
     */
    @Autowired(required = false)
    void setFactions(final Factions catalog) {
        this.factions = catalog;
    }

    private String cosmLabel(final String slug) {
        return factions == null ? t.label("cosm", slug) : factions.cosmLabel(t, slug);
    }

    /**
     * @param frame the layout data.
     * @param tile  the participant.
     * @return the participant tile.
     */
    public ParticipantView participant(final Frame frame, final ParticipantTile tile) {
        return new ParticipantView(
                frame.ctx() + Frame.OPERATIVES + "/" + tile.operative(),
                tile.name(),
                frame.image(tile.portraitUrl()),
                clearance(tile.clearance()),
                CosmBadge.of(tile.cosm(), cosmLabel(tile.cosm())),
                tile.occupation(),
                statusLabel(tile.status()),
                statusCss(tile.status()),
                tile.crossFaction(),
                t.label("faction", tile.faction()),
                tile.retired());
    }

    /**
     * @param frame    the layout data.
     * @param activity a briefing or a report.
     * @return the tile of the activity, without the button of an arbitration.
     */
    public ActivityView activity(final Frame frame, final Activity activity) {
        return activity(frame, activity, false);
    }

    /**
     * @param frame               the layout data.
     * @param activity            a briefing or a report.
     * @param mayStartArbitration whether the reader may start an arbitration about the subject of the activity
     *                            ({@code ArbitrationQuery#mayStart}).
     * @return the tile of the activity, with the text of the personal rating and the start form of an arbitration.
     */
    public ActivityView activity(final Frame frame, final Activity activity, final boolean mayStartArbitration) {
        boolean briefing = activity.type() == ActivityType.BRIEFING;
        String slug = briefing ? "briefing" : "report";
        String path = briefing ? Frame.BRIEFINGS : Frame.REPORTS;
        return new ActivityView(
                slug,
                t.text("activity.type." + slug),
                frame.ctx() + path + "/" + activity.id(),
                activity.name(),
                briefing ? t.date(activity.date()) : time.date(activity.date()),
                activity.location(),
                activity.status() == null ? null : statusLabel(activity.status()),
                activity.status() == null ? null : statusCss(activity.status()),
                activity.success() == null ? null : t.label("success", activity.success().toLowerCase(Locale.ROOT)),
                t.label("faction", activity.faction()),
                activity.crossFaction(),
                activity.deleted() != null,
                null,
                activity.successText(),
                mayStartArbitration && activity.subject() != null
                        ? frame.ctx() + ArbitrationPagesController.NEW + "?type=" + activity.subject().type().name()
                        + "&id=" + activity.subject().id()
                        : null, Ceds.label(time, activity.ced()));
    }

    /**
     * @param frame       the layout data.
     * @param briefing    the briefing.
     * @param missionName the name of the mission; {@code null} if the reader may not see the mission.
     * @return the tile of the briefing; the commander is only shown if the briefing carries it.
     */
    public BriefingTileView briefing(final Frame frame, final Briefing briefing, final String missionName) {
        UUID commander = briefing.getCommander();
        return new BriefingTileView(
                frame.briefingUrl(briefing.getId()),
                missionName == null ? t.text("briefing.mission.unknown") : missionName,
                t.date(briefing.getDate()),
                briefing.getLocation(),
                BriefingViewMapper.commanderLabel(t, commander, briefing.getCommanderName()),
                commander == null ? null : frame.commanderUrl(commander),
                t.label("faction", briefing.getFaction()),
                briefing.isDeleted(),
                briefing.openPlaces(), Ceds.label(time, briefing.getCed()));
    }

    /**
     * @param frame       the layout data.
     * @param briefing    the briefing.
     * @param missionName the name of the mission; {@code null} if the reader may not see the mission.
     * @param image       the address of the image of the mission; may be {@code null}.
     * @return the tile of the briefing with the image.
     */
    public BriefingTileView briefing(final Frame frame, final Briefing briefing, final String missionName,
                                     final String image) {
        return briefing(frame, briefing, missionName).withImage(frame.image(image));
    }

    /**
     * @param status the participation status.
     * @return the localised status.
     */
    public String statusLabel(final ParticipationStatus status) {
        return t.text("participation." + status.name().toLowerCase(Locale.ROOT));
    }

    /**
     * @param status the participation status.
     * @return the badge classes; the label always stays visible, so the colour is no only carrier of the meaning.
     */
    static String statusCss(final ParticipationStatus status) {
        return switch (status) {
            case TENTATIVE -> "badge text-bg-warning";
            case CONFIRMED -> "badge text-bg-success";
            case DECLINED -> "badge text-bg-danger";
        };
    }

    private String clearance(final ClearanceLevel level) {
        return level.getSymbol() + " - " + t.label("clearance", level.getFullName());
    }
}
