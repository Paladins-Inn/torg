/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The select helper on a fixture page with two native selects and two selects that Tom Select enhances.
 */
@UiTest
class UiSelectsTest {
    private static final String NATIVE_SINGLE = "#native-single";
    private static final String NATIVE_MULTIPLE = "#native-multiple";
    private static final String SEARCHABLE_SINGLE = "#searchable-single";
    private static final String SEARCHABLE_MULTIPLE = "#searchable-multiple";

    private static FixtureServer server;
    private BrowserContext context;
    private Page page;

    @BeforeAll
    static void startServer() {
        server = new FixtureServer();
    }

    @AfterAll
    static void stopServer() {
        server.close();
    }

    @BeforeEach
    void openFixture() {
        context = UiBrowser.shared().newContext(UiDevice.DESKTOP);
        page = context.newPage();
        page.navigate(server.url("selects.html"));
    }

    @AfterEach
    void closeContext() {
        context.close();
    }

    @Test
    void nativeSelectsAreNotSearchable() {
        assertThat(UiSelects.isSearchable(page.locator(NATIVE_SINGLE))).isFalse();
        assertThatCode(() -> UiSelects.assertNative(page.locator(NATIVE_MULTIPLE))).doesNotThrowAnyException();
    }

    @Test
    void enhancedSelectsAreSearchable() {
        assertThat(UiSelects.isSearchable(page.locator(SEARCHABLE_SINGLE))).isTrue();
        assertThatCode(() -> UiSelects.assertSearchable(page.locator(SEARCHABLE_MULTIPLE)))
                .doesNotThrowAnyException();
    }

    @Test
    void aNativeSelectFailsTheSearchableRule() {
        assertThatThrownBy(() -> UiSelects.assertSearchable(page.locator(NATIVE_SINGLE)))
                .isInstanceOf(AssertionError.class);
    }

    @Test
    void anEnhancedSelectFailsTheNativeRule() {
        assertThatThrownBy(() -> UiSelects.assertNative(page.locator(SEARCHABLE_SINGLE)))
                .isInstanceOf(AssertionError.class);
    }

    @Test
    void chooseSelectsTheOptionOfANativeSelect() {
        Locator select = page.locator(NATIVE_SINGLE);

        UiSelects.choose(select, "Colour 03");

        assertThat(UiSelects.chosenLabels(select)).containsExactly("Colour 03");
        assertThat(UiSelects.chosenValues(select)).containsExactly("colour-03");
    }

    @Test
    void chooseAddsToTheChosenOptionsOfANativeMultipleSelect() {
        Locator select = page.locator(NATIVE_MULTIPLE);

        UiSelects.choose(select, "Colour 02");
        UiSelects.choose(select, "Colour 05");

        assertThat(UiSelects.chosenLabels(select)).containsExactly("Colour 02", "Colour 05");
    }

    @Test
    void chooseSearchesAndPicksTheOptionOfAnEnhancedSelect() {
        Locator select = page.locator(SEARCHABLE_SINGLE);

        UiSelects.choose(select, "Harbour 12");

        assertThat(UiSelects.chosenValues(select)).containsExactly("harbour-12");
        // The control shows the choice, not only the hidden select.
        assertThat(page.locator(SEARCHABLE_SINGLE + " + .ts-wrapper .ts-control .item")).hasText("Harbour 12");
    }

    @Test
    void chooseAddsToTheChosenOptionsOfAnEnhancedMultipleSelect() {
        Locator select = page.locator(SEARCHABLE_MULTIPLE);

        UiSelects.choose(select, "Harbour 21");
        UiSelects.choose(select, "Harbour 02");

        assertThat(UiSelects.chosenLabels(select)).containsExactlyInAnyOrder("Harbour 21", "Harbour 02");
    }

    @Test
    void searchOffersOnlyTheMatchingOptions() {
        Locator options = UiSelects.search(page.locator(SEARCHABLE_SINGLE), "Harbour 1");

        // Harbour 01, 10 to 19, and 21 contain the token "1".
        assertThat(options).hasCount(12);
    }

    @Test
    void searchIgnoresSpacesAroundTheText() {
        Locator options = UiSelects.search(page.locator(SEARCHABLE_SINGLE), "  Harbour 07  ");

        assertThat(options).hasCount(1);
    }

    @Test
    void searchOfferingNothingYieldsNoOption() {
        Locator options = UiSelects.search(page.locator(SEARCHABLE_SINGLE), "Lighthouse");

        assertThat(options).hasCount(0);
    }

    @Test
    void aNativeSelectCannotBeSearched() {
        assertThatThrownBy(() -> UiSelects.search(page.locator(NATIVE_SINGLE), "Colour"))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("not searchable");
    }

    @Test
    void chooseWaitsForASelectThatIsEnhancedAMomentLater() {
        Locator select = page.locator("#late-searchable");

        UiSelects.choose(select, "Harbour 05");

        assertThat(UiSelects.chosenValues(select)).containsExactly("harbour-05");
        assertThat(page.locator("#late-searchable + .ts-wrapper .ts-control .item")).hasText("Harbour 05");
    }
}
