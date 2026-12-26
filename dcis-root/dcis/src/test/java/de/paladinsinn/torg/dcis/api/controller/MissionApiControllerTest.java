/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.mapper.MissionApiMapperImpl;
import de.paladinsinn.torg.dcis.api.security.SharedProfileAuthorities;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidMissionException;
import de.paladinsinn.torg.dcis.application.port.in.MissionCommand;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The HTTP mapping of the mission resource with mocked use cases in a standalone {@link MockMvc}: the faction of the
 * request, the paging, the mapping of the body, the location of a new mission, and the problem responses. The rules
 * themselves are tested with the use cases ({@code MissionService}) and end to end in {@code MissionsApiContractIT}.
 */
class MissionApiControllerTest {
    private static final String BASE = "/api/mission";
    private static final String MEDIA_TYPE = OperativeApiController.MEDIA_TYPE;
    private static final String HOME = "delphi-council";
    private static final String OTHER = "other-faction";
    private static final OffsetDateTime START = OffsetDateTime.parse("2027-01-15T19:00:00+01:00");
    private static final UUID ID = UUID.fromString("30000000-0000-4000-8000-0000000000a1");

    private final MissionQuery query = mock(MissionQuery.class);
    private final MissionCommand command = mock(MissionCommand.class);
    private final CatalogReferencePort catalog = mock(CatalogReferencePort.class);
    private final TestingAuthenticationToken orga = new TestingAuthenticationToken("orga-member", null, "ROLE_ORGA");

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        when(catalog.isKnownFaction(HOME)).thenReturn(true);
        when(catalog.isKnownFaction(OTHER)).thenReturn(true);
        MissionApiController controller = new MissionApiController(query, command, new MissionApiMapperImpl(),
                new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf), new Factions(catalog, HOME));
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ApiExceptionHandler(TestLocalizer.create()))
                .build();
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Mission mission() {
        return Mission.builder().id(ID).version(4).name("SYN Mission").description("Synthetic mission.")
                .successCriteria("One").goodSuccessCriteria("Two").outstandingSuccessCriteria("Three")
                .start(START).period(Period.ofMonths(2)).published(true).faction(OTHER).faction(HOME)
                .created(START).modified(START).imageUrl("/images/" + ID).build();
    }

    @Test
    void theListUsesTheDefaultFactionAndLimitsThePage() throws Exception {
        when(query.search(eq(HOME), any(), any(), any()))
                .thenReturn(new Page<>(List.of(mission()), 0, 100, 1));

        mvc.perform(get(BASE).queryParam("size", "500").queryParam("q", " ").accept(MEDIA_TYPE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(ID.toString()))
                .andExpect(jsonPath("$.content[0].factions[0]").value(HOME))
                .andExpect(jsonPath("$.content[0].factions[1]").value(OTHER))
                .andExpect(jsonPath("$.content[0].start").value("2027-01-15T18:00:00Z"))
                .andExpect(jsonPath("$.content[0].end").value("2027-03-15T18:00:00Z"))
                .andExpect(jsonPath("$.content[0].period").value("P2M"))
                .andExpect(jsonPath("$.content[0].imageUrl").value("/images/" + ID))
                .andExpect(jsonPath("$.content[0].deleted").value(false))
                .andExpect(jsonPath("$.content[0].deletedAt").doesNotExist())
                .andExpect(jsonPath("$.totalPages").value(1));

        ArgumentCaptor<MissionFilter> filter = ArgumentCaptor.forClass(MissionFilter.class);
        ArgumentCaptor<PageRequest> page = ArgumentCaptor.forClass(PageRequest.class);
        verify(query).search(eq(HOME), filter.capture(), page.capture(), any());
        assertThat(filter.getValue()).isEqualTo(new MissionFilter(null, false));
        assertThat(page.getValue().size()).isEqualTo(OperativeApiController.MAX_PAGE_SIZE);
    }

    @Test
    void theListTakesTheFactionTheTextAndDeletedMissions() throws Exception {
        when(query.search(eq(OTHER), any(), any(), any())).thenReturn(new Page<>(List.of(), 1, 10, 0));

        mvc.perform(get(BASE).queryParam("faction", OTHER).queryParam("q", "SYN").queryParam("includeDeleted", "true")
                        .queryParam("page", "1").queryParam("size", "10").principal(orga))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());

        ArgumentCaptor<OperativeCaller> caller = ArgumentCaptor.forClass(OperativeCaller.class);
        verify(query).search(eq(OTHER), eq(new MissionFilter("SYN", true)), eq(new PageRequest(1, 10)),
                caller.capture());
        assertThat(caller.getValue().roles()).containsExactly("ORGA");
    }

    @Test
    void anUnknownFactionAndAnIllegalPageAreRejected() throws Exception {
        mvc.perform(get(BASE).queryParam("faction", "unknown-faction"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(get(BASE).queryParam("page", "-1")).andExpect(status().isBadRequest());
        doThrow(new OperativeAccessDeniedException("anonymous", null)).when(query)
                .search(eq(HOME), eq(new MissionFilter(null, true)), any(), any());
        mvc.perform(get(BASE).queryParam("includeDeleted", "true")).andExpect(status().isForbidden());
    }

    @Test
    void theDetailShowsTheVersionTheTimestampsInUtcAndADeletion() throws Exception {
        Mission deleted = mission().toBuilder().deleted(OffsetDateTime.parse("2027-02-01T10:00:00+02:00")).build();
        when(query.findByIdForRequest(eq(ID), eq(OTHER), eq(true), any())).thenReturn(Optional.of(deleted));

        mvc.perform(get(BASE + "/" + ID).queryParam("faction", OTHER).queryParam("includeDeleted", "true")
                        .principal(orga))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(4))
                .andExpect(jsonPath("$.created").value("2027-01-15T18:00:00Z"))
                .andExpect(jsonPath("$.deleted").value(true))
                .andExpect(jsonPath("$.deletedAt").value("2027-02-01T08:00:00Z"))
                .andExpect(jsonPath("$.driveThruUrl").doesNotExist());
    }

    @Test
    void aMissingOrHiddenMissionIsNotFound() throws Exception {
        when(query.findByIdForRequest(eq(ID), isNull(), anyBoolean(), any())).thenReturn(Optional.empty());

        mvc.perform(get(BASE + "/" + ID).header(HttpHeaders.ACCEPT_LANGUAGE, "de"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").exists());
        mvc.perform(put(BASE + "/" + ID).principal(orga).contentType(MEDIA_TYPE).content("{\"name\":\"X\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(get(BASE + "/not-a-uuid")).andExpect(status().isBadRequest());
        verify(command, never()).update(any(), any(), any(), any(), any());
    }

    @Test
    void creationAssignsTheFactionOfTheRequestAndAnswersWithTheLocation() throws Exception {
        Mission draft = Mission.builder().start(START).faction(OTHER).build();
        when(query.newMission(OTHER)).thenReturn(draft);
        when(command.create(any(), any(), any())).thenReturn(mission());

        mvc.perform(post(BASE).queryParam("faction", OTHER).principal(orga).contentType(MEDIA_TYPE)
                        .content("{\"version\":9,\"name\":\"SYN Mission\",\"description\":\"Made up.\","
                                + "\"historyEntry\":\"Created by a test\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "http://localhost/api/mission/" + ID))
                .andExpect(jsonPath("$.id").value(ID.toString()));

        ArgumentCaptor<Mission> created = ArgumentCaptor.forClass(Mission.class);
        verify(command).create(created.capture(), eq("Created by a test"), any());
        assertThat(created.getValue().getVersion()).as("the client never chooses the version").isNull();
        assertThat(created.getValue().getFactions()).containsExactly(OTHER);
        assertThat(created.getValue().getPeriod()).isEqualTo(Mission.DEFAULT_PERIOD);
        assertThat(created.getValue().isPublished()).isFalse();
        assertThat(created.getValue().getStart()).isEqualTo(START);
    }

    @Test
    void anUpdateAppliesTheBodyWithTheVersionInUtc() throws Exception {
        when(query.findByIdForRequest(eq(ID), eq(HOME), eq(false), any())).thenReturn(Optional.of(mission()));
        when(command.update(eq(HOME), eq(ID), any(), any(), any())).thenReturn(mission());

        mvc.perform(put("/dcis" + BASE + "/" + ID).contextPath("/dcis").queryParam("faction", HOME).principal(orga)
                        .contentType(MEDIA_TYPE)
                        .content("{\"version\":4,\"name\":\"Renamed\",\"description\":\"New.\","
                                + "\"factions\":[\"" + OTHER + "\"],\"start\":\"2027-02-01T20:00:00+01:00\","
                                + "\"period\":\"P1M\",\"published\":false,\"driveThruUrl\":\"https://example.invalid/m\","
                                + "\"successCriteria\":\"A\",\"goodSuccessCriteria\":\"B\","
                                + "\"outstandingSuccessCriteria\":\"C\",\"imageUrl\":\"/dcis/images/" + ID + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").value("/dcis/images/" + ID));

        ArgumentCaptor<Mission> changes = ArgumentCaptor.forClass(Mission.class);
        verify(command).update(eq(HOME), eq(ID), changes.capture(), isNull(), any());
        Mission sent = changes.getValue();
        assertThat(sent.getVersion()).isEqualTo(4);
        assertThat(sent.getName()).isEqualTo("Renamed");
        assertThat(sent.getFactions()).containsExactly(OTHER);
        assertThat(sent.getStart()).isEqualTo(OffsetDateTime.parse("2027-02-01T19:00:00Z"));
        assertThat(sent.getStart().getOffset()).isEqualTo(ZoneOffset.UTC);
        assertThat(sent.getPeriod()).isEqualTo(Period.ofMonths(1));
        assertThat(sent.isPublished()).isFalse();
        assertThat(sent.getDriveThruUrl()).isEqualTo("https://example.invalid/m");
        assertThat(sent.getImageUrl()).as("the context path is removed").isEqualTo("/images/" + ID);
    }

    @Test
    void anUpdateWithoutOptionalFieldsKeepsThemAndAnInvalidPeriodIsUnprocessable() throws Exception {
        when(query.findByIdForRequest(eq(ID), isNull(), eq(false), any())).thenReturn(Optional.of(mission()));
        when(command.update(isNull(), eq(ID), any(), any(), any())).thenReturn(mission());

        mvc.perform(put(BASE + "/" + ID).principal(orga).contentType(MEDIA_TYPE).content("{\"name\":\"Kept\"}"))
                .andExpect(status().isOk());
        ArgumentCaptor<Mission> changes = ArgumentCaptor.forClass(Mission.class);
        verify(command).update(isNull(), eq(ID), changes.capture(), isNull(), any());
        assertThat(changes.getValue().getVersion()).as("no version skips the check").isNull();
        assertThat(changes.getValue().getFactions()).containsExactlyInAnyOrder(HOME, OTHER);
        assertThat(changes.getValue().getPeriod()).isEqualTo(Period.ofMonths(2));
        assertThat(changes.getValue().isPublished()).isTrue();
        assertThat(changes.getValue().getStart()).isEqualTo(START);

        mvc.perform(put(BASE + "/" + ID).principal(orga).contentType(MEDIA_TYPE)
                        .content("{\"name\":\"Kept\",\"period\":\"three months\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.violations[0].field").value("period"))
                .andExpect(jsonPath("$.violations[0].code").value(Violation.PERIOD));
    }

    @Test
    void theProblemsOfTheUseCasesAreMapped() throws Exception {
        when(query.findByIdForRequest(eq(ID), isNull(), eq(false), any())).thenReturn(Optional.of(mission()));
        when(command.update(any(), eq(ID), any(), any(), any()))
                .thenThrow(new ConcurrentChangeException(HistoryOwnerType.MISSION, ID, 3, 4))
                .thenThrow(new InvalidMissionException(List.of(Violation.of("name", Violation.REQUIRED))))
                .thenThrow(new OperativeAccessDeniedException("judge", ID));

        mvc.perform(put(BASE + "/" + ID).principal(orga).contentType(MEDIA_TYPE).content("{\"version\":3}"))
                .andExpect(status().isConflict());
        mvc.perform(put(BASE + "/" + ID).principal(orga).contentType(MEDIA_TYPE).content("{}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.violations[0].code").value(Violation.REQUIRED));
        mvc.perform(put(BASE + "/" + ID).principal(orga).contentType(MEDIA_TYPE).content("{\"name\":\"X\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put(BASE + "/" + ID).principal(orga).contentType(MEDIA_TYPE).content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteAndRestoreDelegateToTheUseCases() throws Exception {
        when(command.restore(eq(OTHER), eq(ID), any())).thenReturn(mission());

        mvc.perform(delete(BASE + "/" + ID).queryParam("faction", OTHER).principal(orga))
                .andExpect(status().isNoContent());
        mvc.perform(post(BASE + "/" + ID + "/restore").queryParam("faction", OTHER).principal(orga))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(false));

        ArgumentCaptor<OperativeCaller> caller = ArgumentCaptor.forClass(OperativeCaller.class);
        verify(command).delete(eq(OTHER), eq(ID), caller.capture());
        assertThat(caller.getValue().roles()).isEqualTo(Set.of("ORGA"));

        doThrow(new OperativeAccessDeniedException("judge", ID)).when(command).delete(isNull(), eq(ID), any());
        mvc.perform(delete(BASE + "/" + ID).principal(orga)).andExpect(status().isForbidden());
        when(command.restore(isNull(), eq(ID), any())).thenThrow(new MissionNotFoundException(null, ID));
        mvc.perform(post(BASE + "/" + ID + "/restore").principal(orga)).andExpect(status().isNotFound());
    }
}
