/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.FormResult;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDataException;
import de.paladinsinn.torg.dcis.application.port.in.MissionCommand;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.MissionShown;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.ProfileName;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.BriefingTileView;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Link;
import de.paladinsinn.torg.dcis.web.model.MissionFormInput;
import de.paladinsinn.torg.dcis.web.model.ParticipantView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.OffsetDateTime;
import java.time.Period;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The pages of the missions (ADR-020, ADR-021, ADR-043): published missions are public, everything else needs a login
 * and the role the use cases demand. A mission belongs to several factions; its pages show the faction selected in the
 * session, and a request that names a faction (parameter {@code faction}) gets 404 for a mission of another one.
 */
@Controller
@RequiredArgsConstructor
public class MissionPagesController {
    private static final String LIST = Frame.MISSIONS;
    private static final String DETAIL = LIST + "/{id:" + PageSupport.UUID_PATTERN + "}";
    private static final String NEW = LIST + "/new";
    private static final String EDIT = DETAIL + "/edit";
    private static final String VIEW_FORM = "dcis/pages/missionForm";
    /** The inputs of the form by the names of the fields (A11Y-16). */
    private static final Map<String, String> FIELD_IDS = Map.ofEntries(Map.entry("name", "f-name"),
            Map.entry("ced", "f-ced"), Map.entry("start", "f-start"), Map.entry("description", "f-description"),
            Map.entry("successCriteria", "f-success"), Map.entry("goodSuccessCriteria", "f-good"),
            Map.entry("outstandingSuccessCriteria", "f-outstanding"), Map.entry("driveThruUrl", "f-drivethru"),
            Map.entry("factions", "f-factions"), Map.entry("imageUrl", "f-image-url"),
            Map.entry("historyEntry", "f-history-entry"));
    private static final String VIEW_DETAIL = "dcis/pages/missionDetail";
    private static final String BRIEFINGS_PATH = DETAIL + "/briefings";
    private static final String VIEW_BRIEFINGS = "dcis/fragments/missionBriefings";
    private static final String VIEW_CALENDAR = "dcis/fragments/calendarResults";
    private static final String CALENDAR = "calendar";
    private static final int RELATED_LIMIT = 50;
    /** The most briefings a calendar month of one faction shows. */
    private static final int CALENDAR_LIMIT = 200;

    private final MissionQuery missions;
    private final MissionCommand command;
    private final BriefingQuery briefings;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final BriefingViewMapper mapper;
    private final TileViewMapper tiles;
    private final FormDates dates;
    private final MessageLocalizer t;
    private final ImageFields imageFields;
    private final CalendarMonths months;

    /**
     * @param q              text searched in the name.
     * @param includeDeleted whether deleted missions are listed; ORGA, JUDGE, and ADMIN only.
     * @param page           the page, starting at 1.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the list page.
     */
    @GetMapping({LIST, LIST + "/"})
    public String list(
            @RequestParam(required = false) final String q,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        String text = PageSupport.blankToNull(q);
        var found = missions.search(faction, new MissionFilter(text, includeDeleted),
                PageSizes.pageRequest(request, page, PageSize.LIST), caller);
        model.addAttribute("view", mapper.missionList(views.frame(request, caller, faction), text, includeDeleted,
                found, caller));
        return "dcis/pages/missionList";
    }

    /**
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any; the mission must be assigned to it.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the detail page.
     */
    @GetMapping(DETAIL)
    public String detail(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        return renderDetail(request, model, require(id, faction, caller), caller, List.of());
    }

    /**
     * The briefings of the mission in its Briefings tab, as list or as calendar of one month (HTMX, ADR-021). The
     * detail page renders the list at first; the switch and the month navigation of the calendar load this fragment.
     * It needs a login, like the tab.
     *
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any; the mission must be assigned to it.
     * @param view           {@code calendar} for the calendar; the list otherwise.
     * @param month          the month of the calendar as {@code yyyy-MM}; the current month if missing or invalid.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the list or the calendar.
     */
    @GetMapping(BRIEFINGS_PATH)
    public String briefings(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String view,
            @RequestParam(required = false) final String month,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Mission mission = require(id, faction, caller);
        Frame frame = views.frame(request, caller, selection.current(request));
        if (!CALENDAR.equals(view)) {
            model.addAttribute("view", mapper.missionBriefings(frame, id, briefingTiles(frame, mission, caller)));
            return VIEW_BRIEFINGS;
        }
        YearMonth shown = months.shown(month);
        List<Briefing> found = new ArrayList<>();
        for (String assigned : mission.getFactions()) {
            found.addAll(briefings.search(assigned, new BriefingFilter(id, null, months.start(shown),
                    months.end(shown), false), PageSupport.pageRequest(1, CALENDAR_LIMIT), caller).content());
        }
        String url = BriefingViewMapper.missionBriefingsUrl(frame, id) + BriefingViewMapper.CALENDAR_VIEW;
        model.addAttribute("view", mapper.missionCalendar(frame, id, mapper.calendar(frame, shown, months.today(),
                found, Map.of(id, mission.getName()), url)));
        return VIEW_CALENDAR;
    }

    /**
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to create a mission.
     */
    @GetMapping(NEW)
    public String newForm(final Authentication authentication, final HttpServletRequest request, final Model model) {
        OperativeCaller caller = requireCreator(authentication);
        String faction = selection.current(request);
        model.addAttribute("view", mapper.missionForm(views.frame(request, caller, faction),
                missions.newMission(null), true, null, caller, List.of()));
        return VIEW_FORM;
    }

    /**
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the new mission, or the form with the errors.
     */
    @PostMapping(NEW)
    public String create(
            @ModelAttribute final MissionFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = requireCreator(authentication);
        return submit(null, null, input, caller, request, response, model);
    }

    /**
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to edit the mission.
     */
    @GetMapping(EDIT)
    public String editForm(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = requireManager(authentication, id);
        Mission mission = require(id, faction, caller);
        model.addAttribute("view", mapper.missionForm(views.frame(request, caller, selection.current(request)),
                mission, false, null, caller, List.of()));
        return VIEW_FORM;
    }

    /**
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any.
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the mission, or the form with the errors.
     */
    @PostMapping(EDIT)
    public String edit(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @ModelAttribute final MissionFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = requireManager(authentication, id);
        return submit(faction, require(id, faction, caller), input, caller, request, response, model);
    }

    /**
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the deleted mission for managers, who read deleted missions, otherwise to the list: any
     *         other caller does not read the deleted mission (ADR-007). Only {@code ORGA} and {@code ADMIN} delete
     *         missions; the use case refuses every other caller, who gets the page "Access denied".
     */
    @PostMapping(DETAIL + "/delete")
    public String delete(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request) {
        OperativeCaller caller = callers.from(authentication);
        command.delete(faction, id, caller);
        return PageSupport.redirect(request, DeletedEntries.mayInclude(caller) ? LIST + "/" + id : LIST);
    }

    /**
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the mission.
     */
    @PostMapping(DETAIL + "/restore")
    public String restore(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.restore(faction, id, callers.from(authentication));
        return PageSupport.redirect(request, LIST + "/" + id);
    }

    /**
     * Adds factions to the mission (ORGA and ADMIN).
     *
     * @param id             the mission id.
     * @param faction        the faction named by the request, if any.
     * @param factions       the factions to add.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the mission, or the detail page with the errors.
     */
    @PostMapping(DETAIL + "/assign-factions")
    public String assignFactions(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(name = "factions", required = false) final List<String> factions,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        try {
            command.assignFactions(faction, id, factions == null ? Set.of() : new LinkedHashSet<>(factions), caller);
            return PageSupport.redirect(request, LIST + "/" + id);
        } catch (InvalidDataException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            return renderDetail(request, model, require(id, faction, caller), caller,
                    PageSupport.messages(invalid, t));
        }
    }

    private String submit(
            final String faction,
            final Mission stored,
            final MissionFormInput input,
            final OperativeCaller caller,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        List<String> errors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, FIELD_IDS);
        Mission.MissionBuilder builder = Mission.builder()
                .name(PageSupport.blankToNull(input.name()))
                .description(PageSupport.blankToNull(input.description()))
                .ced(Ceds.parse(input.ced(), fieldErrors, t))
                .published(Boolean.TRUE.equals(input.published()))
                .driveThruUrl(PageSupport.blankToNull(input.driveThruUrl()))
                .successCriteria(PageSupport.blankToNull(input.successCriteria()))
                .goodSuccessCriteria(PageSupport.blankToNull(input.goodSuccessCriteria()))
                .outstandingSuccessCriteria(PageSupport.blankToNull(input.outstandingSuccessCriteria()));
        // The start is a date field: 00:00 of the day in the zone of the user (ADR-044).
        Optional<OffsetDateTime> start = dates.time().startOfDay(input.start()).value();
        if (start.isEmpty() && PageSupport.blankToNull(input.start()) != null) {
            fieldErrors.addAll(List.of(Violation.of("start", Violation.REQUIRED)), t);
        }
        builder.start(start.orElse(null));
        builder.period(input.picksPeriod() ? pickedPeriod(input, errors) : period(input.period(), errors));
        // Everyone who reaches the form may choose the factions: ORGA and ADMIN create, ORGA, JUDGE, and ADMIN change.
        builder.factions(input.factions() == null ? Set.of() : new LinkedHashSet<>(input.factions()));
        ImageFields.Image image = imageFields.resolve("image", stored == null ? null : stored.getImageUrl(),
                input.imageUrl(), input.imageFile(), input.removesImage(), caller, errors);
        fieldErrors.link(t.text("error.image-invalid"), "f-image-file");
        builder.imageUrl(image.url());

        if (errors.isEmpty()) {
            try {
                Mission changes = builder.build();
                Mission saved = stored == null
                        ? command.create(changes, input.historyEntry(), caller)
                        : command.update(faction, stored.getId(), changes, new MissionShown(
                                Boolean.TRUE.equals(input.shownPublished()), input.shownFactions() == null ? Set.of()
                                : Set.copyOf(input.shownFactions())), input.historyEntry(), caller);
                return PageSupport.redirect(request, LIST + "/" + saved.getId());
            } catch (InvalidDataException invalid) {
                fieldErrors.addAll(invalid.violationCodes(), t);
            }
        }

        imageFields.discard(image, caller);
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        model.addAttribute("view", mapper.missionForm(views.frame(request, caller, selection.current(request)),
                stored != null ? stored : missions.newMission(null), stored == null, input, caller, errors));
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return VIEW_FORM;
    }

    /**
     * The period of the period picker: months, weeks (seven days each), and days; blank fields count as zero, and the
     * sum must be above zero (ADR-044).
     */
    private Period pickedPeriod(final MissionFormInput input, final List<String> errors) {
        FormResult<Period> period = dates.time().parsePeriod(input.periodMonths(), input.periodWeeks(),
                input.periodDays());
        period.errors().forEach(error -> errors.add(t.text("mission.period") + ": " + dates.time().message(error)));
        return period.value().orElse(null);
    }

    /** The period as ISO 8601 text, sent by older callers without the period picker. */
    private Period period(final String text, final List<String> errors) {
        if (PageSupport.blankToNull(text) == null) {
            return null;
        }
        try {
            return Period.parse(text.trim());
        } catch (DateTimeParseException invalid) {
            errors.add(ViolationMessages.message(Violation.of("period", Violation.PERIOD), t));
            return null;
        }
    }

    private String renderDetail(
            final HttpServletRequest request,
            final Model model,
            final Mission mission,
            final OperativeCaller caller,
            final List<String> errors) {
        Frame frame = views.frame(request, caller, selection.current(request));
        List<BriefingTileView> briefingTiles = caller.isAnonymous() ? List.of()
                : briefingTiles(frame, mission, caller);
        Map<UUID, ParticipantView> operatives = new LinkedHashMap<>();
        Map<UUID, ProfileName> commanders = new LinkedHashMap<>();
        if (!caller.isAnonymous()) {
            for (String faction : mission.getFactions()) {
                for (ParticipantTile tile : briefings.operativesOfMission(mission.getId(), faction, caller)) {
                    operatives.putIfAbsent(tile.operative(), tiles.participant(frame, tile));
                }
                briefings.commandersOfMission(mission.getId(), faction, caller)
                        .forEach(commander -> commanders.putIfAbsent(commander.id(), commander));
            }
        }
        // The use case names each commander by the id and the name of the user profile (ADR-056).
        List<Link> commanderLinks = commanders.values().stream()
                .map(commander -> new Link(frame.commanderUrl(commander.id()),
                        BriefingViewMapper.commanderLabel(t, commander.id(), commander.name())))
                .sorted(Comparator.comparing(Link::label, String.CASE_INSENSITIVE_ORDER))
                .toList();
        List<String> shown = new ArrayList<>(errors);
        model.addAttribute("view", mapper.missionDetail(frame, mission, caller, briefingTiles,
                new ArrayList<>(operatives.values()), commanderLinks, shown));
        return VIEW_DETAIL;
    }

    /** The briefings of the mission in all its factions that the reader may see, as tiles, the latest first. */
    private List<BriefingTileView> briefingTiles(final Frame frame, final Mission mission,
                                                 final OperativeCaller caller) {
        List<BriefingTileView> result = new ArrayList<>();
        for (String faction : mission.getFactions()) {
            briefings.search(faction, BriefingFilter.ofMission(mission.getId()),
                            PageSupport.pageRequest(1, RELATED_LIMIT), caller).content()
                    .forEach(briefing -> result.add(tiles.briefing(frame, briefing, mission.getName(), mission.getImageUrl())));
        }
        result.sort(Comparator.comparing(BriefingTileView::date).reversed());
        return result;
    }

    private Mission require(final UUID id, final String faction, final OperativeCaller caller) {
        return missions.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new MissionNotFoundException(faction, id));
    }

    private OperativeCaller requireCreator(final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        if (!MissionVisibility.canCreate(caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        return caller;
    }

    private OperativeCaller requireManager(final Authentication authentication, final UUID id) {
        OperativeCaller caller = callers.from(authentication);
        if (!MissionVisibility.canManage(caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        return caller;
    }
}
