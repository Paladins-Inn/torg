/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.UserProfileFormInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.ui.ExtendedModelMap;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A new blacklist entry that names the preceding judge of an arbitration of the user shows the toast that the judge
 * stays (F48, ADR-060); every other edit redirects without a notification.
 */
class UserProfileBlacklistToastTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
    private static final UUID JUDGE = UUID.fromString("00000000-0000-4000-8000-0000000000e1");

    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final UserProfileCommand command = mock(UserProfileCommand.class);
    private UserProfile profile;
    private UserProfilePagesController controller;
    private final TestingAuthenticationToken authentication =
            new TestingAuthenticationToken("syn-owner", "n/a", "ROLE_HANDLER");

    @BeforeEach
    void setUp() {
        profile = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-owner", "syn-owner", "SYN Owner",
                null, Set.of(UserRole.HANDLER), CLOCK).toBuilder().version(1).build();
        when(query.get(eq(profile.getId()), any())).thenReturn(profile);
        controller = new UserProfilePagesController(query, command, new OperativeCallerFactory(),
                mock(FactionSelection.class), mock(DcisViewMapper.class), mock(UserProfileViewMapper.class),
                mock(FactionQuery.class), mock(FactionViewMapper.class));
    }

    private String edit(final List<UUID> blocked) {
        return controller.edit(profile.getId(), new UserProfileFormInput(1, "SYN Owner", null, blocked, null, null),
                authentication, new MockHttpServletRequest(), new MockHttpServletResponse(), new ExtendedModelMap());
    }

    @Test
    void aNewEntryForAPresidingJudgeShowsTheToastThatTheJudgeStays() {
        when(query.arbitrationsKeepingJudge(eq(profile.getId()), eq(Set.of(JUDGE)), any()))
                .thenReturn(List.of(UUID.randomUUID()));

        assertThat(edit(List.of(JUDGE))).isEqualTo("redirect:/user-profile/" + profile.getId()
                + "?notice=arbitration-judge-stays");
        verify(command).update(eq(profile.getId()), any(), any(), any());
    }

    @Test
    void aNewEntryWithoutAnAffectedArbitrationShowsNoToast() {
        when(query.arbitrationsKeepingJudge(any(), any(), any())).thenReturn(List.of());

        assertThat(edit(List.of(JUDGE))).isEqualTo("redirect:/user-profile/" + profile.getId());
    }

    @Test
    void anEditWithoutANewEntryAsksNoArbitrationAndShowsNoToast() {
        profile = profile.toBuilder().blacklist(Set.of(JUDGE)).build();
        when(query.get(eq(profile.getId()), any())).thenReturn(profile);

        assertThat(edit(List.of(JUDGE))).isEqualTo("redirect:/user-profile/" + profile.getId());
        assertThat(edit(List.of())).isEqualTo("redirect:/user-profile/" + profile.getId());
        verify(query, never()).arbitrationsKeepingJudge(any(), any(), any());
    }
}
