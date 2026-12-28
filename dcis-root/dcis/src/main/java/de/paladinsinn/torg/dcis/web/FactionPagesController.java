/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionSlugTakenException;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionSlug;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.FactionFormInput;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The faction pages of the UI (ADR-043): the list and the read-only detail page are public; creating, editing, and
 * deleting is for {@code ORGA} and {@code ADMIN} only. The security chain demands a login, the use cases check the
 * roles. A faction is addressed by its UUID or by its slug on the same path: two methods per page, told apart by the
 * regular expressions of {@link FactionSlug}, so a UUID that begins with a letter never reaches the slug method.
 */
@Controller
@RequiredArgsConstructor
public class FactionPagesController {
    /** The list of the factions. */
    static final String LIST_PATH = Frame.FACTIONS_PATH;
    /** One faction by its UUID. */
    static final String BY_ID = LIST_PATH + "/{id:" + FactionSlug.UUID_PATTERN + "}";
    /** One faction by its slug; the slug rule excludes the UUID shape and the reserved slug {@code new}. */
    static final String BY_SLUG = LIST_PATH + "/{slug:" + FactionSlug.PATTERN + "}";
    /** The create form; {@code new} is a reserved slug (FactionSlug.RESERVED), so no faction hides this path. */
    private static final String NEW = LIST_PATH + "/new";
    private static final String VIEW_DETAIL = "dcis/pages/factionDetail";
    private static final String VIEW_FORM = "dcis/pages/factionForm";
    /** The inputs of the form by the names of the fields (A11Y-16). */
    private static final Map<String, String> FIELD_IDS = Map.of("slug", "f-slug", "cosm", "f-cosm", "name", "f-name",
            "systemName", "f-system-name", "description", "f-description", "historyEntry", "f-history-entry");

    private final FactionQuery query;
    private final FactionCommand command;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final FactionViewMapper factions;
    private final MessageLocalizer t;
    private final FactionImageViewMapper images;
    private final FactionXpQuery xp;
    private final FactionXpCommand xpCommand;

    /**
     * @param page           the page, starting at 1.
     * @param htmx           set by HTMX requests, which only need the result fragment, unless they restore the history.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the list page or, for HTMX, the result fragment.
     */
    @GetMapping({LIST_PATH, LIST_PATH + "/"})
    public String list(
            @RequestParam(defaultValue = "1") final int page,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        var found = query.list(new PageRequest(Math.max(page, 1) - 1, FactionViewMapper.PAGE_SIZE));
        model.addAttribute("view", factions.list(frame(request, callers.from(authentication)), found, xp.balances()));
        HtmxRequests.vary(response);
        return HtmxRequests.partial(htmx, request) ? "dcis/fragments/factionResults" : "dcis/pages/factionList";
    }

    /**
     * @param id             the id of the faction.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the read-only detail page.
     */
    @GetMapping(BY_ID)
    public String detail(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        return detail(requireById(id), authentication, request, model);
    }

    /**
     * @param slug           the slug of the faction.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the read-only detail page.
     */
    @GetMapping(BY_SLUG)
    public String detailBySlug(
            @PathVariable final String slug,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        return detail(requireBySlug(slug), authentication, request, model);
    }

    /**
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to create a faction.
     * @throws OperativeAccessDeniedException if the user is neither ORGA nor ADMIN.
     */
    @GetMapping(NEW)
    public String newForm(
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = privileged(authentication, null);
        model.addAttribute("view", factions.form(frame(request, caller), null, null, List.of()));
        return VIEW_FORM;
    }

    /**
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the new faction, or the form with the errors.
     */
    @PostMapping(NEW)
    public String create(
            @ModelAttribute final FactionFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Faction faction = Faction.builder().slug(blankToNull(input.slug())).name(blankToNull(input.name()))
                .description(blankToNull(input.description())).cosm(blankToNull(input.cosm()))
                .systemName(blankToNull(input.systemName())).build();
        return submit(null, input, caller, request, response, model,
                () -> command.create(faction, input.historyEntry(), caller));
    }

    /**
     * @param id             the id of the faction.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to edit the faction.
     */
    @GetMapping(BY_ID + "/edit")
    public String editForm(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        return editForm(requireById(id), authentication, request, model);
    }

    /**
     * @param slug           the slug of the faction.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to edit the faction.
     */
    @GetMapping(BY_SLUG + "/edit")
    public String editFormBySlug(
            @PathVariable final String slug,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        return editForm(requireBySlug(slug), authentication, request, model);
    }

    /**
     * Changes name and description; the slug never changes.
     *
     * @param id             the id of the faction.
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the faction, or the form with the errors.
     */
    @PostMapping(BY_ID + "/edit")
    public String edit(
            @PathVariable final UUID id,
            @ModelAttribute final FactionFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        return submit(requireById(id), input, caller, request, response, model,
                () -> command.update(id, input.versionNumber(), blankToNull(input.name()), blankToNull(input.description()),
                        blankToNull(input.systemName()), input.historyEntry(), caller));
    }

    /**
     * Changes name and description; the slug never changes.
     *
     * @param slug           the slug of the faction.
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the faction, or the form with the errors.
     */
    @PostMapping(BY_SLUG + "/edit")
    public String editBySlug(
            @PathVariable final String slug,
            @ModelAttribute final FactionFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        return submit(requireBySlug(slug), input, caller, request, response, model,
                () -> command.updateBySlug(slug, input.versionNumber(), blankToNull(input.name()), blankToNull(input.description()),
                        blankToNull(input.systemName()), input.historyEntry(), caller));
    }

    /**
     * Deletes the faction (soft delete) after the confirmation of the modal.
     *
     * @param id             the id of the faction.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the list.
     */
    @PostMapping(BY_ID + "/delete")
    public String delete(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.delete(id, callers.from(authentication));
        return redirect(request, LIST_PATH);
    }

    /**
     * Deletes the faction (soft delete) after the confirmation of the modal.
     *
     * @param slug           the slug of the faction.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the list.
     */
    @PostMapping(BY_SLUG + "/delete")
    public String deleteBySlug(
            @PathVariable final String slug,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.deleteBySlug(slug, callers.from(authentication));
        return redirect(request, LIST_PATH);
    }

    /**
     * Sets the XP balance of the faction (ADR-062): JUDGE, ORGA, and ADMIN; the use case checks the role, the range,
     * and the version, and writes the history entry of the faction.
     *
     * @param slug           the slug of the faction.
     * @param balance        the new balance.
     * @param version        the version of the XP account the user opened; blank while nothing was booked.
     * @param historyEntry   the text of the history entry.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the faction, or the detail page with the errors.
     */
    @PostMapping(BY_SLUG + "/xp")
    public String changeXp(
            @PathVariable final String slug,
            @RequestParam(required = false) final String balance,
            @RequestParam(required = false) final Integer version,
            @RequestParam(required = false) final String historyEntry,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Faction faction = requireBySlug(slug);
        List<String> errors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors,
                Map.of("balance", "f-xp-balance", "historyEntry", "f-xp-history"));
        try {
            int value = Integer.parseInt(balance == null ? "" : balance.strip());
            xpCommand.change(slug, value, version, historyEntry, caller);
            return redirect(request, LIST_PATH + "/" + slug);
        } catch (NumberFormatException notANumber) {
            fieldErrors.addAll(List.of(Violation.of("balance", Violation.RANGE, 0, FactionXp.MAX_BALANCE)), t);
        } catch (InvalidDecisionPointException invalid) {
            fieldErrors.addAll(invalid.violationCodes(), t);
        }
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        Frame frame = frame(request, caller);
        model.addAttribute("view", factions.detail(frame, faction, caller, xp.balance(slug), balance, errors));
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        model.addAttribute("images", images.images(frame, faction, caller));
        return VIEW_DETAIL;
    }

    private String detail(
            final Faction faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Frame frame = frame(request, caller);
        model.addAttribute("view", factions.detail(frame, faction, caller, xp.balance(faction.getSlug()), null,
                List.of()));
        // The images of the faction (ADR-042): a model attribute of its own, so the detail view stays unchanged.
        model.addAttribute("images", images.images(frame, faction, caller));
        return VIEW_DETAIL;
    }

    private String editForm(
            final Faction faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = privileged(authentication, faction.getId());
        model.addAttribute("view", factions.form(frame(request, caller), faction, null, List.of()));
        return VIEW_FORM;
    }

    private String submit(
            final Faction stored,
            final FactionFormInput input,
            final OperativeCaller caller,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model,
            final Supplier<Faction> save) {
        HttpStatus status;
        List<String> errors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, FIELD_IDS);
        try {
            return redirect(request, LIST_PATH + "/" + save.get().getSlug());
        } catch (InvalidFactionException invalid) {
            status = HttpStatus.UNPROCESSABLE_CONTENT;
            List<String> messages = factions.errors(invalid);
            for (int i = 0; i < messages.size(); i++) {
                fieldErrors.add(invalid.violationCodes().get(i).field(), messages.get(i));
            }
        } catch (FactionSlugTakenException taken) {
            status = HttpStatus.CONFLICT;
            fieldErrors.add("slug", t.text("factions.error.slug-taken", taken.getSlug()));
        }
        response.setStatus(status.value());
        model.addAttribute("view", factions.form(frame(request, caller), stored, input, errors));
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return VIEW_FORM;
    }

    /** The forms are shown to ORGA and ADMIN only; the use cases check the role again when the form is sent. */
    private OperativeCaller privileged(final Authentication authentication, final UUID faction) {
        OperativeCaller caller = callers.from(authentication);
        if (!caller.isPrivileged()) {
            throw new OperativeAccessDeniedException(caller.logId(), faction);
        }
        return caller;
    }

    private Frame frame(final HttpServletRequest request, final OperativeCaller caller) {
        return views.frame(request, caller, selection.current(request));
    }

    private Faction requireById(final UUID id) {
        return query.findById(id).orElseThrow(() -> new FactionNotFoundException(id));
    }

    private Faction requireBySlug(final String slug) {
        return query.findBySlug(slug).orElseThrow(() -> new FactionNotFoundException(slug));
    }

    private static String blankToNull(final String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static String redirect(final HttpServletRequest request, final String path) {
        request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:" + path;
    }
}
