/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractRequest;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The REST API of the user profiles with the extensions of the role policy of the DCIS against the OpenAPI contract
 * (ADR-053, ADR-056, ADR-064): public reads without a caller, the view of a manager without contact data, the
 * resignation, the restore, and the history with its visibility filter and manual entries.
 */
@ExtendWith(MockitoExtension.class)
class UserProfileApiRulesTest {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "user-profile-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = UserProfileApiController.MEDIA_TYPE;
    private static final String BASE = UserProfileApiController.DEFAULT_BASE_PATH;
    private static final String ISSUER = "https://sso.example.test/realms/synthetic";
    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");
    private static final UUID OWNER_ID = UUID.fromString("0a100000-0000-4000-8000-000000000001");
    private static final UUID JUDGE_ID = UUID.fromString("0a100000-0000-4000-8000-000000000002");

    private static OpenApiContract contract;

    @Mock
    private UserProfileQuery query;
    @Mock
    private UserProfileCommand command;
    @Mock
    private AccountLifecycle lifecycle;
    private MockMvc mvc;

    @BeforeAll
    static void loadContract() {
        contract = OpenApiContract.load(SPECIFICATION);
    }

    @BeforeEach
    void setUp() {
        lenient().when(query.visibleAttributes(any(), any())).thenReturn(Map.of());
        var controller = new UserProfileApiController(query, command, lifecycle,
                new ProfileAccess(Fixtures.dcisPolicy(true)), Mappers.getMapper(UserProfileApiMapper.class),
                new SecurityCallerFactory(Fixtures.dcisCatalogue()), false);
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new UserProfileApiExceptionHandler())
                .build();
    }

    private static Authentication user(final UUID profileId, final String subject, final String... roles) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new UserProfileAuthority(profileId));
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority(Fixtures.dcisCatalogue().authorityOf(role)));
        }
        Jwt jwt = Jwt.withTokenValue("synthetic").header("alg", "none").claim("iss", ISSUER).claim("sub", subject)
                .build();
        return new TestingAuthenticationToken(jwt, "n/a", authorities);
    }

    private static UserProfile profile() {
        return UserProfile.builder().id(OWNER_ID).version(4L).created(NOW).modified(NOW).issuer(ISSUER)
                .subject("owner").userName("user-owner").name("Name owner").email("owner@example.test")
                .discordId("123456789012345678").driveThruRpgApiKey("dtrpg-secret").timeZone("UTC")
                .publiclyVisible(true).roles(Set.of(Fixtures.HANDLER)).build();
    }

    private MockHttpServletResponse call(final MockHttpServletRequestBuilder request, final int status,
                                         final String requestBody) throws Exception {
        var result = mvc.perform(request).andReturn();
        var response = result.getResponse();
        var path = result.getRequest().getRequestURI();
        var method = result.getRequest().getMethod();
        assertThat(response.getStatus()).as("status of %s %s: %s", method, path, response.getContentAsString())
                .isEqualTo(status);
        var builder = ContractResponse.status(response.getStatus());
        if (response.getContentType() != null) {
            builder.contentType(response.getContentType());
        }
        if (!response.getContentAsString().isEmpty()) {
            builder.body(response.getContentAsString());
        }
        assertThat(contract.validateResponse(path, method, builder.build())).as("contract violations of the response")
                .isEmpty();
        if (requestBody != null) {
            var contractRequest = ContractRequest.builder(method, path).header("Authorization", "Bearer token")
                    .contentType(MEDIA_TYPE).body(requestBody).build();
            assertThat(contract.validateRequest(contractRequest)).as("contract violations of the request").isEmpty();
        }
        return response;
    }

    @Test
    void anonymousCallersReadPublicProfilesButChangeNothing() throws Exception {
        when(query.list(any(), any(), any())).thenReturn(new Page<>(List.of(profile()), 0, 20, 1));
        when(query.get(eq(OWNER_ID), any())).thenReturn(profile());
        when(query.history(eq(OWNER_ID), any(), any())).thenReturn(new Page<>(List.of(), 0, 20, 0));

        call(get(BASE).accept(MEDIA_TYPE), 200, null);
        var body = call(get(BASE + "/" + OWNER_ID).accept(MEDIA_TYPE), 200, null).getContentAsString();
        assertThat(body).contains("\"name\":\"Name owner\"").doesNotContain("email", "discordId", "version");
        call(get(BASE + "/" + OWNER_ID + "/history").accept(MEDIA_TYPE), 200, null);
        var caller = ArgumentCaptor.forClass(SecurityCaller.class);
        verify(query).get(eq(OWNER_ID), caller.capture());
        assertThat(caller.getValue().isAnonymous()).isTrue();

        call(post(BASE + "/" + OWNER_ID + "/restore").accept(MEDIA_TYPE), 401, null);
        verifyNoInteractions(command);
    }

    @Test
    void aManagerSeesTheDataButNeitherTheContactDataNorTheDriveThruKey() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(profile());
        var body = call(get(BASE + "/" + OWNER_ID).accept(MEDIA_TYPE).principal(user(JUDGE_ID, "judge",
                Fixtures.JUDGE)), 200, null).getContentAsString();
        assertThat(body).contains("\"version\":4", "\"timeZone\":\"UTC\"")
                .doesNotContain("email", "discordId", "driveThruRpgKeyStored", "issuer");
        var own = call(get(BASE + "/" + OWNER_ID).accept(MEDIA_TYPE).principal(user(OWNER_ID, "owner")), 200, null)
                .getContentAsString();
        assertThat(own).contains("\"email\":\"owner@example.test\"").doesNotContain("driveThruRpgKeyStored");
    }

    @Test
    void theOwnerResignsARole() throws Exception {
        when(command.resignRole(eq(OWNER_ID), eq(Fixtures.JUDGE), any())).thenReturn(profile());
        String request = "{\"role\":\"judge\"}";
        call(post(BASE + "/" + OWNER_ID + "/resign").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .principal(user(OWNER_ID, "owner", Fixtures.JUDGE)).content(request), 200, request);
        when(command.resignRole(eq(OWNER_ID), eq(Fixtures.HANDLER), any())).thenThrow(new InvalidProfileException(
                List.of(Violation.of("role", Violation.RESIGN_ROLE, Fixtures.HANDLER))));
        String refused = "{\"role\":\"handler\"}";
        call(post(BASE + "/" + OWNER_ID + "/resign").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .principal(user(OWNER_ID, "owner")).content(refused), 422, refused);
    }

    @Test
    void aManagerRestoresAClosedProfile() throws Exception {
        when(command.restore(eq(OWNER_ID), any())).thenReturn(profile());
        call(post(BASE + "/" + OWNER_ID + "/restore").accept(MEDIA_TYPE)
                .principal(user(JUDGE_ID, "judge", Fixtures.JUDGE)), 200, null);
        when(command.restore(eq(JUDGE_ID), any())).thenThrow(new ProfileAccessDeniedException("x", JUDGE_ID));
        call(post(BASE + "/" + JUDGE_ID + "/restore").accept(MEDIA_TYPE)
                .principal(user(OWNER_ID, "owner")), 403, null);
    }

    @Test
    void theHistoryFiltersByVisibilityAndNamesTheVisibility() throws Exception {
        when(query.history(eq(OWNER_ID), eq(HistoryVisibility.PRIVATE), any(), any())).thenReturn(new Page<>(List.of(
                new ProfileHistoryEvent(UUID.randomUUID(), OWNER_ID, JUDGE_ID, ProfileHistoryType.NOTE, "note", NOW,
                        HistoryVisibility.PRIVATE)), 0, 20, 1));
        var body = call(get(BASE + "/" + OWNER_ID + "/history").param("visibility", "private").accept(MEDIA_TYPE)
                .principal(user(JUDGE_ID, "judge", Fixtures.JUDGE)), 200, null).getContentAsString();
        assertThat(body).contains("\"visibility\":\"private\"", "\"type\":\"note\"");
        call(get(BASE + "/" + OWNER_ID + "/history").param("visibility", "hidden").accept(MEDIA_TYPE)
                .principal(user(JUDGE_ID, "judge", Fixtures.JUDGE)), 422, null);
    }

    @Test
    void aManualEntryIsCreatedWithItsVisibility() throws Exception {
        when(command.addHistoryEntry(eq(OWNER_ID), eq(HistoryVisibility.SECRET), eq("A note"), any())).thenReturn(
                new ProfileHistoryEvent(UUID.randomUUID(), OWNER_ID, JUDGE_ID, ProfileHistoryType.NOTE, "A note",
                        NOW, HistoryVisibility.SECRET));
        String request = "{\"visibility\":\"secret\",\"data\":\"A note\"}";
        var body = call(post(BASE + "/" + OWNER_ID + "/history").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .principal(user(JUDGE_ID, "judge", Fixtures.JUDGE)).content(request), 201, request)
                .getContentAsString();
        assertThat(body).contains("\"visibility\":\"secret\"", "\"creator\":\"" + JUDGE_ID + "\"");

        when(command.addHistoryEntry(eq(OWNER_ID), isNull(), eq("x"), any())).thenThrow(new InvalidProfileException(
                List.of(Violation.of("visibility", Violation.REQUIRED))));
        call(post(BASE + "/" + OWNER_ID + "/history").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .principal(user(JUDGE_ID, "judge", Fixtures.JUDGE)).content("{\"data\":\"x\"}"), 422, null);
        call(post(BASE + "/" + OWNER_ID + "/history").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .principal(user(JUDGE_ID, "judge", Fixtures.JUDGE)).content("{\"visibility\":\"loud\",\"data\":\"x\"}"),
                422, null);
        call(post(BASE + "/" + OWNER_ID + "/history").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content(request), 401, null);
    }

    @Test
    void theOldConstructorsKeepTheDriveThruKeyAndTheEntryWithoutVisibility() {
        assertThat(new UserProfileHistoryEntryDto(UUID.randomUUID(), "note", null, null, "x").visibility()).isNull();
        var mapper = Mappers.getMapper(UserProfileApiMapper.class);
        assertThat(mapper.toDetail(profile(), true, false, Map.of()).driveThruRpgKeyStored()).isTrue();
        assertThat(mapper.toDetail(profile(), true, true, false, false, Map.of()).driveThruRpgKeyStored()).isNull();
    }
}
