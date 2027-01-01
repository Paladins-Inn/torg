/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import java.util.HashMap;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.DateTimeFields;
import de.paladinsinn.torg.core.i18n.time.FormResult;
import de.paladinsinn.torg.core.i18n.time.PeriodParts;
import de.paladinsinn.torg.core.i18n.time.TimeForms;
import de.paladinsinn.torg.core.i18n.time.TimeInputPart;
import de.paladinsinn.torg.core.i18n.time.TimeZones;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.BriefingVisibility;
import de.paladinsinn.torg.dcis.application.port.in.HandlerEntry;
import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.web.model.ActivityListView;
import de.paladinsinn.torg.dcis.web.model.BriefingDetailView;
import de.paladinsinn.torg.dcis.web.model.BriefingHandlerBlocksView;
import de.paladinsinn.torg.dcis.web.model.BriefingFormInput;
import de.paladinsinn.torg.dcis.web.model.BriefingFormView;
import de.paladinsinn.torg.dcis.web.model.BriefingListView;
import de.paladinsinn.torg.dcis.web.model.BriefingTileView;
import de.paladinsinn.torg.dcis.web.model.CalendarSectionView;
import de.paladinsinn.torg.dcis.web.model.CalendarView;
import de.paladinsinn.torg.dcis.web.model.DebriefDetailView;
import de.paladinsinn.torg.dcis.web.model.DebriefFormInput;
import de.paladinsinn.torg.dcis.web.model.DebriefFormView;
import de.paladinsinn.torg.dcis.web.model.DebriefListView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Link;
import de.paladinsinn.torg.dcis.web.model.MissionBriefingsView;
import de.paladinsinn.torg.dcis.web.model.MissionDetailView;
import de.paladinsinn.torg.dcis.web.model.MissionFormInput;
import de.paladinsinn.torg.dcis.web.model.MissionFormView;
import de.paladinsinn.torg.dcis.web.model.MissionListView;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.OptionGroup;
import de.paladinsinn.torg.dcis.web.model.Paging;
import de.paladinsinn.torg.dcis.web.model.ParticipantView;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Period;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import de.paladinsinn.torg.dcis.web.model.MissionTileView;
import de.paladinsinn.torg.dcis.support.PortraitUrls;

/**
 * Builds the view models of the pages of missions, briefings, debriefs, and the activities of operatives and
 * commanders. Every visible text is translated here or in the templates; slugs and enum values are never shown raw.
 */
@Component
@RequiredArgsConstructor
public class BriefingViewMapper {
    /** Entries per list page without a choice of the reader (ADR-054). */
    public static final int PAGE_SIZE = PageSize.LIST.limit();
    private static final int DAYS_PER_WEEK = 7;
    /** The hours of the hour select of a briefing. */
    private static final int HOURS = 24;
    /** The minutes of an hour; the minute select offers them in steps of five. */
    private static final int MINUTES = 60;
    /** The HTML id of the briefings and reports in the Briefings tab of an operative. */
    static final String OPERATIVE_ACTIVITIES = "dcis-activities";
    /** The query that asks an embedded list of briefings for its calendar. */
    public static final String CALENDAR_VIEW = "?view=calendar";
    /** The HTML id of the briefings in the Briefings tab of a mission. */
    static final String MISSION_BRIEFINGS = "dcis-mission-briefings";

    private static final String CHOOSE = "";

    private final MessageLocalizer t;
    private final Factions factions;
    private final HistoryQuery history;
    private final FormDates dates;
    private final TileViewMapper tiles;
    private final TileImageQuery tileImages;

    // ---- shared ----

    /** The current CED of the campaign, the preset of a new object (ADR-062); none without the campaign. */
    private Supplier<LocalDate> campaignCed = () -> null;

    /**
     * @param campaigns the campaign.
     */
    @Autowired(required = false)
    void setCampaigns(final CampaignQuery campaigns) {
        this.campaignCed = campaigns::currentCed;
    }

    /**
     * @param page  the found page (zero based).
     * @param urlOf the URL of a page, starting at 1.
     * @return the paging.
     */
    public Paging paging(final Page<?> page, final IntFunction<String> urlOf) {
        return PageSizes.paging(page, urlOf);
    }

    /**
     * @param path    the path including the context path.
     * @param deleted whether deleted entries are listed.
     * @param extra   further query parameters, a {@code null} value is skipped.
     * @param page    the page, starting at 1.
     * @return the URL of the page of a list.
     */
    public static String pageUrl(final String path, final boolean deleted, final Map<String, String> extra,
                                 final int page) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(path);
        extra.forEach((key, value) -> {
            if (value != null) {
                builder.queryParam(key, "{" + key + "}");
            }
        });
        if (deleted) {
            builder.queryParam("includeDeleted", true);
        }
        builder.queryParam("page", page);
        Map<String, String> values = new LinkedHashMap<>(extra);
        values.values().removeIf(java.util.Objects::isNull);
        return builder.encode().buildAndExpand(values).toUriString();
    }

    private String factionNames(final Set<String> slugs) {
        UnaryOperator<String> label = factions.labels(t);
        return slugs.stream().sorted().map(label).collect(Collectors.joining(", "));
    }

    private List<Option> factionOptions(final Set<String> selected) {
        UnaryOperator<String> label = factions.labels(t);
        return factions.choices(selected).stream()
                .map(slug -> new Option(slug, label.apply(slug), selected.contains(slug)))
                .toList();
    }

    private List<Option> successOptions(final String selected) {
        List<Option> result = new ArrayList<>();
        result.add(new Option(CHOOSE, t.text("form.choose"), selected == null || selected.isEmpty()));
        for (OutcomeLevel success : OutcomeLevel.values()) {
            String slug = success.name().toLowerCase(Locale.ROOT);
            result.add(new Option(slug, t.label("success", slug), slug.equals(selected)));
        }
        return result;
    }

    private String successLabel(final OutcomeLevel success) {
        return success == null ? null : t.label("success", success.name().toLowerCase(Locale.ROOT));
    }

    private String defaultHistory(final HistoryOwnerType type, final boolean create) {
        return history.defaultText(type, create ? HistoryAction.CREATED : HistoryAction.MODIFIED);
    }

    // ---- missions ----

    /**
     * @param frame   the layout data.
     * @param mission the mission.
     * @return the tile of the mission, with the title image if the mission has one.
     */
    public MissionTileView missionTile(final Frame frame, final Mission mission) {
        return new MissionTileView(frame.missionUrl(mission.getId()), mission.getName(),
                frame.image(mission.getImageUrl()), dates.time().date(mission.getStart()),
                mission.isPublished(), factionNames(mission.getFactions()), mission.isDeleted(), Ceds.label(dates.time(), mission.getCed()));
    }

    /**
     * @param frame  the layout data.
     * @param text   the text searched in the name.
     * @param deleted whether deleted missions are listed.
     * @param page   the found missions (zero based page).
     * @param caller the reader.
     * @return the list page.
     */
    public MissionListView missionList(final Frame frame, final String text, final boolean deleted,
                                       final Page<Mission> page, final OperativeCaller caller) {
        List<MissionTileView> rows = page.content().stream().map(mission -> missionTile(frame, mission)).toList();
        Map<String, String> extra = new LinkedHashMap<>();
        extra.put("q", text);
        return new MissionListView(frame, text, deleted, DeletedEntries.mayInclude(caller),
                MissionVisibility.canCreate(caller), rows,
                paging(page, number -> pageUrl(frame.url(Frame.MISSIONS), deleted, extra, number)));
    }

    /**
     * @param frame       the layout data.
     * @param mission     the mission.
     * @param caller      the reader.
     * @param briefings   the briefings of the mission.
     * @param operatives  the confirmed operatives of the mission.
     * @param commanders  the commanders of the mission.
     * @param errors      the localised errors of the last action.
     * @return the detail page.
     */
    public MissionDetailView missionDetail(final Frame frame, final Mission mission, final OperativeCaller caller,
                                           final List<BriefingTileView> briefings,
                                           final List<ParticipantView> operatives, final List<Link> commanders,
                                           final List<String> errors) {
        boolean assign = MissionVisibility.canAssignFactions(caller) && !mission.isDeleted();
        UnaryOperator<String> label = factions.labels(t);
        List<Option> assignable = assign
                ? factions.choices(List.of()).stream().filter(slug -> !mission.isAssignedTo(slug))
                .map(slug -> new Option(slug, label.apply(slug), false)).toList()
                : List.of();
        String drive = mission.getDriveThruUrl();
        return new MissionDetailView(frame, mission.getId().toString(), mission.getName(), mission.getDescription(),
                dates.time().date(mission.getStart()), dates.time().date(mission.getEnd()),
                mission.getPeriod() == null ? null : mission.getPeriod().toString(), mission.isPublished(),
                drive != null && drive.startsWith("https://") ? drive : null, mission.getSuccessCriteria(),
                mission.getGoodSuccessCriteria(), mission.getOutstandingSuccessCriteria(),
                factionNames(mission.getFactions()), mission.isDeleted(),
                MissionVisibility.canManage(caller), MissionVisibility.canDelete(caller) && !mission.isDeleted(), assign,
                BriefingVisibility.canCreate(caller) && !mission.isDeleted() && !mission.getFactions().isEmpty(),
                !caller.isAnonymous(), missionBriefings(frame, mission.getId(), briefings), operatives, commanders,
                assignable, errors, frame.image(mission.getImageUrl()), Ceds.label(dates.time(), mission.getCed()));
    }

    /**
     * @param frame   the layout data.
     * @param mission the id of the mission.
     * @param tiles   the briefings of the mission, the latest first.
     * @return the list of the briefings in the Briefings tab of the mission, with the switch to the calendar.
     */
    public MissionBriefingsView missionBriefings(final Frame frame, final UUID mission,
                                                 final List<BriefingTileView> tiles) {
        String url = missionBriefingsUrl(frame, mission);
        return new MissionBriefingsView(MISSION_BRIEFINGS, t, url, url + CALENDAR_VIEW, tiles);
    }

    /**
     * @param frame    the layout data.
     * @param mission  the id of the mission.
     * @param calendar the calendar of the briefings of the mission in one month.
     * @return the calendar in the Briefings tab of the mission, with the switch to the list.
     */
    public CalendarSectionView missionCalendar(final Frame frame, final UUID mission, final CalendarView calendar) {
        String url = missionBriefingsUrl(frame, mission);
        return new CalendarSectionView(MISSION_BRIEFINGS, url, url + CALENDAR_VIEW, calendar);
    }

    /**
     * @param frame   the layout data.
     * @param mission the id of the mission.
     * @return the URL of the briefings of the mission in its Briefings tab.
     */
    public static String missionBriefingsUrl(final Frame frame, final UUID mission) {
        return frame.missionUrl(mission) + "/briefings";
    }

    /**
     * @param frame   the layout data.
     * @param mission the mission to edit, or the draft of a new mission.
     * @param create  whether a mission is created.
     * @param input   the submitted values to show again; {@code null} to show the stored ones.
     * @param caller  the user.
     * @param errors  the localised errors.
     * @return the create or edit form.
     */
    public MissionFormView missionForm(final Frame frame, final Mission mission, final boolean create,
                                       final MissionFormInput input, final OperativeCaller caller,
                                       final List<String> errors) {
        MissionFormInput values = input != null ? input : stored(mission);
        Set<String> chosen = values.factions() == null ? Set.of() : Set.copyOf(values.factions());
        String base = create ? frame.url(Frame.MISSIONS) : frame.missionUrl(mission.getId());
        return new MissionFormView(frame, create, create ? frame.url(Frame.MISSIONS + "/new") : base + "/edit",
                base, create ? null : mission.getId().toString(), Boolean.TRUE.equals(values.shownPublished()),
                values.shownFactions() == null ? List.of() : values.shownFactions(), values.name(),
                values.description(), values.start(), periodPicker(values, input != null),
                Boolean.TRUE.equals(values.published()),
                values.driveThruUrl(),
                values.successCriteria(), values.goodSuccessCriteria(), values.outstandingSuccessCriteria(),
                MissionVisibility.canAssignFactions(caller), factionOptions(chosen),
                input != null ? input.historyEntry() : defaultHistory(HistoryOwnerType.MISSION, create),
                create ? null : base + "/history", errors,
                input != null ? input.imageUrl() : mission.getImageUrl(),
                create ? null : PortraitUrls.resolve(mission.getImageUrl(), frame.ctx()), values.ced());
    }

    private MissionFormInput stored(final Mission mission) {
        Period period = mission.getPeriod();
        PeriodParts parts = period == null ? null : PeriodParts.of(period);
        return new MissionFormInput(mission.getName(), mission.getDescription(),
                dates.time().dateField(mission.getStart()), period == null ? null : period.toString(),
                mission.isPublished(), mission.getDriveThruUrl(), mission.getSuccessCriteria(),
                mission.getGoodSuccessCriteria(), mission.getOutstandingSuccessCriteria(),
                List.copyOf(mission.getFactions()), null, mission.isPublished(),
                List.copyOf(mission.getFactions()), null, null, null,
                parts == null ? "" : String.valueOf(parts.months()), parts == null ? "" : String.valueOf(parts.weeks()),
                parts == null ? "" : String.valueOf(parts.days()), Ceds.field(mission.getCed()));
    }

    /**
     * The period picker of the mission form (ADR-044): the months, weeks, and days of the input, or of the ISO text of
     * an older caller, and the end of the mission for the start and the period.
     */
    private MissionFormView.PeriodPicker periodPicker(final MissionFormInput values, final boolean submitted) {
        if (values.picksPeriod()) {
            FormResult<Period> parsed = dates.time().parsePeriod(values.periodMonths(), values.periodWeeks(),
                    values.periodDays());
            Period period = parsed.value().orElse(null);
            // The error text of each field of a submitted picker (A11Y-16); the texts name their field.
            Map<TimeInputPart, String> failures = new EnumMap<>(TimeInputPart.class);
            if (submitted) {
                parsed.errors().forEach(error -> failures.put(error.part(), dates.time().message(error)));
            }
            return new MissionFormView.PeriodPicker(emptyIfNull(values.periodMonths()),
                    emptyIfNull(values.periodWeeks()), emptyIfNull(values.periodDays()),
                    endsOn(values.start(), period), failures.get(TimeInputPart.MONTHS),
                    failures.get(TimeInputPart.WEEKS), failures.get(TimeInputPart.DAYS),
                    failures.get(TimeInputPart.PERIOD));
        }
        Period period = isoPeriod(values.period());
        PeriodParts parts = period == null ? null : PeriodParts.of(period);
        return new MissionFormView.PeriodPicker(parts == null ? "" : String.valueOf(parts.months()),
                parts == null ? "" : String.valueOf(parts.weeks()), parts == null ? "" : String.valueOf(parts.days()),
                endsOn(values.start(), period), null, null, null, null);
    }

    /**
     * @param start  the value of the start field.
     * @param period the period; {@code null} if unknown.
     * @return the text of the end of the mission: the start plus the period, at 00:00 of that day (the end is
     *         exclusive); the text of an unknown end if start or period is missing or malformed.
     */
    String endsOn(final String start, final Period period) {
        if (start == null || period == null || period.isZero() || period.isNegative()) {
            return t.text("mission.period.ends.unknown");
        }
        try {
            LocalDate end = LocalDate.parse(start.strip()).plus(period);
            return t.text("mission.period.ends",
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(t.locale()).format(end));
        } catch (DateTimeException malformed) {
            return t.text("mission.period.ends.unknown");
        }
    }

    private static Period isoPeriod(final String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Period.parse(text.strip());
        } catch (DateTimeParseException malformed) {
            return null;
        }
    }

    private static String emptyIfNull(final String value) {
        return value == null ? "" : value;
    }

    // ---- briefings ----

    /**
     * @param frame   the layout data.
     * @param mine    whether only the briefings of the reader as commander are listed.
     * @param deleted whether deleted briefings are listed.
     * @param caller  the reader.
     * @param page    the found briefings (zero based page).
     * @param missionNames the names of the missions by id; missing ones are shown as not visible.
     * @return the list page.
     */
    public BriefingListView briefingList(final Frame frame, final boolean mine, final boolean deleted,
                                         final OperativeCaller caller, final Page<Briefing> page,
                                         final Map<UUID, String> missionNames) {
        Map<String, String> extra = new LinkedHashMap<>();
        extra.put("mine", mine ? "true" : null);
        return new BriefingListView(frame, mine, deleted, !caller.isAnonymous(), MissionVisibility.canManage(caller),
                BriefingVisibility.canCreate(caller),
                briefingTiles(frame, page.content(), missionNames),
                page.content().stream()
                        .filter(briefing -> briefing.isDeleted() && BriefingVisibility.canEdit(briefing, caller))
                        .map(briefing -> frame.briefingUrl(briefing.getId()))
                        .collect(Collectors.toUnmodifiableSet()),
                paging(page, number -> pageUrl(frame.url(Frame.BRIEFINGS), deleted, extra, number)));
    }

    /**
     * @param frame        the layout data.
     * @param briefings    the briefings.
     * @param missionNames the names of the missions by id.
     * @return the tiles, in the order of the briefings.
     */
    public List<BriefingTileView> briefingTiles(final Frame frame, final List<Briefing> briefings,
                                                final Map<UUID, String> missionNames) {
        Map<UUID, String> images = tileImages.briefingImages(briefings.stream().map(Briefing::getId).toList());
        return briefings.stream()
                .map(briefing -> tiles.briefing(frame, briefing, missionNames.get(briefing.getMission()))
                        .withImage(frame.image(images.get(briefing.getId()))))
                .toList();
    }

    /**
     * @param frame       the layout data.
     * @param briefing    the briefing.
     * @param missionName the name of the mission; {@code null} if the reader may not see it.
     * @param team        the participants.
     * @param mine        the operatives of the reader that may register, the choices of the registration form.
     * @param owned       the ids of all operatives of the reader: the owner side of a registration (consents,
     *                    removal).
     * @param addable     the operatives the reader may add to the briefing; empty for readers who may not.
     * @param debrief     the debrief the reader may see.
     * @param caller      the reader.
     * @param errors      the localised errors of the last action.
     * @return the detail page.
     */
    @SuppressWarnings("java:S107") // the data of one page; a parameter object would only hide it
    public BriefingDetailView briefingDetail(final Frame frame, final Briefing briefing, final String missionName,
                                             final List<ParticipantTile> team, final List<Operative> mine,
                                             final Set<UUID> owned, final List<Operative> addable,
                                             final Optional<Debrief> debrief, final OperativeCaller caller,
                                             final List<String> errors) {
        boolean editor = BriefingVisibility.canEdit(briefing, caller);
        boolean active = !briefing.isDeleted();
        List<BriefingDetailView.TeamMember> members = team.stream()
                .sorted(Comparator.comparing(ParticipantTile::name))
                .map(tile -> {
                    boolean declined = tile.status() == ParticipationStatus.DECLINED;
                    boolean own = owned.contains(tile.operative());
                    // A tile without stored registration counts as registered by the owner, like a row without
                    // consent data.
                    OperativeParticipant registration = briefing.participant(tile.operative())
                            .orElseGet(() -> OperativeParticipant.tentative(tile.operative()));
                    // The debrief holds only the personal ratings that the reader may see (canReadRating).
                    Optional<OperativeDebrief> rating = debrief.flatMap(found -> found.of(tile.operative()));
                    return new BriefingDetailView.TeamMember(tiles.participant(frame, tile),
                            tile.operative().toString(),
                            active && tile.status() != ParticipationStatus.CONFIRMED
                                    && BriefingVisibility.canConfirm(briefing, registration, own, caller),
                            tile.crossFaction(),
                            active && !declined && BriefingVisibility.canDecline(briefing, registration, own, caller),
                            // Only the commander, JUDGE, or ADMIN remove a declined registration; an orga does not.
                            active && (editor || own)
                                    && !(declined && !BriefingVisibility.canLiftDecline(briefing, caller)),
                            rating.map(entry -> successLabel(entry.getSuccess())).orElse(null),
                            rating.map(OperativeDebrief::getDescription).orElse(null), declined);
                }).toList();
        Set<UUID> registered = team.stream().map(ParticipantTile::operative).collect(Collectors.toSet());
        List<Option> options = !active ? List.<Option>of() : mine.stream()
                .filter(operative -> !operative.isRetired() && !registered.contains(operative.getId()))
                .map(operative -> new Option(operative.getId().toString(), operative.getName(), false))
                .toList();
        UUID commander = briefing.getCommander();
        return new BriefingDetailView(frame, briefing.getId().toString(),
                missionName == null ? t.text("briefing.mission.unknown") : missionName,
                missionName == null ? null : frame.missionUrl(briefing.getMission()),
                factionLabel(briefing.getFaction()), t.date(briefing.getDate()), commanderDate(briefing),
                briefing.getLocation(),
                briefing.getMaxOperatives(), briefing.getReservedPlaces(), briefing.openPlaces(), briefing.isFull(),
                commanderLabel(t, commander, briefing.getCommanderName()),
                commander == null ? null : frame.commanderUrl(commander),
                briefing.isDeleted(), editor, members, options,
                !active ? List.<Option>of() : addable.stream()
                        .filter(operative -> ofOwnFaction(briefing, operative))
                        .map(operative -> new Option(operative.getId().toString(), operative.getName(), false))
                        .toList(),
                !active ? List.<OptionGroup>of() : otherFactionGroups(briefing, addable),
                debrief.map(found -> new BriefingDetailView.DebriefSummary(frame.debriefUrl(found.getId()),
                        successLabel(found.getSuccess()), found.isDeleted())).orElse(null),
                active && editor && debrief.isEmpty(), errors, Ceds.label(dates.time(), briefing.getCed()),
                BriefingVisibility.canBlockHandlers(briefing, caller));
    }

    /**
     * The page of the handlers blocked from a briefing (ADR-056).
     *
     * @param frame     the layout data.
     * @param briefing  the id of the briefing.
     * @param blocked   the blocked handlers.
     * @param blockable the handlers that the reader may block.
     * @param errors    the localised errors of the last action.
     * @return the page.
     */
    public BriefingHandlerBlocksView handlerBlocks(final Frame frame, final UUID briefing,
                                                   final List<HandlerEntry> blocked,
                                                   final List<HandlerEntry> blockable, final List<String> errors) {
        return new BriefingHandlerBlocksView(frame, frame.briefingUrl(briefing),
                blocked.stream().map(this::handlerRow).toList(), blockable.stream().map(this::handlerRow).toList(),
                errors);
    }

    /** The label of a handler: the name, or the id of a profile that the reader may not see, and the operatives. */
    private BriefingHandlerBlocksView.HandlerRow handlerRow(final HandlerEntry entry) {
        String name = entry.name() != null ? entry.name() : t.text("briefing.blocked-handlers.hidden", entry.id());
        return new BriefingHandlerBlocksView.HandlerRow(entry.id().toString(), name,
                String.join(", ", entry.operatives()));
    }

    /** {@code true} if the operative belongs to the faction of the briefing. */
    private static boolean ofOwnFaction(final Briefing briefing, final Operative operative) {
        return briefing.getFaction().equals(operative.getFaction());
    }

    /**
     * The operatives of other factions than the briefing, one group per faction in the order of the list, each group
     * labelled with the translated faction.
     */
    private List<OptionGroup> otherFactionGroups(final Briefing briefing, final List<Operative> addable) {
        Map<String, List<Option>> byFaction = new LinkedHashMap<>();
        addable.stream()
                .filter(operative -> !ofOwnFaction(briefing, operative))
                .forEach(operative -> byFaction.computeIfAbsent(operative.getFaction(), faction -> new ArrayList<>())
                        .add(new Option(operative.getId().toString(), operative.getName(), false)));
        return byFaction.entrySet().stream()
                .map(entry -> new OptionGroup(factionLabel(entry.getKey()), List.copyOf(entry.getValue())))
                .toList();
    }

    /**
     * @param frame    the layout data.
     * @param briefing the briefing to edit; {@code null} when creating.
     * @param input    the submitted values to show again; {@code null} to show the stored ones.
     * @param missions the missions to choose from when creating, the chosen one marked.
     * @param missionName the name of the mission when editing.
     * @param errors   the localised errors.
     * @return the create or edit form.
     */
    public BriefingFormView briefingForm(final Frame frame, final Briefing briefing, final BriefingFormInput input,
                                         final List<Option> missions, final String missionName,
                                         final List<String> errors) {
        boolean create = briefing == null;
        BriefingFormInput values = input != null ? input : stored(briefing, frame.faction());
        String base = create ? frame.url(Frame.BRIEFINGS) : frame.briefingUrl(briefing.getId());
        String zone = values.timeZone() == null || values.timeZone().isBlank() ? dates.time().zoneId()
                : values.timeZone();
        return new BriefingFormView(frame, create, create ? base + "/new" : base + "/edit", base,
                create ? null : briefing.getId().toString(), missions,
                missionName == null ? t.text("briefing.mission.unknown") : missionName,
                factionOptions(values.faction() == null ? Set.of() : Set.of(values.faction())),
                values.date(), values.location(), values.maxOperatives(), values.reservedPlaces(),
                input != null ? input.historyEntry() : defaultHistory(HistoryOwnerType.BRIEFING, create),
                create ? null : base + "/history", errors,
                numberOptions(values.hour(), HOURS, 1), numberOptions(values.minute(), MINUTES, TimeForms.MINUTE_STEP),
                zoneOptions(zone), values.ced());
    }

    /**
     * The values of the date fields: a new briefing starts in the zone of the user, a stored one shows its date in the
     * zone in which the commander entered it (ADR-044).
     */
    private BriefingFormInput stored(final Briefing briefing, final String defaultFaction) {
        if (briefing == null) {
            return new BriefingFormInput(null, defaultFaction, null, null,
                    String.valueOf(Briefing.DEFAULT_MAX_OPERATIVES), "0", null, null, null,
                    dates.time().zoneId(), Ceds.field(campaignCed.get()));
        }
        DateTimeFields fields = dates.time().fields(briefing.getDate(), zoneOf(briefing));
        return new BriefingFormInput(briefing.getMission().toString(), briefing.getFaction(), fields.date(),
                briefing.getLocation(), String.valueOf(briefing.getMaxOperatives()),
                String.valueOf(briefing.getReservedPlaces()), null, fields.hour(),
                fields.minute(), fields.zone(), Ceds.field(briefing.getCed()));
    }

    /**
     * The options of the hour or minute select: an empty choice while there is no value, and {@code 00} up to the
     * limit in the given steps, the value selected.
     */
    private List<Option> numberOptions(final String value, final int count, final int step) {
        List<Option> options = new ArrayList<>();
        if (value == null || value.isBlank()) {
            options.add(new Option("", t.text("form.choose"), true));
        }
        for (int number = 0; number < count; number += step) {
            String text = "%02d".formatted(number);
            options.add(new Option(text, text, text.equals(value)));
        }
        return List.copyOf(options);
    }

    /** The options of the time zone select, labelled in the language of the user, the given zone selected. */
    private List<Option> zoneOptions(final String selected) {
        return dates.time().zoneOptions().stream()
                .map(option -> new Option(option.id(), option.label(), option.id().equals(selected)))
                .toList();
    }

    /** The zone in which the commander entered the date; UTC if the stored id is unknown. */
    private static ZoneId zoneOf(final Briefing briefing) {
        return TimeZones.parse(briefing.getTimeZone()).orElse(ZoneOffset.UTC);
    }

    /**
     * @return the date and time in the zone of the commander with the id of the zone, for example
     *         {@code 15 Dec 2026, 19:00 CET (Europe/Berlin)}; {@code null} if the reader uses the same zone.
     */
    private String commanderDate(final Briefing briefing) {
        ZoneId zone = zoneOf(briefing);
        if (briefing.getDate() == null || zone.equals(dates.time().zone())) {
            return null;
        }
        return t.text("briefing.date.commander", dates.time().dateTime(briefing.getDate(), zone), zone.getId());
    }

    /**
     * @param frame        the layout data.
     * @param month        the shown month.
     * @param today        today.
     * @param briefings    the briefings of the month.
     * @param missionNames the names of the missions by id.
     * @return the calendar of the briefing pages, Monday first.
     */
    public CalendarView calendar(final Frame frame, final YearMonth month, final LocalDate today,
                                 final List<Briefing> briefings, final Map<UUID, String> missionNames) {
        return calendar(frame, month, today, briefings, missionNames, frame.url(Frame.BRIEFINGS + "/calendar"));
    }

    /**
     * @param frame        the layout data.
     * @param month        the shown month.
     * @param today        today.
     * @param briefings    the briefings of the month.
     * @param missionNames the names of the missions by id.
     * @param url          the URL of the calendar without the month; it may carry a query.
     * @return the calendar of the briefings, Monday first.
     */
    public CalendarView calendar(final Frame frame, final YearMonth month, final LocalDate today,
                                 final List<Briefing> briefings, final Map<UUID, String> missionNames,
                                 final String url) {
        return calendar(frame, month, today, briefings.stream()
                .map(briefing -> new CalendarView.Entry(briefing.getDate(), entryLabel(
                        missionNames.get(briefing.getMission()), briefing.isDeleted()),
                        frame.briefingUrl(briefing.getId())))
                .toList(), url);
    }

    /**
     * @param frame      the layout data.
     * @param month      the shown month.
     * @param today      today.
     * @param activities the briefings of the month, as activities of an operative or a commander.
     * @param url        the URL of the calendar without the month; it may carry a query.
     * @return the calendar of the briefings, Monday first.
     */
    public CalendarView activityCalendar(final Frame frame, final YearMonth month, final LocalDate today,
                                         final List<Activity> activities, final String url) {
        return calendar(frame, month, today, activities.stream()
                .map(activity -> new CalendarView.Entry(activity.date(),
                        entryLabel(activity.name(), activity.deleted() != null), frame.briefingUrl(activity.id())))
                .toList(), url);
    }

    /**
     * The calendar of a month with any entries, for example briefings: the whole weeks of the month, Monday first.
     * Every entry is shown on its day in the time zone of the UI; entries of other months are left out.
     *
     * @param frame   the layout data.
     * @param month   the shown month.
     * @param today   today.
     * @param entries the entries; their order does not matter.
     * @param url     the URL of the calendar without the month; it may carry a query. The links to the previous,
     *                the next, and the current month add the parameter {@code month}.
     * @return the calendar of the month.
     */
    public CalendarView calendar(final Frame frame, final YearMonth month, final LocalDate today,
                                 final List<CalendarView.Entry> entries, final String url) {
        ZoneId zone = dates.zone();
        Map<LocalDate, List<Link>> byDay = new LinkedHashMap<>();
        entries.stream().sorted(Comparator.comparing(CalendarView.Entry::date)).forEach(entry ->
                byDay.computeIfAbsent(entry.date().atZoneSameInstant(zone).toLocalDate(), day -> new ArrayList<>())
                        .add(new Link(entry.url(), entry.label())));
        LocalDate first = month.atDay(1);
        LocalDate day = first.minusDays(first.getDayOfWeek().getValue() - 1L);
        List<CalendarView.Week> weeks = new ArrayList<>();
        while (!day.isAfter(month.atEndOfMonth())) {
            List<CalendarView.Day> days = new ArrayList<>();
            for (int i = 0; i < DAYS_PER_WEEK; i++) {
                boolean other = !YearMonth.from(day).equals(month);
                days.add(new CalendarView.Day(day.getDayOfMonth(), other, day.equals(today),
                        other ? List.of() : byDay.getOrDefault(day, List.of())));
                day = day.plusDays(1);
            }
            weeks.add(new CalendarView.Week(days));
        }
        List<String> weekdays = new ArrayList<>();
        for (DayOfWeek weekday : DayOfWeek.values()) {
            weekdays.add(weekday.getDisplayName(TextStyle.SHORT, t.locale()));
        }
        return new CalendarView(frame,
                month.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, t.locale()) + " " + month.getYear(),
                monthUrl(url, month.minusMonths(1)), monthUrl(url, month.plusMonths(1)),
                monthUrl(url, YearMonth.from(today)), weekdays, weeks);
    }

    /** The label of a briefing in a calendar: the name of its mission, marked if the briefing is deleted. */
    private String entryLabel(final String missionName, final boolean deleted) {
        return (missionName == null ? t.text("briefing.mission.unknown") : missionName)
                + (deleted ? " (" + t.text("activity.deleted") + ")" : "");
    }

    private static String monthUrl(final String url, final YearMonth month) {
        return UriComponentsBuilder.fromUriString(url).replaceQueryParam("month", month).build().toUriString();
    }

    // ---- debriefs ----

    /**
     * @param frame        the layout data.
     * @param deleted      whether deleted debriefs are listed.
     * @param caller       the reader.
     * @param page         the found debriefs (zero based page).
     * @param briefings    the briefings of the debriefs by id.
     * @param missionNames the names of the missions by id.
     * @return the list page.
     */
    public DebriefListView debriefList(final Frame frame, final boolean deleted, final OperativeCaller caller,
                                       final Page<Debrief> page, final Map<UUID, Briefing> briefings,
                                       final Map<UUID, String> missionNames) {
        List<DebriefListView.Row> rows = page.content().stream().map(debrief -> {
            Briefing briefing = briefings.get(debrief.getBriefing());
            return new DebriefListView.Row(frame.debriefUrl(debrief.getId()),
                    briefing == null ? t.text("briefing.mission.unknown")
                            : missionNames.getOrDefault(briefing.getMission(), t.text("briefing.mission.unknown")),
                    briefing == null ? "" : t.date(briefing.getDate()), successLabel(debrief.getSuccess()),
                    debrief.isDeleted(),
                    debrief.isDeleted() && (MissionVisibility.canManage(caller)
                            || briefing != null && briefing.isCommandedBy(caller.profileId())), Ceds.label(dates.time(), debrief.getCed()));
        }).toList();
        return new DebriefListView(frame, deleted, !caller.isAnonymous(), rows,
                paging(page, number -> pageUrl(frame.url(Frame.DEBRIEFS), deleted, Map.of(), number)));
    }

    /**
     * @param frame       the layout data.
     * @param debrief     the debrief.
     * @param briefing    the briefing of the debrief.
     * @param missionName the name of the mission of the briefing.
     * @param operatives  the operatives of the debrief by id.
     * @param caller      the reader.
     * @param errors      the localised errors of the last action.
     * @return the detail page.
     */
    public DebriefDetailView debriefDetail(final Frame frame, final Debrief debrief, final Briefing briefing,
                                           final String missionName, final Map<UUID, Operative> operatives,
                                           final OperativeCaller caller, final List<String> errors) {
        List<DebriefDetailView.Entry> entries = debrief.getTeam().stream()
                .map(entry -> entry(frame, entry, operatives.get(entry.getOperative())))
                .sorted(Comparator.comparing(DebriefDetailView.Entry::operative))
                .toList();
        return new DebriefDetailView(frame, debrief.getId().toString(), frame.briefingUrl(briefing.getId()),
                briefingName(briefing, missionName), successLabel(debrief.getSuccess()), debrief.getDescription(),
                debrief.isDeleted(), entries, BriefingVisibility.canEdit(briefing, caller), errors, Ceds.label(dates.time(), debrief.getCed()));
    }

    private DebriefDetailView.Entry entry(final Frame frame, final OperativeDebrief entry, final Operative who) {
        return new DebriefDetailView.Entry(who == null ? entry.getOperative().toString() : who.getName(),
                frame.url(Frame.OPERATIVES + "/" + entry.getOperative()), successLabel(entry.getSuccess()),
                entry.getDescription());
    }

    private String briefingName(final Briefing briefing, final String missionName) {
        return (missionName == null ? t.text("briefing.mission.unknown") : missionName) + ", "
                + t.date(briefing.getDate());
    }

    /**
     * @param frame       the layout data.
     * @param briefing    the briefing of the debrief.
     * @param missionName the name of the mission of the briefing.
     * @param debrief     the debrief to edit; {@code null} when creating.
     * @param input       the submitted values to show again; {@code null} to show the stored ones.
     * @param team        the confirmed participants, who get a debrief each.
     * @param errors      the localised errors.
     * @return the create or edit form.
     */
    public DebriefFormView debriefForm(final Frame frame, final Briefing briefing, final String missionName,
                                       final Debrief debrief, final DebriefFormInput input,
                                       final List<ParticipantTile> team, final List<String> errors) {
        boolean create = debrief == null;
        String success = input != null ? input.success()
                : (create || debrief.getSuccess() == null ? null : debrief.getSuccess().name().toLowerCase(Locale.ROOT));
        String description = input != null ? input.description() : (create ? null : debrief.getDescription());
        // A new debrief takes the CED of its briefing (ADR-062).
        String ced = input != null ? input.ced() : Ceds.field(create ? briefing.getCed() : debrief.getCed());
        List<DebriefFormView.Member> members = team.stream()
                .sorted(Comparator.comparing(ParticipantTile::name))
                .map(tile -> {
                    String id = tile.operative().toString();
                    Optional<OperativeDebrief> stored = create ? Optional.empty() : debrief.of(tile.operative());
                    String memberSuccess = input != null ? input.memberSuccess().get(id)
                            : stored.map(entry -> entry.getSuccess() == null ? null
                            : entry.getSuccess().name().toLowerCase(Locale.ROOT)).orElse(null);
                    String memberDescription = input != null ? input.memberDescription().get(id)
                            : stored.map(OperativeDebrief::getDescription).orElse(null);
                    return new DebriefFormView.Member(id, tile.name(), successOptions(memberSuccess),
                            memberDescription);
                }).toList();
        String base = create ? frame.briefingUrl(briefing.getId()) + "/debrief" : frame.debriefUrl(debrief.getId());
        return new DebriefFormView(frame, create, create ? base + "/new" : base + "/edit",
                create ? frame.briefingUrl(briefing.getId()) : base,
                briefingName(briefing, missionName), success, successOptions(success), description, members,
                input != null ? input.historyEntry() : defaultHistory(HistoryOwnerType.DEBRIEF, create),
                create ? null : base + "/history", errors, ced);
    }

    // ---- activities ----

    /**
     * @param frame   the layout data.
     * @param url     the URL of the list including the context path, target of the paging.
     * @param page    the found activities (zero based page).
     * @param deleted whether deleted activities are listed.
     * @param mayIncludeDeleted whether the reader may list and restore deleted activities.
     * @return the list of tiles of briefings and reports.
     */
    public ActivityListView activities(final Frame frame, final String url, final Page<Activity> page,
                                       final boolean deleted, final boolean mayIncludeDeleted) {
        return activities(frame, url, OPERATIVE_ACTIVITIES, page, deleted, mayIncludeDeleted, true, Set.of());
    }

    /**
     * The personnel file of an operative: the tiles carry the personal rating and, for the subjects in
     * {@code startable}, the button of an arbitration.
     *
     * @param frame             the layout data.
     * @param url               the URL of the list including the context path, target of the paging.
     * @param page              the found activities (zero based page).
     * @param deleted           whether deleted activities are listed.
     * @param mayIncludeDeleted whether the reader may list and restore deleted activities.
     * @param startable         the subjects about which the reader may start an arbitration.
     * @return the list of tiles of briefings and reports.
     */
    public ActivityListView activities(final Frame frame, final String url, final Page<Activity> page,
                                       final boolean deleted, final boolean mayIncludeDeleted,
                                       final Set<ArbitrationSubject> startable) {
        return activities(frame, url, OPERATIVE_ACTIVITIES, page, deleted, mayIncludeDeleted, true, startable);
    }

    /**
     * @param frame             the layout data.
     * @param url               the URL of the list, target of the paging.
     * @param id                the HTML id of the list, unique on a page with several lists.
     * @param page              the found activities (zero based page).
     * @param deleted           whether deleted activities are listed.
     * @param mayIncludeDeleted whether the reader may list and restore deleted activities.
     * @return the list of tiles of briefings and reports.
     */
    public ActivityListView activities(final Frame frame, final String url, final String id,
                                       final Page<Activity> page, final boolean deleted,
                                       final boolean mayIncludeDeleted) {
        return activities(frame, url, id, page, deleted, mayIncludeDeleted, false, Set.of());
    }

    /**
     * @param frame             the layout data.
     * @param url               the URL of the list, target of the paging.
     * @param id                the HTML id of the list, unique on a page with several lists.
     * @param page              the found activities (zero based page).
     * @param deleted           whether deleted activities are listed.
     * @param mayIncludeDeleted whether the reader may list and restore deleted activities.
     * @param calendar          whether the list offers the switch to the calendar of its briefings.
     * @return the list of tiles of briefings and reports.
     */
    public ActivityListView activities(final Frame frame, final String url, final String id,
                                       final Page<Activity> page, final boolean deleted,
                                       final boolean mayIncludeDeleted, final boolean calendar) {
        return activities(frame, url, id, page, deleted, mayIncludeDeleted, calendar, Set.of());
    }

    private ActivityListView activities(final Frame frame, final String url, final String id,
                                        final Page<Activity> page, final boolean deleted,
                                        final boolean mayIncludeDeleted, final boolean calendar,
                                        final Set<ArbitrationSubject> startable) {
        Map<UUID, String> images = new HashMap<>();
        images.putAll(tileImages.briefingImages(ids(page.content(), ActivityType.BRIEFING)));
        images.putAll(tileImages.reportImages(ids(page.content(), ActivityType.REPORT)));
        return new ActivityListView(url, id, t, page.content().stream()
                        .map(entry -> tiles.activity(frame, entry,
                                        entry.subject() != null && startable.contains(entry.subject()))
                                .withImage(frame.image(images.get(entry.id())))).toList(),
                deleted, mayIncludeDeleted, frame.manager(), frame.csrf(),
                paging(page, number -> pageUrl(url, deleted, Map.of(), number)), calendar ? url + CALENDAR_VIEW : null);
    }

    private static List<UUID> ids(final List<Activity> activities, final ActivityType type) {
        return activities.stream().filter(activity -> activity.type() == type).map(Activity::id).toList();
    }

    /**
     * @param id       the HTML id of the list, the same as of its list view.
     * @param url      the URL of the list view.
     * @param calendar the calendar of the briefings in one month.
     * @return the calendar of an embedded list of briefings, with the switch to the list.
     */
    public CalendarSectionView calendarSection(final String id, final String url, final CalendarView calendar) {
        return new CalendarSectionView(id, url, url + CALENDAR_VIEW, calendar);
    }

    /**
     * The commander as the pages show it (ADR-056): the name of the user profile, or a dash if the name is unknown,
     * for example of a deactivated profile. A briefing or report of the organisation, or one whose commander the
     * reader may not see, shows no commander.
     *
     * @param t         the localizer.
     * @param commander the id of the user profile of the commander; {@code null} if none is shown.
     * @param name      the name of the user profile; {@code null} if unknown.
     * @return the text of the commander; {@code null} if none is shown.
     */
    static String commanderLabel(final MessageLocalizer t, final UUID commander, final String name) {
        if (commander == null) {
            return null;
        }
        return name == null ? t.text("operative.none") : name;
    }

    private String factionLabel(final String slug) {
        return factions.labels(t).apply(slug);
    }
}
