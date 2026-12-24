/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.chart;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Renders a pie chart as server-generated SVG (to-do 53, D9): no library and no script. The chart is an image for
 * assistive technology ({@code role="img"} with {@code <title>} and {@code <desc>}); the description names every slice
 * with its count and its percentage. Every slice carries its percentage and its count as visible text outside the pie,
 * and a pattern in addition to its colour, so the slices stay apart without colour vision and in print. The colours are
 * one blue ramp from light to dark, because the success levels are ordered (dataviz method: ordinal ramp, validated);
 * the pattern of a level is the same in every chart. Slices with the count {@code 0} are left out; a chart without any
 * count shows an empty ring with a text. All texts are escaped, so the result is safe to embed unescaped.
 *
 * <p>Immutable and free of state: one instance serves every request.</p>
 */
public final class PieChart {
    /** The width of the drawing. */
    static final int WIDTH = 600;
    /** The height of the drawing. */
    static final int HEIGHT = 300;
    /** The radius of the pie. */
    static final double RADIUS = 105;
    private static final double CENTER_X = WIDTH / 2.0;
    private static final double CENTER_Y = HEIGHT / 2.0;
    /** The initial capacity of the SVG text. */
    private static final int CAPACITY = 2048;
    /** The distance of the start of the leader line from the centre, inside the slice. */
    private static final double LEADER_START = RADIUS - 6;
    /** The distance of the end of the leader line from the centre. */
    private static final double LEADER = RADIUS + 10;
    /** The distance of a label from the centre. */
    private static final double LABEL = RADIUS + 16;
    private static final double FULL_CIRCLE = 2 * Math.PI;
    private static final double HALF_CIRCLE = Math.PI;
    /** The ink of the labels: the text colour of the DCIS theme. */
    private static final String INK = "#231c10";
    /** The surface: a 2 px gap between the slices. */
    private static final String SURFACE = "#fcfcfb";

    /**
     * The look of a slice: its colour and its pattern.
     *
     * @param colour  the fill colour (hex).
     * @param pattern the SVG markup of the marks of the pattern on a tile of 8 by 8 units.
     */
    public record Style(String colour, String pattern) {
        /** Light end of the ramp; dark diagonal lines. */
        public static final Style LEVEL_1 = new Style("#86b6ef",
                "<path d=\"M-1,1 l2,-2 M0,8 l8,-8 M7,9 l2,-2\" stroke=\"#0d366b\" stroke-width=\"1.5\"/>");
        /** Second step; white dots. */
        public static final Style LEVEL_2 = new Style("#3987e5",
                "<circle cx=\"4\" cy=\"4\" r=\"1.6\" fill=\"#ffffff\"/>");
        /** Third step; white horizontal lines. */
        public static final Style LEVEL_3 = new Style("#1c5cab",
                "<path d=\"M0,4 h8\" stroke=\"#ffffff\" stroke-width=\"1.5\"/>");
        /** Dark end of the ramp; white cross-hatching. */
        public static final Style LEVEL_4 = new Style("#0d366b",
                "<path d=\"M0,0 l8,8 M8,0 l-8,8\" stroke=\"#ffffff\" stroke-width=\"1.2\"/>");
    }

    /**
     * One slice of the pie.
     *
     * @param key   the language neutral key, for example {@code good}; it names the pattern in the SVG.
     * @param label the localised label, for example {@code Good success}.
     * @param count the count; {@code 0} leaves the slice out.
     * @param style the colour and the pattern.
     */
    public record Slice(String key, String label, long count, Style style) {
        /**
         * Validates the slice.
         *
         * @param key   the key.
         * @param label the label.
         * @param count the count.
         * @param style the style.
         */
        public Slice {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(style, "style");
            if (count < 0) {
                throw new IllegalArgumentException("A slice needs a count of 0 or more. count=" + count);
            }
        }
    }

    /**
     * The texts of a chart.
     *
     * @param id    the HTML id of the chart; the ids of title, description, and patterns derive from it.
     * @param title the title, for example {@code Results of the debriefs}.
     * @param empty the text of a chart without any count.
     */
    public record Texts(String id, String title, String empty) {
    }

    /**
     * @param texts  the texts of the chart.
     * @param slices the slices in their order, clockwise from twelve o'clock.
     * @param locale the language of the numbers.
     * @return the SVG element.
     */
    public String render(final Texts texts, final List<Slice> slices, final Locale locale) {
        List<Slice> shown = slices.stream().filter(slice -> slice.count() > 0).toList();
        long total = shown.stream().mapToLong(Slice::count).sum();
        String id = texts.id();
        StringBuilder svg = new StringBuilder(CAPACITY);
        svg.append("<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"dcis-pie-chart\" id=\"").append(escape(id))
                .append("\" role=\"img\" viewBox=\"0 0 ").append(WIDTH).append(' ').append(HEIGHT)
                .append("\" aria-labelledby=\"").append(escape(id)).append("-title ").append(escape(id))
                .append("-desc\" data-total=\"").append(total).append("\">");
        svg.append("<title id=\"").append(escape(id)).append("-title\">").append(escape(texts.title()))
                .append("</title>");
        svg.append("<desc id=\"").append(escape(id)).append("-desc\">")
                .append(escape(description(texts, shown, total, locale))).append("</desc>");
        if (total == 0) {
            svg.append(emptyRing(texts.empty()));
        } else {
            svg.append(patterns(id, shown));
            svg.append(slices(id, shown, total, locale));
        }
        svg.append("</svg>");
        return svg.toString();
    }

    /**
     * @param texts  the texts of the chart.
     * @param shown  the slices with a count.
     * @param total  the total of the counts.
     * @param locale the language of the numbers.
     * @return the description: every slice with its count and percentage, or the text of an empty chart.
     */
    static String description(final Texts texts, final List<Slice> shown, final long total, final Locale locale) {
        if (total == 0) {
            return texts.empty();
        }
        List<String> parts = new ArrayList<>();
        for (Slice slice : shown) {
            parts.add(slice.label() + ": " + label(slice.count(), total, locale));
        }
        return String.join("; ", parts);
    }

    /**
     * @param count  the count of a slice.
     * @param total  the total of the counts, above {@code 0}.
     * @param locale the language of the numbers.
     * @return the visible text of a slice: the percentage and the count, for example {@code 40 % (2)}.
     */
    public static String label(final long count, final long total, final Locale locale) {
        NumberFormat percent = NumberFormat.getPercentInstance(locale);
        percent.setMaximumFractionDigits(0);
        return percent.format((double) count / total) + " (" + NumberFormat.getIntegerInstance(locale).format(count)
                + ")";
    }

    private static String emptyRing(final String text) {
        return "<circle cx=\"" + number(CENTER_X) + "\" cy=\"" + number(CENTER_Y) + "\" r=\"" + number(RADIUS)
                + "\" fill=\"none\" stroke=\"" + INK + "\" stroke-width=\"2\" stroke-dasharray=\"6 4\"/>"
                + "<text x=\"" + number(CENTER_X) + "\" y=\"" + number(CENTER_Y)
                + "\" text-anchor=\"middle\" dominant-baseline=\"middle\" font-size=\"14\" fill=\"" + INK + "\">"
                + escape(text) + "</text>";
    }

    private static String patterns(final String id, final List<Slice> shown) {
        StringBuilder defs = new StringBuilder("<defs>");
        for (Slice slice : shown) {
            defs.append("<pattern id=\"").append(escape(patternId(id, slice)))
                    .append("\" patternUnits=\"userSpaceOnUse\" width=\"8\" height=\"8\">")
                    .append("<rect width=\"8\" height=\"8\" fill=\"").append(slice.style().colour()).append("\"/>")
                    .append(slice.style().pattern()).append("</pattern>");
        }
        return defs.append("</defs>").toString();
    }

    private static String slices(final String id, final List<Slice> shown, final long total, final Locale locale) {
        StringBuilder marks = new StringBuilder();
        StringBuilder labels = new StringBuilder();
        double start = 0;
        for (Slice slice : shown) {
            double sweep = FULL_CIRCLE * slice.count() / total;
            String fill = "url(#" + escape(patternId(id, slice)) + ")";
            marks.append("<g class=\"dcis-pie-slice\" data-key=\"").append(escape(slice.key()))
                    .append("\" data-count=\"").append(slice.count()).append("\">");
            if (shown.size() == 1) {
                marks.append("<circle cx=\"").append(number(CENTER_X)).append("\" cy=\"").append(number(CENTER_Y))
                        .append("\" r=\"").append(number(RADIUS)).append("\" fill=\"").append(fill).append("\"/>");
            } else {
                marks.append("<path d=\"").append(arc(start, sweep)).append("\" fill=\"").append(fill)
                        .append("\" stroke=\"").append(SURFACE).append("\" stroke-width=\"2\"/>");
            }
            marks.append("</g>");
            labels.append(label(start + sweep / 2, slice, label(slice.count(), total, locale)));
            start += sweep;
        }
        return marks.append(labels).toString();
    }

    /** The path of a slice from the angle {@code start} over {@code sweep}, clockwise from twelve o'clock. */
    private static String arc(final double start, final double sweep) {
        double end = start + sweep;
        return "M" + number(CENTER_X) + "," + number(CENTER_Y)
                + " L" + number(x(start, RADIUS)) + "," + number(y(start, RADIUS))
                + " A" + number(RADIUS) + "," + number(RADIUS) + " 0 " + (sweep > HALF_CIRCLE ? 1 : 0) + " 1 "
                + number(x(end, RADIUS)) + "," + number(y(end, RADIUS)) + " Z";
    }

    /** The leader line and the text of a slice at the angle {@code middle}. */
    private static String label(final double middle, final Slice slice, final String text) {
        double x = x(middle, LABEL);
        String anchor = Math.abs(x - CENTER_X) < 1 ? "middle" : x > CENTER_X ? "start" : "end";
        return "<g class=\"dcis-pie-label\" data-key=\"" + escape(slice.key()) + "\">"
                + "<line x1=\"" + number(x(middle, LEADER_START)) + "\" y1=\"" + number(y(middle, LEADER_START))
                + "\" x2=\"" + number(x(middle, LEADER)) + "\" y2=\"" + number(y(middle, LEADER))
                + "\" stroke=\"" + INK + "\" stroke-width=\"1\"/>"
                + "<text x=\"" + number(x) + "\" y=\"" + number(y(middle, LABEL))
                + "\" text-anchor=\"" + anchor + "\" dominant-baseline=\"middle\" font-size=\"13\" fill=\"" + INK
                + "\"><tspan x=\"" + number(x) + "\" dy=\"-0.6em\">" + escape(slice.label()) + "</tspan>"
                + "<tspan x=\"" + number(x) + "\" dy=\"1.2em\" font-weight=\"bold\">" + escape(text)
                + "</tspan></text></g>";
    }

    private static String patternId(final String id, final Slice slice) {
        return id + "-pattern-" + slice.key();
    }

    private static double x(final double angle, final double radius) {
        return CENTER_X + radius * Math.sin(angle);
    }

    private static double y(final double angle, final double radius) {
        return CENTER_Y - radius * Math.cos(angle);
    }

    private static String number(final double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    /**
     * @param text a text.
     * @return the text with the XML special characters escaped.
     */
    static String escape(final String text) {
        StringBuilder result = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            switch (c) {
                case '&' -> result.append("&amp;");
                case '<' -> result.append("&lt;");
                case '>' -> result.append("&gt;");
                case '"' -> result.append("&quot;");
                case '\'' -> result.append("&#39;");
                default -> result.append(c);
            }
        }
        return result.toString();
    }
}
