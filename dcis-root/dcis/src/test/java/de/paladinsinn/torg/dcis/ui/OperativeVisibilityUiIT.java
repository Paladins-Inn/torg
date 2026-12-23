/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.Persona;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The role matrix of the operatives and of the user profiles (ADR-058): who sees the edit control of an operative, who
 * sees the profile of a handler that is not publicly visible, and who sees the edit control of a profile.
 *
 * <p>The expected results come from the rules of the code ({@code OperativeVisibility}, {@code UserProfileVisibility}),
 * ADR-056, and the data-object pages {@code _data-objects-operatives.adoc} and {@code _data-objects-user-profiles.adoc}.
 * The edit control of an operative is the link to {@code /operative/<id>/edit} on its detail page, and the edit control
 * of a profile is the link to {@code /user-profile/<id>/edit} in the row of the profile list. Every absence is checked
 * after a known {@code SYN-UI-} entry of the same page became visible.</p>
 */
class OperativeVisibilityUiIT extends DcisUiTestSupport {
    private static final String OPERATIVE = "/operative/";
    private static final String PROFILE = "/user-profile/";
    private static final String TILE_GRID = ".dcis-tile-grid";
    private static final String EDIT_LINKS_IN_THE_GRID = TILE_GRID + " a[href$='/edit']";
    private static final String PROFILE_ROWS = "#dcis-user-profiles tbody tr";
    private static final String PROFILES = "/user-profile";

    static Stream<Arguments> editControl() {
        return Stream.of(
                // The owner edits the own operatives.
                Arguments.of(DcisPersonas.HANDLER_A, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME, true),
                Arguments.of(DcisPersonas.HANDLER_A, DcisUiData.OPERATIVE_A2, DcisUiData.OPERATIVE_A2_NAME, true),
                Arguments.of(DcisPersonas.HANDLER_B, DcisUiData.OPERATIVE_B1, DcisUiData.OPERATIVE_B1_NAME, true),
                // Another handler sees the operatives of the faction, but edits none of them.
                Arguments.of(DcisPersonas.HANDLER_A, DcisUiData.OPERATIVE_B1, DcisUiData.OPERATIVE_B1_NAME, false),
                Arguments.of(DcisPersonas.HANDLER_B, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME, false),
                // Commander and judge are no operative managers: only ORGA and ADMIN are privileged.
                Arguments.of(DcisPersonas.COMMANDER, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME, false),
                Arguments.of(DcisPersonas.JUDGE, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME, false),
                Arguments.of(DcisPersonas.ORGA, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME, true),
                Arguments.of(DcisPersonas.ADMIN, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME, true),
                Arguments.of(DcisPersonas.ADMIN, DcisUiData.OPERATIVE_B1, DcisUiData.OPERATIVE_B1_NAME, true),
                // The detail page is public, the edit control is not.
                Arguments.of(DcisPersonas.ANONYMOUS, DcisUiData.OPERATIVE_A1, DcisUiData.OPERATIVE_A1_NAME, false),
                Arguments.of(DcisPersonas.ANONYMOUS, DcisUiData.OPERATIVE_B1, DcisUiData.OPERATIVE_B1_NAME, false));
    }

    @ParameterizedTest(name = "{0}: edit control of {2} shown = {3}")
    @MethodSource
    void editControl(final Persona persona, final UUID operative, final String name, final boolean expected) {
        Page page = open(persona, DESKTOP, OPERATIVE + operative);

        // The known entry first: the page is the one of the operative, so an absent control is not an empty page.
        LayoutRules.assertVisible(page.locator("dl.dcis-facts").getByText(name));
        Locator edit = page.locator("a[href$='" + OPERATIVE + operative + "/edit']");
        if (expected) {
            LayoutRules.assertVisible(edit);
        } else {
            LayoutRules.assertAbsent(edit);
        }
    }

    static Stream<Arguments> allOperativesOfTheFaction() {
        return Stream.of(DcisPersonas.ANONYMOUS, DcisPersonas.HANDLER_A, DcisPersonas.HANDLER_B,
                DcisPersonas.COMMANDER, DcisPersonas.ORGA, DcisPersonas.JUDGE, DcisPersonas.ADMIN)
                .map(Arguments::of);
    }

    @ParameterizedTest(name = "{0} sees the operatives of both handlers in the list")
    @MethodSource("allOperativesOfTheFaction")
    void listShowsOwnAndForeignOperatives(final Persona persona) {
        Page page = open(persona, DESKTOP, "/operative");

        // The list is no "my operatives" page: the operative of handler B is as visible as the ones of handler A.
        // A1, A2, and B1 always sit on page 1: the search is limited to the faction and sorted by name and id, a page
        // holds 12 tiles, and the operatives with a long name (L01 to L12) sort after them. The known tiles are found
        // through the grid scope of the absence check below, so that scope exists.
        LayoutRules.assertVisible(gridTile(page, DcisUiData.OPERATIVE_A1));
        LayoutRules.assertVisible(gridTile(page, DcisUiData.OPERATIVE_A2));
        LayoutRules.assertVisible(gridTile(page, DcisUiData.OPERATIVE_B1));
        // The tiles carry no edit control, whoever looks. A tile is an anchor itself and anchors do not nest, so the
        // check covers the whole tile grid and not "a.dcis-tile a".
        LayoutRules.assertAbsent(page.locator(EDIT_LINKS_IN_THE_GRID));
    }

    @Test
    void theEditLinkOfTheGridCheckCanBeFound() {
        // The same kind of locator, over the whole content, finds the edit link on the detail page of the own
        // operative: the absence check of the list is not vacuous.
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, OPERATIVE + DcisUiData.OPERATIVE_A1);

        LayoutRules.assertVisible(page.locator("#dcis-main a[href$='/edit']"));
    }

    static Stream<Arguments> hiddenHandlerProfile() {
        return Stream.of(
                // Not publicly visible: only the owner, judges, and admins see it.
                Arguments.of(DcisPersonas.ANONYMOUS, false),
                Arguments.of(DcisPersonas.HANDLER_A, false),
                Arguments.of(DcisPersonas.COMMANDER, false),
                // ORGA has no rights on the user profiles of other users (_data-objects-user-profiles.adoc).
                Arguments.of(DcisPersonas.ORGA, false),
                Arguments.of(DcisPersonas.HANDLER_B, true),
                Arguments.of(DcisPersonas.JUDGE, true),
                Arguments.of(DcisPersonas.ADMIN, true));
    }

    @ParameterizedTest(name = "{0}: profile of handler B listed = {1}")
    @MethodSource
    void hiddenHandlerProfile(final Persona persona, final boolean expected) {
        Page page = open(persona, DESKTOP, PROFILES);

        // The list is paged and shared with the profiles of the other tests: look at every page. The publicly visible
        // profile of handler A is the known entry of the list; the profile of handler B follows it by name.
        AtomicBoolean knownSeen = new AtomicBoolean();
        AtomicBoolean hiddenSeen = new AtomicBoolean();
        walkListPages(page, PROFILES, PROFILE_ROWS, current -> {
            Locator known = profileLink(current, DcisUiData.PROFILE_HANDLER_A);
            Locator hidden = profileLink(current, DcisUiData.PROFILE_HANDLER_B);
            if (known.count() > 0) {
                LayoutRules.assertVisible(known);
                knownSeen.set(true);
            }
            if (!expected) {
                LayoutRules.assertAbsent(hidden);
            } else if (hidden.count() > 0) {
                LayoutRules.assertVisible(hidden);
                hiddenSeen.set(true);
            }
            return true;
        });
        assertThat(knownSeen.get()).as("the profile of handler A is listed").isTrue();
        assertThat(hiddenSeen.get()).as("the profile of handler B is listed").isEqualTo(expected);
    }

    static Stream<Arguments> profileEditControl() {
        return Stream.of(
                Arguments.of(DcisPersonas.HANDLER_A, true),
                Arguments.of(DcisPersonas.JUDGE, true),
                Arguments.of(DcisPersonas.ADMIN, true),
                Arguments.of(DcisPersonas.HANDLER_B, false),
                Arguments.of(DcisPersonas.COMMANDER, false),
                Arguments.of(DcisPersonas.ORGA, false),
                Arguments.of(DcisPersonas.ANONYMOUS, false));
    }

    @ParameterizedTest(name = "{0}: edit control of the profile of handler A shown = {1}")
    @MethodSource
    void profileEditControl(final Persona persona, final boolean expected) {
        Page page = open(persona, DESKTOP, PROFILES);

        // The list is paged and shared with the profiles of the other tests: the page of the profile of handler A, the
        // known entry, also holds its edit control.
        walkListPages(page, PROFILES, PROFILE_ROWS,
                current -> profileLink(current, DcisUiData.PROFILE_HANDLER_A).count() == 0);
        LayoutRules.assertVisible(profileLink(page, DcisUiData.PROFILE_HANDLER_A));
        Locator edit = page.locator("a[href$='" + PROFILE + DcisUiData.PROFILE_HANDLER_A + "/edit']");
        if (expected) {
            LayoutRules.assertVisible(edit);
        } else {
            LayoutRules.assertAbsent(edit);
        }
    }

    private static Locator gridTile(final Page page, final UUID operative) {
        return page.locator(TILE_GRID + " a.dcis-tile[href$='" + OPERATIVE + operative + "']");
    }

    private static Locator profileLink(final Page page, final UUID profile) {
        return page.locator("a[href$='" + PROFILE + profile + "']");
    }
}
