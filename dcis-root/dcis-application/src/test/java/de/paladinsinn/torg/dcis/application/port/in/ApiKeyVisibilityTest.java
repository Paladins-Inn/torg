/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Who sees and manages the API keys of a user profile (ADR-061): the owner creates, lists, and revokes; judges and
 * admins list and revoke; nobody else does anything.
 */
class ApiKeyVisibilityTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-000000000641");

    @Test
    void theOwnerCreatesListsAndRevokes() {
        OperativeCaller owner = new OperativeCaller("syn-owner", Set.of("HANDLER"), PROFILE);

        assertThat(ApiKeyVisibility.createsKeys(PROFILE, owner)).isTrue();
        assertThat(ApiKeyVisibility.managesKeys(PROFILE, owner)).isTrue();
    }

    @Test
    void judgesAndAdminsListAndRevokeButCreateNothing() {
        for (String role : Set.of("JUDGE", "ADMIN")) {
            OperativeCaller manager = new OperativeCaller("syn-" + role, Set.of(role), UUID.randomUUID());

            assertThat(ApiKeyVisibility.managesKeys(PROFILE, manager)).as(role).isTrue();
            assertThat(ApiKeyVisibility.createsKeys(PROFILE, manager)).as(role).isFalse();
        }
    }

    @Test
    void othersAndAnonymousCallersDoNothing() {
        OperativeCaller orga = new OperativeCaller("syn-orga", Set.of("ORGA", "HANDLER", "COMMANDER"),
                UUID.randomUUID());

        assertThat(ApiKeyVisibility.managesKeys(PROFILE, orga)).isFalse();
        assertThat(ApiKeyVisibility.managesKeys(PROFILE, OperativeCaller.anonymous())).isFalse();
        assertThat(ApiKeyVisibility.managesKeys(PROFILE, new OperativeCaller("", Set.of("ADMIN")))).isFalse();
        assertThat(ApiKeyVisibility.createsKeys(PROFILE, orga)).isFalse();
    }

    @Test
    void onlyTheOwnerEditsTheDetailsAndOnlyAnAdminTheRateLimit() {
        OperativeCaller owner = new OperativeCaller("syn-owner", Set.of("HANDLER"), PROFILE);
        OperativeCaller admin = new OperativeCaller("syn-admin", Set.of("ADMIN"), UUID.randomUUID());
        OperativeCaller judge = new OperativeCaller("syn-judge", Set.of("JUDGE"), UUID.randomUUID());

        assertThat(ApiKeyVisibility.editsKeys(PROFILE, owner)).isTrue();
        assertThat(ApiKeyVisibility.editsKeys(PROFILE, admin)).isFalse();
        assertThat(ApiKeyVisibility.limitsKeys(admin)).isTrue();
        assertThat(ApiKeyVisibility.limitsKeys(owner)).isFalse();
        assertThat(ApiKeyVisibility.limitsKeys(judge)).isFalse();
        assertThat(ApiKeyVisibility.limitsKeys(new OperativeCaller("", Set.of("ADMIN")))).isFalse();
    }

    @Test
    void theDetailsAndTheChangeNormalizeTheirValues() {
        ApiKeyDetails details = new ApiKeyDetails("SYN", null, null);
        assertThat(details.roles()).isEmpty();
        assertThat(new ApiKeyDetails("SYN", java.util.EnumSet.of(de.paladinsinn.torg.dcis.domain.model.UserRole.ORGA),
                null).roles()).containsExactly(de.paladinsinn.torg.dcis.domain.model.UserRole.ORGA);
        assertThat(ApiKeyChange.ofDetails(details)).isEqualTo(new ApiKeyChange(details, null));
        assertThat(ApiKeyChange.ofRateLimit(5).rateLimit()).isEqualTo(5);
        assertThat(ApiKeyChange.ofRateLimit(5).isEmpty()).isFalse();
        assertThat(ApiKeyChange.ofDetails(details).isEmpty()).isFalse();
        assertThat(new ApiKeyChange(null, null).isEmpty()).isTrue();
        ApiKeySignIn signIn = new ApiKeySignIn(PROFILE, "p", PROFILE, "u", null, null, null);
        assertThat(signIn.rateLimit()).isEqualTo(-1);
        assertThat(signIn.isRateLimited()).isFalse();
    }

    @Test
    void theHelperHasNoInstances() throws Exception {
        Constructor<ApiKeyVisibility> constructor = ApiKeyVisibility.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        assertThat(constructor.newInstance()).isNotNull();
    }
}
