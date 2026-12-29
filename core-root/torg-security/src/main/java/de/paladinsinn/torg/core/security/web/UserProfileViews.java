/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.paging.PageSizeSelector;
import de.paladinsinn.torg.core.i18n.consent.CookieConsentController;
import de.paladinsinn.torg.core.i18n.time.TimeZones;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.core.persistence.history.web.HistoryOption;
import de.paladinsinn.torg.core.persistence.history.web.HistoryPaging;
import de.paladinsinn.torg.core.persistence.history.web.HistoryRow;
import de.paladinsinn.torg.core.persistence.history.web.HistoryTexts;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.core.security.application.port.in.IssuedLinkCode;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileListChoice;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileListKey;
import de.paladinsinn.torg.core.security.domain.ApiKey;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.AdminActions;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyCreatedView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyFormView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyRole;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyRow;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeysView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.AttributeField;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ChannelChoice;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Csrf;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DetailView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DiscordView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DriveThruView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Fact;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FamilyChoice;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FormView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FragmentContext;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ListKeyView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ListView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Option;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Paging;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.RoleChoice;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.RoleForm;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Row;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Tab;
import jakarta.servlet.http.HttpServletRequest;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Builds the view models of the shared profile pages (ADR-064) from the domain objects: only the values that the
 * viewer may see ({@link ProfileAccess}), formatted in the zone and the language of the user (ADR-044). The roles of
 * the profile list of the role policy and, with public profiles, every viewer see the lean view (name, user name,
 * roles); the owner, the admin, and the managers see the data of the profile, only the owner and the admin its contact
 * data and connections, the admin also the identity and the lifecycle. The use cases decide which attributes of the profile
 * extensions the viewer sees and edits ({@code UserProfileQuery}); the views only show them.
 */
@RequiredArgsConstructor
public class UserProfileViews {
    /** The tab of the details. */
    public static final String TAB_DETAILS = "details";
    /** The tab of the Discord link and the DriveThruRPG key. */
    public static final String TAB_CONNECTIONS = "connections";
    /** The tab of the API keys. */
    public static final String TAB_API_KEYS = "api-keys";
    /** The tab of the cookie settings of this browser, for the owner only (ADR-067). */
    public static final String TAB_COOKIES = "cookies";
    /** The tab of the history. */
    public static final String TAB_HISTORY = "history";
    /** The end of the path of the changed values of a history entry. */
    static final String CHANGES = "changes";
    /** The id of the history fragment. */
    private static final String HISTORY_ID = "torg-up-history";
    private static final String FIELD_VISIBILITY = "visibility";
    private static final String VISIBILITY = "user-profile.history.visibility.";
    /** The path segment of the tabs of the profile extensions. */
    public static final String EXTENSION_TABS = "tabs";
    /** The query parameter of the view of the profile list. */
    public static final String VIEW_PARAMETER = "view";
    /** The value of {@link #VIEW_PARAMETER} that shows the profiles as tiles. */
    public static final String VIEW_TILES = "tiles";
    private static final String FIELD_ROLES = "roles";
    private static final String PREFERRED_CHANNEL = "preferredNotificationChannel";
    private static final String CHANNEL_TEXT = "user-profile.notification-channel.";
    private static final String FIELD_EXPIRES = "expires";
    private static final String FIELD_DESCRIPTION = "description";
    private static final String FIELD_RATE_LIMIT = "rateLimit";

    @NonNull
    private final ProfileAccess access;
    @NonNull
    private final ApiKeyLifetime lifetime;
    @NonNull
    private final UserProfileWebSettings settings;
    @NonNull
    private final UserTime time;
    @NonNull
    private final List<ProfileExtension> extensions;
    @NonNull
    private final Clock clock;
    /** The messages of the application, for the labels of the tabs of its extensions; may be {@code null}. */
    private final MessageSource messages;
    /** The names of the scopes of the scoped roles, for example of the factions. */
    @NonNull
    private final RoleScopeNames scopeNames;

    /**
     * The views of an application that names no scopes.
     *
     * @param access     who sees and changes what.
     * @param lifetime   the lifetimes of the API keys.
     * @param settings   the settings of the pages.
     * @param time       the time functions of the user.
     * @param extensions the profile extensions of the application.
     * @param clock      the clock.
     * @param messages   the messages of the application; may be {@code null}.
     */
    public UserProfileViews(final ProfileAccess access, final ApiKeyLifetime lifetime,
                            final UserProfileWebSettings settings, final UserTime time,
                            final List<ProfileExtension> extensions, final Clock clock,
                            final MessageSource messages) {
        this(access, lifetime, settings, time, extensions, clock, messages, RoleScopeNames.NONE);
    }

    /**
     * @param request the request.
     * @return the CSRF token of the request; {@code null} if none.
     */
    public static Csrf csrf(final HttpServletRequest request) {
        return request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token
                ? new Csrf(token.getParameterName(), token.getToken()) : null;
    }

    /**
     * @param request the request.
     * @return the URL of the profile list with the context path.
     */
    public String base(final HttpServletRequest request) {
        return request.getContextPath() + settings.basePath();
    }

    /**
     * @param request the request.
     * @param id      the id of a profile.
     * @return the URL of its detail page.
     */
    public String profile(final HttpServletRequest request, final UUID id) {
        return base(request) + "/" + id;
    }

    /**
     * @param request the request.
     * @param id      the id of a profile.
     * @param tab     a tab.
     * @return the URL of the detail page that shows the tab first.
     */
    public String tab(final HttpServletRequest request, final UUID id, final String tab) {
        return profile(request, id) + "?tab=" + tab;
    }

    // ---- list ----

    /**
     * @param request the request.
     * @param filter  the filter of the list.
     * @param found   the page of the profiles.
     * @param caller  the viewer.
     * @param t       the texts.
     * @return the list view.
     */
    public ListView list(final HttpServletRequest request, final UserProfileFilter filter,
                         final Page<UserProfile> found, final SecurityCaller caller, final UserProfileTexts t) {
        boolean admin = access.listsAll(caller);
        // Who finds a profile by its id in every state sees the state too.
        boolean idSearch = access.searchesById(caller);
        boolean lean = !admin && (filter.searchedId().isEmpty() || !idSearch);
        String action = base(request);
        List<Option> roles = new ArrayList<>();
        roles.add(new Option("", t.text("user-profile.filter.all-roles"), filter.role() == null));
        RolePolicy rolePolicy = access.policy();
        rolePolicy.catalogue().fixedRoles().stream().sorted()
                .forEach(role -> roles.add(new Option(role, t.role(role), role.equals(filter.role()))));
        ProfileListKey key = extensions.stream().map(ProfileExtension::listKey).flatMap(Optional::stream).findFirst()
                .orElse(null);
        Map<UUID, List<String>> values = key == null ? Map.of() : key.labels(found.content().stream()
                .filter(profile -> access.sees(caller, profile) && profile.getRoles().contains(key.role()))
                .map(UserProfile::getId).toList());
        List<Row> rows = found.content().stream().map(profile -> new Row(profile.getId().toString(),
                profile.getName(), profile.getUserName(), roleLabels(profile.getRoles(), t), status(profile, t),
                access.sees(caller, profile) ? profile(request, profile.getId()) : null, values.getOrDefault(profile.getId(), List.of()))).toList();
        boolean tiles = settings.viewSwitch() && VIEW_TILES.equals(request.getParameter(VIEW_PARAMETER));
        Optional<String> size = requestedSize(request);
        IntFunction<String> pageUrl = page -> filtered(action, filter, tiles)
                .queryParamIfPresent(PageSize.PARAMETER, size).queryParam("page", page).encode().build().toUriString();
        String listUrl = settings.viewSwitch() ? filtered(action, filter, false)
                .queryParamIfPresent(PageSize.PARAMETER, size).encode().build().toUriString() : null;
        String tilesUrl = settings.viewSwitch() ? filtered(action, filter, true)
                .queryParamIfPresent(PageSize.PARAMETER, size).encode().build().toUriString() : null;
        Map<String, String> state = filtered(action, filter, tiles).build().getQueryParams().toSingleValueMap();
        return new ListView(action, filter.text() == null ? "" : filter.text(), roles, admin,
                filter.includeLocked(), filter.includeClosed(), rows, paging(found, pageUrl, action, selector(request, found, state)),
                lean, tiles, listUrl, tilesUrl, idSearch, keyView(key, filter, caller, t));
    }

    private ListKeyView keyView(final ProfileListKey key, final UserProfileFilter filter, final SecurityCaller caller,
                                final UserProfileTexts t) {
        if (key == null) {
            return null;
        }
        String chosen = filter.choice().value();
        List<Option> options = new ArrayList<>();
        options.add(new Option("", label(key.allKey(), t), chosen == null));
        key.choices(access.listsProfiles(caller), chosen).forEach(choice ->
                options.add(new Option(choice.value(), choice.label(), choice.value().equals(chosen))));
        return new ListKeyView(key.parameter(), label(key.labelKey(), t), options, filter.choice().sorted());
    }

    private static UriComponentsBuilder filtered(final String action, final UserProfileFilter filter,
                                                 final boolean tiles) {
        ProfileListChoice choice = filter.choice();
        UriComponentsBuilder url = UriComponentsBuilder.fromUriString(action);
        if (choice.key() != null) {
            url.queryParamIfPresent(choice.key().parameter(), Optional.ofNullable(choice.value()))
                    .queryParamIfPresent(ProfileListChoice.SORT, choice.sorted() ? Optional.of(choice.key().parameter())
                            : Optional.empty());
        }
        return url
                .queryParamIfPresent("text", Optional.ofNullable(filter.text()))
                .queryParamIfPresent("role", Optional.ofNullable(filter.role()))
                .queryParamIfPresent("includeLocked", filter.includeLocked() ? Optional.of(true)
                        : Optional.empty())
                .queryParamIfPresent("includeClosed", filter.includeClosed() ? Optional.of(true)
                        : Optional.empty())
                .queryParamIfPresent(VIEW_PARAMETER, tiles ? Optional.of(VIEW_TILES) : Optional.empty());
    }

    /** The page size that the request selects; only then the links of a list carry it (ADR-054). */
    private static Optional<String> requestedSize(final HttpServletRequest request) {
        return PageSize.of(request.getParameter(PageSize.PARAMETER)).map(PageSize::value);
    }

    /** The selector of the page size; {@code null} for a page with a size that nobody can select. */
    private static PageSizeSelector selector(final HttpServletRequest request, final Page<?> page,
                                             final Map<String, String> state) {
        return PageSize.ofLimit(page.size()).map(size -> new PageSizeSelector(size, requestedSize(request).isPresent(),
                page.totalElements(), state)).orElse(null);
    }

    private static Paging paging(final Page<?> page, final IntFunction<String> url, final String action,
                                 final PageSizeSelector sizes) {
        int shown = page.page() + 1;
        int pages = page.totalPages();
        return new Paging(shown, pages, page.totalElements(), shown > 1 ? url.apply(shown - 1) : null,
                shown < pages ? url.apply(shown + 1) : null, action, sizes);
    }

    // ---- detail ----

    /**
     * @param request   the request.
     * @param profile   the profile that the viewer sees.
     * @param caller    the viewer.
     * @param t         the texts.
     * @param activeTab the tab to show first; the details if {@code null}, unknown, or not available.
     * @param errors    the error messages of the last form.
     * @param code      the one-time Discord code just issued; {@code null} if none.
     * @param attributes the attributes of the profile extensions that the viewer sees.
     * @return the detail view.
     */
    @SuppressWarnings("java:S107") // the page combines the profile, the viewer, and the state of the forms
    public DetailView detail(final HttpServletRequest request, final UserProfile profile, final SecurityCaller caller,
                             final UserProfileTexts t, final String activeTab, final List<String> errors,
                             final IssuedLinkCode code, final Map<String, String> attributes) {
        boolean owner = access.owns(caller, profile);
        boolean admin = access.isAdmin(caller);
        boolean manages = access.manages(caller, profile);
        boolean contact = access.seesContactData(caller, profile);
        UUID id = profile.getId();
        String base = profile(request, id);

        List<Fact> facts = new ArrayList<>();
        facts.add(new Fact(t.text("user-profile.field.name"), profile.getName(), false));
        facts.add(new Fact(t.text("user-profile.field.userName"), profile.getUserName(), true));
        facts.add(new Fact(t.text("user-profile.field.status"), status(profile, t), false));
        if (contact) {
            facts.add(new Fact(t.text("user-profile.field.email"), profile.getEmail(), false));
            if (settings.notificationChannel()) {
                facts.add(new Fact(t.text("user-profile.field.preferredNotificationChannel"),
                        channelFact(profile, t), false));
            }
        }
        if (manages) {
            facts.add(new Fact(t.text("user-profile.field.timeZone"), profile.getTimeZone(), false));
            if (settings.publicVisibility()) {
                facts.add(new Fact(t.text("user-profile.field.visibility"), t.text(profile.isPubliclyVisible()
                        ? "user-profile.visibility.public" : "user-profile.visibility.private"), false));
            }
            facts.add(new Fact(t.text("user-profile.field.created"), format(profile.getCreated()), false));
            facts.add(new Fact(t.text("user-profile.field.modified"), format(profile.getModified()), false));
            attributes.forEach((name, value) -> facts.add(new Fact(t.field(name), value, false)));
        }
        if (admin) {
            facts.add(new Fact(t.text("user-profile.field.issuer"), profile.getIssuer(), true));
            facts.add(new Fact(t.text("user-profile.field.subject"), profile.getSubject(), true));
            facts.add(new Fact(t.text("user-profile.field.locked"), format(profile.getLocked()), false));
            facts.add(new Fact(t.text("user-profile.field.closedAt"), format(profile.getClosedAt()), false));
            facts.add(new Fact(t.text("user-profile.field.purgeAfter"), format(profile.getPurgeAfter()), false));
            facts.add(new Fact(t.text("user-profile.field.retentionHold"),
                    t.text(profile.isRetentionHold() ? "user-profile.value.yes" : "user-profile.value.no"), false));
        }

        DiscordView discord = contact && settings.discordLink() ? discord(base, profile, owner, code, t) : null;
        DriveThruView driveThru = contact && settings.driveThruKey() ? driveThru(base, profile, owner) : null;
        List<Tab> tabs = tabs(request, id, new TabAccess(discord != null || driveThru != null,
                settings.apiKeys() && access.managesKeys(caller, id), access.readsHistory(caller, profile),
                fragmentViewer(profile, caller), owner), activeTab, t);
        boolean openOwn = owner && !profile.isClosed();
        boolean closes = access.closes(caller, profile);
        return new DetailView(id.toString(), profile.getName(), List.copyOf(facts),
                roleLabels(profile.getRoles(), t), tabs, manages ? base + "/edit" : null,
                roleForm(base, profile, caller, owner, t), discord, driveThru,
                lifecycle(base, profile, caller, owner, admin), openOwn && closes ? base + "/close" : null,
                openOwn && !closes ? t.text("user-profile.closeOwn.admin") : null,
                List.copyOf(errors), access.listsProfiles(caller) ? base(request) : null, csrf(request));
    }

    /**
     * Which tabs the viewer sees besides the details.
     *
     * @param connections the connections (Discord link, DriveThruRPG key).
     * @param keys        the API keys.
     * @param history     the history.
     * @param viewer      the viewer and the profile, for the tabs of the profile extensions.
     * @param cookies     the cookie settings.
     */
    private record TabAccess(boolean connections, boolean keys, boolean history,
                             ProfileExtension.FragmentViewer viewer, boolean cookies) {
    }

    private String cookieSettings(final HttpServletRequest request, final UUID id) {
        return request.getContextPath() + CookieConsentController.FRAGMENT_PATH + "?" + CookieConsentController.RETURN_TO
                + "=" + URLEncoder.encode(tab(request, id, TAB_COOKIES), StandardCharsets.UTF_8);
    }

    private List<Tab> tabs(final HttpServletRequest request, final UUID id, final TabAccess shown,
                           final String activeTab, final UserProfileTexts t) {
        String base = profile(request, id);
        List<Tab> candidates = new ArrayList<>();
        if (shown.connections()) {
            candidates.add(new Tab(TAB_CONNECTIONS, t.text("user-profile.tab.connections"), null, false));
        }
        if (shown.keys()) {
            candidates.add(new Tab(TAB_API_KEYS, t.text("user-profile.tab.api-keys"), base + "/" + TAB_API_KEYS,
                    false));
        }
        fragments(shown.viewer())
                .forEach(fragment -> candidates.add(new Tab(fragment.tab(), label(fragment.labelKey(), t),
                        base + "/" + EXTENSION_TABS + "/" + fragment.tab(), false)));
        if (shown.cookies()) {
            candidates.add(new Tab(TAB_COOKIES, t.text("user-profile.tab.cookies"), cookieSettings(request, id), false));
        }
        // The history is always the last tab, behind the tabs of the profile extensions.
        if (shown.history()) {
            candidates.add(new Tab(TAB_HISTORY, t.text("user-profile.tab.history"), base + "/" + TAB_HISTORY, false));
        }
        boolean known = candidates.stream().anyMatch(tab -> tab.id().equals(activeTab));
        List<Tab> result = new ArrayList<>();
        result.add(new Tab(TAB_DETAILS, t.text("user-profile.tab.details"), null, !known));
        candidates.forEach(tab -> result.add(new Tab(tab.id(), tab.label(), tab.url(), tab.id().equals(activeTab))));
        return List.copyOf(result);
    }

    /**
     * @param viewer the viewer and the shown profile.
     * @return the page fragments of the profile extensions of the application that the viewer sees on the profile.
     */
    public List<ProfileExtension.ProfilePageFragment> fragments(final ProfileExtension.FragmentViewer viewer) {
        return extensions.stream().flatMap(extension -> extension.fragments(viewer).stream()).toList();
    }

    /**
     * @param profile the shown profile.
     * @param caller  the viewer.
     * @return the viewer and the profile, for the fragments of the profile extensions.
     */
    public ProfileExtension.FragmentViewer fragmentViewer(final UserProfile profile, final SecurityCaller caller) {
        return new ProfileExtension.FragmentViewer(access.owns(caller, profile), access.manages(caller, profile),
                caller.roles(), profile.getRoles());
    }

    private RoleForm roleForm(final String base, final UserProfile profile, final SecurityCaller caller,
                              final boolean owner, final UserProfileTexts t) {
        RolePolicy rolePolicy = access.policy();
        List<RoleChoice> fixed = rolePolicy.changeableFixedRoles(caller.roles(), owner).stream()
                .map(role -> new RoleChoice(role, t.role(role), profile.hasRole(role))).toList();
        List<FamilyChoice> families = rolePolicy.changeableFamilies(caller.roles()).stream()
                .map(family -> familyChoice(rolePolicy.catalogue(), family, profile, t))
                .toList();
        List<RoleChoice> resign = owner ? profile.getRoles().stream()
                .filter(role -> rolePolicy.isResignable(role) && !rolePolicy.isProtectedOwn(role))
                .map(role -> new RoleChoice(role, t.role(role, scopeNames), true)).toList() : List.of();
        boolean reloads = access.reloadsRoles(caller);
        if (fixed.isEmpty() && families.isEmpty() && !reloads && resign.isEmpty()) {
            return null;
        }
        return new RoleForm(base + "/roles", fixed, families, reloads ? base + "/roles/reload" : null, resign,
                resign.isEmpty() ? null : base + "/roles/resign");
    }

    /**
     * A family with a closed list of scopes offers every role of the list as a choice; an open family offers the held
     * roles and a text field for a new scope.
     */
    private FamilyChoice familyChoice(final RoleCatalogue catalogue, final String family, final UserProfile profile,
                                      final UserProfileTexts t) {
        return catalogue.closedScopes(family)
                .map(scopes -> new FamilyChoice(family, t.family(family), scopes.stream()
                        .map(scope -> catalogue.scopedRole(family, scope))
                        .map(role -> new RoleChoice(role, t.role(role, scopeNames), profile.hasRole(role))).toList(),
                        null))
                .orElseGet(() -> new FamilyChoice(family, t.family(family), profile.getRoles().stream()
                        .filter(role -> catalogue.familyOf(role).filter(family::equals).isPresent())
                        .map(role -> new RoleChoice(role, t.role(role, scopeNames), true)).toList(),
                        "scope-" + family));
    }

    private DiscordView discord(final String base, final UserProfile profile, final boolean owner,
                                final IssuedLinkCode code, final UserProfileTexts t) {
        boolean linked = profile.getDiscordId() != null;
        boolean issued = code != null;
        return new DiscordView(linked, profile.getDiscordId(), issued ? code.code() : null,
                issued ? format(code.expires()) : null,
                issued ? t.text("user-profile.discord.instruction", settings.discordLinkCommand() + " " + code.code())
                        : null,
                owner && profile.isActive() ? base + "/discord/code" : null,
                linked ? base + "/discord/delete" : null);
    }

    private static DriveThruView driveThru(final String base, final UserProfile profile, final boolean owner) {
        return new DriveThruView(profile.hasDriveThruRpgApiKey(), owner ? base + "/drivethrurpg-key" : null,
                owner && profile.hasDriveThruRpgApiKey() ? base + "/drivethrurpg-key/delete" : null,
                UserProfilePolicy.DRIVETHRU_KEY_MAX_LENGTH);
    }

    /**
     * The lifecycle actions on the profile of another user: lock, unlock, and the retention hold of an admin; the close
     * of an admin or a manager; the restore of whoever may restore, on the own profile only if owners restore.
     */
    private AdminActions lifecycle(final String base, final UserProfile profile, final SecurityCaller caller,
                                   final boolean owner, final boolean admin) {
        boolean adminOnOther = admin && !owner;
        boolean closes = !owner && access.closes(caller, profile);
        boolean restores = profile.isClosed() && access.restores(caller, profile)
                && (!owner || access.policy().rules().ownerRestores());
        AdminActions result = new AdminActions(adminOnOther && !profile.isLocked() ? base + "/lock" : null,
                adminOnOther && profile.isLocked() ? base + "/unlock" : null,
                closes && !profile.isClosed() ? base + "/close" : null,
                restores ? base + "/restore" : null,
                adminOnOther && !profile.isRetentionHold() ? base + "/retention-hold?hold=true" : null,
                adminOnOther && profile.isRetentionHold() ? base + "/retention-hold?hold=false" : null);
        return adminOnOther || closes || restores ? result : null;
    }

    // ---- form ----

    /**
     * @param request    the request.
     * @param profile    the profile that the viewer manages.
     * @param t          the texts.
     * @param input      the values as entered; {@code null} for the stored values.
     * @param violations the violations of the last attempt.
     * @param editable   the definitions of the attributes of the profile extensions that the viewer edits.
     * @return the form view.
     */
    public FormView form(final HttpServletRequest request, final UserProfile profile, final UserProfileTexts t,
                         final ProfileFormInput input, final List<Violation> violations,
                         final List<ProfileAttributeDefinition> editable) {
        return form(request, profile, t, input, violations, editable, true);
    }

    /**
     * @param request    the request.
     * @param profile    the profile that the viewer manages.
     * @param t          the texts.
     * @param input      the values as entered; {@code null} for the stored values.
     * @param violations the violations of the last attempt.
     * @param editable   the definitions of the attributes of the profile extensions that the viewer edits.
     * @param channel    whether the viewer changes the preferred notification channel: the owner or an admin. The form
     *                   offers it only if the application shows it.
     * @return the form view.
     */
    @SuppressWarnings("java:S107") // the form combines the profile, the input, and the permissions of the viewer
    public FormView form(final HttpServletRequest request, final UserProfile profile, final UserProfileTexts t,
                         final ProfileFormInput input, final List<Violation> violations,
                         final List<ProfileAttributeDefinition> editable, final boolean channel) {
        Set<String> invalid = violations.stream().map(Violation::field).collect(Collectors.toSet());
        String zone = input == null || input.timeZone() == null ? profile.getTimeZone() : input.timeZone();
        Map<String, String> values = input == null ? profile.getAttributes() : input.attributes();
        List<Option> zones = TimeZones.options(clock.instant(), t.locale(), parseZone(zone)).stream()
                .map(option -> new Option(option.id(), option.label(), option.id().equals(zone))).toList();
        List<AttributeField> attributes = editable.stream()
                .map(definition -> field(definition, values.getOrDefault(definition.name(), ""),
                        invalid.contains(definition.name()), t))
                .toList();
        String base = profile(request, profile.getId());
        return new FormView(profile.getId().toString(), base + "/edit", base,
                input == null ? profile.getName() : input.name(), UserProfilePolicy.NAME_MAX_LENGTH,
                invalid.contains("name"), input == null ? profile.isPubliclyVisible() : input.publiclyVisible(),
                zones, invalid.contains("timeZone"), attributes, messages(violations, t), csrf(request),
                channel && settings.notificationChannel()
                        ? channelChoice(profile, input, invalid.contains(PREFERRED_CHANNEL), t) : null,
                settings.publicVisibility());
    }

    /**
     * The radio group of the preferred notification channel (ADR-055): the value as entered, otherwise the stored one.
     * A value as entered that names no channel selects nothing.
     */
    private static ChannelChoice channelChoice(final UserProfile profile, final ProfileFormInput input,
                                               final boolean invalid, final UserProfileTexts t) {
        String value = input == null || input.preferredNotificationChannel() == null
                ? channelValue(profile.getPreferredNotificationChannel()) : input.preferredNotificationChannel();
        List<Option> options = new ArrayList<>();
        options.add(new Option(NotificationChannelPreference.NONE, t.text(CHANNEL_TEXT + "none"),
                NotificationChannelPreference.NONE.equalsIgnoreCase(value) || value.isBlank()));
        for (NotificationChannelPreference candidate : NotificationChannelPreference.values()) {
            options.add(new Option(candidate.value(), t.text(CHANNEL_TEXT + candidate.value()),
                    candidate.value().equalsIgnoreCase(value)));
        }
        NotificationChannelPreference chosen = options.stream().filter(Option::selected).findFirst()
                .map(option -> NotificationChannelPreference.fromValue(option.value())).orElse(null);
        return new ChannelChoice(List.copyOf(options), invalid, channelWarning(profile, chosen, t));
    }

    private static String channelValue(final NotificationChannelPreference channel) {
        return channel == null ? NotificationChannelPreference.NONE : channel.value();
    }

    /**
     * @return the note that the profile has no address for the chosen channel, so the other channel is used, or that it
     *         has no address at all; {@code null} if the chosen channel has an address.
     */
    private static String channelWarning(final UserProfile profile, final NotificationChannelPreference chosen,
                                         final UserProfileTexts t) {
        boolean discord = profile.getDiscordId() != null;
        boolean email = profile.getEmail() != null;
        if (!discord && !email) {
            return t.text(CHANNEL_TEXT + "warning.none");
        }
        if (chosen == NotificationChannelPreference.DISCORD && !discord) {
            return t.text(CHANNEL_TEXT + "warning.discord");
        }
        if (chosen == NotificationChannelPreference.EMAIL && !email) {
            return t.text(CHANNEL_TEXT + "warning.email");
        }
        return null;
    }

    /**
     * @return the label of the preferred notification channel of the profile, with the note if it has no address.
     */
    private static String channelFact(final UserProfile profile, final UserProfileTexts t) {
        NotificationChannelPreference channel = profile.getPreferredNotificationChannel();
        String label = t.text(CHANNEL_TEXT + channelValue(channel));
        String warning = channelWarning(profile, channel, t);
        return warning == null ? label : t.text(CHANNEL_TEXT + "with-warning", label, warning);
    }

    private static ZoneId parseZone(final String zone) {
        return TimeZones.parse(zone).orElse(ZoneId.of(TimeZones.UTC));
    }

    private static AttributeField field(final ProfileAttributeDefinition definition, final String value,
                                        final boolean invalid, final UserProfileTexts t) {
        List<Option> options = new ArrayList<>();
        if (!definition.values().isEmpty()) {
            options.add(new Option("", t.text("user-profile.value.none"), value.isEmpty()));
            definition.values().forEach(option -> options.add(new Option(option,
                    t.field(definition.name() + "." + option), option.equals(value))));
        }
        return new AttributeField(definition.name(), t.field(definition.name()), value, List.copyOf(options),
                definition.required(), definition.maxLength(), invalid);
    }

    // ---- history ----

    /**
     * @param request the request.
     * @param id      the id of the profile.
     * @param found   the page of the events.
     * @param t       the texts.
     * @return the history view.
     */
    public HistoryView history(final HttpServletRequest request, final UUID id, final Page<ProfileHistoryEvent> found,
                               final UserProfileTexts t) {
        return history(request, id, found, Set.of(), null, List.of(), t);
    }

    /**
     * @param request      the request.
     * @param id           the id of the profile.
     * @param found        the page of the events that the viewer reads.
     * @param visibilities the visibilities of the manual entries that the viewer adds; empty for none.
     * @param data         the text to show again in the form; {@code null} for none.
     * @param violations   the violated rules of the last manual entry.
     * @param t            the texts.
     * @return the history view; it labels the visibility of the entries if the viewer adds manual entries or reads
     *         entries of more than one visibility.
     */
    @SuppressWarnings("java:S107") // the page, the form, and its errors
    public HistoryView history(final HttpServletRequest request, final UUID id, final Page<ProfileHistoryEvent> found,
                               final Set<HistoryVisibility> visibilities, final String data,
                               final List<Violation> violations, final UserProfileTexts t) {
        String url = profile(request, id) + "/" + TAB_HISTORY;
        String size = requestedSize(request).map(value -> "&" + PageSize.PARAMETER + "=" + value).orElse("");
        boolean labels = !visibilities.isEmpty() || access.policy().rules().publicProfiles();
        return HistoryView.builder().id(HISTORY_ID).t(HistoryTexts.forLocale(t.locale())).url(url)
                .form(visibilities.isEmpty() ? null : historyForm(request, visibilities, data, violations, t))
                .rows(found.content().stream().map(event -> HistoryRow.builder().date(format(event.created()))
                        .type(t.text("user-profile.history.type." + event.type().name()))
                        .badge(labels ? t.text(VISIBILITY + event.visibility().slug()) : null)
                        .author(event.creatorProfileId() != null && !event.creatorProfileId().equals(id)
                                ? t.text("user-profile.history.by-other") : null)
                        .parts(event.data() == null ? List.of() : HistoryRow.Part.plain(event.data()))
                        .changesUrl(event.revision() == null ? null : url + "/" + event.id() + "/" + CHANGES).build())
                        .toList())
                .paging(HistoryPaging.of(found.page() + 1, found.totalPages(), page -> url + "?page=" + page + size)
                        .withSizes(selector(request, found, Map.of()))).build();
    }

    private HistoryForm historyForm(final HttpServletRequest request, final Set<HistoryVisibility> visibilities,
                                    final String data, final List<Violation> violations, final UserProfileTexts t) {
        Csrf csrf = csrf(request);
        List<String> messages = messages(violations, t);
        return HistoryForm.builder().typeName(FIELD_VISIBILITY)
                .types(Arrays.stream(HistoryVisibility.values()).filter(visibilities::contains)
                        .map(visibility -> new HistoryOption(visibility.slug(), t.text(VISIBILITY + visibility.slug()),
                                visibility == HistoryVisibility.PUBLIC)).toList())
                .maxLength(ProfileHistoryEvent.MAX_DATA_LENGTH).csrfName(csrf == null ? null : csrf.parameterName())
                .csrfToken(csrf == null ? null : csrf.token()).data(data)
                .errors(IntStream.range(0, messages.size()).mapToObj(i -> new HistoryForm.Error(
                        FIELD_VISIBILITY.equals(violations.get(i).field()) ? HistoryForm.TYPE_INPUT : HistoryForm.TEXT_INPUT,
                        messages.get(i))).toList()).build();
    }

    // ---- API keys ----

    /**
     * @param request the request.
     * @param id      the id of the profile.
     * @param keys    the keys of the profile.
     * @param caller  the viewer, the owner or an admin.
     * @param t       the texts.
     * @return the API keys tab.
     */
    public ApiKeysView apiKeys(final HttpServletRequest request, final UUID id, final List<ApiKey> keys,
                               final SecurityCaller caller, final UserProfileTexts t) {
        String base = profile(request, id) + "/" + TAB_API_KEYS;
        Instant now = clock.instant();
        List<ApiKeyRow> rows = keys.stream().map(key -> new ApiKeyRow(key.getId().toString(), key.getPrefix(),
                key.getDescription(), roleNames(key.getRoles(), t), date(key.getCreated()), date(key.getExpires()),
                date(key.getLastUsed()), key.isExpired(now),
                key.isRateLimited() ? t.text("user-profile.api-key.rate-limit.value", key.getRateLimit())
                        : t.text("user-profile.api-key.rate-limit.none"),
                base + "/" + key.getId() + "/edit", base + "/" + key.getId() + "/delete",
                "torg-api-key-revoke-" + key.getId())).toList();
        return new ApiKeysView(caller.owns(id) ? base + "/new" : null, rows, csrf(request));
    }

    /**
     * @param request the request.
     * @param profile the owner of the key.
     * @param key     the changed key; {@code null} for a new key.
     * @param input   the values as entered.
     * @param edits   whether the viewer changes description, roles, and expiry.
     * @param limits  whether the viewer changes the rate limit.
     * @param errors  the errors of the form.
     * @param t       the texts.
     * @return the form view.
     */
    @SuppressWarnings("java:S107") // the form needs the key, the profile, the input, the permissions, and the errors
    public ApiKeyFormView apiKeyForm(final HttpServletRequest request, final UserProfile profile, final ApiKey key,
                                     final ApiKeyInput input, final boolean edits, final boolean limits,
                                     final FormErrors errors, final UserProfileTexts t) {
        String base = profile(request, profile.getId()) + "/" + TAB_API_KEYS;
        List<ApiKeyRole> roles = profile.getRoles().stream().map(role -> new ApiKeyRole(role, t.role(role, scopeNames),
                input.roles().contains(role), lifetime.isPrivileged(Set.of(role)))).toList();
        return new ApiKeyFormView(key == null ? base : base + "/" + key.getId(),
                tab(request, profile.getId(), TAB_API_KEYS), key == null ? null : key.getPrefix(), edits,
                input.description(), roles, roleNames(key == null ? Set.of() : key.getRoles(), t), input.expires(),
                time.today().toString(), latestDay(Set.of()).toString(),
                t.text("user-profile.api-key.expires.hint", time.zoneId(), time.period(lifetime.standard()),
                        time.period(lifetime.privileged())),
                limits, input.rateLimit(), ApiKey.MAX_RATE_LIMIT, errors.messages(), errors.has(FIELD_DESCRIPTION),
                errors.has(FIELD_ROLES), errors.has(FIELD_EXPIRES), errors.has(FIELD_RATE_LIMIT), csrf(request));
    }

    /**
     * @param roles the roles of a key.
     * @return the last day that the date field offers: the day before the maximum lifetime ends, in the zone of the
     *         user, so that the end of the chosen day never passes the maximum.
     */
    public LocalDate latestDay(final Collection<String> roles) {
        return lifetime.latestExpiry(roles, clock.instant()).atZone(time.zone()).toLocalDate().minusDays(1);
    }

    /**
     * @param request the request.
     * @param id      the id of the profile.
     * @param key     the new key.
     * @param secret  its secret in plain text.
     * @param t       the texts.
     * @return the page that shows the key once.
     */
    public ApiKeyCreatedView apiKeyCreated(final HttpServletRequest request, final UUID id, final ApiKey key,
                                           final String secret, final UserProfileTexts t) {
        return new ApiKeyCreatedView(secret, key.getPrefix(), key.getDescription(), roleNames(key.getRoles(), t),
                date(key.getExpires()), settings.apiKeyHeader(), tab(request, id, TAB_API_KEYS));
    }

    // ---- extension tabs ----

    /**
     * @param request the request.
     * @param profile the profile that the viewer manages.
     * @param caller  the viewer.
     * @param t       the texts.
     * @return the context of the template of a tab of a profile extension.
     */
    public FragmentContext fragmentContext(final HttpServletRequest request, final UserProfile profile,
                                           final SecurityCaller caller, final UserProfileTexts t) {
        return new FragmentContext(profile.getId().toString(), access.owns(caller, profile), access.isAdmin(caller),
                profile.isActive(), profile(request, profile.getId()), csrf(request), t,
                access.manages(caller, profile), caller.profileId() == null ? null : caller.profileId().toString(),
                caller.roles());
    }

    // ---- messages ----

    /**
     * @param violations the violations of a use case.
     * @param t          the texts.
     * @return the localized messages: the code with the label of the field and the arguments; a period is formatted,
     *         a list joined.
     */
    public List<String> messages(final List<Violation> violations, final UserProfileTexts t) {
        return violations.stream().map(violation -> {
            List<Object> args = new ArrayList<>();
            args.add(t.field(violation.field()));
            violation.args().forEach(arg -> args.add(argument(arg)));
            return t.text(violation.code(), args.toArray());
        }).toList();
    }

    /**
     * @param violations the violations of a use case.
     * @param t          the texts.
     * @return the localized messages at the inputs of the form of the profile (A11Y-16).
     */
    public UserProfileFieldErrors fieldErrors(final List<Violation> violations, final UserProfileTexts t) {
        return UserProfileFieldErrors.ofProfile(violations.stream().map(Violation::field).toList(),
                messages(violations, t));
    }

    private Object argument(final Object arg) {
        if (arg instanceof Period period) {
            return time.period(period);
        }
        if (arg instanceof Collection<?> values) {
            return values.stream().map(String::valueOf).collect(Collectors.joining(", "));
        }
        return arg instanceof Number ? arg : String.valueOf(arg);
    }

    // ---- helpers ----

    private static String status(final UserProfile profile, final UserProfileTexts t) {
        if (profile.isClosed()) {
            return t.text("user-profile.status.closed");
        }
        return t.text(profile.isLocked() ? "user-profile.status.locked" : "user-profile.status.active");
    }

    private List<String> roleLabels(final Collection<String> roles, final UserProfileTexts t) {
        return roles.stream().map(role -> t.role(role, scopeNames)).toList();
    }

    private String roleNames(final Collection<String> roles, final UserProfileTexts t) {
        if (roles.isEmpty()) {
            return t.text("user-profile.api-key.roles.none");
        }
        return roles.stream().sorted().map(role -> t.role(role, scopeNames)).collect(Collectors.joining(", "));
    }

    private String format(final Instant value) {
        return value == null ? null : time.dateTime(value);
    }

    private String date(final Instant value) {
        return value == null ? "" : time.date(value);
    }

    private String label(final String key, final UserProfileTexts t) {
        if (t.has(key) || messages == null) {
            return t.text(key);
        }
        return messages.getMessage(key, null, key, t.locale());
    }

    /**
     * The values of the edit form as entered.
     *
     * @param name            the name.
     * @param publiclyVisible whether the profile is publicly visible.
     * @param timeZone        the time zone.
     * @param attributes      the attributes by name.
     * @param preferredNotificationChannel the value of the preferred notification channel; {@code null} for the
     *                        stored one.
     */
    public record ProfileFormInput(String name, boolean publiclyVisible, String timeZone,
                                   Map<String, String> attributes, String preferredNotificationChannel) {
        /**
         * Copies the attributes.
         */
        public ProfileFormInput {
            attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
        }

        /**
         * The values as entered without a preferred notification channel: the form shows the stored one.
         *
         * @param name            the name.
         * @param publiclyVisible whether the profile is publicly visible.
         * @param timeZone        the time zone.
         * @param attributes      the attributes by name.
         */
        public ProfileFormInput(final String name, final boolean publiclyVisible,
                                final String timeZone, final Map<String, String> attributes) {
            this(name, publiclyVisible, timeZone, attributes, null);
        }
    }

    /**
     * The values of the form of an API key as entered.
     *
     * @param description the description.
     * @param roles       the chosen roles.
     * @param expires     the date of the expiry field.
     * @param rateLimit   the value of the rate limit field.
     */
    public record ApiKeyInput(String description, Set<String> roles, String expires, String rateLimit) {
        /**
         * Copies the roles.
         */
        public ApiKeyInput {
            roles = roles == null ? Set.of() : Set.copyOf(roles);
        }
    }

    /** The errors of a form, each with its field. */
    public static final class FormErrors {
        private final List<String> messages = new ArrayList<>();
        private final List<String> fields = new ArrayList<>();

        /**
         * @param field   the field.
         * @param message the message.
         */
        public void add(final String field, final String message) {
            fields.add(field);
            messages.add(message);
        }

        /**
         * @return {@code true} if there is no error.
         */
        public boolean isEmpty() {
            return messages.isEmpty();
        }

        /**
         * @param field a field.
         * @return {@code true} if the field has an error.
         */
        public boolean has(final String field) {
            return fields.contains(field);
        }

        /**
         * @return the messages.
         */
        public List<String> messages() {
            return List.copyOf(messages);
        }

        /**
         * @return the errors at the inputs of the form of an API key (A11Y-16).
         */
        public UserProfileFieldErrors atFields() {
            return UserProfileFieldErrors.ofApiKey(fields, messages);
        }
    }
}
