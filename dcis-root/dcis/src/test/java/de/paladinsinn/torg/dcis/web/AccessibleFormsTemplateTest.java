/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.AssignOwnerView;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.MissionTileView;
import de.paladinsinn.torg.dcis.web.model.NoteTile;
import de.paladinsinn.torg.dcis.web.model.Notice;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.Paging;
import de.paladinsinn.torg.dcis.web.model.RelatedTileView;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The accessible markup of the DCIS forms and swapped regions (concept {@code accessability.adoc}): the shared error
 * summary with focus and links, the "Error:" title, the required mark (A11Y-16), the toast with the login that stays
 * (A11Y-15), the in-place template of a failed request (A11Y-19), the ids of the controls that HTMX swaps (A11Y-18),
 * and the related tile that announces itself instead of being a live region (A11Y-20).
 */
class AccessibleFormsTemplateTest {
    private final TemplateEngine engine = TemplateEngine.createPrecompiled(ContentType.Html);
    private final MessageLocalizer t = TestLocalizer.create();

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    private Frame frame(final Notice notice, final boolean signedIn) {
        return new Frame(t, "/ctx", "invented-order", new Brand("DCIS", null), List.of(), List.of(), signedIn,
                false, signedIn ? "judge" : null, null, "/ctx/operative", List.of(), notice);
    }

    private String render(final String template, final Map<String, Object> parameters) {
        StringOutput output = new StringOutput();
        engine.render(template, parameters, output);
        return output.toString();
    }

    private String owner(final List<String> errors, final String ownerError) {
        return render("dcis/pages/assignOwner.jte", Map.of("view", new AssignOwnerView(frame(null, true), "id-1",
                "SYN Operative", "/ctx/operative/id-1/owner", "/ctx/operative/id-1",
                List.of(new Option("", "Please choose", true)), "", errors, ownerError)));
    }

    @Test
    void aRefusedFormFocusesItsSummaryLinksTheFieldAndSaysErrorInTheTitle() {
        String html = owner(List.of("Choose a handler.", "The operative changed."), "Choose a handler.");

        assertThat(html).contains("<title>Error: ")
                .contains("<div class=\"alert alert-danger dcis-error-summary\" role=\"alert\" id=\"dcis-errors\""
                        + " tabindex=\"-1\" autofocus>")
                .contains("<a class=\"alert-link\" href=\"#f-owner\" data-dcis-error-field=\"f-owner\">Choose a"
                        + " handler.</a>")
                .contains("<li>The operative changed.</li>")
                .contains("aria-invalid=\"true\"")
                .contains("<span class=\"dcis-required\" aria-hidden=\"true\">(required)</span>");
    }

    @Test
    void aFormWithoutErrorsHasNoSummaryAndAPlainTitle() {
        String html = owner(List.of(), null);

        assertThat(html).doesNotContain("<title>Error:").doesNotContain("dcis-error-summary")
                .contains("(required)");
    }

    @Test
    void aSummaryWithoutHeadingListsOnlyTheMessages() {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("errors", List.of("Not registered."));
        parameters.put("t", t);
        parameters.put("heading", "");
        String html = render("dcis/fragments/errors.jte", parameters);

        assertThat(html).contains("<li>Not registered.</li>").doesNotContain("<strong>");
        assertThat(render("dcis/fragments/errors.jte", Map.of("errors", List.of(), "t", t))).isBlank();
    }

    @Test
    void theToastWithTheLoginStaysAndTheLayoutCarriesTheToastOfAFailedRequest() {
        String anonymous = render("dcis/pages/error.jte", Map.of("view", new ErrorView(frame(Notice.LOGIN_REQUIRED,
                false), "error.forbidden.title", "error.forbidden.text", "/ctx/")));
        String signedIn = render("dcis/pages/error.jte", Map.of("view", new ErrorView(frame(Notice.LOGIN_REQUIRED,
                true), "error.forbidden.title", "error.forbidden.text", "/ctx/")));

        assertThat(anonymous).contains("data-bs-autohide=\"false\"").contains("data-bs-delay=\"0\"")
                .contains("<template data-dcis-toast-template=\"request-failed\">")
                .contains("<template data-dcis-mark-template=\"request-failed\">Not updated: the request did not"
                        + " succeed.</template>")
                .contains("The request did not succeed. Please try again.");
        // Without the link the hint closes itself again.
        assertThat(signedIn).contains("data-bs-autohide=\"true\"").contains("data-bs-delay=\"6000\"");
    }

    @Test
    void thePagerAndTheViewToggleOfAnHtmxListHaveIdsDerivedFromTheTarget() {
        Paging paging = Paging.of(2, 3, 50, number -> "/ctx/notes?page=" + number);

        String swapped = render("dcis/fragments/paging.jte", Map.of("paging", paging, "t", t,
                "hxTarget", "#dcis-results"));
        String plain = render("dcis/fragments/paging.jte", Map.of("paging", paging, "t", t));
        String toggle = render("dcis/fragments/viewToggle.jte", Map.of("t", t, "calendar", false,
                "listUrl", "/ctx/briefings", "calendarUrl", "/ctx/briefings/calendar", "hxTarget", "#dcis-home"));
        String plainToggle = render("dcis/fragments/viewToggle.jte", Map.of("t", t, "calendar", true,
                "listUrl", "/ctx/briefings", "calendarUrl", "/ctx/briefings/calendar"));

        assertThat(swapped).contains("id=\"dcis-results-pager-previous\"", "id=\"dcis-results-pager-next\"",
                "id=\"dcis-results-pager-page-2\"");
        assertThat(plain).doesNotContain("-pager-");
        assertThat(toggle).contains("id=\"dcis-home-view-list\"", "id=\"dcis-home-view-calendar\"");
        assertThat(plainToggle).doesNotContain("id=\"");
    }

    @Test
    void theRelatedTileAnnouncesItsHeadingAndName() {
        MissionTileView mission = new MissionTileView("/ctx/missions/1", "SYN Mission", null, "2026-12-22", true,
                "", false, null);
        NoteTile note = new NoteTile("/ctx/notes/1", "SYN Note", List.of(), "2026-12-01", "", false, null, null);

        assertThat(render("dcis/fragments/relatedTile.jte", Map.of("related", new RelatedTileView(t, mission,
                null)))).contains("data-announce=\"Mission: SYN Mission\"");
        assertThat(render("dcis/fragments/relatedTile.jte", Map.of("related", new RelatedTileView(t, null,
                note)))).contains("data-announce=\"Answers the note to operatives: SYN Note\"");
    }
}
