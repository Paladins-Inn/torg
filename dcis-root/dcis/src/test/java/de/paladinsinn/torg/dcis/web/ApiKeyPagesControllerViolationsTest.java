/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidApiKeyException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.ApiKeyLifetime;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.ApiKeyFormView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The messages of the use case at the form of a new API key (ADR-061): an expiry that is too late names the maximum
 * only if the violation carries a period; a request without expiry field leaves the expiry to the use case.
 */
class ApiKeyPagesControllerViolationsTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-000000000641");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);

    private final ApiKeyQuery query = mock(ApiKeyQuery.class);
    private final ApiKeyCommand command = mock(ApiKeyCommand.class);
    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final UserTime time = new UserTime(r -> ZoneId.of("UTC"), new TorgI18nProperties(), CLOCK)
            .withZone(ZoneId.of("UTC"), java.util.Locale.UK);
    private final ApiKeyPagesController controller = new ApiKeyPagesController(query, command, profiles, callers,
            selection, views, mock(UserProfileViewMapper.class), time, CLOCK);

    private ConcurrentModel create(final String expires, final Violation violation) {
        OperativeCaller owner = new OperativeCaller("syn-owner", Set.of("JUDGE"), PROFILE);
        UserProfile profile = UserProfile.newFor("https://sso.example.org", "syn-subject", "syn-owner", "SYN Owner",
                "syn@example.org", Set.of(UserRole.JUDGE), CLOCK);
        when(callers.from(auth)).thenReturn(owner);
        when(profiles.get(PROFILE, owner)).thenReturn(profile);
        when(selection.current(request)).thenReturn("f");
        when(views.frame(any(), any(), any())).thenReturn(new Frame(TestLocalizer.create(), "", "f", null, List.of(),
                List.of(), true, false, "syn-owner", null, "/", List.of()));
        when(query.lifetime()).thenReturn(ApiKeyLifetime.DEFAULT);
        org.mockito.Mockito.doThrow(new InvalidApiKeyException(List.of(violation))).when(command).create(any(), any(),
                any());
        ConcurrentModel model = new ConcurrentModel();

        controller.create(PROFILE, "SYN key", List.of("JUDGE"), expires, auth, request, new MockHttpServletResponse(),
                model);
        return model;
    }

    @Test
    void anExpiryWithoutAPeriodOrWithAnotherArgumentUsesTheDefaultMessage() {
        for (Violation violation : List.of(Violation.of("expires", ApiKeyCommand.EXPIRY_TOO_LATE),
                Violation.of("expires", ApiKeyCommand.EXPIRY_TOO_LATE, "not a period"))) {
            ApiKeyFormView view = (ApiKeyFormView) create("2027-01-01", violation).getAttribute("view");

            assertThat(view.errors()).hasSize(1);
        }
    }

    @Test
    void aRequestWithoutExpiryFieldGoesToTheUseCase() {
        ApiKeyFormView view = (ApiKeyFormView) create(null, Violation.of("expires", Violation.REQUIRED))
                .getAttribute("view");

        assertThat(view.errors()).hasSize(1);
    }
}
