/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingVisibility;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.InvalidReportException;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.RegistrationView;
import de.paladinsinn.torg.dcis.application.port.in.ReportCommand;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.application.port.in.ReportVisibility;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.ReportFormInput;
import de.paladinsinn.torg.dcis.web.model.RelatedTileView;
import de.paladinsinn.torg.dcis.web.model.NoteTile;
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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.View;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.function.BiFunction;

/**
 * The report pages of the UI (ADR-020, ADR-021, ADR-043): list, detail with the tabs Details, Team, and History,
 * hand in, edit, delete, and restore, and the registration of the operatives of the team. The pages need a login (the
 * security chain demands it); the use cases decide who sees and changes what. The faction (tenant) is never part of a
 * URL: the list uses the faction of the session, the pages of one report use the faction of the report. A request that
 * names another faction ({@code faction} parameter) gets the same 404 as for a missing report.
 */
@Controller
@RequiredArgsConstructor
public class ReportPagesController {
    /** The list of the reports. */
    static final String LIST_PATH = Frame.REPORTS;
    private static final String UUID_PATTERN = "[0-9a-fA-F-]{36}";
    private static final String DETAIL = LIST_PATH + "/{id:" + UUID_PATTERN + "}";
    private static final String NEW = LIST_PATH + "/new";
    private static final String TEAM = DETAIL + "/team";
    private static final String MEMBER = TEAM + "/{operative:" + UUID_PATTERN + "}";
    private static final String VIEW_DETAIL = "dcis/pages/reportDetail";
    /** The options of a select that HTMX reloads. */
    private static final String VIEW_OPTIONS = "dcis/fragments/selectOptions";
    private static final String VIEW_FORM = "dcis/pages/reportForm";
    /** The inputs of the form by the names of the fields (A11Y-16). */
    private static final Map<String, String> FIELD_IDS = Map.of("name", "f-name", "ced", "f-ced", "date", "f-date",
            "success", "f-success", "note", "f-note", "imageUrl", "f-image-url", "historyEntry", "f-history-entry");
    private static final String VIEW_REGISTRATION = "dcis/pages/reportRegistration";
    private static final String VIEW_RELATED = "dcis/fragments/relatedTile";

    private final ReportQuery query;
    private final ReportCommand command;
    private final NoteToOperativesQuery noteQuery;
    private final OperativeQuery operatives;
    private final CommanderFilter commanders;
    private final ActivityQuery activities;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final ReportViewMapper reports;
    private final MessageLocalizer t;
    private final ImageFields imageFields;
    private final NoteViewMapper notes;

    /**
     * @param commander      the commander filter, the id of a user profile; only managers may filter, it is ignored
     *                       for others. A profile that the reader may not see is rejected like an unknown one (400).
     * @param from           the first day of the filter.
     * @param to             the last day of the filter.
     * @param includeDeleted whether deleted reports are listed: all for managers, the own ones for commanders.
     * @param page           the page, starting at 1.
     * @param htmx           set by HTMX requests, which only need the result fragment, unless they restore the history.
     * @param authentication the user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the list page or, for HTMX, the result fragment.
     */
    @GetMapping({LIST_PATH, LIST_PATH + "/"})
    public String list(
            @RequestParam(required = false) final String commander,
            @RequestParam(required = false) final String from,
            @RequestParam(required = false) final String to,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        boolean manager = MissionVisibility.canManage(caller);
        Optional<UserProfile> selected = manager ? commanders.commander(commander, caller) : Optional.empty();
        ReportFilter filter = new ReportFilter(selected.map(UserProfile::getId).orElse(null),
                reports.time().startOfDay(from).value().orElse(null),
                reports.time().endOfDay(to).value().orElse(null), includeDeleted);
        var found = query.search(faction, filter, new PageRequest(Math.max(page, 1) - 1, ReportViewMapper.PAGE_SIZE),
                caller);
        List<Option> commanderOptions = manager
                ? commanders.options(selected.orElse(null), caller, t.text("reports.filter.commander.all"))
                : List.of();
        model.addAttribute("view", reports.list(views.frame(request, caller, faction), filter, commanderOptions,
                caller, found));
        HtmxRequests.vary(response);
        return HtmxRequests.partial(htmx, request) ? "dcis/fragments/reportResults" : "dcis/pages/reportList";
    }

    /**
     * @param id             the id of the report.
     * @param faction        the faction named by the request, if any; it must be the faction of the report.
     * @param tab            the tab to show: {@code details} or {@code team}.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the detail page, or the narrow registration page for a caller who may not read the report but may
     *         register an operative for it.
     */
    @GetMapping(DETAIL)
    public String detail(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String tab,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Optional<Report> readable = read(id, faction, caller);
        if (readable.isPresent()) {
            return detail(readable.get(), caller, tab, List.of(), request, model);
        }
        return registration(id, faction, caller, List.of(), request, model);
    }

    /**
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to hand in a report for the faction of the session.
     * @throws OperativeAccessDeniedException if the user may not hand in reports.
     */
    @GetMapping(NEW)
    public String newForm(
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        if (!BriefingVisibility.canCreate(caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        String faction = selection.current(request);
        Frame frame = views.frame(request, caller, faction);
        model.addAttribute("view", reports.form(frame, null, null,
                notesOf(faction, null, caller), caller, commanderNameOf(caller), List.of()));
        model.addAttribute(RelatedTileView.ATTRIBUTE, related(frame, null, caller));
        return VIEW_FORM;
    }

    /**
     * The tile of the note to operatives chosen in the report form; the form reloads it with HTMX when the choice
     * changes.
     *
     * @param note           the chosen note; blank or unknown for none.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the note tile; empty for a note the user may not see.
     */
    @GetMapping(LIST_PATH + "/note-tile")
    public String noteTile(
            @RequestParam(required = false) final String note,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        model.addAttribute(RelatedTileView.ATTRIBUTE, related(views.frame(request, caller, selection.current(request)),
                noteOf(note, FormErrors.none()), caller));
        return VIEW_RELATED;
    }

    /**
     * The options of the note of the report form for the day of the report (HTMX, the date field): the notes that are
     * active on that day ({@code NoteToOperativesQuery#selectableForReport}). The chosen note stays chosen if it is
     * still among them.
     *
     * @param date           the date of the report; blank or malformed for today.
     * @param note           the chosen note.
     * @param faction        the faction of the report; blank for the faction selected in the sidebar.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the options.
     */
    @GetMapping(LIST_PATH + "/note-options")
    public String noteOptions(
            @RequestParam(required = false) final String date,
            @RequestParam(required = false) final String note,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String scope = faction == null || faction.isBlank() ? selection.current(request) : faction;
        OffsetDateTime day = reports.time().startOfDay(date).value().orElse(null);
        List<Option> options = new ArrayList<>();
        List<NoteToOperatives> found = notesOf(scope, day, caller);
        boolean kept = found.stream().anyMatch(candidate -> candidate.getId().toString().equals(note));
        options.add(new Option("", t.text("reports.form.note.none"), !kept));
        found.forEach(candidate -> options.add(new Option(candidate.getId().toString(), candidate.getName(),
                candidate.getId().toString().equals(note))));
        model.addAttribute("options", options);
        return VIEW_OPTIONS;
    }

    /**
     * Hands in a report; the form names the faction it was shown for, so a faction switch in the meantime can not
     * redirect it.
     *
     * @param shownFor       the faction the form was shown for.
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the new report, or the form with the errors.
     * @throws RejectedFormException if the form names no faction or another one than the session.
     */
    @PostMapping(NEW)
    public String create(
            @RequestParam(name = "shownFor", required = false) final String shownFor,
            @ModelAttribute final ReportFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        String tenant = selection.current(request);
        if (!tenant.equals(shownFor)) {
            throw new RejectedFormException(RejectedFormException.Reason.FACTION_CHANGED);
        }
        OperativeCaller caller = callers.from(authentication);
        return submit(null, tenant, input, caller, request, response, model, (draft, entry) ->
                command.create(draft, entry, caller));
    }

    /**
     * @param id             the id of the report.
     * @param faction        the faction named by the request, if any; it must be the faction of the report.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to edit the report.
     */
    @GetMapping(DETAIL + "/edit")
    public String editForm(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Report report = require(id, faction, caller);
        if (!ReportVisibility.canEdit(report, caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        Frame frame = views.frame(request, caller, report.getFaction());
        model.addAttribute("view", reports.form(frame, report, null,
                notesOf(report.getFaction(), report.getDate(), caller), caller, null, List.of()));
        model.addAttribute(RelatedTileView.ATTRIBUTE, related(frame, report.getNote(), caller));
        return VIEW_FORM;
    }

    /**
     * @param id             the id of the report.
     * @param faction        the faction named by the request, if any; it must be the faction of the report.
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the report, or the form with the errors.
     */
    @PostMapping(DETAIL + "/edit")
    public String edit(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @ModelAttribute final ReportFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Report stored = require(id, faction, caller);
        return submit(stored, stored.getFaction(), input, caller, request, response, model, (changes, entry) ->
                command.update(stored.getFaction(), id, changes, entry, caller));
    }

    /**
     * @param id             the id of the report.
     * @param faction        the faction named by the request, if any; it must be the faction of the report.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the list.
     */
    @PostMapping(DETAIL + "/delete")
    public String delete(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request) {
        OperativeCaller caller = callers.from(authentication);
        command.delete(require(id, faction, caller).getFaction(), id, caller);
        return redirect(request, LIST_PATH);
    }

    /**
     * @param id             the id of the report.
     * @param faction        the faction named by the request, if any; it must be the faction of the report.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the report for managers, who read deleted reports, otherwise to the list.
     */
    @PostMapping(DETAIL + "/restore")
    public String restore(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request) {
        OperativeCaller caller = callers.from(authentication);
        // The commander restores an own deleted report without reading it: the use case checks the right.
        command.restore(faction, id, caller);
        return redirect(request, DeletedEntries.mayInclude(caller) ? LIST_PATH + "/" + id : LIST_PATH);
    }

    /**
     * Registers an operative of the reader for the report; the registration is tentative until the commander
     * confirms it.
     *
     * @param id             the id of the report.
     * @param faction        the faction named by the request, if any; it must be the faction of the report.
     * @param operative      the id of the operative.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the Team tab, or the page with the errors.
     */
    @PostMapping(TEAM)
    public String register(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam final UUID operative,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return team(id, faction, false, authentication, request, response, model,
                caller -> command.register(faction, id, operative, caller));
    }

    /**
     * Confirms a registration; the registration of an operative of another faction needs the explicit approval of
     * the faction mismatch.
     *
     * @param id                          the id of the report.
     * @param operative                   the id of the operative.
     * @param faction                     the faction named by the request, if any.
     * @param factionMismatchAcknowledged whether the commander approves the faction mismatch.
     * @param authentication              the signed in user.
     * @param request                     the request.
     * @param response                    the response.
     * @param model                       the model.
     * @return a redirect to the Team tab, or the page with the errors.
     */
    @PostMapping(MEMBER + "/confirm")
    public String confirm(
            @PathVariable final UUID id,
            @PathVariable final UUID operative,
            @RequestParam(required = false) final String faction,
            @RequestParam(defaultValue = "false") final boolean factionMismatchAcknowledged,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        // The owner confirms without reading the report: the narrow page offers the consent, and the service checks
        // who may confirm (ReportVisibility.canConfirm).
        return team(id, faction, false, authentication, request, response, model,
                caller -> command.confirm(faction, id, operative, factionMismatchAcknowledged, caller));
    }

    /**
     * @param id             the id of the report.
     * @param operative      the id of the operative.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the Team tab, or the page with the errors.
     */
    @PostMapping(MEMBER + "/decline")
    public String decline(
            @PathVariable final UUID id,
            @PathVariable final UUID operative,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        // The owner declines without reading the report, like the confirmation (ReportVisibility.canDecline).
        return team(id, faction, false, authentication, request, response, model,
                caller -> command.decline(faction, id, operative, caller));
    }

    /**
     * @param id             the id of the report.
     * @param operative      the id of the operative.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the Team tab, or the page with the errors.
     */
    @PostMapping(MEMBER + "/unregister")
    public String unregister(
            @PathVariable final UUID id,
            @PathVariable final UUID operative,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return team(id, faction, false, authentication, request, response, model,
                caller -> command.unregister(faction, id, operative, caller));
    }

    /**
     * Writes the debrief of one operative: the description of its performance and its success.
     *
     * @param id             the id of the report.
     * @param operative      the id of the operative.
     * @param faction        the faction named by the request, if any.
     * @param description    the description of the performance.
     * @param success        the success state.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the Team tab, or the page with the errors.
     */
    @PostMapping(MEMBER + "/debrief")
    public String debrief(
            @PathVariable final UUID id,
            @PathVariable final UUID operative,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String description,
            @RequestParam(required = false) final String success,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return team(id, faction, true, authentication, request, response, model,
                caller -> command.debrief(faction, id, operative, description, ReportViewMapper.successOf(success),
                        caller));
    }

    /** A change of the team; the report command that runs it. */
    @FunctionalInterface
    private interface TeamAction {
        Report run(OperativeCaller caller);
    }

    private String team(
            final UUID id,
            final String faction,
            final boolean needsRead,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model,
            final TeamAction action) {
        OperativeCaller caller = callers.from(authentication);
        // A report the caller may not read looks like a missing one; debriefing never runs on it. A handler registers,
        // unregisters, confirms, and declines an own operative without reading the report (use case); the redirect
        // leads back to the narrow page while the report stays unreadable.
        if (needsRead) {
            require(id, faction, caller);
        }
        try {
            action.run(caller);
            return redirect(request, LIST_PATH + "/" + id + "?tab=team");
        } catch (InvalidReportException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            List<String> errors = errorsOf(invalid);
            return read(id, faction, caller)
                    .map(report -> detail(report, caller, "team", errors, request, model))
                    .orElseGet(() -> registration(id, faction, caller, errors, request, model));
        }
    }

    /** The narrow page of a report the caller may not read: the data of the registration view and the own operatives. */
    private String registration(
            final UUID id,
            final String faction,
            final OperativeCaller caller,
            final List<String> errors,
            final HttpServletRequest request,
            final Model model) {
        RegistrationView found = query.findForRegistration(id, faction, caller)
                .orElseThrow(() -> new ReportNotFoundException(faction, id));
        List<Operative> own = operatives.findByOwner(caller.viewer()).stream().filter(op -> !op.isRetired()).toList();
        Set<UUID> registerable = own.stream()
                .filter(op -> query.mayRegister(faction, id, op.getId(), caller)).map(Operative::getId)
                .collect(Collectors.toSet());
        model.addAttribute("view", reports.registration(views.frame(request, caller, found.faction()), found, own,
                registerable, query.awaitingOwnerConsent(id, faction, caller), errors));
        return VIEW_REGISTRATION;
    }

    private String detail(
            final Report report,
            final OperativeCaller caller,
            final String tab,
            final List<String> errors,
            final HttpServletRequest request,
            final Model model) {
        var frame = views.frame(request, caller, report.getFaction());
        var participants = query.participants(report.getId(), report.getFaction(), report.isDeleted(), caller);
        var note = query.noteOfReport(report.getId(), report.getFaction(), report.isDeleted(), caller);
        List<Operative> own = operatives.findByOwner(caller.viewer());
        model.addAttribute("view", reports.detail(frame, report, participants, note, own, caller, tabOf(tab),
                errors));
        return VIEW_DETAIL;
    }

    private String submit(
            final Report stored,
            final String faction,
            final ReportFormInput input,
            final OperativeCaller caller,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model,
            final BiFunction<Report, String, Report> save) {
        List<String> errors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, FIELD_IDS);
        // A date field (type="date"): the start of the day in the zone of the user (ADR-044).
        OffsetDateTime date = reports.time().startOfDay(input.date()).value().orElse(null);
        if (date == null) {
            fieldErrors.add("date", t.text("reports.error.date-invalid"));
        }
        OutcomeLevel success = ReportViewMapper.successOf(input.success());
        Report base = stored != null ? stored : Report.builder().build();
        ImageFields.Image image = imageFields.resolve("image", base.getImageUrl(), input.imageUrl(),
                input.imageFile(), input.removesImage(), caller, errors);
        fieldErrors.link(t.text("error.image-invalid"), "f-image-file");
        // A new report belongs to the faction selected in the sidebar, a stored one keeps its faction (ADR-043).
        Report draft = base.toBuilder().name(blankToNull(input.name())).faction(faction)
                .note(noteOf(input.note(), fieldErrors)).date(date).success(success).imageUrl(image.url())
                .ced(Ceds.parse(input.ced(), fieldErrors, t))
                .version(versionOf(input.version())).build();
        if (errors.isEmpty()) {
            try {
                Report saved = save.apply(draft, input.historyEntry());
                return redirect(request, LIST_PATH + "/" + saved.getId());
            } catch (InvalidReportException invalid) {
                fieldErrors.addAll(invalid.violationCodes(), t);
            } catch (ConcurrentChangeException changed) {
                errors.add(t.text("reports.error.concurrent"));
                response.setStatus(HttpStatus.CONFLICT.value());
            }
        }
        imageFields.discard(image, caller);
        if (response.getStatus() < HttpStatus.BAD_REQUEST.value()) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        }
        Frame frame = views.frame(request, caller, faction);
        model.addAttribute("view", reports.form(frame, stored, input,
                notesOf(faction, date, caller), caller, stored == null ? commanderNameOf(caller) : null, errors));
        model.addAttribute(RelatedTileView.ATTRIBUTE, related(frame, draft.getNote(), caller));
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return VIEW_FORM;
    }

    /** The name of the profile of the caller, as the lists of the commander show it; the login name without one. */
    private String commanderNameOf(final OperativeCaller caller) {
        return caller.profileId() == null ? caller.name()
                : activities.commanderName(caller.profileId(), caller).orElse(caller.name());
    }

    private UUID noteOf(final String value, final FormErrors errors) {
        if (blankToNull(value) == null) {
            return null;
        }
        try {
            return UUID.fromString(value.strip());
        } catch (IllegalArgumentException invalid) {
            errors.addAll(List.of(Violation.of("note", Violation.UNKNOWN_NOTE)), t);
            return null;
        }
    }

    private List<String> errorsOf(final InvalidReportException invalid) {
        return invalid.violationCodes().stream().map(violation -> ViolationMessages.message(violation, t)).toList();
    }

    /** The notes a report of the faction may answer on the day (use case); today if there is no date. */
    private List<NoteToOperatives> notesOf(final String faction, final OffsetDateTime date,
                                           final OperativeCaller caller) {
        return noteQuery.selectableForReport(faction, date, caller);
    }

    /** The tile of the note a report answers; none if there is no note or the user may not see it. */
    private RelatedTileView related(final Frame frame, final UUID note, final OperativeCaller caller) {
        NoteTile tile = note == null ? null
                : noteQuery.findByIdForRequest(note, null, DeletedEntries.mayInclude(caller), caller)
                .map(found -> notes.tile(frame, found)).orElse(null);
        return new RelatedTileView(t, null, tile);
    }

    private Optional<Report> read(final UUID id, final String faction, final OperativeCaller caller) {
        return query.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller);
    }

    private Report require(final UUID id, final String faction, final OperativeCaller caller) {
        return read(id, faction, caller).orElseThrow(() -> new ReportNotFoundException(faction, id));
    }

    private static String tabOf(final String tab) {
        return "team".equals(tab) ? tab : "details";
    }

    private static Integer versionOf(final String version) {
        try {
            return version == null || version.isBlank() ? null : Integer.valueOf(version.strip());
        } catch (NumberFormatException malformed) {
            return null;
        }
    }

    private static String blankToNull(final String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static String redirect(final HttpServletRequest request, final String path) {
        request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:" + path;
    }
}
