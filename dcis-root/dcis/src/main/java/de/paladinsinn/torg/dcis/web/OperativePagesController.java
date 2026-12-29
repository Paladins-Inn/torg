/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativePseudonymizedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.OperativeFormInput;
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
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The server rendered pages of the DCIS (ADR-020, ADR-021, ADR-043): the list and the read-only detail page are
 * public, everything that changes data needs a login (enforced by the security chain and the use cases). The faction
 * (tenant) is never part of a URL: list, search, and registration use the faction selected in the session, the pages of
 * one operative use the faction of the operative. A request that names another faction ({@code faction} parameter)
 * gets the same 404 as for a missing operative.
 */
@Controller
@RequiredArgsConstructor
public class OperativePagesController {
    private static final String UUID_PATTERN = "[0-9a-fA-F-]{36}";
    private static final String LIST = Frame.OPERATIVES;
    private static final String DETAIL = LIST + "/{id:" + UUID_PATTERN + "}";
    private static final String NEW = LIST + "/new";
    private static final String EDIT = DETAIL + "/edit";
    private static final String VIEW_FORM = "dcis/pages/form";
    /** The model attribute of the factions that a new operative can join. */
    private static final String FACTIONS = "factions";
    /** The inputs of the form by the names of the fields (A11Y-16); the view itself carries the error of the name. */
    private static final Map<String, String> FIELD_IDS = Map.of("cosm", "f-cosm", "occupation", "f-occupation",
            "xp", "f-xp", "description", "f-description", "notes", "f-notes", "portraitUrl", "f-portrait-url",
            "historyEntry", "f-history-entry");

    private final OperativeQuery query;
    private final OperativeCommand command;
    private final ImageFields imageFields;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final NewsConsentViewMapper newsConsents;
    private final MessageLocalizer t;

    /**
     * Stores the faction chosen with the select box of the sidebar in the session. The request is public and needs no
     * CSRF token: it changes no data, only the faction the session shows (ADR-043).
     *
     * @param faction  the chosen faction.
     * @param returnTo the page that the select box was used on; the user stays on it. Only a path of this application
     *                 counts, otherwise the list of the operatives is shown.
     * @param request  the request.
     * @return a redirect to the page the user came from, which now shows the chosen faction; for the page of one object
     *         of the old faction, a redirect to the list of its type.
     * @throws RejectedFormException if a browser sent the request on behalf of another site.
     */
    @PostMapping("/faction")
    public String selectFaction(
            @RequestParam final String faction,
            @RequestParam(required = false) final String returnTo,
            final HttpServletRequest request) {
        // Without CSRF token, the origin of the request protects the session against other sites.
        if (CrossSiteRequests.isCrossSite(request)) {
            throw new RejectedFormException(RejectedFormException.Reason.CROSS_SITE);
        }
        selection.select(request, faction);
        // The page of one object of the old faction would answer 404 now, so it gives way to the list of its type.
        return redirect(request, FactionSwitchTargets.targetOf(PageSupport.localPath(request, returnTo, LIST)));
    }

    /**
     * @param q              text searched in the name.
     * @param cosm           the cosm slug.
     * @param clearance      the clearance level.
     * @param includeDeleted whether retired operatives are listed; open to every caller (ADR-041).
     * @param page           the page, starting at 1.
     * @param htmx           set by HTMX requests, which only need the result fragment, unless they restore the history.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the list page or, for HTMX, the result fragment.
     */
    @GetMapping({LIST, LIST + "/"})
    public String list(
            @RequestParam(required = false) final String q,
            @RequestParam(required = false) final String cosm,
            @RequestParam(required = false) final String clearance,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        String faction = selection.current(request);
        OperativeFilter filter = new OperativeFilter(blankToNull(q), blankToNull(cosm), level(clearance),
                includeDeleted);
        var found = query.search(faction, filter, new PageRequest(Math.max(page, 1) - 1, DcisViewMapper.PAGE_SIZE));
        model.addAttribute("view", views.list(
                views.frame(request, callers.from(authentication), faction), filter, found));
        HtmxRequests.vary(response);
        return HtmxRequests.partial(htmx, request) ? "dcis/fragments/results" : "dcis/pages/list";
    }

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the read-only detail page.
     */
    @GetMapping(DETAIL)
    public String detail(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Operative operative = require(id, faction);
        Frame frame = views.frame(request, caller, operative.getFaction());
        model.addAttribute("view", views.detail(frame, operative, caller));
        // A section of its own next to the view: only for those who see the owner (ADR-041).
        model.addAttribute("newsConsent", newsConsents.section(frame, operative, caller));
        return "dcis/pages/detail";
    }

    /**
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to register a new operative; it presets the default faction, not the one selected in the session.
     */
    @GetMapping(NEW)
    public String newForm(
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        model.addAttribute("view", views.form(views.frame(request, caller, selection.current(request)), null, null,
                caller, List.of()));
        model.addAttribute(FACTIONS, views.factionChoices(null));
        return VIEW_FORM;
    }

    /**
     * Registers a new operative in the chosen faction; the faction can not be changed later (ADR-043).
     *
     * @param faction        the chosen faction; {@code null} or blank for the default faction.
     * @param input          the submitted fields.
     * @param file           the uploaded portrait, if any.
     * @param remove         whether the user removes the portrait.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the new operative, or the form with the errors.
     */
    @PostMapping(NEW)
    public String create(
            @RequestParam(required = false) final String faction,
            @ModelAttribute final OperativeFormInput input,
            @RequestParam(name = "portraitFile", required = false) final MultipartFile file,
            @RequestParam(name = "portraitRemove", defaultValue = "false") final boolean remove,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        String tenant = selection.chosen(blankToNull(faction));
        OperativeCaller caller = callers.from(authentication);
        return submit(tenant, query.newOperative(tenant, caller.profileId()), true, input, file, remove, caller,
                request, response, model);
    }

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to edit the operative.
     */
    @GetMapping(EDIT)
    public String editForm(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Operative operative = require(id, faction);
        if (!OperativeVisibility.canEdit(operative, caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        if (operative.isFrozen()) {
            // Saving the form would be refused: a pseudonymized, retired operative must be reactivated first (ADR-041).
            throw new OperativePseudonymizedException(operative.getFaction(), id);
        }
        model.addAttribute("view", views.form(views.frame(request, caller, operative.getFaction()), operative, null,
                caller, List.of()));
        return VIEW_FORM;
    }

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param input          the submitted fields.
     * @param file           the uploaded portrait, if any.
     * @param remove         whether the user removes the portrait.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the operative, or the form with the errors.
     */
    @PostMapping(EDIT)
    public String edit(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @ModelAttribute final OperativeFormInput input,
            @RequestParam(name = "portraitFile", required = false) final MultipartFile file,
            @RequestParam(name = "portraitRemove", defaultValue = "false") final boolean remove,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        // Saving an id that exists nowhere would create an operative, so the target has to exist first.
        Operative stored = require(id, faction);
        return submit(stored.getFaction(), stored, false, input, file, remove, callers.from(authentication),
                request, response, model);
    }

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the operative.
     */
    @PostMapping(DETAIL + "/retire")
    public String retire(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.retire(require(id, faction).getFaction(), id, callers.from(authentication));
        return redirect(request, LIST + "/" + id);
    }

    /**
     * Reactivates a retired operative; the detail page that the redirect leads to shows the status.
     *
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the operative.
     */
    @PostMapping(DETAIL + "/reactivate")
    public String reactivate(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.reactivate(require(id, faction).getFaction(), id, callers.from(authentication));
        return redirect(request, LIST + "/" + id);
    }

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the operative.
     */
    @PostMapping(DETAIL + "/pseudonymize")
    public String pseudonymize(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.pseudonymize(require(id, faction).getFaction(), id, callers.from(authentication));
        return redirect(request, LIST + "/" + id);
    }

    private String submit(
            final String faction,
            final Operative base,
            final boolean create,
            final OperativeFormInput input,
            final MultipartFile file,
            final boolean remove,
            final OperativeCaller caller,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        List<String> errors = new ArrayList<>();
        List<String> nameErrors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, FIELD_IDS);
        Operative.OperativeBuilder builder = base.toBuilder()
                // The version the form was opened with, not the one just read: the use case refuses an older one
                // (to-do 37). Without one, the use case compares the state it reads itself.
                .version(create ? null : version(input.version()))
                .name(blankToNull(input.name()))
                .occupation(blankToNull(input.occupation()))
                .description(blankToNull(input.description()));
        if (blankToNull(input.cosm()) != null) {
            builder.cosm(input.cosm());
        }
        if (caller.isPrivileged()) {
            builder.notes(blankToNull(input.notes()));
            if (blankToNull(input.xp()) != null) {
                parseXp(input.xp(), fieldErrors, builder);
            }
        }

        ImageFields.Image portrait = imageFields.resolve("portrait", base.getPortraitUrl(), input.portraitUrl(), file,
                remove, caller, errors);
        fieldErrors.link(t.text("error.image-invalid"), "f-portrait-file");
        builder.portraitUrl(portrait.url());

        if (errors.isEmpty()) {
            try {
                Operative saved = command.save(faction, builder.build(), input.historyEntry(), caller);
                return redirect(request, LIST + "/" + saved.getId());
            } catch (InvalidOperativeException invalid) {
                invalid.violationCodes().forEach(violation -> {
                    String message = ViolationMessages.message(violation, t);
                    fieldErrors.add(violation.field(), message);
                    if ("name".equals(violation.field())) {
                        nameErrors.add(message);
                    }
                });
            }
        }

        imageFields.discard(portrait, caller);
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        model.addAttribute("view", views.form(views.frame(request, caller, create ? selection.current(request) : faction),
                create ? null : base, input, caller, errors,
                nameErrors.isEmpty() ? null : String.join(" ", nameErrors)));
        if (create) {
            model.addAttribute(FACTIONS, views.factionChoices(faction));
        }
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return VIEW_FORM;
    }

    private void parseXp(final String text, final FormErrors errors, final Operative.OperativeBuilder builder) {
        try {
            long xp = Long.parseLong(text.trim());
            if (xp < 0) {
                throw new NumberFormatException(text);
            }
            builder.xp(xp);
        } catch (NumberFormatException invalid) {
            errors.add("xp", t.text("error.xp-invalid"));
        }
    }

    private Operative require(final UUID id, final String faction) {
        return query.findByIdForRequest(id, faction).orElseThrow(() -> new OperativeNotFoundException(faction, id));
    }

    private static ClearanceLevel level(final String clearance) {
        try {
            return blankToNull(clearance) == null ? null : ClearanceLevel.fromDb(clearance);
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }

    private static Integer version(final String version) {
        try {
            return blankToNull(version) == null ? null : Integer.valueOf(version.strip());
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
