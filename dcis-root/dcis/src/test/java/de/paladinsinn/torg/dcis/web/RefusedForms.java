/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** What every refused form of the DCIS shows (concept accessability.adoc, A11Y-16). */
final class RefusedForms {
    private RefusedForms() {
    }

    /**
     * Checks the title, the focus, and every entry of the error summary: it links to its field, the field (or each
     * input of a group) is marked with {@code aria-invalid}, and {@code aria-describedby} names an element with the
     * error text.
     *
     * @param html the page.
     * @return the ids of the fields that the summary links to.
     */
    static List<String> fields(final String html) {
        Document page = Jsoup.parse(html);
        assertThat(page.title()).startsWith("Error:");
        Element summary = page.selectFirst(".dcis-error-summary");
        assertThat(summary).as("error summary").isNotNull();
        assertThat(summary.hasAttr("autofocus")).isTrue();
        assertThat(summary.attr("tabindex")).isEqualTo("-1");
        List<String> ids = new ArrayList<>();
        for (Element entry : summary.select("li")) {
            Element link = entry.selectFirst("a");
            assertThat(link).as(entry.text()).isNotNull();
            String id = link.attr("data-dcis-error-field");
            assertThat(link.attr("href")).isEqualTo("#" + id);
            check(page, id, entry.text());
            ids.add(id);
        }
        return ids;
    }

    private static void check(final Document page, final String id, final String message) {
        Element field = page.getElementById(id);
        assertThat(field).as(id).isNotNull();
        List<Element> inputs = "fieldset".equals(field.tagName())
                ? field.select("input:not([type=hidden]), select") : List.of(field);
        assertThat(inputs).as(id).isNotEmpty();
        for (Element input : inputs) {
            assertThat(input.attr("aria-invalid")).as(id).isEqualTo("true");
            assertThat(Arrays.stream(input.attr("aria-describedby").split(" ")).map(page::getElementById))
                    .as(id + " is described by its error").doesNotContainNull()
                    .anyMatch(text -> text.text().contains(message));
        }
    }
}
