/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingVisibility;
import de.paladinsinn.torg.dcis.application.port.in.DebriefCommand;
import de.paladinsinn.torg.dcis.application.port.in.DebriefFilter;
import de.paladinsinn.torg.dcis.application.port.in.DebriefNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDataException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDebriefException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.DebriefFormInput;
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

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The pages of the debriefs (ADR-020, ADR-021, ADR-043). A debrief belongs to one briefing, is created and changed by
 * its commander or a manager, and carries a success and a description of every confirmed operative. Everything needs a
 * login; the use cases decide who sees and changes what. The faction of the pages is the faction of the briefing.
 */
@Controller
@RequiredArgsConstructor
public class DebriefPagesController {
    private static final String LIST = Frame.DEBRIEFS;
    private static final String DETAIL = LIST + "/{id:" + PageSupport.UUID_PATTERN + "}";
    private static final String BRIEFING = Frame.BRIEFINGS + "/{briefing:" + PageSupport.UUID_PATTERN + "}";
    private static final String VIEW_FORM = "dcis/pages/debriefForm";
    /** The inputs of the form by the names of the fields (A11Y-16). */
    private static final Map<String, String> FIELD_IDS = Map.of("ced", "f-ced", "success", "f-success",
            "description", "f-description", "historyEntry", "f-history-entry");
    /** A field of the debrief of one operative: {@code team[<id>].<field>}. */
    private static final Pattern MEMBER_FIELD = Pattern.compile("team\\[([^\\]]*)\\]\\.(\\w+)");
    private static final String VIEW_DETAIL = "dcis/pages/debriefDetail";
    private static final String SUCCESS_PREFIX = "success.";
    private static final String DESCRIPTION_PREFIX = "description.";

    private final DebriefQuery debriefs;
    private final DebriefCommand command;
    private final BriefingQuery briefings;
    private final MissionQuery missions;
    private final OperativeQuery operatives;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final BriefingViewMapper mapper;
    private final MessageLocalizer t;

    /**
     * @param includeDeleted whether deleted debriefs are listed; ORGA, JUDGE, and ADMIN only.
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the list page.
     */
    @GetMapping({LIST, LIST + "/"})
    public String list(
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        var found = debriefs.search(faction, new DebriefFilter(null, includeDeleted),
                PageSupport.pageRequest(page, BriefingViewMapper.PAGE_SIZE), caller);
        Map<UUID, Briefing> byId = new HashMap<>();
        Map<UUID, String> names = new HashMap<>();
        found.content().forEach(debrief -> briefings
                .findByIdForRequest(debrief.getBriefing(), null, DeletedEntries.mayInclude(caller), caller)
                .ifPresent(briefing -> {
                    byId.put(debrief.getBriefing(), briefing);
                    missionName(briefing, caller).ifPresent(name -> names.put(briefing.getMission(), name));
                }));
        model.addAttribute("view", mapper.debriefList(views.frame(request, caller, faction), includeDeleted, caller,
                found, byId, names));
        return "dcis/pages/debriefList";
    }

    /**
     * @param id             the debrief id.
     * @param faction        the faction named by the request, if any; it must be the faction of the debrief.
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
        renderDetail(request, model, require(id, faction, caller), faction, caller, List.of());
        return VIEW_DETAIL;
    }

    /**
     * @param briefing       the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to create the debrief of the briefing.
     */
    @GetMapping(BRIEFING + "/debrief/new")
    public String newForm(
            @PathVariable final UUID briefing,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Briefing stored = requireEditable(briefing, faction, caller);
        model.addAttribute("view", mapper.debriefForm(views.frame(request, caller, stored.getFaction()), stored,
                missionName(stored, caller).orElse(null), null, null, confirmed(stored, faction, caller),
                List.of()));
        return VIEW_FORM;
    }

    /**
     * @param briefing       the briefing id.
     * @param faction        the faction named by the request, if any.
     * @param params         the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the new debrief, or the form with the errors.
     */
    @PostMapping(BRIEFING + "/debrief/new")
    public String create(
            @PathVariable final UUID briefing,
            @RequestParam(required = false) final String faction,
            @RequestParam final Map<String, String> params,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Briefing stored = requireEditable(briefing, faction, caller);
        DebriefFormInput input = input(params);
        List<ParticipantTile> team = confirmed(stored, faction, caller);
        try {
            Debrief saved = command.create(faction, briefing, build(input, team), input.historyEntry(), caller);
            return PageSupport.redirect(request, LIST + "/" + saved.getId());
        } catch (InvalidDataException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute("view", mapper.debriefForm(views.frame(request, caller, stored.getFaction()), stored,
                    missionName(stored, caller).orElse(null), null, input, team,
                    errors(invalid, team, model)));
            return VIEW_FORM;
        }
    }

    /**
     * @param id             the debrief id.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to edit the debrief.
     */
    @GetMapping(DETAIL + "/edit")
    public String editForm(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Debrief debrief = require(id, faction, caller);
        Briefing briefing = briefingOf(debrief, faction, caller);
        requireEditable(briefing, caller, id);
        model.addAttribute("view", mapper.debriefForm(views.frame(request, caller, briefing.getFaction()), briefing,
                missionName(briefing, caller).orElse(null), debrief, null, confirmed(briefing, faction, caller),
                List.of()));
        return VIEW_FORM;
    }

    /**
     * @param id             the debrief id.
     * @param faction        the faction named by the request, if any.
     * @param params         the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the debrief, or the form with the errors.
     */
    @PostMapping(DETAIL + "/edit")
    public String edit(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam final Map<String, String> params,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Debrief debrief = require(id, faction, caller);
        Briefing briefing = briefingOf(debrief, faction, caller);
        requireEditable(briefing, caller, id);
        DebriefFormInput input = input(params);
        List<ParticipantTile> team = confirmed(briefing, faction, caller);
        try {
            command.update(faction, id, build(input, team).toBuilder().version(input.version()).build(),
                    input.historyEntry(), caller);
            return PageSupport.redirect(request, LIST + "/" + id);
        } catch (InvalidDataException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute("view", mapper.debriefForm(views.frame(request, caller, briefing.getFaction()),
                    briefing, missionName(briefing, caller).orElse(null), debrief, input, team,
                    errors(invalid, team, model)));
            return VIEW_FORM;
        }
    }

    /**
     * @param id             the debrief id.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the deleted debrief for managers, who read deleted debriefs, otherwise to the list: the
     *         commander does not read the deleted debrief (ADR-007).
     */
    @PostMapping(DETAIL + "/delete")
    public String delete(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request) {
        OperativeCaller caller = callers.from(authentication);
        command.delete(faction, id, caller);
        return PageSupport.redirect(request, DeletedEntries.mayInclude(caller) ? LIST + "/" + id : LIST);
    }

    /**
     * @param id             the debrief id.
     * @param faction        the faction named by the request, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the debrief.
     */
    @PostMapping(DETAIL + "/restore")
    public String restore(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.restore(faction, id, callers.from(authentication));
        return PageSupport.redirect(request, LIST + "/" + id);
    }

    /**
     * The errors of a refused form (A11Y-16): the model gets them at their fields. A violation of the debrief of one
     * operative, {@code team[<id>].<field>}, names the operative, so the entries of the summary differ.
     *
     * @return the messages of the error summary.
     */
    private List<String> errors(final InvalidDataException invalid, final List<ParticipantTile> team,
                                final Model model) {
        List<String> errors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, DebriefPagesController::fieldId);
        for (Violation violation : invalid.violationCodes()) {
            Matcher member = MEMBER_FIELD.matcher(Objects.toString(violation.field(), ""));
            if (member.matches()) {
                String name = team.stream().filter(tile -> tile.operative().toString().equals(member.group(1)))
                        .map(tile -> tile.name() + ": ").findFirst().orElse("");
                fieldErrors.add(violation.field(), name + ViolationMessages.message(
                        new Violation(member.group(2), violation.code(), violation.args()), t));
            } else {
                fieldErrors.addAll(List.of(violation), t);
            }
        }
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return errors;
    }

    /** The id of the input of a field; {@code null} for a field without input. */
    private static String fieldId(final String field) {
        Matcher member = MEMBER_FIELD.matcher(field);
        return member.matches() && FIELD_IDS.containsKey(member.group(2))
                ? FIELD_IDS.get(member.group(2)) + "-" + member.group(1) : FIELD_IDS.get(field);
    }

    private void renderDetail(
            final HttpServletRequest request,
            final Model model,
            final Debrief debrief,
            final String faction,
            final OperativeCaller caller,
            final List<String> errors) {
        Briefing briefing = briefingOf(debrief, faction, caller);
        Map<UUID, Operative> byId = new HashMap<>();
        debrief.getTeam().forEach(entry -> operatives.findById(entry.getOperative())
                .ifPresent(operative -> byId.put(operative.getId(), operative)));
        model.addAttribute("view", mapper.debriefDetail(views.frame(request, caller, briefing.getFaction()), debrief,
                briefing, missionName(briefing, caller).orElse(null), byId, caller, errors));
    }

    private Debrief require(final UUID id, final String faction, final OperativeCaller caller) {
        return debriefs.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new DebriefNotFoundException(faction, id));
    }

    private Briefing briefingOf(final Debrief debrief, final String faction, final OperativeCaller caller) {
        return briefings.findByIdForRequest(debrief.getBriefing(), faction, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new BriefingNotFoundException(faction, debrief.getBriefing()));
    }

    private Briefing requireEditable(final UUID briefing, final String faction, final OperativeCaller caller) {
        Briefing stored = briefings.findByIdForRequest(briefing, faction, false, caller)
                .orElseThrow(() -> new BriefingNotFoundException(faction, briefing));
        requireEditable(stored, caller, briefing);
        return stored;
    }

    private static void requireEditable(final Briefing briefing, final OperativeCaller caller, final UUID id) {
        if (!BriefingVisibility.canEdit(briefing, caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
    }

    private List<ParticipantTile> confirmed(final Briefing briefing, final String faction,
                                            final OperativeCaller caller) {
        return briefings.participants(briefing.getId(), faction, caller).stream()
                .filter(tile -> tile.status() == ParticipationStatus.CONFIRMED)
                .toList();
    }

    private Optional<String> missionName(final Briefing briefing, final OperativeCaller caller) {
        return missions.findByIdForRequest(briefing.getMission(), null, DeletedEntries.mayInclude(caller), caller)
                .map(Mission::getName);
    }

    private static Debrief build(final DebriefFormInput input, final List<ParticipantTile> team) {
        Debrief.DebriefBuilder builder = Debrief.builder()
                .ced(ced(input.ced()))
                .success(success(input.success()))
                .description(PageSupport.blankToNull(input.description()));
        for (ParticipantTile tile : team) {
            String id = tile.operative().toString();
            builder.operativeDebrief(OperativeDebrief.builder()
                    .operative(tile.operative())
                    .success(success(input.memberSuccess().get(id)))
                    .description(PageSupport.blankToNull(input.memberDescription().get(id)))
                    .build());
        }
        return builder.build();
    }

    /** The CED; {@code null} for a blank one, so that the use case takes that of the briefing or keeps the stored one. */
    private static LocalDate ced(final String value) {
        try {
            return PageSupport.blankToNull(value) == null ? null : LocalDate.parse(value.strip());
        } catch (DateTimeException noDay) {
            throw new InvalidDebriefException(List.of(Violation.of("ced", Violation.REQUIRED)));
        }
    }

    private static OutcomeLevel success(final String slug) {
        try {
            return slug == null ? null : OutcomeLevel.valueOf(slug.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }

    private static DebriefFormInput input(final Map<String, String> params) {
        Map<String, String> successes = new HashMap<>();
        Map<String, String> descriptions = new HashMap<>();
        params.entrySet().forEach(entry -> {
            if (entry.getKey().startsWith(SUCCESS_PREFIX)) {
                successes.put(entry.getKey().substring(SUCCESS_PREFIX.length()), entry.getValue());
            } else if (entry.getKey().startsWith(DESCRIPTION_PREFIX)) {
                descriptions.put(entry.getKey().substring(DESCRIPTION_PREFIX.length()), entry.getValue());
            }
        });
        Integer version;
        try {
            version = params.get("version") == null || params.get("version").isBlank() ? null
                    : Integer.valueOf(params.get("version").trim());
        } catch (NumberFormatException invalid) {
            version = null;
        }
        return new DebriefFormInput(params.get("success"), params.get("description"), params.get("historyEntry"),
                version, successes, descriptions, params.get("ced"));
    }
}
