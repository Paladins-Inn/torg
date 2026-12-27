/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
import de.paladinsinn.torg.core.security.domain.UserProfile;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The preferred notification channel in the REST contract of the user profiles (ADR-006, ADR-055, ADR-064): an
 * optional property of the detail for the owner and the admin, and an optional property of the write body that the
 * use case receives as it is.
 */
@ExtendWith(MockitoExtension.class)
class UserProfileApiNotificationChannelTest {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "user-profile-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = UserProfileApiController.MEDIA_TYPE;
    private static final String BASE = UserProfileApiController.DEFAULT_BASE_PATH;
    private static final String ISSUER = "https://sso.example.test/realms/synthetic";
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final UUID OWNER_ID = UUID.fromString("0b000000-0000-4000-8000-000000000001");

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
                new ProfileAccess(Fixtures.policy(Fixtures.CHIEF)), Mappers.getMapper(UserProfileApiMapper.class),
                new SecurityCallerFactory(Fixtures.catalogue()));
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

    private static UserProfile profile(final NotificationChannelPreference channel) {
        return UserProfile.builder().id(OWNER_ID).version(2L).created(NOW).modified(NOW).issuer(ISSUER)
                .subject("owner").userName("user-owner").name("Name owner").email("owner@example.test")
                .timeZone("UTC").roles(Set.of()).attributes(Map.of()).preferredNotificationChannel(channel).build();
    }

    private String call(final MockHttpServletRequestBuilder request, final String requestBody) throws Exception {
        var result = mvc.perform(request).andReturn();
        MockHttpServletResponse response = result.getResponse();
        String path = result.getRequest().getRequestURI();
        String method = result.getRequest().getMethod();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
        var builder = ContractResponse.status(response.getStatus()).contentType(response.getContentType())
                .body(response.getContentAsString());
        assertThat(contract.validateResponse(path, method, builder.build())).isEmpty();
        if (requestBody != null) {
            var contractRequest = ContractRequest.builder(method, path).header("Authorization", "Bearer token")
                    .contentType(MEDIA_TYPE).body(requestBody).build();
            assertThat(contract.validateRequest(contractRequest)).isEmpty();
        }
        return response.getContentAsString();
    }

    @Test
    void theOwnerSeesThePreferredChannel() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(profile(NotificationChannelPreference.EMAIL));

        String body = call(get(BASE + "/" + OWNER_ID).accept(MEDIA_TYPE).principal(user(OWNER_ID, "owner")), null);

        assertThat(body).contains("\"preferredNotificationChannel\":\"email\"");
    }

    @Test
    void withoutAPreferenceThePropertyIsAbsent() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(profile(null));

        String body = call(get(BASE + "/" + OWNER_ID).accept(MEDIA_TYPE).principal(user(OWNER_ID, "owner")), null);

        assertThat(body).doesNotContain("preferredNotificationChannel");
    }

    @Test
    void aManagerOfTheListDoesNotSeeThePreferredChannel() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(profile(NotificationChannelPreference.DISCORD));

        String body = call(get(BASE + "/" + OWNER_ID).accept(MEDIA_TYPE)
                .principal(user(UUID.randomUUID(), "chief", Fixtures.CHIEF)), null);

        assertThat(body).doesNotContain("preferredNotificationChannel");
    }

    @Test
    void theWrittenChannelReachesTheUseCase() throws Exception {
        String request = "{\"name\":\"New\",\"publiclyVisible\":false,\"preferredNotificationChannel\":\"discord\"}";
        when(command.update(eq(OWNER_ID), any(), any())).thenReturn(profile(NotificationChannelPreference.DISCORD));

        String body = call(put(BASE + "/" + OWNER_ID).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(request)
                .principal(user(OWNER_ID, "owner")), request);

        var changes = ArgumentCaptor.forClass(UserProfileChanges.class);
        verify(command).update(eq(OWNER_ID), changes.capture(), any());
        assertThat(changes.getValue().preferredNotificationChannel()).isEqualTo("discord");
        assertThat(body).contains("\"preferredNotificationChannel\":\"discord\"");
    }

    @Test
    void noneIsAValueOfTheWriteBody() {
        String request = "{\"name\":\"New\",\"publiclyVisible\":false,\"preferredNotificationChannel\":\"none\"}";
        var contractRequest = ContractRequest.builder("PUT", BASE + "/" + OWNER_ID)
                .header("Authorization", "Bearer token").contentType(MEDIA_TYPE).body(request).build();

        assertThat(contract.validateRequest(contractRequest)).isEmpty();
        String unknown = request.replace("none", "pigeon");
        assertThat(contract.validateRequest(ContractRequest.builder("PUT", BASE + "/" + OWNER_ID)
                .header("Authorization", "Bearer token").contentType(MEDIA_TYPE).body(unknown).build()))
                .isNotEmpty();
    }
}
