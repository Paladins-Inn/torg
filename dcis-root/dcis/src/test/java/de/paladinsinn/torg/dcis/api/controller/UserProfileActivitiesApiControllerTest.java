/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.BriefingPageDto;
import de.paladinsinn.torg.dcis.api.dto.OperativePageDto;
import de.paladinsinn.torg.dcis.api.dto.ReportPageDto;
import de.paladinsinn.torg.dcis.api.mapper.ApiContext;
import de.paladinsinn.torg.dcis.api.mapper.OperativeApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.UserProfileActivityApiMapper;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The operatives, briefings, and reports of a user profile as sub-resources: the faction comes from the request, the
 * page size is capped, and every decision is left to the use cases. All data is synthetic.
 */
class UserProfileActivitiesApiControllerTest {
    private static final UUID ID = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final OperativeCaller CALLER = OperativeCaller.anonymous();

    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final OperativeQuery operatives = mock(OperativeQuery.class);
    private final ActivityQuery activities = mock(ActivityQuery.class);
    private final OperativeApiMapper operativeMapper = mock(OperativeApiMapper.class);
    private final UserProfileActivityApiMapper mapper = mock(UserProfileActivityApiMapper.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private UserProfileActivitiesApiController controller;

    @BeforeEach
    void setUp() {
        CatalogReferencePort catalog = mock(CatalogReferencePort.class);
        when(catalog.isKnownFaction("other")).thenReturn(true);
        controller = new UserProfileActivitiesApiController(profiles, operatives, activities, operativeMapper,
                mapper, callers, new Factions(catalog, "delphi-council"), TestLocalizer.create());
        when(callers.from(any())).thenReturn(CALLER);
    }

    @Test
    void theOperativesComeFromTheRequestedFaction() {
        Page<Operative> found = new Page<>(List.of(), 1, 50, 0);
        OperativePageDto dto = new OperativePageDto(List.of(), 1, 50, 0, 1);
        when(operatives.findByOwner("other", ID, new PageRequest(1, 50))).thenReturn(found);
        when(operativeMapper.toPage(any(), any(ApiContext.class))).thenReturn(dto);

        assertThat(controller.operatives(ID, "other", 1, 50, null, new MockHttpServletRequest())).isSameAs(dto);
    }

    @Test
    void thePageSizeIsCappedAndTheDefaultFactionApplies() {
        Page<Operative> found = new Page<>(List.of(), 0, 100, 0);
        when(operatives.findByOwner("delphi-council", ID, new PageRequest(0, 100))).thenReturn(found);
        OperativePageDto dto = new OperativePageDto(List.of(), 0, 100, 0, 1);
        when(operativeMapper.toPage(any(), any(ApiContext.class))).thenReturn(dto);

        assertThat(controller.operatives(ID, null, 0, 1000, null, new MockHttpServletRequest())).isSameAs(dto);
    }

    @Test
    void theBriefingsAndReportsAreListedByTheUseCase() {
        Page<Activity> found = new Page<>(List.of(), 0, 20, 0);
        BriefingPageDto briefings = new BriefingPageDto(List.of(), 0, 20, 0, 1);
        ReportPageDto reports = new ReportPageDto(List.of(), 0, 20, 0, 1);
        when(activities.briefingsOfCommander("delphi-council", ID, true, new PageRequest(0, 20), CALLER))
                .thenReturn(found);
        when(activities.reportsOfCommander("delphi-council", ID, false, new PageRequest(0, 20), CALLER))
                .thenReturn(found);
        when(mapper.toBriefingPage(found)).thenReturn(briefings);
        when(mapper.toReportPage(found)).thenReturn(reports);

        assertThat(controller.briefings(ID, null, true, 0, 20, null)).isSameAs(briefings);
        assertThat(controller.reports(ID, null, false, 0, 20, null)).isSameAs(reports);
    }

    @Test
    void aProfileTheCallerCannotSeeListsNothing() {
        when(profiles.get(ID, CALLER)).thenThrow(new UserProfileNotFoundException(ID));

        assertThatThrownBy(() -> controller.operatives(ID, null, 0, 20, null, new MockHttpServletRequest()))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> controller.briefings(ID, null, false, 0, 20, null))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> controller.reports(ID, null, false, 0, 20, null))
                .isInstanceOf(UserProfileNotFoundException.class);
        verifyNoInteractions(operatives, activities);
    }
}
