/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The value types, exceptions, and visibility rules of the user profile ports (ADR-056).
 */
class UserProfilePortsTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final OperativeCaller OWNER = new OperativeCaller("syn-owner", Set.of("HANDLER"), ISSUER, "sub", UUID.randomUUID());
    private static final OperativeCaller OTHER = new OperativeCaller("syn-other", Set.of("HANDLER", "COMMANDER"));
    private static final OperativeCaller ORGA = new OperativeCaller("syn-orga", Set.of("ORGA"));
    private static final OperativeCaller JUDGE = new OperativeCaller("syn-judge", Set.of("JUDGE"));
    private static final OperativeCaller ADMIN = new OperativeCaller("syn-admin", Set.of("ADMIN"));

    private static UserProfile profile(final boolean visible) {
        return UserProfile.newFor(ISSUER, "sub", "syn-owner", "SYN Owner", null,
                Set.of(), CLOCK).toBuilder().publiclyVisible(visible).build();
    }

    @Test
    void aBlacklistEntryNeedsAnIdOnly() {
        UUID id = UUID.randomUUID();

        assertThat(new BlacklistEntry(id, null).name()).isNull();
        assertThatNullPointerException().isThrownBy(() -> new BlacklistEntry(null, "n"));
    }

    @Test
    void theIdentityOfACallerIsIssuerAndSubject() {
        assertThat(OWNER.hasIdentity(ISSUER, "sub")).isTrue();
        assertThat(OWNER.hasIdentity(ISSUER, "other")).isFalse();
        assertThat(OWNER.hasIdentity("https://other.example.invalid", "sub")).isFalse();
        assertThat(new OperativeCaller("", Set.of(), ISSUER, "sub", null).hasIdentity(ISSUER, "sub"))
                .as("anonymous callers have no identity").isFalse();
        assertThat(new OperativeCaller("u", Set.of(), null, "sub", null).hasIdentity(null, "sub")).isFalse();
        assertThat(new OperativeCaller("u", Set.of(), ISSUER, null, null).hasIdentity(ISSUER, null)).isFalse();
        assertThat(new OperativeCaller("u", Set.of()).issuer()).isNull();
    }

    @Test
    void theExceptionsCarryTheirReason() {
        UUID id = UUID.randomUUID();

        assertThat(new UserProfileNotFoundException(id)).hasMessageContaining(id.toString());
        assertThat(new InvalidUserProfileException(List.of(Violation.of("name", Violation.REQUIRED)))
                .violationCodes()).containsExactly(Violation.of("name", Violation.REQUIRED));
    }

    @Test
    void publicProfilesAreVisibleToEveryonePrivateOnesToTheirManagers() {
        UserProfile visible = profile(true);
        UserProfile hidden = profile(false);

        assertThat(UserProfileVisibility.sees(OperativeCaller.anonymous(), visible)).isTrue();
        assertThat(UserProfileVisibility.sees(OperativeCaller.anonymous(), hidden)).isFalse();
        assertThat(UserProfileVisibility.sees(OTHER, hidden)).isFalse();
        assertThat(UserProfileVisibility.sees(ORGA, hidden)).isFalse();
        assertThat(UserProfileVisibility.sees(OWNER, hidden)).isTrue();
        assertThat(UserProfileVisibility.sees(JUDGE, hidden)).isTrue();
        assertThat(UserProfileVisibility.sees(OTHER, visible.delete(CLOCK))).isFalse();
        assertThat(UserProfileVisibility.sees(OTHER, visible.toBuilder().locked(visible.getCreated()).build()))
                .as("a locked profile is not active").isFalse();
    }

    @Test
    void theRightsFollowTheRoleConcept() {
        UserProfile profile = profile(true);

        assertThat(UserProfileVisibility.manages(OWNER, profile)).isTrue();
        assertThat(UserProfileVisibility.manages(ORGA, profile)).isFalse();
        assertThat(UserProfileVisibility.manages(ADMIN, profile)).isTrue();
        assertThat(UserProfileVisibility.changesCommanderFactions(OWNER, profile)).isTrue();
        assertThat(UserProfileVisibility.changesCommanderFactions(ADMIN, profile)).isTrue();
        assertThat(UserProfileVisibility.changesCommanderFactions(JUDGE, profile)).isFalse();
        assertThat(UserProfileVisibility.listsDeleted(ADMIN)).isTrue();
        assertThat(UserProfileVisibility.listsDeleted(ORGA)).isFalse();
        assertThat(UserProfileVisibility.owns(new OperativeCaller("syn-owner", Set.of("HANDLER")), profile))
                .as("the user name alone owns nothing").isFalse();
    }
}
