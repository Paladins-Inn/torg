/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.UserProfileDetailDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileOwnRolesWriteDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileResignationDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.UserProfileApiMapperImpl;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The success path of a reload of roles, which the contract test cannot reach: its configuration has no Keycloak admin
 * client, so every reload answers 503 there. All data is synthetic.
 */
class UserProfileApiControllerTest {
    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final UserProfileCommand command = mock(UserProfileCommand.class);
    private final UserProfileApiController controller = new UserProfileApiController(query, command,
            new UserProfileApiMapperImpl(), new OperativeCallerFactory());

    @Test
    void aReloadAnswersTheProfileWithTheRolesOfTheIdentityProvider() {
        UUID id = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.parse("2026-12-21T10:00:00Z");
        UserProfile reloaded = UserProfile.builder().id(id).version(2).issuer("https://sso.test.invalid/realms/syn")
                .subject("sub-syn").userName("syn-user").name("SYN User")
                .roles(Set.of(UserRole.HANDLER, UserRole.COMMANDER)).created(now).modified(now).build();
        when(command.reloadRoles(eq(id), any(OperativeCaller.class))).thenReturn(reloaded);

        UserProfileDetailDto detail = controller.reloadRoles(id, null);

        assertThat(detail.id()).isEqualTo(id);
        assertThat(detail.roles()).containsExactly("HANDLER", "COMMANDER");
        // The anonymous caller of this test manages no profile, so the blacklist is neither read nor shown.
        assertThat(detail.blacklist()).isNull();
        verifyNoInteractions(query);
    }

    private UserProfile commander(final UUID id, final int version, final Set<String> factions) {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-21T10:00:00Z");
        return UserProfile.builder().id(id).version(version).issuer("https://sso.test.invalid/realms/syn")
                .subject("sub-syn").userName("syn-user").name("SYN User")
                .roles(Set.of(UserRole.HANDLER, UserRole.COMMANDER)).commanderFactions(factions).created(now)
                .modified(now).build();
    }

    @Test
    void anUpdateWithCommanderFactionsChangesThemWithTheStoredVersion() {
        UUID id = UUID.randomUUID();
        when(command.update(eq(id), any(), any(), any(OperativeCaller.class)))
                .thenReturn(commander(id, 4, Set.of()));
        when(command.updateCommanderFactions(eq(id), eq(Set.of("syn-alpha")), eq(4), any(OperativeCaller.class)))
                .thenReturn(commander(id, 5, Set.of("syn-alpha")));

        UserProfileDetailDto detail = controller.update(id,
                new UserProfileWriteDto("SYN User", true, null, List.of("syn-alpha"), null), null);

        assertThat(detail.commanderFactions()).containsExactly("syn-alpha");
    }

    @Test
    void theSelfServiceAndTheResignationAnswerTheChangedProfile() {
        UUID id = UUID.randomUUID();
        when(command.changeOwnRoles(eq(id), eq(EnumSet.of(UserRole.HANDLER, UserRole.COMMANDER)), isNull(),
                any(OperativeCaller.class))).thenReturn(commander(id, 4, Set.of()));
        when(command.resign(eq(id), eq(UserRole.JUDGE), isNull(), any(OperativeCaller.class)))
                .thenReturn(commander(id, 5, Set.of()));

        assertThat(controller.changeOwnRoles(id, new UserProfileOwnRolesWriteDto(List.of("HANDLER", "commander")),
                null).id()).isEqualTo(id);
        assertThat(controller.resign(id, new UserProfileResignationDto("judge"), null).id()).isEqualTo(id);
        verify(command).resign(eq(id), eq(UserRole.JUDGE), isNull(), any(OperativeCaller.class));
    }

    @Test
    void aResignationOfAnUnknownRoleIsMalformed() {
        UUID id = UUID.randomUUID();
        UserProfileResignationDto unknown = new UserProfileResignationDto("nonsense");

        assertThatThrownBy(() -> controller.resign(id, unknown, null)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(command);
    }

    @Test
    void anUpdateWithoutCommanderFactionsLeavesThemAlone() {
        UUID id = UUID.randomUUID();
        when(command.update(eq(id), any(), any(), any(OperativeCaller.class)))
                .thenReturn(commander(id, 4, Set.of("syn-beta")));

        UserProfileDetailDto detail = controller.update(id,
                new UserProfileWriteDto("SYN User", true, null, null, null), null);

        assertThat(detail.commanderFactions()).containsExactly("syn-beta");
        verify(command, never()).updateCommanderFactions(any(), any(), any(), any());
    }
}
