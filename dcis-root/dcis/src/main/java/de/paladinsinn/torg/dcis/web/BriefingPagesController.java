/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.FormResult;
import de.paladinsinn.torg.core.i18n.time.TimeForms;
import de.paladinsinn.torg.core.i18n.time.TimeInputPart;
import de.paladinsinn.torg.dcis.application.port.in.BriefingCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingVisibility;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDataException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.BriefingFormInput;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.RelatedTileView;
import de.paladinsinn.torg.dcis.web.model.MissionTileView;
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
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The pages of the briefings (ADR-020, ADR-021, ADR-043): list, calendar, detail with the team, forms, and the
 * registration of operatives. Everything needs a login; the use cases decide who sees and changes what. A briefing
 * belongs to one faction, which decides the layout faction of its pages. A request that names another faction
 * ({@code faction} parameter) gets 404.
 */
@Controller
@RequiredArgsConstructor
public class BriefingPagesController {
    private static final String LIST = Frame.BRIEFINGS;
    private static final String DETAIL = LIST + "/{id:" + PageSupport.UUID_PATTERN + "}";
    private static final String VIEW_FORM = "dcis/pages/briefingForm";
    /** The options of a select that HTMX reloads. */
    private static final String VIEW_OPTIONS = "dcis/fragments/selectOptions";
    private static final String VIEW_DETAIL = "dcis/pages/briefingDetail";
    private static final String VIEW_RELATED = "dcis/fragments/relatedTile";
    private static final int CALENDAR_LIMIT = 200;
    /** The inputs of the form by the names of the fields (A11Y-16). */
    private static final Map<String, String> FIELD_IDS = Map.ofEntries(Map.entry("mission", "f-mission"),
            Map.entry("faction", "f-faction"), Map.entry("ced", "f-ced"), Map.entry("date", "f-date"),
            Map.entry("hour", "f-hour"), Map.entry("minute", "f-minute"), Map.entry("timeZone", "f-time-zone"),
            Map.entry("location", "f-location"), Map.entry("maxOperatives", "f-max-operatives"),
            Map.entry("reservedPlaces", "f-reserved-places"), Map.entry("historyEntry", "f-history-entry"));

    private final BriefingQuery briefings;
    private final BriefingCommand command;
    private final MissionQuery missions;
    private final DebriefQuery debriefs;
    private final OperativeQuery operatives;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final BriefingViewMapper mapper;
    private final FormDates dates;
    private final CalendarMonths months;
    private final MessageLocalizer t;

    /**
     * @param mine           whether only the briefings of the reader as commander are listed.
     * @param includeDeleted whether deleted briefings are listed; ORGA, JUDGE, and ADMIN only.
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the list page.
     */
    @GetMapping({LIST, LIST + "/"})
    public String list(
            @RequestParam(defaultValue = "false") final boolean mine,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        var found = briefings.search(faction,
                new BriefingFilter(null, mine ? caller.viewer() : null, null, null, includeDeleted),
                PageSizes.pageRequest(request, page, PageSize.LIST), caller);
        model.addAttribute("view", mapper.briefingList(views.frame(request, caller, faction), mine, includeDeleted,
                caller, found, missionNames(found.content(), caller)));
        return "dcis/pages/briefingList";
    }

    /**
     * @param month          the month as {@code yyyy-MM}; the current month if missing or invalid.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the calendar of the month.
     */
    @GetMapping(LIST + "/calendar")
    public String calendar(
            @RequestParam(required = false) final String month,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        YearMonth shown = months.shown(month);
        List<Briefing> found = briefings.search(faction, BriefingFilter.between(months.start(shown),
                months.end(shown)), PageSupport.pageRequest(1, CALENDAR_LIMIT), caller).content();
        model.addAttribute("view", mapper.calendar(views.frame(request, caller, faction), shown, months.today(), found,
                missionNames(found, caller)));
        return "dcis/pages/briefingCalendar";
    }

    /**
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any; it must be the faction of the briefing.
     * @param authentication the user.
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
        return renderDetail(request, model, id, faction, caller, List.of());
    }

    /**
     * The options of the mission of the briefing form for the date of the briefing (HTMX, the date field): the
     * missions that have not ended at that date ({@code MissionQuery#selectableForBriefing}). The chosen mission stays
     * chosen if it is still among them.
     *
     * @param date           the date of the briefing; blank or malformed for now.
     * @param hour           the hour of the briefing; blank for 00.
     * @param minute         the minute of the briefing; blank for 00.
     * @param timeZone       the time zone of the date; blank for the zone of the user.
     * @param mission        the chosen mission.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the options.
     */
    @GetMapping(LIST + "/mission-options")
    public String missionOptions(
            @RequestParam(required = false) final String date,
            @RequestParam(required = false) final String hour,
            @RequestParam(required = false) final String minute,
            @RequestParam(required = false) final String timeZone,
            @RequestParam(required = false) final String mission,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = requireCommander(authentication);
        List<Option> found = missionOptions(selection.current(request), mission,
                missionDate(date, hour, minute, timeZone), caller);
        List<Option> options = new ArrayList<>();
        options.add(new Option("", t.text("form.choose"), found.stream().noneMatch(Option::selected)));
        options.addAll(found);
        model.addAttribute("options", options);
        return VIEW_OPTIONS;
    }

    // Explicit overload: the options for a date without hour, minute, and zone (tests, older callers): 00:00 in the
    // zone of the user.
    public String missionOptions(final String date, final String mission, final Authentication authentication,
                                 final HttpServletRequest request, final Model model) {
        return missionOptions(date, null, null, null, mission, authentication, request, model);
    }

    /**
     * @param mission        the mission to preselect.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to create a briefing.
     */
    @GetMapping(LIST + "/new")
    public String newForm(
            @RequestParam(required = false) final String mission,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = requireCommander(authentication);
        String faction = selection.current(request);
        Frame frame = views.frame(request, caller, faction);
        model.addAttribute("view", mapper.briefingForm(frame, null, null,
                missionOptions(faction, mission, null, caller), null, List.of()));
        model.addAttribute(RelatedTileView.ATTRIBUTE, related(frame, uuid(mission).orElse(null), caller));
        return VIEW_FORM;
    }

    /**
     * The tile of the mission chosen in the briefing form; the form reloads it with HTMX when the choice changes.
     *
     * @param mission        the chosen mission; blank or unknown for none.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the mission tile; empty for a mission the user may not see.
     */
    @GetMapping(LIST + "/mission-tile")
    public String missionTile(
            @RequestParam(required = false) final String mission,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        model.addAttribute(RelatedTileView.ATTRIBUTE, related(views.frame(request, caller, selection.current(request)),
                uuid(mission).orElse(null), caller));
        return VIEW_RELATED;
    }

    /**
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the new briefing, or the form with the errors.
     */
    @PostMapping(LIST + "/new")
    public String create(
            @ModelAttribute final BriefingFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = requireCommander(authentication);
        List<String> errors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, FIELD_IDS);
        Optional<UUID> mission = uuid(input.mission());
        if (mission.isEmpty()) {
            fieldErrors.addAll(List.of(Violation.of("mission", Violation.REQUIRED)), t);
        }
        Briefing.BriefingBuilder builder = details(input, fieldErrors).mission(mission.orElse(null));
        if (errors.isEmpty()) {
            try {
                Briefing saved = command.create(builder.build(), input.historyEntry(), caller);
                return PageSupport.redirect(request, LIST + "/" + saved.getId());
            } catch (InvalidDataException invalid) {
                fieldErrors.addAll(invalid.violationCodes(), t);
            }
        }
        String faction = selection.current(request);
        Frame frame = views.frame(request, caller, faction);
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        model.addAttribute("view", mapper.briefingForm(frame, null, input,
                missionOptions(faction, input.mission(),
                        missionDate(input.date(), input.hour(), input.minute(), input.timeZone()), caller), null,
                errors));
        model.addAttribute(RelatedTileView.ATTRIBUTE, related(frame, mission.orElse(null), caller));
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return VIEW_FORM;
    }

    /**
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to edit the briefing.
     */
    @GetMapping(DETAIL + "/edit")
    public String editForm(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Briefing briefing = requireEditable(id, faction, caller);
        Frame frame = views.frame(request, caller, briefing.getFaction());
        model.addAttribute("view", mapper.briefingForm(frame, briefing,
                null, List.of(), missionName(briefing, caller), List.of()));
        model.addAttribute(RelatedTileView.ATTRIBUTE, related(frame, briefing.getMission(), caller));
        return VIEW_FORM;
    }

    /**
     * Saves the form. The form sends the faction of the briefing in the field {@code faction}, so the request names no
     * other faction (ADR-043): the briefing is found by its id, and a changed faction is a change of the briefing.
     *
     * @param id             the briefing id.
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the briefing, or the form with the errors.
     */
    @PostMapping(DETAIL + "/edit")
    public String edit(
            @PathVariable final UUID id,
            @ModelAttribute final BriefingFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Briefing stored = requireEditable(id, null, caller);
        List<String> errors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, FIELD_IDS);
        Briefing.BriefingBuilder builder = details(input, fieldErrors).mission(stored.getMission());
        if (errors.isEmpty()) {
            try {
                command.update(null, id, builder.build(), input.historyEntry(), caller);
                return PageSupport.redirect(request, LIST + "/" + id);
            } catch (InvalidDataException invalid) {
                fieldErrors.addAll(invalid.violationCodes(), t);
            }
        }
        Frame frame = views.frame(request, caller, stored.getFaction());
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        model.addAttribute("view", mapper.briefingForm(frame, stored,
                input, List.of(), missionName(stored, caller), errors));
        model.addAttribute(RelatedTileView.ATTRIBUTE, related(frame, stored.getMission(), caller));
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return VIEW_FORM;
    }

    /**
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the deleted briefing for managers, who read deleted briefings, otherwise to the list: the
     *         commander does not read the deleted briefing (ADR-007).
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
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the briefing.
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
     * The handler registers an operative; the registration is tentative until the commander confirms it.
     *
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param operative      the id of the operative.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the briefing, or the detail page with the errors.
     */
    @PostMapping(DETAIL + "/register")
    public String register(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String operative,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return change(id, faction, operative, authentication, request, response, model,
                (caller, target) -> command.register(faction, id, target, caller));
    }

    /**
     * The commander or a manager adds an operative personally; the operative is confirmed at once and uses up a
     * reserved place, if there is one.
     *
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param operative      the id of the operative.
     * @param acknowledged   whether the user acknowledged a faction mismatch of the operative.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the briefing, or the detail page with the errors.
     */
    @PostMapping(DETAIL + "/add")
    public String add(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String operative,
            @RequestParam(name = "acknowledged", defaultValue = "false") final boolean acknowledged,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return change(id, faction, operative, authentication, request, response, model,
                (caller, target) -> command.add(faction, id, target, acknowledged, caller));
    }

    /**
     * The commander confirms a registration; for an operative of another faction the commander has to acknowledge
     * the faction mismatch explicitly.
     *
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param operative      the id of the operative.
     * @param acknowledged   whether the commander acknowledged the faction mismatch.
     * @param shownDeclined  whether the page showed the registration as declined.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the briefing, or the detail page with the errors.
     */
    @PostMapping(DETAIL + "/confirm")
    public String confirm(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String operative,
            @RequestParam(name = "acknowledged", defaultValue = "false") final boolean acknowledged,
            @RequestParam(defaultValue = "false") final boolean shownDeclined,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return change(id, faction, operative, authentication, request, response, model,
                (caller, target) -> command.confirm(faction, id, target, acknowledged, shownDeclined, caller));
    }

    /**
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param operative      the id of the operative.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the briefing, or the detail page with the errors.
     */
    @PostMapping(DETAIL + "/decline")
    public String decline(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String operative,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return change(id, faction, operative, authentication, request, response, model,
                (caller, target) -> command.decline(faction, id, target, caller));
    }

    /**
     * @param id             the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param operative      the id of the operative.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the briefing, or the detail page with the errors.
     */
    @PostMapping(DETAIL + "/unregister")
    public String unregister(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String operative,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return change(id, faction, operative, authentication, request, response, model,
                (caller, target) -> command.unregister(faction, id, target, caller));
    }

    private String change(
            final UUID id,
            final String faction,
            final String operative,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model,
            final Change change) {
        OperativeCaller caller = callers.from(authentication);
        // The briefing has to be open to the caller before anything else happens; otherwise it looks like a missing one.
        if (briefings.findByIdForRequest(id, faction, false, caller).isEmpty()) {
            throw new BriefingNotFoundException(faction, id);
        }
        Optional<UUID> target = uuid(operative);
        List<String> errors = new ArrayList<>();
        if (target.isEmpty()) {
            errors.add(ViolationMessages.message(Violation.of("operative", Violation.REQUIRED), t));
        } else {
            try {
                change.apply(caller, target.get());
                return PageSupport.redirect(request, LIST + "/" + id);
            } catch (InvalidDataException invalid) {
                errors.addAll(PageSupport.messages(invalid, t));
            }
        }
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        return renderDetail(request, model, id, faction, caller, errors);
    }

    /**
     * Shows the briefing to a reader. A briefing that is not open to the caller looks like a missing one.
     */
    private String renderDetail(
            final HttpServletRequest request,
            final Model model,
            final UUID id,
            final String requestedFaction,
            final OperativeCaller caller,
            final List<String> errors) {
        Optional<Briefing> readable = briefings.findByIdForRequest(id, requestedFaction,
                DeletedEntries.mayInclude(caller), caller);
        Briefing briefing = readable.orElseThrow(() -> new BriefingNotFoundException(requestedFaction, id));
        List<ParticipantTile> team = briefings.participants(id, requestedFaction, briefing.isDeleted(), caller);
        var debrief = briefing.isDeleted() ? Optional.<Debrief>empty()
                : debriefs.findByBriefing(id, requestedFaction, caller);
        Frame frame = views.frame(request, caller, briefing.getFaction());
        // The owner side of a registration: all operatives of the reader, also the ones registered already.
        Set<UUID> owned = operatives.findByOwner(caller.viewer()).stream().map(Operative::getId)
                .collect(Collectors.toSet());
        model.addAttribute("view", mapper.briefingDetail(frame,
                briefing, missionName(briefing, caller), team, registrable(id, requestedFaction, caller), owned,
                // the own faction first, then the other factions; the mapper groups them
                Stream.concat(briefings.addableOperatives(id, requestedFaction, caller).stream(),
                        briefings.addableOperativesOfOtherFactions(id, requestedFaction, caller).stream()).toList(),
                debrief, caller, errors));
        model.addAttribute(RelatedTileView.ATTRIBUTE, related(frame, briefing.getMission(), caller));
        return VIEW_DETAIL;
    }

    private List<Operative> registrable(final UUID briefing, final String requestedFaction,
                                        final OperativeCaller caller) {
        return operatives.findByOwner(caller.viewer()).stream()
                .filter(operative -> briefings.mayRegister(requestedFaction, briefing, operative.getId(), caller))
                .toList();
    }

    private Briefing require(final UUID id, final String faction, final OperativeCaller caller) {
        return briefings.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new BriefingNotFoundException(faction, id));
    }

    private Briefing requireEditable(final UUID id, final String faction, final OperativeCaller caller) {
        Briefing briefing = require(id, faction, caller);
        if (!BriefingVisibility.canEdit(briefing, caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        return briefing;
    }

    private OperativeCaller requireCommander(final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        if (!BriefingVisibility.canCreate(caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        return caller;
    }

    private Briefing.BriefingBuilder details(final BriefingFormInput input, final FormErrors errors) {
        Briefing.BriefingBuilder builder = Briefing.builder()
                .faction(PageSupport.blankToNull(input.faction()))
                .location(PageSupport.blankToNull(input.location()))
                .ced(Ceds.parse(input.ced(), errors, t));
        date(input, errors).ifPresent(date -> builder.date(TimeForms.utc(date)).timeZone(date.getZone().getId()));
        number("maxOperatives", input.maxOperatives(), errors).ifPresent(builder::maxOperatives);
        number("reservedPlaces", input.reservedPlaces(), errors).ifPresent(builder::reservedPlaces);
        return builder;
    }

    /**
     * The date of the briefing from date, hour, minute, and zone (ADR-044); the server checks the 5-minute raster. A
     * form without date, hour, and minute leaves the date out, so the use case reports it as missing; every other
     * error of the fields is reported at once.
     */
    private Optional<ZonedDateTime> date(final BriefingFormInput input, final FormErrors errors) {
        if (PageSupport.blankToNull(input.date()) == null && PageSupport.blankToNull(input.hour()) == null
                && PageSupport.blankToNull(input.minute()) == null) {
            return Optional.empty();
        }
        FormResult<ZonedDateTime> parsed = dates.time().parseDateTime(input.date(), input.hour(), input.minute(),
                input.timeZone());
        parsed.errors().forEach(error -> errors.add(
                error.part() == TimeInputPart.ZONE ? "timeZone" : error.part().name().toLowerCase(Locale.ROOT),
                t.text("briefing.date") + ": " + dates.time().message(error)));
        return parsed.value();
    }

    /**
     * The date for the missions a new briefing may choose: date, hour, and minute in the zone of the form, missing
     * hour and minute as 00, and a missing zone as the zone of the user; {@code null} (now) without a valid date.
     */
    private OffsetDateTime missionDate(final String date, final String hour, final String minute,
                                       final String timeZone) {
        if (PageSupport.blankToNull(date) == null) {
            return null;
        }
        return dates.time().parseDateTime(date, orZero(hour), orZero(minute),
                        PageSupport.blankToNull(timeZone) == null ? dates.time().zoneId() : timeZone)
                .value().map(TimeForms::utc).orElse(null);
    }

    private static String orZero(final String value) {
        return PageSupport.blankToNull(value) == null ? "0" : value;
    }

    /** A number of the form; a blank or malformed value is a violation, like a missing date. */
    private Optional<Integer> number(final String field, final String value, final FormErrors errors) {
        try {
            return Optional.of(Integer.parseInt(value.strip()));
        } catch (NumberFormatException | NullPointerException invalid) {
            errors.addAll(List.of(Violation.of(field, Violation.REQUIRED)), t);
            return Optional.empty();
        }
    }

    /** The missions a briefing at the date may choose (use case), the chosen one marked; now if there is no date. */
    private List<Option> missionOptions(final String faction, final String chosen, final OffsetDateTime date,
                                        final OperativeCaller caller) {
        return missions.selectableForBriefing(faction, date, caller).stream()
                .map(mission -> new Option(mission.getId().toString(), mission.getName(),
                        mission.getId().toString().equals(chosen)))
                .toList();
    }

    /** The tile of the mission of a briefing; none if there is no mission or the user may not see it. */
    private RelatedTileView related(final Frame frame, final UUID mission, final OperativeCaller caller) {
        MissionTileView tile = mission == null ? null
                : missions.findByIdForRequest(mission, null, DeletedEntries.mayInclude(caller), caller)
                .map(found -> mapper.missionTile(frame, found)).orElse(null);
        return new RelatedTileView(t, tile, null);
    }

    private Map<UUID, String> missionNames(final List<Briefing> found, final OperativeCaller caller) {
        Map<UUID, String> names = new HashMap<>();
        found.stream().map(Briefing::getMission).distinct().forEach(id ->
                missions.findByIdForRequest(id, null, DeletedEntries.mayInclude(caller), caller)
                        .map(Mission::getName).ifPresent(name -> names.put(id, name)));
        return names;
    }

    private String missionName(final Briefing briefing, final OperativeCaller caller) {
        return missionNames(List.of(briefing), caller).get(briefing.getMission());
    }

    private static Optional<UUID> uuid(final String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException | NullPointerException invalid) {
            return Optional.empty();
        }
    }

    /** One change of the registration of an operative. */
    @FunctionalInterface
    private interface Change {
        void apply(OperativeCaller caller, UUID operative);
    }
}
