/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.FormResult;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.InvalidNoteToOperativesException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesCommand;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesShown;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.NoteFormInput;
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
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * The pages of the notes to operatives (ADR-020, ADR-021, ADR-043): list, detail with the tabs Details, Reports, and
 * History, create, edit, delete, restore, and the assignment to further factions. The pages need a login; the use
 * cases decide who sees a note (the handlers of the assigned factions, commanders, and managers) and who changes it
 * ({@code ORGA} and {@code ADMIN}). A note belongs to several factions, so the list uses the faction of the session
 * and the pages of one note accept an optional {@code faction} parameter that must be one of its factions.
 */
@Controller
@RequiredArgsConstructor
public class NotePagesController {
    /** The list of the notes. */
    static final String LIST_PATH = Frame.NOTES_TO_OPERATIVES;
    private static final String DETAIL = LIST_PATH + "/{id:[0-9a-fA-F-]{36}}";
    private static final String NEW = LIST_PATH + "/new";
    private static final String VIEW_DETAIL = "dcis/pages/noteDetail";
    private static final String VIEW_FORM = "dcis/pages/noteForm";
    /** The inputs of the form by the names of the fields (A11Y-16). */
    private static final Map<String, String> FIELD_IDS = Map.of("name", "f-name", "factions", "f-factions",
            "description", "f-description", "internalNote", "f-internal", "ced", "f-ced", "publishDate", "f-publish",
            "start", "f-start", "period", "f-period", "imageUrl", "f-image-url", "historyEntry", "f-history-entry");

    private final NoteToOperativesQuery query;
    private final NoteToOperativesCommand command;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final NoteViewMapper notes;
    private final ReportViewMapper reports;
    private final MessageLocalizer t;
    private final ImageFields imageFields;

    /**
     * @param q              the text searched in the name.
     * @param includeDeleted whether deleted notes are listed (ADMIN, JUDGE, and ORGA only).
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
            @RequestParam(required = false) final String q,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        NoteToOperativesFilter filter = new NoteToOperativesFilter(blankToNull(q), includeDeleted);
        var found = query.search(faction, filter, new PageRequest(Math.max(page, 1) - 1, NoteViewMapper.PAGE_SIZE),
                caller);
        model.addAttribute("view", notes.list(views.frame(request, caller, faction), filter, caller, found));
        HtmxRequests.vary(response);
        return HtmxRequests.partial(htmx, request) ? "dcis/fragments/noteResults" : "dcis/pages/noteList";
    }

    /**
     * @param id             the id of the note.
     * @param faction        the faction named by the request, if any; the note must be assigned to it.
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
        NoteToOperatives note = require(id, faction, caller);
        return detail(note, caller, List.of(), request, model);
    }

    /**
     * The Reports tab: every report that answers the note and that the reader may see, as tiles without image.
     *
     * @param id             the id of the note.
     * @param faction        the faction named by the request, if any.
     * @param includeDeleted whether deleted reports are listed: managers see all, commanders their own.
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment of the tab.
     */
    @GetMapping(DETAIL + "/reports")
    public String reports(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        NoteToOperatives note = require(id, faction, caller);
        var found = query.reportsOfNote(note.getId(), faction, includeDeleted,
                new PageRequest(Math.max(page, 1) - 1, NoteViewMapper.PAGE_SIZE), caller);
        model.addAttribute("view", this.reports.noteReports(
                views.frame(request, caller, selection.current(request)),
                request.getContextPath() + LIST_PATH + "/" + id + "/reports", includeDeleted, caller, found));
        return "dcis/fragments/noteReports";
    }

    /**
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to create a note, assigned to the faction of the session.
     * @throws OperativeAccessDeniedException if the user is neither ORGA nor ADMIN.
     */
    @GetMapping(NEW)
    public String newForm(
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = managing(authentication);
        String faction = selection.current(request);
        model.addAttribute("view", notes.form(views.frame(request, caller, faction), null, null,
                query.newNote(faction), List.of()));
        return VIEW_FORM;
    }

    /**
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the new note, or the form with the errors.
     */
    @PostMapping(NEW)
    public String create(
            @ModelAttribute final NoteFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        NoteToOperatives draft = query.newNote(faction);
        return submit(null, draft, input, caller, request, response, model, (changes, entry) ->
                command.create(changes, entry, caller));
    }

    /**
     * @param id             the id of the note.
     * @param faction        the faction named by the request, if any; the note must be assigned to it.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to edit the note.
     */
    @GetMapping(DETAIL + "/edit")
    public String editForm(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = managing(authentication);
        NoteToOperatives note = require(id, faction, caller);
        model.addAttribute("view", notes.form(views.frame(request, caller, selection.current(request)), note, null,
                null, List.of()));
        return VIEW_FORM;
    }

    /**
     * @param id             the id of the note.
     * @param faction        the faction named by the request, if any; the note must be assigned to it.
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the note, or the form with the errors.
     */
    @PostMapping(DETAIL + "/edit")
    public String edit(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @ModelAttribute final NoteFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        NoteToOperatives stored = require(id, faction, caller);
        return submit(stored, stored, input, caller, request, response, model, (changes, entry) ->
                command.update(faction, id, changes, shown(input), entry, caller));
    }

    /**
     * Assigns the note to further factions; the factions it is assigned to already stay.
     *
     * @param id             the id of the note.
     * @param faction        the faction named by the request, if any.
     * @param factions       the slugs of the factions to add.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the note, or the detail page with the errors.
     */
    @PostMapping(DETAIL + "/factions")
    public String assign(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(name = "factions", required = false) final List<String> factions,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        try {
            command.assignFactions(faction, id, factions == null ? Set.of() : Set.copyOf(factions), caller);
            return redirect(request, LIST_PATH + "/" + id);
        } catch (InvalidNoteToOperativesException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            return detail(require(id, faction, caller), caller,
                    invalid.violationCodes().stream().map(violation -> ViolationMessages.message(violation, t))
                            .toList(), request, model);
        }
    }

    /**
     * @param id             the id of the note.
     * @param faction        the faction named by the request, if any.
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
        command.delete(faction, id, callers.from(authentication));
        return redirect(request, LIST_PATH);
    }

    /**
     * @param id             the id of the note.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the note.
     */
    @PostMapping(DETAIL + "/restore")
    public String restore(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.restore(faction, id, callers.from(authentication));
        return redirect(request, LIST_PATH + "/" + id);
    }

    private String submit(
            final NoteToOperatives stored,
            final NoteToOperatives base,
            final NoteFormInput input,
            final OperativeCaller caller,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model,
            final BiFunction<NoteToOperatives, String, NoteToOperatives> save) {
        List<String> errors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, FIELD_IDS);
        NoteToOperatives.NoteToOperativesBuilder builder = base.toBuilder()
                .name(blankToNull(input.name())).description(blankToNull(input.description()))
                .internalNote(blankToNull(input.internalNote()))
                .ced(Ceds.parse(input.ced(), fieldErrors, t))
                .publishDate(date(input.publishDate(), "publishDate", fieldErrors))
                .start(date(input.start(), "start", fieldErrors))
                .period(period(input.period(), fieldErrors))
                .clearFactions().factions(input.factions() == null ? Set.of() : new LinkedHashSet<>(input.factions()));
        ImageFields.Image image = imageFields.resolve("image", base.getImageUrl(), input.imageUrl(),
                input.imageFile(), input.removesImage(), caller, errors);
        fieldErrors.link(t.text("error.image-invalid"), "f-image-file");
        builder.imageUrl(image.url());
        if (errors.isEmpty()) {
            try {
                NoteToOperatives saved = save.apply(builder.build(), input.historyEntry());
                return redirect(request, LIST_PATH + "/" + saved.getId());
            } catch (InvalidNoteToOperativesException invalid) {
                fieldErrors.addAll(invalid.violationCodes(), t);
            } catch (ConcurrentChangeException changed) {
                errors.add(t.text("nto.error.concurrent"));
                response.setStatus(HttpStatus.CONFLICT.value());
            }
        }
        imageFields.discard(image, caller);
        if (response.getStatus() < HttpStatus.BAD_REQUEST.value()) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        }
        model.addAttribute("view", notes.form(views.frame(request, caller, selection.current(request)), stored,
                input, base, errors));
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return VIEW_FORM;
    }

    private String detail(
            final NoteToOperatives note,
            final OperativeCaller caller,
            final List<String> errors,
            final HttpServletRequest request,
            final Model model) {
        model.addAttribute("view", notes.detail(views.frame(request, caller, selection.current(request)), note,
                caller, errors));
        return VIEW_DETAIL;
    }

    /** A date field ({@code type="date"}): the start of the day (00:00) in the zone of the user (ADR-044). */
    private OffsetDateTime date(final String value, final String field, final FormErrors errors) {
        FormResult<OffsetDateTime> day = notes.time().startOfDay(value);
        if (!day.isValid()) {
            errors.add(field, t.text("nto.error.date-invalid", t.label("field", field)));
        }
        return day.value().orElse(null);
    }

    private Period period(final String value, final FormErrors errors) {
        try {
            return Period.parse(value == null ? "" : value.strip());
        } catch (DateTimeParseException invalid) {
            errors.addAll(List.of(Violation.of("period", Violation.PERIOD)), t);
            return null;
        }
    }

    private NoteToOperatives require(final UUID id, final String faction, final OperativeCaller caller) {
        return query.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new NoteToOperativesNotFoundException(faction, id));
    }

    private OperativeCaller managing(final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        if (!NoteToOperativesVisibility.canManage(caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        return caller;
    }

    /** A missing or malformed publish date matches no note, so the use case refuses the change. */
    private static NoteToOperativesShown shown(final NoteFormInput input) {
        OffsetDateTime publishDate;
        try {
            publishDate = input.shownPublishDate() == null ? null : OffsetDateTime.parse(input.shownPublishDate());
        } catch (DateTimeParseException malformed) {
            publishDate = null;
        }
        return new NoteToOperativesShown(publishDate,
                input.shownFactions() == null ? Set.of() : Set.copyOf(input.shownFactions()));
    }

    private static String blankToNull(final String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static String redirect(final HttpServletRequest request, final String path) {
        request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:" + path;
    }
}
