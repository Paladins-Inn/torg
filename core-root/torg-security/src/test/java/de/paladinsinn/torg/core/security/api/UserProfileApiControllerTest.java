/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.TestListKey;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileListChoice;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.AttributeAccess;
import de.paladinsinn.torg.core.security.domain.AttributeType;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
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
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The REST API of the user profiles against its authoritative OpenAPI contract (ADR-006, ADR-008, ADR-064): every
 * response of these tests is validated against the contract, the request bodies as well.
 */
@ExtendWith(MockitoExtension.class)
class UserProfileApiControllerTest {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "user-profile-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = UserProfileApiController.MEDIA_TYPE;
    private static final String BASE = UserProfileApiController.DEFAULT_BASE_PATH;
    private static final String ISSUER = "https://sso.example.test/realms/synthetic";
    private static final Instant NOW = Instant.parse("2026-12-24T12:00:00.123Z");
    private static final UUID OWNER_ID = UUID.fromString("0a000000-0000-4000-8000-000000000001");
    private static final UUID OTHER_ID = UUID.fromString("0a000000-0000-4000-8000-000000000002");
    private static final UUID ADMIN_ID = UUID.fromString("0a000000-0000-4000-8000-000000000003");
    private static final String EDITOR = "editors/SYN1";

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
        var policy = new UserProfilePolicy(new ProfileExtensions(List.of(
                new ProfileAttributeDefinition("pronouns", AttributeType.STRING, List.of(), null, false, false, 40,
                        AttributeAccess.OWNER, AttributeAccess.OWNER),
                new ProfileAttributeDefinition("tier", AttributeType.ENUM, List.of("gold"), null, false, false, 20,
                        AttributeAccess.ADMIN, AttributeAccess.ADMIN))));
        var access = new ProfileAccess(Fixtures.policy(Fixtures.CHIEF));
        // The use case answers the visible attributes of the profile extensions from the policy.
        lenient().when(query.visibleAttributes(any(), any())).thenAnswer(invocation -> {
            UserProfile profile = invocation.getArgument(0);
            SecurityCaller caller = invocation.getArgument(1);
            return policy.extensions().visible(profile.getAttributes(), access.owns(caller, profile),
                    access.isAdmin(caller));
        });
        var controller = new UserProfileApiController(query, command, lifecycle, access,
                Mappers.getMapper(UserProfileApiMapper.class), new SecurityCallerFactory(Fixtures.catalogue()));
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new UserProfileApiExceptionHandler())
                .build();
    }

    private static Authentication user(final UUID profileId, final String subject, final String... roles) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new UserProfileAuthority(profileId));
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority(Fixtures.catalogue().authorityOf(role)));
        }
        Jwt jwt = Jwt.withTokenValue("synthetic").header("alg", "none").claim("iss", ISSUER).claim("sub", subject)
                .build();
        return new TestingAuthenticationToken(jwt, "n/a", authorities);
    }

    private static Authentication owner() {
        return user(OWNER_ID, "owner");
    }

    private static Authentication admin() {
        return user(ADMIN_ID, "admin", Fixtures.ADMIN);
    }

    private static Authentication chief() {
        return user(UUID.randomUUID(), "chief", Fixtures.CHIEF);
    }

    private static UserProfile profile(final UUID id, final String subject, final String... roles) {
        return UserProfile.builder().id(id).version(7L).created(NOW.minusSeconds(60)).modified(NOW).issuer(ISSUER)
                .subject(subject).userName("user-" + subject).name("Name " + subject).email(subject + "@example.test")
                .discordId("123456789012345678").driveThruRpgApiKey("dtrpg-secret").timeZone("Europe/Berlin")
                .publiclyVisible(true).roles(Set.of(roles)).attributes(Map.of("pronouns", "they", "tier", "gold"))
                .build();
    }

    /** Performs the request, checks the status, and validates the request body and the response. */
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
        for (String header : response.getHeaderNames()) {
            builder.header(header, response.getHeaders(header).toArray(String[]::new));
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
    void theContractIsUsable() {
        assertThat(contract.problems()).isEmpty();
        assertThat(contract.openApi().getInfo().getVersion()).isEqualTo("2.0.0");
    }

    @Test
    void everyRequestNeedsASignedInCaller() throws Exception {
        call(get(BASE).accept(MEDIA_TYPE), 401, null);
        call(get(BASE + "/me").accept(MEDIA_TYPE), 401, null);
        call(get(BASE + "/" + OTHER_ID).accept(MEDIA_TYPE)
                .principal(new TestingAuthenticationToken("drivethru", "n/a", "ROLE_SYN1")), 401, null);
        verifyNoInteractions(query, command);
    }

    @Test
    void theAdminListsTheProfiles() throws Exception {
        when(query.list(any(), any(), any())).thenReturn(new Page<>(List.of(profile(OTHER_ID, "other", EDITOR),
                profile(OWNER_ID, "owner").toBuilder().locked(NOW).build(),
                profile(ADMIN_ID, "admin").toBuilder().closedAt(NOW).build()), 1, 3, 9));

        var body = call(get(BASE).param("text", "Name").param("role", EDITOR).param("includeLocked", "true")
                .param("includeClosed", "true").param("page", "1").param("size", "3").accept(MEDIA_TYPE)
                .principal(admin()), 200, null).getContentAsString();

        assertThat(body).contains("\"status\":\"active\"", "\"status\":\"locked\"", "\"status\":\"closed\"",
                "\"roles\":[\"editors/SYN1\"]", "\"totalPages\":3").doesNotContain("email", "dtrpg");
        var filter = ArgumentCaptor.forClass(UserProfileFilter.class);
        var request = ArgumentCaptor.forClass(PageRequest.class);
        verify(query).list(filter.capture(), request.capture(), any());
        assertThat(filter.getValue()).isEqualTo(new UserProfileFilter(EDITOR, "Name", true, true));
        assertThat(request.getValue()).isEqualTo(new PageRequest(1, 3));
    }

    /** The web pages show up to 500 entries, the API at most 100 (ADR-054). */
    @Test
    void theApiHasAtMostOneHundredEntriesOnAPage() throws Exception {
        when(query.list(any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 100, 0));
        when(query.history(any(), any(PageRequest.class), any())).thenReturn(new Page<>(List.of(), 0, 100, 0));

        call(get(BASE).param("size", "500").accept(MEDIA_TYPE).principal(admin()), 200, null);
        call(get(BASE + "/" + OTHER_ID + "/history").param("size", "101").accept(MEDIA_TYPE).principal(admin()), 200,
                null);

        verify(query).list(any(), eq(new PageRequest(0, 100)), any());
        verify(query).history(eq(OTHER_ID), eq(new PageRequest(0, 100)), any());
    }

    /** The additional key of the application has the same parameters as in the web UI (ADR-064). */
    @Test
    void theListTakesTheKeyOfTheApplication() throws Exception {
        var choice = new ProfileListChoice(new TestListKey(), "a", true, List.of("a"));
        when(query.listChoice(any(), any())).thenAnswer(call -> {
            UnaryOperator<String> parameters = call.getArgument(0);
            assertThat(parameters.apply("team")).isEqualTo("a");
            assertThat(parameters.apply("sort")).isEqualTo("team");
            return choice;
        });
        when(query.list(any(), any(), any())).thenReturn(new Page<>(List.of(), 0, 20, 0));

        call(get(BASE).param("team", "a").param("sort", "team").accept(MEDIA_TYPE).principal(admin()), 200, null);

        verify(query).list(eq(new UserProfileFilter(null, null, false, false, choice)), any(), any());
    }

    @Test
    void aBlankRoleListsAllRolesAndADeniedListAnswers403() throws Exception {
        when(query.list(any(), any(), any())).thenThrow(new ProfileAccessDeniedException("x", null));

        call(get(BASE).param("role", " ").accept(MEDIA_TYPE).principal(owner()), 403, null);
        call(get(BASE).accept(MEDIA_TYPE).principal(owner()), 403, null);

        var filter = ArgumentCaptor.forClass(UserProfileFilter.class);
        verify(query, org.mockito.Mockito.times(2)).list(filter.capture(), any(), any());
        assertThat(filter.getAllValues()).extracting(UserProfileFilter::role).containsOnlyNulls();
    }

    @Test
    void theOwnerReadsTheOwnProfileWithoutIdentityAndKey() throws Exception {
        when(query.findOwn(any())).thenReturn(Optional.of(profile(OWNER_ID, "owner")));

        var body = call(get(BASE + "/me").accept(MEDIA_TYPE).principal(owner()), 200, null).getContentAsString();

        assertThat(body).contains("\"email\":\"owner@example.test\"", "\"driveThruRpgKeyStored\":true",
                "\"discordId\":\"123456789012345678\"", "\"attributes\":{\"pronouns\":\"they\"}",
                "\"created\":\"2026-12-24T11:59:00Z\"", "\"timeZone\":\"Europe/Berlin\"")
                .doesNotContain("issuer", "subject", "tier", "dtrpg-secret", "retentionHold");
    }

    @Test
    void aCallerWithoutProfileGets404() throws Exception {
        when(query.findOwn(any())).thenReturn(Optional.empty());

        call(get(BASE + "/me").accept(MEDIA_TYPE).principal(owner()), 404, null);
    }

    @Test
    void theAdminSeesTheIdentityAndTheLifecycle() throws Exception {
        when(query.get(eq(OTHER_ID), any())).thenReturn(profile(OTHER_ID, "other").toBuilder().locked(NOW)
                .closedAt(NOW).purgeAfter(NOW.plusSeconds(60)).retentionHold(true).build());

        var body = call(get(BASE + "/" + OTHER_ID).accept(MEDIA_TYPE).principal(admin()), 200, null)
                .getContentAsString();

        assertThat(body).contains("\"issuer\":\"" + ISSUER + "\"", "\"subject\":\"other\"",
                "\"locked\":\"2026-12-24T12:00:00Z\"", "\"closedAt\"", "\"purgeAfter\"", "\"retentionHold\":true",
                "\"tier\":\"gold\"", "\"status\":\"closed\"");
    }

    @Test
    void theChiefEditorSeesTheLeanView() throws Exception {
        when(query.get(eq(OTHER_ID), any())).thenReturn(profile(OTHER_ID, "other", EDITOR));

        var body = call(get(BASE + "/" + OTHER_ID).accept(MEDIA_TYPE).principal(chief()), 200, null)
                .getContentAsString();

        assertThat(body).contains("\"userName\":\"user-other\"", "\"roles\":[\"editors/SYN1\"]")
                .doesNotContain("email", "version", "attributes", "driveThruRpgKeyStored", "issuer");
    }

    @Test
    void aHiddenProfileAnswers404() throws Exception {
        when(query.get(eq(OTHER_ID), any())).thenThrow(new ProfileNotFoundException(OTHER_ID));

        var body = call(get(BASE + "/" + OTHER_ID).accept(MEDIA_TYPE).principal(owner()), 404, null)
                .getContentAsString();

        assertThat(body).doesNotContain(OTHER_ID.toString());
    }

    @Test
    void theOwnerChangesTheOwnData() throws Exception {
        String request = "{\"name\":\"New\",\"publiclyVisible\":false,\"timeZone\":\"Europe/Paris\","
                + "\"attributes\":{\"pronouns\":\"she\"}}";
        when(command.update(eq(OWNER_ID), any(), any())).thenReturn(profile(OWNER_ID, "owner"));

        call(put(BASE + "/" + OWNER_ID).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(request)
                .principal(owner()), 200, request);

        var changes = ArgumentCaptor.forClass(UserProfileChanges.class);
        verify(command).update(eq(OWNER_ID), changes.capture(), any());
        assertThat(changes.getValue()).isEqualTo(new UserProfileChanges("New", false, "Europe/Paris",
                Map.of("pronouns", "she")));
    }

    @Test
    void aBlankTimeZoneKeepsTheZoneAndViolationsAnswer422InTheLanguageOfTheRequest() throws Exception {
        String request = "{\"name\":\"N\",\"publiclyVisible\":true,\"timeZone\":\" \"}";
        when(command.update(eq(OWNER_ID), any(), any())).thenThrow(new InvalidProfileException(List.of(
                Violation.of("timeZone", Violation.TIME_ZONE),
                Violation.of("tier", Violation.NOT_ALLOWED, List.of("gold")),
                Violation.of("name", Violation.LENGTH, 1, 255),
                Violation.of("roles", Violation.UNKNOWN_ROLE, "x"))));

        var body = call(put(BASE + "/" + OWNER_ID).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(request)
                .locale(Locale.GERMAN).principal(owner()), 422, request).getContentAsString();

        assertThat(body).contains("\"code\":\"violation.time-zone\"", "Zeitzone ist keine bekannte Zeitzone.",
                "tier muss einer dieser Werte sein: gold.", "Name muss zwischen 1 und 255 Zeichen haben.",
                "Rollen: Die Rolle x ist unbekannt.");
        var changes = ArgumentCaptor.forClass(UserProfileChanges.class);
        verify(command).update(eq(OWNER_ID), changes.capture(), any());
        assertThat(changes.getValue().timeZone()).isNull();
        assertThat(changes.getValue().attributes()).isNull();
    }

    @Test
    void anUnknownViolationCodeIsItsOwnMessage() throws Exception {
        String request = "{\"name\":\"N\",\"publiclyVisible\":true}";
        when(command.update(eq(OWNER_ID), any(), any())).thenThrow(new InvalidProfileException(List.of(
                Violation.of("name", "violation.custom"))));

        var body = call(put(BASE + "/" + OWNER_ID).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(request)
                .principal(owner()), 422, request).getContentAsString();

        assertThat(body).contains("\"message\":\"violation.custom\"");
    }

    @Test
    void aConcurrentChangeAnswers409() throws Exception {
        String request = "{\"name\":\"N\",\"publiclyVisible\":true}";
        when(command.update(eq(OWNER_ID), any(), any())).thenThrow(new ConcurrentChangeException(OWNER_ID, 1L, 2L));

        call(put(BASE + "/" + OWNER_ID).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(request)
                .principal(owner()), 409, request);
    }

    @Test
    void theRolesChangeWithThePolicy() throws Exception {
        String request = "{\"roles\":[\"chief-editor\",\"editors/SYN1\"]}";
        when(command.changeRoles(eq(OTHER_ID), any(), any())).thenReturn(profile(OTHER_ID, "other",
                Fixtures.CHIEF, EDITOR));

        var body = call(put(BASE + "/" + OTHER_ID + "/roles").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content(request).principal(admin()), 200, request).getContentAsString();

        assertThat(body).contains("\"roles\":[\"chief-editor\",\"editors/SYN1\"]");
        verify(command).changeRoles(eq(OTHER_ID), eq(Set.of(Fixtures.CHIEF, EDITOR)), any());
    }

    @Test
    void absentRolesAreEmptyAndARefusedRoleAnswers403() throws Exception {
        String request = "{\"roles\":[]}";
        when(command.changeRoles(eq(OTHER_ID), any(), any()))
                .thenThrow(new ProfileAccessDeniedException("x", OTHER_ID));

        call(put(BASE + "/" + OTHER_ID + "/roles").contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content("{}")
                .principal(chief()), 403, null);
        call(put(BASE + "/" + OTHER_ID + "/roles").contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(request)
                .principal(chief()), 403, request);

        verify(command, org.mockito.Mockito.times(2)).changeRoles(eq(OTHER_ID), eq(Set.of()), any());
    }

    @Test
    void anUnreachableIdentityProviderAnswers503() throws Exception {
        when(command.reloadRoles(eq(OTHER_ID), any())).thenThrow(new IdentityProviderUnavailableException("down",
                null));

        call(post(BASE + "/" + OTHER_ID + "/roles/reload").accept(MEDIA_TYPE).principal(admin()), 503, null);
    }

    @Test
    void theAdminReloadsLocksAndUnlocks() throws Exception {
        when(command.reloadRoles(eq(OTHER_ID), any())).thenReturn(profile(OTHER_ID, "other"));
        when(command.lock(eq(OTHER_ID), any())).thenReturn(profile(OTHER_ID, "other").toBuilder().locked(NOW)
                .build());
        when(command.unlock(eq(OTHER_ID), any())).thenReturn(profile(OTHER_ID, "other"));

        call(post(BASE + "/" + OTHER_ID + "/roles/reload").accept(MEDIA_TYPE).principal(admin()), 200, null);
        assertThat(call(post(BASE + "/" + OTHER_ID + "/lock").accept(MEDIA_TYPE).principal(admin()), 200, null)
                .getContentAsString()).contains("\"status\":\"locked\"");
        call(post(BASE + "/" + OTHER_ID + "/unlock").accept(MEDIA_TYPE).principal(admin()), 200, null);
    }

    @Test
    void theOwnerClosesTheAccountAndTheAdminSetsTheRetentionHold() throws Exception {
        var closed = profile(OWNER_ID, "owner").toBuilder().closedAt(NOW).build();
        when(lifecycle.close(eq(OWNER_ID), any())).thenReturn(closed);
        when(lifecycle.setRetentionHold(eq(OWNER_ID), eq(true), any())).thenReturn(closed.toBuilder()
                .retentionHold(true).build());
        when(lifecycle.setRetentionHold(eq(OWNER_ID), eq(false), any())).thenReturn(closed);

        assertThat(call(post(BASE + "/" + OWNER_ID + "/close").accept(MEDIA_TYPE).principal(owner()), 200, null)
                .getContentAsString()).contains("\"status\":\"closed\"");
        var held = "{\"hold\":true}";
        assertThat(call(put(BASE + "/" + OWNER_ID + "/retention-hold").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content(held).principal(admin()), 200, held).getContentAsString())
                .contains("\"retentionHold\":true");
        var released = "{\"hold\":false}";
        call(put(BASE + "/" + OWNER_ID + "/retention-hold").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content(released).principal(admin()), 200, released);
    }

    @Test
    void closeAndRetentionHoldNeedASignedInCaller() throws Exception {
        call(post(BASE + "/" + OWNER_ID + "/close").accept(MEDIA_TYPE), 401, null);
        call(put(BASE + "/" + OWNER_ID + "/retention-hold").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content("{\"hold\":true}"), 401, null);
        verifyNoInteractions(lifecycle);
    }

    @Test
    void theHistoryIsAPageOfEvents() throws Exception {
        when(query.history(eq(OWNER_ID), any(), any())).thenReturn(new Page<>(List.of(
                new ProfileHistoryEvent(UUID.randomUUID(), OWNER_ID, ADMIN_ID, ProfileHistoryType.ROLES_CHANGED,
                        "granted: admin", NOW),
                new ProfileHistoryEvent(UUID.randomUUID(), OWNER_ID, null, ProfileHistoryType.API_KEY_CREATED, null,
                        NOW)), 0, 20, 2));

        var body = call(get(BASE + "/" + OWNER_ID + "/history").param("page", "0").param("size", "20")
                .accept(MEDIA_TYPE).principal(owner()), 200, null).getContentAsString();

        assertThat(body).contains("\"type\":\"roles-changed\"", "\"type\":\"api-key-created\"",
                "\"creator\":\"" + ADMIN_ID + "\"", "\"created\":\"2026-12-24T12:00:00Z\"");
    }

    @Test
    void theMapperKeepsNullTimestamps() {
        assertThat(Mappers.getMapper(UserProfileApiMapper.class).timestamp(null)).isNull();
    }
}
