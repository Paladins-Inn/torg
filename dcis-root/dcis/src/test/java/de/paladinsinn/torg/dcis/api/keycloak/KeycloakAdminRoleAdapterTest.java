/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.keycloak;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Set;

import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The Keycloak Admin REST API adapter against a WireMock server (ADR-012, ADR-056). The stubs are declarative mappings
 * in {@code mappings/keycloak-admin} with fixtures in {@code __files/keycloak-admin}; no real Keycloak is called. All
 * users and groups are synthetic.
 */
@WireMockTest
class KeycloakAdminRoleAdapterTest {
    private static final String ADMIN_USERS = "/admin/realms/syn-admin/users/";
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-21T10:00:00Z"));
    private String base;

    @BeforeEach
    void setUp(final WireMockRuntimeInfo wm) {
        base = wm.getHttpBaseUrl();
    }

    private KeycloakAdminRoleAdapter adapter(final String realm, final String parent) {
        return new KeycloakAdminRoleAdapter(RestClient.create(), base + "/realms/" + realm + "/", "dcis-admin-test",
                "syn-secret", parent, clock);
    }

    private KeycloakAdminRoleAdapter adapter() {
        return adapter("syn-admin", null);
    }

    @Test
    void theRolesAreTheGroupsAtTheExactPathOfARole() {
        assertThat(adapter().roles("sub-commander")).containsExactly(UserRole.COMMANDER);
        assertThat(adapter().roles("sub-plain")).isEmpty();
    }

    @Test
    void theTokenIsKeptUntilShortlyBeforeItExpires() {
        KeycloakAdminRoleAdapter adapter = adapter();

        adapter.roles("sub-plain");
        clock.advance(300 - KeycloakAdminRoleAdapter.TOKEN_MARGIN_SECONDS - 1);
        adapter.roles("sub-plain");
        verify(exactly(1), postRequestedFor(urlPathEqualTo("/realms/syn-admin/protocol/openid-connect/token")));

        clock.advance(1);
        adapter.roles("sub-plain");
        verify(exactly(2), postRequestedFor(urlPathEqualTo("/realms/syn-admin/protocol/openid-connect/token")));
    }

    @Test
    void aTokenWithoutLifetimeIsUsedOnce() {
        KeycloakAdminRoleAdapter adapter = adapter("syn-short", null);

        adapter.roles("sub-plain");
        adapter.roles("sub-plain");

        verify(exactly(2), postRequestedFor(urlPathEqualTo("/realms/syn-short/protocol/openid-connect/token")));
    }

    @Test
    void grantJoinsTheGroupOfAMissingRoleOnly() {
        adapter().grant("sub-plain", UserRole.HANDLER);
        adapter().grant("sub-commander", UserRole.COMMANDER);

        verify(putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-plain/groups/g-handler")));
        verify(exactly(0), putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-commander/groups/g-commander")));
        verify(exactly(0), getRequestedFor(urlEqualTo("/admin/realms/syn-admin/group-by-path/commander")));
    }

    @Test
    void replaceRolesJoinsAndLeavesOnlyTheRoleGroups() {
        Set<UserRole> before = adapter().replaceRoles("sub-commander", EnumSet.of(UserRole.HANDLER, UserRole.ORGA));

        assertThat(before).containsExactly(UserRole.COMMANDER);
        verify(deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-commander/groups/g-commander")));
        verify(putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-commander/groups/g-handler")));
        verify(putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-commander/groups/g-orga")));
        verify(exactly(0), deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-commander/groups/g-team-admin")));
        verify(exactly(0), deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-commander/groups/g-player")));
    }

    @Test
    void aFailedChangeSetsBackTheChangesMadeBefore() {
        KeycloakAdminRoleAdapter adapter = adapter();
        Set<UserRole> roles = EnumSet.of(UserRole.HANDLER, UserRole.COMMANDER, UserRole.ADMIN);

        assertThatThrownBy(() -> adapter.replaceRoles("sub-commander", roles))
                .isInstanceOf(IdentityProviderUnavailableException.class)
                .hasMessageContaining("status=500").hasMessageNotContaining("sub-commander");

        verify(putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-commander/groups/g-handler")));
        verify(deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-commander/groups/g-handler")));
    }

    @Test
    void aFailedChangeJoinsTheGroupsAgainThatItLeftBefore() {
        KeycloakAdminRoleAdapter adapter = adapter();
        Set<UserRole> roles = EnumSet.of(UserRole.HANDLER, UserRole.ADMIN);

        assertThatThrownBy(() -> adapter.replaceRoles("sub-commander", roles))
                .isInstanceOf(IdentityProviderUnavailableException.class);

        verify(deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-commander/groups/g-commander")));
        verify(putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-commander/groups/g-commander")));
        verify(deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-commander/groups/g-handler")));
    }

    @Test
    void aFailedSetBackIsLoggedAndTheFirstFailureIsThrown() {
        KeycloakAdminRoleAdapter adapter = adapter();
        Set<UserRole> roles = EnumSet.of(UserRole.HANDLER, UserRole.ADMIN);

        assertThatThrownBy(() -> adapter.replaceRoles("sub-broken", roles))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("status=500");
        verify(deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-broken/groups/g-handler")));
    }

    @Test
    void aMissingGroupChangesNothing() {
        KeycloakAdminRoleAdapter adapter = adapter();
        Set<UserRole> judge = EnumSet.of(UserRole.JUDGE);

        assertThatThrownBy(() -> adapter.replaceRoles("sub-plain", judge))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("status=404");
        KeycloakAdminRoleAdapter nested = adapter("syn-admin", "/dcis/");
        assertThatThrownBy(() -> nested.grant("sub-plain", UserRole.ORGA))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("no group");
        assertThatThrownBy(() -> nested.grant("sub-plain", UserRole.HANDLER))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("no group");
        verify(exactly(0), putRequestedFor(urlPathEqualTo(ADMIN_USERS + "sub-plain/groups/g-judge")));
    }

    @Test
    void anUnknownUserIsAFailureOfTheIdentityProvider() {
        KeycloakAdminRoleAdapter adapter = adapter();

        assertThatThrownBy(() -> adapter.roles("sub-unknown"))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("status=404");
    }

    @Test
    void aRefusedOrMissingTokenIsAFailureOfTheIdentityProvider() {
        for (String realm : new String[] {"syn-refused", "syn-no-token", "syn-empty-token"}) {
            KeycloakAdminRoleAdapter adapter = adapter(realm, null);
            assertThatThrownBy(() -> adapter.roles("sub-plain"))
                    .isInstanceOf(IdentityProviderUnavailableException.class);
        }
    }

    @Test
    void anUnreachableKeycloakIsAFailureOfTheIdentityProvider() {
        KeycloakAdminRoleAdapter adapter = new KeycloakAdminRoleAdapter(RestClient.create(),
                "http://127.0.0.1:1/realms/syn", "dcis-admin-test", "syn-secret", null, clock);

        assertThatThrownBy(() -> adapter.roles("sub-plain"))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("not reachable");
    }

    @Test
    void theIssuerMustBeARealmAndTheCollaboratorsAreRequired() {
        RestClient client = RestClient.create();

        assertThatIllegalArgumentException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(client, "https://sso.example.invalid/auth", "c", "s", null, clock));
        assertThatNullPointerException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(null, "https://sso.example.invalid/realms/r", "c", "s", null, clock));
        assertThatNullPointerException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(client, null, "c", "s", null, clock));
        assertThatNullPointerException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(client, "https://sso.example.invalid/realms/r", null, "s", null, clock));
        assertThatNullPointerException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(client, "https://sso.example.invalid/realms/r", "c", null, null, clock));
        assertThatNullPointerException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(client, "https://sso.example.invalid/realms/r", "c", "s", null, null));
    }

    @Test
    void withoutConfigurationEveryCallFails() {
        UnconfiguredRoleAdapter unconfigured = new UnconfiguredRoleAdapter();

        assertThatThrownBy(() -> unconfigured.roles("s")).isInstanceOf(IdentityProviderUnavailableException.class)
                .hasMessage(UnconfiguredRoleAdapter.NOT_CONFIGURED);
        assertThatThrownBy(() -> unconfigured.grant("s", UserRole.HANDLER))
                .isInstanceOf(IdentityProviderUnavailableException.class);
        assertThatThrownBy(() -> unconfigured.replaceRoles("s", Set.of()))
                .isInstanceOf(IdentityProviderUnavailableException.class);
    }

    @Test
    void thePropertiesAreConfiguredOnlyWithIssuerClientAndSecret() {
        KeycloakAdminProperties properties = new KeycloakAdminProperties();
        assertThat(properties.isConfigured()).isFalse();
        assertThat(properties.getTimeout()).hasSeconds(5);

        properties.setIssuer("https://sso.example.invalid/realms/syn");
        assertThat(properties.isConfigured()).isFalse();
        properties.setClientId(" ");
        assertThat(properties.isConfigured()).isFalse();
        properties.setClientId("dcis-admin");
        assertThat(properties.isConfigured()).isFalse();
        properties.setClientSecret("syn-secret");
        assertThat(properties.isConfigured()).isTrue();
    }

    /** A clock that the test moves forward. */
    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(final Instant start) {
            now = start;
        }

        void advance(final long seconds) {
            now = now.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
