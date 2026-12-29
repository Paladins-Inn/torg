/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges.Change;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryEntryNotFoundException;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** The changes of a history entry as a sub-resource against the OpenAPI contract (ADR-006, ADR-066). */
class UserProfileHistoryChangesApiTest {
    private static final Instant NOW = Instant.parse("2026-12-28T12:00:00.123Z");
    private static final UUID PROFILE = UUID.fromString("0a100000-0000-4000-8000-000000000001");
    private static final UUID ENTRY = UUID.fromString("0c000000-0000-4000-8000-000000000001");
    private static final String PATH = "/api/user-profile/" + PROFILE + "/history/" + ENTRY + "/changes";

    private final OpenApiContract contract = OpenApiContract.load(Path.of("src", "test", "resources",
            "contracts", "user-profile-api.openapi.yaml").toAbsolutePath().normalize());
    private final ProfileHistoryChangeQuery query = mock(ProfileHistoryChangeQuery.class);
    private final UserProfileApiMapper mapper = Mappers.getMapper(UserProfileApiMapper.class);

    private String read(final boolean publicProfiles, final int status, final RequestPostProcessor... users)
            throws Exception {
        var controller = new UserProfileHistoryChangesApiController(query,
                new ProfileAccess(Fixtures.dcisPolicy(publicProfiles)), mapper,
                new SecurityCallerFactory(Fixtures.dcisCatalogue()));
        var request = get(PATH).accept(UserProfileApiController.MEDIA_TYPE);
        List.of(users).forEach(request::with);
        MockHttpServletResponse response = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new UserProfileApiExceptionHandler()).build()
                .perform(request).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(status);
        assertThat(contract.validateResponse(PATH, "GET", ContractResponse.status(status)
                .contentType(response.getContentType()).body(response.getContentAsString()).build())).isEmpty();
        return response.getContentAsString();
    }

    @Test
    void thePublicReadsTheChangesOfAPublicProfile() throws Exception {
        when(query.changes(eq(PROFILE), eq(ENTRY), any())).thenReturn(new ProfileChanges(ENTRY, false, true, List.of(
                new Change("name", "SYN A", "SYN B"), new Change("roles", List.of(), List.of("handler")),
                new Change("locked", NOW, null), new Change("preferredNotificationChannel", null, "DISCORD"),
                new Change("timeZone", null, "UTC", true))));

        assertThat(read(true, 200)).contains("\"entry\":\"" + ENTRY + "\"",
                "{\"field\":\"name\",\"before\":\"SYN A\",\"after\":\"SYN B\"}", "\"after\":[\"handler\"]",
                "{\"field\":\"locked\",\"before\":\"2026-12-28T12:00:00Z\"}", "\"after\":\"discord\"}", "{\"field\":\"timeZone\",\"after\":\"UTC\",\"beforeHidden\":true}");
    }

    private static RequestPostProcessor signedIn() {
        Jwt jwt = Jwt.withTokenValue("synthetic").header("alg", "none").claim("iss", "https://sso.example.test/realms/syn")
                .claim("sub", "syn").build();
        return request -> {
            request.setUserPrincipal(new TestingAuthenticationToken(jwt, "n/a", List.of(new UserProfileAuthority(PROFILE))));
            return request;
        };
    }

    @Test
    void theOtherAnswersAreProblems() throws Exception {
        when(query.changes(any(), any(), any())).thenThrow(new ProfileHistoryEntryNotFoundException(ENTRY));

        assertThat(read(true, 404)).contains("history entry");
        read(false, 401);
        read(false, 404, signedIn());
    }

    @Test
    void anEntryTellsWhetherItHasChanges() {
        var event = new ProfileHistoryEvent(ENTRY, PROFILE, null, ProfileHistoryType.MODIFIED, null, NOW, null, 7L);

        assertThat(mapper.toHistoryEntry(event).hasChanges()).isTrue();
        assertThat(mapper.toHistoryEntry(new ProfileHistoryEvent(ENTRY, PROFILE, null, ProfileHistoryType.NOTE, null, NOW))
                .hasChanges()).isFalse();
    }
}
