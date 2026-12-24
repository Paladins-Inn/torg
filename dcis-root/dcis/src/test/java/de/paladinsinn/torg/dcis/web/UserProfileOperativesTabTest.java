/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.UserProfileDetailView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The Operatives tab of a user profile, formerly the Handler tab (ADR-056): {@code ?tab=operatives} opens it, and the
 * former {@code ?tab=handler} still does. All profiles are synthetic.
 */
class UserProfileOperativesTabTest {
    private final MessageLocalizer t = TestLocalizer.create();
    private final UserProfileViewMapper mapper = new UserProfileViewMapper(t, mock(HistoryQuery.class));
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "syn-judge", null, "/ctx/user-profile", List.of());
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    private UserProfileDetailView detail(final Set<UserRole> roles, final String tab) {
        UserProfile profile = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub", "syn-handler",
                "SYN Handler", null, roles, Clock.systemUTC()).toBuilder().version(1).build();
        return mapper.detail(frame, profile, List.of(), OperativeCaller.anonymous(), null, null, tab, null, List.of());
    }

    @Test
    void theOperativesTabOpensByItsNameAndByItsFormerName() {
        for (String tab : new String[] {UserProfileDetailView.TAB_OPERATIVES, UserProfileDetailView.TAB_HANDLER}) {
            UserProfileDetailView view = detail(Set.of(UserRole.HANDLER), tab);

            assertThat(view.activeTab()).isEqualTo("operatives");
            assertThat(view.active("operatives")).isTrue();
            assertThat(view.hasOperativesTab()).isTrue();
            assertThat(view.hasHandlerTab()).isTrue();
        }
        assertThat(UserProfileDetailView.TAB_OPERATIVES).isEqualTo("operatives");
        assertThat(UserProfileDetailView.TAB_HANDLER).isEqualTo("handler");
    }

    @Test
    void aProfileWithoutTheRoleHandlerHasNoOperativesTab() {
        UserProfileDetailView view = detail(Set.of(UserRole.COMMANDER), "operatives");

        assertThat(view.hasOperativesTab()).isFalse();
        assertThat(view.activeTab()).isEqualTo("details");
        assertThat(detail(Set.of(UserRole.HANDLER), "unknown").activeTab()).isEqualTo("details");
    }
}
