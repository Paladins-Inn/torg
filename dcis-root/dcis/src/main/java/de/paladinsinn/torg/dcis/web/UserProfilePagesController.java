/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.InvalidUserProfileException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileRolePolicy;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileVisibility;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Notice;
import de.paladinsinn.torg.dcis.web.model.UserProfileFormInput;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.web.model.CommanderFactionsView;
import de.paladinsinn.torg.dcis.web.model.UserProfileDetailView;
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
import org.springframework.web.servlet.View;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The user profile pages of the UI (ADR-056). The list, the detail page, and the history are public; the use cases
 * decide which profiles and fields the viewer sees. Editing, deactivating, and restoring is for the owner, judges, and
 * admins; changing roles for admins; reloading roles for judges and admins. Profiles are global: the faction of the
 * session does not filter them.
 */
@Controller
@RequiredArgsConstructor
public class UserProfilePagesController {
    /** The list of the profiles. */
    static final String LIST = UserProfileViewMapper.LIST;
    /** One profile by its UUID. */
    static final String BY_ID = LIST + "/{id:[0-9a-fA-F-]{36}}";
    private static final String VIEW_LIST = "dcis/pages/userProfileList";
    private static final String VIEW_RESULTS = "dcis/fragments/userProfileResults";
    private static final String VIEW_DETAIL = "dcis/pages/userProfileDetail";
    private static final String VIEW_FORM = "dcis/pages/userProfileForm";
    /** The most factions the choice of the commander factions offers. */
    private static final int FACTION_CHOICES = 100;

    private final UserProfileQuery query;
    private final UserProfileCommand command;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final UserProfileViewMapper profiles;
    private final FactionQuery factionQuery;
    private final FactionViewMapper factionViews;

    /**
     * @param role           only profiles with this role, for example {@code commander}; all roles if missing.
     * @param includeDeleted whether deactivated profiles are listed too (JUDGE and ADMIN only).
     * @param view           {@code tiles} for tiles, a table otherwise.
     * @param page           the page, starting at 1.
     * @param htmx           set by HTMX requests, which only need the result fragment, unless they restore the history.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the list page or, for HTMX, the result fragment.
     */
    @GetMapping({LIST, LIST + "/"})
    public String list(
            @RequestParam(required = false) final String role,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(required = false) final String view,
            @RequestParam(defaultValue = "1") final int page,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfileFilter filter = new UserProfileFilter(UserProfileViewMapper.roleFilter(role), includeDeleted);
        var found = query.list(filter, new PageRequest(Math.max(page, 1) - 1, UserProfileViewMapper.PAGE_SIZE),
                caller);
        model.addAttribute("view", profiles.list(frame(request, caller), filter, "tiles".equals(view), found,
                caller));
        HtmxRequests.vary(response);
        return HtmxRequests.partial(htmx, request) ? VIEW_RESULTS : VIEW_LIST;
    }

    /**
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the own profile.
     * @throws UserProfileNotFoundException if the user has no profile yet.
     */
    @GetMapping(LIST + "/me")
    public String me(final Authentication authentication, final HttpServletRequest request) {
        UserProfile own = query.findOwn(callers.from(authentication))
                .orElseThrow(() -> new UserProfileNotFoundException(null));
        return redirect(request, LIST + "/" + own.getId());
    }

    /**
     * @param id             the id of the profile.
     * @param tab            the tab to show first ({@code briefings}, {@code reports}, or {@code operatives};
     *                       {@code commander} is an alias of {@code briefings}, {@code handler} one of
     *                       {@code operatives}); the details if missing, unknown, or not available.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param model          the model.
     * @return the detail page.
     */
    @GetMapping(BY_ID)
    public String detail(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String tab,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        model.addAttribute("view", detailView(visible(id, caller), caller, request, null, null, tab,
                List.of()));
        return VIEW_DETAIL;
    }

    /**
     * @param id             the id of the profile.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the edit form.
     */
    @GetMapping(BY_ID + "/edit")
    public String editForm(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = managed(id, caller);
        model.addAttribute("view", profiles.form(frame(request, caller), profile,
                query.blacklistCandidates(id, caller), null, List.of()));
        return VIEW_FORM;
    }

    /**
     * Changes name, visibility, and blacklist; the roles stay.
     *
     * @param id             the id of the profile.
     * @param input          the submitted fields.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the profile, or the form with the errors.
     */
    @PostMapping(BY_ID + "/edit")
    public String edit(
            @PathVariable final UUID id,
            @ModelAttribute final UserProfileFormInput input,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        visible(id, caller);
        try {
            Set<UUID> added = new HashSet<>(input.blocked());
            added.removeAll(visible(id, caller).getBlacklist());
            command.update(id, new UserProfileChanges(input.version(), input.name(), input.visible(),
                    Set.copyOf(input.blocked()), PageSupport.blankToNull(input.timeZone())), input.historyEntry(),
                    caller);
            // A judge on the new blacklist keeps the arbitrations of the user: the toast says so (ADR-060).
            boolean judgeStays = !added.isEmpty() && !query.arbitrationsKeepingJudge(id, added, caller).isEmpty();
            return redirect(request, judgeStays ? Notice.ARBITRATION_JUDGE_STAYS.at(LIST + "/" + id)
                    : LIST + "/" + id);
        } catch (InvalidUserProfileException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute("view", profiles.form(frame(request, caller), visible(id, caller),
                    query.blacklistCandidates(id, caller), input, profiles.errors(invalid)));
            return VIEW_FORM;
        }
    }

    /**
     * Deactivates the profile after the confirmation of the modal.
     *
     * @param id             the id of the profile.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the profile.
     */
    @PostMapping(BY_ID + "/delete")
    public String delete(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        OperativeCaller caller = callers.from(authentication);
        visible(id, caller);
        command.delete(id, caller);
        return redirect(request, LIST + "/" + id);
    }

    /**
     * Activates the deactivated profile again.
     *
     * @param id             the id of the profile.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the profile.
     */
    @PostMapping(BY_ID + "/restore")
    public String restore(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        OperativeCaller caller = callers.from(authentication);
        visible(id, caller);
        command.restore(id, caller);
        return redirect(request, LIST + "/" + id);
    }

    /**
     * Changes the roles at Keycloak and in the profile. The form shows only the roles that the viewer may set
     * ({@link UserProfileRolePolicy#settableRoles}): an admin sees all, an orga only {@code JUDGE}. The roles without
     * a box stay as they are. A sent role that the viewer may not set goes to the use case, which refuses it.
     *
     * @param id             the id of the profile.
     * @param roles          the checked roles.
     * @param version        the version the admin opened.
     * @param historyEntry   the text of the history entry; blank for the default text.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the profile, or the detail page with the errors.
     */
    @PostMapping(BY_ID + "/roles")
    public String changeRoles(
            @PathVariable final UUID id,
            @RequestParam(required = false) final List<String> roles,
            @RequestParam(required = false) final Integer version,
            @RequestParam(required = false) final String historyEntry,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = visible(id, caller);
        Set<UserRole> settable = UserProfileRolePolicy.settableRoles(caller, profile);
        Set<UserRole> requested = EnumSet.noneOf(UserRole.class);
        profile.getRoles().stream().filter(role -> !settable.contains(role)).forEach(requested::add);
        // A sent role that the viewer may not set is kept, so that the use case refuses it (strict, 403).
        Optional.ofNullable(roles).orElse(List.of()).stream().map(UserRole::of).flatMap(Optional::stream)
                .forEach(requested::add);
        try {
            command.changeRoles(id, requested, version, historyEntry, caller);
            return redirect(request, LIST + "/" + id);
        } catch (InvalidUserProfileException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute("view", detailView(visible(id, caller), caller, request, requested, historyEntry,
                    null, profiles.errors(invalid)));
            return VIEW_DETAIL;
        }
    }

    /**
     * The self-service of the roles: the owner sets {@code HANDLER} and {@code COMMANDER} of the own profile.
     *
     * @param id             the id of the own profile.
     * @param roles          the checked self-service roles.
     * @param version        the version the owner opened.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the profile, or the detail page with the errors.
     */
    @PostMapping(BY_ID + "/own-roles")
    public String changeOwnRoles(
            @PathVariable final UUID id,
            @RequestParam(required = false) final List<String> roles,
            @RequestParam(required = false) final Integer version,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Set<UserRole> requested = EnumSet.noneOf(UserRole.class);
        Optional.ofNullable(roles).orElse(List.of()).stream().map(UserRole::of).flatMap(Optional::stream)
                .forEach(requested::add);
        visible(id, caller);
        try {
            command.changeOwnRoles(id, requested, version, caller);
            return redirect(request, LIST + "/" + id);
        } catch (InvalidUserProfileException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute("view", detailView(visible(id, caller), caller, request, null, null, null,
                    profiles.errors(invalid)));
            return VIEW_DETAIL;
        }
    }

    /**
     * The holder resigns the role {@code JUDGE} or {@code ORGA} of the own profile.
     *
     * @param id             the id of the own profile.
     * @param role           the role to resign.
     * @param version        the version the owner opened.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the profile, or the detail page with the errors.
     */
    @PostMapping(BY_ID + "/resign")
    public String resign(
            @PathVariable final UUID id,
            @RequestParam(required = false) final String role,
            @RequestParam(required = false) final Integer version,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        visible(id, caller);
        try {
            command.resign(id, UserRole.of(role).orElse(null), version, caller);
            return redirect(request, LIST + "/" + id);
        } catch (InvalidUserProfileException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute("view", detailView(visible(id, caller), caller, request, null, null, null,
                    profiles.errors(invalid)));
            return VIEW_DETAIL;
        }
    }

    /**
     * Reads the roles from Keycloak into the profile (JUDGE and ADMIN).
     *
     * @param id             the id of the profile.
     * @param authentication the signed in user.
     * @param request        the request.
     * @return a redirect to the profile.
     */
    @PostMapping(BY_ID + "/roles/reload")
    public String reloadRoles(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        OperativeCaller caller = callers.from(authentication);
        visible(id, caller);
        command.reloadRoles(id, caller);
        return redirect(request, LIST + "/" + id);
    }

    /**
     * Changes the factions for which the commander runs missions and notes to operatives (owner and admins).
     *
     * @param id             the id of the profile.
     * @param factions       the checked factions; none clears the choice.
     * @param version        the version the user opened.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the Missions tab, or the detail page with the errors.
     */
    @PostMapping(BY_ID + "/commander-factions")
    public String changeCommanderFactions(
            @PathVariable final UUID id,
            @RequestParam(required = false) final List<String> factions,
            @RequestParam(required = false) final Integer version,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        visible(id, caller);
        try {
            command.updateCommanderFactions(id, Set.copyOf(Optional.ofNullable(factions).orElse(List.of())), version,
                    caller);
            return redirect(request, LIST + "/" + id + "?tab=" + UserProfileDetailView.TAB_BRIEFINGS);
        } catch (InvalidUserProfileException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute("view", detailView(visible(id, caller), caller, request, null, null,
                    UserProfileDetailView.TAB_BRIEFINGS, profiles.errors(invalid)));
            return VIEW_DETAIL;
        }
    }

    private Object detailView(
            final UserProfile profile, final OperativeCaller caller, final HttpServletRequest request,
            final Set<UserRole> roleInput, final String roleHistory, final String tab, final List<String> errors) {
        List<BlacklistEntry> blacklisted = UserProfileVisibility.manages(caller, profile)
                ? query.blacklisted(profile.getId(), caller) : List.of();
        Frame frame = frame(request, caller);
        CommanderFactionsView commanderFactions = null;
        // The mapper drops the choice again if the viewer may not see the commander tabs.
        if (!caller.isAnonymous() && profile.hasRole(UserRole.COMMANDER)) {
            commanderFactions = factionViews.commanderFactions(
                    factionQuery.list(new PageRequest(0, FACTION_CHOICES)).content(), profile.getCommanderFactions(),
                    UserProfileVisibility.changesCommanderFactions(caller, profile),
                    frame.ctx() + LIST + "/" + profile.getId() + "/commander-factions", profile.getVersion());
        }
        return profiles.detail(frame, profile, blacklisted, caller, roleInput, roleHistory, tab,
                commanderFactions, errors);
    }

    /**
     * A profile the viewer may not see answers 404 like an unknown one; a change the viewer may not make answers 403
     * (the use case decides).
     */
    private UserProfile visible(final UUID id, final OperativeCaller caller) {
        return HiddenProfiles.visible(query, id, caller);
    }

    /** The form is shown to the managers of the profile only; the use case checks it again when the form is sent. */
    private UserProfile managed(final UUID id, final OperativeCaller caller) {
        UserProfile profile = visible(id, caller);
        if (!UserProfileVisibility.manages(caller, profile)) {
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        return profile;
    }

    private Frame frame(final HttpServletRequest request, final OperativeCaller caller) {
        return views.frame(request, caller, selection.current(request));
    }

    private static String redirect(final HttpServletRequest request, final String path) {
        request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:" + path;
    }
}
