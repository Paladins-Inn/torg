/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationCommand;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationJudgeConflictException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationShown;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationSubjectNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationVisibility;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.InvalidArbitrationException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.ArbitrationFormInput;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Notice;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The arbitration pages of the UI (ADR-060): the list, the detail page, the start form that the buttons "Request
 * arbitration" open, the edit form, the judgment, the deletion and the restoration, the manual assignment of the judge,
 * and the arbitration-blocklist. Arbitrations are global, so the faction of the session does not filter them
 * (ADR-043). The use cases decide every request ({@link ArbitrationVisibility}): an arbitration that the user may not
 * see answers like a missing one, and a change that the user may not make answers 403. The results of the changes are
 * toasts (ADR-024); a conflict names no reason.
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class ArbitrationPagesController {
    /** The list of the arbitrations. */
    static final String LIST_PATH = Frame.ARBITRATIONS;
    /** The start form of a new arbitration. */
    static final String NEW = LIST_PATH + "/new";
    /** One arbitration by its id. */
    static final String BY_ID = LIST_PATH + "/{id:" + PageSupport.UUID_PATTERN + "}";
    /** The most user profiles that the choice of the judge and of a new party offers. */
    static final int PROFILE_CHOICES = 500;
    private static final String VIEW_LIST = "dcis/pages/arbitrationList";
    private static final String VIEW_RESULTS = "dcis/fragments/arbitrationResults";
    private static final String VIEW_DETAIL = "dcis/pages/arbitrationDetail";
    private static final String VIEW_FORM = "dcis/pages/arbitrationForm";
    private static final String MODEL_VIEW = "view";

    private final ArbitrationQuery query;
    private final ArbitrationCommand command;
    private final UserProfileQuery profiles;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final ArbitrationViewMapper arbitrations;

    /**
     * @param includeConcluded whether concluded arbitrations are listed too.
     * @param includeDeleted   whether deleted arbitrations are listed too ({@code ADMIN}, {@code JUDGE}, and
     *                         {@code ORGA} only, ADR-007).
     * @param view             {@code tiles} for tiles, a table otherwise.
     * @param page             the page, starting at 1.
     * @param htmx             set by HTMX requests, which only need the result fragment, unless they restore the
     *                         history.
     * @param authentication   the signed in user.
     * @param request          the request.
     * @param response         the response.
     * @param model            the model.
     * @return the list page or, for HTMX, the result fragment.
     */
    @GetMapping({LIST_PATH, LIST_PATH + "/"})
    public String list(
            @RequestParam(defaultValue = "false") final boolean includeConcluded,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(required = false) final String view,
            @RequestParam(defaultValue = "1") final int page,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        ArbitrationFilter filter = new ArbitrationFilter(includeConcluded, includeDeleted);
        var found = query.search(filter, PageSizes.pageRequest(request, page, PageSize.LIST), caller);
        model.addAttribute(MODEL_VIEW, arbitrations.list(frame(request, caller), filter, "tiles".equals(view), found,
                caller));
        HtmxRequests.vary(response);
        return HtmxRequests.partial(htmx, request) ? VIEW_RESULTS : VIEW_LIST;
    }

    /**
     * @param id             the id of the arbitration.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the detail page.
     */
    @GetMapping(BY_ID)
    public String detail(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        model.addAttribute(MODEL_VIEW, detailView(find(id, caller), caller, request, null, null));
        return VIEW_DETAIL;
    }

    /**
     * The target of the buttons "Request arbitration": the form of a new arbitration about the subject. A subject that
     * does not exist, and one that the user may not challenge, answer alike as not found.
     *
     * @param type           the type of the subject.
     * @param id             the id of the subject.
     * @param first          one user of a challenged blocklist entry.
     * @param second         the other user of a challenged blocklist entry.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the start form.
     */
    @GetMapping(NEW)
    public String newForm(
            @RequestParam(required = false) final String type,
            @RequestParam(required = false) final String id,
            @RequestParam(required = false) final String first,
            @RequestParam(required = false) final String second,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        ArbitrationSubject subject = ArbitrationViewMapper.subjectOf(type, id, first, second)
                .filter(candidate -> query.mayStart(candidate, caller))
                .orElseThrow(() -> unknownSubject(type, id));
        model.addAttribute(MODEL_VIEW, arbitrations.startForm(frame(request, caller), subject, null, null));
        return VIEW_FORM;
    }

    /**
     * Starts the arbitration; the use case derives the parties from the subject and assigns the judge.
     *
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the new arbitration with a toast, or the form with the errors.
     */
    @PostMapping(NEW)
    public String create(
            @ModelAttribute final ArbitrationFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        ArbitrationSubject subject = ArbitrationViewMapper.subjectOf(input.type(), input.subject(), input.first(),
                input.second()).orElseThrow(() -> unknownSubject(input.type(), input.subject()));
        try {
            Arbitration created = command.create(ArbitrationViewMapper.draft(input, subject), input.historyEntry(),
                    caller);
            return PageSupport.redirect(request, LIST_PATH + "/" + created.getId());
        } catch (InvalidArbitrationException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute(MODEL_VIEW, arbitrations.startForm(frame(request, caller), subject, input, invalid));
            model.addAttribute(FormErrors.ATTRIBUTE, arbitrations.fieldErrors(invalid));
            return VIEW_FORM;
        }
    }

    /**
     * @param id             the id of the arbitration.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the edit form: name, claim, and parties.
     */
    @GetMapping(BY_ID + "/edit")
    public String editForm(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Arbitration stored = editable(id, caller);
        model.addAttribute(MODEL_VIEW, arbitrations.editForm(frame(request, caller), stored, candidates(caller), null,
                null));
        return VIEW_FORM;
    }

    /**
     * Changes name, claim, and parties; the last save wins. An arbitration that was concluded meanwhile leads back to
     * the detail page with a toast.
     *
     * @param id             the id of the arbitration.
     * @param input          the submitted fields with the judgment that the form showed.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the arbitration with a toast, or the form with the errors.
     */
    @PostMapping(BY_ID + "/edit")
    public String edit(
            @PathVariable final UUID id,
            @ModelAttribute final ArbitrationFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Arbitration stored = find(id, caller);
        try {
            command.update(id, ArbitrationViewMapper.changes(input, stored), ArbitrationViewMapper.shown(input),
                    input.historyEntry(), caller);
            return saved(request, id);
        } catch (InvalidArbitrationException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute(MODEL_VIEW, arbitrations.editForm(frame(request, caller), stored, candidates(caller),
                    input, invalid));
            model.addAttribute(FormErrors.ATTRIBUTE, arbitrations.fieldErrors(invalid));
            return VIEW_FORM;
        } catch (ConcurrentChangeException changed) {
            return conflict(request, id);
        }
    }

    /**
     * Records the judgment; the arbitration is concluded afterwards.
     *
     * @param id             the id of the arbitration.
     * @param judgment       the judgment.
     * @param shownClaim     the claim that the page showed.
     * @param shownParties   the parties that the page showed.
     * @param shownJudgment  the judgment that the page showed; blank for an open arbitration.
     * @param historyEntry   the text of the history entry; blank for the default text.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the arbitration with a toast, or the detail page with the errors.
     */
    @PostMapping(BY_ID + "/conclude")
    public String conclude(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String judgment,
            @RequestParam(required = false) final String shownClaim,
            @RequestParam(required = false) final Set<UUID> shownParties,
            @RequestParam(required = false) final String shownJudgment,
            @RequestParam(required = false) final String historyEntry,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        try {
            command.conclude(id, judgment, new ArbitrationShown(shownClaim, shownParties, shownJudgment),
                    PageSupport.blankToNull(historyEntry), caller);
            return saved(request, id);
        } catch (InvalidArbitrationException invalid) {
            return rejected(id, caller, request, response, model, judgment == null ? "" : judgment, invalid);
        } catch (ConcurrentChangeException changed) {
            return conflict(request, id);
        }
    }

    /**
     * Deletes the arbitration after the confirmation of the modal (soft delete, {@code ADMIN} only). An arbitration
     * that does not exist or is deleted already gives the same answer.
     *
     * @param id             the id of the arbitration.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the list with a toast.
     */
    @PostMapping(BY_ID + "/delete")
    public String delete(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.delete(id, callers.from(authentication));
        return PageSupport.redirect(request, LIST_PATH);
    }

    /**
     * Restores the deleted arbitration (preceding judge, {@code ADMIN}).
     *
     * @param id             the id of the arbitration.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the arbitration with a toast.
     */
    @PostMapping(BY_ID + "/restore")
    public String restore(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.restore(id, callers.from(authentication));
        return PageSupport.redirect(request, LIST_PATH + "/" + id);
    }

    /**
     * Makes a judge the preceding judge by hand ({@code ADMIN}). A barred judge leads back to the detail page with a
     * toast that names no reason.
     *
     * @param id             the id of the arbitration.
     * @param judge          the id of the user profile of the judge.
     * @param shownJudge     the preceding judge that the page showed; blank for none.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the arbitration with a toast, or the detail page with the errors.
     */
    @PostMapping(BY_ID + "/judge")
    public String assignJudge(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String judge,
            @RequestParam(required = false) final String shownJudge,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        try {
            command.assignJudge(id, ArbitrationViewMapper.uuid(judge).orElse(null),
                    ArbitrationViewMapper.uuid(shownJudge).orElse(null), caller);
            return saved(request, id);
        } catch (ArbitrationJudgeConflictException barred) {
            return PageSupport.redirect(request, LIST_PATH + "/" + id, Notice.ARBITRATION_JUDGE_CONFLICT);
        } catch (InvalidArbitrationException invalid) {
            return rejected(id, caller, request, response, model, null, invalid);
        } catch (ConcurrentChangeException changed) {
            return conflict(request, id);
        }
    }

    /**
     * Adds a pair of parties to the arbitration-blocklist ({@code JUDGE}, {@code ADMIN}; no judge who is a party).
     *
     * @param id             the id of the arbitration.
     * @param first          one user profile of the pair.
     * @param second         the other user profile of the pair.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the arbitration with a toast, or the detail page with the errors.
     */
    @PostMapping(BY_ID + "/blocklist")
    public String addBlock(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String first,
            @RequestParam(required = false) final String second,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        try {
            command.addBlock(id, ArbitrationViewMapper.uuid(first).orElse(null),
                    ArbitrationViewMapper.uuid(second).orElse(null), caller);
            return saved(request, id);
        } catch (InvalidArbitrationException invalid) {
            return rejected(id, caller, request, response, model, null, invalid);
        }
    }

    /**
     * Removes a pair from the arbitration-blocklist ({@code JUDGE}, {@code ADMIN}; no judge who is a party).
     *
     * @param id             the id of the arbitration.
     * @param first          one user profile of the pair.
     * @param second         the other user profile of the pair.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the arbitration with a toast.
     */
    @PostMapping(BY_ID + "/blocklist/remove")
    public String removeBlock(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String first,
            @RequestParam(required = false) final String second,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.removeBlock(id, ArbitrationViewMapper.uuid(first).orElse(null),
                ArbitrationViewMapper.uuid(second).orElse(null), callers.from(authentication));
        return saved(request, id);
    }

    private String rejected(final UUID id, final OperativeCaller caller, final HttpServletRequest request,
                            final HttpServletResponse response, final Model model, final String judgment,
                            final InvalidArbitrationException invalid) {
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        model.addAttribute(MODEL_VIEW, detailView(find(id, caller), caller, request, judgment,
                arbitrations.errors(invalid)));
        model.addAttribute(FormErrors.ATTRIBUTE, arbitrations.detailFieldErrors(invalid));
        return VIEW_DETAIL;
    }

    private Object detailView(final Arbitration arbitration, final OperativeCaller caller,
                              final HttpServletRequest request, final String judgment, final List<String> errors) {
        List<UserProfile> judges = ArbitrationVisibility.canDeleteOrAssign(caller) && arbitration.isActive()
                ? profiles.list(new UserProfileFilter(UserRole.JUDGE, false), new PageRequest(0, PROFILE_CHOICES),
                caller).content()
                : List.of();
        return arbitrations.detail(frame(request, caller), arbitration, caller, judges,
                subject -> query.mayStart(subject, caller), judgment, errors);
    }

    /** The active user profiles that may become a party; an editor is a judge or an admin and sees all of them. */
    private List<UserProfile> candidates(final OperativeCaller caller) {
        return profiles.list(UserProfileFilter.all(), new PageRequest(0, PROFILE_CHOICES), caller).content();
    }

    /** An arbitration that the user may not see, a deleted one included for a user who may not see those, is unknown. */
    private Arbitration find(final UUID id, final OperativeCaller caller) {
        return query.findById(id, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new ArbitrationNotFoundException(id));
    }

    /** The form is shown to the editors of an arbitration that is not deleted; the use case checks it again. */
    private Arbitration editable(final UUID id, final OperativeCaller caller) {
        Arbitration stored = find(id, caller);
        if (stored.isDeleted() || !ArbitrationVisibility.canEdit(stored, caller)) {
            log.info("Arbitration form refused: the caller may not edit it. arbitration={}, caller={}", id,
                    caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        return stored;
    }

    private static ArbitrationSubjectNotFoundException unknownSubject(final String type, final String id) {
        log.info("Arbitration not started: unknown subject or not involved. type={}, id={}", type, id);
        return new ArbitrationSubjectNotFoundException(null, ArbitrationViewMapper.uuid(id).orElse(null));
    }

    private static String saved(final HttpServletRequest request, final UUID id) {
        return PageSupport.redirect(request, LIST_PATH + "/" + id);
    }

    private static String conflict(final HttpServletRequest request, final UUID id) {
        return PageSupport.redirect(request, LIST_PATH + "/" + id, Notice.ARBITRATION_CONFLICT);
    }

    private Frame frame(final HttpServletRequest request, final OperativeCaller caller) {
        return views.frame(request, caller, selection.current(request));
    }
}
