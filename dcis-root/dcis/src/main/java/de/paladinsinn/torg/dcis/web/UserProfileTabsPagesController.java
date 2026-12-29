/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidUserProfileException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileVisibility;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.CommanderFactionsView;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Notice;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.ProfileBlacklistFormView;
import de.paladinsinn.torg.dcis.web.model.ProfileBlacklistView;
import de.paladinsinn.torg.dcis.web.model.ProfileCommanderFactionsFormView;
import de.paladinsinn.torg.dcis.web.model.ProfileCommanderFactionsView;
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
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The tabs of the DCIS on the shared profile pages of torg-security (ADR-056, ADR-064): the content of the Blacklist
 * and the Commander factions tabs, their forms in the DCIS layout, and the redirects of the former tab names. The
 * templates of {@link DcisProfileExtension} load the content; the Operatives, Missions, and Reports tabs load the
 * fragments of {@link HandlerPagesController} and {@link ActivityPagesController}. Thin controller: the use cases
 * decide who reads and changes the data; a profile the viewer may not see answers like a missing one.
 */
@Controller
@RequiredArgsConstructor
public class UserProfileTabsPagesController {
    /** One profile by its id. */
    static final String BY_ID = Frame.USER_PROFILES + "/{id:" + PageSupport.UUID_PATTERN + "}";
    private static final String BLACKLIST = BY_ID + "/" + DcisProfileExtension.TAB_BLACKLIST;
    private static final String COMMANDER_FACTIONS = BY_ID + "/" + DcisProfileExtension.TAB_COMMANDER_FACTIONS;
    private static final String EDIT = "/edit";
    private static final String TAB = "tab";
    private static final String MODEL = "view";
    /** The most factions the form of the commander factions offers. */
    private static final int FACTION_CHOICES = 100;

    private final UserProfileQuery query;
    private final UserProfileCommand command;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final FactionQuery factionQuery;
    private final FactionViewMapper factionViews;
    private final MessageLocalizer t;

    /**
     * The former name {@code handler} of the Operatives tab keeps working.
     *
     * @param id the id of the profile.
     * @return a redirect to the Operatives tab of the shared page.
     */
    @GetMapping(value = BY_ID, params = TAB + "=handler")
    public String formerOperativesTab(@PathVariable final UUID id) {
        return "redirect:" + tab(id, DcisProfileExtension.TAB_OPERATIVES);
    }

    /**
     * The former name {@code commander} of the Missions tab keeps working.
     *
     * @param id the id of the profile.
     * @return a redirect to the Missions tab of the shared page.
     */
    @GetMapping(value = BY_ID, params = TAB + "=commander")
    public String formerCommanderTab(@PathVariable final UUID id) {
        return "redirect:" + tab(id, DcisProfileExtension.TAB_BRIEFINGS);
    }

    /**
     * @param id             the id of the profile.
     * @param authentication the owner, a judge, or an admin.
     * @param request        the request.
     * @param model          the model.
     * @return the content of the Blacklist tab.
     */
    @GetMapping(BLACKLIST)
    public String blacklist(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        List<String> blocked = query.blacklisted(id, caller).stream().map(this::label).toList();
        model.addAttribute(MODEL, new ProfileBlacklistView(t, blocked,
                request.getContextPath() + path(id, DcisProfileExtension.TAB_BLACKLIST) + EDIT));
        return "dcis/fragments/profileBlacklist";
    }

    /**
     * @param id             the id of the profile.
     * @param authentication the owner, a judge, or an admin.
     * @param request        the request.
     * @param model          the model.
     * @return the form of the blacklist.
     */
    @GetMapping(BLACKLIST + EDIT)
    public String blacklistForm(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = HiddenProfiles.visible(query, id, caller);
        model.addAttribute(MODEL, blacklistForm(request, caller, profile, profile.getBlacklist(), profile.getBlacklist(),
                null, List.of()));
        return "dcis/pages/profileBlacklistForm";
    }

    /**
     * Changes the blacklist. A judge on the new blacklist keeps the arbitrations of the user; the toast says so
     * (ADR-060).
     *
     * @param id             the id of the profile.
     * @param blacklist      the ids of the blocked profiles; none clears the blacklist.
     * @param shownBlacklist the profiles that the form showed as blocked.
     * @param historyEntry   the text of the history entry; blank for the default text.
     * @param authentication the owner, a judge, or an admin.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the Blacklist tab, or the form with the errors.
     */
    @PostMapping(BLACKLIST + EDIT)
    @SuppressWarnings("java:S107") // a form handler takes its fields and the servlet objects
    public String updateBlacklist(
            @PathVariable final UUID id,
            @RequestParam(required = false) final List<UUID> blacklist,
            @RequestParam(required = false) final List<UUID> shownBlacklist,
            @RequestParam(required = false) final String historyEntry,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = HiddenProfiles.visible(query, id, caller);
        Set<UUID> chosen = blacklist == null ? Set.of() : Set.copyOf(blacklist);
        Set<UUID> shown = shownBlacklist == null ? Set.of() : Set.copyOf(shownBlacklist);
        Set<UUID> added = new HashSet<>(chosen);
        added.removeAll(profile.getBlacklist());
        try {
            command.updateBlacklist(id, chosen, shown, PageSupport.blankToNull(historyEntry), caller);
        } catch (InvalidUserProfileException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute(MODEL, blacklistForm(request, caller, profile, shown, chosen, historyEntry,
                    invalid.violationCodes().stream().map(violation -> ViolationMessages.message(violation, t))
                            .toList()));
            fieldErrors(model, invalid, Map.of("blacklist", "dcis-blacklist",
                    "historyEntry", "dcis-blacklist-history-entry"));
            return "dcis/pages/profileBlacklistForm";
        }
        boolean judgeStays = !added.isEmpty() && !query.arbitrationsKeepingJudge(id, added, caller).isEmpty();
        String target = tab(id, DcisProfileExtension.TAB_BLACKLIST);
        return judgeStays ? PageSupport.redirect(request, target, Notice.ARBITRATION_JUDGE_STAYS)
                : PageSupport.redirect(request, target);
    }

    /**
     * @param id             the id of the profile.
     * @param authentication the owner, a judge, or an admin.
     * @param request        the request.
     * @param model          the model.
     * @return the content of the Commander factions tab.
     */
    @GetMapping(COMMANDER_FACTIONS)
    public String commanderFactions(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = HiddenProfiles.visible(query, id, caller);
        boolean commander = profile.hasRole(UserRole.COMMANDER);
        CommanderFactionsView chosen = factionViews.commanderFactions(factions(), profile.getCommanderFactions(), false,
                null, Set.of());
        String editUrl = commander && UserProfileVisibility.changesCommanderFactions(caller, profile)
                ? request.getContextPath() + path(id, DcisProfileExtension.TAB_COMMANDER_FACTIONS) + EDIT : null;
        model.addAttribute(MODEL, new ProfileCommanderFactionsView(t, commander, chosen, editUrl));
        return "dcis/fragments/profileCommanderFactions";
    }

    /**
     * @param id             the id of the profile.
     * @param authentication the owner or an admin.
     * @param request        the request.
     * @param model          the model.
     * @return the form of the commander factions.
     */
    @GetMapping(COMMANDER_FACTIONS + EDIT)
    public String commanderFactionsForm(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = HiddenProfiles.visible(query, id, caller);
        if (!UserProfileVisibility.changesCommanderFactions(caller, profile)) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        model.addAttribute(MODEL, commanderFactionsForm(request, caller, profile, profile.getCommanderFactions(),
                profile.getCommanderFactions(), List.of()));
        return "dcis/pages/profileCommanderFactionsForm";
    }

    /**
     * Changes the factions for which the commander runs missions and notes to operatives.
     *
     * @param id             the id of the profile.
     * @param factions       the checked factions; none clears the choice.
     * @param shownFactions  the factions that the form showed as checked.
     * @param authentication the owner or an admin.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the Commander factions tab, or the form with the errors.
     */
    @PostMapping(COMMANDER_FACTIONS + EDIT)
    @SuppressWarnings("java:S107") // a form handler takes its fields and the servlet objects
    public String updateCommanderFactions(
            @PathVariable final UUID id,
            @RequestParam(required = false) final List<String> factions,
            @RequestParam(required = false) final List<String> shownFactions,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = HiddenProfiles.visible(query, id, caller);
        Set<String> chosen = factions == null ? Set.of() : Set.copyOf(factions);
        Set<String> shown = shownFactions == null ? Set.of() : Set.copyOf(shownFactions);
        try {
            command.updateCommanderFactions(id, chosen, shown, caller);
        } catch (InvalidUserProfileException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute(MODEL, commanderFactionsForm(request, caller, profile, shown, chosen,
                    invalid.violationCodes().stream().map(violation -> ViolationMessages.message(violation, t))
                            .toList()));
            fieldErrors(model, invalid, Map.of("commanderFactions", "dcis-commander-factions",
                    "factions", "dcis-commander-factions"));
            return "dcis/pages/profileCommanderFactionsForm";
        }
        return PageSupport.redirect(request, tab(id, DcisProfileExtension.TAB_COMMANDER_FACTIONS));
    }

    /** The errors at the fields of the form (A11Y-16). */
    private void fieldErrors(final Model model, final InvalidUserProfileException invalid,
                             final Map<String, String> ids) {
        FormErrors errors = new FormErrors(new ArrayList<>(), ids);
        errors.addAll(invalid.violationCodes(), t);
        model.addAttribute(FormErrors.ATTRIBUTE, errors);
    }

    private ProfileBlacklistFormView blacklistForm(final HttpServletRequest request, final OperativeCaller caller,
                                                   final UserProfile profile, final Set<UUID> shown,
                                                   final Collection<UUID> blocked,
                                                   final String historyEntry, final List<String> errors) {
        UUID id = profile.getId();
        List<Option> candidates = query.blacklistCandidates(id, caller).stream()
                .map(entry -> new Option(entry.id().toString(), label(entry), blocked.contains(entry.id())))
                .toList();
        Frame frame = frame(request, caller);
        return new ProfileBlacklistFormView(frame, id.toString(), profile.getName(),
                frame.ctx() + path(id, DcisProfileExtension.TAB_BLACKLIST) + EDIT,
                frame.ctx() + tab(id, DcisProfileExtension.TAB_BLACKLIST), shown, candidates,
                historyEntry == null ? "" : historyEntry, errors);
    }

    private ProfileCommanderFactionsFormView commanderFactionsForm(
            final HttpServletRequest request, final OperativeCaller caller, final UserProfile profile,
            final Set<String> shown, final Set<String> chosen, final List<String> errors) {
        UUID id = profile.getId();
        Frame frame = frame(request, caller);
        CommanderFactionsView choices = factionViews.commanderFactions(factions(), chosen, true,
                frame.ctx() + path(id, DcisProfileExtension.TAB_COMMANDER_FACTIONS) + EDIT, shown);
        return new ProfileCommanderFactionsFormView(frame, id.toString(), profile.getName(),
                frame.ctx() + tab(id, DcisProfileExtension.TAB_COMMANDER_FACTIONS), choices, errors);
    }

    private List<Faction> factions() {
        return factionQuery.list(new PageRequest(0, FACTION_CHOICES)).content();
    }

    private String label(final BlacklistEntry entry) {
        return entry.name() != null ? entry.name() : t.text("userProfiles.blacklist.hidden", entry.id());
    }

    private Frame frame(final HttpServletRequest request, final OperativeCaller caller) {
        return views.frame(request, caller, selection.current(request));
    }

    /** The path of the profile below the context path, or of one of its sub-pages. */
    private static String path(final UUID id, final String sub) {
        return Frame.USER_PROFILES + "/" + id + (sub == null ? "" : "/" + sub);
    }

    /** The detail page of the profile with the tab shown first. */
    private static String tab(final UUID id, final String tab) {
        return path(id, null) + "?" + TAB + "=" + tab;
    }
}
