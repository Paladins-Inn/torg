/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import io.modelcontextprotocol.common.McpTransportContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class McpApiTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static McpCaller signedIn(final boolean active, final String... authorities) {
        List<GrantedAuthority> granted = new ArrayList<>();
        granted.add(new UserProfileAuthority(PROFILE, active));
        for (String authority : authorities) {
            granted.add(new SimpleGrantedAuthority(authority));
        }
        return new McpCaller(McpCallerKind.OIDC, new TestingAuthenticationToken("user", null, granted),
                "profile:" + PROFILE);
    }

    @Test
    void aCallerWithACredentialNeedsItsAuthentication() {
        assertThatThrownBy(() -> new McpCaller(McpCallerKind.OIDC, null, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new McpCaller(McpCallerKind.ANONYMOUS, null, "anonymous:x").authenticated()).isFalse();
    }

    @Test
    void theCallerComesFromTheTransportContext() {
        McpCaller caller = new McpCaller(McpCallerKind.ANONYMOUS, null, "anonymous:x");

        assertThat(McpCaller.from(McpTransportContext.create(Map.of(McpCaller.CONTEXT_KEY, caller))))
                .contains(caller);
        assertThat(McpCaller.from(McpTransportContext.EMPTY)).isEmpty();
    }

    @Test
    void theActiveProfileAndTheRolesOfACaller() {
        assertThat(new McpCaller(McpCallerKind.ANONYMOUS, null, "a").activeProfileId()).isEmpty();
        assertThat(new McpCaller(McpCallerKind.ANONYMOUS, null, "a").hasAnyRole("ADMIN")).isFalse();
        assertThat(signedIn(true).activeProfileId()).contains(PROFILE);
        assertThat(signedIn(false).activeProfileId()).isEmpty();
        assertThat(signedIn(true, "ROLE_ADMIN").hasAnyRole("ORGA", "ADMIN")).isTrue();
        assertThat(signedIn(true, "ROLE_ADMIN").hasAnyRole("ORGA")).isFalse();
        assertThat(signedIn(true).authenticated()).isTrue();
    }

    @Test
    void theConfirmationMustRepeatTheTarget() {
        Map<String, Object> arguments = new HashMap<>();
        arguments.put("id", "thing");
        assertThatThrownBy(() -> McpConfirmation.require(arguments, "id")).isInstanceOf(McpToolException.class)
                .satisfies(failure -> {
                    McpToolException tool = (McpToolException) failure;
                    assertThat(tool.getCode()).isEqualTo(McpErrorCode.INVALID);
                    assertThat(tool.getViolations()).containsExactly(McpConfirmation.VIOLATION);
                    assertThat(tool.getMessage()).isEqualTo("invalid");
                });
        arguments.put(McpConfirmation.ARGUMENT, "other");
        assertThatThrownBy(() -> McpConfirmation.require(arguments, "id")).isInstanceOf(McpToolException.class);
        arguments.put(McpConfirmation.ARGUMENT, "thing");
        assertThatCode(() -> McpConfirmation.require(arguments, "id")).doesNotThrowAnyException();
        assertThatThrownBy(() -> McpConfirmation.require(null, "id")).isInstanceOf(McpToolException.class);
        assertThatThrownBy(() -> McpConfirmation.require(" ", " ")).isInstanceOf(McpToolException.class);
        assertThatThrownBy(() -> McpConfirmation.require("thing", null)).isInstanceOf(McpToolException.class);
        assertThatCode(() -> McpConfirmation.require(7, "7")).doesNotThrowAnyException();
    }

    @Test
    void theFactoriesOfTheFailures() {
        assertThat(McpToolException.notFound().getCode()).isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(McpToolException.denied().getCode()).isEqualTo(McpErrorCode.DENIED);
        assertThat(McpToolException.conflict().getCode()).isEqualTo(McpErrorCode.CONFLICT);
        assertThat(McpToolException.unavailable().getCode()).isEqualTo(McpErrorCode.UNAVAILABLE);
        assertThat(McpToolException.invalid("a", "b").getViolations()).containsExactly("a", "b");
        assertThat(new McpToolException(McpErrorCode.ERROR).getViolations()).isEmpty();
        assertThat(McpErrorCode.RATE_LIMITED.getCode()).isEqualTo("rate_limited");
        assertThat(McpCallerKind.DRIVETHRU_KEY.getTag()).isEqualTo("drivethru-key");
    }
}
