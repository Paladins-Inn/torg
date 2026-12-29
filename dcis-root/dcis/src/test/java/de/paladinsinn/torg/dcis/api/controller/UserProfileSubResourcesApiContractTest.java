/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import de.paladinsinn.torg.dcis.api.dto.OperativePageDto;
import de.paladinsinn.torg.dcis.api.mapper.OperativeApiMapper;
import de.paladinsinn.torg.dcis.api.mapper.UserProfileActivityApiMapperImpl;
import de.paladinsinn.torg.dcis.api.mapper.UserProfileExtensionApiMapperImpl;
import de.paladinsinn.torg.dcis.api.security.SharedProfileAuthorities;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityQuery;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidUserProfileException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The DCIS sub-resources of the user profiles against the authoritative contract {@code user-profiles-api.openapi.yaml}
 * 3.0.0 (ADR-006, ADR-008, ADR-056, ADR-064): the operatives, the briefings, the reports, the blacklist, and the
 * commander factions, with mocked use cases. The media types, the schemas, and the problem details follow the
 * contract; the shared contract of torg-security serves the profile itself. All data is synthetic.
 */
class UserProfileSubResourcesApiContractTest {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "user-profiles-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = OperativeApiController.MEDIA_TYPE;
    private static final UUID ID = UUID.fromString("90000000-0000-4000-8000-0000000000d1");
    private static final UUID BOB = UUID.fromString("90000000-0000-4000-8000-0000000000d2");
    private static final UUID HIDDEN = UUID.fromString("90000000-0000-4000-8000-0000000000d3");
    private static final String BASE = "/api/user-profile/" + ID;
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2027-01-15T18:00:00Z");

    private static OpenApiContract contract;

    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final UserProfileCommand command = mock(UserProfileCommand.class);
    private final OperativeQuery operatives = mock(OperativeQuery.class);
    private final ActivityQuery activities = mock(ActivityQuery.class);
    private final OperativeApiMapper operativeMapper = mock(OperativeApiMapper.class);
    private final TestingAuthenticationToken caller = new TestingAuthenticationToken("someone", null, "ROLE_ADMIN");
    private MockMvc mvc;

    @BeforeAll
    static void loadContract() {
        contract = OpenApiContract.load(SPECIFICATION);
    }

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        OperativeCallerFactory callers = new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf);
        CatalogReferencePort catalog = mock(CatalogReferencePort.class);
        mvc = MockMvcBuilders.standaloneSetup(
                        new UserProfileExtensionsApiController(query, command, new UserProfileExtensionApiMapperImpl(),
                                callers),
                        new UserProfileActivitiesApiController(query, operatives, activities, operativeMapper,
                                new UserProfileActivityApiMapperImpl(), callers, new Factions(catalog, "delphi-council"),
                                TestLocalizer.create()))
                .setControllerAdvice(new ApiExceptionHandler(TestLocalizer.create())).build();
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static UserProfile profile() {
        return UserProfile.builder().id(ID).version(7).issuer("iss").subject("sub").userName("alice").name("Alice")
                .roles(Set.of(UserRole.COMMANDER)).blacklist(Set.of(BOB, HIDDEN))
                .commanderFactions(Set.of("zeta", "alpha")).build();
    }

    private MvcResult validated(final RequestBuilder request, final int status) throws Exception {
        MvcResult result = mvc.perform(request).andReturn();
        MockHttpServletResponse response = result.getResponse();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(status);
        ContractResponse.Builder builder = ContractResponse.status(response.getStatus());
        if (response.getContentType() != null) {
            builder.contentType(response.getContentType());
        }
        if (!response.getContentAsString().isEmpty()) {
            builder.body(response.getContentAsString());
        }
        for (String header : response.getHeaderNames()) {
            builder.header(header, response.getHeaders(header).toArray(String[]::new));
        }
        assertThat(contract.validateResponse(result.getRequest().getRequestURI(), result.getRequest().getMethod(),
                builder.build())).as(response.getContentAsString()).isEmpty();
        return result;
    }

    @Test
    void theSpecificationIsValidAndHasOnlyTheSubResourcesOfTheDcis() {
        assertThat(contract.problems()).isEmpty();
    }

    @Test
    void theBlacklistFollowsTheContract() throws Exception {
        List<BlacklistEntry> entries = List.of(new BlacklistEntry(BOB, "Bob"), new BlacklistEntry(HIDDEN, null));
        when(query.get(any(), any())).thenReturn(profile());
        when(query.blacklisted(any(), any())).thenReturn(entries);
        when(command.updateBlacklist(any(), any(), any(), any(), any())).thenReturn(profile());

        String read = validated(get(BASE + "/blacklist").accept(MEDIA_TYPE).principal(caller), 200)
                .getResponse().getContentAsString();
        validated(put(BASE + "/blacklist").contentType(MEDIA_TYPE).accept(MEDIA_TYPE).principal(caller)
                .content("{\"blacklist\":[\"" + BOB + "\"],\"historyEntry\":\"Synthetic\"}"), 200);
        validated(put(BASE + "/blacklist").contentType(MEDIA_TYPE).accept(MEDIA_TYPE).principal(caller)
                .content("{}"), 200);

        assertThat(read).doesNotContain("version").contains("\"name\":\"Bob\"", HIDDEN.toString());
        verify(command).updateBlacklist(eq(ID), eq(Set.of(BOB)), isNull(), eq("Synthetic"), any());
        verify(command).updateBlacklist(eq(ID), eq(Set.of()), isNull(), isNull(), any());
    }

    @Test
    void theCommanderFactionsFollowTheContract() throws Exception {
        when(query.get(any(), any())).thenReturn(profile());
        when(command.updateCommanderFactions(any(), any(), any(), any())).thenReturn(profile());

        String read = validated(get(BASE + "/commander-factions").accept(MEDIA_TYPE).principal(caller), 200)
                .getResponse().getContentAsString();
        validated(put(BASE + "/commander-factions").contentType(MEDIA_TYPE).accept(MEDIA_TYPE).principal(caller)
                .content("{\"factions\":[\"alpha\"]}"), 200);

        assertThat(read).doesNotContain("version").contains("\"factions\":[\"alpha\",\"zeta\"]");
        verify(command).updateCommanderFactions(eq(ID), eq(Set.of("alpha")), isNull(), any());
    }

    @Test
    void theActivitiesFollowTheContract() throws Exception {
        Activity briefing = new Activity(ActivityType.BRIEFING, BOB, "Synthetic mission", "delphi-council", NOW,
                "Table", null, false, null, null, null);
        Activity report = new Activity(ActivityType.REPORT, HIDDEN, "Synthetic report", "delphi-council", NOW, null,
                null, false, "success", NOW, null);
        when(activities.briefingsOfCommander(anyString(), any(), anyBoolean(), any(), any()))
                .thenReturn(new Page<>(List.of(briefing), 0, 20, 1));
        when(activities.reportsOfCommander(anyString(), any(), anyBoolean(), any(), any()))
                .thenReturn(new Page<>(List.of(report), 0, 20, 1));
        when(operativeMapper.toPage(any(), any())).thenReturn(new OperativePageDto(List.of(), 0, 20, 0, 0));

        validated(get(BASE + "/operatives").accept(MEDIA_TYPE).principal(caller), 200);
        validated(get(BASE + "/briefings").accept(MEDIA_TYPE).principal(caller), 200);
        validated(get(BASE + "/reports").queryParam("includeDeleted", "true").accept(MEDIA_TYPE).principal(caller),
                200);
    }

    @Test
    void theProblemsFollowTheContract() throws Exception {
        when(query.get(any(), any())).thenThrow(new UserProfileNotFoundException(ID));
        validated(get(BASE + "/commander-factions").principal(caller), 404);
        validated(get("/api/user-profile/not-a-uuid/blacklist").principal(caller), 400);

        when(query.blacklisted(any(), any())).thenThrow(new OperativeAccessDeniedException("someone", ID));
        doReturn(profile()).when(query).get(any(), any());
        validated(get(BASE + "/blacklist").principal(caller), 403);

        when(command.updateBlacklist(any(), any(), any(), any(), any()))
                .thenThrow(new ConcurrentChangeException(HistoryOwnerType.USER_PROFILE, ID));
        validated(put(BASE + "/blacklist").contentType(MEDIA_TYPE).principal(caller).content("{}"), 409);

        when(command.updateCommanderFactions(any(), any(), any(), any())).thenThrow(new InvalidUserProfileException(
                List.of(Violation.of("commanderFactions", "violation.commander-role-required"))));
        validated(put(BASE + "/commander-factions").contentType(MEDIA_TYPE).principal(caller)
                .content("{\"factions\":[\"alpha\"]}"), 422);
        validated(put(BASE + "/commander-factions").contentType(MEDIA_TYPE).principal(caller).content("{}"), 400);
    }

    @Test
    void anUnknownFactionOfTheCommanderFactionsIsNotFound() throws Exception {
        when(command.updateCommanderFactions(any(), any(), any(), any()))
                .thenThrow(new UnknownFactionException("omega"));

        validated(put(BASE + "/commander-factions").contentType(MEDIA_TYPE).principal(caller)
                .content("{\"factions\":[\"omega\"]}"), 404);
    }
}
