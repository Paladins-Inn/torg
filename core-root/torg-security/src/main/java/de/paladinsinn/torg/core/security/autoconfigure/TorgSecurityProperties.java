/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.application.service.HmacSecretDigest;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.time.Period;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Configuration of the shared security function ({@code torg.security}, ADR-064): the role catalogue of the
 * application, the role policy, the API keys, and the profile extensions. The group claim and the parent group of the
 * role groups come from {@code kp.sso.groups-claim} and {@code kp.sso.role-group-parent} ({@link KpSsoProperties}).
 */
@Getter
@Setter
@ConfigurationProperties(TorgSecurityProperties.PREFIX)
public class TorgSecurityProperties {
    /** The prefix of the properties. */
    public static final String PREFIX = "torg.security";
    /** The default role check interval of the API keys in minutes. */
    public static final int DEFAULT_ROLE_CHECK_MINUTES = 15;
    /** The default maximum lifetime of a standard API key in years. */
    public static final int DEFAULT_STANDARD_YEARS = 2;
    /** The default maximum lifetime of a privileged API key in months. */
    public static final int DEFAULT_PRIVILEGED_MONTHS = 3;
    /** The default retention of a closed account in years. */
    public static final int DEFAULT_RETENTION_YEARS = 3;
    /** The default lifetime of a link code in minutes. */
    public static final int DEFAULT_LINK_CODE_MINUTES = 10;
    /** The default longest value of an attribute. */
    public static final int DEFAULT_ATTRIBUTE_LENGTH = 255;
    /** The default context of the digest of the API keys. */
    public static final String DEFAULT_API_KEY_DIGEST_CONTEXT = HmacSecretDigest.API_KEY_CONTEXT;

    /**
     * Switches the function on. An application that enables it MUST include the changelog
     * {@code db/changelog/torg-security/torg-security.changelog.yaml} in its schema master.
     */
    private boolean enabled;

    /** The role catalogue: the fixed role groups and the scoped role-group families. */
    private Roles roles = new Roles();

    /** Who grants and revokes which role. */
    private RolePolicy rolePolicy = new RolePolicy();

    /** The API keys of the user profiles (ADR-061). */
    private ApiKeys apiKeys = new ApiKeys();

    /** The user profiles: lifecycle, link codes, history, DriveThruRPG key, and extensions. */
    private Profile profile = new Profile();

    /** Who sees the profiles of others besides the roles of the role policy (ADR-056). */
    private Visibility visibility = new Visibility();

    /** The scheduled purge of closed user profiles (ADR-064). */
    private ProfilePurge profilePurge = new ProfilePurge();

    /** The role catalogue of the application. */
    @Getter
    @Setter
    public static class Roles {
        /** The fixed role groups, for example {@code admin} and {@code chief-editor}. */
        private List<String> fixed = new ArrayList<>();

        /**
         * The scoped role-group families by name with the prefix of their authorities, for example
         * {@code editors: ROLE_EDITOR_}: the group {@code editors/<id>} grants {@code ROLE_EDITOR_<id>}.
         */
        private Map<String, String> scoped = new LinkedHashMap<>();

        /**
         * The closed lists of scopes by family, for example {@code editor: [delphi-council]}: the family accepts only
         * these scopes. A family without a list is open. An application whose list lives in other configuration adds
         * it with a {@link RoleScopeSource} bean.
         */
        private Map<String, List<String>> scopes = new LinkedHashMap<>();

        /** The role that sees, locks, and restores the profiles of others and limits API keys. */
        private String admin = "admin";

        /**
         * The fixed role of a new profile at its first web login, for example {@code handler} of the DCIS (ADR-056):
         * the profile gets it, and the identity provider is asked for its group (best effort). Empty by default: a new
         * profile gets only the roles of the token.
         */
        private String baseRole;
    }

    /** The role policy of the application. */
    @Getter
    @Setter
    public static class RolePolicy {
        /**
         * The roles that a role grants and revokes, by the granting role; an entry {@code <family>/*} stands for every
         * role of a scoped family. Example: {@code admin: [admin, chief-editor, "editors/*"]}.
         */
        private Map<String, List<String>> grants = new LinkedHashMap<>();

        /**
         * The roles that see the lean list of the profiles (name, user name, roles) besides the admin, for example
         * {@code chief-editor}; empty by default.
         */
        private List<String> profileListRoles = new ArrayList<>();

        /** The roles that nobody removes from the own profile. */
        private List<String> protectedOwn = new ArrayList<>(List.of("admin"));

        /** The roles that the owner grants and revokes on the own profile, for example the DCIS {@code handler}. */
        private List<String> selfService = new ArrayList<>();

        /** The roles that the owner resigns from the own profile, for example the DCIS {@code judge} and {@code orga}. */
        private List<String> resignable = new ArrayList<>();

        /** The granting roles whose grants never apply to the own profile, for example the DCIS {@code orga}. */
        private List<String> notOnOwn = new ArrayList<>();

        /**
         * The roles that see and manage every profile, closed ones included, and reload its roles, but grant nothing
         * by this, for example the DCIS {@code judge}. They see neither the contact data nor the identity.
         */
        private List<String> managerRoles = new ArrayList<>();

        /** The roles that list and revoke the API keys of every profile, for example the DCIS {@code judge}. */
        private List<String> keyViewerRoles = new ArrayList<>();

        /**
         * The roles that find every profile by its complete id in the search field of the profile list, whatever its
         * state and visibility, for example the DCIS {@code orga}, {@code judge}, and {@code admin}. The list shows
         * them name, user name, roles, and state; the roles give no right on the profile. Empty by default: nobody.
         */
        private List<String> idSearchRoles = new ArrayList<>();

        /** The roles that open closed accounts again besides the admin, for example the DCIS {@code judge}. */
        private List<String> restoreRoles = new ArrayList<>();

        /** Whether the owner opens the own closed account again. */
        private boolean ownerRestores;
    }

    /** Who sees the profiles of others besides the roles of the role policy. */
    @Getter
    @Setter
    public static class Visibility {
        /**
         * Whether active, publicly visible profiles are visible to everyone, anonymous users included, with their
         * public history (ADR-056); a hidden profile answers like a missing one.
         */
        private boolean publicProfiles;
    }

    /** The API keys of the user profiles. */
    @Getter
    @Setter
    public static class ApiKeys {
        /** The marker at the start of every key, for example {@code codex_}. */
        private String prefix = "torg_";

        /** How long the verified roles of a profile count for an API key before the next check at Keycloak. */
        private Duration roleCheckInterval = Duration.ofMinutes(DEFAULT_ROLE_CHECK_MINUTES);

        /** The maximum lifetime of a key without a privileged role. */
        private Period maxLifetimeStandard = Period.ofYears(DEFAULT_STANDARD_YEARS);

        /** The maximum lifetime of a key with a privileged role. */
        private Period maxLifetimePrivileged = Period.ofMonths(DEFAULT_PRIVILEGED_MONTHS);

        /** The roles that make a key privileged. */
        private List<String> privilegedRoles = new ArrayList<>(List.of("admin"));

        /**
         * The context of the sub-key of the keyed digest of the secrets (HMAC-SHA-256). An application that copies the
         * keys of an older implementation keeps its context, for example the DCIS {@code dcis-api-key-digest-v1}
         * (ADR-061); changing it invalidates every stored key.
         */
        private String digestContext = DEFAULT_API_KEY_DIGEST_CONTEXT;
    }

    /** The scheduled purge of closed user profiles and of expired link codes. */
    @Getter
    @Setter
    public static class ProfilePurge {
        /** The default schedule: every day at 03:30 UTC. */
        public static final String DEFAULT_CRON = "0 30 3 * * *";

        /**
         * The switch of the schedule. On by default, because the data protection concept requires the deletion after
         * the retention. Off: closed profiles and expired link codes stay until the schedule is switched on again.
         */
        private boolean enabled = true;
        /** The schedule as Spring cron expression (second, minute, hour, day of month, month, day of week) in UTC. */
        private String cron = DEFAULT_CRON;
    }

    /** The user profiles. */
    @Getter
    @Setter
    public static class Profile {
        /** How long a closed account is kept before it is purged. */
        private Period retention = Period.ofYears(DEFAULT_RETENTION_YEARS);

        /** How long a one-time link code (Discord) is valid. */
        private Duration linkCodeLifetime = Duration.ofMinutes(DEFAULT_LINK_CODE_MINUTES);

        /** The typed extra fields of the profiles, stored as attributes. */
        private List<Extension> extensions = new ArrayList<>();

        /** The history of the profiles (ADR-053). */
        private History history = new History();

        /** The DriveThruRPG API key of the owner. */
        private DriveThruKey drivethruKey = new DriveThruKey();
    }

    /** The history of the profiles: who reads every entry and who adds manual entries (ADR-053). */
    @Getter
    @Setter
    public static class History {
        /** The roles that read every entry besides the admin, for example the DCIS {@code judge} and {@code orga}. */
        private List<String> readAllRoles = new ArrayList<>();

        /**
         * The visibilities ({@code public}, {@code private}, {@code secret}) of the manual entries by the role that
         * adds them, for example {@code handler: [public, private]}. Empty by default: nobody adds manual entries.
         */
        private Map<String, List<String>> manualEntries = new LinkedHashMap<>();
    }

    /** The DriveThruRPG API key of the owner (ADR-064). */
    @Getter
    @Setter
    public static class DriveThruKey {
        /** Whether the profile pages and the REST API offer the key; on by default (Torg Codex). */
        private boolean enabled = true;
    }

    /** A typed extra field of the profiles. */
    @Getter
    @Setter
    public static class Extension {
        /** The name of the attribute: 1 to 64 lowercase letters, digits, or hyphens. */
        private String name;
        /** The type: {@code string}, {@code enum}, or {@code reference}. */
        private String type = "string";
        /** The allowed values of an {@code enum}. */
        private List<String> values = new ArrayList<>();
        /** The kind of the reference of a {@code reference}; a {@code ProfileExtension} validates it. */
        private String reference;
        /** Whether the attribute is required. */
        private boolean required;
        /** Whether the attribute is stored encrypted. */
        private boolean encrypted;
        /** The longest value in characters; at most 2048. */
        private int maxLength = DEFAULT_ATTRIBUTE_LENGTH;
        /** Who sees the attribute: {@code public}, {@code owner}, or {@code admin}. */
        private String visibility = "owner";
        /** Who edits the attribute: {@code owner} or {@code admin}. */
        private String editableBy = "owner";
    }
}
