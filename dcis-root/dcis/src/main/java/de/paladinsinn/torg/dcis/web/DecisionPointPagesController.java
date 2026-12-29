/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointCommand;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluationQuery;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointQuery;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointShown;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointVisibility;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.LongTextChangedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeSource;
import de.paladinsinn.torg.dcis.application.port.in.ShownText;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointPolicy;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.DecisionPointImages;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.DecisionPointFormInput;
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

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * The pages of the decision points of the campaign (ADR-020, ADR-021, ADR-062). The list and the rated decision points
 * are public; an unrated decision point answers like a missing one to every reader who may not read it (D5, D6). Those
 * readers see the tabs Details, Missions (published missions only, F44), and Evaluation; {@code ORGA}, {@code JUDGE},
 * and {@code ADMIN} also see the reports, the notes to operatives, the rows of the debriefs and reports, and their
 * operatives. {@code ORGA} and {@code ADMIN} create, change, delete, restore, and rate. The lists of the tabs page and
 * filter with HTMX; without HTMX, the same addresses answer with the whole detail page and the tab open.
 */
@Controller
@RequiredArgsConstructor
public class DecisionPointPagesController {
    private static final String LIST = Frame.DECISION_POINTS;
    private static final String DETAIL = LIST + "/{id:" + PageSupport.UUID_PATTERN + "}";
    private static final String NEW = LIST + "/new";
    private static final String EDIT = DETAIL + "/edit";
    private static final String RATE = DETAIL + "/rate";
    private static final String VIEW_DETAIL = "dcis/pages/decisionPointDetail";
    private static final String VIEW_FORM = "dcis/pages/decisionPointForm";
    /** The inputs of the form by the names of the fields (A11Y-16). */
    private static final Map<String, String> FIELD_IDS = Map.of("name", "f-name", "shortDescription",
            "f-short-description", "ced", "f-ced", "earliestStart", "f-earliest-start", "target", "f-target", "factions", "f-factions",
            "longText", "f-long-text", "image", "f-image-url", "historyEntry", "f-history-entry");
    /** The field name of the long text in violations. */
    private static final String LONG_TEXT = "longText";
    /** The inputs of the rating form apart from the XP of the factions. */
    private static final Map<String, String> FIELD_IDS_OF_THE_RATING = Map.of("historyEntry", "f-history-entry",
            LONG_TEXT, "dcis-rating-story");
    private static final String VIEW_RATING = "dcis/pages/decisionPointRating";
    private static final String VIEW_LINKS = "dcis/fragments/decisionPointLinks";
    private static final String VIEW_OUTCOMES = "dcis/fragments/decisionPointOutcomes";
    /** The tab of the details. */
    static final String TAB_DETAILS = "details";
    /** The tabs that only {@code ORGA}, {@code JUDGE}, and {@code ADMIN} see. */
    private static final Set<String> SECRET_TABS = Set.of("reports", "notes", "rows", "operatives");
    /** The prefix of the XP fields of the rating form. */
    private static final String XP_PREFIX = "xp.";
    private static final String EXPECTED_XP_PREFIX = "expectedXp.";
    /** The most missions and reports the filter of one mission or report offers. */
    private static final int TARGET_LIMIT = 100;

    private final DecisionPointQuery query;
    private final DecisionPointCommand command;
    private final DecisionPointEvaluationQuery evaluation;
    private final FactionXpQuery xp;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final DecisionPointViewMapper mapper;
    private final FormDates dates;
    private final ImageFields imageFields;
    private final DecisionPointImages images;
    private final Factions factions;
    private final MessageLocalizer t;

    /**
     * @param q              text searched in the name.
     * @param faction        the slug of a faction the decision points span; unknown or blank values list all.
     * @param state          the slug of the state; unknown values list every state.
     * @param includeDeleted whether deleted decision points are listed; ORGA, JUDGE, and ADMIN only.
     * @param page           the page, starting at 1.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the list page with the tiles.
     */
    @GetMapping({LIST, LIST + "/"})
    public String list(
            @RequestParam(required = false) final String q,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String state,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String text = PageSupport.blankToNull(q);
        DecisionPointState chosen = state(state);
        String spanned = factions.isKnown(faction) ? faction : null;
        Page<DecisionPoint> found = query.search(new DecisionPointFilter(text, spanned, chosen, includeDeleted),
                PageSupport.pageRequest(page, DecisionPointViewMapper.PAGE_SIZE), caller);
        model.addAttribute("view", mapper.list(frame(request, caller), text, spanned, chosen, includeDeleted, found,
                query::state, caller));
        return "dcis/pages/decisionPointList";
    }

    /**
     * @param id             the id of the decision point.
     * @param tab            the tab shown first.
     * @param page           the page of the list of that tab, starting at 1.
     * @param outcome        the filter of the success level of the rows or operatives.
     * @param source         the filter of the source of the rows or operatives.
     * @param target         the filter of one mission or report.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the detail page.
     */
    @GetMapping(DETAIL)
    public String detail(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = TAB_DETAILS) final String tab,
            @RequestParam(defaultValue = "1") final int page,
            @RequestParam(required = false) final String outcome,
            @RequestParam(required = false) final String source,
            @RequestParam(required = false) final String target,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        return renderDetail(request, model, caller, require(id, caller), tab, page,
                filter(outcome, source, target), List.of());
    }

    /**
     * The list of one tab (HTMX, ADR-021): the missions, the reports, the notes to operatives, the rows, or the
     * operatives. A request without HTMX gets the whole detail page with the tab open.
     *
     * @param id             the id of the decision point.
     * @param tab            the tab.
     * @param page           the page, starting at 1.
     * @param outcome        the filter of the success level of the rows or operatives.
     * @param source         the filter of the source of the rows or operatives.
     * @param target         the filter of one mission or report.
     * @param htmx           set by HTMX requests.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the fragment of the list or the detail page.
     */
    @GetMapping(DETAIL + "/{tab:missions|reports|notes|rows|operatives}")
    public String tab(
            @PathVariable final UUID id,
            @PathVariable final String tab,
            @RequestParam(defaultValue = "1") final int page,
            @RequestParam(required = false) final String outcome,
            @RequestParam(required = false) final String source,
            @RequestParam(required = false) final String target,
            @RequestHeader(name = HtmxRequests.REQUEST, required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        DecisionPoint point = require(id, caller);
        OutcomeFilter filter = filter(outcome, source, target);
        HtmxRequests.vary(response);
        if (!HtmxRequests.partial(htmx, request)) {
            return renderDetail(request, model, caller, point, tab, page, filter, List.of());
        }
        Frame frame = frame(request, caller);
        PageRequest wanted = PageSupport.pageRequest(page, DecisionPointViewMapper.TAB_PAGE_SIZE);
        Object view = switch (tab) {
            case "missions" -> mapper.missions(frame, id, evaluation.missions(id, wanted, caller));
            case "reports" -> mapper.reports(frame, id, evaluation.reports(id, wanted, caller));
            case "notes" -> mapper.notes(frame, id, evaluation.notes(id, wanted, caller));
            case "rows" -> mapper.rows(frame, id, filter, evaluation.outcomes(id, filter, wanted, caller),
                    targets(id, caller));
            default -> mapper.operatives(frame, id, filter, evaluation.operatives(id, filter, wanted, caller),
                    targets(id, caller));
        };
        model.addAttribute("view", view);
        return "missions".equals(tab) || "reports".equals(tab) || "notes".equals(tab) ? VIEW_LINKS : VIEW_OUTCOMES;
    }

    /**
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to create a decision point.
     */
    @GetMapping(NEW)
    public String newForm(final Authentication authentication, final HttpServletRequest request, final Model model) {
        OperativeCaller caller = requireManager(authentication, null);
        model.addAttribute("view", mapper.form(frame(request, caller),
                query.newDecisionPoint(selection.current(request)), true, null, List.of()));
        return VIEW_FORM;
    }

    /**
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the new decision point, or the form with the errors.
     */
    @PostMapping(NEW)
    public String create(
            @ModelAttribute final DecisionPointFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return submit(null, input, requireManager(authentication, null), request, response, model);
    }

    /**
     * @param id             the id of the decision point.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the form to change the decision point.
     */
    @GetMapping(EDIT)
    public String editForm(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = requireManager(authentication, id);
        model.addAttribute("view", mapper.form(frame(request, caller), requireActive(id, caller), false, null,
                List.of()));
        return VIEW_FORM;
    }

    /**
     * @param id             the id of the decision point.
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the decision point, or the form with the errors.
     */
    @PostMapping(EDIT)
    public String edit(
            @PathVariable final UUID id,
            @ModelAttribute final DecisionPointFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = requireManager(authentication, id);
        return submit(requireActive(id, caller), input, caller, request, response, model);
    }

    /**
     * @param id             the id of the decision point.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the rating form.
     */
    @GetMapping(RATE)
    public String ratingForm(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = requireManager(authentication, id);
        DecisionPoint point = requireActive(id, caller);
        model.addAttribute("view", mapper.rating(frame(request, caller), point, xp.balances(), null,
                point.getAwards().stream().collect(Collectors.toMap(FactionAward::faction, FactionAward::xp)), null,
                List.of()));
        return VIEW_RATING;
    }

    /**
     * @param id             the id of the decision point.
     * @param historyEntry   the text of the history entry.
     * @param expectedLongText the long text that the page showed; another stored one refuses the rating.
     * @param parameters     all parameters of the form; the XP of a faction is {@code xp.<slug>}, the XP of the rating
     *                       that the form showed is {@code expectedXp.<slug>}.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the decision point, or the rating form with the errors.
     */
    @PostMapping(RATE)
    public String rate(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String historyEntry,
            @RequestParam(required = false) final String expectedLongText,
            @RequestParam final Map<String, String> parameters,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = requireManager(authentication, id);
        DecisionPoint point = requireActive(id, caller);
        Map<String, Integer> expected = expectedXp(parameters);
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, Integer> awards = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, field -> field.startsWith(XP_PREFIX)
                ? "f-xp-" + field.substring(XP_PREFIX.length()) : FIELD_IDS_OF_THE_RATING.get(field));
        UnaryOperator<String> label = factions.labels(t);
        for (String slug : point.getFactions()) {
            String value = parameters.get(XP_PREFIX + slug);
            values.put(slug, value);
            if (PageSupport.blankToNull(value) == null) {
                continue;
            }
            try {
                awards.put(slug, Integer.parseInt(value.strip()));
            } catch (NumberFormatException notANumber) {
                fieldErrors.add(XP_PREFIX + slug, t.text("violation.range", t.text("decision-point.rate.xp-of", label.apply(slug)), 0,
                        DecisionPointPolicy.MAX_XP));
            }
        }
        if (errors.isEmpty()) {
            try {
                command.rate(id, awards, expected, expectedLongText, historyEntry, caller);
                return PageSupport.redirect(request, LIST + "/" + id);
            } catch (InvalidDecisionPointException invalid) {
                invalid.violationCodes().forEach(violation -> fieldErrors.add(violation.field(),
                        message(violation, label)));
            } catch (LongTextChangedException changed) {
                return refusedRating(HttpStatus.CONFLICT, true, requireActive(id, caller), values, expected, historyEntry,
                        fieldErrors, errors, frame(request, caller), response, model);
            }
        }
        // The page always shows the present text, so it says so if the text is not the one that the user read.
        return refusedRating(HttpStatus.UNPROCESSABLE_CONTENT, !ShownText.matches(expectedLongText, point.getLongText()),
                point, values, expected, historyEntry, fieldErrors, errors, frame(request, caller), response, model);
    }

    /** The rating form again, with the input of the user and the present long text. */
    @SuppressWarnings("java:S107") // the parts of one page
    private String refusedRating(
            final HttpStatus status, final boolean textChanged, final DecisionPoint point,
            final Map<String, String> values, final Map<String, Integer> expected, final String historyEntry,
            final FormErrors fieldErrors, final List<String> errors, final Frame frame,
            final HttpServletResponse response, final Model model) {
        if (textChanged) {
            fieldErrors.add(LONG_TEXT, t.text("decision-point.rate.text-changed"));
        }
        response.setStatus(status.value());
        model.addAttribute("view", mapper.rating(frame, point, xp.balances(), values, expected,
                historyEntry, errors));
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return VIEW_RATING;
    }

    /**
     * @param id             the id of the decision point.
     * @param authentication the signed in user; the use case refuses everybody apart from ORGA and ADMIN.
     * @param request        the request.
     * @return a redirect to the deleted decision point, which the managers still read (ADR-007).
     */
    @PostMapping(DETAIL + "/delete")
    public String delete(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.delete(id, callers.from(authentication));
        return PageSupport.redirect(request, LIST + "/" + id);
    }

    /**
     * @param id             the id of the decision point.
     * @param authentication the signed in user; the use case refuses everybody apart from ORGA and ADMIN.
     * @param request        the request.
     * @return a redirect to the decision point.
     */
    @PostMapping(DETAIL + "/restore")
    public String restore(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        command.restore(id, callers.from(authentication));
        return PageSupport.redirect(request, LIST + "/" + id);
    }

    /** The rating that the form showed; a malformed value matches no rating, so the use case refuses the change. */
    private static Map<String, Integer> expectedXp(final Map<String, String> parameters) {
        Map<String, Integer> result = new LinkedHashMap<>();
        parameters.forEach((name, value) -> {
            if (name.startsWith(EXPECTED_XP_PREFIX)) {
                result.put(name.substring(EXPECTED_XP_PREFIX.length()),
                        value.matches("\\d{1,9}") ? Integer.parseInt(value) : -1);
            }
        });
        return result;
    }

    private String submit(
            final DecisionPoint stored,
            final DecisionPointFormInput input,
            final OperativeCaller caller,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        List<String> errors = new ArrayList<>();
        List<Violation> violations = new ArrayList<>();
        FormErrors fieldErrors = new FormErrors(errors, FIELD_IDS);
        DecisionPoint.DecisionPointBuilder builder = DecisionPoint.builder()
                .name(PageSupport.blankToNull(input.name()))
                .shortDescription(PageSupport.blankToNull(input.shortDescription()))
                .longText(PageSupport.blankToNull(input.longText()))
                .ced(Ceds.parse(input.ced(), fieldErrors, t))
                .factions(input.factions() == null ? Set.of() : new LinkedHashSet<>(input.factions()));
        // Date fields in the zone of the user (ADR-044): the window starts at 00:00 of its first day and ends at the
        // end of the day of the target.
        builder.earliestStart(date(dates.time().startOfDay(input.earliestStart()).value(), input.earliestStart(),
                "earliestStart", violations));
        builder.target(date(dates.time().endOfDay(input.target()).value(), input.target(), "target", violations));
        ImageFields.Image upload = imageFields.resolve(null, input.imageFile(), input.removesImage(), caller, errors);
        fieldErrors.link(t.text("error.image-invalid"), "f-image-file");
        if (input.removesImage()) {
            builder.image(null);
        } else if (upload.uploaded() != null) {
            builder.image(upload.uploaded());
        } else {
            builder.image(images.choose(input.image(), violations).orElse(null));
        }
        fieldErrors.addAll(violations, t);

        if (errors.isEmpty()) {
            try {
                DecisionPoint changes = builder.build();
                DecisionPoint saved = stored == null
                        ? command.create(changes, input.historyEntry(), caller)
                        : command.update(stored.getId(), changes, new DecisionPointShown(
                                Boolean.TRUE.equals(input.shownRated()), input.shownFactions() == null ? Set.of()
                                : Set.copyOf(input.shownFactions())), input.historyEntry(), caller);
                if (upload.uploaded() != null) {
                    imageFields.frame(DecisionPointImages.FIELD, upload.uploaded(), true, caller);
                } else if (stored != null && stored.getImage() != null
                        && stored.getImage().equals(saved.getImage())) {
                    // The form previews the stored image; another image chosen by its id keeps its own framing.
                    imageFields.frame(DecisionPointImages.FIELD, stored.getImage(), false, caller);
                }
                return PageSupport.redirect(request, LIST + "/" + saved.getId());
            } catch (InvalidDecisionPointException invalid) {
                fieldErrors.addAll(invalid.violationCodes(), t);
            }
        }
        imageFields.discard(upload, caller);
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        model.addAttribute("view", mapper.form(frame(request, caller),
                stored != null ? stored : query.newDecisionPoint(null), stored == null, input, errors));
        model.addAttribute(FormErrors.ATTRIBUTE, fieldErrors);
        return VIEW_FORM;
    }

    /** The parsed date, or {@code null}; a value that is no date adds a violation. */
    private static OffsetDateTime date(final Optional<OffsetDateTime> parsed, final String value, final String field,
                                       final List<Violation> violations) {
        if (parsed.isEmpty() && PageSupport.blankToNull(value) != null) {
            violations.add(Violation.of(field, Violation.REQUIRED));
        }
        return parsed.orElse(null);
    }

    private String renderDetail(
            final HttpServletRequest request,
            final Model model,
            final OperativeCaller caller,
            final DecisionPoint point,
            final String tab,
            final int page,
            final OutcomeFilter filter,
            final List<String> errors) {
        Frame frame = frame(request, caller);
        UUID id = point.getId();
        boolean readsAll = DecisionPointVisibility.canSeeAssignments(caller);
        String active = !readsAll && SECRET_TABS.contains(tab) ? TAB_DETAILS : tab;
        PageRequest first = PageSupport.pageRequest(1, DecisionPointViewMapper.TAB_PAGE_SIZE);
        PageRequest wanted = PageSupport.pageRequest(page, DecisionPointViewMapper.TAB_PAGE_SIZE);
        var missions = mapper.missions(frame, id, evaluation.missions(id, "missions".equals(active) ? wanted : first,
                caller));
        DecisionPointViewMapper.DetailParts parts;
        if (readsAll) {
            DecisionPointViewMapper.Targets targets = targets(id, caller);
            OutcomeFilter rowsFilter = "rows".equals(active) ? filter : OutcomeFilter.all();
            OutcomeFilter operativesFilter = "operatives".equals(active) ? filter : OutcomeFilter.all();
            parts = new DecisionPointViewMapper.DetailParts(point, query.state(point),
                    evaluation.evaluation(id, caller), active, missions,
                    mapper.reports(frame, id, evaluation.reports(id, "reports".equals(active) ? wanted : first,
                            caller)),
                    mapper.notes(frame, id, evaluation.notes(id, "notes".equals(active) ? wanted : first, caller)),
                    mapper.rows(frame, id, rowsFilter, evaluation.outcomes(id, rowsFilter,
                            "rows".equals(active) ? wanted : first, caller), targets),
                    mapper.operatives(frame, id, operativesFilter, evaluation.operatives(id, operativesFilter,
                            "operatives".equals(active) ? wanted : first, caller), targets));
        } else {
            parts = new DecisionPointViewMapper.DetailParts(point, query.state(point),
                    evaluation.evaluation(id, caller), active, missions, null, null, null, null);
        }
        model.addAttribute("view", mapper.detail(frame, parts, caller, errors));
        return VIEW_DETAIL;
    }

    /** The missions and reports of the decision point, the choices of the filter of one mission or report. */
    private DecisionPointViewMapper.Targets targets(final UUID id, final OperativeCaller caller) {
        PageRequest all = PageSupport.pageRequest(1, TARGET_LIMIT);
        Map<UUID, String> missions = new LinkedHashMap<>();
        for (Mission mission : evaluation.missions(id, all, caller).content()) {
            missions.put(mission.getId(), mission.getName());
        }
        Map<UUID, String> reports = new LinkedHashMap<>();
        for (Report report : evaluation.reports(id, all, caller).content()) {
            reports.put(report.getId(), report.getName());
        }
        return new DecisionPointViewMapper.Targets(missions, reports);
    }

    /** The message of a violation; the XP of a faction is named by the faction. */
    private String message(final Violation violation, final UnaryOperator<String> label) {
        if (!violation.field().startsWith(XP_PREFIX)) {
            return ViolationMessages.message(violation, t);
        }
        List<Object> args = new ArrayList<>();
        args.add(t.text("decision-point.rate.xp-of", label.apply(violation.field().substring(XP_PREFIX.length()))));
        args.addAll(violation.args().stream()
                .map(arg -> arg instanceof String slug && factions.isKnown(slug) ? label.apply(slug) : arg).toList());
        return t.text(violation.code(), args.toArray());
    }

    /** The filters of the rows and operatives; unknown values filter nothing. */
    static OutcomeFilter filter(final String outcome, final String source, final String target) {
        return new OutcomeFilter(parse(outcome, OutcomeLevel::fromSlug), parse(source, OutcomeSource::fromSlug),
                parse(target, UUID::fromString));
    }

    private static DecisionPointState state(final String slug) {
        return parse(slug, DecisionPointState::fromSlug);
    }

    private static <T> T parse(final String value, final java.util.function.Function<String, T> parser) {
        if (PageSupport.blankToNull(value) == null) {
            return null;
        }
        try {
            return parser.apply(value.strip());
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }

    private Frame frame(final HttpServletRequest request, final OperativeCaller caller) {
        return views.frame(request, caller, selection.current(request));
    }

    private DecisionPoint require(final UUID id, final OperativeCaller caller) {
        return query.findById(id, DeletedEntries.mayInclude(caller), caller)
                .orElseThrow(() -> new DecisionPointNotFoundException(id));
    }

    private DecisionPoint requireActive(final UUID id, final OperativeCaller caller) {
        return query.findById(id, false, caller).orElseThrow(() -> new DecisionPointNotFoundException(id));
    }

    private static OperativeCaller requireManager(final OperativeCaller caller, final UUID id) {
        if (!DecisionPointVisibility.canManage(caller)) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        return caller;
    }

    private OperativeCaller requireManager(final Authentication authentication, final UUID id) {
        return requireManager(callers.from(authentication), id);
    }
}
