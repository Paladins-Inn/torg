/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.persistence.history.web.ChangesView;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges.Change;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryEntryNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeExtension;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.torg.core.security.web.WebFixtures.OWNER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** The changed values of a history entry on the profile page show readable names and values (ADR-044, ADR-066). */
class UserProfileHistoryChangesControllerTest {
    private static final UUID ENTRY = UUID.fromString("0c000000-0000-4000-8000-000000000001");
    private static final String URL = "/user-profile/" + OWNER_ID + "/history/" + ENTRY + "/changes";

    private final ProfileHistoryChangeQuery query = mock(ProfileHistoryChangeQuery.class);
    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final ProfileChangeExtension extension = mock(ProfileChangeExtension.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        when(profiles.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner());
        when(extension.label(any())).thenReturn(Optional.empty());
        when(extension.text(any(), any(), any())).thenReturn(Optional.empty());
        mvc = MockMvcBuilders.standaloneSetup(new UserProfileHistoryChangesController(query, profiles,
                        WebFixtures.access(true), new SecurityCallerFactory(WebFixtures.catalogue()), WebFixtures.time(),
                        (family, scope, locale) -> Optional.of("Synthetic " + scope), List.of(extension)))
                .setControllerAdvice(new UserProfilePagesExceptionHandler(WebFixtures.settings())).build();
    }

    @Test
    void theChangesShowReadableNamesAndValues() throws Exception {
        when(extension.label("factions")).thenReturn(Optional.of("Factions"));
        when(extension.text(eq("factions"), eq("syn"), any())).thenReturn(Optional.of("Synthetic faction"));
        when(query.changes(eq(OWNER_ID), eq(ENTRY), any())).thenReturn(new ProfileChanges(ENTRY, false, true, List.of(
                new Change("name", "SYN A", "SYN <B>"), new Change("userName", null, "syn-user", true), new Change("publiclyVisible", false, true),
                new Change("roles", List.of("admin"), List.of("admin", WebFixtures.EDITOR)),
                new Change("preferredNotificationChannel", null, "EMAIL"), new Change("locked", null, WebFixtures.NOW),
                new Change("factions", null, List.of("syn")))));

        var result = mvc.perform(get(URL).principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("torg/history/changes");
        String html = HistoryFragment.render((ChangesView) result.getModelAndView().getModel().get("view"));
        assertThat(html).contains("SYN A", "SYN &lt;B&gt;", "not shown", "Publicly visible", "no", "yes", "Administrator",
                "Synthetic SYN1", "Preferred notification channel", "Email", "Factions", "Synthetic faction", "2026")
                .doesNotContain("publiclyVisible", "EMAIL", "preferredNotificationChannel");
    }

    @Test
    void anEntryWithoutChangesAnswersNotFound() throws Exception {
        when(query.changes(any(), any(), any())).thenThrow(new ProfileHistoryEntryNotFoundException(ENTRY));

        assertThat(mvc.perform(get(URL).header("HX-Request", "true").principal(WebFixtures.ownerUser())).andReturn()
                .getResponse().getStatus()).isEqualTo(404);
    }
}
