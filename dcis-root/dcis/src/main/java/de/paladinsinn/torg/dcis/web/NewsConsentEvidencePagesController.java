/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceFilter;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceQuery;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentRepeatCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence;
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
 * The admin page of the evidences of the consents to the naming of operatives in Core Earth News (ADR-041): the search
 * by operative and user profile, the hold on the deletion of an evidence, and the repetition of the events of all
 * consents. The use cases check the role again.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Controller
@RequiredArgsConstructor
public class NewsConsentEvidencePagesController {
    private static final String BASE = Frame.NEWS_CONSENT_EVIDENCE;
    private static final String VIEW = "dcis/pages/newsConsentEvidence";
    private static final Map<String, String> FIELD_IDS = Map.of("operative", "f-operative", "profile", "f-profile");

    private final NewsConsentEvidenceQuery query;
    private final NewsConsentEvidenceCommand command;
    private final NewsConsentRepeatCommand repeats;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper frames;
    private final NewsConsentViewMapper views;
    private final MessageLocalizer t;

    /**
     * @param operative      the id of the operative of the search; empty for every operative.
     * @param profile        the id of the user profile of the search; empty for every profile.
     * @param page           the page, starting at 1.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the page with the evidences.
     */
    @GetMapping(BASE)
    public String list(
            @RequestParam(defaultValue = "") final String operative,
            @RequestParam(defaultValue = "") final String profile,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        if (!OperativeVisibility.canSeeNewsConsentEvidence(caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        List<String> errors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, FIELD_IDS);
        var filter = new NewsConsentEvidenceFilter(id("operative", operative, fieldErrors),
                id("profile", profile, fieldErrors));
        Page<NewsConsentEvidence> found = errors.isEmpty()
                ? query.find(filter, PageSizes.pageRequest(request, page, PageSize.LIST), caller)
                : new Page<>(List.of(), 0, PageSize.LIST.limit(), 0);
        if (!errors.isEmpty()) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        }
        model.addAttribute("view", views.evidence(frames.frame(request, caller, selection.current(request)),
                operative, profile, errors, found));
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return VIEW;
    }

    private UUID id(final String field, final String value, final FormErrors errors) {
        try {
            return value.isBlank() ? null : UUID.fromString(value.strip());
        } catch (IllegalArgumentException malformed) {
            errors.add(field, t.text("news-consent.evidence.no-id", t.text("news-consent.evidence." + field)));
            return null;
        }
    }

    /**
     * Lets the DCIS send the events of all consents again.
     *
     * @param returnTo       the list that the button was used on.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the list.
     */
    @PostMapping(BASE + "/repetition")
    public String repeat(
            @RequestParam(required = false) final String returnTo,
            final Authentication authentication,
            final HttpServletRequest request) {
        repeats.repeatAll(callers.from(authentication));
        return PageSupport.redirect(request, PageSupport.localPath(request, returnTo, BASE));
    }

    /**
     * @param id             the id of the evidence.
     * @param held           whether the deletion is held from now on.
     * @param returnTo       the list that the button was used on.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the list.
     */
    @PostMapping(BASE + "/{id:" + PageSupport.UUID_PATTERN + "}/hold")
    public String hold(
            @PathVariable final UUID id,
            @RequestParam final boolean held,
            @RequestParam(required = false) final String returnTo,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.setHold(id, held, callers.from(authentication));
        return PageSupport.redirect(request, PageSupport.localPath(request, returnTo, BASE));
    }
}
