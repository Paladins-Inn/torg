/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.CampaignCommand;
import de.paladinsinn.torg.dcis.application.port.in.CampaignNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import de.paladinsinn.torg.dcis.application.port.in.CampaignRepeatCommand;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChangeQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidCampaignException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.web.model.CampaignFormInput;
import de.paladinsinn.torg.dcis.web.model.CampaignFormView;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The page of the campaign (ADR-062) with its history (ADR-053), for {@code ORGA} and {@code ADMIN} only. There is one
 * campaign, so the page names none, and nothing creates or deletes it.
 */
@Controller
@RequiredArgsConstructor
public class CampaignPagesController {
    private static final String PATH = Frame.CAMPAIGN;
    private static final String HISTORY_PATH = PATH + "/history";
    private static final String VIEW = "dcis/pages/campaign";
    private static final Map<String, String> FIELD_IDS = Map.of("name", "f-name", "shortDescription",
            "f-short-description", "ced", "f-ced", "heroFactions", "f-hero-factions", "villainFactions",
            "f-villain-factions", "historyEntry", "f-history-entry");

    private final CampaignQuery query;
    private final CampaignCommand command;
    private final CampaignRepeatCommand repeats;
    private final HistoryQuery history;
    private final HistoryCommand historyCommand;
    private final HistoryChangeQuery changes;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final Factions factions;
    private final MessageLocalizer t;
    private final UserTime time;

    /**
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the page with the stored values.
     */
    @GetMapping({PATH, PATH + "/"})
    public String show(final Authentication authentication, final HttpServletRequest request, final Model model) {
        OperativeCaller caller = privileged(authentication);
        Campaign campaign = current();
        model.addAttribute("view", view(request, caller, campaign, input(campaign), List.of()));
        return VIEW;
    }

    /**
     * @param input          the submitted values.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the page, or the form with the errors.
     */
    @PostMapping(PATH)
    public String save(@ModelAttribute final CampaignFormInput input, final Authentication authentication,
                       final HttpServletRequest request, final HttpServletResponse response, final Model model) {
        OperativeCaller caller = privileged(authentication);
        List<String> errors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, FIELD_IDS);
        try {
            command.update(Campaign.builder().name(PageSupport.blankToNull(input.name()))
                    .shortDescription(PageSupport.blankToNull(input.shortDescription())).ced(day(input.ced()))
                    .heroFactions(input.heroFactions()).villainFactions(input.villainFactions()).build(),
                    input.historyEntry(), caller);
            return PageSupport.redirect(request, PATH);
        } catch (InvalidCampaignException invalid) {
            fieldErrors.addAll(invalid.violationCodes(), t);
        }
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        model.addAttribute("view", view(request, caller, current(), input, errors));
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return VIEW;
    }

    /**
     * Lets the DCIS send the present state of the campaign and of all data objects with a CED again.
     *
     * @param authentication the signed in user; the use case refuses everybody apart from {@code ADMIN}.
     * @param request        the request.
     * @return a redirect to the page.
     */
    @PostMapping(PATH + "/repetition")
    public String repeat(final Authentication authentication, final HttpServletRequest request) {
        repeats.repeatAll(callers.from(authentication));
        return PageSupport.redirect(request, PATH);
    }

    /**
     * @param type           only entries of this type; unknown values show all types.
     * @param includeDeleted whether deleted entries are listed too.
     * @param page           the page, starting at 1.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the history fragment.
     */
    @GetMapping(HISTORY_PATH)
    public String history(@RequestParam(required = false) final String type,
                          @RequestParam(defaultValue = "false") final boolean includeDeleted,
                          @RequestParam(defaultValue = "1") final int page, final Authentication authentication,
                          final HttpServletRequest request, final Model model) {
        OperativeCaller caller = privileged(authentication);
        return render(request, model, caller, OperativeHistoryPagesController.type(type), includeDeleted, page, null,
                List.of());
    }

    /**
     * @param type           the type of the entry.
     * @param data           the text of the entry.
     * @param htmx           set by HTMX requests; errors keep status 200 then.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the refreshed history fragment.
     */
    @PostMapping(HISTORY_PATH)
    public String addEntry(@RequestParam(required = false) final String type,
                           @RequestParam(required = false) final String data,
                           @RequestHeader(name = "HX-Request", required = false) final String htmx,
                           final Authentication authentication, final HttpServletRequest request,
                           final HttpServletResponse response, final Model model) {
        OperativeCaller caller = privileged(authentication);
        try {
            historyCommand.add(HistoryOwner.of(current()), OperativeHistoryPagesController.type(type), data, caller);
            return render(request, model, caller, null, false, 1, null, List.of());
        } catch (InvalidOperativeException invalid) {
            if (htmx == null) {
                response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            }
            return render(request, model, caller, null, false, 1, data, HistoryErrors.of(invalid.violationCodes(), t));
        }
    }

    /**
     * @param entry          the id of the history entry.
     * @param authentication the signed in user.
     * @param model          the model.
     * @return the fragment with the values before and after the entry (ADR-066).
     */
    @GetMapping(HISTORY_PATH + "/{entry:" + PageSupport.UUID_PATTERN + "}/changes")
    public String changes(@PathVariable final UUID entry, final Authentication authentication, final Model model) {
        OperativeCaller caller = privileged(authentication);
        return HistoryChangesPagesController.render(changes.changes(HistoryOwner.of(current()), entry, caller)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)), t, time, factions, model);
    }

    /**
     * @param exception the missing campaign.
     * @param request   the request.
     * @param response  the response.
     * @return {@code null}: the response leads to the last page with the notification {@code not-found}.
     */
    @ExceptionHandler(CampaignNotFoundException.class)
    public String notFound(final CampaignNotFoundException exception, final HttpServletRequest request,
                           final HttpServletResponse response) {
        return NoticeRedirects.notFound(request, response);
    }

    /**
     * @param exception      the denied access.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the 403 page.
     */
    @ExceptionHandler(OperativeAccessDeniedException.class)
    public String forbidden(final OperativeAccessDeniedException exception, final Authentication authentication,
                            final HttpServletRequest request, final HttpServletResponse response, final Model model) {
        return error(HttpStatus.FORBIDDEN, "error.forbidden.title", "campaign.error.forbidden", authentication, request,
                response, model);
    }

    /**
     * @param exception      the change of another user after the form was opened.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the 409 page "Changed by another user".
     */
    @ExceptionHandler(ConcurrentChangeException.class)
    public String conflict(final ConcurrentChangeException exception, final Authentication authentication,
                           final HttpServletRequest request, final HttpServletResponse response, final Model model) {
        return error(HttpStatus.CONFLICT, "campaign.error.conflict.title", "campaign.error.conflict", authentication,
                request, response, model);
    }

    private String error(final HttpStatus status, final String title, final String text,
                         final Authentication authentication, final HttpServletRequest request,
                         final HttpServletResponse response, final Model model) {
        response.setStatus(status.value());
        Frame frame = frame(request, callers.from(authentication));
        model.addAttribute("view", new de.paladinsinn.torg.dcis.web.model.ErrorView(frame, title, text, frame.homeUrl()));
        return "dcis/pages/error";
    }

    private String render(final HttpServletRequest request, final Model model, final OperativeCaller caller,
                          final HistoryType filter, final boolean includeDeleted, final int page, final String data,
                          final List<HistoryForm.Error> errors) {
        var entries = history.history(HistoryOwner.of(current()), filter, includeDeleted,
                new PageRequest(Math.max(page, 1) - 1, OperativeHistoryPagesController.PAGE_SIZE), caller);
        model.addAttribute("view", views.history(request, request.getContextPath() + HISTORY_PATH, caller, filter,
                includeDeleted, entries, history.allowedTypes(caller), data, errors));
        return HistoryView.VIEW;
    }

    private CampaignFormView view(final HttpServletRequest request, final OperativeCaller caller,
                                  final Campaign campaign, final CampaignFormInput input, final List<String> errors) {
        return new CampaignFormView(frame(request, caller), campaign.getSlug(), t.date(campaign.getModified()), input,
                options(input.heroFactions()), options(input.villainFactions()), errors,
                caller.roles().contains("ADMIN"));
    }

    private CampaignFormInput input(final Campaign campaign) {
        return new CampaignFormInput(campaign.getName(),
                campaign.getShortDescription(), campaign.getCed().toString(), List.copyOf(campaign.getHeroFactions()),
                List.copyOf(campaign.getVillainFactions()),
                history.defaultText(HistoryOwnerType.CAMPAIGN, HistoryAction.MODIFIED));
    }

    private List<Option> options(final Collection<String> selected) {
        var label = factions.labels(t);
        return factions.choices(selected).stream()
                .map(slug -> new Option(slug, label.apply(slug), selected.contains(slug))).toList();
    }

    private Campaign current() {
        return query.current().orElseThrow(CampaignNotFoundException::new);
    }

    private Frame frame(final HttpServletRequest request, final OperativeCaller caller) {
        return views.frame(request, caller, selection.current(request));
    }

    private OperativeCaller privileged(final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        if (!caller.isPrivileged()) {
            throw new OperativeAccessDeniedException(caller.logId(), (UUID) null);
        }
        return caller;
    }

    /** The CED; {@code null} for a missing or malformed one, which the use case refuses. */
    private static LocalDate day(final String value) {
        try {
            return LocalDate.parse(value == null ? "" : value.strip());
        } catch (DateTimeException noDay) {
            return null;
        }
    }
}
