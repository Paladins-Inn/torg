/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.autoconfigure.TorgSecurityProperties;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileVisibility;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The configuration of torg-security in the DCIS keeps the rules of ADR-056, ADR-061, and ADR-053 (ADR-064): the five
 * fixed role groups, the grants of admin and orga, the self-service, the resignation, the manager role {@code judge},
 * restoring by the owner, the base role {@code handler}, the public profiles, the history levels, the API keys, and the
 * switches of the pages. The visibility rules of the DCIS read model ({@link UserProfileVisibility}) stay in step with
 * those of torg-security under this configuration.
 */
class DcisTorgSecurityPolicyTest {
    private static final List<String> ROLES = List.of("handler", "commander", "orga", "judge", "admin");
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    private static TorgSecurityProperties properties() {
        return DcisConfigurationFiles.binder("application.yaml").bind("torg.security", TorgSecurityProperties.class)
                .get();
    }

    @Test
    void theRolesAndTheirPolicyAreThoseOfAdr056() {
        TorgSecurityProperties properties = properties();

        assertThat(properties.isEnabled()).isTrue();
        assertThat(properties.getRoles().getFixed()).containsExactlyElementsOf(ROLES);
        assertThat(properties.getRoles().getScoped()).as("the campaigns, ADR-062").containsOnly(
                Map.entry("orga", "ROLE_ORGA_"), Map.entry("judge", "ROLE_JUDGE_"));
        assertThat(properties.getRoles().getAdmin()).isEqualTo("admin");
        assertThat(properties.getRoles().getBaseRole()).as("the first web login adds handler").isEqualTo("handler");
        TorgSecurityProperties.RolePolicy policy = properties.getRolePolicy();
        assertThat(policy.getGrants()).containsOnlyKeys("admin", "orga");
        assertThat(policy.getGrants().get("admin")).containsAll(ROLES).contains("orga/*", "judge/*").hasSize(7);
        assertThat(policy.getGrants().get("orga")).containsExactly("judge", "judge/*");
        assertThat(policy.getNotOnOwn()).containsExactly("orga");
        assertThat(policy.getProtectedOwn()).containsExactly("admin");
        assertThat(policy.getSelfService()).containsExactlyInAnyOrder("handler", "commander");
        assertThat(policy.getResignable()).containsExactlyInAnyOrder("judge", "orga");
        assertThat(policy.getManagerRoles()).containsExactly("judge");
        assertThat(policy.getKeyViewerRoles()).containsExactly("judge");
        assertThat(policy.getRestoreRoles()).containsExactly("judge");
        assertThat(policy.getIdSearchRoles()).containsExactlyInAnyOrder("orga", "judge", "admin");
        assertThat(policy.isOwnerRestores()).isTrue();
        assertThat(policy.getProfileListRoles()).isEmpty();
        assertThat(properties.getVisibility().isPublicProfiles()).isTrue();
    }

    @Test
    void theHistoryTheApiKeysAndThePagesFollowTheDcis() {
        TorgSecurityProperties properties = properties();

        assertThat(properties.getProfile().getHistory().getReadAllRoles())
                .containsExactlyInAnyOrder("admin", "judge", "orga");
        assertThat(properties.getProfile().getHistory().getManualEntries()).containsOnlyKeys("admin", "judge",
                "orga", "handler");
        assertThat(properties.getProfile().getHistory().getManualEntries().get("orga"))
                .containsExactlyInAnyOrder("private", "secret");
        assertThat(properties.getProfile().getHistory().getManualEntries().get("handler"))
                .containsExactlyInAnyOrder("public", "private");
        assertThat(properties.getProfile().getDrivethruKey().isEnabled()).isFalse();
        TorgSecurityProperties.ApiKeys keys = properties.getApiKeys();
        assertThat(keys.getPrefix()).isEqualTo("dcis_");
        assertThat(keys.getDigestContext()).isEqualTo("dcis-api-key-digest-v1");
        assertThat(keys.getPrivilegedRoles()).containsExactlyInAnyOrder("judge", "admin", "orga", "judge/*",
                "orga/*");
        assertThat(keys.getMaxLifetimeStandard()).isEqualTo(Period.ofYears(2));
        assertThat(keys.getMaxLifetimePrivileged()).isEqualTo(Period.ofMonths(3));
        assertThat(keys.getRoleCheckInterval()).isEqualTo(Duration.ofMinutes(15));
        var binder = DcisConfigurationFiles.binder("application.yaml");
        assertThat(binder.bind("torg.security.web.enabled", Boolean.class).get()).isTrue();
        assertThat(binder.bind("torg.security.web.base-path", String.class).get()).isEqualTo("/user-profile");
        assertThat(binder.bind("torg.security.web.discord-link.enabled", Boolean.class).get()).isTrue();
        assertThat(binder.bind("torg.security.api.enabled", Boolean.class).get()).isTrue();
        assertThat(binder.bind("torg.security.api.base-path", String.class).get()).isEqualTo("/api/user-profile");
        assertThat(binder.bind("dcis.encryption", Map.class).isBound()).as("replaced by torg.encryption").isFalse();
        assertThat(binder.bind("dcis.api-keys", Map.class).isBound()).isFalse();
        assertThat(binder.bind("dcis.keycloak-admin", Map.class).isBound()).isFalse();
    }

    @Test
    void theVisibilityOfTheReadModelIsThatOfTorgSecurity() {
        ProfileAccess access = new ProfileAccess(policy(properties()));
        UUID ownerId = UUID.randomUUID();
        List<OperativeCaller> callers = List.of(OperativeCaller.anonymous(), caller("owner", ownerId),
                caller("other", UUID.randomUUID(), "handler", "commander"), caller("orga", null, "orga"),
                caller("judge", null, "judge"), caller("admin", null, "admin"));
        Instant now = Instant.parse("2026-12-26T10:00:00Z");
        for (boolean visible : List.of(true, false)) {
            for (Instant closed : java.util.Arrays.asList(null, now)) {
                for (Instant locked : java.util.Arrays.asList(null, now)) {
                    var shared = de.paladinsinn.torg.core.security.domain.UserProfile.builder().id(ownerId)
                            .issuer(ISSUER).subject("sub-owner").userName("owner").publiclyVisible(visible)
                            .closedAt(closed).locked(locked).roles(Set.of("handler")).build();
                    UserProfile dcis = UserProfile.builder().id(ownerId).issuer(ISSUER).subject("sub-owner")
                            .userName("owner").publiclyVisible(visible)
                            .deleted(closed == null ? null : closed.atOffset(ZoneOffset.UTC))
                            .locked(locked == null ? null : locked.atOffset(ZoneOffset.UTC)).build();
                    for (OperativeCaller caller : callers) {
                        SecurityCaller securityCaller = securityCaller(caller);
                        assertThat(UserProfileVisibility.sees(caller, dcis))
                                .as("sees: %s, visible=%s, closed=%s, locked=%s", caller.name(), visible, closed,
                                        locked)
                                .isEqualTo(access.sees(securityCaller, shared));
                        assertThat(UserProfileVisibility.manages(caller, dcis))
                                .as("manages: %s", caller.name()).isEqualTo(access.manages(securityCaller, shared));
                        assertThat(UserProfileVisibility.managesAll(caller)).as("lists all: %s", caller.name())
                                .isEqualTo(access.listsAll(securityCaller));
                    }
                }
            }
        }
    }

    private static OperativeCaller caller(final String user, final UUID profile, final String... roles) {
        Set<String> upper = java.util.Arrays.stream(roles).map(role -> role.toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
        return new OperativeCaller(user, upper, ISSUER, "sub-" + user, profile);
    }

    private static SecurityCaller securityCaller(final OperativeCaller caller) {
        if (caller.isAnonymous()) {
            return SecurityCaller.anonymous();
        }
        return new SecurityCaller(caller.profileId(), caller.issuer(), caller.subject(), caller.roles().stream()
                .map(role -> UserRole.of(role).orElseThrow().getGroup()).collect(Collectors.toSet()));
    }

    /** The role policy as the auto-configuration of torg-security builds it from the properties. */
    private static RolePolicy policy(final TorgSecurityProperties properties) {
        TorgSecurityProperties.RolePolicy policy = properties.getRolePolicy();
        Map<String, Set<HistoryVisibility>> manual = new LinkedHashMap<>();
        properties.getProfile().getHistory().getManualEntries().forEach((role, levels) -> manual.put(role,
                levels.stream().map(level -> HistoryVisibility.ofSlug(level).orElseThrow())
                        .collect(Collectors.toSet())));
        return new RolePolicy(new RoleCatalogue(properties.getRoles().getFixed(), properties.getRoles().getScoped()),
                policy.getGrants(), policy.getProtectedOwn(), properties.getRoles().getAdmin(),
                policy.getProfileListRoles(), RolePolicy.Rules.builder()
                .selfService(Set.copyOf(policy.getSelfService())).resignable(Set.copyOf(policy.getResignable()))
                .notOnOwn(Set.copyOf(policy.getNotOnOwn())).managerRoles(Set.copyOf(policy.getManagerRoles()))
                .keyViewerRoles(Set.copyOf(policy.getKeyViewerRoles()))
                .restoreRoles(Set.copyOf(policy.getRestoreRoles())).ownerRestores(policy.isOwnerRestores())
                .baseRole(properties.getRoles().getBaseRole())
                .publicProfiles(properties.getVisibility().isPublicProfiles())
                .historyReadAllRoles(Set.copyOf(properties.getProfile().getHistory().getReadAllRoles()))
                .manualHistory(manual).build());
    }
}
