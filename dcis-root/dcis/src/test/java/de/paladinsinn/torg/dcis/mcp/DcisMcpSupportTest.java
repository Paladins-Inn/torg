/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.api.mapper.ApiContext;
import de.paladinsinn.torg.dcis.api.security.SharedProfileAuthorities;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.Factions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The support of the tools takes the callers from the security context of the request thread.
 */
class DcisMcpSupportTest {
    private static final UUID PROFILE = UUID.fromString("70000000-0000-4000-8000-0000000000f1");

    private final SecurityCallerFactory securityCallers = mock(SecurityCallerFactory.class);
    private final MessageLocalizer t = mock(MessageLocalizer.class);
    private final Factions factions = mock(Factions.class);

    private DcisMcpSupport support(final String contextPath) {
        return new DcisMcpSupport(new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf), securityCallers,
                t, factions, contextPath);
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void theContextPathIsEmptyAtTheRoot() {
        assertThat(support("/").getContextPath()).isEmpty();
        assertThat(support(null).getContextPath()).isEmpty();
        assertThat(support("/dcis").getContextPath()).isEqualTo("/dcis");
        assertThat(support("").getLocalizer()).isSameAs(t);
        assertThat(support("").getFactions()).isSameAs(factions);
    }

    @Test
    void theCallersComeFromTheSecurityContext() {
        TestingAuthenticationToken authentication = new TestingAuthenticationToken("handler", null,
                List.of(new SimpleGrantedAuthority("ROLE_HANDLER"), new UserProfileAuthority(PROFILE, true)));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        SecurityCaller securityCaller = new SecurityCaller(PROFILE, null, null, Set.of("handler"));
        when(securityCallers.from(authentication)).thenReturn(securityCaller);
        DcisMcpSupport support = support("");

        OperativeCaller caller = support.caller();

        assertThat(caller.roles()).containsExactly("HANDLER");
        assertThat(caller.profileId()).isEqualTo(PROFILE);
        assertThat(support.securityCaller()).isSameAs(securityCaller);
        assertThat(support.authentication()).isSameAs(authentication);
        ApiContext context = support.api(caller);
        assertThat(context.caller()).isSameAs(caller);
        assertThat(context.contextPath()).isEmpty();
    }

    @Test
    void withoutAuthenticationTheCallerIsAnonymous() {
        assertThat(support("").caller().isAnonymous()).isTrue();
    }

    @Test
    void thePagesAndTheOptionalArgumentsHaveDefaults() {
        assertThat(DcisMcpSupport.page(null, null)).isEqualTo(new PageRequest(0, 20));
        assertThat(DcisMcpSupport.page(3, 1000)).isEqualTo(new PageRequest(3, 100));
        assertThat(DcisMcpSupport.flag(null)).isFalse();
        assertThat(DcisMcpSupport.flag(true)).isTrue();
        assertThat(DcisMcpSupport.text(null)).isNull();
        assertThat(DcisMcpSupport.text(" ")).isNull();
        assertThat(DcisMcpSupport.text("SYN")).isEqualTo("SYN");
    }

    @Test
    void theOwnProfileIsRefused() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("handler", null,
                List.of(new UserProfileAuthority(PROFILE, true))));
        DcisMcpSupport support = support("");

        support.refuseOwnProfile(null);
        support.refuseOwnProfile(UUID.randomUUID());
        assertThatThrownBy(() -> support.refuseOwnProfile(PROFILE)).isInstanceOf(McpToolException.class);
    }
}
