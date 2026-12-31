/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.mcp.dto.ProfileMcpWriteDto;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.security.api.ProfileChangesDto;
import de.paladinsinn.torg.core.security.api.UserProfileApiMapper;
import de.paladinsinn.torg.core.security.api.UserProfileDetailDto;
import de.paladinsinn.torg.core.security.api.UserProfileHistoryEntryDto;
import de.paladinsinn.torg.core.security.api.UserProfileHistoryPageDto;
import de.paladinsinn.torg.core.security.api.UserProfilePageDto;
import de.paladinsinn.torg.core.security.api.UserProfileWriteDto;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The profile tools call the use cases of torg-security with the caller of the request; CEN writes no public
 * visibility, no notification channel, and no extension fields.
 */
class ProfileMcpToolsTest {
    private static final UUID ID = UUID.fromString("5e0e0000-0003-4000-8000-0000000000b1");
    private static final UUID OWN = UUID.fromString("5e0e0000-0003-4000-8000-0000000000b2");
    private static final SecurityCaller ADMIN = new SecurityCaller(OWN, "https://idp.example", "sub", Set.of("admin"));

    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final UserProfileCommand command = mock(UserProfileCommand.class);
    private final AccountLifecycle lifecycle = mock(AccountLifecycle.class);
    private final ProfileHistoryChangeQuery changes = mock(ProfileHistoryChangeQuery.class);
    private final ProfileAccess access = mock(ProfileAccess.class);
    private final UserProfileApiMapper mapper = mock(UserProfileApiMapper.class);
    private final CenMcpSupport support = mock(CenMcpSupport.class);
    private final UserProfile profile = UserProfile.builder().id(ID).build();
    private final UserProfileDetailDto detail = mock(UserProfileDetailDto.class);

    private ProfileMcpTools tools;

    @BeforeEach
    void setUp() {
        when(support.securityCaller()).thenReturn(ADMIN);
        when(access.manages(ADMIN, profile)).thenReturn(true);
        when(access.seesContactData(ADMIN, profile)).thenReturn(false);
        when(access.isAdmin(ADMIN)).thenReturn(true);
        when(query.visibleAttributes(profile, ADMIN)).thenReturn(Map.of());
        when(mapper.toDetail(profile, true, false, true, false, Map.of())).thenReturn(detail);
        tools = new ProfileMcpTools(query, command, lifecycle, changes, access, mapper, support);
    }

    @Test
    void theListTakesTheFilterAndAChoiceWithoutParameters() {
        Page<UserProfile> page = new Page<>(List.of(profile), 1, 10, 11);
        UserProfilePageDto dto = mock(UserProfilePageDto.class);
        when(query.list(any(), eq(new PageRequest(1, 10)), eq(ADMIN))).thenReturn(page);
        when(mapper.toPage(page)).thenReturn(dto);

        assertThat(tools.profilesList("SYN", " ", true, null, 2, 10)).isSameAs(dto);

        ArgumentCaptor<UserProfileFilter> filter = ArgumentCaptor.forClass(UserProfileFilter.class);
        verify(query).list(filter.capture(), eq(new PageRequest(1, 10)), eq(ADMIN));
        assertThat(filter.getValue().role()).isNull();
        assertThat(filter.getValue().text()).isEqualTo("SYN");
        assertThat(filter.getValue().includeLocked()).isTrue();
        assertThat(filter.getValue().includeClosed()).isFalse();
        @SuppressWarnings("unchecked")
        ArgumentCaptor<UnaryOperator<String>> parameters = ArgumentCaptor.forClass(UnaryOperator.class);
        verify(query).listChoice(parameters.capture(), eq(ADMIN));
        assertThat(parameters.getValue().apply("sort")).isNull();
    }

    @Test
    void theOwnProfileAndAnotherProfileAreShownOrNotFound() {
        when(query.findOwn(ADMIN)).thenReturn(Optional.of(profile));
        when(query.get(ID, ADMIN)).thenReturn(profile);
        assertThat(tools.profileMe()).isSameAs(detail);
        assertThat(tools.profileGet(ID)).isSameAs(detail);

        when(query.findOwn(ADMIN)).thenReturn(Optional.empty());
        assertThatThrownBy(tools::profileMe).isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void theChangesOfTheProfileUseTheCaller() {
        UserProfileWriteDto body = new UserProfileWriteDto("SYN", false, "UTC", Map.of(), null);
        UserProfileChanges changed = mock(UserProfileChanges.class);
        when(mapper.toChanges(body)).thenReturn(changed);
        when(command.update(ID, changed, ADMIN)).thenReturn(profile);
        when(command.grantRole(ID, "editor", ADMIN)).thenReturn(profile);
        when(command.revokeRole(ID, "editor", ADMIN)).thenReturn(profile);
        when(command.reloadRoles(ID, ADMIN)).thenReturn(profile);
        when(command.lock(ID, ADMIN)).thenReturn(profile);
        when(command.unlock(ID, ADMIN)).thenReturn(profile);
        when(command.restore(ID, ADMIN)).thenReturn(profile);
        when(lifecycle.close(ID, ADMIN)).thenReturn(profile);
        when(lifecycle.setRetentionHold(ID, true, ADMIN)).thenReturn(profile);

        assertThat(tools.profileUpdate(ID, new ProfileMcpWriteDto("SYN", "UTC"))).isSameAs(detail);
        assertThat(tools.profileRoleGrant(ID, "editor")).isSameAs(detail);
        assertThat(tools.profileRoleRevoke(ID, "editor", ID.toString())).isSameAs(detail);
        assertThat(tools.profileRolesReload(ID)).isSameAs(detail);
        assertThat(tools.profileLock(ID, ID.toString())).isSameAs(detail);
        assertThat(tools.profileUnlock(ID)).isSameAs(detail);
        assertThat(tools.profileClose(ID, ID.toString())).isSameAs(detail);
        assertThat(tools.profileRestore(ID)).isSameAs(detail);
        assertThat(tools.profileRetentionHold(ID, true)).isSameAs(detail);
        verify(support).refuseOwnProfile(ID);
    }

    @Test
    void nobodyClosesTheOwnProfile() {
        doThrow(McpToolException.denied()).when(support).refuseOwnProfile(OWN);

        assertThatThrownBy(() -> tools.profileClose(OWN, OWN.toString())).isInstanceOf(McpToolException.class);
    }

    @Test
    void theHistoryIsListedWithOrWithoutVisibility() {
        Page<ProfileHistoryEvent> page = new Page<>(List.of(), 0, 20, 0);
        UserProfileHistoryPageDto dto = mock(UserProfileHistoryPageDto.class);
        when(query.history(ID, new PageRequest(0, 20), ADMIN)).thenReturn(page);
        when(query.history(ID, HistoryVisibility.SECRET, new PageRequest(0, 20), ADMIN)).thenReturn(page);
        when(mapper.toHistoryPage(page)).thenReturn(dto);

        assertThat(tools.profileHistory(ID, null, null, null)).isSameAs(dto);
        assertThat(tools.profileHistory(ID, " secret ", null, null)).isSameAs(dto);
        assertThatThrownBy(() -> tools.profileHistory(ID, "loud", null, null))
                .isInstanceOf(InvalidProfileException.class);
    }

    @Test
    void theChangesOfAnEntryAndANewEntryAreMapped() {
        UUID entry = UUID.randomUUID();
        ProfileChanges found = new ProfileChanges(entry, false, true, List.of());
        ProfileChangesDto dto = mock(ProfileChangesDto.class);
        ProfileHistoryEvent event = mock(ProfileHistoryEvent.class);
        UserProfileHistoryEntryDto added = mock(UserProfileHistoryEntryDto.class);
        when(changes.changes(ID, entry, ADMIN)).thenReturn(found);
        when(mapper.toChanges(found)).thenReturn(dto);
        when(command.addHistoryEntry(ID, null, "SYN", ADMIN)).thenReturn(event);
        when(command.addHistoryEntry(ID, HistoryVisibility.PRIVATE, "SYN", ADMIN)).thenReturn(event);
        when(mapper.toHistoryEntry(event)).thenReturn(added);

        assertThat(tools.profileHistoryChanges(ID, entry)).isSameAs(dto);
        assertThat(tools.profileHistoryAdd(ID, null, "SYN")).isSameAs(added);
        assertThat(tools.profileHistoryAdd(ID, "private", "SYN")).isSameAs(added);
    }

    @Test
    void theApplicationCreatesTheMapperOfTorgSecurity() {
        ProfileMcpTools wired = new ProfileMcpTools(query, command, lifecycle, changes, access, support);
        when(query.findOwn(ADMIN)).thenReturn(Optional.empty());

        assertThatThrownBy(wired::profileMe).isInstanceOf(ProfileNotFoundException.class);
    }
}
