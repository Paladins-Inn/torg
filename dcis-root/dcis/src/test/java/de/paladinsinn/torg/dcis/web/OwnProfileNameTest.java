/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.security.web.OwnProfiles;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The name on the profile button of the DCIS (ADR-024, ADR-056): the name of the user profile, read once per request
 * together with the time zone, so a changed name shows on the next page; the user name or the name of the login where the
 * profile has no name or is not readable.
 */
class OwnProfileNameTest {
    private static final OperativeCaller USER = new OperativeCaller("syn-login", Set.of("HANDLER"),
            "https://sso.example.invalid/realms/syn", "sub-syn-user", null);
    private static final String FACTION = "delphi-council";

    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final OwnProfiles own = new OwnProfiles(
            new SecurityCallerFactory(new RoleCatalogue(List.of("admin"), Map.of())), profiles);
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/");
    private DcisViewMapper mapper;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        CatalogReferencePort catalog = mock(CatalogReferencePort.class);
        when(catalog.factions()).thenReturn(List.of(FACTION));
        mapper = new DcisViewMapper(TestLocalizer.create(), new Factions(catalog, FACTION), mock(FactionQuery.class),
                mock(HistoryQuery.class));
        mapper.setOwnProfiles(own);
        signIn("syn-user");
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
        SecurityContextHolder.clearContext();
    }

    private static void signIn(final String subject) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject(subject)
                .claim("iss", "https://sso.example.invalid/realms/syn").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of(), subject));
    }

    private static Optional<UserProfile> profile(final String name) {
        return Optional.of(UserProfile.builder().userName("syn-user").name(name).timeZone("Europe/Berlin").build());
    }

    private String name(final MockHttpServletRequest current) {
        return mapper.frame(current, USER, FACTION).userName();
    }

    @Test
    void theNameComesFromTheProfileOnceForEachRequest() {
        when(profiles.findOwn(any())).thenReturn(profile("Old Name"), profile("New Name"));

        assertThat(name(request)).isEqualTo("Old Name");
        assertThat(own.find(request)).map(UserProfile::getTimeZone).contains("Europe/Berlin");
        verify(profiles, times(1)).findOwn(any());

        assertThat(name(new MockHttpServletRequest("GET", "/"))).isEqualTo("New Name");
    }

    @Test
    void anotherCallerInTheSameRequestGetsTheOwnName() {
        OperativeCaller other = new OperativeCaller("other", Set.of());
        when(profiles.findOwn(any())).thenReturn(profile("First"), Optional.empty());

        assertThat(name(request)).isEqualTo("First");
        signIn("other");
        assertThat(mapper.frame(request, other, FACTION).userName()).isEqualTo("other");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void aBlankNameFallsBackToTheUserName(final String name) {
        when(profiles.findOwn(any())).thenReturn(profile(name));

        assertThat(name(request)).isEqualTo("syn-user");
    }

    @Test
    void aMissingOrUnreadableProfileFallsBackToTheNameOfTheLogin() {
        when(profiles.findOwn(any())).thenReturn(Optional.empty()).thenThrow(new IllegalStateException("database"));

        assertThat(name(request)).isEqualTo("syn-login");
        assertThat(name(new MockHttpServletRequest("GET", "/"))).isEqualTo("syn-login");
    }

    @Test
    void theNotificationHistoryBelongsToTheProfileOfTheSignIn() {
        assertThat(ProfileLayout.historyOwner()).isNull();
        try {
            SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("syn-login", "n/a",
                    "ROLE_HANDLER"));
            assertThat(ProfileLayout.historyOwner()).isNull();

            UUID profile = UUID.fromString("00000000-0000-4000-8000-0000000000e2");
            SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("syn-login", "n/a",
                    List.of(new UserProfileAuthority(profile))));
            assertThat(ProfileLayout.historyOwner()).isNotBlank().doesNotContain(profile.toString());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void anonymousVisitorsAndHtmxRequestsNeedNoQuery() {
        SecurityContextHolder.clearContext();
        assertThat(mapper.frame(request, OperativeCaller.anonymous(), FACTION).signedIn()).isFalse();
        signIn("syn-user");
        request.addHeader("HX-Request", "true");
        assertThat(name(request)).isEqualTo("syn-login");

        verifyNoInteractions(profiles);
    }
}
