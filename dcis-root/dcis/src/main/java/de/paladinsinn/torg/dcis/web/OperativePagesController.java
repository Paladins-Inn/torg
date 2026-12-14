/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.OperativeFormInput;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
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

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The server rendered pages of the DCIS (ADR-020, ADR-021, ADR-043): the list and the read-only detail page are
 * public, everything that changes data needs a login (enforced by the security chain and the use cases). The
 * faction (tenant) is the first path segment.
 */
@Controller
@RequiredArgsConstructor
public class OperativePagesController {
    private static final String SLUG = "[a-z0-9-]+";
    private static final String UUID_PATTERN = "[0-9a-fA-F-]{36}";
    private static final String LIST = "/{faction:" + SLUG + "}";
    private static final String DETAIL = "/{faction:" + SLUG + "}/{id:" + UUID_PATTERN + "}";
    private static final String NEW = "/{faction:" + SLUG + "}/new";
    private static final String EDIT = DETAIL + "/edit";
    private static final String VIEW_FORM = "dcis/pages/form";

    private final OperativeQuery query;
    private final OperativeCommand command;
    private final ImageCommand images;
    private final OperativeCallerFactory callers;
    private final Factions factions;
    private final DcisViewMapper views;
    private final MessageLocalizer t;

    /**
     * The root leads to a faction: the default one, or the one chosen with the faction select box of the sidebar.
     *
     * @param faction the chosen faction, if any.
     * @param to      {@code new} to continue at the registration page of that faction.
     * @param request the request.
     * @return a redirect to the faction.
     */
    @GetMapping("/")
    public String root(
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String to,
            final HttpServletRequest request) {
        String target = faction == null ? factions.defaultFaction() : factions.require(faction);
        return redirect(request, "/" + target + "/" + ("new".equals(to) ? "new" : ""));
    }

    /**
     * @param faction        the faction (tenant).
     * @param q              text searched in the name.
     * @param cosm           the cosm slug.
     * @param clearance      the clearance level.
     * @param includeRetired whether retired operatives are listed.
     * @param page           the page, starting at 1.
     * @param htmx           set by HTMX requests, which only need the result fragment.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the list page or, for HTMX, the result fragment.
     */
    @GetMapping({LIST, LIST + "/"})
    public String list(
            @PathVariable final String faction,
            @RequestParam(required = false) final String q,
            @RequestParam(required = false) final String cosm,
            @RequestParam(required = false) final String clearance,
            @RequestParam(defaultValue = "false") final boolean includeRetired,
            @RequestParam(defaultValue = "1") final int page,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        factions.require(faction);
        OperativeFilter filter = new OperativeFilter(blankToNull(q), blankToNull(cosm), level(clearance),
                includeRetired);
        var found = query.search(faction, filter, new PageRequest(Math.max(page, 1) - 1, DcisViewMapper.PAGE_SIZE));
        model.addAttribute("view", views.list(
                views.frame(request, callers.from(authentication), faction), filter, found));
        response.addHeader(HttpHeaders.VARY, "HX-Request");
        return htmx == null ? "dcis/pages/list" : "dcis/fragments/results";
    }

    /**
     * @param faction        the faction (tenant).
     * @param id             the operative id.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the read-only detail page.
     */
    @GetMapping(DETAIL)
    public String detail(
            @PathVariable final String faction,
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        model.addAttribute("view", views.detail(views.frame(request, caller, faction), require(faction, id), caller));
        return "dcis/pages/detail";
    }

    /**
     * @param faction        the faction (tenant).
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to register a new operative.
     */
    @GetMapping(NEW)
    public String newForm(
            @PathVariable final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        factions.require(faction);
        OperativeCaller caller = callers.from(authentication);
        model.addAttribute("view", views.form(views.frame(request, caller, faction), null, null, caller, List.of()));
        return VIEW_FORM;
    }

    /**
     * @param faction        the faction (tenant).
     * @param input          the submitted fields.
     * @param file           the uploaded portrait, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the new operative, or the form with the errors.
     * @throws IOException if the upload can not be read.
     */
    @PostMapping(NEW)
    public String create(
            @PathVariable final String faction,
            @ModelAttribute final OperativeFormInput input,
            @RequestParam(name = "portraitFile", required = false) final MultipartFile file,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) throws IOException {
        factions.require(faction);
        OperativeCaller caller = callers.from(authentication);
        return submit(faction, query.newOperative(faction, caller.name()), true, input, file, caller, request,
                response, model);
    }

    /**
     * @param faction        the faction (tenant).
     * @param id             the operative id.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to edit the operative.
     */
    @GetMapping(EDIT)
    public String editForm(
            @PathVariable final String faction,
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Operative operative = require(faction, id);
        if (!OperativeVisibility.canEdit(operative, caller)) {
            throw new OperativeAccessDeniedException(caller.name(), id);
        }
        model.addAttribute("view", views.form(views.frame(request, caller, faction), operative, null, caller,
                List.of()));
        return VIEW_FORM;
    }

    /**
     * @param faction        the faction (tenant).
     * @param id             the operative id.
     * @param input          the submitted fields.
     * @param file           the uploaded portrait, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the operative, or the form with the errors.
     * @throws IOException if the upload can not be read.
     */
    @PostMapping(EDIT)
    public String edit(
            @PathVariable final String faction,
            @PathVariable final UUID id,
            @ModelAttribute final OperativeFormInput input,
            @RequestParam(name = "portraitFile", required = false) final MultipartFile file,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) throws IOException {
        // Saving an id that exists nowhere would create an operative, so the target has to exist first.
        return submit(faction, require(faction, id), false, input, file, callers.from(authentication), request,
                response, model);
    }

    /**
     * @param faction        the faction (tenant).
     * @param id             the operative id.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the operative.
     */
    @PostMapping(DETAIL + "/retire")
    public String retire(
            @PathVariable final String faction,
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        factions.require(faction);
        command.retire(faction, id, callers.from(authentication));
        return redirect(request, "/" + faction + "/" + id);
    }

    /**
     * @param faction        the faction (tenant).
     * @param id             the operative id.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the operative.
     */
    @PostMapping(DETAIL + "/pseudonymize")
    public String pseudonymize(
            @PathVariable final String faction,
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        factions.require(faction);
        command.pseudonymize(faction, id, callers.from(authentication));
        return redirect(request, "/" + faction + "/" + id);
    }

    private String submit(
            final String faction,
            final Operative base,
            final boolean create,
            final OperativeFormInput input,
            final MultipartFile file,
            final OperativeCaller caller,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) throws IOException {
        List<String> errors = new ArrayList<>();
        Operative.OperativeBuilder builder = base.toBuilder()
                .name(blankToNull(input.name()))
                .occupation(blankToNull(input.occupation()))
                .description(blankToNull(input.description()));
        if (blankToNull(input.cosm()) != null) {
            builder.cosm(input.cosm());
        }
        if (caller.isPrivileged()) {
            builder.notes(blankToNull(input.notes()));
            if (blankToNull(input.xp()) != null) {
                parseXp(input.xp(), errors, builder);
            }
        }

        UUID uploaded = null;
        builder.portraitUrl(blankToNull(input.portraitUrl()));
        if (file != null && !file.isEmpty()) {
            try {
                uploaded = images.upload(file.getBytes(), new ImageCaller(caller.name(), caller.isPrivileged())).getId();
                builder.portraitUrl(ImageUrls.urlOf(uploaded));
            } catch (InvalidImageException invalid) {
                errors.add(t.text("error.image-invalid"));
            }
        }

        if (errors.isEmpty()) {
            try {
                Operative saved = command.save(faction, builder.build(), caller);
                return redirect(request, "/" + faction + "/" + saved.getId());
            } catch (InvalidOperativeException invalid) {
                invalid.violationCodes().forEach(violation -> errors.add(ViolationMessages.message(violation, t)));
            }
        }

        if (uploaded != null) {
            images.delete(uploaded, new ImageCaller(caller.name(), caller.isPrivileged()));
        }
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        model.addAttribute("view", views.form(views.frame(request, caller, faction), create ? null : base, input,
                caller, errors));
        return VIEW_FORM;
    }

    private void parseXp(final String text, final List<String> errors, final Operative.OperativeBuilder builder) {
        try {
            long xp = Long.parseLong(text.trim());
            if (xp < 0) {
                throw new NumberFormatException(text);
            }
            builder.xp(xp);
        } catch (NumberFormatException invalid) {
            errors.add(t.text("error.xp-invalid"));
        }
    }

    private Operative require(final String faction, final UUID id) {
        factions.require(faction);
        return query.findById(faction, id).orElseThrow(() -> new OperativeNotFoundException(faction, id));
    }

    private static ClearanceLevel level(final String clearance) {
        try {
            return blankToNull(clearance) == null ? null : ClearanceLevel.fromDb(clearance);
        } catch (IllegalArgumentException unknown) {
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
