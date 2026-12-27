/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Period;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The search of the profile list by a complete id (ADR-064): the roles of the search by id find exactly the profile,
 * whatever its state and visibility; for everybody else the id is a normal search text. All data is synthetic.
 */
class UserProfileIdSearchTest {
    private static final String ISSUER = "https://idp.invalid";
    private static final UUID PROFILE_ID = UUID.fromString("0e0000ab-0000-4000-8000-0000000000ff");
    private static final PageRequest FIRST = new PageRequest(0, 10);

    private final MovingClock clock = new MovingClock();
    private final UserProfilePersistencePort persistence = mock(UserProfilePersistencePort.class);
    private final UserProfileService service = service(Fixtures.dcisPolicy(true));

    private UserProfileService service(final RolePolicy policy) {
        return new UserProfileService(persistence, mock(ProfileHistoryPersistencePort.class),
                mock(IdentityProviderRolePort.class), new UserProfilePolicy(new ProfileExtensions(List.of())),
                new ProfileAccess(policy), List.of(), clock, UUID::randomUUID);
    }

    private static SecurityCaller caller(final String role) {
        return new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-" + role, Set.of(role));
    }

    private UserProfile hidden() {
        return UserProfile.newFor(PROFILE_ID, new UserProfile.Identity(ISSUER, "sub-own"), "syn-own", "Syn Own", null,
                Set.of(Fixtures.HANDLER), null, clock);
    }

    private static UserProfileFilter text(final String text) {
        return new UserProfileFilter(null, text, false, false);
    }

    @ParameterizedTest
    @ValueSource(strings = {Fixtures.ORGA, Fixtures.JUDGE, Fixtures.ADMIN})
    void theRolesOfTheSearchFindTheProfileInEveryState(final String role) {
        for (UserProfile profile : List.of(hidden(), hidden().toBuilder().locked(clock.instant()).build(),
                hidden().close(Period.ofYears(3), clock))) {
            when(persistence.findById(PROFILE_ID)).thenReturn(Optional.of(profile));

            for (String written : List.of(PROFILE_ID.toString(), "  " + PROFILE_ID.toString().toUpperCase(Locale.ROOT)
                    + " ")) {
                Page<UserProfile> found = service.list(text(written), FIRST, caller(role));
                assertThat(found.content()).containsExactly(profile);
                assertThat(found.totalElements()).isOne();
            }
        }
        verify(persistence, never()).find(any(), any());
    }

    @Test
    void theOtherFiltersDoNotCountAndTheListHasOnePage() {
        when(persistence.findById(PROFILE_ID)).thenReturn(Optional.of(hidden()));
        SecurityCaller orga = caller(Fixtures.ORGA);

        assertThat(service.list(new UserProfileFilter(Fixtures.JUDGE, PROFILE_ID.toString(), true, true), FIRST, orga)
                .content()).hasSize(1);
        assertThat(service.list(text(PROFILE_ID.toString()), new PageRequest(1, 10), orga).content()).isEmpty();
    }

    @Test
    void anUnknownIdGivesAnEmptyPage() {
        when(persistence.findById(PROFILE_ID)).thenReturn(Optional.empty());

        Page<UserProfile> found = service.list(text(PROFILE_ID.toString()), FIRST, caller(Fixtures.ORGA));

        assertThat(found.content()).isEmpty();
        assertThat(found.totalElements()).isZero();
    }

    @Test
    void forEverybodyElseTheIdIsANormalSearchText() {
        Page<UserProfile> page = new Page<>(List.of(), 0, 10, 0);
        when(persistence.find(any(), any())).thenReturn(page);
        UserProfileFilter wanted = text(PROFILE_ID.toString());
        SecurityCaller handler = caller(Fixtures.HANDLER);

        assertThat(service.list(wanted, FIRST, handler)).isSameAs(page);
        assertThat(service.list(wanted, FIRST, caller(Fixtures.COMMANDER))).isSameAs(page);
        assertThat(service.list(wanted, FIRST, SecurityCaller.anonymous())).isSameAs(page);

        verify(persistence).find(eq(wanted.publicFor(handler.profileId())), any());
        verify(persistence, never()).findById(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0e0000ab", "0e0000ab-0000-4000-8000-0000000000f", "0e0000ab00004000800000000000 00ff",
            "1-1-1-1-1", "Syn Own"})
    void aPartOfAnIdIsANormalSearchText(final String part) {
        when(persistence.find(any(), any())).thenReturn(new Page<>(List.of(), 0, 10, 0));

        service.list(text(part), FIRST, caller(Fixtures.ORGA));

        verify(persistence).find(any(), any());
        verify(persistence, never()).findById(any());
        assertThat(text(part).searchedId()).isEmpty();
    }

    @Test
    void aFilterWithoutTextSearchesNoId() {
        assertThat(text(null).searchedId()).isEmpty();
        assertThat(text(" ").searchedId()).isEmpty();
        assertThat(text(PROFILE_ID.toString()).searchedId()).contains(PROFILE_ID);
    }

    @Test
    void withoutTheRoleSettingNobodySearchesById() {
        UserProfileService plain = service(Fixtures.policy());
        assertThatThrownBy(() -> plain.list(text(PROFILE_ID.toString()), FIRST, caller(Fixtures.CHIEF)))
                .isInstanceOf(ProfileAccessDeniedException.class);
        assertThat(new ProfileAccess(Fixtures.policy()).searchesById(caller(Fixtures.ADMIN))).isFalse();
        verify(persistence, never()).findById(any());
    }

    @Test
    void theSearchGivesNoRightOnTheProfileAndIsClosedForAnonymousCallers() {
        ProfileAccess access = new ProfileAccess(Fixtures.dcisPolicy(true));
        SecurityCaller orga = caller(Fixtures.ORGA);

        assertThat(access.searchesById(orga)).isTrue();
        assertThat(access.sees(orga, hidden())).isFalse();
        assertThat(access.manages(orga, hidden())).isFalse();
        assertThat(access.seesContactData(orga, hidden())).isFalse();
        assertThat(access.searchesById(SecurityCaller.anonymous())).isFalse();
    }

    @Test
    void aRoleOutsideTheCatalogueIsRefused() {
        RolePolicy.Rules rules = RolePolicy.Rules.builder().idSearchRoles(Set.of("stranger")).build();
        assertThatIllegalArgumentException().isThrownBy(() -> new RolePolicy(Fixtures.dcisCatalogue(), Map.of(),
                List.of(), Fixtures.ADMIN, List.of(), rules)).withMessageContaining("stranger");
    }
}
