/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Frame;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.YearMonth;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The briefings and reports of an operative (the Briefings tab of the operative page) and of a commander (the Missions
 * and the Reports tab of the user profile), as tiles sorted by date. The briefings also show as calendar of one month
 * ({@code view=calendar}). The use cases decide what the reader sees; all need a login. The briefings and reports of a
 * commander that the reader may not read answer 404.
 */
@Controller
@RequiredArgsConstructor
public class ActivityPagesController {
    private static final String FRAGMENT = "dcis/fragments/activityResults";
    private static final String CALENDAR_FRAGMENT = "dcis/fragments/calendarResults";
    /** The request parameter that asks for the calendar instead of the list. */
    private static final String CALENDAR = "view=calendar";
    private static final String COMMANDER_BRIEFINGS_ID = "dcis-commander-briefings";
    private static final String OPERATIVE = Frame.OPERATIVES + "/{id:" + PageSupport.UUID_PATTERN + "}/briefings";
    private static final String COMMANDER_BRIEFINGS =
            Frame.USER_PROFILES + "/{id:" + PageSupport.UUID_PATTERN + "}/briefings";
    private static final String COMMANDER_REPORTS =
            Frame.USER_PROFILES + "/{id:" + PageSupport.UUID_PATTERN + "}/reports";

    private final ActivityQuery activities;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final BriefingViewMapper mapper;
    private final CalendarMonths months;
    private final ArbitrationQuery arbitrations;

    /**
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param includeDeleted whether deleted briefings and reports are listed; ORGA, JUDGE, and ADMIN only.
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the tiles, loaded into the Briefings tab.
     */
    @GetMapping(OPERATIVE)
    public String ofOperative(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        var found = activities.activitiesOfOperative(id, faction, includeDeleted,
                PageSizes.pageRequest(request, page, PageSize.LIST), caller);
        Frame frame = views.frame(request, caller, selection.current(request));
        // The button Request arbitration only where the use case allows it (ADR-060); never for anonymous readers.
        Set<ArbitrationSubject> startable = caller.isAnonymous() ? Set.of() : found.content().stream()
                .map(Activity::subject)
                .filter(Objects::nonNull)
                .filter(subject -> arbitrations.mayStart(subject, caller))
                .collect(Collectors.toSet());
        model.addAttribute("view", mapper.activities(frame, frame.operativeUrl(id) + "/briefings", found,
                includeDeleted, DeletedEntries.mayInclude(caller), startable));
        return FRAGMENT;
    }

    /**
     * @param id             the id of the user profile of the commander.
     * @param includeDeleted whether the own deleted briefings are listed; managers list all of them.
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the briefings, loaded into the Missions tab of the user profile.
     * @throws UserProfileNotFoundException if there is no user profile of the id, or the viewer may not read its
     *                                      briefings.
     */
    @GetMapping(COMMANDER_BRIEFINGS)
    public String ofCommanderBriefings(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        // A commander the viewer may not read looks like an unknown profile (404), not like a forbidden one.
        var found = HiddenProfiles.visible(id, caller, () -> activities.briefingsOfCommander(faction, id,
                includeDeleted, PageSizes.pageRequest(request, page, PageSize.LIST), caller));
        Frame frame = views.frame(request, caller, faction);
        HiddenProfiles.visible(id, caller, () -> activities.commanderName(id, caller))
                .orElseThrow(() -> new UserProfileNotFoundException(id));
        model.addAttribute("view", mapper.activities(frame, frame.profileBriefingsUrl(id), COMMANDER_BRIEFINGS_ID,
                found, includeDeleted, true, true));
        return FRAGMENT;
    }

    /**
     * The briefings of the Briefings tab of an operative as calendar of one month; reports are only in the list.
     *
     * @param id             the operative id.
     * @param faction        the faction named by the request, if any; it must be the faction of the operative.
     * @param month          the month as {@code yyyy-MM}; the current month if missing or invalid.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the calendar, loaded into the Briefings tab.
     */
    @GetMapping(value = OPERATIVE, params = CALENDAR)
    public String ofOperativeCalendar(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String faction,
            @RequestParam(required = false) final String month,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        YearMonth shown = months.shown(month);
        var found = activities.briefingsOfOperative(id, faction, months.start(shown), months.end(shown), caller);
        Frame frame = views.frame(request, caller, selection.current(request));
        String url = frame.operativeUrl(id) + "/briefings";
        model.addAttribute("view", mapper.calendarSection(BriefingViewMapper.OPERATIVE_ACTIVITIES, url,
                mapper.activityCalendar(frame, shown, months.today(), found, url + BriefingViewMapper.CALENDAR_VIEW)));
        return CALENDAR_FRAGMENT;
    }

    /**
     * The briefings of a commander as calendar of one month, in the Missions tab of the user profile.
     *
     * @param id             the id of the user profile of the commander.
     * @param month          the month as {@code yyyy-MM}; the current month if missing or invalid.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the calendar, loaded into the Missions tab of the user profile.
     * @throws UserProfileNotFoundException if there is no user profile of the id, or the viewer may not read its
     *                                      briefings.
     */
    @GetMapping(value = COMMANDER_BRIEFINGS, params = CALENDAR)
    public String ofCommanderCalendar(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String month,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        YearMonth shown = months.shown(month);
        // A commander the viewer may not read looks like an unknown profile (404), not like a forbidden one.
        var found = HiddenProfiles.visible(id, caller, () -> activities.briefingsOfCommander(faction, id,
                months.start(shown), months.end(shown), caller));
        HiddenProfiles.visible(id, caller, () -> activities.commanderName(id, caller))
                .orElseThrow(() -> new UserProfileNotFoundException(id));
        Frame frame = views.frame(request, caller, faction);
        String url = frame.profileBriefingsUrl(id);
        model.addAttribute("view", mapper.calendarSection(COMMANDER_BRIEFINGS_ID, url,
                mapper.activityCalendar(frame, shown, months.today(), found, url + BriefingViewMapper.CALENDAR_VIEW)));
        return CALENDAR_FRAGMENT;
    }

    /**
     * @param id             the id of the user profile of the commander.
     * @param includeDeleted whether the own deleted reports are listed; managers list all of them.
     * @param page           the page, starting at 1.
     * @param authentication the user.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment with the reports, loaded into the Reports tab of the user profile.
     * @throws UserProfileNotFoundException if there is no user profile of the id, or the viewer may not read its
     *                                      reports.
     */
    @GetMapping(COMMANDER_REPORTS)
    public String ofCommanderReports(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        var found = HiddenProfiles.visible(id, caller, () -> activities.reportsOfCommander(faction, id,
                includeDeleted, PageSizes.pageRequest(request, page, PageSize.LIST), caller));
        Frame frame = views.frame(request, caller, faction);
        HiddenProfiles.visible(id, caller, () -> activities.commanderName(id, caller))
                .orElseThrow(() -> new UserProfileNotFoundException(id));
        model.addAttribute("view", mapper.activities(frame, frame.profileReportsUrl(id), "dcis-commander-reports",
                found, includeDeleted, true));
        return FRAGMENT;
    }
}
