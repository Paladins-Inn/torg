/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The support of the tools takes the callers from the security context of the request and checks the arguments that
 * every editor tool shares.
 */
class CenMcpSupportTest {
    private static final UUID PROFILE = UUID.fromString("5e0e0000-0003-4000-8000-000000000011");

    private final SecurityCallerFactory securityCallers = mock(SecurityCallerFactory.class);
    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final CenMcpSupport support = new CenMcpSupport(
            new EditorCallerFactory(new FactionCatalogue(List.of("delphi-council"))), securityCallers, profiles);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void theCallersComeFromTheAuthenticationOfTheRequest() {
        TestingAuthenticationToken authentication = new TestingAuthenticationToken("syn", null, "ROLE_EDITOR",
                "ROLE_ADMIN");
        SecurityContextHolder.getContext().setAuthentication(authentication);
        SecurityCaller caller = new SecurityCaller(PROFILE, "iss", "sub", Set.of());
        when(securityCallers.from(authentication)).thenReturn(caller);

        assertThat(support.authentication()).isSameAs(authentication);
        assertThat(support.editor().allFactions()).isTrue();
        assertThat(support.securityCaller()).isSameAs(caller);
    }

    @Test
    void theAuthorOfASystemInformationIsTheNameOfTheProfileElseTheUserName() {
        TestingAuthenticationToken authentication = new TestingAuthenticationToken("syn-login", null, "ROLE_ADMIN");
        SecurityContextHolder.getContext().setAuthentication(authentication);
        SecurityCaller caller = new SecurityCaller(PROFILE, "iss", "sub", Set.of());
        when(securityCallers.from(any())).thenReturn(caller);
        UserProfile named = mock(UserProfile.class);
        when(named.getName()).thenReturn("SYN Admin");
        UserProfile blank = mock(UserProfile.class);
        when(blank.getName()).thenReturn(" ");

        when(profiles.findOwn(caller)).thenReturn(Optional.of(named));
        assertThat(support.systemInformationCaller()).isEqualTo(new SystemInformationCaller("SYN Admin", true));
        when(profiles.findOwn(caller)).thenReturn(Optional.of(blank));
        assertThat(support.systemInformationCaller().name()).isEqualTo("syn-login");
        when(profiles.findOwn(caller)).thenReturn(Optional.empty());
        assertThat(support.systemInformationCaller().name()).isEqualTo("syn-login");
    }

    @Test
    void nobodyClosesTheOwnProfile() {
        when(securityCallers.from(any())).thenReturn(new SecurityCaller(PROFILE, "iss", "sub", Set.of()));

        assertThat(catchThrowableOfType(McpToolException.class, () -> support.refuseOwnProfile(PROFILE)).getCode())
                .isEqualTo(McpErrorCode.DENIED);
        assertThatCode(() -> support.refuseOwnProfile(UUID.randomUUID())).doesNotThrowAnyException();
        assertThatCode(() -> support.refuseOwnProfile(null)).doesNotThrowAnyException();
    }

    @Test
    void theShownStateNamesAStateAndOptionallyANotice() {
        assertThat(CenMcpSupport.seen(" draft ", null)).isEqualTo(new SeenArticle(ArticleState.DRAFT, null));
        assertThat(CenMcpSupport.seen("RELEASED", " ")).isEqualTo(new SeenArticle(ArticleState.RELEASED, null));
        assertThat(CenMcpSupport.seen("IN_EDIT", "source_changed"))
                .isEqualTo(new SeenArticle(ArticleState.IN_EDIT, SourceNotice.SOURCE_CHANGED));
        assertThat(catchThrowableOfType(McpToolException.class, () -> CenMcpSupport.seen("gone", null))
                .getViolations()).containsExactly(CenMcpSupport.STATE);
        assertThat(catchThrowableOfType(McpToolException.class, () -> CenMcpSupport.seen(null, null))
                .getViolations()).containsExactly(CenMcpSupport.STATE);
        assertThat(catchThrowableOfType(McpToolException.class, () -> CenMcpSupport.seen("DRAFT", "loud"))
                .getViolations()).containsExactly(CenMcpSupport.NOTICE);
    }

    @Test
    void aKindIsItsAreaOrItsName() {
        assertThat(CenMcpSupport.kind("decision-point")).isEqualTo(SourceKind.DECISION_POINT);
        assertThat(CenMcpSupport.kind(" note_to_operatives ")).isEqualTo(SourceKind.NOTE_TO_OPERATIVES);
        assertThat(catchThrowableOfType(McpToolException.class, () -> CenMcpSupport.kind("rumour"))
                .getViolations()).containsExactly(CenMcpSupport.KIND);
        assertThat(catchThrowableOfType(McpToolException.class, () -> CenMcpSupport.kind(null))
                .getViolations()).containsExactly(CenMcpSupport.KIND);
    }

    @Test
    void thePagingAndTheTextsHaveDefaultsAndLimits() {
        assertThat(CenMcpSupport.page(null)).isEqualTo(1);
        assertThat(CenMcpSupport.page(-3)).isEqualTo(1);
        assertThat(CenMcpSupport.page(4)).isEqualTo(4);
        assertThat(CenMcpSupport.size(null)).isEqualTo(CenMcpSupport.DEFAULT_PAGE_SIZE);
        assertThat(CenMcpSupport.size(0)).isEqualTo(1);
        assertThat(CenMcpSupport.size(1000)).isEqualTo(CenMcpSupport.MAX_PAGE_SIZE);
        assertThat(CenMcpSupport.text(null)).isNull();
        assertThat(CenMcpSupport.text(" ")).isNull();
        assertThat(CenMcpSupport.text("SYN")).isEqualTo("SYN");
        assertThat(CenMcpSupport.language(null)).isEqualTo("en");
        assertThat(CenMcpSupport.language(" DE ")).isEqualTo("de");
    }
}
