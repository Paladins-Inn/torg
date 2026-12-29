/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.IssuedLinkCode;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.security.LoginReturnTo;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.UserProfileViews.ProfileFormInput;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.View;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The shared profile pages (ADR-064) below {@code torg.security.web.base-path} (default {@value
 * UserProfileWebSettings#DEFAULT_BASE_PATH}): "me", the list of the profiles (admin, and the lean list of the roles of
 * the profile list of the role policy), the detail page with its tabs, the edit form of the own data, the DriveThruRPG
 * key and the Discord link of the owner (each with a switch of the application), the role form of the role policy with
 * the resignation of the owner, the lifecycle of the admin, the managers, and the restore roles, and the history with
 * its manual entries (ADR-053). Full pages
 * render the layout view of the application ({@link UserProfilePage}); the tabs are fragments that HTMX loads. Thin
 * controller: the use cases decide every permission; this controller only hides the forms that the viewer may not send.
 * A profile that the viewer may not see answers like a missing one.
 */
@Controller
@RequestMapping("${torg.security.web.base-path:" + UserProfileWebSettings.DEFAULT_BASE_PATH + "}")
@RequiredArgsConstructor
public class UserProfilePagesController {
    /** One profile by its id. */
    static final String BY_ID = "/{id:[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}}";
    /** The form field of the roles that the form showed as checked. */
    static final String SHOWN_ROLES = "shownRoles";
    private static final String VIEW_RESULTS = "torg/user-profile/results";
    private static final String VIEW_HISTORY = HistoryView.VIEW;
    private static final String ATTRIBUTE = "attribute.";
    /** The marker of the check box of the public visibility in the edit form. */
    private static final String VISIBILITY_OFFERED = "_publiclyVisible";

    private final UserProfileQuery query;
    private final UserProfileCommand command;
    private final DiscordLink discord;
    private final AccountLifecycle lifecycle;
    private final ProfileAccess access;
    private final SecurityCallerFactory callers;
    private final UserProfileViews views;
    private final UserProfileWebSettings settings;

    /**
     * @param text           the search text.
     * @param role           only profiles with this role; all roles if blank.
     * @param includeLocked  whether locked profiles are listed too (admin only).
     * @param includeClosed  whether closed profiles are listed too (admin only).
     * @param page           the page, starting at 1.
     * @param htmx           set by HTMX requests, which only need the result fragment.
     * @param authentication the viewer.
     * @param request        the request.
     * @param model          the model.
     * @return the list page or, for HTMX, the result fragment; the parameter {@code size} selects the page size.
     */
    @GetMapping({"", "/"})
    @SuppressWarnings("java:S107") // a list handler takes its filter parameters and the servlet objects
    public String list(
            @RequestParam(required = false) final String text,
            @RequestParam(required = false) final String role,
            @RequestParam(defaultValue = "false") final boolean includeLocked,
            @RequestParam(defaultValue = "false") final boolean includeClosed,
            @RequestParam(defaultValue = "1") final int page,
            @RequestHeader(name = "HX-Request", required = false) final String htmx,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        SecurityCaller caller = callers.from(authentication);
        UserProfileFilter filter = new UserProfileFilter(role == null || role.isBlank() ? null : role.strip(), text,
                includeLocked, includeClosed, query.listChoice(request::getParameter, caller));
        var found = query.list(filter, new PageRequest(Math.max(page, 1) - 1,
                pageSize(request, caller, settings.listPageSize())), caller);
        UserProfileTexts t = texts();
        var view = views.list(request, filter, found, caller, t);
        if (htmx != null && request.getHeader("HX-History-Restore-Request") == null) {
            model.addAttribute("view", view);
            model.addAttribute("t", t);
            return VIEW_RESULTS;
        }
        return page(model, t.text("user-profile.list.title"), UserProfilePage.Kind.LIST, view, t);
    }

    /**
     * @param authentication the viewer.
     * @param request        the request.
     * @return a redirect to the own profile; to the login if the viewer has no profile, which returns here after the
     *         login.
     */
    @GetMapping("/me")
    public String me(final Authentication authentication, final HttpServletRequest request) {
        Optional<UserProfile> own = query.findOwn(callers.from(authentication));
        return own.map(profile -> redirect(request, path(profile.getId())))
                .orElseGet(() -> redirect(request,
                        LoginReturnTo.link(settings.loginPath(), settings.basePath() + "/me")));
    }

    /**
     * @param id             the id of the profile.
     * @param tab            the tab to show first; the details if missing, unknown, or not available.
     * @param authentication the viewer.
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
        SecurityCaller caller = callers.from(authentication);
        return detailPage(model, request, query.get(id, caller), caller, tab, List.of(), null);
    }

    /**
     * @param id             the id of the profile.
     * @param authentication the owner or an admin.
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
        SecurityCaller caller = callers.from(authentication);
        UserProfile profile = managed(id, caller);
        UserProfileTexts t = texts();
        return page(model, t.text("user-profile.form.title"), UserProfilePage.Kind.FORM,
                views.form(request, profile, t, null, List.of(), query.editableAttributes(id, caller),
                        access.seesContactData(caller, profile)), t);
    }

    /**
     * Changes name, visibility, time zone, the preferred notification channel (owner and admin only), and the
     * attributes of the profile extensions.
     *
     * @param id             the id of the profile.
     * @param name           the name.
     * @param publiclyVisible whether everyone may see the profile; a browser sends nothing for an unchecked box.
     * @param visibilityOffered the marker of the check box: present if the form offered it. Without the box and the
     *                       marker, and if the application hides the visibility, the stored value stays.
     * @param timeZone       the time zone of the web UI.
     * @param preferredNotificationChannel the preferred notification channel; absent keeps the stored one, like an
     *                       application that hides it.
     * @param parameters     all form fields; {@code attribute.<name>} carries an attribute.
     * @param authentication the owner or an admin.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the profile, or the form with the errors.
     */
    @PostMapping(BY_ID + "/edit")
    @SuppressWarnings("java:S107") // a form handler takes its request parameters and the servlet objects
    public String edit(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "") final String name,
            @RequestParam(required = false) final Boolean publiclyVisible,
            @RequestParam(name = VISIBILITY_OFFERED, required = false) final String visibilityOffered,
            @RequestParam(required = false) final String timeZone,
            @RequestParam(required = false) final String preferredNotificationChannel,
            @RequestParam final Map<String, String> parameters,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        SecurityCaller caller = callers.from(authentication);
        UserProfile profile = managed(id, caller);
        Map<String, String> attributes = new HashMap<>();
        parameters.forEach((key, value) -> {
            if (key.startsWith(ATTRIBUTE)) {
                attributes.put(key.substring(ATTRIBUTE.length()), value);
            }
        });
        String zone = timeZone == null || timeZone.isBlank() ? null : timeZone;
        boolean visible = visibility(profile, publiclyVisible, visibilityOffered != null);
        String channel = settings.notificationChannel() ? preferredNotificationChannel : null;
        try {
            command.update(id, new UserProfileChanges(name, visible, zone, attributes, channel), caller);
            return redirect(request, path(id));
        } catch (InvalidProfileException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            UserProfileTexts t = texts();
            return page(model, t.text("user-profile.form.title"), UserProfilePage.Kind.FORM,
                    views.form(request, profile, t,
                            new ProfileFormInput(name, visible, zone, attributes, channel),
                            invalid.getViolations(), query.editableAttributes(id, caller),
                            access.seesContactData(caller, profile)), t, views.fieldErrors(invalid.getViolations(), t));
        }
    }

    /**
     * Stores the DriveThruRPG API key of the owner; the page never shows it again.
     *
     * @param id             the id of the own profile.
     * @param key            the key.
     * @param authentication the owner.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the connections tab, or the detail page with the errors.
     */
    @PostMapping(BY_ID + "/drivethrurpg-key")
    public String setDriveThruRpgKey(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "") final String key,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        requireDriveThruKey(id);
        SecurityCaller caller = callers.from(authentication);
        try {
            command.setDriveThruRpgApiKey(id, key, caller);
            return redirect(request, path(id) + "?tab=" + UserProfileViews.TAB_CONNECTIONS);
        } catch (InvalidProfileException invalid) {
            return rejected(response, model, request, id, caller, UserProfileViews.TAB_CONNECTIONS,
                    invalid.getViolations());
        }
    }

    /**
     * @param id             the id of the own profile.
     * @param authentication the owner.
     * @param request        the request.
     * @return a redirect to the connections tab.
     */
    @PostMapping(BY_ID + "/drivethrurpg-key/delete")
    public String removeDriveThruRpgKey(
            @PathVariable final UUID id, final Authentication authentication, final HttpServletRequest request) {
        requireDriveThruKey(id);
        command.removeDriveThruRpgApiKey(id, callers.from(authentication));
        return redirect(request, path(id) + "?tab=" + UserProfileViews.TAB_CONNECTIONS);
    }

    /**
     * Issues a one-time code for the Discord link and shows it once on the connections tab.
     *
     * @param id             the id of the own profile.
     * @param authentication the owner.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the detail page with the code.
     */
    @PostMapping(BY_ID + "/discord/code")
    public String issueDiscordCode(
            @PathVariable final UUID id,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        requireDiscordLink(id);
        SecurityCaller caller = callers.from(authentication);
        IssuedLinkCode code = discord.issueCode(id, caller);
        // The page carries the code: no cache may keep it.
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        return detailPage(model, request, query.get(id, caller), caller, UserProfileViews.TAB_CONNECTIONS, List.of(),
                code);
    }

    /**
     * @param id             the id of the profile.
     * @param authentication the owner or an admin.
     * @param request        the request.
     * @return a redirect to the connections tab.
     */
    @PostMapping(BY_ID + "/discord/delete")
    public String unlinkDiscord(
            @PathVariable final UUID id, final Authentication authentication, final HttpServletRequest request) {
        requireDiscordLink(id);
        discord.unlink(id, callers.from(authentication));
        return redirect(request, path(id) + "?tab=" + UserProfileViews.TAB_CONNECTIONS);
    }

    /**
     * Changes the roles. The form offers only the roles that the viewer grants and revokes; the roles without a box
     * stay as they are. Only the difference between the shown and the checked roles counts: a role that somebody else
     * revoked meanwhile does not come back, and one that somebody else granted stays. A sent
     * role that the viewer may not change goes to the use case, which refuses it.
     *
     * @param id             the id of the profile.
     * @param roles          the checked roles.
     * @param shownRoles     the roles that the form showed as checked; a form without them revokes none.
     * @param parameters     all form fields; {@code scope-<family>} grants a new role of a scoped family.
     * @param authentication the viewer.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the profile, or the detail page with the errors.
     */
    @PostMapping(BY_ID + "/roles")
    @SuppressWarnings("java:S107") // a form handler takes its request parameters and the servlet objects
    public String changeRoles(
            @PathVariable final UUID id,
            @RequestParam(required = false) final List<String> roles,
            @RequestParam(name = SHOWN_ROLES, required = false) final List<String> shownRoles,
            @RequestParam final Map<String, String> parameters,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        SecurityCaller caller = callers.from(authentication);
        UserProfile profile = query.get(id, caller);
        List<String> checked = Optional.ofNullable(roles).orElse(List.of());
        List<String> shown = Optional.ofNullable(shownRoles).orElse(List.of());
        Set<String> requested = new LinkedHashSet<>(profile.getRoles());
        shown.stream().filter(role -> !checked.contains(role)).forEach(requested::remove);
        checked.stream().filter(role -> !shown.contains(role)).forEach(requested::add);
        access.policy().changeableFamilies(caller.roles()).forEach(family -> {
            String scope = parameters.get("scope-" + family);
            if (scope != null && !scope.isBlank()) {
                requested.add(family + "/" + scope.strip());
            }
        });
        try {
            command.changeRoles(id, requested, caller);
            return redirect(request, path(id));
        } catch (InvalidProfileException invalid) {
            return rejected(response, model, request, id, caller, null, invalid.getViolations());
        }
    }

    /**
     * The owner resigns a role of the own profile (ADR-056).
     *
     * @param id             the id of the own profile.
     * @param role           the resignable role.
     * @param authentication the owner.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the profile, or the detail page with the errors.
     */
    @PostMapping(BY_ID + "/roles/resign")
    public String resignRole(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "") final String role,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        SecurityCaller caller = callers.from(authentication);
        try {
            command.resignRole(id, role, caller);
            return redirect(request, path(id));
        } catch (InvalidProfileException invalid) {
            return rejected(response, model, request, id, caller, null, invalid.getViolations());
        }
    }

    /**
     * @param id             the id of the profile.
     * @param authentication an admin or a manager.
     * @param request        the request.
     * @return a redirect to the profile.
     */
    @PostMapping(BY_ID + "/roles/reload")
    public String reloadRoles(
            @PathVariable final UUID id, final Authentication authentication, final HttpServletRequest request) {
        command.reloadRoles(id, callers.from(authentication));
        return redirect(request, path(id));
    }

    /**
     * @param id             the id of the profile.
     * @param authentication an admin; never for the own profile.
     * @param request        the request.
     * @return a redirect to the profile.
     */
    @PostMapping(BY_ID + "/lock")
    public String lock(@PathVariable final UUID id, final Authentication authentication,
                       final HttpServletRequest request) {
        command.lock(id, callers.from(authentication));
        return redirect(request, path(id));
    }

    /**
     * @param id             the id of the profile.
     * @param authentication an admin.
     * @param request        the request.
     * @return a redirect to the profile.
     */
    @PostMapping(BY_ID + "/unlock")
    public String unlock(@PathVariable final UUID id, final Authentication authentication,
                         final HttpServletRequest request) {
        command.unlock(id, callers.from(authentication));
        return redirect(request, path(id));
    }

    /**
     * Closes the account; it is purged after the retention period unless an admin restores it or sets a retention hold. The use case decides:
     * the owner closes the own account, an admin the account of somebody else.
     *
     * @param id             the id of the profile.
     * @param authentication the owner or an admin; an admin never for the own profile.
     * @param request        the request.
     * @return a redirect to the profile.
     */
    @PostMapping(BY_ID + "/close")
    public String close(@PathVariable final UUID id, final Authentication authentication,
                        final HttpServletRequest request) {
        lifecycle.close(id, callers.from(authentication));
        return redirect(request, path(id));
    }

    /**
     * @param id             the id of the profile.
     * @param authentication an admin.
     * @param request        the request.
     * @return a redirect to the profile.
     */
    @PostMapping(BY_ID + "/restore")
    public String restore(@PathVariable final UUID id, final Authentication authentication,
                          final HttpServletRequest request) {
        command.restore(id, callers.from(authentication));
        return redirect(request, path(id));
    }

    /**
     * @param id             the id of the profile.
     * @param hold           whether the account is kept beyond its purge time.
     * @param authentication an admin.
     * @param request        the request.
     * @return a redirect to the profile.
     */
    @PostMapping(BY_ID + "/retention-hold")
    public String retentionHold(@PathVariable final UUID id, @RequestParam final boolean hold,
                                final Authentication authentication, final HttpServletRequest request) {
        lifecycle.setRetentionHold(id, hold, callers.from(authentication));
        return redirect(request, path(id));
    }

    /**
     * @param id             the id of the profile.
     * @param page           the page, starting at 1.
     * @param authentication the owner or an admin.
     * @param request        the request.
     * @param model          the model.
     * @return the fragment of the history tab; the parameter {@code size} selects the page size.
     */
    @GetMapping(BY_ID + "/" + UserProfileViews.TAB_HISTORY)
    public String history(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "1") final int page,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        SecurityCaller caller = callers.from(authentication);
        return historyFragment(model, request, id, Math.max(page, 1) - 1, caller, null, List.of());
    }

    /**
     * Adds a manual entry to the history (ADR-053) and answers with the first page of the history tab.
     *
     * @param id             the id of the profile.
     * @param visibility     the visibility: {@code public}, {@code private}, or {@code secret}.
     * @param data           the text.
     * @param authentication a viewer with a profile who reads the history.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the fragment of the history tab, with the errors if the entry was not added.
     */
    @PostMapping(BY_ID + "/" + UserProfileViews.TAB_HISTORY)
    @SuppressWarnings("java:S107") // a form handler takes its request parameters and the servlet objects
    public String addHistoryEntry(
            @PathVariable final UUID id,
            @RequestParam(defaultValue = "") final String visibility,
            @RequestParam(defaultValue = "") final String data,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        SecurityCaller caller = callers.from(authentication);
        try {
            command.addHistoryEntry(id, HistoryVisibility.ofSlug(visibility).orElse(null), data, caller);
            return historyFragment(model, request, id, 0, caller, null, List.of());
        } catch (InvalidProfileException invalid) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            return historyFragment(model, request, id, 0, caller, data, invalid.getViolations());
        }
    }

    @SuppressWarnings("java:S107") // the fragment combines the page, the viewer, and the errors of the form
    private String historyFragment(final Model model, final HttpServletRequest request, final UUID id,
                                   final int page, final SecurityCaller caller, final String data,
                                   final List<Violation> violations) {
        model.addAttribute("view", views.history(request, id,
                query.history(id, new PageRequest(page, pageSize(request, caller, PageSize.HISTORY)), caller),
                query.manualHistoryVisibilities(id, caller), data, violations, texts()));
        return VIEW_HISTORY;
    }

    /**
     * The tab of a profile extension of the application: its template receives the parameter {@code context}.
     *
     * @param id             the id of the profile.
     * @param tab            the id of the tab.
     * @param authentication the owner or an admin.
     * @param request        the request.
     * @param model          the model.
     * @return the template of the extension.
     */
    @GetMapping(BY_ID + "/" + UserProfileViews.EXTENSION_TABS + "/{tab}")
    public String extensionTab(
            @PathVariable final UUID id,
            @PathVariable final String tab,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        SecurityCaller caller = callers.from(authentication);
        UserProfile profile = query.get(id, caller);
        // The profile extensions decide which tabs the viewer sees; a hidden tab answers like a missing profile.
        ProfileExtension.ProfilePageFragment fragment = views.fragments(views.fragmentViewer(profile, caller)).stream()
                .filter(candidate -> candidate.tab().equals(tab)).findFirst()
                .orElseThrow(() -> new ProfileNotFoundException(id));
        model.addAttribute("context", views.fragmentContext(request, profile, caller, texts()));
        return fragment.template();
    }

    private String rejected(final HttpServletResponse response, final Model model, final HttpServletRequest request,
                            final UUID id, final SecurityCaller caller, final String tab,
                            final List<Violation> violations) {
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        return detailPage(model, request, query.get(id, caller), caller, tab, violations, null);
    }

    @SuppressWarnings("java:S107") // the page combines the profile, the viewer, and the state of the forms
    private String detailPage(final Model model, final HttpServletRequest request, final UserProfile profile,
                              final SecurityCaller caller, final String tab, final List<Violation> violations,
                              final IssuedLinkCode code) {
        UserProfileTexts t = texts();
        return page(model, profile.getName(), UserProfilePage.Kind.DETAIL,
                views.detail(request, profile, caller, t, tab, views.messages(violations, t), code,
                        query.visibleAttributes(profile, caller)), t, views.fieldErrors(violations, t));
    }

    /** The visibility of the sent form; the stored one if the form did not offer it or the application hides it. */
    private boolean visibility(final UserProfile stored, final Boolean sent, final boolean offered) {
        if (!settings.publicVisibility() || sent == null && !offered) {
            return stored.isPubliclyVisible();
        }
        return Boolean.TRUE.equals(sent);
    }

    /** A switched off Discord link answers like a missing page. */
    private void requireDiscordLink(final UUID id) {
        if (!settings.discordLink()) {
            throw new ProfileNotFoundException(id);
        }
    }

    /** A switched off DriveThruRPG key answers like a missing page. */
    private void requireDriveThruKey(final UUID id) {
        if (!settings.driveThruKey()) {
            throw new ProfileNotFoundException(id);
        }
    }

    /** The form is shown to the owner, the admin, and the managers only; the use case checks it again. */
    private UserProfile managed(final UUID id, final SecurityCaller caller) {
        UserProfile profile = query.get(id, caller);
        if (!access.manages(caller, profile)) {
            throw new ProfileNotFoundException(id);
        }
        return profile;
    }

    private String page(final Model model, final String title, final UserProfilePage.Kind kind, final Object view,
                        final UserProfileTexts t) {
        return page(model, title, kind, view, t, UserProfileFieldErrors.none());
    }

    @SuppressWarnings("java:S107") // the page combines the view and the errors of its form
    private String page(final Model model, final String title, final UserProfilePage.Kind kind, final Object view,
                        final UserProfileTexts t, final UserProfileFieldErrors errors) {
        model.addAttribute(UserProfilePage.MODEL, new UserProfilePage(title, kind, view, t, errors));
        return settings.layoutView();
    }

    /**
     * The page size of the request, else the one that the session keeps for all lists, else the one without a choice
     * (ADR-054). The session keeps a new choice of a signed-in viewer only, so an anonymous reader gets no session.
     */
    private static int pageSize(final HttpServletRequest request, final SecurityCaller caller, final PageSize fallback) {
        String requested = request.getParameter(PageSize.PARAMETER);
        HttpSession session = request.getSession(false);
        String stored = session != null && session.getAttribute(PageSize.SESSION_ATTRIBUTE) instanceof String value
                ? value : null;
        if (!caller.isAnonymous()) {
            PageSize.of(requested).map(PageSize::value).filter(value -> !value.equals(stored))
                    .ifPresent(value -> request.getSession().setAttribute(PageSize.SESSION_ATTRIBUTE, value));
        }
        return PageSize.resolve(requested, stored, fallback).limit();
    }

    private static UserProfileTexts texts() {
        return UserProfileTexts.forLocale(LocaleContextHolder.getLocale());
    }

    /** The path of a profile without the context path, which the redirect adds. */
    private String path(final UUID id) {
        return settings.basePath() + "/" + id;
    }

    private static String redirect(final HttpServletRequest request, final String path) {
        request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:" + path;
    }
}
