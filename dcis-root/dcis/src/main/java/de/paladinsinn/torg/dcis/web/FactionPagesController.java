/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionSlug;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The faction pages of the UI (ADR-043): the list and the read-only detail page are public. The Torg Codex leads the
 * factions, so the only form changes the XP balance. A faction is addressed by its UUID or by its slug on the same
 * path: two methods per page, told apart by the regular expressions of {@link FactionSlug}, so a UUID that begins with
 * a letter never reaches the slug method.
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
    private static final String VIEW_DETAIL = "dcis/pages/factionDetail";

    private final FactionQuery query;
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
     * Sets the XP balance of the faction (ADR-062): JUDGE, ORGA, and ADMIN; the use case checks the role, the range,
     * and the expected balance, and writes the history entry of the faction.
     *
     * @param slug           the slug of the faction.
     * @param balance        the new balance.
     * @param expectedBalance the balance that the page showed; a second submit is refused.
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
            @RequestParam(required = false) final Integer expectedBalance,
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
            xpCommand.change(slug, value, expectedBalance, historyEntry, caller);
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

    private Frame frame(final HttpServletRequest request, final OperativeCaller caller) {
        return views.frame(request, caller, selection.current(request));
    }

    private Faction requireById(final UUID id) {
        return query.findById(id).orElseThrow(() -> new FactionNotFoundException(id));
    }

    private Faction requireBySlug(final String slug) {
        return query.findBySlug(slug).orElseThrow(() -> new FactionNotFoundException(slug));
    }

    private static String redirect(final HttpServletRequest request, final String path) {
        request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:" + path;
    }
}
