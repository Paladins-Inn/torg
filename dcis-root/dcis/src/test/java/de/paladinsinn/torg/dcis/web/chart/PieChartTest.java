/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.chart;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The server-generated pie charts of the evaluation of a decision point (to-do 53, D9): labels with percentage and
 * count, accessibility attributes, patterns in addition to the colours, the empty chart, and the chart with one slice.
 * The output is parsed as XML, so every chart is well-formed.
 */
class PieChartTest {
    private static final PieChart.Texts TEXTS = new PieChart.Texts("chart-debriefs", "Results of the debriefs",
            "No results yet");
    private final PieChart chart = new PieChart();

    private static Document parse(final String svg) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder().parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
    }

    private static List<String> texts(final Document svg, final String tag) {
        NodeList nodes = svg.getElementsByTagName(tag);
        List<String> result = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            result.add(nodes.item(i).getTextContent());
        }
        return result;
    }

    @Test
    void everySliceShowsItsPercentageAndItsCount() throws Exception {
        String svg = chart.render(TEXTS, List.of(
                new PieChart.Slice("success", "Success", 2, PieChart.Style.LEVEL_2),
                new PieChart.Slice("good", "Good", 1, PieChart.Style.LEVEL_3),
                new PieChart.Slice("outstanding", "Outstanding", 1, PieChart.Style.LEVEL_4)), Locale.UK);

        Document document = parse(svg);
        assertThat(document.getElementsByTagName("path").getLength()).as("three slices plus the pattern marks")
                .isGreaterThanOrEqualTo(3);
        assertThat(texts(document, "text")).containsExactly("Success50% (2)", "Good25% (1)", "Outstanding25% (1)");
        assertThat(document.getDocumentElement().getAttribute("data-total")).isEqualTo("4");
        assertThat(svg).contains("data-key=\"success\" data-count=\"2\"");
        assertThat(svg).doesNotContain("<circle cx=\"300.00\" cy=\"150.00\" r=\"105.00\"");
    }

    @Test
    void theChartIsAnImageWithTitleAndDescription() throws Exception {
        Document document = parse(chart.render(TEXTS, List.of(
                new PieChart.Slice("failed", "Failed", 1, PieChart.Style.LEVEL_1),
                new PieChart.Slice("good", "Good", 3, PieChart.Style.LEVEL_3)), Locale.UK));

        Element root = document.getDocumentElement();
        assertThat(root.getAttribute("role")).isEqualTo("img");
        assertThat(root.getAttribute("id")).isEqualTo("chart-debriefs");
        assertThat(root.getAttribute("aria-labelledby")).isEqualTo("chart-debriefs-title chart-debriefs-desc");
        assertThat(texts(document, "title")).containsExactly("Results of the debriefs");
        assertThat(texts(document, "desc")).containsExactly("Failed: 25% (1); Good: 75% (3)");
        assertThat(((Element) document.getElementsByTagName("title").item(0)).getAttribute("id"))
                .isEqualTo("chart-debriefs-title");
    }

    @Test
    void everySliceHasAPatternOfItsLevel() throws Exception {
        String svg = chart.render(TEXTS, List.of(
                new PieChart.Slice("failed", "Failed", 1, PieChart.Style.LEVEL_1),
                new PieChart.Slice("success", "Success", 1, PieChart.Style.LEVEL_2),
                new PieChart.Slice("good", "Good", 1, PieChart.Style.LEVEL_3),
                new PieChart.Slice("outstanding", "Outstanding", 1, PieChart.Style.LEVEL_4)), Locale.UK);

        Document document = parse(svg);
        assertThat(document.getElementsByTagName("pattern").getLength()).isEqualTo(4);
        for (String key : List.of("failed", "success", "good", "outstanding")) {
            assertThat(svg).contains("<pattern id=\"chart-debriefs-pattern-" + key + "\"")
                    .contains("fill=\"url(#chart-debriefs-pattern-" + key + ")\"");
        }
        assertThat(svg).contains(PieChart.Style.LEVEL_1.colour(), PieChart.Style.LEVEL_4.colour());
    }

    @Test
    void slicesWithoutCountAreLeftOutAndALargeSliceUsesTheLongArc() throws Exception {
        String svg = chart.render(TEXTS, List.of(
                new PieChart.Slice("failed", "Failed", 0, PieChart.Style.LEVEL_1),
                new PieChart.Slice("success", "Success", 3, PieChart.Style.LEVEL_2),
                new PieChart.Slice("good", "Good", 1, PieChart.Style.LEVEL_3)), Locale.GERMANY);

        Document document = parse(svg);
        assertThat(texts(document, "text")).containsExactly("Success75\u00a0% (3)", "Good25\u00a0% (1)");
        assertThat(svg).doesNotContain("pattern-failed").contains(" 0 1 1 ").contains(" 0 0 1 ");
    }

    @Test
    void aSingleSliceIsAFullCircle() throws Exception {
        String svg = chart.render(TEXTS, List.of(
                new PieChart.Slice("failed", "Failed", 0, PieChart.Style.LEVEL_1),
                new PieChart.Slice("good", "Good", 7, PieChart.Style.LEVEL_3)), Locale.UK);

        Document document = parse(svg);
        assertThat(texts(document, "text")).containsExactly("Good100% (7)");
        assertThat(svg).contains("<circle cx=\"300.00\" cy=\"150.00\" r=\"105.00\" fill=\"url(#chart-debriefs-pattern-good)\"/>");
        assertThat(texts(document, "desc")).containsExactly("Good: 100% (7)");
    }

    @Test
    void aChartWithoutCountsShowsAnEmptyRingWithItsText() throws Exception {
        String svg = chart.render(TEXTS, List.of(new PieChart.Slice("good", "Good", 0, PieChart.Style.LEVEL_3)),
                Locale.UK);

        Document document = parse(svg);
        assertThat(document.getElementsByTagName("pattern").getLength()).isZero();
        assertThat(texts(document, "text")).containsExactly("No results yet");
        assertThat(texts(document, "desc")).containsExactly("No results yet");
        assertThat(document.getDocumentElement().getAttribute("data-total")).isEqualTo("0");
        assertThat(chart.render(TEXTS, List.of(), Locale.UK)).contains("stroke-dasharray");
    }

    @Test
    void labelsOnTheLeftTheRightAndTheMiddleAreAnchoredAccordingly() {
        // One slice of a half: the label of the first half sits right, the second left.
        String halves = chart.render(TEXTS, List.of(
                new PieChart.Slice("success", "Success", 1, PieChart.Style.LEVEL_2),
                new PieChart.Slice("good", "Good", 1, PieChart.Style.LEVEL_3)), Locale.UK);
        assertThat(halves).contains("text-anchor=\"start\"").contains("text-anchor=\"end\"");

        // A quarter, a half, and a quarter: the middle of the half lies at the bottom, in the middle.
        String quarters = chart.render(TEXTS, List.of(
                new PieChart.Slice("a", "A", 1, PieChart.Style.LEVEL_1),
                new PieChart.Slice("b", "B", 2, PieChart.Style.LEVEL_2),
                new PieChart.Slice("c", "C", 1, PieChart.Style.LEVEL_3)), Locale.UK);
        assertThat(quarters).contains("text-anchor=\"middle\"");
    }

    @Test
    void textsAreEscaped() throws Exception {
        String svg = chart.render(new PieChart.Texts("c\"1", "<b>Title</b> & 'more'", "none"), List.of(
                new PieChart.Slice("x", "<script>alert(1)</script>", 1, PieChart.Style.LEVEL_1),
                new PieChart.Slice("y", "Y", 1, PieChart.Style.LEVEL_2)), Locale.UK);

        assertThat(svg).doesNotContain("<script>").doesNotContain("<b>")
                .contains("&lt;b&gt;Title&lt;/b&gt; &amp; &#39;more&#39;").contains("id=\"c&quot;1\"");
        assertThat(texts(parse(svg), "title")).containsExactly("<b>Title</b> & 'more'");
    }

    @Test
    void theLabelOfASliceIsPercentageAndCount() {
        assertThat(PieChart.label(1, 3, Locale.UK)).isEqualTo("33% (1)");
        assertThat(PieChart.label(1200, 1200, Locale.GERMANY)).isEqualTo("100\u00a0% (1.200)");
    }

    @Test
    void aSliceNeedsKeyLabelStyleAndACountOfZeroOrMore() {
        assertThatIllegalArgumentException().isThrownBy(() -> new PieChart.Slice("a", "A", -1, PieChart.Style.LEVEL_1));
        assertThatNullPointerException().isThrownBy(() -> new PieChart.Slice(null, "A", 1, PieChart.Style.LEVEL_1));
        assertThatNullPointerException().isThrownBy(() -> new PieChart.Slice("a", null, 1, PieChart.Style.LEVEL_1));
        assertThatNullPointerException().isThrownBy(() -> new PieChart.Slice("a", "A", 1, null));
    }
}
