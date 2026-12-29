/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FormView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ListView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Option;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Paging;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Row;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static de.paladinsinn.torg.core.security.web.WebFixtures.EN;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The accessibility of the shared profile pages (ADR-064, concept {@code accessability.adoc}): the result list is no
 * live region and names the number of profiles found for the live region of the application (A11Y-20), the pager
 * links have ids derived from the HTMX target (A11Y-18), the error summary takes the focus, and the name and the time
 * zone show that they are required (A11Y-16).
 */
class UserProfileAccessibilityTest {
    private static final Paging MIDDLE = new Paging(2, 3, 50, "/up?page=1", "/up?page=3");
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-user-profile-a11y-test-classes"), ContentType.Html,
                UserProfileAccessibilityTest.class.getClassLoader());
    }

    private static String render(final String template, final Map<String, Object> parameters) {
        var output = new StringOutput();
        engine.render(template, parameters, output);
        return output.toString();
    }

    @Test
    void theResultListIsNoLiveRegionAndNamesTheNumberFound() {
        var view = new ListView("/up", "", List.of(), false, false, false,
                List.of(new Row("1", "Jane", "jane", List.of(), "Active", "/up/1", List.of())), MIDDLE, false);

        var html = render("torg/user-profile/results.jte", Map.of("view", view, "t", EN));

        assertThat(html).contains("<div id=\"torg-up-results\" data-announce=\"50 user profiles found\">")
                .doesNotContain("aria-live");
    }

    @Test
    void thePagerLinksOfAnHtmxListHaveIdsDerivedFromTheTarget() {
        var swapped = render("torg/user-profile/pager.jte",
                Map.of("paging", MIDDLE, "hxTarget", "#torg-up-results", "t", EN));
        var plain = render("torg/user-profile/pager.jte", Map.of("paging", MIDDLE, "t", EN));

        assertThat(swapped).contains("id=\"torg-up-results-previous\"", "id=\"torg-up-results-next\"");
        assertThat(plain).doesNotContain("id=\"");
    }

    @Test
    void theErrorSummaryTakesTheFocusAndRequiredFieldsAreMarked() {
        var view = new FormView("id-1", "/up/1/edit", "/up/1", 3L, "", 255, true, true,
                List.of(new Option("UTC", "UTC (+00:00)", true)), false, List.of(), List.of("Name is required."),
                null);

        var html = render("torg/user-profile/form.jte", Map.of("view", view, "t", EN));

        assertThat(html).contains("id=\"torg-up-errors\" tabindex=\"-1\" autofocus");
        assertThat(html.split("aria-hidden=\"true\">\\(required\\)</span>", -1)).hasSize(3);
    }
}
