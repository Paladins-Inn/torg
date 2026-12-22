/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The faction switch leads from the page of one object of a faction to the list of its type and keeps every other
 * page.
 */
class FactionSwitchTargetsTest {
    private static final String ID = "00000000-0000-4000-8000-0000000000aa";

    @ParameterizedTest
    @CsvSource({
            "/operative/" + ID + ", /operative",
            "/operative/" + ID + "/edit, /operative",
            "/operative/" + ID + "/history, /operative",
            "/operative/" + ID + "/briefings?page=2, /operative",
            "/missions/" + ID + ", /missions",
            "/missions/" + ID + "/edit, /missions",
            "/briefings/" + ID + ", /briefings",
            "/briefings/" + ID + "/debrief/new, /briefings",
            "/debriefs/" + ID + "/edit, /debriefs",
            "/reports/" + ID + "/team, /reports",
            "/reports/" + ID + "?tab=team, /reports",
            "/notes-to-operatives/" + ID + "/reports, /notes-to-operatives",
            "/notes-to-operatives/" + ID + "/edit, /notes-to-operatives"
    })
    void thePageOfAnObjectOfAFactionLeadsToItsList(final String path, final String list) {
        assertThat(FactionSwitchTargets.targetOf(path)).isEqualTo(list);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/operative", "/operative/new", "/missions", "/missions/new?x=1", "/briefings", "/briefings/calendar",
            "/briefings/new", "/debriefs", "/reports", "/reports/new", "/notes-to-operatives",
            "/user-profile/" + ID, "/user-profile/" + ID + "/briefings", "/articles/imprint", "/factions",
            "/factions/delphi-council", "/operatives/" + ID, "/operative/not-an-id"
    })
    void everyOtherPageStays(final String path) {
        assertThat(FactionSwitchTargets.targetOf(path)).isEqualTo(path);
    }
}
