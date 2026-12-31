/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.security.api.UserProfileApiMapper;
import de.paladinsinn.torg.core.security.api.UserProfileDetailDto;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.ProfileListChoice;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The MCP tools of the user profiles with mocked ports of torg-security: they call the use cases with the caller of
 * the request, keep the stored values that a change leaves out, and refuse to close the own profile.
 */
class CodexProfileToolsTest {
    private static final UUID OWN = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
    private final SecurityCaller caller = new SecurityCaller(OWN, "issuer", "subject", java.util.Set.of("admin"));
    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final UserProfileCommand command = mock(UserProfileCommand.class);
    private final AccountLifecycle lifecycle = mock(AccountLifecycle.class);
    private final ProfileHistoryChangeQuery changes = mock(ProfileHistoryChangeQuery.class);
    private final ProfileAccess access = mock(ProfileAccess.class);
    private final SecurityCallerFactory callers = mock(SecurityCallerFactory.class);
    private final UserProfileApiMapper mapper = mock(UserProfileApiMapper.class);
    private final UserProfileDetailDto detail = mock(UserProfileDetailDto.class);
    private final UserProfile profile = mock(UserProfile.class);
    private final CodexProfileTools tools = new CodexProfileTools(query, command, lifecycle, changes, access, callers,
            mapper);

    @BeforeEach
    void caller() {
        when(callers.from(any())).thenReturn(caller);
        when(profile.getId()).thenReturn(OWN);
        when(profile.getName()).thenReturn("Stored");
        when(profile.isPubliclyVisible()).thenReturn(true);
        when(mapper.toDetail(eq(profile), anyBoolean(), anyBoolean(), anyBoolean(), anyBoolean(), anyMap()))
                .thenReturn(detail);
        when(query.visibleAttributes(profile, caller)).thenReturn(Map.of());
    }

    @Test
    void theOwnProfileIsShownOrMissing() {
        when(query.findOwn(caller)).thenReturn(Optional.of(profile)).thenReturn(Optional.empty());

        assertThat(tools.profileMe()).isSameAs(detail);
        assertThatThrownBy(tools::profileMe).isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void anOwnChangeKeepsTheStoredValuesItLeavesOut() {
        when(query.findOwn(caller)).thenReturn(Optional.of(profile));
        UserProfileChanges stored = new UserProfileChanges("Stored", true, null, null, null);
        UserProfileChanges given = new UserProfileChanges("New", false, "Europe/Berlin", null, "email");
        when(mapper.toChanges(any(de.paladinsinn.torg.core.security.api.UserProfileWriteDto.class))).thenReturn(stored,
                given);
        when(command.update(eq(OWN), any(), eq(caller))).thenReturn(profile);

        assertThat(tools.profileUpdateOwn(null, null, null, null)).isSameAs(detail);
        assertThat(tools.profileUpdateOwn("New", false, "Europe/Berlin", "email")).isSameAs(detail);

        ArgumentCaptor<de.paladinsinn.torg.core.security.api.UserProfileWriteDto> bodies =
                ArgumentCaptor.forClass(de.paladinsinn.torg.core.security.api.UserProfileWriteDto.class);
        verify(mapper, org.mockito.Mockito.times(2)).toChanges(bodies.capture());
        assertThat(bodies.getAllValues().get(0).name()).isEqualTo("Stored");
        assertThat(bodies.getAllValues().get(0).publiclyVisible()).isTrue();
        assertThat(bodies.getAllValues().get(1).name()).isEqualTo("New");
        assertThat(bodies.getAllValues().get(1).publiclyVisible()).isFalse();
    }

    @Test
    void historyAndItsChanges() {
        Page<de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent> empty = new Page<>(List.of(), 0, 20, 0);
        when(query.history(OTHER, new PageRequest(0, 20), caller)).thenReturn(empty);
        when(query.history(OTHER, new PageRequest(2, 100), caller)).thenReturn(empty);
        ProfileChanges entry = new ProfileChanges(OWN, false, true, List.of());
        when(changes.changes(OTHER, OWN, caller)).thenReturn(entry);

        tools.profileHistory(OTHER, null, null);
        tools.profileHistory(OTHER, 2, 500);
        tools.profileHistoryChanges(OTHER, OWN);

        verify(mapper, org.mockito.Mockito.times(2)).toHistoryPage(empty);
        verify(mapper).toChanges(entry);
    }

    @Test
    void theProfileListUsesTheFilterOfTheRestApi() {
        when(query.listChoice(any(), eq(caller))).thenReturn(ProfileListChoice.NONE);
        Page<UserProfile> page = new Page<>(List.of(), 0, 20, 0);
        when(query.list(any(), any(), eq(caller))).thenReturn(page);

        tools.profileList("syn", " ", true, null, null, null);
        tools.profileList(null, "chief-editor", null, true, 1, 10);
        tools.profileList(null, null, null, null, null, null);

        ArgumentCaptor<UserProfileFilter> filters = ArgumentCaptor.forClass(UserProfileFilter.class);
        verify(query, org.mockito.Mockito.times(3)).list(filters.capture(), any(), eq(caller));
        assertThat(filters.getAllValues().get(0).role()).isNull();
        assertThat(filters.getAllValues().get(0).includeLocked()).isTrue();
        assertThat(filters.getAllValues().get(1).role()).isEqualTo("chief-editor");
        assertThat(filters.getAllValues().get(1).includeClosed()).isTrue();
    }

    @Test
    void theAdminActionsCallTheirUseCases() {
        when(query.get(OTHER, caller)).thenReturn(profile);
        when(command.grantRole(OTHER, "editors/x", caller)).thenReturn(profile);
        when(command.revokeRole(OTHER, "editors/x", caller)).thenReturn(profile);
        when(command.reloadRoles(OTHER, caller)).thenReturn(profile);
        when(command.lock(OTHER, caller)).thenReturn(profile);
        when(command.unlock(OTHER, caller)).thenReturn(profile);
        when(lifecycle.close(OTHER, caller)).thenReturn(profile);
        when(command.restore(OTHER, caller)).thenReturn(profile);
        when(lifecycle.setRetentionHold(OTHER, true, caller)).thenReturn(profile);

        assertThat(List.of(tools.profileGet(OTHER), tools.profileGrantRole(OTHER, "editors/x"),
                tools.profileRevokeRole(OTHER, "editors/x", OTHER.toString()), tools.profileReloadRoles(OTHER),
                tools.profileLock(OTHER, OTHER.toString()), tools.profileUnlock(OTHER),
                tools.profileClose(OTHER, OTHER.toString()), tools.profileRestore(OTHER),
                tools.profileRetentionHold(OTHER, true))).containsOnly(detail);
    }

    @Test
    void theOwnProfileIsNeverClosedHere() {
        assertThatThrownBy(() -> tools.profileClose(OWN, OWN.toString())).isInstanceOfSatisfying(
                McpToolException.class, failure -> assertThat(failure.getCode()).isEqualTo(McpErrorCode.DENIED));
        verifyNoInteractions(lifecycle);
    }
}
