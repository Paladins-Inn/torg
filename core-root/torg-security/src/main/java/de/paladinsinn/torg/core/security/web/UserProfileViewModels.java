/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import java.util.List;
import java.util.Set;

/**
 * The view models of the shared JTE fragments of the profile pages (ADR-064). They carry only the values that the
 * viewer may see, as plain strings: the templates escape every value (constitution, section VI). Every URL already
 * contains the context path and the base path of the pages.
 */
public final class UserProfileViewModels {
    private UserProfileViewModels() {
    }

    /**
     * The CSRF token of a form.
     *
     * @param parameterName the name of the form field.
     * @param token         the token.
     */
    public record Csrf(String parameterName, String token) {
    }

    /**
     * An option of a select or a checkbox.
     *
     * @param value    the value.
     * @param label    the label.
     * @param selected whether it is selected.
     */
    public record Option(String value, String label, boolean selected) {
    }

    /**
     * The pager of a list.
     *
     * @param page        the shown page, starting at 1.
     * @param pages       the number of pages, at least 1.
     * @param total       the number of elements.
     * @param previousUrl the URL of the previous page; {@code null} on the first page.
     * @param nextUrl     the URL of the next page; {@code null} on the last page.
     */
    public record Paging(int page, int pages, long total, String previousUrl, String nextUrl) {
    }

    /**
     * A labelled value of the detail page.
     *
     * @param label the label.
     * @param value the value; {@code null} shows "none".
     * @param code  whether the value is shown as code, for example a user name.
     */
    public record Fact(String label, String value, boolean code) {
    }

    /**
     * A tab of the detail page.
     *
     * @param id     the id, for example {@code details} or {@code api-keys}.
     * @param label  the label.
     * @param url    the URL of the fragment that HTMX loads into the tab; {@code null} for a tab with inline content.
     * @param active whether the tab is shown first.
     */
    public record Tab(String id, String label, String url, boolean active) {
    }

    /**
     * A row of the profile list.
     *
     * @param id       the id of the profile.
     * @param name     the name.
     * @param userName the user name.
     * @param roles    the labels of the roles.
     * @param status   the label of the state: active, locked, or closed.
     * @param url      the URL of the detail page; {@code null} if the viewer may not open the profile, for example
     *                 after a search by the id.
     */
    public record Row(String id, String name, String userName, List<String> roles, String status, String url) {
    }

    /**
     * The list of the profiles: the full list of an admin, or the lean list (name, user name, roles) of a role of the
     * profile list of the role policy.
     *
     * @param action          the URL of the filter form and of the HTMX requests.
     * @param text            the search text.
     * @param roles           the options of the role filter; the first is "all roles".
     * @param mayFilterState  whether the viewer may list locked and closed profiles (admin only).
     * @param includeLocked   whether locked profiles are listed.
     * @param includeClosed   whether closed profiles are listed.
     * @param rows            the profiles of the page.
     * @param paging          the pager.
     * @param lean            whether this is the lean list, which shows no state.
     * @param tiles           whether the profiles show as tiles instead of a table.
     * @param listUrl         the URL of the list as table with the same filter; {@code null} without view switch.
     * @param tilesUrl        the URL of the list as tiles with the same filter; {@code null} without view switch.
     * @param idSearch        whether the viewer finds every profile by its complete id in the search field.
     */
    @SuppressWarnings("java:S107") // the list combines the filter, the rows, and the view switch
    public record ListView(String action, String text, List<Option> roles, boolean mayFilterState,
                           boolean includeLocked, boolean includeClosed, List<Row> rows, Paging paging,
                           boolean lean, boolean tiles, String listUrl, String tilesUrl, boolean idSearch) {
        /**
         * A list for a viewer who does not search by id.
         *
         * @param action         the URL of the filter form and of the HTMX requests.
         * @param text           the search text.
         * @param roles          the options of the role filter; the first is "all roles".
         * @param mayFilterState whether the viewer may list locked and closed profiles (admin only).
         * @param includeLocked  whether locked profiles are listed.
         * @param includeClosed  whether closed profiles are listed.
         * @param rows           the profiles of the page.
         * @param paging         the pager.
         * @param lean           whether this is the lean list.
         * @param tiles          whether the profiles show as tiles instead of a table.
         * @param listUrl        the URL of the list as table; {@code null} without view switch.
         * @param tilesUrl       the URL of the list as tiles; {@code null} without view switch.
         */
        @SuppressWarnings("java:S107") // the list combines the filter, the rows, and the view switch
        public ListView(final String action, final String text, final List<Option> roles,
                        final boolean mayFilterState, final boolean includeLocked, final boolean includeClosed,
                        final List<Row> rows, final Paging paging, final boolean lean, final boolean tiles,
                        final String listUrl, final String tilesUrl) {
            this(action, text, roles, mayFilterState, includeLocked, includeClosed, rows, paging, lean, tiles, listUrl,
                    tilesUrl, false);
        }

        /**
         * A list as table without view switch.
         *
         * @param action         the URL of the filter form and of the HTMX requests.
         * @param text           the search text.
         * @param roles          the options of the role filter; the first is "all roles".
         * @param mayFilterState whether the viewer may list locked and closed profiles (admin only).
         * @param includeLocked  whether locked profiles are listed.
         * @param includeClosed  whether closed profiles are listed.
         * @param rows           the profiles of the page.
         * @param paging         the pager.
         * @param lean           whether this is the lean list.
         */
        @SuppressWarnings("java:S107") // the list combines the filter and the rows
        public ListView(final String action, final String text, final List<Option> roles,
                        final boolean mayFilterState, final boolean includeLocked, final boolean includeClosed,
                        final List<Row> rows, final Paging paging, final boolean lean) {
            this(action, text, roles, mayFilterState, includeLocked, includeClosed, rows, paging, lean, false, null,
                    null);
        }

        /**
         * @return whether the page offers the switch between table and tiles.
         */
        public boolean viewSwitch() {
            return listUrl != null && tilesUrl != null;
        }
    }

    /**
     * A checkbox of a role in the role form.
     *
     * @param value    the role.
     * @param label    the label.
     * @param selected whether the profile holds the role.
     */
    public record RoleChoice(String value, String label, boolean selected) {
    }

    /**
     * The roles of a scoped family that the viewer grants and revokes.
     *
     * @param family    the family, for example {@code editors}.
     * @param label     the label of the family.
     * @param roles     the roles of the family that the profile holds; for a family with a closed list of scopes, every
     *                  role of the list.
     * @param fieldName the name of the text field of a new scope, for example {@code scope-editors}; {@code null} for a
     *                  family with a closed list of scopes, which needs no text field.
     */
    public record FamilyChoice(String family, String label, List<RoleChoice> roles, String fieldName) {
    }

    /**
     * The role form of the detail page; it offers only the roles that the viewer grants and revokes, and the roles that
     * the owner resigns.
     *
     * @param action       the URL of the form.
     * @param fixed        the fixed roles that the viewer changes.
     * @param families     the scoped families that the viewer changes.
     * @param reloadAction the URL that reads the roles from the identity provider; {@code null} for viewers who may not.
     * @param resign       the held roles that the owner resigns; empty for others.
     * @param resignAction the URL of the resignation, with the parameter {@code role}; {@code null} if none applies.
     */
    public record RoleForm(String action, List<RoleChoice> fixed, List<FamilyChoice> families, String reloadAction,
                           List<RoleChoice> resign, String resignAction) {
        /**
         * Copies the resignable roles.
         */
        public RoleForm {
            resign = resign == null ? List.of() : List.copyOf(resign);
        }

        /**
         * A form without resignation.
         *
         * @param action       the URL of the form.
         * @param fixed        the fixed roles that the viewer changes.
         * @param families     the scoped families that the viewer changes.
         * @param reloadAction the URL that reads the roles from the identity provider; {@code null} if none.
         */
        public RoleForm(final String action, final List<RoleChoice> fixed, final List<FamilyChoice> families,
                        final String reloadAction) {
            this(action, fixed, families, reloadAction, List.of(), null);
        }

        /**
         * @return {@code true} if the form offers at least one role.
         */
        public boolean changesRoles() {
            return !fixed.isEmpty() || !families.isEmpty();
        }

        /**
         * @return {@code true} if the owner resigns at least one role.
         */
        public boolean resigns() {
            return resignAction != null && !resign.isEmpty();
        }
    }

    /**
     * The Discord link of a profile.
     *
     * @param linked       whether a Discord account is linked.
     * @param discordId    the linked Discord id; {@code null} if none.
     * @param code         the one-time code just issued; {@code null} if none.
     * @param codeExpires  when the code expires, formatted in the zone of the user; {@code null} if no code.
     * @param instruction  the instruction with the command, for example "Send /link 12345678 to the bot.".
     * @param issueAction  the URL that issues a code; {@code null} if the viewer is not the owner of an active profile.
     * @param unlinkAction the URL that removes the link; {@code null} if nothing is linked.
     */
    public record DiscordView(boolean linked, String discordId, String code, String codeExpires, String instruction,
                              String issueAction, String unlinkAction) {
    }

    /**
     * The DriveThruRPG API key of the owner: only whether it is stored, never the key.
     *
     * @param stored       whether a key is stored.
     * @param setAction    the URL that stores a key; {@code null} if the viewer is not the owner.
     * @param removeAction the URL that removes the key; {@code null} if the viewer is not the owner or none is stored.
     * @param maxLength    the longest key.
     */
    public record DriveThruView(boolean stored, String setAction, String removeAction, int maxLength) {
    }

    /**
     * The lifecycle actions of an admin, a manager, or a restore role; each is {@code null} if it does not apply.
     *
     * @param lockAction    locks the active profile.
     * @param unlockAction  unlocks the locked profile.
     * @param closeAction   closes the account.
     * @param restoreAction opens the closed account again.
     * @param holdAction    sets the retention hold; {@code null} if it is set.
     * @param releaseAction releases the retention hold; {@code null} if it is not set.
     */
    public record AdminActions(String lockAction, String unlockAction, String closeAction, String restoreAction,
                               String holdAction, String releaseAction) {
    }

    /**
     * The detail page of a profile.
     *
     * @param id        the id of the profile.
     * @param name      the name.
     * @param version   the version, for the forms.
     * @param facts     the labelled values that the viewer may see.
     * @param roles     the labels of the roles.
     * @param tabs      the tabs; the first is the details.
     * @param editUrl   the URL of the edit form; {@code null} if the viewer does not manage the profile.
     * @param roleForm  the role form; {@code null} if the viewer changes no role.
     * @param discord   the Discord link; {@code null} if the viewer does not manage the profile.
     * @param driveThru the DriveThruRPG key; {@code null} if the viewer does not manage the profile.
     * @param admin     the lifecycle actions; {@code null} for non-admins or the own profile.
     * @param closeOwn  the URL that closes the own account; {@code null} if the viewer is not the owner, may not close
     *                  the account, or the account is closed already.
     * @param closeOwnHint why the owner of an open account may not close it and what to do; {@code null} if the page
     *                  offers the closing or the viewer is not the owner.
     * @param errors    the error messages of the last form.
     * @param listUrl   the URL of the profile list; {@code null} if the viewer sees no list.
     * @param csrf      the CSRF token; {@code null} if none.
     */
    public record DetailView(String id, String name, Long version, List<Fact> facts, List<String> roles,
                             List<Tab> tabs, String editUrl, RoleForm roleForm, DiscordView discord,
                             DriveThruView driveThru, AdminActions admin, String closeOwn, String closeOwnHint,
                             List<String> errors, String listUrl, Csrf csrf) {
        /**
         * The detail page without a hint about the closing of the own account.
         *
         * @param id        the id of the profile.
         * @param name      the name.
         * @param version   the version, for the forms.
         * @param facts     the labelled values that the viewer may see.
         * @param roles     the labels of the roles.
         * @param tabs      the tabs; the first is the details.
         * @param editUrl   the URL of the edit form.
         * @param roleForm  the role form.
         * @param discord   the Discord link.
         * @param driveThru the DriveThruRPG key.
         * @param admin     the lifecycle actions.
         * @param closeOwn  the URL that closes the own account.
         * @param errors    the error messages of the last form.
         * @param listUrl   the URL of the profile list.
         * @param csrf      the CSRF token; {@code null} if none.
         */
        @SuppressWarnings("java:S107") // the parts of the page
        public DetailView(final String id, final String name, final Long version, final List<Fact> facts,
                          final List<String> roles, final List<Tab> tabs, final String editUrl,
                          final RoleForm roleForm, final DiscordView discord, final DriveThruView driveThru,
                          final AdminActions admin, final String closeOwn, final List<String> errors,
                          final String listUrl, final Csrf csrf) {
            this(id, name, version, facts, roles, tabs, editUrl, roleForm, discord, driveThru, admin, closeOwn, null,
                    errors, listUrl, csrf);
        }

        /**
         * @param tab the id of a tab.
         * @return {@code true} if the tab is shown first.
         */
        public boolean active(final String tab) {
            return tabs.stream().anyMatch(candidate -> candidate.active() && candidate.id().equals(tab));
        }
    }

    /**
     * A field of a profile extension in the edit form.
     *
     * @param name      the name of the attribute and of the form field ({@code attribute.<name>}).
     * @param label     the label.
     * @param value     the value as entered.
     * @param options   the options of an enum; empty for a text field.
     * @param required  whether the field is required.
     * @param maxLength the longest value.
     * @param invalid   whether the field violates a rule.
     */
    public record AttributeField(String name, String label, String value, List<Option> options, boolean required,
                                 int maxLength, boolean invalid) {
        /**
         * @return {@code true} if the field is a select.
         */
        public boolean select() {
            return !options.isEmpty();
        }
    }

    /**
     * The edit form of a profile.
     *
     * @param id              the id of the profile.
     * @param action          the URL of the form.
     * @param cancelUrl       the URL of the detail page.
     * @param version         the version the user opened.
     * @param name            the name as entered.
     * @param nameMaxLength   the longest name.
     * @param nameInvalid     whether the name violates a rule.
     * @param publiclyVisible whether the profile is publicly visible.
     * @param zones           the options of the time zone.
     * @param zoneInvalid     whether the time zone violates a rule.
     * @param attributes      the fields of the profile extensions that the viewer edits.
     * @param errors          the error messages.
     * @param csrf            the CSRF token; {@code null} if none.
     * @param channel         the choice of the preferred notification channel; {@code null} if the viewer may not
     *                        change it (only the owner and an admin do) or the application hides it.
     * @param visibilityShown whether the form offers the public visibility.
     */
    public record FormView(String id, String action, String cancelUrl, Long version, String name, int nameMaxLength,
                           boolean nameInvalid, boolean publiclyVisible, List<Option> zones, boolean zoneInvalid,
                           List<AttributeField> attributes, List<String> errors, Csrf csrf, ChannelChoice channel,
                           boolean visibilityShown) {
        /**
         * The edit form with the public visibility and without the choice of the preferred notification channel.
         *
         * @param id              the id of the profile.
         * @param action          the URL of the form.
         * @param cancelUrl       the URL of the detail page.
         * @param version         the version the user opened.
         * @param name            the name as entered.
         * @param nameMaxLength   the longest name.
         * @param nameInvalid     whether the name violates a rule.
         * @param publiclyVisible whether the profile is publicly visible.
         * @param zones           the options of the time zone.
         * @param zoneInvalid     whether the time zone violates a rule.
         * @param attributes      the fields of the profile extensions that the viewer edits.
         * @param errors          the error messages.
         * @param csrf            the CSRF token; {@code null} if none.
         */
        @SuppressWarnings("java:S107") // the fields of the form
        public FormView(final String id, final String action, final String cancelUrl, final Long version,
                        final String name, final int nameMaxLength, final boolean nameInvalid,
                        final boolean publiclyVisible, final List<Option> zones, final boolean zoneInvalid,
                        final List<AttributeField> attributes, final List<String> errors, final Csrf csrf) {
            this(id, action, cancelUrl, version, name, nameMaxLength, nameInvalid, publiclyVisible, zones,
                    zoneInvalid, attributes, errors, csrf, null, true);
        }
    }

    /**
     * The choice of the preferred notification channel in the edit form (ADR-055): a radio group of no preference,
     * Discord, and email.
     *
     * @param options the options; the current value is selected.
     * @param invalid whether the value violates a rule.
     * @param warning the note that the chosen channel has no address and the other channel is used; {@code null} if
     *                the chosen channel has an address.
     */
    public record ChannelChoice(List<Option> options, boolean invalid, String warning) {
    }

    /**
     * An event of the history of a profile.
     *
     * @param created    when it happened, formatted in the zone of the user.
     * @param type       the label of the type.
     * @param data       the details; never secrets.
     * @param byOther    whether another user caused it, for example an admin; {@code false} if the viewer may not see
     *                   the creator.
     * @param visibility the label of the visibility (ADR-053); {@code null} to show none.
     */
    public record HistoryRow(String created, String type, String data, boolean byOther, String visibility) {
        /**
         * A row without the label of the visibility.
         *
         * @param created when it happened.
         * @param type    the label of the type.
         * @param data    the details.
         * @param byOther whether another user caused it.
         */
        public HistoryRow(final String created, final String type, final String data, final boolean byOther) {
            this(created, type, data, byOther, null);
        }
    }

    /**
     * The form of a manual entry of the history (ADR-053).
     *
     * @param action       the URL of the form.
     * @param visibilities the visibilities that the viewer writes.
     * @param maxLength    the longest text.
     * @param csrf         the CSRF token; {@code null} if none.
     */
    public record HistoryForm(String action, List<Option> visibilities, int maxLength, Csrf csrf) {
    }

    /**
     * The history tab of a profile.
     *
     * @param rows   the events of the page, the newest first.
     * @param paging the pager; its links load the page into the tab.
     * @param form   the form of a manual entry; {@code null} if the viewer adds none.
     * @param errors the error messages of the last manual entry.
     */
    public record HistoryView(List<HistoryRow> rows, Paging paging, HistoryForm form, List<String> errors) {
        /**
         * Copies the errors.
         */
        public HistoryView {
            errors = errors == null ? List.of() : List.copyOf(errors);
        }

        /**
         * A history without form.
         *
         * @param rows   the events of the page, the newest first.
         * @param paging the pager.
         */
        public HistoryView(final List<HistoryRow> rows, final Paging paging) {
            this(rows, paging, null, List.of());
        }
    }

    /**
     * A row of the API keys tab.
     *
     * @param id        the id of the key.
     * @param prefix    the prefix (no secret).
     * @param description what the key is for.
     * @param roles     the labels of the roles, joined.
     * @param created   when it was created.
     * @param expires   when it expires.
     * @param lastUsed  when it was last used; empty if never.
     * @param expired   whether it is expired.
     * @param rateLimit the label of the rate limit.
     * @param editUrl   the URL of the edit form; {@code null} if the viewer changes nothing of it.
     * @param revokeUrl the URL of the revocation.
     * @param modalId   the id of the confirmation dialog.
     */
    public record ApiKeyRow(String id, String prefix, String description, String roles, String created,
                            String expires, String lastUsed, boolean expired, String rateLimit, String editUrl,
                            String revokeUrl, String modalId) {
    }

    /**
     * The API keys tab of a profile.
     *
     * @param newUrl the URL of the form of a new key; {@code null} if the viewer is not the owner.
     * @param rows   the keys, the newest first.
     * @param csrf   the CSRF token; {@code null} if none.
     */
    public record ApiKeysView(String newUrl, List<ApiKeyRow> rows, Csrf csrf) {
    }

    /**
     * A role in the form of an API key.
     *
     * @param value      the role.
     * @param label      the label.
     * @param checked    whether it is chosen.
     * @param privileged whether it makes the key privileged.
     */
    public record ApiKeyRole(String value, String label, boolean checked, boolean privileged) {
    }

    /**
     * The form of a new or a changed API key.
     *
     * @param action           the URL of the form.
     * @param cancelUrl        the URL of the API keys tab.
     * @param prefix           the prefix of the changed key; {@code null} for a new key.
     * @param editsDetails     whether the viewer changes description, roles, and expiry (owner only).
     * @param description      the description as entered.
     * @param roles            the roles of the owner that the key may carry.
     * @param keyRoles         the labels of the roles of the key, for a viewer who does not edit them.
     * @param expires          the last day of the validity ({@code yyyy-MM-dd}).
     * @param minDate          the first day the date field offers.
     * @param maxDate          the last day the date field offers.
     * @param expiresHint      the hint with the zone and the maximum lifetimes.
     * @param limitsRate       whether the viewer changes the rate limit (admin only).
     * @param rateLimit        the rate limit as entered.
     * @param maxRateLimit     the highest rate limit.
     * @param errors           the error messages.
     * @param descriptionInvalid whether the description violates a rule.
     * @param rolesInvalid     whether the roles violate a rule.
     * @param expiresInvalid   whether the expiry violates a rule.
     * @param rateLimitInvalid whether the rate limit violates a rule.
     * @param csrf             the CSRF token; {@code null} if none.
     */
    @SuppressWarnings("java:S107") // the values of the form
    public record ApiKeyFormView(String action, String cancelUrl, String prefix, boolean editsDetails,
                                 String description, List<ApiKeyRole> roles, String keyRoles, String expires,
                                 String minDate, String maxDate, String expiresHint, boolean limitsRate,
                                 String rateLimit, int maxRateLimit, List<String> errors, boolean descriptionInvalid,
                                 boolean rolesInvalid, boolean expiresInvalid, boolean rateLimitInvalid, Csrf csrf) {
        /**
         * @return {@code true} if this is the form of a new key.
         */
        public boolean isNew() {
            return prefix == null;
        }
    }

    /**
     * The page that shows a new API key once.
     *
     * @param secret      the key in plain text.
     * @param prefix      its prefix.
     * @param description what it is for.
     * @param roles       the labels of its roles, joined.
     * @param expires     when it expires.
     * @param header      the HTTP header that carries it.
     * @param backUrl     the URL of the API keys tab.
     */
    public record ApiKeyCreatedView(String secret, String prefix, String description, String roles, String expires,
                                    String header, String backUrl) {
        @Override
        public String toString() {
            return "ApiKeyCreatedView[prefix=" + prefix + ", secret=REDACTED]";
        }
    }

    /**
     * The error page.
     *
     * @param title   the title.
     * @param message the message.
     * @param backUrl where the user goes back to; {@code null} for none.
     */
    public record ErrorView(String title, String message, String backUrl) {
    }

    /**
     * What the template of a tab of a profile extension receives (parameter {@code context}).
     *
     * @param profileId  the id of the profile.
     * @param owner           whether the viewer owns the profile.
     * @param admin           whether the viewer is an admin.
     * @param active          whether the profile is active.
     * @param profileUrl      the URL of the detail page.
     * @param csrf            the CSRF token; {@code null} if none.
     * @param texts           the texts of the profile pages.
     * @param manages         whether the viewer manages the profile: the owner, an admin, or a manager.
     * @param viewerProfileId the id of the profile of the viewer; {@code null} without profile.
     * @param viewerRoles     the roles of the viewer.
     */
    @SuppressWarnings("java:S107") // the context of the template of an application
    public record FragmentContext(String profileId, boolean owner, boolean admin, boolean active, String profileUrl,
                                  Csrf csrf, UserProfileTexts texts, boolean manages, String viewerProfileId,
                                  Set<String> viewerRoles) {
        /**
         * Copies the roles of the viewer.
         */
        public FragmentContext {
            viewerRoles = viewerRoles == null ? Set.of() : Set.copyOf(viewerRoles);
        }

        /**
         * A context of a viewer who manages the profile exactly if it owns it or is an admin.
         *
         * @param profileId  the id of the profile.
         * @param owner      whether the viewer owns the profile.
         * @param admin      whether the viewer is an admin.
         * @param active     whether the profile is active.
         * @param profileUrl the URL of the detail page.
         * @param csrf       the CSRF token; {@code null} if none.
         * @param texts      the texts of the profile pages.
         */
        @SuppressWarnings("java:S107") // the context of the template of an application
        public FragmentContext(final String profileId, final boolean owner, final boolean admin, final boolean active,
                               final String profileUrl, final Csrf csrf, final UserProfileTexts texts) {
            this(profileId, owner, admin, active, profileUrl, csrf, texts, owner || admin, null, Set.of());
        }
    }
}
