/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.domain.ApiKey;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The records, exceptions, and access rules of the driving ports (ADR-064). Adapted from the DCIS tests
 * {@code UserProfilePortsTest} and {@code ApiKeyVisibilityTest}. All data is synthetic.
 */
class SecurityPortsTest {
    private static final UUID OWN = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final SecurityCaller OWNER = new SecurityCaller(OWN, "iss", "sub", Set.of());
    private static final SecurityCaller ADMIN = new SecurityCaller(UUID.randomUUID(), "iss", "adm",
            Set.of(Fixtures.ADMIN));
    private static final SecurityCaller CHIEF = new SecurityCaller(UUID.randomUUID(), "iss", "chief",
            Set.of(Fixtures.CHIEF));
    private static final UserProfile PROFILE = UserProfile.builder().id(OWN).issuer("iss").subject("sub").build();

    @Test
    void theCallerKnowsItsIdentity() {
        SecurityCaller anonymous = SecurityCaller.anonymous();
        assertThat(anonymous.isAnonymous()).isTrue();
        assertThat(anonymous.logId()).isEqualTo("anonymous");
        assertThat(anonymous.owns(OWN)).isFalse();
        assertThat(anonymous.hasIdentity("iss", "sub")).isFalse();
        assertThat(new SecurityCaller(null, "iss", null, null).isAnonymous()).isTrue();
        assertThat(new SecurityCaller(null, "iss", null, null).roles()).isEmpty();
        assertThat(OWNER.isAnonymous()).isFalse();
        assertThat(OWNER.owns(OWN)).isTrue();
        assertThat(OWNER.owns(UUID.randomUUID())).isFalse();
        assertThat(new SecurityCaller(null, "iss", "sub", Set.of()).owns(OWN)).isFalse();
        assertThat(OWNER.hasIdentity("iss", "sub")).isTrue();
        assertThat(OWNER.hasIdentity("other", "sub")).isFalse();
        assertThat(OWNER.hasIdentity("iss", "other")).isFalse();
        assertThat(OWNER.logId()).isEqualTo(OWN.toString());
    }

    @Test
    void theOwnerAndTheAdminManageAndListersSeeTheLeanList() {
        ProfileAccess access = new ProfileAccess(Fixtures.policy());
        assertThat(access.policy()).isNotNull();
        assertThat(access.owns(OWNER, PROFILE)).isTrue();
        assertThat(access.manages(OWNER, PROFILE)).isTrue();
        assertThat(access.manages(ADMIN, PROFILE)).isTrue();
        assertThat(access.manages(CHIEF, PROFILE)).isFalse();
        assertThat(access.isAdmin(new SecurityCaller(null, null, null, Set.of(Fixtures.ADMIN)))).isFalse();
        assertThat(access.sees(CHIEF, PROFILE)).isFalse();
        assertThat(access.managesKeys(OWNER, OWN)).isTrue();
        assertThat(access.managesKeys(ADMIN, OWN)).isTrue();
        assertThat(access.managesKeys(CHIEF, OWN)).isFalse();
        assertThat(access.listsProfiles(SecurityCaller.anonymous())).isFalse();

        ProfileAccess lean = new ProfileAccess(Fixtures.policy(Fixtures.CHIEF));
        assertThat(lean.listsProfiles(CHIEF)).isTrue();
        assertThat(lean.sees(CHIEF, PROFILE)).isTrue();
        assertThat(lean.sees(CHIEF, PROFILE.toBuilder().locked(java.time.Instant.EPOCH).build()))
                .as("the lean view covers active profiles only").isFalse();
        assertThat(lean.sees(CHIEF, PROFILE.toBuilder().closedAt(java.time.Instant.EPOCH).build())).isFalse();
        assertThat(lean.sees(ADMIN, PROFILE.toBuilder().locked(java.time.Instant.EPOCH).build())).isTrue();
        assertThat(lean.sees(OWNER, PROFILE.toBuilder().closedAt(java.time.Instant.EPOCH).build())).isTrue();
        assertThat(lean.manages(CHIEF, PROFILE)).isFalse();
        assertThatNullPointerException().isThrownBy(() -> new ProfileAccess(null));
    }

    @Test
    void pagesAndRequestsAreNormalized() {
        PageRequest request = new PageRequest(-1, 500);
        assertThat(request.page()).isZero();
        assertThat(request.size()).isEqualTo(PageRequest.MAX_SIZE);
        assertThat(new PageRequest(0, 501).size()).isEqualTo(500);
        assertThat(new PageRequest(2, 0).size()).isEqualTo(1);
        assertThat(new PageRequest(2, 10).offset()).isEqualTo(20);
        Page<Integer> page = new Page<>(List.of(1, 2), 0, 2, 5);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(new Page<>(List.of(), 0, 10, 0).totalPages()).isEqualTo(1);
        assertThat(page.map(String::valueOf).content()).containsExactly("1", "2");
    }

    @Test
    void theRecordsCopyAndRedact() {
        LoginIdentity identity = new LoginIdentity("iss", "sub", "user", "Syn", "syn@example.invalid", null, null);
        assertThat(identity.roles()).isEmpty();
        assertThat(identity.toString()).doesNotContain("syn@example.invalid", "sub");
        assertThatNullPointerException().isThrownBy(() -> new LoginIdentity(null, "s", null, null, null, null, null));
        assertThatNullPointerException().isThrownBy(() -> new LoginIdentity("i", null, null, null, null, null, null));
        assertThat(new SignedIn(OWN, null, true).roles()).isEmpty();
        assertThatNullPointerException().isThrownBy(() -> new SignedIn(null, Set.of(), true));
        assertThat(new UserProfileFilter("admin", " syn ", true, true).text()).isEqualTo("syn");
        assertThat(new UserProfileFilter(null, " ", false, false).text()).isNull();
        assertThat(UserProfileFilter.ACTIVE.includeClosed()).isFalse();
        Map<String, String> attributes = new HashMap<>();
        attributes.put("a", null);
        assertThat(new UserProfileChanges("n", false, null, attributes).attributes()).containsKey("a");
        assertThat(new UserProfileChanges("n", false, null, null).attributes()).isNull();
        assertThat(new ApiKeyDetails("d", null, null).roles()).isEmpty();
        assertThat(new ApiKeyChange(null, null).isEmpty()).isTrue();
        assertThat(new ApiKeyChange(new ApiKeyDetails("d", Set.of(), null), null).isEmpty()).isFalse();
        assertThat(new ApiKeyChange(null, 5).isEmpty()).isFalse();
        assertThat(new IssuedApiKey(ApiKey.builder().build(), "codex_secret").toString())
                .doesNotContain("codex_secret");
        assertThat(new IssuedLinkCode("ABCDEFGH", Instant.EPOCH).toString()).doesNotContain("ABCDEFGH");
        ApiKeySignIn signIn = new ApiKeySignIn(UUID.randomUUID(), "codex_1", OWN, "user", "iss", "sub", null, 5);
        assertThat(signIn.roles()).isEmpty();
        assertThat(signIn.isRateLimited()).isTrue();
        assertThat(signIn.caller().owns(OWN)).isTrue();
        assertThat(new ApiKeySignIn(UUID.randomUUID(), "p", OWN, "u", "i", "s", Set.of(), -1).isRateLimited())
                .isFalse();
        assertThatNullPointerException().isThrownBy(() -> new ApiKeySignIn(null, "p", OWN, "u", "i", "s", null, 1));
        assertThatNullPointerException().isThrownBy(() -> new ApiKeySignIn(UUID.randomUUID(), "p", null, "u", "i",
                "s", null, 1));
    }

    @Test
    void theExceptionsCarryNoPersonalData() {
        List<Violation> violations = List.of(Violation.of("name", Violation.REQUIRED));
        assertThat(new InvalidProfileException(violations).getViolations()).isEqualTo(violations);
        assertThat(new InvalidApiKeyException(violations).getViolations()).isEqualTo(violations);
        assertThat(new ProfileNotFoundException(OWN)).hasMessageContaining(OWN.toString());
        assertThat(new ApiKeyNotFoundException(OWN)).hasMessageContaining(OWN.toString());
        assertThat(new ProfileAccessDeniedException("c", OWN)).hasMessageContaining("c");
        assertThat(new ConcurrentChangeException(OWN, 1L, 2L)).hasMessageContaining("expected=1");
        assertThat(new UserNameTakenException()).hasMessageContaining("another identity");
        assertThat(new IdentityProviderUnavailableException("down", null)).hasMessage("down");
        assertThat(new LinkCodeInvalidException()).hasMessageContaining("not valid");
        assertThat(new DiscordIdTakenException()).hasMessageContaining("another profile");
    }

    @Test
    void anExtensionAddsNoFragmentsByDefault() {
        ProfileExtension extension = (profile, definition, value) -> List.of();
        assertThat(extension.fragments()).isEmpty();
        assertThat(new ProfileExtension.ProfilePageFragment("tab", "t.jte", "k").template()).isEqualTo("t.jte");
    }
}
