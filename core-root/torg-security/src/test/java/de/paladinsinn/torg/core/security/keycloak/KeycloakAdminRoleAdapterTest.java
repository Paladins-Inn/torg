/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.keycloak;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Set;

import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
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
 * The Keycloak Admin REST API adapter against a WireMock server (ADR-012, ADR-056, ADR-064), adapted from the DCIS
 * test of the same name. The stubs are declarative mappings in {@code mappings/keycloak-admin} with fixtures in
 * {@code __files/keycloak-admin}; no real Keycloak is called. All users and groups are synthetic.
 */
@WireMockTest
class KeycloakAdminRoleAdapterTest {
    private static final String ADMIN = "/admin/realms/syn-admin";
    private static final String ADMIN_USERS = ADMIN + "/users/";
    private static final String TOKEN = "/realms/syn-admin/protocol/openid-connect/token";
    private final MovingClock clock = new MovingClock();
    private String base;

    @BeforeEach
    void setUp(final WireMockRuntimeInfo wm) {
        base = wm.getHttpBaseUrl();
    }

    private KeycloakAdminRoleAdapter adapter(final String realm, final String parent) {
        return new KeycloakAdminRoleAdapter(RestClient.create(), base + "/realms/" + realm + "/", "syn-codex-test",
                "syn-secret", new RoleGroupMapping(Fixtures.catalogue(), parent), clock);
    }

    private KeycloakAdminRoleAdapter adapter(final String parent) {
        return adapter("syn-admin", parent);
    }

    private KeycloakAdminRoleAdapter adapter() {
        return adapter("/syn-codex/");
    }

    @Test
    void theRolesAreTheGroupsAtTheExactPathOfARole() {
        assertThat(adapter().roles("sub-chief")).containsExactly(Fixtures.CHIEF, Fixtures.EDITOR_A);
        assertThat(adapter().roles("sub-plain")).isEmpty();
        assertThat(adapter().roles("sub-nullbody")).as("an answer without body has no groups").isEmpty();
    }

    @Test
    void theGroupsOfAUserAreReadPageByPage() {
        KeycloakAdminRoleAdapter paged = new KeycloakAdminRoleAdapter(RestClient.create(), base + "/realms/syn-admin",
                "syn-codex-test", "syn-secret", new RoleGroupMapping(Fixtures.catalogue(), "syn-codex"), clock, 2);

        assertThat(paged.roles("sub-many")).containsExactly(Fixtures.ADMIN, Fixtures.EDITOR_A);
    }

    @Test
    void theTokenIsKeptUntilShortlyBeforeItExpires() {
        KeycloakAdminRoleAdapter adapter = adapter();

        adapter.roles("sub-plain");
        clock.advance(Duration.ofSeconds(300 - KeycloakAdminRoleAdapter.TOKEN_MARGIN_SECONDS - 1));
        adapter.roles("sub-plain");
        verify(exactly(1), postRequestedFor(urlPathEqualTo(TOKEN)));

        clock.advance(Duration.ofSeconds(1));
        adapter.roles("sub-plain");
        verify(exactly(2), postRequestedFor(urlPathEqualTo(TOKEN)));
    }

    @Test
    void aTokenWithoutLifetimeIsUsedOnce() {
        KeycloakAdminRoleAdapter adapter = adapter("syn-short", "syn-codex");

        adapter.roles("sub-plain");
        adapter.roles("sub-plain");

        verify(exactly(2), postRequestedFor(urlPathEqualTo("/realms/syn-short/protocol/openid-connect/token")));
    }

    @Test
    void replaceRolesJoinsAndLeavesOnlyTheRoleGroups() {
        Set<String> before = adapter().replaceRoles("sub-chief", Set.of(Fixtures.ADMIN, Fixtures.EDITOR_B));

        assertThat(before).containsExactly(Fixtures.CHIEF, Fixtures.EDITOR_A);
        verify(deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-chief/groups/g-chief")));
        verify(deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-chief/groups/g-ed-a")));
        verify(putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-chief/groups/g-admin")));
        verify(putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-chief/groups/g-ed-b")));
        for (String untouched : new String[] {"g-editors", "g-other-admin", "g-case", "g-without-path"}) {
            verify(exactly(0), deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-chief/groups/" + untouched)));
        }
    }

    @Test
    void replaceRolesKeepsTheRolesTheUserHas() {
        assertThat(adapter().replaceRoles("sub-chief", Set.of(Fixtures.CHIEF, Fixtures.EDITOR_A)))
                .containsExactly(Fixtures.CHIEF, Fixtures.EDITOR_A);

        verify(exactly(0), putRequestedFor(urlPathEqualTo(ADMIN_USERS + "sub-chief/groups/g-chief")));
        verify(exactly(0), deleteRequestedFor(urlPathEqualTo(ADMIN_USERS + "sub-chief/groups/g-chief")));
    }

    @Test
    void aMissingScopedGroupIsCreatedBelowItsFamily() {
        adapter().replaceRoles("sub-plain", Set.of("editors/SYN-NEW"));

        verify(postRequestedFor(urlEqualTo(ADMIN + "/groups/g-editors/children")));
        verify(putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-plain/groups/g-ed-new")));
    }

    @Test
    void missingParentsOfAScopedGroupAreCreatedToo() {
        adapter("syn-fresh").replaceRoles("sub-plain", Set.of(Fixtures.EDITOR_A));

        verify(postRequestedFor(urlEqualTo(ADMIN + "/groups")));
        verify(postRequestedFor(urlEqualTo(ADMIN + "/groups/g-fresh/children")));
        verify(postRequestedFor(urlEqualTo(ADMIN + "/groups/g-fresh-editors/children")));
        verify(putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-plain/groups/g-fresh-a")));
    }

    @Test
    void aCreatedGroupWithoutLocationIsFoundByItsPath() {
        adapter("syn-nolocation").replaceRoles("sub-plain", Set.of(Fixtures.EDITOR_A));
        verify(putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-plain/groups/g-nl-a")));

        KeycloakAdminRoleAdapter adapter = adapter("syn-nolocation");
        Set<String> lost = Set.of(Fixtures.EDITOR_B);
        assertThatThrownBy(() -> adapter.replaceRoles("sub-plain", lost))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("did not return");
    }

    @Test
    void aRefusedCreationOrLookupChangesNothing() {
        KeycloakAdminRoleAdapter adapter = adapter();
        Set<String> denied = Set.of("editors/SYN-DENIED");
        Set<String> broken = Set.of("editors/SYN-ERR");

        assertThatThrownBy(() -> adapter.replaceRoles("sub-chief", denied))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("status=403");
        assertThatThrownBy(() -> adapter.replaceRoles("sub-chief", broken))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("status=500");
        Set<String> reset = Set.of("editors/SYN-RESET");
        assertThatThrownBy(() -> adapter.replaceRoles("sub-chief", reset))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("not reachable");
        verify(exactly(0), deleteRequestedFor(urlPathEqualTo(ADMIN_USERS + "sub-chief/groups/g-chief")));
    }

    @Test
    void aMissingGroupOfAFixedRoleIsNotCreated() {
        KeycloakAdminRoleAdapter adapter = adapter("syn-empty");
        for (String role : new String[] {Fixtures.ADMIN, Fixtures.CHIEF}) {
            Set<String> roles = Set.of(role);
            assertThatThrownBy(() -> adapter.replaceRoles("sub-plain", roles))
                    .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("no group");
        }
        KeycloakAdminRoleAdapter missing = adapter("syn-missing");
        Set<String> admin = Set.of(Fixtures.ADMIN);
        assertThatThrownBy(() -> missing.replaceRoles("sub-plain", admin))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("no group");
        verify(exactly(0), postRequestedFor(urlPathEqualTo(ADMIN + "/groups")));
    }

    @Test
    void aFailedChangeSetsBackTheChangesMadeBefore() {
        KeycloakAdminRoleAdapter adapter = adapter();
        Set<String> roles = Set.of(Fixtures.ADMIN, Fixtures.EDITOR_A);

        assertThatThrownBy(() -> adapter.replaceRoles("sub-failing", roles))
                .isInstanceOf(IdentityProviderUnavailableException.class)
                .hasMessageContaining("status=500").hasMessageNotContaining("sub-failing");

        verify(deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-failing/groups/g-chief")));
        verify(putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-failing/groups/g-admin")));
        verify(deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-failing/groups/g-admin")));
        verify(putRequestedFor(urlEqualTo(ADMIN_USERS + "sub-failing/groups/g-chief")));
    }

    @Test
    void aFailedSetBackIsLoggedAndTheFirstFailureIsThrown() {
        KeycloakAdminRoleAdapter adapter = adapter();
        Set<String> roles = Set.of(Fixtures.ADMIN, Fixtures.EDITOR_A);

        assertThatThrownBy(() -> adapter.replaceRoles("sub-broken", roles))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("status=500");
        verify(deleteRequestedFor(urlEqualTo(ADMIN_USERS + "sub-broken/groups/g-admin")));
    }

    @Test
    void aRoleOutsideTheCatalogueIsRefused() {
        KeycloakAdminRoleAdapter adapter = adapter();
        Set<String> roles = Set.of("handler");

        assertThatIllegalArgumentException().isThrownBy(() -> adapter.replaceRoles("sub-plain", roles));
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
        // Nothing listens on port 1 of the loopback interface.
        KeycloakAdminRoleAdapter adapter = new KeycloakAdminRoleAdapter(RestClient.create(),
                "http://127.0.0.1:1/realms/syn", "syn-codex-test", "syn-secret",
                new RoleGroupMapping(Fixtures.catalogue(), null), clock);

        assertThatThrownBy(() -> adapter.roles("sub-plain"))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("not reachable");
        assertThatThrownBy(() -> adapter.activeRoles("sub-plain"))
                .isInstanceOf(IdentityProviderUnavailableException.class).hasMessageContaining("not reachable");
    }

    @Test
    void theIssuerMustBeARealmAndTheCollaboratorsAreRequired() {
        RestClient client = RestClient.create();
        RoleGroupMapping mapping = new RoleGroupMapping(Fixtures.catalogue(), null);
        String realm = "https://sso.example.invalid/realms/r";

        assertThatIllegalArgumentException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(client, "https://sso.example.invalid/auth", "c", "s", mapping, clock));
        assertThatIllegalArgumentException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(client, realm, "c", "s", mapping, clock, 0));
        assertThatNullPointerException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(null, realm, "c", "s", mapping, clock));
        assertThatNullPointerException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(client, null, "c", "s", mapping, clock));
        assertThatNullPointerException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(client, realm, null, "s", mapping, clock));
        assertThatNullPointerException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(client, realm, "c", null, mapping, clock));
        assertThatNullPointerException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(client, realm, "c", "s", null, clock));
        assertThatNullPointerException().isThrownBy(() ->
                new KeycloakAdminRoleAdapter(client, realm, "c", "s", mapping, null));
    }

    @Test
    void withoutConfigurationEveryCallFails() {
        UnconfiguredRoleAdapter unconfigured = new UnconfiguredRoleAdapter();
        Set<String> none = Set.of();

        assertThatThrownBy(() -> unconfigured.roles("s")).isInstanceOf(IdentityProviderUnavailableException.class)
                .hasMessage(UnconfiguredRoleAdapter.NOT_CONFIGURED);
        assertThatThrownBy(() -> unconfigured.replaceRoles("s", none))
                .isInstanceOf(IdentityProviderUnavailableException.class);
        assertThatThrownBy(() -> unconfigured.activeRoles("s"))
                .isInstanceOf(IdentityProviderUnavailableException.class);
    }
}
