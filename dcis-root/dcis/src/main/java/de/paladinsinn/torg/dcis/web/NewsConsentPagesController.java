/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentDeclarationChangedException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentGrant;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativePseudonymizedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.domain.model.Operative;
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
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The pages of the consent to the naming of an operative in Core Earth News (ADR-041): the handler reads and confirms
 * the declaration, and the handler or an admin withdraws the consent after a confirmation. The use case checks the
 * rights again when a form is sent. The operative decides the faction; a request that names another faction gets 404.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Controller
@RequiredArgsConstructor
public class NewsConsentPagesController {
    private static final String OPERATIVE = Frame.OPERATIVES + "/{id:" + PageSupport.UUID_PATTERN + "}";
    private static final String CONSENT = OPERATIVE + NewsConsentViewMapper.CONSENT;
    private static final String WITHDRAWAL = OPERATIVE + NewsConsentViewMapper.WITHDRAWAL_PATH;
    private static final String VIEW_CONSENT = "dcis/pages/newsConsent";
    private static final String VIEW_WITHDRAWAL = "dcis/pages/newsConsentWithdrawal";
    /** The inputs of the forms by the names of the fields (A11Y-16). */
    private static final Map<String, String> FIELD_IDS = Map.of(
            "newsConsentConfirmed", "f-confirmed", "newsConsentDeclaration", "f-confirmed",
            "newsConsentRequested", "f-requested");

    private final OperativeQuery operatives;
    private final NewsConsentCommand command;
    private final OperativeCallerFactory callers;
    private final DcisViewMapper frames;
    private final NewsConsentViewMapper views;
    private final MessageLocalizer t;

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param authentication the handler of the operative.
     * @param request        the request.
     * @param model          the model.
     * @return the form with the present declaration; its checkbox is never selected in advance.
     */
    @GetMapping(CONSENT)
    public String form(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Operative operative = require(id, faction);
        if (!OperativeVisibility.canGrantNewsConsent(operative, caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        if (operative.isFrozen()) {
            throw new OperativePseudonymizedException(operative.getFaction(), id);
        }
        model.addAttribute("view", views.form(frame(request, caller, operative), operative, List.of()));
        return VIEW_CONSENT;
    }

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param declaration    the version of the declaration that the form showed.
     * @param language       the language in which the form showed it.
     * @param confirmed      whether the user selected the checkbox.
     * @param authentication the handler of the operative.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the operative, or the form with the errors.
     */
    @PostMapping(CONSENT)
    @SuppressWarnings("java:S107") // the fields of the form and the parts of the request
    public String grant(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String declaration,
            @RequestParam(required = false) final String language,
            @RequestParam(defaultValue = "false") final boolean confirmed,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Operative operative = require(id, faction);
        List<String> errors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, FIELD_IDS);
        try {
            command.grant(operative.getFaction(), id, new NewsConsentGrant(declaration, language, confirmed), caller);
            return PageSupport.redirect(request, Frame.OPERATIVES + "/" + id);
        } catch (InvalidOperativeException invalid) {
            fieldErrors.addAll(invalid.violationCodes(), t);
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        } catch (NewsConsentDeclarationChangedException changed) {
            fieldErrors.add("newsConsentDeclaration", t.text("news-consent.changed"));
            response.setStatus(HttpStatus.CONFLICT.value());
        }
        model.addAttribute("view", views.form(frame(request, caller, operative), operative, errors));
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return VIEW_CONSENT;
    }

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param authentication the handler of the operative or an admin.
     * @param request        the request.
     * @param model          the model.
     * @return the page that asks for a confirmation.
     */
    @GetMapping(WITHDRAWAL)
    public String confirmWithdrawal(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Operative operative = require(id, faction);
        if (!OperativeVisibility.canWithdrawNewsConsent(operative, caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        model.addAttribute("view", views.withdrawal(frame(request, caller, operative), operative, caller, List.of()));
        return VIEW_WITHDRAWAL;
    }

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param requested      whether an admin confirms that the handler requested the withdrawal.
     * @param authentication the handler of the operative or an admin.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the operative, or the page with the errors.
     */
    @PostMapping(WITHDRAWAL)
    public String withdraw(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(defaultValue = "false") final boolean requested,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Operative operative = require(id, faction);
        try {
            command.withdraw(operative.getFaction(), id, requested, caller);
            return PageSupport.redirect(request, Frame.OPERATIVES + "/" + id);
        } catch (InvalidOperativeException invalid) {
            List<String> errors = new ArrayList<>();
            FormErrors fieldErrors = new FormErrors(errors, FIELD_IDS);
            fieldErrors.addAll(invalid.violationCodes(), t);
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute("view", views.withdrawal(frame(request, caller, operative), operative, caller, errors));
            model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
            return VIEW_WITHDRAWAL;
        }
    }

    private Frame frame(final HttpServletRequest request, final OperativeCaller caller, final Operative operative) {
        return frames.frame(request, caller, operative.getFaction());
    }

    private Operative require(final UUID id, final String faction) {
        return operatives.findByIdForRequest(id, faction)
                .orElseThrow(() -> new OperativeNotFoundException(faction, id));
    }
}
