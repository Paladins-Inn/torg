/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

/**
 * The author of a REST call comes from the {@link SystemInformationAuthorResolver} (ADR-059): the default is the name
 * of the authentication, an application replaces it with a resolver of its own.
 */
class SystemInformationAuthorResolverTest {
    private static final Authentication ADMIN = new TestingAuthenticationToken("sub-123", "n/a", "ROLE_ADMIN");

    @Test
    void theDefaultAuthorIsTheNameOfTheAuthentication() {
        assertThat(new DefaultSystemInformationAuthorResolver().authorName(ADMIN)).isEqualTo("sub-123");
    }

    @Test
    void theControllerAsksTheResolverForTheAuthor() throws Exception {
        var command = mock(SystemInformationCommand.class);
        when(command.withdraw(any())).thenReturn(Optional.empty());
        SystemInformationAuthorResolver resolver = authentication -> "Display of " + authentication.getName();
        var mvc = mvc(command, resolver);

        mvc.perform(delete("/api/system-information/current").principal(ADMIN)).andReturn();

        var caller = ArgumentCaptor.forClass(SystemInformationCaller.class);
        verify(command).withdraw(caller.capture());
        assertThat(caller.getValue()).isEqualTo(new SystemInformationCaller("Display of sub-123", true));
    }

    @Test
    void theControllerWithoutAResolverUsesTheDefault() throws Exception {
        var command = mock(SystemInformationCommand.class);
        when(command.withdraw(any())).thenReturn(Optional.empty());
        var mvc = MockMvcBuilders.standaloneSetup(new SystemInformationController(mock(SystemInformationQuery.class),
                command, new SystemInformationDtoMapperImpl(), new TorgSystemInformationProperties(),
                Clock.fixed(Instant.parse("2026-12-24T12:00:00Z"), ZoneOffset.UTC))).build();

        mvc.perform(delete("/api/system-information/current").principal(ADMIN)).andReturn();

        var caller = ArgumentCaptor.forClass(SystemInformationCaller.class);
        verify(command).withdraw(caller.capture());
        assertThat(caller.getValue().name()).isEqualTo("sub-123");
    }

    private static MockMvc mvc(final SystemInformationCommand command, final SystemInformationAuthorResolver resolver) {
        return MockMvcBuilders.standaloneSetup(new SystemInformationController(mock(SystemInformationQuery.class),
                command, new SystemInformationDtoMapperImpl(), new TorgSystemInformationProperties(),
                Clock.fixed(Instant.parse("2026-12-24T12:00:00Z"), ZoneOffset.UTC), resolver)).build();
    }
}
