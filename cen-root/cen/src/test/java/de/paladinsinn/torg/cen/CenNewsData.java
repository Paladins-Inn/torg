/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen;

import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

/**
 * Synthetic news of the main page of {@code delphi-council} for the web and UI tests (concept {@code testing.adoc}):
 * four released decision points with a title image (the latest is the lead article, the others fill the row of three),
 * one released article of each section kind, two published source objects with drafts for the news ticker, and two
 * images: the image of the articles and a foreign image that no article attaches. The text of the lead article holds
 * Markdown with a script, an image of the article, the foreign image, and a link to the DCIS, so the tests see the
 * sanitising. The lead article has an English and a German variant; all others only English.
 *
 * <p>The data is inserted before the first test of a class and removed after its last test, because the PostgreSQL
 * container is shared with the other integration tests, which expect the known data of {@code cen-data-test}. All ids
 * start with {@value #ID_PREFIX}.</p>
 */
public final class CenNewsData {
    /** The prefix of the ids of this data. */
    public static final String ID_PREFIX = "5e000000-";
    /** The faction of the data. */
    public static final String FACTION = "delphi-council";
    /** The image of the articles. */
    public static final UUID IMAGE = id(0x1, 1);
    /** An image that no article attaches. */
    public static final UUID FOREIGN_IMAGE = id(0x1, 2);
    /** The latest decision point: the lead article. */
    public static final UUID LEAD = article(4);
    /** The headline of the lead article in English. */
    public static final String LEAD_TITLE = "SYN-NEWS Lead Headline";
    /** The headline of the lead article in German. */
    public static final String LEAD_TITLE_DE = "SYN-NEWS Leitartikel";
    /** The headline of the oldest decision point of the row. */
    public static final String ROW_TITLE = "SYN-NEWS Decision Point 1";
    /** The name of the published mission in the ticker. */
    public static final String TICKER_MISSION = "SYN-NEWS Ticker Mission";
    /** The name of the note to operatives in the ticker. */
    public static final String TICKER_NOTE = "SYN-NEWS Ticker Rumour";
    /** The headline of the released mission in the sections. */
    public static final String SECTION_MISSION = "SYN-NEWS Section Mission";
    /** The number of decision points with a released article. */
    public static final int DECISION_POINTS = 4;
    /** The number of section kinds with a released article. */
    public static final int SECTIONS = 5;

    /** The smallest valid PNG: one transparent pixel. */
    private static final byte[] PNG = {
        (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0x00, 0x00, 0x00, 0x0d, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01, 0x08, 0x06, 0x00, 0x00, 0x00, 0x1f, 0x15, (byte) 0xc4,
        (byte) 0x89, 0x00, 0x00, 0x00, 0x0d, 0x49, 0x44, 0x41, 0x54, 0x78, (byte) 0x9c, 0x63, 0x00, 0x01, 0x00, 0x00,
        0x05, 0x00, 0x01, 0x0d, 0x0a, 0x2d, (byte) 0xb4, 0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4e, 0x44, (byte) 0xae,
        0x42, 0x60, (byte) 0x82
    };
    private static final Instant RELEASED = Instant.parse("2026-12-20T10:00:00Z");

    private CenNewsData() {
    }

    /**
     * @param number the number of a released article of this data, 1 to 9.
     * @return the id of the article.
     */
    public static UUID article(final int number) {
        return id(0x2, number);
    }

    /**
     * Inserts the data.
     *
     * @param jdbc the database.
     */
    public static void insert(final JdbcTemplate jdbc) {
        image(jdbc, IMAGE);
        image(jdbc, FOREIGN_IMAGE);
        for (int number = 1; number <= DECISION_POINTS; number++) {
            String happened = "2026-12-1" + number + "T12:00:00Z";
            source(jdbc, "DECISION_POINT", id(0x3, number), "SYN-NEWS Decision Point Source " + number, happened,
                    null, true);
        }
        for (int number = 1; number < DECISION_POINTS; number++) {
            released(jdbc, number, "DECISION_POINT", id(0x3, number), "SYN-NEWS Decision Point " + number,
                    "SYN-NEWS teaser of decision point " + number + ".", "SYN-NEWS text " + number + ".");
        }
        released(jdbc, DECISION_POINTS, "DECISION_POINT", id(0x3, DECISION_POINTS), LEAD_TITLE,
                "SYN-NEWS lead teaser with *emphasis*<script>alert('teaser')</script>.",
                "SYN-NEWS lead text with **bold** words.<script>alert('text')</script>\n\n"
                        + "![SYN-NEWS map](image:" + IMAGE + ")\n\n"
                        + "![SYN-NEWS foreign](image:" + FOREIGN_IMAGE + ")\n\n"
                        + "[SYN-NEWS mission in the DCIS](https://dcis.example.org/missions/" + id(0x3, 5) + ")");
        jdbc.update("INSERT INTO cen_article_variant (article_id, language, title, teaser, text) VALUES (?, ?, ?, ?, ?)",
                LEAD, "de", LEAD_TITLE_DE, "SYN-NEWS Anreißer.", "SYN-NEWS Text.");

        String[] kinds = {"MISSION", "NOTE_TO_OPERATIVES", "REPORT", "BRIEFING", "OPERATIVE"};
        String[] titles = {SECTION_MISSION, "SYN-NEWS Section Rumour", "SYN-NEWS Section Report",
            "SYN-NEWS Section Briefing", "SYN-NEWS Section Operative"};
        for (int index = 0; index < kinds.length; index++) {
            int number = DECISION_POINTS + 1 + index;
            source(jdbc, kinds[index], id(0x3, number), titles[index], "2026-12-0" + (index + 1) + "T12:00:00Z",
                    "MISSION".equals(kinds[index]) ? Boolean.TRUE : null, false);
            released(jdbc, number, kinds[index], id(0x3, number), titles[index],
                    "SYN-NEWS teaser of " + titles[index] + ".", "SYN-NEWS text of " + titles[index] + ".");
        }

        source(jdbc, "MISSION", id(0x4, 1), TICKER_MISSION, "2026-12-21T12:00:00Z", Boolean.TRUE, false);
        draft(jdbc, id(0x5, 1), "MISSION", id(0x4, 1));
        source(jdbc, "NOTE_TO_OPERATIVES", id(0x4, 2), TICKER_NOTE, "2026-12-22T12:00:00Z", null, false);
        draft(jdbc, id(0x5, 2), "NOTE_TO_OPERATIVES", id(0x4, 2));
    }

    /**
     * Removes the data.
     *
     * @param jdbc the database.
     */
    public static void remove(final JdbcTemplate jdbc) {
        String like = ID_PREFIX + "%";
        jdbc.update("DELETE FROM cen_article_image WHERE article_id::text LIKE ?", like);
        jdbc.update("DELETE FROM cen_article_variant WHERE article_id::text LIKE ?", like);
        jdbc.update("DELETE FROM cen_article WHERE id::text LIKE ?", like);
        jdbc.update("DELETE FROM cen_source_faction WHERE source_id::text LIKE ?", like);
        jdbc.update("DELETE FROM cen_source WHERE source_id::text LIKE ?", like);
        jdbc.update("DELETE FROM torg_image WHERE id::text LIKE ?", like);
    }

    private static UUID id(final int group, final int number) {
        return UUID.fromString(String.format("%s%04x-4000-8000-%012x", ID_PREFIX, group, number));
    }

    private static void image(final JdbcTemplate jdbc, final UUID id) {
        jdbc.update("INSERT INTO torg_image (id, owner_name, content_type, size_bytes, sha256, created, data)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?)", id, "syn-news", "image/png", PNG.length,
                id.toString().replace("-", "").substring(0, 32) + id.toString().replace("-", "").substring(0, 32),
                Timestamp.from(RELEASED), PNG);
    }

    private static void source(final JdbcTemplate jdbc, final String kind, final UUID id, final String name,
                               final String happened, final Boolean published, final boolean rated) {
        jdbc.update("INSERT INTO cen_source (kind, source_id, row_version, version, name, summary, happened,"
                        + " dcis_published, rated, source_created, fingerprint, received)"
                        + " VALUES (?, ?, 0, 1, ?, ?, ?, ?, ?, ?, ?, now())", kind, id, name, "SYN-NEWS summary.",
                Timestamp.from(Instant.parse(happened)), published,
                rated ? Timestamp.from(Instant.parse(happened)) : null, Timestamp.from(RELEASED), "syn-news-" + id);
        jdbc.update("INSERT INTO cen_source_faction (kind, source_id, faction_slug) VALUES (?, ?, ?)", kind, id,
                FACTION);
    }

    private static void released(final JdbcTemplate jdbc, final int number, final String kind, final UUID source,
                                 final String title, final String teaser, final String text) {
        UUID id = article(number);
        boolean decisionPoint = "DECISION_POINT".equals(kind);
        Timestamp released = Timestamp.from(RELEASED.plusSeconds(number * 60L));
        jdbc.update("INSERT INTO cen_article (id, version, faction_slug, source_kind, source_id, state, edited, created,"
                        + " modified, released, title_image_id) VALUES (?, 0, ?, ?, ?, 'RELEASED', true, ?, ?, ?, ?)",
                id, FACTION, kind, source, released, released, released, decisionPoint ? IMAGE : null);
        if (decisionPoint) {
            jdbc.update("INSERT INTO cen_article_image (article_id, image_id, position) VALUES (?, ?, 0)", id, IMAGE);
        }
        jdbc.update("INSERT INTO cen_article_variant (article_id, language, title, teaser, text) VALUES (?, ?, ?, ?, ?)",
                id, "en", title, teaser, text);
    }

    private static void draft(final JdbcTemplate jdbc, final UUID id, final String kind, final UUID source) {
        Timestamp created = Timestamp.from(RELEASED);
        jdbc.update("INSERT INTO cen_article (id, version, faction_slug, source_kind, source_id, state, edited, created,"
                + " modified) VALUES (?, 0, ?, ?, ?, 'DRAFT', false, ?, ?)", id, FACTION, kind, source, created,
                created);
        jdbc.update("INSERT INTO cen_article_variant (article_id, language, title, teaser, text) VALUES (?, ?, ?, ?, ?)",
                id, "en", "SYN-NEWS draft", "SYN-NEWS draft teaser.", "SYN-NEWS draft text.");
    }
}
