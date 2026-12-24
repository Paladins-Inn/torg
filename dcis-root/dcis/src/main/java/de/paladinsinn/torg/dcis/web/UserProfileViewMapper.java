/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.TimeZoneOption;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDataException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileRolePolicy;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileVisibility;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.CommanderFactionsView;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.OwnRolesView;
import de.paladinsinn.torg.dcis.web.model.UserProfileDetailView;
import de.paladinsinn.torg.dcis.web.model.UserProfileFormInput;
import de.paladinsinn.torg.dcis.web.model.UserProfileFormView;
import de.paladinsinn.torg.dcis.web.model.UserProfileListView;
import de.paladinsinn.torg.dcis.web.model.UserProfileRow;
import de.paladinsinn.torg.dcis.web.model.Paging;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Builds the view models of the user profile pages (ADR-056). Every field that the viewer may not see stays out of the
 * model, so the templates can not show it by mistake.
 */
@Component
public class UserProfileViewMapper {
    /** Profiles per list page. */
    public static final int PAGE_SIZE = 20;
    /** The path of the user profile pages. */
    public static final String LIST = "/user-profile";

    private final MessageLocalizer t;
    private final HistoryQuery history;
    /** The time functions of the user: the options of the time zone select (ADR-044). */
    private final UserTime time;

    /**
     * @param t       the localizer.
     * @param history the history texts.
     * @param time    the time functions in the zone and language of the user.
     */
    @Autowired
    public UserProfileViewMapper(final MessageLocalizer t, final HistoryQuery history, final UserTime time) {
        this.t = t;
        this.history = history;
        this.time = time;
    }

    // Explicit constructor: it keeps the configured default zone torg.i18n.time-zone (tests, older callers).
    public UserProfileViewMapper(final MessageLocalizer t, final HistoryQuery history) {
        this(t, history, FormDates.configured(new TorgI18nProperties()));
    }

    /**
     * @param role the role.
     * @return the translated name of the role.
     */
    public String role(final UserRole role) {
        return t.text("userProfiles.role." + role.getGroup());
    }

    private List<String> roles(final UserProfile profile) {
        return profile.getRoles().stream().map(this::role).toList();
    }

    /**
     * @param frame  the layout data.
     * @param filter the active filter.
     * @param tiles  whether the profiles are shown as tiles.
     * @param page   the profiles of the page (zero based).
     * @param caller the viewer.
     * @return the list page.
     */
    public UserProfileListView list(final Frame frame, final UserProfileFilter filter, final boolean tiles,
                                    final Page<UserProfile> page, final OperativeCaller caller) {
        List<UserProfileRow> rows = page.content().stream()
                .map(profile -> new UserProfileRow(url(frame, profile.getId()), profile.getName(), roles(profile),
                        profile.isPubliclyVisible(), profile.isDeleted(),
                        UserProfileVisibility.manages(caller, profile), url(frame, profile.getId()) + "/edit"))
                .toList();
        List<Option> roleOptions = new ArrayList<>();
        roleOptions.add(new Option("", t.text("userProfiles.filter.all"), filter.role() == null));
        Arrays.stream(UserRole.values())
                .forEach(role -> roleOptions.add(new Option(role.getGroup(), role(role), role == filter.role())));
        return new UserProfileListView(frame, rows, tiles, roleOptions, filter.includeDeleted(),
                UserProfileVisibility.listsDeleted(caller), pageUrl(frame, filter, false, 1),
                pageUrl(frame, filter, true, 1), Paging.of(page, number -> pageUrl(frame, filter, tiles, number)));
    }

    private static String pageUrl(final Frame frame, final UserProfileFilter filter, final boolean tiles,
                                  final int page) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(frame.ctx() + LIST);
        if (filter.role() != null) {
            builder.queryParam("role", filter.role().getGroup());
        }
        if (filter.includeDeleted()) {
            builder.queryParam("includeDeleted", true);
        }
        if (tiles) {
            builder.queryParam("view", "tiles");
        }
        return builder.queryParam("page", page).toUriString();
    }

    /**
     * @param frame       the layout data.
     * @param profile     the profile.
     * @param blacklisted the blocked profiles; only read if the viewer manages the profile. A profile the viewer may
     *                    not see has no name and shows as hidden.
     * @param caller      the viewer.
     * @param roleInput   the roles to show checked again after a rejected change; {@code null} for the stored ones.
     * @param roleHistory the text of the role history entry to show again; {@code null} for none.
     * @param tab         the requested tab; an unknown or unavailable tab shows the details.
     * @param commanderFactions the commander factions of the Commander tab; ignored if the tab is hidden.
     * @param errors      the errors of the role form.
     * @return the detail page.
     */
    public UserProfileDetailView detail(
            final Frame frame, final UserProfile profile, final List<BlacklistEntry> blacklisted,
            final OperativeCaller caller, final Set<UserRole> roleInput, final String roleHistory,
            final String tab, final CommanderFactionsView commanderFactions, final List<String> errors) {
        String base = url(frame, profile.getId());
        boolean manages = UserProfileVisibility.manages(caller, profile);
        boolean contact = UserProfileVisibility.seesContact(caller, profile);
        boolean identity = UserProfileVisibility.seesIdentity(caller);
        Set<UserRole> checked = roleInput != null ? roleInput : profile.getRoles();
        // An admin sets every role with the role form; another owner uses the self-service of the own profile.
        boolean selfService = UserProfileVisibility.owns(caller, profile)
                && !UserProfileVisibility.changesRoles(caller);
        Set<UserRole> settable = selfService ? Set.of() : UserProfileRolePolicy.settableRoles(caller, profile);
        List<Option> roleChoices = Arrays.stream(UserRole.values()).filter(settable::contains)
                .map(role -> new Option(role.name(), role(role), checked.contains(role))).toList();
        // The tabs depend on the roles of the shown profile, not on those of the viewer. The briefings and reports of a
        // commander are read by the commander and the managers only (ADR-056).
        boolean commanderTabs = commanderTabs(profile, caller);
        boolean handlerTab = profile.hasRole(UserRole.HANDLER);
        String activeTab = activeTab(tab, commanderTabs, handlerTab);
        return new UserProfileDetailView(frame, profile.getId().toString(), profile.getName(), profile.getUserName(),
                roles(profile), profile.isPubliclyVisible(), t.date(profile.getCreated()), t.date(profile.getModified()),
                profile.isDeleted() ? t.date(profile.getDeleted()) : null,
                contact ? profile.getEmail() : null, contact ? profile.getDiscordId() : null, contact,
                manages ? zoneLabel(profile.getTimeZone()) : null,
                identity ? profile.getIssuer() : null, identity ? profile.getSubject() : null,
                manages ? blacklisted.stream().map(this::label).toList() : null,
                manages, roleChoices, UserProfileVisibility.reloadsRoles(caller), profile.getVersion(),
                roleHistory == null ? "" : roleHistory,
                base + "/edit", base + "/delete", base + "/restore", base + "/roles", base + "/roles/reload",
                base + "/history",
                commanderTabs ? frame.profileBriefingsUrl(profile.getId()) : null,
                commanderTabs ? frame.profileReportsUrl(profile.getId()) : null,
                handlerTab ? frame.profileOperativesUrl(profile.getId()) : null, activeTab,
                commanderTabs ? commanderFactions : null, errors,
                selfService ? ownRoles(base, profile, caller) : null);
    }

    /** The self-service roles and the resignations of the own profile (ADR-056). */
    private OwnRolesView ownRoles(final String base, final UserProfile profile, final OperativeCaller caller) {
        List<Option> roles = UserProfileRolePolicy.SELF_SERVICE.stream()
                .map(role -> new Option(role.name(), role(role), profile.hasRole(role))).toList();
        List<OwnRolesView.Resignation> resignation = UserProfileRolePolicy.resignableRoles(caller, profile).stream()
                .map(role -> new OwnRolesView.Resignation(role.name(), role(role),
                        base + "/resign?role=" + role.name() + "&version=" + profile.getVersion(),
                        "up-resign-" + role.getGroup()))
                .toList();
        return new OwnRolesView(base + "/own-roles", roles, resignation);
    }

    /**
     * @param profile the shown profile.
     * @param caller  the viewer.
     * @return {@code true} if the profile has the role COMMANDER and the viewer may read its briefings and reports:
     *         the commander and the managers (ADR-056).
     */
    public static boolean commanderTabs(final UserProfile profile, final OperativeCaller caller) {
        return profile.hasRole(UserRole.COMMANDER) && !caller.isAnonymous()
                && (caller.owns(profile.getId()) || MissionVisibility.canManage(caller));
    }

    private static String activeTab(final String tab, final boolean commanderTabs, final boolean handlerTab) {
        if (commanderTabs && (UserProfileDetailView.TAB_BRIEFINGS.equals(tab)
                || UserProfileDetailView.TAB_COMMANDER.equals(tab))) {
            return UserProfileDetailView.TAB_BRIEFINGS;
        }
        if (commanderTabs && UserProfileDetailView.TAB_REPORTS.equals(tab)) {
            return UserProfileDetailView.TAB_REPORTS;
        }
        // ?tab=handler is the former name of the Operatives tab and keeps working.
        return handlerTab && (UserProfileDetailView.TAB_OPERATIVES.equals(tab)
                || UserProfileDetailView.TAB_HANDLER.equals(tab))
                ? UserProfileDetailView.TAB_OPERATIVES : UserProfileDetailView.TAB_DETAILS;
    }

    /**
     * @param frame      the layout data.
     * @param profile    the stored profile.
     * @param candidates the profiles that may go on the blacklist; one the viewer may not see shows as hidden.
     * @param input      the submitted values to show again; {@code null} to show the stored ones.
     * @param errors     the localized errors.
     * @return the edit form.
     */
    public UserProfileFormView form(final Frame frame, final UserProfile profile, final List<BlacklistEntry> candidates,
                                    final UserProfileFormInput input, final List<String> errors) {
        String base = url(frame, profile.getId());
        Set<UUID> blocked = new HashSet<>(input != null ? input.blocked() : profile.getBlacklist());
        List<Option> blacklist = candidates.stream()
                .map(candidate -> new Option(candidate.id().toString(), label(candidate),
                        blocked.contains(candidate.id())))
                .toList();
        // The History entry input starts with the default text of the change (ADR-053).
        String historyEntry = input != null ? input.historyEntry()
                : history.defaultText(HistoryOwnerType.USER_PROFILE, HistoryAction.MODIFIED);
        String zone = input != null && input.timeZone() != null ? input.timeZone() : profile.getTimeZone();
        return new UserProfileFormView(frame, profile.getId().toString(), base + "/edit", base,
                input != null ? input.version() : profile.getVersion(),
                input != null ? input.name() : profile.getName(),
                input != null ? input.visible() : profile.isPubliclyVisible(),
                blacklist, historyEntry, base + "/history", errors,
                time.zoneOptions().stream()
                        .map(option -> new Option(option.id(), option.label(), option.id().equals(zone)))
                        .toList());
    }

    /** The label of a time zone with its current offset, for example {@code Europe/Berlin – ... (UTC+01:00)}. */
    private String zoneLabel(final String zone) {
        return time.zoneOptions().stream().filter(option -> option.id().equals(zone)).map(TimeZoneOption::label)
                .findFirst().orElse(zone);
    }

    /** A blocked profile the viewer may not see shows its id only (ADR-056). */
    private String label(final BlacklistEntry entry) {
        return entry.name() != null ? entry.name() : t.text("userProfiles.blacklist.hidden", entry.id());
    }

    /**
     * @param invalid the rejected data.
     * @return the localized errors.
     */
    public List<String> errors(final InvalidDataException invalid) {
        return invalid.violationCodes().stream().map(violation -> ViolationMessages.message(violation, t)).toList();
    }

    /**
     * @param frame the layout data.
     * @param title the message key of the headline.
     * @param text  the message key of the explanation.
     * @return an error page that leads back to the list of the profiles.
     */
    public ErrorView error(final Frame frame, final String title, final String text) {
        return new ErrorView(frame, title, text, frame.ctx() + LIST);
    }

    /**
     * @param slug the role as in the filter, for example {@code commander}; blank or unknown for all roles.
     * @return the role; {@code null} for all roles.
     */
    public static UserRole roleFilter(final String slug) {
        return UserRole.of(slug).orElse(null);
    }

    private static String url(final Frame frame, final UUID id) {
        return frame.ctx() + LIST + "/" + id;
    }
}
