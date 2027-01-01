/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import java.util.Map;
import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import org.springframework.beans.factory.annotation.Autowired;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.BriefingVisibility;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.RegistrationView;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportVisibility;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.NoteReportsView;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.ReportEntry;
import de.paladinsinn.torg.dcis.web.model.ReportDetailView;
import de.paladinsinn.torg.dcis.web.model.ReportFormInput;
import de.paladinsinn.torg.dcis.web.model.ReportFormView;
import de.paladinsinn.torg.dcis.web.model.ReportListView;
import de.paladinsinn.torg.dcis.web.model.ReportRegistrationView;
import de.paladinsinn.torg.dcis.web.model.ActivityView;
import de.paladinsinn.torg.dcis.web.model.TeamMemberView;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import de.paladinsinn.torg.dcis.support.PortraitUrls;

/**
 * Builds the view models of the pages of the reports. Every visible text is translated here or in the templates;
 * slugs and enum values are never shown raw.
 */
@Component
public class ReportViewMapper {
    /** Reports per list page without a choice of the reader (ADR-054). */
    public static final int PAGE_SIZE = PageSize.LIST.limit();

    private final MessageLocalizer t;
    private final Factions factions;
    private final HistoryQuery history;
    private final NoteViewMapper notes;
    private final TileViewMapper tileMapper;
    private final TileImageQuery tileImages;
    /** The time functions in the zone of the user (ADR-044). */
    private final UserTime time;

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
     * @param t          the localizer.
     * @param factions   the factions.
     * @param history    the history texts.
     * @param notes      the mapper of the notes to operatives.
     * @param tileMapper the mapper of the tiles.
     * @param time       the time functions in the zone of the user.
     */
    @Autowired
    public ReportViewMapper(final MessageLocalizer t, final Factions factions, final HistoryQuery history,
                            final NoteViewMapper notes, final TileViewMapper tileMapper, final UserTime time,
                            final TileImageQuery tileImages) {
        this.tileImages = tileImages;
        this.t = t;
        this.factions = factions;
        this.history = history;
        this.notes = notes;
        this.tileMapper = tileMapper;
        this.time = time;
    }

    // Explicit constructor: it keeps the configured default zone torg.i18n.time-zone (tests, older callers).
    public ReportViewMapper(final MessageLocalizer t, final Factions factions, final TorgI18nProperties properties,
                            final HistoryQuery history, final NoteViewMapper notes, final TileViewMapper tileMapper,
                            final TileImageQuery tileImages) {
        this(t, factions, history, notes, tileMapper, FormDates.configured(properties), tileImages);
    }

    /**
     * @return the time functions in the zone of the user, for the date fields of the report form and filter.
     */
    public UserTime time() {
        return time;
    }

    /**
     * @param frame     the layout data.
     * @param commander the id of the user profile of the commander; {@code null} if the reader may not see it or the
     *                  report belongs to the organisation.
     * @return the page of the commander; {@code null} if there is no commander to show.
     */
    static String commanderUrl(final Frame frame, final UUID commander) {
        return commander == null ? null : frame.commanderUrl(commander);
    }

    /**
     * @param frame  the layout data.
     * @param report the report.
     * @return the tile of the report, marked as report, with the title image if the report has one.
     */
    public ActivityView tile(final Frame frame, final Report report) {
        return new ActivityView("report", t.text("activity.type.report"),
                frame.url(Frame.REPORTS + "/" + report.getId()), report.getName(), time.date(report.getDate()), null,
                null, null, successLabel(report.getSuccess()), factionLabel(report.getFaction()), false,
                report.isDeleted(), frame.image(report.getImageUrl()), null, null, Ceds.label(time, report.getCed()));
    }

    /**
     * @param frame  the layout data.
     * @param filter     the active filter.
     * @param commanders the options of the commander filter; empty if the reader may not filter by commander.
     * @param caller     the reader.
     * @param page       the found reports (zero based page).
     * @return the list page.
     */
    public ReportListView list(final Frame frame, final ReportFilter filter, final List<Option> commanders,
                               final OperativeCaller caller, final Page<Report> page) {
        String list = frame.ctx() + ReportPagesController.LIST_PATH;
        return new ReportListView(frame, commanders,
                day(filter.from()), day(filter.to()), filter.includeDeleted(),
                MissionVisibility.canManage(caller), BriefingVisibility.canCreate(caller),
                BriefingVisibility.canCreate(caller), list + "/new", list,
                tiles(frame, page.content()).stream().map(entry -> new ReportEntry(entry.tile(),
                        entry.report().isDeleted() && ReportVisibility.canEdit(entry.report(), caller))).toList(),
                PageSizes.paging(page, number -> pageUrl(list, filter, number)));
    }

    /** The tiles of the reports, each with its own image or that of its note. */
    private List<Shown> tiles(final Frame frame, final List<Report> reports) {
        Map<UUID, String> images = tileImages.reportImages(reports.stream().map(Report::getId).toList());
        return reports.stream()
                .map(report -> new Shown(report, tile(frame, report)
                        .withImage(frame.image(images.getOrDefault(report.getId(), report.getImageUrl())))))
                .toList();
    }

    private record Shown(Report report, ActivityView tile) {
    }

    private String pageUrl(final String list, final ReportFilter filter, final int page) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(list);
        if (filter.commander() != null) {
            builder.queryParam("commander", "{commander}");
        }
        if (filter.from() != null) {
            builder.queryParam("from", day(filter.from()));
        }
        if (filter.to() != null) {
            builder.queryParam("to", day(filter.to()));
        }
        if (filter.includeDeleted()) {
            builder.queryParam("includeDeleted", true);
        }
        return builder.queryParam("page", page).encode().buildAndExpand(filter.commander()).toUriString();
    }

    /**
     * @param frame          the layout data.
     * @param url            the URL of the fragment, context path included.
     * @param includeDeleted whether deleted reports are listed.
     * @param caller         the reader.
     * @param page           the reports of the note (zero based page).
     * @return the Reports tab of a note.
     */
    public NoteReportsView noteReports(final Frame frame, final String url, final boolean includeDeleted,
                                       final OperativeCaller caller, final Page<Report> page) {
        String suffix = includeDeleted ? "&includeDeleted=true" : "";
        return new NoteReportsView(t, url, frame.csrf(), includeDeleted, BriefingVisibility.canCreate(caller),
                tiles(frame, page.content()).stream().map(entry -> new ReportEntry(entry.tile(),
                        entry.report().isDeleted() && ReportVisibility.canEdit(entry.report(), caller))).toList(),
                PageSizes.paging(page, number -> url + "?page=" + number + suffix));
    }

    /**
     * @param frame        the layout data.
     * @param report       the report.
     * @param participants the tiles of the registered operatives; empty for a deleted report.
     * @param note         the note the report answers, if the reader may see it.
     * @param own          the operatives of the reader.
     * @param caller       the reader; decides which actions are shown.
     * @param activeTab    the tab to show.
     * @param errors       the translated errors of a team action.
     * @return the detail page.
     */
    @SuppressWarnings("java:S107") // the data of one page; a parameter object would only hide it
    public ReportDetailView detail(final Frame frame, final Report report, final List<ParticipantTile> participants,
                                   final Optional<NoteToOperatives> note, final List<Operative> own,
                                   final OperativeCaller caller, final String activeTab, final List<String> errors) {
        String base = frame.ctx() + ReportPagesController.LIST_PATH + "/" + report.getId();
        boolean edit = ReportVisibility.canEdit(report, caller);
        boolean active = !report.isDeleted();
        Set<UUID> ownIds = own.stream().map(Operative::getId).collect(Collectors.toSet());
        List<TeamMemberView> team = participants.stream()
                .map(tile -> member(frame, report, tile, ownIds, edit && active, active, caller, base)).toList();
        Set<UUID> registered = report.getTeam().stream().map(OperativeReportDebrief::getOperative)
                .collect(Collectors.toSet());
        List<Option> registerable = active
                ? own.stream().filter(operative -> !operative.isRetired() && !registered.contains(operative.getId()))
                .map(operative -> new Option(operative.getId().toString(), operative.getName(), false)).toList()
                : List.of();
        return new ReportDetailView(frame, report.getId().toString(), report.getName(),
                BriefingViewMapper.commanderLabel(t, report.getCommander(), report.getCommanderName()),
                commanderUrl(frame, report.getCommander()), factionLabel(report.getFaction()),
                time.date(report.getDate()), successLabel(report.getSuccess()), successClass(report.getSuccess()),
                t.date(report.getCreated()), t.date(report.getModified()),
                report.isDeleted() ? t.date(report.getDeleted()) : null,
                note.map(found -> notes.tile(frame, found)).orElse(null), team, registerable, edit,
                activeTab, errors, base + "/edit", base + "/delete", base + "/restore", base + "/team",
                base + "/history", frame.ctx() + ReportPagesController.LIST_PATH,
                frame.image(report.getImageUrl()), Ceds.label(time, report.getCed()));
    }

    @SuppressWarnings("java:S107") // the data of one tile; a parameter object would only hide it
    private TeamMemberView member(final Frame frame, final Report report, final ParticipantTile tile,
                                  final Set<UUID> ownIds, final boolean editActive, final boolean active,
                                  final OperativeCaller caller, final String base) {
        OperativeReportDebrief debrief = report.member(tile.operative()).orElseThrow();
        boolean own = ownIds.contains(tile.operative());
        ParticipationStatus status = tile.status();
        boolean confirmed = status == ParticipationStatus.CONFIRMED;
        boolean debriefVisible = confirmed && (ReportVisibility.canEdit(report, caller) || own);
        OutcomeLevel stored = debrief.getSuccess();
        return new TeamMemberView(tile.operative().toString(), tileMapper.participant(frame, tile),
                tileMapper.statusLabel(status),
                tile.crossFaction() ? t.text("reports.team.mismatch", factionLabel(tile.faction()),
                        factionLabel(report.getFaction())) : null,
                active && !confirmed && ReportVisibility.canConfirm(report, debrief, own, caller),
                active && status != ParticipationStatus.DECLINED && ReportVisibility.canDecline(report, debrief, own,
                        caller),
                // Only the commander, JUDGE, or ADMIN remove a declined registration; an orga does not.
                active && ((editActive && (status != ParticipationStatus.DECLINED
                        || ReportVisibility.canLiftDecline(report, caller)))
                        || (own && status != ParticipationStatus.DECLINED)),
                editActive && confirmed, debriefVisible,
                debriefVisible ? debrief.getDescription() : null,
                debriefVisible && stored != null ? successLabel(stored) : null,
                successOptions(stored), base + "/team/" + tile.operative(),
                status == ParticipationStatus.DECLINED);
    }

    /**
     * The narrow page of a report that the reader may not read: name, faction, date, and the commander if visible,
     * with the registration of the own operatives.
     *
     * @param frame      the layout data.
     * @param found      the narrow view of the report.
     * @param own        the active operatives of the reader.
     * @param registerable the ids of the own operatives that can be registered now.
     * @param awaiting   the ids of the own operatives whose registration waits for the consent of the reader.
     * @param errors     the translated errors of a registration.
     * @return the registration page.
     */
    public ReportRegistrationView registration(final Frame frame, final RegistrationView found,
                                               final List<Operative> own, final Set<UUID> registerable,
                                               final Set<UUID> awaiting, final List<String> errors) {
        String base = frame.ctx() + ReportPagesController.LIST_PATH + "/" + found.id();
        List<Option> free = own.stream().filter(op -> registerable.contains(op.getId()))
                .map(op -> new Option(op.getId().toString(), op.getName(), false)).toList();
        List<Option> taken = own.stream().filter(op -> !registerable.contains(op.getId()))
                .map(op -> new Option(op.getId().toString(), op.getName(), false)).toList();
        return new ReportRegistrationView(frame, found.id().toString(), found.name(),
                factionLabel(found.faction()), time.date(found.date()),
                found.commander() == null ? null
                        : BriefingViewMapper.commanderLabel(t, found.commander().id(), found.commander().name()),
                found.commander() == null ? null : commanderUrl(frame, found.commander().id()), free, taken,
                own.stream().filter(op -> awaiting.contains(op.getId()))
                        .map(op -> new ReportRegistrationView.Awaiting(op.getId().toString(), op.getName(),
                                !found.faction().equals(op.getFaction())))
                        .toList(),
                base + "/team", errors,
                frame.ctx() + ReportPagesController.LIST_PATH, Ceds.label(time, found.ced()));
    }

    /**
     * @param frame  the layout data.
     * @param stored the report to edit; {@code null} when handing in a new one.
     * @param input  the submitted values to show again; {@code null} to show the stored ones.
     * @param notes  the notes to answer.
     * @param caller the user.
     * @param callerName the name of the user profile of the caller, shown as commander of a new report.
     * @param errors the translated errors.
     * @return the create or edit form.
     */
    public ReportFormView form(final Frame frame, final Report stored, final ReportFormInput input,
                               final List<NoteToOperatives> notes, final OperativeCaller caller,
                               final String callerName, final List<String> errors) {
        boolean create = stored == null;
        ReportFormInput values = input != null ? input : (create ? defaults(frame.faction()) : inputOf(stored));
        String historyEntry = input != null ? input.historyEntry() : history.defaultText(HistoryOwnerType.REPORT,
                create ? HistoryAction.CREATED : HistoryAction.MODIFIED);
        // A new report belongs to the selected faction, a stored one keeps its faction (ADR-043).
        String faction = factionLabel(create ? frame.faction() : stored.getFaction());
        String imageUrl = input != null ? input.imageUrl() : (create ? null : stored.getImageUrl());
        List<Option> noteOptions = new ArrayList<>();
        noteOptions.add(new Option("", t.text("reports.form.note.none"), values.note() == null
                || values.note().isBlank()));
        notes.forEach(note -> noteOptions.add(new Option(note.getId().toString(), note.getName(),
                note.getId().toString().equals(values.note()))));
        // A new report gets the reader as commander; the reader sees the own name (ADR-056).
        UUID commanderId = create ? caller.profileId() : stored.getCommander();
        String commander = create ? callerName
                : BriefingViewMapper.commanderLabel(t, stored.getCommander(), stored.getCommanderName());
        String list = frame.ctx() + ReportPagesController.LIST_PATH;
        return new ReportFormView(frame, create, create ? list + "/new" : list + "/" + stored.getId() + "/edit",
                create ? list : list + "/" + stored.getId(),
                create ? null : stored.getId().toString(),
                commander, commanderUrl(frame, commanderId), values.name(), faction, noteOptions,
                values.date(), successOptions(successOf(values.success())), historyEntry,
                create ? null : list + "/" + stored.getId() + "/history", errors,
                imageUrl, create ? null : PortraitUrls.resolve(stored.getImageUrl(), frame.ctx()), values.ced());
    }

    /** The value of a date field of the filter; {@code null} for no bound. */
    private String day(final java.time.OffsetDateTime bound) {
        return bound == null ? null : time.dateField(bound);
    }

    /**
     * @param faction the faction of the session.
     * @return the default values of the form to hand in a report: today in the zone of the user, in the faction.
     */
    public ReportFormInput defaults(final String faction) {
        return new ReportFormInput(null, faction, null, time.today().toString(), OutcomeLevel.SUCCESS.name(), null,
                Ceds.field(campaignCed.get()));
    }

    private ReportFormInput inputOf(final Report report) {
        return new ReportFormInput(report.getName(), report.getFaction(),
                report.getNote() == null ? null : report.getNote().toString(),
                time.dateField(report.getDate()), report.getSuccess().name(), null, Ceds.field(report.getCed()));
    }

    /**
     * @param value the submitted success state.
     * @return the state; {@code null} if the value names none.
     */
    public static OutcomeLevel successOf(final String value) {
        return Arrays.stream(OutcomeLevel.values()).filter(success -> success.name().equals(value)).findFirst()
                .orElse(null);
    }

    private List<Option> successOptions(final OutcomeLevel selected) {
        return Arrays.stream(OutcomeLevel.values())
                .map(success -> new Option(success.name(), successLabel(success), success == selected)).toList();
    }

    private String successLabel(final OutcomeLevel success) {
        return t.label("success", success.name().toLowerCase(Locale.ROOT));
    }

    private static String successClass(final OutcomeLevel success) {
        return switch (success) {
            case FAILED -> "text-bg-danger";
            case SUCCESS -> "text-bg-success";
            case GOOD -> "text-bg-info";
            case OUTSTANDING -> "text-bg-primary";
        };
    }

    private String factionLabel(final String slug) {
        return factions.labels(t).apply(slug);
    }
}
