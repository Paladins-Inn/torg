/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.dcis.api.dto.BriefingPageDto;
import de.paladinsinn.torg.dcis.api.dto.OperativePageDto;
import de.paladinsinn.torg.dcis.api.dto.ReportPageDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileBlacklistDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileCommanderFactionsDto;
import de.paladinsinn.torg.dcis.api.mapper.ApiContext;
import de.paladinsinn.torg.dcis.api.mapper.OperativeApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.UserProfileActivityApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.UserProfileExtensionApiMapper;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.support.Factions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The tools of the DCIS parts of a profile check that the caller sees the profile and call the ports of the REST API.
 */
class ProfileExtensionMcpToolsTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-0000000000c1");
    private static final String HOME = "delphi-council";
    private static final OperativeCaller HANDLER = new OperativeCaller("handler", Set.of("HANDLER"), ID);

    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final UserProfileCommand command = mock(UserProfileCommand.class);
    private final OperativeQuery operatives = mock(OperativeQuery.class);
    private final ActivityQuery activities = mock(ActivityQuery.class);
    private final OperativeApiMapper operativeMapper = mock(OperativeApiMapper.class);
    private final UserProfileActivityApiMapper activityMapper = mock(UserProfileActivityApiMapper.class);
    private final UserProfileExtensionApiMapper mapper = mock(UserProfileExtensionApiMapper.class);
    private final DcisMcpSupport support = mock(DcisMcpSupport.class);
    private final Factions factions = mock(Factions.class);
    private final UserProfile profile = UserProfile.builder().id(ID).build();

    private ProfileExtensionMcpTools tools;

    @BeforeEach
    void setUp() {
        when(support.caller()).thenReturn(HANDLER);
        when(support.getFactions()).thenReturn(factions);
        when(factions.resolve(any())).thenReturn(HOME);
        when(profiles.get(ID, HANDLER)).thenReturn(profile);
        tools = new ProfileExtensionMcpTools(profiles, command, operatives, activities, operativeMapper,
                activityMapper, mapper, support);
    }

    @Test
    void theOperativesBriefingsAndReportsOfAProfileAreListed() {
        ApiContext context = mock(ApiContext.class);
        Page<Operative> owned = new Page<>(List.of(), 0, 20, 0);
        Page<Activity> activity = new Page<>(List.of(), 0, 20, 0);
        OperativePageDto operativePage = mock(OperativePageDto.class);
        BriefingPageDto briefingPage = mock(BriefingPageDto.class);
        ReportPageDto reportPage = mock(ReportPageDto.class);
        when(support.api(HANDLER)).thenReturn(context);
        when(operatives.findByOwner(HOME, ID, new PageRequest(0, 20))).thenReturn(owned);
        when(operativeMapper.toPage(owned, context)).thenReturn(operativePage);
        when(activities.briefingsOfCommander(HOME, ID, true, new PageRequest(0, 20), HANDLER)).thenReturn(activity);
        when(activities.reportsOfCommander(HOME, ID, false, new PageRequest(0, 20), HANDLER)).thenReturn(activity);
        when(activityMapper.toBriefingPage(activity)).thenReturn(briefingPage);
        when(activityMapper.toReportPage(activity)).thenReturn(reportPage);

        assertThat(tools.profileOperatives(ID, null, null, null)).isSameAs(operativePage);
        assertThat(tools.profileBriefings(ID, null, true, null, null)).isSameAs(briefingPage);
        assertThat(tools.profileReports(ID, null, null, null, null)).isSameAs(reportPage);
    }

    @Test
    void theCommanderFactionsAreShownAndChanged() {
        UserProfileCommanderFactionsDto dto = mock(UserProfileCommanderFactionsDto.class);
        when(mapper.toCommanderFactions(profile)).thenReturn(dto);
        when(command.updateCommanderFactions(ID, Set.of(HOME), null, HANDLER)).thenReturn(profile);
        when(command.updateCommanderFactions(ID, Set.of(), null, HANDLER)).thenReturn(profile);

        assertThat(tools.profileCommanderFactions(ID)).isSameAs(dto);
        assertThat(tools.profileCommanderFactionsUpdate(ID, List.of(HOME))).isSameAs(dto);
        assertThat(tools.profileCommanderFactionsUpdate(ID, null)).isSameAs(dto);
    }

    @Test
    void theBlacklistIsShownAndChanged() {
        UUID other = UUID.randomUUID();
        List<BlacklistEntry> entries = List.of(new BlacklistEntry(other, "SYN"));
        UserProfileBlacklistDto dto = mock(UserProfileBlacklistDto.class);
        when(profiles.blacklisted(ID, HANDLER)).thenReturn(entries);
        when(mapper.toBlacklist(entries)).thenReturn(dto);

        assertThat(tools.profileBlacklist(ID)).isSameAs(dto);
        assertThat(tools.profileBlacklistUpdate(ID, List.of(other), "SYN entry")).isSameAs(dto);
        assertThat(tools.profileBlacklistUpdate(ID, null, null)).isSameAs(dto);
        verify(command).updateBlacklist(ID, Set.of(other), null, "SYN entry", HANDLER);
        verify(command).updateBlacklist(ID, Set.of(), null, null, HANDLER);
    }
}
