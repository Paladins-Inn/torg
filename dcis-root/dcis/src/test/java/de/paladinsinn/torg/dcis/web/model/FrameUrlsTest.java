/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The URL helpers of the {@link Frame} for the missions, briefings, debriefs, and commanders.
 */
class FrameUrlsTest {
    private static final UUID ID = UUID.fromString("a3f10000-0000-4000-8000-000000000001");

    private final Frame frame = new Frame(TestLocalizer.create(), "/ctx", "delphi-council", new Brand("DCIS", null),
            List.of(), List.of(), true, false, "user", null, "/ctx/missions", List.of());

    @Test
    void thePathsAreBelowTheContextPath() {
        assertThat(frame.url(Frame.MISSIONS)).isEqualTo("/ctx/missions");
        assertThat(frame.url(Frame.BRIEFINGS + "/calendar")).isEqualTo("/ctx/briefings/calendar");
    }

    @Test
    void theDetailPagesAreAddressedById() {
        assertThat(frame.missionUrl(ID)).isEqualTo("/ctx/missions/" + ID);
        assertThat(frame.briefingUrl(ID)).isEqualTo("/ctx/briefings/" + ID);
        assertThat(frame.debriefUrl(ID)).isEqualTo("/ctx/debriefs/" + ID);
    }

    @Test
    void theCommanderIsAddressedByTheIdOfTheUserProfile() {
        // A commander is a user profile, named by its id, never by a user name (ADR-056).
        assertThat(frame.commanderUrl(ID)).isEqualTo("/ctx/user-profile/" + ID + "?tab=briefings");
    }

    @Test
    void theTabsOfAUserProfileAreSubResourcesOfTheProfile() {
        assertThat(frame.profileOperativesUrl(ID)).isEqualTo("/ctx/user-profile/" + ID + "/operatives");
        assertThat(frame.profileBriefingsUrl(ID)).isEqualTo("/ctx/user-profile/" + ID + "/briefings");
        assertThat(frame.profileReportsUrl(ID)).isEqualTo("/ctx/user-profile/" + ID + "/reports");
    }
}
