/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Frame;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The timeline of the decision points (ADR-062): every decision point that the reader may see in the list, deleted
 * ones excluded, at its target time. The visibility is the one of the list ({@link DecisionPointQuery#search}):
 * anonymous visitors, handlers, and commanders see rated decision points only; {@code ORGA}, {@code JUDGE}, and
 * {@code ADMIN} see all of them. The page is public and read-only.
 */
@Controller
@RequiredArgsConstructor
public class DecisionPointTimelinePagesController {
    /** The path of the timeline. */
    public static final String PATH = Frame.DECISION_POINTS + "/timeline";
    /** The number of decision points or factions read in one go. */
    static final int BATCH = 100;

    private final DecisionPointQuery query;
    private final FactionQuery factionQuery;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final DecisionPointTimelineViewMapper mapper;

    /**
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the timeline page.
     */
    @GetMapping(PATH)
    public String timeline(final Authentication authentication, final HttpServletRequest request, final Model model) {
        OperativeCaller caller = callers.from(authentication);
        List<DecisionPoint> points = all(wanted -> query.search(DecisionPointFilter.all(), wanted, caller));
        Map<String, Faction> known = new LinkedHashMap<>();
        for (Faction faction : all(factionQuery::list)) {
            known.putIfAbsent(faction.getSlug(), faction);
        }
        model.addAttribute("view", mapper.timeline(views.frame(request, caller, selection.current(request)), points,
                known, query::state));
        return "dcis/pages/decisionPointTimeline";
    }

    /**
     * @param loader reads one page.
     * @param <T>    the type of the entries.
     * @return the entries of all pages.
     */
    static <T> List<T> all(final Function<PageRequest, Page<T>> loader) {
        List<T> result = new ArrayList<>();
        int number = 0;
        Page<T> found;
        do {
            found = loader.apply(new PageRequest(number++, BATCH));
            result.addAll(found.content());
        } while (!found.content().isEmpty() && result.size() < found.totalElements());
        return result;
    }
}
